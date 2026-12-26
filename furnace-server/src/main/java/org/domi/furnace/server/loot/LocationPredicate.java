// 바닐라 1.20.1 LocationPredicate — position·biome·structure·dimension·smokey·light·block·fluid(모르는 키는 무시).
// 월드를 읽는 조건은 그 칸 청크를 가진 스레드에서만 답이 나온다(아니면 거짓 — 바닐라의 isLoaded 검사 자리).
package org.domi.furnace.server.loot;

import org.domi.furnace.server.VanillaPort;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import org.domi.furnace.server.net.io.nbt.NbtCompound;

@VanillaPort({"net.minecraft.advancements.critereon.LocationPredicate", "net.minecraft.advancements.critereon.BlockPredicate",
        "net.minecraft.advancements.critereon.FluidPredicate"})
public record LocationPredicate(Bounds x, Bounds y, Bounds z, String biome, String structure, String dimension,
                                Boolean smokey, Bounds light, Block block, Fluid fluid) {

    /** 바닐라 BlockPredicate: tag·blocks·state·nbt. */
    public record Block(String tag, Set<String> blocks, Map<String, JsonElement> state, NbtCompound nbt) {}

    /** 바닐라 FluidPredicate: tag·fluid·state. */
    public record Fluid(String tag, String fluid, Map<String, JsonElement> state) {}

    public static LocationPredicate parse(JsonElement e, LootRegistries regs) {
        JsonObject o = e.getAsJsonObject();
        Bounds x = Bounds.ANY, y = Bounds.ANY, z = Bounds.ANY;
        if (o.has("position")) {
            JsonObject p = o.getAsJsonObject("position");
            x = Bounds.parse(p.get("x"));
            y = Bounds.parse(p.get("y"));
            z = Bounds.parse(p.get("z"));
        }
        return new LocationPredicate(x, y, z, id(o, "biome"), id(o, "structure"), id(o, "dimension"),
                o.has("smokey") ? o.get("smokey").getAsBoolean() : null,
                o.has("light") ? Bounds.parse(o.getAsJsonObject("light").get("light")) : null,
                o.has("block") && !o.get("block").isJsonNull() ? block(o.getAsJsonObject("block"), regs) : null,
                o.has("fluid") && !o.get("fluid").isJsonNull() ? fluid(o.getAsJsonObject("fluid")) : null);
    }

    private static String id(JsonObject o, String key) { return o.has(key) ? LootJson.id(o.get(key).getAsString()) : null; }

    private static Block block(JsonObject o, LootRegistries regs) {
        NbtCompound nbt = null;
        if (o.has("nbt")) {
            try {
                nbt = org.domi.furnace.server.command.arguments.TagParser.parseTag(o.get("nbt").getAsString());
            } catch (org.domi.furnace.server.command.brigadier.CommandSyntaxException ex) {
                throw new LootParseException("Invalid nbt tag: " + ex.getMessage());
            }
        }
        Set<String> blocks = null;
        if (o.has("blocks") && !o.get("blocks").isJsonNull()) {
            blocks = new HashSet<>();
            for (JsonElement x : o.getAsJsonArray("blocks")) {
                String id = LootJson.id(x.getAsString());
                if (!regs.exists("minecraft:block", id)) throw new LootParseException("Unknown block id '" + id + "'");
                blocks.add(id);
            }
        }
        return new Block(id(o, "tag"), blocks, state(o), nbt);
    }

    private static Fluid fluid(JsonObject o) { return new Fluid(id(o, "tag"), id(o, "fluid"), state(o)); }

    private static Map<String, JsonElement> state(JsonObject o) {
        if (!o.has("state") || o.get("state").isJsonNull()) return null;
        Map<String, JsonElement> m = new LinkedHashMap<>();
        for (var s : o.getAsJsonObject("state").entrySet()) m.put(s.getKey(), s.getValue());
        return m;
    }

    public boolean matches(LootContext ctx, double[] pos) {
        if (pos == null) return false;
        if (!x.matches(pos[0]) || !y.matches(pos[1]) || !z.matches(pos[2])) return false;
        if (dimension != null && !dimension.equals(ctx.world().dimension())) return false;
        int bx = (int) Math.floor(pos[0]), by = (int) Math.floor(pos[1]), bz = (int) Math.floor(pos[2]);
        LootWorld w = ctx.world();
        if (biome != null && !biome.equals(w.biomeAt(bx, by, bz))) return false;
        if (structure != null && !Boolean.TRUE.equals(w.structureWithPieceAt(bx, by, bz, structure::equals))) return false;
        if (smokey != null && !smokey.equals(w.smokeyAt(bx, by, bz))) return false;
        if (light != null) {
            Integer l = w.lightAt(bx, by, bz);
            if (l == null || !light.matches(l)) return false;
        }
        if (block != null) {
            LootBlockState s = w.blockAt(bx, by, bz);
            if (s == null) return false;
            if (block.tag() != null && !ctx.registries().tag("minecraft:block", block.tag()).contains(s.block())) return false;
            if (block.blocks() != null && !block.blocks().contains(s.block())) return false;
            if (block.state() != null && !StateProperties.matches(block.state(), s)) return false;
            if (block.nbt() != null) {
                NbtCompound be = w.blockEntityNbtAt(bx, by, bz);
                if (be == null || !org.domi.furnace.server.net.io.nbt.NbtTags.compareNbt(block.nbt(), be, true)) return false;
            }
        }
        if (fluid != null) {
            LootBlockState f = w.fluidAt(bx, by, bz);
            if (f == null) return false;
            if (fluid.tag() != null && !ctx.registries().tag("minecraft:fluid", fluid.tag()).contains(f.block())) return false;
            if (fluid.fluid() != null && !fluid.fluid().equals(f.block())) return false;
            if (fluid.state() != null && !StateProperties.matches(fluid.state(), f)) return false;
        }
        return true;
    }
}
