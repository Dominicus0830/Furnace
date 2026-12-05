package net.minecraft.world.item.enchantment;

import it.unimi.dsi.fastutil.objects.Object2IntAVLTreeMap;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import java.util.Comparator;
import java.util.Set;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;

/**
 * 아이템에 붙은 마법 부여와 레벨(Mojang 이름 shim, 불변). {@code ItemStack#getEnchantments()} 가 그 순간의 사본을 준다 — 고쳐도 아이템은 안 바뀐다
 * (바닐라도 불변이다). 필드·생성자·순서는 바닐라(Paper)와 같은 꼴이라(12-05) 코덱·tooltip 같은 나머지 멤버는 몸통 복사가 Paper 몸통으로 채운다.
 * 손잡이는 레지스트리 이름으로 만든 참조(마법 부여 값은 이름뿐 — {@link Enchantment})이고 순서·같음은 바닐라 ENCHANTMENT_ORDER(등록 이름)로 본다.
 */
public class ItemEnchantments {

    // Paper 와 같은 이름·접근(몸통 복사가 이 필드들을 그대로 읽는다)
    private static final Comparator<Holder<Enchantment>> ENCHANTMENT_ORDER = Comparator.comparing(Holder::getRegisteredName);
    public static final ItemEnchantments EMPTY = new ItemEnchantments(new Object2IntAVLTreeMap<>(ENCHANTMENT_ORDER), true);

    final Object2IntAVLTreeMap<Holder<Enchantment>> enchantments;
    public final boolean showInTooltip;

    /** 바닐라 생성자: 레벨은 0~255(아니면 IllegalArgumentException). */
    ItemEnchantments(Object2IntAVLTreeMap<Holder<Enchantment>> enchantments, boolean showInTooltip) {
        this.enchantments = enchantments;
        this.showInTooltip = showInTooltip;
        for (Object2IntMap.Entry<Holder<Enchantment>> e : enchantments.object2IntEntrySet()) {
            int level = e.getIntValue();
            if (level < 0 || level > 255) throw new IllegalArgumentException("Enchantment " + e.getKey() + " has invalid level " + level);
        }
    }

    /** 호환 모듈 전용 — Furnace 값에서. */
    public static ItemEnchantments fromFurnace(org.domi.furnace.api.item.ItemEnchantments e) {
        if (e == null || e.isEmpty() && e.showInTooltip()) return EMPTY;
        Object2IntAVLTreeMap<Holder<Enchantment>> m = new Object2IntAVLTreeMap<>(ENCHANTMENT_ORDER);
        for (var en : e.levels().entrySet()) m.put(holder(en.getKey()), (int) en.getValue());
        return new ItemEnchantments(m, e.showInTooltip());
    }

    /** 이름의 마법 부여 손잡이(값은 이름만 든 Enchantment). */
    static Holder<Enchantment> holder(String id) {
        ResourceKey<Enchantment> key = castKey(ResourceKey.create(Registries.ENCHANTMENT, ResourceLocation.parse(id)));
        return new Holder.Reference<>(key, new Enchantment(key.location()));
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static ResourceKey<Enchantment> castKey(ResourceKey<?> key) { return (ResourceKey) key; }

    public int getLevel(Holder<Enchantment> enchantment) { return enchantments.getInt(enchantment); }

    public boolean isEmpty() { return enchantments.isEmpty(); }

    public int size() { return enchantments.size(); }

    public Set<Holder<Enchantment>> keySet() { return java.util.Collections.unmodifiableSet(enchantments.keySet()); }

    /** 바닐라 서명은 fastutil 의 {@code Set<Object2IntMap.Entry<Holder<Enchantment>>>}. fastutil 은 이 메서드를 부르는 플러그인만 닿는다. */
    public Set<Object2IntMap.Entry<Holder<Enchantment>>> entrySet() { return java.util.Collections.unmodifiableSet(enchantments.object2IntEntrySet()); }

    @Override
    public boolean equals(Object o) {
        return this == o || o instanceof ItemEnchantments i && showInTooltip == i.showInTooltip && enchantments.equals(i.enchantments);
    }

    @Override
    public int hashCode() { return enchantments.hashCode() * 31 + (showInTooltip ? 1 : 0); }

    @Override
    public String toString() { return "ItemEnchantments{enchantments=" + enchantments + ", showInTooltip=" + showInTooltip + "}"; }

    /** 바닐라 ItemEnchantments.Mutable(손 — 바깥 클래스의 private ENCHANTMENT_ORDER 를 쓰므로 같은 둥지 안에 둔다). Paper 몸통 그대로. */
    public static class Mutable {
        private final Object2IntAVLTreeMap<Holder<Enchantment>> enchantments = new Object2IntAVLTreeMap<>(ENCHANTMENT_ORDER);
        public boolean showInTooltip;

        public Mutable(ItemEnchantments enchantmentsComponent) {
            this.enchantments.putAll(enchantmentsComponent.enchantments);
            this.showInTooltip = enchantmentsComponent.showInTooltip;
        }

        public void set(Holder<Enchantment> enchantment, int level) {
            if (level <= 0) this.enchantments.removeInt(enchantment);
            else this.enchantments.put(enchantment, Math.min(level, 255));
        }

        public void upgrade(Holder<Enchantment> enchantment, int level) {
            if (level > 0) this.enchantments.merge(enchantment, Math.min(level, 255), Integer::max);
        }

        public void removeIf(java.util.function.Predicate<Holder<Enchantment>> predicate) { this.enchantments.keySet().removeIf(predicate); }

        public int getLevel(Holder<Enchantment> enchantment) { return this.enchantments.getOrDefault(enchantment, 0); }

        public Set<Holder<Enchantment>> keySet() { return this.enchantments.keySet(); }

        public ItemEnchantments toImmutable() { return new ItemEnchantments(this.enchantments, this.showInTooltip); }
    }
}
