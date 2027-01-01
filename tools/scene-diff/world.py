"""저장된 월드(region .mca·level.dat·data·playerdata)를 읽어 "열쇠 → 값" 관측으로 바꾼다. 표준 라이브러리만 쓴다.

값은 NBT 형까지 적는다(b:1, i:1, f:0.5 …). Furnace 가 byte 자리에 int 를 저장하는 것도 차이이기 때문이다.
"""
import gzip
import struct
import zlib
from pathlib import Path

_FIXED = {1: ('b', '>b'), 2: ('s', '>h'), 3: ('i', '>i'), 4: ('l', '>q'), 5: ('f', '>f'), 6: ('d', '>d')}
_ARRAYS = {7: ('B', 1, '>b'), 11: ('I', 4, '>i'), 12: ('L', 8, '>q')}


class Tag(tuple):
    """(형 글자, 값). 컴파운드는 dict, 리스트는 list 를 값으로 가진다."""
    __slots__ = ()

    def __new__(cls, kind, value):
        return tuple.__new__(cls, (kind, value))

    kind = property(lambda self: self[0])
    value = property(lambda self: self[1])


def _read(buf, at, type_id):
    if type_id in _FIXED:
        kind, fmt = _FIXED[type_id]
        return Tag(kind, struct.unpack_from(fmt, buf, at)[0]), at + struct.calcsize(fmt)
    if type_id == 8:
        n = struct.unpack_from('>H', buf, at)[0]
        return Tag('S', buf[at + 2:at + 2 + n].decode('utf-8', 'replace')), at + 2 + n
    if type_id in _ARRAYS:
        kind, size, fmt = _ARRAYS[type_id]
        n = struct.unpack_from('>i', buf, at)[0]
        at += 4
        return Tag(kind, list(struct.unpack_from(f'>{n}{fmt[1]}', buf, at))), at + n * size
    if type_id == 9:
        item, n = buf[at], struct.unpack_from('>i', buf, at + 1)[0]
        at += 5
        out = []
        for _ in range(max(n, 0)):
            v, at = _read(buf, at, item)
            out.append(v)
        return Tag('list', out), at
    if type_id == 10:
        out = {}
        while True:
            child = buf[at]
            at += 1
            if child == 0:
                return Tag('cmp', out), at
            n = struct.unpack_from('>H', buf, at)[0]
            name = buf[at + 2:at + 2 + n].decode('utf-8', 'replace')
            out[name], at = _read(buf, at + 2 + n, child)
    raise ValueError(f'모르는 NBT 형 {type_id}')


def parse_nbt(data):
    """이름 있는 루트 컴파운드 하나."""
    if data[:2] == b'\x1f\x8b':
        data = gzip.decompress(data)
    if not data or data[0] != 10:
        raise ValueError('NBT 루트가 컴파운드가 아니다')
    n = struct.unpack_from('>H', data, 1)[0]
    return _read(data, 3 + n, 10)[0]


def plain(tag):
    """Tag 를 파이썬 값으로(형 정보를 버린다)."""
    if tag is None:
        return None
    if tag.kind == 'cmp':
        return {k: plain(v) for k, v in tag.value.items()}
    if tag.kind == 'list':
        return [plain(v) for v in tag.value]
    return tag.value


def flatten(tag, prefix, out):
    """Tag 를 `prefix/키/…` → 'b:1' 꼴 낱줄로 편다."""
    if tag.kind == 'cmp':
        if not tag.value:
            out[prefix] = '{}'
        for k, v in tag.value.items():
            flatten(v, f'{prefix}/{k}', out)
    elif tag.kind == 'list':
        out[f'{prefix}/#'] = str(len(tag.value))
        for i, v in enumerate(tag.value):
            flatten(v, f'{prefix}/{i}', out)
    elif tag.kind in 'BIL':
        out[prefix] = f'{tag.kind}:' + ','.join(map(str, tag.value))
    else:
        out[prefix] = f'{tag.kind}:{tag.value}'


def canon(tag):
    """비교·정렬용 한 줄 표기(컴파운드 키 순서를 무시한다)."""
    if tag is None:
        return '-'
    out = {}
    flatten(tag, '', out)
    return ';'.join(f'{k}={v}' for k, v in sorted(out.items()))


# ------------------------------------------------------------------ region 파일

