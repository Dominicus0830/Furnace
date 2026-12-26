// Paper Commands 등록기(PaperCommands + ApiMirrorRootNode 자리). 플러그인 쪽 진짜 Brigadier 트리를 Furnace API 명령 트리(CommandBuilder)로 바꿔
// 서버 명령 트리에 진짜 노드로 올린다 — 그래서 /execute … run, 리다이렉트·포크, 클라이언트 구문 강조·자동완성이 바닐라 명령과 같은 길을 탄다.
// 같은 플러그인 노드 객체는 늘 같은 명세(= 같은 서버 노드)가 되어 별칭 리다이렉트가 이미 붙은 노드를 가리킨다(Paper unwrappedCached).
// 실행·조건·자동완성·리다이렉트 수정자는 플러그인 함수를 그대로 부르고, 출처는 NMS CommandSourceStack(= Paper PaperCommandSourceStack)이다.
package org.domi.furnace.compat.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.Message;
import com.mojang.brigadier.RedirectModifier;
import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.LongArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.context.ParsedArgument;
import com.mojang.brigadier.context.ParsedCommandNode;
import com.mojang.brigadier.context.StringRange;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import com.mojang.brigadier.tree.ArgumentCommandNode;
import com.mojang.brigadier.tree.CommandNode;
import com.mojang.brigadier.tree.LiteralCommandNode;
import com.mojang.brigadier.tree.RootCommandNode;
import io.papermc.paper.command.brigadier.BasicCommand;
import io.papermc.paper.command.brigadier.CommandRegistrationFlag;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.command.brigadier.argument.CustomArgumentType;
import io.papermc.paper.plugin.configuration.PluginMeta;
import io.papermc.paper.plugin.lifecycle.event.LifecycleEventOwner;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import org.domi.furnace.api.Furnace;
import org.domi.furnace.api.command.CommandBuilder;
import org.domi.furnace.api.command.CommandParseException;
import org.domi.furnace.api.command.CommandRegistry;
import org.domi.furnace.api.command.CommandSourceView;
import org.domi.furnace.api.plugin.FurnacePlugin;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.compat.CompatInternals;
import org.domi.furnace.compat.lifecycle.CompatRegistrar;
import org.domi.furnace.compat.thread.PrimaryThread;

public final class BrigadierCommands implements Commands, CompatRegistrar<LifecycleEventOwner> {

    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger("Furnace");

    private final Furnace server;
    private final long tabTimeoutMillis;
    private final CommandDispatcher<CommandSourceStack> dispatcher;
    /** NMS {@code Commands} 의 디스패처를 받치는 등록기인가(수명주기 문맥이 없고, 주인은 부른 플러그인, 그림자 노드가 서버 노드를 대신한다). */
    private final boolean nms;
    private LifecycleEventOwner currentContext;
    private volatile boolean invalid;
    /** 지금 루트에 붙이는 노드의 주인(register(PluginMeta, …) 는 그 플러그인, 날 dispatcher.register 는 처리기 주인). */
    private FurnacePlugin registering;

    /** 플러그인 노드 ↔ 명세(정체). */
    private final Map<CommandNode<CommandSourceStack>, CommandBuilder> specs = Collections.synchronizedMap(new IdentityHashMap<>());
    private final Map<CommandBuilder, CommandNode<CommandSourceStack>> nodes = Collections.synchronizedMap(new IdentityHashMap<>());
    /** 이 등록기로 루트에 붙인 노드(이름 → 처음 붙인 노드 — 같은 이름은 서버에서 합쳐진다). */
    private final Map<String, CommandNode<CommandSourceStack>> roots = Collections.synchronizedMap(new LinkedHashMap<>());

    public BrigadierCommands(Furnace server) { this(server, 1000); }

    /** @param tabTimeoutMillis 연결 스레드가 전역 스레드의 자동완성 결과를 기다리는 한도(옛 명령과 같다) */
    public BrigadierCommands(Furnace server, long tabTimeoutMillis) {
        this(server, tabTimeoutMillis, false);
    }

    private BrigadierCommands(Furnace server, long tabTimeoutMillis, boolean nms) {
        this.server = server;
        this.tabTimeoutMillis = tabTimeoutMillis;
        this.nms = nms;
        this.dispatcher = nms ? new NmsDispatcher(new MirrorRoot()) : new CommandDispatcher<>(new MirrorRoot());
    }

    /**
     * 바닐라 {@code Commands#getDispatcher} 자리의 등록기(Paper 의 {@code MinecraftServer.getCommands().getDispatcher()} — 바닐라 디스패처 그 자체).
     * 루트에 붙인 노드는 부른 플러그인 것으로 서버 트리에 올라가고, 서버의 다른 명령은 루트마다 그림자 노드로 보인다. 파싱·실행·자동완성은 서버 트리로 한다.
     * 수명주기 등록기와 달리 무효화되지 않는다.
     */
    public static BrigadierCommands nms(Furnace server) { return new BrigadierCommands(server, 1000, true); }

    private CommandRegistry registry() { return server.commands(); }

    // ------------------------------------------------------------------ 등록기 문맥

    @Override
    public void setCurrentContext(LifecycleEventOwner owner) { this.currentContext = owner; }

    @Override
    public void invalidate() { this.invalid = true; }

    /** 다시 쓸 수 있게(Paper setValid — RELOAD 때). */
    public void setValid() { this.invalid = false; }

    @Override
    public CommandDispatcher<CommandSourceStack> getDispatcher() {
        if (invalid) throw new IllegalStateException("cannot access the dispatcher in this context");
        return dispatcher;
    }

