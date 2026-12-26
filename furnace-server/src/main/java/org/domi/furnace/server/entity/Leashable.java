// 바닐라 Leashable(btk): 가죽끈에 매일 수 있는 엔티티(몹과 배). 울타리 매듭·끈 아이템 처리가 공통으로 쓰는 표면만 둔다.
package org.domi.furnace.server.entity;

import org.domi.furnace.api.event.entity.UnleashReason;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.entity.Leashable")
public interface Leashable {
    /** 붙잡은 쪽(플레이어·매듭 등). 없으면 null. */
    Rider getLeashHolder();

    /** N_: 붙잡은 쪽이 있다. */
    boolean isLeashed();

    /** canBeLeashed: 지금 맬 수 있다. */
    boolean canBeLeashed();

    /** leashInfoTag: 저장에서 읽어 아직 못 이은 끈 — UUID 또는 울타리 Pos. 없으면 null. */
    Object leashPending();

    /** 필드 대입만: 붙잡은 쪽과 못 이은 끈을 이 값으로 둔다(알리지도 내리지도 않는다). */
    void leashData(Rider holder, Object pending);

    /** 붙잡은 쪽이 플러그인이 지운 엔티티인가(Paper: 그런 끈은 저장하지 않고, 끊길 때 끈 아이템도 떨구지 않는다). */
    static boolean holderPluginRemoved(Rider holder) { return holder instanceof Entity e && e.pluginRemoved; }

    /** b(holder, broadcast): holder 에 맨다. 타고 있던 탈것에서는 내린다. */
    void setLeashedTo(Rider holder, boolean broadcast);

    /** a(broadcast, dropItem): 풀고 끈 아이템을 떨군다. */
    void dropLeash(boolean broadcast, boolean dropItem);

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
        unleash(((Entity) this).isAlive() ? UnleashReason.HOLDER_GONE : UnleashReason.PLAYER_UNLEASH, !holderPluginRemoved(getLeashHolder()), false);
    }

    /** 이 플레이어의 클라이언트에 지금 끈 상태를 다시 보낸다(플러그인이 취소했을 때). */
    default void resendLeash(Player p) {
        Rider holder = getLeashHolder();
        p.send(new org.domi.furnace.server.net.protocol.play.SetEntityLink(((Entity) this).id(), holder == null ? 0 : holder.id()));
    }

    /**
     * Mob.interact 의 끈 부분: 내가 맨 끈이면 풀고, 끈 아이템을 들었고 맬 수 있으면 맨다(손 아이템 1개 감소 — 크리에이티브도). 이름표·스폰 알보다 먼저다.
     * SUCCESS 면 처리했고, PASS 면 다음(이름표 …)으로 간다. FAIL 은 플러그인이 풀기를 취소한 것으로, Paper 처럼 거기서 끝난다(mobInteract 도 안 돈다).
     */
    default org.domi.furnace.server.block.InteractionResult interactLeash(Player p, int hand, ItemStack held) {
        var self = (Entity) this;
        if (!self.isAlive()) return org.domi.furnace.server.block.InteractionResult.PASS;
        if (getLeashHolder() == p) {
            var r = self.level.gameEvents().entityUnleash(self, UnleashReason.PLAYER_UNLEASH, !p.hasInfiniteMaterials(), p, hand);
            if (r.cancelled()) {
                resendLeash(p);
                return org.domi.furnace.server.block.InteractionResult.FAIL;
            }
            dropLeash(true, r.dropLead());
            self.gameEvent(org.domi.furnace.server.world.gameevent.GameEvent.ENTITY_INTERACT, p);
            return org.domi.furnace.server.block.InteractionResult.SUCCESS;
        }
        if (!held.isEmpty() && org.domi.furnace.server.item.ItemTools.itemName(held).equals("minecraft:lead") && canBeLeashed()) {
            if (!self.level.gameEvents().playerLeashEntity(self, p, p, hand)) {
                resendLeash(p);
                org.domi.furnace.server.plugin.ClientResync.inventory(p);
                return org.domi.furnace.server.block.InteractionResult.PASS;
            }
            setLeashedTo(p, true);
            var inv = p.inventory();
            inv.set(hand == 0 ? inv.heldWindowSlot() : 45, held.withCount(held.count() - 1));
            return org.domi.furnace.server.block.InteractionResult.SUCCESS;
        }
        return org.domi.furnace.server.block.InteractionResult.PASS;
    }
}
