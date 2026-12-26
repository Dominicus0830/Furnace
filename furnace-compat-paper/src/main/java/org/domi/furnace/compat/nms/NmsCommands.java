package org.domi.furnace.compat.nms;

import net.minecraft.commands.Commands;
import org.domi.furnace.api.Furnace;
import org.domi.furnace.compat.command.BrigadierCommands;
import org.domi.furnace.compat.paper.Compat;

/**
 * {@code MinecraftServer#getCommands()} 의 관리자: 서버마다 하나, 디스패처는 서버 명령 트리를 비추는 거울({@link BrigadierCommands#nms}).
 * 같은 서버면 늘 같은 객체(플러그인이 들고 있다가 다시 써도 같은 트리)이고, 서버가 바뀌면(시험에서 서버를 다시 띄움) 새로 만든다.
 */
public final class NmsCommands {

    private NmsCommands() {}

    private record Holder(Furnace server, Commands commands) {}

    private static volatile Holder holder;

    /** 필드 {@code MinecraftServer.vanillaCommandDispatcher}: Furnace 는 명령 트리가 하나라 같은 관리자다. */
    public static Commands vanilla(net.minecraft.server.MinecraftServer server) { return commands(); }

    /** 지금 서버의 명령 관리자. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static Commands commands() {
        Furnace server = Compat.furnace();
        Holder h = holder;
        if (h != null && h.server() == server) return h.commands();
        synchronized (NmsCommands.class) {
            h = holder;
            if (h != null && h.server() == server) return h.commands();
            // 같은 Brigadier 디스패처 객체를 NMS 출처 형식으로 본다(NMS CommandSourceStack 은 Paper CommandSourceStack 을 구현 — 지운 뒤 같은 클래스)
            Commands c = Commands.furnaceOf((com.mojang.brigadier.CommandDispatcher) BrigadierCommands.nms(server).getDispatcher());
            for (var node : c.getDispatcher().getRoot().getChildren()) {
                if (server.commands().rootKind(node.getName()) == org.domi.furnace.api.command.CommandRegistry.RootKind.VANILLA) c.vanillaCommandNodes.add(node);
            }
            holder = new Holder(server, c);
            return c;
        }
    }
}
