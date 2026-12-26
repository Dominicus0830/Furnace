package org.domi.furnace.compat.nms;

import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenHashMap;
import io.papermc.paper.potion.PaperPotionMix;
import io.papermc.paper.potion.PotionMix;
import net.minecraft.world.item.ItemStack;
import org.bukkit.NamespacedKey;

/**
 * 바닐라 {@code PotionBrewing}(정적 목록)에 플러그인이 더한 것. 판정(hasMix·mix …)은 Paper 몸통이 돌고,
 * 실제 양조대는 서버가 돌린다. 그래서 어느 쪽에서 더하고 빼든(Bukkit {@code PotionBrewer}, NMS {@code PotionBrewing.addPotionMix}) 두 목록이 같아야 한다:
 * Paper 몸통이 쥐는 {@code CUSTOM_MIXES} 를 쓰기를 서버에도 전하는 맵({@link Linked})으로 둔다. 아무 스레드(목록 쓰기는 잠금 안).
 */
public final class NmsPotionBrewing {

    private NmsPotionBrewing() {}

    private static final Linked CUSTOM = new Linked();

    /** {@code PotionBrewing.CUSTOM_MIXES} 의 값. */
    public static Object2ObjectLinkedOpenHashMap<NamespacedKey, PaperPotionMix> customMixes() { return CUSTOM; }

    /** Bukkit 쪽(CraftPotionBrewer)이 서버에 더한 것을 이 목록에도. */
    public static void added(PotionMix mix) {
        synchronized (CUSTOM) { CUSTOM.record(mix.getKey(), new PaperPotionMix(mix)); }
    }

    public static void removed(NamespacedKey key) {
        synchronized (CUSTOM) { CUSTOM.forget(key); }
    }

    public static void reset() {
        synchronized (CUSTOM) { CUSTOM.clear(); }
    }

    /** Paper {@code PotionBrewing.reload}: 플러그인이 더한 것을 양쪽에서 지운다. */
    public static void reload() {
        synchronized (CUSTOM) {
            NmsChunks.bridge().resetPotionMixes();
            CUSTOM.clear();
        }
    }

    /** Paper {@code CUSTOM_MIXES}: 넣기(putAndMoveToFirst)·빼기(remove)를 서버 양조 목록에도 전한다. */
    private static final class Linked extends Object2ObjectLinkedOpenHashMap<NamespacedKey, PaperPotionMix> {

        void record(NamespacedKey key, PaperPotionMix mix) { super.putAndMoveToFirst(key, mix); }

        void forget(Object key) { super.remove(key); }

        @Override
        public PaperPotionMix putAndMoveToFirst(NamespacedKey key, PaperPotionMix mix) {
            synchronized (CUSTOM) {
                NmsChunks.bridge().addPotionMix(key.toString(), mix.result().furnaceValue(), s -> mix.input().test(ItemStack.fromFurnace(s, s.amount())),
                        s -> mix.ingredient().test(ItemStack.fromFurnace(s, s.amount())));
                return super.putAndMoveToFirst(key, mix);
            }
        }

        @Override
        public PaperPotionMix remove(Object key) {
            synchronized (CUSTOM) {
                NmsChunks.bridge().removePotionMix(key.toString());
                return super.remove(key);
            }
        }
    }
}
