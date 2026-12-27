#!/usr/bin/env python3
"""장면 대조: 같은 각본을 바닐라와 Furnace 에서 틱 단위로 돌려 저장본(블록·엔티티·플레이어·데이터)과 클라이언트가 받은 패킷을 견준다.

  python3 run.py run     --work DIR [--furnace-jar <jar>] [--scenes a,b] [--vanilla-runs 2] [--furnace-runs 1] [--late-runs 0]
  python3 run.py compare --work DIR [--scenes a,b]          # 저장해 둔 관측만 다시 견준다
  python3 run.py fourway --old DIR1 --new DIR2 [--mc-old 1.21.1] [--mc-new 1.21.4]

설명은 README.md. 표준 라이브러리만 쓴다(JDK 21, node 와 tools/bot-test 의 의존성이 필요하다).
--furnace-jar 를 빼면 바닐라 쪽만 미리 잰다(--furnace-runs 0).
"""
import argparse
import hashlib
import json
import os
import queue
import re
import shutil
import subprocess
import sys
import threading
import time
import traceback
import urllib.request
from collections import Counter
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
import compare  # noqa: E402
import world    # noqa: E402

SCENES = HERE / 'scenes'
PLAYER = 'Scene'
START_TIME = 200     # 두 서버의 게임 시각을 여기에 맞춘 뒤 장면을 시작한다
MANIFEST = 'https://piston-meta.mojang.com/mc/game/version_manifest_v2.json'
MC = re.search(r'^mc\.version=(.+)$', (HERE.parents[1] / 'gradle' / 'minecraft.properties').read_text(), re.M).group(1).strip()
# 1.20.1 에는 바닐라 /tick 이 없어 바닐라 쪽은 Fabric + Carpet 의 `tick freeze`·`tick step N` 으로 돌린다. Carpet 은 규칙을 안 켜면 동작이 바닐라와 같다.
TICK_MOD = {
    'fabric.jar': ('https://meta.fabricmc.net/v2/versions/loader/1.20.1/0.20.1/2.0.1/server/jar',
                   'ee1449a256a6f2f206b18832a08e79d6381bc1617d078a5911ddee79c13c1601'),
    'carpet.jar': ('https://cdn.modrinth.com/data/TQTTVgYE/versions/K0Wj117C/fabric-carpet-1.20-1.4.112%2Bv230608.jar',
                   None),
}
CARPET_SHA1 = '29faa4d1c22509b67a6d66b2a8c9d3b5aa483b65'
BAD_COMMAND = re.compile(r'<--\[HERE\]')
ANSI = re.compile(r'\x1b\[[0-9;?]*[A-Za-z]|§.')
PREFIX = re.compile(r'^(?:\[[^\]]*\]\s*)*(?:\[[^\]]*(?:INFO|WARN|ERROR)\]|(?:INFO|WARN|ERROR))?\s*:?\s*')
RULES = ('doDaylightCycle false', 'doWeatherCycle false', 'doMobSpawning false', 'doTraderSpawning false',
         'doPatrolSpawning false', 'doWardenSpawning false', 'doInsomnia false', 'randomTickSpeed 0', 'spawnRadius 0',
         'announceAdvancements false', 'sendCommandFeedback true')


def log(message):
    print(time.strftime('%H:%M:%S ') + message, flush=True)


def offline_uuid(name):
    digest = bytearray(hashlib.md5(f'OfflinePlayer:{name}'.encode()).digest())
    digest[6] = digest[6] & 0x0F | 0x30
    digest[8] = digest[8] & 0x3F | 0x80
    h = digest.hex()
    return f'{h[:8]}-{h[8:12]}-{h[12:16]}-{h[16:20]}-{h[20:]}'


def sha1(path):
    return hashlib.sha1(Path(path).read_bytes()).hexdigest()


