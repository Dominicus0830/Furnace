package org.bukkit.configuration;

import com.google.common.base.Preconditions;
import java.util.LinkedHashSet;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.OfflinePlayer;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.bukkit.configuration.serialization.ConfigurationSerializable;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.NumberConversions;

/**
 * 메모리 안의 설정 구역. 키마다 값의 참조를 그대로 들고 있다(목록·직렬화 객체·int[] 등도 넣은 그 객체). 경로는 루트 옵션의 구분자로 나눈다.
 */
public class MemorySection implements ConfigurationSection {

    protected final Map<String, SectionPathData> map = new LinkedHashMap<>();
    private final Configuration root;
    private final ConfigurationSection parent;
    private final String path;
    private final String fullPath;

    /** 루트 구역 전용 — 하위 클래스가 Configuration 이어야 한다. */
    protected MemorySection() {
        if (!(this instanceof Configuration self)) throw new IllegalStateException("Cannot construct a root MemorySection when not a Configuration");
        this.path = "";
        this.fullPath = "";
        this.parent = null;
        this.root = self;
    }

    protected MemorySection(@NotNull ConfigurationSection parent, @NotNull String path) {
        Preconditions.checkArgument(parent != null, "Parent cannot be null");
        Preconditions.checkArgument(path != null, "Path cannot be null");
        this.path = path;
        this.parent = parent;
        this.root = parent.getRoot();
        Preconditions.checkArgument(root != null, "Path cannot be orphaned");
        this.fullPath = createPath(parent, path);
    }

    // ------------------------------------------------------------------ 호환 모듈 전용

    /** 키를 구분자로 쪼개지 않고 그대로 넣는다(되살리지 못한 {@code ==} 구역의 안쪽 — 키가 그 클래스의 자료라 바뀌면 안 된다). */
    final void putLiteral(String key, Object value, List<String> comments, List<String> inlineComments) {
        SectionPathData data = new SectionPathData(value);
        data.setComments(comments);
        data.setInlineComments(inlineComments);
        map.put(key, data);
    }

    /** 쪼개지 않은 키로 만든 빈 구역. */
    final MemorySection literalSection(String key) { return new MemorySection(this, key); }

    /** 읽을 때 모르던 별칭이 그 뒤 등록됐으면 한 번에 되살린다(읽기 입구마다). 남은 것이 없으면 아무것도 안 한다. */
    private void reviveLate() {
        if (root instanceof MemoryConfiguration c && c.pendingAliases()) c.reviveLate();
    }

    // ------------------------------------------------------------------ 구역

    @Override
    public Set<String> getKeys(boolean deep) {
        reviveLate();
        Set<String> out = new LinkedHashSet<>();
        if (root.options().copyDefaults()) {
            ConfigurationSection d = getDefaultSection();
            if (d != null) out.addAll(d.getKeys(deep));
        }
        mapChildrenKeys(out, this, deep);
        return out;
    }

    @Override
    public Map<String, Object> getValues(boolean deep) {
        reviveLate();
        Map<String, Object> out = new LinkedHashMap<>();
        if (root.options().copyDefaults()) {
            ConfigurationSection d = getDefaultSection();
            if (d != null) out.putAll(d.getValues(deep));
        }
        mapChildrenValues(out, this, deep);
        return out;
    }

    protected void mapChildrenKeys(@NotNull Set<String> output, @NotNull ConfigurationSection section, boolean deep) {
        if (!(section instanceof MemorySection s)) {
            for (String k : section.getKeys(deep)) output.add(createPath(section, k, this));
            return;
        }
        for (Map.Entry<String, SectionPathData> e : s.map.entrySet()) {
            output.add(createPath(section, e.getKey(), this));
            if (deep && e.getValue().getData() instanceof ConfigurationSection child) mapChildrenKeys(output, child, true);
        }
    }

    protected void mapChildrenValues(@NotNull Map<String, Object> output, @NotNull ConfigurationSection section, boolean deep) {
        if (!(section instanceof MemorySection s)) {
            for (Map.Entry<String, Object> e : section.getValues(deep).entrySet()) output.put(createPath(section, e.getKey(), this), e.getValue());
            return;
        }
        for (Map.Entry<String, SectionPathData> e : s.map.entrySet()) {
            String at = createPath(section, e.getKey(), this);
            Object v = e.getValue().getData();
            output.remove(at);   // SPIGOT-4558: 자기 키는 뒤로 — 기본값에만 있는 키가 앞에 남는다
            output.put(at, v);
            if (deep && v instanceof ConfigurationSection child) mapChildrenValues(output, child, true);
        }
    }

