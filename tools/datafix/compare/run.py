#!/usr/bin/env python3
"""옛 판 월드를 변환기와 바닐라 DataFixers 로 각각 올려 견준다.

    ./gradlew -PskipOracle=true :furnace-server:compileJava :furnace-datafix:jar
    python3 tools/datafix/compare/run.py 1.21.1 1.21.3 --work <빈 작업 폴더> [--world <이미 만든 월드>]

월드를 안 주면 <from> 바닐라 서버를 띄워 sample-commands-<from>.txt 로 만든다(Mojang EULA 에 동의한 것으로 적는다).
바닐라 jar·대응표는 작업 폴더에만 받는다. 저장소에 넣지 않는다.
"""
import argparse, glob, hashlib, io, json, pathlib, re, subprocess, sys, time, urllib.request, zipfile

ROOT = pathlib.Path(__file__).resolve().parents[3]
HERE = pathlib.Path(__file__).resolve().parent


def fetch(url, sha1=None):
    data = urllib.request.urlopen(url).read()
    if sha1 and hashlib.sha1(data).hexdigest() != sha1:
        sys.exit(f"sha1 mismatch: {url}")
    return data


def vanilla(work, version):
    jar, maps = work / f"{version}-server.jar", work / f"{version}-mappings.txt"
    if not jar.exists() or not maps.exists():
        manifest = json.loads(fetch("https://piston-meta.mojang.com/mc/game/version_manifest_v2.json"))
        meta = next(v for v in manifest["versions"] if v["id"] == version)
        downloads = json.loads(fetch(meta["url"], meta["sha1"]))["downloads"]
        jar.write_bytes(fetch(downloads["server"]["url"], downloads["server"]["sha1"]))
        maps.write_bytes(fetch(downloads["server_mappings"]["url"], downloads["server_mappings"]["sha1"]))
    return jar, maps


def data_version(jar):
    with zipfile.ZipFile(jar) as z:
        return json.loads(z.read("version.json"))["world_version"]


def names(mappings):
    """대응표에서 Compare.java 가 쓰는 가려진 이름을 찾는다."""
    classes, members = {}, {}
    current = None
    for line in mappings.read_text().splitlines():
        if not line.startswith(" "):
            m = re.match(r"(\S+) -> (\S+):", line)
            if m:
                current = m[1]
                classes[current] = m[2]
            continue
        m = re.match(r"\s+(?:\d+:\d+:)?(\S+) ([^ (]+)(\([^)]*\))?(?::\d+:\d+)? -> (\S+)", line)
        if m:
            members[(current, m[2], m[3])] = m[4]
    nbt_io, ct = "net.minecraft.nbt.NbtIo", "net.minecraft.nbt.CompoundTag"
    refs = "net.minecraft.util.datafix.fixes.References"
    out = {
        "sharedConstants": classes["net.minecraft.SharedConstants"],
        "tryDetectVersion": members[("net.minecraft.SharedConstants", "tryDetectVersion", "()")],
        "dataFixers": classes["net.minecraft.util.datafix.DataFixers"],
        "getDataFixer": members[("net.minecraft.util.datafix.DataFixers", "getDataFixer", "()")],
        "nbtOps": classes["net.minecraft.nbt.NbtOps"],
        "nbtOpsInstance": members[("net.minecraft.nbt.NbtOps", "INSTANCE", None)],
        "nbtIo": classes[nbt_io],
        "compoundTag": classes[ct],
        "read": members[(nbt_io, "read", "(java.io.DataInput)")],
        "write": members[(nbt_io, "write", f"({ct},java.io.DataOutput)")],
        "references": classes[refs],
    }
    keys = {"SCOREBOARD": "SAVED_DATA_SCOREBOARD", "RAIDS": "SAVED_DATA_RAIDS", "COMMAND_STORAGE": "SAVED_DATA_COMMAND_STORAGE",
            "FORCED_CHUNKS": "SAVED_DATA_FORCED_CHUNKS"}
    # 1.21.5+ 는 강제 로드 청크가 표(ticket) 저장 꼴로 바뀌어 참조 이름도 다르다
    if (refs, "SAVED_DATA_TICKETS", None) in members:
        keys["FORCED_CHUNKS"] = "SAVED_DATA_TICKETS"
    for kind in ["LEVEL", "PLAYER", "CHUNK", "ENTITY_CHUNK", "POI_CHUNK", "WORLD_GEN_SETTINGS", "STATS", "ADVANCEMENTS",
                 "SCOREBOARD", "RAIDS", "COMMAND_STORAGE", "FORCED_CHUNKS"]:
        out["ref." + kind] = members[(refs, keys.get(kind, kind), None)]
    return out


