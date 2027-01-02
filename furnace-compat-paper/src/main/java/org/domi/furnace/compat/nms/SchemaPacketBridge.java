package org.domi.furnace.compat.nms;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.domi.furnace.api.Furnace;
import org.domi.furnace.api.packet.GenericPacket;
import org.domi.furnace.api.packet.PacketDirection;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;
import org.domi.furnace.api.packet.schema.FieldDef;
import org.domi.furnace.api.packet.schema.PacketDef;
import org.domi.furnace.api.packet.schema.PacketSchema;
import org.domi.furnace.api.packet.schema.StructDef;
import org.domi.furnace.api.packet.schema.TypeDecl;
import org.domi.furnace.api.packet.schema.TypeRef;

/**
 * 스키마로 생성한 clientbound 패킷 shim → Furnace {@link GenericPacket}(easy-nms E4c). 보내기 다리가 쓴다. 플러그인용이 아니다.
 *
 * <p>필드 나열 종류(스키마 custom 이 아닌 것)는 스키마 필드를 차례로 바꾼다 — 이름은 snake_case, 값은 서버 범용 코덱(GenericCodec)이
 * 같은 스키마 타입에 쓰는 값 종류와 같다(Component → Text, BlockPos → api BlockPos, enum → 상수 이름, Holder·ResourceKey·ResourceLocation → 이름,
 * 내포 record·class → PacketStruct, nullable → Optional). 바닐라 와이어 바이트는 서버 코덱이 만든다.
 * 종류마다 변환 계획을 처음 한 번 만들어 둔다(스키마 해석·필드 반사를 보낼 때마다 하지 않는다).
 * 손 코덱 종류(custom)는 종류마다 서버 손 코덱의 모양으로 바꾼다(E4c-2, {@link #compileCustom}). 타입 레코드 종류는 아직 바꾸지 않는다(E4c-3) —
 * {@link #supports} 가 false 이고 보내면 까닭을 밝혀 거절한다.
 */
public final class SchemaPacketBridge {

    private SchemaPacketBridge() {}

    private static final PacketSchema SCHEMA = PacketSchema.current();

    /** 서버 범용 코덱이 play 연결로 다루는 단계(GenericCodec.PLAY_STATES 와 같다). */
    private static final Set<String> PLAY_STATES = Set.of("game", "common", "cookie", "ping");

    /** 서버 범용 코덱의 Holder 표와 같다(그 밖의 Holder 는 서버도 못 쓴다). */
    private static final Set<String> HOLDERS = Set.of("MobEffect", "DimensionType", "SoundEvent", "Attribute");

    /** 이 다리가 값을 바꿀 줄 아는 타입 와이어(나머지 — global_pos 등 — 는 shim 이 아직 빈 껍데기다). */
    private static final Set<String> WIRES = Set.of("component", "identifier", "block_pos", "item_stack", "block_state", "nbt", "i64", "vec3", "registry_id",
            "number_format", "argument_signatures", "chat_session", "last_seen_update", "message_signature_packed", "chat_type_bound", "recipe_display_id",
            "minecart_step");

    private static final Set<String> REGISTRY_IDS = Set.of("net.minecraft.world.item.Item", "net.minecraft.world.level.block.Block",
            "net.minecraft.world.entity.EntityType", "net.minecraft.world.inventory.MenuType");

    /** 값 하나의 변환(at = 오류 글에 쓸 자리). */
    private interface Conv {
        Object apply(Object v, String at);
    }

    /**
     * 종류 하나의 계획: 보낼 수 있으면 fields·convs(필드 나열 종류) 또는 custom(손 코덱 종류), 아니면 refusal(까닭).
     * 손 코덱 종류의 convs 는 스키마 필드마다 범용 변환이고 범용으로 못 바꾸는 필드는 null 이다(그 필드는 custom 이 직접 바꾼다).
     */
    private record Plan(PacketDef def, PacketType<?> type, List<String> names, List<Conv> convs, List<String> fields, Custom custom, String refusal) {}

    /** 손 코덱 종류의 값 바꾸기: shim 값(스키마 필드 순서, 부모 필드 포함) → 서버 손 코덱의 필드(와이어 순서). */
    private interface Custom {
        LinkedHashMap<String, Object> apply(Object[] v, Plan p, String at);
    }

    private static final Map<String, Plan> PLANS = new ConcurrentHashMap<>();
    /** 스키마 키 → 보내기 계획(PLANS 와 같은 계획). */
    private static final Map<String, Plan> BY_KEY = new ConcurrentHashMap<>();

    /** 계획을 만들 수 없는 타입(그 까닭). */
    private static final class NoBridge extends RuntimeException {
        NoBridge(String why) { super(why, null, false, false); }
    }

    /** 스키마 키("game/clientbound/open_sign_editor")의 패킷 정의. */
    static Optional<PacketDef> def(String schemaKey) {
        String[] k = schemaKey.split("/", 3);
        if (k.length != 3) return Optional.empty();
        PacketDirection dir = k[1].equals("clientbound") ? PacketDirection.CLIENTBOUND : k[1].equals("serverbound") ? PacketDirection.SERVERBOUND : null;
        return dir == null ? Optional.empty() : SCHEMA.packet(k[0], dir, k[2]);
    }

    private static Plan plan(PacketDef d) {
        return PLANS.computeIfAbsent(d.state() + "/" + d.direction() + "/" + d.wireName(), k -> compile(d, false));
    }

    /** 받은 패킷(serverbound) 계획 — 보내기 계획과 따로 둔다(보내기에서는 serverbound 를 거절한다). */
    private static final Map<String, Plan> RECEIVED = new ConcurrentHashMap<>();

    private static Plan planReceived(PacketDef d) {
        return RECEIVED.computeIfAbsent(d.state() + "/" + d.direction() + "/" + d.wireName(), k -> compile(d, true));
    }

    private static Plan refuse(PacketDef d, PacketType<?> t, String why) { return new Plan(d, t, null, null, null, null, why); }

