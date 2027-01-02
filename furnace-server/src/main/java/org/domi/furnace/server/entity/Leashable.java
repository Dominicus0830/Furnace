// 바닐라 Leashable(btk): 가죽끈에 매일 수 있는 엔티티(몹과 배). 울타리 매듭·끈 아이템 처리가 공통으로 쓰는 표면만 둔다.
package org.domi.furnace.server.entity;

import org.domi.furnace.api.event.entity.UnleashReason;
import org.domi.furnace.server.block.PlayerActor;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.entity.Leashable")
public interface Leashable {
    /** 붙잡은 쪽(플레이어·매듭 등). 없으면 null. */
    Rider getLeashHolder();

    /** N_: 붙잡은 쪽이 있다. */
    boolean isLeashed();

    /** canBeLeashed: 끈을 맬 수 있는 종류. */
    default boolean canBeLeashed() { return true; }

    /** canHaveALeashAttachedTo: 자기 자신이 아니고, 끊어지는 거리 안이고, 맬 수 있는 종류. */
    default boolean canHaveALeashAttachedTo(Rider holder) {
        return this != holder && leashDistanceTo(holder) <= leashSnapDistance() && canBeLeashed();
    }

    /** leashDistanceTo: 두 충돌 상자 가운데 사이. */
    default double leashDistanceTo(Rider holder) {
        return center(holder.boundingBox()).subtract(center(((Entity) this).boundingBox())).length();
    }

    /** leashElasticDistance: 이보다 멀면(몸 너비만큼 뺌) 용수철처럼 당긴다. */
    default double leashElasticDistance() { return 6.0; }

    /** leashSnapDistance: 이보다 멀면 끊긴다(Paper misc.max-leash-distance, 바닐라 12). */
    default double leashSnapDistance() {
        return ((Entity) this).level.game().d(org.domi.furnace.server.config.game.GameKeys.MAX_LEASH_DISTANCE);
    }

    /** supportQuadLeash: 네 줄 끈을 쓰는 붙잡은 쪽(행복한 가스트)과 네 점으로 이어지는 종류. */
    default boolean supportQuadLeash() { return false; }

    /** LeashData.angularMomentum: 당김이 남긴 몸 돌림(끈이 풀리면 0). */
    double angularMomentum();

    void setAngularMomentum(double v);

    /** whenLeashedTo: 당김 처리 전에 매 틱. */
    default void whenLeashedTo(Rider holder) { holder.notifyLeashHolder(this); }

    /** onElasticLeashPull: 용수철에 당겨진 틱. */
    default void onElasticLeashPull() { ((Entity) this).checkSlowFallDistance(); }

    /** closeRangeLeashBehaviour: 당기지 않는 거리. */
    default void closeRangeLeashBehaviour(Rider holder) {}

    /** leashTooFarBehaviour: 끊고 끈을 떨군다(플러그인이 취소할 수 있다). */
    default void leashTooFarBehaviour() { unleash(UnleashReason.DISTANCE, true, true); }

    /** LeashData.delayedLeashInfo: 저장에서 읽어 아직 못 이은 끈 — UUID 또는 울타리 Pos. 없으면 null. */
    Object leashPending();

    /** 필드 대입만: 붙잡은 쪽과 못 이은 끈을 이 값으로 둔다(알리지도 내리지도 않는다). */
    void leashData(Rider holder, Object pending);

    /** 붙잡은 쪽이 플러그인이 지운 엔티티인가(Paper: 그런 끈은 저장하지 않고, 끊길 때 끈 아이템도 떨구지 않는다). */
    static boolean holderPluginRemoved(Rider holder) { return holder instanceof Entity e && e.pluginRemoved; }

    Vec3 AXIS_SPECIFIC_ELASTICITY = new Vec3(0.8, 0.2, 0.8);
    java.util.List<Vec3> ENTITY_ATTACHMENT_POINT = java.util.List.of(new Vec3(0.0, 0.5, 0.5));
    java.util.List<Vec3> LEASHER_ATTACHMENT_POINT = java.util.List.of(new Vec3(0.0, 0.5, 0.0));
    java.util.List<Vec3> SHARED_QUAD_ATTACHMENT_POINTS = java.util.List.of(
            new Vec3(-0.5, 0.5, 0.5), new Vec3(-0.5, 0.5, -0.5), new Vec3(0.5, 0.5, -0.5), new Vec3(0.5, 0.5, 0.5));

