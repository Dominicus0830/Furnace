# 접속·화이트리스트·프로필·서버 조회 이벤트 (2026-12-22)

자리는 Paper 1.21.1 바이트코드에서 읽었다. 앞 묶음은 `2026-12-22-entity-events-3.md`.

## 접속
- `AsyncPlayerPreLoginEvent#setPlayerProfile` 의 결과로 접속을 이어 간다. 밴·화이트리스트 검사, 중복 접속 정리, Login Success 가 모두 바뀐 프로필을 쓴다.
- `PlayerPreLoginEvent`(옛 이벤트)는 구독자가 있을 때만 난다. 앞 이벤트가 막은 접속도 이 이벤트까지 오고, 이 이벤트의 답이 이긴다. 전역 스레드에서 부르되 연결 스레드를 세워 두지 않는다.

## 화이트리스트
- `ProfileWhitelistVerifyEvent` 는 화이트리스트가 꺼져 있어도, 접속마다 난다. `kickUnlistedPlayers`(enforce-whitelist)는 이 이벤트를 부르지 않고 목록과 OP 만 본다.
- 막힌 까닭(PlayerLoginEvent 의 result)을 문구의 번역 열쇠로 짐작하던 것을 `PlayerLists.Refusal` 로 바꿨다. 플러그인이 문구를 바꾸면 짐작이 틀리기 때문이다.
- `WhitelistToggleEvent` 는 `PlayerLists.setUsingWhiteList` 한 곳에서 난다. CraftServer 에서 따로 부르면 두 번 난다.

## 프로필 조회
- `PreLookupProfile`·`LookupProfile` 은 이름으로 Mojang 에 물을 때만 난다. 사용자 캐시에 있으면 나지 않는다.
- `PreFillProfile`·`FillProfile` 은 Paper 에서 머리 프로필 확인(`SkullBlockEntity.fetchProfileById`)만 부른다. UUID 만 받는 `fetchProfile(UUID, boolean)` 은 부르지 않으므로 `PlayerProfile#complete` 에는 이벤트가 없다.
- `LookupProfile`·`FillProfile` 에서 바꿀 수 있는 것은 속성뿐이다. Paper 의 보기 객체는 이름·UUID 를 바꾸면 새 프로필을 만들어 원래 결과에 닿지 않는다.
- 처리기는 접속 이벤트 실행기에서 부른다. 머리 확인은 region 스레드가 시작하므로 거기서 바로 부르면 DB 를 읽는 처리기가 틱을 세운다.

## 서버 조회
- 전체 정보의 plugins 칸은 Paper 꼴이다: `이름 on 버전: 플러그인 버전; 플러그인 버전`. 버전 속 세미콜론은 쉼표가 된다.
- 전체 정보 답은 5초 동안 다시 쓰이므로 그 사이에는 이벤트가 없다(Paper 와 같다).

## Paper 와 다르게 남은 것
- Paper 는 접속 전 이벤트 뒤에 스킨이 없으면 늘 세션 서버에 묻는다. 여기서는 처리기가 프로필을 바꾼 경우에만 묻는다. 바꾸지 않은 프로필은 인증 서버나 프록시가 준 그대로라, 프록시가 스킨을 빼고 넘길 때만 차이가 난다.
- 플러그인이 NMS `SkullBlockEntity.fetchGameProfile` 을 직접 부르면 `PreFillProfile`·`FillProfile` 이 나지 않는다.
