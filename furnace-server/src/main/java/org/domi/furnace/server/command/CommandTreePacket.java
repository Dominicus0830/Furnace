// S→C commands(0x11) — 소스가 쓸 수 있는 노드만 남긴 명령 트리(바닐라 Commands.sendCommands + ClientboundCommandsPacket).
// 노드 번호는 바닐라 enumerateNodes 처럼 루트부터 너비 우선(자식 → 리다이렉트 대상 순).
package org.domi.furnace.server.command;

import io.netty.buffer.ByteBuf;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import org.domi.furnace.api.command.ClientCommandNode;
import org.domi.furnace.server.command.brigadier.ArgumentCommandNode;
import org.domi.furnace.server.command.brigadier.CommandNode;
import org.domi.furnace.server.command.brigadier.LiteralCommandNode;
import org.domi.furnace.server.command.brigadier.RootCommandNode;
import org.domi.furnace.server.net.io.Types;
import org.domi.furnace.server.net.protocol.Packet;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.net.protocol.PacketIds;

@VanillaPort({"net.minecraft.network.protocol.game.ClientboundCommandsPacket", "net.minecraft.commands.Commands"})
public final class CommandTreePacket implements Packet {

    public static final int ID = PacketIds.PLAY_CLIENTBOUND_COMMANDS;
    private static final int TYPE_ROOT = 0, TYPE_LITERAL = 1, TYPE_ARGUMENT = 2;
    private static final int FLAG_EXECUTABLE = 0x04, FLAG_REDIRECT = 0x08, FLAG_SUGGESTIONS = 0x10;

    private final byte[] body;

    private CommandTreePacket(byte[] body) { this.body = body; }

    @Override
    public int id() { return ID; }

    @Override
    public void write(ByteBuf buf) { buf.writeBytes(body); }

    /** source 가 쓸 수 있는 노드로만 이루어진 트리. */
    public static CommandTreePacket forSource(RootCommandNode<CommandSource> root, CommandSource source) {
        return forSource(root, source, true);
    }

    /**
     * sendNamespaced=false 면 이름에 ':' 가 든 노드(루트의 minecraft:give·플러그인:명령, 하위 리터럴 포함 — Spigot fillUsableCommands 처럼 모든 단계)를 보내지 않는다
     * (Paper spigot.yml commands.send-namespaced=false — 서버에서는 계속 실행된다).
     */
    public static CommandTreePacket forSource(RootCommandNode<CommandSource> root, CommandSource source, boolean sendNamespaced) {
        return forSource(root, source, sendNamespaced, null);
    }

    /**
     * rootNames 가 있으면 사용 가능한 최상위 명령 이름(트리 순서)을 변경 가능한 집합으로 넘기고, 돌아온 뒤 집합에 없는 최상위 노드를 루트의 자식에서 뺀다
     * (CraftBukkit Commands.sendCommands: PlayerCommandSendEvent 뒤 rootcommandnode.removeCommand). 뺀 노드가 다른 노드의 리다이렉트 대상이면 트리에는 그대로 실린다
     * (바닐라는 루트에서만 지우고 번호 매기기가 리다이렉트를 따라가므로) — 번호는 빼고 난 뒤 너비 우선으로 매긴다.
     */
    public static CommandTreePacket forSource(RootCommandNode<CommandSource> root, CommandSource source, boolean sendNamespaced,
                                              java.util.function.Consumer<java.util.Set<String>> rootNames) {
        return forSource(root, source, sendNamespaced, null, rootNames);
    }

    /**
     * editor 가 있으면 걸러 만든 클라이언트 트리를 넘겨 고치게 한다(Paper AsyncPlayerSendCommandsEvent 자리). 최상위 이름 모음(rootNames)은 고치기 전의 트리에서 잡고,
     * 처리기가 뺀 이름은 고친 트리에서 뺀다(CraftBukkit: for orig in bukkit → !event.contains(orig) → removeCommand).
     */
    public static CommandTreePacket forSource(RootCommandNode<CommandSource> root, CommandSource source, boolean sendNamespaced,
                                              java.util.function.Consumer<ClientCommandNode> editor,
                                              java.util.function.Consumer<java.util.Set<String>> rootNames) {
        ClientCommandNode client = toClient(root, source, sendNamespaced);
        java.util.Set<String> orig = new java.util.LinkedHashSet<>();
        if (rootNames != null) for (ClientCommandNode c : client.children()) orig.add(c.name());
        if (editor != null) editor.accept(client);
        if (rootNames != null) {
            java.util.Set<String> names = new java.util.LinkedHashSet<>(orig);
            rootNames.accept(names);
            for (String o : orig) if (!names.contains(o)) client.removeChild(o);
        }
        return fromClient(client);
    }

