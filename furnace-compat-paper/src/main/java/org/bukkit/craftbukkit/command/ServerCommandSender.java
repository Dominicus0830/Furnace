package org.bukkit.craftbukkit.command;

import org.bukkit.Server;
import org.bukkit.command.CommandSender;

/** Paper 와 같은 자리의 발신자 공통 상위(콘솔·RCON·그 밖 Furnace 발신자 — T-264). */
public abstract class ServerCommandSender implements CommandSender {

    protected ServerCommandSender() {}

    @Override
    public Server getServer() { return org.bukkit.Bukkit.getServer(); }

    /** Paper: 표시 이름(name())·권한 검사 포인터. */
    private net.kyori.adventure.pointer.Pointers adventure$pointers;

    @Override
    public net.kyori.adventure.pointer.Pointers pointers() {
        if (adventure$pointers == null) {
            adventure$pointers = net.kyori.adventure.pointer.Pointers.builder()
                    .withDynamic(net.kyori.adventure.identity.Identity.DISPLAY_NAME, this::name)
                    .withStatic(net.kyori.adventure.permission.PermissionChecker.POINTER, this::permissionValue)
                    .build();
        }
        return adventure$pointers;
    }
}
