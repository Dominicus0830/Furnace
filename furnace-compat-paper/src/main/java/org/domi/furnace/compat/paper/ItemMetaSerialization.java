// ItemMeta ↔ 설정 맵(Paper 1.21.1 의 {@code ==: ItemMeta} 모양). 키 이름·값 모양은 Paper 를 따른다:
// meta-type, display-name·item-name·lore(JSON 문자열), custom-model-data, enchants, repair-cost, ItemFlags, hide-tool-tip, Unbreakable,
// enchantment-glint-override, fire-resistant, max-stack-size, rarity, Damage, max-damage, unhandled·removed·custom(base64 압축 NBT·목록), PublicBukkitValues(SNBT).
// 종류별 하위 메타(MetaKind: SKULL·BANNER·ARMOR·LEATHER_ARMOR·COLORABLE_ARMOR)는 meta-type 과 종류별 키(color·trim …)를 Paper 와 같이 쓰고 읽는다.
// 호환 ItemMeta 가 다루지 못하는 컴포넌트(포션·책 …)는 Paper 처럼 "unhandled" 에 컴포넌트 패치(NBT)째 담아 잃지 않는다.
// 다른 점(아직 없는 종류는 meta-type 이 UNSPECIFIC, 그 종류별 키는 무시 등)은 docs/feature-parity/compat-item-serialization-2026-11-08.md.
package org.domi.furnace.compat.paper;

import org.domi.furnace.api.GameVersion;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.Repairable;
import org.domi.furnace.api.item.ItemComponents;
import org.domi.furnace.api.item.ItemEnchantments;
import org.domi.furnace.api.item.ItemStack;
import org.domi.furnace.api.item.Rarity;
import org.domi.furnace.api.item.Unbreakable;
import org.domi.furnace.api.nbt.NbtCompound;
import org.domi.furnace.api.nbt.Snbt;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.api.text.serializer.JsonTextSerializer;

public final class ItemMetaSerialization {

    /** Paper 1.21.1 의 데이터 버전 — ItemStack 맵의 {@code v}. */
    public static final int DATA_VERSION = GameVersion.DATA_VERSION;
    public static final String TYPE_FIELD = "meta-type";
    /** 종류별 데이터가 없는 메타의 meta-type(아직 없는 종류 — POTION 등 — 도 이 값으로 적는다). */
    static final String UNSPECIFIC = "UNSPECIFIC";

    /** Paper 1.21.1 SerializableMeta 가 알아보는 meta-type — 읽을 때 모두 받아들이고(종류별 키는 무시, "unhandled" 로 컴포넌트는 산다), 모르는 값은 거절한다. */
    private static final Set<String> META_TYPES = Set.of("ARMOR", "ARMOR_STAND", "BANNER", "TILE_ENTITY", "BOOK", "BOOK_SIGNED", "SKULL", "LEATHER_ARMOR",
            "COLORABLE_ARMOR", "MAP", "POTION", "SHIELD", "SPAWN_EGG", "ENCHANTED", "FIREWORK", "FIREWORK_EFFECT", "KNOWLEDGE_BOOK", "TROPICAL_FISH_BUCKET",
            "AXOLOTL_BUCKET", "CROSSBOW", "SUSPICIOUS_STEW", "ENTITY_TAG", "COMPASS", "BUNDLE", "MUSIC_INSTRUMENT", "OMINOUS_BOTTLE", UNSPECIFIC);

    private static final String CUSTOM_NAME = "minecraft:custom_name";
    private static final String ITEM_NAME = "minecraft:item_name";
    private static final String LORE = "minecraft:lore";
    private static final String CUSTOM_MODEL_DATA = "minecraft:custom_model_data";
    private static final String ENCHANTMENTS = "minecraft:enchantments";
    private static final String REPAIR_COST = "minecraft:repair_cost";
    private static final String HIDE_TOOLTIP = "minecraft:hide_tooltip";
    private static final String HIDE_ADDITIONAL_TOOLTIP = "minecraft:hide_additional_tooltip";
    private static final String UNBREAKABLE = "minecraft:unbreakable";
    private static final String GLINT = "minecraft:enchantment_glint_override";
    private static final String FIRE_RESISTANT = "minecraft:damage_resistant";
    private static final String MAX_STACK_SIZE = "minecraft:max_stack_size";
    private static final String RARITY = "minecraft:rarity";
    private static final String DAMAGE = "minecraft:damage";
    private static final String MAX_DAMAGE = "minecraft:max_damage";
    private static final String CUSTOM_DATA = "minecraft:custom_data";
    private static final String PBV = "PublicBukkitValues";

