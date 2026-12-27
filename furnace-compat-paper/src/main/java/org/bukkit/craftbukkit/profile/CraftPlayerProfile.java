package org.bukkit.craftbukkit.profile;

import com.destroystokyo.paper.profile.ProfileProperty;
import com.destroystokyo.paper.profile.SharedPlayerProfile;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import org.bukkit.configuration.serialization.SerializableAs;
import org.bukkit.profile.PlayerProfile;
import org.bukkit.profile.PlayerTextures;
import org.domi.furnace.api.Furnace;
import org.domi.furnace.api.entity.ProfileData;
import org.domi.furnace.compat.CompatInternals;
import org.domi.furnace.compat.paper.Compat;
import org.domi.furnace.compat.paper.ProfileValue;

/**
 * Bukkit(Spigot)의 프로필 구현({@code Server.createPlayerProfile}·머리 {@code getOwnerProfile}). UUID 와 이름 가운데 하나는 꼭 있어야 하고,
 * 값은 만든 뒤 바뀌지 않는다 — 속성은 {@link #getTextures()} 로만 고친다.
 * Paper 는 이 클래스 대신 {@code com.destroystokyo.paper.profile.CraftPlayerProfile} 을 {@code Bukkit.createProfile} 로 준다.
 * Paper 형 인터페이스도 구현하지만 Paper 처럼 그 메서드는 모두 UnsupportedOperationException 이다.
 */
@SerializableAs("PlayerProfile")
public final class CraftPlayerProfile implements PlayerProfile, SharedPlayerProfile, com.destroystokyo.paper.profile.PlayerProfile {

    /** 머리에 두려는 프로필은 이름이나 텍스처가 있어야 한다. */
    public static ProfileValue validateSkullProfile(ProfileValue value) {
        boolean valid = value.name() != null
                || value.properties().stream().anyMatch(p -> p.getName().equals(CraftPlayerTextures.PROPERTY_NAME));
        if (!valid) throw new IllegalArgumentException("The skull profile is missing a name or textures!");
        return value;
    }

    private final UUID uniqueId;
    private final String name;
    private final List<ProfileProperty> properties = new ArrayList<>();
    private final CraftPlayerTextures textures = new CraftPlayerTextures(this);

    public CraftPlayerProfile(UUID uniqueId, String name) {
        if (uniqueId == null && (name == null || name.isBlank())) throw new IllegalArgumentException("uniqueId is null or name is blank");
        this.uniqueId = uniqueId;
        this.name = name;
    }

    /** 저장된 프로필 값으로(머리 블록 getOwnerProfile). */
    public CraftPlayerProfile(ProfileValue value) {
        this(value.id(), value.name());
        properties.addAll(value.properties());
    }

    /** Paper: authlib 프로필의 값을 옮긴다(그 프로필과 이어지지 않는다). */
    public CraftPlayerProfile(com.mojang.authlib.GameProfile profile) {
        this(profile.getId(), profile.getName());
        properties.addAll(ProfileValue.fromApi(org.domi.furnace.compat.nms.Profiles.properties(profile)));
    }

    /** Paper: 머리에 두려는 authlib 프로필의 확인. */
    public static com.mojang.authlib.GameProfile validateSkullProfile(com.mojang.authlib.GameProfile profile) {
        if (profile.getName() == null && getProperty(profile, CraftPlayerTextures.PROPERTY_NAME) == null) {
            throw new IllegalArgumentException("The skull profile is missing a name or textures!");
        }
        return profile;
    }

    /** Paper: 그 이름의 첫 속성(없으면 null). */
    public static com.mojang.authlib.properties.Property getProperty(com.mojang.authlib.GameProfile profile, String propertyName) {
        return com.google.common.collect.Iterables.getFirst(profile.getProperties().get(propertyName), null);
    }

    private CraftPlayerProfile(CraftPlayerProfile other) {
        this(other.uniqueId, other.name);
        properties.addAll(other.properties);
        textures.copyFrom(other.textures);
    }

    @Override
    public UUID getUniqueId() { return uniqueId; }

    @Override
    public String getName() { return name; }

    @Override
    public com.mojang.authlib.properties.Property getProperty(String propertyName) { return org.domi.furnace.compat.nms.Profiles.authlib(furnaceProperty(propertyName)); }

    @Override
    public void setProperty(String propertyName, com.mojang.authlib.properties.Property property) {
        furnaceProperty(propertyName, org.domi.furnace.compat.nms.Profiles.paper(property));
    }

    @Override
    public com.mojang.authlib.GameProfile buildGameProfile() { return org.domi.furnace.compat.nms.Profiles.of(buildValue()); }

    @Override
    public ProfileProperty furnaceProperty(String propertyName) {
        for (ProfileProperty p : properties) if (p.getName().equals(propertyName)) return p;
        return null;
    }

    @Override
    public void furnaceProperty(String propertyName, ProfileProperty property) {
        removeProperty(propertyName);
        if (property != null) properties.add(property);
    }

    @Override
    public boolean removeProperty(String propertyName) { return properties.removeIf(p -> p.getName().equals(propertyName)); }

    @Override
    public CraftPlayerTextures getTextures() { return textures; }

    @Override
    public void setTextures(PlayerTextures textures) {
        if (textures == null) this.textures.clear();
        else this.textures.copyFrom(textures);
    }

    @Override
    public boolean isComplete() { return uniqueId != null && name != null && !textures.isEmpty(); }

