"""관측 견주기: 바닐라가 스스로 달라지는 값을 빼고 Furnace 를 견주며, 두 판의 네 갈래를 가른다.

관측 = {점검 이름: {열쇠: 값(글)}}. 열쇠의 첫 토막이 갈래(block·be·tick·ent·pkt·player·level·data·ask)다.
패킷은 내용이 곧 열쇠(`pkt/<이름>/=<내용>` → 받은 횟수)라서, 바닐라끼리 내용이 달라지는 패킷은 내용 대신
받은 횟수(`pkt/<이름>/#`)만 견준다.
"""
import json
import re

ABSENT = '<없음>'

# 늘 빼는 열쇠. 까닭 없이 늘리지 않는다 — 여기 적힌 것은 차이가 아니라 Paper 가 더한 칸이거나 재는 방법의 흔들림이다.
DEFAULT_IGNORE = (
    {'key': r'/(ent|player)/.*?(Paper\.|Paper/|bukkit/|Spigot\.)', 'why': 'Paper·Bukkit 이 저장본에 더하는 칸(Furnace 는 Paper 처럼 저장한다)'},
    {'key': r'/player/warden_spawn_tracker/ticks_since_last_warning$', 'why': '플레이어 틱마다 오르는 셈이라 같은 까닭으로 흔들린다(1.20.1 바닐라 두 대가 314·316)'},
    {'key': r'/player/(active_effects/.*/duration|ActiveEffects/.*/Duration)$', 'why': '플레이어는 세상이 얼어 있어도 실제 시간대로 틱이 돌아 남은 시간이 흔들린다'},
)

# 순서에 뜻이 없는 목록(바닐라는 해시 순서로 적는다): 번호 대신 이 칸의 값으로 이름 붙인다
_KEYED_LISTS = {'attributes': ('id',), 'active_effects': ('id',), 'Attributes': ('Name',), 'ActiveEffects': ('Id',), 'PlayerScores': ('Name', 'Objective'),
                'Objectives': ('Name',), 'Teams': ('Name',)}
_STRING_SETS = re.compile(r'^(data/scoreboard/Teams/[^/]+/Players|player/recipeBook/(recipes|toBeDisplayed))/\d+$')


def _rename_keyed(obs):
    for segment, id_keys in _KEYED_LISTS.items():
        pattern = re.compile(rf'^(.*/{segment})/(\d+)/(.*)$')
        names = {}
        for key, value in obs.items():
            m = pattern.match(key)
            if m and m[3] in id_keys:
                names.setdefault((m[1], m[2]), {})[m[3]] = value.split(':', 1)[1]
        if not names:
            continue
        out = {}
        for key, value in obs.items():
            m = pattern.match(key)
            name = m and names.get((m[1], m[2]))
            if name:
                key = f"{m[1]}/{'@'.join(name[k] for k in id_keys if k in name)}/{m[3]}"
            out[key] = value
        obs = out
    return obs


def _canonical_packet(name, content):
    """패킷 안의 순서 없는 목록을 줄 세운다."""
    data = json.loads(content)
    if name == 'multi_block_change':
        data['records'] = sorted(data['records'], key=json.dumps)
    elif name == 'entity_update_attributes':
        data['properties'] = sorted(data['properties'], key=lambda p: str(p.get('key', p.get('name'))))
    elif name == 'entity_metadata':
        data['metadata'] = sorted(data['metadata'], key=lambda m: m['key'])   # 바뀐 칸은 해시 순서로 적힌다
    else:
        return content
    return json.dumps(data, sort_keys=True, separators=(',', ':'), ensure_ascii=False)


def _unwritten_ticks(obs):
    """청크를 다시 쓰지 않아 예약 틱이 빠졌을 수 있는 청크(world.py 의 stale/<차원>/<cx,cz>)."""
    return {key[len('stale/'):] for key in obs if key.startswith('stale/')}


