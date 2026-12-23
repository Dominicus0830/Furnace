package net.minecraft.network;

/** 패킷 처리자 shim(Mojang 이름, H7c). 이 서버에서 플러그인이 처리자를 만들거나 끼우는 것은 지원하지 않는다(Netty 파이프라인은 등급 C). */
interface PacketListener {

    /** 바닐라: 연결이 아직 메시지를 받는가. */
    default boolean isAcceptingMessages() { return true; }

    /** 바닐라: 이 패킷을 지금 처리할지. */
    default boolean shouldHandleMessage(net.minecraft.network.protocol.Packet<?> packet) { return isAcceptingMessages(); }

    /** 바닐라·Paper: 처리 중 예외는 {@code ReportedException} 으로 감싸 던진다. */
    default void onPacketError(net.minecraft.network.protocol.Packet packet, Exception exception) {
        if (exception instanceof net.minecraft.ReportedException reported) throw reported;
        throw new net.minecraft.ReportedException(net.minecraft.CrashReport.forThrowable(exception, "Main thread packet handler"));
    }
}
