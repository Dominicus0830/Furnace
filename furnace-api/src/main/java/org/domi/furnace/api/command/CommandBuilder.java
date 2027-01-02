// 플러그인이 Brigadier 식 명령 트리를 만드는 도구(서버 내부 Brigadier 에 직접 닿지 않는다). BasicCommand 와 같은 트리에 붙는다.
// 예: CommandBuilder.literal("warp").then(CommandBuilder.argument("name", ArgType.word()).executes(c -> { ...; return 1; }))
package org.domi.furnace.api.command;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.function.Predicate;
import org.domi.furnace.api.text.Text;

public final class CommandBuilder {

    /** 인자 종류. */
    public sealed interface ArgType {
        static ArgType bool() { return new Bool(); }
        static ArgType integer() { return new Int(Integer.MIN_VALUE, Integer.MAX_VALUE); }
        static ArgType integer(int min, int max) { return new Int(min, max); }
        static ArgType decimal() { return new Dbl(-Double.MAX_VALUE, Double.MAX_VALUE); }
        static ArgType decimal(double min, double max) { return new Dbl(min, max); }
        /** 공백 없는 한 단어. */
        static ArgType word() { return new Str(Str.Kind.WORD); }
        /** 따옴표로 묶을 수 있는 문장. */
        static ArgType string() { return new Str(Str.Kind.QUOTABLE); }
        /** 남은 줄 전부. */
        static ArgType greedy() { return new Str(Str.Kind.GREEDY); }
        static ArgType longInt() { return new Lng(Long.MIN_VALUE, Long.MAX_VALUE); }
        static ArgType longInt(long min, long max) { return new Lng(min, max); }
        static ArgType floating() { return new Flt(-Float.MAX_VALUE, Float.MAX_VALUE); }
        static ArgType floating(float min, float max) { return new Flt(min, max); }

        /**
         * 서버 밖에서 읽는 인자. 클라이언트에는 client 형으로 보이고(구문 강조·자동완성), 읽기는 parser 가 한다.
         * 자동완성은 노드의 {@link #suggests} 가 없으면 client 형의 것을 쓴다. client 는 custom 일 수 없다.
         */
        static ArgType custom(ArgType client, ArgParser parser) { return new Custom(client, parser); }

        /** 바닐라 인자 형. 읽은 값은 {@link VanillaArg} 의 표대로다. */
        static ArgType vanilla(VanillaArg kind) { return new Vanilla(kind, kind == VanillaArg.VEC3 || kind == VanillaArg.VEC2 ? 1 : 0); }

        /** 바닐라 인자 형과 선택값(VEC3·VEC2 의 가운데 맞춤 0/1, TIME 의 최소 틱). */
        static ArgType vanilla(VanillaArg kind, int option) { return new Vanilla(kind, option); }

        /** 레지스트리 인자(RESOURCE·RESOURCE_KEY). registry 는 "minecraft:enchantment" 꼴. */
        static ArgType vanillaRegistry(VanillaArg kind, String registry) { return new Vanilla(kind, 0, Objects.requireNonNull(registry, "registry")); }

        record Bool() implements ArgType {}
        record Int(int min, int max) implements ArgType {}
        record Dbl(double min, double max) implements ArgType {}
        record Str(Kind kind) implements ArgType { public enum Kind { WORD, QUOTABLE, GREEDY } }
        record Lng(long min, long max) implements ArgType {}
        record Flt(float min, float max) implements ArgType {}
        record Vanilla(VanillaArg kind, int option, String registry) implements ArgType {
            public Vanilla {
                Objects.requireNonNull(kind, "kind");
                if ((kind == VanillaArg.RESOURCE || kind == VanillaArg.RESOURCE_KEY) != (registry != null)) {
                    throw new IllegalArgumentException("only RESOURCE and RESOURCE_KEY take a registry: " + kind);
                }
            }

            public Vanilla(VanillaArg kind, int option) { this(kind, option, null); }
        }
        record Custom(ArgType client, ArgParser parser) implements ArgType {
            public Custom {
                Objects.requireNonNull(client, "client");
                Objects.requireNonNull(parser, "parser");
                if (client instanceof Custom) throw new IllegalArgumentException("the client type of a custom argument must be a built-in type");
            }
        }
    }

    /** 사용자 인자 읽개. 읽은 만큼 커서를 옮기고 값을 돌려준다. 틀린 입력은 {@link CommandParseException}. */
    @FunctionalInterface
    public interface ArgParser {
        Object parse(ArgReader reader);
    }

