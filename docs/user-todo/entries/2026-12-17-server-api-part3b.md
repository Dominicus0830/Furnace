# Server API 채우기 3b — Paper 와 다른 점(확인용, 결정 대기 없음)

- `createCommandSender`: Paper 는 명령 소스 이름이 "FeedbackForwardingSender" 이고 권한은 콘솔과 같다. Furnace 는 결과 글을 받는 소스를 RCON 소스 틀(권한 4, 이름은 발신자 이름, 위치는 월드 스폰)로 돌린다. 이제 `RemoteConsoleSender` 꼴 발신자로 `dispatchCommand` 를 부르면 결과 글이 콘솔이 아니라 그 발신자로 간다(전에는 콘솔로 갔다). 다른 OP 에게 알림 방송은 하지 않는다(Paper 와 같다).
- `getServerResourcePack`: 리소스 팩 주소가 비어 있으면 null. 번호는 바닐라처럼 주소의 이름 기반 UUID.
- `reloadData`: 바닐라 `/reload` 와 같은 읽기를 뒤에서 시작하고 바로 돌아온다(Paper 도 같다). 실패하면 서버 로그에 경고.
- `updateResources`: 전역 스레드에서 발전 과제 다시 읽기·태그·레시피·레시피 북을 접속자에게 다시 보낸다.
