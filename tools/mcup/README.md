# mcup — 마크 버전업 지도

판 사이에 바닐라 코드가 얼마나 바뀌는지, 그중 Furnace 의 어디를 고쳐야 하는지 세는 읽기 전용 도구다. 버전업 도구(`docs/roadmap/version-upgrade-tooling-2026-12-24.md`)의 1단계이고, 작업 카드·이식 장부는 아직 없다.

```
./gradlew -PskipOracle=true :vanilla-extract:run -Pmc=1.21.4 -Pmode=sig-table   # 판마다 한 번(jar 준비)
python3 tools/mcup/mcup.py prepare 1.21.1 1.21.4                                # 메서드 토큰(판마다 몇 초)
python3 tools/mcup/mcup.py hop 1.21.1 1.21.4                                    # 두 판의 차이
python3 tools/mcup/mcup.py route 1.21.1,1.21.4,1.21.8,1.21.11                   # 거치는 길의 일의 양
python3 tools/vanilla-port/vanilla-port-map.py                                  # ledger 앞에 한 번
python3 tools/mcup/mcup.py ledger 1.21.1 1.21.4 --server-jar <서버 클래스 jar>  # 고칠 Furnace 메서드
python3 tools/mcup/mcup.py shim 1.21.1 1.21.4                                   # 연결 줄이 새 판에서 통하는지
```

- `shim` 은 판마다 Paper 서버 서명표도 필요하다(`tools/cloud/prepare-shim-env.sh` 가 만드는 `sig-table-paper-server.tsv.gz`).
- 26.x jar 는 Java 25 클래스라 `prepare` 를 Java 25 와 새 ASM 으로 돌린다(`JAVA_HOME`).
- 결과 확인: 1.21.2 → 1.21.3 은 본문이 바뀐 메서드가 2개여야 한다(`tools/compat/version-diff.py` 의 값과 같다).
- 캐시(`~/.cache/furnace-vanilla-extract`)와 `hop --list` 출력에는 바닐라 이름이 들어 있다. 커밋하거나 공유 폴더에 올리지 않는다.
