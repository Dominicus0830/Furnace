#!/usr/bin/env python3
"""표본 플러그인을 하나씩 서버에 넣고 켜 보아, 켜지는지 표로 만든다(Paper 와 Furnace 를 같은 방법으로).

사용: python3 -I tools/compat/boot-plugins.py --sample <fetch-sample-plugins.py 가 만든 폴더> --work <작업 폴더>
        [--paper paper.jar] [--furnace furnace-server.jar] [--jobs 2] [--only 슬러그,슬러그]
- 결과: <작업 폴더>/plugin-boot.tsv. 이미 잰 (서버 jar, 플러그인 jar) 는 건너뛰므로, Paper 를 먼저 재고 뒤에 --furnace 를 더해 다시 돌리면 된다.
- 켜짐 판정은 boot-probe 플러그인이 낸 isEnabled 다. 필수 의존 플러그인(매니페스트 deps)은 같이 넣는다.
- 남의 코드를 돌리는 것이므로 환경 변수는 PATH·HOME(작업 폴더)·프록시 자바 옵션만 넘긴다.
"""
import argparse, csv, hashlib, json, os, re, shutil, subprocess, threading, time, zipfile
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

HERE = Path(__file__).resolve().parent
PROPS = dict(l.split('=', 1) for l in (HERE.parents[1] / 'gradle' / 'minecraft.properties').read_text().splitlines() if '=' in l and not l.startswith('#'))


def env(home):
    keep = {k: os.environ[k] for k in ('PATH', 'JAVA_HOME', 'JAVA_TOOL_OPTIONS') if k in os.environ}
    return dict(keep, HOME=str(home))


def plugin_name(jar):
    with zipfile.ZipFile(jar) as z:
        for entry in ('paper-plugin.yml', 'plugin.yml'):
            if entry in z.namelist():
                m = re.search(r'^name:\s*[\'"]?([A-Za-z0-9 _.\-]+)', z.read(entry).decode('utf-8', 'replace'), re.M)
                if m:
                    return m.group(1).strip().replace(' ', '_')
    return None


class Side:
    def __init__(self, name, jar, work):
        self.name, self.jar, self.work = name, jar.resolve(), work
        self.key = hashlib.sha1(self.jar.read_bytes()).hexdigest()[:12]
        self.shared = work / 'shared' / name
        for d in ('cache', 'libraries', 'versions'):
            (self.shared / d).mkdir(parents=True, exist_ok=True)

    def boot(self, run, plugins, port, until, timeout=240):
        """서버를 켜 until 줄이 나올 때까지 기다렸다 끈다. 콘솔 줄 목록."""
        shutil.rmtree(run, ignore_errors=True)
        (run / 'plugins' / 'bStats').mkdir(parents=True)
        (run / 'plugins' / 'bStats' / 'config.yml').write_text('enabled: false\nserverUuid: 00000000-0000-0000-0000-000000000000\n')
        for d in ('cache', 'libraries', 'versions'):
            (run / d).symlink_to(self.shared / d)
        if self.name == 'furnace':   # 호환 라이브러리를 플러그인마다 새로 받지 않는다(저장소 요청 제한에 걸리면 거짓 실패)
            (self.shared / 'plugin-libraries').mkdir(exist_ok=True)
            (run / 'plugins' / '.libraries').symlink_to(self.shared / 'plugin-libraries')
        (run / 'eula.txt').write_text('eula=true\n')
        (run / 'server.properties').write_text(f'server-port={port}\nonline-mode=false\nlevel-type=minecraft\\:flat\nview-distance=4\nmax-tick-time=-1\n')
        for jar in plugins:
            shutil.copy2(jar, run / 'plugins' / jar.name)
        proc = subprocess.Popen(['java', '-Xmx2G', '-Dterminal.ansi=false', '-Dterminal.jline=false', '-jar', str(self.jar), '--nogui'],
                                cwd=run, env=env(self.work), stdin=subprocess.PIPE, stdout=subprocess.PIPE, stderr=subprocess.STDOUT)
        lines, seen = [], threading.Event()

        def read():
            for raw in proc.stdout:
                lines.append(re.sub(r'\x1b\[[0-9;]*m|§.', '', raw.decode('utf-8', 'replace')).rstrip())
                if until in lines[-1]:
                    seen.set()
            seen.set()
        reader = threading.Thread(target=read, daemon=True)
        reader.start()
        seen.wait(timeout)
        try:
            proc.stdin.write(b'stop\n')
            proc.stdin.flush()
            proc.wait(60)
        except (subprocess.TimeoutExpired, BrokenPipeError, OSError):
            proc.kill()
            proc.wait()
        reader.join(10)
        (run / 'console.log').write_text('\n'.join(lines) + '\n', encoding='utf-8')
        return lines