    private static Vec3 center(AABB b) { return new Vec3((b.minX() + b.maxX()) / 2.0, (b.minY() + b.maxY()) / 2.0, (b.minZ() + b.maxZ()) / 2.0); }

    private static Vec3 holderMovement(Rider holder) {
        return holder instanceof Mob m && m.isNoAi() ? Vec3.ZERO : holder.getKnownMovement();
    }

    /** checkElasticInteractions: 붙는 점마다 감쇠 용수철 힘을 더해 속도·회전에 싣는다. 힘이 하나도 없으면 false. */
    private boolean checkElasticInteractions(Rider holder) {
        Entity self = (Entity) this;
        boolean quad = holder.supportQuadLeashAsHolder() && supportQuadLeash();
        var own = quad ? SHARED_QUAD_ATTACHMENT_POINTS : ENTITY_ATTACHMENT_POINT;
        var other = quad ? SHARED_QUAD_ATTACHMENT_POINTS : LEASHER_ATTACHMENT_POINT;
        double elastic = leashElasticDistance();
        Vec3 moved = holderMovement(self);
        float yaw = self.yRot() * (float) (Math.PI / 180.0);
        float holderYaw = holder.riderYRot() * (float) (Math.PI / 180.0);
        double fx = 0.0, fy = 0.0, fz = 0.0, torque = 0.0;
        boolean any = false;
        for (int i = 0; i < own.size(); i++) {
            Vec3 arm = own.get(i).multiply(self.bbWidth(), self.bbHeight(), self.bbWidth()).yRot(-yaw);
            Vec3 from = new Vec3(self.x(), self.y(), self.z()).add(arm);
            Vec3 to = new Vec3(holder.x(), holder.y(), holder.z())
                    .add(other.get(i).multiply(holder.bbWidth(), holder.bbHeight(), holder.bbWidth()).yRot(-holderYaw));
            double dist = to.subtract(from).length();
            if (dist < elastic) continue;
            Vec3 force = to.subtract(from).normalize().scale(dist - elastic);
            torque += arm.z() * force.x() - arm.x() * force.z();
            if (moved.dot(force) >= 0.0) force = force.scale(0.3F);
            fx += force.x();
            fy += force.y();
            fz += force.z();
            any = true;
        }
        if (!any) return false;
        double k = quad ? 0.25 : 1.0;
        setAngularMomentum(angularMomentum() + 10.0 * (torque * k));
        Vec3 d = holderMovement(holder).subtract(self.getKnownMovement());
        self.addDeltaMovement(fx * k * AXIS_SPECIFIC_ELASTICITY.x() + d.x() * 0.11, fy * k * AXIS_SPECIFIC_ELASTICITY.y() + d.y() * 0.11,
                fz * k * AXIS_SPECIFIC_ELASTICITY.z() + d.z() * 0.11);
        return true;
    }

    private float angularFriction() {
        Entity self = (Entity) this;
        if (self.onGround()) {
            return org.domi.furnace.server.block.BlockInfo.get().friction(
                    org.domi.furnace.server.block.B.block(self.level.getBlockState(self.getBlockPosBelowThatAffectsMyMovement()))) * 0.91F;
        }
        return self.isInLiquid() ? 0.8F : 0.91F;
    }

    /** Leashable.tickLeash 의 붙잡은 쪽이 있는 부분(저장에서 잇기·없어진 쪽 처리는 부르는 쪽). */
    default void pullLeash(Rider holder) {
        Entity self = (Entity) this;
        double dist = leashDistanceTo(holder);
        whenLeashedTo(holder);
        double momentum = angularMomentum();   // 끊겨도 이 틱의 회전은 남은 값으로
        if (dist > leashSnapDistance()) {
            self.level.playSound(null, holder.x(), holder.y(), holder.z(), "minecraft:item.lead.break",
                    "neutral", 1.0F, 1.0F);
            leashTooFarBehaviour();
        } else if (dist > leashElasticDistance() - holder.bbWidth() - self.bbWidth() && checkElasticInteractions(holder)) {
            onElasticLeashPull();
        } else {
            closeRangeLeashBehaviour(holder);
        }
        boolean still = getLeashHolder() != null;
        if (still) momentum = angularMomentum();
        self.setYRot((float) (self.yRot() - momentum));
        if (still) setAngularMomentum(momentum * angularFriction());
    }