def vanilla_jar(mc, given=None):
    """--vanilla-jar, vanilla-extract 캐시, 둘 다 없으면 Mojang 에서 받는다(jar 는 커밋하지 않는다)."""
    if given:
        return Path(given).resolve()
    cache = Path.home() / '.cache' / 'furnace-scene-diff' / mc / 'server.jar'
    extract = Path(os.environ.get('FURNACE_VANILLA_CACHE', Path.home() / '.cache' / 'furnace-vanilla-extract')) / mc / 'server.jar'
    for path in (cache, extract):
        if path.is_file():
            return path
    with urllib.request.urlopen(MANIFEST, timeout=60) as r:
        versions = {v['id']: v['url'] for v in json.load(r)['versions']}
    with urllib.request.urlopen(versions[mc], timeout=60) as r:
        server = json.load(r)['downloads']['server']
    log(f'바닐라 {mc} 서버 jar 내려받기')
    cache.parent.mkdir(parents=True, exist_ok=True)
    part = cache.with_suffix('.part')
    urllib.request.urlretrieve(server['url'], part)
    if sha1(part) != server['sha1']:
        raise RuntimeError('내려받은 바닐라 jar 의 sha1 이 다르다')
    part.rename(cache)
    return cache


def tick_mod(mc):
    """Fabric 실행 jar 와 Carpet 을 받아 둔다. 반환 (fabric.jar, carpet.jar)."""
    cache = Path.home() / '.cache' / 'furnace-scene-diff' / mc
    cache.mkdir(parents=True, exist_ok=True)
    for name, (url, sha256) in TICK_MOD.items():
        path = cache / name
        ok = lambda p: (hashlib.sha256(p.read_bytes()).hexdigest() == sha256) if sha256 else sha1(p) == CARPET_SHA1
        if path.is_file() and ok(path):
            continue
        log(f'{name} 내려받기')
        request = urllib.request.Request(url, headers={'User-Agent': 'scene-diff/1.0'})
        with urllib.request.urlopen(request, timeout=300) as r:
            path.write_bytes(r.read())
        if not ok(path):
            raise RuntimeError(f'내려받은 {name} 의 해시가 다르다')
    return cache / 'fabric.jar', cache / 'carpet.jar'


# ------------------------------------------------------------------ 프로세스

class Lines:
    """자식 프로세스의 출력을 줄 단위로 모은다."""

    def __init__(self, stream, log_path):
        self.queue = queue.Queue()
        self.thread = threading.Thread(target=self._read, args=(stream, log_path), daemon=True)
        self.thread.start()

    def _read(self, stream, log_path):
        with open(log_path, 'ab') as out:
            for raw in stream:
                out.write(raw)
                out.flush()
                self.queue.put(ANSI.sub('', raw.decode('utf-8', 'replace')).rstrip())
        self.queue.put(None)

    def get(self, timeout):
        line = self.queue.get(timeout=timeout)
        if line is None:
            self.queue.put(None)
            raise RuntimeError('프로세스가 꺼졌다')
        return line

    def drain(self):
        while not self.queue.empty():
            if self.queue.queue[0] is None:
                return
            self.queue.get()


