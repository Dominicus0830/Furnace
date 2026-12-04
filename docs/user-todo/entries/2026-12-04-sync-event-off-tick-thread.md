# 틱 스레드가 아닌 곳에서 부른 "동기" 이벤트를 Paper 처럼 막을까 (2026-12-04)

**결정(도미니코, 2026-12-05): 다) 성공시키되 주 스레드로 넘겨 처리.** 처음엔 코디네이터가 위임으로 "나) Paper 처럼 예외"를 확정했으나, 도미니코가
"처리 성공으로 하는 게 맞지 않나? 오류였던 거잖아"라고 이의를 내고 결정 카드에서 다)를 골랐다.
- 다) 틱 스레드 밖에서 부른 동기 이벤트는 거절하지 않는다. 처리기를 전역 스레드(주 스레드 표시·region 빌림 구간 안)에서 돌리고, 부른 쪽은 끝날 때까지
  기다렸다 결과(취소 여부·바뀐 값)를 받는다. 대가는 비동기 작업이 최대 약 한 틱 기다리는 것. Paper 에서 되는 코드는 그대로 되고, Paper 에서 예외로 실패하던 코드도 된다.
- 막다른 길(전역 작업이 그 비동기 스레드를 막고 기다림)이면 한도(5초, `furnace.compat.syncHopWaitMillis`) 뒤 일을 거둬들이고 Paper 와 같은 예외로 끝낸다(경고 한 줄).
- 종료 중에는 그 자리에서 돈다(Paper 와 같음). 틱 스레드·`PrimaryThread` 표시·플러그인 수명 주기 구간(`LifecycleThread`)은 그 자리에서 돈다.
- Furnace 자체 플러그인 API 의 여러 스레드 허용은 그대로 — 규칙은 Bukkit 동기 이벤트에만.

**구현:**
- PR A(#706): 호환 계층 `SimplePluginManager.callEvent`(플러그인·호환 계층이 직접 부르는 Bukkit 이벤트) → `MainThreadHop`.
- PR B(설계 `furnace/designs/sync-event-guard-2026-12-04.md` 6장): 서버가 내고 EventBridge 가 Bukkit 처리기로 넘기는 이벤트(월드 경계 변경 등)는 callEvent 를 거치지 않는다 —
  버스 `call` 에서 같은 방식으로 넘긴다.

**무엇:** Bukkit 이벤트에는 "동기"(주 스레드에서만 부르는 것)와 "비동기"가 있다. Paper 1.21.1 은 동기 이벤트를 주 스레드가 아닌 곳에서 부르면
`IllegalStateException("… may only be triggered synchronously.")` 을 던진다(`PaperEventManager.callEvent`, Paper 소스에서 확인).

**예:** 플러그인이 비동기 작업(`runTaskAsynchronously`) 안에서 `world.getWorldBorder().setSize(100)` 을 부른다.
- Paper: 경계 이벤트(`WorldBorderBoundsChangeEvent`, 동기)를 부르는 순간 예외 → 경계가 안 바뀌고 플러그인 작업이 예외로 끝난다.
- 지금 Furnace: 예외 없이 이벤트를 그 비동기 스레드에서 돌리고 경계를 바꾼다(이식 다리 P4a 이전부터 같음 — 경계는 스스로 잠그므로 깨지지는 않는다).

같은 차이가 경계뿐 아니라 동기 이벤트 전체에 있다. 지금 Furnace 의 `SimplePluginManager.callEvent` 는 "비동기 이벤트를 주 스레드에서" 만 막고 반대는 막지 않는다 —
Furnace 에는 주 스레드가 하나가 아니라 전역·region 스레드가 여럿이라, Paper 의 "주 스레드" 판정을 그대로 쓰면 region 스레드에서 정상으로 부른 이벤트까지 막히기 때문이다.

**고를 것:**
- **가) 지금대로(막지 않음).** 어디서 불러도 이벤트가 돈다.
- **나) 틱 스레드(전역·region·region 작업 스레드)가 아닌 곳에서 부른 동기 이벤트만 Paper 처럼 예외.** region 스레드에서 부른 것은 그대로 둔다.

**안 바꾸면(가)?** Paper 에서는 예외로 실패할 코드가 Furnace 에서는 성공한다. 그 이벤트의 처리기(다른 플러그인)가 비동기 스레드에서 돌면서 월드·엔티티를 만지면
스레드 소유 규칙 위반이 생길 수 있다(Paper 에서는 아예 일어나지 않는 상황). Paper 용 플러그인은 그 예외를 보고 고쳐졌을 것이라 실제로 이 길을 타는 플러그인은 드물다.

**추천: 나.** 관측 결과가 Paper 와 같아지고(같은 예외 문구), 처리기가 엉뚱한 스레드에서 도는 일을 막는다. 틱 스레드 판정은 서버 쪽 판정(전역·region·region 작업 스레드)을 써서
region 스레드에서 정상으로 부른 이벤트는 그대로 둔다. 정하면 호환 계층 `SimplePluginManager.callEvent` 한 곳과 시험(비동기 스레드에서 경계 바꾸기 → 예외, region·전역 스레드 → 성공)만 바꾸면 된다.