def read_region(path):
    """region 파일 하나의 청크 NBT 를 (chunkX, chunkZ, Tag) 로 낸다."""
    raw = path.read_bytes()
    if len(raw) < 8192:
        return
    rx, rz = (int(v) for v in path.name.split('.')[1:3])
    for i in range(1024):
        entry = struct.unpack_from('>I', raw, i * 4)[0]
        if not entry:
            continue
        at = (entry >> 8) * 4096
        length, method = struct.unpack_from('>iB', raw, at)
        cx, cz = rx * 32 + i % 32, rz * 32 + i // 32
        if method & 128:  # 큰 청크는 따로 파일(.mcc)에 있다
            body, method = (path.parent / f'c.{cx}.{cz}.mcc').read_bytes(), method & 127
        else:
            body = raw[at + 5:at + 4 + length]
        if method == 2:
            body = zlib.decompress(body)
        elif method == 1:
            body = gzip.decompress(body)
        elif method != 3:
            raise ValueError(f'{path.name}: 지원하지 않는 압축 {method}(region-file-compression=deflate 로 돌린다)')
        yield cx, cz, parse_nbt(body)


DIMENSIONS = {
    'overworld': ('world',),
    'the_nether': ('world/DIM-1', 'world_nether/DIM-1'),     # 뒤쪽은 Paper 식 폴더
    'the_end': ('world/DIM1', 'world_the_end/DIM1'),
}


def dimension_dirs(server_dir, dim, sub):
    return [p for p in (Path(server_dir) / d / sub for d in DIMENSIONS[dim]) if p.is_dir()]


def chunks(server_dir, dim, sub, boxes):
    """boxes(블록 좌표 [x1,y1,z1,x2,y2,z2])가 걸치는 청크만 읽는다."""
    wanted = set()
    for x1, _, z1, x2, _, z2 in boxes:
        for cx in range(min(x1, x2) >> 4, (max(x1, x2) >> 4) + 1):
            for cz in range(min(z1, z2) >> 4, (max(z1, z2) >> 4) + 1):
                wanted.add((cx, cz))
    for folder in dimension_dirs(server_dir, dim, sub):
        for rx, rz in sorted({(cx >> 5, cz >> 5) for cx, cz in wanted}):
            path = folder / f'r.{rx}.{rz}.mca'
            if not path.is_file():
                continue
            for cx, cz, tag in read_region(path):
                if (cx, cz) in wanted:
                    yield cx, cz, tag


def inside(box, x, y, z):
    x1, y1, z1, x2, y2, z2 = box
    return min(x1, x2) <= x <= max(x1, x2) and min(y1, y2) <= y <= max(y1, y2) and min(z1, z2) <= z <= max(z1, z2)


def state_name(entry):
    name = entry['Name']
    props = entry.get('Properties')
    if props:
        name += '[' + ','.join(f'{k}={v}' for k, v in sorted(props.items())) + ']'
    return name


