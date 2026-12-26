// API 명령 트리(CommandBuilder) → 서버 Brigadier 노드. 같은 CommandBuilder 객체는 플러그인마다 한 번만 서버 노드가 되어(정체 지도)
// 리다이렉트가 이미 붙은 노드를 가리키고 순환도 끝난다 — Paper ApiMirrorRootNode 의 unwrappedCached 와 같은 뜻.
// 실행·조건·자동완성·리다이렉트 수정자는 플러그인 쪽 함수를 부르고, CommandParseException 은 서버 CommandSyntaxException 으로 바꿔
// 바닐라와 같은 빨간 오류·"<--[HERE]" 줄이 나온다.
package org.domi.furnace.server.plugin;

import static org.domi.furnace.server.command.Commands.argument;
import static org.domi.furnace.server.command.Commands.literal;

import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.function.Predicate;
import org.domi.furnace.api.command.CommandBuilder;
import org.domi.furnace.api.command.CommandParseException;
import org.domi.furnace.api.command.CommandSender;
import org.domi.furnace.api.command.CommandSourceView;
import org.domi.furnace.api.plugin.FurnacePlugin;
import org.domi.furnace.api.profiler.Timing;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.server.command.CommandSource;
import org.domi.furnace.server.command.brigadier.ArgumentBuilder;
import org.domi.furnace.server.command.brigadier.ArgumentCommandNode;
import org.domi.furnace.server.command.brigadier.ArgumentType;
import org.domi.furnace.server.command.brigadier.Arguments;
import org.domi.furnace.server.command.brigadier.CommandContext;
import org.domi.furnace.server.command.brigadier.CommandNode;
import org.domi.furnace.server.command.brigadier.CommandSyntaxException;
import org.domi.furnace.server.command.brigadier.IntegerSuggestion;
import org.domi.furnace.server.command.brigadier.LiteralCommandNode;
import org.domi.furnace.server.command.brigadier.ParsedCommandNode;
import org.domi.furnace.server.command.brigadier.RedirectModifier;
import org.domi.furnace.server.command.brigadier.RequiredArgumentBuilder;
import org.domi.furnace.server.command.brigadier.StringRange;
import org.domi.furnace.server.command.brigadier.StringReader;
import org.domi.furnace.server.command.brigadier.Suggestion;
import org.domi.furnace.server.command.brigadier.Suggestions;
import org.domi.furnace.server.command.brigadier.SuggestionsBuilder;
import org.domi.furnace.server.entity.Entity;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.entity.Rider;
import org.domi.furnace.server.i18n.Lang;
import org.domi.furnace.server.world.World;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

final class PluginCommandNodes {

    private static final Logger log = LoggerFactory.getLogger("Furnace");

    private final PluginHost host;
    private final FurnacePlugin plugin;
    private final Timing exec;
    private final Timing tab;
    /** 명세 → 서버 노드(이름을 바꾸지 않은 것만). */
    private final Map<CommandBuilder, CommandNode<CommandSource>> built;
    /** 서버 노드 → 명세(이름을 바꾼 루트 포함). 문맥의 nodes() 가 쓴다. */
    private final Map<CommandNode<CommandSource>, CommandBuilder> specs;
    private final Set<CommandBuilder> building = Collections.newSetFromMap(new IdentityHashMap<>());

    PluginCommandNodes(PluginHost host, FurnacePlugin plugin, Timing exec, Timing tab,
                       Map<CommandBuilder, CommandNode<CommandSource>> built, Map<CommandNode<CommandSource>, CommandBuilder> specs) {
        this.host = host;
        this.plugin = plugin;
        this.exec = exec;
        this.tab = tab;
        this.built = built;
        this.specs = specs;
    }

    /** name 이 null 이면 명세 이름 그대로(정체 지도를 쓴다), 아니면 그 이름의 새 노드(자식은 지도를 쓴다). */
    CommandNode<CommandSource> build(CommandBuilder spec, String name) {
        if (spec.serverNode() != null) return serverNode(spec.serverNode());
        if (name == null) {
            CommandNode<CommandSource> hit = built.get(spec);
            if (hit != null) return hit;
        }
        // 자식이 다시 이 노드를 거쳐 오면(포크 대상이 조상 등) 한 벌 더 만든다 — 리다이렉트 대상이 이미 지도에 있어 끝난다(Paper 와 같다)
        boolean outer = building.add(spec);
        CommandNode<CommandSource> node;
        try {
            node = shell(spec, name == null ? spec.name() : name);
        } finally {
            if (outer) building.remove(spec);
        }
        if (name == null) built.put(spec, node);   // 자식보다 먼저 — 자식이 이 노드로 리다이렉트해도 끝난다
        specs.put(node, spec);
        for (CommandBuilder child : spec.children()) node.addChild(build(child, null));
        return node;
    }

