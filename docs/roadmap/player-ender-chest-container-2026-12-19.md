# NMS 용기 보기: 플레이어 엔더 상자 (설계, 2026-12-19)

수요 순 NMS 던짐 뿌리(`research-2026-12-19-demand-members.tsv`)에서 용기 갈래의 첫 조각이다. InvSee++ 가 `Player#getEnderChestInventory()` 를 부른다.

## 문제
`PlayerEnderChestContainer`(Paper: `SimpleContainer` 하위, 27칸)는 손 클래스가 없어 전체 껍데기의 던지는 몸통이 돌아왔다. 플러그인이 받은 객체를 읽고 쓰면 서버의 실제 엔더 상자와 같이 움직여야 한다.

## 방법 (몹 칸 `NmsEntityContainer` 와 같은 틀)
- 껍데기 `SimpleContainer` 의 Paper 몸통을 그대로 쓴다. 공개 칸 메서드마다 "서버 칸을 읽어 `items` 에 채움 → Paper 몸통 → 달라진 칸을 서버에 씀"을 한 덩어리로 돈다. 이 덩어리를 `NmsContainerSync` 로 뽑아 몹 칸과 엔더 상자가 같이 쓴다.
- `Player#getEnderChestInventory()` 는 손 `Player` 에 둔다(플레이어마다 같은 객체). 접속한 플레이어(`ServerPlayer`)는 `NmsPlayerEnderChest`(서버 `Player.enderChest()` 핸들 — 메서드마다 잠그므로 어느 스레드든 안전), 월드에 없는 플레이어는 Paper 몸통의 제 27칸.
- `fromTag`·`createTag`·`startOpen`·`stopOpen` 은 Paper 몸통이 칸 메서드를 거치므로 따로 묶지 않는다(`ListTag` 가 shim 에 없어 명세에도 못 올린다).
- 명세: `containers.spec` 의 `ref PlayerEnderChestContainer`(생성자 하나), 잠금 파일은 `shimLock` 으로 다시 씀.

## 차이·한계
- 공개 필드 `items` 를 직접 읽는 코드는 마지막 동기화 값을 본다(몹 칸과 같음).
- 열려 있는 창의 클라이언트 동기화는 그 창의 다음 틱 `broadcastChanges`.

## 다음
같은 틀로 `CraftInventory(Container)` 류(InvSee++ 막힘), `PlayerEnderChestContainer.setActiveChest`(엔더 상자 블록 열림 수) 를 잇는다.