def build_probe(work):
    """probe 를 Paper API 로 컴파일한다(Paper 를 한 번 켠 뒤 libraries 에 API 가 있다)."""
    jars = list((work / 'shared' / 'paper' / 'libraries').rglob('*.jar'))
    if not any('paper-api' in j.name for j in jars):
        raise SystemExit('Paper API 를 못 찾았다(--paper 를 한 번은 줘야 한다)')
    out = work / 'probe'
    shutil.rmtree(out, ignore_errors=True)
    out.mkdir()
    subprocess.run(['javac', '--release', '17', '-proc:none', '-cp', os.pathsep.join(map(str, jars)), '-d', str(out), str(HERE / 'boot-probe' / 'Probe.java')], check=True)
    jar = work / 'furnace-boot-probe.jar'
    with zipfile.ZipFile(jar, 'w') as z:
        z.writestr('plugin.yml', 'name: FurnaceBootProbe\nversion: "1"\nmain: furnaceprobe.Probe\napi-version: "1.20"\n')
        for c in out.rglob('*.class'):
            z.write(c, c.relative_to(out).as_posix())
    return jar


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('--sample', required=True, type=Path)
    ap.add_argument('--work', required=True, type=Path)
    ap.add_argument('--paper', type=Path)
    ap.add_argument('--furnace', type=Path)
    ap.add_argument('--jobs', type=int, default=2)
    ap.add_argument('--only')
    args = ap.parse_args()
    work, sample = args.work.resolve(), args.sample.resolve()
    work.mkdir(parents=True, exist_ok=True)
    sides = [Side(n, j, work) for n, j in (('paper', args.paper), ('furnace', args.furnace)) if j]
    probe = work / 'furnace-boot-probe.jar'
    if not probe.is_file():
        paper = next((s for s in sides if s.name == 'paper'), None)
        if paper:
            paper.boot(work / 'runs' / 'first', [], 25800, 'Done (', 600)
        probe = build_probe(work)
    with open(sample / 'sample-manifest.tsv', encoding='utf-8') as f:
        rows = list(csv.DictReader(f, delimiter='\t', quoting=csv.QUOTE_NONE))
    if args.only:
        rows = [r for r in rows if r['slug'] in args.only.split(',')]
    cache_path = work / 'results.json'
    results = json.loads(cache_path.read_text()) if cache_path.is_file() else {}
    lock, ports = threading.Lock(), list(range(25801, 25801 + args.jobs))

    def one(job):
        side, row = job
        key = f"{side.name}/{side.key}/{row['sha1']}"
        if key in results:
            return
        with lock:
            port = ports.pop()
        try:
            jars = [sample / row['jar']] + [sample / d for d in row['deps'].split(',') if d]
            name = plugin_name(jars[0])
            lines = side.boot(work / 'runs' / f"{side.name}-{row['slug']}", jars + [probe], port, 'PROBE-END')
            states = {m.group(1): m.group(2) for m in (re.search(r'PROBE (.+) (true|false)$', l) for l in lines) if m}
            if not any('PROBE-END' in l for l in lines):
                state = '서버가 안 켜짐'
            else:
                state = '켜짐' if states.get(name) == 'true' else '안 켜짐'
            error = next((l for l in lines if 'Exception' in l or ('ERROR' in l and name and name in l)), '') if state != '켜짐' else ''
        finally:
            with lock:
                ports.append(port)
        with lock:
            results[key] = [state, error[:300]]
            cache_path.write_text(json.dumps(results, ensure_ascii=False))
        print(side.name, row['slug'], state, flush=True)

    with ThreadPoolExecutor(args.jobs) as pool:
        list(pool.map(one, [(s, r) for r in rows for s in sides]))
    with open(work / 'plugin-boot.tsv', 'w', encoding='utf-8') as out:
        out.write('슬러그\t버전\t' + '\t'.join(f'{s.name} {s.key}' for s in sides) + '\t첫 오류\n')
        for r in rows:
            got = [results.get(f"{s.name}/{s.key}/{r['sha1']}", ['없음', '']) for s in sides]
            out.write(f"{r['slug']}\t{r['version']}\t" + '\t'.join(g[0] for g in got) + '\t' + ' / '.join(g[1] for g in got if g[1]) + '\n')
    for s in sides:
        states = [results.get(f"{s.name}/{s.key}/{r['sha1']}", ['없음'])[0] for r in rows]
        print(s.name, {x: states.count(x) for x in sorted(set(states))})


if __name__ == '__main__':
    main()
