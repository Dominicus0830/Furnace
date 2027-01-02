// E4b 손 코덱: 스키마에서 custom(와이어가 필드 나열로 떨어지지 않는 것 — 비트 묶음·조건부·순서 다름)인 종류를 바닐라 와이어 그대로 읽고 쓴다.
// 필드 이름은 Mojang 필드 이름의 snake_case, 필드 순서는 와이어 순서다. 비트 묶음은 Boolean 필드 여럿, 조건부 묶음은 Optional<PacketStruct>.
// 값 모양 표는 docs/api/packets.md "손 코덱 종류 (E4b)", 바닐라 근거는 docs/feature-parity/context-notes/2026-11-12-easy-nms-e4b.md.
// 여기 없는 custom 종류는 아직 readable=false(GenericCodec 이 까닭을 남긴다).
package org.domi.furnace.server.plugin.packet;

import static org.domi.furnace.server.plugin.packet.GenericCodec.BLOCK_POS;
import static org.domi.furnace.server.plugin.packet.GenericCodec.BOOL;
import static org.domi.furnace.server.plugin.packet.GenericCodec.F32;
import static org.domi.furnace.server.plugin.packet.GenericCodec.F64;
import static org.domi.furnace.server.plugin.packet.GenericCodec.I64;
import static org.domi.furnace.server.plugin.packet.GenericCodec.IDENTIFIER;
import static org.domi.furnace.server.plugin.packet.GenericCodec.STRING;
import static org.domi.furnace.server.plugin.packet.GenericCodec.TEXT;
import static org.domi.furnace.server.plugin.packet.GenericCodec.VARLONG;
import static org.domi.furnace.server.plugin.packet.GenericCodec.VEC3;

import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.BiConsumer;
import org.domi.furnace.api.item.ItemStack;
import org.domi.furnace.api.packet.PacketDirection;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.schema.PacketDef;
import org.domi.furnace.api.world.BlockData;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.server.net.io.Types;
import org.domi.furnace.server.plugin.packet.GenericCodec.Compiled;
import org.domi.furnace.server.plugin.packet.GenericCodec.Hand;
import org.domi.furnace.server.plugin.packet.GenericCodec.Node;

final class GenericHand {

    private GenericHand() {}

    private static final Node VARINT = GenericCodec.integer("varint", Integer.class);
    private static final Node I8 = GenericCodec.integer("i8", Byte.class);
    private static final Node I16 = GenericCodec.integer("i16", Short.class);
    private static final Node I8_INT = GenericCodec.integer("i8", Integer.class);
    private static final Node I16_INT = GenericCodec.integer("i16", Integer.class);

    /** 이 종류의 손 코덱(없으면 null). */
    static Compiled compile(GenericCodec c, PacketDef d) {
        boolean cb = d.direction() == PacketDirection.CLIENTBOUND;
        return switch ((cb ? "c:" : "s:") + d.wireName()) {
            // ---------------------------------------------------------- clientbound
            case "c:player_abilities" -> new Seq()   // 플래그 1 무적·2 나는 중·4 날 수 있음·8 즉시 건설, 그다음 f32 둘
                    .flags("invulnerable", "is_flying", "can_fly", "instabuild")
                    .f("flying_speed", F32).f("walking_speed", F32).build();
            case "c:set_experience" -> new Seq()     // 와이어 순서: 진행도, 레벨, 총 경험치
                    .f("experience_progress", F32).f("experience_level", VARINT).f("total_experience", VARINT).build();
            case "c:stop_sound" -> stopSound(c, d);
            case "c:player_look_at" -> new Seq()     // atEntity 가 참일 때만 대상 번호·대상 기준점
                    .f("from_anchor", c.fieldNode(d, "fromAnchor")).f("x", F64).f("y", F64).f("z", F64)
                    .f("at_entity", GenericCodec.optional(GenericCodec.structNode(
                            GenericCodec.shape(List.of("entity", "to_anchor"), List.of(VARINT, c.fieldNode(d, "toAnchor")), null)), false))
                    .build();
            case "c:player_position" -> new Seq()
                    .f("id", VARINT).f("x", F64).f("y", F64).f("z", F64).f("delta_x", F64).f("delta_y", F64).f("delta_z", F64)
                    .f("y_rot", F32).f("x_rot", F32)
                    .f("relatives", flagSet(c.constants(d, "relatives", true))).build();
            case "c:entity_position_sync" -> new Seq()
                    .f("id", VARINT).f("x", F64).f("y", F64).f("z", F64).f("delta_x", F64).f("delta_y", F64).f("delta_z", F64)
                    .f("y_rot", F32).f("x_rot", F32).f("on_ground", BOOL).build();
            case "c:move_entity_pos" -> new Seq()
                    .f("entity_id", VARINT).f("xa", I16).f("ya", I16).f("za", I16).f("on_ground", BOOL).build();
            case "c:move_entity_pos_rot" -> new Seq()
                    .f("entity_id", VARINT).f("xa", I16).f("ya", I16).f("za", I16).f("y_rot", I8).f("x_rot", I8).f("on_ground", BOOL).build();
            case "c:move_entity_rot" -> new Seq()
                    .f("entity_id", VARINT).f("y_rot", I8).f("x_rot", I8).f("on_ground", BOOL).build();
            case "c:set_objective" -> setObjective(c, d);
            case "c:set_equipment" -> setEquipment(c, d);
            case "c:section_blocks_update" -> sectionBlocks(c);
            case "c:boss_event" -> bossEvent();
            case "c:set_player_team" -> setPlayerTeam();
            case "c:update_attributes" -> new Seq()   // 와이어가 필드 나열 그대로다(custom 표시는 접근자 이름 때문)
                    .f("entity_id", VARINT).f("attributes", GenericCodec.list(GenericCodec.structNode(GenericCodec.shape(
                            List.of("attribute", "base", "modifiers"),
                            List.of(GenericCodec.registryId("minecraft:attribute"), F64, GenericCodec.list(ATTRIBUTE_MODIFIER, false)), null)), false))
                    .build();
            case "c:map_item_data" -> mapItemData();
            case "c:award_stats" -> new Seq().f("stats", STATS).build();
            case "c:damage_event" -> new Seq()       // 원인·직접 원인 번호는 id + 1(0 = 없음 = 필드 값 -1)
                    .f("entity_id", VARINT).f("source_type", GenericCodec.registryId("minecraft:damage_type"))
                    .f("source_cause_id", PLUS_ONE).f("source_direct_id", PLUS_ONE)
                    .f("source_position", GenericCodec.optional(VEC3, false)).build();
            // ---------------------------------------------------------- serverbound
            case "s:player_abilities" -> new Seq().flags(null, "is_flying").build();   // 비트 2 만 쓴다
            case "s:player_input" -> new Seq()
                    .flags("forward", "backward", "left", "right", "jump", "shift", "sprint").build();
            case "s:seen_advancements" -> seenAdvancements(c, d);
            case "s:set_command_block" -> new Seq()
                    .f("pos", BLOCK_POS).f("command", STRING).f("mode", c.fieldNode(d, "mode"))
                    .flags("track_output", "conditional", "automatic").build();
            case "s:set_structure_block" -> new Seq()
                    .f("pos", BLOCK_POS).f("update_type", c.fieldNode(d, "updateType")).f("mode", c.fieldNode(d, "mode"))
                    .f("name", STRING).f("offset", BYTE_POS).f("size", BYTE_POS)
                    .f("mirror", c.fieldNode(d, "mirror")).f("rotation", c.fieldNode(d, "rotation")).f("data", STRING_128)
                    .f("integrity", F32).f("seed", VARLONG)
                    .flags("ignore_entities", "show_air", "show_bounding_box", "strict").build();
            case "s:container_click" -> new Seq()    // 바뀐 칸 목록이 들고 있는 아이템보다 먼저 나간다
                    .f("container_id", VARINT).f("state_id", VARINT).f("slot_num", I16_INT).f("button_num", I8_INT)
                    .f("click_type", c.fieldNode(d, "clickType"))
                    .f("changed_slots", changedSlots()).f("carried_item", HASHED_STACK).build();
            case "c:show_dialog", "s:custom_click_action", "c:test_instance_block_status", "c:waypoint", "s:test_instance_block_action",
                    "s:set_test_block" -> GenericHandDialog.compile(c, d);
            default -> GenericComplex.compile(c, d);   // E5: 입자·청크·빛·명령 트리·레시피·발전 과제·태그·서명 채팅·상인 거래·번들 구분자
        };
    }