def section_states(section):
    """청크 구획 하나의 4096칸 블록 상태 이름(y·z·x 순)."""
    states = plain(section.value.get('block_states'))
    if not states:
        return None
    palette = [state_name(p) for p in states['palette']]
    data = states.get('data')
    if not data:
        return [palette[0]] * 4096
    bits = max(4, (len(palette) - 1).bit_length())
    per, mask = 64 // bits, (1 << bits) - 1
    return [palette[((data[i // per] & 0xFFFFFFFFFFFFFFFF) >> (bits * (i % per))) & mask] for i in range(4096)]


def _game_time(server_dir):
    path = Path(server_dir) / 'world' / 'level.dat'
    return parse_nbt(path.read_bytes()).value['Data'].value['Time'].value if path.is_file() else None


def observe_blocks(server_dir, dim, boxes, out):
    """블록(공기 빼고)·블록 엔티티·예약 틱."""
    now = _game_time(server_dir)
    for cx, cz, chunk in chunks(server_dir, dim, 'region', boxes):
        root = chunk.value
        for section in root['sections'].value if 'sections' in root else []:
            sy = section.value['Y'].value * 16
            touching = [b for b in boxes if min(b[1], b[4]) <= sy + 15 and max(b[1], b[4]) >= sy
                        and min(b[0], b[3]) <= cx * 16 + 15 and max(b[0], b[3]) >= cx * 16
                        and min(b[2], b[5]) <= cz * 16 + 15 and max(b[2], b[5]) >= cz * 16]
            if not touching:
                continue
            states = section_states(section)
            if states is None:
                continue
            for i, name in enumerate(states):
                if name == 'minecraft:air':
                    continue
                x, y, z = cx * 16 + (i & 15), sy + (i >> 8), cz * 16 + ((i >> 4) & 15)
                if any(inside(b, x, y, z) for b in touching):
                    out[f'block/{dim}/{x},{y},{z}'] = name
        for be in root['block_entities'].value if 'block_entities' in root else []:
            x, y, z = (be.value[k].value for k in 'xyz')
            if any(inside(b, x, y, z) for b in boxes):
                flatten(be, f'be/{dim}/{x},{y},{z}', out)
        # 예약 틱의 남은 시간은 청크를 쓴 때(LastUpdate)부터 센 값이다. 바닐라는 아무것도 바꾸지 않은 틱 뒤에는 청크를 다시 쓰지 않으므로
        # 지금(level.dat 의 Time)부터로 바꿔 적고, 그 사이 이미 돈 것은 뺀다. 그 뒤 새로 걸린 예약은 파일에 없으므로 stale 로 알린다(compare.py).
        stale = max(0, now - root['LastUpdate'].value) if now is not None and 'LastUpdate' in root else 0
        if stale:
            out[f'stale/{dim}/{cx},{cz}'] = '1'
        for key, label in (('block_ticks', 'block'), ('fluid_ticks', 'fluid')):
            for tick in root[key].value if key in root else []:
                t = plain(tick)
                if stale and t['t'] <= stale:
                    continue
                if any(inside(b, t['x'], t['y'], t['z']) for b in boxes):
                    at = f"tick/{dim}/{label}/{t['x']},{t['y']},{t['z']}/{t['i']}"
                    out[at] = f"delay={t['t'] - stale},priority={t['p']}"


def _entity_sort_key(entity):
    v = entity.value
    pos = [round(p, 3) for p in plain(v.get('Pos')) or []]
    return (canon(v.get('Item')), canon(v.get('BlockState')), pos, canon(entity))


def _entity_name(entity):
    v = entity.value
    tags = plain(v.get('Tags')) or []
    name = v['id'].value.replace('minecraft:', '') if 'id' in v else '?'
    return name + (f"[{','.join(sorted(tags))}]" if tags else '')


def observe_entities(server_dir, dim, boxes, out):
    """엔티티 region 의 저장 NBT. 각본에서 Tags 를 단 엔티티는 그 이름으로, 나머지는 종류별로 정렬해 번호를 매긴다."""
    groups = {}
    for _, _, chunk in chunks(server_dir, dim, 'entities', boxes):
        stack = list(chunk.value['Entities'].value) if 'Entities' in chunk.value else []
        while stack:
            entity = stack.pop()
            pos = plain(entity.value.get('Pos'))
            if pos and any(inside(b, *(int(p // 1) for p in pos)) for b in boxes):
                groups.setdefault(_entity_name(entity), []).append(entity)
            if 'Passengers' in entity.value:
                stack.extend(entity.value['Passengers'].value)
    for name, members in groups.items():
        base = f'ent/{dim}/{name}'
        out[f'{base}/#'] = str(len(members))
        for i, entity in enumerate(sorted(members, key=_entity_sort_key)):
            flatten(entity, f'{base}/{i}', out)


# ------------------------------------------------------------------ 월드 밖 파일

LEVEL_KEYS = ('GameRules', 'Time', 'DayTime', 'raining', 'thundering', 'rainTime', 'thunderTime', 'clearWeatherTime',
              'Difficulty', 'DifficultyLocked', 'GameType', 'SpawnX', 'SpawnY', 'SpawnZ', 'SpawnAngle', 'ScheduledEvents',
              'BorderSize', 'BorderCenterX', 'BorderCenterZ', 'CustomBossEvents', 'DragonFight')


def observe_world_files(server_dir, player_uuid, out):
    """level.dat(일부 칸)·data/*.dat(스코어보드·명령 저장소 등)·플레이어 저장본."""
    world = Path(server_dir) / 'world'
    level = world / 'level.dat'
    if level.is_file():
        data = parse_nbt(level.read_bytes()).value['Data'].value
        for key in LEVEL_KEYS:
            if key in data:
                flatten(data[key], f'level/{key}', out)
    for path in sorted((world / 'data').glob('*.dat')):
        if path.name in ('raids.dat', 'random_sequences.dat') or path.name.startswith(('map_', 'idcounts')):
            continue
        root = parse_nbt(path.read_bytes())
        if 'data' in root.value:
            flatten(root.value['data'], f'data/{path.stem}', out)
    player = world / 'playerdata' / f'{player_uuid}.dat'
    if player_uuid and player.is_file():
        flatten(parse_nbt(player.read_bytes()), 'player', out)
