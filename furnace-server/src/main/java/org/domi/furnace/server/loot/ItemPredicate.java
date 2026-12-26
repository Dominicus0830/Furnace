// 바닐라 1.20.1 ItemPredicate(전리품 조건·발전 과제): tag·items·count·durability·enchantments·stored_enchantments·potion·nbt.
// 잘못된 술어(모르는 아이템·물약·인챈트, 잘못된 값)는 바닐라처럼 그 항목의 로드 오류다.
package org.domi.furnace.server.loot;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.command.arguments.TagParser;
import org.domi.furnace.server.command.brigadier.CommandSyntaxException;
import org.domi.furnace.server.data.ResourceId;
import org.domi.furnace.server.item.EnchantTools;
import org.domi.furnace.server.item.PotionItems;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.io.nbt.NbtTags;

@VanillaPort({"net.minecraft.advancements.critereon.ItemPredicate", "net.minecraft.advancements.critereon.EnchantmentPredicate"})
public final class ItemPredicate {

    private static final ItemPredicate ANY = new ItemPredicate(null, null, Bounds.ANY, Bounds.ANY, List.of(), List.of(), null, null);

    /** enchantment 가 null 이면 아무 인챈트나. */
    private record Enchant(String enchantment, Bounds level) {
        boolean in(Map<String, Integer> levels) {
            if (enchantment != null) return levels.containsKey(enchantment) && (level.isAny() || level.matches(levels.get(enchantment)));
            if (level.isAny()) return true;
            for (int l : levels.values()) if (level.matches(l)) return true;
            return false;
        }
    }

    private final String tag;
    private final Set<String> items;
    private final Bounds count, durability;
    private final List<Enchant> enchantments, stored;
    private final String potion;
    private final NbtCompound nbt;

    private ItemPredicate(String tag, Set<String> items, Bounds count, Bounds durability, List<Enchant> enchantments, List<Enchant> stored, String potion,
                          NbtCompound nbt) {
        this.tag = tag;
        this.items = items;
        this.count = count;
        this.durability = durability;
        this.enchantments = enchantments;
        this.stored = stored;
        this.potion = potion;
        this.nbt = nbt;
    }

    private static String known(JsonElement e, String registry, String what, LootRegistries regs) {
        ResourceId id = e.isJsonPrimitive() ? ResourceId.tryParse(e.getAsString()) : null;
        if (id == null || !regs.exists(registry, id.toString())) throw new LootParseException("Unknown " + what + " '" + e + "'");
        return id.toString();
    }

    public static ItemPredicate parse(JsonElement e, LootRegistries regs) {
        if (e == null || e.isJsonNull()) return ANY;
        if (!e.isJsonObject()) throw new LootParseException("Expected item to be a JsonObject");
        JsonObject o = e.getAsJsonObject();
        Bounds count = Bounds.parse(o.get("count")), durability = Bounds.parse(o.get("durability"));
        if (o.has("data")) throw new LootParseException("Disallowed data tag found");
        NbtCompound nbt = null;
        if (o.has("nbt") && !o.get("nbt").isJsonNull()) {
            try {
                nbt = TagParser.parseTag(o.get("nbt").getAsString());
            } catch (CommandSyntaxException | UnsupportedOperationException | IllegalStateException ex) {
                throw new LootParseException("Invalid nbt tag: " + ex.getMessage());
            }
        }
        Set<String> items = null;
        if (o.has("items")) {
            if (!o.get("items").isJsonArray()) throw new LootParseException("Expected items to be a JsonArray");
            items = new HashSet<>();
            for (JsonElement i : o.getAsJsonArray("items")) items.add(known(i, "minecraft:item", "item id", regs));
        }
        String tag = o.has("tag") ? ResourceId.parse(o.get("tag").getAsString()).toString() : null;
        String potion = o.has("potion") ? known(o.get("potion"), "minecraft:potion", "potion", regs) : null;
        return new ItemPredicate(tag, items, count, durability, enchants(o.get("enchantments"), regs), enchants(o.get("stored_enchantments"), regs), potion, nbt);
    }

    private static List<Enchant> enchants(JsonElement e, LootRegistries regs) {
        if (e == null || e.isJsonNull()) return List.of();
        if (!(e instanceof JsonArray a)) throw new LootParseException("Expected enchantments to be a JsonArray");
        List<Enchant> out = new ArrayList<>();
        for (JsonElement x : a) {
            if (x.isJsonNull()) {
                out.add(new Enchant(null, Bounds.ANY));
                continue;
            }
            if (!x.isJsonObject()) throw new LootParseException("Expected enchantment to be a JsonObject");
            JsonObject o = x.getAsJsonObject();
            out.add(new Enchant(o.has("enchantment") ? known(o.get("enchantment"), "minecraft:enchantment", "enchantment", regs) : null, Bounds.parse(o.get("levels"))));
        }
        return out;
    }

    private static boolean all(List<Enchant> want, LootStack s, String key) {
        if (want.isEmpty()) return true;
        Map<String, Integer> levels = EnchantTools.levels(s.tag(), key);
        for (Enchant e : want) if (!e.in(levels)) return false;
        return true;
    }

    public boolean test(LootStack s, LootRegistries regs) {
        if (this == ANY) return true;
        if (tag != null && !regs.tag("minecraft:item", tag).contains(s.item())) return false;
        if (items != null && !items.contains(s.item())) return false;
        if (!count.matches(s.count())) return false;
        if (!durability.isAny() && !s.isDamageable()) return false;
        if (!durability.matches(s.maxDamage() - s.damage())) return false;
        if (nbt != null && !NbtTags.compareNbt(nbt, s.tag(), true)) return false;
        if (!all(enchantments, s, EnchantTools.ENCHANTMENTS) || !all(stored, s, EnchantTools.STORED)) return false;
        return potion == null || potion.equals(PotionItems.potion(s.tag() == null ? "" : s.tag().getString("Potion")));
    }
}
