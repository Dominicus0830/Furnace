#!/usr/bin/env python3
"""Furnace·Paper·Purpur 같은 조건 비교 측정(판은 gradle/minecraft.properties). 표준 라이브러리만 쓴다(리눅스, JDK 21, node).

  python3 run.py setup  --work DIR --furnace-jar <jar>     # 서버 jar 받기, 첫 기동(내려받기), 기준 월드 만들기
  python3 run.py bench  --work DIR [--scenes a,b] [--reps 3] [--scale 1.0]
  python3 run.py report --work DIR                         # DIR/report.md

한 번에 서버 하나만 띄운다. 서버는 --server-cpus, 봇은 --bot-cpus 에 묶는다. 되풀이마다 서버 순서를 한 칸씩 돌린다.
"""
import argparse, hashlib, json, os, platform, queue, random, re, shutil, subprocess, sys, threading, time, traceback, urllib.request
from pathlib import Path

HERE = Path(__file__).resolve().parent
BOT_DIR = HERE.parent / 'bot-test'
SEED, PORT = 20261224, 25590
PROPS = dict(line.split('=', 1) for line in (HERE.parents[1] / 'gradle' / 'minecraft.properties').read_text().splitlines() if '=' in line and not line.startswith('#'))
MC, PACK_FORMAT = PROPS['mc.version'], PROPS['mc.packFormat.data']
# 판마다 마지막 빌드: (Paper 빌드, sha256, Purpur 빌드, md5)
BUILDS = {
    '1.20.1': (196, '234a9b32098100c6fc116664d64e36ccdb58b5b649af0f80bcccb08b0255eaea', 2062, '59bbff70cc394c053a71baccc428063b'),
    '1.21.1': (133, '39bd8c00b9e18de91dcabd3cc3dcfa5328685a53b7187a2f63280c22e2d287b9', 2329, 'dc0026462cac76c869335feb43388a76'),
    '1.21.3': (83, '87e973e1d338e869e7fdbc4b8fadc1579d7bb0246a0e0cf6e5700ace6c8bc17e', 2358, '7212e71081f6e1560d9b09a2aa316a4f'),
    '1.21.4': (232, '5ee4f542f628a14c644410b08c94ea42e772ef4d29fe92973636b6813d4eaffc', 2416, 'e3832b46efa4a2a56d31bc7ce26df6f0'),
}
PAPER, PAPER_SHA, PURPUR, PURPUR_MD5 = BUILDS[MC]
DOWNLOADS = {
    'paper': (f'https://fill-data.papermc.io/v1/objects/{PAPER_SHA}/paper-{MC}-{PAPER}.jar', 'sha256', PAPER_SHA),
    'purpur': (f'https://api.purpurmc.org/v2/purpur/{MC}/{PURPUR}/download', 'md5', PURPUR_MD5),
}
LABEL = {'furnace': 'Furnace', 'paper': f'Paper {MC}-{PAPER}', 'purpur': f'Purpur {MC}-{PURPUR}', 'paper-tuned': 'Paper(청크 일꾼 늘림)'}
MASTER_RADIUS = 50          # 기준 월드 반지름(청크)
ANSI = re.compile(r'\x1b\[[0-9;]*[A-Za-z]|§.')
CLK = os.sysconf('SC_CLK_TCK')


def jar_kind(server):
    return 'paper' if server == 'paper-tuned' else server


def log(msg):
    print(time.strftime('%H:%M:%S ') + msg, flush=True)


# ------------------------------------------------------------------ 서버

class Server:
    def __init__(self, args, server, rundir):
        self.args, self.server, self.dir = args, server, rundir
        self.lines, self.cond = [], threading.Condition()
        self.proc = None

    def start(self, timeout=600):
        a = self.args
        cmd = ['taskset', '-c', a.server_cpus, 'java', f'-Xms{a.heap}', f'-Xmx{a.heap}', '-XX:+UseG1GC', '-Duser.language=en', '-Duser.country=US',
               '-Dfile.encoding=UTF-8', '-Dterminal.ansi=false', '-Dterminal.jline=false', '-Xlog:gc:file=gc.log', '-jar', 'server.jar', '--nogui']
        self.started = time.monotonic()
        self.proc = subprocess.Popen(cmd, cwd=self.dir, stdin=subprocess.PIPE, stdout=subprocess.PIPE, stderr=subprocess.STDOUT)
        threading.Thread(target=self._read, daemon=True).start()
        t, _ = self.expect(r'Done \([0-9.]+s\)', 0, timeout)
        self.boot_seconds = t - self.started

    def _read(self):
        with open(self.dir / 'console.log', 'ab') as out:
            for raw in self.proc.stdout:
                out.write(raw); out.flush()
                with self.cond:
                    self.lines.append((time.monotonic(), ANSI.sub('', raw.decode('utf-8', 'replace')).rstrip()))
                    self.cond.notify_all()
        with self.cond:
            self.cond.notify_all()

    def mark(self):
        with self.cond:
            return len(self.lines)

    def send(self, command):
        self.proc.stdin.write((command + '\n').encode()); self.proc.stdin.flush()

    def expect(self, regex, since, timeout):
        rx, end, i = re.compile(regex), time.monotonic() + timeout, since
        with self.cond:
            while True:
                while i < len(self.lines):
                    t, line = self.lines[i]; i += 1
                    m = rx.search(line)
                    if m:
                        return t, m
                if self.proc.poll() is not None:
                    raise RuntimeError('서버가 꺼졌다')
                left = end - time.monotonic()
                if left <= 0:
                    raise TimeoutError(f'콘솔에서 /{regex}/ 를 {timeout}초 안에 못 봄')
                self.cond.wait(min(left, 1.0))

    def run(self, command, regex, timeout=120):
        """명령을 보내고 답 줄을 기다린다. (걸린 초, match)"""
        m, t0 = self.mark(), time.monotonic()
        self.send(command)
        t, match = self.expect(regex, m, timeout)
        return t - t0, match

    def sync(self, timeout=600):
        """앞 명령이 끝나고 서버가 다시 명령을 받을 때까지."""
        return self.run('time query gametime', r'The time is (\d+)', timeout)

    def cpu_seconds(self):
        with open(f'/proc/{self.proc.pid}/stat') as f:
            parts = f.read().rsplit(')', 1)[1].split()
        return (int(parts[11]) + int(parts[12])) / CLK

    def rss_mb(self):
        with open(f'/proc/{self.proc.pid}/status') as f:
            for line in f:
                if line.startswith('VmRSS:'):
                    return int(line.split()[1]) / 1024
        return 0

    def live_heap_mb(self):
        """전체 GC 뒤 살아 있는 힙."""
        jcmd = shutil.which('jcmd') or 'jcmd'
        subprocess.run([jcmd, str(self.proc.pid), 'GC.run'], capture_output=True, timeout=120)
        time.sleep(2)
        out = subprocess.run([jcmd, str(self.proc.pid), 'GC.heap_info'], capture_output=True, text=True, timeout=120).stdout
        m = re.search(r'used (\d+)K', out)
        return round(int(m.group(1)) / 1024, 1) if m else None

    def stop(self):
        if not self.proc or self.proc.poll() is not None:
            return
        try:
            self.send('stop'); self.proc.wait(180)
        except (subprocess.TimeoutExpired, BrokenPipeError):
            self.proc.kill(); self.proc.wait()


