// 바닐라 DyeColor: 번호·이름. (양털 색 등에 쓴다)
package org.domi.furnace.server.entity;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.item.DyeColor")
public enum DyeColor {
    WHITE("white"), ORANGE("orange"), MAGENTA("magenta"), LIGHT_BLUE("light_blue"), YELLOW("yellow"), LIME("lime"), PINK("pink"), GRAY("gray"),
    LIGHT_GRAY("light_gray"), CYAN("cyan"), PURPLE("purple"), BLUE("blue"), BROWN("brown"), GREEN("green"), RED("red"), BLACK("black");

    private final String key;

    DyeColor(String key) { this.key = key; }

    public int id() { return ordinal(); }

    public String key() { return key; }

    /** DyeColor.byId: 범위를 넘으면 흰색(ByIdMap.OutOfBoundsStrategy.ZERO). */
    public static DyeColor byId(int id) { return id >= 0 && id < 16 ? values()[id] : WHITE; }

    /** 염료 섞기 레시피(순서 무관 2칸): 바닐라 crafting_shapeless 중 재료 2개짜리. */
    private static final java.util.Map<Long, DyeColor> MIX = java.util.Map.of(
            mixKey(RED, YELLOW), ORANGE,
            mixKey(RED, WHITE), PINK,
            mixKey(BLACK, WHITE), GRAY,
            mixKey(GRAY, WHITE), LIGHT_GRAY,
            mixKey(GREEN, WHITE), LIME,
            mixKey(BLUE, WHITE), LIGHT_BLUE,
            mixKey(BLUE, GREEN), CYAN,
            mixKey(BLUE, RED), PURPLE,
            mixKey(PURPLE, PINK), MAGENTA);

    private static long mixKey(DyeColor a, DyeColor b) { return Math.min(a.id(), b.id()) * 16L + Math.max(a.id(), b.id()); }

    /** getMixedColor: 두 염료를 섞는 조합법이 있으면 그 색, 없으면 레벨 난수로 둘 중 하나(새끼 양의 털, 고양이·늑대의 목줄 색). */
    public static DyeColor getMixedColor(org.domi.furnace.server.block.RandomSource levelRandom, DyeColor a, DyeColor b) {
        DyeColor mixed = MIX.get(mixKey(a, b));
        if (mixed != null) return mixed;
        return levelRandom.nextBoolean() ? a : b;
    }
}
