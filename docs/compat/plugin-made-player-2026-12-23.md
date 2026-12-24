# 플러그인이 만든 플레이어 객체를 그대로 접속자로 받기 — 설계 (2026-12-23)

도미니코 결정(2026-12-23): Paper 와 똑같이 받거나, 더 좋거나, 더 많이 지원하는 방향으로. 대상은 `PlayerList#placeNewPlayer`·`canPlayerLogin`·
`onPlayerJoinFinish` 와, 플러그인이 `ServerPlayer`·`Connection`·`ServerGamePacketListenerImpl` 를 상속해 고친 메서드 전부다.

"확인"은 2026-12-23 에 Paper 1.21.1 서버 jar 나 이 저장소 코드를 읽어 본 것이다. "가정"·"잴 것"은 아직 확인하지 않은 것이다.

## 1. 확인한 것

- Paper 에서 플레이어에게 재정의할 수 있는 메서드(`ServerPlayer`·`Player`·`LivingEntity`·`Entity`, final·static·private·합성 제외)는 **857개**, 그중 서버
  코드(Bukkit 구현 제외)가 부르는 것이 **741개**다.
  - **303개는 이 네 클래스 안에서만** 불린다(`aiStep`·`travel` 처럼 한 틱의 안쪽 단계).
  - **438개는 바깥에서도** 불린다. 이름으로 나누면 값을 묻는 것(`get`·`is`·`can` 등) 약 210개, 일을 하는 것 약 228개.
- 우리 전체 껍데기에서 이 857개 중 부르자마자 예외인 것은 **9개**뿐이다(`doTick`·`aiStep`·`jumpFromGround`·`restoreFrom` 둘·`setLevelCallback`·
  구역 자리 두 개·서버가 안 부르는 것 하나). 나머지는 몸통이 있다. 다만 접속한 플레이어일 때만 거절하는 몸통은 이 숫자에 안 잡힌다.
- Paper 에서 `Connection#tick` 을 부르는 곳은 `ServerConnectionListener#tick` 하나이고, 접속한 플레이어의 `doTick` 은 거기서 시작한다. 플러그인이 만든
  `Connection` 은 그 목록에 없으니 **서버는 가짜 플레이어의 `tick()` 만 부르고 `doTick()` 은 부르지 않는다**(플러그인이 `tick()` 안에서 직접 부른다).
  생존 확인 패킷과 방치 쫓아내기도 그 길에 있어 가짜 플레이어에게는 돌지 않는다.
- 우리 서버의 `Player`·`PlayerVitals` 는 `final` 이고, 플레이어 한 틱은 `Region` 의 고리 안에 펼쳐져 있다. 바닐라 메서드 하나하나와 1:1 이 아니다.
- 플러그인이 `new ServerPlayer(…)` 를 하면 이미 서버 `Player`(월드 밖, `Player.detached`)가 만들어지고, 그 Bukkit 객체의 `getHandle()` 은 플러그인의 객체다.

## 2. 뼈대

**플러그인의 객체가 끝까지 그 플레이어의 손잡이다.** 값(자리·체력·인벤토리)은 서버 `Player` 한 벌에만 있고, 행동은 플러그인 객체에서 시작한다.

```
진짜 플레이어:   Region 틱 ──> 서버의 플레이어 틱 (지금 그대로)
플러그인 플레이어: Region 틱 ──> 객체.tick() ──> 재정의, 또는 Paper 몸통 ──> 안쪽 메서드도 객체를 거쳐 부름 ──> 값은 서버 Player
                 블록·몹·명령 ──> DrivenPlayer 의 메서드 ──> 객체.hurt()/push()/… ──> 위와 같음
```

| 갈래 | 수 | 재정의가 도는 까닭 |
|---|---|---|
| 안쪽에서만 불리는 것 | 303 | 기본 몸통으로 **Paper 몸통을 그 객체 위에서** 돈다. 안쪽 호출이 원래 가상 호출이라 따로 이을 것이 없다 |
| 바깥에서도 불리는 것 | 438 | 서버 쪽 입구를 `DrivenPlayer` 가 가로채 객체로 보낸다(4장). 하나씩 이어야 한다 |
| 서버가 안 부르는 것 | 116 | 플러그인이 직접 부르면 그대로 자기 메서드다 |

