package org.bukkit.plugin;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;
import org.domi.furnace.api.config.ConfigFormat;
import org.domi.furnace.api.config.ConfigSection;

/** plugin.yml 한 개의 내용. */
public final class PluginDescriptionFile implements io.papermc.paper.plugin.configuration.PluginMeta {

    private static final Pattern VALID_NAME = Pattern.compile("^[A-Za-z0-9 _.-]+$");

    private String name;
    private String main;
    private String version;
    private String description;
    private String website;
    private String prefix;
    private String apiVersion;
    private String rawName;
    private String classLoaderOf;
    private java.util.Set<PluginAwareness> awareness = java.util.Set.of();
    private PluginLoadOrder order = PluginLoadOrder.POSTWORLD;
    private List<String> authors = List.of();
    private List<String> contributors = List.of();
    private List<String> depend = List.of();
    private List<String> softDepend = List.of();
    private List<String> loadBefore = List.of();
    private List<String> provides = List.of();
    private List<String> libraries = List.of();
    private Map<String, Map<String, Object>> commands = Map.of();
    private org.bukkit.permissions.PermissionDefault defaultPerm = org.bukkit.permissions.PermissionDefault.OP;
    private Map<?, ?> lazyPermissions;
    private List<org.bukkit.permissions.Permission> permissions;

    public PluginDescriptionFile(InputStream stream) throws InvalidDescriptionException {
        this(new InputStreamReader(stream, StandardCharsets.UTF_8));
    }

    public PluginDescriptionFile(Reader reader) throws InvalidDescriptionException {
        try {
            StringBuilder sb = new StringBuilder();
            char[] buf = new char[2048];
            int n;
            while ((n = reader.read(buf)) >= 0) sb.append(buf, 0, n);
            ConfigSection s = ConfigFormat.YAML.parse(sb.toString());
            load(s.toMap());
        } catch (InvalidDescriptionException e) {
            throw e;
        } catch (Exception e) {
            throw new InvalidDescriptionException(e);
        }
    }

    public PluginDescriptionFile(String pluginName, String pluginVersion, String mainClass) {
        this.rawName = pluginName;
        this.name = pluginName.replace(' ', '_');
        this.version = pluginVersion;
        this.main = mainClass;
        if (!VALID_NAME.matcher(pluginName).matches()) throw new IllegalArgumentException("the plugin name contains invalid characters: " + pluginName);
    }

    /** 이미 읽은 YAML 맵에서 만든다(호환 모듈이 paper-plugin.yml 을 plugin.yml 모양으로 바꿔 넘길 때). */
    public PluginDescriptionFile(Map<?, ?> yaml) throws InvalidDescriptionException {
        load(yaml);
    }

    private void load(Map<?, ?> map) throws InvalidDescriptionException {
        rawName = str(map, "name");
        if (rawName == null) throw new InvalidDescriptionException("name is not defined");
        if (!VALID_NAME.matcher(rawName).matches()) throw new InvalidDescriptionException("name '" + rawName + "' contains invalid characters.");
        name = rawName.replace(' ', '_');
        version = str(map, "version");
        if (version == null) throw new InvalidDescriptionException("version is not defined");
        main = str(map, "main");
        if (main == null) throw new InvalidDescriptionException("main is not defined");
        if (main.startsWith("org.bukkit.")) throw new InvalidDescriptionException("main may not be within the org.bukkit namespace");
        String load = str(map, "load");
        if (load != null) {
            try {
                order = PluginLoadOrder.valueOf(load.toUpperCase(Locale.ROOT).replaceAll("\\W", ""));
            } catch (IllegalArgumentException e) {
                throw new InvalidDescriptionException(e, "load is not a valid choice");
            }
        }
        depend = list(map.get("depend"));
        softDepend = list(map.get("softdepend"));
        loadBefore = list(map.get("loadbefore"));
        provides = list(map.get("provides"));
        description = str(map, "description");
        website = str(map, "website");
        prefix = str(map, "prefix");
        apiVersion = str(map, "api-version");
        classLoaderOf = str(map, "class-loader-of");
        awareness = list(map.get("awareness")).stream().filter("UTF8"::equals)
                .map(v -> (PluginAwareness) PluginAwareness.Flags.UTF8).collect(java.util.stream.Collectors.toUnmodifiableSet());
        List<String> a = new ArrayList<>();
        String author = str(map, "author");
        if (author != null) a.add(author);
        a.addAll(list(map.get("authors")));
        authors = List.copyOf(a);
        contributors = list(map.get("contributors"));
        libraries = list(map.get("libraries"));
        Object cmds = map.get("commands");
        if (cmds instanceof Map<?, ?> cm) {
            Map<String, Map<String, Object>> out = new LinkedHashMap<>();
            for (Map.Entry<?, ?> e : cm.entrySet()) {
                Map<String, Object> info = new LinkedHashMap<>();
                if (e.getValue() instanceof Map<?, ?> m) for (Map.Entry<?, ?> x : m.entrySet()) info.put(String.valueOf(x.getKey()), x.getValue());
                out.put(String.valueOf(e.getKey()), Collections.unmodifiableMap(info));
            }
            commands = Collections.unmodifiableMap(out);
        }
        // Paper: default-permission·permissions(권한 노드는 getPermissions 때 늦게 읽는다)
        Object dp = map.get("default-permission");
        if (dp != null) defaultPerm = org.bukkit.permissions.PermissionDefault.getByName(dp.toString());
        Object perms = map.get("permissions");
        if (perms != null && !(perms instanceof Map<?, ?>)) {
            throw new InvalidDescriptionException(new ClassCastException(perms.getClass().getName() + " cannot be cast to java.util.Map"), "permissions are of the wrong type");
        }
        lazyPermissions = (Map<?, ?>) perms;
    }

