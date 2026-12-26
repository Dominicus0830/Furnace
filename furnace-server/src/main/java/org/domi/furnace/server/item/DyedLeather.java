// 바닐라 1.20.1 DyeableLeatherItem: 가죽 방어구와 가죽 말 갑옷의 색(태그 display.color).
package org.domi.furnace.server.item;

import java.util.List;
import java.util.Set;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.net.io.nbt.NbtCompound;

@VanillaPort({"net.minecraft.world.item.DyeableLeatherItem", "net.minecraft.world.item.DyeableArmorItem", "net.minecraft.world.item.DyeableHorseArmorItem"})
public final class DyedLeather {

    private DyedLeather() {}

    private static final Set<String> ITEMS = Set.of("minecraft:leather_helmet", "minecraft:leather_chestplate", "minecraft:leather_leggings",
            "minecraft:leather_boots", "minecraft:leather_horse_armor");
    /** DyeColor 의 textureDiffuseColor(염료 번호 순서). */
    private static final int[] TEXTURE = {16383998, 16351261, 13061821, 3847130, 16701501, 8439583, 15961002, 4673362, 10329495, 1481884,
            8991416, 3949738, 8606770, 6192150, 11546150, 1908001};

    /** 색을 들일 수 있는 아이템(DyeableLeatherItem)인가. */
    public static boolean isDyeable(ItemStack s) { return ITEMS.contains(ItemTools.itemName(s)); }

    /** hasCustomColor: display.color 가 숫자로 있다. */
    public static boolean hasCustomColor(ItemStack s) {
        NbtCompound d = isDyeable(s) ? s.tag().element("display") : null;
        return d != null && d.tags().get("color") instanceof Number;
    }

    /** clearColor: color 만 지운다(빈 display 는 남는다). */
    public static ItemStack clearColor(ItemStack s) {
        NbtCompound d = s.tag().element("display");
        return d == null || !d.contains("color") ? s : s.edit(t -> t.getCompound("display").remove("color"));
    }

    public static ItemStack setColor(ItemStack s, int rgb) { return s.edit(t -> ItemTools.element(t, "display").putInt("color", rgb)); }

    /** dyeArmor: 지금 색(있으면)과 염료들의 평균(밝기 보정)을 들인 하나. 색을 못 들이는 아이템이면 빈 스택. dyes 는 염료 번호(0..15). */
    public static ItemStack dyeArmor(ItemStack s, List<Integer> dyes) {
        if (!isDyeable(s)) return ItemStack.EMPTY;
        int[] sum = new int[3];
        int max = 0, n = 0;
        if (hasCustomColor(s)) {
            max += add(sum, s.tag().element("display").getInt("color"));
            n++;
        }
        for (int dye : dyes) {
            max += add(sum, TEXTURE[dye]);
            n++;
        }
        int r = sum[0] / n, g = sum[1] / n, b = sum[2] / n;
        float avg = (float) max / (float) n, top = (float) Math.max(r, Math.max(g, b));
        r = (int) ((float) r * avg / top);
        g = (int) ((float) g * avg / top);
        b = (int) ((float) b * avg / top);
        return setColor(s.withCount(1), ((r << 8) + g << 8) + b);
    }

    /** 색의 세 값을 실수(0..1)로 바꿨다 되돌려 더하고 가장 큰 값을 돌려준다(바닐라의 float 왕복 그대로). */
    private static int add(int[] sum, int rgb) {
        int max = 0;
        for (int i = 0; i < 3; i++) {
            int v = (int) ((float) (rgb >> 16 - i * 8 & 255) / 255.0F * 255.0F);
            sum[i] += v;
            max = Math.max(max, v);
        }
        return max;
    }
}
