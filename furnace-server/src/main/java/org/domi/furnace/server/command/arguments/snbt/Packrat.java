// 바닐라 util.parsing.packrat(1.21.8) — SNBT 문법이 쓰는 부분. 되짚기·메모·"가장 멀리 간 오류만 남기기"가 바닐라와 같아야 오류 문구가 같다.
// 차이: 자동완성 후보는 옮기지 않았다(SNBT 인자의 후보는 클라이언트가 스스로 만든다). 깊이 제한(NBT 512)을 더했다.
package org.domi.furnace.server.command.arguments.snbt;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.command.brigadier.CommandSyntaxException;
import org.domi.furnace.server.command.brigadier.DynamicCommandExceptionType;
import org.domi.furnace.server.command.brigadier.SimpleCommandExceptionType;
import org.domi.furnace.server.command.brigadier.StringReader;

@VanillaPort({"net.minecraft.util.parsing.packrat.Term", "net.minecraft.util.parsing.packrat.Scope", "net.minecraft.util.parsing.packrat.Dictionary",
        "net.minecraft.util.parsing.packrat.CachedParseState", "net.minecraft.util.parsing.packrat.ErrorCollector"})
final class Packrat {
    private Packrat() {}

    /** 규칙·값의 이름. 같은 것인지는 객체로 가린다. */
    static final class Atom<T> {
        private final String name;

        private Atom(String name) { this.name = name; }

        static <T> Atom<T> of(String name) { return new Atom<>(name); }

        @Override
        public String toString() { return "<" + name + ">"; }
    }

    /** 틀 단위 값 쌓기(바닐라 Scope). 짝수 칸은 이름(또는 틀 표시), 홀수 칸은 값(틀 표시면 앞 틀의 자리). */
    static final class Scope {
        private static final Object FRAME = new Object();
        private Object[] stack = new Object[128];
        private int top;
        private int marker;

        Scope() { stack[0] = FRAME; }

        private int valueIndex(Atom<?> a) {
            for (int i = top; i > marker; i -= 2) if (stack[i] == a) return i + 1;
            return -1;
        }

        private void ensure(int entries) {
            int need = top + 1 + entries * 2;
            if (need >= stack.length) stack = java.util.Arrays.copyOf(stack, Math.max(stack.length + stack.length / 2, need + 1));
        }

        private void newFrame() {
            top += 2;
            stack[top] = FRAME;
            stack[top + 1] = marker;
            marker = top;
        }

        void pushFrame() {
            ensure(1);
            newFrame();
        }

        void popFrame() {
            top = marker - 2;
            marker = (Integer) stack[marker + 1];
        }

        void splitFrame() {
            int previous = marker;
            int count = (top - marker) / 2;
            ensure(count + 1);
            newFrame();
            int from = previous + 2, to = top;
            for (int i = 0; i < count; i++) {
                to += 2;
                stack[to] = stack[from];
                stack[to + 1] = null;
                from += 2;
            }
            top = to;
        }

        void clearFrameValues() {
            for (int i = top; i > marker; i -= 2) stack[i + 1] = null;
        }

        void mergeFrame() {
            int previous = (Integer) stack[marker + 1];
            int to = previous, from = marker;
            while (from < top) {
                to += 2;
                from += 2;
                Object name = stack[from], value = stack[from + 1];
                if (stack[to] != name) {
                    stack[to] = name;
                    stack[to + 1] = value;
                } else if (value != null) {
                    stack[to + 1] = value;
                }
            }
            top = to;
            marker = previous;
        }

        <T> void put(Atom<T> a, T v) {
            int i = valueIndex(a);
            if (i != -1) {
                stack[i] = v;
            } else {
                ensure(1);
                top += 2;
                stack[top] = a;
                stack[top + 1] = v;
            }
        }

        @SuppressWarnings("unchecked")
        <T> T get(Atom<T> a) {
            int i = valueIndex(a);
            return i != -1 ? (T) stack[i] : null;
        }

        @SuppressWarnings("unchecked")
        <T> T getOrThrow(Atom<T> a) {
            int i = valueIndex(a);
            if (i == -1) throw new IllegalArgumentException("No value for atom " + a);
            return (T) stack[i];
        }

        <T> T getOrDefault(Atom<T> a, T fallback) {
            int i = valueIndex(a);
            @SuppressWarnings("unchecked") T v = i != -1 ? (T) stack[i] : fallback;
            return v;
        }

        /** 가장 늦게 적힌 쪽부터 — 여럿 가운데 처음 만나는 이름의 값. */
        @SafeVarargs
        @SuppressWarnings("unchecked")
        final <T> T getAny(Atom<? extends T>... atoms) {
            for (int i = top; i > marker; i -= 2) {
                for (Atom<?> a : atoms) if (stack[i] == a) return (T) stack[i + 1];
            }
            return null;
        }
    }

    interface Control {
        Control UNBOUND = () -> {};

        void cut();

        default boolean hasCut() { return false; }
    }

    private static final class CutControl implements Control {
        boolean hasCut;

        @Override
        public void cut() { hasCut = true; }

        @Override
        public boolean hasCut() { return hasCut; }
    }

