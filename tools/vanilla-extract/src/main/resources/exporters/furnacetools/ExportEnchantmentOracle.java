package furnacetools;

import java.io.PrintStream;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.ServerPacksSource;
import net.minecraft.server.packs.resources.MultiPackResourceManager;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.MobType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionBrewing;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.enchantment.Enchantment;

/**
 * 인챈트·모루 수리 재료·양조 대조용 정답(인챈트가 코드에 박힌 판). 인자: <출력>.
 *
 * <p>줄 종류: "E 인챈트 희귀도 무게 최대레벨 보물 저주 거래 발견 칸 비용…"(비용은 레벨 1 ~ 최대+2 의 최소-최대),
 * "D 인챈트 무리=레벨 1~6 피해 보너스…", "C 인챈트 아이템…"(canEnchant), "T 인챈트 아이템…"(분류 canEnchant), "X 인챈트 인챈트…"(함께 못 붙음),
 * "R 아이템 재료…"(isValidRepairItem), "B 병 물약 재료 병 물약"(양조로 바뀌는 것), "I 재료…"(양조 재료).
 */
public class ExportEnchantmentOracle {
    public static void main(String[] a) throws Exception {
        Vanilla.boot();
        ExportItemStackOracle.bind(BuiltInRegistries.ITEM, new MultiPackResourceManager(PackType.SERVER_DATA, List.of(new ServerPacksSource().getVanillaPack())));
        Field slots = Enchantment.class.getDeclaredField("slots");
        slots.setAccessible(true);
        PrintStream out = new PrintStream(new java.io.FileOutputStream(a[0]), false, "UTF-8");
        out.println("# 자동 생성(ExportEnchantmentOracle, 바닐라 " + Vanilla.mc() + "): 인챈트·수리 재료·양조 정답");
        for (Enchantment e : BuiltInRegistries.ENCHANTMENT) {
            String id = BuiltInRegistries.ENCHANTMENT.getKey(e).toString();
            List<String> on = new ArrayList<>(), cost = new ArrayList<>();
            for (EquipmentSlot s : EquipmentSlot.values()) for (EquipmentSlot h : (EquipmentSlot[]) slots.get(e)) if (h == s) on.add(s.getName());
            for (int l = 1; l <= e.getMaxLevel() + 2; l++) cost.add(e.getMinCost(l) + "-" + e.getMaxCost(l));
            out.println(String.join("\t", "E", id, e.getRarity().name(), "" + e.getRarity().getWeight(), "" + e.getMaxLevel(), "" + e.isTreasureOnly(), "" + e.isCurse(),
                    "" + e.isTradeable(), "" + e.isDiscoverable(), String.join(",", on), String.join(" ", cost)));
            StringBuilder d = new StringBuilder();
            MobType[] types = {MobType.UNDEFINED, MobType.UNDEAD, MobType.ARTHROPOD, MobType.WATER};
            String[] names = {"UNDEFINED", "UNDEAD", "ARTHROPOD", "WATER"};
            for (int t = 0; t < types.length; t++) {
                d.append('\t').append(names[t]).append('=');
                for (int l = 1; l <= 6; l++) d.append(l == 1 ? "" : " ").append(e.getDamageBonus(l, types[t]));
            }
            out.println("D\t" + id + d);
            out.println("C\t" + id + "\t" + items(i -> e.canEnchant(new ItemStack(i))));
            out.println("T\t" + id + "\t" + items(e.category::canEnchant));
            List<String> not = new ArrayList<>();
            for (Enchantment o : BuiltInRegistries.ENCHANTMENT) if (!e.isCompatibleWith(o)) not.add(BuiltInRegistries.ENCHANTMENT.getKey(o).toString());
            out.println("X\t" + id + "\t" + String.join(" ", not));
        }
        for (Item tool : BuiltInRegistries.ITEM) {
            ItemStack t = new ItemStack(tool);
            String with = items(i -> tool.isValidRepairItem(t, new ItemStack(i)));
            if (!with.isEmpty()) out.println("R\t" + BuiltInRegistries.ITEM.getKey(tool) + "\t" + with);
        }
        out.println("I\t" + items(i -> PotionBrewing.isIngredient(new ItemStack(i))));
        for (Item bottle : new Item[] {Items.POTION, Items.SPLASH_POTION, Items.LINGERING_POTION, Items.GLASS_BOTTLE, Items.TIPPED_ARROW}) {
            for (Potion p : BuiltInRegistries.POTION) {
                ItemStack from = PotionUtils.setPotion(new ItemStack(bottle), p);
                for (Item i : BuiltInRegistries.ITEM) {
                    ItemStack ingredient = new ItemStack(i);
                    if (!PotionBrewing.hasMix(from, ingredient)) continue;
                    ItemStack to = PotionBrewing.mix(ingredient, from);
                    out.println(String.join("\t", "B", BuiltInRegistries.ITEM.getKey(bottle).toString(), BuiltInRegistries.POTION.getKey(p).toString(),
                            BuiltInRegistries.ITEM.getKey(i).toString(), BuiltInRegistries.ITEM.getKey(to.getItem()).toString(),
                            BuiltInRegistries.POTION.getKey(PotionUtils.getPotion(to)).toString()));
                }
            }
        }
        out.close();
    }

    private static String items(Predicate<Item> test) {
        List<String> out = new ArrayList<>();
        for (Item i : BuiltInRegistries.ITEM) if (i != Items.AIR && test.test(i)) out.add(BuiltInRegistries.ITEM.getKey(i).toString());
        return String.join(" ", out);
    }
}
