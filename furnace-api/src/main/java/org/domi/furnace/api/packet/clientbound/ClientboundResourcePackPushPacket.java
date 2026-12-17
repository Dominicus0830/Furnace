// 리소스 팩 내려받게 하기. id 로 팩을 구분하고, hash 는 SHA-1 소문자 16진수 40자(비워도 된다), prompt 는 클라이언트 확인창 문구.
package org.domi.furnace.api.packet.clientbound;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.FieldBacked;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;
import org.domi.furnace.api.text.Text;

public record ClientboundResourcePackPushPacket(UUID id, String url, String hash, boolean required, Optional<Text> prompt) implements ClientboundPacket, FieldBacked {

    public ClientboundResourcePackPushPacket {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(url, "url");
        Objects.requireNonNull(hash, "hash");
        Objects.requireNonNull(prompt, "prompt");
    }

    @Override
    public PacketType<ClientboundResourcePackPushPacket> type() { return PacketTypes.Clientbound.RESOURCE_PACK_PUSH; }

    @Override
    public PacketStruct fields() { return PacketStruct.of().with("id", id).with("url", url).with("hash", hash).with("required", required).with("prompt", prompt); }

    public static ClientboundResourcePackPushPacket of(PacketStruct f) {
        return new ClientboundResourcePackPushPacket((UUID) f.get("id"), (String) f.get("url"), (String) f.get("hash"), (Boolean) f.get("required"),
                ((Optional<?>) f.get("prompt")).map(o -> (Text) o));
    }
}
