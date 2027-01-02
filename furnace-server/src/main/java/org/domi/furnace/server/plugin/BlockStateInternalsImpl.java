// 블록 상태 속성 다리(N2b-6) 구현 — 바닐라에서 뽑아 둔 표(BlockAttrs·LightTables·BlockInfo)와 블록 동작의 isSignalSource 를 한 번 모아 둔다.
package org.domi.furnace.server.plugin;

import java.util.ArrayList;
import java.util.List;
import org.domi.furnace.api.internal.BlockStateInternals;
import org.domi.furnace.server.block.BlockBehaviors;
import org.domi.furnace.server.block.BlockInfo;
import org.domi.furnace.server.block.Blocks;
import org.domi.furnace.server.block.Shape;
import org.domi.furnace.server.light.LightTables;
import org.domi.furnace.server.world.BlockAttrs;

final class BlockStateInternalsImpl implements BlockStateInternals {

    private volatile Table table;

    @Override
    public Table table() {
        Table t = table;
        if (t == null) {
            synchronized (this) {
                if (table == null) table = build();
                t = table;
            }
        }
        return t;
    }

    private static Table build() {
        Blocks blocks = Blocks.get();
        BlockInfo info = BlockInfo.get();
        BlockAttrs attrs = BlockAttrs.get();
        int n = blocks.stateCount();
        byte[] lightBlock = new byte[n], lightEmission = new byte[n], push = new byte[n];
        short[] flags = new short[n];
        float[] destroy = new float[n], resistance = new float[n], friction = new float[n];
        int[] mapColor = new int[n];
        for (int s = 0; s < n; s++) {
            int b = blocks.blockOf(s);
            lightBlock[s] = (byte) LightTables.lightBlock(s);
            lightEmission[s] = (byte) info.lightEmission(s);
            push[s] = (byte) pushOrdinal(info.pushReaction(b));
            int f = 0;
            if (attrs.canOcclude(s)) f |= CAN_OCCLUDE;
            if (attrs.isSolidRender(s)) f |= SOLID_RENDER;
            if (attrs.isReplaceable(s)) f |= REPLACEABLE;
            if (attrs.blocksMotion(s)) f |= BLOCKS_MOTION;
            if (BlockBehaviors.of(s).isSignalSource(s)) f |= SIGNAL_SOURCE;
            if (info.hasBlockEntity(s)) f |= HAS_BLOCK_ENTITY;
            if (BlockBehaviors.of(s).hasAnalogOutputSignal(s)) f |= ANALOG_OUTPUT;
            if (org.domi.furnace.server.world.gen.feature.BlockStates.hasPostProcess(blocks.name(b))) f |= POST_PROCESS;
            if (LightTables.useShapeForLightOcclusion(s)) f |= USE_SHAPE_FOR_LIGHT;
            if (info.legacySolid(s)) f |= LEGACY_SOLID;
            if (info.dynamicShape(b)) f |= DYNAMIC_SHAPE;
            if (!Shape.differs(Shape.BLOCK, info.collisionShape(s))) f |= COLLISION_FULL_BLOCK;
            if (info.redstoneConductor(s)) f |= REDSTONE_CONDUCTOR;
            if (info.suffocating(s)) f |= SUFFOCATING;
            if (info.viewBlocking(s)) f |= VIEW_BLOCKING;
            if (info.emissive(s)) f |= EMISSIVE;
            flags[s] = (short) f;
            destroy[s] = info.destroyTime(b);
            resistance[s] = info.explosionResistance(b);
            friction[s] = info.friction(b);
            mapColor[s] = info.mapColor(s);
        }
        return new Table(lightBlock, lightEmission, push, flags, destroy, resistance, friction, mapColor, mapColorCols());
    }

    private static int pushOrdinal(String name) {
        return switch (name) {
            case "normal" -> 0;
            case "destroy" -> 1;
            case "block" -> 2;
            case "ignore" -> 3;
            case "push_only" -> 4;
            default -> throw new IllegalStateException("unknown piston reaction: " + name);
        };
    }

    /** 바닐라 MapColor 번호 → RGB(리소스 줄: 번호 RGB). */
    private static int[] mapColorCols() {
        List<int[]> rows = new ArrayList<>();
        try (var in = org.domi.furnace.server.data.BuiltinResources.stream("blocks/mapcolors_1.21.10.txt")) {
            var r = new java.io.BufferedReader(new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8));
            String line;
            while ((line = r.readLine()) != null) {
                if (line.isBlank() || line.startsWith("#")) continue;
                String[] p = line.split(" ");
                rows.add(new int[] {Integer.parseInt(p[0]), Integer.parseInt(p[1])});
            }
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
        int[] cols = new int[rows.size()];
        for (int[] row : rows) cols[row[0]] = row[1];
        return cols;
    }

