// 바닐라 1.20.1 전리품 함수 중 아이템 NBT 태그를 쓰는 것들. 난수 호출 순서는 바닐라 바이트코드 그대로.
package org.domi.furnace.server.loot;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.api.text.serializer.JsonTextSerializer;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.command.arguments.NbtPathArgument;
import org.domi.furnace.server.command.arguments.TagParser;
import org.domi.furnace.server.command.brigadier.CommandSyntaxException;
import org.domi.furnace.server.data.ResourceId;
import org.domi.furnace.server.effect.MobEffect;
import org.domi.furnace.server.item.BannerPatterns;
import org.domi.furnace.server.item.EnchantTools;
import org.domi.furnace.server.item.ItemTools;
import org.domi.furnace.server.map.MapDecorationType;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.io.nbt.NbtIo;
import org.domi.furnace.server.net.io.nbt.NbtList;
import org.domi.furnace.server.net.io.nbt.NbtTags;

@VanillaPort({
        "net.minecraft.world.level.storage.loot.functions.SetNbtFunction",
        "net.minecraft.world.level.storage.loot.functions.CopyNbtFunction",
        "net.minecraft.world.level.storage.loot.functions.CopyBlockState",
        "net.minecraft.world.level.storage.loot.functions.CopyNameFunction",
        "net.minecraft.world.level.storage.loot.functions.SetNameFunction",
        "net.minecraft.world.level.storage.loot.functions.SetLoreFunction",
        "net.minecraft.world.level.storage.loot.functions.SetEnchantmentsFunction",
        "net.minecraft.world.level.storage.loot.functions.SetAttributesFunction",
        "net.minecraft.world.level.storage.loot.functions.SetPotionFunction",
        "net.minecraft.world.level.storage.loot.functions.SetStewEffectFunction",
        "net.minecraft.world.level.storage.loot.functions.SetInstrumentFunction",
        "net.minecraft.world.level.storage.loot.functions.SetContainerContents",
        "net.minecraft.world.level.storage.loot.functions.SetContainerLootTable",
        "net.minecraft.world.level.storage.loot.functions.FillPlayerHead",
        "net.minecraft.world.level.storage.loot.functions.SetBannerPatternFunction"})
final class ItemFunctions {
    private ItemFunctions() {}

    /** 처리하는 함수면 만들어 돌려주고, 아니면 null. */
    static LootFunction parse(String type, JsonObject o, LootRegistries regs) {
        return switch (type) {
            case "minecraft:set_nbt" -> setNbt(o);
            case "minecraft:copy_nbt" -> copyNbt(o);
            case "minecraft:copy_state" -> copyState(o, regs);
            case "minecraft:copy_name" -> copyName(o);
            case "minecraft:set_name" -> setName(o);
            case "minecraft:set_lore" -> setLore(o);
            case "minecraft:set_enchantments" -> setEnchantments(o, regs);
            case "minecraft:set_attributes" -> setAttributes(o, regs);
            case "minecraft:set_potion" -> setPotion(o, regs);
            case "minecraft:set_stew_effect" -> setStewEffect(o);
            case "minecraft:set_instrument" -> setInstrument(o);
            case "minecraft:set_contents" -> setContents(o, regs);
            case "minecraft:set_loot_table" -> setLootTable(o, regs);
            case "minecraft:fill_player_head" -> fillPlayerHead(o);
            case "minecraft:set_banner_pattern" -> setBannerPattern(o);
            default -> null;
        };
    }

    private static String string(JsonObject o, String key) {
        JsonElement e = LootJson.req(o, key);
        if (!e.isJsonPrimitive() || !e.getAsJsonPrimitive().isString()) throw new LootParseException("Expected " + key + " to be a string");
        return e.getAsString();
    }

    /** 텍스트 컴포넌트 JSON 을 바닐라 Component.Serializer.toJson 꼴로. */
    private static String component(JsonElement e) {
        return JsonTextSerializer.json().deserialize(e.toString()).toJson();
    }

    // ------------------------------------------------------------------ set_nbt·copy_nbt

    private static LootFunction setNbt(JsonObject o) {
        NbtCompound tag;
        try {
            tag = TagParser.parseTag(string(o, "tag"));
        } catch (CommandSyntaxException ex) {
            throw new LootParseException(ex.getMessage());
        }
        return (s, c) -> {
            NbtTags.merge(s.getOrCreateTag(), tag.copy());
            return s;
        };
    }