class Window:
    """측정 구간: 1초마다 CPU·RSS, 5초마다 서버가 말하는 틱 시간(/mspt)."""

    def __init__(self, srv):
        self.srv, self.rss, self.ticks, self.halt = srv, [], [], threading.Event()
        self.end = None

    def cut(self):
        """지금까지만 잰다(뒤에 부르면 다시 정한다). 작업이 끝난 뒤의 한가한 시간이 평균에 섞이지 않게."""
        self.end = (time.monotonic(), self.srv.cpu_seconds(), len(self.rss))

    def __enter__(self):
        self.t0, self.cpu0, self.from_line = time.monotonic(), self.srv.cpu_seconds(), self.srv.mark()
        self.thread = threading.Thread(target=self._poll, daemon=True); self.thread.start()
        return self

    def _poll(self):
        n = 0
        while not self.halt.wait(1.0):
            try:
                self.rss.append(self.srv.rss_mb())
                n += 1
                if n % 5 == 0:
                    self.srv.send('mspt')
            except (OSError, ValueError):
                return

    def __exit__(self, *exc):
        self.halt.set(); self.thread.join()
        if self.end:
            t, cpu, n = self.end
            self.seconds, self.cpu, self.rss = t - self.t0, cpu - self.cpu0, self.rss[:n]
            return
        self.seconds = time.monotonic() - self.t0
        try:
            self.cpu = self.srv.cpu_seconds() - self.cpu0
        except OSError:
            self.cpu = None

    def metrics(self):
        with self.srv.cond:
            lines = [l for _, l in self.srv.lines[self.from_line:]]
        avg, mx = [], []
        for line in lines:      # Paper·Purpur "◴ 평균/최소/최대, …", Furnace "minecraft:overworld region: 평균/최소/최대, …" 의 첫 창(5초)
            m = re.search(r'(?:◴|minecraft:overworld region:)\s*([0-9.]+)/([0-9.]+)/([0-9.]+)', line)
            if m:
                avg.append(float(m.group(1))); mx.append(float(m.group(3)))
        return {'seconds': round(self.seconds, 1), 'cpu_s': None if self.cpu is None else round(self.cpu, 1),
                'cpu_pct': None if self.cpu is None else round(100 * self.cpu / self.seconds, 1),
                'rss_peak_mb': round(max(self.rss), 0) if self.rss else None,
                'mspt_avg': round(sum(avg) / len(avg), 2) if avg else None, 'mspt_max': max(mx) if mx else None}


# ------------------------------------------------------------------ 봇

