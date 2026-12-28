// 바닐라 Commands — 디스패처, 명령 실행(오류 문구·위치 표시), 플레이어별 명령 트리 전송, 서버 측 자동완성.
package org.domi.furnace.server.command;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.Predicate;
import org.domi.furnace.server.ServerCore;
import org.domi.furnace.server.command.brigadier.ArgumentType;
import org.domi.furnace.server.command.brigadier.CommandDispatcher;
import org.domi.furnace.server.command.brigadier.CommandSyntaxException;
import org.domi.furnace.server.command.brigadier.ContextChain;
import org.domi.furnace.server.command.exec.CommandFuture;
import org.domi.furnace.server.command.exec.CommandQueue;
import org.domi.furnace.server.command.exec.CommandResult;
import org.domi.furnace.server.command.exec.ExecutionContext;
import org.domi.furnace.server.command.exec.ResultCallback;
import org.domi.furnace.api.concurrent.ThreadOwner;
import org.domi.furnace.server.command.brigadier.LiteralArgumentBuilder;
import org.domi.furnace.server.command.brigadier.ParseResults;
import org.domi.furnace.server.command.brigadier.RequiredArgumentBuilder;
import org.domi.furnace.server.command.brigadier.StringReader;
import org.domi.furnace.server.command.brigadier.IntegerSuggestion;
import org.domi.furnace.server.command.brigadier.StringRange;
import org.domi.furnace.server.command.brigadier.Suggestion;
import org.domi.furnace.server.command.brigadier.Suggestions;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.server.i18n.Lang;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.domi.furnace.server.VanillaPort;

@VanillaPort("net.minecraft.commands.Commands")
public final class Commands {

    private static final Logger log = LoggerFactory.getLogger(Commands.class);
    public static final int LEVEL_ALL = 0, LEVEL_MODERATORS = 1, LEVEL_GAMEMASTERS = 2, LEVEL_ADMINS = 3, LEVEL_OWNERS = 4;
    /** 바닐라 명령마다 붙는 이름공간 별칭의 접두(Paper 와 같다: minecraft:give). */
    public static final String VANILLA_NAMESPACE_PREFIX = "minecraft:";
    /** 자동완성 응답 후보 상한(바닐라 1000). */
    private static final int MAX_SUGGESTIONS = 1000;

    private final ServerCore server;
    private final CommandDispatcher<CommandSource> dispatcher = new CommandDispatcher<>();
    private final CommandQueue queue;
    private final org.domi.furnace.server.command.exec.CommandInbox inbox;

    public Commands(ServerCore server) {
        this.server = server;
        BuiltinCommands.registerAll(dispatcher);
        var global = server.scheduler().global();
        this.queue = new CommandQueue(global, (ThreadOwner) global,
                () -> server.gameRules().getInt("maxCommandChainLength"),
                CommandQueue.DEFAULT_DEFERRED_TIMEOUT);
        this.inbox = new org.domi.furnace.server.command.exec.CommandInbox(global);
        // 종료 순서: 명령 큐를 전역 스레드보다 먼저 닫는다(스케줄러 close 훅은 global.close() 전에 돈다)
        if (server.scheduler() instanceof org.domi.furnace.server.sched.FurnaceSchedulerImpl impl) impl.addCloseHook(queue::close);
    }

    public CommandDispatcher<CommandSource> getDispatcher() { return dispatcher; }

    public static LiteralArgumentBuilder<CommandSource> literal(String name) { return LiteralArgumentBuilder.literal(name); }

    public static <T> RequiredArgumentBuilder<CommandSource, T> argument(String name, ArgumentType<T> type) {
        return RequiredArgumentBuilder.argument(name, type);
    }

    public static Predicate<CommandSource> hasPermission(int level) { return s -> s.hasPermission(level); }

    /** 최상위 명령 큐(전역 스레드). */
    public CommandQueue queue() { return queue; }

    /** 다른 스레드에서 온 명령이 전역 스레드로 들어가는 문(줄 선 명령을 한 묶음으로 잇는다). */
    public org.domi.furnace.server.command.exec.CommandInbox inbox() { return inbox; }

    private ThreadOwner globalOwner() { return (ThreadOwner) server.scheduler().global(); }

