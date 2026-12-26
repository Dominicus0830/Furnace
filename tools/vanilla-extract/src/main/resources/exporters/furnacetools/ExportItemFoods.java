package furnacetools;

import java.io.FileOutputStream;
import java.io.PrintStream;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;

/** 먹을 수 있는 아이템의 값(FoodProperties). 효과는 <효과>:<틱>:<세기>:<확률>, 없으면 -. 인자: <출력>. */
public class ExportItemFoods {
    public static void main(String[] a) throws Exception {
        Vanilla.boot();
        int n = 0;
        try (PrintStream out = new PrintStream(new FileOutputStream(a[0]), false, "UTF-8")) {
            out.println("# 자동 생성(ExportItemFoods, 바닐라 " + Vanilla.mc() + "): 아이템 허기 포화배율 고기 언제나먹음 빨리먹음 효과:틱:세기:확률(, 없으면 -)");
            for (Item item : BuiltInRegistries.ITEM) {
                FoodProperties f = item.getFoodProperties();
                if (f == null) continue;
                StringBuilder fx = new StringBuilder();
                for (var e : f.getEffects())
                    fx.append(fx.length() == 0 ? "" : ",").append(BuiltInRegistries.MOB_EFFECT.getKey(e.getFirst().getEffect())).append(':')
                            .append(e.getFirst().getDuration()).append(':').append(e.getFirst().getAmplifier()).append(':').append(e.getSecond());
                out.println(BuiltInRegistries.ITEM.getKey(item) + " " + f.getNutrition() + " " + f.getSaturationModifier() + " " + f.isMeat() + " "
                        + f.canAlwaysEat() + " " + f.isFastFood() + " " + (fx.length() == 0 ? "-" : fx));
                n++;
            }
        }
        System.out.println("exported " + n);
    }
}
