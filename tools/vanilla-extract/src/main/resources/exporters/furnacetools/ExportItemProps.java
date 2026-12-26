package furnacetools;

import java.io.FileOutputStream;
import java.io.PrintStream;
import java.lang.reflect.Field;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.DiggerItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShearsItem;
import net.minecraft.world.item.SwordItem;

/**
 * 아이템 종류마다 정해진 값(스택의 NBT 와 상관없는 것). 인자: <출력>.
 *
 * <p>도구 칸: `-` 없음, `sword`, `shears`, `digger:<블록 태그>:<속도>:<등급>`. 빛남 칸: 태그 없이도 빛나는 아이템.
 */
public class ExportItemProps {
    public static void main(String[] a) throws Exception {
        Vanilla.boot();
        PrintStream out = new PrintStream(new FileOutputStream(a[0]), false, "UTF-8");
        Registry<Item> reg = BuiltInRegistries.ITEM;
        out.println("# 자동 생성(" + Vanilla.generator("ExportItemProps") + ", 바닐라 " + Vanilla.mc() + "): 아이템 최대스택 최대내구도 인챈트수치 희귀도 불에안탐 도구 빛남");
        int n = 0;
        for (Item item : reg) {
            ItemStack stack = new ItemStack(item);
            out.println(reg.getKey(item) + " " + stack.getMaxStackSize() + " " + stack.getMaxDamage() + " " + item.getEnchantmentValue() + " "
                    + item.getRarity(stack).name().toLowerCase(java.util.Locale.ROOT) + " " + item.isFireResistant() + " " + tool(item) + " " + stack.hasFoil());
            n++;
        }
        out.close();
        System.out.println("exported " + n);
    }

    /** 채굴 속도·드롭 판정을 재정의한 아이템 종류(SwordItem·ShearsItem·DiggerItem 뿐이다 — 다른 재정의가 있으면 실패한다). */
    static String tool(Item item) throws Exception {
        if (item instanceof SwordItem) return "sword";
        if (item instanceof ShearsItem) return "shears";
        if (item instanceof DiggerItem digger) {
            Field blocks = DiggerItem.class.getDeclaredField("blocks");
            blocks.setAccessible(true);
            return "digger:" + ((TagKey<?>) blocks.get(digger)).location() + ":" + digger.getTier().getSpeed() + ":" + digger.getTier().getLevel();
        }
        for (Class<?> c = item.getClass(); c != Item.class; c = c.getSuperclass()) {
            for (var m : c.getDeclaredMethods()) {
                if (m.getName().equals("getDestroySpeed") || m.getName().equals("isCorrectToolForDrops")) throw new IllegalStateException("모르는 도구: " + c);
            }
        }
        return "-";
    }
}