    /**
     * 앞의 '/' 를 떼고 실행(바닐라 performPrefixedCommand). 결과는 반환값이 아니라 소스 콜백으로 흐른다.
     * 전역 스레드가 아니면 전역으로 넘기고 바로 돌아온다(플러그인 스레드 등). 전역에서는 큐에 넣는다(앞 컨텍스트가 없으면 바로 돈다).
     */
    public void performPrefixedCommand(CommandSource source, String command) {
        String cmd = command.startsWith("/") ? command.substring(1) : command;
        if (!globalOwner().isOwnerThread()) {
            try {
                server.scheduler().global().execute(() -> performPrefixedCommand(source, cmd));
            } catch (java.util.concurrent.RejectedExecutionException ignored) {
                // 종료 중: 명령을 버린다(설계 §5 I6)
            }
            return;
        }
        performCommand(dispatcher.parse(cmd, source), cmd);
    }

    /**
     * 바닐라 1.20.1 performPrefixedCommand 의 결과 수(<b>전역 스레드 전용</b>, 앞 '/' 없이): 명령의 결과, 갈라진 실행(/execute as …)은 성공한 갈래 수,
     * 읽기·실행 실패는 0. 다른 명령이 실행 중일 때 부르면 큐에 들어가므로 0.
     */
    public int performForResult(CommandSource source, String command) {
        int[] last = {0}, successes = {0};
        CommandSource tracked = source.withCallback((success, result) -> {
            last[0] = success ? result : 0;
            if (success) successes[0]++;
            return ResultCallback.DONE;
        }, ResultCallback::chain);
        ParseResults<CommandSource> parse = dispatcher.parse(command, tracked);
        perform(parse, command, tracked);
        boolean forked = false;
        for (var c = parse.getContext().build(command); c != null; c = c.getChild()) forked |= c.isForked();
        return forked ? successes[0] : last[0];
    }

    /** 바닐라 performCommand: 파싱 결과를 검사해 실패면 메시지, 아니면 실행 큐에 넣는다. */
    public void performCommand(ParseResults<CommandSource> parse, String command) {
        if (!globalOwner().isOwnerThread()) {
            try {
                inbox.execute(() -> performCommand(parse, command));
            } catch (java.util.concurrent.RejectedExecutionException ignored) {
                // 종료 중: 명령을 버린다(설계 §5 I6)
            }
            return;
        }
        perform(parse, command, null);
    }

    /**
     * 테스트·플러그인용: 명령을 실행하고 컨텍스트가 끝나면 최상위 소스 콜백이 받은 결과로 완료되는 future.
     * 결과를 모으려고 최상위 소스에 기록 콜백을 붙인다(바닐라 최상위는 빈 콜백). 전역 스레드에서 join 하면 assert(데드락).
     */
    public CommandFuture<CommandResult> performPrefixedCommandAsync(CommandSource source, String command) {
        String cmd = command.startsWith("/") ? command.substring(1) : command;
        CommandFuture<CommandResult> out = new CommandFuture<>(globalOwner());
        Runnable task = () -> {
            try {
                CommandResult.Recorder rec = new CommandResult.Recorder();
                CommandSource src = source.withCallback(rec, ResultCallback::chain);   // 부른 쪽 콜백은 그대로 두고 덧붙인다
                perform(dispatcher.parse(cmd, src), cmd, src).whenComplete((v, ex) -> {
                    if (ex != null) out.completeExceptionally(ex);
                    else out.complete(rec.snapshot());
                });
            } catch (Throwable t) {
                out.completeExceptionally(t);
            }
        };
        if (globalOwner().isOwnerThread()) task.run();
        else {
            try {
                inbox.execute(task);
            } catch (java.util.concurrent.RejectedExecutionException e) {
                out.complete(CommandResult.NONE);   // 종료 중: 실행하지 않고 끝낸다
            }
        }
        return out;
    }

    /** 플러그인 performCommand 의 future 판: 성공 콜백이 한 번이라도 왔는가(마지막 콜백 기준). */
    public CommandFuture<Boolean> performCommandAsync(CommandSource source, String command) {
        CommandFuture<Boolean> out = new CommandFuture<>(globalOwner());
        performPrefixedCommandAsync(source, command).whenComplete((r, ex) -> {
            if (ex != null) out.completeExceptionally(ex);
            else out.complete(r.success());
        });
        return out;
    }