class Server:
    def __init__(self, side, jar, vanilla, rundir, shared, port, properties):
        self.side, self.jar, self.vanilla, self.dir, self.port = side, jar, vanilla, rundir, port
        shutil.rmtree(rundir, ignore_errors=True)
        rundir.mkdir(parents=True)
        # 내려받는 것·처음 만드는 표는 실행끼리 나눠 쓴다
        for name in ('cache', 'libraries', 'versions', '.fabric'):
            (shared / name).mkdir(parents=True, exist_ok=True)
            (rundir / name).symlink_to((shared / name).resolve())
        (rundir / 'eula.txt').write_text('eula=true\n')
        props = {'online-mode': 'false', 'enforce-secure-profile': 'false', 'server-port': str(port), 'level-seed': '1',
                 'level-type': 'minecraft\\:flat', 'generate-structures': 'false', 'spawn-protection': '0', 'difficulty': 'normal',
                 'view-distance': '4', 'simulation-distance': '4', 'network-compression-threshold': '-1',
                 'region-file-compression': 'deflate', 'max-tick-time': '-1', 'allow-flight': 'true'}
        props.update(properties)
        (rundir / 'server.properties').write_text(''.join(f'{k}={v}\n' for k, v in props.items()))
        if side == 'furnace':
            # 바닐라와 일부러 다르게 둔 Paper 식 기본값(활성 범위·밀기 상한 등)을 끈다 — ConfigPresets 의 vanilla
            (rundir / 'furnace.properties').write_text('config.preset=vanilla\n')
        else:
            (rundir / 'mods').mkdir()
            shutil.copy2(tick_mod(MC)[1], rundir / 'mods' / 'carpet.jar')

    def start(self, timeout=600):
        java = ['java', '-Xmx2G', '-Duser.language=en', '-Duser.country=US', '-Dfile.encoding=UTF-8',
                '-Dterminal.ansi=false', '-Dterminal.jline=false']
        if self.side == 'furnace':
            java += [f'-Dfurnace.vanillaJar={self.vanilla}', '-Dfurnace.tickCommand=true', '-jar', str(self.jar), '--nogui']
        else:
            java += [f'-Dfabric.installer.server.gameJar={self.vanilla}', '-jar', str(tick_mod(MC)[0]), 'nogui']
        self.proc = subprocess.Popen(java, cwd=self.dir, stdin=subprocess.PIPE, stdout=subprocess.PIPE, stderr=subprocess.STDOUT)
        self.lines = Lines(self.proc.stdout, self.dir / 'console.log')
        self.wait(r'Done \([0-9.]+s\)', timeout)

    def send(self, command):
        self.proc.stdin.write((command + '\n').encode())
        self.proc.stdin.flush()

    def wait(self, regex, timeout):
        rx, end = re.compile(regex), time.monotonic() + timeout
        while True:
            try:
                m = rx.search(self.lines.get(max(end - time.monotonic(), 0.01)))
            except queue.Empty:
                raise TimeoutError(f'{self.side}: {timeout}초 안에 콘솔에서 /{regex}/ 를 못 봄') from None
            if m:
                return m

    def command(self, text, quiet=0.25, timeout=3):
        """명령 하나를 보내고 답 줄(접두어 뗀)을 모은다. 마지막 줄 뒤 quiet 초 조용하면 끝난 것으로 본다.
        tellraw 처럼 콘솔에 답이 없는 명령은 timeout 초 뒤 빈 목록이다."""
        self.lines.drain()
        self.send(text)
        out, end = [], time.monotonic() + timeout
        while time.monotonic() < end:
            try:
                out.append(PREFIX.sub('', self.lines.get(quiet if out else max(end - time.monotonic(), 0.01)), count=1))
            except queue.Empty:
                if out:
                    break
        return out

    def game_time(self):
        self.lines.drain()
        self.send('time query gametime')
        return int(self.wait(r'The time is (\d+)', 60).group(1))

    def step(self, ticks, timeout=None):
        """얼어 있는 세상을 정확히 ticks 틱 돌린다."""
        start = self.game_time()
        self.command(f'tick step {ticks}')
        end = time.monotonic() + (timeout or 60 + ticks / 5)
        while True:
            now = self.game_time()
            if now >= start + ticks:
                break
            if time.monotonic() > end:
                raise TimeoutError(f'{self.side}: tick step {ticks} 가 {now - start} 틱에서 멈춤')
            time.sleep(0.1)
        time.sleep(0.3)      # 마지막 틱의 패킷이 봇에 닿을 시간
        return self.game_time() - start

    def stop(self):
        if not getattr(self, 'proc', None) or self.proc.poll() is not None:
            return
        try:
            self.send('stop')
            self.proc.wait(120)
        except (subprocess.TimeoutExpired, BrokenPipeError):
            self.proc.kill()
            self.proc.wait()


class Bot:
    def __init__(self, rundir, reply_delay=0):
        self.proc = subprocess.Popen(['node', str(HERE / 'bot.js'), str(reply_delay)], stdin=subprocess.PIPE, stdout=subprocess.PIPE,
                                     stderr=open(rundir / 'bot.log', 'ab'))
        self.lines = Lines(self.proc.stdout, rundir / 'bot.out')

    def call(self, op, timeout=90, **args):
        self.proc.stdin.write((json.dumps({'op': op, **args}) + '\n').encode())
        self.proc.stdin.flush()
        end = time.monotonic() + timeout
        while True:
            line = self.lines.get(max(end - time.monotonic(), 0.01))
            if line.startswith('RES '):
                reply = json.loads(line[4:])
                if not reply.pop('ok'):
                    raise RuntimeError(f"봇 {op}: {reply['error']}")
                return reply

    def close(self):
        try:
            self.call('quit', timeout=10)
            self.proc.wait(10)
        except Exception:                      # 이미 죽은 봇
            self.proc.kill()


# ------------------------------------------------------------------ 장면