    // ------------------------------------------------------------------ 차례대로 읽고 쓰기

    /** 와이어를 차례로: 값 하나(노드)나 비트 묶음 바이트 하나. 필드 순서 = 와이어 순서. */
    static final class Seq {
        private final List<String> names = new ArrayList<>();
        private final List<Node> kinds = new ArrayList<>();
        private final List<BiConsumer<ByteBuf, Map<String, Object>>> reads = new ArrayList<>();
        private final List<BiConsumer<ByteBuf, Map<String, Object>>> writes = new ArrayList<>();

        Seq f(String name, Node n) {
            names.add(name);
            kinds.add(n);
            reads.add((b, m) -> m.put(name, n.read(b)));
            writes.add((o, m) -> {
                try {
                    n.write(o, m.get(name));
                } catch (IllegalArgumentException | ClassCastException e) {
                    throw new IllegalArgumentException(name + ": " + e.getMessage(), e);
                }
            });
            return this;
        }

        /** 바이트 하나에 담긴 참/거짓 — i 번째 이름이 비트 1 &lt;&lt; i (null 은 쓰지 않는 비트). 바닐라처럼 모르는 비트는 읽을 때 버린다. */
        Seq flags(String... bits) {
            for (String n : bits) {
                if (n == null) continue;
                names.add(n);
                kinds.add(BOOL);
            }
            reads.add((b, m) -> {
                int v = b.readUnsignedByte();
                for (int i = 0; i < bits.length; i++) if (bits[i] != null) m.put(bits[i], (v & (1 << i)) != 0);
            });
            writes.add((o, m) -> {
                int v = 0;
                for (int i = 0; i < bits.length; i++) if (bits[i] != null && (Boolean) m.get(bits[i])) v |= 1 << i;
                o.writeByte(v);
            });
            return this;
        }

        Compiled build() {
            return GenericCodec.shape(names, kinds, hand((b, m) -> reads.forEach(r -> r.accept(b, m)), (o, m) -> writes.forEach(w -> w.accept(o, m))));
        }
    }

    static Hand hand(BiConsumer<ByteBuf, Map<String, Object>> r, BiConsumer<ByteBuf, Map<String, Object>> w) {
        return new Hand() {
            @Override
            public void read(ByteBuf b, Map<String, Object> out) { r.accept(b, out); }

            @Override
            public void write(ByteBuf o, Map<String, Object> in) { w.accept(o, in); }
        };
    }

    // ------------------------------------------------------------------ 값 노드

    /** 바닐라가 readUtf(128) 로 읽는 문자열(구조물 블록 data — 검토 R1). 129자 넘으면 바닐라 서버가 디코드에 실패한다. */
    private static final Node STRING_128 = node(String.class, b -> Types.readString(b, 128), (o, v) -> {
        String str = (String) v;
        if (str.length() > 128) throw new IllegalArgumentException("longer than 128 characters (" + str.length() + ")");
        Types.writeString(o, str);
    });

    /** id + 1 로 나가는 엔티티 번호(필드 값 -1 = 없음 = 와이어 0). */
    private static final Node PLUS_ONE = node(Integer.class, b -> Types.readVarInt(b) - 1, (o, v) -> {
        int i = (Integer) v;
        if (i < -1) throw new IllegalArgumentException("entity id must be at least -1 (none): " + i);
        Types.writeVarInt(o, i + 1);
    });

    /** 좌표마다 i8 한 바이트인 BlockPos(구조물 블록 offset·size). 바닐라 서버는 받은 값을 -48~48(크기 0~48)로 자른다. */
    private static final Node BYTE_POS = node(BlockPos.class, b -> new BlockPos(b.readByte(), b.readByte(), b.readByte()), (o, v) -> {
        BlockPos p = (BlockPos) v;
        for (int x : new int[]{p.x(), p.y(), p.z()}) {
            if (x < Byte.MIN_VALUE || x > Byte.MAX_VALUE) throw new IllegalArgumentException("coordinate must be in the i8 range (-128~127): " + p);
        }
        o.writeByte(p.x());
        o.writeByte(p.y());
        o.writeByte(p.z());
    });

