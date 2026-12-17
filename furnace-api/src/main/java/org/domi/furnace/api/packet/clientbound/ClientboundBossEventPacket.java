// 보스바 보이기·지우기·바꾸기. id 로 막대 하나를 가리키고, operation 이 할 일을 정한다(바닐라 Operation 6종).
// 서버가 플레이어에게 보이는 보스바(BossBar)도 이 패킷으로 나간다 — 직접 보내면 서버가 모르는 막대가 된다.
package org.domi.furnace.api.packet.clientbound;

import java.util.Objects;
import java.util.UUID;
import org.domi.furnace.api.bossbar.BossBar;
import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.FieldBacked;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;
import org.domi.furnace.api.text.Text;

public record ClientboundBossEventPacket(UUID id, Operation operation) implements ClientboundPacket, FieldBacked {

    public ClientboundBossEventPacket {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(operation, "operation");
    }

    /** 바닐라 Operation. 필드 이름은 범용 코덱의 operation {type, …} 과 같다. */
    public sealed interface Operation {}

    /** 새 막대(진행도 0~1). */
    public record Add(Text name, float progress, BossBar.Color color, BossBar.Overlay overlay, boolean darkenScreen, boolean playMusic, boolean createWorldFog)
            implements Operation {
        public Add {
            Objects.requireNonNull(name, "name");
            Objects.requireNonNull(color, "color");
            Objects.requireNonNull(overlay, "overlay");
        }
    }

    public record Remove() implements Operation {}

    public record UpdateProgress(float progress) implements Operation {}

    public record UpdateName(Text name) implements Operation {
        public UpdateName { Objects.requireNonNull(name, "name"); }
    }

    public record UpdateStyle(BossBar.Color color, BossBar.Overlay overlay) implements Operation {
        public UpdateStyle {
            Objects.requireNonNull(color, "color");
            Objects.requireNonNull(overlay, "overlay");
        }
    }

    public record UpdateProperties(boolean darkenScreen, boolean playMusic, boolean createWorldFog) implements Operation {}

    @Override
    public PacketType<ClientboundBossEventPacket> type() { return PacketTypes.Clientbound.BOSS_EVENT; }

    @Override
    public PacketStruct fields() {
        PacketStruct op = switch (operation) {
            case Add a -> props(PacketStruct.of().with("type", "ADD").with("name", a.name()).with("progress", a.progress())
                    .with("color", a.color().name()).with("overlay", a.overlay().name()), a.darkenScreen(), a.playMusic(), a.createWorldFog());
            case Remove r -> PacketStruct.of().with("type", "REMOVE");
            case UpdateProgress u -> PacketStruct.of().with("type", "UPDATE_PROGRESS").with("progress", u.progress());
            case UpdateName u -> PacketStruct.of().with("type", "UPDATE_NAME").with("name", u.name());
            case UpdateStyle u -> PacketStruct.of().with("type", "UPDATE_STYLE").with("color", u.color().name()).with("overlay", u.overlay().name());
            case UpdateProperties u -> props(PacketStruct.of().with("type", "UPDATE_PROPERTIES"), u.darkenScreen(), u.playMusic(), u.createWorldFog());
        };
        return PacketStruct.of().with("id", id).with("operation", op);
    }

    private static PacketStruct props(PacketStruct s, boolean darken, boolean music, boolean fog) {
        return s.with("darken_screen", darken).with("play_music", music).with("create_world_fog", fog);
    }

    public static ClientboundBossEventPacket of(PacketStruct f) {
        PacketStruct s = (PacketStruct) f.get("operation");
        Operation op = switch ((String) s.get("type")) {
            case "ADD" -> new Add((Text) s.get("name"), (Float) s.get("progress"), color(s), overlay(s),
                    (Boolean) s.get("darken_screen"), (Boolean) s.get("play_music"), (Boolean) s.get("create_world_fog"));
            case "REMOVE" -> new Remove();
            case "UPDATE_PROGRESS" -> new UpdateProgress((Float) s.get("progress"));
            case "UPDATE_NAME" -> new UpdateName((Text) s.get("name"));
            case "UPDATE_STYLE" -> new UpdateStyle(color(s), overlay(s));
            case "UPDATE_PROPERTIES" -> new UpdateProperties((Boolean) s.get("darken_screen"), (Boolean) s.get("play_music"), (Boolean) s.get("create_world_fog"));
            default -> throw new IllegalArgumentException("unknown boss bar operation: " + s.get("type"));
        };
        return new ClientboundBossEventPacket((UUID) f.get("id"), op);
    }

    private static BossBar.Color color(PacketStruct s) { return BossBar.Color.valueOf((String) s.get("color")); }

    private static BossBar.Overlay overlay(PacketStruct s) { return BossBar.Overlay.valueOf((String) s.get("overlay")); }
}
