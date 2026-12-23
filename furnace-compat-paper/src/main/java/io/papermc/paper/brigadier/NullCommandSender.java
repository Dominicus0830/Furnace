package io.papermc.paper.brigadier;

import java.util.Set;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Server;
import org.bukkit.command.CommandSender;
import org.bukkit.permissions.Permission;
import org.bukkit.permissions.PermissionAttachment;
import org.bukkit.permissions.PermissionAttachmentInfo;
import org.bukkit.plugin.Plugin;

/** Paper 의 빈 명령자({@code CommandSource.NULL} 의 보낸이): 이름 없음, 메시지는 버림, 권한은 모두 있음. */
public final class NullCommandSender implements CommandSender {

    public static final CommandSender INSTANCE = new NullCommandSender();

    private final CommandSender.Spigot spigot = new CommandSender.Spigot();

    private NullCommandSender() {}

    @Override
    public void sendMessage(String message) {}

    @Override
    public void sendMessage(String... messages) {}

    @Override
    public void sendMessage(UUID sender, String message) {}

    @Override
    public void sendMessage(UUID sender, String... messages) {}

    @Override
    public Server getServer() {
        Server server = Bukkit.getServer();
        if (server == null) throw new UnsupportedOperationException("The server has not been created yet, you cannot access it at this time from the 'null' CommandSender");
        return server;
    }

    @Override
    public String getName() { return ""; }

    @Override
    public CommandSender.Spigot spigot() { return spigot; }

    @Override
    public Component name() { return Component.empty(); }

    @Override
    public boolean isPermissionSet(String name) { return false; }

    @Override
    public boolean isPermissionSet(Permission permission) { return false; }

    @Override
    public boolean hasPermission(String name) { return true; }

    @Override
    public boolean hasPermission(Permission permission) { return true; }

    @Override
    public PermissionAttachment addAttachment(Plugin plugin, String name, boolean value) { throw attachment(); }

    @Override
    public PermissionAttachment addAttachment(Plugin plugin) { throw attachment(); }

    @Override
    public PermissionAttachment addAttachment(Plugin plugin, String name, boolean value, int ticks) { throw attachment(); }

    @Override
    public PermissionAttachment addAttachment(Plugin plugin, int ticks) { throw attachment(); }

    @Override
    public void removeAttachment(PermissionAttachment attachment) { throw attachment(); }

    @Override
    public void recalculatePermissions() {}

    @Override
    public Set<PermissionAttachmentInfo> getEffectivePermissions() {
        throw new UnsupportedOperationException("Cannot remove attachments from the 'null' CommandSender");
    }

    @Override
    public boolean isOp() { return true; }

    @Override
    public void setOp(boolean value) {}

    private static UnsupportedOperationException attachment() {
        return new UnsupportedOperationException("Cannot add attachments to the 'null' CommandSender");
    }
}
