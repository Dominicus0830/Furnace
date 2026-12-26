package net.minecraft.resources;

import net.minecraft.ResourceLocationException;

/**
 * 이름공간:경로 식별자(Mojang 이름 shim, H7b, 등급 A, 불변). 허용 글자·오류 문구·나누기 규칙·equals·hashCode
 * (31·namespace + path)·compareTo(경로 먼저, 같으면 이름공간)·toString 은 바닐라 1.20.1 바이트코드와 같다. Codec 은 껍데기가 채운다.
 */
public class ResourceLocation implements Comparable<ResourceLocation> {

    public static final char NAMESPACE_SEPARATOR = ':';
    public static final String DEFAULT_NAMESPACE = "minecraft";
    public static final String REALMS_NAMESPACE = "realms";

    private final String namespace;
    private final String path;

    /** 바닐라: 검사를 마친 값으로 만드는 생성자(끝 인자는 구분용이고 늘 null). */
    protected ResourceLocation(String namespace, String path, ResourceLocation.Dummy extra) {
        this.namespace = namespace;
        this.path = path;
    }

    public ResourceLocation(String namespace, String path) {
        this(assertValidNamespace(namespace, path), assertValidPath(namespace, path), null);
    }

    private ResourceLocation(String[] id) { this(id[0], id[1]); }

    /** {@code ns:path} 또는 {@code path}(minecraft). 틀리면 ResourceLocationException. */
    public ResourceLocation(String id) { this(decompose(id, NAMESPACE_SEPARATOR)); }

    public static ResourceLocation of(String id, char delimiter) { return new ResourceLocation(decompose(id, delimiter)); }

    /** 틀리면 null. */
    public static ResourceLocation tryParse(String id) {
        try {
            return new ResourceLocation(id);
        } catch (ResourceLocationException e) {
            return null;
        }
    }

    /** 틀리면 null. */
    public static ResourceLocation tryBuild(String namespace, String path) {
        try {
            return new ResourceLocation(namespace, path);
        } catch (ResourceLocationException e) {
            return null;
        }
    }

    protected static String[] decompose(String id, char delimiter) {
        String[] parts = {DEFAULT_NAMESPACE, id};
        int i = id.indexOf(delimiter);
        if (i >= 0) {
            parts[1] = id.substring(i + 1);
            if (i >= 1) parts[0] = id.substring(0, i);
        }
        return parts;
    }

    public String getPath() { return path; }

    public String getNamespace() { return namespace; }

    public ResourceLocation withPath(String p) { return new ResourceLocation(namespace, assertValidPath(namespace, p), null); }

    public ResourceLocation withPrefix(String prefix) { return withPath(prefix + path); }

    public ResourceLocation withSuffix(String suffix) { return withPath(path + suffix); }

    @Override
    public String toString() { return namespace + ":" + path; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        return o instanceof ResourceLocation r && namespace.equals(r.namespace) && path.equals(r.path);
    }

    @Override
    public int hashCode() { return 31 * namespace.hashCode() + path.hashCode(); }

    @Override
    public int compareTo(ResourceLocation o) {
        int c = path.compareTo(o.path);
        if (c == 0) c = namespace.compareTo(o.namespace);
        return c;
    }

    /** 바닐라 toDebugFileName: ':' 와 '/' 를 '_' 로. */
    public String toDebugFileName() { return toString().replace('/', '_').replace(':', '_'); }

    public String toLanguageKey() { return namespace + "." + path; }

    public String toShortLanguageKey() { return namespace.equals(DEFAULT_NAMESPACE) ? path : toLanguageKey(); }

    public String toLanguageKey(String type) { return type + "." + toLanguageKey(); }

    public String toLanguageKey(String type, String suffix) { return type + "." + toLanguageKey() + "." + suffix; }

