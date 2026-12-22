# 사용자 아이템 종류 (2026-12-22)

`Furnace#customItems()`(패키지 `org.domi.furnace.api.item.custom`)로 이름·텍스처·최대 개수·동작을 한 번에 등록하고 키로 꺼낸다.

```java
CustomItemType wand = server.customItems().register(this, "test:testitem",
        CustomItemSpec.of("minecraft:stick").name(Text.text("시험 지팡이")).model(1001).maxStackSize(16),
        new ItemBehavior() {
            @Override public ItemUseResult use(ItemUseContext ctx) { ctx.startUsing(72000); return ItemUseResult.CONSUME; }
            @Override public void releaseUsing(ItemUsingContext ctx) { /* ctx.bowPower() */ }
        });
ItemStack three = wand.stack(3);
```

## 1. 모양

- 이름을 `testitem` 으로 주면 키는 `<플러그인 namespace>:testitem`, `test:testitem` 처럼 적으면 그대로다(`minecraft`·`furnace` 이름공간은 안 됨).
- 서버와 클라이언트가 보는 것은 바탕 아이템 + 컴포넌트다. 텍스처는 자원 팩이 바탕 아이템 모델의 `custom_model_data` 번호에 붙인다. 바닐라 블록 상태를 빌리는
  사용자 블록과 달리 번호는 거의 무한하다.
- 스택에는 키가 `custom_data.PublicBukkitValues."furnace:custom_item"` 에 남는다(Paper 도 그대로 보관한다).
- 동작은 `docs/api/item-behaviors.md`. PASS 한 클릭은 바탕 아이템의 바닐라 동작이 된다.
  찾는 순서: `ItemBehaviors` 에 그 키로 직접 건 동작 → 이 종류의 동작 → 아이템 종류로 건 동작.

## 2. 명령

- `/give @s test:testitem 3`, `/give @s test:testitem[max_stack_size=1]`, `/item … with test:testitem` 처럼 아이템을 적는 자리에 키를 쓴다.
  대괄호로 `custom_data` 를 바꿔도 키는 남는다. `/clear @s test:testitem` 은 그 키를 단 것만 지운다.
- 꺼낼 아이템이 하나라도 있으면 아이템 자리의 제안을 서버에 묻게 해서 키도 자동완성에 나온다. 없으면 명령 트리는 바닐라와 같다.
- 클라이언트는 이 키를 모르므로 입력 중에는 빨간 글씨로 보인다. 그대로 보내면 서버가 처리한다. `/clear` 쪽은 자동완성에 키가 나오지 않는다.

## 3. 사용자 블록과 함께

사용자 블록의 아이템도 같은 자리에 같은 키를 쓴다. 이름을 맞추면 하나로 이어진다.

```java
CustomItemType ore = items.register(this, "ruby_ore", CustomItemSpec.of("paper").name(…).model(7));
blocks.register(this, "ruby_ore", CustomBlockSpec.of(carrier).item(ore.stack()), behavior);
```

같은 키에 서로 다른 아이템을 주면 나중 등록이 `IllegalArgumentException` 으로 거절된다. 아이템 종류를 따로 등록하지 않은 블록도 명세의 item 을 키로 `/give` 할 수 있다.

## 4. 등록이 빠질 때

플러그인이 꺼지면 있던 스택은 이름·텍스처를 가진 바탕 아이템으로 남고, 다시 등록하면 동작이 돌아온다. 명세를 바꿔도 이미 나간 스택은 저절로 바뀌지 않는다.
등록이 하나도 없으면 아이템 인자는 바닐라 레지스트리만 본다.

## 5. 아직 없는 것

- 바탕 아이템의 바닐라 쓰임(조합·연료·먹이 재료)을 막는 길, 사용자 아이템을 재료로 정확히 가리는 조합.
- 재사용 대기 묶음(1.21.1 은 아이템 종류마다 하나라 같은 바탕끼리 같이 돈다), 발사기 동작과 키 공유.
