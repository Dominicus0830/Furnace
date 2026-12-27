package org.bukkit.craftbukkit.entity;

import org.domi.furnace.api.entity.VehicleState;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.compat.paper.AdventureBridge;
import org.domi.furnace.compat.paper.Compat;
import org.domi.furnace.compat.paper.EntityStates;

/**
 * COMMAND_BLOCK_MINECART 의 감싸개(Paper CraftMinecartCommand). 명령·이름·출력·성공 횟수는 서버 수레의 BaseCommandBlock 을 읽고 쓴다.
 * 수레는 운영자이고(isOp 참), 권한은 Bukkit PermissibleBase 규칙(설정 없으면 권한 기본값을 운영자로 판정)을 따른다.
 */
public class CraftMinecartCommand extends org.bukkit.craftbukkit.entity.CraftMinecart implements org.bukkit.entity.minecart.CommandMinecart, io.papermc.paper.commands.PaperCommandBlockHolder {

    private static final Class<VehicleState> V = VehicleState.class;
    private static final Text AT = Text.text("@");

    private volatile org.bukkit.permissions.PermissibleBase perm;

    public CraftMinecartCommand(org.domi.furnace.api.entity.Entity handle) { super(handle); }

    /** Paper {@code CraftMinecartCommand(server, entity)}. */
    public CraftMinecartCommand(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.vehicle.MinecartCommandBlock entity) { super(server, entity); }

    private Text nameText() { return EntityStates.read(furnaceHandle(), V, VehicleState::minecartCommandName, AT, "CommandMinecart#getName"); }

    @Override
    public String getCommand() { return EntityStates.read(furnaceHandle(), V, VehicleState::minecartCommand, "", "CommandMinecart#getCommand"); }

    @Override
    public void setCommand(String command) {
        String c = command != null ? command : "";
        EntityStates.write(furnaceHandle(), V, s -> s.setMinecartCommand(c), "CommandMinecart#setCommand");
    }

    /** Paper: CraftChatMessage.fromStringOrNull — null·빈 문자열이면 이름을 뗀다("@"). */
    @Override
    public void setName(String name) {
        Text t = name == null || name.isEmpty() ? null : Compat.text(name);
        EntityStates.write(furnaceHandle(), V, s -> s.setMinecartCommandName(t), "CommandMinecart#setName");
    }

    /** Paper: 엔티티 이름이 아니라 명령 블록 이름("@" 또는 지정 이름). */
    @Override
    public String getName() { return Compat.legacy(nameText()); }

    @Override
    public net.kyori.adventure.text.Component name() { return AdventureBridge.component(nameText()); }

    @Override
    public net.kyori.adventure.text.Component lastOutput() {
        return AdventureBridge.component(EntityStates.read(furnaceHandle(), V, VehicleState::minecartLastOutput, Text.empty(), "CommandMinecart#lastOutput"));
    }

    /** Paper: 출력을 바꾸고 onUpdated 로 명령·출력 칸 데이터를 맞춘다. */
    @Override
    public void lastOutput(net.kyori.adventure.text.Component lastOutput) {
        Text t = lastOutput == null ? null : AdventureBridge.text(lastOutput);
        EntityStates.write(furnaceHandle(), V, s -> s.setMinecartLastOutput(t), "CommandMinecart#lastOutput");
    }

    @Override
    public int getSuccessCount() { return EntityStates.read(furnaceHandle(), V, VehicleState::minecartSuccessCount, 0, "CommandMinecart#getSuccessCount"); }

    @Override
    public void setSuccessCount(int successCount) { EntityStates.write(furnaceHandle(), V, s -> s.setMinecartSuccessCount(successCount), "CommandMinecart#setSuccessCount"); }

    // ---- CommandSender / Permissible(Paper CraftMinecartCommand): 메시지는 버리고, 운영자이며, 권한은 PermissibleBase 로

    @Override
    public void sendMessage(String message) {}

    @Override
    public void sendMessage(String... messages) {}

    @Override
    public boolean isOp() { return true; }

    @Override
    public void setOp(boolean value) { throw new UnsupportedOperationException("Cannot change operator status of a minecart"); }

    private org.bukkit.permissions.PermissibleBase perm() {
        org.bukkit.permissions.PermissibleBase p = perm;
        if (p == null) {
            synchronized (this) {
                if ((p = perm) == null) perm = p = new org.bukkit.permissions.PermissibleBase(this);
            }
        }
        return p;
    }

    @Override
    public boolean isPermissionSet(String name) { return perm().isPermissionSet(name); }

    @Override
    public boolean isPermissionSet(org.bukkit.permissions.Permission perm) { return perm().isPermissionSet(perm); }

    @Override
    public boolean hasPermission(String name) { return perm().hasPermission(name); }

    @Override
    public boolean hasPermission(org.bukkit.permissions.Permission perm) { return perm().hasPermission(perm); }

    @Override
    public org.bukkit.permissions.PermissionAttachment addAttachment(org.bukkit.plugin.Plugin plugin, String name, boolean value) { return perm().addAttachment(plugin, name, value); }

    @Override
    public org.bukkit.permissions.PermissionAttachment addAttachment(org.bukkit.plugin.Plugin plugin) { return perm().addAttachment(plugin); }

    @Override
    public org.bukkit.permissions.PermissionAttachment addAttachment(org.bukkit.plugin.Plugin plugin, String name, boolean value, int ticks) { return perm().addAttachment(plugin, name, value, ticks); }

    @Override
    public org.bukkit.permissions.PermissionAttachment addAttachment(org.bukkit.plugin.Plugin plugin, int ticks) { return perm().addAttachment(plugin, ticks); }

    @Override
    public void removeAttachment(org.bukkit.permissions.PermissionAttachment attachment) { perm().removeAttachment(attachment); }

    @Override
    public void recalculatePermissions() { perm().recalculatePermissions(); }

    @Override
    public java.util.Set<org.bukkit.permissions.PermissionAttachmentInfo> getEffectivePermissions() { return perm().getEffectivePermissions(); }
}