    /** 바닐라 NbtProvider — context(this·killer·direct_killer·killer_player·block_entity) 또는 storage. */
    private interface NbtSource { Object get(LootContext c); }

    private static NbtSource nbtSource(JsonElement e) {
        if (e.isJsonPrimitive()) return contextSource(e.getAsString());
        JsonObject o = e.getAsJsonObject();
        String type = LootJson.id(o, "type");
        return switch (type) {
            case "minecraft:context" -> contextSource(string(o, "target"));
            case "minecraft:storage" -> {
                String id = LootJson.id(o, "source");
                yield c -> c.world().storageNbt(id);
            }
            default -> throw new LootParseException("unknown NBT provider: " + type);
        };
    }

    private static NbtSource contextSource(String target) {
        // 전리품 문맥의 블록 엔티티는 저장 NBT(saveWithFullMetadata) 그대로다
        if (target.equals("block_entity")) return c -> c.param(LootParams.BLOCK_ENTITY);
        LootParams.Key<LootEntity> key = LootCondition.entityTarget(target);
        return c -> {
            LootEntity en = c.param(key);
            return en == null ? null : en.nbt();
        };
    }

    private record CopyOp(NbtPathArgument.NbtPath source, NbtPathArgument.NbtPath target, String op) {
        /** 바닐라 CopyOperation.apply: 원본 경로에서 찾은 게 있을 때만 병합 방식대로 대상에 쓴다. */
        void apply(LootStack stack, Object src) {
            try {
                List<Object> found = source.get(src);
                if (found.isEmpty()) return;
                NbtCompound into = stack.getOrCreateTag();
                switch (op) {
                    case "replace" -> target.set(into, found.get(found.size() - 1));
                    case "append" -> {
                        for (Object t : target.getOrCreate(into, () -> new NbtList(NbtIo.TAG_END))) {
                            if (t instanceof NbtList list) {
                                for (Object n : found) list.addTag(list.size(), NbtTags.copy(n), NbtTags.typeOf(n));
                            }
                        }
                    }
                    default -> {
                        for (Object t : target.getOrCreate(into, NbtCompound::new)) {
                            if (t instanceof NbtCompound tc) {
                                for (Object n : found) if (n instanceof NbtCompound nc) NbtTags.merge(tc, nc);
                            }
                        }
                    }
                }
            } catch (CommandSyntaxException ignored) {
                // 바닐라도 경로 오류는 조용히 넘긴다
            }
        }
    }

    private static NbtPathArgument.NbtPath path(String s) {
        try {
            return NbtPathArgument.of(s);
        } catch (CommandSyntaxException ex) {
            throw new LootParseException("Failed to parse path " + s + " (" + ex.getMessage() + ")");
        }
    }

    private static LootFunction copyNbt(JsonObject o) {
        NbtSource source = nbtSource(LootJson.req(o, "source"));
        List<CopyOp> ops = new ArrayList<>();
        for (JsonElement x : LootJson.req(o, "ops").getAsJsonArray()) {
            JsonObject op = x.getAsJsonObject();
            String mode = string(op, "op");
            if (!mode.equals("replace") && !mode.equals("append") && !mode.equals("merge")) throw new LootParseException("Invalid merge strategy" + mode);
            ops.add(new CopyOp(path(string(op, "source")), path(string(op, "target")), mode));
        }
        return (s, c) -> {
            Object src = source.get(c);
            if (src != null) for (CopyOp op : ops) op.apply(s, src);
            return s;
        };
    }

    // ------------------------------------------------------------------ 블록 상태·이름·설명

    private static LootFunction copyState(JsonObject o, LootRegistries regs) {
        String block = LootJson.id(o, "block");
        if (!regs.exists("minecraft:block", block)) throw new LootParseException("Can't find block " + block);
        List<String> props = o.has("properties") ? LootJson.list(o, "properties", JsonElement::getAsString) : List.of();
        return (s, c) -> {
            LootBlockState st = c.param(LootParams.BLOCK_STATE);
            if (st != null) {
                NbtCompound tag = ItemTools.element(s.getOrCreateTag(), "BlockStateTag");
                for (String p : props) {
                    String v = st.properties().get(p);
                    if (v != null) tag.putString(p, v);
                }
            }
            return s;
        };
    }

