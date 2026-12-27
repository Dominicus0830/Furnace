#!/usr/bin/env python3
"""장면 대조의 견주기·월드 읽기 시험(서버 없이 몇 초). 실행: python3 tools/scene-diff/test_scene_diff.py"""
import gzip
import json
import struct
import sys
import tempfile
import unittest
import zlib
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
import compare  # noqa: E402
import run      # noqa: E402
import world    # noqa: E402


def name(text):
    raw = text.encode()
    return struct.pack('>H', len(raw)) + raw


def tag(type_id, key, payload):
    return bytes([type_id]) + name(key) + payload


def compound(*children):
    return b''.join(children) + b'\x00'


def string(text):
    return name(text)


def listing(type_id, items):
    return bytes([type_id]) + struct.pack('>i', len(items)) + b''.join(items)


def write_region(folder, cx, cz, root):
    body = zlib.compress(bytes([10]) + name('') + root)
    record = struct.pack('>iB', len(body) + 1, 2) + body
    sectors = (len(record) + 4095) // 4096
    header = bytearray(8192)
    struct.pack_into('>I', header, ((cx & 31) + (cz & 31) * 32) * 4, (2 << 8) | sectors)
    folder.mkdir(parents=True, exist_ok=True)
    (folder / f'r.{cx >> 5}.{cz >> 5}.mca').write_bytes(bytes(header) + record.ljust(sectors * 4096, b'\x00'))


class WorldTest(unittest.TestCase):
    def test_blocks_ticks_and_block_entities(self):
        # 구획 y=-4(블록 -64~-49): 팔레트 3개(4비트), 첫 칸=돌, 둘째 칸=계단
        longs = [0] * 256
        longs[0] = 1 | (2 << 4)
        palette = listing(10, [
            compound(tag(8, 'Name', string('minecraft:air'))),
            compound(tag(8, 'Name', string('minecraft:stone'))),
            compound(tag(8, 'Name', string('minecraft:oak_stairs')),
                     tag(10, 'Properties', compound(tag(8, 'half', string('top')), tag(8, 'facing', string('east'))))),
        ])
        section = compound(tag(1, 'Y', struct.pack('>b', -4)),
                           tag(10, 'block_states', compound(tag(9, 'palette', palette),
                                                            tag(12, 'data', struct.pack('>i256q', 256, *longs)))))
        chest = compound(tag(8, 'id', string('minecraft:chest')), tag(3, 'x', struct.pack('>i', 0)),
                         tag(3, 'y', struct.pack('>i', -64)), tag(3, 'z', struct.pack('>i', 0)))
        tick = compound(tag(8, 'i', string('minecraft:water')), tag(3, 'x', struct.pack('>i', 1)),
                        tag(3, 'y', struct.pack('>i', -64)), tag(3, 'z', struct.pack('>i', 0)),
                        tag(3, 't', struct.pack('>i', 5)), tag(3, 'p', struct.pack('>i', 0)))
        root = compound(tag(9, 'sections', listing(10, [section])), tag(9, 'block_entities', listing(10, [chest])),
                        tag(9, 'fluid_ticks', listing(10, [tick])))
        with tempfile.TemporaryDirectory() as tmp:
            write_region(Path(tmp) / 'world' / 'region', 0, 0, root)
            out = {}
            world.observe_blocks(tmp, 'overworld', [[0, -64, 0, 15, -60, 15]], out)
        self.assertEqual(out['block/overworld/0,-64,0'], 'minecraft:stone')
        self.assertEqual(out['block/overworld/1,-64,0'], 'minecraft:oak_stairs[facing=east,half=top]')
        self.assertEqual(out['be/overworld/0,-64,0/id'], 'S:minecraft:chest')
        self.assertEqual(out['tick/overworld/fluid/1,-64,0/minecraft:water'], 'delay=5,priority=0')
        self.assertEqual(sum(k.startswith('block/') for k in out), 2)   # 공기는 적지 않는다

    def test_scheduled_ticks_count_from_level_time(self):
        def tick(kind, delay):
            return compound(tag(8, 'i', string(kind)), tag(3, 'x', struct.pack('>i', 1)), tag(3, 'y', struct.pack('>i', -64)),
                            tag(3, 'z', struct.pack('>i', 0)), tag(3, 't', struct.pack('>i', delay)), tag(3, 'p', struct.pack('>i', 0)))

        root = compound(tag(4, 'LastUpdate', struct.pack('>q', 100)),
                        tag(9, 'fluid_ticks', listing(10, [tick('minecraft:water', 5), tick('minecraft:lava', 2)])))
        with tempfile.TemporaryDirectory() as tmp:
            write_region(Path(tmp) / 'world' / 'region', 0, 0, root)
            level = bytes([10]) + name('') + compound(tag(10, 'Data', compound(tag(4, 'Time', struct.pack('>q', 102)))))
            (Path(tmp) / 'world' / 'level.dat').write_bytes(gzip.compress(level))
            out = {}
            world.observe_blocks(tmp, 'overworld', [[0, -64, 0, 15, -60, 15]], out)
        self.assertEqual(out, {'stale/overworld/0,0': '1', 'tick/overworld/fluid/1,-64,0/minecraft:water': 'delay=3,priority=0'})

    def test_entities_named_by_tags(self):
        def entity(kind, x, *extra):
            return compound(tag(8, 'id', string(kind)),
                            tag(9, 'Pos', listing(6, [struct.pack('>d', v) for v in (x, -60.0, 0.5)])), *extra)

        tags = tag(9, 'Tags', listing(8, [string('a')]))
        root = compound(tag(9, 'Entities', listing(10, [entity('minecraft:item', 3.5), entity('minecraft:item', 1.5),
                                                       entity('minecraft:cow', 2.5, tags)])))
        with tempfile.TemporaryDirectory() as tmp:
            write_region(Path(tmp) / 'world' / 'entities', 0, 0, root)
            out = {}
            world.observe_entities(tmp, 'overworld', [[0, -64, 0, 15, -50, 15]], out)
        self.assertEqual(out['ent/overworld/item/#'], '2')
        self.assertEqual(out['ent/overworld/item/0/Pos/0'], 'd:1.5')
        self.assertEqual(out['ent/overworld/cow[a]/0/Pos/0'], 'd:2.5')