def load_scene(path):
    scene = json.loads(path.read_text(encoding='utf-8'))
    scene.setdefault('name', path.stem)
    boxes = [b if isinstance(b, dict) else {'dim': 'overworld', 'box': b} for b in scene['watch']]
    scene['watch'] = boxes
    scene['hash'] = hashlib.sha256(path.read_bytes() + (HERE / 'bot.js').read_bytes() + Path(__file__).read_bytes()
                                   + (HERE / 'world.py').read_bytes()).hexdigest()[:16]
    return scene


def scene_files(names):
    files = sorted(SCENES.glob('*.json'))
    if not names or names == 'all':
        return files
    wanted = names.split(',')
    missing = set(wanted) - {f.stem for f in files}
    if missing:
        raise SystemExit(f'없는 장면: {", ".join(sorted(missing))}')
    return [f for f in files if f.stem in wanted]


def prepare(server, bot_box, scene, args, reply_delay=0):
    server.command('tick freeze')
    time.sleep(1)
    now = server.game_time()
    if now > START_TIME:
        raise RuntimeError(f'{server.side}: 얼리기 전에 이미 {now} 틱이 지났다(START_TIME 을 늘려야 한다)')
    server.step(START_TIME - now)
    for rule in RULES:
        server.command('gamerule ' + rule, quiet=0.05)
    server.command('time set noon', quiet=0.05)
    server.command('weather clear', quiet=0.05)
    for entry in scene['watch']:
        x1, y1, z1, x2, _, z2 = entry['box']
        prefix = f"execute in minecraft:{entry['dim']} run "
        server.command(f'{prefix}forceload add {x1} {z1} {x2} {z2}')
        end = time.monotonic() + 60
        for x, z in ((x1, z1), (x2, z2), (x1, z2), (x2, z1)):
            while not any('Test passed' in l for l in server.command(f'{prefix}execute if loaded {x} {y1} {z}', quiet=0.05)):
                if time.monotonic() > end:
                    raise TimeoutError(f'{server.side}: 장면 영역 청크가 안 올라온다')
                time.sleep(0.2)
    player = scene.get('player')
    if player:
        bot = bot_box[0] = Bot(server.dir, reply_delay)
        bot.call('join', port=server.port, name=PLAYER, version=args.mc)
        x, y, z = player['pos']
        server.command(f"gamemode {player.get('gamemode', 'creative')} {PLAYER}")
        server.command(f"tp {PLAYER} {x} {y} {z} {player.get('yaw', 0)} {player.get('pitch', 0)}")
        time.sleep(3)    # 청크 전송
    server.step(5)


def observe(server, bot, scene):
    server.lines.drain()
    server.send('save-all flush')
    server.wait(r'Saved the game', 180)
    out = {}
    boxes = {}
    for entry in scene['watch']:
        boxes.setdefault(entry['dim'], []).append(entry['box'])
    for dim, list_ in boxes.items():
        world.observe_blocks(server.dir, dim, list_, out)
        world.observe_entities(server.dir, dim, list_, out)
    world.observe_world_files(server.dir, offline_uuid(PLAYER) if bot else None, out)
    if bot:
        reply = bot.call('take')
        counts = {}
        for name, content in reply['packets']:
            counts.setdefault(name, Counter())[content] += 1
        for name, contents in counts.items():
            out[f'pkt/{name}/#'] = str(sum(contents.values()))
            for content, n in contents.items():
                out[f'pkt/{name}/={content}'] = str(n)
        if reply['ended']:
            out['pkt/disconnect/#'] = reply['ended']
    return out


def run_scene(scene, server, args, pace=(0, 0)):
    wait, reply_delay = pace
    bot_box, checkpoints, asks = [None], {}, []
    try:
        server.start()
        prepare(server, bot_box, scene, args, reply_delay)
        bot = bot_box[0]
        def run_command(command):
            reply = server.command(command)
            # 판에 없는 명령·문법은 두 쪽이 똑같이 아무것도 안 해 '같음'으로 보인다
            if server.side == 'vanilla' and any(BAD_COMMAND.search(line) for line in reply):
                raise ValueError(f'바닐라가 알아듣지 못한 장면 명령: {command} → {reply}')
        for command in scene.get('setup', []):
            run_command(command)
        server.step(1)
        time.sleep(0.5)
        if bot and not scene.get('compare_join'):
            bot.call('take')       # 여기부터의 패킷만 견준다(compare_join 이면 접속 때 받은 것부터)
        for index, item in enumerate(scene['steps']):
            time.sleep(wait)
            if 'cmd' in item:
                run_command(item['cmd'])
            elif 'ask' in item:
                asks.append((index, ' | '.join(server.command(item['ask'], quiet=0.5, timeout=20))))
            elif 'step' in item:
                server.step(item['step'])
            elif 'bot' in item:
                reply = bot.call(item['bot'], **{k: v for k, v in item.items() if k != 'bot'})
                if 'ack' in reply and not reply['ack']:
                    asks.append((index, '서버가 블록 동작에 ack 를 보내지 않음'))
                time.sleep(0.3)    # 서버가 패킷을 처리하고 답할 시간(세상은 얼어 있다)
            elif 'check' in item:
                out = observe(server, bot, scene)
                for i, text in asks:
                    out[f'ask/{i}'] = text
                asks = []
                checkpoints[item['check']] = out
                log(f"    점검 {item['check']}: {len(out)}줄")
            else:
                raise ValueError(f'모르는 단계: {item}')
    finally:
        if bot_box[0]:
            bot_box[0].close()
        server.stop()
    return checkpoints