    private static LootFunction copyName(JsonObject o) {
        String source = string(o, "source");
        LootParams.Key<LootEntity> key = switch (source) {
            case "this", "killer", "killer_player" -> LootCondition.entityTarget(source);
            case "block_entity" -> null;
            default -> throw new LootParseException("Invalid name source " + source);
        };
        return (s, c) -> {
            if (key != null) {
                LootEntity en = c.param(key);
                Text name = en == null ? null : en.customDisplayName();
                if (name != null) setHoverName(s, name.toJson());
            } else if (c.param(LootParams.BLOCK_ENTITY) instanceof NbtCompound be && be.tags().get("CustomName") instanceof String json) {
                setHoverName(s, JsonTextSerializer.json().deserialize(json).toJson());
            }
            return s;
        };
    }

    /** 바닐라 setHoverName: display.Name 에 텍스트 JSON. */
    private static void setHoverName(LootStack s, String json) {
        ItemTools.element(s.getOrCreateTag(), "display").putString("Name", json);
    }

    /** set_name·set_lore 의 "entity"(바닐라 resolutionContext): 있으면 그 문맥 엔티티. */
    private static LootParams.Key<LootEntity> resolutionEntity(JsonObject o) {
        return o.has("entity") ? LootCondition.entityTarget(string(o, "entity")) : null;
    }

    /** 바닐라 SetNameFunction.createResolver: 대상 엔티티가 있으면 글 안의 선택자·점수·NBT 를 그 엔티티의 눈으로 푼다. */
    private static String resolve(String json, LootParams.Key<LootEntity> key, LootContext c) {
        LootEntity en = key == null ? null : c.param(key);
        if (en == null || en.source() == null) return json;
        return c.world().resolveText(en.source(), JsonTextSerializer.json().deserialize(json)).toJson();
    }

    private static LootFunction setName(JsonObject o) {
        String name = o.has("name") ? component(o.get("name")) : null;
        LootParams.Key<LootEntity> entity = resolutionEntity(o);
        return (s, c) -> {
            if (name != null) setHoverName(s, resolve(name, entity, c));
            return s;
        };
    }

    private static LootFunction setLore(JsonObject o) {
        boolean replace = LootJson.bool(o, "replace", false);
        List<String> lore = new ArrayList<>();
        for (JsonElement x : LootJson.req(o, "lore").getAsJsonArray()) lore.add(component(x));
        LootParams.Key<LootEntity> entity = resolutionEntity(o);
        return (s, c) -> {
            // 바닐라 getLoreTag: 덧붙일 줄이 없으면 없는 태그를 만들지 않는다
            NbtCompound tag = s.tag();
            if (tag == null) {
                if (lore.isEmpty()) return s;
                tag = s.getOrCreateTag();
            }
            if (!tag.contains("display", NbtIo.TAG_COMPOUND) && lore.isEmpty()) return s;
            NbtCompound display = ItemTools.element(tag, "display");
            if (!display.contains("Lore", NbtIo.TAG_LIST) && lore.isEmpty()) return s;
            List<Object> lines = new ArrayList<>();
            if (!replace) {
                NbtList old = display.getList("Lore", NbtIo.TAG_STRING);
                for (int i = 0; i < old.size(); i++) lines.add(old.get(i));
            }
            for (String line : lore) lines.add(resolve(line, entity, c));
            NbtList out = new NbtList(lines.isEmpty() ? NbtIo.TAG_END : NbtIo.TAG_STRING);
            lines.forEach(out::add);
            display.putList("Lore", out);
            return s;
        };
    }

    // ------------------------------------------------------------------ 인챈트

