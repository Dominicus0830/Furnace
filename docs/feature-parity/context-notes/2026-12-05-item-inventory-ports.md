# 아이템·인벤토리 이식 줄 — 막힌 곳 분석 (2026-12-05)

G4 영역 4 짝 목록(265줄)을 줄마다 서버 메서드 서명으로 훑은 결과:

- **지금 kind 만으로 되는 줄**: 받는 쪽이 없고 원시형만 받는 정적 메서드. `AnvilMenu.calculateIncreasedRepairCost`(이미 있음)와 이번에 더한 `AbstractContainerMenu.getQuickcraftType/Header/Mask`(서버 몸통 `>>2&3`, `&3`, `header&3 | (type&3)<<2` = 바닐라 비트 식). 그 밖에 이런 정적 줄은 없다.
- **원시형만 받는 인스턴스 줄(약 60개)**: `CrafterMenu.isPowered`·`BeaconMenu.setData`·`MerchantOffer` 읽기·쓰기 24개·`Enchantment` 숫자 읽기 5개 등. 받는 쪽 객체가 아직 서버 객체와 이어지지 않아 못 연다.
  - 메뉴 받는 쪽: 서버가 연 창은 `NmsMenus.View` 하나(`AbstractContainerMenu` 직접 상속)라 `instanceof BeaconMenu` 가 거짓이고, 플러그인이 만든 창은 서버 창이 아니다 → 설계 P2b(클래스별 거울·`menu` 검사)와 P2c(플러그인 창)가 먼저다.
  - `MerchantOffer`·`Enchantment`: 호환 쪽 shim 이 거의 없다(`Enchantment` 는 이름만 든 껍데기, `MerchantOffer` 는 껍데기 생성 전). 데이터 팩으로 바뀌는 값이라 "이름으로 서버 등록부에서 찾는" 값 kind 가 필요.
- **ItemStack·Player·Container 를 받는 줄(나머지 약 190개)**: 아이템 값 변환(V1/V3)·`MenuPlayer`·컨테이너 kind 가 필요 — P2b.
- 결론: 이 영역의 큰 몫은 P2b(메뉴 거울 + player/item/container kind) 뒤에 한꺼번에 생성할 수 있다. 줄 생성 도구는 그때 이 짝 목록에서 서명 모양이 같은 것끼리 묶어 만든다.