    /** 전용 키로 직렬화하는 컴포넌트 — 나머지는 "unhandled". */
    private static final Set<String> HANDLED = Set.of(CUSTOM_NAME, ITEM_NAME, LORE, CUSTOM_MODEL_DATA, ENCHANTMENTS, REPAIR_COST, HIDE_TOOLTIP,
            HIDE_ADDITIONAL_TOOLTIP, UNBREAKABLE, GLINT, FIRE_RESISTANT, MAX_STACK_SIZE, RARITY, DAMAGE, MAX_DAMAGE, CUSTOM_DATA, "minecraft:food", "minecraft:tool",
            "minecraft:enchantable", "minecraft:tooltip_style", "minecraft:item_model", "minecraft:glider", "minecraft:use_remainder", "minecraft:use_cooldown", "minecraft:equippable",
            "minecraft:block_state");

    /** 읽는 동안 컴포넌트를 쌓아 두는 임시 종류 — 나중에 stack.applyTo 가 실제 종류에 옮긴다. 정수 컴포넌트는 날 SNBT 로 넣어 아이템 기본값과 같다고 지워지지 않게 한다. */
    private static final String SCRATCH_TYPE = "minecraft:stone";

    private ItemMetaSerialization() {}

    // ------------------------------------------------------------------ 쓰기

    /**
     * 메타(CraftMetaItem)의 공통 키를 쓴다 — 종류별 키는 메타가 이어서 쓴다. w 는 메타의 컴포넌트 사본, effective 는 바뀐 영속 데이터까지 반영한 값,
     * flags 는 메타의 표시 항목.
     */
    public static Map<String, Object> serialize(ItemMeta meta, MetaKind kind, ItemStack w, ItemStack effective, Set<ItemFlag> metaFlags) {
        Map<String, String> comps = w.components();
        Map<String, Object> out = new LinkedHashMap<>();
        out.put(TYPE_FIELD, kind.serialName());

        if (comps.containsKey(CUSTOM_NAME)) {
            Text t = w.get(ItemComponents.CUSTOM_NAME);
            if (t != null) out.put("display-name", t.toJson());
        }
        if (comps.containsKey(ITEM_NAME)) {
            Text t = w.get(ItemComponents.ITEM_NAME);
            if (t != null) out.put("item-name", t.toJson());
        }
        List<Text> lore = w.get(ItemComponents.LORE);
        if (lore != null && !lore.isEmpty()) {
            List<String> json = new ArrayList<>(lore.size());
            for (Text t : lore) json.add(t.toJson());
            out.put("lore", json);
        }
        if (comps.containsKey(CUSTOM_MODEL_DATA)) out.put("custom-model-data", meta.getCustomModelDataComponent());

        ItemEnchantments ench = w.get(ItemComponents.ENCHANTMENTS);
        if (ench != null && !ench.isEmpty()) out.put("enchants", new LinkedHashMap<String, Integer>(ench.levels()));

        int repairCost = ((Repairable) meta).getRepairCost();
        if (repairCost > 0) out.put("repair-cost", repairCost);

        List<String> flags = new ArrayList<>();
        for (ItemFlag f : metaFlags) flags.add(f.name());
        if (!flags.isEmpty()) out.put("ItemFlags", flags);

        if (comps.containsKey(HIDE_TOOLTIP)) out.put("hide-tool-tip", true);
        if (meta.isUnbreakable()) out.put("Unbreakable", true);
        if (comps.containsKey(GLINT)) out.put("enchantment-glint-override", w.get(ItemComponents.ENCHANTMENT_GLINT_OVERRIDE));
        if (meta.isFireResistant()) out.put("fire-resistant", true);
        if (meta.hasEnchantable()) out.put("enchantable", meta.getEnchantable());
        if (meta.hasTooltipStyle()) out.put("tooltip-style", meta.getTooltipStyle().toString());
        if (meta.hasItemModel()) out.put("item-model", meta.getItemModel().toString());
        if (meta.isGlider()) out.put("glider", true);
        if (meta.hasDamageResistant()) out.put("damage-resistant", meta.getDamageResistant() == null ? w.get(ItemComponents.DAMAGE_RESISTANT).substring(1) : meta.getDamageResistant().getKey().toString());
        if (meta.hasUseRemainder()) out.put("use-remainder", meta.getUseRemainder());
        if (meta.hasUseCooldown()) out.put("use-cooldown", meta.getUseCooldown());
        if (meta.hasEquippable()) out.put("equippable", meta.getEquippable());
        if (comps.containsKey(MAX_STACK_SIZE)) out.put("max-stack-size", w.get(ItemComponents.MAX_STACK_SIZE));
        if (comps.containsKey(RARITY)) out.put("rarity", w.get(ItemComponents.RARITY).name());
        if (comps.containsKey("minecraft:food")) out.put("food", ComponentCodecs.foodFrom(comps.get("minecraft:food")));
        if (comps.containsKey("minecraft:tool")) out.put("tool", ComponentCodecs.toolFrom(comps.get("minecraft:tool")));
        if (comps.containsKey(DAMAGE)) out.put("Damage", w.get(ItemComponents.DAMAGE));
        if (comps.containsKey(MAX_DAMAGE)) out.put("max-damage", w.get(ItemComponents.MAX_DAMAGE));

        if (comps.containsKey("minecraft:block_state") && Snbt.parse(comps.get("minecraft:block_state")) instanceof NbtCompound state) {
            Map<String, String> props = new TreeMap<>();
            for (String name : state.keys()) props.put(name, state.getString(name));
            out.put("BlockStateTag", props);
        }

        NbtCompound unhandled = new NbtCompound();
        for (var e : comps.entrySet()) {
            if (!HANDLED.contains(e.getKey()) && !kind.handledComponents().contains(e.getKey())) unhandled.put(e.getKey(), Snbt.parse(e.getValue()));
        }
        if (!unhandled.isEmpty()) out.put("unhandled", Base64.getEncoder().encodeToString(NbtBinary.writeCompressed(unhandled)));

        if (!w.removedComponents().isEmpty()) out.put("removed", new ArrayList<>(w.removedComponents()));

        // 영속 데이터는 바뀐 것까지 반영한 값, custom_data 의 나머지는 "custom"
        String cd = effective.components().get(CUSTOM_DATA);
        if (cd != null && Snbt.parse(cd) instanceof NbtCompound custom) {
            Object pbv = custom.remove(PBV);
            if (pbv instanceof NbtCompound values && !values.isEmpty()) out.put(PBV, Snbt.write(values));
            if (!custom.isEmpty()) out.put("custom", Base64.getEncoder().encodeToString(NbtBinary.writeCompressed(custom)));
        }
        return out;
    }

