package io.papermc.paper.commands;

import java.util.function.Consumer;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.command.ServerCommandSender;
import org.domi.furnace.compat.paper.Compat;

/**
 * Paper FeedbackForwardingSender — 명령 결과 글을 받은 곳(feedback)으로 넘기는 발신자. 권한은 콘솔과 같고(연산자) 이름은 고정이다.
 * Furnace 쪽 발신자({@link #furnaceHandle})로 명령을 돌리면 결과 글이 그대로 feedback 으로 온다.
 */
public final class FeedbackForwardingSender extends ServerCommandSender {

    private final Consumer<? super Component> feedback;
    private final CraftServer server;
    private final org.domi.furnace.api.command.RemoteConsoleSender handle;

    public FeedbackForwardingSender(final Consumer<? super Component> feedback, final CraftServer server) {
        this.server = server;
        this.feedback = feedback;
        // 서버는 RemoteConsoleSender 꼴 발신자의 명령을 "권한 4, 이름은 발신자 이름, 결과 글은 발신자로" 소스로 돌린다. 그 밖(권한·연산자)은 콘솔과 같다.
        final var console = Compat.furnace().console();
        this.handle = (org.domi.furnace.api.command.RemoteConsoleSender) java.lang.reflect.Proxy.newProxyInstance(
                org.domi.furnace.api.command.RemoteConsoleSender.class.getClassLoader(),
                new Class<?>[] {org.domi.furnace.api.command.RemoteConsoleSender.class},
                (proxy, method, args) -> {
                    if (method.getName().equals("name") && method.getParameterCount() == 0) return getName();
                    if (method.getName().equals("sendMessage") && method.getParameterCount() == 1
                            && method.getParameterTypes()[0] == org.domi.furnace.api.text.Text.class) {
                        feedback.accept(org.domi.furnace.compat.paper.AdventureBridge.component((org.domi.furnace.api.text.Text) args[0]));
                        return null;
                    }
                    try {
                        return method.invoke(console, args);
                    } catch (java.lang.reflect.InvocationTargetException e) {
                        throw e.getCause();
                    }
                });
    }

    /** 이 발신자로 Furnace 명령을 돌릴 때 쓰는 Furnace 쪽 발신자. */
    public org.domi.furnace.api.command.RemoteConsoleSender furnaceHandle() { return handle; }

    @Override
    public void sendMessage(final String message) { this.sendMessage(LegacyComponentSerializer.legacySection().deserialize(message)); }

    @Override
    public void sendMessage(final String... messages) {
        for (final String message : messages) this.sendMessage(message);
    }

    @Override
    public void sendMessage(final Component message) { this.feedback.accept(message); }

    @Override
    public String getName() { return "FeedbackForwardingSender"; }

    @Override
    public Component name() { return Component.text(this.getName()); }

    @Override
    public boolean isOp() { return true; }

    @Override
    public void setOp(final boolean value) { throw new UnsupportedOperationException("Cannot change operator status of " + this.getClass().getName()); }

    @Override
    public boolean isPermissionSet(String name) { return Compat.furnace().console().isPermissionSet(name); }

    @Override
    public boolean hasPermission(String name) { return Compat.furnace().console().hasPermission(name); }
}
