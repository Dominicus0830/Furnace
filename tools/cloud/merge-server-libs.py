#!/usr/bin/env python3
"""Paper 가 서버 jar 에서 떼어 낸 라이브러리(1.21.4 부터 concurrentutil)를 Mojang 이름 서버 jar 에 합친다.

서명표와 몸통 복사는 서버 jar 하나만 읽으므로, 서버 클래스의 선언이 가리키는 라이브러리는 그 안에 있어야 한다. 첫 기동의 RuntimeShells 도 같은 일을 한다.

  merge-server-libs.py <서버 jar> <라이브러리를 찾을 폴더>

이미 들어 있으면(1.21.3 까지) 아무것도 하지 않는다. 폴더에 jar 가 없으면 실패한다.
"""
import pathlib
import sys
import zipfile

MARK = "ca/spottedleaf/concurrentutil/"


def main():
    server, root = pathlib.Path(sys.argv[1]), pathlib.Path(sys.argv[2])
    with zipfile.ZipFile(server) as z:
        if any(n.startswith(MARK) for n in z.namelist()):
            return
    jars = sorted(root.rglob("concurrentutil-*.jar"))
    jars = [j for j in jars if not j.name.endswith(("-sources.jar", "-javadoc.jar"))]
    if len(jars) != 1:
        sys.exit(f"{root} 에 concurrentutil jar 가 하나여야 하는데 {len(jars)}개다: {jars}")
    # 덧붙이기(mode "a")로 만든 zip 은 unzip 이 경고(종료 코드 1)를 내므로 통째로 다시 쓴다
    tmp = server.with_name(server.name + ".tmp")
    with zipfile.ZipFile(tmp, "w", zipfile.ZIP_DEFLATED, compresslevel=1) as out:
        for source, wanted in ((server, ""), (jars[0], MARK)):
            with zipfile.ZipFile(source) as z:
                for info in z.infolist():
                    if info.filename.startswith(wanted) and not info.is_dir():
                        out.writestr(info.filename, z.read(info))
    tmp.replace(server)


if __name__ == "__main__":
    main()
