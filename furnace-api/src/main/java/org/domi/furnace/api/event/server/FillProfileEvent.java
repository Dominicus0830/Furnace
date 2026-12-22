// 세션 서버가 머리(skull)의 스킨이 든 프로필을 준 뒤, 그 값을 쓰기 전에 불린다. 못 받았으면 불리지 않는다.
// 비동기 이벤트다: 블로킹 작업을 해도 된다.
package org.domi.furnace.api.event.server;

import java.util.List;
import org.domi.furnace.api.entity.ProfileData;
import org.domi.furnace.api.entity.ProfileProperty;
import org.domi.furnace.api.event.Event;

public final class FillProfileEvent extends Event {

    private ProfileData profile;

    public FillProfileEvent(ProfileData profile) {
        super(true);
        this.profile = profile;
    }

    /** 세션 서버가 준 프로필. */
    public ProfileData profile() { return profile; }

    /** 속성(스킨 등)을 통째로 바꾼다. UUID 와 이름은 바꿀 수 없다. */
    public void properties(List<ProfileProperty> properties) { this.profile = new ProfileData(profile.id(), profile.name(), properties); }
}
