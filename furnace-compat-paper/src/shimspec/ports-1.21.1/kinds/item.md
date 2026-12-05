# kind=item — NMS ItemStack 이 받는 쪽인 줄 (2026-12-05)

```
class net.minecraft.world.item.ItemStack = item.ItemTools kind=item
  isDamageableItem()Z -> isDamageable check=pure
  setPopTime(I)V -> withPopTime check=pure write      # (예) 고치는 줄
```

- 서버 `ItemStack` 은 행동 없는 불변 레코드라 서버 쪽은 **정적 메서드** `서버클래스.메서드(서버 ItemStack, 인자…)` 다(`ItemTools`·`Stacks`·`EnchantTools` 등).
- 호환 스텁이 그 NMS 스택의 그 순간 값(종류·개수·컴포넌트)을 api `ItemStack` 으로 복사해 넘긴다(`Peers.itemSelf`, null 이면 바닐라처럼 NullPointerException). 서버가 `PortKinds.item` 으로 서버 스택을 만든다. 복사 값이라 스레드 소유가 없어 검사는 `pure` 만.
- **write**: 바닐라가 제 스택을 고치는 void 멤버. 서버 메서드는 새 서버 `ItemStack` 을 돌려주고, 호환이 그 값을 NMS 스택에 되쓴다(`Peers.itemBack` → `furnaceSet`, 칸에 든 스택이면 칸 변경도 알린다). 값이 같으면 건드리지 않고, `ItemStack.EMPTY` 는 고치지 않는다. 바닐라 반환이 있는 고치는 멤버(copyAndClear·consumeAndReturn 등)는 아직 안 됨 — 손 shim 몸통으로 쓰거나 다음 PR.
- 인자: pure 줄 규칙(레벨 금지) — 원시형·String·값 kind·BlockState(상태 번호). 엔티티를 받는 줄(consume·hurtAndBreak·getUseDuration 등)은 그 엔티티 주인 스레드에서 돌아야 해 아직 안 됨.
- 서버 짝이 없는 멤버는 영역 4(아이템) 스레드가 서버 정적 메서드에 바닐라 몸통을 채운 뒤 줄을 넣는다.
- 시험: `PortSpecItemTest`(규칙·생성 몸통), `PortBridgeItemSelfTest`(실행).