def make_world(work, version, jar):
    server = work / f"world-{version}"
    server.mkdir()
    (server / "eula.txt").write_text("eula=true\n")
    (server / "server.properties").write_text(
        "level-seed=12345\nonline-mode=false\nview-distance=4\nsimulation-distance=4\nserver-port=25599\n")
    commands = (HERE / f"sample-commands-{version}.txt").read_text()
    with open(server / "server.log", "w") as log:
        p = subprocess.Popen(["java", "-Xmx2G", "-jar", str(jar.resolve()), "nogui"], cwd=server, stdin=subprocess.PIPE, stdout=log,
                             stderr=subprocess.STDOUT, text=True)
        while "Done (" not in (server / "server.log").read_text(errors="replace"):
            if p.poll() is not None:
                sys.exit(f"vanilla server stopped early: {server}/server.log")
            time.sleep(2)
        for text, wait in [(commands, 20), ("save-all flush\n", 15), ("stop\n", 0)]:
            p.stdin.write(text)
            p.stdin.flush()
            time.sleep(wait)
        p.wait(300)
    return server / "world"


def classpath(work, to_jar):
    libs = work / "vanilla-libs"
    with zipfile.ZipFile(to_jar) as z:
        for n in z.namelist():
            if n.startswith(("META-INF/libraries/", "META-INF/versions/")) and n.endswith(".jar"):
                z.extract(n, libs)
    server = ROOT / "furnace-server/build"
    out = [ROOT / "furnace-datafix/build/libs/furnace-datafix.jar", server / "classes/java/main", server / "resources/main"]
    out += sorted((ROOT / "furnace-api/build/libs").glob("*.jar"))
    out += sorted(libs.rglob("*.jar"))
    # 바닐라가 안 싣는 서버 의존(지역 파일 압축)
    cache = pathlib.Path.home() / ".gradle/caches"
    out += sorted(cache.rglob("aircompressor-*.jar"))[-1:]
    missing = [str(p) for p in out if not p.exists()]
    if missing:
        sys.exit(f"build first: {missing}")
    return ":".join(map(str, out))


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("from_version")
    ap.add_argument("to_version")
    ap.add_argument("--work", required=True, type=pathlib.Path)
    ap.add_argument("--world", type=pathlib.Path)
    args = ap.parse_args()
    work = args.work.resolve()
    work.mkdir(parents=True, exist_ok=True)
    from_jar, _ = vanilla(work, args.from_version)
    to_jar, mappings = vanilla(work, args.to_version)
    world = args.world or make_world(work, args.from_version, from_jar)
    cp = classpath(work, to_jar)
    out = work / "classes"
    subprocess.run(["javac", "-proc:none", "-d", str(out), "-cp", cp, str(HERE / "Compare.java")], check=True)
    props = names(mappings) | {"from": data_version(from_jar), "to": data_version(to_jar)}
    subprocess.run(["java", "-Xmx2G", *[f"-Dv.{k}={v}" for k, v in props.items()], "-cp", f"{out}:{cp}", "cmp.Compare",
                    str(world.resolve())], check=True)


if __name__ == "__main__":
    main()
