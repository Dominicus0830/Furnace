package org.domi.furnace.compat.nms;

import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenHashMap;
import io.papermc.paper.potion.PaperPotionMix;
import io.papermc.paper.potion.PotionMix;
import java.util.AbstractList;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionBrewing;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.crafting.Ingredient;
import org.bukkit.NamespacedKey;

/**
 * 바닐라 {@code PotionBrewing}(정적 목록)에 플러그인이 더한 것. 판정(hasMix·mix …)은 Paper 몸통이 돌고,
 * 실제 양조대는 서버가 돌린다. 그래서 어느 쪽에서 더하고 빼든(Bukkit {@code PotionBrewer}, NMS {@code PotionBrewing.addPotionMix}) 두 목록이 같아야 한다:
 * Paper 몸통이 쥐는 {@code CUSTOM_MIXES} 를 쓰기를 서버에도 전하는 맵({@link Linked})으로 둔다. 바닐라 목록 셋은 처음 볼 때 Paper {@code bootStrap} 으로
 * 채우고, 플러그인이 그 뒤에 더한 줄은 서버 양조 목록에 풀어 넣는다({@link #publishExtras}). 아무 스레드(목록 쓰기는 잠금 안).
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


    // ------------------------------------------------------------------ 바닐라 목록 셋

    private static final MixList<Object> POTIONS = new MixList<>(), CONTAINERS = new MixList<>();
    private static final MixList<Ingredient> ALLOWED = new MixList<>();

    /** 바닐라 줄을 채웠는가(잠금은 {@link #CUSTOM}). filling 은 채우는 스레드가 목록을 다시 볼 때 되돌아 들어가지 않게 한다. */
    private static volatile boolean filled;
    private static boolean filling;
    /** 서버에 풀어 넣은 줄의 키. */
    private static final List<String> EXTRA_KEYS = new ArrayList<>();

    /** {@code PotionBrewing.POTION_MIXES} 의 값(줄 형식은 패키지 안쪽이라 날 형식으로 준다). */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static List potionMixes() { return POTIONS; }

    @SuppressWarnings({"unchecked", "rawtypes"})
    public static List containerMixes() { return CONTAINERS; }

    public static List<Ingredient> allowedContainers() { return ALLOWED; }

    private static void fill() {
        if (filled) return;
        synchronized (CUSTOM) {
            if (filled || filling) return;
            filling = true;
            try {
                PotionBrewing.class.getMethod("bootStrap").invoke(null); // 껍데기에만 몸통이 있다
                for (MixList<?> l : List.of(POTIONS, CONTAINERS, ALLOWED)) l.vanilla = l.rows.size();
                filled = true;
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            } finally {
                filling = false;
            }
        }
    }

    /** 처음 볼 때 채워지는 목록. {@code reload} 처럼 비운 뒤 다시 채우면 바닐라 줄 수까지는 바닐라 줄로 본다. */
    private static final class MixList<T> extends AbstractList<T> {
        private final CopyOnWriteArrayList<T> rows = new CopyOnWriteArrayList<>();
        private int vanilla;

        @Override
        public T get(int index) { fill(); return rows.get(index); }

        @Override
        public int size() { fill(); return rows.size(); }

        @Override
        public void add(int index, T row) {
            fill();
            synchronized (CUSTOM) {
                rows.add(index, row);
                if (filled && rows.size() > vanilla) publishExtras();
            }
        }

        @Override
        public T remove(int index) {
            fill();
            synchronized (CUSTOM) {
                T old = rows.remove(index);
                publishExtras();
                return old;
            }
        }

        @Override
        public void clear() {
            fill();
            synchronized (CUSTOM) {
                rows.clear();
                publishExtras();
            }
        }

        List<T> extras() { return rows.size() <= vanilla ? List.of() : List.copyOf(rows.subList(vanilla, rows.size())); }
    }

    /**
     * 플러그인이 바닐라 목록에 더한 줄을 서버 양조 목록에 다시 넣는다. 서버 줄은 결과가 하나로 정해지므로 물약 줄은 병 종류마다, 병 바꾸기 줄은 물약마다 하나씩
     * 푼다. 먼저 더한 줄이 이기도록 뒤에서부터 넣는다(서버는 나중 것을 앞에 둔다).
     */
    private static void publishExtras() {
        for (String key : EXTRA_KEYS) NmsChunks.bridge().removePotionMix(key);
        EXTRA_KEYS.clear();
        List<Item> bottles = new ArrayList<>();
        for (Ingredient i : ALLOWED.rows) for (ItemStack s : i.getItems()) bottles.add(s.getItem());
        for (Object mix : CONTAINERS.extras().reversed()) {
            for (Object potion : RegistryAccess.SERVER.registryOrThrow(Registries.POTION)) {
                publish((Item) row(mix, "from"), (Potion) potion, (Ingredient) row(mix, "ingredient"), (Item) row(mix, "to"), (Potion) potion);
            }
        }
        for (Object mix : POTIONS.extras().reversed()) {
            for (Item bottle : bottles) publish(bottle, (Potion) row(mix, "from"), (Ingredient) row(mix, "ingredient"), bottle, (Potion) row(mix, "to"));
        }
    }

    private static void publish(Item from, Potion fromPotion, Ingredient ingredient, Item to, Potion toPotion) {
        String key = "furnace:potion_brewing/" + EXTRA_KEYS.size();
        NmsChunks.bridge().addPotionMix(key, PotionUtils.setPotion(new ItemStack(to), toPotion).furnaceValue(), s -> {
            ItemStack bottle = ItemStack.fromFurnace(s, s.amount());
            return bottle.is(from) && PotionUtils.getPotion(bottle) == fromPotion;
        }, s -> ingredient.test(ItemStack.fromFurnace(s, s.amount())));
        EXTRA_KEYS.add(key);
    }

    /** {@code PotionBrewing$Mix} 의 칸(패키지 안쪽 클래스라 이름으로 읽는다). */
    private static Object row(Object mix, String field) {
        try {
            var f = mix.getClass().getDeclaredField(field);
            f.setAccessible(true);
            return f.get(mix);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    // ------------------------------------------------------------------ 플러그인 목록

    /** Paper {@code PotionBrewing.reload}: 플러그인이 더한 것을 모두(바닐라 목록에 더한 줄도) 양쪽에서 지운다. */
    public static void reload() {
        synchronized (CUSTOM) {
            for (MixList<?> l : List.of(POTIONS, CONTAINERS, ALLOWED)) l.rows.subList(Math.min(l.vanilla, l.rows.size()), l.rows.size()).clear();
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

        /** Paper reload 가 비운다: 서버의 플러그인 양조도 비우고 바닐라 목록에 더한 줄만 되살린다. */
        @Override
        public void clear() {
            synchronized (CUSTOM) {
                super.clear();
                NmsChunks.bridge().resetPotionMixes();
                EXTRA_KEYS.clear();
                if (filled) publishExtras();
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
