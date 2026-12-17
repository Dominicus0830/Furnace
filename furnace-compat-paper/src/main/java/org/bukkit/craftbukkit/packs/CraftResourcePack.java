package org.bukkit.craftbukkit.packs;

import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.bukkit.packs.ResourcePack;

/**
 * Paper CraftResourcePack — 서버 설정(server.properties 의 resource-pack*)이 가리키는 서버 리소스 팩.
 * 번호는 바닐라처럼 주소에서 만든 이름 기반 UUID 다.
 */
public class CraftResourcePack implements ResourcePack {

    private final String url;
    private final String hash;
    private final String prompt;
    private final boolean required;

    /** @param prompt 안내 글(§ 서식, 없으면 null) */
    public CraftResourcePack(String url, String hash, String prompt, boolean required) {
        this.url = url;
        this.hash = hash;
        this.prompt = prompt;
        this.required = required;
    }

    @Override
    public UUID getId() { return UUID.nameUUIDFromBytes(this.url.getBytes(StandardCharsets.UTF_8)); }

    @Override
    public String getUrl() { return this.url; }

    @Override
    public String getHash() { return this.hash; }

    @Override
    public String getPrompt() { return this.prompt == null ? "" : this.prompt; }

    @Override
    public boolean isRequired() { return this.required; }

    @Override
    public String toString() {
        return "CraftResourcePack{id=" + this.getId() + ",url=" + this.getUrl() + ",hash=" + this.getHash() + ",prompt=" + this.getPrompt() + ",required=" + this.isRequired() + "}";
    }
}
