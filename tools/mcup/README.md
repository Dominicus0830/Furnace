# mcup — 마크 버전업 지도

판 사이에 바닐라 코드가 얼마나 바뀌는지, 그중 Furnace 의 어디를 고쳐야 하는지 세는 도구와, 어디까지 옮겼는지 적는 **이식 장부**다. 설계는 `docs/roadmap/version-upgrade-tooling-2026-12-24.md`. 작업 카드(M3)는 아직 없다.

```
./gradlew -PskipOracle=true :vanilla-extract:run -Pmc=1.21.4 -Pmode=sig-table   # 판마다 한 번(jar 준비)
python3 tools/mcup/mcup.py prepare 1.21.1 1.21.4                                # 메서드 토큰(판마다 몇 초)
python3 tools/mcup/mcup.py hop 1.21.1 1.21.4                                    # 두 판의 차이
python3 tools/mcup/mcup.py route 1.21.1,1.21.4,1.21.8,1.21.11                   # 거치는 길의 일의 양
python3 tools/vanilla-port/vanilla-port-map.py                                  # ledger 앞에 한 번
python3 tools/mcup/mcup.py ledger 1.21.1 1.21.4 --server-jar <서버 클래스 jar>  # 고칠 Furnace 메서드
python3 tools/mcup/mcup.py shim 1.21.1 1.21.4                                   # 연결 줄이 새 판에서 통하는지
python3 tools/mcup/shimtry.py 1.21.3                                            # 새 판 표로 shim 생성기를 끝까지 돌려 못 만드는 것 뽑기
```

- `shim` 은 판마다 Paper 서버 서명표도 필요하다(`tools/cloud/prepare-shim-env.sh` 가 만드는 `sig-table-paper-server.tsv.gz`).
- 26.x jar 는 Java 25 클래스라 `prepare` 를 Java 25 와 새 ASM 으로 돌린다(`JAVA_HOME`).
- 결과 확인: 1.21.2 → 1.21.3 은 본문이 바뀐 메서드가 2개여야 한다(`tools/compat/version-diff.py` 의 값과 같다).
- 캐시(`~/.cache/furnace-vanilla-extract`)와 `hop --list` 출력에는 바닐라 이름이 들어 있다. 커밋하거나 공유 폴더에 올리지 않는다.

## 이식 장부

바닐라 메서드마다 "Furnace 의 어디가, 어떤 본문을 보고 옮긴 것인가"를 `ledger/<영역>.tsv` 에 한 줄씩 적는다. 판을 올릴 때 본문이 달라진 것만 할 일이 되고, 다 처리하기 전에는 `check` 가 실패한다. 바닐라 이름은 적지 않고 해시만 적는다. 파일은 손으로 고치지 않고 `done` 으로 적는다.

| 상태 | 뜻 | 위치 칸 |
|---|---|---|
| 옮김 | Furnace 에 같은 동작이 있다 | `entity.Zombie#hurtByBody`(앞의 `org.domi.furnace.server.` 는 뺀다, 여럿이면 쉼표) |
| 표 | 추출기가 새 판에서 다시 만든다 | 도구 이름. `tables` 는 블록·아이템 표, `GameVersion` 은 빌드가 만드는 판 번호 |
| 해당없음 | 서버에 필요 없다 | 까닭 |
| 빠짐 | 바닐라에는 있는데 Furnace 에 없다 | 번호와 설명(`docs/feature-parity/port-ledger-gaps.md`) |

`BASE` 는 장부의 기준 판이다. **줄이 없는 메서드는 "기준 판의 본문을 본 것"으로 친다.** 그래서 1.21.3 까지 바뀌는 것만 적어 두었고, 그 뒤 판에서 바뀌는 것은 그 판을 준비할 때 `fill` 로 더한다. 새 판에서 새로 생긴 메서드도 할 일로 나온다.

```
python3 tools/mcup/mcup.py status 1.21.3              # 영역·상태별 수와 1.21.3 까지 남은 일
python3 tools/mcup/mcup.py todo 1.21.3 --area entity  # 남은 일 목록(바닐라 이름이 나오므로 커밋·공유 금지)
python3 tools/mcup/mcup.py check 1.21.3               # 남은 일이 있으면 실패
```

### 판을 올릴 때(1.21.3 을 예로)
1. `todo 1.21.3` 이 고칠 곳을 알려 준다. 칸은 바뀐 까닭(본문·인자·사라짐·새로), 바닐라 클래스·메서드·서술자, 지금 상태와 Furnace 위치다.
2. 옮긴 뒤 새 본문을 보았다고 적는다. 위치가 그대로면 `--mc` 만 준다.
   ```
   mcup.py done Zombie.hurt --mc 1.21.3                              # 상태·위치는 그대로
   mcup.py done Zombie.newThing --mc 1.21.3 --at entity.Zombie#newThing
   mcup.py done Foo.bar --mc 1.21.3 --na "클라이언트 화면에서만 쓴다"   # --table <도구>, --missing "<번호 설명>" 도 있다
   mcup.py done Foo.old --mc 1.21.3 --gone                           # 새 판에서 사라진 메서드를 정리했다
   mcup.py done --mc 1.21.3 --batch <파일>                           # 한 줄: 이름<TAB>상태<TAB>위치
   ```
   이름은 `짧은클래스.메서드`, 같은 이름이 여럿이면 `메서드(서술자)` 까지, 클래스 하나를 통째로 적으려면 `클래스.*` 다. 틀린 이름이나 없는 Furnace 위치가 하나라도 있으면 아무것도 적지 않는다.
3. `check 1.21.3` 이 0 이면 `advance 1.21.3` 으로 기준 판을 옮긴다. 이름만 바뀐 메서드는 이때 저절로 따라간다.

### 새 판을 장부에 더 준비할 때
`fill 1.21.4 --server-jar furnace-server/build/libs/furnace-server-plain.jar --list` 가 기계가 짚을 수 있는 것을 적고, 못 짚은 것을 보여 준다. 짚는 차례는 `@VanillaPort` 로 짝지은 클래스의 같은 이름 → 주석이 그 바닐라 메서드를 말하는 곳 → 본문이 매우 비슷한 곳이고, 어느 것인지 근거 칸에 남는다. 나머지는 사람이 `done` 으로 적는다.

### 알아 둘 것
- 지문은 두 판에서 같은 규칙으로 뽑은 본문의 해시다. 부르는 이름·상수·분기·지역 변수의 쓰임이 바뀌면 달라지고, 패키지·줄 번호·변수 번호·람다 번호만 바뀌면 그대로다. 필드와 인자의 **자료형 이름만** 바뀐 것은 세지 않는다.
- Furnace 메서드의 이름이 바뀌어 위치가 낡으면 `status` 가 알려 준다. 1.21.1 검사에서는 막지 않고, 다른 판으로 갈 때만 `check` 가 실패한다.
- 두 가지에서 같은 메서드를 적고 합치면 줄이 겹칠 수 있다. `lint` 가 잡고 `tidy` 가 더 새 본문을 본 줄을 남긴다.
- `MethodTokens.java` 의 규칙을 바꾸면 모든 지문이 달라진다. 바꾸려면 장부를 통째로 다시 만들어야 한다.
- 시험: `python3 -I tools/mcup/test_ledger.py`(바닐라 jar 없이 1초).
