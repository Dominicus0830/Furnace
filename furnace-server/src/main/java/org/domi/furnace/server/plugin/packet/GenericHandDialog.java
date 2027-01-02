package org.domi.furnace.server.plugin.packet;

import static org.domi.furnace.server.plugin.packet.GenericCodec.BLOCK_POS;
import static org.domi.furnace.server.plugin.packet.GenericCodec.BOOL;
import static org.domi.furnace.server.plugin.packet.GenericCodec.F32;
import static org.domi.furnace.server.plugin.packet.GenericCodec.IDENTIFIER;
import static org.domi.furnace.server.plugin.packet.GenericCodec.NBT;
import static org.domi.furnace.server.plugin.packet.GenericCodec.NULLABLE_NBT;
import static org.domi.furnace.server.plugin.packet.GenericCodec.STRING;
import static org.domi.furnace.server.plugin.packet.GenericCodec.TEXT;
import static org.domi.furnace.server.plugin.packet.GenericCodec.node;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.domi.furnace.api.nbt.NbtCompound;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.schema.PacketDef;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.server.net.io.Types;
import org.domi.furnace.server.plugin.packet.GenericCodec.Compiled;
import org.domi.furnace.server.plugin.packet.GenericCodec.Node;

/** 1.21.6~8 에 새로 생긴 패킷의 손 코덱(대화 창·시험 블록·위치 표시 막대). */
final class GenericHandDialog {

    private GenericHandDialog() {}

    private static final Node VARINT = GenericCodec.integer("varint", Integer.class);

    private static final List<String> TEST_BLOCK_MODES = List.of("START", "LOG", "FAIL", "ACCEPT");
    private static final List<String> TEST_ACTIONS = List.of("INIT", "QUERY", "SET", "RESET", "SAVE", "EXPORT", "RUN");
    private static final List<String> TEST_STATUS = List.of("CLEARED", "RUNNING", "FINISHED");
    private static final List<String> ROTATIONS = List.of("NONE", "CLOCKWISE_90", "CLOCKWISE_180", "COUNTERCLOCKWISE_90");
    private static final List<String> WAYPOINT_OPS = List.of("TRACK", "UNTRACK", "UPDATE");
    private static final List<String> WAYPOINT_TYPES = List.of("EMPTY", "POSITION", "CHUNK", "AZIMUTH");

    private static final Node VEC3I = node(BlockPos.class, b -> new BlockPos(Types.readVarInt(b), Types.readVarInt(b), Types.readVarInt(b)), (o, v) -> {
        BlockPos p = (BlockPos) v;
        Types.writeVarInt(o, p.x());
        Types.writeVarInt(o, p.y());
        Types.writeVarInt(o, p.z());
    });

    /** 길이(65536 이하) 머리 뒤의 선택 NBT(바닐라 custom_click_action payload). 플러그인 API 는 compound 만 다룬다. */
    private static final Node PREFIXED_NBT = node(Optional.class, b -> {
        int n = Types.readVarInt(b);
        if (n < 0 || n > 65536 || n > b.readableBytes()) throw new IllegalArgumentException("payload length out of range: " + n);
        ByteBuf slice = b.readSlice(n);
        Object v = NULLABLE_NBT.read(slice);
        if (slice.isReadable()) throw new IllegalArgumentException("payload has bytes left over");
        return v;
    }, (o, v) -> {
        ByteBuf body = Unpooled.buffer();
        try {
            NULLABLE_NBT.write(body, v);
            if (body.readableBytes() > 65536) throw new IllegalArgumentException("payload is longer than 65536 bytes");
            Types.writeVarInt(o, body.readableBytes());
            o.writeBytes(body);
        } finally {
            body.release();
        }
    });

    /** Holder&lt;Dialog&gt;: {registry_id (-1 = 직접 정의), definition Optional&lt;NbtCompound&gt;}. */
    private static final Node DIALOG = node(PacketStruct.class, b -> {
        int id = Types.readVarInt(b) - 1;
        return struct("registry_id", id, "definition", id < 0 ? Optional.of(NBT.read(b)) : Optional.empty());
    }, (o, v) -> {
        PacketStruct s = (PacketStruct) v;
        int id = need(s, "registry_id", Integer.class);
        Optional<?> def = need(s, "definition", Optional.class);
        if (id < -1 || (id < 0) != def.isPresent()) throw new IllegalArgumentException("a dialog is a registry_id, or -1 with a definition: " + s);
        Types.writeVarInt(o, id + 1);
        if (id < 0) {
            if (!(def.get() instanceof NbtCompound c)) throw new IllegalArgumentException("definition must be an NbtCompound: " + def.get());
            NBT.write(o, c);
        }
    });

    private static final Node OPTIONAL_ID = GenericCodec.optional(IDENTIFIER, false);
    private static final Node OPTIONAL_TEXT = GenericCodec.optional(TEXT, false);

    private static final Node TEST_DATA = GenericCodec.structNode(new GenericHand.Seq()
            .f("test", OPTIONAL_ID).f("size", VEC3I).f("rotation", named("Rotation", ROTATIONS)).f("ignore_entities", BOOL)
            .f("status", named("Status", TEST_STATUS)).f("error_message", OPTIONAL_TEXT).build());

