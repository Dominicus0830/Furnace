package net.minecraft.world.item.alchemy;

import io.papermc.paper.potion.PaperPotionMix;
import io.papermc.paper.potion.PotionMix;
import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenHashMap;
import net.minecraft.world.item.ItemStack;
import org.bukkit.NamespacedKey;
import org.domi.furnace.compat.nms.NmsChunks;
import org.domi.furnace.compat.nms.NmsPotionBrewing;

/** 양조 판정은 양조대가 쓰는 서버 목록에 묻는다. 플러그인이 더한 것은 서버와 이어진 {@code CUSTOM_MIXES} 하나다(Paper 와 같은 자리). 아무 스레드. */
class PotionBrewing {

    private static final Object2ObjectLinkedOpenHashMap<NamespacedKey, PaperPotionMix> CUSTOM_MIXES = NmsPotionBrewing.customMixes();

    public static boolean isIngredient(ItemStack stack) { return NmsChunks.bridge().brewingIngredient(stack.furnaceValue()); }

    public static boolean hasMix(ItemStack input, ItemStack ingredient) {
        return NmsChunks.bridge().hasPotionMix(input.furnaceValue(), ingredient.furnaceValue());
    }

    /** 바뀌지 않으면 받은 병 그대로(바닐라와 같은 객체). */
    public static ItemStack mix(ItemStack ingredient, ItemStack input) {
        if (input.isEmpty()) return input;
        var brewed = NmsChunks.bridge().brew(ingredient.furnaceValue(), input.furnaceValue());
        return brewed == null ? input : ItemStack.fromFurnace(brewed, brewed.amount());
    }

    public static void addPotionMix(PotionMix mix) {
        if (CUSTOM_MIXES.containsKey(mix.getKey())) throw new IllegalArgumentException("Duplicate recipe ignored with ID " + mix.getKey());
        CUSTOM_MIXES.putAndMoveToFirst(mix.getKey(), new PaperPotionMix(mix));
    }

    public static boolean removePotionMix(NamespacedKey key) { return CUSTOM_MIXES.remove(key) != null; }

    /** 바닐라 목록은 서버가 늘 쥐고 있어 플러그인이 더한 것만 지운다. */
    public static void reload() { NmsPotionBrewing.reload(); }
}