    /**
     * 바닐라 {@code read(StringReader)}(NMS shim 5e-3c — 블록 상태 글 읽기): 위치에 쓸 수 있는 글자를 끝까지 읽어 위치로, 틀리면 읽기 전 자리로 돌아가
     * "Invalid ID" 명령 오류. Brigadier 가 붙은 서버에서만 부를 수 있다(플러그인이 StringReader 를 건넨다).
     */
    public static ResourceLocation read(com.mojang.brigadier.StringReader reader) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        return Lib.read(reader);
    }

    /** 위치 문자열에 쓸 수 있는 글자(0-9 a-z _ : / . -). */
    public static boolean isAllowedInResourceLocation(char c) {
        return c >= '0' && c <= '9' || c >= 'a' && c <= 'z' || c == '_' || c == ':' || c == '/' || c == '.' || c == '-';
    }

    public static boolean validPathChar(char c) {
        return c == '_' || c == '-' || c >= 'a' && c <= 'z' || c >= '0' && c <= '9' || c == '/' || c == '.';
    }

    private static boolean validNamespaceChar(char c) {
        return c == '_' || c == '-' || c >= 'a' && c <= 'z' || c >= '0' && c <= '9' || c == '.';
    }

    private static boolean isValidPath(String path) {
        for (int i = 0; i < path.length(); i++) if (!validPathChar(path.charAt(i))) return false;
        return true;
    }

    private static boolean isValidNamespace(String ns) {
        for (int i = 0; i < ns.length(); i++) if (!validNamespaceChar(ns.charAt(i))) return false;
        return true;
    }

    private static String assertValidNamespace(String ns, String path) {
        if (!isValidNamespace(ns)) throw new ResourceLocationException("Non [a-z0-9_.-] character in namespace of location: " + normalizeSpace(ns) + ":" + normalizeSpace(path));
        return ns;
    }

    private static String assertValidPath(String ns, String path) {
        if (!isValidPath(path)) throw new ResourceLocationException("Non [a-z0-9/._-] character in path of location: " + ns + ":" + normalizeSpace(path));
        return path;
    }

    /** 바닐라 오류 글에 쓰는 StringUtils.normalizeSpace: 빈칸을 하나로 줄이고 앞뒤를 자른다. */
    private static String normalizeSpace(String s) { return s.replace('\u00a0', ' ').replaceAll("\\s+", " ").strip(); }

    /** 바닐라: 생성자를 가르는 표시(값은 없다). */
    protected interface Dummy {}

    /**
     * {@link #read} 의 몸(5e-3c). Brigadier 클래스를 던지는 코드를 따로 두어(이름 {@code $Lib} — CompatLinkTest 규칙), Brigadier 묶음이 없는 서버에서도 이 클래스가
     * 검증·로드된다(바닐라는 {@code ERROR_INVALID} 를 이 클래스 필드로 둔다).
     */
    private static final class Lib {
        static final com.mojang.brigadier.exceptions.SimpleCommandExceptionType ERROR_INVALID =
                new com.mojang.brigadier.exceptions.SimpleCommandExceptionType(org.domi.furnace.compat.nms.NmsBrigadier.translatable("argument.id.invalid"));

        private Lib() {}

        /** 바닐라 read: 위치에 쓸 수 있는 글자를 끝까지 읽어 만들고, 틀리면 처음 자리로 돌아가 "Invalid ID". */
        static ResourceLocation read(com.mojang.brigadier.StringReader reader) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
            int start = reader.getCursor();
            String s = readGreedy(reader);
            try {
                return new ResourceLocation(s);
            } catch (net.minecraft.ResourceLocationException e) {
                reader.setCursor(start);
                throw ERROR_INVALID.createWithContext(reader);
            }
        }

        private static String readGreedy(com.mojang.brigadier.StringReader reader) {
            int start = reader.getCursor();
            while (reader.canRead() && ResourceLocation.isAllowedInResourceLocation(reader.peek())) reader.skip();
            return reader.getString().substring(start, reader.getCursor());
        }
    }
}