    /**
     * @param received 받은 패킷(serverbound — 클라이언트가 보낸 것을 패킷 라이브러리에 보여 주고 되돌릴 때, 2b-3). false 면 보내기(clientbound 만).
     */
    private static Plan compile(PacketDef d, boolean received) {
        if (!received && d.direction() != PacketDirection.CLIENTBOUND) {
            return refuse(d, null, "a serverbound packet - the server cannot send it to a client (vanilla fails to encode it on a play connection too). To inject it as received, use Furnace PacketService.receive");
        }
        if (received && d.direction() != PacketDirection.SERVERBOUND) return refuse(d, null, "a clientbound packet - not a packet the server receives");
        if (!PLAY_STATES.contains(d.state())) {
            return refuse(d, null, "a " + d.state() + " stage packet - " + (received ? "the Furnace packet API only handles play connection packets"
                    : "it cannot be sent on a play connection (vanilla fails to encode it too)"));
        }
        PacketType<?> t = PacketTypes.byName(d.direction(), "minecraft:" + d.wireName());
        if (t == null) return refuse(d, null, "not in the Furnace packet kind table");
        if (t.typed() && !t.fieldBacked()) {
            return refuse(d, t, received ? "a Furnace typed record kind (ServerboundBridge handles it)"
                    : "a Furnace typed record kind, so there is no shim conversion yet - use the records of the Furnace packet API (docs/api/packets.md)");
        }
        if (!received && ChunkPacketBridge.handles(d.wireName())) {
            return refuse(d, t, "handled directly by a hand-written shim (ChunkPacketBridge - not a generic shim)");
        }
        if (handCodec(d)) return compileCustom(d, t);
        if (d.superType() != null) return refuse(d, t, "kinds with parent class fields are not handled yet");
        try {
            List<String> names = new ArrayList<>();
            List<Conv> convs = new ArrayList<>();
            List<String> fields = new ArrayList<>();
            for (FieldDef f : d.fields()) {
                names.add(snake(f.name()));
                convs.add(field(f, d.javaPackage(), 0));
                fields.add(f.name());
            }
            return new Plan(d, t, List.copyOf(names), List.copyOf(convs), List.copyOf(fields), null, null);
        } catch (NoBridge e) {
            return refuse(d, t, e.getMessage() + " - use GenericPacket of the Furnace packet API (docs/api/packets.md)");
        }
    }

    // ------------------------------------------------------------------ 손 코덱 종류(E4c-2)

    /**
     * 손 코덱 종류(스키마 custom): 서버 손 코덱(GenericHand)의 필드 이름·순서·모양으로 바꾼다. 범용 변환이 되는 필드는 그것을 쓰고,
     * 나머지(라이브러리 Pair·배열·Holder 등)는 종류마다 직접 바꾼다. 바닐라 write 가 보지 않는 필드(팀 method 1 의 parameters 등)는 바닐라처럼 버린다.
     * 대응표가 없는 종류는 까닭과 함께 거절한다(docs/feature-parity/compat-nms-packets-2026-11-12.md).
     */
    private static Plan compileCustom(PacketDef d, PacketType<?> t) {
        String key = customKey(d);
        String no = CUSTOM_REFUSALS.get(key);
        if (no != null) return refuse(d, t, no + " - use GenericPacket of the Furnace packet API (docs/api/packets.md)");
        Custom c = custom(key);
        if (c == null) {
            return refuse(d, t, "the wire is not a field list (hand codec) and cannot be converted from the shim yet - use GenericPacket of the Furnace packet API (docs/api/packets.md)");
        }
        List<FieldDef> all = new ArrayList<>();
        String pkg = d.javaPackage();
        if (d.superType() != null) {
            String base = SCHEMA.resolve(d.superType().name(), pkg);
            StructDef st = base == null ? null : SCHEMA.struct(base).orElse(null);
            if (st == null) return refuse(d, t, "parent class " + d.superType() + " was not found in the schema");
            all.addAll(st.fields());
        }
        all.addAll(d.fields());
        List<String> names = new ArrayList<>();
        List<Conv> convs = new ArrayList<>();
        List<String> fields = new ArrayList<>();
        for (FieldDef f : all) {
            names.add(snake(f.name()));
            Conv cv;
            try {
                cv = field(f, pkg, 0);
            } catch (NoBridge e) {
                cv = null;   // 이 필드는 custom 이 직접 바꾼다
            }
            convs.add(cv);
            fields.add(f.name());
        }
        return new Plan(d, t, List.copyOf(names), java.util.Collections.unmodifiableList(convs), List.copyOf(fields), c, null);
    }

    /** 손 코덱 표의 열쇠: clientbound 는 와이어 이름, serverbound 는 "s:" + 와이어 이름(player_abilities 처럼 두 방향에 같은 이름이 있다). */
    static String customKey(PacketDef d) { return (d.direction() == PacketDirection.SERVERBOUND ? "s:" : "") + d.wireName(); }

    /** 서버가 손 코덱으로 읽고 쓰는 종류인가 — 스키마 custom 이거나, 값 레코드(PositionMoveRotation·Input)를 펼쳐 놓는 종류. */
    static boolean handCodec(PacketDef d) { return d.custom() || custom(customKey(d)) != null; }

    /** 대응표를 두지 않은 손 코덱 종류(play)와 까닭. 타입 레코드 종류(add_entity 등)는 그 앞에서 따로 거절된다. */
    private static final Map<String, String> CUSTOM_REFUSALS = Map.of(
            "boss_event", "the boss bar operation is a package-private interface (Operation) in vanilla too and the BossEvent shim is still empty, so the shim value cannot be read");

    /** 스키마 필드 i 를 범용 변환으로. */
    private static Object g(Object[] v, Plan p, int i, String at) {
        Conv c = p.convs().get(i);
        if (c == null) throw new IllegalStateException(p.def().wireName() + "." + p.fields().get(i) + " has no generic conversion");
        return c.apply(v[i], at + "." + p.fields().get(i));
    }

    /** 서명 채팅: 본문·가린 글자는 채팅 값 변환으로, 나머지는 이름 그대로. */
    private static LinkedHashMap<String, Object> playerChat(Object[] v, Plan p, String at) {
        LinkedHashMap<String, Object> m = new LinkedHashMap<>();
        for (int i = 0; i < p.names().size(); i++) {
            String n = p.names().get(i);
            m.put(n, switch (n) {
                case "signature" -> java.util.Optional.ofNullable((net.minecraft.network.chat.MessageSignature) v[i]).map(net.minecraft.network.chat.MessageSignature::bytes);
                case "body" -> ChatValues.packedBody(v[i], at + ".body");
                case "filter_mask" -> ChatValues.filterMask(v[i], at + ".filterMask");
                default -> g(v, p, i, at);
            });
        }
        return m;
    }

    /** 범용 변환한 필드를 그대로 손 코덱 이름으로(이름 = snake_case, 순서는 order). */
    private static Custom reorder(String... order) {
        return (v, p, at) -> {
            LinkedHashMap<String, Object> m = new LinkedHashMap<>();
            for (String n : order) {
                int i = p.names().indexOf(n);
                if (i < 0) throw new IllegalStateException(p.def().wireName() + " schema has no field " + n);
                m.put(n, g(v, p, i, at));
            }
            return m;
        };
    }

    /** 이동 패킷 셋: 부모 ClientboundMoveEntityPacket 필드(entityId, xa, ya, za, yRot, xRot, onGround, hasRot, hasPos) 중 그 종류가 쓰는 것. */
    private static Custom move(boolean pos, boolean rot) {
        return (v, p, at) -> {
            LinkedHashMap<String, Object> m = new LinkedHashMap<>();
            m.put("entity_id", v[0]);
            if (pos) {
                m.put("xa", v[1]);
                m.put("ya", v[2]);
                m.put("za", v[3]);
            }
            if (rot) {
                m.put("y_rot", v[4]);
                m.put("x_rot", v[5]);
            }
            m.put("on_ground", v[6]);
            return m;
        };
    }

