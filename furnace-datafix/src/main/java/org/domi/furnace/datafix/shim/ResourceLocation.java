// SPDX-License-Identifier: GPL-3.0-only
// 변환기가 쓰는 net.minecraft.resources.ResourceLocation 조각(글자 규칙은 바닐라와 같다).
package org.domi.furnace.datafix.shim;

public final class ResourceLocation {
    private final String namespace;
    private final String path;

    private ResourceLocation(String namespace, String path) {
        this.namespace = namespace;
        this.path = path;
    }

    public static ResourceLocation tryParse(String s) { return trySplit(s, ':'); }

    public static ResourceLocation bySeparator(String s, char separator) {
        ResourceLocation r = trySplit(s, separator);
        if (r == null) throw new IllegalArgumentException("Non [a-z0-9/._-] character in location: " + s);
        return r;
    }

    private static ResourceLocation trySplit(String s, char separator) {
        int i = s.indexOf(separator);
        String namespace = i > 0 ? s.substring(0, i) : "minecraft";
        String path = i >= 0 ? s.substring(i + 1) : s;
        return valid(namespace, false) && valid(path, true) ? new ResourceLocation(namespace, path) : null;
    }

    private static boolean valid(String s, boolean slash) {
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (!(c == '_' || c == '-' || c == '.' || (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || (slash && c == '/'))) return false;
        }
        return true;
    }

    public String getNamespace() { return namespace; }

    public String getPath() { return path; }

    @Override
    public String toString() { return namespace + ':' + path; }
}
