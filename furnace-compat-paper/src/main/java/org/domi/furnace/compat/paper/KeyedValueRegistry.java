package org.domi.furnace.compat.paper;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.stream.Stream;
import org.bukkit.Keyed;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.domi.furnace.api.Furnace;

/**
 * 키 값 레지스트리(Paper CraftRegistry 의 몸) — 고양이 변종·주민 직업·주민 종류(바닐라 고정 목록)와 늑대 변종(데이터 팩 레지스트리). 키마다 한 객체라
 * {@code ==} 가 된다. 값은 키마다 한 번만 만든다 — Craft 값 클래스가 Paper 처럼 만든 차례를 ordinal 로 센다(바닐라 목록 차례).
 * <p>값은 처음 쓸 때 만든다: 값 클래스가 기본 메서드를 가진 인터페이스(Profession 등)를 구현하면 값을 만들 때 그 인터페이스가 초기화되고, 그 인터페이스의
 * 상수 초기화가 이 레지스트리를 다시 부른다. 그래서 값을 만들기 전에 그 인터페이스 초기화를 먼저 끝낸다(같은 스레드 재진입은 JVM 이 그대로 통과시킨다).
 * serverRegistry 가 있으면 그 서버 레지스트리에 더해진 값(데이터 팩)도 처음 찾을 때 만들고, 돌 때는 서버 레지스트리 순서다(서버가 없거나 비었으면 바닐라 목록).
 */
public final class KeyedValueRegistry<T extends Keyed> implements Registry<T> {

    private final Class<T> type;
    private final List<String> vanilla;
    private final String serverRegistry;
    private final Function<NamespacedKey, T> make;
    private final Map<NamespacedKey, T> byKey = new ConcurrentHashMap<>();
    private volatile boolean built;

    public KeyedValueRegistry(Class<T> type, List<String> vanilla, String serverRegistry, Function<NamespacedKey, T> make) {
        this.type = type;
        this.vanilla = List.copyOf(vanilla);
        this.serverRegistry = serverRegistry;
        this.make = make;
    }

    private void ensure() {
        if (built) return;
        try {   // 값 인터페이스 초기화를 먼저(상수 초기화가 여기로 다시 들어온다 — 그때는 아래에서 값을 만든다)
            Class.forName(type.getName(), true, type.getClassLoader());
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException(e);
        }
        synchronized (this) {
            if (built) return;
            for (String k : vanilla) {
                NamespacedKey key = NamespacedKey.minecraft(k);
                byKey.computeIfAbsent(key, x -> make.apply(x));
            }
            built = true;
        }
    }

    @Override
    public T get(NamespacedKey key) {
        if (key == null) return null;
        ensure();
        T t = byKey.get(key);
        if (t != null || serverRegistry == null) return t;
        Furnace f = Furnace.serverOrNull();
        if (f == null || !f.gameRegistries().contains(serverRegistry, key.toString())) return null;
        return byKey.computeIfAbsent(key, k -> make.apply(k));
    }

    @Override
    public Iterator<T> iterator() {
        ensure();
        List<T> out = new ArrayList<>();
        Furnace f = serverRegistry == null ? null : Furnace.serverOrNull();
        if (f != null) {
            for (String id : f.gameRegistries().entries(serverRegistry)) {
                NamespacedKey key = NamespacedKey.fromString(id);
                T t = key == null ? null : get(key);
                if (t != null) out.add(t);
            }
        }
        if (out.isEmpty()) for (String k : vanilla) out.add(byKey.get(NamespacedKey.minecraft(k)));
        return Collections.unmodifiableList(out).iterator();
    }

    @Override
    public Stream<T> stream() {
        List<T> all = new ArrayList<>();
        iterator().forEachRemaining(all::add);
        return all.stream();
    }

    @Override
    public String toString() { return "Registry[" + type.getSimpleName() + "]"; }
}