    /** source 가 쓸 수 있는 노드만 남긴 클라이언트 트리(바닐라 fillUsableCommands). 같은 서버 노드는 같은 클라이언트 노드가 된다. */
    public static ClientCommandNode toClient(RootCommandNode<CommandSource> root, CommandSource source, boolean sendNamespaced) {
        Map<CommandNode<CommandSource>, List<CommandNode<CommandSource>>> usable = new IdentityHashMap<>();
        collect(root, source, usable, sendNamespaced);
        Map<CommandNode<CommandSource>, ClientCommandNode> made = new IdentityHashMap<>();
        ClientCommandNode out = ClientCommandNode.root();
        made.put(root, out);
        ArrayDeque<CommandNode<CommandSource>> queue = new ArrayDeque<>();
        queue.add(root);
        while (!queue.isEmpty()) {
            CommandNode<CommandSource> node = queue.poll();
            ClientCommandNode c = made.get(node);
            if (node.getCommand() != null) c.setExecutable(true);
            for (CommandNode<CommandSource> child : usable.getOrDefault(node, List.of())) {
                ClientCommandNode cc = made.get(child);
                if (cc == null) {
                    cc = clientOf(child);
                    made.put(child, cc);
                    queue.add(child);
                }
                c.children().add(cc);
            }
            CommandNode<CommandSource> redirect = node.getRedirect();
            if (redirect != null) {
                ClientCommandNode rc = made.get(redirect);
                if (rc == null) {
                    rc = clientOf(redirect);
                    made.put(redirect, rc);
                    queue.add(redirect);
                }
                c.setRedirect(rc);
            }
        }
        return out;
    }

    private static ClientCommandNode clientOf(CommandNode<CommandSource> node) {
        if (node instanceof LiteralCommandNode<CommandSource> lit) return ClientCommandNode.literal(lit.getLiteral());
        if (node instanceof ArgumentCommandNode<CommandSource, ?> arg) {
            ClientCommandNode c = ClientCommandNode.nativeArgument(arg.getName(), arg.getType());
            if (arg.getCustomSuggestions() != null) {
                c.setSuggestionProvider(arg.getCustomSuggestions() instanceof NamedSuggestionProvider n ? n.id() : NamedSuggestionProvider.ASK_SERVER);
            } else if (arg.getType() instanceof org.domi.furnace.server.command.arguments.ItemArgument && org.domi.furnace.server.item.CustomItemLookup.get() != null) {
                c.setSuggestionProvider(NamedSuggestionProvider.ASK_SERVER);   // 클라이언트가 모르는 사용자 아이템 키도 제안되게
            }
            return c;
        }
        throw new IllegalStateException("unknown node " + node);
    }

    /** 클라이언트 트리를 패킷으로. 번호는 루트부터 너비 우선(자식 → 리다이렉트 대상 순). */
    public static CommandTreePacket fromClient(ClientCommandNode root) {
        Map<ClientCommandNode, Integer> index = new IdentityHashMap<>();
        List<ClientCommandNode> order = new ArrayList<>();
        ArrayDeque<ClientCommandNode> queue = new ArrayDeque<>();
        queue.add(root);
        while (!queue.isEmpty()) {
            ClientCommandNode node = queue.poll();
            if (index.containsKey(node)) continue;
            index.put(node, order.size());
            order.add(node);
            queue.addAll(node.children());
            if (node.redirect() != null) queue.add(node.redirect());
        }
        ByteBuf buf = io.netty.buffer.Unpooled.buffer();
        try {
            Types.writeVarInt(buf, order.size());
            for (ClientCommandNode node : order) writeNode(buf, node, index);
            Types.writeVarInt(buf, index.get(root));
            byte[] out = new byte[buf.readableBytes()];
            buf.readBytes(out);
            return new CommandTreePacket(out);
        } finally {
            buf.release();
        }
    }

