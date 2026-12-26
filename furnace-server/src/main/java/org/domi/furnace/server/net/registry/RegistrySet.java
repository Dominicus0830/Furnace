// 클라이언트에 보낼 동기화 레지스트리별 엔트리 id 목록을 리소스에서 로드/조회. 보낼 때의 모양은 RegistryCodec.
// 데이터 팩·플러그인이 더한(또는 덮어쓴) 항목은 네트워크 NBT 데이터를 함께 들고 있다.
package org.domi.furnace.server.net.registry;

import org.domi.furnace.api.GameVersion;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.net.io.nbt.NbtCompound;

@VanillaPort("net.minecraft.core.RegistrySynchronization")
public final class RegistrySet {

    // 삽입 순서 유지 — 레지스트리 순서/엔트리 순서가 곧 클라가 받는 인덱스가 된다.
    private final Map<String, List<String>> registries;
    // 데이터 팩·플러그인 항목의 전송 데이터(hasData=true 로 보낼 NBT). 바닐라 항목은 core 가 준다.
    private final Map<String, Map<String, NbtCompound>> data;
    // 늦은 꼬리: 시작 뒤(첫 접속 전) 플러그인이 끝에 붙인 항목. 같은 뿌리에서 나온 세트가 모두 같은 꼬리를 본다.
    private final LateTail tail;
    // 바닐라 항목의 내용(없으면 null). 처음 쓸 때 만든다.
    private final CoreData core;
    // 게임 시작 패킷에 싣는 전체 NBT. 첫 접속 때 한 번 만들고 그대로 쓴다.
    private volatile NbtCompound codec;

    /** 바닐라 core 항목의 전송 데이터. 모르는 항목(바닐라 데이터를 읽지 못한 환경)은 null. */
    @FunctionalInterface
    public interface CoreData {
        NbtCompound data(String registry, String entry);
    }

    private RegistrySet(Map<String, List<String>> registries) {
        this(registries, Map.of(), new LateTail(), null);
    }

    private RegistrySet(Map<String, List<String>> registries, Map<String, Map<String, NbtCompound>> data, LateTail tail, CoreData core) {
        this.registries = registries;
        this.data = data;
        this.tail = tail;
        this.core = core;
    }

    /** 바닐라 core 항목의 내용을 단 세트(나머지는 그대로). */
    public RegistrySet withCore(CoreData coreData) { return new RegistrySet(registries, data, tail, coreData); }

    /** 바닐라 core 항목까지 포함한 전송 데이터. 구할 수 없으면 null. */
    public NbtCompound fullData(String registry, String entry) {
        NbtCompound d = data(registry, entry);
        return d != null || core == null ? d : core.data(registry, entry);
    }

    /** 게임 시작 패킷의 레지스트리 NBT. 첫 접속이 부르면 늦은 꼬리를 닫는다(그 뒤에는 내용이 바뀌지 않는다). */
    public NbtCompound networkCodec() {
        NbtCompound c = codec;
        if (c != null) return c;
        synchronized (tail) {
            tail.close();
            if (codec == null) codec = RegistryCodec.encode(this);
            return codec;
        }
    }

    /** 늦게 붙일 수 있는 레지스트리(Paper 에서 플러그인이 얼림을 풀고 넣는 바이옴 — Terra 등). */
    public static final List<String> LATE_REGISTRIES = List.of("minecraft:worldgen/biome");

    /**
     * 시작 뒤 붙인 항목(바닐라 MappedRegistry#register 가 얼림을 푼 레지스트리 끝에 붙이는 것). 번호는 그 세트의 목록 끝 다음이라 기존 번호는
     * 그대로다. 첫 플레이어가 레지스트리를 받으면 닫힌다(그 뒤 항목은 클라이언트가 모른다). 읽기는 잠금 없이, 쓰기는 하나씩.
     */
    public static final class LateTail {
        private final Map<String, java.util.concurrent.CopyOnWriteArrayList<String>> entries = new java.util.concurrent.ConcurrentHashMap<>();
        private final Map<String, NbtCompound> data = new java.util.concurrent.ConcurrentHashMap<>();
        private volatile boolean closed;

        java.util.concurrent.CopyOnWriteArrayList<String> list(String registry) {
            return LATE_REGISTRIES.contains(registry) ? entries.computeIfAbsent(registry, k -> new java.util.concurrent.CopyOnWriteArrayList<>()) : null;
        }