    @Override
    public boolean contains(String path) { return contains(path, false); }

    @Override
    public boolean contains(String path, boolean ignoreDefault) { return (ignoreDefault ? get(path, null) : get(path)) != null; }

    @Override
    public boolean isSet(String path) { return root.options().copyDefaults() ? contains(path) : get(path, null) != null; }

    @Override
    public String getCurrentPath() { return fullPath; }

    @Override
    public String getName() { return path; }

    @Override
    public Configuration getRoot() { return root; }

    @Override
    public ConfigurationSection getParent() { return parent; }

    @Override
    public void addDefault(String path, Object value) {
        Preconditions.checkArgument(path != null, "Path cannot be null");
        if (root == this) throw new UnsupportedOperationException("Unsupported addDefault(String, Object) implementation");
        root.addDefault(createPath(this, path), value);
    }

    @Override
    public ConfigurationSection getDefaultSection() {
        Configuration d = root.getDefaults();
        return d != null && d.isConfigurationSection(fullPath) ? d.getConfigurationSection(fullPath) : null;
    }

    // ------------------------------------------------------------------ 값
    //
    // get(path, def) 는 자기 데이터에 없으면 def 다(기본값 설정은 보지 않는다). 인자 하나짜리만 기본값 설정의 값을 def 로 넘긴다.
    // getInt·getBoolean 등은 값이 그 종류(Number·Boolean)가 아니면 def — 따옴표 친 '5' 는 숫자가 아니다.
    // 구분자 사이의 빈 단계는 "지금 구역"이다(getConfigurationSection("") 이 자신이므로).

    @Override
    public void set(String path, Object value) {
        Preconditions.checkArgument(path != null && !path.isEmpty(), "Cannot set to an empty path");
        char sep = root.options().pathSeparator();
        ConfigurationSection section = this;
        int from = 0;
        for (int at; (at = path.indexOf(sep, from)) != -1; from = at + 1) {
            String node = path.substring(from, at);
            ConfigurationSection next = section.getConfigurationSection(node);
            if (next == null) {
                if (value == null) return;   // 지울 것이 없다 — 가운데 구역을 만들지 않는다
                next = section.createSection(node);
            }
            section = next;
        }
        String key = path.substring(from);
        if (section != this) {
            section.set(key, value);
            return;
        }
        if (value == null) {
            map.remove(key);
            return;
        }
        SectionPathData entry = map.get(key);
        if (entry == null) map.put(key, new SectionPathData(value));
        else entry.setData(value);   // 주석은 남는다
    }

    @Override
    public Object get(String path) { return get(path, getDefault(path)); }

    @Override
    public Object get(String path, Object def) {
        Preconditions.checkArgument(path != null, "Path cannot be null");
        if (path.isEmpty()) return this;
        reviveLate();
        char sep = root.options().pathSeparator();
        ConfigurationSection section = this;
        int from = 0;
        for (int at; (at = path.indexOf(sep, from)) != -1; from = at + 1) {
            String node = path.substring(from, at);
            if (!section.contains(node, true)) return def;
            section = section.getConfigurationSection(node);
            if (section == null) return def;
        }
        String key = path.substring(from);
        if (section != this) return section.get(key, def);
        SectionPathData entry = map.get(key);
        return entry == null ? def : entry.getData();
    }

    /** 기본값 설정의 같은 경로 값(없으면 null). 경로는 이 구역의 전체 경로를 루트 구분자로 이은 것이고 기본값 설정은 자기 구분자로 읽는다. */
    @Nullable
    protected Object getDefault(@NotNull String path) {
        Preconditions.checkArgument(path != null, "Path cannot be null");
        Configuration d = root.getDefaults();
        return d == null ? null : d.get(createPath(this, path));
    }

    @Override
    public ConfigurationSection createSection(String path) {
        Preconditions.checkArgument(path != null && !path.isEmpty(), "Cannot create section at empty path");
        char sep = root.options().pathSeparator();
        ConfigurationSection section = this;
        int from = 0;
        for (int at; (at = path.indexOf(sep, from)) != -1; from = at + 1) {
            String node = path.substring(from, at);
            ConfigurationSection next = section.getConfigurationSection(node);
            section = next == null ? section.createSection(node) : next;
        }
        String key = path.substring(from);
        if (section != this) return section.createSection(key);
        ConfigurationSection made = new MemorySection(this, key);
        map.put(key, new SectionPathData(made));
        return made;
    }

