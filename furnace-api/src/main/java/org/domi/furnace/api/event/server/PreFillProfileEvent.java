// 머리(skull)의 프로필에 스킨을 채우려고 세션 서버에 묻기 직전에 불린다. 프로필에 "textures" 속성이 있으면 묻지 않고 그대로 쓴다.
// 비동기 이벤트다: 블로킹 작업을 해도 된다.
package org.domi.furnace.api.event.server;

import java.util.List;
import org.domi.furnace.api.entity.ProfileData;
import org.domi.furnace.api.entity.ProfileProperty;
import org.domi.furnace.api.event.Event;

public final class PreFillProfileEvent extends Event {

    private ProfileData profile;

    public PreFillProfileEvent(ProfileData profile) {
        super(true);
        this.profile = profile;
    }

    /** 채우려는 프로필. 이름을 모르면 빈 문자열이다. */
    public ProfileData profile() { return profile; }

    /** 채우려는 프로필을 바꾼다. UUID 를 바꾸면 그 UUID 로 묻는다. */
    public void profile(ProfileData profile) { this.profile = java.util.Objects.requireNonNull(profile, "profile"); }

    /** 속성(스킨 등)을 통째로 바꾼다. */
    public void properties(List<ProfileProperty> properties) { this.profile = new ProfileData(profile.id(), profile.name(), properties); }
}
