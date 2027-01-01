// 겉날개 비행 — 바닐라 Player.tryToStartFallFlying/stopFallFlying, LivingEntity.updateFallFlying·canGlideUsing.
// 플레이어 위치는 클라이언트 권위다. 서버는 바닐라 ServerPlayer 처럼 자기 deltaMovement 를 따로 굴려(PlayerMotion → Travel)
// 충돌 운동에너지 피해를 판정하고, 위치는 옮기지 않는다(다음 이동 패킷이 덮는다).
// 모든 메서드는 플레이어를 가진 region 스레드에서만 부른다.
package org.domi.furnace.server.entity;

import java.util.ArrayList;
import java.util.function.Function;
import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.block.RandomSource;
import org.domi.furnace.server.effect.MobEffect;
import org.domi.furnace.server.item.Equippable;
import org.domi.furnace.server.item.ItemTools;
import org.domi.furnace.server.world.gameevent.GameEvent;
import org.domi.furnace.server.world.gameevent.GameEventContext;

public final class ElytraFlight {
    private ElytraFlight() {}

    private static final EquipmentSlot[] SLOTS = EquipmentSlot.values();

    /** LivingEntity.canGlideUsing: 활강 컴포넌트가 있고 그 칸에 입는 장비이며 한 번 더 닳아도 부서지지 않는다. */
    public static boolean canGlideUsing(ItemStack stack, EquipmentSlot slot) {
        return ItemTools.component(stack, "minecraft:glider") != null && Equippable.slotOf(stack) == slot && !ItemTools.nextDamageWillBreak(stack);
    }

    static boolean wearsGlider(Function<EquipmentSlot, ItemStack> worn) {
        for (EquipmentSlot slot : SLOTS) if (canGlideUsing(worn.apply(slot), slot)) return true;
        return false;
    }

    /** 활강할 수 있는 칸 가운데 하나(하나뿐이어도 난수를 쓴다). 하나는 있어야 한다. */
    static EquipmentSlot randomGliderSlot(Function<EquipmentSlot, ItemStack> worn, RandomSource random) {
        var list = new ArrayList<EquipmentSlot>(2);
        for (EquipmentSlot slot : SLOTS) if (canGlideUsing(worn.apply(slot), slot)) list.add(slot);
        return list.get(random.nextInt(list.size()));
    }

    /** Player.canGlide: 비행 중이 아니고, 공중이고 타고 있지 않고 부양이 없으며 활강할 수 있는 장비를 입었다. */
    static boolean canGlide(Player p) {
        return !p.vitals().isFlying() && !p.onGround() && p.vehicle() == null && !p.vitals().hasEffect(MobEffect.LEVITATION) && wearsGlider(p::equipment);
    }

    /** Player.tryToStartFallFlying. */
    public static boolean tryToStartFallFlying(Player p) {
        if (p.isFallFlying() || !canGlide(p) || p.wasTouchingWater) return false;
        startFallFlying(p);
        return true;
    }

    /** startFallFlying: 공유 플래그 7. */
    public static void startFallFlying(Player p) {
        if (!toggleGlide(p, true)) {   // Paper Player.startFallFlying: 취소하면 켰다가 바로 꺼 클라이언트에 깃발을 다시 보낸다
            p.forceSharedFlagsResend();
            return;
        }
        p.setFallFlying(true);
    }

    /** stopFallFlying: 켰다가 끈다 — 값이 같아도 dirty 라 공유 플래그를 다시 보낸다. */
    public static void stopFallFlying(Player p) {
        if (!toggleGlide(p, false)) return;   // Paper Player.stopFallFlying: 취소하면 아무것도 안 한다
        p.setFallFlying(false);
        p.forceSharedFlagsResend();
    }

    /** 리스폰(새 ServerPlayer): 소유 스레드에서 비행 상태를 초기화한다. */
    public static void resetForRespawn(Player p) {
        p.setFallFlying(false);
        p.fallFlyTicks = 0;
        p.motion().resetTracker();
    }

    /** handlePlayerCommand START_FALL_FLYING. */
    public static void handleStartCommand(Player p) {
        if (!tryToStartFallFlying(p)) stopFallFlying(p);
    }

    /** 한 틱: aiStep 의 updateFallFlying → tick 의 fallFlyTicks 증감. 활강 이동은 같은 틱 뒤의 PlayerMotion.tick 이 한다. level 이 null 이면 게임 이벤트가 없다. */
    public static void tick(Player p, ChunkLevel level) {
        if (p.isFallFlying()) updateFallFlying(p, level);
        p.fallFlyTicks = p.isFallFlying() ? p.fallFlyTicks + 1 : 0;
        p.swimAmountO = p.swimAmount;   // LivingEntity.updateSwimAmount
        p.swimAmount = p.computedPose() == Entity.POSE_SWIMMING ? Math.min(1.0F, p.swimAmount + 0.09F) : Math.max(0.0F, p.swimAmount - 0.09F);
    }

    /** LivingEntity.updateFallFlying: 낙하 거리를 줄이고, 더 활강할 수 없으면 끈다. 10틱마다 게임 이벤트, 20틱마다 활강 장비 하나가 닳는다. */
    private static void updateFallFlying(Player p, ChunkLevel level) {
        p.vitals().checkSlowFallDistance(p.motion().vy());
        if (!canGlide(p)) {
            if (toggleGlide(p, false)) p.setFallFlying(false);   // Paper: 취소하면 그대로
            return;
        }
        int t = p.fallFlyTicks + 1;
        if (t % 10 != 0) return;
        if (t / 10 % 2 == 0) {
            EquipmentSlot slot = randomGliderSlot(p::equipment, p.random());
            EnchantEffects.damageEquipment(level, p, slot, p.equipment(slot), 1, org.domi.furnace.api.event.entity.ItemDamageCause.ELYTRA_GLIDE, null);
        }
        if (level != null) level.gameEvent(GameEvent.ELYTRA_GLIDE, new Vec3(p.x(), p.y(), p.z()), GameEventContext.of(p));
    }

    /** Paper CraftEventFactory.callToggleGlideEvent: 플러그인이 취소하면 거짓. */
    public static boolean toggleGlide(Player p, boolean gliding) { return p.vitals().env().gameEvents().playerToggleGlide(p, gliding); }
}
