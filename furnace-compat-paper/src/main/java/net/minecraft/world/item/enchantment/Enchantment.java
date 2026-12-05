package net.minecraft.world.item.enchantment;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.item.Item;
import org.domi.furnace.api.Furnace;
import org.domi.furnace.compat.nms.NmsEnchantments;

/**
 * 마법 부여 종류(Mojang 이름 shim, NMS shim 5번 묶음). 바닐라는 레코드(설명·정의·함께 못 붙는 묶음·효과)지만 Furnace 의 마법 부여는 서버 데이터
 * 팩 레지스트리 항목이라 이 객체는 이름만 들고, 설명·정의·함께 못 붙는 묶음은 처음 읽힐 때 서버 정의({@code gameRegistries().enchantment})로
 * 바닐라 꼴을 짓는다. 그 밖의 바닐라 메서드(getMaxLevel·getMinCost·canEnchant·areCompatible 등)는 Paper 몸통이 이 접근자를 불러 돈다.
 * 효과(effects)는 아직 없다 — 서버가 효과를 바닐라 코덱 꼴로 주지 않는다.
 */
public final class Enchantment {

    private final ResourceLocation id;
    private volatile Resolved resolved;

    /** 서버 정의로 지은 바닐라 레코드 칸들. */
    private record Resolved(Component description, EnchantmentDefinition definition, HolderSet<Enchantment> exclusiveSet) {}

    /** 호환 모듈 전용. */
    public Enchantment(ResourceLocation id) { this.id = id; }

    /** 호환 모듈 전용 — 이 마법 부여의 이름. */
    public ResourceLocation furnaceId() { return id; }

    public Component description() { return resolve().description(); }

    public EnchantmentDefinition definition() { return resolve().definition(); }

    public HolderSet<Enchantment> exclusiveSet() { return resolve().exclusiveSet(); }

    private Resolved resolve() {
        Resolved r = resolved;
        if (r != null) return r;
        var d = Furnace.server().gameRegistries().enchantment(id.toString())
                .orElseThrow(() -> new IllegalStateException("the server has no definition for enchantment " + id));
        List<EquipmentSlotGroup> slots = new ArrayList<>(d.slots().size());
        for (String s : d.slots()) slots.add(slotGroup(s));
        var def = new EnchantmentDefinition(items(d.supportedItems()), Optional.ofNullable(d.primaryItems()).map(Enchantment::items),
                d.weight(), d.maxLevel(), new Cost(d.minCost().base(), d.minCost().perLevelAboveFirst()),
                new Cost(d.maxCost().base(), d.maxCost().perLevelAboveFirst()), d.anvilCost(), List.copyOf(slots));
        r = new Resolved(Component.fromFurnace(d.description()), def,
                NmsEnchantments.holderSet(NmsEnchantments.registry(), Registries.ENCHANTMENT, d.exclusiveSet()));
        resolved = r;
        return r;
    }

    private static HolderSet<Item> items(List<String> set) { return NmsEnchantments.holderSet(BuiltInRegistries.ITEM, Registries.ITEM, set); }

    private static EquipmentSlotGroup slotGroup(String name) {
        for (EquipmentSlotGroup g : EquipmentSlotGroup.values()) if (g.getSerializedName().equals(name)) return g;
        throw new IllegalStateException("unknown equipment slot group " + name);
    }

    @Override
    public String toString() { return "Enchantment{" + id + "}"; }

    /** 바닐라 레코드 그대로(Paper 몸통이 칸을 읽는다). */
    public record EnchantmentDefinition(HolderSet<Item> supportedItems, Optional<HolderSet<Item>> primaryItems, int weight, int maxLevel,
                                        Cost minCost, Cost maxCost, int anvilCost, List<EquipmentSlotGroup> slots) {}

    /** 바닐라 레코드 그대로: 레벨 L 의 비용 = base + perLevelAboveFirst × (L - 1). */
    public record Cost(int base, int perLevelAboveFirst) {
        public int calculate(int level) { return this.base + this.perLevelAboveFirst * (level - 1); }
    }
}