    /** 명령 줄과 읽는 자리. */
    public interface ArgReader {
        /** 명령 줄 전체. */
        String input();
        int cursor();
        void cursor(int cursor);
        /** 읽는 명령의 출처(Paper CustomArgumentType#parse(reader, source)). 출처 없이 읽는 자리면 null. */
        default CommandSourceView source() { return null; }
    }

    /** 자동완성 후보 하나: 명령 줄의 [start, end) 를 text 로 바꾼다. integer 면 숫자 후보(정렬이 숫자 순). */
    public record Suggestion(int start, int end, String text, Text tooltip, boolean integer) {
        public Suggestion {
            Objects.requireNonNull(text, "text");
            if (start < 0 || end < start) throw new IllegalArgumentException("bad range " + start + ".." + end);
        }
    }

    /**
     * 문맥 있는 자동완성(Brigadier SuggestionProvider): 지금까지 읽은 문맥, 자른 명령 줄(커서까지), 이 인자가 시작하는 자리를 받는다.
     * 결과의 범위는 명령 줄 기준이다. 서버는 바닐라처럼 범위를 맞춰 합친다.
     */
    @FunctionalInterface
    public interface ContextSuggester {
        CompletableFuture<List<Suggestion>> suggest(Context ctx, String input, int start);
    }

    /** 리다이렉트·포크 때 다음 노드로 넘길 출처들(Brigadier RedirectModifier). 비면 그 가지는 실행되지 않는다. */
    @FunctionalInterface
    public interface SourceModifier {
        Collection<CommandSourceView> apply(Context ctx);
    }

    /** 읽은 인자 하나: 명령 줄의 [start, end) 와 값. */
    public record ParsedArg(int start, int end, Object value) {}

    /**
     * 지나온 노드 하나. spec 은 이 트리의 노드(다른 곳 — 바닐라 노드면 null), name·literal 은 서버 노드의 이름과 종류.
     */
    public record ParsedNode(CommandBuilder spec, String name, boolean literal, int start, int end) {}

    /** 실행 때 받는 문맥. */
    public interface Context {
        CommandSender sender();
        /** 사용자가 친 줄(앞의 '/' 제외). */
        String input();
        int getInt(String name);
        double getDouble(String name);
        boolean getBoolean(String name);
        String getString(String name);

        /** 실행 자리(위치·시선·월드·실행 엔티티). 없으면 보낸 쪽 기준. */
        CommandSourceView source();

        /** 이 문맥에서 읽은 인자 전부(이름 → 범위·값). 읽은 차례대로다. */
        Map<String, ParsedArg> arguments();

        /** 이 문맥이 지나온 노드(차례대로). */
        List<ParsedNode> nodes();

        /** 이 문맥이 읽은 명령 줄 범위의 시작. */
        int rangeStart();

        /** 이 문맥이 읽은 명령 줄 범위의 끝. */
        int rangeEnd();

        /** 리다이렉트 뒤 이어지는 문맥(없으면 null). */
        Context child();

        /** 포크한 문맥인가. */
        boolean forked();
    }

    @FunctionalInterface
    public interface Executor { int run(Context ctx); }

    /** 인자 자동완성: 지금까지 친 마지막 인자 조각을 받아 후보를 돌려준다. */
    @FunctionalInterface
    public interface Suggester { List<String> suggest(CommandSender sender, String partial); }

    private final String name;
    private final ArgType type;      // null 이면 literal
    private final List<CommandBuilder> children = new ArrayList<>();
    private Executor executor;
    private Predicate<CommandSender> requirement;
    private Suggester suggester;
    private ContextSuggester contextSuggester;
    private Predicate<CommandSourceView> sourceRequirement;
    private CommandBuilder redirect;
    private SourceModifier modifier;
    private boolean fork;
    /** 서버 트리의 이미 있는 노드를 가리키는 참조면 그 이름(루트면 ""), 아니면 null. */
    private final String serverNode;

    private CommandBuilder(String name, ArgType type) {
        this(name, type, null);
    }

    private CommandBuilder(String name, ArgType type, String serverNode) {
        this.name = Objects.requireNonNull(name);
        this.type = type;
        this.serverNode = serverNode;
    }

    /**
     * 서버 명령 트리의 루트를 가리키는 참조(리다이렉트·포크 대상 전용 — 바닐라 {@code dispatcher.getRoot()} 로 잇는 /execute … run 같은 명령).
     * 자식·실행기를 달 수 없고, 루트로 등록할 수도 없다.
     */
    public static CommandBuilder serverRoot() { return new CommandBuilder("", null, ""); }

