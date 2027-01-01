// 바닐라 Leashable(btk): 가죽끈에 매일 수 있는 엔티티(몹과 배). 울타리 매듭·끈 아이템 처리가 공통으로 쓰는 표면만 둔다.
package org.domi.furnace.server.entity;

import org.domi.furnace.api.event.entity.UnleashReason;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.entity.Leashable")
public interface Leashable {
    /** 붙잡은 쪽(플레이어·매듭 등). 없으면 null. */
    Rider getLeashHolder();

    /** N_: 붙잡은 쪽이 있다. */
    boolean isLeashed();

    /** q(): 맬 수 있고 아직 안 매였다. */
    boolean canHaveALeashAttachedToIt();

    /** LeashData.delayedLeashInfo: 저장에서 읽어 아직 못 이은 끈 — UUID 또는 울타리 Pos. 없으면 null. */
    Object leashPending();

    /** 필드 대입만: 붙잡은 쪽과 못 이은 끈을 이 값으로 둔다(알리지도 내리지도 않는다). */
    void leashData(Rider holder, Object pending);

    /** 붙잡은 쪽이 플러그인이 지운 엔티티인가(Paper: 그런 끈은 저장하지 않고, 끊길 때 끈 아이템도 떨구지 않는다). */
    static boolean holderPluginRemoved(Rider holder) { return holder instanceof Entity e && e.pluginRemoved; }

    /** b(holder, broadcast): holder 에 맨다. 타고 있던 탈것에서는 내린다. */
    void setLeashedTo(Rider holder, boolean broadcast);

    /** dropLeash(broadcast, dropItem): 붙잡은 쪽이 있으면 풀고(바닐라 dropLeash = 둘 다 참, removeLeash = 아이템 없이), {@link #onLeashRemoved}. */
    void dropLeash(boolean broadcast, boolean dropItem);

    /** 끈이 풀린 바로 뒤(아이템·패킷 앞). 몹은 제한 구역을 푼다. */
    default void onLeashRemoved() {}

    /** readLeashData: 저장에서 읽은 끈(UUID·울타리 Pos, 없으면 null)으로 바꾼다. 매여 있는데 저장에 끈이 없으면 풀고 알린다(아이템 없이). */
    default void readLeash(Object saved) {
        if (getLeashHolder() != null && saved == null) dropLeash(true, false);
        leashData(null, saved);
    }

    /** 저장의 "leash" 태그 → 못 이은 끈(UUID 또는 울타리 Pos). 없거나 읽을 수 없으면 null. */
    static Object savedLeash(Object tag) {
        if (tag instanceof org.domi.furnace.server.net.io.nbt.NbtCompound l && l.tags().get("UUID") instanceof int[] u && u.length == 4) {
            return new java.util.UUID((long) u[0] << 32 | u[1] & 0xFFFFFFFFL, (long) u[2] << 32 | u[3] & 0xFFFFFFFFL);
        }
        return tag instanceof int[] p && p.length == 3 ? new org.domi.furnace.server.block.Pos(p[0], p[1], p[2]) : null;
    }

    /**
     * 플러그인에 알리고 푼다(Paper EntityUnleashEvent). keepOnCancel 이 false 면 취소해도 풀린다(붙잡은 쪽이 없어진 때처럼 Paper 가 취소를 안 보는 자리).
     * 취소돼 그대로면 false.
     */
    default boolean unleash(UnleashReason reason, boolean dropItem, boolean keepOnCancel) {
        var self = (Entity) this;
        var r = self.level.gameEvents().entityUnleash(self, reason, dropItem, null, 0);
        if (r.cancelled() && keepOnCancel) return false;
        dropLeash(true, r.dropLead());
        return true;
    }

    /** tickLeash 에서 묶인 쪽이나 붙잡은 쪽이 없어졌을 때. 까닭은 Paper 그대로다(묶인 쪽이 죽었으면 PLAYER_UNLEASH). */
    default void unleashGone() {
        Entity self = (Entity) this;
        boolean drop = !holderPluginRemoved(getLeashHolder()) && self.level.gameRule("doEntityDrops");
        unleash(self.isAlive() ? UnleashReason.HOLDER_GONE : UnleashReason.PLAYER_UNLEASH, drop, false);
    }

    /** 이 플레이어의 클라이언트에 지금 끈 상태를 다시 보낸다(플러그인이 취소했을 때). */
    default void resendLeash(Player p) {
        Rider holder = getLeashHolder();
        p.send(new org.domi.furnace.server.net.protocol.play.SetEntityLink(((Entity) this).id(), holder == null ? 0 : holder.id()));
    }

    /**
     * Entity.interact 의 끈 부분(bsr:1763): 내가 맨 끈이면 풀고, 끈 아이템을 들었고 맬 수 있으면 맨다(손 아이템 1개 감소 — 크리에이티브도).
     * 처리했으면 true. 플러그인이 취소하면 클라이언트를 되돌리고 false(Paper PASS — 이어서 mobInteract 가 돈다).
     */
    default boolean interactLeash(Player p, int hand, ItemStack held) {
        var self = (Entity) this;
        if (!self.isAlive()) return false;
        if (getLeashHolder() == p) {
            var r = self.level.gameEvents().entityUnleash(self, UnleashReason.PLAYER_UNLEASH, !p.hasInfiniteMaterials(), p, hand);
            if (r.cancelled()) {
                resendLeash(p);
                return false;
            }
            dropLeash(true, r.dropLead());
            self.gameEvent(org.domi.furnace.server.world.gameevent.GameEvent.ENTITY_INTERACT, p);
            return true;
        }
        if (!held.isEmpty() && org.domi.furnace.server.item.ItemTools.itemName(held).equals("minecraft:lead") && canHaveALeashAttachedToIt()) {
            if (!self.level.gameEvents().playerLeashEntity(self, p, p, hand)) {
                resendLeash(p);
                org.domi.furnace.server.plugin.ClientResync.inventory(p);
                return false;
            }
            setLeashedTo(p, true);
            var inv = p.inventory();
            inv.update(hand == 0 ? inv.heldWindowSlot() : 45, held, held.withCount(held.count() - 1));
            return true;
        }
        return false;
    }
}