    /** enum 집합을 비트로(i 번째 상수 = 비트 1 &lt;&lt; i, i32). 값은 상수 이름 목록(읽을 때 비트 순서). */
    private static Node flagSet(List<String> constants) {
        return node(List.class, b -> {
            int v = b.readInt();
            List<String> l = new ArrayList<>();
            for (int i = 0; i < constants.size(); i++) if ((v & (1 << i)) != 0) l.add(constants.get(i));
            return Collections.unmodifiableList(l);
        }, (o, v) -> {
            int bits = 0;
            for (Object x : (List<?>) v) {
                int i = x instanceof String s ? constants.indexOf(s) : -1;
                if (i < 0) throw new IllegalArgumentException("not a constant: " + x + " " + constants);
                if ((bits & (1 << i)) != 0) throw new IllegalArgumentException("the same constant appears twice: " + x);
                bits |= 1 << i;
            }
            o.writeInt(bits);
        });
    }

    static Node node(Class<?> kind, java.util.function.Function<ByteBuf, Object> r, BiConsumer<ByteBuf, Object> w) {
        return new Node() {
            @Override
            public Object read(ByteBuf b) { return r.apply(b); }

            @Override
            public void write(ByteBuf o, Object v) { w.accept(o, v); }

            @Override
            public Class<?> kind() { return kind; }
        };
    }

    // ------------------------------------------------------------------ 종류별

    /** 플래그 바이트(1 = 소리 범주, 2 = 이름) 다음에 범주(varint 서수), 이름 순서. */
    private static Compiled stopSound(GenericCodec c, PacketDef d) {
        Node source = c.fieldNode(d, "source"), name = c.fieldNode(d, "name");
        Node optSource = GenericCodec.optional(source, false), optName = GenericCodec.optional(IDENTIFIER, false);
        if (name != IDENTIFIER) throw new GenericCodec.Unsupported("the stop_sound name is not an identifier");
        return GenericCodec.shape(List.of("source", "name"), List.of(optSource, optName), hand((b, m) -> {
            int flags = b.readUnsignedByte();
            m.put("source", (flags & 1) != 0 ? Optional.of(source.read(b)) : Optional.empty());
            m.put("name", (flags & 2) != 0 ? Optional.of(name.read(b)) : Optional.empty());
        }, (o, m) -> {
            Optional<?> s = (Optional<?>) m.get("source"), n = (Optional<?>) m.get("name");
            o.writeByte((s.isPresent() ? 1 : 0) | (n.isPresent() ? 2 : 0));
            if (s.isPresent()) source.write(o, s.get());
            if (n.isPresent()) name.write(o, n.get());
        }));
    }

    /** 이름, 방식(i8: 0 추가·1 제거·2 바꿈), 방식이 0·2 일 때만 parameters{display_name, render_type, number_format}. */
    private static Compiled setObjective(GenericCodec c, PacketDef d) {
        Compiled params = GenericCodec.shape(List.of("display_name", "render_type", "number_format"),
                List.of(TEXT, c.fieldNode(d, "renderType"), GenericCodec.optional(GenericCodec.NUMBER_FORMAT, false)), null);
        Node paramsNode = GenericCodec.optional(GenericCodec.structNode(params), false);
        return GenericCodec.shape(List.of("objective_name", "method", "parameters"), List.of(STRING, I8_INT, paramsNode), hand((b, m) -> {
            m.put("objective_name", STRING.read(b));
            int method = b.readByte();
            m.put("method", method);
            m.put("parameters", method == 0 || method == 2 ? Optional.of(GenericCodec.readStruct(params, b)) : Optional.empty());
        }, (o, m) -> {
            int method = (Integer) m.get("method");
            Optional<?> p = (Optional<?>) m.get("parameters");
            boolean wants = method == 0 || method == 2;
            if (p.isPresent() != wants) {
                throw new IllegalArgumentException("parameters must only be present when method is 0 (add) or 2 (change): method=" + method + ", parameters=" + p);
            }
            STRING.write(o, m.get("objective_name"));
            I8_INT.write(o, method);
            if (p.isPresent()) GenericCodec.writeStruct(params, (PacketStruct) p.get(), o, "parameters");
        }));
    }

    /** 엔티티 번호, 그다음 칸마다 (칸 서수 | 뒤에 더 있으면 0x80) 바이트 + 아이템. 바닐라 읽기는 적어도 하나를 읽으므로 빈 목록은 못 쓴다. */
    private static Compiled setEquipment(GenericCodec c, PacketDef d) {
        List<String> slots = c.enumConstants("net.minecraft.world.entity.EquipmentSlot");
        Node slot = GenericCodec.enumNode("EquipmentSlot", slots, "varint");
        Node item = c.itemStack();
        Compiled entry = GenericCodec.shape(List.of("slot", "item"), List.of(slot, item), null);
        Node list = node(List.class, null, null);
        return GenericCodec.shape(List.of("entity", "slots"), List.of(VARINT, list), hand((b, m) -> {
            m.put("entity", VARINT.read(b));
            List<Object> l = new ArrayList<>();
            int head;
            do {
                head = b.readByte();
                LinkedHashMap<String, Object> e = new LinkedHashMap<>();
                e.put("slot", constantAt(slots, head & 0x7F));
                e.put("item", item.read(b));
                l.add(PacketStruct.of(e));
            } while ((head & 0x80) != 0);
            m.put("slots", Collections.unmodifiableList(l));
        }, (o, m) -> {
            List<?> l = (List<?>) m.get("slots");
            if (l.isEmpty()) throw new IllegalArgumentException("slots is empty (vanilla reads at least one slot)");
            VARINT.write(o, m.get("entity"));
            for (int i = 0; i < l.size(); i++) {
                if (!(l.get(i) instanceof PacketStruct s)) throw new IllegalArgumentException("slots[" + i + "] must be {slot, item}: " + l.get(i));
                Map<String, Object> e = GenericCodec.checked(entry, s, "slots[" + i + "]");
                int ord = slots.indexOf(e.get("slot"));
                if (ord < 0) throw new IllegalArgumentException("slots[" + i + "].slot must be an EquipmentSlot constant: " + e.get("slot") + " " + slots);
                o.writeByte(ord | (i < l.size() - 1 ? 0x80 : 0));
                item.write(o, (ItemStack) e.get("item"));
            }
        }));
    }