def _tick_chunk(key):
    """tick/<차원>/<갈래>/<x,y,z>/<이름> 이 든 청크 <차원>/<cx,cz>."""
    m = re.match(r'tick/(.+)/(?:block|fluid)/(-?\d+),-?\d+,(-?\d+)/', key)
    return m and f'{m[1]}/{int(m[2]) >> 4},{int(m[3]) >> 4}'


def _still_move(name, content):
    """제자리 이동 패킷은 추적기가 시간에 맞춰 되풀이해 보낸다 — 몇 번인지는 흔들리므로 있는지만 본다."""
    if name != 'rel_entity_move':
        return False
    data = json.loads(content)
    return data.get('dX') == 0 and data.get('dY') == 0 and data.get('dZ') == 0


def normalize(obs):
    """관측 하나에서 뜻 없는 순서와 되풀이를 없앤다(저장해 둔 관측은 건드리지 않는다)."""
    obs = _rename_keyed(obs)
    out, sets, dropped = {}, {}, {}
    for key, value in obs.items():
        if key.startswith('pkt/') and '/=' in key:
            name = key.split('/')[1]
            content = _canonical_packet(name, key.split('/=', 1)[1])
            if _still_move(name, content):
                dropped[name] = dropped.get(name, 0) + int(value) - 1
                value = '1'
            key = f'pkt/{name}/={content}'
            out[key] = str(int(out.get(key, '0')) + int(value))
        elif _STRING_SETS.match(key):
            sets.setdefault(key.rsplit('/', 1)[0], []).append(value)
        elif key == 'data/chunks/Forced':
            head, _, body = value.partition(':')
            out[key] = head + ':' + ','.join(sorted(body.split(',')))
        else:
            out[key] = value
    for prefix, values in sets.items():
        for i, value in enumerate(sorted(values)):
            out[f'{prefix}/{i}'] = value
    for name, extra in dropped.items():
        out[f'pkt/{name}/#'] = str(int(out[f'pkt/{name}/#']) - extra)
    return out


def _packet_group(key):
    if key.startswith('pkt/'):
        _, name, rest = key.split('/', 2)
        if rest.startswith('='):
            return f'pkt/{name}/'
    return None


class Baseline:
    """같은 각본을 여러 번 돌린 바닐라. 늘 같은 값만 정답으로 삼는다."""

    def __init__(self, runs):
        if not runs:
            raise ValueError('바닐라 실행이 하나도 없다')
        self.stable, self.unstable, self.loose_groups, self.unwritten = {}, {}, {}, {}
        runs = [{label: normalize(obs) for label, obs in run.items()} for run in runs]
        for label in _labels(runs):
            points = [r.get(label, {}) for r in runs]
            self.unwritten[label] = set().union(*map(_unwritten_ticks, points))
            keys = set().union(*points)
            stable, unstable, groups = {}, set(), set()
            for key in keys:
                values = {p.get(key, ABSENT) for p in points}
                if len(values) == 1:
                    stable[key] = values.pop()
                else:
                    unstable.add(key)
                    group = _packet_group(key)
                    if group:
                        groups.add(group)
            self.stable[label], self.unstable[label], self.loose_groups[label] = stable, unstable, groups

    def comparable(self, label, key):
        if key in self.unstable.get(label, ()):
            return False
        group = _packet_group(key)
        return not (group and group in self.loose_groups.get(label, ()))

    def value(self, label, key):
        return self.stable.get(label, {}).get(key, ABSENT)

    def keys(self, label):
        return {k for k in self.stable.get(label, {}) if self.comparable(label, k)}

    def masked(self, label):
        """견주지 않는 열쇠 수(관측이 거의 다 가려진 장면은 통과로 볼 수 없다)."""
        loose = {k for k in self.stable.get(label, {}) if not self.comparable(label, k)}
        return len(self.unstable.get(label, ())) + len(loose)


def _labels(runs):
    labels = []
    for r in runs:
        labels += [k for k in r if k not in labels]
    return labels