    private static Custom custom(String key) {
        return switch (key) {
            // serverbound(받은 패킷, 2b-3) — 서버 손 코덱(GenericHand)의 필드 순서
            case "s:player_abilities" -> reorder("is_flying");
            case "s:player_input" -> SchemaPacketBridge::playerInput;
            case "s:seen_advancements" -> reorder("action", "tab");
            case "s:set_command_block" -> reorder("pos", "command", "mode", "track_output", "conditional", "automatic");
            case "s:set_structure_block" -> SchemaPacketBridge::structureBlock;
            case "player_abilities" -> reorder("invulnerable", "is_flying", "can_fly", "instabuild", "flying_speed", "walking_speed");
            case "set_experience" -> reorder("experience_progress", "experience_level", "total_experience");
            case "stop_sound" -> reorder("source", "name");   // 둘 다 null 이면 바닐라처럼 플래그 0(모든 소리 멈춤)
            case "player_position" -> SchemaPacketBridge::playerPosition;
            case "entity_position_sync" -> SchemaPacketBridge::entityPositionSync;
            case "move_entity_pos" -> move(true, false);
            case "move_entity_pos_rot" -> move(true, true);
            case "move_entity_rot" -> move(false, true);
            case "player_look_at" -> SchemaPacketBridge::lookAt;
            case "set_equipment" -> SchemaPacketBridge::equipment;
            case "section_blocks_update" -> SchemaPacketBridge::sectionBlocks;
            case "damage_event" -> SchemaPacketBridge::damageEvent;
            case "player_chat" -> SchemaPacketBridge::playerChat;
            case "set_player_team" -> SchemaPacketBridge::playerTeam;
            case "set_objective" -> SchemaPacketBridge::objective;
            case "update_attributes" -> SchemaPacketBridge::attributes;
            case "map_item_data" -> SchemaPacketBridge::mapItemData;
            case "award_stats" -> SchemaPacketBridge::awardStats;
            case "s:container_click" -> SchemaPacketBridge::containerClick;
            default -> null;
        };
    }

    private static LinkedHashMap<String, Object> playerInput(Object[] v, Plan p, String at) {
        var in = (net.minecraft.world.entity.player.Input) need(v[0], at + ".input");
        LinkedHashMap<String, Object> m = new LinkedHashMap<>();
        m.put("forward", in.forward());
        m.put("backward", in.backward());
        m.put("left", in.left());
        m.put("right", in.right());
        m.put("jump", in.jump());
        m.put("shift", in.shift());
        m.put("sprint", in.sprint());
        return m;
    }

    private static Object vec3(Object v, String at) {
        var p = (net.minecraft.world.phys.Vec3) need(v, at);
        LinkedHashMap<String, Object> m = new LinkedHashMap<>();
        m.put("x", p.x);
        m.put("y", p.y);
        m.put("z", p.z);
        return PacketStruct.of(m);
    }

    /** 새 수레 움직임의 길 한 칸. */
    private static Object minecartStep(Object v, String at) {
        var s = (net.minecraft.world.entity.vehicle.NewMinecartBehavior.MinecartStep) need(v, at);
        LinkedHashMap<String, Object> m = new LinkedHashMap<>();
        m.put("position", vec3(s.position(), at + ".position"));
        m.put("movement", vec3(s.movement(), at + ".movement"));
        m.put("y_rot", s.yRot());
        m.put("x_rot", s.xRot());
        m.put("weight", s.weight());
        return PacketStruct.of(m);
    }

    /** 번호와 자리·속도·보는 쪽 묶음을 서버 손 코덱처럼 펼친다. */
    private static LinkedHashMap<String, Object> moved(Object id, Object change, String at) {
        var c = (net.minecraft.world.entity.PositionMoveRotation) need(change, at);
        var pos = (net.minecraft.world.phys.Vec3) need(c.position(), at + ".position");
        var delta = (net.minecraft.world.phys.Vec3) need(c.deltaMovement(), at + ".deltaMovement");
        LinkedHashMap<String, Object> m = new LinkedHashMap<>();
        m.put("id", id);
        m.put("x", pos.x);
        m.put("y", pos.y);
        m.put("z", pos.z);
        m.put("delta_x", delta.x);
        m.put("delta_y", delta.y);
        m.put("delta_z", delta.z);
        m.put("y_rot", c.yRot());
        m.put("x_rot", c.xRot());
        return m;
    }

    private static LinkedHashMap<String, Object> playerPosition(Object[] v, Plan p, String at) {
        var m = moved(v[0], v[1], at + ".change");
        var given = (Collection<?>) need(v[2], at + ".relatives");
        List<Object> names = new ArrayList<>();
        for (var r : net.minecraft.world.entity.Relative.values()) if (given.contains(r)) names.add(r.name());
        m.put("relatives", names);
        return m;
    }

    private static LinkedHashMap<String, Object> entityPositionSync(Object[] v, Plan p, String at) {
        var m = moved(v[0], v[1], at + ".values");
        m.put("on_ground", v[2]);
        return m;
    }

    /** stats(Object2IntMap&lt;Stat&gt; — 라이브러리 맵) → 목록 {type, value, amount}(서버 손 코덱 STATS 와 같다, 같은 통계는 맵이라 한 번뿐). */
    private static LinkedHashMap<String, Object> awardStats(Object[] v, Plan p, String at) {
        var stats = (it.unimi.dsi.fastutil.objects.Object2IntMap<?>) need(v[0], at + ".stats");
        List<Object> out = new ArrayList<>();
        for (var e : stats.object2IntEntrySet()) {
            if (!(e.getKey() instanceof net.minecraft.stats.Stat<?> stat)) throw new IllegalArgumentException(at + ".stats key must be a Stat: " + e.getKey());
            String[] tv = NmsStatsMap.typeAndValue(stat);
            LinkedHashMap<String, Object> m = new LinkedHashMap<>();
            m.put("type", tv[0]);
            m.put("value", tv[1]);
            m.put("amount", e.getIntValue());
            out.add(PacketStruct.of(m));
        }
        LinkedHashMap<String, Object> m = new LinkedHashMap<>();
        m.put("stats", out);
        return m;
    }

    /** changedSlots(Int2ObjectMap&lt;HashedStack&gt; — 라이브러리 맵) → 목록 {slot, item}, 나머지 필드는 범용. */
    private static LinkedHashMap<String, Object> containerClick(Object[] v, Plan p, String at) {
        LinkedHashMap<String, Object> m = new LinkedHashMap<>();
        for (String n : List.of("container_id", "state_id", "slot_num", "button_num", "click_type")) m.put(n, g(v, p, p.names().indexOf(n), at));
        var slots = (it.unimi.dsi.fastutil.ints.Int2ObjectMap<?>) need(v[p.names().indexOf("changed_slots")], at + ".changed_slots");
        List<Object> out = new ArrayList<>();
        for (var e : slots.int2ObjectEntrySet()) {
            String here = at + ".changed_slots[" + e.getIntKey() + "]";
            LinkedHashMap<String, Object> s = new LinkedHashMap<>();
            s.put("slot", e.getIntKey());
            s.put("item", NmsHashedStacks.toFurnace(need(e.getValue(), here), here));
            out.add(PacketStruct.of(s));
        }
        m.put("changed_slots", out);
        m.put("carried_item", NmsHashedStacks.toFurnace(need(v[p.names().indexOf("carried_item")], at + ".carried_item"), at + ".carried_item"));
        return m;
    }