    // ------------------------------------------------------------------ 등록(Paper PaperCommands 와 같은 규칙)

    @Override
    public Set<String> register(LiteralCommandNode<CommandSourceStack> node, String description, Collection<String> aliases) {
        return register(Objects.requireNonNull(currentContext, "No lifecycle owner context is set").getPluginMeta(), node, description, aliases);
    }

    @Override
    public Set<String> register(PluginMeta pluginMeta, LiteralCommandNode<CommandSourceStack> node, String description, Collection<String> aliases) {
        return registerWithFlags(pluginMeta, node, description, aliases, Set.of());
    }

    @Override
    public Set<String> registerWithFlags(PluginMeta pluginMeta, LiteralCommandNode<CommandSourceStack> node, String description,
                                         Collection<String> aliases, Set<CommandRegistrationFlag> flags) {
        boolean flatten = flags.contains(CommandRegistrationFlag.FLATTEN_ALIASES);
        String identifier = pluginMeta.getName().toLowerCase(Locale.ROOT);
        String literal = node.getLiteral();
        FurnacePlugin before = registering;
        registering = pluginOf(pluginMeta.getName());
        try {
            LiteralCommandNode<CommandSourceStack> pluginLiteral = copyAs(identifier + ":" + literal, node);   // 네임스페이스 붙은 것이 진짜 루트
            Set<String> labels = new HashSet<>(aliases.size() * 2 + 2);
            if (registerIntoDispatcher(pluginLiteral, true)) labels.add(pluginLiteral.getLiteral());
            if (registerRedirect(literal, pluginLiteral, true, flatten)) labels.add(literal);   // 플러그인 명령은 바닐라 명령을 덮는다
            List<String> registeredAliases = new ArrayList<>(aliases.size() * 2);
            for (String alias : aliases) {
                if (registerRedirect(alias, pluginLiteral, false, flatten)) registeredAliases.add(alias);
                if (registerRedirect(identifier + ":" + alias, pluginLiteral, false, flatten)) registeredAliases.add(identifier + ":" + alias);
            }
            labels.addAll(registeredAliases);
            return labels.isEmpty() ? Collections.emptySet() : Collections.unmodifiableSet(labels);
        } finally {
            registering = before;
        }
    }

    /** Paper registerRedirect: 자식이 없거나 FLATTEN 이면 자식을 그대로 단 새 이름, 아니면 진짜 루트로 리다이렉트하는 이름. */
    private boolean registerRedirect(String aliasLiteral, LiteralCommandNode<CommandSourceStack> redirectTo, boolean override, boolean flatten) {
        LiteralCommandNode<CommandSourceStack> redirect;
        if (redirectTo.getChildren().isEmpty() || flatten) {
            redirect = Commands.literal(aliasLiteral).executes(redirectTo.getCommand()).requires(redirectTo.getRequirement()).build();
            for (CommandNode<CommandSourceStack> child : redirectTo.getChildren()) redirect.addChild(child);
        } else {
            redirect = Commands.literal(aliasLiteral).executes(redirectTo.getCommand()).redirect(redirectTo).requires(redirectTo.getRequirement()).build();
        }
        return registerIntoDispatcher(copyAs(aliasLiteral, redirect), override);
    }

    /** Paper registerIntoDispatcher: 바닐라 명령은 늘 덮고, 플러그인 명령은 덮어쓰기일 때만 덮는다. 합치지 않는다. */
    private boolean registerIntoDispatcher(LiteralCommandNode<CommandSourceStack> node, boolean override) {
        RootCommandNode<CommandSourceStack> root = getDispatcher().getRoot();
        String name = node.getLiteral();
        CommandRegistry.RootKind kind = registry().rootKind(name);
        if (kind == CommandRegistry.RootKind.VANILLA) {
            if (org.domi.furnace.api.internal.PaperServerCommands.NAMES.contains(name)) return false;   // Paper 는 서버 명령이 남는다
            override = true;
        }
        if (kind == CommandRegistry.RootKind.NONE || override) {
            if (override && kind != CommandRegistry.RootKind.NONE) {
                registry().removeRoot(owner(), name);
                roots.remove(name);
            }
            root.addChild(node);
            return true;
        }
        return false;
    }

    /** Paper PluginCommandNode: 같은 실행·조건·리다이렉트에 이름만 다른 노드(자식은 같은 객체). */
    private static LiteralCommandNode<CommandSourceStack> copyAs(String literal, LiteralCommandNode<CommandSourceStack> src) {
        LiteralCommandNode<CommandSourceStack> n = new LiteralCommandNode<>(literal, src.getCommand(), src.getRequirement(), src.getRedirect(),
                src.getRedirectModifier(), src.isFork());
        for (CommandNode<CommandSourceStack> child : src.getChildren()) n.addChild(child);
        return n;
    }

    @Override
    public Set<String> register(String label, String description, Collection<String> aliases, BasicCommand basicCommand) {
        return register(Objects.requireNonNull(currentContext, "No lifecycle owner context is set").getPluginMeta(), label, description, aliases, basicCommand);
    }

