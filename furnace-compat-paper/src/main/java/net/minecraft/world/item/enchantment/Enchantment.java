package net.minecraft.world.item.enchantment;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.HolderSet;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.item.Item;
import org.domi.furnace.api.Furnace;
import org.domi.furnace.compat.nms.NmsEnchantments;

/**
 * 마법 부여 종류(Mojang 이름 shim, NMS shim 5번 묶음). 바닐라는 레코드(설명·정의·함께 못 붙는 묶음·효과)지만 Furnace 의 마법 부여는 서버 데이터
 * 팩 레지스트리 항목이라 이 객체는 이름만 들고, 설명·정의·함께 못 붙는 묶음은 처음 읽힐 때 서버 정의({@code gameRegistries().enchantment})로
 * 바닐라 꼴을 짓는다. 그 밖의 바닐라 메서드(getMaxLevel·getMinCost·canEnchant·areCompatible 등)는 Paper 몸통이 이 접근자를 불러 돈다.
 * 효과(effects)는 서버 정의 JSON 의 "effects" 를 Paper 몸통 {@code EnchantmentEffectComponents.CODEC} 으로 읽어 바닐라 컴포넌트 지도를 짓는다.
 */
public final class Enchantment {

    private final ResourceLocation id;
    private volatile Resolved resolved;
    private volatile DataComponentMap effects;

    /** 서버 정의로 지은 바닐라 레코드 칸들. */
    private record Resolved(Component description, EnchantmentDefinition definition, HolderSet<Enchantment> exclusiveSet) {}

    /** 호환 모듈 전용. */
    public Enchantment(ResourceLocation id) { this.id = id; }

    /**
     * 바닐라 레코드 생성자(2026-12-23): 플러그인이 코덱·{@code Builder#build} 로 만든, 서버에 없는 마법 부여. 칸 넷을 그대로 들고 이름이 없다({@link #furnaceId} 는 null).
     */
    public Enchantment(Component description, EnchantmentDefinition definition, HolderSet<Enchantment> exclusiveSet, DataComponentMap effects) {
        this.id = null;
        this.resolved = new Resolved(description, definition, exclusiveSet);
        this.effects = effects;
    }

    /** 호환 모듈 전용 — 이 마법 부여의 이름(플러그인이 만든 것은 null). */
    public ResourceLocation furnaceId() { return id; }

    public Component description() { return resolve().description(); }

    public EnchantmentDefinition definition() { return resolve().definition(); }

    public HolderSet<Enchantment> exclusiveSet() { return resolve().exclusiveSet(); }

    /** 바닐라 레코드 칸 effects: 서버 정의 JSON 의 "effects"(없으면 빈 지도)를 바닐라 코덱으로 읽는다. */
    public DataComponentMap effects() {
        DataComponentMap e = effects;
        if (e != null) return e;
        String json = Furnace.server().gameRegistries().definitionJson("minecraft:enchantment", id.toString())
                .orElseThrow(() -> new IllegalStateException("the server has no definition for enchantment " + id));
        e = Lib.effects(id, JsonParser.parseString(json).getAsJsonObject().get("effects"));
        effects = e;
        return e;
    }

    /** DataFixerUpper 를 읽는 몸(이름 {@code $Lib} — CompatLinkTest 규칙): 그 묶음이 없는 서버에서도 이 클래스는 검증·로드된다. */
    private static final class Lib {
        static DataComponentMap effects(ResourceLocation id, JsonElement raw) {
            Tag tag = raw == null ? new CompoundTag() : toTag(raw);
            var ops = RegistryOps.create(NbtOps.INSTANCE, RegistryAccess.SERVER);
            return NmsEnchantments.effectsCodec().parse(ops, tag)
                    .getOrThrow(msg -> new IllegalStateException("enchantment " + id + " effects: " + msg));
        }

        /** 서버 정의 JSON 을 NBT 값으로(바닐라 코덱은 어느 꼴에서도 같은 값을 읽는다). */
        static Tag toTag(JsonElement j) {
            if (j.isJsonObject()) {
                CompoundTag c = new CompoundTag();
                for (var en : j.getAsJsonObject().entrySet()) c.put(en.getKey(), toTag(en.getValue()));
                return c;
            }
            if (j.isJsonArray()) {
                List<Tag> list = new ArrayList<>();
                for (JsonElement x : j.getAsJsonArray()) list.add(toTag(x));
                return NbtOps.INSTANCE.createList(list.stream());
            }
            JsonPrimitive p = j.getAsJsonPrimitive();
            if (p.isBoolean()) return NbtOps.INSTANCE.createBoolean(p.getAsBoolean());
            if (p.isNumber()) return NbtOps.INSTANCE.createNumeric(p.getAsNumber());
            return NbtOps.INSTANCE.createString(p.getAsString());
        }
    }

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

    /** 서버의 마법 부여는 이름마다 객체 하나라 정체성으로, 플러그인이 만든 것은 바닐라 레코드처럼 칸으로 견준다. */
    @Override
    public boolean equals(Object o) {
        return this == o || id == null && o instanceof Enchantment e && e.id == null && resolved.equals(e.resolved) && java.util.Objects.equals(effects, e.effects);
    }

    @Override
    public int hashCode() { return id != null ? System.identityHashCode(this) : 31 * resolved.hashCode() + java.util.Objects.hashCode(effects); }

    @Override
    public String toString() { return id != null ? "Enchantment{" + id + "}" : resolved.description().getString(); }

    /** 바닐라 레코드 그대로(Paper 몸통이 칸을 읽는다). */
    public record EnchantmentDefinition(HolderSet<Item> supportedItems, Optional<HolderSet<Item>> primaryItems, int weight, int maxLevel,
                                        Cost minCost, Cost maxCost, int anvilCost, List<EquipmentSlotGroup> slots) {}

    /** 바닐라 레코드 그대로: 레벨 L 의 비용 = base + perLevelAboveFirst × (L - 1). */
    public record Cost(int base, int perLevelAboveFirst) {
        public int calculate(int level) { return this.base + this.perLevelAboveFirst * (level - 1); }
    }
}