    @Override
    public ConfigurationSection createSection(String path, Map<?, ?> map) {
        ConfigurationSection section = createSection(path);
        for (Map.Entry<?, ?> e : map.entrySet()) {
            if (e.getValue() instanceof Map<?, ?> inner) section.createSection(e.getKey().toString(), inner);
            else section.set(e.getKey().toString(), e.getValue());
        }
        return section;
    }

    @Override
    public String getString(String path) {
        Object def = getDefault(path);
        return getString(path, def != null ? def.toString() : null);
    }

    @Override
    public String getString(String path, String def) {
        Object v = get(path, def);
        return v != null ? v.toString() : def;
    }

    @Override
    public boolean isString(String path) { return get(path) instanceof String; }

    @Override
    public int getInt(String path) {
        return getInt(path, getDefault(path) instanceof Number n ? NumberConversions.toInt(n) : 0);
    }

    @Override
    public int getInt(String path, int def) {
        return get(path, def) instanceof Number n ? NumberConversions.toInt(n) : def;
    }

    @Override
    public boolean isInt(String path) { return get(path) instanceof Integer; }

    @Override
    public boolean getBoolean(String path) {
        return getBoolean(path, getDefault(path) instanceof Boolean b && b);
    }

    @Override
    public boolean getBoolean(String path, boolean def) {
        return get(path, def) instanceof Boolean b ? b : def;
    }

    @Override
    public boolean isBoolean(String path) { return get(path) instanceof Boolean; }

    @Override
    public double getDouble(String path) {
        return getDouble(path, getDefault(path) instanceof Number n ? NumberConversions.toDouble(n) : 0);
    }

    @Override
    public double getDouble(String path, double def) {
        return get(path, def) instanceof Number n ? NumberConversions.toDouble(n) : def;
    }

    @Override
    public boolean isDouble(String path) { return get(path) instanceof Double; }

    @Override
    public long getLong(String path) {
        return getLong(path, getDefault(path) instanceof Number n ? NumberConversions.toLong(n) : 0);
    }

    @Override
    public long getLong(String path, long def) {
        return get(path, def) instanceof Number n ? NumberConversions.toLong(n) : def;
    }

    @Override
    public boolean isLong(String path) { return get(path) instanceof Long; }

    @Override
    public List<?> getList(String path) {
        return getList(path, getDefault(path) instanceof List<?> l ? l : null);
    }

    @Override
    public List<?> getList(String path, List<?> def) {
        return get(path, def) instanceof List<?> l ? l : def;
    }

    @Override
    public boolean isList(String path) { return get(path) instanceof List; }

    protected boolean isPrimitiveWrapper(@Nullable Object o) {
        return o instanceof Integer || o instanceof Short || o instanceof Byte || o instanceof Long || o instanceof Double
                || o instanceof Float || o instanceof Boolean || o instanceof Character;
    }

    @Override
    public List<String> getStringList(String path) {
        List<String> out = new ArrayList<>();
        if (getList(path) instanceof List<?> l) for (Object o : l) if (o instanceof String || isPrimitiveWrapper(o)) out.add(String.valueOf(o));
        return out;
    }

    @Override
    public List<Integer> getIntegerList(String path) {
        List<Integer> out = new ArrayList<>();
        if (getList(path) instanceof List<?> l) {
            for (Object o : l) {
                if (o instanceof Integer i) out.add(i);
                else if (o instanceof String s) {
                    try {
                        out.add(Integer.valueOf(s));
                    } catch (NumberFormatException ignored) {
                        // 건너뜀(Paper 와 같다)
                    }
                } else if (o instanceof Character c) out.add((int) c);
                else if (o instanceof Number n) out.add(n.intValue());
            }
        }
        return out;
    }

    @Override
    public List<Byte> getByteList(String path) {
        return numbers(path, Byte.class, Byte::valueOf, c -> (byte) c.charValue(), Number::byteValue);
    }

    @Override
    public List<Short> getShortList(String path) {
        return numbers(path, Short.class, Short::valueOf, c -> (short) c.charValue(), Number::shortValue);
    }

    @Override
    public List<Float> getFloatList(String path) {
        return numbers(path, Float.class, Float::valueOf, c -> (float) c.charValue(), Number::floatValue);
    }

    /** Bukkit MemorySection: 같은 형·읽히는 문자열·글자·수만 모은다(나머지는 건너뛴다). */
    private <T> List<T> numbers(String path, Class<T> type, java.util.function.Function<String, T> parse,
            java.util.function.Function<Character, T> fromChar, java.util.function.Function<Number, T> fromNumber) {
        List<T> out = new ArrayList<>();
        if (getList(path) instanceof List<?> l) {
            for (Object o : l) {
                if (type.isInstance(o)) out.add(type.cast(o));
                else if (o instanceof String s) {
                    try {
                        out.add(parse.apply(s));
                    } catch (NumberFormatException ignored) {
                        // 건너뜀
                    }
                } else if (o instanceof Character c) out.add(fromChar.apply(c));
                else if (o instanceof Number n) out.add(fromNumber.apply(n));
            }
        }
        return out;
    }