    // ------------------------------------------------------------------ 읽기

    /** 공통 키를 읽은 결과: 종류, 임시 종류 위의 컴포넌트 사본, 표시 항목(지금 없는 옛 이름은 뺐다). 메타는 SerializableMeta 가 만든다. */
    public record Read(MetaKind kind, ItemStack work, List<ItemFlag> flags) {}

    /** 설정 맵의 공통 키를 읽는다. 아이템 종류는 모르므로 임시 종류 위에 쌓고, ItemStack#setItemMeta 가 실제 종류에 옮긴다. */
    public static Read read(Map<String, Object> map) {
        String type = get(map, TYPE_FIELD, String.class);
        if (type == null) throw new NoSuchElementException(map + " does not contain " + TYPE_FIELD);
        if (!META_TYPES.contains(type)) throw new IllegalArgumentException(type + " is not a valid " + TYPE_FIELD);

        TreeMap<String, String> comps = new TreeMap<>();
        TreeSet<String> removed = new TreeSet<>();

        String unhandled = get(map, "unhandled", String.class);
        if (unhandled != null) {
            try {
                NbtCompound patch = NbtBinary.readCompressed(Base64.getDecoder().decode(unhandled));
                for (String key : patch.keys()) {
                    // 컴포넌트 패치의 "!id" 는 지운 표시(Paper 가 쓰는 건 "removed" 지만 읽는 쪽은 둘 다 받는다)
                    if (key.startsWith("!")) removed.add(key.substring(1));
                    else comps.put(key, Snbt.write(patch.get(key)));
                }
            } catch (IOException ex) {
                Logger.getLogger(ItemMetaSerialization.class.getName()).log(Level.SEVERE, null, ex);
            }
        }
        Iterable<?> removedIds = get(map, "removed", Iterable.class);
        if (removedIds != null) for (Object id : removedIds) removed.add((String) id);
        for (String id : comps.keySet()) removed.remove(id);

        ItemStack w = new ItemStack(SCRATCH_TYPE, 1, comps, removed);

        String name = get(map, "display-name", String.class);
        if (name != null) w = w.with(ItemComponents.CUSTOM_NAME, text(name));
        String itemName = get(map, "item-name", String.class);
        if (itemName != null) w = w.with(ItemComponents.ITEM_NAME, text(itemName));
        Iterable<?> lore = get(map, "lore", Iterable.class);
        if (lore != null) {
            List<Text> lines = new ArrayList<>();
            for (Object line : lore) lines.add(line instanceof String s ? text(s) : Text.empty());
            if (!lines.isEmpty()) w = w.with(ItemComponents.LORE, lines);
        }
        Map<?, ?> blockState = get(map, "BlockStateTag", Map.class);
        if (blockState != null) {
            NbtCompound state = new NbtCompound();
            blockState.forEach((k, v) -> state.putString(String.valueOf(k), String.valueOf(v)));
            w = w.withComponent("minecraft:block_state", Snbt.write(state));
        }
        // 1.21.3 까지는 번호 하나로 적었다
        if (map.get("custom-model-data") instanceof org.bukkit.craftbukkit.inventory.components.CraftCustomModelDataComponent c) {
            var v = c.getHandle();
            w = w.with(ItemComponents.CUSTOM_MODEL_DATA, new org.domi.furnace.api.item.CustomModelData(v.floats(), v.flags(), v.strings(), v.colors()));
        } else {
            Integer cmd = get(map, "custom-model-data", Integer.class);
            if (cmd != null) w = w.with(ItemComponents.CUSTOM_MODEL_DATA, org.domi.furnace.api.item.CustomModelData.of(cmd));
        }

        Map<?, ?> ench = get(map, "enchants", Map.class);
        if (ench != null) {
            Map<String, Integer> levels = new LinkedHashMap<>();
            for (var e : ench.entrySet()) {
                Enchantment known = Enchantment.fromKey(e.getKey().toString());
                if (known != null && e.getValue() instanceof Integer lv && lv >= 1 && lv <= 255) levels.put(known.getKey().toString(), lv);
            }
            if (!levels.isEmpty()) w = w.with(ItemComponents.ENCHANTMENTS, new ItemEnchantments(levels));
        }

        Integer repair = get(map, "repair-cost", Integer.class);
        if (repair != null && repair > 0) w = w.withComponent(REPAIR_COST, Snbt.write(repair));
        if (Boolean.TRUE.equals(get(map, "hide-tool-tip", Boolean.class))) w = w.with(ItemComponents.HIDE_TOOLTIP);
        if (Boolean.TRUE.equals(get(map, "Unbreakable", Boolean.class))) w = w.with(ItemComponents.UNBREAKABLE, new Unbreakable(true));
        Boolean glint = get(map, "enchantment-glint-override", Boolean.class);
        if (glint != null) w = w.with(ItemComponents.ENCHANTMENT_GLINT_OVERRIDE, glint);
        if (Boolean.TRUE.equals(get(map, "fire-resistant", Boolean.class))) w = w.with(ItemComponents.DAMAGE_RESISTANT, "#minecraft:is_fire");
        Integer enchantable = get(map, "enchantable", Integer.class);
        if (enchantable != null) w = w.withComponent("minecraft:enchantable", "{value:" + enchantable + "}");
        String tooltipStyle = get(map, "tooltip-style", String.class);
        if (tooltipStyle != null) w = w.withComponent("minecraft:tooltip_style", Snbt.write(tooltipStyle));
        String itemModel = get(map, "item-model", String.class);
        if (itemModel != null) w = w.withComponent("minecraft:item_model", Snbt.write(itemModel));
        if (Boolean.TRUE.equals(get(map, "glider", Boolean.class))) w = w.withComponent("minecraft:glider", "{}");
        String resistant = get(map, "damage-resistant", String.class);
        if (resistant != null) w = w.with(ItemComponents.DAMAGE_RESISTANT, "#" + resistant);
        ItemStack remainder = get(map, "use-remainder", org.bukkit.inventory.ItemStack.class) instanceof org.bukkit.inventory.ItemStack r
                ? CompatItems.toFurnace(r) : null;
        if (remainder != null && !remainder.isEmpty()) w = w.withComponent("minecraft:use_remainder", Snbt.write(remainder.toNbt()));
        org.bukkit.craftbukkit.inventory.components.CraftUseCooldownComponent cooldown =
                get(map, "use-cooldown", org.bukkit.craftbukkit.inventory.components.CraftUseCooldownComponent.class);
        if (cooldown != null) w = w.withComponent("minecraft:use_cooldown", Snbt.write(cooldown.toNbt()));
        org.bukkit.craftbukkit.inventory.components.CraftEquippableComponent equippable =
                get(map, "equippable", org.bukkit.craftbukkit.inventory.components.CraftEquippableComponent.class);
        if (equippable != null) w = w.withComponent("minecraft:equippable", Snbt.write(equippable.toNbt()));
        Integer maxStack = get(map, "max-stack-size", Integer.class);
        if (maxStack != null) w = w.withComponent(MAX_STACK_SIZE, Snbt.write(maxStack));
        String rarity = get(map, "rarity", String.class);
        if (rarity != null) w = w.withComponent(RARITY, Snbt.write(Rarity.valueOf(rarity).id()));
        org.bukkit.inventory.meta.components.FoodComponent food = get(map, "food", org.bukkit.craftbukkit.inventory.components.CraftFoodComponent.class);
        if (food != null) w = w.withComponent("minecraft:food", ComponentCodecs.foodTo(food));
        org.bukkit.inventory.meta.components.ToolComponent tool = get(map, "tool", org.bukkit.craftbukkit.inventory.components.CraftToolComponent.class);
        if (tool != null) w = w.withComponent("minecraft:tool", ComponentCodecs.toolTo(tool));
        Integer damage = get(map, "Damage", Integer.class);
        if (damage != null) w = w.withComponent(DAMAGE, Snbt.write(damage));
        Integer maxDamage = get(map, "max-damage", Integer.class);
        if (maxDamage != null) w = w.withComponent(MAX_DAMAGE, Snbt.write(maxDamage));

        // 영속 데이터(PublicBukkitValues: SNBT 문자열)와 custom_data 의 나머지("custom": base64 압축 NBT)
        NbtCompound customData = new NbtCompound();
        String custom = get(map, "custom", String.class);
        if (custom != null) {
            try {
                customData = NbtBinary.readCompressed(Base64.getDecoder().decode(custom));
            } catch (IOException ex) {
                Logger.getLogger(ItemMetaSerialization.class.getName()).log(Level.SEVERE, null, ex);
            }
        }
        Object pbv = map.get(PBV);
        if (pbv != null) {
            if (!(pbv instanceof String snbt)) throw new IllegalArgumentException(PBV + "(" + pbv + ") is not a valid " + String.class);
            customData.put(PBV, NbtCompound.parse(snbt));
        }
        if (!customData.isEmpty()) w = w.withComponent(CUSTOM_DATA, Snbt.write(customData));

        // 아직 없는 종류는 일반 메타로 읽는다 — 그 종류의 컴포넌트는 위 "unhandled" 로 산다
        MetaKind kind = MetaKind.bySerialName(type);
        if (kind == null) kind = MetaKind.UNSPECIFIC;
        List<ItemFlag> itemFlags = new ArrayList<>();
        Iterable<?> flags = get(map, "ItemFlags", Iterable.class);
        if (flags != null) {
            for (Object f : flags) {
                try {
                    itemFlags.add(ItemFlag.valueOf((String) f));
                } catch (IllegalArgumentException ex) {
                    // 지금은 없는 옛 이름은 무시한다(Paper 와 같다)
                }
            }
        }
        return new Read(kind, w, itemFlags);
    }

    /** JSON 으로 보이면 JSON, 아니면(또는 JSON 이 깨졌으면) § 서식 문자열로 읽는다(Paper 의 fromJSONOrString). */
    private static Text text(String s) {
        String t = s.strip();
        if (t.startsWith("{") || t.startsWith("[") || t.startsWith("\"")) {
            try {
                return JsonTextSerializer.json().deserialize(t);
            } catch (RuntimeException e) {
                // 아래 § 서식으로
            }
        }
        return Compat.text(s);
    }

    private static <T> T get(Map<String, Object> map, String key, Class<T> clazz) {
        Object o = map.get(key);
        if (o == null) return null;
        if (clazz.isInstance(o)) return clazz.cast(o);
        throw new IllegalArgumentException(key + "(" + o + ") is not a valid " + clazz);
    }
}
