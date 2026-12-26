// 특수 제작 레시피 14종의 매칭·결과·남는 아이템(바닐라 CustomRecipe 계열 + 장식 단지). 바닐라 1.21.1 디컴파일 원본(cyi·cyj·cyl·cys·cyt·cyu·cyv·cyx·czg·czk·czl·czx·czy)을 이식했다.
// 지도 확장(crafting_special_mapextending)은 world/data/map_N.dat 에서 읽은 지도 데이터(MapStore)로 판정한다.
package org.domi.furnace.server.recipe;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.item.BannerPatterns;
import org.domi.furnace.server.item.CraftRemainders;
import org.domi.furnace.server.item.DyedLeather;
import org.domi.furnace.server.item.EnchantTools;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.item.ItemProps;
import org.domi.furnace.server.item.ItemTools;
import org.domi.furnace.server.item.PotionItems;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.io.nbt.NbtIo;
import org.domi.furnace.server.net.io.nbt.NbtList;

@VanillaPort({
        "net.minecraft.world.item.crafting.ArmorDyeRecipe",
        "net.minecraft.world.item.crafting.BannerDuplicateRecipe",
        "net.minecraft.world.item.crafting.BookCloningRecipe",
        "net.minecraft.world.item.crafting.DecoratedPotRecipe",
        "net.minecraft.world.item.crafting.FireworkRocketRecipe",
        "net.minecraft.world.item.crafting.FireworkStarFadeRecipe",
        "net.minecraft.world.item.crafting.FireworkStarRecipe",
        "net.minecraft.world.item.crafting.MapCloningRecipe",
        "net.minecraft.world.item.crafting.MapExtendingRecipe",
        "net.minecraft.world.item.crafting.RepairItemRecipe",
        "net.minecraft.world.item.crafting.ShieldDecorationRecipe",
        "net.minecraft.world.item.crafting.ShulkerBoxColoring",
        "net.minecraft.world.item.crafting.SuspiciousStewRecipe",
        "net.minecraft.world.item.crafting.TippedArrowRecipe"})
public final class SpecialRecipes {

    private SpecialRecipes() { }

    public static final List<String> DYES = List.of("white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray",
            "light_gray", "cyan", "purple", "blue", "brown", "green", "red", "black");
    /** DyeColor.getFireworkColor. */
    public static final int[] FIREWORK = {15790320, 15435844, 12801229, 6719955, 14602026, 4312372, 14188952, 4408131, 11250603, 2651799,
            8073150, 2437522, 5320730, 3887386, 11743532, 1973019};

    // ------------------------------------------------------------------ 아이템 판정

    private static String name(ItemStack s) { return s.isEmpty() ? null : ItemContext.name("minecraft:item", s.itemId()); }

    private static boolean is(ItemStack s, String n) { return !s.isEmpty() && n.equals(name(s)); }

    private static boolean inTag(ItemStack s, String tag) { return !s.isEmpty() && ItemContext.isInTag("minecraft:item", tag, s.itemId()); }

    /** DyeItem 이면 색 번호(0..15), 아니면 -1. */
    public static int dye(ItemStack s) {
        String n = name(s);
        if (n == null || !n.endsWith("_dye")) return -1;
        return DYES.indexOf(n.substring(10, n.length() - 4));
    }

    /** BannerItem 이면 색 번호, 아니면 -1. */
    public static int banner(ItemStack s) {
        String n = name(s);
        if (n == null || !n.endsWith("_banner")) return -1;
        return DYES.indexOf(n.substring(10, n.length() - 7));
    }

    /** ShulkerBoxBlock 의 아이템인가("shulker_box" 또는 "<색>_shulker_box"). */
    private static boolean isShulkerBox(ItemStack s) {
        String n = name(s);
        return n != null && (n.equals("minecraft:shulker_box") || n.endsWith("_shulker_box"));
    }

    private static ItemStack stack(String item, int count) {
        Integer id = ItemContext.id("minecraft:item", item);
        return id == null ? ItemStack.EMPTY : new ItemStack(id, count);
    }

    // ------------------------------------------------------------------ 진입점

