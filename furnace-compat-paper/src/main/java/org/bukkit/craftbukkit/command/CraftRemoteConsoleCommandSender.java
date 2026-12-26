package org.bukkit.craftbukkit.command;

import org.bukkit.command.RemoteConsoleCommandSender;
import org.domi.furnace.compat.paper.Compat;

/** RCON 발신자(Furnace {@link org.domi.furnace.api.command.RemoteConsoleSender}) 위의 Bukkit 발신자(Paper 와 같은 이름 — T-264). */
public class CraftRemoteConsoleCommandSender extends ServerCommandSender implements RemoteConsoleCommandSender {

    private final org.domi.furnace.api.command.RemoteConsoleSender handle;

    /** Paper: NMS RCON 출력 받는 곳 위의 발신자(Furnace 발신자가 없으면 메시지는 이 객체로 간다). */
    private final net.minecraft.server.rcon.RconConsoleSource listener;

    public CraftRemoteConsoleCommandSender(org.domi.furnace.api.command.RemoteConsoleSender handle) { this.handle = handle; this.listener = null; }

    /** Paper 생성자: 바닐라 RconConsoleSource 로 만든다. */
    public CraftRemoteConsoleCommandSender(net.minecraft.server.rcon.RconConsoleSource listener) { this.handle = null; this.listener = listener; }

    /** Paper getListener. */
    public net.minecraft.server.rcon.RconConsoleSource getListener() { return listener; }

    /** Furnace 발신자(호환 계층이 명령을 넘길 때 쓴다). */
    public org.domi.furnace.api.command.RemoteConsoleSender furnaceHandle() { return handle; }

    @Override
    public void sendMessage(String message) {
        if (handle == null) listener.sendSystemMessage(net.minecraft.network.chat.Component.literal(message + "\n"));   // Paper: 줄바꿈을 붙여 보낸다
        else handle.sendMessage(Compat.message(message));
    }

    @Override
    public void sendMessage(String... messages) {
        for (String m : messages) sendMessage(m);
    }

    @Override
    public String getName() { return handle == null ? "Rcon" : handle.name(); }

    @Override
    public boolean isOp() { return handle == null || handle.isOp(); }

    @Override
    public void setOp(boolean value) { throw new UnsupportedOperationException("the operator status of this sender cannot be changed"); }

    @Override
    public boolean isPermissionSet(String name) { return attachedValue(name) != null || handle == null || handle.isPermissionSet(name); }

    @Override
    public boolean hasPermission(String name) {
        Boolean attached = attachedValue(name);
        return attached != null ? attached : handle == null || handle.hasPermission(name);
    }

    @Override
    public boolean equals(Object o) { return o instanceof CraftRemoteConsoleCommandSender s && s.handle == handle && s.listener == listener; }

    @Override
    public int hashCode() { return System.identityHashCode(handle != null ? handle : listener); }

    /** RCON 연결의 주소. Furnace 발신자가 주소를 넘기지 않으면 루프백이다. */
    @Override
    public java.net.SocketAddress getAddress() {
        return listener != null ? listener.rconSocketAddress() : new java.net.InetSocketAddress(java.net.InetAddress.getLoopbackAddress(), 0);
    }
}
