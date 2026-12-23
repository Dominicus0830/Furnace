# 스컬크 덩굴의 퍼짐 객체 (2026-12-23)

- `SculkVeinBlock.veinSpreader`·`sameSpaceSpreader` 는 Paper 안쪽 클래스 `SculkVeinSpreaderConfig` 의 몸통을 그대로 쓴다. 안쪽 클래스는 손 코드에서 이름을 적을 수 없어 `NmsBlockFields.veinSpreader` 가 반사로 만들고 블록마다 한 번 기억한다.
- 스컬크 촉매의 `catalystListener` 는 퍼지는 덩어리 상태가 서버에 있어 아직 잇지 않았다.
