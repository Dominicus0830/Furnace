// 클라이언트로 보낼 명령 트리(ClientCommandNode) ↔ 플러그인 쪽 진짜 Brigadier 루트. Paper AsyncPlayerSendCommandsEvent 의 RootCommandNode 자리다.
// 거울을 만들 때 노드 짝(플러그인 노드 → 원래 클라이언트 노드)을 기억해 두고, 처리기가 고친 뒤 같은 클라이언트 노드를 그대로 다시 쓴다
// (서버 인자 형·후보 제공자가 그대로 남도록). 플러그인이 새로 더한 노드는 기본 인자 형만 보낼 수 있다(Paper 도 클라이언트 패킷에 쓸 수 있는 형만 된다).
package org.domi.furnace.compat.command;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.LongArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.tree.ArgumentCommandNode;
import com.mojang.brigadier.tree.CommandNode;
import com.mojang.brigadier.tree.LiteralCommandNode;
import com.mojang.brigadier.tree.RootCommandNode;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.argument.CustomArgumentType;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import org.domi.furnace.api.command.ClientCommandNode;
import org.domi.furnace.api.command.CommandBuilder.ArgType;

public final class ClientTreeBridge {

    private ClientTreeBridge() {}

    /** 서버가 만든 인자 노드를 플러그인에게 보이는 인자 형(읽을 수 없다 — 클라이언트 쪽 인자 자리 표시). */
    public static final class ClientArgumentType implements ArgumentType<Object> {
        private final ClientCommandNode source;

        ClientArgumentType(ClientCommandNode source) { this.source = source; }

        ClientCommandNode source() { return source; }

        @Override
        public Object parse(StringReader reader) throws CommandSyntaxException {
            throw new UnsupportedOperationException("a client-side argument type cannot parse");
        }
    }

