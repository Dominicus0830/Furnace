package io.papermc.paper.potion;

import com.google.common.base.Preconditions;
import java.util.Collection;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.potion.PotionBrewer;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionType;
import org.domi.furnace.compat.nms.NmsChunks;
import org.domi.furnace.compat.paper.CompatItems;

/** Paper PaperPotionBrewer: 플러그인 양조 레시피를 서버 양조 목록에 더하고 뺀다. */
public class PaperPotionBrewer implements PotionBrewer {

    @Override
    public Collection<PotionEffect> getEffects(PotionType type, boolean upgraded, boolean extended) {
        Preconditions.checkArgument(!type.getKey().getKey().startsWith("strong_"), "Strong potion type cannot be used directly, got %s", type);
        Preconditions.checkArgument(!type.getKey().getKey().startsWith("long_"), "Extended potion type cannot be used directly, got %s", type);
        NamespacedKey key = type.getKey();
        if (upgraded) key = new NamespacedKey(key.namespace(), "strong_" + key.getKey());
        else if (extended) key = new NamespacedKey(key.namespace(), "long_" + key.getKey());
        PotionType real = Registry.POTION.get(key);
        Preconditions.checkNotNull(real, "Unknown potion type from data %s", key.asMinimalString());
        return real.getPotionEffects();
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