    /** leashableInArea: 가운데 (cx,cy,cz) 의 32 칸 상자 안에서 조건에 맞는 끈 달린 것. */
    static java.util.List<Leashable> leashableInArea(org.domi.furnace.server.block.ChunkLevel level, double cx, double cy, double cz,
                                                     java.util.function.Predicate<Leashable> test) {
        AABB box = new AABB(cx - 16.0, cy - 16.0, cz - 16.0, cx + 16.0, cy + 16.0, cz + 16.0);
        var out = new java.util.ArrayList<Leashable>();
        for (Entity e : level.getEntitiesOfClass(Entity.class, box, x -> x instanceof Leashable l && test.test(l))) out.add((Leashable) e);
        return out;
    }

    static java.util.List<Leashable> leashableInArea(Rider around, java.util.function.Predicate<Leashable> test) {
        Vec3 c = center(around.boundingBox());
        return leashableInArea(around.levelNow(), c.x(), c.y(), c.z(), test);
    }

    static java.util.List<Leashable> leashableLeashedTo(Rider holder) {
        return leashableInArea(holder, l -> l.getLeashHolder() == holder);
    }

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
     * Entity.interact 의 끈 부분: 웅크리고 누르면 끌던 것을 이 엔티티에 옮겨 매고, 가위는 이 엔티티에 걸린 끈을 모두 자르고, 내가 맨 끈은 풀고,
     * 끈 아이템이면 맨다(손 아이템 1개 감소 — 크리에이티브도). 플러그인이 취소하면 클라이언트를 되돌리고 PASS(Paper — 이어서 mobInteract 가 돈다).
     */
    static Interaction interactEntity(Entity e, Player p, int hand, ItemStack held) {
        if (p.sneaking() && e instanceof Leashable l && l.canBeLeashed() && e.isAlive() && !(e instanceof LivingEntity le && le.isBaby())) {
            boolean moved = false;
            for (Leashable other : leashableInArea(e, x -> x.getLeashHolder() == p)) {
                if (other.canHaveALeashAttachedTo(e) && e.level.gameEvents().playerLeashEntity((Entity) other, e, p, hand)) {
                    other.setLeashedTo(e, true);
                    moved = true;
                }
            }
            if (moved) {
                e.gameEvent(org.domi.furnace.server.world.gameevent.GameEvent.ENTITY_ACTION, p);
                e.playSound("minecraft:item.lead.tied", 1.0F, 1.0F);
                return Interaction.NO_ITEM;
            }
        }
        boolean shears = !held.isEmpty() && org.domi.furnace.server.item.ItemTools.itemName(held).equals("minecraft:shears");
        if (shears && shearOffAllLeashConnections(e, p, hand)) {
            PlayerActor actor = new PlayerActor(p, hand == 0 ? held : ItemStack.EMPTY, hand == 1 ? held : ItemStack.EMPTY, 0);
            org.domi.furnace.server.block.BlockBreaking.hurtAndBreak(e.level, actor, hand, held, 1);
            return Interaction.USED;
        }
        if (shears && e instanceof Mob m && m.canShearEquipment(p) && !p.sneaking() && shearEquipment(m, p, hand, held)) return Interaction.USED;
        if (!e.isAlive() || !(e instanceof Leashable l)) return Interaction.PASS;
        if (l.getLeashHolder() == p) {
            var r = e.level.gameEvents().entityUnleash(e, UnleashReason.PLAYER_UNLEASH, !p.hasInfiniteMaterials(), p, hand);
            if (r.cancelled()) {
                l.resendLeash(p);
                return Interaction.PASS;
            }
            l.dropLeash(true, r.dropLead());
            e.gameEvent(org.domi.furnace.server.world.gameevent.GameEvent.ENTITY_INTERACT, p);
            e.playSound("minecraft:item.lead.untied", 1.0F, 1.0F);
            return Interaction.NO_ITEM;
        }
        if (!held.isEmpty() && org.domi.furnace.server.item.ItemTools.itemName(held).equals("minecraft:lead")
                && !(l.getLeashHolder() instanceof Player) && l.canHaveALeashAttachedTo(p)) {
            if (!e.level.gameEvents().playerLeashEntity(e, p, p, hand)) {
                l.resendLeash(p);
                org.domi.furnace.server.plugin.ClientResync.inventory(p);
                return Interaction.PASS;
            }
            if (l.isLeashed()) l.dropLeash(true, true);
            l.setLeashedTo(p, true);
            e.playSound("minecraft:item.lead.tied", 1.0F, 1.0F);
            var inv = p.inventory();
            inv.update(hand == 0 ? inv.heldWindowSlot() : 45, held, held.withCount(held.count() - 1));
            return Interaction.USED;
        }
        return Interaction.PASS;
    }

