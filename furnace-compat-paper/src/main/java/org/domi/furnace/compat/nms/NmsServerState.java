package org.domi.furnace.compat.nms;

import net.minecraft.server.MinecraftServer;
import org.bukkit.craftbukkit.CraftServer;
import org.domi.furnace.api.internal.Internals;

/**
 * 필드 리다이렉트 대상(명세 {@code =>} 줄 — 서버 영역): {@code MinecraftServer} 의 설정성 필드를 서버 값으로 보여 준다.
 * 바닐라는 이 값들을 시작할 때 {@code server.properties} 에서 읽어 필드에 넣는다 — 같은 파일 사본({@link Internals#serverProperties})에서 같은 규칙으로 읽는다.
 */
public final class NmsServerState {

    private NmsServerState() {}

    /** {@code MinecraftServer.playerIdleTimeout}: 서버의 잠수 제한(분). */
    public static int playerIdleTimeout(MinecraftServer self) { return CraftServer.INSTANCE.getIdleTimeout(); }

    public static void playerIdleTimeout(MinecraftServer self, int minutes) { CraftServer.INSTANCE.setIdleTimeout(minutes); }

    /** {@code MinecraftServer.motd}: 서버 접속 목록 소개글(Paper 는 글 객체). */
    public static net.kyori.adventure.text.Component motd(MinecraftServer self) { return CraftServer.INSTANCE.motd(); }

    /** {@code MinecraftServer.localIp}: {@code server-ip}(바닐라 {@code DedicatedServerProperties#serverIp}, 기본 빈 글). */
    public static String localIp(MinecraftServer self) { return Internals.get().serverProperties().getProperty("server-ip", ""); }

    /** {@code MinecraftServer.preventProxyConnections}: {@code prevent-proxy-connections}(기본 false). */
    public static boolean preventProxyConnections(MinecraftServer self) {
        return Boolean.parseBoolean(Internals.get().serverProperties().getProperty("prevent-proxy-connections", "false"));
    }

    private static volatile net.minecraft.server.Services services;

    /**
     * {@code MinecraftServer.services}: 세션 서비스·Mojang 공개키·프로필 저장소·사용자 캐시 묶음({@link NmsServices#create}). 처음 읽을 때 만든다
     * (얇은 껍데기에서는 레코드 생성자가 던진다). authlib 형식은 {@link NmsServices} 안에만 있어 이 클래스는 authlib 없이 링크된다.
     */
    public static net.minecraft.server.Services services(MinecraftServer self) {
        var s = services;
        if (s != null) return s;
        synchronized (NmsServerState.class) {
            if (services == null) {
                services = NmsServices.create(self);
            }
            return services;
        }
    }
}