    private static int blockOf(int stateId) {
        Blocks blocks = Blocks.get();
        return stateId < 0 || stateId >= blocks.stateCount() ? -1 : blocks.blockOf(stateId);
    }

    @Override
    public boolean blockHasCollision(int stateId) { int b = blockOf(stateId); return b >= 0 && BlockInfo.get().hasCollision(b); }

    @Override
    public float blockExplosionResistance(int stateId) { int b = blockOf(stateId); return b < 0 ? 0f : BlockInfo.get().explosionResistance(b); }

    @Override
    public void setBlockExplosionResistance(int stateId, float value) {
        int b = blockOf(stateId);
        if (b >= 0) BlockInfo.get().setExplosionResistance(b, value);
    }

    @Override
    public float blockSpeedFactor(int stateId) { int b = blockOf(stateId); return b < 0 ? 1f : BlockInfo.get().speedFactor(b); }

    @Override
    public float blockJumpFactor(int stateId) { int b = blockOf(stateId); return b < 0 ? 1f : BlockInfo.get().jumpFactor(b); }

    @Override
    public boolean blockDynamicShape(int stateId) { int b = blockOf(stateId); return b >= 0 && BlockInfo.get().dynamicShape(b); }

    @Override
    public boolean blockRandomTicksProperty(int stateId) { int b = blockOf(stateId); return b >= 0 && BlockInfo.get().randomlyTicking(b); }

    @Override
    public boolean blockIgnitedByLava(int stateId) { int b = blockOf(stateId); return b >= 0 && BlockInfo.get().ignitedByLava(b); }

    @Override
    public String blockLootTable(int stateId) { int b = blockOf(stateId); return b < 0 ? null : BlockInfo.get().lootTable(b); }

    @Override
    public boolean wireShouldSignal() { return org.domi.furnace.server.block.types.RedStoneWireBlock.shouldSignal(); }

    @Override
    public void wireShouldSignal(boolean value) { org.domi.furnace.server.block.types.RedStoneWireBlock.shouldSignal(value); }

    @Override
    public String blockParam(int stateId, String name) {
        int b = blockOf(stateId);
        if (b < 0) return null;
        com.google.gson.JsonElement v = org.domi.furnace.server.block.Blocks.get().params(b);
        for (String part : name.split("/")) {
            if (v != null && v.isJsonArray()) {   // 목록은 0부터 센 번호로 들어간다(suspicious_stew_effects/0/id)
                int i;
                try {
                    i = Integer.parseInt(part);
                } catch (NumberFormatException e) {
                    return null;
                }
                v = i >= 0 && i < v.getAsJsonArray().size() ? v.getAsJsonArray().get(i) : null;
                continue;
            }
            if (v == null || !v.isJsonObject()) return null;
            v = v.getAsJsonObject().get(part);
        }
        return v == null || !v.isJsonPrimitive() ? null : v.getAsString();
    }

    @Override
    public String blockSoundType(int stateId) {
        int b = blockOf(stateId);
        if (b < 0) return null;
        // 블록 속성의 sound(블록 표 blockprops) — 상태별 getSoundType 재정의(장식 항아리 등)는 넣지 않는다
        BlockInfo i = BlockInfo.get();
        return i.soundVolume(b) + " " + i.soundPitch(b) + " " + i.breakSound(b) + " " + i.stepSound(b) + " " + i.placeSound(b) + " " + i.hitSound(b) + " " + i.fallSound(b);
    }

    @Override
    public String blockSpawnRule(int stateId) {
        int b = blockOf(stateId);
        return b < 0 ? null : org.domi.furnace.server.entity.spawn.SpawnPlacements.spawnRule(b);
    }

    @Override
    public String blockInstrument(int stateId) {
        return blockOf(stateId) < 0 ? null : org.domi.furnace.server.block.types.NoteBlock.instrumentName(stateId);
    }

    @Override
    public String blockOffsetType(int stateId) { int b = blockOf(stateId); return b < 0 ? null : BlockInfo.get().offsetType(b); }

    @Override
    public int blockForceSolid(int stateId) {
        int b = blockOf(stateId);
        return b < 0 ? 0 : (BlockInfo.get().forceSolidOn(b) ? 1 : 0) | (BlockInfo.get().forceSolidOff(b) ? 2 : 0);
    }

    @Override
    public boolean blockTerrainParticles(int stateId) { int b = blockOf(stateId); return b < 0 || BlockInfo.get().terrainParticles(b); }

    @Override
    public int blockFireOdds(int stateId, boolean ignite) {
        int b = blockOf(stateId);
        return b < 0 ? 0 : org.domi.furnace.server.block.types.FireBlock.odds(b, ignite);
    }

