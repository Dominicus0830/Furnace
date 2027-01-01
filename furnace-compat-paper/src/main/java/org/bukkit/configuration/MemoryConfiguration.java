package org.bukkit.configuration;

import com.google.common.base.Preconditions;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.bukkit.configuration.serialization.ConfigurationSerialization;
import org.domi.furnace.compat.paper.ConfigPaths;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** 메모리 안의 설정 루트(기본값 설정과 옵션을 갖는다). */
public class MemoryConfiguration extends MemorySection implements Configuration {

    protected Configuration defaults;
    protected MemoryConfigurationOptions options;

    /** addDefault 가 만든 기본값 설정이면 그 구분자로 마지막에 맞춘 값, 플러그인이 준 설정이면 0. 플러그인이 구분자를 바꿨으면 더 건드리지 않는다. */
    private char madeSeparator;

    public MemoryConfiguration() {}

    public MemoryConfiguration(@Nullable Configuration defaults) { this.defaults = defaults; }

    @Override
    public void addDefault(@NotNull String path, @Nullable Object value) {
        Preconditions.checkArgument(path != null, "Path may not be null");
        if (defaults == null) {
            defaults = new MemoryConfiguration();
            madeSeparator = defaults.options().pathSeparator();
        }
        getDefaults().set(path, value);
    }

    @Override
    public void addDefaults(@NotNull Map<String, Object> defaults) {
        Preconditions.checkArgument(defaults != null, "Defaults may not be null");
        for (Map.Entry<String, Object> e : defaults.entrySet()) addDefault(e.getKey(), e.getValue());
    }

    @Override
    public void addDefaults(@NotNull Configuration defaults) {
        Preconditions.checkArgument(defaults != null, "Defaults may not be null");
        for (String k : defaults.getKeys(true)) if (!defaults.isConfigurationSection(k)) addDefault(k, defaults.get(k));
    }

    @Override
    public void setDefaults(@NotNull Configuration defaults) {
        Preconditions.checkArgument(defaults != null, "Defaults may not be null");
        this.defaults = defaults;
        this.madeSeparator = 0;
    }

    /**
     * 기본값 설정(부를 때마다 같은 객체). addDefault 가 만든 것은 이 설정의 구분자를 따라간다 —
     * {@value ConfigPaths#PAPER_DEFAULT_SEPARATOR_OPTION} 을 켜면 Paper 처럼 언제나 '.' 이다.
     */
    @Override
    public Configuration getDefaults() {
        if (madeSeparator != 0 && defaults != null && defaults.options().pathSeparator() == madeSeparator) {
            char want = ConfigPaths.paperDefaultSeparator() ? '.' : options().pathSeparator();
            if (want != madeSeparator) {
                defaults.options().pathSeparator(want);
                madeSeparator = want;
            }
        }
        return defaults;
    }

    @Override
    public ConfigurationSection getParent() { return null; }

    @Override
    public MemoryConfigurationOptions options() {
        if (options == null) options = new MemoryConfigurationOptions(this);
        return options;
    }

    // ------------------------------------------------------------------ 늦게 등록된 별칭(호환 모듈 전용)
    //
    // Paper 는 모르는 별칭이 든 파일을 읽으면 읽기 전체가 예외로 끝난다. 여기서는 그 자리를 구역(목록 안이면 맵)으로 두고, 클래스가 등록된 뒤 첫 읽기에서 되살린다.

    private boolean pending;
    private int epoch;

    /** 다시 시도할 때가 됐는가(남은 자리가 있고 그 뒤 클래스 등록이 바뀌었을 때만). */
    final boolean pendingAliases() { return pending && epoch != ConfigurationSerialization.epoch(); }

    /** 하위 클래스(YamlConfiguration)가 읽은 뒤 알린다: 되살리지 못한 자리가 남았는가. */
    protected final void pendingAliases(boolean pending) {
        this.pending = pending;
        this.epoch = ConfigurationSerialization.epoch();
    }

    final void reviveLate() {
        pendingAliases(false);   // 되살리는 동안의 읽기가 다시 들어오지 않게
        pendingAliases(reviveSection(this));
    }

    private static boolean reviveSection(MemorySection s) {
        boolean left = false;
        for (SectionPathData d : s.map.values()) {
            Object v = revive(d.getData());
            d.setData(v);
            left |= unrevived(v);
        }
        return left;
    }

    /** 별칭이 이제 등록된 구역·맵이면 그 객체. 안쪽이 바뀐 목록·맵은 새로 만들고(플러그인이 넣은 고정 목록일 수 있다) 바뀐 것이 없으면 받은 값 그대로다. */
    private static Object revive(Object v) {
        if (v instanceof MemorySection s) {
            reviveSection(s);
            SectionPathData alias = s.map.get(ConfigurationSerialization.SERIALIZED_TYPE_KEY);
            return alias != null && known(alias.getData()) ? made(plain(s), v) : v;
        }
        if (v instanceof Map<?, ?> m) {
            Map<Object, Object> out = new LinkedHashMap<>();
            boolean changed = false;
            for (Map.Entry<?, ?> e : m.entrySet()) {
                Object o = revive(e.getValue());
                changed |= o != e.getValue();
                out.put(e.getKey(), o);
            }
            Object now = changed ? out : v;
            return known(out.get(ConfigurationSerialization.SERIALIZED_TYPE_KEY)) ? made(out, now) : now;
        }
        if (v instanceof List<?> l) {
            List<Object> out = new ArrayList<>(l.size());
            boolean changed = false;
            for (Object e : l) {
                Object o = revive(e);
                changed |= o != e;
                out.add(o);
            }
            return changed ? out : v;
        }
        return v;
    }

    private static boolean known(Object alias) { return alias instanceof String a && ConfigurationSerialization.getClassByAlias(a) != null; }

    private static Object made(Map<?, ?> raw, Object otherwise) {
        Map<String, Object> args = new LinkedHashMap<>();
        for (Map.Entry<?, ?> e : raw.entrySet()) args.put(String.valueOf(e.getKey()), e.getValue());
        Object o = ConfigurationSerialization.deserializeObject(args);
        return o == null ? otherwise : o;
    }

    private static Map<String, Object> plain(MemorySection s) {
        Map<String, Object> out = new LinkedHashMap<>();
        s.map.forEach((k, d) -> out.put(k, d.getData() instanceof MemorySection c ? plain(c) : d.getData()));
        return out;
    }

    private static boolean unrevived(Object v) {
        if (v instanceof MemorySection s) {
            if (s.map.containsKey(ConfigurationSerialization.SERIALIZED_TYPE_KEY)) return true;
            for (SectionPathData d : s.map.values()) if (unrevived(d.getData())) return true;
        } else if (v instanceof Map<?, ?> m) {
            if (m.containsKey(ConfigurationSerialization.SERIALIZED_TYPE_KEY)) return true;
            for (Object o : m.values()) if (unrevived(o)) return true;
        } else if (v instanceof List<?> l) {
            for (Object o : l) if (unrevived(o)) return true;
        }
        return false;
    }

    /** 하위 클래스용: 키를 쪼개지 않고 넣는다({@link MemorySection#putLiteral}). */
    protected static void putLiteral(MemorySection section, String key, Object value, List<String> comments, List<String> inlineComments) {
        section.putLiteral(key, value, comments, inlineComments);
    }

    /** 하위 클래스용: 쪼개지 않은 키의 빈 구역. */
    protected static MemorySection literalSection(MemorySection parent, String key) { return parent.literalSection(key); }
}