# ------------------------------------------------------------------ 실행·보고

def result_path(work, mc, scene, side, index):
    return Path(work) / 'results' / mc / scene / f'{side}-{index}.json'


# 늦춘 바닐라: (단계마다 더 쉬는 초, 봇이 순간이동에 답하기까지의 밀리초). 세상은 얼어 있어도 플레이어·추적기는 실제 시간대로 돈다.
LATE_PACES = ((0.21, 60), (0.55, 0), (0.08, 120))


def run_side(args, scene, side, index, vanilla):
    pace = LATE_PACES[(index - 1) % len(LATE_PACES)] if side == 'late' else (0, 0)
    path = result_path(args.work, args.mc, scene['name'], side, index)
    jar = Path(args.furnace_jar).resolve() if side == 'furnace' else None
    key = {'scene': scene['hash'], 'mc': args.mc, 'jar': sha1(jar) if jar else sha1(vanilla)}
    if side != 'furnace' and not args.fresh and path.is_file() and json.loads(path.read_text())['key'] == key:
        log(f"  {side}-{index}: 저장해 둔 관측을 쓴다")
        return
    log(f"  {side}-{index} 실행")
    path.unlink(missing_ok=True)
    kind = 'furnace' if side == 'furnace' else 'vanilla'
    server = Server(kind, jar, vanilla, Path(args.work) / 'runs' / f"{scene['name']}-{side}-{index}",
                    Path(args.work) / 'shared' / args.mc / kind, args.port, scene.get('properties', {}))
    checkpoints = run_scene(scene, server, args, pace)
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps({'key': key, 'checkpoints': checkpoints}, ensure_ascii=False, indent=1), encoding='utf-8')


def load_runs(work, mc, scene, side):
    folder = Path(work) / 'results' / mc / scene
    out = []
    for path in sorted(folder.glob(f'{side}-*.json')):
        data = json.loads(path.read_text(encoding='utf-8'))
        out.append(data['checkpoints'])
    return out


def short(value, limit=160):
    return value if len(value) <= limit else value[:limit] + '…'


def evaluate(work, mc, scene):
    """장면 하나의 판정. (차이 목록, 견준 수, 가린 수, Furnace 실행끼리 갈린 열쇠)"""
    vanilla, furnace = load_runs(work, mc, scene['name'], 'vanilla'), load_runs(work, mc, scene['name'], 'furnace')
    if len(vanilla) < 2:
        raise RuntimeError('바닐라 관측이 둘 이상 있어야 스스로 달라지는 값을 뺄 수 있다')
    if not furnace:
        raise RuntimeError('Furnace 관측이 없다')
    baseline = compare.Baseline(vanilla)
    found, skipped = {}, []
    for n, run in enumerate(furnace, 1):
        for label, key, want, got in compare.diff(baseline, run, scene.get('ignore', ()), skipped):
            found.setdefault((label, key), [want, got, []])[2].append(n)
    flaky = {k for k, v in found.items() if len(v[2]) < len(furnace)}
    compared = sum(len(baseline.keys(label)) for label in baseline.stable)
    masked = sum(baseline.masked(label) for label in baseline.stable)
    return found, compared, masked, flaky, Counter(why for why, _, _ in set(skipped))