    /** Paper: 이름 + 남은 줄 하나(greedy "args"). 자동완성은 빈 칸으로 나눈 인자(끝이 빈 칸이면 빈 인자 하나 더), 후보 자리는 마지막 빈 칸 뒤. */
    @Override
    public Set<String> register(PluginMeta pluginMeta, String label, String description, Collection<String> aliases, BasicCommand basicCommand) {
        LiteralCommandNode<CommandSourceStack> node = Commands.literal(label)
                .requires(stack -> basicCommand.canUse(stack.getSender()))
                .then(Commands.argument("args", StringArgumentType.greedyString())
                        .suggests((context, builder) -> {
                            String remaining = builder.getRemaining();
                            String[] args = splitWhitespace(remaining);
                            if (remaining.endsWith(" ")) {
                                args = java.util.Arrays.copyOf(args, args.length + 1);
                                args[args.length - 1] = "";
                            }
                            SuggestionsBuilder offset = builder.createOffset(builder.getInput().lastIndexOf(' ') + 1);
                            for (String s : basicCommand.suggest(context.getSource(), args)) offset.suggest(s);
                            return offset.buildFuture();
                        })
                        .executes(stack -> {
                            basicCommand.execute(stack.getSource(), LegacyCommands.splitLine(stack.getArgument("args", String.class)));
                            return Command.SINGLE_SUCCESS;
                        }))
                .executes(stack -> {
                    basicCommand.execute(stack.getSource(), new String[0]);
                    return Command.SINGLE_SUCCESS;
                })
                .build();
        return register(pluginMeta, node, description, aliases);
    }

    /** commons-lang StringUtils.split(String): 공백 문자(Character.isWhitespace)로 나누고 빈 조각은 버린다. */
    static String[] splitWhitespace(String s) {
        List<String> out = new ArrayList<>();
        int start = -1;
        for (int i = 0; i < s.length(); i++) {
            if (Character.isWhitespace(s.charAt(i))) {
                if (start >= 0) {
                    out.add(s.substring(start, i));
                    start = -1;
                }
            } else if (start < 0) {
                start = i;
            }
        }
        if (start >= 0) out.add(s.substring(start));
        return out.toArray(new String[0]);
    }

    // ------------------------------------------------------------------ 거울 루트

    /** 플러그인 쪽 dispatcher 의 루트: 붙인 노드를 바꿔 서버 루트에 올린다(Brigadier addChild 처럼 같은 이름이면 합친다). */
    private final class MirrorRoot extends RootCommandNode<CommandSourceStack> {
        @Override
        public void addChild(CommandNode<CommandSourceStack> node) {
            if (node instanceof ShadowNode) return;   // 서버 노드를 그 자리에 다시 붙이기 = 자기 자신과 합치기(Paper unwrapNode 뒤 바닐라 addChild)
            if (!(node instanceof LiteralCommandNode<CommandSourceStack>)) {
                throw new IllegalArgumentException("Only literal nodes can be added to the root of the command tree: " + node);
            }
            CommandBuilder spec = convert(node);
            registry().addRoot(owner(), spec);
            roots.putIfAbsent(node.getName(), node);
        }

        /** Paper Brigadier 의 {@code removeCommand}({@link BrigadierPatch}): 서버 루트에서 그 이름을 내린다(주인을 가리지 않는다). */
        public void removeCommand(String name) {
            registry().removeRoot(callerPlugin(), name);
            roots.remove(name);
            shadows.remove(name);
        }

        /** Paper ApiMirrorRootNode: 서버 루트의 자식 전부. 이 등록기가 붙인 노드는 그대로, 나머지(바닐라·다른 곳의 명령)는 이름뿐인 그림자 노드다. */
        @Override
        public Collection<CommandNode<CommandSourceStack>> getChildren() {
            List<CommandNode<CommandSourceStack>> out = new ArrayList<>();
            for (String name : registry().rootNames()) {
                CommandNode<CommandSourceStack> n = getChild(name);
                if (n != null) out.add(n);
            }
            return out;
        }

        @Override
        public CommandNode<CommandSourceStack> getChild(String name) {
            CommandNode<CommandSourceStack> own = roots.get(name);
            if (own != null && registry().rootKind(name) != CommandRegistry.RootKind.NONE) return own;
            if (registry().rootKind(name) == CommandRegistry.RootKind.NONE) return null;
            return shadows.computeIfAbsent(name, n -> nms ? new NmsShadowNode(n) : new ShadowNode(n));
        }
    }

    private final Map<String, CommandNode<CommandSourceStack>> shadows = new java.util.concurrent.ConcurrentHashMap<>();

    private FurnacePlugin owner() {
        if (registering != null) return registering;
        if (nms || currentContext == null) {
            // Paper 의 바닐라 디스패처에는 주인이 없다 — Furnace 는 부른 플러그인에 묶어 그 플러그인이 꺼지면 같이 내린다.
            // 처리기에서 얻은 dispatcher 를 들고 있다가 나중에 직접 붙이는 플러그인도 같다(Paper ApiMirrorRootNode 는 언제든 받는다)
            FurnacePlugin caller = callerPlugin();
            if (caller == null) throw new IllegalStateException("Commands can only be added to the server command dispatcher from a plugin");
            return caller;
        }
        return pluginOf(currentContext.getPluginMeta().getName());
    }