    @Override
    public boolean faceSturdy(int stateId, int dir, int type) {
        return stateId >= 0 && stateId < Blocks.get().stateCount() && dir >= 0 && dir < 6 && type >= 0 && type < 3 && BlockInfo.get().faceSturdy(stateId, dir, type);
    }

    @Override
    public boolean collisionShapeFullBlock(int stateId) {
        return stateId >= 0 && stateId < Blocks.get().stateCount() && org.domi.furnace.server.block.B.isCollisionShapeFullBlock(stateId);
    }

    @Override
    public double[] collisionBoxes(int stateId) {
        if (stateId < 0 || stateId >= Blocks.get().stateCount()) return new double[0];
        return boxes(BlockInfo.get().collisionShape(stateId));
    }

    @Override
    public int faceSturdyBits(int stateId) {
        if (stateId < 0 || stateId >= Blocks.get().stateCount()) return 0;
        BlockInfo info = BlockInfo.get();
        int bits = 0;
        for (int type = 0; type < 3; type++) for (int d = 0; d < 6; d++) if (info.faceSturdy(stateId, d, type)) bits |= 1 << (type * 6 + d);
        return bits;
    }

    @Override
    public double[] outlineBoxes(int stateId) {
        if (stateId < 0 || stateId >= Blocks.get().stateCount()) return new double[0];
        return boxes(BlockInfo.get().shape(stateId));
    }

    static double[] boxes(Shape s) {
        int c = s.boxCount();
        double[] out = new double[c * 6];
        for (int i = 0; i < c; i++) System.arraycopy(s.box(i), 0, out, i * 6, 6);
        return out;
    }

    @Override
    public String blockEntityType(int stateId) {
        Blocks blocks = Blocks.get();
        if (stateId < 0 || stateId >= blocks.stateCount() || !BlockInfo.get().hasBlockEntity(stateId)) return null;
        String name = blocks.nameOfState(stateId);
        // 상자·덫 상자는 Furnace 에서 자기 틀로 만들고, 삐걱거리는 심장은 아직 블록 엔티티 틀이 없다 — 종류는 바닐라대로.
        String chestType = org.domi.furnace.server.world.ChestBlockEntity.typeFor(stateId);
        if (chestType != null) return chestType;
        return switch (name) {
            case "minecraft:creaking_heart" -> name;
            case "minecraft:moving_piston" -> "minecraft:piston";
            default -> {
                var be = BlockBehaviors.of(stateId).newBlockEntity(new org.domi.furnace.server.block.Pos(0, 0, 0), stateId);
                yield be == null ? null : be.type();
            }
        };
    }

    @Override
    public org.domi.furnace.api.nbt.NbtCompound defaultBlockEntityNbt(int stateId) {
        Blocks blocks = Blocks.get();
        if (stateId < 0 || stateId >= blocks.stateCount() || !BlockInfo.get().hasBlockEntity(stateId)) return null;
        var origin = new org.domi.furnace.server.block.Pos(0, 0, 0);
        String name = blocks.nameOfState(stateId);
        String chestType = org.domi.furnace.server.world.ChestBlockEntity.typeFor(stateId);
        org.domi.furnace.server.block.entity.BlockEntity be = chestType != null ? org.domi.furnace.server.world.ChestBlockEntity.empty(chestType, 0, 0, 0) : switch (name) {
            case "minecraft:creaking_heart" -> null;   // 갓 만든 것은 저장할 것이 없다
            case "minecraft:moving_piston" -> null;      // 바닐라 MovingPistonBlock.newBlockEntity 는 null
            default -> BlockBehaviors.of(stateId).newBlockEntity(origin, stateId);
        };
        org.domi.furnace.server.net.io.nbt.NbtCompound tag;
        if (be == null) {
            if (name.equals("minecraft:moving_piston")) return null;
            tag = new org.domi.furnace.server.net.io.nbt.NbtCompound();
            tag.putString("id", blockEntityType(stateId));
        } else {
            tag = be.saveWithoutMetadata();
            tag.putString("id", be.type());
        }
        return ApiNbt.toApi(tag);
    }

    private volatile java.util.List<PoiTypeRow> poiTypes;

    @Override
    public java.util.List<PoiTypeRow> poiTypes() {
        var l = poiTypes;
        if (l == null) {
            l = org.domi.furnace.server.world.poi.PoiTypes.all().stream()
                    .map(t -> new PoiTypeRow(t.name(), t.maxTickets(), t.validRange())).toList();
            poiTypes = l;
        }
        return l;
    }

    @Override
    public int poiType(int stateId) {
        var t = org.domi.furnace.server.world.poi.PoiTypes.forState(stateId);
        return t == null ? -1 : t.index();
    }
}