    static boolean matches(String type, CraftingInput in, RecipeContext ctx) {
        return switch (type) {
            case "minecraft:crafting_special_armordye" -> armorDyeMatches(in);
            case "minecraft:crafting_special_bannerduplicate" -> bannerDuplicateMatches(in);
            case "minecraft:crafting_special_bookcloning" -> bookCloningMatches(in);
            case "minecraft:crafting_special_mapcloning" -> mapCloningMatches(in);
            case "minecraft:crafting_special_firework_rocket" -> rocketMatches(in);
            case "minecraft:crafting_special_firework_star" -> starMatches(in);
            case "minecraft:crafting_special_firework_star_fade" -> starFadeMatches(in);
            case "minecraft:crafting_special_repairitem" -> repairPair(in) != null;
            case "minecraft:crafting_special_shielddecoration" -> shieldDecorationMatches(in);
            case "minecraft:crafting_special_shulkerboxcoloring" -> shulkerMatches(in);
            case "minecraft:crafting_special_suspiciousstew" -> stewMatches(in);
            case "minecraft:crafting_special_tippedarrow" -> tippedArrowMatches(in);
            case "minecraft:crafting_decorated_pot" -> potMatches(in);
            case "minecraft:crafting_special_mapextending" -> mapExtendingMatches(in);
            default -> false;
        };
    }

    static ItemStack assemble(String type, CraftingInput in, RecipeContext ctx) {
        return switch (type) {
            case "minecraft:crafting_special_armordye" -> armorDye(in);
            case "minecraft:crafting_special_bannerduplicate" -> bannerDuplicate(in);
            case "minecraft:crafting_special_bookcloning" -> bookCloning(in);
            case "minecraft:crafting_special_mapcloning" -> mapCloning(in);
            case "minecraft:crafting_special_firework_rocket" -> rocket(in);
            case "minecraft:crafting_special_firework_star" -> star(in);
            case "minecraft:crafting_special_firework_star_fade" -> starFade(in);
            case "minecraft:crafting_special_repairitem" -> repair(in);
            case "minecraft:crafting_special_shielddecoration" -> shieldDecoration(in);
            case "minecraft:crafting_special_shulkerboxcoloring" -> shulker(in);
            case "minecraft:crafting_special_suspiciousstew" -> stew(in);
            case "minecraft:crafting_special_tippedarrow" -> tippedArrow(in);
            case "minecraft:crafting_decorated_pot" -> pot(in);
            case "minecraft:crafting_special_mapextending" -> mapExtending(in);
            default -> ItemStack.EMPTY;
        };
    }

    /** 기본 구현(칸마다 남는 아이템)과 다른 종류만 non-null. */
    static List<ItemStack> remaining(String type, CraftingInput in) {
        return switch (type) {
            case "minecraft:crafting_special_bannerduplicate" -> bannerRemaining(in);
            case "minecraft:crafting_special_bookcloning" -> bookRemaining(in);
            default -> null;
        };
    }

    // ------------------------------------------------------------------ 지도 확장 (MapExtendingRecipe)

    private static boolean isItem(ItemStack s, String name) { return name.equals(name(s)); }

    /** "###/#x#/###": # 종이, x 채워진 지도. 지도 데이터가 있고 배율이 4 미만이며 탐험 지도가 아니어야 한다. */
    private static ItemStack findMapExtendTarget(CraftingInput in) {
        if (in.width() != 3 || in.height() != 3) return ItemStack.EMPTY;
        for (int i = 0; i < 9; i++) {
            ItemStack s = in.getItem(i);
            if (i == 4 ? !isItem(s, "minecraft:filled_map") : !isItem(s, "minecraft:paper")) return ItemStack.EMPTY;
        }
        return in.getItem(4);
    }

    private static boolean mapExtendingMatches(CraftingInput in) {
        ItemStack map = findMapExtendTarget(in);
        if (map.isEmpty()) return false;
        var meta = org.domi.furnace.server.map.MapStore.of(map);
        if (meta == null) return false;
        // MapItemSavedData.isExplorationMap: 지도 데이터에 탐험 지도 표식(저택·전당·마을 …)이 있으면 늘릴 수 없다.
        if (meta.isExplorationMap()) return false;
        return meta.scale() < 4;
    }

    private static ItemStack mapExtending(CraftingInput in) {
        ItemStack map = findMapExtendTarget(in);
        return map.isEmpty() ? ItemStack.EMPTY : map.withCount(1).edit(t -> t.putInt("map_scale_direction", 1));
    }

    // ------------------------------------------------------------------ 갑옷 염색 (ArmorDyeRecipe)

    private static boolean armorDyeMatches(CraftingInput in) {
        ItemStack dyeable = ItemStack.EMPTY;
        int dyes = 0;
        for (ItemStack s : in.items()) {
            if (s.isEmpty()) continue;
            if (DyedLeather.isDyeable(s)) {
                if (!dyeable.isEmpty()) return false;
                dyeable = s;
            } else {
                if (dye(s) < 0) return false;
                dyes++;
            }
        }
        return !dyeable.isEmpty() && dyes > 0;
    }

