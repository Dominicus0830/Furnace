// 플레이어가 아닌 생물의 아이템 사용(바닐라 Item·ItemStack 의 getUseDuration·getUseAnimation·useOnRelease·finishUsingItem). 플레이어는 Consuming·RangedWeapons 가 맡는다.
package org.domi.furnace.server.entity;

import org.domi.furnace.server.item.ItemTools;

public final class MobItemUse {
    private MobItemUse() { }

    /** 바닐라 UseAnim 중 몹 사용 효과가 쓰는 것. */
    public enum Anim { NONE, EAT, DRINK, BLOCK, BOW, SPEAR, CROSSBOW, SPYGLASS, TOOT_HORN, BRUSH }

    private static String name(ItemStack s) { return s.isEmpty() ? "minecraft:air" : ItemTools.itemName(s); }

    /** ItemStack.getUseDuration(entity): 활·삼지창·막는 아이템 72000, 쇠뇌 장전+3, 망원경 1200, 솔 200, 꾸러미 200, 엔더의 눈 0, 뿔은 악기, 그 밖은 consumable 의 시간(없으면 0). */
    public static int duration(ItemStack s) {
        switch (name(s)) {
            case "minecraft:bow", "minecraft:trident": return 72000;
            case "minecraft:crossbow": return RangedWeapons.crossbowUseDuration(s);
            case "minecraft:spyglass": return 1200;
            case "minecraft:brush": return 200;
            case "minecraft:ender_eye": return 0;
            case "minecraft:goat_horn": {
                var inst = ItemEffects.instrumentOf(s);   // InstrumentItem: 악기가 없으면 0
                return inst == null ? 0 : inst.useDuration();
            }
            default: break;
        }
        if (org.domi.furnace.server.menu.BundleContents.isBundle(s)) return Bundles.USE_TICKS;
        var c = Consumables.of(s);
        if (c != null) return Consumables.consumeTicks(c);
        return org.domi.furnace.server.item.BlocksAttacks.of(s) != null ? Shields.USE_DURATION : 0;
    }

    /** ItemStack.getUseAnimation. */
    public static Anim anim(ItemStack s) {
        return switch (name(s)) {
            case "minecraft:bow" -> Anim.BOW;
            case "minecraft:crossbow" -> Anim.CROSSBOW;
            case "minecraft:trident" -> Anim.SPEAR;
            case "minecraft:spyglass" -> Anim.SPYGLASS;
            case "minecraft:brush" -> Anim.BRUSH;
            case "minecraft:goat_horn" -> Anim.TOOT_HORN;
            default -> {
                var c = Consumables.of(s);
                yield c == null ? (org.domi.furnace.server.item.BlocksAttacks.of(s) != null ? Anim.BLOCK : Anim.NONE) : Anim.valueOf(Consumables.animation(c).toUpperCase(java.util.Locale.ROOT));
            }
        };
    }

    /** ItemStack.useOnRelease: 쇠뇌만. */
    public static boolean useOnRelease(ItemStack s) { return name(s).equals("minecraft:crossbow"); }

    /**
     * ItemStack.finishUsingItem(level, entity) — 플레이어가 아닌 생물. 돌려준 것이 손에 들 스택이다(서버 스택은 불변이라 바닐라의 제자리 consume 을
     * 줄인 새 스택으로 돌려준다). 같은 객체면 손을 바꾸지 않는다.
     */
    public static ItemStack finish(LivingEntity e, ItemStack s) { return Consumables.finishUsing(ItemUser.of(e), s); }
}