    private static LootFunction setEnchantments(JsonObject o, LootRegistries regs) {
        Map<String, NumberProvider> map = new LinkedHashMap<>();
        if (o.has("enchantments")) {
            for (var x : o.getAsJsonObject("enchantments").entrySet()) {
                String id = LootJson.id(x.getKey());
                if (regs.enchantment(id) == null) throw new LootParseException("Unknown enchantment '" + id + "'");
                map.put(id, NumberProvider.parse(x.getValue()));
            }
        }
        boolean add = LootJson.bool(o, "add", false);
        return (s, c) -> {
            Map<String, Integer> values = new LinkedHashMap<>();
            for (var x : map.entrySet()) values.put(x.getKey(), x.getValue().getInt(c));
            if (s.is("minecraft:book")) {
                LootStack book = new LootStack("minecraft:enchanted_book", 1);
                values.forEach((id, level) -> Enchantments.addStored(book, id, level));
                return book;
            }
            boolean stored = s.is("minecraft:enchanted_book");
            Map<String, Integer> levels = EnchantTools.levels(s.tag(), stored ? Enchantments.STORED : Enchantments.ENCHANTMENTS);
            values.forEach((id, value) -> {
                int level = add ? Math.max(levels.getOrDefault(id, 0) + value, 0) : Math.max(value, 0);
                if (level == 0) levels.remove(id);
                else levels.put(id, level);
            });
            // 바닐라 setEnchantments: 인챈트 책은 담긴 목록에 올리기만 하고, 빈 결과면 Enchantments 키만 지운다
            if (stored) levels.forEach((id, level) -> Enchantments.addStored(s, id, level));
            if (levels.isEmpty()) s.removeTagKey(Enchantments.ENCHANTMENTS);
            else if (!stored) s.getOrCreateTag().putList(Enchantments.ENCHANTMENTS, EnchantTools.list(levels));
            return s;
        };
    }

    // ------------------------------------------------------------------ 속성 수정자

    private static final List<String> SLOTS = List.of("mainhand", "offhand", "feet", "legs", "chest", "head");

    private record Modifier(String name, String attribute, int operation, NumberProvider amount, UUID id, List<String> slots) {}

    private static String slot(JsonElement e) {
        String slot = e.getAsString();
        if (!SLOTS.contains(slot)) throw new LootParseException("Invalid slot '" + slot + "'");
        return slot;
    }

    private static LootFunction setAttributes(JsonObject o, LootRegistries regs) {
        List<Modifier> mods = new ArrayList<>();
        for (JsonElement x : LootJson.req(o, "modifiers").getAsJsonArray()) {
            JsonObject m = x.getAsJsonObject();
            String name = string(m, "name");
            String attribute = LootJson.id(m, "attribute");
            if (!regs.exists("minecraft:attribute", attribute)) throw new LootParseException("Unknown attribute: " + attribute);
            String op = string(m, "operation");
            int operation = switch (op) {
                case "addition" -> 0;
                case "multiply_base" -> 1;
                case "multiply_total" -> 2;
                default -> throw new LootParseException("Unknown attribute modifier operation " + op);
            };
            NumberProvider amount = NumberProvider.parse(LootJson.req(m, "amount"));
            JsonElement raw = m.get("slot");
            List<String> slots = new ArrayList<>();
            if (raw != null && raw.isJsonPrimitive()) slots.add(slot(raw));
            else if (raw != null && raw.isJsonArray()) raw.getAsJsonArray().forEach(e -> slots.add(slot(e)));
            else throw new LootParseException("Invalid or missing attribute modifier slot; must be either string or array of strings.");
            if (slots.isEmpty()) throw new LootParseException("Invalid attribute modifier slot; must contain at least one entry.");
            UUID id = null;
            if (m.has("id")) {
                String text = string(m, "id");
                try {
                    id = UUID.fromString(text);
                } catch (IllegalArgumentException ex) {
                    throw new LootParseException("Invalid attribute modifier id '" + text + "' (must be UUID format, with dashes)");
                }
            }
            mods.add(new Modifier(name, attribute, operation, amount, id, slots));
        }
        if (mods.isEmpty()) throw new LootParseException("Invalid attribute modifiers array; cannot be empty");
        return (s, c) -> {
            for (Modifier m : mods) {
                UUID id = m.id() != null ? m.id() : UUID.randomUUID();
                String slot = m.slots().get(c.random().nextInt(m.slots().size()));   // Util.getRandom 이 먼저
                NbtCompound e = new NbtCompound();
                e.putString("Name", m.name());
                e.putDouble("Amount", m.amount().getFloat(c));
                e.putInt("Operation", m.operation());
                e.putIntArray("UUID", uuid(id));
                e.putString("AttributeName", m.attribute());
                e.putString("Slot", slot);
                ItemTools.list(s.getOrCreateTag(), "AttributeModifiers", NbtIo.TAG_COMPOUND).add(e);
            }
            return s;
        };
    }

