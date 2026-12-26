package com.mojang.authlib;

import com.mojang.authlib.properties.PropertyMap;
import java.util.UUID;

/**
 * authlib GameProfile 의 컴파일·시험용 대역(배포 jar 에 넣지 않는다). 서버에서는 플러그인이 authlib 을 쓰면 받는 진짜 authlib 4.0.43 를 쓴다.
 * 호환 계층이 부르는 멤버만, 진짜와 같은 이름·서술자로 둔다: 생성자(UUID, String), getId·getName·getProperties·isComplete.
 */
public class GameProfile {

    private final UUID id;
    private final String name;
    private final PropertyMap properties = new PropertyMap();

    /** 진짜처럼 이름과 UUID 가운데 하나는 비어도 된다(둘 다 비면 IllegalArgumentException). */
    public GameProfile(UUID id, String name) {
        if (id == null && (name == null || name.isBlank())) throw new IllegalArgumentException("Name and ID cannot both be blank");
        this.id = id;
        this.name = name;
    }

    public UUID getId() { return id; }

    public String getName() { return name; }

    public PropertyMap getProperties() { return properties; }

    public boolean isComplete() { return id != null && name != null && !name.isBlank(); }

    @Override
    public String toString() { return "GameProfile[id=" + id + ", name=" + name + ", properties=" + properties + "]"; }
}
