package com.mojang.authlib;

import com.mojang.authlib.properties.PropertyMap;
import java.util.Objects;
import java.util.UUID;

/**
 * authlib GameProfile 의 컴파일·시험용 대역(배포 jar 에 넣지 않는다). 서버에서는 플러그인이 authlib 을 쓰면 받는 진짜 authlib 7.0.61 을 쓴다.
 * 7.x 부터 레코드이고 속성 표는 바꿀 수 없다 — 이름·서술자는 진짜와 같다.
 */
public record GameProfile(UUID id, String name, PropertyMap properties) {

    public GameProfile {
        Objects.requireNonNull(id, "Profile ID must not be null");
        Objects.requireNonNull(name, "Profile name must not be null");
        Objects.requireNonNull(properties, "Profile properties must not be null");
    }

    public GameProfile(UUID id, String name) { this(id, name, PropertyMap.EMPTY); }
}