    /** 전역 스레드: 검사 → 평탄화 → 큐. 돌려주는 future 는 컨텍스트 종료(파싱 실패면 즉시 완료). */
    private CompletableFuture<Void> perform(ParseResults<CommandSource> parse, String command, CommandSource sourceOverride) {
        CommandSource source = sourceOverride != null ? sourceOverride : parse.getContext().getSource();
        ContextChain<CommandSource> chain;
        try {
            validateParseResults(parse);
            chain = ContextChain.tryFlatten(parse.getContext().build(command)).orElseThrow(
                    () -> CommandSyntaxException.BUILT_IN_EXCEPTIONS.dispatcherUnknownCommand().createWithContext(parse.getReader()));
        } catch (CommandSyntaxException e) {
            sendSyntaxFailure(source, e, command);
            return CompletableFuture.completedFuture(null);
        }
        if (!server.events().hasSubscribers(org.domi.furnace.api.event.server.CommandExecutedEvent.class)) return enqueue(source, command, chain);
        CommandResult.Recorder rec = new CommandResult.Recorder();
        CommandSource tracked = source.withCallback(rec, ResultCallback::chain);
        return enqueue(tracked, command, chain).whenComplete((v, ex) -> {
            CommandResult r = rec.snapshot();
            org.domi.furnace.api.entity.Player who = tracked.entity() instanceof org.domi.furnace.server.entity.Player p ? server.plugins().player(p) : null;
            server.events().call(new org.domi.furnace.api.event.server.CommandExecutedEvent(tracked.getTextName(), who, command, ex == null && r.success(), r.result()));
        });
    }

    private CompletableFuture<Void> enqueue(CommandSource source, String command, ContextChain<CommandSource> chain) {
        return queue.enqueue(source, command,
                ctx -> ExecutionContext.queueInitialCommandExecution(ctx, command, chain, source));
    }

    public static void validateParseResults(ParseResults<CommandSource> parse) throws CommandSyntaxException {
        if (!parse.getReader().canRead()) return;
        if (parse.getExceptions().size() == 1) throw parse.getExceptions().values().iterator().next();
        if (parse.getContext().getRange().isEmpty()) {
            throw CommandSyntaxException.BUILT_IN_EXCEPTIONS.dispatcherUnknownCommand().createWithContext(parse.getReader());
        }
        throw CommandSyntaxException.BUILT_IN_EXCEPTIONS.dispatcherUnknownArgument().createWithContext(parse.getReader());
    }

    /**
     * 바닐라 finishParsing 의 실패 표시: 사유 + "...입력<빨간 밑줄 나머지>[HERE]" Paper 처럼 한 문구(줄바꿈으로 이음)로
     * 보낸다. UnknownCommandEvent 구독자가 있으면 그 문구를 이벤트에 거친다(처리기가 null 로 바꾸면 보내지 않는다).
     */
    private void sendSyntaxFailure(CommandSource source, CommandSyntaxException e, String command) {
        Text context = null;
        if (e.getInput() != null && e.getCursor() >= 0) {
            int i = Math.min(e.getInput().length(), e.getCursor());
            context = Text.empty().color(org.domi.furnace.api.text.NamedTextColor.GRAY).clickEvent(new org.domi.furnace.api.text.ClickEvent(org.domi.furnace.api.text.ClickEvent.Action.SUGGEST_COMMAND, "/" + command));
            if (i > 10) context = context.append(Text.text("..."));
            context = context.append(Text.text(e.getInput().substring(Math.max(0, i - 10), i)));
            if (i < e.getInput().length()) {
                context = context.append(Text.text(e.getInput().substring(i)).color(org.domi.furnace.api.text.NamedTextColor.RED).decoration(org.domi.furnace.api.text.TextDecoration.UNDERLINED, true));
            }
            context = context.append(Text.translatable("command.context.here").color(org.domi.furnace.api.text.NamedTextColor.RED).decoration(org.domi.furnace.api.text.TextDecoration.ITALIC, true));
        }
        // Paper 와 같게 한 문구(사유 + 줄바꿈 + 문맥)로 보낸다. 이벤트는 구독자가 있을 때만 만든다
        Text message = Text.empty().color(org.domi.furnace.api.text.NamedTextColor.RED).append(e.getRawMessage());
        if (context != null) message = message.append(Text.text("\n")).append(context);
        boolean subscribed = server.events().hasSubscribers(org.domi.furnace.api.event.server.UnknownCommandEvent.class);
        Text out = subscribed ? server.gameEvents().unknownCommand(source, command, message) : message;
        // Paper messages.unknown-command: 모르는 명령은 문법 오류 대신 설정 문구. 구독자(호환 계층 포함)가 바꾸지 않았을 때만
        if (out == message && unknownName(source, e, command)) {
            out = org.domi.furnace.server.config.PaperSettings.message(org.domi.furnace.server.config.PaperSettings.current().unknownCommandMessage(), message);
        }
        if (out != null) source.sendFailure(out, false);
    }

