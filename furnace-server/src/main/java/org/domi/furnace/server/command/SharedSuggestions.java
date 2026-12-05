// 바닐라 SharedSuggestionProvider.suggest — 입력이 후보의 앞이나 '_'·'.' 다음 부분과 맞으면 제안.
package org.domi.furnace.server.command;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;
import java.util.concurrent.CompletableFuture;
import org.domi.furnace.server.command.brigadier.Suggestions;
import org.domi.furnace.server.command.brigadier.SuggestionsBuilder;
import org.domi.furnace.server.VanillaPort;

@VanillaPort("net.minecraft.commands.SharedSuggestionProvider")
public final class SharedSuggestions {

    private SharedSuggestions() {}

    public static CompletableFuture<Suggestions> suggest(Iterable<String> values, SuggestionsBuilder builder) {
        String remaining = builder.getRemaining().toLowerCase(Locale.ROOT);
        for (String s : values) if (matchesSubStr(remaining, s.toLowerCase(Locale.ROOT))) builder.suggest(s);
        return builder.buildFuture();
    }

    /** 바닐라 suggestResource — ':' 가 있으면 전체 id, 없으면 namespace 또는(minecraft 면) path 에 맞춰 본다. */
    public static CompletableFuture<Suggestions> suggestResource(Iterable<org.domi.furnace.server.data.ResourceId> ids, SuggestionsBuilder builder) {
        String remaining = builder.getRemaining().toLowerCase(Locale.ROOT);
        boolean full = remaining.indexOf(':') > -1;
        for (var id : ids) {
            boolean match = full ? matchesSubStr(remaining, id.toString())
                    : matchesSubStr(remaining, id.namespace()) || id.namespace().equals("minecraft") && matchesSubStr(remaining, id.path());
            if (match) builder.suggest(id.toString());
        }
        return builder.buildFuture();
    }

    /** 바닐라 suggestResource(ids, builder, prefix)(ey.java:81-96): 입력이 비면 전부, 아니면 입력과 접두의 공통 접두를 떼고 거른다(공통 접두가 없으면 없음). */
    public static CompletableFuture<Suggestions> suggestResource(Iterable<org.domi.furnace.server.data.ResourceId> ids, SuggestionsBuilder builder,
                                                                 String prefix) {
        String remaining = builder.getRemaining().toLowerCase(Locale.ROOT);
        if (remaining.isEmpty()) {
            for (var id : ids) builder.suggest(prefix + id);
            return builder.buildFuture();
        }
        int n = 0;
        while (n < remaining.length() && n < prefix.length() && remaining.charAt(n) == prefix.charAt(n)) n++;
        if (n == 0) return builder.buildFuture();
        String rest = remaining.substring(n);
        boolean full = rest.indexOf(':') > -1;
        for (var id : ids) {
            boolean match = full ? matchesSubStr(rest, id.toString())
                    : matchesSubStr(rest, id.namespace()) || id.namespace().equals("minecraft") && matchesSubStr(rest, id.path());
            if (match) builder.suggest(prefix + id);
        }
        return builder.buildFuture();
    }

    public static CompletableFuture<Suggestions> suggest(String[] values, SuggestionsBuilder builder) {
        return suggest(java.util.Arrays.asList(values), builder);
    }

    /** 바닐라 SharedSuggestionProvider.TextCoordinates — 좌표 인자 제안 후보("~ ~ ~" 또는 "^ ^ ^"). */
    public record TextCoordinates(String x, String y, String z) {
        public static final TextCoordinates DEFAULT_LOCAL = new TextCoordinates("^", "^", "^");
        public static final TextCoordinates DEFAULT_GLOBAL = new TextCoordinates("~", "~", "~");
    }

    /** 바닐라 suggest2DCoordinates: 입력한 좌표 수에 따라 다음 칸을 채운 후보를 제안(검증을 통과한 것만). */
    public static CompletableFuture<Suggestions> suggest2DCoordinates(String remaining, Collection<TextCoordinates> candidates,
                                                                      SuggestionsBuilder builder, Predicate<String> validator) {
        List<String> out = new ArrayList<>();
        if (remaining == null || remaining.isEmpty()) {
            for (TextCoordinates c : candidates) {
                String full = c.x() + " " + c.z();
                if (validator.test(full)) {
                    out.add(c.x());
                    out.add(full);
                }
            }
        } else {
            String[] parts = remaining.split(" ");
            if (parts.length == 1) {
                for (TextCoordinates c : candidates) {
                    String full = parts[0] + " " + c.z();
                    if (validator.test(full)) out.add(full);
                }
            }
        }
        return suggest(out, builder);
    }

    /** 바닐라 SharedSuggestionProvider.suggestCoordinates(3D): 비었으면 x, "x y", "x y z" 를, 한 칸·두 칸 입력이면 나머지를 채워 제안. */
    public static CompletableFuture<Suggestions> suggestCoordinates(String remaining, Collection<TextCoordinates> candidates,
                                                                    SuggestionsBuilder builder, Predicate<String> validator) {
        List<String> out = new ArrayList<>();
        if (remaining == null || remaining.isEmpty()) {
            for (TextCoordinates c : candidates) {
                String full = c.x() + " " + c.y() + " " + c.z();
                if (validator.test(full)) {
                    out.add(c.x());
                    out.add(c.x() + " " + c.y());
                    out.add(full);
                }
            }
        } else {
            String[] parts = remaining.split(" ");
            if (parts.length == 1) {
                for (TextCoordinates c : candidates) {
                    String full = parts[0] + " " + c.y() + " " + c.z();
                    if (validator.test(full)) {
                        out.add(parts[0] + " " + c.y());
                        out.add(full);
                    }
                }
            } else if (parts.length == 2) {
                for (TextCoordinates c : candidates) {
                    String full = parts[0] + " " + parts[1] + " " + c.z();
                    if (validator.test(full)) out.add(full);
                }
            }
        }
        return suggest(out, builder);
    }

    public static boolean matchesSubStr(String input, String substring) {
        for (int i = 0; !substring.startsWith(input, i); i++) {
            int dot = substring.indexOf('.', i);
            int under = substring.indexOf('_', i);
            if (Math.max(dot, under) < 0) return false;
            if (dot >= 0 && under >= 0) i = Math.min(under, dot);
            else i = dot >= 0 ? dot : under;
        }
        return true;
    }
}
