// 바닐라 1.20.1 LocationPredicate — position·biome·structure·dimension·smokey·light·block·fluid(모르는 키는 무시).
// 월드를 읽는 조건은 그 칸 청크를 가진 스레드에서만 답이 나온다(아니면 거짓 — 바닐라의 isLoaded 검사 자리).
// 조건이 없거나 null 이면 parse 가 null 을 돌려준다(바닐라 ANY). 빈 객체 {} 는 ANY 가 아니다.
package org.domi.furnace.server.loot;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.HashSet;
import java.util.Set;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.data.ResourceId;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.io.nbt.NbtTags;

@VanillaPort({"net.minecraft.advancements.critereon.LocationPredicate", "net.minecraft.advancements.critereon.LightPredicate",
        "net.minecraft.advancements.critereon.BlockPredicate", "net.minecraft.advancements.critereon.FluidPredicate"})
public record LocationPredicate(Bounds x, Bounds y, Bounds z, String biome, String structure, String dimension,
                                Boolean smokey, Bounds light, Block block, Fluid fluid) {

    /** 바닐라 BlockPredicate: tag·blocks·state·nbt. */
    public record Block(String tag, Set<String> blocks, StateProperties state, NbtCompound nbt) {}

    /** 바닐라 FluidPredicate: tag·fluid·state. */
    public record Fluid(String tag, String fluid, StateProperties state) {}

    public static LocationPredicate parse(JsonElement e, LootRegistries regs) {
        if (LootJson.absent(e)) return null;
        JsonObject o = LootJson.object(e, "location"), p = LootJson.objectOrEmpty(o, "position");
        Bounds x = Bounds.doubles(p.get("x")), y = Bounds.doubles(p.get("y")), z = Bounds.doubles(p.get("z"));
        String dimension = lenientId(o, "dimension"), structure = lenientId(o, "structure");
        String biome = o.has("biome") ? LootJson.location(o.get("biome"), "biome") : null;
        Boolean smokey = o.has("smokey") ? (Boolean) o.get("smokey").getAsBoolean() : null;
        Bounds light = LootJson.absent(o.get("light")) ? null : Bounds.ints(LootJson.object(o.get("light"), "light").get("light"));
        return new LocationPredicate(x, y, z, biome, structure, dimension, smokey, light, block(o.get("block"), regs), fluid(o.get("fluid"), regs));
    }

    /** 바닐라는 ResourceLocation.CODEC 오류를 로그로만 남기고 조건이 없는 것으로 본다. */
    private static String lenientId(JsonObject o, String key) {
        if (!o.has(key)) return null;
        JsonElement e = o.get(key);
        ResourceId id = e.isJsonPrimitive() && e.getAsJsonPrimitive().isString() ? ResourceId.tryParse(e.getAsString()) : null;
        if (id == null) {
            org.slf4j.LoggerFactory.getLogger(LocationPredicate.class).error("Not a valid resource location: {}", e);
            return null;
        }
        return id.toString();
    }

    private static Block block(JsonElement e, LootRegistries regs) {
        if (LootJson.absent(e)) return null;
        JsonObject o = LootJson.object(e, "block");
        NbtCompound nbt = nbt(o.get("nbt"));
        Set<String> blocks = null;
        if (o.has("blocks")) {
            blocks = new HashSet<>();
            for (JsonElement x : LootJson.array(o.get("blocks"), "blocks")) {
                String id = LootJson.location(x, "block");
                if (!regs.exists("minecraft:block", id)) throw new LootParseException("Unknown block id '" + id + "'");
                blocks.add(id);
            }
        }
        return new Block(o.has("tag") ? LootJson.location(o.get("tag"), "tag") : null, blocks, StateProperties.parse(o.get("state")), nbt);
    }

    private static Fluid fluid(JsonElement e, LootRegistries regs) {
        if (LootJson.absent(e)) return null;
        JsonObject o = LootJson.object(e, "fluid");
        String fluid = o.has("fluid") ? LootJson.location(o.get("fluid"), "fluid") : null;
        if (fluid != null && !regs.exists("minecraft:fluid", fluid)) fluid = "minecraft:empty";   // 유체 레지스트리의 기본값
        return new Fluid(o.has("tag") ? LootJson.location(o.get("tag"), "tag") : null, fluid, StateProperties.parse(o.get("state")));
    }

    /** NbtPredicate.fromJson: 없거나 null 이면 null(조건 없음). */
    static NbtCompound nbt(JsonElement e) {
        if (LootJson.absent(e)) return null;
        try {
            return org.domi.furnace.server.command.arguments.TagParser.parseTag(LootJson.string(e, "nbt"));
        } catch (org.domi.furnace.server.command.brigadier.CommandSyntaxException ex) {
            throw new LootParseException("Invalid nbt tag: " + ex.getMessage());
        }
    }

    public boolean matches(LootContext ctx, double[] pos) {
        if (pos == null) return false;
        if (!x.matches(pos[0]) || !y.matches(pos[1]) || !z.matches(pos[2])) return false;
        LootWorld w = ctx.world();
        if (dimension != null && !dimension.equals(w.dimension())) return false;
        int bx = (int) Math.floor(pos[0]), by = (int) Math.floor(pos[1]), bz = (int) Math.floor(pos[2]);
        if (biome != null && !(w.isLoaded(bx, bz) && biome.equals(w.biomeAt(bx, by, bz)))) return false;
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
            if (!block.state().matches(s)) return false;
            if (block.nbt() != null) {
                NbtCompound be = w.blockEntityNbtAt(bx, by, bz);
                if (be == null || !NbtTags.compareNbt(block.nbt(), be, true)) return false;
            }
        }
        if (fluid != null) {
            LootBlockState f = w.fluidAt(bx, by, bz);
            if (f == null) return false;
            if (fluid.tag() != null && !ctx.registries().tag("minecraft:fluid", fluid.tag()).contains(f.block())) return false;
            if (fluid.fluid() != null && !fluid.fluid().equals(f.block())) return false;
            if (!fluid.state().matchesFluid(f)) return false;
        }
        return true;
    }
}