    /**
     * 서버 명령 트리의 루트 아래 이미 있는 명령(바닐라·다른 플러그인 것 — 예: {@code "teleport"})을 가리키는 참조(리다이렉트·포크 대상 전용).
     * 서버에 붙일 때 그 이름이 없으면 {@link IllegalArgumentException}. 자식·실행기를 달 수 없다.
     */
    public static CommandBuilder serverCommand(String name) {
        if (Objects.requireNonNull(name, "name").isEmpty()) throw new IllegalArgumentException("empty command name");
        return new CommandBuilder(name, null, name);
    }

    /** {@link #serverRoot()}·{@link #serverCommand(String)} 참조면 가리키는 이름(루트는 ""), 아니면 null. */
    public String serverNode() { return serverNode; }

    private void notReference() {
        if (serverNode != null) throw new IllegalStateException("a reference to an existing server node cannot be changed");
    }

    public static CommandBuilder literal(String name) { return new CommandBuilder(name, null); }

    public static CommandBuilder argument(String name, ArgType type) { return new CommandBuilder(name, Objects.requireNonNull(type)); }

    /** 자식을 붙인다. Brigadier 노드처럼 리다이렉트와 자식을 함께 가질 수 있다(먼저 {@link #forward} 한 뒤 붙이는 경우). */
    public CommandBuilder then(CommandBuilder child) {
        notReference();
        children.add(Objects.requireNonNull(child));
        return this;
    }

    public CommandBuilder executes(Executor executor) { notReference(); this.executor = executor; return this; }

    /** 이 노드를 쓸 수 있는 발신자 조건. 안 맞으면 자동완성·/help 에서 빠지고 실행도 거부된다. */
    public CommandBuilder requires(Predicate<CommandSender> requirement) {
        notReference();
        this.requirement = this.requirement == null ? requirement : this.requirement.and(requirement);
        return this;
    }

    public CommandBuilder requiresPermission(String permission) { return requires(s -> s.hasPermission(permission)); }

    /** 실행 자리로 거르는 조건(Brigadier requires). {@link #requires} 와 함께 쓰면 둘 다 맞아야 한다. */
    public CommandBuilder requiresSource(Predicate<CommandSourceView> requirement) {
        notReference();
        this.sourceRequirement = this.sourceRequirement == null ? requirement : this.sourceRequirement.and(requirement);
        return this;
    }

    /** 인자 노드에만 쓴다. */
    public CommandBuilder suggests(Suggester suggester) { notReference(); this.suggester = suggester; this.contextSuggester = null; return this; }

    /** 인자 노드에만 쓴다. 클라이언트는 자동완성을 서버에 묻는다. */
    public CommandBuilder suggests(ContextSuggester suggester) { notReference(); this.contextSuggester = suggester; this.suggester = null; return this; }

    /** 이 노드 다음은 target 의 자식으로 읽는다(Brigadier redirect). 자식이 있으면 쓸 수 없다. */
    public CommandBuilder redirect(CommandBuilder target) { return forward(target, null, false); }

    /** 리다이렉트하면서 출처를 바꾼다(modifier 는 출처 하나를 돌려준다). */
    public CommandBuilder redirect(CommandBuilder target, SourceModifier modifier) { return forward(target, modifier, false); }

    /** 출처마다 갈라 target 으로 잇는다(Brigadier fork, /execute as @a 와 같다). */
    public CommandBuilder fork(CommandBuilder target, SourceModifier modifier) { return forward(target, modifier, true); }

    public CommandBuilder forward(CommandBuilder target, SourceModifier modifier, boolean fork) {
        notReference();
        if (!children.isEmpty()) throw new IllegalStateException("Cannot forward a node with children");
        this.redirect = target;
        this.modifier = modifier;
        this.fork = fork;
        return this;
    }

    public String name() { return name; }
    public ArgType type() { return type; }
    public boolean isLiteral() { return type == null; }
    public List<CommandBuilder> children() { return List.copyOf(children); }
    public Executor executor() { return executor; }
    public Predicate<CommandSender> requirement() { return requirement; }
    public Suggester suggester() { return suggester; }
    public ContextSuggester contextSuggester() { return contextSuggester; }
    public Predicate<CommandSourceView> sourceRequirement() { return sourceRequirement; }
    public CommandBuilder redirectTarget() { return redirect; }
    public SourceModifier redirectModifier() { return modifier; }
    public boolean isFork() { return fork; }
}
