// 이름으로 Mojang 에 UUID 를 묻기 직전에 불린다(사용자 캐시에 없을 때만). UUID 를 정해 주면 묻지 않고 그 값을 쓴다.
// 비동기 이벤트다: 블로킹 작업을 해도 된다.
package org.domi.furnace.api.event.server;

import java.util.List;
import java.util.UUID;
import org.domi.furnace.api.entity.ProfileProperty;
import org.domi.furnace.api.event.Event;

public final class PreLookupProfileEvent extends Event {

    private final String name;
    private UUID uniqueId;
    private List<ProfileProperty> properties = List.of();

    public PreLookupProfileEvent(String name) {
        super(true);
        this.name = name;
    }

    /** 찾는 이름. */
    public String name() { return name; }

    /** 플러그인이 정한 UUID(처음에는 null = Mojang 에 묻는다). */
    public UUID uniqueId() { return uniqueId; }

    public void uniqueId(UUID uniqueId) { this.uniqueId = uniqueId; }

    /** UUID 를 정했을 때 프로필에 같이 넣을 속성(스킨 등). UUID 를 정하지 않으면 쓰이지 않는다. */
    public List<ProfileProperty> properties() { return properties; }

    public void properties(List<ProfileProperty> properties) { this.properties = List.copyOf(properties); }
}
