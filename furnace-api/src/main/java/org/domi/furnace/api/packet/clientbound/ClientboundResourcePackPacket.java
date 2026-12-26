// 리소스 팩 내려받게 하기(1.20.1 은 팩이 하나뿐이고 새로 보내면 바뀐다). hash 는 SHA-1 16진수 40자까지(비워도 된다), prompt 는 클라이언트 확인창 문구.
package org.domi.furnace.api.packet.clientbound;

import java.util.Objects;
import java.util.Optional;
import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.FieldBacked;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;
import org.domi.furnace.api.text.Text;

public record ClientboundResourcePackPacket(String url, String hash, boolean required, Optional<Text> prompt) implements ClientboundPacket, FieldBacked {

    public ClientboundResourcePackPacket {
        Objects.requireNonNull(url, "url");
        Objects.requireNonNull(hash, "hash");
        Objects.requireNonNull(prompt, "prompt");
        if (hash.length() > 40) throw new IllegalArgumentException("the hash can be at most 40 characters: " + hash.length());
    }

    @Override
    public PacketType<ClientboundResourcePackPacket> type() { return PacketTypes.Clientbound.RESOURCE_PACK; }

    @Override
    public PacketStruct fields() { return PacketStruct.of().with("url", url).with("hash", hash).with("required", required).with("prompt", prompt); }

    public static ClientboundResourcePackPacket of(PacketStruct f) {
        return new ClientboundResourcePackPacket((String) f.get("url"), (String) f.get("hash"), (Boolean) f.get("required"), ((Optional<?>) f.get("prompt")).map(o -> (Text) o));
    }
}