    private static void collect(CommandNode<CommandSource> node, CommandSource source,
                                Map<CommandNode<CommandSource>, List<CommandNode<CommandSource>>> usable, boolean sendNamespaced) {
        List<CommandNode<CommandSource>> kept = new ArrayList<>();
        for (CommandNode<CommandSource> child : node.getChildren()) {
            if (!sendNamespaced && child.getName().indexOf(':') >= 0) continue;   // Paper/Spigot: 모든 단계에서 ':' 든 자식을 뺀다
            if (!child.canUse(source)) continue;
            kept.add(child);
            if (!usable.containsKey(child)) collect(child, source, usable, sendNamespaced);
        }
        usable.put(node, kept);
    }

    private static void writeNode(ByteBuf buf, ClientCommandNode node, Map<ClientCommandNode, Integer> index) {
        int flags = switch (node.kind()) {
            case ROOT -> TYPE_ROOT;
            case LITERAL -> TYPE_LITERAL;
            case ARGUMENT -> TYPE_ARGUMENT;
        };
        if (node.executable()) flags |= FLAG_EXECUTABLE;
        boolean redirect = node.redirect() != null;
        if (redirect) flags |= FLAG_REDIRECT;
        if (node.kind() == ClientCommandNode.Kind.ARGUMENT && node.suggestionProvider() != null) flags |= FLAG_SUGGESTIONS;
        buf.writeByte(flags);
        Types.writeVarInt(buf, node.children().size());
        for (ClientCommandNode c : node.children()) Types.writeVarInt(buf, index.get(c));
        if (redirect) Types.writeVarInt(buf, index.get(node.redirect()));
        if (node.kind() == ClientCommandNode.Kind.LITERAL) {
            Types.writeString(buf, node.name());
        } else if (node.kind() == ClientCommandNode.Kind.ARGUMENT) {
            Types.writeString(buf, node.name());
            org.domi.furnace.server.command.brigadier.ArgumentType<?> type = argumentType(node);
            Types.writeVarInt(buf, ArgumentTypeIds.idOf(type.networkId()));
            type.writeProperties(buf);
            if (node.suggestionProvider() != null) Types.writeString(buf, node.suggestionProvider());
        }
    }

    /** 노드의 서버 인자 형: 서버가 만든 노드는 그대로, 플러그인이 더한 노드는 기본 인자 형만 된다. */
    private static org.domi.furnace.server.command.brigadier.ArgumentType<?> argumentType(ClientCommandNode node) {
        if (node.nativeType() instanceof org.domi.furnace.server.command.brigadier.ArgumentType<?> t) return t;
        var a = node.argType();
        if (a == null) throw new IllegalStateException("argument node without a type: " + node.name());
        return switch (a) {
            case org.domi.furnace.api.command.CommandBuilder.ArgType.Bool b -> org.domi.furnace.server.command.brigadier.Arguments.bool();
            case org.domi.furnace.api.command.CommandBuilder.ArgType.Int i -> org.domi.furnace.server.command.brigadier.Arguments.integer(i.min(), i.max());
            case org.domi.furnace.api.command.CommandBuilder.ArgType.Dbl d -> org.domi.furnace.server.command.brigadier.Arguments.doubleArg(d.min(), d.max());
            case org.domi.furnace.api.command.CommandBuilder.ArgType.Lng l -> org.domi.furnace.server.command.brigadier.Arguments.longArg(l.min(), l.max());
            case org.domi.furnace.api.command.CommandBuilder.ArgType.Flt f -> org.domi.furnace.server.command.brigadier.Arguments.floatArg(f.min(), f.max());
            case org.domi.furnace.api.command.CommandBuilder.ArgType.Str s -> switch (s.kind()) {
                case WORD -> org.domi.furnace.server.command.brigadier.Arguments.word();
                case QUOTABLE -> org.domi.furnace.server.command.brigadier.Arguments.string();
                case GREEDY -> org.domi.furnace.server.command.brigadier.Arguments.greedyString();
            };
            default -> throw new IllegalArgumentException("Argument type cannot be sent to the client: " + a);
        };
    }
}