    /** 없는(또는 이 발신자에게 안 보이는) 명령 이름인가. 아는 명령이 덜 끝난 것은 바닐라 문구를 둔다. */
    private boolean unknownName(CommandSource source, CommandSyntaxException e, String command) {
        if (!(e.getRawMessage().content() instanceof org.domi.furnace.api.text.Content.Translatable t) || !t.key().equals("command.unknown.command")) return false;
        int space = command.indexOf(' ');
        var node = dispatcher.getRoot().getChild(space < 0 ? command : command.substring(0, space));
        return node == null || !node.canUse(source);
    }

    /**
     * 플레이어가 쓸 수 있는 노드만 담은 명령 트리를 보낸다. 부른 스레드는 기다리지 않는다 — 접속 때(PlayerJoinEvent 뒤, 구독자가 있을 때)·부활·차원 이동·권한 변경·
     * 명령 등록 변경·Player.updateCommands 가 모두 이 길로 오고, 플러그인이 많으면 트리 하나에 수 ms~수십 ms 가 든다.
     *
     * <p>Paper sendCommands 순서: 비동기 스레드에서 트리를 거르고 AsyncPlayerSendCommandsEvent(hasFiredAsync=false) → 메인(전역 스레드)에서 같은 이벤트(true) →
     * PlayerCommandSendEvent → 전송. 두 이벤트는 구독자가 있을 때만 만든다.
     */
    public void sendCommands(Player player) {
        int ticket = player.askCommandTree();
        if (!org.domi.furnace.server.config.PaperSettings.current().tabComplete()) {   // Spigot tab-complete<0: 빈 명령 목록(이벤트 없음)
            player.sendCommandTree(ticket, CommandTreePacket.fromClient(org.domi.furnace.api.command.ClientCommandNode.root()));
            return;
        }
        CommandSource source = CommandSource.player(server, player);
        onTreeThread(player, () -> {
            var tree = CommandTreePacket.toClient(dispatcher.getRoot(), source, sendNamespaced());
            var events = server.events();
            boolean sendEvent = events.hasSubscribers(org.domi.furnace.api.event.player.PlayerCommandSendEvent.class);
            boolean treeEvent = events.hasSubscribers(org.domi.furnace.api.event.player.AsyncPlayerSendCommandsEvent.class);
            if (!sendEvent && !treeEvent) {
                player.sendCommandTree(ticket, CommandTreePacket.fromClient(tree));
                return;
            }
            var apiPlayer = server.plugins().player(player);
            java.util.Set<String> names = CommandTreePacket.rootNames(tree);   // PlayerCommandSendEvent 는 처리기가 트리를 고치기 전의 이름을 본다
            if (treeEvent) events.call(new org.domi.furnace.api.event.player.AsyncPlayerSendCommandsEvent(apiPlayer, true, tree, false));
            Runnable main = () -> {
                if (player.isDisconnected()) return;
                if (treeEvent) events.call(new org.domi.furnace.api.event.player.AsyncPlayerSendCommandsEvent(apiPlayer, false, tree, true));
                if (sendEvent) {
                    var kept = events.call(new org.domi.furnace.api.event.player.PlayerCommandSendEvent(apiPlayer, new java.util.LinkedHashSet<>(names))).commands();
                    for (String n : names) if (!kept.contains(n)) tree.removeChild(n);   // 처리기가 뺀 이름만 뺀다(더한 이름은 무시)
                }
                onTreeThread(player, () -> player.sendCommandTree(ticket, CommandTreePacket.fromClient(tree)));
            };
            try {
                server.scheduler().global().execute(main);
            } catch (java.util.concurrent.RejectedExecutionException closed) {
                main.run();   // 서버가 멈추는 중
            }
        });
    }

    private static void onTreeThread(Player player, Runnable work) {
        COMMAND_BUILDER_POOL.execute(() -> {
            try {
                if (!player.isDisconnected()) work.run();
            } catch (RuntimeException | Error e) {
                log.error(Lang.t("cmd.tree-failed", player.name()), e);
            }
        });
    }

    /** source 가 쓸 수 있는 명령 트리(이벤트 없이 부른 스레드에서). */
    public CommandTreePacket treeFor(CommandSource source) { return CommandTreePacket.forSource(dispatcher.getRoot(), source, sendNamespaced()); }

