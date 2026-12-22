// 화이트리스트에 누군가를 넣거나 빼기 직전에 불린다(명령·API 모두). 취소하면 목록이 그대로다 — 명령의 답은 바닐라 성공 문구 그대로 나간다(Paper 와 같다).
// 바꾸는 스레드(명령이면 전역 스레드)에서 불린다.
package org.domi.furnace.api.event.server;

import org.domi.furnace.api.entity.ProfileData;
import org.domi.furnace.api.event.Cancellable;
import org.domi.furnace.api.event.Event;

public final class WhitelistStateUpdateEvent extends Event implements Cancellable {

    public enum Status { ADDED, REMOVED }

    private final ProfileData profile;
    private final Status status;
    private boolean cancelled;

    public WhitelistStateUpdateEvent(ProfileData profile, Status status) {
        this.profile = profile;
        this.status = status;
    }

    /** 넣거나 빼는 사람. */
    public ProfileData profile() { return profile; }

    public Status status() { return status; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
