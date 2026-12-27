package net.minecraft;

import net.minecraft.world.level.storage.DataVersion;

/**
 * 이 서버의 판(Mojang 이름 shim, N2b-6). 바닐라는 jar 안 version.json 을 읽지만 Furnace 는 판이 고정이라 값(빌드 시각까지)을 그대로 둔다. 플러그인이 version.json 꼴로 만든 것은 그 값 그대로다.
 */
public class DetectedVersion implements WorldVersion {

    public static final WorldVersion BUILT_IN = new DetectedVersion();

    private final String id, name;
    private final boolean stable;
    private final DataVersion worldVersion;
    private final int protocolVersion, resourcePackVersion, dataPackVersion;
    private final java.util.Date buildTime;

    private DetectedVersion() {
        this.id = SharedConstants.VERSION_STRING;
        this.name = SharedConstants.VERSION_STRING;
        this.stable = true;
        this.worldVersion = new DataVersion(SharedConstants.WORLD_VERSION, SharedConstants.SERIES);
        this.protocolVersion = SharedConstants.RELEASE_NETWORK_PROTOCOL_VERSION;   // 상수만 — 메서드를 부르면 SharedConstants 초기화가 아직 빈 BUILT_IN 을 읽는다
        this.resourcePackVersion = SharedConstants.RESOURCE_PACK_FORMAT;
        this.dataPackVersion = SharedConstants.DATA_PACK_FORMAT;
        this.buildTime = java.util.Date.from(java.time.Instant.parse("2023-06-12T13:23:26Z"));
    }

    private DetectedVersion(com.google.gson.JsonObject json) {
        this.id = required(json, "id", "a string").getAsString();
        this.name = required(json, "name", "a string").getAsString();
        this.stable = required(json, "stable", "a Boolean").getAsBoolean();
        this.worldVersion = new DataVersion(required(json, "world_version", "a Int").getAsInt(), json.has("series_id") ? json.get("series_id").getAsString() : DataVersion.MAIN_SERIES);
        this.protocolVersion = required(json, "protocol_version", "a Int").getAsInt();
        var pack = required(json, "pack_version", "a JsonObject").getAsJsonObject();
        this.resourcePackVersion = required(pack, "resource", "a Int").getAsInt();
        this.dataPackVersion = required(pack, "data", "a Int").getAsInt();
        this.buildTime = java.util.Date.from(java.time.ZonedDateTime.parse(required(json, "build_time", "a string").getAsString()).toInstant());
    }

    private static com.google.gson.JsonElement required(com.google.gson.JsonObject json, String key, String kind) {
        if (!json.has(key)) throw new com.google.gson.JsonSyntaxException("Missing " + key + ", expected to find " + kind);
        return json.get(key);
    }

    @Override
    public DataVersion getDataVersion() { return worldVersion; }

    @Override
    public String getId() { return id; }

    @Override
    public String getName() { return name; }

    @Override
    public int getProtocolVersion() { return protocolVersion; }

    @Override
    public java.util.Date getBuildTime() { return buildTime; }

    @Override
    public boolean isStable() { return stable; }

    @Override
    public int getPackVersion(net.minecraft.server.packs.PackType type) {
        return type == net.minecraft.server.packs.PackType.SERVER_DATA ? dataPackVersion : resourcePackVersion;
    }

    public static WorldVersion tryDetectVersion() { return BUILT_IN; }
}
