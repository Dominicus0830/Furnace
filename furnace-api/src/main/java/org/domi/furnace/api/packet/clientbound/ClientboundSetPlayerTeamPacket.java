// 팀 만들기·지우기·바꾸기·선수 넣기·빼기. 만들기·바꾸기에는 parameters 가 있어야 하고, 선수 이름(players)은 만들기·넣기·빼기에만 실린다(바닐라 와이어와 같다).
// nametagVisibility 는 "always"·"never"·"hideForOtherTeams"·"hideForOwnTeam", collisionRule 은 "always"·"never"·"pushOtherTeams"·"pushOwnTeam"(둘 다 40자까지),
// color 는 바닐라 ChatFormatting 이름("RED", 색 없음은 "RESET").
package org.domi.furnace.api.packet.clientbound;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.FieldBacked;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;
import org.domi.furnace.api.text.Text;

public record ClientboundSetPlayerTeamPacket(String name, Method method, Optional<Parameters> parameters, List<String> players) implements ClientboundPacket, FieldBacked {

    /** 와이어 번호 = 서수(바닐라 METHOD_ADD 0·REMOVE 1·CHANGE 2·JOIN 3·LEAVE 4). */
    public enum Method {
        ADD, REMOVE, CHANGE, JOIN, LEAVE;

        boolean hasParameters() { return this == ADD || this == CHANGE; }

        boolean hasPlayers() { return this == ADD || this == JOIN || this == LEAVE; }
    }

    /** options 비트: 같은 팀 공격 허용. */
    public static final int ALLOW_FRIENDLY_FIRE = 1;
    /** options 비트: 투명한 팀원 보기. */
    public static final int SEE_FRIENDLY_INVISIBLES = 2;

    public record Parameters(Text displayName, int options, String nametagVisibility, String collisionRule, String color, Text playerPrefix, Text playerSuffix) {
        public Parameters {
            Objects.requireNonNull(displayName, "displayName");
            Objects.requireNonNull(nametagVisibility, "nametagVisibility");
            Objects.requireNonNull(collisionRule, "collisionRule");
            Objects.requireNonNull(color, "color");
            Objects.requireNonNull(playerPrefix, "playerPrefix");
            Objects.requireNonNull(playerSuffix, "playerSuffix");
        }
    }

    public ClientboundSetPlayerTeamPacket {
        Objects.requireNonNull(method, "method");
        Objects.requireNonNull(parameters, "parameters");
        players = List.copyOf(players);
        if (parameters.isPresent() != method.hasParameters()) throw new IllegalArgumentException("parameters must be present exactly for ADD and CHANGE: " + method);
        if (!method.hasPlayers() && !players.isEmpty()) throw new IllegalArgumentException("players are only sent for ADD, JOIN and LEAVE: " + method);
    }

    public static ClientboundSetPlayerTeamPacket add(String name, Parameters parameters, List<String> players) { return new ClientboundSetPlayerTeamPacket(name, Method.ADD, Optional.of(parameters), players); }

    public static ClientboundSetPlayerTeamPacket remove(String name) { return new ClientboundSetPlayerTeamPacket(name, Method.REMOVE, Optional.empty(), List.of()); }

    public static ClientboundSetPlayerTeamPacket change(String name, Parameters parameters) { return new ClientboundSetPlayerTeamPacket(name, Method.CHANGE, Optional.of(parameters), List.of()); }

    public static ClientboundSetPlayerTeamPacket join(String name, List<String> players) { return new ClientboundSetPlayerTeamPacket(name, Method.JOIN, Optional.empty(), players); }

    public static ClientboundSetPlayerTeamPacket leave(String name, List<String> players) { return new ClientboundSetPlayerTeamPacket(name, Method.LEAVE, Optional.empty(), players); }

    @Override
    public PacketType<ClientboundSetPlayerTeamPacket> type() { return PacketTypes.Clientbound.SET_PLAYER_TEAM; }

    @Override
    public PacketStruct fields() {
        return PacketStruct.of().with("name", name).with("method", method.ordinal()).with("parameters", parameters.map(p -> PacketStruct.of()
                        .with("display_name", p.displayName()).with("options", p.options()).with("nametag_visibility", p.nametagVisibility())
                        .with("collision_rule", p.collisionRule()).with("color", p.color()).with("player_prefix", p.playerPrefix()).with("player_suffix", p.playerSuffix())))
                .with("players", method.hasPlayers() ? Optional.of(players) : Optional.empty());
    }

    @SuppressWarnings("unchecked")
    public static ClientboundSetPlayerTeamPacket of(PacketStruct f) {
        Optional<Parameters> p = ((Optional<?>) f.get("parameters")).map(o -> {
            PacketStruct s = (PacketStruct) o;
            return new Parameters((Text) s.get("display_name"), (Integer) s.get("options"), (String) s.get("nametag_visibility"), (String) s.get("collision_rule"),
                    (String) s.get("color"), (Text) s.get("player_prefix"), (Text) s.get("player_suffix"));
        });
        return new ClientboundSetPlayerTeamPacket((String) f.get("name"), ScoreFormats.method(Method.values(), (Integer) f.get("method")), p,
                ((Optional<List<String>>) f.get("players")).orElse(List.of()));
    }
}