def _ignored(rules, label, key):
    """빼는 까닭. 빼지 않으면 None."""
    return next((rule['why'] for rule in rules if re.search(rule['key'], f'{label}/{key}')), None)


def diff(baseline, run, ignore=(), skipped=None):
    """(점검, 열쇠, 바닐라 값, 대상 값) 목록. ignore 는 [{"key": 정규식, "why": 이유}] 이고 이유가 없으면 거절한다.
    ignore 와 DEFAULT_IGNORE 때문에 뺀 차이는 skipped(목록)에 (까닭, 점검, 열쇠)로 담는다."""
    for rule in ignore:
        if not rule.get('why'):
            raise ValueError(f"ignore 에는 이유(why)가 있어야 한다: {rule.get('key')}")
    rules = [*DEFAULT_IGNORE, *ignore]
    out = []
    for label in _labels([dict.fromkeys(baseline.stable), run]):
        observed = normalize(run.get(label, {}))
        want_old, got_old = baseline.unwritten.get(label, set()), _unwritten_ticks(observed)
        for key in sorted(baseline.keys(label) | set(observed), key=_natural):
            if not baseline.comparable(label, key):
                continue
            want, got = baseline.value(label, key), observed.get(key, ABSENT)
            if want == got or key.startswith('stale/'):
                continue
            why = _ignored(rules, label, key)
            if want == ABSENT and _tick_chunk(key) in want_old or got == ABSENT and _tick_chunk(key) in got_old:
                why = '바꾼 것이 없는 청크는 다시 쓰지 않아 그 뒤에 걸린 예약 틱이 저장본에 없다'
            if why is None:
                out.append((label, key, want, got))
            elif skipped is not None:
                skipped.append((why, label, key))
    return out


def _natural(key):
    return [int(t) if t.lstrip('-').isdigit() else t for t in re.split(r'(-?\d+)', key)]


KINDS = {
    'regression': '이식 실수 — 바닐라는 두 판이 같은데 새 Furnace 만 달라짐',
    'missed': '빠뜨림 — 바닐라는 달라졌는데 Furnace 가 그대로',
    'wrong': '틀리게 옮김 — 바닐라가 달라졌고 Furnace 도 바꿨지만 새 바닐라와 다름',
    'preexisting': '원래부터 다름 — 옛 판에서도 같은 차이',
    'flaky': '판정 못 함 — Furnace 가 실행마다 다름',
    'unjudged': '판정 못 함 — 옛 바닐라가 스스로 달라짐',
}


def fourway(old_vanilla, new_vanilla, old_runs, new_runs, ignore=()):
    """새 Furnace 가 새 바닐라와 다른 곳을 가른다. old_runs·new_runs 는 Furnace 실행 목록이다.
    결과 [(갈래, 점검, 열쇠, 옛바닐라, 새바닐라, 옛Furnace, 새Furnace)]."""
    found = {}
    for run in new_runs:
        for label, key, want, got in diff(new_vanilla, run, ignore):
            found.setdefault((label, key), (want, got))
    old = [{label: normalize(obs) for label, obs in run.items()} for run in old_runs]
    new = [{label: normalize(obs) for label, obs in run.items()} for run in new_runs]
    out = []
    for (label, key), (new_v, new_f) in found.items():
        old_values = {run.get(label, {}).get(key, ABSENT) for run in old}
        new_values = {run.get(label, {}).get(key, ABSENT) for run in new}
        old_f = old[0].get(label, {}).get(key, ABSENT)
        old_v = old_vanilla.value(label, key) if old_vanilla.comparable(label, key) else '?'
        if len(old_values) > 1 or len(new_values) > 1:
            kind = 'flaky'
        elif old_v == '?':
            kind = 'unjudged'
        elif old_v == new_v:
            kind = 'preexisting' if old_f == new_f else 'regression'
        elif old_f == new_f:
            kind = 'missed'
        else:
            kind = 'wrong'
        out.append((kind, label, key, old_v, new_v, old_f, new_f))
    return out
