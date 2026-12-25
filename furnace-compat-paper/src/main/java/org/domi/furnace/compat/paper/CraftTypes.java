// ItemType·BlockType 인스턴스의 한 곳: API 상수와 Registry.ITEM·BLOCK 이 같은 객체를 돌려준다.
// 인터페이스 상수 초기화가 Registry 초기화 도중에 불릴 수 있어(CraftItemType 생성 → ItemType 초기화) Registry 를 거치지 않고, 잠금 없이 만든다.
package org.domi.furnace.compat.paper;

import java.util.concurrent.atomic.AtomicReferenceArray;
import org.bukkit.Material;
import org.bukkit.block.BlockType;
import org.bukkit.inventory.ItemType;

public final class CraftTypes {

    private static final AtomicReferenceArray<ItemType> ITEMS = new AtomicReferenceArray<>(Material.values().length);
    private static final AtomicReferenceArray<BlockType> BLOCKS = new AtomicReferenceArray<>(Material.values().length);

    private CraftTypes() {}

    public static ItemType item(Material material) {
        int i = material.ordinal();
        ItemType type = ITEMS.get(i);
        if (type != null) return type;
        ITEMS.compareAndSet(i, null, new org.bukkit.craftbukkit.inventory.CraftItemType<>(material));
        return ITEMS.get(i);
    }

    public static BlockType block(Material material) {
        int i = material.ordinal();
        BlockType type = BLOCKS.get(i);
        if (type != null) return type;
        BLOCKS.compareAndSet(i, null, new org.bukkit.craftbukkit.block.CraftBlockType<>(material));
        return BLOCKS.get(i);
    }

    /** 상수 이름으로(상수의 선언 형이 받는 형을 정한다). */
    @SuppressWarnings("unchecked")
    public static <T extends ItemType> T item(String name) { return (T) item(Material.valueOf(name)); }

    @SuppressWarnings("unchecked")
    public static <T extends BlockType> T block(String name) { return (T) block(Material.valueOf(name)); }
}