    /** 이미 있는 서버 노드 참조(루트는 "") — Paper unwrapNode 의 ShadowBrigNode·바닐라 루트 자리. 지도에 넣지 않는다(플러그인 것이 아니다). */
    private CommandNode<CommandSource> serverNode(String name) {
        var root = host.core().commands().getDispatcher().getRoot();
        if (name.isEmpty()) return root;
        CommandNode<CommandSource> n = root.getChild(name);
        if (n == null) throw new IllegalArgumentException("no command named '" + name + "' in the server command tree");
        return n;
    }

    /** 자식 없는 노드 하나(리다이렉트 대상은 먼저 만든다 — Paper simpleUnwrap 차례). */
    private CommandNode<CommandSource> shell(CommandBuilder spec, String name) {
        CommandBuilder to = spec.redirectTarget();
        if (to != null && built.get(to) == null && (to == spec || building.contains(to))) {
            throw new IllegalArgumentException("command nodes redirect into each other before any of them is built: " + spec.name() + " -> " + to.name());
        }
        CommandNode<CommandSource> target = to == null ? null : build(to, null);
        ArgumentBuilder<CommandSource, ?> b;
        if (spec.isLiteral()) {
            b = literal(name);
        } else {
            RequiredArgumentBuilder<CommandSource, ?> rb = argument(name, argType(spec.type()));
            if (spec.suggester() != null) rb.suggests((ctx, sb) -> simpleSuggest(spec.suggester(), ctx, sb));
            else if (spec.contextSuggester() != null) rb.suggests((ctx, sb) -> contextSuggest(spec.contextSuggester(), ctx, sb));
            b = rb;
        }
        Predicate<CommandSender> req = spec.requirement();
        Predicate<CommandSourceView> sreq = spec.sourceRequirement();
        if (req != null || sreq != null) {
            b.requires(src -> (req == null || req.test(host.sender(src))) && (sreq == null || sreq.test(new View(host, src))));
        }
        if (spec.executor() != null) {
            CommandBuilder.Executor ex = spec.executor();
            b.executes(ctx -> run(ex, ctx));
        }
        if (target != null) b.forward(target, modifier(spec.redirectModifier()), spec.isFork());
        return b.build();
    }

    // ---- 인자 형

    private ArgumentType<?> argType(CommandBuilder.ArgType t) {
        return switch (t) {
            case CommandBuilder.ArgType.Bool b -> Arguments.bool();
            case CommandBuilder.ArgType.Int i -> Arguments.integer(i.min(), i.max());
            case CommandBuilder.ArgType.Dbl d -> Arguments.doubleArg(d.min(), d.max());
            case CommandBuilder.ArgType.Lng l -> Arguments.longArg(l.min(), l.max());
            case CommandBuilder.ArgType.Flt f -> Arguments.floatArg(f.min(), f.max());
            case CommandBuilder.ArgType.Str s -> switch (s.kind()) {
                case WORD -> Arguments.word();
                case QUOTABLE -> Arguments.string();
                case GREEDY -> Arguments.greedyString();
            };
            case CommandBuilder.ArgType.Vanilla v -> new VanillaArgs.Native(host, v, VanillaArgs.type(v));
            case CommandBuilder.ArgType.Custom c -> new Foreign(host, argType(c.client()), c.parser());
        };
    }

    /**
     * 서버 밖 읽개를 쓰는 인자(Paper WrappedArgumentCommandNode): 클라이언트에는 client 형으로 보이고(패킷 번호·속성·예시·기본 자동완성),
     * 읽기는 플러그인이 한다.
     */
    record Foreign(PluginHost host, ArgumentType<?> client, CommandBuilder.ArgParser parser) implements ArgumentType<Object> {
        @Override
        public Object parse(StringReader reader) throws CommandSyntaxException { return parse(reader, (Object) null); }

        @Override
        public <S> Object parse(StringReader reader, S source) throws CommandSyntaxException {
            CommandSourceView view = source instanceof CommandSource s ? new View(host, s) : null;
            CommandBuilder.ArgReader r = new CommandBuilder.ArgReader() {
                public String input() { return reader.getString(); }
                @Override public CommandSourceView source() { return view; }
                public int cursor() { return reader.getCursor(); }
                public void cursor(int cursor) {
                    if (cursor < 0 || cursor > reader.getTotalLength()) throw new IndexOutOfBoundsException("cursor " + cursor);
                    reader.setCursor(cursor);
                }
            };
            Object v;
            try {
                v = parser.parse(r);
            } catch (CommandParseException e) {
                throw syntax(e);
            } catch (RuntimeException e) {
                // 플러그인 읽개의 버그 — 다른 가지는 계속 읽히도록 이 가지만 실패로 둔다
                log.error(Lang.t("cmd.parse-failed", reader.getString()), e);
                throw new CommandSyntaxException(e, Text.translatable("command.failed"), reader.getString(), reader.getCursor());
            }
            if (v == null) throw new CommandSyntaxException(null, Text.translatable("command.failed"), reader.getString(), reader.getCursor());
            return v;
        }