    /** 구역 위치(i64), 바뀐 칸 수, 칸마다 varlong(상태 번호 &lt;&lt; 12 | 구역 안 위치 x&lt;&lt;8|z&lt;&lt;4|y). */
    private static Compiled sectionBlocks(GenericCodec c) {
        Node state = c.blockState();
        return GenericCodec.shape(List.of("section_pos", "positions", "states"), List.of(I64, node(List.class, null, null), node(List.class, null, null)),
                hand((b, m) -> {
                    m.put("section_pos", b.readLong());
                    int n = Types.readVarInt(b);
                    if (n < 0 || n > b.readableBytes()) throw new IllegalArgumentException("invalid cell count: " + n);
                    List<Object> pos = new ArrayList<>(n), states = new ArrayList<>(n);
                    for (int i = 0; i < n; i++) {
                        long v = Types.readVarLong(b);
                        pos.add((short) (v & 0xFFF));
                        states.add(c.blockData((int) (v >>> 12)));
                    }
                    m.put("positions", Collections.unmodifiableList(pos));
                    m.put("states", Collections.unmodifiableList(states));
                }, (o, m) -> {
                    List<?> pos = (List<?>) m.get("positions"), states = (List<?>) m.get("states");
                    if (pos.size() != states.size()) throw new IllegalArgumentException("positions (" + pos.size() + ") and states (" + states.size() + ") have different lengths");
                    o.writeLong((Long) m.get("section_pos"));
                    Types.writeVarInt(o, pos.size());
                    for (int i = 0; i < pos.size(); i++) {
                        if (!(pos.get(i) instanceof Short p) || p < 0 || p > 0xFFF) {
                            throw new IllegalArgumentException("positions[" + i + "] must be a Short in 0~4095: " + pos.get(i));
                        }
                        if (!(states.get(i) instanceof BlockData s)) throw new IllegalArgumentException("states[" + i + "] must be BlockData: " + states.get(i));
                        Types.writeVarLong(o, (long) c.stateId(s) << 12 | p);
                    }
                }));
    }

    /** 동작(varint 서수), OPENED_TAB 일 때만 탭 이름. */
    private static Compiled seenAdvancements(GenericCodec c, PacketDef d) {
        Node action = c.fieldNode(d, "action");
        return GenericCodec.shape(List.of("action", "tab"), List.of(action, GenericCodec.optional(IDENTIFIER, false)), hand((b, m) -> {
            Object a = action.read(b);
            m.put("action", a);
            m.put("tab", "OPENED_TAB".equals(a) ? Optional.of(IDENTIFIER.read(b)) : Optional.empty());
        }, (o, m) -> {
            Object a = m.get("action");
            Optional<?> tab = (Optional<?>) m.get("tab");
            if (tab.isPresent() != "OPENED_TAB".equals(a)) throw new IllegalArgumentException("tab must only be present when action is OPENED_TAB: " + a + ", " + tab);
            action.write(o, a);
            if (tab.isPresent()) IDENTIFIER.write(o, tab.get());
        }));
    }

    /** 바뀐 칸: varint 개수(바닐라 상한 128), 칸마다 i16 칸 번호 + 아이템(빈 칸 가능). 바닐라는 Int2ObjectMap 이라 같은 칸 번호는 하나다. */
    private static final Node COMPONENT_TYPE = GenericCodec.registryId("minecraft:data_component_type");

    /** HashedStack: 빈 칸이면 Optional.empty, 아니면 {item, count, added[{component, hash}], removed[이름]} — 컴포넌트 값은 해시만 온다. */
    private static final Node HASHED_STACK = GenericCodec.optional(GenericCodec.structNode(GenericCodec.shape(
            List.of("item", "count", "added", "removed"),
            List.of(GenericCodec.registryId("minecraft:item"), VARINT, GenericCodec.list(GenericCodec.structNode(GenericCodec.shape(
                    List.of("component", "hash"), List.of(COMPONENT_TYPE, GenericCodec.integer("i32", Integer.class)), null)), false),
                    GenericCodec.list(COMPONENT_TYPE, true)), null)), false);

    private static Node changedSlots() {
        Node item = HASHED_STACK;
        Compiled entry = GenericCodec.shape(List.of("slot", "item"), List.of(I16_INT, item), null);
        return node(List.class, b -> {
            int n = Types.readVarInt(b);
            if (n < 0 || n > 128) throw new IllegalArgumentException("too many changed slots: " + n + " > 128");
            // 바닐라·서버는 Int2ObjectMap 이라 같은 칸 번호가 다시 오면 마지막 값만 남는다 — 읽기도 그렇게 합친다(검토 R3)
            LinkedHashMap<Object, Object> bySlot = new LinkedHashMap<>();
            for (int i = 0; i < n; i++) {
                PacketStruct e = GenericCodec.readStruct(entry, b);
                bySlot.put(e.asMap().get("slot"), e);
            }
            return List.copyOf(bySlot.values());
        }, (o, v) -> {
            List<?> l = (List<?>) v;
            if (l.size() > 128) throw new IllegalArgumentException("too many changed slots: " + l.size() + " > 128");
            HashSet<Object> seen = new HashSet<>();
            for (int i = 0; i < l.size(); i++) {
                if (!(l.get(i) instanceof PacketStruct s)) throw new IllegalArgumentException("[" + i + "] must be {slot, item}: " + l.get(i));
                if (!seen.add(GenericCodec.checked(entry, s, "[" + i + "]").get("slot"))) throw new IllegalArgumentException("the same slot number appears twice: " + s);
            }
            Types.writeVarInt(o, l.size());
            for (int i = 0; i < l.size(); i++) GenericCodec.writeStruct(entry, (PacketStruct) l.get(i), o, "[" + i + "]");
        });
    }

    private static String constantAt(List<String> constants, int i) {
        if (i < 0 || i >= constants.size()) throw new IllegalArgumentException("ordinal out of range: " + i);
        return constants.get(i);
    }

