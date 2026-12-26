package org.domi.furnace.server.block;

import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.data.ResourceId;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.loot.*;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.protocol.Packet;
import org.domi.furnace.server.world.*;
import org.domi.furnace.server.world.gen.*;
import org.domi.furnace.server.world.gen.noise.NoiseRandom;

import java.util.*;

/** 시험용 평지 레벨: 청크를 메모리에만 두고 시각·전리품만 진짜처럼 준다. */
public class VLevel extends ChunkLevel {
    final Map<Long, ChunkColumn> chunks = new HashMap<>();
    final SuperflatWorldSource gen =
            new SuperflatWorldSource(
                    BlockRegistry.load("blocks/" + GameVersion.RESOURCE_TAG + ".txt"), 0);
    int r = 8;
    final RandomSequences seqs = new RandomSequences(1L);
    public static NetworkComponents net;

    public VLevel() {
        super(1000000);
    }

    protected ChunkColumn chunk(int x, int z) {
        if (Math.abs(x) > r || Math.abs(z) > r) return null;
        return chunks.computeIfAbsent((long) x << 32 | (z & 0xFFFFFFFFL), k -> gen.generate(x, z));
    }

    /** 지은 땅의 빛을 만든다. */
    public void relight() {
        for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++) chunk(x, z);
        chunks.values().forEach(c -> c.light(null));
        for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++) lightNewChunk(x, z);
        runLightUpdates();
    }

    protected void markDirty(int x, int z) {}

    protected void broadcastToChunk(int x, int z, Packet p) {}

    public long time = 0, day = 0;
    public int next = -1, auto = 0;
    public LootData loot;
    private final LevelServices sv =
            new LevelServices.Delegating(LevelServices.DEFAULT) {
                public long gameTime() {
                    return time;
                }

                public long dayTime() {
                    return day;
                }

                public LootData loot() {
                    return loot;
                }

                public List<ItemStack> entityDrops(
                        String t,
                        LootEntity self,
                        double x,
                        double y,
                        double z,
                        LootDamageSource src,
                        Player lp,
                        long seed) {
                    var P =
                            new LootParams()
                                    .with(LootParams.THIS_ENTITY, self)
                                    .with(LootParams.ORIGIN, new double[] {x, y, z})
                                    .with(LootParams.DAMAGE_SOURCE, src)
                                    .with(LootParams.ATTACKING_ENTITY, src.entity())
                                    .with(LootParams.DIRECT_ATTACKING_ENTITY, src.directEntity());
                    return roll(t, P, seed);
                }

                public List<ItemStack> blockDrops(
                        String t,
                        int state,
                        double x,
                        double y,
                        double z,
                        ItemStack tool,
                        Object entity,
                        Float er,
                        NbtCompound be) {
                    if (t == null || t.equals("minecraft:empty")) return List.of();
                    return roll(
                            t,
                            new LootParams()
                                    .with(LootParams.ORIGIN, new double[] {x, y, z})
                                    .with(LootParams.TOOL, NetworkComponents.toLootStack(tool))
                                    .with(
                                            LootParams.BLOCK_STATE,
                                            org.domi.furnace.server.ServerCore.lootBlockState(
                                                    state))
                                    .with(LootParams.EXPLOSION_RADIUS, er),
                            0L);
                }

                public List<ItemStack> giftLoot(
                        String t, LootEntity self, double x, double y, double z) {
                    var P =
                            new LootParams()
                                    .with(LootParams.THIS_ENTITY, self)
                                    .with(LootParams.ORIGIN, new double[] {x, y, z});
                    return roll(t, P, 0L);
                }

                List<ItemStack> roll(String t, LootParams P, long seed) {
                    if (loot == null) return List.of();
                    var world =
                            new LootWorld() {
                                public NoiseRandom random() {
                                    throw new IllegalStateException();
                                }

                                public NoiseRandom randomSequence(ResourceId id) {
                                    return seqs.get(id);
                                }
                            };
                    var table = loot.table(t);
                    var out = new ArrayList<ItemStack>();
                    for (var st : table.getRandomItems(table.context(loot, world, P, seed))) {
                        var is = net.toItemStack(st);
                        if (!is.isEmpty()) out.add(is);
                    }
                    return out;
                }

                public String biomeAt(int x, int y, int z) {
                    return "minecraft:plains";
                }
            };

    protected LevelServices services() {
        return sv == null ? LevelServices.DEFAULT : sv;
    }

    public int nextEntityId() {
        return next >= 0 ? next : auto++;
    }
}
