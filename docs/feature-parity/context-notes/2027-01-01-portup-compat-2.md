# 1.20.1 → 1.21.1 플러그인 쪽 윗판 후보 (2027-01-01)

출처: ver/1.20.1 의 `context-notes/2026-12-26-1201-item-meta.md` "1.21.x 에서 볼 것" 표,
공급기 이벤트, 준비·배치 이벤트 자리, `2026-12-26-1201-world.md` 의 청크 올리기·setType.

## 고친 것
- keybind·selector 글을 평문으로 바꾸기, 프로필 이름 대소문자와 오프라인 서버의 스킨 조회
- 던지는 물약 쓰는 시간, ItemFactory 의 enchantItem·enchantWithLevels
- 넣기 전 손질 콜백 안의 `isValid` 는 거짓
- 공급기가 용기에 넣을 때 InventoryMoveItemEvent
- 마법을 못 붙이는 아이템에도 PrepareItemEnchantEvent(취소 상태)
- 주 스레드의 World#loadChunk 멈춤, 꺼진 청크의 setType(종류, false) 예외
- 데이터 값이 있는 옛 재료(LEGACY_), v 가 없는 옛 아이템 맵
- 블록 상태 getSnapshotNBT 의 블록 엔티티 전체 꼴
- 설정 파일(yaml) 글자 모양과 MemorySection 의 참조 유지

## 1.21.1 에는 해당 없거나 이미 같은 것
- ItemStack 하위 클래스 clone: Paper 1.21.1 도 craftDelegate 를 복제해 하위 클래스가 사라진다.
- 갑옷 거치대·배·걸이·광산 수레·엔드 수정 배치 이벤트: 누른 블록 위치를 넘기고 넣기 전에 부른다.

## 확인 방법과 남은 것
- yaml 은 `YamlConfigurationTextTest` 의 장면을 Paper 1.21.1 Bukkit API 로 돌린 글과 견준다(1.20.1 정답과 글자까지 같았다).
- 글 JSON 의 자료형 검사는 옮기지 않았다(1.21 은 codec 으로 읽는다). Paper 와 견주지 않았다.
- 실제 플러그인을 올린 확인은 병합 전 한 번 더 한다.