    // ------------------------------------------------------------------ E4b-2: 값 와이어

    static Node string(int max) {
        return node(String.class, b -> Types.readString(b, max), (o, v) -> {
            String str = (String) v;
            if (str.length() > max) throw new IllegalArgumentException("longer than " + max + " characters (" + str.length() + ")");
            Types.writeString(o, str);
        });
    }

    /** 고정 길이 바이트(앞에 길이 없음). */
    static Node fixedBytes(int n) {
        return node(byte[].class, b -> {
            byte[] a = new byte[n];
            b.readBytes(a);
            return a;
        }, (o, v) -> {
            byte[] a = (byte[]) v;
            if (a.length != n) throw new IllegalArgumentException("must be " + n + " bytes: " + a.length);
            o.writeBytes(a);
        });
    }

    /** varint 길이 + 바이트, 길이 상한(바닐라 readByteArray(max)). */
    static Node bytes(int max) {
        return node(byte[].class, b -> {
            int n = Types.readVarInt(b);
            if (n < 0 || n > max || n > b.readableBytes()) throw new IllegalArgumentException("invalid byte length: " + n + " (max " + max + ")");
            byte[] a = new byte[n];
            b.readBytes(a);
            return a;
        }, (o, v) -> {
            byte[] a = (byte[]) v;
            if (a.length > max) throw new IllegalArgumentException("longer than " + max + " bytes (" + a.length + ")");
            Types.writeVarInt(o, a.length);
            o.writeBytes(a);
        });
    }

    private static Node struct(List<String> names, List<Node> nodes) {
        return GenericCodec.structNode(GenericCodec.shape(names, nodes, null));
    }

    /** 목록 + 원소 수 상한. */
    static Node limitedList(Node elem, int max) {
        Node l = GenericCodec.list(elem, false);
        return node(List.class, b -> {
            int n = Types.readVarInt(b.duplicate());
            if (n > max) throw new IllegalArgumentException("too many elements: " + n + " > " + max);
            return l.read(b);
        }, (o, v) -> {
            if (((List<?>) v).size() > max) throw new IllegalArgumentException("too many elements: " + ((List<?>) v).size() + " > " + max);
            l.write(o, v);
        });
    }

    /** 등록된 것만(번호 + 1). 0 = 직접 정의는 아직 읽지 않는다(바닐라 holder(레지스트리, 직접 코덱)). */
    private static Node registeredPlusOne(String registry) {
        return node(String.class, b -> {
            int v = Types.readVarInt(b);
            if (v == 0) throw new IllegalArgumentException(registry + " direct definitions are not read yet");
            return GenericCodec.registryName(registry, v - 1);
        }, (o, v) -> Types.writeVarInt(o, GenericCodec.registryNumber(registry, (String) v) + 1));
    }

    /** MessageSignature.Packed: {id, full_signature} — 와이어 varint id + 1, 0 이면 256바이트 서명 전체(id = -1). */
    static final Node MESSAGE_SIGNATURE_PACKED = node(PacketStruct.class, b -> {
        int id = Types.readVarInt(b) - 1;
        LinkedHashMap<String, Object> m = new LinkedHashMap<>();
        m.put("id", id);
        m.put("full_signature", id == -1 ? Optional.of(fixedBytes(256).read(b)) : Optional.empty());
        return PacketStruct.of(m);
    }, (o, v) -> {
        PacketStruct s = (PacketStruct) v;
        if (!s.names().equals(List.of("id", "full_signature")) || !(s.asMap().get("id") instanceof Integer id)
                || !(s.asMap().get("full_signature") instanceof Optional<?> sig)) {
            throw new IllegalArgumentException("the signature must be {id: Integer, full_signature: Optional<byte[]>}: " + s);
        }
        if (id < -1) throw new IllegalArgumentException("id must be at least -1 (full signature): " + id);
        // 받은 클라이언트 MessageSignatureCache 는 128칸이고 unpack 이 배열을 바로 읽는다(128 이상이면 AIOOBE 로 끊긴다)
        if (id > 127) throw new IllegalArgumentException("id must be at most 127 (the vanilla signature cache has 128 slots): " + id);
        if ((id == -1) != sig.isPresent()) throw new IllegalArgumentException("full_signature must only be present when id is -1: " + s);
        Types.writeVarInt(o, id + 1);
        if (sig.isPresent()) {
            if (!(sig.get() instanceof byte[] a)) throw new IllegalArgumentException("full_signature must be a byte[]");
            fixedBytes(256).write(o, a);
        }
    });

    /** ChatType.Bound: 채팅 종류(등록된 것, 번호 + 1), 이름, 대상 이름(선택). */
    static final Node CHAT_TYPE_BOUND = struct(List.of("chat_type", "name", "target_name"),
            List.of(registeredPlusOne("minecraft:chat_type"), TEXT, GenericCodec.optional(TEXT, false)));

    /** MapDecoration: 종류(map_decoration_type 번호), x·y(i8), 방향(i8, 0~15), 이름(선택). */
    static final Node MAP_DECORATION = struct(List.of("type", "x", "y", "rot", "name"),
            List.of(GenericCodec.registryId("minecraft:map_decoration_type"), I8, I8, I8, GenericCodec.optional(TEXT, false)));

    /** RSA 공개 키(X.509, 바닐라 readPublicKey = readByteArray(512) 후 해석 — 해석이 안 되면 바닐라 디코드 실패). 읽기·쓰기 둘 다 해석해 본다. */
    private static final Node PUBLIC_KEY = node(byte[].class, b -> checkRsaKey((byte[]) bytes(512).read(b)), (o, v) -> bytes(512).write(o, checkRsaKey((byte[]) v)));

    private static byte[] checkRsaKey(byte[] a) {
        try {
            java.security.KeyFactory.getInstance("RSA").generatePublic(new java.security.spec.X509EncodedKeySpec(a));
        } catch (java.security.GeneralSecurityException e) {
            throw new IllegalArgumentException("not an RSA public key (X.509): " + e.getMessage());
        }
        return a;
    }

