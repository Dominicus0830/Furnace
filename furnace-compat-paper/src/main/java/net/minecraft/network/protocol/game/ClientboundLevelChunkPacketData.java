package net.minecraft.network.protocol.game;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import io.papermc.paper.antixray.ChunkPacketInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.level.block.entity.BlockEntityType;
import org.domi.furnace.compat.nms.NbtWire;
import org.domi.furnace.compat.nms.NmsBlockEntityTypes;

/**
 * 청크 자료 shim(Mojang 이름, T-182). 바닐라 1.21.5 부터의 모양 — 하이트맵(종류 → long[]), 구역 데이터 바이트(buffer), 블록 엔티티 항목 목록.
 * 패킷 라이브러리는 필드를 형식으로 찾고(ProtocolLib WrappedLevelChunkData.ChunkData: Map·byte[]·List), 항목 클래스는
 * List 필드의 형식 인자에서 찾는다 — 그래서 {@code List<BlockEntityInfo>} 로 선언한다. 블록을 숨기는 플러그인(Orebfuscator)은 buffer 를 바꿔 넣는다.
 */
public class ClientboundLevelChunkPacketData {

    /** 바닐라: buffer 상한(2 MiB). */
    private static final int TWO_MEGABYTES = 2097152;

    private final Map<Heightmap.Types, long[]> heightmaps;
    private final byte[] buffer;
    private final List<BlockEntityInfo> blockEntitiesData;
    /** Paper: 블록 엔티티가 {@code Paper.excessiveTELimit} 을 넘으면 갱신 패킷이 있는 것은 따로 보낸다. */
    private final java.util.List<net.minecraft.network.protocol.Packet<?>> extraPackets = new java.util.ArrayList<>();

    private static final int TE_LIMIT = Integer.getInteger("Paper.excessiveTELimit", 750);

    public ClientboundLevelChunkPacketData(LevelChunk chunk) { this(chunk, (ChunkPacketInfo<BlockState>) null); }

    /**
     * 바닐라·Paper: 불러온 청크에서 본문을 만든다(2026-12-23). 크기를 먼저 재지 않고 늘어나는 버퍼에 쓴 뒤 자른다 — 다른 스레드에서 읽는 사이
     * 청크가 바뀌어도 길이가 어긋나지 않는다. 읽기 규칙은 {@code LevelChunkSection#write} 를 따른다.
     */
    public ClientboundLevelChunkPacketData(LevelChunk chunk, ChunkPacketInfo<BlockState> info) {
        this.heightmaps = new EnumMap<>(Heightmap.Types.class);
        for (var entry : chunk.getHeightmaps()) {
            if (entry.getKey().sendToClient()) heightmaps.put(entry.getKey(), entry.getValue().getRawData().clone());
        }
        var out = new FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
        extractChunkData(out, chunk, info);
        this.buffer = io.netty.buffer.ByteBufUtil.getBytes(out);
        if (info != null) info.setBuffer(buffer);
        this.blockEntitiesData = new ArrayList<>();
        int total = 0;
        for (var entry : chunk.getBlockEntities().entrySet()) {
            BlockEntity be = entry.getValue();
            var update = be.getUpdatePacket();
            if (++total > TE_LIMIT && update != null) {
                extraPackets.add(update);
                continue;
            }
            CompoundTag tag = update instanceof ClientboundBlockEntityDataPacket data ? be.sanitizeSentNbt(data.getTag()) : null;
            BlockPos pos = be.getBlockPos();
            blockEntitiesData.add(new BlockEntityInfo((pos.getX() & 15) << 4 | (pos.getZ() & 15), pos.getY(), be.getType(),
                    tag == null || tag.isEmpty() ? null : tag));
        }
    }

    public static void extractChunkData(FriendlyByteBuf buf, LevelChunk chunk) { extractChunkData(buf, chunk, null); }

    public static void extractChunkData(FriendlyByteBuf buf, LevelChunk chunk, ChunkPacketInfo<BlockState> info) {
        LevelChunkSection[] sections = chunk.getSections();
        for (int i = 0; i < sections.length; i++) sections[i].write(buf, info, i);
    }

