// 서버가 이미 Furnace 이벤트로 알리지만 Bukkit·Paper 이벤트로는 이어지지 않던 플레이어·엔티티·탈것 이벤트 다리(플러그인 수요 순). Mappings.registerAll 에서 부른다.
package org.domi.furnace.compat.paper;

import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;

final class PlayerEntityEventMappings {

    private PlayerEntityEventMappings() {}

    private static Player p(org.domi.furnace.api.entity.Player f) { return Compat.player(f); }

    private static EquipmentSlot hand(boolean main) { return main ? EquipmentSlot.HAND : EquipmentSlot.OFF_HAND; }

    static void register() {
        // Bukkit PlayerItemConsumeEvent: 취소하면 효과도 소비도 없다(서버가 손 칸을 되돌린다). 사본을 주므로 getItem 변경은 영향 없다
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerItemConsumeEvent.class, org.bukkit.event.player.PlayerItemConsumeEvent.class,
                f -> new org.bukkit.event.player.PlayerItemConsumeEvent(p(f.player()), CompatItems.copyOf(f.item()), hand(f.isMainHand())),
                (f, b) -> {});
        // Bukkit PlayerSwapHandItemsEvent: 바뀐 두 칸 아이템을 돌려받는다(Furnace 처리기가 사이에서 바꾼 값은 덮지 않는다)
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerSwapHandItemsEvent.class, org.bukkit.event.player.PlayerSwapHandItemsEvent.class,
                f -> new org.bukkit.event.player.PlayerSwapHandItemsEvent(p(f.player()), CompatItems.copyOf(f.mainHandItem()), CompatItems.copyOf(f.offHandItem())),
                (f, b) -> {
                    var m = CompatItems.toFurnace(b.getMainHandItem());
                    var o = CompatItems.toFurnace(b.getOffHandItem());
                    if (!m.equals(f.mainHandItem())) f.setMainHandItem(m);
                    if (!o.equals(f.offHandItem())) f.setOffHandItem(o);
                },
                (f, b) -> {
                    b.setMainHandItem(CompatItems.copyOf(f.mainHandItem()));
                    b.setOffHandItem(CompatItems.copyOf(f.offHandItem()));
                });
        // Bukkit EntityMountEvent·Paper EntityDismountEvent: 타는 쪽과 탈것
        EventBridge.reg(org.domi.furnace.api.event.entity.EntityMountEvent.class, org.bukkit.event.entity.EntityMountEvent.class,
                f -> new org.bukkit.event.entity.EntityMountEvent(Compat.entity(f.entity()), Compat.entity(f.mount())), (f, b) -> {});
        EventBridge.reg(org.domi.furnace.api.event.entity.EntityDismountEvent.class, org.bukkit.event.entity.EntityDismountEvent.class,
                f -> new org.bukkit.event.entity.EntityDismountEvent(Compat.entity(f.entity()), Compat.entity(f.dismounted()), f.isCancellable()), (f, b) -> {});
        // Bukkit VehicleEnterEvent·VehicleExitEvent: 같은 사건에 엔티티 이벤트와 탈것 이벤트가 따로 불린다(Paper 도 둘 다 부른다)
        EventBridge.reg(org.domi.furnace.api.event.vehicle.VehicleEnterEvent.class, org.bukkit.event.vehicle.VehicleEnterEvent.class,
                f -> Compat.entity(f.vehicle()) instanceof org.bukkit.entity.Vehicle v
                        ? new org.bukkit.event.vehicle.VehicleEnterEvent(v, Compat.entity(f.entered())) : null,
                (f, b) -> {});
        EventBridge.reg(org.domi.furnace.api.event.vehicle.VehicleExitEvent.class, org.bukkit.event.vehicle.VehicleExitEvent.class,
                f -> Compat.entity(f.vehicle()) instanceof org.bukkit.entity.Vehicle v && Compat.entity(f.exited()) instanceof org.bukkit.entity.LivingEntity le
                        ? new org.bukkit.event.vehicle.VehicleExitEvent(v, le, f.isCancellable()) : null,
                (f, b) -> {});
        // Bukkit PlayerBedLeaveEvent: 침대에서 일어남(취소 없음). 스폰 지점 설정 플래그는 1.15 부터 쓰이지 않는다(CraftBukkit 도 true 로 부른다)
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerBedLeaveEvent.class, org.bukkit.event.player.PlayerBedLeaveEvent.class,
                f -> new org.bukkit.event.player.PlayerBedLeaveEvent(p(f.player()), Compat.block(f.world(), f.bed()), true), (f, b) -> {});
    }
}