기존 엔티티 걸개(`EntityHooks`, 7개 메서드)를 늘리는 길은 버린다. 741개 자리마다 걸개를 적어야 하고, 안쪽 303개는 서버의 틱이 바닐라와 다르게 나뉘어 있어
걸 자리가 없는 것이 많다.

## 3. 한 틱

`Region` 의 플레이어 고리 머리에서 한 번만 갈라진다: `if (p.driven())` 이면 `tickDriven(p)`.

- **서버가 계속 하는 것:** 끊김 처리, 맡긴 작업(`drainOwnerTasks`), 플러그인의 월드 이동, 다른 region 으로 넘기기, 청크 구독, 보임·추적.
- **객체에 맡기는 것:** `객체.tick()` 한 번. 재정의가 없으면 Paper 의 `ServerPlayer#tick` 몸통이 돈다. `doTick()` 은 1장대로 서버가 부르지 않는다.
- **돌지 않는 것(Paper 도 안 돈다):** 생존 확인, 방치 쫓아내기, 이동 패킷 검사, 클라이언트 이동 대기열.

두 번 도는 것이 없어야 한다: `tickDriven` 은 서버의 `tickVitals`·`motion`·`PlayerFire`·`Consuming` 등을 부르지 않는다. Paper 몸통이 그 일을 한다. 어느 쪽이 무엇을
하는지는 구현 때 `Region` 고리의 줄마다 표로 적고, 표에 없는 줄이 생기면 시험이 실패하게 한다.

자리 옮기기는 Paper 처럼 서버가 정한다. 객체의 `move`·`setPos` 가 서버 자리를 바로 바꾸고 다른 사람 화면에는 추적이 알린다.

**겹치는 작업:** "Fix entity methods refused for players" 스레드가 `tick`·`baseTick`·`rideTick`·`doTick`·`aiStep` 의 기본 몸통을 만든다(월드 밖 플레이어, 다음에
접속한 플레이어). 여기서는 다시 만들지 않고 그 몸통을 `super.tick()` 으로 쓴다. 필요한 조건은 하나, **안쪽 단계를 객체의 가상 호출로 부르는 것**이다.

## 4. 바깥에서 부르는 입구

`Player` 의 `final` 을 떼고 서버에 하위 클래스 `DrivenPlayer` 를 둔다. `PlayerVitals` 도 같은 식으로 `DrivenVitals`. 플러그인이 만든 플레이어는 월드 밖일 때부터
이 클래스로 만든다(생성자 안에서는 플러그인 클래스를 아직 모르므로 모두). 어떤 메서드가 재정의됐는지는 `adoptHandle` 때 클래스마다 한 번 구한다.

- `DrivenPlayer.hurt(…)` 류는 그 메서드가 재정의됐으면 객체를 부르고, 아니면 Paper 몸통(안쪽 재정의가 있을 때)이나 서버 몸통으로 간다.
- 재정의 안의 `super.hurt(…)` 는 가로채지 않는 기본 몸통으로 간다. 다시 돌아 들어오지 않게 하는 방식은 `EntityHooks` 의 `hurtDefault` 와 같다.
- 값을 묻는 210개는 서버가 그 값을 쓰는 자리가 있을 때만 잇는다. 필드로 바로 읽는 자리는 메서드 호출로 바꾼다.

**빠뜨리지 않는 장치.** 741개마다 한 줄인 표를 둔다: `안쪽`(저절로 됨) / `이음`(어느 서버 메서드) / `쓸 자리 없음`(까닭) / `아직`. `아직` 수는 늘어나면 시험이
실패한다. 플러그인이 `아직` 메서드를 재정의했으면 클래스마다 한 번 콘솔에 이름을 알린다(지금 `NmsEntityOverrides` 의 알림과 같다). 조용히 무시하지 않는다.

