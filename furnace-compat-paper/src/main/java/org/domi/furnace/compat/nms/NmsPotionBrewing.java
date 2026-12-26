package org.domi.furnace.compat.nms;

import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenHashMap;
import io.papermc.paper.potion.PaperPotionMix;
import io.papermc.paper.potion.PotionMix;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Iterator;
import java.util.List;
import net.minecraft.world.item.ItemStack;
import org.bukkit.NamespacedKey;

/**
 * 바닐라 {@code PotionBrewing}(정적 목록)에 플러그인이 더한 것. 판정(hasMix·mix …)은 Paper 몸통이 돌고,
 * 실제 양조대는 서버가 돌린다. 그래서 어느 쪽에서 더하고 빼든(Bukkit {@code PotionBrewer}, NMS {@code PotionBrewing.addPotionMix}) 두 목록이 같아야 한다:
 * Paper 몸통이 쥐는 {@code CUSTOM_MIXES} 를 쓰기를 서버에도 전하는 맵({@link Linked})으로 둔다. 아무 스레드(목록 쓰기는 잠금 안).
 * 바닐라 목록 셋은 처음 볼 때 Paper {@code bootStrap} 몸통이 채운다({@link VanillaList} — 바닐라는 기동 때 한 번 채운다).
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
        synchronized (CUSTOM) { CUSTOM.forgetAll(); }
    }

    private static final List<VanillaList<?>> VANILLA = new ArrayList<>();
    private static volatile boolean booted;
    private static Thread booting;

    /** {@code PotionBrewing.POTION_MIXES}·{@code CONTAINER_MIXES}·{@code ALLOWED_CONTAINERS} 의 값. */
    public static <T> List<T> vanillaList() {
        synchronized (VANILLA) {
            var list = new VanillaList<T>();
            VANILLA.add(list);
            return list;
        }
    }

    private static void boot() {
        if (booted) return;
        synchronized (VANILLA) {
            if (booted || booting == Thread.currentThread()) return;
            booting = Thread.currentThread();
            try {
                Class.forName("net.minecraft.world.item.alchemy.PotionBrewing", true, ItemStack.class.getClassLoader()).getMethod("bootStrap").invoke(null);
                booted = true;
            } catch (ReflectiveOperationException e) {
                VANILLA.forEach(ArrayList::clear);
                throw new IllegalStateException("PotionBrewing.bootStrap", e);
            } finally {
                booting = null;
            }
        }
    }

    /** 처음 볼 때 세 목록이 함께 채워지는 목록. */
    private static final class VanillaList<T> extends ArrayList<T> {

        @Override public int size() { boot(); return super.size(); }

        @Override public boolean isEmpty() { return size() == 0; }

        @Override public T get(int index) { boot(); return super.get(index); }

        @Override public Iterator<T> iterator() { boot(); return super.iterator(); }

        @Override public boolean add(T value) { boot(); return super.add(value); }

        @Override public boolean addAll(Collection<? extends T> values) { boot(); return super.addAll(values); }

        @Override public void clear() { boot(); super.clear(); }
    }

    /** Paper {@code customMixes}: 넣기(putAndMoveToFirst)·빼기(remove)를 서버 양조 목록에도 전한다. */
    private static final class Linked extends Object2ObjectLinkedOpenHashMap<NamespacedKey, PaperPotionMix> {

        void record(NamespacedKey key, PaperPotionMix mix) { super.putAndMoveToFirst(key, mix); }

        void forget(Object key) { super.remove(key); }

        void forgetAll() { super.clear(); }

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

        /** Paper {@code PotionBrewing.reload} 가 부른다. */
        @Override
        public void clear() {
            synchronized (CUSTOM) {
                NmsChunks.bridge().resetPotionMixes();
                super.clear();
            }
        }
    }
}
