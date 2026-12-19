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

    /** Paper 3 인자: 경험치는 이 동물의 난수에서 {@code nextInt(7) + 1}(바닐라와 같은 순서 — 이벤트 전에 뽑는다). */
    public void finalizeSpawnChildFromBreeding(net.minecraft.server.level.ServerLevel level, net.minecraft.world.entity.animal.Animal partner, net.minecraft.world.entity.AgeableMob child) {
        org.domi.furnace.compat.nms.NmsEntityOwner.write(this, "Animal#finalizeSpawnChildFromBreeding");
        finalizeSpawnChildFromBreeding(level, partner, child, furnaceRandomField().nextInt(7) + 1);
    }

    /**
     * Paper 4 인자: 통계·bred_animals 발전 과제·부모 쿨다운(6000)·사랑 해제·하트·경험치 구슬. 서버 동물이 하고, 새끼는 월드에 있으면 그 서버 엔티티, 월드 밖(보통)이면 기록으로
     * 서버가 버리는 엔티티를 만들어 발전 과제 조건과 구슬 원인에만 쓴다(새끼는 이 호출이 월드에 넣지 않는다). partner 는 같은 레벨의 서버 동물이어야 한다.
     */
    public void finalizeSpawnChildFromBreeding(net.minecraft.server.level.ServerLevel level, net.minecraft.world.entity.animal.Animal partner, net.minecraft.world.entity.AgeableMob child, int xp) {
        org.domi.furnace.compat.nms.NmsEntityOwner.write(this, "Animal#finalizeSpawnChildFromBreeding");
        furnaceBreedEdit("Animal#finalizeSpawnChildFromBreeding", new org.domi.furnace.api.internal.ChunkInternals.EntityEdit.OnBreed(
                "finalize", partner.getUUID(), child.getUUID(), child.furnaceDetachedKind(), child.furnaceDetachedOps(), xp));
    }
}