def late_marks(work, mc, scene, found):
    """차이마다 늦춘 바닐라가 말해 주는 것. {(점검, 열쇠): 표시}. 늘 같은 값이면 표시하지 않는다(시간 때문이 아니다)."""
    late = [{label: compare.normalize(obs) for label, obs in run.items()} for run in load_runs(work, mc, scene['name'], 'late')]
    marks = {}
    for (label, key), (want, got, _) in found.items():
        values = {run.get(label, {}).get(key, compare.ABSENT) for run in late}
        if got in values:
            marks[label, key] = '늦춘 바닐라와 같음'
        elif values - {want}:
            marks[label, key] = '늦춘 바닐라도 다름'
    return marks


def report(work, mc, scenes, errors):
    vanilla_only = all(not load_runs(work, mc, s['name'], 'furnace') for s in scenes)
    lines = [f'# 장면 대조 — 바닐라 {mc} 대 Furnace', '',
             '| 장면 | 결과 | 다른 열쇠 | 견준 열쇠 | 바닐라가 스스로 달라 뺀 열쇠 |', '|---|---|---|---|---|']
    details, failed, ignored = [], False, Counter()
    for scene in scenes:
        name = scene['name']
        if name in errors:
            failed = True
            lines.append(f'| {name} | 실행 실패 | - | - | - |')
            details += ['', f'## {name}', '', f'실행 실패: {errors[name]}']
            continue
        if vanilla_only:
            points = sum(len(run) for run in load_runs(work, mc, name, 'vanilla'))
            lines.append(f'| {name} | 바닐라만 잼(점검 {points}번) | - | - | - |')
            continue
        try:
            found, compared, masked, flaky, skipped = evaluate(work, mc, scene)
            ignored += skipped
        except RuntimeError as e:
            failed = True
            lines.append(f'| {name} | 관측 없음 | - | - | - |')
            details += ['', f'## {name}', '', str(e)]
            continue
        failed |= bool(found) or compared == 0
        verdict = '다름' if found else ('견준 것 없음' if compared == 0 else '같음')
        marks = late_marks(work, mc, scene, found)
        late = f' (시간 때문 {len(marks)})' if marks else ''
        lines.append(f'| {name} | {verdict} | {len(found)}{late} | {compared} | {masked} |')
        if not found:
            continue
        tsv = Path(work) / 'results' / mc / name / 'diff.tsv'
        with open(tsv, 'w', encoding='utf-8') as out:
            out.write('점검\t열쇠\t바닐라\tFurnace\tFurnace 실행\t늦춘 바닐라\n')
            for (label, key), (want, got, runs) in found.items():
                out.write(f'{label}\t{key}\t{want}\t{got}\t{",".join(map(str, runs))}\t{marks.get((label, key), "")}\n')
        details += ['', f'## {name}', '', f'전체 목록: `{tsv}`', '', '```']
        groups = Counter((label, key.split('/', 1)[0]) for label, key in found)
        details += [f'[{label}] {kind}: {n}개' for (label, kind), n in sorted(groups.items())]
        details.append('')
        shown = Counter()
        for (label, key), (want, got, runs) in sorted(found.items(), key=lambda row: row[0] in marks):   # 시간 때문이 아닌 것부터
            group = (label, key.split('/', 1)[0])
            shown[group] += 1
            if shown[group] <= 8:
                mark = ' (Furnace 실행마다 다름)' if (label, key) in flaky else ''
                mark += f' ({marks[label, key]})' if (label, key) in marks else ''
                details.append(f'[{label}] {short(key)}{mark}\n    바닐라  {short(want)}\n    Furnace {short(got)}')
        details.append('```')
    if ignored:
        lines += ['', '정해 둔 까닭으로 뺀 차이:'] + [f'- {why}: {n}개' for why, n in ignored.most_common()]
    text = '\n'.join(lines + details) + '\n'
    Path(work).mkdir(parents=True, exist_ok=True)
    (Path(work) / 'report.md').write_text(text, encoding='utf-8')
    print(text)
    return 1 if failed else 0


