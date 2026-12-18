# 플러그인 바꿔 끼우기·리로드 나누기 — Paper 와 다른 점 (2026-12-18)

도미니코 결정(12-18): `/reload` 는 Paper 처럼 전체 다시 읽기, 하위 명령으로 조각만.
그래서 [2026-12-17-server-reload.md](2026-12-17-server-reload.md) 의 질문("플러그인까지 다시 읽을까")은 **플러그인까지 다시 읽기**로 끝났다.

## 이제 되는 것
| 명령 | 하는 일 |
|---|---|
| `/reload` → `/reload confirm` | 전체: 설정 → 데이터 팩 → 플러그인 전부 → `ServerLoadEvent(RELOAD)` (Paper 문구·권한 그대로, `-DLetMeReload` 면 확인 없이) |
| `/reload config` | `server.properties` 에서 켠 채로 바꿀 수 있는 값만 적용, 나머지는 "재시작 필요" 목록으로 알려 줌. 밴 목록도 다시 읽음 |
| `/reload datapacks` (= `/minecraft:reload`) | 데이터 팩만 |
| `/reload plugins` | 플러그인 전부 끄고 jar 를 다시 훑어 새로 켬(새 jar 추가·지운 jar 빠짐) |
| `/reload plugin <이름>` (= `/plugins reload <이름>`) | 플러그인 하나만 |
| PlugMan(PlugManX 3.2.1 실제 jar 로 시험) | `/plugman reload·unload·load <이름>` 모두 됨. jar 를 새 판으로 바꾼 뒤 reload 하면 새 코드가 돈다 |

## Paper 와 다른 점 (알고만 있으면 됨, 결정 필요 없음)
1. **`Bukkit.reload()` 가 끝나기 전에 돌아온다.** Paper 는 다 끝날 때까지 멈춰 있다. Furnace 는 전역 스레드에 맡기고 바로 돌아온다(여러 스레드가 도는 서버라 부른 스레드를 붙잡으면 교착 위험). 부른 뒤 바로 "다시 켜진 플러그인"을 찾는 플러그인은 드물다.
2. **`/reload permissions`, `/reload commands`** (Paper 하위 명령)는 아직 없다. 대신 `/reload config`·`/reload plugins` 가 있다.
3. **`motd`·`difficulty`** 는 바뀐 경우에만 다시 적용한다(Paper 는 늘 다시 적용). 결과는 같다.
4. **PlugMan 은 `plugins/` 바로 아래 jar 만 찾는다**(PlugMan 코드가 `new File("plugins")` 를 박아 둠). `plugins/` 아래 하위 폴더에 둔 jar 는 PlugMan 으로 못 올린다 — Paper 도 같다.
5. **Windows 에서 켜진 플러그인 jar 를 덮어쓰기:** 개발 모드(`plugins.dev-mode=true`)가 아니면 jar 가 잠겨 있을 수 있다. 그때는 `/plugman unload` → jar 바꾸기 → `/plugman load` 순서로 하거나 개발 모드를 켠다. 리눅스 서버는 상관없다.
6. **플러그인 하나만 다시 읽을 때** Paper 수명주기 `COMMANDS` 이벤트를 다시 쏘지 않는다(Brigadier 로 명령을 올리는 Paper 플러그인은 서버 재시작 때 명령이 확실히 올라간다). Paper 자체도 PlugMan 류 리로드는 공식 지원하지 않는다.
7. **가정:** Paper 플러그인(paper-plugin.yml)의 옛 bootstrapper 가 남아 있으면 새 클래스로더 것이 아니면 무시한다 — Paper 소스로 확인 못 함.

## 함께 고친 것 (모든 플러그인에 해당)
- 같은 명령 객체를 이름·별칭마다 따로 `register` 하면 앞 이름이 지워지던 버그(PlugMan 의 `/plugman` 이 안 잡히던 원인). Paper 처럼 이름이 더해진다.
- `CraftServer` 에 Paper 의 `commandMap` 필드와 `syncCommands()` 메서드를 넣었다 — 명령 관리 플러그인들이 리플렉션으로 많이 쓴다.

**추천:** 그대로 둠. 1·2번은 쓰는 플러그인이 나오면 그때 채운다.