    /** 스택에서 가장 가까운 플러그인(없으면 null). */
    private static FurnacePlugin callerPlugin() {
        return StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE).walk(frames -> frames
                .map(f -> (FurnacePlugin) org.domi.furnace.compat.paper.PluginLoaders.of(f.getDeclaringClass().getClassLoader()))
                .filter(Objects::nonNull)
                .findFirst()
                .orElse(null));
    }

    private static FurnacePlugin pluginOf(String name) {
        org.bukkit.plugin.Plugin p = org.bukkit.Bukkit.getPluginManager().getPlugin(name);
        if (p == null) throw new IllegalArgumentException("Unknown plugin: " + name);
        FurnacePlugin fp = org.domi.furnace.compat.paper.PluginLoaders.of(p.getClass().getClassLoader());
        if (fp == null) throw new IllegalArgumentException("Plugin " + name + " is not loaded by Furnace");
        return fp;
    }

    // ------------------------------------------------------------------ 노드 변환(Paper ApiMirrorRootNode.convertFromPureBrigNode)

    CommandBuilder convert(CommandNode<CommandSourceStack> node) {
        CommandBuilder hit = specs.get(node);
        if (hit != null) return hit;
        CommandBuilder spec;
        if (node instanceof ShadowNode) {
            return CommandBuilder.serverCommand(node.getName());   // Paper unwrapNode: 그림자는 그 서버 노드 그대로(리다이렉트 대상)
        } else if (nms && node == dispatcher.getRoot()) {
            return CommandBuilder.serverRoot();   // 바닐라 디스패처 루트로 잇는 리다이렉트(/execute … run 꼴)
        } else if (node instanceof LiteralCommandNode<CommandSourceStack> literal) {
            spec = CommandBuilder.literal(literal.getLiteral());
        } else if (node instanceof ArgumentCommandNode<CommandSourceStack, ?> arg) {
            ArgumentType<?> type = arg.getType();
            SuggestionProvider<CommandSourceStack> typeSuggestions = null;
            CommandBuilder.ArgType argType;
            if (type instanceof CustomArgumentType<?, ?> custom) {
                if (overridesListSuggestions(custom)) typeSuggestions = custom::listSuggestions;
                CommandBuilder.ArgType client = clientType(custom.getNativeType());
                if (client == null) {
                    throw new IllegalArgumentException("Custom argument type was passed, this was not a recognized type to send to the client! "
                            + "You must only pass vanilla arguments or primitive brig args in the wrapper!");
                }
                argType = CommandBuilder.ArgType.custom(client, reader -> parseCustom(custom, reader));
            } else if (type instanceof io.papermc.paper.command.brigadier.argument.VanillaArgumentProviderImpl.NativeWrapperArgumentType<?> wrapper) {
                // Paper: 노드 자동완성이 없으면 바닐라 형의 것(서버가 바로 준다)
                argType = CommandBuilder.ArgType.custom(wrapper.furnaceType(), reader -> parseCustom(wrapper, reader));
            } else {
                argType = primitive(type);
                if (argType == null) {
                    // 바닐라(NMS) 인자 형: 클라이언트·자동완성은 서버의 같은 형. 값은 그 형이 손수 읽는 NMS 값(Paper 처럼 EntityArgument.getPlayers 등이 받는다) —
                    // 읽기가 아직 서지 않은 형은 API 값(user-todo 2026-12-19-nms-command-dispatcher)
                    CommandBuilder.ArgType vanilla = NativeArgumentTypes.furnaceType(type);
                    argType = vanilla != null && NativeArgumentTypes.readsNmsValue(type) ? CommandBuilder.ArgType.custom(vanilla, reader -> parseCustom(type, reader)) : vanilla;
                }
                if (argType == null) throw new IllegalArgumentException("Custom unknown argument type was passed, should be wrapped inside an CustomArgumentType.");
            }
            spec = CommandBuilder.argument(arg.getName(), argType);
            // 노드에 자동완성이 있으면 형의 자동완성은 쓰지 않는다(Paper)
            SuggestionProvider<CommandSourceStack> provider = arg.getCustomSuggestions() != null ? arg.getCustomSuggestions() : typeSuggestions;
            if (provider != null) spec.suggests((CommandBuilder.ContextSuggester) (ctx, input, start) -> suggest(provider, ctx, input, start));
        } else {
            throw new IllegalArgumentException("Unknown command node passed. Don't know how to unwrap this.");
        }
        // 자식·리다이렉트보다 먼저 — 순환 리다이렉트도 끝난다
        specs.put(node, spec);
        nodes.put(spec, node);
        if (node.getRequirement() != null) {
            java.util.function.Predicate<CommandSourceStack> req = node.getRequirement();
            spec.requiresSource(view -> req.test(source(view)));
        }
        if (node.getCommand() != null) {
            Command<CommandSourceStack> cmd = node.getCommand();
            spec.executes(ctx -> run(cmd, ctx));
        }
        if (node.getRedirect() != null) {
            RedirectModifier<CommandSourceStack> m = node.getRedirectModifier();
            spec.forward(convert(node.getRedirect()), m == null ? null : ctx -> modify(m, ctx), node.isFork());
        }
        for (CommandNode<CommandSourceStack> child : node.getChildren()) spec.then(convert(child));
        return spec;
    }

    /** Paper: listSuggestions 를 CustomArgumentType 기본 그대로 두었는가. */
    private static boolean overridesListSuggestions(CustomArgumentType<?, ?> type) {
        try {
            return type.getClass().getMethod("listSuggestions", CommandContext.class, SuggestionsBuilder.class).getDeclaringClass() != CustomArgumentType.class;
        } catch (NoSuchMethodException e) {
            throw new IllegalStateException("Could not determine if the custom argument type " + type + " overrides listSuggestions", e);
        }
    }

    /** CustomArgumentType 의 바탕 형 → 클라이언트에 보일 API 형: 허용 목록의 기본 형이나 ArgumentTypes 의 바닐라 형. 아니면 null. */
    static CommandBuilder.ArgType clientType(ArgumentType<?> t) {
        if (t instanceof io.papermc.paper.command.brigadier.argument.VanillaArgumentProviderImpl.NativeWrapperArgumentType<?> wrapper) return wrapper.furnaceType();
        CommandBuilder.ArgType p = primitive(t);
        return p != null ? p : NativeArgumentTypes.furnaceType(t);
    }

    /** Paper 허용 목록의 Brigadier 기본 형(정확히 그 클래스) → API 형. 아니면 null. */
    static CommandBuilder.ArgType primitive(ArgumentType<?> t) {
        Class<?> c = t.getClass();
        if (c == BoolArgumentType.class) return CommandBuilder.ArgType.bool();
        if (c == IntegerArgumentType.class) {
            IntegerArgumentType i = (IntegerArgumentType) t;
            return CommandBuilder.ArgType.integer(i.getMinimum(), i.getMaximum());
        }
        if (c == LongArgumentType.class) {
            LongArgumentType l = (LongArgumentType) t;
            return CommandBuilder.ArgType.longInt(l.getMinimum(), l.getMaximum());
        }
        if (c == FloatArgumentType.class) {
            FloatArgumentType f = (FloatArgumentType) t;
            return CommandBuilder.ArgType.floating(f.getMinimum(), f.getMaximum());
        }
        if (c == DoubleArgumentType.class) {
            DoubleArgumentType d = (DoubleArgumentType) t;
            return CommandBuilder.ArgType.decimal(d.getMinimum(), d.getMaximum());
        }
        if (c == StringArgumentType.class) {
            return switch (((StringArgumentType) t).getType()) {
                case SINGLE_WORD -> CommandBuilder.ArgType.word();
                case QUOTABLE_PHRASE -> CommandBuilder.ArgType.string();
                case GREEDY_PHRASE -> CommandBuilder.ArgType.greedy();
            };
        }
        return null;
    }

    // ------------------------------------------------------------------ 플러그인 함수 부르기

    private Object parseCustom(ArgumentType<?> type, CommandBuilder.ArgReader reader) {
        StringReader sr = new StringReader(reader.input());
        sr.setCursor(reader.cursor());
        try (PrimaryThread.Scope ignored = onGlobal() ? PrimaryThread.enter() : null) {
            // Paper: CustomArgumentType 은 출처를 받는 parse 를 부른다(기본 구현은 출처 없는 parse)
            Object v = type instanceof CustomArgumentType<?, ?> custom && reader.source() != null
                    ? custom.parse(sr, source(reader.source())) : type.parse(sr);
            reader.cursor(sr.getCursor());
            return v;
        } catch (CommandSyntaxException e) {
            throw parseError(e);
        }
    }

    private int run(Command<CommandSourceStack> cmd, CommandBuilder.Context ctx) {
        CommandContext<CommandSourceStack> c = context(ctx, cmd);
        try (PrimaryThread.Scope ignored = PrimaryThread.enter()) {
            return cmd.run(c);
        } catch (CommandSyntaxException e) {
            throw parseError(e);
        }
    }

    private Collection<CommandSourceView> modify(RedirectModifier<CommandSourceStack> m, CommandBuilder.Context ctx) {
        CommandContext<CommandSourceStack> c = context(ctx, commandOf(ctx));
        Collection<CommandSourceStack> out;
        try (PrimaryThread.Scope ignored = PrimaryThread.enter()) {
            out = m.apply(c);
        } catch (CommandSyntaxException e) {
            throw parseError(e);
        }
        if (out == null) return List.of();
        List<CommandSourceView> views = new ArrayList<>(out.size());
        for (CommandSourceStack s : out) views.add(view(s));
        return views;
    }

    /** 자동완성은 Paper 처럼 주 스레드(전역)에서 부른다 — 연결 스레드에서 오면 넘기고 시간 제한까지 기다린다. */
    private CompletableFuture<List<CommandBuilder.Suggestion>> suggest(SuggestionProvider<CommandSourceStack> provider, CommandBuilder.Context ctx,
                                                                       String input, int start) {
        CompletableFuture<Suggestions> f;
        if (onGlobal() || PrimaryThread.isPrimary()) {
            f = callProvider(provider, ctx, input, start);
        } else {
            f = CompletableFuture.supplyAsync(() -> callProvider(provider, ctx, input, start), r -> server.scheduler().global().execute(r))
                    .thenCompose(x -> x)
                    .orTimeout(tabTimeoutMillis, TimeUnit.MILLISECONDS)
                    .exceptionally(t -> {
                        Throwable c = t instanceof java.util.concurrent.CompletionException && t.getCause() != null ? t.getCause() : t;
                        if (!(c instanceof java.util.concurrent.TimeoutException)) throw t instanceof RuntimeException r ? r : new java.util.concurrent.CompletionException(c);
                        LOG.warn(org.domi.furnace.compat.i18n.CompatLang.t("compat.tab-timeout", tabTimeoutMillis, input));
                        return new Suggestions(StringRange.at(start), List.of());
                    });
        }
        return f.thenApply(BrigadierCommands::suggestions);
    }

    private CompletableFuture<Suggestions> callProvider(SuggestionProvider<CommandSourceStack> provider, CommandBuilder.Context ctx, String input, int start) {
        CommandContext<CommandSourceStack> c = context(ctx, commandOf(ctx));
        try (PrimaryThread.Scope ignored = PrimaryThread.enter()) {
            CompletableFuture<Suggestions> f = provider.getSuggestions(c, new SuggestionsBuilder(input, start));
            return f == null ? Suggestions.empty() : f;
        } catch (CommandSyntaxException e) {
            throw parseError(e);
        }
    }

    private static List<CommandBuilder.Suggestion> suggestions(Suggestions s) {
        if (s == null || s.isEmpty()) return List.of();
        List<CommandBuilder.Suggestion> out = new ArrayList<>(s.getList().size());
        for (com.mojang.brigadier.suggestion.Suggestion x : s.getList()) {
            Text tooltip = x.getTooltip() == null ? null : text(x.getTooltip());
            boolean integer = x instanceof com.mojang.brigadier.suggestion.IntegerSuggestion;
            out.add(new CommandBuilder.Suggestion(x.getRange().getStart(), x.getRange().getEnd(), x.getText(), tooltip, integer));
        }
        return out;
    }

    private boolean onGlobal() { return PrimaryThread.isGlobalThread(server); }

    // ------------------------------------------------------------------ 문맥·출처

    /** 서버 문맥 → 플러그인 CommandContext(인자·지나온 노드·범위·리다이렉트 사슬). */
    private CommandContext<CommandSourceStack> context(CommandBuilder.Context ctx, Command<CommandSourceStack> command) {
        Map<String, ParsedArgument<CommandSourceStack, ?>> args = new LinkedHashMap<>();
        for (Map.Entry<String, CommandBuilder.ParsedArg> e : ctx.arguments().entrySet()) {
            CommandBuilder.ParsedArg a = e.getValue();
            args.put(e.getKey(), new ParsedArgument<>(a.start(), a.end(), a.value()));
        }
        List<ParsedCommandNode<CommandSourceStack>> parsed = new ArrayList<>();
        CommandNode<CommandSourceStack> last = null;
        for (CommandBuilder.ParsedNode p : ctx.nodes()) {
            CommandNode<CommandSourceStack> n = p.spec() == null ? null : nodes.get(p.spec());
            if (n == null) n = new ShadowNode(p.name());
            parsed.add(new ParsedCommandNode<>(n, new StringRange(p.start(), p.end())));
            last = n;
        }
        CommandBuilder.Context childCtx = ctx.child();
        CommandContext<CommandSourceStack> child = childCtx == null ? null : context(childCtx, commandOf(childCtx));
        RedirectModifier<CommandSourceStack> modifier = last == null || last instanceof ShadowNode ? null : last.getRedirectModifier();
        return new CommandContext<>(source(ctx.source()), ctx.input(), args, command, dispatcher.getRoot(), parsed,
                new StringRange(ctx.rangeStart(), ctx.rangeEnd()), child, modifier, ctx.forked());
    }

    /** 문맥의 실행기(Brigadier: 마지막으로 읽은 실행기 있는 노드의 것). */
    private Command<CommandSourceStack> commandOf(CommandBuilder.Context ctx) {
        Command<CommandSourceStack> cmd = null;
        for (CommandBuilder.ParsedNode p : ctx.nodes()) {
            CommandNode<CommandSourceStack> n = p.spec() == null ? null : nodes.get(p.spec());
            if (n != null && n.getCommand() != null) cmd = n.getCommand();
        }
        return cmd;
    }

    /** 실행 자리 → NMS 출처(= Paper CommandSourceStack). */
    static CommandSourceStack source(CommandSourceView view) {
        return (CommandSourceStack) (Object) net.minecraft.commands.CommandSourceStack.furnaceOf(view);
    }

    /** NMS 출처 → 실행 자리(서버가 준 자리로 만든 것이면 그 자리 그대로, with* 로 바꿨으면 바꾼 값을 얹은 자리). */
    public static CommandSourceView view(CommandSourceStack s) {
        return s instanceof net.minecraft.commands.CommandSourceStack nms ? view(s, nms.furnaceView(), nms.furnacePermissionOverride(), nms.furnaceMoved()) : view(s, null, null, false);
    }

    /** 선택자를 푸는 자리: Paper {@code EntitySelector.checkPermissions} 가 허락하는 출처면 서버의 단계 2 확인도 지난다. */
    public static CommandSourceView selectorView(CommandSourceStack s) {
        return s instanceof net.minecraft.commands.CommandSourceStack nms && org.domi.furnace.compat.nms.NmsSelectors.allowSelectors(nms)
                ? view(s, nms.furnaceView(), Math.max(2, org.domi.furnace.compat.nms.NmsSelectors.permissionLevel(nms)), nms.furnaceMoved()) : view(s);
    }

    private static CommandSourceView view(CommandSourceStack s, CommandSourceView base, Integer permission, boolean moved) {
        if (base != null && !moved && (permission == null || base.permissionLevel().orElse(-1) == permission)) return base;
        var level = permission == null ? java.util.OptionalInt.empty() : java.util.OptionalInt.of(permission);
        org.bukkit.Location l = s.getLocation();
        org.domi.furnace.api.command.CommandSender sender = org.domi.furnace.compat.paper.Compat.furnaceSender(s.getSender());
        org.bukkit.entity.Entity executor = s.getExecutor();
        org.domi.furnace.api.world.World world = l.getWorld() == null ? null
                : org.domi.furnace.compat.paper.Compat.furnaceWorld(((org.bukkit.craftbukkit.CraftWorld) l.getWorld()).furnaceHandle().dimension());
        org.domi.furnace.api.entity.Entity ex = executor instanceof org.bukkit.craftbukkit.entity.CraftEntity ce ? ce.furnaceHandle() : null;
        return new CommandSourceView() {
            public org.domi.furnace.api.command.CommandSender sender() { return sender; }
            public org.domi.furnace.api.world.World world() { return world; }
            public double x() { return l.getX(); }
            public double y() { return l.getY(); }
            public double z() { return l.getZ(); }
            public float yaw() { return l.getYaw(); }
            public float pitch() { return l.getPitch(); }
            public org.domi.furnace.api.entity.Entity executor() { return ex; }
            public java.util.OptionalInt permissionLevel() { return level; }
            public CommandSourceView base() { return base; }
        };
    }

    /** API 오류 → Brigadier 오류(문구·입력·커서 그대로, 바닐라 오류처럼 문구는 글 메시지). */
    public static CommandSyntaxException syntaxError(CommandParseException e) {
        com.mojang.brigadier.Message m = org.domi.furnace.compat.nms.NmsBrigadier.message(net.minecraft.network.chat.Component.fromFurnace(e.text()));
        com.mojang.brigadier.exceptions.SimpleCommandExceptionType type = new com.mojang.brigadier.exceptions.SimpleCommandExceptionType(m);
        return e.input() == null || e.cursor() < 0 ? new CommandSyntaxException(type, m) : new CommandSyntaxException(type, m, e.input(), e.cursor());
    }

    /** API 자동완성 후보 → Brigadier 후보 묶음(범위는 후보들을 덮는 것, Brigadier Suggestions.create). */
    public static Suggestions suggestions(String input, List<CommandBuilder.Suggestion> list) {
        List<com.mojang.brigadier.suggestion.Suggestion> out = new ArrayList<>(list.size());
        for (CommandBuilder.Suggestion x : list) {
            StringRange r = StringRange.between(x.start(), x.end());
            com.mojang.brigadier.Message tip = x.tooltip() == null ? null
                    : org.domi.furnace.compat.nms.NmsBrigadier.message(net.minecraft.network.chat.Component.fromFurnace(x.tooltip()));
            out.add(x.integer() ? new com.mojang.brigadier.suggestion.IntegerSuggestion(r, Integer.parseInt(x.text()), tip)
                    : new com.mojang.brigadier.suggestion.Suggestion(r, x.text(), tip));
        }
        return Suggestions.create(input, out);
    }

    /** Brigadier 오류 → API 오류(문구·입력·커서 그대로). */
    static CommandParseException parseError(CommandSyntaxException e) {
        return new CommandParseException(text(e.getRawMessage()), e.getInput(), e.getInput() == null ? -1 : e.getCursor());
    }

    /** Brigadier 메시지 → 글. 바닐라 번역 글(NMS 오류)은 그 글 그대로, 그 밖은 getString(). */
    public static Text text(Message m) {
        if (m instanceof org.domi.furnace.compat.nms.NmsBrigadier.ComponentMessage cm) return net.minecraft.network.chat.Component.furnace(cm.component());
        if (m instanceof net.minecraft.network.chat.Component c) return net.minecraft.network.chat.Component.furnace(c);
        return Text.text(m.getString());
    }

    /**
     * Paper ShadowBrigNode 자리: 이 등록기가 만들지 않은 서버 노드(예: /execute 앞부분)를 문맥에 보일 때 쓰는 이름뿐인 노드. 실행·자식은 없다.
     */
    static class ShadowNode extends LiteralCommandNode<CommandSourceStack> {
        ShadowNode(String name) { this(name, context -> 0, s -> false); }

        ShadowNode(String name, Command<CommandSourceStack> command, java.util.function.Predicate<CommandSourceStack> requirement) {
            super(name, command, requirement, null, null, false);
        }

        @Override
        public Collection<CommandNode<CommandSourceStack>> getChildren() { throw new UnsupportedOperationException("Cannot retrieve children from this node."); }

        @Override
        public CommandNode<CommandSourceStack> getChild(String name) { throw new UnsupportedOperationException("Cannot retrieve children from this node."); }

        @Override
        public void addChild(CommandNode<CommandSourceStack> node) { throw new UnsupportedOperationException("Cannot modify children for this node."); }
    }

    // ------------------------------------------------------------------ NMS 디스패처(바닐라 Commands.dispatcher 자리)

    /**
     * NMS 디스패처 루트 아래 서버 명령(바닐라·Paper API·Bukkit 명령) 하나. Paper 에서는 진짜 바닐라 노드라 실행·조건이 그 명령 그대로다 —
     * 여기서는 조건은 서버 노드의 {@code canUse}, 실행은 그 줄을 서버가 돌린다. 리다이렉트 대상이 되면 서버 노드 그대로 잇는다({@link #convert}).
     * 자식은 보이지 않고(빈 목록), 붙인 자식은 서버 노드에 합친다(바닐라 addChild 와 같다 — 실행기는 그대로, 자식만 더해진다).
     */
    private final class NmsShadowNode extends ShadowNode {
        NmsShadowNode(String name) {
            super(name, context -> executeLine(context.getInput().substring(context.getRange().getStart()), context.getSource()),
                    source -> CompatInternals.get().canUseCommand(name, view(source), permissionOf(source)));
        }

        @Override
        public Collection<CommandNode<CommandSourceStack>> getChildren() { return List.of(); }

        @Override
        public CommandNode<CommandSourceStack> getChild(String name) { return null; }

        @Override
        public void addChild(CommandNode<CommandSourceStack> node) {
            FurnacePlugin owner = owner();
            FurnacePlugin before = registering;
            registering = owner;
            try {
                registry().addRoot(owner, CommandBuilder.literal(getLiteral()).then(convert(node)));
            } finally {
                registering = before;
            }
        }
    }

    /** NMS 출처의 권한 단계(서버가 준 자리면 그 자리의 것 — -1). */
    static int permissionOf(CommandSourceStack s) {
        if (!(s instanceof net.minecraft.commands.CommandSourceStack nms)) return -1;
        if (nms.furnacePermissionOverride() != null) return nms.furnacePermissionOverride();
        if (nms.furnaceView() != null) return -1;
        return org.domi.furnace.compat.nms.NmsServerFields.stackPermissionLevel(nms);
    }

    private static boolean silentOf(CommandSourceStack s) {
        return s instanceof net.minecraft.commands.CommandSourceStack nms && nms.furnaceSilentOverride();
    }

    /** 명령 한 줄(앞 '/' 없이)을 서버 트리로 그 자리에서 읽고 실행한다(바닐라 디스패처 execute). */
    static int executeLine(String line, CommandSourceStack source) throws CommandSyntaxException {
        try {
            return CompatInternals.get().executeCommand(line, view(source), permissionOf(source), silentOf(source));
        } catch (CommandParseException e) {
            throw syntaxError(e);
        }
    }

    /** 명령 한 줄을 서버 명령 큐로(바닐라 Commands#performPrefixedCommand — 실패는 출처에 빨간 문구). */
    public static void performLine(String line, CommandSourceStack source) {
        CompatInternals.get().performCommand(line, view(source), permissionOf(source), silentOf(source));
    }

    /**
     * 바닐라 디스패처 자리. 루트는 거울(등록은 서버 트리로)이고, 서버 트리가 정답이므로 읽기·실행·자동완성은 줄 그대로 서버가 한다 —
     * 이 디스패처로 붙인 플러그인 명령도 서버 트리에 있으므로 같은 길이다(Paper: 바닐라 디스패처 하나에 모두 있다).
     * 읽기 결과에는 첫 낱말의 루트 노드(이 등록기 것이면 그 노드, 아니면 그림자)와 서버가 낸 오류(문구·커서)를 담는다.
     */
    private final class NmsDispatcher extends CommandDispatcher<CommandSourceStack> {
        NmsDispatcher(RootCommandNode<CommandSourceStack> root) { super(root); }

        @Override
        public com.mojang.brigadier.ParseResults<CommandSourceStack> parse(String command, CommandSourceStack source) {
            return parse(new StringReader(command), source);
        }

        @Override
        public com.mojang.brigadier.ParseResults<CommandSourceStack> parse(StringReader command, CommandSourceStack source) {
            String input = command.getString();
            int start = command.getCursor();
            String line = input.substring(start);
            int space = line.indexOf(' ');
            String head = space < 0 ? line : line.substring(0, space);
            CommandNode<CommandSourceStack> rootChild = head.isEmpty() ? null : getRoot().getChild(head);
            com.mojang.brigadier.context.CommandContextBuilder<CommandSourceStack> ctx =
                    new com.mojang.brigadier.context.CommandContextBuilder<>(this, source, getRoot(), start);
            StringReader reader = new StringReader(command);
            CommandParseException error = CompatInternals.get().parseCommand(line, view(source), permissionOf(source));
            if (error == null) {
                if (rootChild != null) ctx.withNode(rootChild, StringRange.between(start, input.length()));
                ctx.withCommand(c -> executeLine(c.getInput().substring(c.getRange().getStart()), c.getSource()));
                reader.setCursor(input.length());
                return new com.mojang.brigadier.ParseResults<>(ctx, reader, Map.of());
            }
            int cursor = error.cursor() < 0 ? start : Math.min(input.length(), start + error.cursor());
            reader.setCursor(cursor);
            if (rootChild != null && cursor > start + head.length()) ctx.withNode(rootChild, StringRange.between(start, start + head.length()));
            CommandSyntaxException e = syntaxError(new CommandParseException(error.text(), input, cursor));
            return new com.mojang.brigadier.ParseResults<>(ctx, reader, Map.of(rootChild != null ? rootChild : getRoot(), e));
        }

        /** Brigadier execute: 다 읽히지 않았으면 같은 오류, 아니면 그 줄을 서버가 실행한다. */
        @Override
        public int execute(com.mojang.brigadier.ParseResults<CommandSourceStack> parse) throws CommandSyntaxException {
            if (parse.getReader().canRead()) {
                if (parse.getExceptions().size() == 1) throw parse.getExceptions().values().iterator().next();
                if (parse.getContext().getRange().isEmpty()) {
                    throw CommandSyntaxException.BUILT_IN_EXCEPTIONS.dispatcherUnknownCommand().createWithContext(parse.getReader());
                }
                throw CommandSyntaxException.BUILT_IN_EXCEPTIONS.dispatcherUnknownArgument().createWithContext(parse.getReader());
            }
            String input = parse.getReader().getString();
            return executeLine(input.substring(parse.getContext().getRange().getStart()), parse.getContext().getSource());
        }

        /** 자동완성은 서버 트리로(cursor 는 읽은 줄 기준 — 후보 범위도 그 줄 기준으로 되돌린다). */
        @Override
        public CompletableFuture<Suggestions> getCompletionSuggestions(com.mojang.brigadier.ParseResults<CommandSourceStack> parse, int cursor) {
            String input = parse.getReader().getString();
            int start = parse.getContext().getRange().getStart();
            CommandSourceStack source = parse.getContext().getSource();
            String line = input.substring(start, Math.max(start, Math.min(cursor, input.length())));
            return CompatInternals.get().suggestCommand(line, line.length(), view(source), permissionOf(source))
                    .thenApply(list -> {
                        List<CommandBuilder.Suggestion> shifted = new ArrayList<>(list.size());
                        for (CommandBuilder.Suggestion x : list) {
                            shifted.add(new CommandBuilder.Suggestion(x.start() + start, x.end() + start, x.text(), x.tooltip(), x.integer()));
                        }
                        return suggestions(input.substring(0, start + line.length()), shifted);
                    });
        }
    }
}
