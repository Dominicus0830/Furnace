# PlayerLoginEvent 를 로그인 단계로 (2026-12-23)

ProtocolLib 리스너가 로그인·설정 단계에서 받는 플레이어 이름이 `UNKNOWN[주소]` 이던 차이의 원인은 서버가 플레이어 객체를 설정이 끝난 뒤에 주던 것이다.

## Paper 1.21.1 (바이트코드·실제 서버로 확인)
- `PlayerList.canPlayerLogin`: 같은 계정의 옛 접속 내보내기 → `new ServerPlayer` → `PlayerLoginEvent`(밴·화이트리스트·IP 밴·만석 결과가 처음 값) → 거부면 로그인 단계 끊기.
  그 뒤 요청한 쿠키 기다리기 → 압축 → 로그인 성공. 월드에 들어갈 때 같은 객체를 쓴다. 그때까지 `ServerPlayer#connection` 은 null 이다.
- ProtocolLib 5.4.0 이 보는 플레이어: 핸드셰이크·상태 조회·로그인 시작은 Paper 도 임시 플레이어(`UNKNOWN[주소]`)이고, 압축 알림부터 진짜 플레이어다.
  즉 이름으로 거르는 플러그인은 Paper 에서도 로그인 시작 패킷의 이름을 읽어야 한다.

## 구조
- 새 이벤트 `PlayerAdmitEvent`(전역 스레드, `ConnectionHandler#checkLogin`) — Bukkit `PlayerLoginEvent` 가 여기에 이어진다. `PlayerCreateEvent` 는 그대로(저장 데이터를 읽은 뒤).
  듣는 플러그인이 없으면 전역 스레드로 넘기지 않고 플레이어도 예전처럼 설정 단계에서 만든다.
- 그 플레이어(`Player#entering`)에게 보낸 것은 월드에 들어갈 때까지 모은다. Paper 는 버린다(연결이 null) — 점수판·보스바를 붙인 상태와 화면이 어긋나지 않게 모으는 쪽을 골랐다.
- 호환 계층은 이 CraftPlayer 를 접속자 표가 아니라 `Compat.State#entering` 에 둔다. 접속자 표는 UUID 하나에 객체 하나라, 먼저 접속해 있는 같은 계정의 객체를 밀어내면 안 된다.
- 설정 단계로 되돌아갔다 다시 들어오는 접속은 새 객체라 월드에 들어가기 직전에 한 번 더 부른다(예전과 같음, Paper 는 부르지 않는다).

## 함정
- 로그인 단계에서 `ServerPlayer#connection` 을 만들어 주면 플레이 패킷 걸개가 너무 일찍 걸려 게임 중 나가는 패킷이 하나도 안 보였다. Paper 처럼 null 이어야 한다.
- 끊긴 옛 접속의 이벤트가 region 틱에서 늦게 오면(자연 스폰·청크) 접속 중인 사람의 CraftPlayer 가 표에서 밀려나 권한 플러그인이 끼운 객체가 사라졌다(예전부터 있던
  오류). 옛 접속의 객체는 `State#replaced` 에서 준다.

## 시험
`PlayerAdmitEventTest`(서버), `BukkitLoginEventTest`(호환). 실제 ProtocolLib 5.4.0 으로 핸드셰이크·상태·로그인·설정 단계의 모든 종류에서 플레이어 이름과 임시 여부가 Paper 와 같음을 확인했다.