    /** 나중에(입력과 자리를 알 때) 만드는 오류. */
    interface Delayed {
        CommandSyntaxException create(String input, int cursor);

        static Delayed of(SimpleCommandExceptionType type) { return (in, at) -> type.createWithContext(reader(in, at)); }

        static Delayed of(DynamicCommandExceptionType type, String arg) { return (in, at) -> type.createWithContext(reader(in, at), arg); }
    }

    private static StringReader reader(String input, int cursor) {
        StringReader r = new StringReader(input);
        r.setCursor(cursor);
        return r;
    }

    /** NBT 깊이를 넘겼다. */
    static final class TooDeep extends RuntimeException {
        TooDeep() { super(null, null, false, false); }
    }

    private record CacheEntry(Object value, int markAfter) {}

    private static final CacheEntry NEGATIVE = new CacheEntry(null, -1);

    /** 읽기 상태: 입력, 값 쌓기, 자리별 메모, 가장 멀리 간 오류들. */
    static final class State {
        final StringReader input;
        final Scope scope = new Scope();
        private final Map<Integer, Map<Atom<?>, CacheEntry>> cache = new java.util.HashMap<>();
        private final List<Object> errors = new ArrayList<>(4);
        private int errorCursor = -1;
        private boolean silent;
        int depth;

        State(StringReader input) { this.input = input; }

        int mark() { return input.getCursor(); }

        void restore(int mark) { input.setCursor(mark); }

        private void discardShorter(int cursor) {
            if (cursor > errorCursor) {
                errorCursor = cursor;
                errors.clear();
            }
        }

        void error(int cursor, Delayed reason) {
            if (silent) return;
            discardShorter(cursor);
            if (cursor == errorCursor) errors.add(reason);
        }

        /** 지금 자리의 오류. */
        void error(Delayed reason) { error(mark(), reason); }

        @SuppressWarnings("unchecked")
        <T> T parse(Entry<T> rule) {
            int at = mark();
            Map<Atom<?>, CacheEntry> here = cache.computeIfAbsent(at, k -> new IdentityHashMap<>(4));
            CacheEntry hit = here.get(rule.name);
            if (hit != null) {
                if (hit == NEGATIVE) return null;
                restore(hit.markAfter);
                return (T) hit.value;
            }
            T value = rule.value.parse(this);
            here.put(rule.name, value == null ? NEGATIVE : new CacheEntry(value, mark()));
            return value;
        }

        /** 바닐라 Grammar.parseForCommands. */
        <T> T parseTop(Entry<T> top) throws CommandSyntaxException {
            T value;
            try {
                value = parse(top);
            } catch (TooDeep | StackOverflowError e) {   // 스택이 작은 스레드는 512 겹 전에도 넘친다 — 같은 오류로(문법에는 바뀌는 상태가 없다)
                throw org.domi.furnace.server.command.arguments.NbtPathArgument.ERROR_DATA_TOO_DEEP.createWithContext(input);
            }
            if (value != null) return value;
            if (!errors.isEmpty()) throw ((Delayed) errors.get(0)).create(input.getString(), errorCursor);
            throw new IllegalStateException("Failed to parse: " + input.getString());
        }
    }

    interface Term {
        boolean parse(State state, Scope scope, Control control);
    }

    @FunctionalInterface
    interface Rule<T> {
        /** 못 읽으면 null. */
        T parse(State state);
    }

    static final class Entry<T> {
        final Atom<T> name;
        Rule<T> value;

        private Entry(Atom<T> name) { this.name = name; }
    }

    static final class Dictionary {
        private final Map<Atom<?>, Entry<?>> entries = new IdentityHashMap<>();

        @SuppressWarnings("unchecked")
        <T> Entry<T> forward(Atom<T> a) { return (Entry<T>) entries.computeIfAbsent(a, k -> new Entry<>(a)); }

        <T> Entry<T> put(Atom<T> a, Rule<T> rule) {
            Entry<T> e = forward(a);
            if (e.value != null) throw new IllegalArgumentException("Trying to override rule: " + a);
            e.value = rule;
            return e;
        }

        /** 항목을 읽은 뒤 이 틀의 값으로 결과를 만든다(바닐라 SimpleRuleAction). */
        <T> Entry<T> rule(Atom<T> a, Term term, Function<Scope, T> action) { return complex(a, term, s -> action.apply(s.scope)); }

        <T> Entry<T> complex(Atom<T> a, Term term, Rule<T> action) {
            return put(a, state -> {
                Scope scope = state.scope;
                scope.pushFrame();
                try {
                    return term.parse(state, scope, Control.UNBOUND) ? action.parse(state) : null;
                } finally {
                    scope.popFrame();
                }
            });
        }

        <T> Term named(Atom<T> a) { return alias(a, a); }

        <T> Term alias(Atom<T> a, Atom<T> store) {
            Entry<T> e = forward(a);
            return (state, scope, control) -> {
                T value = state.parse(e);
                if (value == null) return false;
                scope.put(store, value);
                return true;
            };
        }

        void checkAllBound() {
            for (Entry<?> e : entries.values()) if (e.value == null) throw new IllegalStateException("Unbound names: " + e.name);
        }
    }

