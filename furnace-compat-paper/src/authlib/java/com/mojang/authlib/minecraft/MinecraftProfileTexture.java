// authlib 6.0.55 의 컴파일·시험용 대역(배포 jar 에 넣지 않는다 — 서버는 쓰는 플러그인이 있으면 진짜를 받는다). 서술자는 진짜와 같다.
package com.mojang.authlib.minecraft;

import java.util.Map;

public class MinecraftProfileTexture {
    public static final int PROFILE_TEXTURE_COUNT = Type.values().length;

    private final String url;
    private final Map<String, String> metadata;

    public MinecraftProfileTexture(String url, Map<String, String> metadata) {
        this.url = url;
        this.metadata = metadata;
    }

    public String getUrl() { return url; }

    public String getMetadata(String key) { return metadata == null ? null : metadata.get(key); }

    public String getHash() {
        try {
            String path = new java.net.URL(url).getPath();
            String base = path.substring(path.lastIndexOf('/') + 1);
            int dot = base.lastIndexOf('.');
            return dot < 0 ? base : base.substring(0, dot);
        } catch (java.net.MalformedURLException e) {
            throw new IllegalArgumentException("Invalid profile texture url");
        }
    }

    public enum Type { SKIN, CAPE, ELYTRA }
}