    enum Interaction { PASS, USED, NO_ITEM }

    /** Entity.attemptToShearEquipment: 가위로 벗길 수 있는 첫 장비(마구·늑대 갑옷)를 떨구고 가위가 1 닳는다. */
    private static boolean shearEquipment(Mob m, Player p, int hand, ItemStack held) {
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            ItemStack worn = m.getItemBySlot(slot);
            var equip = org.domi.furnace.server.item.Equippable.of(worn);
            if (equip == null || !equip.canBeSheared()) continue;
            if (!p.hasInfiniteMaterials() && org.domi.furnace.server.item.ItemTools.enchantmentLevel(worn, "minecraft:binding_curse") > 0) continue;
            PlayerActor actor = new PlayerActor(p, hand == 0 ? held : ItemStack.EMPTY, hand == 1 ? held : ItemStack.EMPTY, 0);
            org.domi.furnace.server.block.BlockBreaking.hurtAndBreak(m.level, actor, hand, held, 1);
            float up = EntityAttachments.averagePassengerY(m.type(), m.bbHeight(), m.dimensionScale());
            m.setItemSlotAndDropWhenKilled(slot, ItemStack.EMPTY);
            m.gameEvent(org.domi.furnace.server.world.gameevent.GameEvent.SHEAR, p);
            m.playSound(equip.shearingSound(), 1.0F, 1.0F);
            m.spawnAtLocation(worn, up);
            var removed = org.domi.furnace.server.ServerCore.lootStackOf(worn);
            var sheared = KillCredit.lootOf(m);
            p.triggerAdvancement(a -> a.triggerItemEntity("minecraft:player_sheared_equipment", removed, sheared));
            return true;
        }
        return false;
    }

    /** Entity.dropAllLeashConnections: 걸린 끈과 잡은 끈을 모두 풀어 떨군다(겉날개 로켓 등, 끈 소리는 부르는 쪽). */
    static boolean dropAllLeashConnections(Entity e, Player cause) {
        var all = new java.util.ArrayList<Leashable>(leashableLeashedTo(e));
        if (e instanceof Leashable self && self.isLeashed()) all.add(0, self);
        if (all.isEmpty()) return false;
        for (Leashable l : all) l.dropLeash(true, true);
        e.gameEvent(org.domi.furnace.server.world.gameevent.GameEvent.SHEAR, cause);
        return true;
    }

    /** Entity.shearOffAllLeashConnections: 이 엔티티가 잡은 끈과 이 엔티티에 걸린 끈을 모두 자른다(끈 아이템을 떨군다). */
    static boolean shearOffAllLeashConnections(Entity e, Player p, int hand) {
        var held = leashableLeashedTo(e);
        var all = new java.util.ArrayList<Leashable>();
        if (e instanceof Leashable self && self.isLeashed()) all.add(self);
        all.addAll(held);
        boolean cut = false;
        for (Leashable l : all) {
            var r = e.level.gameEvents().entityUnleash((Entity) l, UnleashReason.PLAYER_UNLEASH, true, p, hand);
            if (r.cancelled()) continue;
            l.dropLeash(true, r.dropLead());
            cut = true;
        }
        if (cut) {
            e.gameEvent(org.domi.furnace.server.world.gameevent.GameEvent.SHEAR, p);
            e.level.playSound(null, e.blockPosition(), "minecraft:item.shears.snip", "players", 1.0F, 1.0F);
        }
        return cut;
    }
}