    /** 구조물 블록 설정: size(Vec3i — 값 shim 이 없는 타입)만 직접, 나머지는 범용. offset·size 는 서버 코덱의 BlockPos(i8 셋). */
    private static LinkedHashMap<String, Object> structureBlock(Object[] v, Plan p, String at) {
        LinkedHashMap<String, Object> m = new LinkedHashMap<>();
        for (String n : List.of("pos", "update_type", "mode", "name", "offset")) m.put(n, g(v, p, p.names().indexOf(n), at));
        var size = (net.minecraft.core.Vec3i) need(v[p.names().indexOf("size")], at + ".size");
        m.put("size", new org.domi.furnace.api.world.BlockPos(size.getX(), size.getY(), size.getZ()));
        for (String n : List.of("mirror", "rotation", "data", "integrity", "seed", "ignore_entities", "strict", "show_air", "show_bounding_box")) {
            m.put(n, g(v, p, p.names().indexOf(n), at));
        }
        return m;
    }

    /** x, y, z, entity, fromAnchor, toAnchor, atEntity → from_anchor x y z at_entity Optional<{entity, to_anchor}>(atEntity 일 때만, 바닐라 write 와 같다). */
    private static LinkedHashMap<String, Object> lookAt(Object[] v, Plan p, String at) {
        LinkedHashMap<String, Object> m = new LinkedHashMap<>();
        m.put("from_anchor", g(v, p, 4, at));
        m.put("x", v[0]);
        m.put("y", v[1]);
        m.put("z", v[2]);
        if ((Boolean) v[6]) {
            LinkedHashMap<String, Object> e = new LinkedHashMap<>();
            e.put("entity", v[3]);
            e.put("to_anchor", g(v, p, 5, at));
            m.put("at_entity", Optional.of(PacketStruct.of(e)));
        } else {
            m.put("at_entity", Optional.empty());
        }
        return m;
    }

    /** entity, slots(List&lt;Pair&lt;EquipmentSlot, ItemStack&gt;&gt; — Pair 는 DataFixerUpper 라 이름으로 getFirst·getSecond 를 부른다). */
    private static LinkedHashMap<String, Object> equipment(Object[] v, Plan p, String at) {
        LinkedHashMap<String, Object> m = new LinkedHashMap<>();
        m.put("entity", v[0]);
        List<Object> slots = new ArrayList<>();
        int i = 0;
        for (Object pair : (Collection<?>) need(v[1], at + ".slots")) {
            String here = at + ".slots[" + i++ + "]";
            Object slot = pairPart(need(pair, here), "getFirst", here), item = pairPart(pair, "getSecond", here);
            if (!(slot instanceof net.minecraft.world.entity.EquipmentSlot es)) throw new IllegalArgumentException(here + ".first must be an EquipmentSlot: " + slot);
            if (!(item instanceof net.minecraft.world.item.ItemStack is)) throw new IllegalArgumentException(here + ".second must be an ItemStack: " + item);
            LinkedHashMap<String, Object> e = new LinkedHashMap<>();
            e.put("slot", es.name());
            e.put("item", is.furnaceValue());
            slots.add(PacketStruct.of(e));
        }
        m.put("slots", slots);
        return m;
    }

    /** 클래스마다 getFirst·getSecond 를 한 번만 찾는다(장비 패킷은 자주 나간다, 검토 PR #267 R6). 없으면 null. */
    private static final ClassValue<java.lang.reflect.Method[]> PAIR_METHODS = new ClassValue<>() {
        @Override
        protected java.lang.reflect.Method[] computeValue(Class<?> c) {
            try {
                return new java.lang.reflect.Method[] {c.getMethod("getFirst"), c.getMethod("getSecond")};
            } catch (NoSuchMethodException e) {
                return null;
            }
        }
    };

    private static Object pairPart(Object pair, String method, String at) {
        java.lang.reflect.Method[] ms = PAIR_METHODS.get(pair.getClass());
        if (ms == null) throw new IllegalArgumentException(at + " must be a DataFixerUpper Pair (getFirst/getSecond): " + pair.getClass().getName());
        try {
            return ms[method.equals("getFirst") ? 0 : 1].invoke(pair);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(at + ": " + e, e);
        }
    }

    /**
     * sectionPos, positions(short[]), states(BlockState[]) → section_pos positions states. 바닐라 write 는 positions 길이만큼 states[i] 를 읽는다:
     * states 가 짧으면 바닐라도 실패(배열 밖), 길면 남는 것은 쓰지 않는다 — 같게 자른다.
     */
    private static LinkedHashMap<String, Object> sectionBlocks(Object[] v, Plan p, String at) {
        short[] pos = (short[]) need(v[1], at + ".positions");
        net.minecraft.world.level.block.state.BlockState[] st = (net.minecraft.world.level.block.state.BlockState[]) need(v[2], at + ".states");
        if (st.length < pos.length) throw new IllegalArgumentException(at + ": states(" + st.length + ") is shorter than positions(" + pos.length + ") (vanilla also fails to write it)");
        List<Object> ps = new ArrayList<>(pos.length), ss = new ArrayList<>(pos.length);
        for (int i = 0; i < pos.length; i++) {
            ps.add(pos[i]);
            ss.add(blockData((net.minecraft.world.level.block.state.BlockState) need(st[i], at + ".states[" + i + "]")));
        }
        LinkedHashMap<String, Object> m = new LinkedHashMap<>();
        m.put("section_pos", g(v, p, 0, at));
        m.put("positions", ps);
        m.put("states", ss);
        return m;
    }

    /** entityId, sourceType(Holder&lt;DamageType&gt;), sourceCauseId, sourceDirectId, sourcePosition → 같은 순서. 피해 종류는 등록된 Reference 의 이름. */
    private static LinkedHashMap<String, Object> damageEvent(Object[] v, Plan p, String at) {
        LinkedHashMap<String, Object> m = new LinkedHashMap<>();
        m.put("entity_id", v[0]);
        m.put("source_type", referenceName(v[1], "DamageType", at + ".sourceType"));
        m.put("source_cause_id", v[2]);
        m.put("source_direct_id", v[3]);
        m.put("source_position", g(v, p, 4, at));
        return m;
    }

