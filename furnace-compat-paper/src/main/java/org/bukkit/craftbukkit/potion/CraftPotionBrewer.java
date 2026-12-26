package org.bukkit.craftbukkit.potion;

import io.papermc.paper.potion.PotionMix;

import com.google.common.base.Preconditions;
import java.util.Collection;
import org.bukkit.NamespacedKey;
import org.bukkit.potion.PotionBrewer;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionType;
import org.domi.furnace.compat.nms.NmsChunks;
import org.domi.furnace.compat.paper.CompatItems;

/** Paper CraftPotionBrewer: 플러그인 양조 레시피를 서버 양조 목록에 더하고 뺀다. */
public class CraftPotionBrewer implements PotionBrewer {

    /** CraftBukkit 1.20.1: 지속 시간 배수는 늘 1.0(Paper)이라 그대로 만든다. */
    @Override
    public PotionEffect createEffect(org.bukkit.potion.PotionEffectType potion, int duration, int amplifier) {
        return new PotionEffect(potion, duration, amplifier);
    }

    /** 1.20.1 에서 동작하지 않는 옛 API(CraftBukkit 도 빈 목록). */
    @Override
    @Deprecated
    public Collection<PotionEffect> getEffectsFromDamage(int damage) { return new java.util.ArrayList<>(); }

    @Override
    public Collection<PotionEffect> getEffects(PotionType type, boolean upgraded, boolean extended) {
        String key = org.bukkit.craftbukkit.potion.CraftPotionUtil.fromBukkit(new org.bukkit.potion.PotionData(type, extended, upgraded));
        return org.bukkit.craftbukkit.potion.CraftPotionUtil.effects(key);
    }

    @Override
    public void addPotionMix(PotionMix potionMix) {
        NmsChunks.bridge().addPotionMix(potionMix.getKey().toString(), CompatItems.toFurnace(potionMix.getResult()),
                choice(potionMix.getInput()), choice(potionMix.getIngredient()));
        org.domi.furnace.compat.nms.NmsPotionBrewing.added(potionMix);
    }

    @Override
    public void removePotionMix(NamespacedKey key) {
        NmsChunks.bridge().removePotionMix(key.toString());
        org.domi.furnace.compat.nms.NmsPotionBrewing.removed(key);
    }

    @Override
    public void resetPotionMixes() {
        NmsChunks.bridge().resetPotionMixes();
        org.domi.furnace.compat.nms.NmsPotionBrewing.reset();
    }

    /** Paper PaperPotionMix#convert: 조건 하나를 서버 아이템 조건으로(Bukkit 사본으로 바꿔 RecipeChoice 에 묻는다). */
    private static java.util.function.Predicate<org.domi.furnace.api.item.ItemStack> choice(org.bukkit.inventory.RecipeChoice choice) {
        return s -> choice.test(CompatItems.copyOf(s));
    }
}
