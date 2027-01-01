// 플러그인 명령을 서버 명령 트리(Brigadier)에 붙인다: 이름(literal) + 나머지 인자 하나(greedy, 자동완성은 서버에 물음).
// 바닐라·다른 플러그인 명령과 겹치는 이름은 "플러그인:이름" 형태로만 등록된다(Paper 와 같다).
package org.domi.furnace.server.plugin;

import static org.domi.furnace.server.command.Commands.argument;
import static org.domi.furnace.server.command.Commands.literal;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import org.domi.furnace.api.command.CommandSourceView;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import org.domi.furnace.api.command.BasicCommand;
import org.domi.furnace.api.command.CommandBuilder;
import org.domi.furnace.api.command.CommandRegistry;
import org.domi.furnace.api.command.CommandSender;
import org.domi.furnace.api.plugin.FurnacePlugin;
import org.domi.furnace.api.plugin.PluginDescription;
import org.domi.furnace.api.profiler.PluginProfiler;
import org.domi.furnace.api.profiler.Timing;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.server.ServerCore;
import org.domi.furnace.server.command.CommandSource;
import org.domi.furnace.server.command.Commands;
import org.domi.furnace.server.command.brigadier.Arguments;
import org.domi.furnace.server.command.brigadier.CommandContext;
import org.domi.furnace.server.command.brigadier.CommandDispatcher;
import org.domi.furnace.server.command.brigadier.CommandNode;
import org.domi.furnace.server.command.brigadier.LiteralArgumentBuilder;
import org.domi.furnace.server.command.brigadier.Suggestions;
import org.domi.furnace.server.command.brigadier.SuggestionsBuilder;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.i18n.Lang;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

final class CommandRegistryImpl implements CommandRegistry {

    private static final Logger log = LoggerFactory.getLogger("Furnace");

    private final PluginHost host;
    /** 플러그인 → 그 플러그인이 등록한 루트 노드 이름들. */
    private final Map<FurnacePlugin, Set<String>> owned = new ConcurrentHashMap<>();

    /** 플러그인 명령이 덮은 바닐라 노드 — 그 이름이 비면 되돌린다. */
    private final Map<String, CommandNode<CommandSource>> shadowed = new java.util.HashMap<>();

    CommandRegistryImpl(PluginHost host) { this.host = host; }

    private ServerCore core() { return host.core(); }

    private CommandDispatcher<CommandSource> dispatcher() { return core().commands().getDispatcher(); }

    @Override
    public synchronized Collection<String> register(FurnacePlugin plugin, String label, String description, List<String> aliases,
                                                    BasicCommand command) {
        String name = normalize(label);
        PluginDescription.CommandInfo info = plugin.description().commands().get(name);
        BasicCommand effective = info != null && info.permission() != null && command.permission() == null ? withPermission(command, info.permission()) : command;
        return registerNames(plugin, name, aliases, (n, ns) -> node(plugin, ns, n, effective).build());
    }

    @Override
    public synchronized Collection<String> register(FurnacePlugin plugin, CommandBuilder root, String description, List<String> aliases) {
        if (root.serverNode() != null) throw new IllegalArgumentException("a reference to an existing server node cannot be registered as a command");
        if (!root.isLiteral()) throw new IllegalArgumentException("the root of a command tree must be a literal");
        String name = normalize(root.name());
        return registerNames(plugin, name, aliases, (n, ns) -> treeNode(plugin, ns, n, root));
    }

    @Override
    public synchronized Collection<String> registerExact(FurnacePlugin plugin, String key, BasicCommand command) {
        String name = key.toLowerCase(Locale.ROOT);
        if (dispatcher().getRoot().getChild(name) != null) return List.of();
        dispatcher().getRoot().addChild(node(plugin, name, name, command).build());
        owned.computeIfAbsent(plugin, k -> ConcurrentHashMap.newKeySet()).add(name);
        resendTrees();
        return List.of(name);
    }

