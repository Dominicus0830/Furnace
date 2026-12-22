# 바닐라 블록 걸개 — `Furnace.blockHooks()`

블록 종류(예 `minecraft:wheat`)에 `BlockHook` 을 걸면 그 블록의 반응에 코드를 끼운다. `true`(오른쪽 클릭은 `PASS` 아닌 값)를 돌려주면 바닐라 반응을 하지 않는다.

```java
Furnace.server().blockHooks().register(plugin, "minecraft:wheat", new BlockHook() {
    @Override public boolean randomTick(World world, BlockPos pos, BlockData block) { return true; }  // 밀이 안 자란다
});
```

| 메서드 | 자리 | 비고 |
|---|---|---|
| `randomTick` | 무작위 틱 | 바닐라에서 무작위 틱을 받는 상태에만 |
| `scheduledTick` | 블록 예약 틱 | 유체 흐름은 제외 |
| `neighborChanged` | 이웃 갱신(레드스톤 신호) | 모양 갱신은 `BlockPhysicsEvent` |
| `use` | 오른쪽 클릭 | 웅크리고 손에 뭔가 들었으면 안 불림 |
| `stepOn` | 엔티티·플레이어 디딤 | 자주 불린다 |

- 등록이 없으면 바닐라 길만 돈다(자리마다 volatile 읽기 하나). 플러그인이 꺼지면 함께 내려간다.
- `CustomBlocks` 사용자 블록 칸에는 불리지 않는다(그쪽은 `CustomBlockBehavior`).
- 여러 플러그인이 같은 블록에 걸면 등록 순서로 불리고, 하나라도 막으면 막는다. 예외는 기록하고 바닐라를 이어간다.
