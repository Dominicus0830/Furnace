package net.minecraft.world.entity.animal;

/**
 * 동물 shim 조각(2026-12-19). {@code spawnChildFromBreeding} 은 서버 동물의 번식을 그대로 돌린다: 새끼 만들기·EntityBreedEvent·부모 쿨다운·경험치 구슬·통계는
 * 서버 쪽 {@code Animal#spawnChildFromBreeding} 이 하고, partner 는 같은 레벨의 서버 동물이어야 한다(월드 밖이면 UnsupportedNmsCall).
 */
class Animal {

    public void spawnChildFromBreeding(net.minecraft.server.level.ServerLevel level, net.minecraft.world.entity.animal.Animal partner) {
        org.domi.furnace.compat.nms.NmsEntityOwner.write(this, "Animal#spawnChildFromBreeding");
        furnaceBreedEdit("Animal#spawnChildFromBreeding", "spawn", partner.getUUID());
    }
}