표는 `furnace-compat-paper/src/main/resources/furnace-compat-nms/driven-player-1.21.1.tsv`(857줄)다. 상태 `todo` 수는 `DrivenPlayerMethodTableTest`, 껍데기와 빠짐없이
맞는지는 `DrivenPlayerShellMethodsTest`(fullShellsTest)가 본다. 위 콘솔 알림은 가짜 플레이어가 접속자가 되는 3단계에서 붙인다(2단계까지는 서버가 그 객체를 부를 일이 없다).

## 5. 접속과 패킷

- 가짜 접속도 `ConnectionHandler` 하나를 가진다. 창·인벤토리·퇴장·저장이 거기 있기 때문이다. 통로는 소켓 없이 네티 이벤트 루프에 등록한 `DrivenChannel` 이다.
- 서버가 보내는 패킷은 `객체.connection.send(…)` → 플러그인 `Connection.send(…)` 로 간다. 둘 중 하나라도 재정의됐을 때만 NMS 패킷으로 바꾼다.
- 재정의한 `send` 가 빈 몸통이면(클래스 파일로 판정) 패킷을 만들지도 않는다. 봇 플러그인이 흔히 이렇게 할 것이라는 가정이며, 아니어도 결과는 같다.
- 재정의도 없고 통로에 플러그인 처리기도 없으면 버린다. Paper 는 쌓아 두어 메모리가 샐 수 있다(`EmbeddedChannel` 일 때). 결과는 같고 덜 샌다.
- 플러그인이 나중에 `player.connection` 필드를 자기 객체로 바꾸면 그 객체를 쓴다.

## 6. placeNewPlayer 의 차례와 스레드

Paper 의 차례를 지킨다: 저장 읽기 → 자리 정하기와 `PlayerSpawnLocationEvent` → 처리기 만들기 → 첫 패킷들 → 접속자 목록 → 월드에 넣기 → 탈것 → `PlayerJoinEvent`.
지금 `onEnterPlay` 가 이 일을 하므로 같은 함수를 쓰고, 새 `Player` 를 만드는 대신 이미 있는 객체를 받게 한다.

| 부른 곳 | 돌아올 때 |
|---|---|
| 전역(주) 스레드 | 다 끝나 있다. 월드 넣기는 그 region 에 맡기고 기다린다(지금 접속과 같은 길) |
| 들어갈 자리의 region 틱 | 다 끝나 있다 |
| 다른 region 의 틱 | 목록에는 있고 월드 넣기는 곧 끝난다. 두 region 이 서로 기다리면 멈추기 때문이다. Paper 와 다른 점으로 적는다 |
| 그 밖의 스레드 | 전역 스레드로 넘기고 기다린다 |

- 같은 UUID 가 접속 중이면 Paper 의 `placeNewPlayer` 는 막지 않는다(막는 곳은 로그인). 우리는 목록·추적이 UUID·번호로 한 명을 전제하므로 앞 사람을 내보내고 넣는다.
- 나가기는 `PlayerList#remove`·`connection.disconnect`·`kick` 이 모두 지금의 퇴장 길로 간다. 저장도 Paper 처럼 그 UUID 파일에 한다.
- 되살아나기는 이미 같은 객체를 다시 쓰므로(`player-lifecycle-chat-signing-2026-12-23.md`) 재정의가 그대로 남는다.
- 플러그인이 꺼지면 그 플러그인 클래스로 만든 플레이어를 내보낸다. 안 그러면 닫힌 클래스 로더를 매 틱 부른다. Paper 에는 없는 안전장치다.

### 3단계에서 실제로 된 것과 Paper 와 다른 점 (2026-12-23)