    private static ItemStack armorDye(CraftingInput in) {
        List<Integer> dyes = new ArrayList<>();
        ItemStack target = ItemStack.EMPTY;
        for (ItemStack s : in.items()) {
            if (s.isEmpty()) continue;
            if (DyedLeather.isDyeable(s)) {
                if (!target.isEmpty()) return ItemStack.EMPTY;
                target = s;
            } else {
                int d = dye(s);
                if (d < 0) return ItemStack.EMPTY;
                dyes.add(d);
            }
        }
        return target.isEmpty() || dyes.isEmpty() ? ItemStack.EMPTY : DyedLeather.dyeArmor(target, dyes);
    }

    // ------------------------------------------------------------------ 깃발 복제 (BannerDuplicateRecipe)

    private static boolean bannerDuplicateMatches(CraftingInput in) {
        int color = -1;
        ItemStack patterned = null, blank = null;
        for (ItemStack s : in.items()) {
            if (s.isEmpty()) continue;
            int c = banner(s);
            if (c < 0) return false;
            if (color < 0) color = c;
            else if (color != c) return false;
            int n = BannerPatterns.count(s);
            if (n > 6) return false;
            if (n > 0) {
                if (patterned != null) return false;
                patterned = s;
            } else {
                if (blank != null) return false;
                blank = s;
            }
        }
        return patterned != null && blank != null;
    }

    private static ItemStack bannerDuplicate(CraftingInput in) {
        for (ItemStack s : in.items()) {
            if (s.isEmpty()) continue;
            int n = BannerPatterns.count(s);
            if (n > 0 && n <= 6) return s.withCount(1);
        }
        return ItemStack.EMPTY;
    }

    private static List<ItemStack> bannerRemaining(CraftingInput in) {
        List<ItemStack> out = new ArrayList<>(in.size());
        for (int i = 0; i < in.size(); i++) {
            ItemStack s = in.getItem(i);
            ItemStack r = ItemStack.EMPTY;
            if (!s.isEmpty()) {
                ItemStack rem = CraftRemainders.of(s);
                if (!rem.isEmpty()) r = rem;
                else if (BannerPatterns.count(s) > 0) r = s.withCount(1);
            }
            out.add(r);
        }
        return out;
    }

    // ------------------------------------------------------------------ 책 복제 (BookCloningRecipe)

    private static boolean bookCloningMatches(CraftingInput in) {
        int copies = 0;
        ItemStack book = ItemStack.EMPTY;
        for (ItemStack s : in.items()) {
            if (s.isEmpty()) continue;
            if (is(s, "minecraft:written_book")) {
                if (!book.isEmpty()) return false;
                book = s;
            } else {
                if (!is(s, "minecraft:writable_book")) return false;
                copies++;
            }
        }
        return !book.isEmpty() && copies > 0;
    }

    private static ItemStack bookCloning(CraftingInput in) {
        int copies = 0;
        ItemStack book = ItemStack.EMPTY;
        for (ItemStack s : in.items()) {
            if (s.isEmpty()) continue;
            if (is(s, "minecraft:written_book")) {
                if (!book.isEmpty()) return ItemStack.EMPTY;
                book = s;
            } else {
                if (!is(s, "minecraft:writable_book")) return ItemStack.EMPTY;
                copies++;
            }
        }
        if (book.isEmpty() || copies < 1) return ItemStack.EMPTY;
        if (!book.tag().present() || book.tag().getInt("generation") >= 2) return ItemStack.EMPTY;   // 사본의 사본은 못 만든다
        return book.withCount(copies).edit(t -> t.putInt("generation", t.getInt("generation") + 1));
    }

    private static List<ItemStack> bookRemaining(CraftingInput in) {
        List<ItemStack> out = new ArrayList<>(in.size());
        for (int i = 0; i < in.size(); i++) out.add(ItemStack.EMPTY);
        for (int i = 0; i < in.size(); i++) {
            ItemStack s = in.getItem(i);
            ItemStack rem = CraftRemainders.of(s);
            if (!rem.isEmpty()) out.set(i, rem);
            else if (is(s, "minecraft:written_book")) {
                out.set(i, s.withCount(1));
                break;
            }
        }
        return out;
    }

    // ------------------------------------------------------------------ 지도 복제 (MapCloningRecipe)