def cmd_run(args):
    vanilla = vanilla_jar(args.mc, args.vanilla_jar)
    scenes, errors = [load_scene(f) for f in scene_files(args.scenes)], {}
    for scene in scenes:
        log(f"장면 {scene['name']}")
        try:
            for i in range(1, args.vanilla_runs + 1):
                run_side(args, scene, 'vanilla', i, vanilla)
            for i in range(1, args.late_runs + 1):
                run_side(args, scene, 'late', i, vanilla)
            for old in (Path(args.work) / 'results' / args.mc / scene['name']).glob('furnace-*.json'):
                old.unlink()
            for i in range(1, args.furnace_runs + 1):
                run_side(args, scene, 'furnace', i, vanilla)
        except Exception as e:                 # 한 장면이 깨져도 나머지는 본다
            traceback.print_exc()
            errors[scene['name']] = f'{type(e).__name__}: {e}'
    return report(args.work, args.mc, scenes, errors)


def cmd_compare(args):
    return report(args.work, args.mc, [load_scene(f) for f in scene_files(args.scenes)], {})


def cmd_fourway(args):
    total, lines = Counter(), [f'# 네 갈래 비교 — 옛 {args.mc_old}({args.old}) → 새 {args.mc_new}({args.new})', '']
    skipped = []
    for scene in (load_scene(f) for f in scene_files(args.scenes)):
        name = scene['name']
        runs = [load_runs(args.old, args.mc_old, name, 'vanilla'), load_runs(args.new, args.mc_new, name, 'vanilla'),
                load_runs(args.old, args.mc_old, name, 'furnace'), load_runs(args.new, args.mc_new, name, 'furnace')]
        if len(runs[0]) < 2 or len(runs[1]) < 2 or not runs[2] or not runs[3]:
            skipped.append(name)
            continue
        rows = compare.fourway(compare.Baseline(runs[0]), compare.Baseline(runs[1]), runs[2], runs[3], scene.get('ignore', ()))
        counts = Counter(r[0] for r in rows)
        total += counts
        lines += [f'## {name}', '']
        if not rows:
            lines += ['새 Furnace 가 새 바닐라와 같다.', '']
            continue
        for kind, label in compare.KINDS.items():
            mine = [r for r in rows if r[0] == kind]
            if not mine:
                continue
            lines += [f'### {label}: {len(mine)}개', '', '```']
            for _, check, key, old_v, new_v, old_f, new_f in mine[:10]:
                lines.append(f'[{check}] {short(key)}\n    바닐라 {short(old_v, 60)} → {short(new_v, 60)}'
                             f'\n    Furnace {short(old_f, 60)} → {short(new_f, 60)}')
            lines += ['```', '']
    if skipped:
        lines += [f'관측이 모자라 뺀 장면: {", ".join(skipped)}', '']
    lines.insert(2, ', '.join(f'{compare.KINDS[k]}: {total[k]}개' for k in compare.KINDS if total[k]) or '새 Furnace 가 새 바닐라와 같다.')
    text = '\n'.join(lines) + '\n'
    (Path(args.new) / 'fourway.md').write_text(text, encoding='utf-8')
    print(text)
    return 1 if total or skipped else 0


def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    sub = parser.add_subparsers(dest='cmd', required=True)
    for name in ('run', 'compare'):
        p = sub.add_parser(name)
        p.add_argument('--work', required=True)
        p.add_argument('--mc', default=MC)
        p.add_argument('--scenes', default='all')
        if name == 'run':
            p.add_argument('--furnace-jar')
            p.add_argument('--vanilla-jar')
            p.add_argument('--vanilla-runs', type=int, default=2)
            p.add_argument('--furnace-runs', type=int, default=1)
            p.add_argument('--late-runs', type=int, default=0, help='늦춘 바닐라를 더 돌려, 다른 값이 시간 때문인지 보고서에 적는다')
            p.add_argument('--port', type=int, default=25610)
            p.add_argument('--fresh', action='store_true', help='저장해 둔 바닐라 관측을 쓰지 않는다')
    p = sub.add_parser('fourway')
    p.add_argument('--old', required=True)
    p.add_argument('--new', required=True)
    p.add_argument('--mc-old', default=MC)
    p.add_argument('--mc-new', default=MC)
    p.add_argument('--scenes', default='all')
    args = parser.parse_args(argv)
    if args.cmd == 'run' and args.vanilla_runs < 2:
        parser.error('--vanilla-runs 는 2 이상이어야 한다')
    if args.cmd == 'run' and not args.furnace_jar:
        args.furnace_runs = 0
    if args.cmd != 'fourway':
        args.work = str(Path(args.work).resolve())
    return {'run': cmd_run, 'compare': cmd_compare, 'fourway': cmd_fourway}[args.cmd](args)


if __name__ == '__main__':
    sys.exit(main())