    /** 이름·별칭·"플러그인:이름" 을 트리에 붙이고 접속자에게 다시 보낸다. build(짧은 이름, 트리에 붙는 이름). */
    private Collection<String> registerNames(FurnacePlugin plugin, String name, List<String> aliases,
                                             java.util.function.BiFunction<String, String, CommandNode<CommandSource>> build) {
        Set<String> names = new LinkedHashSet<>();   // plugin.yml 의 별칭과 인자로 받은 별칭이 겹쳐도 한 번만(겹침 경고를 헛으로 내지 않는다)
        names.add(name);
        List<String> extra = new ArrayList<>(aliases);
        PluginDescription.CommandInfo info = plugin.description().commands().get(name);
        if (info != null) extra.addAll(info.aliases());
        for (String a : extra) names.add(normalize(a));
        String namespace = plugin.name().toLowerCase(Locale.ROOT).replace(' ', '_');
        Set<String> registered = new LinkedHashSet<>();
        for (String n : names) {
            if (plugin instanceof org.domi.furnace.api.internal.OverridesVanillaCommands) shadowVanilla(n);
            String ns = namespace + ":" + n;
            boolean nsFree = dispatcher().getRoot().getChild(ns) == null;
            if (nsFree) {
                dispatcher().getRoot().addChild(build.apply(n, ns));
                registered.add(ns);
            }
            if (dispatcher().getRoot().getChild(n) == null) {
                dispatcher().getRoot().addChild(build.apply(n, n));
                registered.add(n);
            } else if (nsFree) {
                log.warn(Lang.t("cmd.only-namespaced", plugin.name(), n, ns));
            } else {
                // 플러그인 이름이 minecraft 이면 '플러그인:이름' 이 바닐라 별칭(minecraft:give)과 겹쳐 둘 다 못 쓴다
                log.warn(Lang.t("cmd.not-registered", plugin.name(), n, ns));
            }
        }
        owned.computeIfAbsent(plugin, k -> ConcurrentHashMap.newKeySet()).addAll(registered);
        resendTrees();
        return List.copyOf(registered);
    }

    /** 루트의 name 이 바닐라 명령이면("minecraft:name" 이 같은 곳을 가리킨다) 비켜 둔다. 서버 자체 명령·플러그인 명령은 그대로. */
    private void shadowVanilla(String name) {
        var root = dispatcher().getRoot();
        CommandNode<CommandSource> at = root.getChild(name);
        CommandNode<CommandSource> alias = root.getChild(Commands.VANILLA_NAMESPACE_PREFIX + name);
        if (org.domi.furnace.api.internal.PaperServerCommands.NAMES.contains(name)) return;
        if (at == null || alias == null || rootKind(name) != RootKind.VANILLA) return;
        if (alias.getRedirect() != at && (at.getRedirect() == null || alias.getRedirect() != at.getRedirect())) return;
        root.removeChild(name);
        shadowed.put(name, at);
    }

    private void restoreVanilla(String name) {
        CommandNode<CommandSource> node = shadowed.get(name);
        if (node == null || dispatcher().getRoot().getChild(name) != null) return;
        dispatcher().getRoot().addChild(node);
        shadowed.remove(name);
    }

    // ---- API 트리 → 서버 Brigadier 노드

    /** 플러그인 → 그 플러그인 명세의 서버 노드 지도(같은 명세 객체 = 같은 노드). 꺼지면 비운다. */
    private final Map<FurnacePlugin, Map<CommandBuilder, CommandNode<CommandSource>>> built = new ConcurrentHashMap<>();
    private final Map<FurnacePlugin, Map<CommandNode<CommandSource>, CommandBuilder>> specs = new ConcurrentHashMap<>();

    private PluginCommandNodes nodes(FurnacePlugin plugin, String label) {
        Timing exec = host.profiler().timing(plugin, PluginProfiler.Kind.COMMAND, "/" + label);
        Timing tab = host.profiler().timing(plugin, PluginProfiler.Kind.COMMAND, "/" + label + " " + Lang.t("plugin.tab-completion-timing"));
        return new PluginCommandNodes(host, plugin, exec, tab,
                built.computeIfAbsent(plugin, k -> Collections.synchronizedMap(new IdentityHashMap<>())),
                specs.computeIfAbsent(plugin, k -> Collections.synchronizedMap(new IdentityHashMap<>())));
    }

    /** name 은 트리에 붙는 이름, label 은 /timings 에 보일 이름. */
    private CommandNode<CommandSource> treeNode(FurnacePlugin plugin, String name, String label, CommandBuilder spec) {
        return nodes(plugin, label).build(spec, name);
    }

    @Override
    public java.util.Collection<String> rootNames() {
        java.util.List<String> out = new java.util.ArrayList<>();
        for (var c : dispatcher().getRoot().getChildren()) out.add(c.getName());
        return out;
    }

    @Override
    public RootKind rootKind(String name) {
        if (dispatcher().getRoot().getChild(name) == null) return RootKind.NONE;
        for (Set<String> names : owned.values()) if (names.contains(name)) return RootKind.PLUGIN;
        return RootKind.VANILLA;
    }

