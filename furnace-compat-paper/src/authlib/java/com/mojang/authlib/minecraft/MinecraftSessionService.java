// authlib 6.0.55 의 컴파일·시험용 대역(배포 jar 에 넣지 않는다 — 서버는 쓰는 플러그인이 있으면 진짜를 받는다). 서술자는 진짜와 같다.
package com.mojang.authlib.minecraft;

import com.mojang.authlib.GameProfile;
import com.mojang.authlib.exceptions.AuthenticationException;
import com.mojang.authlib.exceptions.AuthenticationUnavailableException;
import com.mojang.authlib.properties.Property;
import com.mojang.authlib.yggdrasil.ProfileResult;
import java.net.InetAddress;
import java.util.UUID;

public interface MinecraftSessionService {
    void joinServer(UUID profileId, String authenticationToken, String serverId) throws AuthenticationException;

    ProfileResult hasJoinedServer(String profileName, String serverId, InetAddress address) throws AuthenticationUnavailableException;

    Property getPackedTextures(GameProfile profile);

    MinecraftProfileTextures unpackTextures(Property packedTextures);

    default MinecraftProfileTextures getTextures(GameProfile profile) {
        Property p = getPackedTextures(profile);
        return p != null ? unpackTextures(p) : MinecraftProfileTextures.EMPTY;
    }

    ProfileResult fetchProfile(UUID profileId, boolean requireSecure);

    String getSecurePropertyValue(Property property) throws InsecurePublicKeyException;
}
