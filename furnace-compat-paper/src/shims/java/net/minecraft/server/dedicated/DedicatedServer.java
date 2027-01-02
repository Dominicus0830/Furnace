package net.minecraft.server.dedicated;

import net.minecraft.server.MinecraftServer;

/** 전용 서버 shim(Mojang 이름). 서버마다가 아니라 지금 떠 있는 Furnace 서버를 늘 다시 묻는 상태 없는 객체라 하나뿐이다. */
class DedicatedServer {

    /** 호환 모듈 전용. */
    public static final DedicatedServer INSTANCE = new DedicatedServer();

    private DedicatedServer() {}

    public boolean isDedicatedServer() { return true; }

    /** Paper: 플러그인 폴더(Bukkit 의 것과 같다). */
    public java.io.File getPluginsFolder() { return org.bukkit.craftbukkit.CraftServer.INSTANCE.getPluginsFolder(); }

    /** 창(GUI)은 띄우지 않는다. */
    public boolean hasGui() { return false; }

    /** 바닐라 전용 서버와 같다: 콘솔 명령 결과를 관리자에게도 알린다. */
    @Override
    public boolean shouldInformAdmins() { return true; }

    /** 바닐라: server.properties sync-chunk-writes(지역 파일을 쓸 때마다 디스크에 내리는가). */
    public boolean forceSynchronousWrites() { return org.domi.furnace.compat.nms.NmsChunks.bridge().syncChunkWrites(); }

    /** 바닐라: server.properties 의 debug(기본 false). */
    @Override
    public boolean isDebugging() {
        return Boolean.parseBoolean(org.domi.furnace.compat.CompatInternals.get().serverProperties().getProperty("debug", "false"));
    }

    /** 바닐라 1.21.9: 허용 목록 사용은 server.properties 의 white-list 값 그 자체다. */
    @Override
    public boolean isUsingWhitelist() { return org.bukkit.craftbukkit.CraftServer.INSTANCE.hasWhitelist(); }

    /** Paper: WhitelistToggleEvent 를 내고(결과는 안 본다) 켜고 끈 뒤 저장한다 — Bukkit setWhitelist 와 같은 길. */
    @Override
    public void setUsingWhitelist(boolean value) { org.bukkit.craftbukkit.CraftServer.INSTANCE.setWhitelist(value); }

    /** 바닐라: 잠수 시간을 바꾸고 server.properties 에 저장한다 — Furnace 서버가 한 번에 한다(위와 같은 까닭으로 Paper 몸통을 막는다). */
    @Override
    public void setPlayerIdleTimeout(int minutes) { super.setPlayerIdleTimeout(minutes); }

    /** Paper 처럼 반환형이 전용 서버 목록이다(공변). */
    @Override
    public DedicatedPlayerList getPlayerList() { return DedicatedPlayerList.INSTANCE; }

    /** 바닐라 handleConsoleInput: 콘솔에 친 명령처럼 주 스레드(전역)에 줄 세워 돌린다. */
    public void handleConsoleInput(String command, net.minecraft.commands.CommandSourceStack source) {
        var sender = source.getBukkitSender();
        execute(() -> org.bukkit.craftbukkit.CraftServer.INSTANCE.dispatchCommand(sender, command));
    }

    /** 바닐라: 틱 시간 기록을 구독한 클라이언트가 없으면 거짓 — Furnace 는 그 구독을 받지 않는다. */
    public boolean isTickTimeLoggingEnabled() { return false; }
}
