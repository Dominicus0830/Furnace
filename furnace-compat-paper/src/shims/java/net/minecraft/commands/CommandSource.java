package net.minecraft.commands;

import net.minecraft.network.chat.Component;

/** 명령 출력 대상(Mojang 이름 shim) — 바닐라 1.21.1 과 같은 네 추상 메서드와 {@code alwaysAccepts}. {@code NULL} 상수와 {@code CommandSourceStack} 연결은 두지 않았다. */
interface CommandSource {

    default boolean alwaysAccepts() { return false; }

    /** Paper getBukkitSender(Paper 는 추상 — 엔티티 shim 은 따로 적지 않으므로 여기서 Paper 의 {@code Entity} 몸통과 같은 답을 준다). */
    default org.bukkit.command.CommandSender getBukkitSender(net.minecraft.commands.CommandSourceStack source) {
        if ((Object) this instanceof net.minecraft.world.entity.Entity entity) return entity.getBukkitEntity();
        throw new org.domi.furnace.compat.nms.UnsupportedNmsCall("CommandSource#getBukkitSender", "this command source has no Bukkit sender");
    }
}