    private static int[] uuid(UUID id) {
        long high = id.getMostSignificantBits(), low = id.getLeastSignificantBits();
        return new int[] {(int) (high >> 32), (int) high, (int) (low >> 32), (int) low};
    }

    // ------------------------------------------------------------------ 물약·스튜·염소 뿔

    private static LootFunction setPotion(JsonObject o, LootRegistries regs) {
        String potion = LootJson.id(o, "id");
        if (!regs.exists("minecraft:potion", potion)) throw new LootParseException("Unknown potion '" + potion + "'");
        return (s, c) -> {
            if (potion.equals("minecraft:empty")) s.removeTagKey("Potion");
            else s.getOrCreateTag().putString("Potion", potion);
            return s;
        };
    }

    private static LootFunction setStewEffect(JsonObject o) {
        Map<MobEffect, NumberProvider> effects = new LinkedHashMap<>();
        for (JsonElement x : o.has("effects") ? o.getAsJsonArray("effects") : new JsonArray()) {
            JsonObject e = x.getAsJsonObject();
            String id = LootJson.id(e, "type");
            MobEffect effect = MobEffect.byName(id);
            if (effect == null) throw new LootParseException("Unknown mob effect '" + id + "'");
            effects.put(effect, NumberProvider.parse(LootJson.req(e, "duration")));
        }
        List<Map.Entry<MobEffect, NumberProvider>> entries = List.copyOf(effects.entrySet());
        return (s, c) -> {
            if (s.is("minecraft:suspicious_stew") && !entries.isEmpty()) {
                var picked = entries.get(c.random().nextInt(entries.size()));
                int duration = picked.getValue().getInt(c);
                if (!picked.getKey().isInstantaneous()) duration *= 20;
                NbtCompound e = new NbtCompound();
                e.putInt("EffectId", picked.getKey().registryId());
                e.putInt("EffectDuration", duration);
                // saveMobEffect: 바닐라 코드가 목록 종류를 잘못 물어(9) 효과가 하나만 남는다
                NbtList list = new NbtList(NbtIo.TAG_COMPOUND);
                list.add(e);
                s.getOrCreateTag().putList("Effects", list);
            }
            return s;
        };
    }

    private static LootFunction setInstrument(JsonObject o) {
        String options = string(o, "options");
        if (!options.startsWith("#")) throw new LootParseException("Inline tag value not supported: " + options);
        String tag = LootJson.id(options.substring(1));
        return (s, c) -> {
            List<String> list = c.registries().tag("minecraft:instrument", tag);
            if (!list.isEmpty()) s.getOrCreateTag().putString("instrument", list.get(c.random().nextInt(list.size())));
            return s;
        };
    }

    // ------------------------------------------------------------------ BlockEntityTag(용기·전리품 표·현수막)

    private static String blockEntityType(JsonObject o, LootRegistries regs) {
        String type = LootJson.id(o, "type");
        if (!regs.exists("minecraft:block_entity_type", type)) throw new LootParseException("Unknown block entity type id '" + type + "'");
        return type;
    }

    /** 바닐라 getBlockEntityData 의 고칠 수 있는 복사본(없으면 빈 compound). */
    private static NbtCompound blockEntityData(LootStack s) {
        return s.tag() != null && s.tag().tags().get("BlockEntityTag") instanceof NbtCompound c ? c.copy() : new NbtCompound();
    }

    /** 바닐라 BlockItem.setBlockEntityData. */
    private static void setBlockEntityData(LootStack s, String type, NbtCompound data) {
        if (data.isEmpty()) {
            s.removeTagKey("BlockEntityTag");
        } else {
            data.putString("id", type);
            s.getOrCreateTag().putCompound("BlockEntityTag", data);
        }
    }

