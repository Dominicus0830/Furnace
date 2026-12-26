// 바닐라 1.20.1 DamageSourcePredicate — tags[{id, expected}], direct_entity, source_entity. 없거나 null 이면 parse 가 null(ANY).
package org.domi.furnace.server.loot;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import org.domi.furnace.server.VanillaPort;

@VanillaPort({"net.minecraft.advancements.critereon.DamageSourcePredicate", "net.minecraft.advancements.critereon.TagPredicate"})
public record DamageSourcePredicate(List<Tag> tags, EntityPredicate direct, EntityPredicate source) {

    /** 바닐라 TagPredicate. */
    public record Tag(String id, boolean expected) {}

    public static DamageSourcePredicate parse(JsonElement e, LootRegistries regs) {
        if (LootJson.absent(e)) return null;
        JsonObject o = LootJson.object(e, "damage type");
        List<Tag> tags = new ArrayList<>();
        if (o.has("tags")) {
            for (JsonElement t : LootJson.array(o.get("tags"), "tags")) {
                JsonObject x = LootJson.object(t, "Tag Predicate");
                tags.add(new Tag(LootJson.location(x.get("id"), "id"), LootJson.bool(x.get("expected"), "expected")));
            }
        }
        return new DamageSourcePredicate(List.copyOf(tags), EntityPredicate.parse(o.get("direct_entity"), regs), EntityPredicate.parse(o.get("source_entity"), regs));
    }

    public boolean matches(LootContext ctx, double[] origin, LootDamageSource src) {
        for (Tag t : tags) if (src.is(t.id()) != t.expected()) return false;
        if (direct != null && !direct.matches(ctx, origin, src.directEntity())) return false;
        return source == null || source.matches(ctx, origin, src.entity());
    }
}
