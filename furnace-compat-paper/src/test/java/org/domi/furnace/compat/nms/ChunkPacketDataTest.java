package org.domi.furnace.compat.nms;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.papermc.paper.antixray.ChunkPacketInfo;
import io.netty.buffer.Unpooled;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.game.ClientboundLevelChunkPacketData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.domi.furnace.compat.paper.Compat;
import org.domi.furnace.server.net.protocol.play.ChunkSerializer;
import org.domi.furnace.server.world.ChunkSnapshot;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

/** NMS 로 청크에서 만든 패킷 본문(ChunkPacketInfo 포함)이 서버가 보내는 본문과 같은지. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ChunkPacketDataTest {

    FurnaceTestServer server;
    ServerLevel level;
    org.domi.furnace.api.world.BlockPos at;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(CraftServer.INSTANCE);
        TestPlayer tp = server.join("Chunky");
        server.tick(3);
        var loc = tp.player().location();
        at = new org.domi.furnace.api.world.BlockPos((int) Math.floor(loc.x()), (int) Math.floor(loc.y()) + 5, (int) Math.floor(loc.z()));
        level = ((CraftWorld) Compat.player(tp.player()).getWorld()).getHandle();
    }

    @AfterAll
    void stop() { server.close(); }

    @Test
    void dataFromChunkEqualsWhatTheServerSends() {
        BlockPos base = new BlockPos(at.x() & ~15, at.y(), at.z() & ~15);
        server.onRegion(at, () -> {
            var blocks = List.of(Blocks.STONE, Blocks.DIRT, Blocks.OAK_PLANKS, Blocks.GLASS, Blocks.SAND, Blocks.GRAVEL, Blocks.COBBLESTONE,
                    Blocks.BRICKS, Blocks.OBSIDIAN, Blocks.BOOKSHELF, Blocks.GOLD_ORE, Blocks.IRON_ORE, Blocks.COAL_ORE, Blocks.DIAMOND_ORE,
                    Blocks.NETHERRACK, Blocks.END_STONE, Blocks.CLAY, Blocks.ICE);
            // 서버 팔레트에 옛 항목이 남는 구역(놓았다 바꾼 블록)
            level.setBlock(base.offset(0, 0, 0), Blocks.EMERALD_BLOCK.defaultBlockState(), 3);
            level.setBlock(base.offset(0, 0, 0), Blocks.STONE.defaultBlockState(), 3);
            for (int i = 0; i < blocks.size(); i++) level.setBlock(base.offset(i % 16, i / 16, 3), blocks.get(i).defaultBlockState(), 3);
            level.setBlock(base.offset(1, 3, 1), Blocks.CHEST.defaultBlockState(), 3);
            level.setBlock(base.offset(2, 3, 2), Blocks.BEACON.defaultBlockState(), 3);
            return null;
        });
        server.tick(2);
        server.onRegion(at, () -> {
            LevelChunk chunk = level.getChunkAt(base);
            int cx = base.getX() >> 4, cz = base.getZ() >> 4;
            var sent = serverData(cx, cz);
            ChunkPacketInfo<BlockState> info = new ChunkPacketInfo<>(null, chunk);
            var made = new ClientboundLevelChunkPacketData(chunk, info);

            assertArrayEquals(sent.furnaceBuffer(), made.furnaceBuffer(), "구역 바이트");
            assertArrayEquals(made.furnaceBuffer(), info.getBuffer());
            var heights = made.getHeightmaps();
            for (var key : List.of(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE)) {
                assertArrayEquals(sent.getHeightmaps().get(key), heights.get(key), key.toString());
            }
            assertEquals(blockEntities(sent), blockEntities(made), "블록 엔티티");

            // 자리표: 적힌 자리에서 읽은 칸 번호를 팔레트로 되찾으면 청크의 블록이다
            int section = chunk.getSectionIndex(base.getY());
            assertTrue(info.isWritten(section));
            int bits = info.getBits(section), perLong = 64 / bits;
            var buffer = Unpooled.wrappedBuffer(info.getBuffer());
            for (int cell = 0; cell < 4096; cell++) {
                long word = buffer.getLong(info.getIndex(section) + cell / perLong * 8);
                int id = (int) (word >>> (cell % perLong * bits) & (1L << bits) - 1);
                BlockPos p = new BlockPos((cx << 4) + (cell & 15), (base.getY() >> 4 << 4) + (cell >> 8), (cz << 4) + (cell >> 4 & 15));
                assertEquals(Block.BLOCK_STATE_REGISTRY.getId(chunk.getBlockState(p)), Block.BLOCK_STATE_REGISTRY.getId(info.getPalette(section).valueFor(id)),
                        "cell " + cell);
            }
            return null;
        });
    }

    private ClientboundLevelChunkPacketData serverData(int cx, int cz) {
        var world = server.internals().world();
        var snapshot = ChunkSnapshot.of(cx, cz, world.loadedChunkColumn(cx, cz));
        var body = Unpooled.buffer();
        ChunkSerializer.serialize(body, snapshot, 15, 6, world.dimensionType().minY(), world.dimensionType().hasSkyLight());
        body.skipBytes(8);
        return new ClientboundLevelChunkPacketData(new RegistryFriendlyByteBuf(body, net.minecraft.core.RegistryAccess.SERVER), cx, cz);
    }

    private static java.util.Set<String> blockEntities(ClientboundLevelChunkPacketData data) {
        var out = new java.util.TreeSet<String>();
        for (Object o : data.furnaceBlockEntities()) {
            Object[] v = ClientboundLevelChunkPacketData.furnaceInfoValues(o);
            out.add(v[0] + " " + v[1] + " " + NmsBlockEntityTypes.registry().getId((net.minecraft.world.level.block.entity.BlockEntityType<?>) v[2]) + " " + v[3]);
        }
        return out;
    }
}