    private static LootFunction setContents(JsonObject o, LootRegistries regs) {
        String type = blockEntityType(o, regs);
        List<LootEntry> entries = LootJson.reqList(o, "entries", e -> LootEntry.parse(e, regs));
        return (s, c) -> {
            if (s.isEmpty()) return s;
            List<LootStack> items = new ArrayList<>();
            for (LootEntry en : entries) en.expand(c, cand -> cand.create(LootTable.splitter(items::add), c));
            NbtList list = new NbtList(items.stream().allMatch(LootStack::isEmpty) ? NbtIo.TAG_END : NbtIo.TAG_COMPOUND);
            for (int i = 0; i < items.size(); i++) {
                LootStack it = items.get(i);
                if (it.isEmpty()) continue;
                NbtCompound t = new NbtCompound();
                t.putByte("Slot", (byte) i);
                t.putString("id", it.item());
                t.putByte("Count", (byte) it.count());
                if (it.tag() != null) t.putCompound("tag", it.tag().copy());
                list.add(t);
            }
            NbtCompound data = blockEntityData(s);
            data.putList("Items", list);
            setBlockEntityData(s, type, data);
            return s;
        };
    }

    private static LootFunction setLootTable(JsonObject o, LootRegistries regs) {
        String name = ResourceId.parse(string(o, "name")).toString();
        long seed = o.has("seed") ? o.get("seed").getAsLong() : 0L;
        String type = blockEntityType(o, regs);
        return (s, c) -> {
            if (s.isEmpty()) return s;
            NbtCompound data = blockEntityData(s);
            data.putString("LootTable", name);
            if (seed != 0L) data.putLong("LootTableSeed", seed);
            setBlockEntityData(s, type, data);
            return s;
        };
    }

    private static LootFunction setBannerPattern(JsonObject o) {
        List<NbtCompound> patterns = new ArrayList<>();
        for (JsonElement x : LootJson.req(o, "patterns").getAsJsonArray()) {
            JsonObject p = x.getAsJsonObject();
            String pattern = LootJson.id(p, "pattern");
            String hash = BannerPatterns.hash(pattern);
            if (hash == null) throw new LootParseException("Unknown pattern: " + pattern);
            String name = string(p, "color");
            int color = List.of(MapDecorationType.DYES).indexOf(name);
            if (color < 0) throw new LootParseException("Unknown color: " + name);
            NbtCompound e = new NbtCompound();
            e.putString("Pattern", hash);
            e.putInt("Color", color);
            patterns.add(e);
        }
        boolean append = LootJson.req(o, "append").getAsBoolean();
        return (s, c) -> {
            NbtCompound data = blockEntityData(s);
            List<NbtCompound> out = new ArrayList<>();
            if (append) {
                NbtList old = data.getList("Patterns", NbtIo.TAG_COMPOUND);
                for (int i = 0; i < old.size(); i++) out.add(old.getCompound(i));
            }
            for (NbtCompound p : patterns) out.add(p.copy());
            NbtList list = new NbtList(out.isEmpty() ? NbtIo.TAG_END : NbtIo.TAG_COMPOUND);
            out.forEach(list::add);
            data.putList("Patterns", list);
            setBlockEntityData(s, "minecraft:banner", data);
            return s;
        };
    }

    // ------------------------------------------------------------------ 플레이어 머리

    @SuppressWarnings("unchecked")
    private static LootFunction fillPlayerHead(JsonObject o) {
        LootParams.Key<LootEntity> key = LootCondition.entityTarget(string(o, "entity"));
        return (s, c) -> {
            if (!s.is("minecraft:player_head") || !(c.param(key) instanceof LootEntity en) || en.gameProfile() == null) return s;
            Map<String, Object> profile = en.gameProfile();
            // 바닐라 NbtUtils.writeGameProfile: Name, Id, Properties{이름: [{Value, Signature?}]}
            NbtCompound owner = new NbtCompound();
            if (profile.get("name") instanceof String name && !name.isEmpty()) owner.putString("Name", name);
            if (profile.get("id") instanceof List<?> id) owner.putIntArray("Id", id.stream().mapToInt(n -> ((Number) n).intValue()).toArray());
            if (profile.get("properties") instanceof List<?> props && !props.isEmpty()) {
                NbtCompound byName = new NbtCompound();
                for (Object p : props) {
                    Map<String, Object> prop = (Map<String, Object>) p;
                    NbtCompound e = new NbtCompound();
                    e.putString("Value", (String) prop.get("value"));
                    if (prop.get("signature") instanceof String signature) e.putString("Signature", signature);
                    ItemTools.list(byName, (String) prop.get("name"), NbtIo.TAG_COMPOUND).add(e);
                }
                owner.putCompound("Properties", byName);
            }
            s.getOrCreateTag().putCompound("SkullOwner", owner);
            return s;
        };
    }
}
