package com.destroystokyo.paper.console;

import org.bukkit.craftbukkit.command.CraftConsoleCommandSender;

/** 플러그인이 받는 서버 콘솔 객체의 클래스(Paper 와 같다 — T-264). 몸통은 {@link CraftConsoleCommandSender}. */
public class TerminalConsoleCommandSender extends CraftConsoleCommandSender {

    public TerminalConsoleCommandSender() {}

    /** Paper: 컴포넌트를 서식 그대로 콘솔에 찍는다(ComponentLogger.info 자리 — § 글로 줄이지 않는다). */
    @Override
    @SuppressWarnings("deprecation")
    public void sendMessage(net.kyori.adventure.identity.Identity identity, net.kyori.adventure.text.Component message,
                            net.kyori.adventure.audience.MessageType type) {
        org.domi.furnace.compat.paper.Compat.furnace().console().sendMessage(org.domi.furnace.compat.paper.AdventureBridge.text(message));
    }
}
