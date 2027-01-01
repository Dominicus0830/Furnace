// 메뉴 모양, 곧 위쪽 칸 배치다. 아래쪽은 늘 플레이어 인벤토리다. 키는 마인크래프트 버전과 무관한 레지스트리 이름이다.
package org.domi.furnace.api.menu;

public enum MenuType {
    CHEST_1("minecraft:generic_9x1", 9), CHEST_2("minecraft:generic_9x2", 18), CHEST_3("minecraft:generic_9x3", 27),
    CHEST_4("minecraft:generic_9x4", 36), CHEST_5("minecraft:generic_9x5", 45), CHEST_6("minecraft:generic_9x6", 54),
    /** 3×3 (발사기 모양). */
    DISPENSER("minecraft:generic_3x3", 9),
    /** 가로 5칸 깔때기 모양. */
    HOPPER("minecraft:hopper", 5),
    // 아래는 창 모양만 빌리는 보관함이다(조합·제련은 하지 않는다).
    CRAFTER("minecraft:crafter_3x3", 9),
    FURNACE("minecraft:furnace", 3), BLAST_FURNACE("minecraft:blast_furnace", 3), SMOKER("minecraft:smoker", 3),
    WORKBENCH("minecraft:crafting", 10), ENCHANTING("minecraft:enchantment", 2), BREWING("minecraft:brewing_stand", 5),
    ANVIL("minecraft:anvil", 3), SMITHING("minecraft:smithing", 4), BEACON("minecraft:beacon", 1), LOOM("minecraft:loom", 4),
    CARTOGRAPHY("minecraft:cartography_table", 3), GRINDSTONE("minecraft:grindstone", 3), STONECUTTER("minecraft:stonecutter", 2),
    /** 셜커 상자 모양. 셜커 상자 아이템은 넣을 수 없다. */
    SHULKER_BOX("minecraft:shulker_box", 27),
    /** 플레이어 인벤토리 모양의 보관함: 41칸 가운데 앞 36칸이 9×4 로 보인다. */
    PLAYER("minecraft:generic_9x4", 41),
    /** 독서대의 책 한 칸(아래에 플레이어 인벤토리가 없는 창). */
    LECTERN("minecraft:lectern", 1);

    private final String key;
    private final int size;

    MenuType(String key, int size) {
        this.key = key;
        this.size = size;
    }

    public String key() { return key; }

    /** 위쪽 칸 수. */
    public int size() { return size; }

    /** 한 줄의 칸 수(상자 9, 발사기·제작기 3, 깔때기 5, 그 밖의 작은 창은 칸 수 그대로). */
    public int columns() { return this == DISPENSER || this == CRAFTER ? 3 : this == HOPPER ? 5 : Math.min(size, 9); }

    public int rows() { return size / columns(); }

    /** 줄 수(1~6)로 상자 모양을 고른다. */
    public static MenuType chest(int rows) {
        if (rows < 1 || rows > 6) throw new IllegalArgumentException("chest rows must be 1~6: " + rows);
        return values()[rows - 1];
    }
}