    // ---- 항

    static <T> Term marker(Atom<T> a, T value) {
        return (state, scope, control) -> {
            scope.put(a, value);
            return true;
        };
    }

    static Term sequence(Term... terms) {
        return (state, scope, control) -> {
            int start = state.mark();
            for (Term t : terms) {
                if (!t.parse(state, scope, control)) {
                    state.restore(start);
                    return false;
                }
            }
            return true;
        };
    }

    static Term alternative(Term... terms) {
        return (state, scope, control) -> {
            CutControl inner = new CutControl();
            int start = state.mark();
            scope.splitFrame();
            for (Term t : terms) {
                if (t.parse(state, scope, inner)) {
                    scope.mergeFrame();
                    return true;
                }
                scope.clearFrameValues();
                state.restore(start);
                if (inner.hasCut()) break;
            }
            scope.popFrame();
            return false;
        };
    }

    static Term optional(Term term) {
        return (state, scope, control) -> {
            int start = state.mark();
            if (!term.parse(state, scope, control)) state.restore(start);
            return true;
        };
    }

    static <T> Term repeated(Entry<T> element, Atom<List<T>> list) {
        return (state, scope, control) -> {
            List<T> out = new ArrayList<>();
            while (true) {
                int at = state.mark();
                T value = state.parse(element);
                if (value == null) {
                    state.restore(at);
                    scope.put(list, out);
                    return true;
                }
                out.add(value);
            }
        };
    }

    /** 끝에 남은 구분 기호를 허용하는 되풀이(바닐라 repeatedWithTrailingSeparator, 최소 0개). */
    static <T> Term separated(Entry<T> element, Atom<List<T>> list, Term separator) {
        return (state, scope, control) -> {
            List<T> out = new ArrayList<>();
            boolean first = true;
            while (true) {
                int beforeSeparator = state.mark();
                if (!first && !separator.parse(state, scope, control)) {
                    state.restore(beforeSeparator);
                    break;
                }
                int at = state.mark();
                T value = state.parse(element);
                if (value == null) {
                    state.restore(at);
                    break;
                }
                out.add(value);
                first = false;
            }
            scope.put(list, out);
            return true;
        };
    }

    static Term lookahead(Term term) {
        return (state, scope, control) -> {
            int start = state.mark();
            boolean silent = state.silent;
            state.silent = true;
            boolean found;
            try {
                found = term.parse(state, scope, control);
            } finally {
                state.silent = silent;
            }
            state.restore(start);
            return found;
        };
    }

    static Term cut() {
        return (state, scope, control) -> {
            control.cut();
            return true;
        };
    }

    static Term fail(Delayed reason) {
        return (state, scope, control) -> {
            state.error(reason);
            return false;
        };
    }

    // ---- 글자 읽기(StringReaderTerms·rules)

    interface CharTest {
        boolean test(char c);
    }

    /** 공백을 건너뛰고 글자 하나. 틀리면 argument.literal.incorrect. */
    static Term character(char... accepted) {
        StringBuilder names = new StringBuilder();
        for (char c : accepted) names.append(names.isEmpty() ? "" : "|").append(c);
        Delayed error = Delayed.of(CommandSyntaxException.BUILT_IN_EXCEPTIONS.literalIncorrect(), names.toString());
        char[] set = accepted.clone();
        return terminal(c -> {
            for (char a : set) if (a == c) return true;
            return false;
        }, error);
    }

    private static Term terminal(CharTest test, Delayed error) {
        return (state, scope, control) -> {
            state.input.skipWhitespace();
            int at = state.mark();
            if (state.input.canRead() && test.test(state.input.read())) return true;
            state.error(at, error);
            return false;
        };
    }

    /** 글자 모임 하나를 내다보는 항(바닐라의 빈 목록 TerminalCharacters). */
    static Term anyOf(CharTest test) {
        return terminal(test, Delayed.of(CommandSyntaxException.BUILT_IN_EXCEPTIONS.literalIncorrect(), ""));
    }

    /** NumberRunParseRule. */
    static Rule<String> numberRun(CharTest accepted, Delayed none, Delayed underscore) {
        return state -> {
            StringReader r = state.input;
            r.skipWhitespace();
            String s = r.getString();
            int start = r.getCursor(), end = start;
            while (end < s.length() && accepted.test(s.charAt(end))) end++;
            if (end == start) {
                state.error(none);
                return null;
            }
            if (s.charAt(start) == '_' || s.charAt(end - 1) == '_') {
                state.error(underscore);
                return null;
            }
            r.setCursor(end);
            return s.substring(start, end);
        };
    }

    /** GreedyPredicateParseRule. */
    static Rule<String> greedy(int min, int max, CharTest accepted, Delayed error) {
        return state -> {
            StringReader r = state.input;
            String s = r.getString();
            int start = r.getCursor(), end = start;
            while (end < s.length() && accepted.test(s.charAt(end)) && end - start < max) end++;
            if (end - start < min) {
                state.error(error);
                return null;
            }
            r.setCursor(end);
            return s.substring(start, end);
        };
    }
}
