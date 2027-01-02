// 바닐라 LastSeenMessages — 메시지가 서명 범위에 포함하는 "마지막으로 본" 서명들(최대 20).
package org.domi.furnace.server.chat;

import io.netty.buffer.ByteBuf;
import java.security.Signature;
import java.security.SignatureException;
import java.util.BitSet;
import java.util.List;
import org.domi.furnace.server.net.io.Types;
import org.domi.furnace.server.VanillaPort;

@VanillaPort("net.minecraft.network.chat.LastSeenMessages")
public record LastSeenMessages(List<MessageSignature> entries) {

    public static final LastSeenMessages EMPTY = new LastSeenMessages(List.of());
    public static final int LAST_SEEN_MESSAGES_MAX_LENGTH = 20;

    public void updateSignature(Signature out) throws SignatureException {
        out.update(Bytes.ofInt(entries.size()));
        for (MessageSignature s : entries) out.update(s.bytes());
    }

    public void writePacked(ByteBuf buf, MessageSignatureCache cache) {
        Types.writeVarInt(buf, entries.size());
        for (MessageSignature s : entries) s.pack(cache).write(buf);
    }

    /** 바닐라 computeChecksum: 서명들의 해시를 접은 1바이트(0 은 "검사 안 함"이라 1 로 바꾼다). */
    public byte computeChecksum() {
        int i = 1;
        for (MessageSignature s : entries) i = 31 * i + s.checksum();
        byte b = (byte) i;
        return b == 0 ? 1 : b;
    }

    /** 클라이언트가 보내는 갱신: 창을 앞으로 민 개수, 20비트 확인 비트셋, 확인한 서명들의 검사값(0 이면 검사 안 함). */
    public record Update(int offset, BitSet acknowledged, byte checksum) {
        public boolean verifyChecksum(LastSeenMessages seen) { return checksum == 0 || checksum == seen.computeChecksum(); }

        public static Update read(ByteBuf buf) {
            int offset = Types.readVarInt(buf);
            byte[] bits = new byte[3]; // FixedBitSet(20) = ceil(20/8)
            buf.readBytes(bits);
            return new Update(offset, BitSet.valueOf(bits), buf.readByte());
        }
    }
}