    /** RemoteChatSession.Data: {session_id, profile_public_key {expires_at(epoch ms), key, key_signature(4096바이트까지)}}. */
    static final Node CHAT_SESSION = struct(List.of("session_id", "profile_public_key"), List.of(GenericCodec.UUID_NODE,
            struct(List.of("expires_at", "key", "key_signature"), List.of(I64, PUBLIC_KEY, bytes(4096)))));

    /** AttributeModifier: {id, amount, operation}. operation 번호는 서수(ADD_VALUE·ADD_MULTIPLIED_BASE·ADD_MULTIPLIED_TOTAL). */
    static final Node ATTRIBUTE_MODIFIER = struct(List.of("id", "amount", "operation"), List.of(IDENTIFIER, F64,
            GenericCodec.enumNode("AttributeModifier$Operation", List.of("ADD_VALUE", "ADD_MULTIPLIED_BASE", "ADD_MULTIPLIED_TOTAL"), "varint")));

    /** ArgumentSignatures: 8개까지 {name(16자), signature(256바이트)}. */
    static final Node ARGUMENT_SIGNATURES = limitedList(struct(List.of("name", "signature"), List.of(string(16), fixedBytes(256))), 8);

    /** LastSeenMessages.Update: {offset, acknowledged, checksum} — acknowledged 는 고정 20비트 집합(3바이트, 비트 i = 최근 i 번째)을 정수 마스크로, checksum 은 1바이트. */
    static final Node LAST_SEEN_UPDATE = node(PacketStruct.class, b -> {
        LinkedHashMap<String, Object> m = new LinkedHashMap<>();
        m.put("offset", Types.readVarInt(b));
        m.put("acknowledged", b.readUnsignedByte() | b.readUnsignedByte() << 8 | b.readUnsignedByte() << 16);
        m.put("checksum", b.readByte());
        return PacketStruct.of(m);
    }, (o, v) -> {
        PacketStruct s = (PacketStruct) v;
        if (!s.names().equals(List.of("offset", "acknowledged", "checksum")) || !(s.asMap().get("offset") instanceof Integer off)
                || !(s.asMap().get("acknowledged") instanceof Integer mask) || !(s.asMap().get("checksum") instanceof Byte checksum)) {
            throw new IllegalArgumentException("must be {offset: Integer, acknowledged: Integer, checksum: Byte}: " + s);
        }
        if (mask < 0 || mask > 0xFFFFF) throw new IllegalArgumentException("acknowledged must be 20 bits (0~0xFFFFF): " + mask);
        Types.writeVarInt(o, off);
        o.writeByte(mask);
        o.writeByte(mask >> 8);
        o.writeByte(mask >> 16);
        o.writeByte(checksum);
    });

    /** ServerLinks.KnownLinkType(번호 = 서수, 바이트코드 확인). */
    private static final List<String> KNOWN_LINKS = List.of("BUG_REPORT", "COMMUNITY_GUIDELINES", "SUPPORT", "STATUS", "FEEDBACK", "COMMUNITY",
            "WEBSITE", "FORUMS", "NEWS", "ANNOUNCEMENTS");
    private static final Node KNOWN_LINK = GenericCodec.enumNode("ServerLinks$KnownLinkType", KNOWN_LINKS, "varint");

    /** ServerLinks.UntrustedEntry: {known_type, label, url} — 알려진 종류(Either 왼쪽)나 글 이름(오른쪽) 가운데 하나만. */
    static final Node SERVER_LINK = node(PacketStruct.class, b -> {
        LinkedHashMap<String, Object> m = new LinkedHashMap<>();
        boolean known = b.readBoolean();
        m.put("known_type", known ? Optional.of(KNOWN_LINK.read(b)) : Optional.empty());
        m.put("label", known ? Optional.empty() : Optional.of(TEXT.read(b)));
        m.put("url", STRING.read(b));
        return PacketStruct.of(m);
    }, (o, v) -> {
        PacketStruct s = (PacketStruct) v;
        if (!s.names().equals(List.of("known_type", "label", "url")) || !(s.asMap().get("known_type") instanceof Optional<?> k)
                || !(s.asMap().get("label") instanceof Optional<?> l) || !(s.asMap().get("url") instanceof String url)) {
            throw new IllegalArgumentException("a link must be {known_type: Optional<String>, label: Optional<Text>, url: String}: " + s);
        }
        if (k.isPresent() == l.isPresent()) throw new IllegalArgumentException("exactly one of known_type and label must be present: " + s);
        o.writeBoolean(k.isPresent());
        if (k.isPresent()) KNOWN_LINK.write(o, k.get());
        else if (l.get() instanceof org.domi.furnace.api.text.Text t) TEXT.write(o, t);
        else throw new IllegalArgumentException("label must be a Text: " + l.get());
        STRING.write(o, url);
    });

    /** custom_report_details 의 Map&lt;String,String&gt; — 이름이 키인 PacketStruct(값 String). 바닐라 상한: 32개, 키 128자, 값 4096자. */
    static final Node REPORT_DETAILS = node(PacketStruct.class, b -> {
        int n = Types.readVarInt(b);
        if (n < 0 || n > 32) throw new IllegalArgumentException("too many entries: " + n + " > 32");
        LinkedHashMap<String, Object> m = new LinkedHashMap<>();
        for (int i = 0; i < n; i++) m.put(Types.readString(b, 128), Types.readString(b, 4096));
        return PacketStruct.of(m);
    }, (o, v) -> {
        Map<String, Object> m = ((PacketStruct) v).asMap();
        if (m.size() > 32) throw new IllegalArgumentException("too many entries: " + m.size() + " > 32");
        Node key = string(128), value = string(4096);
        for (var e : m.entrySet()) {
            if (!(e.getValue() instanceof String)) throw new IllegalArgumentException(e.getKey() + " value must be a String: " + e.getValue());
        }
        Types.writeVarInt(o, m.size());
        for (var e : m.entrySet()) {
            key.write(o, e.getKey());
            value.write(o, e.getValue());
        }
    });

    /** 통계 종류 → 값이 들어 있는 레지스트리(바닐라 StatType 등록 순서와 그 레지스트리). */
    private static final Map<String, String> STAT_VALUE_REGISTRY = Map.of(
            "minecraft:mined", "minecraft:block", "minecraft:crafted", "minecraft:item", "minecraft:used", "minecraft:item",
            "minecraft:broken", "minecraft:item", "minecraft:picked_up", "minecraft:item", "minecraft:dropped", "minecraft:item",
            "minecraft:killed", "minecraft:entity_type", "minecraft:killed_by", "minecraft:entity_type", "minecraft:custom", "minecraft:custom_stat");