class Bots:
    def __init__(self, args, rundir, count, **cfg):
        procs = max(1, min(len(cpu_list(args.bot_cpus)), (count + 29) // 30))
        self.parts, offset = [], 0
        for i in range(procs):
            n = count // procs + (1 if i < count % procs else 0)
            conf = dict(cfg, version=MC, port=PORT, count=n, offset=offset, total=count, joinMs=cfg.get('joinMs', 100) * procs)
            offset += n
            errlog = open(rundir / f'bots-{i}.log', 'wb')
            p = subprocess.Popen(['taskset', '-c', args.bot_cpus, 'node', str(HERE / 'bots.js'), json.dumps(conf)], stdin=subprocess.PIPE,
                                 stdout=subprocess.PIPE, stderr=errlog, env=dict(os.environ, BOT_MODULES=str(BOT_DIR / 'node_modules')))
            q = queue.Queue()
            threading.Thread(target=lambda p=p, q=q: [q.put(l.decode('utf-8', 'replace')) for l in p.stdout], daemon=True).start()
            self.parts.append((p, q))
        self.wait('SPAWNED', 180 + count)

    def send(self, command):
        for p, _ in self.parts:
            p.stdin.write((command + '\n').encode()); p.stdin.flush()

    def wait(self, prefix, timeout):
        out = []
        for p, q in self.parts:
            end = time.monotonic() + timeout
            while True:
                try:
                    line = q.get(timeout=0.5)
                except queue.Empty:
                    if p.poll() is not None or time.monotonic() > end:
                        raise RuntimeError(f'봇 프로세스가 {prefix} 를 내지 않음')
                    continue
                if line.startswith(prefix):
                    out.append(line[len(prefix):].strip()); break
        return out

    def report(self):
        self.send('report')
        rs = [json.loads(x) for x in self.wait('RESULT', 120)]
        out = {'hash': {}}
        for r in rs:
            for k, v in r.items():
                if k == 'hash':
                    out['hash'].update(v)
                elif isinstance(v, list):
                    out.setdefault(k, []).extend(v)
                elif k in ('elapsed', 'botCpuPct', 'loopLagP99'):
                    out[k] = max(out.get(k) or 0, v or 0)
                else:
                    out[k] = out.get(k, 0) + v
        return out

    def close(self):
        for p, _ in self.parts:
            try:
                p.stdin.write(b'quit\n'); p.stdin.flush(); p.wait(20)
            except (subprocess.TimeoutExpired, BrokenPipeError, OSError):
                p.kill()


def cpu_list(spec):
    out = []
    for part in spec.split(','):
        a, _, b = part.partition('-')
        out.extend(range(int(a), int(b or a) + 1))
    return out


def q(values, p):
    s = sorted(v for v in values if v is not None)
    return round(s[min(len(s) - 1, int(p * len(s)))], 1) if s else None


def bot_metrics(r):
    """봇 보고를 표에 쓸 숫자로."""
    return {'ack_p50': q(r.get('acks', []), 0.5), 'ack_p99': q(r.get('acks', []), 0.99), 'ack_max': q(r.get('acks', []), 1.0),
            'bots_alive': r.get('alive'), 'bot_cpu_pct': r.get('botCpuPct'), 'bot_lag_p99': r.get('loopLagP99')}


# ------------------------------------------------------------------ 설정

def server_properties(server, world, view, extra):
    p = {'online-mode': 'false', 'enforce-secure-profile': 'false', 'server-port': str(PORT), 'level-seed': str(SEED), 'spawn-protection': '0',
         'max-players': '400', 'view-distance': str(view), 'simulation-distance': '10', 'allow-flight': 'true', 'sync-chunk-writes': 'false',
         'network-compression-threshold': '256', 'region-file-compression': 'deflate', 'max-tick-time': '-1', 'difficulty': 'easy',
         'function-permission-level': '2', 'rate-limit': '0', 'pause-when-empty-seconds': '-1'}   # 마지막 것은 1.21.2 부터: 비면 틱이 멈춰 봇 없는 장면을 못 잰다
    if world == 'flat':
        p['level-type'] = 'minecraft\\:flat'; p['generate-structures'] = 'false'
    p.update(extra or {})
    return ''.join(f'{k}={v}\n' for k, v in p.items())


def patch(path, pattern, repl):
    text = path.read_text()
    new, n = re.subn(pattern, repl, text, count=1, flags=re.M)
    if not n:
        raise RuntimeError(f'{path.name} 에서 {pattern} 를 못 찾음')
    path.write_text(new)


def align_configs(server, rundir, args):
    """세 서버가 같은 일을 하게: Paper 계열의 속도 제한·TNT 제한·접속 간격 제한을 끈다(Furnace·바닐라에는 없다)."""
    if jar_kind(server) == 'furnace':
        return
    g = rundir / 'config' / 'paper-global.yml'
    patch(g, r'(player-max-chunk-load-rate:).*$', r'\1 -1.0')
    patch(g, r'(player-max-chunk-send-rate:).*$', r'\1 -1.0')
    if re.search(r'^spark:', g.read_text(), re.M):   # 1.20.1 빌드에는 spark 가 안 실려 있다
        patch(g, r'(spark:\n\s+enable-immediately: false\n\s+enabled:) true', r'\1 false')
    if server == 'paper-tuned':
        patch(g, r'(^\s+worker-threads:).*$', r'\1 ' + str(len(cpu_list(args.server_cpus))))
    patch(rundir / 'spigot.yml', r'(max-tnt-per-tick:).*$', r'\1 0')
    patch(rundir / 'spigot.yml', r'(timeout-time:).*$', r'\1 600')
    patch(rundir / 'bukkit.yml', r'(connection-throttle:).*$', r'\1 -1')


WORLDS = ('world', 'world_nether', 'world_the_end')


def make_run(args, server, name, world='new', view=10, datapack=None, extra=None):
    """실행 폴더 하나: 첫 기동을 마친 서버 틀을 베끼고(내려받은 것은 연결), 설정과 월드를 놓는다."""
    work = args.work
    tmpl, rundir = work / 'templates' / jar_kind(server), work / 'runs' / name
    shutil.rmtree(rundir, ignore_errors=True)
    rundir.mkdir(parents=True)
    for item in tmpl.iterdir():
        if item.name in WORLDS or item.name in ('logs', 'console.log', 'gc.log'):
            continue
        dst = rundir / item.name
        if item.name in ('cache', 'libraries', 'versions', 'server.jar'):
            dst.symlink_to(item.resolve())
        elif item.is_dir():
            shutil.copytree(item, dst, symlinks=True)
        else:
            shutil.copy2(item, dst)
    (rundir / 'eula.txt').write_text('eula=true\n')
    (rundir / 'server.properties').write_text(server_properties(server, world, view, extra))
    align_configs(server, rundir, args)
    if world == 'master':
        for w in WORLDS:
            if (work / 'master' / w).exists():
                shutil.copytree(work / 'master' / w, rundir / w, ignore=shutil.ignore_patterns('session.lock', 'uid.dat'))
    if datapack:
        dp = rundir / 'world' / 'datapacks' / 'bench'
        (dp / 'data' / 'bench' / 'functions').mkdir(parents=True)
        (dp / 'pack.mcmeta').write_text('{"pack":{"pack_format":%s,"description":"bench"}}' % PACK_FORMAT)
        for fname, lines in datapack.items():
            (dp / 'data' / 'bench' / 'functions' / f'{fname}.mcfunction').write_text('\n'.join(lines) + '\n')
    return rundir


def common_rules(srv):
    for c in ('gamerule sendCommandFeedback true', 'gamerule doDaylightCycle false', 'gamerule doWeatherCycle false', 'weather clear 1000000', 'time set noon'):
        srv.send(c)
    srv.sync()


# ------------------------------------------------------------------ 장면

class Ctx:
    def __init__(self, args, server, rundir_name):
        self.args, self.server, self.name = args, server, rundir_name
        self.srv, self.bots, self.files = None, [], {}

    def n(self, x, least=1):
        return max(least, int(round(x * self.args.scale)))

    def secs(self, x, least=10):
        return max(least, x * self.args.scale)

    def start(self, **kw):
        rundir = make_run(self.args, self.server, self.name, **kw)
        self.srv = Server(self.args, self.server, rundir)
        self.srv.start()
        return self.srv

    def join(self, count, **cfg):
        b = Bots(self.args, self.srv.dir, count, **cfg)
        self.bots.append(b)
        return b

    def all_full(self, count, timeout):
        """봇 전원이 시야를 다 받을 때까지."""
        b, end = self.bots[-1], time.monotonic() + timeout
        while True:
            r = b.report()
            got = sum(1 for v in r.get('joinMs', []) if v is not None)
            if got >= count or time.monotonic() > end:
                return r
            time.sleep(2)

    def cut(self):
        self.window.cut()
        self.cut_report = self.bot.report()

    def close(self):
        for b in self.bots:
            b.close()
        if self.srv:
            self.srv.stop()


def scene_boot(c, world):
    srv = c.start(world=world)
    out = {'boot_s': round(srv.boot_seconds, 2)}
    if world == 'master':
        time.sleep(c.secs(30, 5))
        with Window(srv) as w:
            time.sleep(c.secs(30, 5))
        m = w.metrics()
        out.update(idle_cpu_pct=m['cpu_pct'], rss_peak_mb=m['rss_peak_mb'], live_heap_mb=srv.live_heap_mb())
    return out


def join_metrics(r, count):
    done = [v / 1000 for v in r.get('joinMs', []) if v is not None]
    return {'view_full_bots': len(done), 'view_full_p50_s': q(done, 0.5), 'view_full_max_s': q(done, 1.0) if len(done) >= count else None}


def scene_join(c):
    srv = c.start(world='master'); common_rules(srv)
    n = c.n(60)
    with Window(srv) as w:
        c.join(n, joinMs=20)
        r = c.all_full(n, 240)
    m = w.metrics()
    return dict(join_metrics(r, n), cpu_s=m['cpu_s'], rss_peak_mb=m['rss_peak_mb'], mspt_max=m['mspt_max'], live_heap_mb=srv.live_heap_mb())


def scene_explore(c, world, secs, spread=False):
    srv = c.start(world=world); common_rules(srv)
    n = c.n(60)
    b = c.join(n, mode='walk')
    srv.send('gamemode creative @a')
    if spread:
        time.sleep(3)
        spots = [(int(30000 * (2 * 3.141592653589793 * i / n) / 6.283) - 15000, ((i % 2) * 2 - 1) * 3000) for i in range(n)]
        # 도착할 청크를 먼저 올려 둔다. 안 올라온 곳에 60명을 한꺼번에 보내면 Paper 는 주 스레드가 한 명씩 청크를 기다리며
        # 수 분 멈춰, 재는 구간에 청크를 하나도 못 보낸다(2026-12-24 1·2회차).
        for x, z in spots:
            srv.run(f'forceload add {x} {z}', r'Marked|No chunks', 900)
        for i, (x, z) in enumerate(spots):
            srv.send(f'tp b{i} {x} 150 {z}')
        srv.sync()
        time.sleep(3)
        b.send('reset')             # 시야를 다 받았는지는 옮긴 자리에서 다시 본다
        srv.send('forceload remove all')
    t0 = time.monotonic()
    c.all_full(n, 300)
    warm = time.monotonic() - t0
    dur = c.secs(secs, 15)
    with Window(srv) as w:
        b.send('measure'); time.sleep(dur)
        r = b.report()
    m = w.metrics()
    out = dict(bot_metrics(r), warmup_s=round(warm, 1), chunks_per_s=round(r['chunks'] / r['elapsed'], 1),
               view_fill_pct=round(100 * sum(r['fill']) / len(r['fill']), 1), view_fill_min_pct=round(100 * min(r['fill']), 1),
               walked_pct=round(100 * sum(r['dist']) / len(r['dist']) / (5.6 * r['elapsed']), 1),
               stall_pct=round(100 * sum(r['stall']) / len(r['stall']), 1), corrections=r['corrections'])
    out.update({k: m[k] for k in ('cpu_pct', 'cpu_s', 'rss_peak_mb', 'mspt_avg', 'mspt_max')})
    out['live_heap_mb'] = srv.live_heap_mb()
    if world == 'new':
        out['save_flush_s'] = round(srv.run('save-all flush', r'Saved the game', 600)[0], 2)
    c.files['chunk-hash.json'] = r['hash']
    return out


def scene_view32(c, world):
    srv = c.start(world=world, view=32); common_rules(srv)
    with Window(srv) as w:
        c.join(1, viewDistance=32)
        r = c.all_full(1, 900)
    m = w.metrics()
    done = [v / 1000 for v in r.get('joinMs', []) if v is not None]
    c.files['chunk-hash.json'] = r['hash']
    return {'view_full_p50_s': q(done, 0.5), 'chunks_got': len(r['hash']), 'cpu_s': m['cpu_s'], 'rss_peak_mb': m['rss_peak_mb'], 'live_heap_mb': srv.live_heap_mb()}


def flat_stage(c, bots, pos=(0, 20, 0), datapack=None, box=64, **cfg):
    """평지 장면 공통: 가운데를 붙잡아 두고 봇들을 세운다."""
    srv = c.start(world='flat', datapack=datapack); common_rules(srv)
    for rule in ('doMobSpawning false', 'maxEntityCramming 0', 'commandModificationBlockLimit 4000000', 'maxCommandChainLength 1000000'):
        srv.send('gamerule ' + rule)
    srv.run(f'forceload add {-box} {-box} {box - 1} {box - 1}', r'Marked|force loaded', 600)
    b = c.join(bots, **cfg)
    srv.send('gamemode creative @a')
    time.sleep(2)
    srv.send(f'tp @a {pos[0]} {pos[1]} {pos[2]}')
    time.sleep(c.secs(10, 5))
    return srv, b


def measured(c, srv, b, secs, during=None):
    """봇 반응 시간 + 서버 CPU·틱 시간. during 이 있으면 그것이 끝날 때까지, 없으면 secs 초.
    during 이 c.cut() 을 부르면 마지막으로 부른 때까지만 잰다."""
    c.cut_report = None
    with Window(srv) as w:
        c.window, c.bot = w, b
        b.send('measure')
        t0 = time.monotonic()
        extra = during() if during else time.sleep(c.secs(secs))
        took = (w.end[0] if w.end else time.monotonic()) - t0
        time.sleep(1)
        r = c.cut_report or b.report()
    out = bot_metrics(r)
    out.update(w.metrics())
    out['block_updates_per_s'] = round(r['blockUpdates'] / max(1, r['elapsed']), 1)
    if during:
        out['took_s'] = round(took, 2)
    return out, extra


def count_replace(srv, box, block, to='minecraft:structure_void'):
    """box 안의 block 수(다른 블록으로 바꾸며 센다)."""
    _, m = srv.run(f'fill {box} {to} replace {block}', r'Successfully filled (\d+)|No blocks were filled', 600)
    return int(m.group(1) or 0)


def count_entities(srv, type_):
    _, m = srv.run(f'execute if entity @e[type={type_}]', r'Test passed, count: (\d+)|Test (failed)', 600)
    return int(m.group(1) or 0)


FILLED = r'Successfully filled (\d+)|No blocks were filled|[Tt]oo many blocks'


def scene_fill(c):
    half = 32 if c.args.scale < 1 else 64
    srv, b = flat_stage(c, c.n(10))
    box = f'{-half} -60 {-half} {half - 1} 3 {half - 1}'
    times = {}

    def work():
        for key, cmd in (('fill_stone_s', f'fill {box} minecraft:stone'), ('fill_replace_s', f'fill {box} minecraft:glass replace minecraft:stone'),
                         ('fill_air_s', f'fill {box} minecraft:air')):
            t0 = time.monotonic()
            _, m = srv.run(cmd, FILLED, 900)
            srv.sync()                          # 명령이 끝나고 서버가 다시 응답할 때까지를 잰다
            times[key] = round(time.monotonic() - t0, 2)
            times[key[:-2] + '_blocks'] = int(m.group(1) or 0)
            time.sleep(3)
    out, _ = measured(c, srv, b, 0, work)
    return dict(out, **times)


def scene_clone(c):
    half = 32 if c.args.scale < 1 else 64
    srv, b = flat_stage(c, c.n(10))
    srv.run(f'fill {-half} -60 {-half} {half - 1} -29 {half - 1} minecraft:stone', FILLED, 900); srv.sync()
    time.sleep(5)
    res = {}

    def work():
        t0 = time.monotonic()
        _, m = srv.run(f'clone {-half} -60 {-half} {half - 1} -29 {half - 1} {-half} -28 {-half}', r'Successfully cloned (\d+)|[Tt]oo many', 900)
        srv.sync()
        res.update(clone_s=round(time.monotonic() - t0, 2), clone_blocks=int(m.group(1) or 0))
    out, _ = measured(c, srv, b, 0, work)
    return dict(out, **res)


def setblock_lines(count):
    kinds = ('stone', 'gold_block', 'glass', 'oak_planks')
    return [f'setblock {i % 64 - 32} {-60 + (i // 4096)} {(i // 64) % 64 - 32} minecraft:{kinds[(i + i // 64) % 4]}' for i in range(count)]


def scene_function(c):
    count = c.n(100000, 2000)
    srv, b = flat_stage(c, c.n(10), datapack={'setblocks': setblock_lines(count)})
    res = {}

    def work():
        t0 = time.monotonic()
        _, m = srv.run('function bench:setblocks', r'(?:Executed|Running) (?:(\d+) command|function)|Unknown function', 900)
        srv.sync()
        res.update(function_s=round(time.monotonic() - t0, 2))
    out, _ = measured(c, srv, b, 0, work)
    res['function_blocks_ok'] = sum(count_replace(srv, f'-32 {y} -32 31 {y} 31', f'minecraft:{k}')
                                    for y in range(-60, -60 + (count - 1) // 4096 + 1) for k in ('stone', 'gold_block', 'glass', 'oak_planks'))
    res['function_commands'] = count
    return dict(out, **res)


# 폭발에 튕긴 TNT 몇십 개는 틱이 돌지 않는 청크(붙잡아 둔 땅과 봇 시뮬레이션 거리 밖)에 떨어져 도화선이 멈춘다.
# 그래서 0개를 기다리지 않고, 개수가 이만큼(초와 게임 틱 둘 다) 그대로면 끝난 것으로 본다. 도화선은 길어야 80틱이다.
TNT_QUIET_S, TNT_QUIET_TICKS = 15, 200


def scene_tnt(c, side):
    if c.args.scale < 1:
        side = 8
    srv, b = flat_stage(c, c.n(5), pos=(70, -55, 70), box=96)
    h = side // 2
    for y in range(0, side, 16):
        srv.run(f'fill {-h} {-60 + y} {-h} {side - h - 1} {-60 + min(y + 16, side) - 1} {side - h - 1} minecraft:tnt', FILLED, 900)
    srv.sync(); time.sleep(5)
    seen = []

    def gametime():
        return int(srv.sync()[1].group(1))

    def work():
        srv.send(f'summon minecraft:tnt 0.5 {-60 + side} 0.5 {{Fuse:10}}')
        end, last, changed_t, changed_g = time.monotonic() + 1200, None, 0, 0
        while time.monotonic() < end:
            time.sleep(0.5)
            n, g, now = count_entities(srv, 'minecraft:tnt'), gametime(), time.monotonic()
            seen.append(n)
            if n != last:           # 여기까지만 잰다(걸린 시간·틱·CPU·클릭 반응)
                last, changed_t, changed_g = n, now, g
                c.cut()
            elif now - changed_t >= TNT_QUIET_S and g - changed_g >= TNT_QUIET_TICKS:
                break
    out, _ = measured(c, srv, b, 0, work)
    time.sleep(3)
    out['tnt_left'] = count_entities(srv, 'minecraft:tnt')
    out['tnt_blocks'] = side ** 3
    out['max_primed'] = max(seen or [0])
    out['crater_blocks'] = count_replace(srv, '-40 -63 -40 39 -61 39', 'minecraft:air')
    return out


# 틱 시간이 핵심인 장면은 차린 뒤 이만큼 돌리고 잰다. 켠 직후에는 JIT 컴파일이 섞인다(130초쯤 가라앉음).
# 한 번 하고 끝나는 장면(채우기·TNT 등)은 가만히 기다려도 그 작업 코드가 데워지지 않고, 이동 장면은 만든 땅을 벗어나게 돼 넣지 않는다.
TICK_WARMUP = 120
WARMED = ('mobs', 'villagers', 'redstone', 'hoppers', 'items', 'crowd')


def warm_up(c):
    time.sleep(c.secs(TICK_WARMUP, 5))


def scene_entities(c, kinds, night=False):
    """kinds: [(종류, 수, NBT)] — 96x96 울타리 안에 고루 소환."""
    rnd, lines = random.Random(7), []
    for kind, count, nbt in kinds:
        for _ in range(c.n(count, 20)):
            lines.append(f'summon minecraft:{kind} {rnd.uniform(-46, 46):.2f} -60 {rnd.uniform(-46, 46):.2f} {nbt}')
    srv, b = flat_stage(c, c.n(10), pos=(0, -50, 0), datapack={'spawn': lines})
    if night:
        srv.send('time set midnight')
    for side in ('-48 -60 -48 47 -58 -48', '-48 -60 47 47 -58 47', '-48 -60 -48 -48 -58 47', '47 -60 -48 47 -58 47'):
        srv.run(f'fill {side} minecraft:glass', FILLED)
    srv.run('function bench:spawn', r'Executed|Running', 900); srv.sync()
    warm_up(c)
    out, _ = measured(c, srv, b, 60)
    out['entities_after'] = sum(count_entities(srv, f'minecraft:{k}') for k, _, _ in kinds)
    out['entities_summoned'] = len(lines)
    return out


def scene_redstone(c):
    lines, total = [], c.n(2048, 64)
    for i in range(total):
        x, z = -64 + (i % 32) * 4, -64 + (i // 32) * 2
        lines += [f'setblock {x} -60 {z} minecraft:redstone_lamp', f'setblock {x + 3} -60 {z} minecraft:redstone_lamp',
                  f'setblock {x + 1} -60 {z} minecraft:observer[facing=east]', f'setblock {x + 2} -60 {z} minecraft:observer[facing=west]']
    srv, b = flat_stage(c, c.n(10), pos=(0, -45, 0), datapack={'redstone': lines})
    srv.run('function bench:redstone', r'Executed|Running', 900); srv.sync()
    warm_up(c)
    out, _ = measured(c, srv, b, 60)
    out['clocks'] = total
    return out


def scene_hoppers(c):
    lines, rings = [], c.n(1024, 32)
    for i in range(rings):
        x, z = -48 + (i % 32) * 3, -48 + (i // 32) * 3
        lines += [f'setblock {x + 1} -60 {z} minecraft:hopper[facing=south]', f'setblock {x + 1} -60 {z + 1} minecraft:hopper[facing=west]',
                  f'setblock {x} -60 {z + 1} minecraft:hopper[facing=north]',
                  f'setblock {x} -60 {z} minecraft:hopper[facing=east]{{Items:[{{Slot:0b,id:"minecraft:cobblestone",Count:64b}}]}}']
    srv, b = flat_stage(c, c.n(10), pos=(0, -45, 0), datapack={'hoppers': lines})
    srv.run('function bench:hoppers', r'Executed|Running', 900); srv.sync()
    warm_up(c)
    out, _ = measured(c, srv, b, 60)
    out['hoppers'] = rings * 4
    return out


def scene_water(c):
    half = 16 if c.args.scale < 1 else 48
    srv, b = flat_stage(c, c.n(10), pos=(0, -10, 0))

    def work():
        srv.run(f'fill {-half} -40 {-half} {half - 1} -40 {half - 1} minecraft:water', FILLED, 900)
        time.sleep(c.secs(40))
    out, _ = measured(c, srv, b, 0, work)
    del out['took_s']
    out['water_on_floor'] = count_replace(srv, f'{-half} -60 {-half} {half - 1} -60 {half - 1}', 'minecraft:water')
    return out


def scene_sand(c):
    half, h = (8, 4) if c.args.scale < 1 else (24, 16)
    srv, b = flat_stage(c, c.n(10), pos=(half + 20, -40, 0), light=True)

    def work():
        srv.run(f'fill {-half} 0 {-half} {half - 1} {h - 1} {half - 1} minecraft:sand', FILLED, 900)
        end, zero = time.monotonic() + 900, 0
        while time.monotonic() < end and zero < 2:
            time.sleep(1)
            zero = zero + 1 if count_entities(srv, 'minecraft:falling_block') == 0 else 0
    out, _ = measured(c, srv, b, 0, work)
    out['sand_placed'] = (2 * half) * (2 * half) * h
    out['sand_landed'] = count_replace(srv, f'{-half} -60 {-half} {half - 1} {-60 + h - 1} {half - 1}', 'minecraft:sand')
    return out


def scene_items(c):
    count = c.n(20000, 200)
    lines = [f'summon minecraft:item {i % 142 - 71 + 0.5} -60 {i // 142 - 71 + 0.5} {{Item:{{id:"minecraft:{("cobblestone", "dirt", "oak_log", "sand")[(i % 2) + 2 * ((i // 142) % 2)]}",Count:1b}},Age:0}}'
             for i in range(count)]
    srv, b = flat_stage(c, c.n(10), pos=(0, -30, 0), datapack={'items': lines}, box=80)
    srv.run('function bench:items', r'Executed|Running', 900); srv.sync()
    warm_up(c)
    out, _ = measured(c, srv, b, 60)
    out['entities_after'] = count_entities(srv, 'minecraft:item')
    out['entities_summoned'] = count
    return out


def scene_crowd(c):
    srv = c.start(world='master'); common_rules(srv)
    n = c.n(200)
    b = c.join(n, joinMs=50)
    srv.send('gamemode creative @a')
    r = c.all_full(n, 600)
    warm_up(c)
    out, _ = measured(c, srv, b, 60)
    out.update(join_metrics(r, n))
    out['live_heap_mb'] = srv.live_heap_mb()
    return out


CHUNKY = ['furnace', 'paper', 'purpur', 'paper-tuned']
PLAIN = ['furnace', 'paper', 'purpur']
# 이름: (한글 제목, 서버들, 함수)
SCENES = {
    'newboot': ('새 월드로 켜지는 시간', PLAIN, lambda c: scene_boot(c, 'new')),
    'boot': ('기존 월드로 켜지는 시간·유휴 메모리', PLAIN, lambda c: scene_boot(c, 'master')),
    'join60': ('60명이 한꺼번에 접속(미리 만든 땅, 시야 10)', CHUNKY, scene_join),
    'explore60': ('60명이 각자 다른 방향으로 새 땅 탐험', CHUNKY, lambda c: scene_explore(c, 'new', 90)),
    'spread60': ('60명이 멀리 흩어져 새 땅 탐험', CHUNKY, lambda c: scene_explore(c, 'new', 60, spread=True)),
    'explore60pre': ('60명이 각자 다른 방향으로 만든 땅 이동', CHUNKY, lambda c: scene_explore(c, 'master', 60)),
    'gen32': ('새 땅 청크 3천여 개 만들어 받기(시야 32, 1명)', CHUNKY, lambda c: scene_view32(c, 'new')),
    'load32': ('만든 땅 청크 3천여 개 읽어 받기(시야 32, 1명)', CHUNKY, lambda c: scene_view32(c, 'master')),
    'fill': ('블록 100만 개 채우기·바꾸기·지우기', PLAIN, scene_fill),
    'clone': ('블록 52만 개 복제', PLAIN, scene_clone),
    'setblock': ('setblock 10만 줄 함수', PLAIN, scene_function),
    'tnt24': ('TNT 13,824개 연쇄 폭발', PLAIN, lambda c: scene_tnt(c, 24)),
    'tnt40': ('TNT 64,000개 연쇄 폭발', PLAIN, lambda c: scene_tnt(c, 40)),
    'mobs': ('좀비 2,000 + 소 1,000', PLAIN, lambda c: scene_entities(c, [('zombie', 2000, '{PersistenceRequired:1b}'), ('cow', 1000, '')], night=True)),
    'villagers': ('주민 800', PLAIN, lambda c: scene_entities(c, [('villager', 800, '')])),
    'redstone': ('옵저버 시계 2,048개 + 램프', PLAIN, scene_redstone),
    'hoppers': ('호퍼 4,096개가 아이템 돌리기', PLAIN, scene_hoppers),
    'water': ('물 9,216칸 쏟기', PLAIN, scene_water),
    'sand': ('모래 36,864개 떨어지기', PLAIN, scene_sand),
    'items': ('바닥 아이템 20,000개', PLAIN, scene_items),
    'crowd': ('200명 접속해 서 있기', PLAIN, scene_crowd),
}


# 재는 법이 바뀐 장면의 판 번호. 예전 판의 결과는 건너뛰지 않고 다시 재며 보고서에서도 뺀다.
SCENE_VERSION = {'tnt24': 2, 'tnt40': 2, 'spread60': 2, 'sand': 2}
# 잠깐 몰리는 장면. /mspt 는 최근 100틱(5초) 창이라 앞뒤의 한가한 틱이 섞이므로 평균은 싣지 않는다(최악·걸린 시간·클릭 반응을 본다).
# gametime 도 Furnace 는 region 틱과 따로 가므로 '걸린 틱'은 서버끼리 견줄 수 없다.
BURST = ('fill', 'clone', 'setblock', 'tnt24', 'tnt40', 'sand')
# 봇 이벤트 루프가 이만큼(ms, p99) 밀리면 클릭 반응에 봇이 밀린 시간이 섞인다. 그 장면은 클릭 반응을 싣지 않는다.
BOT_LAG_LIMIT = 500


def current(rec):
    return rec.get('v', 1) == SCENE_VERSION.get(rec['scene'], 1)


# ------------------------------------------------------------------ 명령

def cmd_setup(args):
    work = args.work
    (work / 'jars').mkdir(parents=True, exist_ok=True)
    for name, (url, algo, digest) in DOWNLOADS.items():
        dst = work / 'jars' / f'{name}.jar'
        if not dst.exists() or hashlib.new(algo, dst.read_bytes()).hexdigest() != digest:
            log(f'{name} 받는 중')
            req = urllib.request.Request(url, headers={'User-Agent': 'server-bench/1.0'})
            with urllib.request.urlopen(req, timeout=600) as r:
                dst.write_bytes(r.read())
            if hashlib.new(algo, dst.read_bytes()).hexdigest() != digest:
                raise SystemExit(f'{name} 체크섬 불일치')
    if args.furnace_jar:
        shutil.copy2(args.furnace_jar, work / 'jars' / 'furnace.jar')
    if not (BOT_DIR / 'node_modules').exists():
        subprocess.run(['npm', 'install', '--no-audit', '--no-fund'], cwd=BOT_DIR, check=True)
    for kind in ('furnace', 'paper', 'purpur'):     # 첫 기동: 바닐라 jar 내려받기·변환·설정 파일 만들기
        if not (work / 'jars' / f'{kind}.jar').exists():   # --furnace-jar 없이 준비하면 Paper·Purpur 만
            continue
        tmpl = work / 'templates' / kind
        shutil.rmtree(tmpl, ignore_errors=True); tmpl.mkdir(parents=True)
        shutil.copy2(work / 'jars' / f'{kind}.jar', tmpl / 'server.jar')
        (tmpl / 'eula.txt').write_text('eula=true\n')
        (tmpl / 'server.properties').write_text(server_properties(kind, 'flat', 4, None))
        if kind != 'furnace':
            (tmpl / 'plugins' / 'bStats').mkdir(parents=True)
            (tmpl / 'plugins' / 'bStats' / 'config.yml').write_text('enabled: false\nserverUuid: 00000000-0000-0000-0000-000000000000\n')
        log(f'{kind} 첫 기동')
        srv = Server(args, kind, tmpl)
        try:
            srv.start(900)
        finally:
            srv.stop()
    make_master(args)
    log('준비 끝')


def make_master(args):
    """기준 월드: Paper 로 (0,0) 둘레를 미리 만든다. 모든 서버가 이 월드의 사본으로 시작한다."""
    r = max(12, int(round(MASTER_RADIUS * min(1.0, args.scale))))
    rundir = make_run(args, 'paper-tuned', 'master-gen')
    srv = Server(args, 'paper-tuned', rundir)
    srv.start()
    try:
        common_rules(srv)
        for cx in range(-r, r, 16):
            for cz in range(-r, r, 16):
                x1, z1 = cx * 16, cz * 16
                srv.run(f'forceload add {x1} {z1} {min(cx + 16, r) * 16 - 1} {min(cz + 16, r) * 16 - 1}', r'Marked', 900)
                srv.sync(900)
                srv.send('forceload remove all')
        srv.run('save-all flush', r'Saved the game', 900)
    finally:
        srv.stop()
    shutil.rmtree(args.work / 'master', ignore_errors=True)
    for w in WORLDS:
        if (rundir / w).exists():
            shutil.move(rundir / w, args.work / 'master' / w)
    log(f'기준 월드: 반지름 {r} 청크')


def environment(args):
    def out(cmd):
        p = subprocess.run(cmd, capture_output=True, text=True)
        return (p.stdout + p.stderr).strip()
    cpu = next((l.split(':', 1)[1].strip() for l in open('/proc/cpuinfo') if l.startswith('model name')), '?')
    mem = next((l.split()[1] for l in open('/proc/meminfo') if l.startswith('MemTotal')), '0')
    return {'cpu': cpu, 'cores': os.cpu_count(), 'mem_gb': round(int(mem) / 1048576, 1), 'os': platform.platform(),
            'java': out(['java', '-version']).splitlines()[-1], 'node': out(['node', '-v']), 'heap': args.heap,
            'server_cpus': args.server_cpus, 'bot_cpus': args.bot_cpus, 'scale': args.scale,
            'furnace_commit': args.furnace_commit or out(['git', '-C', str(HERE), 'rev-parse', '--short', 'HEAD'])}


def cpu_busy(seconds=3):
    """지금 기계 전체 CPU 사용률(%). 부하 평균은 앞 판의 여파가 몇 분 남아 쓰지 않는다."""
    def read():
        with open('/proc/stat') as f:
            v = [int(x) for x in f.readline().split()[1:9]]
        return sum(v), v[3] + v[4]
    t0, i0 = read(); time.sleep(seconds); t1, i1 = read()
    return 100 * (1 - (i1 - i0) / max(1, t1 - t0))


def wait_idle(limit):
    """CPU 사용률이 limit 아래가 될 때까지(최대 5분) 기다리고 마지막 값을 돌려준다."""
    end = time.monotonic() + 300
    busy = cpu_busy()
    while busy > limit and time.monotonic() < end:
        time.sleep(7); busy = cpu_busy()
    return round(busy, 1)


def cmd_bench(args):
    work = args.work
    results = work / 'results.jsonl'
    done = set()
    if results.exists():
        for line in results.read_text().splitlines():
            r = json.loads(line)
            if r['ok'] and current(r):
                done.add((r['scene'], r['server'], r['rep']))
    names = args.scenes.split(',') if args.scenes else list(SCENES)
    unknown = [n for n in names if n not in SCENES]
    if unknown:
        raise SystemExit(f'모르는 장면: {unknown} (있는 것: {", ".join(SCENES)})')
    (work / 'environment.json').write_text(json.dumps(environment(args), ensure_ascii=False, indent=1))
    for rep in range(args.reps):            # 되풀이를 바깥에: 도중에 끊겨도 모든 장면이 같은 횟수씩 남는다
        for scene in names:
            title, servers, fn = SCENES[scene]
            servers = [s for s in servers if not args.servers or s in args.servers.split(',')]
            order = servers[rep % len(servers):] + servers[:rep % len(servers)]
            for pos, server in enumerate(order):
                if (scene, server, rep) in done:
                    continue
                busy = wait_idle(args.max_busy)
                c = Ctx(args, server, f'{scene}-{server}-{rep}')
                log(f'[{rep + 1}/{args.reps}] {title} — {server} (시작 전 CPU {busy}%)')
                rec = {'scene': scene, 'v': SCENE_VERSION.get(scene, 1), 'server': server, 'rep': rep, 'pos': pos, 'busy_pct': busy, 'at': time.strftime('%Y-%m-%dT%H:%M:%S')}
                t0 = time.monotonic()
                try:
                    rec.update(ok=True, metrics=fn(c))
                except Exception as e:      # 한 판이 실패해도 다음 판을 잰다. 실패도 결과에 남긴다.
                    rec.update(ok=False, error=f'{type(e).__name__}: {e}')
                    traceback.print_exc()
                finally:
                    c.close()
                for fname, data in c.files.items():
                    (work / 'runs' / c.name / fname).write_text(json.dumps(data))
                rec['wall_s'] = round(time.monotonic() - t0, 1)
                for w in WORLDS:            # 월드 사본은 지워 디스크를 아낀다(로그는 남긴다)
                    shutil.rmtree(work / 'runs' / c.name / w, ignore_errors=True)
                with results.open('a') as f:
                    f.write(json.dumps(rec, ensure_ascii=False) + '\n')
                log('  ' + (json.dumps(rec['metrics'], ensure_ascii=False) if rec['ok'] else rec['error']))
    cmd_report(args)


METRIC = {
    'boot_s': '켜지는 시간(초)', 'idle_cpu_pct': '유휴 CPU(%)', 'live_heap_mb': '살아 있는 메모리(MB, GC 뒤)', 'rss_peak_mb': '프로세스 메모리 최고(MB)',
    'view_full_bots': '시야를 다 받은 인원', 'view_full_p50_s': '시야 다 받기 중앙값(초)', 'view_full_max_s': '마지막 사람까지(초)',
    'chunks_per_s': '받은 청크/초', 'chunks_got': '받은 청크 수', 'view_fill_pct': '이동 중 시야 채움(%)', 'view_fill_min_pct': '가장 못 받은 사람(%)',
    'walked_pct': '걸은 거리(목표의 %)', 'stall_pct': '땅이 없어 멈춘 시간(%)', 'warmup_s': '출발 전 시야 채우기(초, 300 에서 끊고 출발)', 'save_flush_s': '전부 저장(초)',
    'ack_p50': '클릭 반응 중앙값(ms)', 'ack_p99': '클릭 반응 느린 1%(ms)', 'ack_max': '클릭 반응 최악(ms)',
    'mspt_avg': '틱 시간 평균(ms, 서버 값)', 'mspt_max': '틱 시간 최악(ms, 서버 값)', 'cpu_pct': 'CPU 평균(%, 1코어=100)', 'cpu_s': '쓴 CPU 시간(초)',
    'took_s': '작업이 끝나기까지(초)', 'fill_stone_s': '채우기(초)', 'fill_replace_s': '바꾸기(초)', 'fill_air_s': '지우기(초)',
    'fill_stone_blocks': '채운 블록', 'fill_replace_blocks': '바꾼 블록', 'fill_air_blocks': '지운 블록', 'clone_s': '복제(초)', 'clone_blocks': '복제한 블록',
    'function_s': '함수 실행(초)', 'function_commands': '명령 수', 'function_blocks_ok': '놓인 블록', 'tnt_blocks': 'TNT 수', 'tnt_left': '남은 TNT(틱 안 도는 땅에 떨어진 것)',
    'max_primed': '동시에 날던 TNT 최대', 'crater_blocks': '부서진 바닥 블록', 'entities_summoned': '소환한 수', 'entities_after': '측정 뒤 남은 수',
    'block_updates_per_s': '봇이 받은 블록 변경/초', 'clocks': '시계 수', 'hoppers': '호퍼 수', 'water_on_floor': '바닥에 닿은 물 칸',
    'sand_placed': '놓은 모래', 'sand_landed': '내려앉은 모래', 'corrections': '서버가 되돌린 횟수', 'bots_alive': '끝까지 접속한 봇',
    'bot_cpu_pct': '봇 CPU(%, 가장 바쁜 프로세스)', 'bot_lag_p99': '봇 지연 느린 1%(ms)', 'seconds': '측정 구간(초)',
}


def med(vs):
    s = sorted(vs)
    n = len(s)
    return s[n // 2] if n % 2 else (s[n // 2 - 1] + s[n // 2]) / 2


def fmt(v):
    if isinstance(v, float) and not v.is_integer():
        return f'{v:,.2f}' if abs(v) < 10 else f'{v:,.1f}'
    return f'{int(v):,}'


def cmd_report(args):
    work = args.work
    rows = {}
    for line in (work / 'results.jsonl').read_text().splitlines():
        r = json.loads(line)
        if current(r):
            rows[(r['scene'], r['server'], r['rep'])] = r       # 다시 잰 판은 뒤의 것
    env = json.loads((work / 'environment.json').read_text())
    md = [f'# Furnace · Paper · Purpur {MC} 비교', '', '각 칸은 **중앙값 (최소~최대)** 이다. 실패한 판은 숫자에서 빼고 아래에 적는다.', '',
          '## 조건', ''] + [f'- {k}: {v}' for k, v in env.items()]
    md += [f'- 데우기: {", ".join(f"`{n}`" for n in WARMED)} 장면은 차린 뒤 {max(5, TICK_WARMUP * env["scale"]):g}초 돌리고 잰다(모든 서버 똑같이). '
           '나머지 장면은 데우지 않는다.',
           f'- TNT: 남은 개수가 {TNT_QUIET_S}초({TNT_QUIET_TICKS}틱) 넘게 그대로면 끝난 것으로 보고, 마지막으로 줄어든 때까지만 잰다. '
           '남은 TNT 는 튕겨서 틱이 돌지 않는 땅에 떨어진 것이다.',
           f'- {", ".join(f"`{n}`" for n in BURST)} 는 틱 시간 평균을 싣지 않는다. 서버의 5초 창에 앞뒤 한가한 틱이 섞이기 때문이다.', '']
    busy = [r for r in rows.values() if r.get('busy_pct', 0) > 10]
    md += [f'다른 일이 돌던 채(CPU 10% 넘게) 시작한 판: {len(busy)}/{len(rows)}' + (' — ' + ', '.join(f'{r["scene"]}·{LABEL[r["server"]]}·{r["rep"] + 1}' for r in busy) if busy else ''), '']
    for scene, (title, servers, _) in SCENES.items():
        got = [s for s in servers if any((scene, s, rep) in rows for rep in range(50))]
        if not got:
            continue
        recs = {s: [rows[k] for k in rows if k[0] == scene and k[1] == s] for s in got}
        keys = []
        for s in got:
            for r in recs[s]:
                keys += [k for k in r.get('metrics', {}) if k not in keys]
        if scene in BURST:
            keys = [k for k in keys if k not in ('mspt_avg', 'ticks')]
        lags = {s: [r['metrics']['bot_lag_p99'] for r in recs[s] if r['ok'] and r['metrics'].get('bot_lag_p99') is not None] for s in got}
        lagged = any(v and med(v) >= BOT_LAG_LIMIT for v in lags.values())
        if lagged:
            keys = [k for k in keys if not k.startswith('ack_')]
        md += [f'## {title} (`{scene}`)', '', '| 항목 | ' + ' | '.join(LABEL[s] for s in got) + ' |', '|---|' + '---|' * len(got)]
        md.append('| 성공한 판 | ' + ' | '.join(f'{sum(r["ok"] for r in recs[s])}/{len(recs[s])}' for s in got) + ' |')
        for k in keys:
            cells = []
            for s in got:
                vs = [r['metrics'][k] for r in recs[s] if r['ok'] and r['metrics'].get(k) is not None]
                cells.append('—' if not vs else fmt(med(vs)) if min(vs) == max(vs) else f'{fmt(med(vs))} ({fmt(min(vs))}~{fmt(max(vs))})')
            md.append(f'| {METRIC.get(k, k)} | ' + ' | '.join(cells) + ' |')
        if lagged:
            md += ['', f'클릭 반응은 싣지 않는다. 봇이 받은 패킷을 푸느라 밀려(지연 p99 {BOT_LAG_LIMIT}ms 이상) 서버 차이를 가릴 수 없다.']
        same = terrain_match(work, scene, got, recs)
        if same:
            md += ['', '지형 확인(같은 청크의 높이맵이 Paper 와 같은 비율): ' + ', '.join(f'{LABEL[s]} {v}' for s, v in same.items())]
        errs = [f'- {LABEL[s]} {r["rep"] + 1}번째: {r["error"]}' for s in got for r in recs[s] if not r['ok']]
        if errs:
            md += ['', '실패한 판:'] + errs
        md.append('')
    (work / 'report.md').write_text('\n'.join(md))
    log(f'보고서: {work / "report.md"}')


def terrain_match(work, scene, got, recs):
    def load(s, rep):
        p = work / 'runs' / f'{scene}-{s}-{rep}' / 'chunk-hash.json'
        return json.loads(p.read_text()) if p.exists() else None
    out = {}
    for s in got:
        if s == 'paper':
            continue
        same = total = 0
        for r in recs[s]:
            a, b = load(s, r['rep']), load('paper', r['rep'])
            if a and b:
                common = a.keys() & b.keys()
                total += len(common); same += sum(a[k] == b[k] for k in common)
        if total:
            out[s] = f'{100 * same / total:.2f}% ({total:,}개 중)'
    return out


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument('command', choices=('setup', 'bench', 'report', 'master'))
    ap.add_argument('--work', required=True, type=Path)
    ap.add_argument('--furnace-jar', type=Path)
    ap.add_argument('--furnace-commit', default='')
    ap.add_argument('--scenes', default='')
    ap.add_argument('--servers', default='', help='furnace,paper,purpur,paper-tuned 가운데')
    ap.add_argument('--reps', type=int, default=3)
    ap.add_argument('--scale', type=float, default=1.0, help='인원·개수·시간을 줄여 동작만 확인(결과로 쓰지 않는다)')
    ap.add_argument('--heap', default='8G')
    ap.add_argument('--server-cpus', default='0-3')
    ap.add_argument('--bot-cpus', default='4-5')
    ap.add_argument('--max-busy', type=float, default=10, help='기계 전체 CPU 사용률(%%)이 이 아래로 내려갈 때까지(최대 5분) 기다렸다가 판을 시작')
    args = ap.parse_args()
    args.work = args.work.resolve()
    args.work.mkdir(parents=True, exist_ok=True)
    {'setup': cmd_setup, 'bench': cmd_bench, 'report': cmd_report, 'master': make_master}[args.command](args)


if __name__ == '__main__':
    main()
