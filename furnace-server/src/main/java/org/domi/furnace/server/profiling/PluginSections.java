// /perf 기록 중 플러그인이 프로파일러(바닐라 ProfilerFiller)에 push·pop 한 구간과 센 값. Paper 는 기록 중 getProfiler 가 ActiveProfiler 라
// 플러그인 구간이 보고서의 프로파일 나무에 들어간다 — Furnace 는 서버 쪽 표본과 따로 이 나무를 모아 보고서에 넣는다.
// 스레드마다 경로 쌓기(ThreadLocal), 합계는 아무 스레드에서 더한다. 경로 구분은 바닐라처럼 '\u001e', 뿌리는 "root".
package org.domi.furnace.server.profiling;

import java.util.ArrayDeque;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.LongAdder;

public final class PluginSections {

    /** 바닐라 ProfilerFiller.ROOT·ProfileResults.PATH_SEPARATOR. */
    public static final String ROOT = "root";
    public static final char SEPARATOR = '\u001e';

    private record Frame(String path, long start) {}

    private static final class Stat {
        final LongAdder count = new LongAdder();
        final LongAdder nanos = new LongAdder();
        final Map<String, LongAdder> counters = new ConcurrentHashMap<>();
    }

    private final ConcurrentHashMap<String, Stat> paths = new ConcurrentHashMap<>();
    private final ThreadLocal<ArrayDeque<Frame>> stacks = ThreadLocal.withInitial(ArrayDeque::new);

    private String current() {
        Frame f = stacks.get().peek();
        return f == null ? ROOT : f.path();
    }

    /** ProfilerFiller.push. */
    public void push(String name) {
        stacks.get().push(new Frame(current() + SEPARATOR + name, System.nanoTime()));
    }

    /** ProfilerFiller.pop — 짝 없는 pop 은 바닐라처럼 무시한다(바닐라는 오류 로그). */
    public void pop() {
        Frame f = stacks.get().poll();
        if (f == null) return;
        Stat s = paths.computeIfAbsent(f.path(), k -> new Stat());
        s.count.increment();
        s.nanos.add(System.nanoTime() - f.start());
    }

    /** ProfilerFiller.incrementCounter: 지금 경로에 센 값. */
    public void count(String name, int n) {
        paths.computeIfAbsent(current(), k -> new Stat()).counters.computeIfAbsent(name, k -> new LongAdder()).add(n);
    }

    public boolean isEmpty() { return paths.isEmpty(); }

    /** 보고서 글: 경로 순으로 "[깊이] 이름(횟수) - 합 ms, 평균 ms" 와 그 아래 "#센 이름 값"(바닐라 ProfileResults 꼴). */
    public String report() {
        StringBuilder b = new StringBuilder("---- Plugin Profiler Sections ----\n");
        Map<String, Stat> sorted = new TreeMap<>(paths);
        for (var e : sorted.entrySet()) {
            String[] parts = e.getKey().split(String.valueOf(SEPARATOR));
            int depth = parts.length - 1;
            String indent = "|   ".repeat(Math.max(0, depth - 1));
            Stat s = e.getValue();
            long count = s.count.sum();
            double total = s.nanos.sum() / 1.0E6;
            if (count > 0) {
                b.append(String.format(java.util.Locale.ROOT, "[%02d] %s%s(%d) - %.3f ms total, %.3f ms average%n", depth, indent, parts[parts.length - 1], count,
                        total, total / count));
            }
            for (var c : new TreeMap<>(s.counters).entrySet()) {
                b.append(String.format(java.util.Locale.ROOT, "[%02d] %s#%s %d%n", depth, indent + (depth > 0 ? "|   " : ""), c.getKey(), c.getValue().sum()));
            }
        }
        return b.toString();
    }
}