    /** award_stats: Object2IntMap&lt;Stat&gt; — 목록 {type(stat_type), value(그 레지스트리 이름), amount}. 같은 통계 두 번은 거부(바닐라는 맵). */
    static final Node STATS = node(List.class, b -> {
        int n = Types.readVarInt(b);
        if (n < 0 || n > b.readableBytes()) throw new IllegalArgumentException("invalid statistic count: " + n);
        LinkedHashMap<List<String>, PacketStruct> m = new LinkedHashMap<>();
        for (int i = 0; i < n; i++) {
            String type = GenericCodec.registryName("minecraft:stat_type", Types.readVarInt(b));
            String value = GenericCodec.registryName(statRegistry(type), Types.readVarInt(b));
            LinkedHashMap<String, Object> e = new LinkedHashMap<>();
            e.put("type", type);
            e.put("value", value);
            e.put("amount", Types.readVarInt(b));
            m.put(List.of(type, value), PacketStruct.of(e));   // 바닐라 맵처럼 같은 통계는 마지막 값
        }
        return List.copyOf(m.values());
    }, (o, v) -> {
        List<?> l = (List<?>) v;
        Compiled entry = GenericCodec.shape(List.of("type", "value", "amount"), List.of(STRING, STRING, VARINT), null);
        HashSet<List<Object>> seen = new HashSet<>();
        for (int i = 0; i < l.size(); i++) {
            if (!(l.get(i) instanceof PacketStruct s)) throw new IllegalArgumentException("[" + i + "] must be {type, value, amount}: " + l.get(i));
            Map<String, Object> e = GenericCodec.checked(entry, s, "[" + i + "]");
            String type = GenericCodec.identifier((String) e.get("type"));
            if (!seen.add(List.of(type, GenericCodec.identifier((String) e.get("value"))))) throw new IllegalArgumentException("the same statistic appears twice: " + s);
        }
        Types.writeVarInt(o, l.size());
        for (Object x : l) {
            Map<String, Object> e = ((PacketStruct) x).asMap();
            String type = GenericCodec.identifier((String) e.get("type"));
            Types.writeVarInt(o, GenericCodec.registryNumber("minecraft:stat_type", type));
            Types.writeVarInt(o, GenericCodec.registryNumber(statRegistry(type), (String) e.get("value")));
            Types.writeVarInt(o, (Integer) e.get("amount"));
        }
    });

    private static String statRegistry(String type) {
        String r = STAT_VALUE_REGISTRY.get(type);
        if (r == null) throw new IllegalArgumentException("unknown statistic type: " + type);
        return r;
    }

    // ------------------------------------------------------------------ E4b-2: 종류별

    private static final List<String> BOSS_OPS = List.of("ADD", "REMOVE", "UPDATE_PROGRESS", "UPDATE_NAME", "UPDATE_STYLE", "UPDATE_PROPERTIES");
    private static final Node BOSS_COLOR = GenericCodec.enumNode("BossEvent$BossBarColor", List.of("PINK", "BLUE", "RED", "GREEN", "YELLOW", "PURPLE", "WHITE"), "varint");
    private static final Node BOSS_OVERLAY = GenericCodec.enumNode("BossEvent$BossBarOverlay",
            List.of("PROGRESS", "NOTCHED_6", "NOTCHED_10", "NOTCHED_12", "NOTCHED_20"), "varint");

    /**
     * id, 그다음 operation = {type, 종류별 필드}: ADD {name, progress, color, overlay, darken_screen, play_music, create_world_fog},
     * REMOVE {}, UPDATE_PROGRESS {progress}, UPDATE_NAME {name}, UPDATE_STYLE {color, overlay}, UPDATE_PROPERTIES {darken_screen, play_music, create_world_fog}.
     * 플래그 바이트는 1 화면 어둡게·2 보스 음악·4 안개.
     */
    private static Compiled bossEvent() {
        Map<String, Compiled> ops = new java.util.HashMap<>();
        ops.put("ADD", new Seq().f("name", TEXT).f("progress", F32).f("color", BOSS_COLOR).f("overlay", BOSS_OVERLAY)
                .flags("darken_screen", "play_music", "create_world_fog").build());
        ops.put("REMOVE", new Seq().build());
        ops.put("UPDATE_PROGRESS", new Seq().f("progress", F32).build());
        ops.put("UPDATE_NAME", new Seq().f("name", TEXT).build());
        ops.put("UPDATE_STYLE", new Seq().f("color", BOSS_COLOR).f("overlay", BOSS_OVERLAY).build());
        ops.put("UPDATE_PROPERTIES", new Seq().flags("darken_screen", "play_music", "create_world_fog").build());
        Node op = node(PacketStruct.class, b -> {
            String type = constantAt(BOSS_OPS, Types.readVarInt(b));
            LinkedHashMap<String, Object> m = new LinkedHashMap<>();
            m.put("type", type);
            m.putAll(GenericCodec.readStruct(ops.get(type), b).asMap());
            return PacketStruct.of(m);
        }, (o, v) -> {
            PacketStruct s = (PacketStruct) v;
            if (!(s.asMap().get("type") instanceof String type) || !ops.containsKey(type)) {
                throw new IllegalArgumentException("operation.type must be one of " + BOSS_OPS + ": " + s.asMap().get("type"));
            }
            LinkedHashMap<String, Object> rest = new LinkedHashMap<>(s.asMap());
            rest.remove("type");
            Types.writeVarInt(o, BOSS_OPS.indexOf(type));
            GenericCodec.writeStruct(ops.get(type), PacketStruct.of(rest), o, "operation(" + type + ")");
        });
        return new Seq().f("id", GenericCodec.UUID_NODE).f("operation", op).build();
    }

    /** ChatFormatting 상수(서수 = 번호, 바이트코드 확인). */
    private static final List<String> CHAT_FORMATTING = List.of("BLACK", "DARK_BLUE", "DARK_GREEN", "DARK_AQUA", "DARK_RED", "DARK_PURPLE", "GOLD",
            "GRAY", "DARK_GRAY", "BLUE", "GREEN", "AQUA", "RED", "LIGHT_PURPLE", "YELLOW", "WHITE", "OBFUSCATED", "BOLD", "STRIKETHROUGH",
            "UNDERLINE", "ITALIC", "RESET");