    /** 바닐라: 바이트에서 읽기. 하이트맵은 (종류 번호, 길이가 붙은 long[]) 목록이고 모르는 번호는 0번으로 본다. */
    public ClientboundLevelChunkPacketData(RegistryFriendlyByteBuf buf, int x, int z) {
        this.heightmaps = new EnumMap<>(Heightmap.Types.class);
        Heightmap.Types[] types = Heightmap.Types.values();
        for (int n = buf.readVarInt(); n > 0; n--) {
            int id = buf.readVarInt();
            heightmaps.put(types[id >= 0 && id < types.length ? id : 0], buf.readLongArray());
        }
        int size = buf.readVarInt();
        if (size < 0 || size > TWO_MEGABYTES) throw new RuntimeException("Chunk Packet trying to allocate too much memory on read.");
        this.buffer = new byte[size];
        buf.readBytes(this.buffer);
        int n = buf.readVarInt();
        this.blockEntitiesData = new ArrayList<>(Math.min(n, 1024));
        for (int i = 0; i < n; i++) {
            int packedXZ = buf.readUnsignedByte();
            int y = buf.readShort();
            BlockEntityType<?> type = NmsBlockEntityTypes.registry().byId(buf.readVarInt());
            var tag = NbtWire.read(buf);
            blockEntitiesData.add(new BlockEntityInfo(packedXZ, y, type, tag == null ? null : CompoundTag.fromFurnace(tag)));
        }
    }

    /** 이 모듈 전용: 값으로(Furnace 패킷에서 되돌릴 때). 바닐라에 없는 생성자라 공개하지 않는다(라이브러리가 생성자를 모양으로 찾는다). */
    public static ClientboundLevelChunkPacketData furnace(Map<Heightmap.Types, long[]> heightmaps, byte[] buffer, List<?> blockEntitiesData) {
        return new ClientboundLevelChunkPacketData(heightmaps, buffer, blockEntitiesData);
    }

    private ClientboundLevelChunkPacketData(Map<Heightmap.Types, long[]> heightmaps, byte[] buffer, List<?> blockEntitiesData) {
        this.heightmaps = heightmaps;
        this.buffer = buffer;
        this.blockEntitiesData = new ArrayList<>(blockEntitiesData.size());
        for (Object o : blockEntitiesData) this.blockEntitiesData.add((BlockEntityInfo) o);
    }

    /** 이 모듈 전용: 블록 엔티티 항목 만들기(바닐라처럼 항목 클래스는 private 이다). */
    public static Object furnaceInfo(int packedXZ, int y, BlockEntityType<?> type, CompoundTag tag) { return new BlockEntityInfo(packedXZ, y, type, tag); }

    /** 이 모듈 전용: 항목 값 [packedXZ, y, type, tag]. */
    public static Object[] furnaceInfoValues(Object info) {
        BlockEntityInfo e = (BlockEntityInfo) info;
        return new Object[] {e.packedXZ, e.y, e.type, e.tag};
    }

    /** 바닐라: 바이트로 쓰기. */
    public void write(RegistryFriendlyByteBuf buf) {
        buf.writeVarInt(heightmaps.size());
        heightmaps.forEach((type, data) -> {
            buf.writeVarInt(type.ordinal());
            buf.writeLongArray(data);
        });
        buf.writeVarInt(buffer.length);
        buf.writeBytes(buffer);
        buf.writeVarInt(blockEntitiesData.size());
        for (BlockEntityInfo e : blockEntitiesData) {
            buf.writeByte(e.packedXZ);
            buf.writeShort(e.y);
            buf.writeVarInt(NmsBlockEntityTypes.registry().getId(e.type));
            NbtWire.write(buf, e.tag == null ? null : e.tag.furnace());
        }
    }

    /** 바닐라: 구역 데이터를 읽는 버퍼. */
    public FriendlyByteBuf getReadBuffer() { return new FriendlyByteBuf(io.netty.buffer.Unpooled.wrappedBuffer(buffer)); }

    public Map<Heightmap.Types, long[]> getHeightmaps() { return heightmaps; }

    /** 이 모듈 전용: 구역 데이터 바이트(복사하지 않는다). */
    public byte[] furnaceBuffer() { return buffer; }

    /** 이 모듈 전용: 블록 엔티티 항목({@link #furnaceInfoValues} 로 읽는다). */
    public List<?> furnaceBlockEntities() { return blockEntitiesData; }

    /** 바닐라: 블록 엔티티 항목 하나(private, 필드도 바닐라처럼 final — 스키마 privateAccess). packedXZ = 구역 안 (x &lt;&lt; 4) | z. */
    private static class BlockEntityInfo {

        final int packedXZ;
        final int y;
        final BlockEntityType<?> type;
        final CompoundTag tag;

        BlockEntityInfo(int packedXZ, int y, BlockEntityType<?> type, CompoundTag tag) {
            this.packedXZ = packedXZ;
            this.y = y;
            this.type = type;
            this.tag = tag;
        }
    }
}