        /** 이제 받지 않는다(첫 접속이 레지스트리를 받았다). */
        public void close() { closed = true; }

        public boolean closed() { return closed; }

        private static String key(String registry, String entry) { return registry + " " + entry; }
    }

    /** 이 세트가 보는 늦은 꼬리(같은 뿌리의 세트끼리 같다). */
    public LateTail lateTail() { return tail; }

    /**
     * 늦은 항목 하나를 끝에 붙이고 번호를 돌려준다. 이미 있으면 IllegalArgumentException, 닫혔으면 바닐라처럼
     * {@code IllegalStateException("Registry is already frozen (trying to add key …)")}, 늦게 붙일 수 없는 레지스트리면 IllegalArgumentException.
     */
    public int appendLate(String registry, String entry, NbtCompound entryData) {
        synchronized (tail) {
            if (tail.closed) throw new IllegalStateException("Registry is already frozen (trying to add key ResourceKey[" + registry + " / " + entry + "])");
            List<String> late = tail.list(registry);
            if (late == null || !registries.containsKey(registry)) throw new IllegalArgumentException("registry cannot take late entries: " + registry);
            if (indexOf(registry, entry) >= 0) throw new IllegalArgumentException("entry already exists: " + registry + " " + entry);
            if (entryData != null) tail.data.put(LateTail.key(registry, entry), entryData);
            late.add(entry);
            return registries.get(registry).size() + late.size() - 1;
        }
    }

    /** 레지스트리 하나에 더하는 항목 하나. data 는 클라이언트가 받는 NBT 본문. */
    public record Extra(String registry, String entry, NbtCompound data) {}

    /**
     * 이 세트 뒤에 extras 를 레지스트리별로 같은 순서로 덧붙인 새 세트. 바닐라 항목의 인덱스는 그대로라서 기존 id(월드젠 표 등)는 유지된다.
     * 이미 있는 항목이거나 알 수 없는 레지스트리면 IllegalArgumentException.
     */
    public RegistrySet withExtras(List<Extra> extras) {
        if (extras.isEmpty()) return this;
        Map<String, List<String>> map = new LinkedHashMap<>();
        registries.forEach((k, v) -> map.put(k, new ArrayList<>(v)));
        Map<String, Map<String, NbtCompound>> extraData = new LinkedHashMap<>();
        data.forEach((k, v) -> extraData.put(k, new LinkedHashMap<>(v)));
        for (Extra e : extras) {
            List<String> list = map.get(e.registry());
            if (list == null) throw new IllegalArgumentException("unknown registry: " + e.registry());
            if (list.contains(e.entry()) || tailHas(e.registry(), e.entry())) throw new IllegalArgumentException("entry already exists: " + e.registry() + " " + e.entry());
            list.add(e.entry());
            extraData.computeIfAbsent(e.registry(), k -> new LinkedHashMap<>()).put(e.entry(), e.data());
        }
        return new RegistrySet(map, extraData, tail, core);
    }

    private boolean tailHas(String registry, String entry) {
        List<String> late = tail.entries.get(registry);
        return late != null && late.contains(entry);
    }

    /** 데이터 팩·플러그인 항목의 전송 데이터(클라가 아는 바닐라 core 항목이거나 없으면 null). */
    public NbtCompound data(String registry, String entry) {
        Map<String, NbtCompound> m = data.get(registry);
        NbtCompound d = m == null ? null : m.get(entry);
        return d != null ? d : tail.data.get(LateTail.key(registry, entry));
    }

    private static final String DEFAULT_RESOURCE = "registries/" + GameVersion.RESOURCE_TAG + ".txt";
    private static volatile RegistrySet current;

    /**
     * 서버가 지금 쓰는 동기화 레지스트리(데이터 팩을 읽은 뒤 DataPackManager 가 건다). 아직 없으면 내장 1.21.1 목록.
     * 서버가 돌기 시작한 뒤에는 바뀌지 않는다(바닐라: 동적 레지스트리는 시작 때 한 번 읽는다).
     */
    public static RegistrySet current() {
        RegistrySet c = current;
        if (c == null) current = c = load(DEFAULT_RESOURCE);
        return c;
    }