    private static String str(Map<?, ?> map, String key) {
        Object v = map.get(key);
        return v == null ? null : String.valueOf(v);
    }

    private static List<String> list(Object v) {
        if (v == null) return List.of();
        List<String> out = new ArrayList<>();
        if (v instanceof Iterable<?> it) {
            for (Object o : it) if (o != null) out.add(String.valueOf(o));
        } else {
            out.add(String.valueOf(v));
        }
        return List.copyOf(out);
    }

    public String getName() { return name; }

    public String getVersion() { return version; }

    public String getMain() { return main; }

    public String getDescription() { return description; }

    public String getWebsite() { return website; }

    public String getPrefix() { return prefix; }

    public String getAPIVersion() { return apiVersion; }

    public PluginLoadOrder getLoad() { return order; }

    public List<String> getAuthors() { return authors; }

    public List<String> getContributors() { return contributors; }

    public List<String> getDepend() { return depend; }

    public List<String> getSoftDepend() { return softDepend; }

    public List<String> getLoadBefore() { return loadBefore; }

    public List<String> getProvides() { return provides; }

    public List<String> getLibraries() { return libraries; }

    /** commands 항목 그대로(라벨 → 설명·별칭·권한·사용법 맵). 실제 등록은 H2. */
    public Map<String, Map<String, Object>> getCommands() { return commands; }

    public String getFullName() { return name + " v" + version; }

    // ---- Paper PluginMeta(같은 필드를 Paper 이름으로)

    @Override public String getMainClass() { return main; }

    @Override public PluginLoadOrder getLoadOrder() { return order; }

    @Override public String getLoggerPrefix() { return prefix; }

    @Override public List<String> getPluginDependencies() { return depend; }

    @Override public List<String> getPluginSoftDependencies() { return softDepend; }

    @Override public List<String> getLoadBeforePlugins() { return loadBefore; }

    @Override public List<String> getProvidedPlugins() { return provides; }

    /** Paper: plugin.yml permissions 를 처음 부를 때 읽어 고정한다(잘못된 노드는 IllegalArgumentException). */
    public List<org.bukkit.permissions.Permission> getPermissions() {
        if (permissions == null) {
            if (lazyPermissions == null) {
                permissions = List.of();
            } else {
                permissions = List.copyOf(org.bukkit.permissions.Permission.loadPermissions(lazyPermissions,
                        "Permission node '%s' in plugin description file for " + getFullName() + " is invalid", defaultPerm));
                lazyPermissions = null;
            }
        }
        return permissions;
    }

    /** Paper: plugin.yml default-permission(기본 OP, 모르는 값이면 null). */
    public org.bukkit.permissions.PermissionDefault getPermissionDefault() { return defaultPerm; }

    // ---- Paper 내부용 공개 멤버

    /** 읽지 않고 값으로 만든다(Paper 내부 생성자). */
    public PluginDescriptionFile(String rawName, String name, List<String> provides, String main, String classLoaderOf, List<String> depend,
            List<String> softDepend, List<String> loadBefore, String version, Map<String, Map<String, Object>> commands, String description,
            List<String> authors, List<String> contributors, String website, String prefix, PluginLoadOrder order,
            List<org.bukkit.permissions.Permission> permissions, org.bukkit.permissions.PermissionDefault defaultPerm,
            java.util.Set<PluginAwareness> awareness, String apiVersion, List<String> libraries) {
        this.rawName = rawName;
        this.name = name;
        this.provides = provides;
        this.main = main;
        this.classLoaderOf = classLoaderOf;
        this.depend = depend;
        this.softDepend = softDepend;
        this.loadBefore = loadBefore;
        this.version = version;
        this.commands = commands;
        this.description = description;
        this.authors = authors;
        this.contributors = contributors;
        this.website = website;
        this.prefix = prefix;
        this.order = order;
        this.permissions = permissions;
        this.defaultPerm = defaultPerm;
        this.awareness = awareness;
        this.apiVersion = apiVersion;
        this.libraries = libraries;
    }

    public java.util.Set<PluginAwareness> getAwareness() { return awareness; }

    public String getClassLoaderOf() { return classLoaderOf; }

    @Deprecated
    public String getRawName() { return rawName; }

    /** plugin.yml 꼴로 쓴다(Paper saveMap 과 같은 키). */
    public void save(java.io.Writer writer) {
        Map<String, Object> map = new java.util.HashMap<>();
        map.put("name", name);
        if (provides != null) map.put("provides", provides);
        map.put("main", main);
        map.put("version", version);
        map.put("order", order.toString());
        map.put("default-permission", String.valueOf(defaultPerm));
        if (commands != null) map.put("command", commands);
        if (depend != null) map.put("depend", depend);
        if (softDepend != null) map.put("softdepend", softDepend);
        if (website != null) map.put("website", website);
        if (description != null) map.put("description", description);
        if (authors.size() == 1) map.put("author", authors.get(0));
        else if (authors.size() > 1) map.put("authors", authors);
        if (contributors != null) map.put("contributors", contributors);
        if (apiVersion != null) map.put("api-version", apiVersion);
        if (libraries != null) map.put("libraries", libraries);
        if (classLoaderOf != null) map.put("class-loader-of", classLoaderOf);
        if (prefix != null) map.put("prefix", prefix);
        try {
            writer.write(new org.yaml.snakeyaml.Yaml().dump(map));
            writer.flush();
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }
}