    /**
     * method, name, players, parameters → name method parameters players. 바닐라 write 는 method 0·2 일 때만 parameters(없으면 실패),
     * 0·3·4 일 때만 players 를 쓴다 — 나머지는 버린다.
     */
    /** 상수 이름 → 바닐라 name 필드 값(HIDE_FOR_OTHER_TEAMS → hideForOtherTeams). 서버 코덱이 쓰는 값이다. */
    static String ruleName(String constant) {
        StringBuilder out = new StringBuilder();
        boolean upper = false;
        for (char c : constant.toCharArray()) {
            if (c == '_') {
                upper = true;
                continue;
            }
            out.append(upper ? c : Character.toLowerCase(c));
            upper = false;
        }
        return out.toString();
    }

    private static LinkedHashMap<String, Object> playerTeam(Object[] v, Plan p, String at) {
        int method = (Integer) v[0];
        LinkedHashMap<String, Object> m = new LinkedHashMap<>();
        m.put("name", need(v[1], at + ".name"));
        m.put("method", method);
        if (method == 0 || method == 2) {
            Optional<?> o = (Optional<?>) need(v[3], at + ".parameters");
            if (o.isEmpty()) throw new IllegalArgumentException(at + ": method " + method + " but there are no parameters (vanilla also fails to write it)");
            PacketStruct ps = (PacketStruct) ((Optional<?>) g(v, p, 3, at)).orElseThrow();
            LinkedHashMap<String, Object> q = new LinkedHashMap<>();
            for (String n : List.of("display_name", "options", "nametag_visibility", "collision_rule", "color", "player_prefix", "player_suffix")) {
                Object q1 = ps.asMap().get(n);
                q.put(n, n.equals("nametag_visibility") || n.equals("collision_rule") ? ruleName((String) q1) : q1);
            }
            m.put("parameters", Optional.of(PacketStruct.of(q)));
        } else {
            m.put("parameters", Optional.empty());
        }
        m.put("players", method == 0 || method == 3 || method == 4 ? Optional.of(g(v, p, 2, at)) : Optional.empty());
        return m;
    }

    /**
     * objectiveName, displayName, renderType, numberFormat, method → objective_name method parameters. 바닐라 write 는 method 0·2 일 때만
     * 이름·그리기 방식·숫자 형식을 쓴다.
     */
    private static LinkedHashMap<String, Object> objective(Object[] v, Plan p, String at) {
        int method = (Integer) v[4];
        LinkedHashMap<String, Object> m = new LinkedHashMap<>();
        m.put("objective_name", need(v[0], at + ".objectiveName"));
        m.put("method", method);
        if (method == 0 || method == 2) {
            LinkedHashMap<String, Object> q = new LinkedHashMap<>();
            q.put("display_name", g(v, p, 1, at));
            q.put("render_type", g(v, p, 2, at));
            q.put("number_format", g(v, p, 3, at));
            m.put("parameters", Optional.of(PacketStruct.of(q)));
        } else {
            m.put("parameters", Optional.empty());
        }
        return m;
    }

    private static final Field STYLED_STYLE = declared(net.minecraft.network.chat.numbers.StyledFormat.class, "style");
    private static final Field FIXED_VALUE = declared(net.minecraft.network.chat.numbers.FixedFormat.class, "value");