    /** 지금 레지스트리를 건다(null 이면 내장 목록으로 되돌린다). */
    public static void install(RegistrySet set) { current = set; }

    /** 레지스트리 하나를 바꾼 새 묶음(순서는 그대로, 새 레지스트리면 끝에 붙는다). entryData 는 보낼 데이터가 있는 엔트리만. */
    public RegistrySet with(String registry, List<String> entries, Map<String, NbtCompound> entryData) {
        Map<String, List<String>> r = new LinkedHashMap<>(registries);
        List<String> late = tail.entries.get(registry);
        // 늦은 꼬리는 늘 끝에 따로 붙으니, 받은 목록(앞 세트의 entries 를 이어 만든 것)에서 뺀다
        if (late != null && !late.isEmpty()) entries = entries.stream().filter(e -> !late.contains(e)).toList();
        r.put(registry, List.copyOf(entries));
        Map<String, Map<String, NbtCompound>> d = new LinkedHashMap<>(data);
        if (entryData == null || entryData.isEmpty()) d.remove(registry);
        else d.put(registry, Map.copyOf(entryData));
        return new RegistrySet(r, d, tail, core);
    }

    /** 데이터를 실어 보내는 엔트리가 하나라도 있는가(늦은 항목은 늘 데이터를 싣는다). */
    public boolean hasData(String registry) {
        if (data.containsKey(registry)) return true;
        List<String> late = tail.entries.get(registry);
        return late != null && !late.isEmpty();
    }

    public static RegistrySet load(String resourcePath) {
        Map<String, List<String>> map = new LinkedHashMap<>();
        ClassLoader cl = RegistrySet.class.getClassLoader();
        try (InputStream in = org.domi.furnace.server.data.BuiltinResources.stream(resourcePath)) {
            if (in == null) {
                throw new IllegalStateException("registry resource is missing: " + resourcePath);
            }
            try (BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
                String line;
                while ((line = r.readLine()) != null) {
                    line = line.strip();
                    if (line.isEmpty() || line.startsWith("#")) continue;
                    int sp = line.indexOf(' ');
                    if (sp < 0) continue;
                    String registry = line.substring(0, sp);
                    String entry = line.substring(sp + 1).strip();
                    map.computeIfAbsent(registry, k -> new ArrayList<>()).add(entry);
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return new RegistrySet(map);
    }

    /** 모든 레지스트리 키(삽입 순서). */
    public List<String> registryKeys() {
        return new ArrayList<>(registries.keySet());
    }

    /**
     * 주어진 레지스트리의 엔트리 id 목록(없으면 빈 목록). 늦게 붙일 수 있는 레지스트리는 늦은 꼬리까지 이어 보는 살아 있는 보기다
     * (들고 있으면 나중에 붙은 항목도 보인다 — 바닐라 레지스트리 객체처럼).
     */
    public List<String> entries(String registry) {
        List<String> base = registries.getOrDefault(registry, List.of());
        java.util.concurrent.CopyOnWriteArrayList<String> late = registries.containsKey(registry) ? tail.list(registry) : null;
        return late == null ? base : new Joined(base, late);
    }

    /** registry 안 entry의 0-기반 인덱스(없으면 -1). */
    public int indexOf(String registry, String entry) {
        List<String> base = registries.getOrDefault(registry, List.of());
        int i = base.indexOf(entry);
        if (i >= 0) return i;
        List<String> late = tail.entries.get(registry);
        int j = late == null ? -1 : late.indexOf(entry);
        return j < 0 ? -1 : base.size() + j;
    }

    /** 바탕 목록 + 늦은 꼬리를 잇는 읽기 전용 보기. */
    private static final class Joined extends java.util.AbstractList<String> implements java.util.RandomAccess {
        private final List<String> base;
        private final List<String> late;

        Joined(List<String> base, List<String> late) {
            this.base = base;
            this.late = late;
        }

        @Override
        public String get(int i) {
            int n = base.size();
            return i < n ? base.get(i) : late.get(i - n);
        }

        @Override
        public int size() { return base.size() + late.size(); }

        @Override
        public int indexOf(Object o) {
            int i = base.indexOf(o);
            if (i >= 0) return i;
            int j = late.indexOf(o);
            return j < 0 ? -1 : base.size() + j;
        }

        @Override
        public boolean contains(Object o) { return base.contains(o) || late.contains(o); }
    }


}