    @Override
    public synchronized void addRoot(FurnacePlugin plugin, CommandBuilder node) {
        if (node.serverNode() != null) throw new IllegalArgumentException("a reference to an existing server node cannot be added to the root");
        if (!node.isLiteral()) throw new IllegalArgumentException("the root of a command tree must be a literal");
        String name = node.name();
        if (name.isEmpty() || name.indexOf(' ') >= 0) throw new IllegalArgumentException("invalid command name: '" + name + "'");
        String label = name.indexOf(':') >= 0 ? name.substring(name.indexOf(':') + 1) : name;
        CommandNode<CommandSource> converted = nodes(plugin, label).build(node, null);
        boolean existed = dispatcher().getRoot().getChild(name) != null;
        dispatcher().getRoot().addChild(converted);   // 있으면 Brigadier 처럼 합친다
        if (!existed) owned.computeIfAbsent(plugin, k -> ConcurrentHashMap.newKeySet()).add(name);
        resendTrees();
    }

    @Override
    public synchronized boolean removeRoot(FurnacePlugin plugin, String name) {
        if (dispatcher().getRoot().getChild(name) == null) return false;
        dispatcher().getRoot().removeChild(name);
        for (Set<String> names : owned.values()) names.remove(name);
        resendTrees();
        return true;
    }

    @Override
    public Object parseVanilla(CommandBuilder.ArgType.Vanilla type, CommandBuilder.ArgReader reader) {
        return VanillaArgs.parse(host, java.util.Objects.requireNonNull(type, "type"), java.util.Objects.requireNonNull(reader, "reader"));
    }

    @Override
    public java.util.concurrent.CompletableFuture<List<CommandBuilder.Suggestion>> suggestVanilla(CommandBuilder.ArgType.Vanilla type, CommandSourceView source,
                                                                                               String input, int start) {
        return VanillaArgs.suggest(host, java.util.Objects.requireNonNull(type, "type"), source, java.util.Objects.requireNonNull(input, "input"), start);
    }

    @Override
    public java.util.Collection<String> vanillaExamples(CommandBuilder.ArgType.Vanilla type) {
        return VanillaArgs.type(java.util.Objects.requireNonNull(type, "type")).getExamples();
    }

    /**
     * 꺼진 플러그인의 명령은 돌리지 않는다(A14-08) — Bukkit PluginCommand.execute 의 CommandException 과 같은 문구를 로그에 남기고,
     * 보낸 쪽에는 명령 예외 때와 같은 실패 문구(마우스 올림은 그 문구)를 보낸다. 보통은 꺼질 때 명령이 내려가므로 내리기 전 틈에서만 걸린다.
     */
    static boolean refuseDisabled(FurnacePlugin plugin, CommandContext<CommandSource> ctx) {
        if (plugin.isEnabled()) return false;
        String label = ctx.getInput().split(" ", 2)[0];
        String who;
        try {
            who = plugin.description().fullName();
        } catch (RuntimeException e) {
            who = plugin.getClass().getName();
        }
        String message = "Cannot execute command '" + label + "' in plugin " + who + " - plugin is disabled.";
        log.error(message);
        sendFailed(ctx.getSource(), message);
        return true;
    }

    /**
     * 플러그인 명령이 던진 예외 — Paper(바닐라 performCommand 의 catch)처럼 로그에 남기고 command.failed 에 예외 문구를 마우스 올림으로 붙여 보낸다.
     * Bukkit 플러그인 명령의 CommandException 을 서버 콘솔·RCON 에서 친 줄이면 Paper 처럼 경고만 남기고 아무것도 보내지 않는다.
     */
    static void reportFailure(CommandContext<CommandSource> ctx, Throwable t) {
        CommandSource source = ctx.getSource();
        if (source.isServerConsole() && t instanceof org.domi.furnace.api.internal.ConsoleQuietCommandError) {
            log.warn("Unexpected exception while parsing console command \"{}\"", ctx.getInput(), t);
            return;
        }
        log.error("Command exception: /{}", ctx.getInput(), t);
        sendFailed(source, t.getMessage() == null ? t.getClass().getName() : t.getMessage());
    }

    private static void sendFailed(CommandSource source, String detail) {
        source.sendFailure(Text.translatable("command.failed").hoverText(Text.text(detail)));
    }

    @Override
    public synchronized boolean unregister(FurnacePlugin plugin, String name) {
        Set<String> names = owned.get(plugin);
        if (names == null || !names.remove(name)) return false;
        dispatcher().getRoot().removeChild(name);
        restoreVanilla(name);
        resendTrees();
        return true;
    }

    @Override
    public void updateCommands(CommandSender sender) {
        if (host.source(sender).getPlayer() != null) core().commands().sendCommands(host.source(sender).getPlayer());
    }

    @Override
    public void updateCommands() { resendTrees(); }

