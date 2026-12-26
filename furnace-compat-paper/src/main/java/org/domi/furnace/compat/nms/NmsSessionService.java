package org.domi.furnace.compat.nms;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.exceptions.AuthenticationException;
import com.mojang.authlib.exceptions.AuthenticationUnavailableException;
import com.mojang.authlib.minecraft.InsecurePublicKeyException;
import com.mojang.authlib.minecraft.MinecraftProfileTexture;
import com.mojang.authlib.minecraft.MinecraftSessionService;
import com.mojang.authlib.properties.Property;
import com.mojang.authlib.yggdrasil.ServicesKeyType;
import java.net.IDN;
import java.net.InetAddress;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.domi.furnace.api.entity.ProfileData;
import org.domi.furnace.compat.CompatInternals;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 바닐라 {@code MinecraftServer#getSessionService}(Services.sessionService): authlib YggdrasilMinecraftSessionService 와 같은 동작을 서버 세션 연결로 한다.
 * 묻기(join·hasJoined·fillProfileProperties)는 서버 {@code SessionService}(같은 세션 서버 주소·같은 요청), 텍스처 풀기·서명 확인은 authlib 과 같은 규칙
 * (허용 도메인, 프로필 속성 키로 SHA1withRSA). 네트워크 호출은 authlib 처럼 부른 스레드를 막는다.
 */
public final class NmsSessionService implements MinecraftSessionService {

    private static final Logger LOGGER = LoggerFactory.getLogger(NmsSessionService.class);

    public static final NmsSessionService INSTANCE = new NmsSessionService();

    private NmsSessionService() {}

    static GameProfile profile(ProfileData p) { return Profiles.of(p.id(), p.name(), p.properties()); }

    @Override
    public void joinServer(GameProfile profile, String authenticationToken, String serverId) throws AuthenticationException {
        String refused;
        try {
            refused = CompatInternals.get().sessionJoin(profile.getId(), authenticationToken, serverId);
        } catch (java.io.IOException e) {
            throw new AuthenticationUnavailableException("Cannot contact authentication server", e);
        }
        if (refused != null) throw new AuthenticationException(refused);
    }

    @Override
    public GameProfile hasJoinedServer(GameProfile user, String serverId, InetAddress address) throws AuthenticationUnavailableException {
        ProfileData p;
        try {
            p = CompatInternals.get().sessionHasJoined(user.getName(), serverId, address);
        } catch (java.io.IOException e) {
            throw new AuthenticationUnavailableException("Cannot contact authentication server", e);
        }
        return p == null ? null : profile(p);
    }

    @Override
    public Map<MinecraftProfileTexture.Type, MinecraftProfileTexture> getTextures(GameProfile profile, boolean requireSecure) {
        var all = profile.getProperties().get("textures");
        if (all.isEmpty()) return new HashMap<>();
        Property packed = all.iterator().next();
        String value = requireSecure ? getSecurePropertyValue(packed) : packed.getValue();
        Map<MinecraftProfileTexture.Type, MinecraftProfileTexture> textures;
        try {
            JsonObject payload = JsonParser.parseString(new String(Base64.getDecoder().decode(value), StandardCharsets.UTF_8)).getAsJsonObject();
            textures = textures(payload);
        } catch (RuntimeException e) {   // authlib: JsonParseException·IllegalArgumentException(잘못된 Base64)
            LOGGER.error("Could not decode textures payload", e);
            return new HashMap<>();
        }
        if (textures == null) return new HashMap<>();
        for (MinecraftProfileTexture t : textures.values()) {
            if (!isAllowedTextureDomain(t.getUrl())) {
                LOGGER.error("Textures payload contains blocked domain: {}", t.getUrl());
                return new HashMap<>();
            }
        }
        return textures;
    }

    /** MinecraftTexturesPayload.textures: 종류 이름 → {url, metadata}. 모르는 종류는 Gson 열거형처럼 버린다. */
    private static Map<MinecraftProfileTexture.Type, MinecraftProfileTexture> textures(JsonObject payload) {
        JsonElement t = payload.get("textures");
        if (t == null || t.isJsonNull()) return null;
        Map<MinecraftProfileTexture.Type, MinecraftProfileTexture> out = new EnumMap<>(MinecraftProfileTexture.Type.class);
        for (var e : t.getAsJsonObject().entrySet()) {
            MinecraftProfileTexture.Type type;
            try {
                type = MinecraftProfileTexture.Type.valueOf(e.getKey());
            } catch (IllegalArgumentException unknown) {
                continue;
            }
            JsonObject o = e.getValue().getAsJsonObject();
            Map<String, String> meta = null;
            if (o.has("metadata") && o.get("metadata").isJsonObject()) {
                meta = new HashMap<>();
                for (var m : o.getAsJsonObject("metadata").entrySet()) meta.put(m.getKey(), m.getValue().getAsString());
            }
            out.put(type, new MinecraftProfileTexture(o.has("url") && !o.get("url").isJsonNull() ? o.get("url").getAsString() : null, meta));
        }
        return out;
    }

    /** authlib TextureUrlChecker.isAllowedTextureDomain. */
    static boolean isAllowedTextureDomain(String url) {
        URI uri;
        try {
            uri = new URI(url).normalize();
        } catch (URISyntaxException | NullPointerException e) {
            return false;
        }
        if (uri.getScheme() == null || !Set.of("http", "https").contains(uri.getScheme())) return false;
        String host = uri.getHost();
        if (host == null) return false;
        String decoded = IDN.toUnicode(host);
        if (!decoded.toLowerCase(Locale.ROOT).equals(decoded)) return false;
        return onList(decoded, List.of(".minecraft.net", ".mojang.com"))
                && !onList(decoded, List.of("bugs.mojang.com", "education.minecraft.net", "feedback.minecraft.net"));
    }

    private static boolean onList(String host, List<String> list) {
        for (String d : list) if (host.endsWith(d)) return true;
        return false;
    }

    /** authlib: UUID 로 세션 서버에 물어 속성을 채운다. 이름과 스킨이 다 있거나(Paper) 못 찾으면 받은 프로필 그대로. */
    @Override
    public GameProfile fillProfileProperties(GameProfile profile, boolean requireSecure) {
        if (profile.getId() == null) return profile;
        ProfileData known = new ProfileData(profile.getId(), profile.getName() == null ? "" : profile.getName(), Profiles.properties(profile));
        ProfileData p = CompatInternals.get().sessionFillProfile(known, requireSecure);
        if (p == null || p.equals(known)) return profile;
        GameProfile out = profile(p);
        // authlib: 받은 속성은 넘겨받은 프로필에도 더한다
        for (Property x : out.getProperties().values()) profile.getProperties().put(x.getName(), x);
        return out;
    }

    /** authlib: 서명이 없거나 프로필 속성 키 어느 것도 맞지 않으면 던진다. */
    @Override
    public String getSecurePropertyValue(Property property) throws InsecurePublicKeyException {
        if (!property.hasSignature()) {
            LOGGER.error("Signature is missing from Property {}", property.getName());
            throw new InsecurePublicKeyException.MissingException();
        }
        if (NmsServicesKeySet.INSTANCE.keys(ServicesKeyType.PROFILE_PROPERTY).stream().noneMatch(k -> k.validateProperty(property))) {
            LOGGER.error("Property {} has been tampered with (signature invalid)", property.getName());
            throw new InsecurePublicKeyException.InvalidException("Property has been tampered with (signature invalid)");
        }
        return property.getValue();
    }
}