class CompareTest(unittest.TestCase):
    def baseline(self, *runs):
        return compare.Baseline([{'c': r} for r in runs])

    def test_vanilla_noise_is_not_compared(self):
        base = self.baseline({'block/a': 'stone', 'ent/x/Motion': 'd:0.1'}, {'block/a': 'stone', 'ent/x/Motion': 'd:0.7'})
        self.assertEqual(compare.diff(base, {'c': {'block/a': 'stone', 'ent/x/Motion': 'd:0.3'}}), [])
        self.assertEqual(base.masked('c'), 1)

    def test_missing_extra_and_changed_keys(self):
        base = self.baseline({'a': '1', 'b': '2'}, {'a': '1', 'b': '2'})
        found = compare.diff(base, {'c': {'a': '9', 'extra': 'x'}})
        self.assertEqual(found, [('c', 'a', '1', '9'), ('c', 'b', '2', compare.ABSENT), ('c', 'extra', compare.ABSENT, 'x')])

    def test_missing_checkpoint_is_a_difference(self):
        base = self.baseline({'a': '1'}, {'a': '1'})
        self.assertEqual(compare.diff(base, {}), [('c', 'a', '1', compare.ABSENT)])

    def test_random_packet_content_falls_back_to_count(self):
        first = {'pkt/sound/#': '1', 'pkt/sound/={"v":1}': '1', 'pkt/block/#': '1', 'pkt/block/={"b":1}': '1'}
        second = {'pkt/sound/#': '1', 'pkt/sound/={"v":2}': '1', 'pkt/block/#': '1', 'pkt/block/={"b":1}': '1'}
        base = self.baseline(first, second)
        same_count = {'pkt/sound/#': '1', 'pkt/sound/={"v":3}': '1', 'pkt/block/#': '1', 'pkt/block/={"b":1}': '1'}
        self.assertEqual(compare.diff(base, {'c': same_count}), [])
        more = dict(same_count, **{'pkt/sound/#': '2'})
        self.assertEqual(compare.diff(base, {'c': more}), [('c', 'pkt/sound/#', '1', '2')])
        wrong_block = {'pkt/sound/#': '1', 'pkt/block/#': '1', 'pkt/block/={"b":2}': '1'}
        self.assertEqual({d[1] for d in compare.diff(base, {'c': wrong_block})},
                         {'pkt/block/={"b":1}', 'pkt/block/={"b":2}'})

    def test_ignore_needs_reason(self):
        base = self.baseline({'a': '1'}, {'a': '1'})
        with self.assertRaises(ValueError):
            compare.diff(base, {'c': {'a': '2'}}, [{'key': 'c/a'}])
        self.assertEqual(compare.diff(base, {'c': {'a': '2'}}, [{'key': '^c/a$', 'why': '시험'}]), [])

    def test_orderless_lists_and_still_moves(self):
        vanilla = {'player/attributes/0/id': 'S:a', 'player/attributes/0/base': 'd:1.0', 'player/attributes/1/id': 'S:b',
                   'player/attributes/1/base': 'd:2.0', 'data/chunks/Forced': 'L:2,1',
                   'pkt/multi_block_change/#': '1', 'pkt/multi_block_change/={"records":[2,1]}': '1',
                   'pkt/rel_entity_move/#': '5', 'pkt/rel_entity_move/={"dX":0,"dY":0,"dZ":0}': '5'}
        furnace = {'player/attributes/0/id': 'S:b', 'player/attributes/0/base': 'd:2.0', 'player/attributes/1/id': 'S:a',
                   'player/attributes/1/base': 'd:1.0', 'data/chunks/Forced': 'L:1,2',
                   'pkt/multi_block_change/#': '1', 'pkt/multi_block_change/={"records":[1,2]}': '1',
                   'pkt/rel_entity_move/#': '3', 'pkt/rel_entity_move/={"dX":0,"dY":0,"dZ":0}': '3'}
        self.assertEqual(compare.diff(self.baseline(vanilla, vanilla), {'c': furnace}), [])

    def test_default_ignore_is_counted(self):
        base = self.baseline({'player/Health': 'f:20.0'}, {'player/Health': 'f:20.0'})
        skipped = []
        found = compare.diff(base, {'c': {'player/Health': 'f:20.0', 'player/Paper/LastSeen': 'l:1'}}, (), skipped)
        self.assertEqual(found, [])
        self.assertEqual([row[2] for row in skipped], ['player/Paper/LastSeen'])

    def test_ticks_missing_from_an_unwritten_chunk(self):
        tick = 'tick/overworld/block/-2,-60,18/minecraft:chest'
        base = self.baseline(*[{'stale/overworld/-1,1': '1', 'a': '1'}] * 2)
        skipped = []
        self.assertEqual(compare.diff(base, {'c': {'a': '1', tick: 'delay=4,priority=0'}}, (), skipped), [])
        self.assertEqual([row[2] for row in skipped], [tick])
        other = 'tick/overworld/block/18,-60,18/minecraft:chest'   # 다른 청크는 그대로 견준다
        self.assertEqual([d[1] for d in compare.diff(base, {'c': {'a': '1', other: 'delay=4,priority=0'}})], [other])

    def test_late_vanilla_marks_time_dependent_differences(self):
        with tempfile.TemporaryDirectory() as tmp:
            folder = Path(tmp) / 'results' / '1.20.1' / 's'
            folder.mkdir(parents=True)
            for n, late in enumerate(({'a': '2', 'b': '5', 'c': '1'}, {'a': '1', 'b': '6', 'c': '1'}), 1):
                (folder / f'late-{n}.json').write_text(json.dumps({'checkpoints': {'p': late}}))
            found = {('p', key): ['1', '2', [1]] for key in 'abc'}
            marks = run.late_marks(tmp, '1.20.1', {'name': 's'}, found)
        self.assertEqual(marks, {('p', 'a'): '늦춘 바닐라와 같음', ('p', 'b'): '늦춘 바닐라도 다름'})   # c 는 시간 때문이 아니다

    def test_fourway(self):
        old_v = self.baseline(*[{'keep': '1', 'moved': '1', 'moved2': '1', 'old': '1', 'seed': '0'}] * 2)
        new_v = self.baseline(*[{'keep': '1', 'moved': '2', 'moved2': '2', 'old': '1', 'seed': '0'}] * 2)
        old_f = [{'c': {'keep': '1', 'moved': '1', 'moved2': '1', 'old': '5', 'seed': '8'}}] * 2
        first = {'keep': '7', 'moved': '1', 'moved2': '3', 'old': '5', 'seed': '9'}
        new_f = [{'c': first}, {'c': dict(first, seed='4')}]
        kinds = {row[2]: row[0] for row in compare.fourway(old_v, new_v, old_f, new_f)}
        self.assertEqual(kinds, {'keep': 'regression', 'moved': 'missed', 'moved2': 'wrong', 'old': 'preexisting', 'seed': 'flaky'})


if __name__ == '__main__':
    unittest.main()