- 서버: 소켓 없는 `DrivenChannel` 과 보통 접속 길(`ConnectionHandler#onEnterPlay`)을 그대로 쓴다. 틱 스레드(전역·region)에서 부르면 돌아올 때 접속자 목록·접속 이벤트까지 끝나 있고, 월드(region) 편입은 곧 뒤따른다. 그 밖의 스레드는 전역 스레드가 끝낼 때까지 기다린다.
- region 틱에서 불러도 그 자리에서 한다(위 표의 "다른 region" 도 같다 — 편입은 뒤따른다). 접속 이벤트는 부른 스레드에서 난다.
- 같은 UUID 가 접속 중이거나 그 저장이 아직 나가는 중이면 앞 사람을 내보낸 뒤 들어가며, 이때는 돌아온 뒤에 끝난다(틱 스레드는 기다리지 않는다).
- 플러그인이 넘긴 `Connection` 객체는 `send` 를 재정의했을 때만 서버 패킷을 받는다(6단계, `PluginConnectionTap`). 부르는 곳은 그 접속의 이벤트 루프다(Paper 는 보내는 스레드). `player.connection` 은 Furnace 가 만든 것이고, 플러그인이 나중에 자기 처리기로 바꿔도 서버는 그 `send` 를 부르지 않는다.
- 하위 클래스의 재정의는 아직 서버가 부르지 않는다. 접속 때 클래스마다 한 번 콘솔에 알린다. 그 전까지 서버는 이 플레이어를 보통 플레이어처럼 틱한다(4단계가 바꾼다).
- Paper `placeNewPlayer` 처럼 Bukkit `PlayerLoginEvent` 는 부르지 않는다. Furnace `PlayerCreateEvent` 는 부르며 `pluginMade()` 로 구별한다.
- 플러그인이 꺼질 때 내보내는 안전장치는 서버가 플러그인 클래스를 부르기 시작하는 4단계에서 넣는다.

## 7. 진짜 플레이어 300~500명일 때 느려지지 않는지

**느려질 수 있는 곳은 셋이다.** ① 틱 고리 머리의 검사 한 번(플레이어마다 틱마다), ② `Player.send` 의 검사 한 번, ③ `final` 을 떼어 생기는 가상 호출. ③은 하위 클래스가 실리지
않은 동안 JIT 가 직접 호출로 만든다고 기대하지만, 첫 가짜 플레이어가 생기면 다시 컴파일한다. 그래서 가짜가 있을 때와 없을 때를 모두 잰다.

**네 가지를 견준다**

| 이름 | 무엇 |
|---|---|
| A | 바꾸기 전 커밋, 진짜 300·400·500명 |
| B | 바꾼 커밋, 가짜 없음, 같은 수 |
| C | 바꾼 커밋, 가짜 1명(하위 클래스가 실린 상태) |
| D | 바꾼 커밋, 가짜 50명(매 틱 `super.tick()`·`doTick()` 을 부르는 시험 플러그인) |

**재는 법**

1. **틱만(클라우드·러너, 틱 길을 고치는 PR 마다):** `python3 tools/bench/ab.py <전> <후> --bench ManyPlayersTickBench`(`docs/testing/bench.md`). 모두 한 region 에 모인 `crowd` 와
   10명씩 흩어진 `spread`. region 스레드의 CPU 시간·할당과 플레이어 처리 단계를 따로 적는다.
2. **진짜 접속(러너, 3·7단계에서):** `tools/bot-test/chunkrate/w60.js` 를 늘려 300·500명을 붙인다. 60명용으로 만든 도구라 500명을 버티는지는 **잴 것**이고, 봇이 먼저 막히면 봇을
   여러 프로세스로 나눈다.
3. 실행마다 새 JVM, 차례는 A B B A.

**A 를 A 와 견준 흔들림(2026-12-23, 4코어 클라우드, `crowd`, 예열 250틱 뒤 300틱, 같은 커밋 네 번):**

| 사람 | 틱 CPU p50 | 플레이어 처리 p50 | 할당/틱 p50 |
|---|---|---|---|
| 300 | 16.3~18.9 ms | 5.8~7.1 ms | 4.39~4.88 MB |
| 500 | 31.7~37.4 ms | 9.9~12.2 ms | 9.70~10.46 MB |

같은 코드가 실행마다 시간은 15~23%, 할당은 8~11% 다르다(가장 큰 값과 작은 값). 그래서 1% 차이는 몇 번 재서는 안 보인다. 판정은 이렇게 한다.

