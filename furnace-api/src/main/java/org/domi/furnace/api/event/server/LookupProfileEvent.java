// 이름으로 Mojang 에 물어 프로필을 찾은 뒤, 그 결과를 쓰기 전에 불린다. 플러그인이 PreLookupProfileEvent 에서 UUID 를 정했거나 못 찾았으면 불리지 않는다.
// 비동기 이벤트다: 블로킹 작업을 해도 된다.
package org.domi.furnace.api.event.server;

import java.util.List;
import org.domi.furnace.api.entity.ProfileData;
import org.domi.furnace.api.entity.ProfileProperty;
import org.domi.furnace.api.event.Event;

public final class LookupProfileEvent extends Event {

    private ProfileData profile;

    public LookupProfileEvent(ProfileData profile) {
        super(true);
        this.profile = profile;
    }

    /** 찾은 프로필(UUID 와 이름, 보통 속성은 없다). */
    public ProfileData profile() { return profile; }

    /** 속성(스킨 등)을 통째로 바꾼다. UUID 와 이름은 바꿀 수 없다. */
    public void properties(List<ProfileProperty> properties) { this.profile = new ProfileData(profile.id(), profile.name(), properties); }
}