    private static final Map<Object, Mirror> PENDING = java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());

    /** 이벤트에 딸린 거울을 기억해 둔다(처리기가 끝난 뒤 {@link #recall} 로 꺼낸다). */
    public static void remember(Object event, Mirror mirror) { PENDING.put(event, mirror); }

    public static Mirror recall(Object event) { return PENDING.remove(event); }

    /** 만든 거울과 노드 짝. */
    public record Mirror(RootCommandNode<CommandSourceStack> root, Map<CommandNode<CommandSourceStack>, ClientCommandNode> back) {}

    public static Mirror toPlugin(ClientCommandNode clientRoot) {
        Map<ClientCommandNode, CommandNode<CommandSourceStack>> made = new IdentityHashMap<>();
        Map<CommandNode<CommandSourceStack>, ClientCommandNode> back = new IdentityHashMap<>();
        RootCommandNode<CommandSourceStack> root = new RootCommandNode<>();
        made.put(clientRoot, root);
        back.put(root, clientRoot);
        fill(clientRoot, root, made, back);
        return new Mirror(root, back);
    }

    private static CommandNode<CommandSourceStack> build(ClientCommandNode c, Map<ClientCommandNode, CommandNode<CommandSourceStack>> made,
                                                         Map<CommandNode<CommandSourceStack>, ClientCommandNode> back) {
        CommandNode<CommandSourceStack> hit = made.get(c);
        if (hit != null) return hit;
        CommandNode<CommandSourceStack> target = c.redirect() == null ? null : build(c.redirect(), made, back);
        CommandNode<CommandSourceStack> node;
        if (c.kind() == ClientCommandNode.Kind.LITERAL) {
            LiteralArgumentBuilder<CommandSourceStack> b = LiteralArgumentBuilder.literal(c.name());
            if (c.executable()) b.executes(ctx -> 0);
            if (target != null) b.redirect(target);
            node = b.build();
        } else {
            RequiredArgumentBuilder<CommandSourceStack, Object> b = RequiredArgumentBuilder.argument(c.name(), new ClientArgumentType(c));
            if (c.executable()) b.executes(ctx -> 0);
            if (c.suggestionProvider() != null) b.suggests((ctx, sb) -> sb.buildFuture());
            if (target != null) b.redirect(target);
            node = b.build();
        }
        made.put(c, node);
        back.put(node, c);
        fill(c, node, made, back);
        return node;
    }

    private static void fill(ClientCommandNode c, CommandNode<CommandSourceStack> node, Map<ClientCommandNode, CommandNode<CommandSourceStack>> made,
                             Map<CommandNode<CommandSourceStack>, ClientCommandNode> back) {
        for (ClientCommandNode child : c.children()) node.addChild(build(child, made, back));
    }

    /** 처리기가 고친 거울을 원래 클라이언트 트리에 되돌린다(root 객체는 그대로, 자식·리다이렉트·실행 표시를 다시 맞춘다). */
    public static void apply(Mirror mirror, ClientCommandNode clientRoot) {
        Map<CommandNode<CommandSourceStack>, ClientCommandNode> memo = new IdentityHashMap<>(mirror.back());
        memo.put(mirror.root(), clientRoot);
        java.util.Set<ClientCommandNode> done = java.util.Collections.newSetFromMap(new IdentityHashMap<>());
        sync(mirror.root(), clientRoot, memo, done);
    }

    private static void sync(CommandNode<CommandSourceStack> pn, ClientCommandNode c, Map<CommandNode<CommandSourceStack>, ClientCommandNode> memo,
                             java.util.Set<ClientCommandNode> done) {
        if (!done.add(c)) return;
        List<ClientCommandNode> kids = new ArrayList<>();
        for (CommandNode<CommandSourceStack> child : pn.getChildren()) kids.add(convert(child, memo, done));
        c.children().clear();
        c.children().addAll(kids);
        if (c.kind() != ClientCommandNode.Kind.ROOT) {
            c.setExecutable(pn.getCommand() != null);
            c.setRedirect(pn.getRedirect() == null ? null : convert(pn.getRedirect(), memo, done));
        }
    }

    private static ClientCommandNode convert(CommandNode<CommandSourceStack> pn, Map<CommandNode<CommandSourceStack>, ClientCommandNode> memo,
                                             java.util.Set<ClientCommandNode> done) {
        ClientCommandNode hit = memo.get(pn);
        if (hit == null) {
            if (pn instanceof LiteralCommandNode<CommandSourceStack> lit) {
                hit = ClientCommandNode.literal(lit.getLiteral());
            } else if (pn instanceof ArgumentCommandNode<CommandSourceStack, ?> arg) {
                ArgumentType<?> t = arg.getType();
                if (t instanceof ClientArgumentType cat) hit = cat.source();
                else hit = ClientCommandNode.argument(arg.getName(), argType(t));
                if (arg.getCustomSuggestions() != null && hit.suggestionProvider() == null) hit.setSuggestionProvider("minecraft:ask_server");
            } else {
                throw new IllegalArgumentException("Cannot send node to the client: " + pn);
            }
            memo.put(pn, hit);
        }
        sync(pn, hit, memo, done);
        return hit;
    }

    private static ArgType argType(ArgumentType<?> t) {
        if (t instanceof CustomArgumentType<?, ?> custom) return argType(custom.getNativeType());
        if (t instanceof BoolArgumentType) return ArgType.bool();
        if (t instanceof IntegerArgumentType i) return ArgType.integer(i.getMinimum(), i.getMaximum());
        if (t instanceof LongArgumentType l) return ArgType.longInt(l.getMinimum(), l.getMaximum());
        if (t instanceof FloatArgumentType f) return ArgType.floating(f.getMinimum(), f.getMaximum());
        if (t instanceof DoubleArgumentType d) return ArgType.decimal(d.getMinimum(), d.getMaximum());
        if (t instanceof StringArgumentType s) {
            return switch (s.getType()) {
                case SINGLE_WORD -> ArgType.word();
                case QUOTABLE_PHRASE -> ArgType.string();
                case GREEDY_PHRASE -> ArgType.greedy();
            };
        }
        throw new IllegalArgumentException("Argument type cannot be sent to the client: " + t);
    }
}