        @Override
        public <S> CompletableFuture<Suggestions> listSuggestions(CommandContext<S> context, SuggestionsBuilder builder) {
            return client.listSuggestions(context, builder);
        }

        @Override
        public Collection<String> getExamples() { return client.getExamples(); }

        @Override
        public String networkId() { return client.networkId(); }

        @Override
        public void writeProperties(ByteBuf buf) { client.writeProperties(buf); }
    }

    static CommandSyntaxException syntax(CommandParseException e) {
        return e.input() == null || e.cursor() < 0
                ? new CommandSyntaxException(e, e.text())
                : new CommandSyntaxException(e, e.text(), e.input(), e.cursor());
    }

    // ---- 실행·수정자

    private int run(CommandBuilder.Executor ex, CommandContext<CommandSource> ctx) throws CommandSyntaxException {
        if (CommandRegistryImpl.refuseDisabled(plugin, ctx)) return 0;
        long t0 = exec.start();
        try {
            return ex.run(context(ctx));
        } catch (CommandParseException e) {
            throw syntax(e);
        } catch (Throwable t) {
            CommandRegistryImpl.reportFailure(ctx, t);
            return 0;
        } finally {
            exec.stop(t0);
        }
    }

    private RedirectModifier<CommandSource> modifier(CommandBuilder.SourceModifier m) {
        if (m == null) return null;
        return ctx -> {
            Collection<CommandSourceView> views;
            try {
                views = m.apply(context(ctx));
            } catch (CommandParseException e) {
                throw syntax(e);
            }
            if (views == null) return List.of();
            List<CommandSource> out = new ArrayList<>(views.size());
            for (CommandSourceView v : views) out.add(toSource(ctx.getSource(), v));
            return out;
        };
    }

    private CommandSource toSource(CommandSource base, CommandSourceView v) { return toSource(host, base, v); }

    /** 수정자가 돌려준 자리 → 서버 출처. 서버가 준 것이면 그대로, 아니면 바탕 자리(없으면 원래 출처)에 월드·좌표·시선·실행 엔티티와 따로 정한 권한 단계만 바꾼다. */
    static CommandSource toSource(PluginHost host, CommandSource base, CommandSourceView v) {
        if (v instanceof View sv) return sv.src;
        CommandSource s = v.base() instanceof View from ? from.src : base;
        if (v.world() != null) {
            World w = v.world() instanceof WorldHandle wh ? wh.handle() : host.core().world(v.world().dimension());
            if (w == null) throw new IllegalArgumentException("unknown world: " + v.world().dimension());
            s = s.withLevel(w);
        }
        s = s.withPosition(v.x(), v.y(), v.z()).withRotation(v.yaw(), v.pitch());
        if (v.executor() != null) s = s.withEntity(rider(v.executor()));
        return v.permissionLevel().isPresent() ? s.withPermission(v.permissionLevel().getAsInt()) : s;
    }

    static Rider rider(org.domi.furnace.api.entity.Entity e) {
        if (e instanceof PlayerHandle ph) return ph.handle();
        if (e instanceof EntityHandle eh && eh.tasks().owner() instanceof Entity se && !se.isRemoved()) return se;
        throw ChunkInternalsImpl.ForeignEntity.reject(e, "not an entity handle created by the Furnace server");
    }

    // ---- 자동완성

    private CompletableFuture<Suggestions> simpleSuggest(CommandBuilder.Suggester sg, CommandContext<CommandSource> ctx, SuggestionsBuilder sb) {
        if (!plugin.isEnabled()) return sb.buildFuture();
        long t0 = tab.start();
        try {
            for (String c : sg.suggest(host.sender(ctx.getSource()), sb.getRemaining())) {
                if (c.toLowerCase(Locale.ROOT).startsWith(sb.getRemainingLowerCase())) sb.suggest(c);
            }
        } catch (Throwable t) {
            log.error(Lang.t("cmd.complete-failed", ctx.getInput()), t);
        } finally {
            tab.stop(t0);
        }
        return sb.buildFuture();
    }

