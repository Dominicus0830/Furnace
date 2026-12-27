// 바닐라 SignedMessageChain — 세션별 고리 index 를 이어 가며 서명을 검증한다. 실패 사유는 번역 글이고, 끊어야 하는 것과 알림만 띄우는 것이 갈린다.
package org.domi.furnace.server.chat;

import java.time.Instant;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import org.domi.furnace.api.text.Text;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.domi.furnace.server.VanillaPort;

@VanillaPort("net.minecraft.network.chat.SignedMessageChain")
public final class SignedMessageChain {

    private static final Logger log = LoggerFactory.getLogger(SignedMessageChain.class);

    public static final class DecodeException extends Exception {
        private final Text component;
        private final boolean disconnect;

        public DecodeException(Text component, boolean disconnect) {
            super(component.getString(), null, false, false);
            this.component = component;
            this.disconnect = disconnect;
        }

        public Text component() { return component; }

        /** 참이면 그 글로 접속을 끊고, 아니면 빨간 글로 알리기만 한다. */
        public boolean shouldDisconnect() { return disconnect; }
    }

    public interface Decoder {
        PlayerChatMessage unpack(MessageSignature signature, SignedMessageBody body) throws DecodeException;

        /** 세션이 없을 때: secure chat 강제면 거부, 아니면 서명 없는 메시지. */
        static Decoder unsigned(UUID sender, BooleanSupplier enforcesSecureChat) {
            return (signature, body) -> {
                if (enforcesSecureChat.getAsBoolean()) throw new DecodeException(Text.translatable("chat.disabled.missingProfileKey"), false);
                return PlayerChatMessage.unsigned(sender, body.content());
            };
        }
    }

    private SignedMessageLink nextLink;

    public SignedMessageChain(UUID profileId, UUID sessionId) { this.nextLink = SignedMessageLink.root(profileId, sessionId); }

    /** 다음 고리. 검증에 실패해도 고리는 나아간다(바닐라 advanceLink). */
    private SignedMessageLink advanceLink() {
        SignedMessageLink link = nextLink;
        if (link != null) nextLink = link.advance();
        return link;
    }

    public Decoder decoder(ProfilePublicKey key) {
        SignatureValidator validator = key.createSignatureValidator();
        return (signature, body) -> {
            SignedMessageLink link = advanceLink();
            if (link == null) throw new DecodeException(Text.translatable("chat.disabled.chain_broken"), false);
            if (key.data().hasExpired()) throw new DecodeException(Text.translatable("chat.disabled.expiredProfileKey"), false);
            PlayerChatMessage msg = new PlayerChatMessage(link, signature, body, null, false);
            if (!msg.verify(validator)) throw new DecodeException(Text.translatable("multiplayer.disconnect.unsigned_chat"), true);
            if (msg.hasExpiredServer(Instant.now())) {
                log.warn("Received expired chat: '{}'. Is the client/server system time unsynchronized?", body.content());
            }
            return msg;
        };
    }
}