- **통과:** `--rounds 5` 이상(한 쪽에 열 번)에서 B 와 C 의 틱 CPU·플레이어 처리 중앙값이 A 보다 3% 넘게 늘지 않는다. 넘으면 바퀴를 두 배로 늘려 다시 재고, 그래도 넘으면 병합하지 않는다.
- **작은 차이는 기계 코드로 본다:** 뜨거운 메서드(`x`·`y`·`z`·`send`·`vitals`)가 하위 클래스가 실린 뒤에도 직접 호출로 합쳐지는지 `-XX:+PrintInlining` 으로 확인해 PR 에 적는다.
  합쳐지지 않으면 그 메서드를 `final` 로 되돌린다. 시간으로 못 재는 1~2% 는 이쪽이 막는다.
- D 는 통과·탈락 없이 가짜 한 명의 틱 비용만 적는다.

## 8. 나눠서 병합하는 차례

| 단계 | 내용 | 끝났다고 보는 기준 |
|---|---|---|
| 0 | 틱 기본 몸통(다른 스레드의 PR) | 월드 밖·접속한 플레이어의 `tick` 류가 예외 없이 돌고 안쪽이 가상 호출 |
| 1 | 7장의 재는 도구와 A 숫자(끝, 2026-12-23) | 서버 동작 변화 없음. 흔들림은 7장 표 |
| 2 | `final` 떼기, `DrivenPlayer`·`DrivenVitals` 빈 껍데기, 741개 표와 시험 | B·C 통과 |
| 3 | `placeNewPlayer`·퇴장(재정의 없는 `ServerPlayer`), `DrivenChannel` | 목록·이벤트 차례·청크·저장이 Paper 와 같음, 진짜 접속 300명 B |
| 4 | `tickDriven` 과 이동 | `tick`·`travel`·`aiStep` 재정의가 Paper 와 같은 횟수·차례로 불림 |
| 5 | 일을 하는 입구: 피해·죽음·밀기·타기·아이템·효과(여러 PR) | 표의 `아직` 이 줄어듦, 갈래마다 Paper 와 견줌 |
| 6 | `Connection`·처리기 재정의와 패킷 | 시험 플러그인이 받은 패킷 종류·차례가 Paper 와 같음 |
| 7 | 값을 묻는 입구와 남은 것, 전체 다시 재기 | `아직` 0(또는 까닭이 적힌 것만), 300·500명 B·C 통과 |

남은 shim 표(`fillable-by-owner-2026-12-23.tsv`)에서 이 작업 몫으로 적힌 13개의 자리: (2026-12-23: `canPlayerLogin`·`onPlayerJoinFinish`·`restoreFrom`·`LastSectionPos` 는 다른 스레드가 맡는다)

| 메서드 | 단계 |
|---|---|
| `PlayerList#placeNewPlayer` | 3 (PR 1552) |
| `Player#aiStep`·`jumpFromGround` | 4 |
| `PlayerList#canPlayerLogin`·`onPlayerJoinFinish` | 6 (로그인 처리기 쪽) |
| `restoreFrom` 6개(`Entity`·`ItemEntity`·`PrimedTnt`·`Vex`·`Projectile`·`ServerPlayer`), `ServerPlayer#get/setLastSectionPos` | 7 (가짜 플레이어 전용이 아니다. 원래 단계에 없어 더함) |

3단계까지면 재정의 없는 가짜 플레이어가 접속자로 보이고, 4단계부터 봇이 움직인다. 3단계 전까지는 지금처럼 예외를 던진다. 반쯤 되는 접속을 켜 두지 않는다.

## 9. 시험

- 플러그인 100개 표본에는 `placeNewPlayer` 를 부르는 것이 없다. 그래서 시험 플러그인을 직접 만든다: 재정의 가능한 메서드를 모두 재정의해 이름과 차례를 적고 `super` 를 부른다.
  같은 jar 를 Paper 와 Furnace 에 올려 같은 장면(서 있기·걷기·맞기·죽고 되살아나기·물·탈것·월드 이동·나가기)의 기록을 견준다. Paper 쪽은 러너에서 한다.
