# 1.21.1 받는 쪽 한도 (1.20.1 에서 옮김)

ver/1.20.1 의 PR 1713·1715 를 옮겼다. Paper 에만 있는 제한은 `furnace.properties` 에서 0 으로 끄면 바닐라와 같다(`vanilla` 프리셋도 끈다).
Paper 1.21.1 의 기본값은 호환 모듈의 `GlobalConfiguration`·`WorldConfiguration` 에 옮겨 둔 값으로 확인했고 1.20.1 과 같다.

- 새 C→S 처리를 넣을 때: 열거 값은 범위를 확인하고, 아이템은 `ItemStackCodecs.readFromClient` 로 읽는다. 저장할 것을 만드는 패킷은 크기와 간격을 본다.
- **1.20.1 과 다른 곳**: 아이템은 태그 하나가 아니라 컴포넌트라, 깊이는 읽은 뒤 정규 값의 겹 수로 잰다(`NbtVals.deeperThan`, 448). 읽는 도중에는 아이템 안의 아이템이
  160 번 겹치면 멈춘다. 엔티티 데이터는 `EntityTag` 가 아니라 `entity_data` 컴포넌트지만 거르는 곳은 같다(`EntityStackConfig.updateCustomEntityTag`).
- 압축을 푼 패킷의 상한은 바닐라 값 8 MiB. 한글로 가득 쓴 책 27권이 든 상자가 1,372,039 바이트라(시험에서 잰 값) 둘을 맞바꾸는 클릭은 2 MiB 를 넘는다.
  `connection.bytes-burst` 의 가장 작은 값도 8 MiB 다.
- **탈것 이동(`VehicleMoves`)**: 어긋난 이동은 언제나 되돌리고, 새로 무엇과 겹치거나 안 켜진 청크로 들어가는 이동도 되돌린다(Paper). 너무 빠른 이동의 한도는 바닐라 값(거리² 100).
  몰 때도 `PlayerMoveEvent` 를 부르고, 취소하면 탈것을 옮기기 전 자리로 되돌린다(Paper 는 탈것을 옮긴 자리에 둔다).
- **UDP 질의**: 처리 중 예외는 그 패킷만 버린다(바닐라는 질의 스레드가 끝난다).
- 다르게 둔 것: 서명된 책의 선택자·점수 글은 바닐라처럼 푼다(Paper 기본은 풀지 않음).
