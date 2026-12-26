package org.domi.furnace.compat.nms;

import org.domi.furnace.compat.nms.link.LinkTarget;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.enchantment.Enchantment;
import org.domi.furnace.api.Furnace;

/**
 * 마법 부여 레지스트리 shim({@code BuiltInRegistries.ENCHANTMENT}). 값은 껍데기의 Paper {@code Enchantments} 가 정적 초기화 때 등록하는 바닐라 하위 클래스다.
 * 처음 읽을 때 그 클래스를 초기화시키고, 이름과 번호 순서가 서버 목록과 같은지 본다. 껍데기가 없는 얇은 호환 모듈에서는 이름만 든 값을 넣는다.
 */
public final class NmsEnchantments {

    private NmsEnchantments() {}

    private static final String CONSTANTS = "net.minecraft.world.item.enchantment.Enchantments";

    private static volatile NmsMappedRegistry<Enchantment> registry;

    public static Registry<Enchantment> registry() {
        NmsMappedRegistry<Enchantment> r = registry;
        if (r != null) return r;
        synchronized (NmsEnchantments.class) {
            r = registry;
            if (r == null) {
                r = new NmsMappedRegistry<>(Registries.ENCHANTMENT);
                r.fillOnFirstRead(NmsEnchantments::fill);
                registry = r;
            }
        }
        return r;
    }

    private static void fill(NmsMappedRegistry<Enchantment> reg) {
        List<String> want = Furnace.server().gameRegistries().builtIn("minecraft:enchantment");
        if (want.isEmpty()) throw new IllegalStateException("the server did not provide the enchantment registry list");
        try {
            Class.forName(CONSTANTS, true, NmsEnchantments.class.getClassLoader());
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException(e);
        }
        List<String> have = new ArrayList<>();
        reg.holders().forEach(h -> have.add(h.key().location().toString()));
        if (have.isEmpty()) {   // 얇은 호환 모듈의 Enchantments 는 상수가 없는 틀이다
            for (String id : want) reg.add(new ResourceLocation(id), new Named());
            return;
        }
        if (!have.equals(want)) throw new IllegalStateException("minecraft:enchantment differs from the server list: " + have + " vs " + want);
    }

    /** 껍데기가 없을 때의 이름만 든 마법 부여. */
    private static final class Named extends Enchantment {
        Named() { super(Rarity.COMMON, null, new EquipmentSlot[0]); }
    }

    /** 껍데기의 {@code Enchantments} 초기화가 상수마다 부른다(바닐라 Registry.register). */
    @LinkTarget(check = "read=any")
    public static Enchantment register(String name, Enchantment value) {
        ((NmsMappedRegistry<Enchantment>) registry()).add(new ResourceLocation(name), value);
        return value;
    }

    /** 이름("minecraft:sharpness")의 마법 부여. 없으면 null. */
    public static Enchantment find(String id) { return registry().get(new ResourceLocation(id)); }

    /**
     * 서버 정의의 묶음 문자열(태그 "#id" 하나 또는 id 목록) → HolderSet. 태그면 이름 묶음, 아니면 그 레지스트리의 손잡이 목록이다.
     * 레지스트리에 없는 id 는 서버가 정의를 읽을 때 거부하므로 오지 않는다고 본다(가정) — 오면 그 id 만 뺀다.
     */
    public static <T> HolderSet<T> holderSet(Registry<T> registry, ResourceKey<? extends Registry<T>> key, List<String> set) {
        if (set.size() == 1 && set.get(0).startsWith("#")) {
            return registry.getOrCreateTag(TagKey.create(key, new ResourceLocation(set.get(0).substring(1))));
        }
        List<Holder<T>> out = new ArrayList<>(set.size());
        for (String id : set) registry.getHolder(ResourceKey.create(key, new ResourceLocation(id))).ifPresent(out::add);
        return HolderSet.direct(out);
    }

    /** {@code EnchantmentCategory#canEnchant(Item)}: 상수마다 몸통이 다른 추상 메서드라 컴파일용 껍데기에 없다 — 이름으로 부른다. */
    public static boolean canEnchant(net.minecraft.world.item.enchantment.EnchantmentCategory category, net.minecraft.world.item.Item item) {
        try {
            return (boolean) CanEnchant.CALL.invoke(category, item);
        } catch (RuntimeException | Error e) {
            throw e;
        } catch (Throwable e) {
            throw new IllegalStateException(e);
        }
    }

    private static final class CanEnchant {
        static final java.lang.invoke.MethodHandle CALL;

        static {
            try {
                CALL = java.lang.invoke.MethodHandles.publicLookup().findVirtual(net.minecraft.world.item.enchantment.EnchantmentCategory.class, "canEnchant",
                        java.lang.invoke.MethodType.methodType(boolean.class, net.minecraft.world.item.Item.class));
            } catch (ReflectiveOperationException e) {
                throw new ExceptionInInitializerError(e);
            }
        }
    }
}