    private static boolean mapCloningMatches(CraftingInput in) {
        int empty = 0;
        ItemStack filled = ItemStack.EMPTY;
        for (ItemStack s : in.items()) {
            if (s.isEmpty()) continue;
            if (is(s, "minecraft:filled_map")) {
                if (!filled.isEmpty()) return false;
                filled = s;
            } else {
                if (!is(s, "minecraft:map")) return false;
                empty++;
            }
        }
        return !filled.isEmpty() && empty > 0;
    }

    private static ItemStack mapCloning(CraftingInput in) {
        int empty = 0;
        ItemStack filled = ItemStack.EMPTY;
        for (ItemStack s : in.items()) {
            if (s.isEmpty()) continue;
            if (is(s, "minecraft:filled_map")) {
                if (!filled.isEmpty()) return ItemStack.EMPTY;
                filled = s;
            } else {
                if (!is(s, "minecraft:map")) return ItemStack.EMPTY;
                empty++;
            }
        }
        return !filled.isEmpty() && empty >= 1 ? filled.withCount(empty + 1) : ItemStack.EMPTY;
    }

    // ------------------------------------------------------------------ 불꽃놀이

    private static boolean rocketMatches(CraftingInput in) {
        boolean paper = false;
        int powder = 0;
        for (ItemStack s : in.items()) {
            if (s.isEmpty()) continue;
            if (is(s, "minecraft:paper")) {
                if (paper) return false;
                paper = true;
            } else if (is(s, "minecraft:gunpowder")) {
                if (++powder > 3) return false;
            } else if (!is(s, "minecraft:firework_star")) {
                return false;
            }
        }
        return paper && powder >= 1;
    }

    private static ItemStack rocket(CraftingInput in) {
        NbtList explosions = new NbtList(NbtIo.TAG_COMPOUND);
        int powder = 0;
        for (ItemStack s : in.items()) {
            if (s.isEmpty()) continue;
            if (is(s, "minecraft:gunpowder")) powder++;
            else if (is(s, "minecraft:firework_star")) {
                NbtCompound e = s.tag().element("Explosion");
                if (e != null) explosions.add(e.copy());
            }
        }
        int flight = powder;
        return stack("minecraft:firework_rocket", 3).edit(t -> {
            NbtCompound f = ItemTools.element(t, "Fireworks");
            f.putByte("Flight", (byte) flight);
            if (explosions.size() > 0) f.putList("Explosions", explosions);
        });
    }

    /** 재료 → FireworkRocketItem.Shape 번호(1 큰 공, 2 별, 3 크리퍼, 4 터짐). */
    private static final Map<String, Integer> STAR_SHAPE = Map.ofEntries(
            Map.entry("minecraft:fire_charge", 1), Map.entry("minecraft:feather", 4), Map.entry("minecraft:gold_nugget", 2),
            Map.entry("minecraft:skeleton_skull", 3), Map.entry("minecraft:wither_skeleton_skull", 3),
            Map.entry("minecraft:creeper_head", 3), Map.entry("minecraft:player_head", 3),
            Map.entry("minecraft:dragon_head", 3), Map.entry("minecraft:zombie_head", 3), Map.entry("minecraft:piglin_head", 3));

    private static int[] ints(List<Integer> l) { return l.stream().mapToInt(Integer::intValue).toArray(); }

    private static boolean starMatches(CraftingInput in) {
        boolean powder = false, dye = false, shape = false, twinkle = false, trail = false;
        for (ItemStack s : in.items()) {
            if (s.isEmpty()) continue;
            String n = name(s);
            if (STAR_SHAPE.containsKey(n)) {
                if (shape) return false;
                shape = true;
            } else if ("minecraft:diamond".equals(n)) {
                if (trail) return false;
                trail = true;
            } else if ("minecraft:glowstone_dust".equals(n)) {
                if (twinkle) return false;
                twinkle = true;
            } else if ("minecraft:gunpowder".equals(n)) {
                if (powder) return false;
                powder = true;
            } else {
                if (dye(s) < 0) return false;
                dye = true;
            }
        }
        return powder && dye;
    }

    private static ItemStack star(CraftingInput in) {
        NbtCompound explosion = new NbtCompound();
        int shape = 0;
        List<Integer> colors = new ArrayList<>();
        for (ItemStack s : in.items()) {
            if (s.isEmpty()) continue;
            String n = name(s);
            if (STAR_SHAPE.containsKey(n)) shape = STAR_SHAPE.get(n);
            else if ("minecraft:glowstone_dust".equals(n)) explosion.putBoolean("Flicker", true);
            else if ("minecraft:diamond".equals(n)) explosion.putBoolean("Trail", true);
            else if (dye(s) >= 0) colors.add(FIREWORK[dye(s)]);
        }
        explosion.putIntArray("Colors", ints(colors));
        explosion.putByte("Type", (byte) shape);
        return stack("minecraft:firework_star", 1).edit(t -> t.putCompound("Explosion", explosion));
    }