    private static BasicCommand withPermission(BasicCommand c, String permission) {
        return new BasicCommand() {
            public void execute(CommandSender sender, String[] args) { c.execute(sender, args); }
            public void execute(CommandSender sender, String label, String[] args) { c.execute(sender, label, args); }
            public List<String> suggest(CommandSender sender, String[] args) { return c.suggest(sender, args); }
            public List<String> suggest(CommandSender sender, String label, String[] args) { return c.suggest(sender, label, args); }
            public String permission() { return permission; }
        };
    }

    private static String normalize(String label) {
        String n = label.toLowerCase(Locale.ROOT).trim();
        if (n.isEmpty() || n.indexOf(' ') >= 0 || n.indexOf(':') >= 0) throw new IllegalArgumentException("invalid command name: '" + label + "'");
        return n;
    }

    /** name 은 트리에 붙는 이름, label 은 /timings 에 보일 이름(플러그인: 접두어 없이 — 두 이름의 시간을 한 줄로 모은다). */
    private LiteralArgumentBuilder<CommandSource> node(FurnacePlugin plugin, String name, String label, BasicCommand cmd) {
        Timing exec = host.profiler().timing(plugin, PluginProfiler.Kind.COMMAND, "/" + label);
        Timing tab = host.profiler().timing(plugin, PluginProfiler.Kind.COMMAND, "/" + label + " " + Lang.t("plugin.tab-completion-timing"));
        return literal(name)
                .requires(src -> cmd.canUse(host.sender(src)))
                .executes(ctx -> run(plugin, cmd, name, exec, ctx, new String[0]))
                .then(argument("args", Arguments.greedyString())
                        .suggests((ctx, b) -> plugin.isEnabled() ? suggest(cmd, name, tab, ctx, b) : b.buildFuture())
                        .executes(ctx -> run(plugin, cmd, name, exec, ctx, ctx.getArgument("args", String.class).split(" ", -1))));
    }

    /** label 은 트리에 붙은 이름(사용자가 친 이름 — 별칭이나 "플러그인:이름" 일 수 있다). */
    private int run(FurnacePlugin plugin, BasicCommand cmd, String label, Timing timing, CommandContext<CommandSource> ctx, String[] args) {
        CommandSender sender = host.sender(ctx.getSource());
        if (refuseDisabled(plugin, ctx)) return 0;
        long t0 = timing.start();
        try {
            cmd.execute(sender, label, args);
        } catch (Throwable t) {
            reportFailure(ctx, t);
            return 0;
        } finally {
            timing.stop(t0);
        }
        return 1;
    }

    private CompletableFuture<Suggestions> suggest(BasicCommand cmd, String label, Timing timing, CommandContext<CommandSource> ctx, SuggestionsBuilder b) {
        String remaining = b.getRemaining();
        String[] args = remaining.split(" ", -1);
        List<String> candidates;
        long t0 = timing.start();
        try {
            candidates = cmd.suggest(host.sender(ctx.getSource()), label, args);
        } catch (Throwable t) {
            log.error(Lang.t("cmd.complete-failed", ctx.getInput()), t);
            return Suggestions.empty();
        } finally {
            timing.stop(t0);
        }
        int lastSpace = remaining.lastIndexOf(' ');
        SuggestionsBuilder off = b.createOffset(b.getStart() + lastSpace + 1);
        String last = args[args.length - 1].toLowerCase(Locale.ROOT);
        for (String c : candidates) if (c.toLowerCase(Locale.ROOT).startsWith(last)) off.suggest(c);
        return off.buildFuture();
    }

    @Override
    public boolean dispatch(CommandSender sender, String commandLine) {
        CommandSource src = host.source(sender);
        // 결과는 콜백으로 흐르므로 여기서는 "큐에 들어갔는가"(접수) 만 돌려준다. 전역 스레드가 아니면 전역으로 넘긴다.
        core().commands().performPrefixedCommand(src, commandLine);
        return true;
    }

    @Override
    public boolean hasCommand(String name) { return dispatcher().getRoot().getChild(name) != null; }

    @Override
    public synchronized void unregisterAll(FurnacePlugin plugin) {
        built.remove(plugin);
        specs.remove(plugin);
        Set<String> names = owned.remove(plugin);
        if (names == null || names.isEmpty()) return;
        for (String n : names) {
            dispatcher().getRoot().removeChild(n);
            restoreVanilla(n);
        }
        resendTrees();
    }

    /** 접속자 모두에게 바뀐 명령 트리를 다시 보낸다(바닐라 sendCommands). */
    private void resendTrees() {
        for (Player p : core().players()) core().commands().sendCommands(p);
    }
}
