package net.minecraft.network.protocol;

/** 묶음 패킷 처리 정보 shim(Mojang 이름, N3 1단계). 묶음을 안 쓰는 프로토콜은 {@link #EMPTY}. */
interface BundlerInfo {

    int BUNDLE_SIZE_LIMIT = 4096;

    /** 바닐라 {@code BundlerInfo.EMPTY} 와 같은 자리: 묶음이 없는 프로토콜. */
    BundlerInfo EMPTY = new None();

    /** 묶음 패킷이면 풀어서 넘긴다. Paper 처럼 추상이다(2026-12-23). */
    void unbundlePacket(Packet<?> packet, java.util.function.Consumer<Packet<?>> output);

    /** 묶음 구분 패킷이면 모으개를 준다, 아니면 null. */
    BundlerInfo.Bundler startPacketBundling(Packet<?> delimiter);

    interface Bundler {
        Packet<?> addPacket(Packet<?> packet);
    }

    /** 이름 있는 클래스 — 익명이면 {@code $1} 이 Paper 의 {@code $1} 과 겹쳐 그 몸통을 옮기지 못한다. */
    final class None implements BundlerInfo {
        @Override
        public void unbundlePacket(Packet<?> packet, java.util.function.Consumer<Packet<?>> output) { output.accept(packet); }

        @Override
        public BundlerInfo.Bundler startPacketBundling(Packet<?> delimiter) { return null; }
    }
}