    @Override
    public List<Character> getCharacterList(String path) {
        List<Character> out = new ArrayList<>();
        if (getList(path) instanceof List<?> l) {
            for (Object o : l) {
                if (o instanceof Character c) out.add(c);
                else if (o instanceof String s && s.length() == 1) out.add(s.charAt(0));
                else if (o instanceof Number n) out.add((char) n.intValue());
            }
        }
        return out;
    }

    @Override
    public List<Boolean> getBooleanList(String path) {
        List<Boolean> out = new ArrayList<>();
        if (getList(path) instanceof List<?> l) {
            for (Object o : l) {
                if (o instanceof Boolean b) out.add(b);
                else if ("true".equals(o)) out.add(true);    // Paper 는 대소문자를 가린다
                else if ("false".equals(o)) out.add(false);
            }
        }
        return out;
    }

    @Override
    public List<Double> getDoubleList(String path) {
        List<Double> out = new ArrayList<>();
        if (getList(path) instanceof List<?> l) {
            for (Object o : l) {
                if (o instanceof Double d) out.add(d);
                else if (o instanceof String s) {
                    try {
                        out.add(Double.valueOf(s));
                    } catch (NumberFormatException ignored) {
                        // 건너뜀
                    }
                } else if (o instanceof Character c) out.add((double) c);
                else if (o instanceof Number n) out.add(n.doubleValue());
            }
        }
        return out;
    }

    @Override
    public List<Long> getLongList(String path) {
        List<Long> out = new ArrayList<>();
        if (getList(path) instanceof List<?> l) {
            for (Object o : l) {
                if (o instanceof Long v) out.add(v);
                else if (o instanceof String s) {
                    try {
                        out.add(Long.valueOf(s));
                    } catch (NumberFormatException ignored) {
                        // 건너뜀
                    }
                } else if (o instanceof Character c) out.add((long) c);
                else if (o instanceof Number n) out.add(n.longValue());
            }
        }
        return out;
    }

    @Override
    public List<Map<?, ?>> getMapList(String path) {
        List<Map<?, ?>> out = new ArrayList<>();
        if (getList(path) instanceof List<?> l) for (Object o : l) if (o instanceof Map<?, ?> m) out.add(m);
        return out;
    }

    @Override
    public <T> T getObject(String path, Class<T> clazz) {
        Object def = getDefault(path);
        return getObject(path, clazz, clazz.isInstance(def) ? clazz.cast(def) : null);
    }

    @Override
    public <T> T getObject(String path, Class<T> clazz, T def) {
        Object v = get(path, def);
        return clazz.isInstance(v) ? clazz.cast(v) : def;
    }

    @Override
    public ConfigurationSection getConfigurationSection(String path) {
        Object v = get(path, null);
        if (v != null) return v instanceof ConfigurationSection s ? s : null;
        return getDefault(path) instanceof ConfigurationSection ? createSection(path) : null;   // 기본값에만 있는 구역은 여기서 만들어진다
    }

    @Override
    public boolean isConfigurationSection(String path) { return get(path) instanceof ConfigurationSection; }

    // ------------------------------------------------------------------ 직렬화 객체

    @Override
    public <T extends ConfigurationSerializable> T getSerializable(String path, Class<T> clazz) { return getObject(path, clazz); }

    @Override
    public <T extends ConfigurationSerializable> T getSerializable(String path, Class<T> clazz, T def) { return getObject(path, clazz, def); }

    @Override
    public ItemStack getItemStack(String path) { return getSerializable(path, ItemStack.class); }

    @Override
    public ItemStack getItemStack(String path, ItemStack def) { return getSerializable(path, ItemStack.class, def); }

    @Override
    public boolean isItemStack(String path) { return getSerializable(path, ItemStack.class) != null; }

    @Override
    public org.bukkit.Location getLocation(String path) { return getSerializable(path, org.bukkit.Location.class); }

    @Override
    public org.bukkit.Location getLocation(String path, org.bukkit.Location def) { return getSerializable(path, org.bukkit.Location.class, def); }

    @Override
    public boolean isLocation(String path) { return getSerializable(path, org.bukkit.Location.class) != null; }

    @Override
    public org.bukkit.util.Vector getVector(String path) { return getSerializable(path, org.bukkit.util.Vector.class); }