    /**
     * 이름으로 UUID 를(사용자 캐시, 온라인이면 Mojang), UUID 로 스킨 같은 속성을 세션 서버에서 채운 새 프로필. 스킨은 Paper 처럼 오프라인 모드 서버에서도 묻는다
     * (정품 UUID 를 넣어 스킨을 받아 오는 플러그인이 많다). 이름과 스킨이 이미 다 있으면 묻지 않는다.
     */
    @Override
    @SuppressWarnings({"rawtypes", "unchecked"})   // 두 인터페이스의 돌려주는 형이 달라 Paper 처럼 형 인자를 뺀다
    public CompletableFuture update() {
        return CompletableFuture.supplyAsync(this::updated, org.domi.furnace.compat.paper.ProfileExecutor.get());
    }

    private CraftPlayerProfile updated() {
        ProfileValue result = buildValue();
        if (uniqueId == null) {
            ProfileData found = CompatInternals.get().profileCacheGet(name).orElse(null);
            Furnace server = Compat.furnace();
            if (found == null && server.profileLookups()) found = server.fetchProfileByName(name).join().orElse(null);
            if (found != null) result = value(found);
        }
        if (result.id() != null) {
            ProfileData filled = CompatInternals.get().sessionFillProfile(new ProfileData(result.id(), result.name() == null ? "" : result.name(),
                    result.properties().stream().map(p -> new org.domi.furnace.api.entity.ProfileProperty(p.getName(), p.getValue(), p.getSignature())).toList()), true);
            if (filled != null) result = value(filled);
        }
        return new CraftPlayerProfile(result);
    }

    private static ProfileValue value(ProfileData d) { return new ProfileValue(d.id(), d.name(), ProfileValue.fromApi(d.properties())); }

    /** 머리에 저장할 값(텍스처를 고쳤으면 속성을 먼저 새로 만든다). 값 복사본이다. */
    @Override
    public ProfileValue buildValue() {
        textures.rebuildPropertyIfDirty();
        return new ProfileValue(uniqueId, name, properties);
    }

    @Override
    public CraftPlayerProfile clone() { return new CraftPlayerProfile(this); }

    @Override
    public String toString() {
        textures.rebuildPropertyIfDirty();
        return "CraftPlayerProfile [uniqueId=" + uniqueId + ", name=" + name + ", properties=" + CraftProfileProperty.toString(properties) + "]";
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (!(obj instanceof CraftPlayerProfile other)) return false;
        if (!Objects.equals(uniqueId, other.uniqueId) || !Objects.equals(name, other.name)) return false;
        textures.rebuildPropertyIfDirty();
        other.textures.rebuildPropertyIfDirty();
        // 속성 순서도 같아야 같다(저장 꼴에서도 순서가 의미를 가진다)
        if (properties.size() != other.properties.size()) return false;
        for (int i = 0; i < properties.size(); i++) if (!CraftProfileProperty.equals(properties.get(i), other.properties.get(i))) return false;
        return true;
    }

    @Override
    public int hashCode() {
        textures.rebuildPropertyIfDirty();
        int result = 1;
        result = 31 * result + Objects.hashCode(uniqueId);
        result = 31 * result + Objects.hashCode(name);
        int props = 1;
        for (ProfileProperty p : properties) props = 31 * props + CraftProfileProperty.hashCode(p);
        return 31 * result + props;
    }

    @Override
    public Map<String, Object> serialize() {
        Map<String, Object> map = new LinkedHashMap<>();
        if (uniqueId != null) map.put("uniqueId", uniqueId.toString());
        if (name != null) map.put("name", name);
        textures.rebuildPropertyIfDirty();
        if (!properties.isEmpty()) {
            List<Object> data = new ArrayList<>();
            for (ProfileProperty p : properties) data.add(CraftProfileProperty.serialize(p));
            map.put("properties", data);
        }
        return map;
    }

    public static CraftPlayerProfile deserialize(Map<String, Object> map) {
        UUID uniqueId = CraftProfileProperty.uuid(map, "uniqueId", true);
        String name = CraftProfileProperty.string(map, "name", true);
        CraftPlayerProfile profile = new CraftPlayerProfile(uniqueId, name);   // UUID 와 이름이 둘 다 없으면 여기서 IllegalArgumentException
        if (map.containsKey("properties")) {
            for (Object data : (List<?>) map.get("properties")) {
                if (!(data instanceof Map<?, ?> m)) throw new IllegalArgumentException("Propertu data (" + data + ") is not a valid Map");
                profile.properties.add(CraftProfileProperty.deserialize(m));
            }
        }
        return profile;
    }

    // ---- Paper 형 인터페이스(com.destroystokyo): Paper 도 이 클래스에서는 쓰지 못하게 한다 ----

    private static UnsupportedOperationException doNotCast() {
        return new UnsupportedOperationException("Do not cast to com.destroystokyo.paper.profile.PlayerProfile");
    }

    @Override
    public String setName(String name) { throw doNotCast(); }

    @Override
    public UUID getId() { throw doNotCast(); }

    @Override
    public UUID setId(UUID uuid) { throw doNotCast(); }

    @Override
    public java.util.Set<ProfileProperty> getProperties() { throw doNotCast(); }

    @Override
    public boolean hasProperty(String property) { throw doNotCast(); }

    @Override
    public void setProperty(ProfileProperty property) { throw doNotCast(); }

    @Override
    public void setProperties(java.util.Collection<ProfileProperty> properties) { throw doNotCast(); }

    @Override
    public void clearProperties() { throw doNotCast(); }

    @Override
    public boolean completeFromCache() { throw doNotCast(); }

    @Override
    public boolean completeFromCache(boolean onlineMode) { throw doNotCast(); }

    @Override
    public boolean completeFromCache(boolean lookupUUID, boolean onlineMode) { throw doNotCast(); }

    @Override
    public boolean complete(boolean textures) { throw doNotCast(); }

    @Override
    public boolean complete(boolean textures, boolean onlineMode) { throw doNotCast(); }
}