    private static boolean starFadeMatches(CraftingInput in) {
        boolean dye = false, star = false;
        for (ItemStack s : in.items()) {
            if (s.isEmpty()) continue;
            if (dye(s) >= 0) {
                dye = true;
            } else {
                if (!is(s, "minecraft:firework_star")) return false;
                if (star) return false;
                star = true;
            }
        }
        return star && dye;
    }

    private static ItemStack starFade(CraftingInput in) {
        List<Integer> fade = new ArrayList<>();
        ItemStack star = null;
        for (ItemStack s : in.items()) {
            int d = dye(s);
            if (d >= 0) fade.add(FIREWORK[d]);
            else if (is(s, "minecraft:firework_star")) star = s.withCount(1);
        }
        if (star == null || fade.isEmpty()) return ItemStack.EMPTY;
        return star.edit(t -> ItemTools.element(t, "Explosion").putIntArray("FadeColors", ints(fade)));
    }

    // ------------------------------------------------------------------ 수리 (RepairItemRecipe)

    private static ItemStack[] repairPair(CraftingInput in) {
        ItemStack a = null, b = null;
        for (ItemStack s : in.items()) {
            if (s.isEmpty()) continue;
            if (a == null) a = s;
            else {
                if (b != null) return null;
                b = s;
            }
        }
        if (a == null || b == null) return null;
        boolean ok = b.itemId() == a.itemId() && a.count() == 1 && b.count() == 1
                && ItemProps.of(a).depletable();
        return ok ? new ItemStack[]{a, b} : null;
    }

    private static ItemStack repair(CraftingInput in) {
        ItemStack[] p = repairPair(in);
        if (p == null) return ItemStack.EMPTY;
        ItemStack a = p[0], b = p[1];
        int max = Math.max(ItemTools.maxDamage(a), ItemTools.maxDamage(b));
        int ra = ItemTools.maxDamage(a) - ItemTools.damage(a);
        int rb = ItemTools.maxDamage(b) - ItemTools.damage(b);
        int total = ra + rb + max * 5 / 100;
        ItemStack out = new ItemStack(a.itemId(), 1);
        out = ItemTools.withDamage(out, Math.max(max - total, 0));
        // 저주만 남긴다(Enchantment.isCurse): 두 쪽 중 높은 레벨
        Map<String, Integer> la = EnchantTools.forCrafting(a), lb = EnchantTools.forCrafting(b), curses = new LinkedHashMap<>();
        for (String e : new String[] {"minecraft:binding_curse", "minecraft:vanishing_curse"}) {
            int lv = Math.max(la.getOrDefault(e, 0), lb.getOrDefault(e, 0));
            if (lv > 0) curses.put(e, lv);
        }
        if (!curses.isEmpty()) out = EnchantTools.set(out, curses);
        return out;
    }

    // ------------------------------------------------------------------ 방패 장식 (ShieldDecorationRecipe)

    private static boolean shieldDecorationMatches(CraftingInput in) {
        ItemStack shield = ItemStack.EMPTY, banner = ItemStack.EMPTY;
        for (ItemStack s : in.items()) {
            if (s.isEmpty()) continue;
            if (banner(s) >= 0) {
                if (!banner.isEmpty()) return false;
                banner = s;
            } else {
                if (!is(s, "minecraft:shield")) return false;
                if (!shield.isEmpty()) return false;
                if (BannerPatterns.count(s) > 0) return false;
                shield = s;
            }
        }
        return !shield.isEmpty() && !banner.isEmpty();
    }

    private static ItemStack shieldDecoration(CraftingInput in) {
        ItemStack banner = ItemStack.EMPTY, shield = ItemStack.EMPTY;
        for (ItemStack s : in.items()) {
            if (s.isEmpty()) continue;
            if (banner(s) >= 0) banner = s;
            else if (is(s, "minecraft:shield")) shield = s.withCount(1);
        }
        if (shield.isEmpty()) return shield;
        NbtCompound from = ItemTools.blockEntityTag(banner), data = from == null ? new NbtCompound() : from.copy();
        data.putInt("Base", banner(banner));
        return ItemTools.withBlockEntityTag(shield, "minecraft:banner", data);
    }