    @Override
    public org.bukkit.util.Vector getVector(String path, org.bukkit.util.Vector def) { return getSerializable(path, org.bukkit.util.Vector.class, def); }

    @Override
    public boolean isVector(String path) { return getSerializable(path, org.bukkit.util.Vector.class) != null; }

    @Override
    public org.bukkit.OfflinePlayer getOfflinePlayer(String path) { return getSerializable(path, org.bukkit.OfflinePlayer.class); }

    @Override
    public org.bukkit.OfflinePlayer getOfflinePlayer(String path, org.bukkit.OfflinePlayer def) { return getSerializable(path, org.bukkit.OfflinePlayer.class, def); }

    @Override
    public boolean isOfflinePlayer(String path) { return getSerializable(path, org.bukkit.OfflinePlayer.class) != null; }

    @Override
    public org.bukkit.Color getColor(String path) { return getSerializable(path, org.bukkit.Color.class); }

    @Override
    public org.bukkit.Color getColor(String path, org.bukkit.Color def) { return getSerializable(path, org.bukkit.Color.class, def); }

    @Override
    public boolean isColor(String path) { return getSerializable(path, org.bukkit.Color.class) != null; }

    // ------------------------------------------------------------------ 주석

    @Override
    public List<String> getComments(String path) {
        SectionPathData d = pathData(path);
        return d == null ? List.of() : d.getComments();
    }

    @Override
    public List<String> getInlineComments(String path) {
        SectionPathData d = pathData(path);
        return d == null ? List.of() : d.getInlineComments();
    }

    @Override
    public void setComments(String path, List<String> comments) {
        SectionPathData d = pathData(path);
        if (d != null) d.setComments(comments);
    }

    @Override
    public void setInlineComments(String path, List<String> comments) {
        SectionPathData d = pathData(path);
        if (d != null) d.setInlineComments(comments);
    }

    /** path 가 가리키는 자기 항목(없으면 null). 끝 구분자로 끝난 경로는 항목이 아니라 null. */
    private SectionPathData pathData(String path) {
        Preconditions.checkArgument(path != null, "Path cannot be null");
        char sep = root.options().pathSeparator();
        ConfigurationSection section = this;
        int from = 0;
        for (int at; (at = path.indexOf(sep, from)) != -1; from = at + 1) {
            section = section.getConfigurationSection(path.substring(from, at));
            if (section == null) return null;
        }
        String key = path.substring(from);
        if (section == this) return map.get(key);
        return section instanceof MemorySection s ? s.pathData(key) : null;
    }

    @Override
    public String toString() {
        ConfigurationSection r = getRoot();
        return getClass().getSimpleName() + "[path='" + getCurrentPath() + "', root='" + (r == null ? null : r.getClass().getSimpleName()) + "']";
    }





    /**
     * Creates a full path to the given {@link ConfigurationSection} from its
     * root {@link Configuration}.
     * <p>
     * You may use this method for any given {@link ConfigurationSection}, not
     * only {@link MemorySection}.
     *
     * @param section Section to create a path for.
     * @param key Name of the specified section.
     * @return Full path of the section from its root.
     */
    @NotNull
    public static String createPath(@NotNull ConfigurationSection section, @Nullable String key) {
        return createPath(section, key, (section == null) ? null : section.getRoot());
    }

    /**
     * Creates a relative path to the given {@link ConfigurationSection} from
     * the given relative section.
     * <p>
     * You may use this method for any given {@link ConfigurationSection}, not
     * only {@link MemorySection}.
     *
     * @param section Section to create a path for.
     * @param key Name of the specified section.
     * @param relativeTo Section to create the path relative to.
     * @return Full path of the section from its root.
     */
    @NotNull
    public static String createPath(@NotNull ConfigurationSection section, @Nullable String key, @Nullable ConfigurationSection relativeTo) {
        Preconditions.checkArgument(section != null, "Cannot create path without a section");
        Configuration root = section.getRoot();
        if (root == null) {
            throw new IllegalStateException("Cannot create path without a root");
        }
        char separator = root.options().pathSeparator();

        StringBuilder builder = new StringBuilder();
        for (ConfigurationSection parent = section; (parent != null) && (parent != relativeTo); parent = parent.getParent()) {
            if (builder.length() > 0) {
                builder.insert(0, separator);
            }
            builder.insert(0, parent.getName());
        }

        if ((key != null) && (key.length() > 0)) {
            if (builder.length() > 0) {
                builder.append(separator);
            }

            builder.append(key);
        }

        return builder.toString();
    }
}
