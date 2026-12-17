// 점수판 목표 만들기·지우기·바꾸기. 만들기·바꾸기에는 parameters(보일 이름·숫자/하트·숫자 형식)가 있어야 하고, 지우기에는 없어야 한다(바닐라 와이어와 같다).
package org.domi.furnace.api.packet.clientbound;

import java.util.Objects;
import java.util.Optional;
import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.FieldBacked;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;
import org.domi.furnace.api.scoreboard.NumberFormat;
import org.domi.furnace.api.text.Text;

public record ClientboundSetObjectivePacket(String objectiveName, Method method, Optional<Parameters> parameters) implements ClientboundPacket, FieldBacked {

    /** 와이어 번호 = 서수(바닐라 METHOD_ADD 0·METHOD_REMOVE 1·METHOD_CHANGE 2). */
    public enum Method { ADD, REMOVE, CHANGE }

    /** 바닐라 ObjectiveCriteria.RenderType. */
    public enum RenderType { INTEGER, HEARTS }

    /** numberFormat 이 비면 클라이언트 기본(숫자 그대로). */
    public record Parameters(Text displayName, RenderType renderType, Optional<NumberFormat> numberFormat) {
        public Parameters {
            Objects.requireNonNull(displayName, "displayName");
            Objects.requireNonNull(renderType, "renderType");
            Objects.requireNonNull(numberFormat, "numberFormat");
        }

        public Parameters(Text displayName, RenderType renderType) { this(displayName, renderType, Optional.empty()); }
    }

    public ClientboundSetObjectivePacket {
        Objects.requireNonNull(method, "method");
        Objects.requireNonNull(parameters, "parameters");
        if (parameters.isPresent() == (method == Method.REMOVE)) {
            throw new IllegalArgumentException("parameters must be present for ADD and CHANGE and absent for REMOVE: " + method);
        }
    }

    public static ClientboundSetObjectivePacket add(String objectiveName, Parameters parameters) { return new ClientboundSetObjectivePacket(objectiveName, Method.ADD, Optional.of(parameters)); }

    public static ClientboundSetObjectivePacket remove(String objectiveName) { return new ClientboundSetObjectivePacket(objectiveName, Method.REMOVE, Optional.empty()); }

    public static ClientboundSetObjectivePacket change(String objectiveName, Parameters parameters) { return new ClientboundSetObjectivePacket(objectiveName, Method.CHANGE, Optional.of(parameters)); }

    @Override
    public PacketType<ClientboundSetObjectivePacket> type() { return PacketTypes.Clientbound.SET_OBJECTIVE; }

    @Override
    public PacketStruct fields() {
        return PacketStruct.of().with("objective_name", objectiveName).with("method", method.ordinal()).with("parameters", parameters.map(p -> PacketStruct.of()
                .with("display_name", p.displayName()).with("render_type", p.renderType().name()).with("number_format", ScoreFormats.toStruct(p.numberFormat()))));
    }

    public static ClientboundSetObjectivePacket of(PacketStruct f) {
        Optional<Parameters> p = ((Optional<?>) f.get("parameters")).map(o -> {
            PacketStruct s = (PacketStruct) o;
            return new Parameters((Text) s.get("display_name"), RenderType.valueOf((String) s.get("render_type")), ScoreFormats.of(s.get("number_format")));
        });
        return new ClientboundSetObjectivePacket((String) f.get("objective_name"), ScoreFormats.method(Method.values(), (Integer) f.get("method")), p);
    }
}
