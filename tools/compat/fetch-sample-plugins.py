#!/usr/bin/env python3
"""T-234: 인기 플러그인 표본을 받는다. Modrinth 의 Paper·Spigot·Bukkit 플러그인을 내려받은 수 순으로 N개.

사용: python3 -I tools/compat/fetch-sample-plugins.py <받을 폴더> [개수=100] [판=1.20.1] [--base 1.21.4] [--scenarios tools/plugin-compare/scenarios]
- --base <바탕 판>: 바탕 판의 표본(같은 방법으로 뽑은 상위 N개) 가운데 <판>을 지원하는 것을 먼저 담고, 모자라면 <판>의 내려받은 순으로 채운다.
- --scenarios <폴더>: 비교 각본이 쓰는 플러그인과 필수 의존 플러그인을 <받을 폴더>/by-slug/<슬러그>.jar 로도 둔다.
- jar 는 받은 폴더에만 두고 저장소에 넣지 않는다(각 플러그인의 라이선스). 분석(NmsShimAudit)은 읽기만 한다.
- 폴더에 sample-manifest.tsv 를 쓴다: 슬러그·제목·프로젝트 내려받은 수·jar 이름·sha1·버전. 인기 가중치의 근거다.
- 서버·플레이어 정보를 보내지 않는다. 사용자 에이전트는 일반 이름이다. 이미 받은 jar(sha1 일치)는 다시 받지 않는다.
"""
import argparse, hashlib, json, os, shutil, sys, time, urllib.parse, urllib.request

API = "https://api.modrinth.com/v2"
UA = {"User-Agent": "furnace-compat-sample-tool/1"}
LOADERS = ["paper", "spigot", "bukkit"]


def get(url):
    for attempt in range(4):
        try:
            with urllib.request.urlopen(urllib.request.Request(url, headers=UA), timeout=60) as r:
                return r.read()
        except Exception:
            if attempt == 3:
                raise
            time.sleep(2 * (attempt + 1))


def jget(path):
    return json.loads(get(API + path))


def search(mc, want):
    facets = json.dumps([["project_type:plugin"], [f"versions:{mc}"], ["categories:" + c for c in LOADERS]])
    hits, offset = [], 0
    while len(hits) < want and offset < 600:
        q = urllib.parse.urlencode({"limit": 100, "offset": offset, "index": "downloads", "facets": facets})
        page = jget("/search?" + q)["hits"]
        if not page:
            break
        hits += page
        offset += 100
        time.sleep(0.3)
    return hits


def latest(project, mc):
    """그 판을 지원하는 가장 새 버전(없으면 None)."""
    q = urllib.parse.urlencode({"game_versions": json.dumps([mc]), "loaders": json.dumps(LOADERS)})
    try:
        vs = jget(f"/project/{project}/version?{q}")
    except Exception as e:
        print("건너뜀(버전 조회 실패)", project, e, file=sys.stderr)
        return None
    return vs[0] if vs else None


def download(out, slug, v):
    """jar 하나를 받는다. (파일 이름, sha1) 또는 None."""
    f = next((x for x in v["files"] if x.get("primary")), v["files"][0])
    if not f["filename"].endswith(".jar"):
        return None
    name = f"{slug}__{f['filename']}".replace("/", "_")
    path = os.path.join(out, name)
    sha1 = f["hashes"]["sha1"]
    if not (os.path.isfile(path) and hashlib.sha1(open(path, "rb").read()).hexdigest() == sha1):
        data = get(f["url"])
        if hashlib.sha1(data).hexdigest() != sha1:
            print("sha1 불일치, 건너뜀", name, file=sys.stderr)
            return None
        open(path, "wb").write(data)
    return name, sha1


def required(v):
    return [d["project_id"] for d in v.get("dependencies", []) if d.get("dependency_type") == "required" and d.get("project_id")]


# 각본의 플러그인 이름(jar 파일 이름)이 Modrinth 슬러그와 다른 것
ALIASES = {"authme": "authmerereloaded", "clearlag": "clear-lagg", "multiverse": "multiverse-core",
           "mvinventories": "multiverse-inventories", "mvportals": "multiverse-portals", "playerkits2": "playerkits-2",
           "oneblock": "oneblock_bukkit"}


def by_slug(out, mc, folder):
    slugs = set()
    for name in sorted(os.listdir(folder)):
        if name.endswith(".json"):
            slugs.update(json.load(open(os.path.join(folder, name), encoding="utf-8"))["plugins"])
    target = os.path.join(out, "by-slug")
    os.makedirs(target, exist_ok=True)
    for slug in sorted(slugs):
        project = ALIASES.get(slug, slug)
        v = latest(project, mc)
        got = v and download(out, project, v)
        if not got:
            print(f"각본 플러그인에 {mc} 판이 없다: {slug}")
            continue
        shutil.copyfile(os.path.join(out, got[0]), os.path.join(target, slug + ".jar"))
        time.sleep(0.2)


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("out")
    parser.add_argument("want", nargs="?", type=int, default=100)
    parser.add_argument("mc", nargs="?", default="1.20.1")
    parser.add_argument("--base")
    parser.add_argument("--scenarios")
    args = parser.parse_args()
    out, want, mc = args.out, args.want, args.mc
    os.makedirs(out, exist_ok=True)
    hits = []
    if args.base:
        base = search(args.base, want * 2)
        hits = [dict(h, origin="base") for h in base[:want]]
    seen = {h["project_id"] for h in hits}
    hits += [dict(h, origin=mc) for h in search(mc, want * 2) if h["project_id"] not in seen]
    rows = []
    for h in hits:
        if len(rows) >= want:
            break
        v = latest(h["project_id"], mc)
        got = v and download(out, h["slug"], v)
        if not got:
            continue
        deps = []
        for project in required(v):
            dv = latest(project, mc)
            dg = dv and download(out, "dep-" + project, dv)
            if dg:
                deps.append(dg[0])
        rows.append((h["slug"], h["title"], h["downloads"], got[0], got[1], v["version_number"], h["origin"], ",".join(deps)))
        print(len(rows), h["slug"], h["downloads"], got[0])
        time.sleep(0.2)
    with open(os.path.join(out, "sample-manifest.tsv"), "w", encoding="utf-8") as m:
        m.write("slug\ttitle\tdownloads\tjar\tsha1\tversion\torigin\tdeps\n")
        for r in rows:
            m.write("\t".join(str(x).replace("\t", " ").replace("\n", " ") for x in r) + "\n")
    print("받은 jar", len(rows), "→", out)
    if args.scenarios:
        by_slug(out, mc, args.scenarios)


if __name__ == "__main__":
    main()
