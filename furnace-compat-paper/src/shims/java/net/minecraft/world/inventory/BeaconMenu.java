package net.minecraft.world.inventory;

/** 신호기 창. {@code furnaceView$…} 는 서버가 연 창의 보기에서 Paper 몸통 대신 돈다. */
class BeaconMenu {

    public net.minecraft.world.effect.MobEffect furnaceView$getPrimaryEffect() { return org.domi.furnace.compat.nms.NmsMenuValues.effect(org.domi.furnace.compat.nms.port.gen.ItemInventoryPorts.BeaconMenu$furnacePrimaryEffect(this)); }

    public net.minecraft.world.effect.MobEffect furnaceView$getSecondaryEffect() { return org.domi.furnace.compat.nms.NmsMenuValues.effect(org.domi.furnace.compat.nms.port.gen.ItemInventoryPorts.BeaconMenu$furnaceSecondaryEffect(this)); }

    public void furnaceView$updateEffects(java.util.Optional primary, java.util.Optional secondary) {
        org.domi.furnace.compat.nms.port.gen.ItemInventoryPorts.BeaconMenu$furnaceChooseEffects(this, org.domi.furnace.compat.nms.NmsMenuValues.effectName(primary), org.domi.furnace.compat.nms.NmsMenuValues.effectName(secondary));
    }

    public void furnaceView$removed(net.minecraft.world.entity.player.Player player) { org.domi.furnace.compat.nms.port.gen.ItemInventoryPorts.BeaconMenu$removed(this, player); }
}