    /**
     * 이름, 방식(i8: 0 추가·1 제거·2 바꿈·3 선수 넣기·4 선수 빼기), 방식 0·2 면 parameters
     * {display_name, options(i8 비트: 1 같은 팀 공격·2 투명 팀원 보기), nametag_visibility(40자), collision_rule(40자), color, player_prefix, player_suffix},
     * 방식 0·3·4 면 players(이름 목록).
     */
    /** 이름이 번호(VarInt)로 나가는 값. */
    private static Node named(String what, List<String> names) {
        return node(String.class, b -> {
            int i = Types.readVarInt(b);
            return names.get(i >= 0 && i < names.size() ? i : 0);   // ByIdMap ZERO
        }, (o, v) -> {
            int i = names.indexOf(v);
            if (i < 0) throw new IllegalArgumentException(what + " must be one of " + names + ": " + v);
            Types.writeVarInt(o, i);
        });
    }

    private static Compiled setPlayerTeam() {
        Compiled params = GenericCodec.shape(
                List.of("display_name", "options", "nametag_visibility", "collision_rule", "color", "player_prefix", "player_suffix"),
                List.of(TEXT, I8_INT, named("Visibility", org.domi.furnace.server.net.protocol.play.SetPlayerTeam.VISIBILITY),
                        named("CollisionRule", org.domi.furnace.server.net.protocol.play.SetPlayerTeam.COLLISION), GenericCodec.enumNode("ChatFormatting", CHAT_FORMATTING, "varint"), TEXT, TEXT), null);
        Node players = GenericCodec.list(STRING, false);
        return GenericCodec.shape(List.of("name", "method", "parameters", "players"), List.of(STRING, I8_INT,
                GenericCodec.optional(GenericCodec.structNode(params), false), GenericCodec.optional(players, false)), hand((b, m) -> {
            m.put("name", STRING.read(b));
            int method = b.readByte();
            m.put("method", method);
            m.put("parameters", method == 0 || method == 2 ? Optional.of(GenericCodec.readStruct(params, b)) : Optional.empty());
            m.put("players", method == 0 || method == 3 || method == 4 ? Optional.of(players.read(b)) : Optional.empty());
        }, (o, m) -> {
            int method = (Integer) m.get("method");
            if (method < 0 || method > 4) throw new IllegalArgumentException("method must be 0~4 (add, remove, change, add player, remove player): " + method);
            Optional<?> p = (Optional<?>) m.get("parameters"), pl = (Optional<?>) m.get("players");
            if (p.isPresent() != (method == 0 || method == 2)) throw new IllegalArgumentException("parameters must only be present when method is 0 or 2: method=" + method);
            if (p.isPresent() && !(p.get() instanceof PacketStruct)) throw new IllegalArgumentException(
                    "parameters must be {display_name, options, nametag_visibility, collision_rule, color, player_prefix, player_suffix}: " + p.get().getClass().getName());
            if (pl.isPresent() != (method == 0 || method == 3 || method == 4)) throw new IllegalArgumentException("players must only be present when method is 0, 3 or 4: method=" + method);
            if (pl.isPresent() && !(pl.get() instanceof List<?>)) throw new IllegalArgumentException("players must be a List<String>");
            STRING.write(o, m.get("name"));
            I8_INT.write(o, method);
            if (p.isPresent()) GenericCodec.writeStruct(params, (PacketStruct) p.get(), o, "parameters");
            if (pl.isPresent()) players.write(o, pl.get());
        }));
    }

    /**
     * map_id, scale(i8), locked, decorations Optional&lt;List&lt;{type, x, y, rot, name}&gt;&gt;,
     * color_patch Optional&lt;{width, height, start_x, start_y, map_colors}&gt; — 색 조각은 bool 머리 없이 width 0 = 없음(u8 넷 + 바이트).
     */
    private static Compiled mapItemData() {
        Node u8 = GenericCodec.integer("u8", Integer.class);
        Compiled patch = GenericCodec.shape(List.of("width", "height", "start_x", "start_y", "map_colors"),
                List.of(u8, u8, u8, u8, GenericCodec.BYTES), null);
        Node patchNode = node(Optional.class, b -> {
            if (b.getUnsignedByte(b.readerIndex()) == 0) {
                b.skipBytes(1);
                return Optional.empty();
            }
            return Optional.of(GenericCodec.readStruct(patch, b));
        }, (o, v) -> {
            Optional<?> p = (Optional<?>) v;
            if (p.isEmpty()) {
                o.writeByte(0);
                return;
            }
            if (!(p.get() instanceof PacketStruct s)) throw new IllegalArgumentException("color_patch must be {width, height, start_x, start_y, map_colors}");
            if (Integer.valueOf(0).equals(s.asMap().get("width"))) throw new IllegalArgumentException("width 0 means 'none' - use Optional.empty()");
            // 바닐라 코덱은 통과시키지만 받은 쪽 MapPatch.applyToMap 이 colors[i + j*width]·지도[x + y*128] 를 넘겨 읽고 써서 끊긴다.
            if (s.asMap().get("width") instanceof Integer w && s.asMap().get("height") instanceof Integer h
                    && s.asMap().get("start_x") instanceof Integer x && s.asMap().get("start_y") instanceof Integer y
                    && s.asMap().get("map_colors") instanceof byte[] c) {
                if (c.length != w * h) throw new IllegalArgumentException("map_colors length must be width*height (" + w * h + "): " + c.length);
                if (x + w > 128 || y + h > 128) throw new IllegalArgumentException("the color patch goes outside the map (128×128): start=(" + x + "," + y + "), size " + w + "×" + h);
            }
            GenericCodec.writeStruct(patch, s, o, "color_patch");
        });
        return new Seq().f("map_id", VARINT).f("scale", I8).f("locked", BOOL)
                .f("decorations", GenericCodec.optional(GenericCodec.list(MAP_DECORATION, false), false))
                .f("color_patch", patchNode).build();
    }
}
