// 바닐라 Advancement — 부모, 표시, 보상, 조건(criteria), 요구사항(AND 묶음의 OR 목록), 원격 측정 여부.
package org.domi.furnace.server.advancement;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.domi.furnace.server.command.arguments.TagParser;
import org.domi.furnace.server.command.brigadier.CommandSyntaxException;
import org.domi.furnace.server.data.ResourceId;
import org.domi.furnace.server.loot.LootRegistries;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.VanillaPort;

@VanillaPort("net.minecraft.advancements.Advancement")
public record Advancement(ResourceId id, ResourceId parent, DisplayInfo display, Rewards rewards, Map<String, Criterion> criteria,
                          List<List<String>> requirements, boolean sendsTelemetryEvent) {

    /** 바닐라 AdvancementRewards. */
    public record Rewards(int experience, List<String> loot, List<ResourceId> recipes, String function) {
        static final Rewards EMPTY = new Rewards(0, List.of(), List.of(), null);
    }

    public boolean isRoot() { return parent == null; }

    /** 바닐라 AdvancementRequirements.test — 묶음마다 하나 이상 달성(빈 요구사항이면 거짓). */
    public static boolean test(List<List<String>> reqs, java.util.function.Predicate<String> done) {
        if (reqs.isEmpty()) return false;
        for (List<String> g : reqs) {
            boolean any = false;
            for (String n : g) if (done.test(n)) { any = true; break; }
            if (!any) return false;
        }
        return true;
    }

    static Advancement parse(ResourceId id, JsonElement json, LootRegistries regs) {
        JsonObject o = object(json, "advancement");
        ResourceId parent = o.has("parent") ? parseId(string(o.get("parent"), "parent")) : null;
        DisplayInfo display = o.has("display") ? parseDisplay(object(o.get("display"), "display"), regs) : null;
        Rewards rewards = o.has("rewards") ? parseRewards(object(o.get("rewards"), "rewards")) : Rewards.EMPTY;
        if (!o.has("criteria")) throw new IllegalArgumentException("Missing criteria, expected to find a JsonObject");
        // 바닐라 Criterion.criteriaFromJson 은 HashMap — 기본 요구사항과 패킷의 조건 순서가 그 순서다
        Map<String, Criterion> criteria = new HashMap<>();
        for (var e : object(o.get("criteria"), "criteria").entrySet()) {
            criteria.put(e.getKey(), Criterion.parse(object(e.getValue(), "criterion"), regs));
        }
        if (criteria.isEmpty()) throw new IllegalArgumentException("Advancement criteria cannot be empty");
        List<List<String>> reqs = new ArrayList<>();
        if (o.has("requirements")) {
            JsonArray groups = array(o.get("requirements"), "requirements");
            for (int i = 0; i < groups.size(); i++) {
                List<String> group = new ArrayList<>();
                for (JsonElement n : array(groups.get(i), "requirements[" + i + "]")) group.add(string(n, "requirements[" + i + "]"));
                reqs.add(List.copyOf(group));
            }
        }
        if (reqs.isEmpty()) {
            for (String n : criteria.keySet()) reqs.add(List.of(n));
        }
        Set<String> union = new LinkedHashSet<>();
        for (List<String> g : reqs) {
            for (String n : g) {
                if (!criteria.containsKey(n)) throw new IllegalArgumentException("Unknown required criterion '" + n + "'");
                union.add(n);
            }
        }
        for (String n : criteria.keySet()) {
            if (!union.contains(n)) {
                throw new IllegalArgumentException("Criterion '" + n + "' isn't a requirement for completion. This isn't supported behaviour, all criteria must be required.");
            }
        }
        boolean telemetry = bool(o, "sends_telemetry_event", false);
        return new Advancement(id, parent, display, rewards, criteria, List.copyOf(reqs), telemetry);
    }

    private static JsonObject object(JsonElement e, String name) {
        if (!e.isJsonObject()) throw new IllegalArgumentException("Expected " + name + " to be a JsonObject, was " + e);
        return e.getAsJsonObject();
    }

    private static JsonArray array(JsonElement e, String name) {
        if (!e.isJsonArray()) throw new IllegalArgumentException("Expected " + name + " to be a JsonArray, was " + e);
        return e.getAsJsonArray();
    }

    // 바닐라 1.20.1 GsonHelper: 자료형이 다르면 바꿔 읽지 않고 오류다.
    private static boolean bool(JsonObject o, String key, boolean def) {
        JsonElement e = o.get(key);
        if (e == null) return def;
        if (!e.isJsonPrimitive() || !e.getAsJsonPrimitive().isBoolean()) throw new IllegalArgumentException("Expected " + key + " to be a Boolean, was " + e);
        return e.getAsBoolean();
    }

    private static String string(JsonElement e, String name) {
        if (!e.isJsonPrimitive() || !e.getAsJsonPrimitive().isString()) throw new IllegalArgumentException("Expected " + name + " to be a string, was " + e);
        return e.getAsString();
    }

    private static ResourceId parseId(String s) {
        ResourceId r = ResourceId.tryParse(s);
        if (r == null) throw new IllegalArgumentException("Not a valid resource location: " + s);
        return r;
    }

    /** 바닐라 1.20.1 DisplayInfo.fromJson — 아이콘은 {"item", "nbt"} 이고 개수는 늘 1. */
    private static DisplayInfo parseDisplay(JsonObject d, LootRegistries regs) {
        JsonElement title = d.get("title"), description = d.get("description");
        if (title == null || title.isJsonNull() || description == null || description.isJsonNull()) {
            throw new IllegalArgumentException("Both title and description must be set");
        }
        if (!d.has("icon")) throw new IllegalArgumentException("Missing icon, expected to find a JsonObject");
        JsonObject icon = object(d.get("icon"), "icon");
        if (!icon.has("item")) throw new IllegalArgumentException("Unsupported icon type, currently only items are supported (add 'item' key)");
        String item = parseId(string(icon.get("item"), "item")).toString();
        if (!regs.exists("minecraft:item", item)) throw new IllegalArgumentException("Expected item to be an item, was unknown string '" + item + "'");
        if (icon.has("data")) throw new IllegalArgumentException("Disallowed data tag found");
        NbtCompound tag = null;
        if (icon.has("nbt")) {
            try {
                tag = TagParser.parseTag(string(icon.get("nbt"), "nbt"));
            } catch (CommandSyntaxException e) {
                throw new IllegalArgumentException("Invalid nbt tag: " + e.getMessage());
            }
        }
        DisplayInfo.Frame frame = DisplayInfo.Frame.TASK;
        if (d.has("frame")) {
            String f = string(d.get("frame"), "frame");
            frame = switch (f) {
                case "task" -> DisplayInfo.Frame.TASK;
                case "challenge" -> DisplayInfo.Frame.CHALLENGE;
                case "goal" -> DisplayInfo.Frame.GOAL;
                default -> throw new IllegalArgumentException("Unknown frame type '" + f + "'");
            };
        }
        return new DisplayInfo(item, tag, title, description,
                d.has("background") ? parseId(string(d.get("background"), "background")).toString() : null, frame,
                bool(d, "show_toast", true), bool(d, "announce_to_chat", true), bool(d, "hidden", false));
    }

    private static Rewards parseRewards(JsonObject r) {
        List<String> loot = new ArrayList<>();
        if (r.has("loot")) for (JsonElement e : array(r.get("loot"), "loot")) loot.add(parseId(string(e, "loot")).toString());
        List<ResourceId> recipes = new ArrayList<>();
        if (r.has("recipes")) for (JsonElement e : array(r.get("recipes"), "recipes")) recipes.add(parseId(string(e, "recipes")));
        int experience = 0;
        if (r.has("experience")) {
            if (!(r.get("experience") instanceof com.google.gson.JsonPrimitive p) || !p.isNumber()) throw new IllegalArgumentException("Expected experience to be a Int");
            experience = p.getAsInt();
        }
        return new Rewards(experience, List.copyOf(loot), List.copyOf(recipes),
                r.has("function") ? parseId(string(r.get("function"), "function")).toString() : null);
    }
}