    /** TrackedWaypoint: {uuid|name, style, color(0xRRGGBB), type, position(CHUNK 은 y=0), azimuth}. */
    private static final Node WAYPOINT = node(PacketStruct.class, b -> {
        boolean isUuid = b.readBoolean();
        Optional<UUID> uuid = isUuid ? Optional.of(Types.readUuid(b)) : Optional.empty();
        Optional<String> name = isUuid ? Optional.empty() : Optional.of(Types.readString(b, 32767));
        String style = Types.readString(b, 32767);
        Optional<Integer> color = b.readBoolean() ? Optional.of(b.readUnsignedByte() << 16 | b.readUnsignedByte() << 8 | b.readUnsignedByte())
                : Optional.empty();
        String type = constant(WAYPOINT_TYPES, Types.readVarInt(b), "waypoint type");
        Optional<BlockPos> pos = Optional.empty();
        Optional<Float> azimuth = Optional.empty();
        switch (type) {
            case "POSITION" -> pos = Optional.of((BlockPos) VEC3I.read(b));
            case "CHUNK" -> pos = Optional.of(new BlockPos(Types.readVarInt(b), 0, Types.readVarInt(b)));
            case "AZIMUTH" -> azimuth = Optional.of(b.readFloat());
            default -> {}
        }
        return struct("uuid", uuid, "name", name, "style", style, "color", color, "type", type, "position", pos, "azimuth", azimuth);
    }, (o, v) -> {
        PacketStruct s = (PacketStruct) v;
        Optional<?> uuid = need(s, "uuid", Optional.class), name = need(s, "name", Optional.class);
        if (uuid.isPresent() == name.isPresent()) throw new IllegalArgumentException("a waypoint has exactly one of uuid and name: " + s);
        o.writeBoolean(uuid.isPresent());
        if (uuid.isPresent()) Types.writeUuid(o, (UUID) uuid.get());
        else Types.writeString(o, (String) name.get());
        Types.writeString(o, need(s, "style", String.class));
        Optional<?> color = need(s, "color", Optional.class);
        o.writeBoolean(color.isPresent());
        if (color.isPresent()) o.writeMedium((Integer) color.get());
        String type = need(s, "type", String.class);
        int t = WAYPOINT_TYPES.indexOf(type);
        if (t < 0) throw new IllegalArgumentException("waypoint type must be one of " + WAYPOINT_TYPES + ": " + type);
        Types.writeVarInt(o, t);
        Optional<?> pos = need(s, "position", Optional.class), azimuth = need(s, "azimuth", Optional.class);
        switch (type) {
            case "POSITION", "CHUNK" -> {
                if (!(pos.orElse(null) instanceof BlockPos p)) throw new IllegalArgumentException(type + " needs a position: " + s);
                if (t == 1) VEC3I.write(o, p);
                else {
                    Types.writeVarInt(o, p.x());
                    Types.writeVarInt(o, p.z());
                }
            }
            case "AZIMUTH" -> F32.write(o, azimuth.orElseThrow(() -> new IllegalArgumentException("AZIMUTH needs an azimuth: " + s)));
            default -> {}
        }
    });

    static Compiled compile(GenericCodec c, PacketDef d) {
        return switch (d.wireName()) {
            case "show_dialog" -> new GenericHand.Seq().f("dialog", DIALOG).build();
            case "custom_click_action" -> new GenericHand.Seq().f("id", IDENTIFIER).f("payload", PREFIXED_NBT).build();
            case "test_instance_block_status" -> new GenericHand.Seq().f("status", TEXT).f("size", GenericCodec.optional(VEC3I, false)).build();
            case "waypoint" -> new GenericHand.Seq().f("operation", named("Operation", WAYPOINT_OPS)).f("waypoint", WAYPOINT).build();
            case "set_test_block" -> new GenericHand.Seq().f("position", BLOCK_POS).f("mode", named("TestBlockMode", TEST_BLOCK_MODES))
                    .f("message", STRING).build();
            case "test_instance_block_action" -> new GenericHand.Seq().f("pos", BLOCK_POS).f("action", named("Action", TEST_ACTIONS))
                    .f("data", TEST_DATA).build();
            default -> throw new IllegalStateException(d.wireName());
        };
    }

    private static Node named(String what, List<String> names) {
        return GenericCodec.enumNode(what, names, "varint");
    }

    private static String constant(List<String> names, int i, String what) {
        if (i < 0 || i >= names.size()) throw new IllegalArgumentException(what + " out of range: " + i);
        return names.get(i);
    }

    private static PacketStruct struct(Object... kv) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int i = 0; i < kv.length; i += 2) m.put((String) kv[i], kv[i + 1]);
        return PacketStruct.of(m);
    }

    private static <T> T need(PacketStruct s, String name, Class<T> type) {
        Object v = s.asMap().get(name);
        if (!type.isInstance(v)) throw new IllegalArgumentException(name + " must be a " + type.getSimpleName() + ": " + s);
        return type.cast(v);
    }
}
