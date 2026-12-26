// authlib 4.0.43 의 컴파일·시험용 대역(배포 jar 에 넣지 않는다 — 서버는 쓰는 플러그인이 있으면 진짜를 받는다). 서술자는 진짜와 같다.
package com.mojang.authlib.minecraft;

import com.mojang.authlib.GameProfile;
import com.mojang.authlib.exceptions.AuthenticationException;
import com.mojang.authlib.exceptions.AuthenticationUnavailableException;
import com.mojang.authlib.properties.Property;
import java.net.InetAddress;
import java.util.Map;

public interface MinecraftSessionService {
    void joinServer(GameProfile profile, String authenticationToken, String serverId) throws AuthenticationException;

    GameProfile hasJoinedServer(GameProfile user, String serverId, InetAddress address) throws AuthenticationUnavailableException;

    Map<MinecraftProfileTexture.Type, MinecraftProfileTexture> getTextures(GameProfile profile, boolean requireSecure) throws InsecurePublicKeyException;

    GameProfile fillProfileProperties(GameProfile profile, boolean requireSecure);

    String getSecurePropertyValue(Property property) throws InsecurePublicKeyException;
}
