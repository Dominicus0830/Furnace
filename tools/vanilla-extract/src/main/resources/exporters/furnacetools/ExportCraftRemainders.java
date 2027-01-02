package furnacetools;

import java.io.FileOutputStream;
import java.io.PrintStream;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;

/** 제작 후 남는 아이템(Item.getCraftingRemainingItem — 양동이·유리병 등). 인자: <출력>. */
public class ExportCraftRemainders {
    public static void main(String[] a) throws Exception {
        Vanilla.boot();
        PrintStream out = new PrintStream(new FileOutputStream(a[0]), false, "UTF-8");
        Registry<Item> reg = BuiltInRegistries.ITEM;
        out.println("# 자동 생성(" + Vanilla.generator("ExportCraftRemainders") + ", 바닐라 " + Vanilla.mc() + "): 아이템 제작후남는아이템");
        int n = 0;
        for (Item item : reg) {
            Item left = remainder(item);
            if (left != null) {
                out.println(reg.getKey(item) + " " + reg.getKey(left));
                n++;
            }
        }
        out.close();
        System.out.println("exported " + n);
    }

    /** 1.21.3 부터 getCraftingRemainder() 가 ItemStack 을, 26.1 부터 ItemStackTemplate(없으면 null, item() 은 홀더)을 돌려준다. */
    static Item remainder(Item item) {
        if (Vanilla.has(Item.class, "hasCraftingRemainingItem", 0)) {
            return (boolean) Vanilla.call(item, "hasCraftingRemainingItem") ? (Item) Vanilla.call(item, "getCraftingRemainingItem") : null;
        }
        Object stack = Vanilla.call(item, "getCraftingRemainder");
        if (stack == null) return null;
        if (Vanilla.has(stack.getClass(), "item", 0)) return (Item) Vanilla.call(Vanilla.call(stack, "item"), "value");
        return (boolean) Vanilla.call(stack, "isEmpty") ? null : (Item) Vanilla.call(stack, "getItem");
    }
}