    private CompletableFuture<Suggestions> contextSuggest(CommandBuilder.ContextSuggester sg, CommandContext<CommandSource> ctx, SuggestionsBuilder sb)
            throws CommandSyntaxException {
        if (!plugin.isEnabled()) return sb.buildFuture();
        String input = sb.getInput();
        CompletableFuture<List<CommandBuilder.Suggestion>> f;
        long t0 = tab.start();
        try {
            f = sg.suggest(context(ctx), input, sb.getStart());
        } catch (CommandParseException e) {
            throw syntax(e);
        } catch (Throwable t) {
            log.error(Lang.t("cmd.complete-failed", ctx.getInput()), t);
            return Suggestions.empty();
        } finally {
            tab.stop(t0);
        }
        if (f == null) return Suggestions.empty();
        return f.handle((list, err) -> {
            if (err != null) {
                log.error(Lang.t("cmd.complete-failed", ctx.getInput()), err);
                return Suggestions.create(input, List.of());
            }
            if (list == null || list.isEmpty()) return Suggestions.create(input, List.of());
            List<Suggestion> out = new ArrayList<>(list.size());
            for (CommandBuilder.Suggestion s : list) {
                if (s.end() > input.length()) continue;   // 자른 줄 밖 — 바닐라에서도 적용할 수 없는 후보
                StringRange r = StringRange.between(s.start(), s.end());
                out.add(s.integer() ? new IntegerSuggestion(r, Integer.parseInt(s.text()), s.tooltip()) : new Suggestion(r, s.text(), s.tooltip()));
            }
            return Suggestions.create(input, out);
        });
    }

    // ---- 문맥

    Ctx context(CommandContext<CommandSource> ctx) { return new Ctx(ctx); }

    final class Ctx implements CommandBuilder.Context {
        private final CommandContext<CommandSource> ctx;

        Ctx(CommandContext<CommandSource> ctx) { this.ctx = ctx; }

        @Override public CommandSender sender() { return host.sender(ctx.getSource()); }
        @Override public String input() { return ctx.getInput(); }
        @Override public int getInt(String n) { return ctx.getArgument(n, Integer.class); }
        @Override public double getDouble(String n) { return ctx.getArgument(n, Double.class); }
        @Override public boolean getBoolean(String n) { return ctx.getArgument(n, Boolean.class); }
        @Override public String getString(String n) { return ctx.getArgument(n, String.class); }
        @Override public CommandSourceView source() { return new View(host, ctx.getSource()); }

        @Override
        public Map<String, CommandBuilder.ParsedArg> arguments() {
            Map<String, CommandBuilder.ParsedArg> out = new LinkedHashMap<>();
            for (ParsedCommandNode<CommandSource> p : ctx.getNodes()) {
                if (p.getNode() instanceof ArgumentCommandNode<CommandSource, ?> a && ctx.hasArgument(a.getName())) {
                    // 인자 노드의 범위 = 읽은 인자의 범위(ArgumentCommandNode.parse 가 같은 범위로 둘 다 넣는다)
                    out.put(a.getName(), new CommandBuilder.ParsedArg(p.getRange().start(), p.getRange().end(), ctx.getArgument(a.getName(), Object.class)));
                }
            }
            return Collections.unmodifiableMap(out);
        }

        @Override
        public List<CommandBuilder.ParsedNode> nodes() {
            List<CommandBuilder.ParsedNode> out = new ArrayList<>(ctx.getNodes().size());
            for (ParsedCommandNode<CommandSource> p : ctx.getNodes()) {
                CommandNode<CommandSource> n = p.getNode();
                out.add(new CommandBuilder.ParsedNode(specs.get(n), n.getName(), n instanceof LiteralCommandNode, p.getRange().start(), p.getRange().end()));
            }
            return List.copyOf(out);
        }

        @Override public int rangeStart() { return ctx.getRange().start(); }
        @Override public int rangeEnd() { return ctx.getRange().end(); }
        @Override public CommandBuilder.Context child() { return ctx.getChild() == null ? null : new Ctx(ctx.getChild()); }
        @Override public boolean forked() { return ctx.isForked(); }
    }

    /** 서버 출처를 보이는 자리. 실행 엔티티 핸들은 물을 때 만든다. */
    static final class View implements CommandSourceView {
        private final PluginHost host;
        final CommandSource src;

        View(PluginHost host, CommandSource src) {
            this.host = host;
            this.src = src;
        }

        @Override public CommandSender sender() { return host.sender(src); }
        @Override public org.domi.furnace.api.world.World world() { return src.level() == null ? null : host.worldHandle(src.level().dimension()); }
        @Override public double x() { return src.x(); }
        @Override public double y() { return src.y(); }
        @Override public double z() { return src.z(); }
        @Override public float yaw() { return src.yRot(); }
        @Override public float pitch() { return src.xRot(); }
        @Override public java.util.OptionalInt permissionLevel() { return java.util.OptionalInt.of(src.permissionLevel()); }

        @Override
        public org.domi.furnace.api.entity.Entity executor() {
            Rider r = src.entity();
            if (r == null) return null;
            return r instanceof Player p ? host.player(p) : EntityHandle.of(host, (Entity) r);
        }

        @Override
        public boolean equals(Object o) { return o instanceof View v && v.src == src; }

        @Override
        public int hashCode() { return System.identityHashCode(src); }
    }
}
