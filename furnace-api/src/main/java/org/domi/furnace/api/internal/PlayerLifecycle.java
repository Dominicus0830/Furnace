// 접속자의 되살리기·내보내기 다리(호환 계층 전용) — 부른 자리에서 끝난다. 설계 docs/compat/player-lifecycle-chat-signing-2026-12-23.md.
package org.domi.furnace.api.internal;

import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.event.player.PlayerLoginEvent;
import org.domi.furnace.api.event.player.PlayerRespawnEvent;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.api.world.Location;

/** <b>호환 어댑터 전용.</b> 불안정. */
public interface PlayerLifecycle {

    /** 접속 검사가 막은 까닭. */
    record LoginRefusal(PlayerLoginEvent.Result result, Text message) {}

    /**
     * 바닐라 접속 검사(밴 → 화이트리스트 → IP 밴 → 인원)만 하고 아무도 끊지 않는다. {@code PlayerLoginEvent} 는 부르지 않는다(부른 쪽 몫).
     * 인원은 같은 UUID 를 뺀 접속자 수로 센다(Paper {@code canPlayerLogin} 은 같은 계정을 먼저 내보낸다).
     *
     * @return 통과면 null
     */
    LoginRefusal loginRefusal(java.util.UUID uniqueId, String name, java.net.SocketAddress address);

    /**
     * Paper {@code PlayerList#respawn}. 전역·비동기 스레드에서 부르면 보통 돌아오기 전에 끝난다(참). region 틱 안에서 부르거나 플레이어의 region·접속을 지금
     * 빌릴 수 없으면 곧 이어서 한다(거짓). 살아 있어도 된다.
     *
     * @param keepAll 참이면 체력·효과·인벤토리를 그대로 지닌다(크레딧 뒤처럼), 거짓이면 처음 상태로(죽은 뒤처럼)
     * @param removal 옛 월드에서 빠지는 까닭(바닐라 {@code Entity.RemovalReason} 이름)
     * @param at      갈 자리 — 있으면 침대·정박기를 찾지 않고 {@link PlayerRespawnEvent} 도 없다. null 이면 바닐라대로 찾는다
     */
    boolean respawn(Player player, boolean keepAll, String removal, PlayerRespawnEvent.RespawnReason reason, Location at);

    /** Paper {@code ServerPlayer#reset}: 되살아날 때처럼 체력·허기·효과·불·전투 기록·경험치를 처음으로. 자리는 그대로다. 플레이어의 주인 스레드에서 한다. */
    void reset(Player player);

    /**
     * Paper {@code PlayerList#remove}(broadcast 거짓)·{@code onDisconnect}(참): 퇴장 처리를 하고 접속을 끊는다. 비동기 스레드면 전역 스레드에 맡기고 기다린다.
     *
     * @param message {@code PlayerQuitEvent} 에 넣을 퇴장 문구, null 이면 보통 문구
     * @param why     기록에 남길 끊긴 까닭, null 이면 보통 까닭
     * @return 이벤트가 정한 퇴장 문구. 없거나 이미 나갔으면 null
     */
    Text leave(Player player, Text message, Text why, boolean broadcast);

    /**
     * Paper {@code PlayerList#placeNewPlayer}: 월드 밖 플레이어({@code ChunkInternals#detachedPlayer})를 접속자로 만든다. 틱 스레드에서 부르면 보통 돌아올 때 이미
     * 이루어진 약속이고(월드 편입은 곧 뒤따른다), 다른 스레드는 전역 스레드가 끝낼 때까지 기다린 뒤 돌려받는다.
     */
    java.util.concurrent.CompletableFuture<Void> place(Player player);

    /**
     * 접속시키기 전의 월드 밖 플레이어에게 틱 몸통을 건다: 접속자가 된 뒤 region 틱마다 {@code tick} 을 부르고 서버의 플레이어 틱(물리·체력·쿨다운)은 돌지 않는다
     * (Paper 는 플러그인이 만든 플레이어의 {@code doTick} 을 부르지 않는다). {@code hooks} 는 객체가 재정의한 메서드만 담는다 — 서버의 그 일이 먼저 거기로 간다.
     */
    void drive(Player player, Runnable tick, Hooks hooks);

    /** 객체가 재정의한 메서드(재정의하지 않은 것은 null). 주인 region 스레드에서 부른다. */
    record Hooks(EntityOverrides hurt, Knockback knockback, Die die, java.util.function.BooleanSupplier pushable,
                 java.util.function.Predicate<EntityOverrides.Hurt> invulnerableTo, java.util.function.BooleanSupplier seenAsEnemy,
                 java.util.function.BooleanSupplier seenByAnyone) {}

    /** 재정의한 {@code die(DamageSource)}. 안의 {@code super.die} 는 서버 죽음 처리를 한 번 돈다. */
    interface Die {
        void die(EntityOverrides.Hurt source);
    }

    /** 재정의한 {@code knockback(세기, dx, dz, 공격자, 까닭)}. 까닭은 Paper {@code EntityKnockbackEvent.Cause} 이름. 주인 region 스레드. */
    interface Knockback {
        void knockback(double strength, double dx, double dz, org.domi.furnace.api.entity.Entity attacker, String cause);
    }

    /**
     * 설정 단계로 되돌리기(Paper {@code switchToConfig}): 퇴장 처리(PlayerQuitEvent·저장·알림)를 하고 접속은 남긴 채 설정 단계로 보낸다.
     * 이미 나갔거나 접속이 없으면 거짓. 클라이언트가 설정 단계로 넘어오면 {@code inConfiguration} 을 그 접속의 네트워크 스레드에서 부른다.
     */
    boolean switchToConfig(Player player, Runnable inConfiguration);

    /** 설정 단계에 붙들어 둔 접속을 다시 월드로 보낸다(PlayerJoinEvent 가 다시 난다). 그런 접속이 없으면 거짓. */
    boolean returnToWorld(java.util.UUID uuid);

    /** 로그인·구성 단계의 플레이어 객체인가({@code PlayerAdmitEvent} 가 준 것, 월드에 들어가기 시작하면 거짓). */
    boolean isEntering(Player player);

    /** 설정 단계에 잡아 둔 접속인가({@link #returnToWorld} 가 되돌릴 수 있다). */
    boolean isHeld(java.util.UUID uuid);

    /** Paper CraftPlayer#onEntityRemove: viewer 에게 이 엔티티를 숨기거나 보여 준 기록을 모두 잊는다(숨김·보임 이벤트 없음, 기본 숨김은 그대로). */
    void forgetVisibility(Player viewer, java.util.UUID target);
}