- 스레드: 여러 region 에서 동시에 넣고 빼기 1,000번, region 경계 걷기, 넣는 도중 플러그인 끄기.

## 10. 아직 확인하지 않은 것

- Paper 몸통을 매 틱 돌릴 때 접속한 플레이어라서 거절하는 자리가 몇 개인지(0단계 PR 이 병합되면 센다).
- 바깥 438개 중 우리 서버에 쓸 자리가 없는 것이 몇 개인지(2단계의 표에서 나온다).
- `ServerPlayer` 를 상속하는 실제 봇 플러그인의 동작. 공개 플러그인 하나를 골라 7단계에서 올려 본다.

## Paper 1.21.1 과 직접 견준 결과 (2026-12-24)

같은 시험 플러그인(`ServerPlayer` 하위 클래스와 `Connection` 하위 클래스를 만들어 `placeNewPlayer`, 접속 뒤 처리자 갈아 끼우기)을 Paper 1.21.1-133 과 Furnace 에서 돌려 로그를 견줬다.

**고친 차이**
- 플러그인의 `Connection`·`ServerGamePacketListenerImpl` 하위 클래스가 만들어지지 않았다(등급 C). 이제 상속된다. 접속시킨 가짜 플레이어에 새 처리자를 다는 생성자도 Paper 처럼 받고, 서버 패킷은 갈아 끼운 처리자의 `send` 로 간다.
- 저장이 없는 가짜 플레이어가 플러그인이 둔 자리에 섰다. Paper 는 월드 스폰으로 옮긴다(`spawnRadius` 흩뿌림 포함). 플러그인은 접속 뒤에 옮긴다. 3단계에서 "Paper 는 객체의 지금 자리를 쓴다"고 적은 것은 틀렸다.
- 죽어서 되살아나기를 기다리는 플레이어의 `isDead()` 가 false, `isValid()` 가 true 였다(모든 플레이어).

**같은 것**: 접속 이벤트·`getPlayer`·접속자 목록, `tick()` 만 서버가 부르고 `doTick()` 은 안 부름, `hurt`·`isInvulnerableTo`·`knockback`·`die`·밀림·보임 재정의 불림, 피해·죽음 값과 이벤트, 패킷 받기, 되살아남, 내보내기.

**남은 차이**
- 다른 스레드에서 한 쓰기(`damage`, `knockback`)는 그 플레이어의 region 틱에 적용된다. 부른 바로 뒤에 읽으면 아직 옛 값이다(접속자 전부 같음).
- 갈아 끼운 처리자가 `send(Packet)` 한 칸짜리만 재정의했을 때, Paper 는 두 칸짜리로 보내는 채팅 같은 패킷을 그 재정의로 보내지 않는다. Furnace 는 모두 보낸다.
- 첫 `super.isInvulnerableTo` 는 Paper 월드 설정을 만들며 `Items` 정적 값 경고가 한 번 나고 그 틱이 늦어진다(플러그인이 `paperConfig()` 를 읽을 때 공통).

**공개 플러그인이 재정의하는 것**
- tanyaofei/minecraft-fakeplayer(1.21): `placeNewPlayer` 를 쓴다. `ServerPlayer` 는 상속하지 않고 `doTick()` 을 직접 부른다. `Connection`(`send`, `isConnected`)과 처리자(`send`)를 상속한다 — 위에서 이었다. 표의 todo 가운데 새로 이을 것은 없다.
- Citizens2: `ServerPlayer` 를 상속하지만(`EntityHumanNPC`) `placeNewPlayer` 로 접속시키는지는 확인하지 못했다. 최신 버전 소스에서 본 재정의 중 아직 안 이은 것: `push`, `causeFallDamage`, `onClimbable`, `getBukkitEntity`, `broadcastToPlayer`, `getAdvancements`, `getStats`, `getTabListDisplayName`, `getPistonPushReaction`, `remove`.

**안 이은 목록**: `furnace-compat-paper/src/main/resources/furnace-compat-nms/driven-player-1.21.1.tsv` 의 `todo` 430줄. 재정의하면 콘솔에 알린다.