    // ------------------------------------------------------------------ 셜커 상자 염색 (ShulkerBoxColoringRecipe)

    private static boolean shulkerMatches(CraftingInput in) {
        int boxes = 0, dyes = 0;
        for (ItemStack s : in.items()) {
            if (s.isEmpty()) continue;
            if (isShulkerBox(s)) boxes++;
            else {
                if (dye(s) < 0) return false;
                dyes++;
            }
            if (dyes > 1 || boxes > 1) return false;
        }
        return boxes == 1 && dyes == 1;
    }

    private static ItemStack shulker(CraftingInput in) {
        ItemStack box = ItemStack.EMPTY;
        int color = 0;   // 기본은 흰 염료(cut.ri) — 매칭상 염료가 항상 하나 있다
        for (ItemStack s : in.items()) {
            if (s.isEmpty()) continue;
            if (isShulkerBox(s)) box = s;
            else if (dye(s) >= 0) color = dye(s);
        }
        Integer id = ItemContext.id("minecraft:item", "minecraft:" + DYES.get(color) + "_shulker_box");
        return box.isEmpty() || id == null ? ItemStack.EMPTY : new ItemStack(id, 1, box.tag());
    }

    // ------------------------------------------------------------------ 수상한 스튜 (SuspiciousStewRecipe)

    private static boolean stewMatches(CraftingInput in) {
        boolean flower = false, red = false, brown = false, bowl = false;
        for (ItemStack s : in.items()) {
            if (s.isEmpty()) continue;
            if (is(s, "minecraft:brown_mushroom") && !brown) brown = true;
            else if (is(s, "minecraft:red_mushroom") && !red) red = true;
            else if (inTag(s, "minecraft:small_flowers") && !flower) flower = true;
            else {
                if (!is(s, "minecraft:bowl") || bowl) return false;
                bowl = true;
            }
        }
        return flower && brown && red && bowl;
    }

    private static ItemStack stew(CraftingInput in) {
        ItemStack out = stack("minecraft:suspicious_stew", 1);
        for (ItemStack s : in.items()) {
            if (s.isEmpty()) continue;
            StewEffects.Stew stew = StewEffects.of(name(s));
            if (stew != null) return PotionItems.withStewEffect(out, stew.effect(), stew.duration());
        }
        return out;
    }

    // ------------------------------------------------------------------ 물약 화살 (TippedArrowRecipe)

    private static boolean tippedArrowMatches(CraftingInput in) {
        if (in.width() != 3 || in.height() != 3) return false;
        for (int y = 0; y < 3; y++) {
            for (int x = 0; x < 3; x++) {
                ItemStack s = in.getItem(x, y);
                if (s.isEmpty()) return false;
                if (x == 1 && y == 1) {
                    if (!is(s, "minecraft:lingering_potion")) return false;
                } else if (!is(s, "minecraft:arrow")) {
                    return false;
                }
            }
        }
        return true;
    }

    private static ItemStack tippedArrow(CraftingInput in) {
        ItemStack potion = in.getItem(1, 1);
        if (!is(potion, "minecraft:lingering_potion")) return ItemStack.EMPTY;
        return PotionItems.withCustomEffects(PotionItems.withPotion(stack("minecraft:tipped_arrow", 8), PotionItems.potion(potion)),
                PotionItems.customEffects(potion.tag().nbt()));
    }

    // ------------------------------------------------------------------ 장식 단지 (DecoratedPotRecipe)

    private static boolean potMatches(CraftingInput in) {
        if (in.width() != 3 || in.height() != 3) return false;
        for (int i = 0; i < in.size(); i++) {
            ItemStack s = in.getItem(i);
            boolean side = i == 1 || i == 3 || i == 5 || i == 7;
            if (side ? !inTag(s, "minecraft:decorated_pot_ingredients") : !s.isEmpty()) return false;
        }
        return true;
    }

    private static ItemStack pot(CraftingInput in) {
        NbtList sides = new NbtList(NbtIo.TAG_STRING);
        for (int i : new int[]{1, 3, 5, 7}) sides.add(name(in.getItem(i)));
        NbtCompound data = new NbtCompound();
        if (!sides.items().equals(java.util.Collections.nCopies(4, "minecraft:brick"))) data.putList("sherds", sides);
        return ItemTools.withBlockEntityTag(stack("minecraft:decorated_pot", 1), "minecraft:decorated_pot", data);
    }
}
