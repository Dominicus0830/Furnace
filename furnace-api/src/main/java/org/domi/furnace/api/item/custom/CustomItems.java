// 사용자 아이템 종류 등록(Furnace.server().customItems()). 플러그인이 꺼지면 그 플러그인 몫은 저절로 지워진다.
package org.domi.furnace.api.item.custom;

import java.util.Collection;
import java.util.Optional;
import org.domi.furnace.api.item.ItemBehavior;
import org.domi.furnace.api.item.ItemStack;
import org.domi.furnace.api.plugin.FurnacePlugin;

/**
 * 이름·텍스처·최대 개수·동작을 한 번에 등록하고 키로 꺼낸다.
 * {@snippet :
 * var wand = server.customItems().register(this, "testitem",
 *         CustomItemSpec.of("minecraft:stick").name(Text.text("시험 지팡이")).model(1001).maxStackSize(16),
 *         new ItemBehavior() { ... });
 * inventory.addItem(wand.stack(3));
 * }
 * <p>등록한 키는 {@code /give @s test:testitem}·{@code /item}·{@code /loot … mine} 의 아이템 자리와 {@code /clear} 의 아이템 조건에 그대로 쓴다.
 * 스택에는 사용자 아이템 키({@link org.domi.furnace.api.item.ItemBehaviors#CUSTOM_ITEM_KEY})가 남고 클라이언트는 바탕 아이템으로 본다.
 * <p>등록이 빠지면(플러그인 꺼짐·삭제) 있던 아이템은 이름·텍스처를 가진 바탕 아이템으로 남고, 다시 등록하면 동작이 돌아온다. 이미 나간 스택의 이름·컴포넌트는
 * 명세를 바꿔도 저절로 바뀌지 않는다.
 * <p>같은 이름의 사용자 블록({@link org.domi.furnace.api.world.custom.CustomBlocks})이 있으면 그 아이템이 블록을 놓는다. 이때 블록 명세의 item 은 이 종류의
 * {@link CustomItemType#stack()} 과 같아야 한다(다르면 나중 등록이 거절된다). 같은 키의 {@link org.domi.furnace.api.item.ItemBehaviors} 등록이 있으면 그 동작이 먼저다.
 * <p>등록·조회는 아무 스레드.
 */
public interface CustomItems {

    /**
     * 종류를 등록한다. name 은 {@code testitem}(키는 {@code <플러그인 namespace>:testitem}) 또는 이름공간까지 적은 {@code test:testitem}.
     * 이미 있는 키·쓸 수 없는 이름(minecraft·furnace 이름공간 포함)·모르는 바탕 아이템·맞지 않는 컴포넌트(내구도와 겹치기를 같이)·같은 키의 사용자 블록과 다른
     * 아이템이면 IllegalArgumentException.
     */
    CustomItemType register(FurnacePlugin plugin, String name, CustomItemSpec spec, ItemBehavior behavior);

    /** 동작 없는 종류(재료·장식). */
    default CustomItemType register(FurnacePlugin plugin, String name, CustomItemSpec spec) { return register(plugin, name, spec, new ItemBehavior() {}); }

    /** 이 플러그인의 등록이면 지우고 true. */
    boolean unregister(FurnacePlugin plugin, String name);

    /** 키({@code ns:name})로 찾는다. */
    Optional<CustomItemType> type(String key);

    /** 스택의 종류. 키가 없거나 등록되지 않은 키면 빈 값. */
    Optional<CustomItemType> typeOf(ItemStack stack);

    /** 지금 등록된 종류 전부(복사본). */
    Collection<CustomItemType> types();

    /** 키로 꺼낸 스택 하나 — {@code /give} 가 주는 것과 같다. 아이템이 있는 사용자 블록의 키도 된다. 없으면 빈 값. */
    Optional<ItemStack> stack(String key);
}
