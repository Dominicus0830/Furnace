// 크리퍼 점화 상태가 바뀌기 직전(Paper CreeperIgniteEvent)에 그 크리퍼의 region 스레드에서 불린다. 부싯돌·화염구, 플러그인 ignite·setIgnited.
// 취소하면 그대로, ignited 를 바꾸면 그 값이 된다. 같은 값으로 바꾸는 호출과 저장 파일 읽기는 내지 않는다.
package org.domi.furnace.api.event.entity;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.event.Cancellable;

public final class CreeperIgniteEvent extends EntityEvent implements Cancellable {

    private boolean ignited;
    private boolean cancelled;

    public CreeperIgniteEvent(Entity creeper, boolean ignited) {
        super(creeper);
        this.ignited = ignited;
    }

    /** 바뀔 점화 상태. */
    public boolean ignited() { return ignited; }

    public void ignited(boolean ignited) { this.ignited = ignited; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