    /** Paper "Paper Async Command Builder Thread Pool" 자리. */
    private static final java.util.concurrent.ExecutorService COMMAND_BUILDER_POOL = java.util.concurrent.Executors.newFixedThreadPool(2, new java.util.concurrent.ThreadFactory() {
        private final java.util.concurrent.atomic.AtomicInteger n = new java.util.concurrent.atomic.AtomicInteger();

        @Override
        public Thread newThread(Runnable r) {
            Thread t = new Thread(r, "Furnace Async Command Builder Thread Pool - " + n.incrementAndGet());
            t.setDaemon(true);
            return t;
        }
    });

    /**
     * AsyncPlayerSendSuggestionsEvent(Paper): 구독자가 있을 때만 부른다. 후보가 비면 취소된 채로 불리고, 취소로 끝나면 null(보내지 않음).
     * 돌려주는 응답은 MAX_SUGGESTIONS 로 다시 자른다(Paper limitTo — 처리기가 후보를 늘렸을 수 있다).
     */
    public Suggestions fireSendSuggestions(Player player, boolean async, String buffer, Suggestions suggestions) {
        var events = server.events();
        if (player == null || !events.hasSubscribers(org.domi.furnace.api.event.player.AsyncPlayerSendSuggestionsEvent.class)) return suggestions;
        List<org.domi.furnace.api.command.CommandBuilder.Suggestion> list = new java.util.ArrayList<>(suggestions.getList().size());
        for (var s : suggestions.getList()) {
            list.add(new org.domi.furnace.api.command.CommandBuilder.Suggestion(s.getRange().getStart(), s.getRange().getEnd(), s.getText(),
                    s.getTooltip(), s instanceof IntegerSuggestion));
        }
        var ev = events.call(new org.domi.furnace.api.event.player.AsyncPlayerSendSuggestionsEvent(server.plugins().player(player), async,
                buffer, suggestions.getRange().getStart(), suggestions.getRange().getEnd(), list));
        if (ev.isCancelled()) return null;
        List<Suggestion> out = new java.util.ArrayList<>(ev.suggestions().size());
        for (var s : ev.suggestions()) {
            StringRange r = new StringRange(s.start(), s.end());
            out.add(s.integer() && isInt(s.text()) ? new IntegerSuggestion(r, Integer.parseInt(s.text()), s.tooltip()) : new Suggestion(r, s.text(), s.tooltip()));
        }
        Suggestions res = new Suggestions(new StringRange(ev.rangeStart(), ev.rangeEnd()), out);
        return res.getList().size() <= MAX_SUGGESTIONS ? res : new Suggestions(res.getRange(), List.copyOf(out.subList(0, MAX_SUGGESTIONS)));
    }

    private static boolean isInt(String t) {
        try { Integer.parseInt(t); return true; } catch (NumberFormatException e) { return false; }
    }

    private static boolean sendNamespaced() { return org.domi.furnace.server.config.OperatorOptions.current().sendNamespacedCommands(); }

    /** 클라이언트 자동완성 요청(바닐라 handleCustomCommandSuggestions). */
    public CompletableFuture<Suggestions> suggestions(CommandSource source, String text) {
        return suggestions(source, text, source.getPlayer() != null);
    }

    /** forClient: 접속자 패킷 응답이면 true — send-namespaced=false 일 때만 이름공간 명령을 거른다(콘솔 자동완성은 거르지 않는다, Paper 와 같다). */
    public CompletableFuture<Suggestions> suggestions(CommandSource source, String text, boolean forClient) {
        StringReader reader = new StringReader(text);
        if (reader.canRead() && reader.peek() == '/') reader.skip();
        ParseResults<CommandSource> parse = dispatcher.parse(reader, source);
        return dispatcher.getCompletionSuggestions(parse).thenApply(s0 -> {
            Suggestions s = s0;
            // send-namespaced=false: 명령 이름 자리(첫 낱말)의 자동완성에서도 이름공간 명령을 뺀다(Paper)
            if (forClient && !sendNamespaced() && s.getRange().getStart() <= 1) {
                s = new Suggestions(s.getRange(), s.getList().stream().filter(x -> x.getText().indexOf(':') < 0).toList());
            }
            return s.getList().size() <= MAX_SUGGESTIONS ? s
                    : new Suggestions(s.getRange(), List.copyOf(s.getList().subList(0, MAX_SUGGESTIONS)));
        });
    }
}