    private static Field declared(Class<?> c, String name) {
        try {
            Field f = c.getDeclaredField(name);
            f.setAccessible(true);
            return f;
        } catch (NoSuchFieldException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    /** 바닐라 숫자 형식 셋 → 서버 값({type, …}). 바닐라도 등록된 형식 종류(blank·styled·fixed)만 쓸 수 있다. */
    private static PacketStruct numberFormat(Object f, String at) {
        LinkedHashMap<String, Object> m = new LinkedHashMap<>();
        if (f instanceof net.minecraft.network.chat.numbers.BlankFormat) {
            m.put("type", "minecraft:blank");
        } else if (f instanceof net.minecraft.network.chat.numbers.StyledFormat) {
            m.put("type", "minecraft:styled");
            // 바닐라 Style.Serializer 와 같은 NBT(api TextNbt — 클릭·호버 포함, 검토 PR #267 R2)
            var style = ((net.minecraft.network.chat.Style) need(get(STYLED_STYLE, f), at + ".style")).furnace();
            m.put("style", org.domi.furnace.compat.paper.NbtBinary.readNetwork(style.networkNbt()));
        } else if (f instanceof net.minecraft.network.chat.numbers.FixedFormat) {
            m.put("type", "minecraft:fixed");
            m.put("value", net.minecraft.network.chat.Component.furnace((net.minecraft.network.chat.Component) need(get(FIXED_VALUE, f), at + ".value")));
        } else {
            throw new IllegalArgumentException(at + ": not a vanilla number format (BlankFormat, StyledFormat or FixedFormat; vanilla also fails to write it without a format type): " + f);
        }
        return PacketStruct.of(m);
    }

    /** entityId, attributes(List&lt;AttributeSnapshot{attribute, base, modifiers}&gt;) → entity_id attributes List&lt;{attribute, base, modifiers List&lt;{id, amount, operation}&gt;}&gt;. */
    private static LinkedHashMap<String, Object> attributes(Object[] v, Plan p, String at) {
        LinkedHashMap<String, Object> m = new LinkedHashMap<>();
        m.put("entity_id", v[0]);
        List<Object> out = new ArrayList<>();
        int i = 0;
        for (Object o : (Collection<?>) need(v[1], at + ".attributes")) {
            String here = at + ".attributes[" + i++ + "]";
            var a = (net.minecraft.network.protocol.game.ClientboundUpdateAttributesPacket.AttributeSnapshot) need(o, here);
            List<Object> mods = new ArrayList<>();
            int j = 0;
            if (a.modifiers() == null) throw new IllegalArgumentException(here + ".modifiers is null (vanilla also fails to write this packet)");
            for (var mod : a.modifiers()) {
                String mh = here + ".modifiers[" + j++ + "]";
                need(mod, mh);
                LinkedHashMap<String, Object> e = new LinkedHashMap<>();
                e.put("id", need(mod.id(), mh + ".id").toString());
                e.put("amount", mod.amount());
                e.put("operation", ((Enum<?>) need(mod.operation(), mh + ".operation")).name());
                mods.add(PacketStruct.of(e));
            }
            LinkedHashMap<String, Object> e = new LinkedHashMap<>();
            e.put("attribute", referenceName(a.attribute(), "Attribute", here + ".attribute"));
            e.put("base", a.base());
            e.put("modifiers", mods);
            out.add(PacketStruct.of(e));
        }
        m.put("attributes", out);
        return m;
    }

    /**
     * mapId, scale, locked, decorations, colorPatch → map_id scale locked decorations color_patch. 표시 종류는 등록된 것(Reference 나 레지스트리에 있는
     * 같은 값 — 바닐라 holderRegistry 와 같다). 색 조각의 네 수는 바닐라 writeByte 처럼 아래 8비트만 보낸다.
     */
    private static LinkedHashMap<String, Object> mapItemData(Object[] v, Plan p, String at) {
        LinkedHashMap<String, Object> m = new LinkedHashMap<>();
        m.put("map_id", ((net.minecraft.world.level.saveddata.maps.MapId) need(v[0], at + ".mapId")).id());
        m.put("scale", v[1]);
        m.put("locked", v[2]);
        m.put("decorations", ((Optional<?>) need(v[3], at + ".decorations")).map(l -> {
            List<Object> out = new ArrayList<>();
            int i = 0;
            for (Object o : (Collection<?>) l) {
                String here = at + ".decorations[" + i++ + "]";
                var d = (net.minecraft.world.level.saveddata.maps.MapDecoration) need(o, here);
                LinkedHashMap<String, Object> e = new LinkedHashMap<>();
                e.put("type", mapDecorationType(d.type(), here + ".type"));
                e.put("x", d.x());
                e.put("y", d.y());
                e.put("rot", d.rot());
                e.put("name", ((Optional<?>) need(d.name(), here + ".name")).map(c -> net.minecraft.network.chat.Component.furnace((net.minecraft.network.chat.Component) c)));
                out.add(PacketStruct.of(e));
            }
            return out;
        }));
        m.put("color_patch", ((Optional<?>) need(v[4], at + ".colorPatch")).map(o -> {
            var c = (net.minecraft.world.level.saveddata.maps.MapItemSavedData.MapPatch) o;
            if (c.width() != 0 && (c.width() & 0xFF) == 0) {
                throw new IllegalArgumentException(at + ".colorPatch: width " + c.width() + " is truncated to its low 8 bits like vanilla writeByte and becomes 0 (= no patch)"
                        + " - vanilla also disconnects the client on the leftover bytes");
            }
            LinkedHashMap<String, Object> e = new LinkedHashMap<>();
            e.put("width", c.width() & 0xFF);
            e.put("height", c.height() & 0xFF);
            e.put("start_x", c.startX() & 0xFF);
            e.put("start_y", c.startY() & 0xFF);
            e.put("map_colors", need(c.mapColors(), at + ".colorPatch.mapColors"));
            return PacketStruct.of(e);
        }));
        return m;
    }

    private static String mapDecorationType(Object h, String at) {
        if (h instanceof net.minecraft.core.Holder<?> holder && holder.unwrapKey().isEmpty()
                && holder.value() instanceof net.minecraft.world.level.saveddata.maps.MapDecorationType t) {
            var loc = net.minecraft.core.registries.BuiltInRegistries.MAP_DECORATION_TYPE.getKey(t);
            if (loc == null) throw new IllegalArgumentException(at + ": value missing from the map decoration type registry (vanilla also fails to write it without an id): " + t);
            return loc.toString();
        }
        return referenceName(h, "MapDecorationType", at);
    }

    /** 레지스트리 shim 이 아직 없는 종류의 Holder: 등록된 Reference 의 이름만(직접 정의는 바닐라가 번호로 바꾸는 값인지 Furnace 가 알 수 없어 거절). */
    private static String referenceName(Object h, String registry, String at) {
        if (h instanceof net.minecraft.core.Holder<?> holder) {
            var key = holder.unwrapKey();
            if (key.isPresent()) return key.get().location().toString();
            throw new IllegalArgumentException(at + ": " + registry + " direct definition - Furnace cannot look up this registry value yet. Send a Holder.Reference: " + h);
        }
        throw new IllegalArgumentException(at + ": " + registry + " is not a Holder or is null: " + h);
    }

    /**
     * 이 패킷 정의를 보낼 수 있게 바꿀 수 있는가(스키마만 보고 정한다 — 서버 없이도 된다). play 연결 clientbound, 타입 레코드가 아닌 종류,
     * 필드 나열이면 모든 필드 타입을 이 다리가 아는 것, 손 코덱(custom)이면 대응표가 있는 것.
     */
    public static boolean supports(PacketDef d) { return plan(d).refusal() == null; }

    /** 보낼 수 없는 까닭(보낼 수 있으면 null). 시험용. */
    static String refusal(PacketDef d) { return plan(d).refusal(); }

    /** 이 shim 의 종류를 값끼리 바로 바꿔 보낼 수 있는가. */
    static boolean sendable(SchemaPacket p) { return def(p.schemaKey()).map(SchemaPacketBridge::supports).orElse(false); }

    /** 받은 serverbound 패킷 정의를 이 다리가 Furnace 패킷으로 바꿀 수 있는가(2b-3). */
    static boolean supportsReceived(PacketDef d) { return planReceived(d).refusal() == null; }

    /** 받은 패킷을 바꿀 수 없는 까닭(되면 null). */
    static String receivedRefusal(PacketDef d) { return planReceived(d).refusal(); }

    private static Conv field(FieldDef f, String pkg, int depth) {
        Conv c = conv(f.type(), f.wire(), pkg, depth);
        if (!f.nullable()) return c;
        return (v, at) -> v == null ? Optional.empty() : Optional.of(c.apply(v, at));
    }

    private static Conv conv(TypeRef t, String wire, String pkg, int depth) {
        if (depth > 8) throw new NoBridge("type is nested too deep: " + t);
        if (t.bound() != TypeRef.Bound.NONE) throw new NoBridge("wildcard type " + t);
        if (t.arrayDimensions() > 0) {
            if (t.arrayDimensions() == 1 && wire == null && Set.of("byte", "long", "int").contains(t.name())) return SchemaPacketBridge::need;
            throw new NoBridge("array " + t);
        }
        switch (t.name()) {
            case "int":
                return (v, at) -> narrow((Integer) need(v, at), wire);
            case "short", "byte", "long", "float", "double", "boolean", "String", "UUID":
                return SchemaPacketBridge::need;
            case "List", "Set", "Collection": {
                if (wire != null) throw new NoBridge("explicit list wire " + wire);
                Conv e = conv(t.arguments().get(0), null, pkg, depth + 1);
                return (v, at) -> {
                    List<Object> out = new ArrayList<>();
                    int i = 0;
                    for (Object x : (Collection<?>) need(v, at)) out.add(e.apply(x, at + "[" + i++ + "]"));
                    return out;
                };
            }
            case "Optional": {
                if (wire != null) throw new NoBridge("explicit Optional wire " + wire);
                Conv e = conv(t.arguments().get(0), null, pkg, depth + 1);
                return (v, at) -> ((Optional<?>) need(v, at)).map(x -> e.apply(x, at));
            }
            case "Holder": {
                String arg = t.arguments().get(0).name();
                if (!HOLDERS.contains(arg)) throw new NoBridge("Holder<" + arg + "> cannot be used by the server codec yet either");
                return (v, at) -> holder(need(v, at), arg, at);
            }
            case "ResourceKey":
                return (v, at) -> ((net.minecraft.resources.ResourceKey<?>) need(v, at)).location().toString();
            case "Instant":
                return (v, at) -> ((java.time.Instant) need(v, at)).toEpochMilli();
            case "Map": {
                if (wire != null || t.arguments().size() != 2 || !t.arguments().get(0).name().equals("String") || !t.arguments().get(1).name().equals("String")) {
                    throw new NoBridge("Map " + t);
                }
                return (v, at) -> {
                    LinkedHashMap<String, Object> m = new LinkedHashMap<>();
                    for (Map.Entry<?, ?> e : ((Map<?, ?>) need(v, at)).entrySet()) m.put((String) e.getKey(), e.getValue());
                    return PacketStruct.of(m);
                };
            }
            default:
                break;
        }
        String bin;
        try {
            bin = SCHEMA.resolve(t.name(), pkg);
        } catch (IllegalArgumentException e) {
            throw new NoBridge(e.getMessage());
        }
        if (bin == null) throw new NoBridge("type " + t);
        TypeDecl decl = SCHEMA.type(bin).orElse(null);
        StructDef struct = SCHEMA.struct(bin).orElse(null);
        if ((decl != null && decl.kind() == TypeDecl.Kind.ENUM) || (struct != null && struct.kind() == StructDef.Kind.ENUM)) {
            if ("i8".equals(wire)) return (v, at) -> v == null ? Optional.empty() : Optional.of(((Enum<?>) v).name());   // GameType.byNullableId 처럼 -1 = 없음
            return (v, at) -> ((Enum<?>) need(v, at)).name();
        }
        if (wire != null) {   // 명시 와이어(예: game_event 의 Type u8) = 보조 클래스가 들고 있는 바닐라 번호
            String idField = intField(struct);
            if (idField == null) throw new NoBridge("explicit wire " + wire + " on " + simple(bin));
            Field fld = reflectField(bin, idField);
            return (v, at) -> narrow((Integer) get(fld, need(v, at)), wire);
        }
        if (decl != null) {
            String w = String.valueOf(decl.wire());
            if (!WIRES.contains(w) || ("registry_id".equals(w) && !REGISTRY_IDS.contains(bin))) {
                throw new NoBridge(simple(bin) + " value shim is still an empty shell");
            }
            return switch (w) {
                case "component" -> (v, at) -> net.minecraft.network.chat.Component.furnace((net.minecraft.network.chat.Component) need(v, at));
                case "identifier" -> (v, at) -> need(v, at) instanceof net.minecraft.resources.ResourceKey<?> k ? k.location().toString() : v.toString();
                case "block_pos" -> (v, at) -> ((net.minecraft.core.BlockPos) need(v, at)).furnace();
                case "item_stack" -> (v, at) -> ((net.minecraft.world.item.ItemStack) need(v, at)).furnaceValue();
                case "block_state" -> (v, at) -> blockData((net.minecraft.world.level.block.state.BlockState) need(v, at));
                case "nbt" -> (v, at) -> ((net.minecraft.nbt.CompoundTag) need(v, at)).furnace();
                case "i64" -> (v, at) -> need(v, at) instanceof net.minecraft.core.SectionPos s ? s.asLong() : ((net.minecraft.world.level.ChunkPos) v).toLong();
                case "recipe_display_id" -> (v, at) -> ((net.minecraft.world.item.crafting.display.RecipeDisplayId) need(v, at)).index();
                case "vec3" -> SchemaPacketBridge::vec3;
                case "minecart_step" -> SchemaPacketBridge::minecartStep;
                case "registry_id" -> (v, at) -> registryName(need(v, at));
                case "number_format" -> (v, at) -> numberFormat(need(v, at), at);
                case "argument_signatures" -> ChatValues::argumentSignatures;
                case "chat_session" -> ChatValues::chatSession;
                case "last_seen_update" -> ChatValues::lastSeen;
                case "message_signature_packed" -> ChatValues::packedSignature;
                case "chat_type_bound" -> ChatValues::chatType;
                default -> throw new NoBridge("wire " + w);
            };
        }
        if (struct == null || !(struct.kind() == StructDef.Kind.RECORD || struct.kind() == StructDef.Kind.CLASS)) throw new NoBridge("type " + simple(bin));
        List<String> names = new ArrayList<>();
        List<Conv> convs = new ArrayList<>();
        List<Field> refl = new ArrayList<>();
        for (FieldDef f : struct.fields()) {
            names.add(snake(f.name()));
            convs.add(field(f, struct.javaPackage(), depth + 1));
            refl.add(reflectField(bin, f.name()));
        }
        return (v, at) -> {
            Object owner = need(v, at);
            LinkedHashMap<String, Object> m = new LinkedHashMap<>();
            for (int i = 0; i < names.size(); i++) m.put(names.get(i), convs.get(i).apply(get(refl.get(i), owner), at + "." + struct.fields().get(i).name()));
            return PacketStruct.of(m);
        };
    }

    /** 명시 와이어 자리의 보조 클래스가 들고 있는 번호 필드 하나(game_event Type 의 id). 없으면 null. */
    private static String intField(StructDef struct) {
        if (struct == null || struct.fields().size() != 1) return null;
        FieldDef f = struct.fields().get(0);
        return f.type().name().equals("int") && f.type().arrayDimensions() == 0 ? f.name() : null;
    }

    /** 생성된 보조 shim(record·class)의 필드 — 필드 이름은 스키마 이름 그대로다. 계획을 만들 때 한 번 찾는다. */
    private static Field reflectField(String bin, String name) {
        Class<?> c;
        try {
            c = Class.forName(bin, false, SchemaPacketBridge.class.getClassLoader());
        } catch (ClassNotFoundException | LinkageError e) {
            throw new NoBridge("no shim class for " + simple(bin));
        }
        for (Class<?> k = c; k != null && k != Object.class; k = k.getSuperclass()) {
            try {
                Field f = k.getDeclaredField(name);
                f.setAccessible(true);
                return f;
            } catch (NoSuchFieldException e) {
                // 부모에서 찾는다
            }
        }
        throw new NoBridge("the " + simple(bin) + " shim has no schema field " + name);
    }

    private static Object get(Field f, Object owner) {
        try {
            return f.get(owner);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String simple(String bin) { return bin.substring(bin.lastIndexOf('.') + 1); }

    /**
     * shim → GenericPacket. 보낼 수 없는 종류이거나 이 서버가 그 종류를 읽고 쓰지 못하면 까닭을 밝힌 {@link UnsupportedNmsCall},
     * 값이 바닐라 모양이 아니면(필수 필드가 null 등) IllegalArgumentException.
     */
    public static org.domi.furnace.api.packet.ClientboundPacket toFurnace(SchemaPacket packet) {
        Plan p = BY_KEY.get(packet.schemaKey());   // 보내는 패킷마다 지난다 — 키를 쪼개 정의를 찾는 일은 종류마다 한 번만
        if (p == null) {
            PacketDef d = def(packet.schemaKey()).orElseThrow(() -> new UnsupportedNmsCall("send(" + packet.getClass().getName() + ")", "packet not in the schema"));
            BY_KEY.put(packet.schemaKey(), p = plan(d));
        }
        PacketStruct fields = convert(packet, p.def(), p, "ServerCommonPacketListenerImpl#send");
        // 필드 기반 타입 레코드 종류는 레코드로(필드 묶음은 같다)
        return p.type().fieldBacked() ? (org.domi.furnace.api.packet.ClientboundPacket) p.type().ofFields(fields) : generic(p, fields);
    }

    /**
     * 받은(serverbound) shim → GenericPacket(ProtocolLib 다리 2b-3: 라이브러리 리스너가 본·바꾼 클라이언트 패킷을 서버에 넣을 때). 바꿀 수 없는 종류면
     * {@link UnsupportedNmsCall}, 값이 바닐라 모양이 아니면 IllegalArgumentException.
     */
    public static GenericPacket toFurnaceReceived(SchemaPacket packet) {
        PacketDef d = def(packet.schemaKey()).orElseThrow(() -> new UnsupportedNmsCall("read(" + packet.getClass().getName() + ")", "packet not in the schema"));
        Plan p = planReceived(d);
        return generic(p, convert(packet, d, p, "Connection#read"));
    }

    @SuppressWarnings("unchecked")
    private static GenericPacket generic(Plan p, PacketStruct fields) { return GenericPacket.of((PacketType<GenericPacket>) p.type(), fields); }

    private static PacketStruct convert(SchemaPacket packet, PacketDef d, Plan p, String method) {
        if (p.refusal() != null) throw new UnsupportedNmsCall(method + "(" + d.binaryName() + ")", p.refusal());
        if (!Furnace.server().packets().isReadable(p.type())) throw new UnsupportedNmsCall(method + "(" + d.binaryName() + ")", "this server version cannot use this packet");
        Object[] values = packet.schemaValues();
        if (values.length != p.convs().size()) throw new IllegalStateException(d.binaryName() + " shim value count differs from the schema");
        LinkedHashMap<String, Object> m;
        if (p.custom() != null) {
            m = p.custom().apply(values, p, d.wireName());
        } else {
            m = new LinkedHashMap<>();
            for (int i = 0; i < values.length; i++) m.put(p.names().get(i), p.convs().get(i).apply(values[i], d.wireName() + "." + p.fields().get(i)));
        }
        return PacketStruct.of(m);
    }

    /**
     * Holder → 서버 코덱 값. 등록된 것(Reference)은 키 이름 — 소리는 그 이름이 소리 레지스트리에 있어야 한다(바닐라 holder 코덱은 레지스트리에 없는
     * Reference 의 번호를 못 찾아 인코딩이 실패한다. 서버 코덱은 모르는 이름을 직접 정의로 써 주므로 여기서 막는다, 검토 R3).
     * 직접 정의(Direct) 소리는 PacketStruct{sound_id, range}로 넘겨 서버 코덱이 바닐라처럼 언제나 직접 정의(0 + 이름 + 고정 범위 Optional)로 쓴다.
     * 다른 레지스트리(holderRegistry — asHolderIdMap.getId(value()))는 바닐라가 직접 정의라도 값이 레지스트리에 있으면 그 번호로 보낸다:
     * 효과는 MOB_EFFECT 에서 같은 객체의 이름을 찾는다. 레지스트리 shim 이 아직 없는 Attribute·DimensionType 의 직접 정의는 거절한다(검토 PR #263 R3).
     */
    private static Object holder(Object v, String registry, String at) {
        if (v instanceof net.minecraft.core.Holder<?> h) {
            var key = h.unwrapKey();
            if (key.isPresent()) {
                var loc = key.get().location();
                if (registry.equals("SoundEvent") && !net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT.containsKey(loc)) {
                    throw new IllegalArgumentException(at + ": a Reference that is not in the sound registry (vanilla also fails to encode it, no id found) - "
                            + "send resource pack sounds as Holder.direct(SoundEvent.createVariableRangeEvent(...)): " + loc);
                }
                return loc.toString();
            }
            if (registry.equals("SoundEvent") && h.value() instanceof net.minecraft.sounds.SoundEvent s) {
                LinkedHashMap<String, Object> m = new LinkedHashMap<>();
                m.put("sound_id", s.location().toString());
                m.put("range", s.fixedRange());
                return PacketStruct.of(m);
            }
            if (registry.equals("MobEffect") && h.value() instanceof net.minecraft.world.effect.MobEffect e) {
                var loc = net.minecraft.core.registries.BuiltInRegistries.MOB_EFFECT.getKey(e);
                if (loc == null) throw new IllegalArgumentException(at + ": effect missing from the effect registry (vanilla also fails to encode it without an id): " + e);
                return loc.toString();
            }
            if (h.value() != null) {
                throw new IllegalArgumentException(at + ": " + registry + " direct definition - vanilla sends the registry id when the value is in the registry, but Furnace cannot find values of this registry yet."
                        + " Send it as a Holder.Reference: " + v);
            }
        }
        throw new IllegalArgumentException(at + ": " + registry + " is not a Holder or has no value: " + v);
    }

    /**
     * int 필드의 명시 와이어(u8·i8·u16·i16): 바닐라는 writeByte·writeShort 로 아래 비트만 보낸다(블록 부수기 진행도 -1 = 지우기,
     * 컨테이너 번호 등). 같은 바이트가 나가게 그 크기로 자른다 — 서버 코덱은 범위 밖 정수를 거절하기 때문이다.
     */
    private static Integer narrow(Integer v, String wire) {
        if (wire == null) return v;
        return switch (wire) {
            case "u8" -> v & 0xFF;
            case "i8" -> (int) (byte) (int) v;
            case "u16" -> v & 0xFFFF;
            case "i16" -> (int) (short) (int) v;
            default -> v;
        };
    }

    private static Object need(Object v, String at) {
        if (v == null) throw new IllegalArgumentException(at + " is null (vanilla also fails to write this packet)");
        return v;
    }

    private static String registryName(Object x) {
        if (x instanceof net.minecraft.world.item.Item i) return i.furnaceKey();
        if (x instanceof net.minecraft.world.level.block.Block b) return net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(b).toString();
        if (x instanceof net.minecraft.world.entity.EntityType<?> e) return e.furnaceKey().toString();
        if (x instanceof net.minecraft.world.inventory.MenuType<?> m) return m.furnaceKey();
        throw new IllegalStateException("registry id type: " + x.getClass().getName());
    }

    private static org.domi.furnace.api.world.BlockData blockData(net.minecraft.world.level.block.state.BlockState s) {
        return Furnace.server().blockTypes().byStateId(s.furnaceStateId())
                .orElseThrow(() -> new IllegalArgumentException("unknown block state id: " + s.furnaceStateId()));
    }

    /** Mojang camelCase → snake_case(서버 GenericCodec.snake 와 같은 규칙). */
    static String snake(String camel) {
        StringBuilder b = new StringBuilder(camel.length() + 4);
        for (int i = 0; i < camel.length(); i++) {
            char c = camel.charAt(i);
            if (Character.isUpperCase(c)) {
                if (i > 0) b.append('_');
                b.append(Character.toLowerCase(c));
            } else {
                b.append(c);
            }
        }
        return b.toString();
    }
}
