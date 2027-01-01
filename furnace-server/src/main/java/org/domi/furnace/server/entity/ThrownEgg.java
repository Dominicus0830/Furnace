// 바닐라 ThrownEgg: 던진 달걀. 맞으면 1/8 확률로 병아리가 나온다(그중 1/32 은 네 마리). 피해는 0.
package org.domi.furnace.server.entity;

import org.domi.furnace.server.block.ChunkLevel;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.entity.projectile.ThrownEgg")
public class ThrownEgg extends ThrowableProjectile {
    public ThrownEgg(ChunkLevel level, int id) { super(EntityType.EGG, level, id); }

    @Override protected String defaultItem() { return "minecraft:egg"; }

    @Override
    protected void onHitEntity(Hit hit) {
        Targetable owner = getOwner();
        Damage dmg = new Damage("thrown", false, false, false);
        if (EntityTarget.unwrap(hit.target()) instanceof Entity le) le.hurtByVia(dmg, 0.0F, owner, this);
        else org.domi.furnace.server.entity.damage.DamageContext.run(org.domi.furnace.server.entity.damage.DamageContext.Extras.direct(this), () -> hit.target().hurtByMob(dmg, 0.0F, owner instanceof Mob m ? m : null));   // 플레이어 등: 이벤트 직접 엔티티는 이 투사체(Paper)
    }

    @Override
    protected void onHit(Hit hit) {
        super.onHit(hit);
        // Paper ThrownEgg.onHit: 두 난수를 늘 뽑고 PlayerEggThrowEvent·ThrownEggHatchEvent 로 수와 종류를 정한 뒤 태어나게 한다
        boolean hatching = random.nextInt(8) == 0;
        int count = random.nextInt(32) == 0 ? 4 : 1;
        var hatch = level.gameEvents().eggHatch(this, getOwner() instanceof Player p ? p : null,
                new org.domi.furnace.server.plugin.GameEvents.EggHatch(hatching, hatching ? count : 0, "minecraft:chicken"));
        for (int i = 0; hatch.hatching() && i < hatch.count(); i++) {
            if (!org.domi.furnace.server.entity.spawn.ChunkMobLimit.hasRoom(level, hatch.type(), x(), z())) break;
            Entity born = PaperSpawnEntities.create(level, hatch.type(), x(), y(), z(), yRot(), 0.0F, true);
            if (born == null) continue;
            if (born instanceof Zombie zombie) zombie.setBaby(true);
            else if (born instanceof AgeableMob young) young.setBaby(true);
            born.moveTo(x(), y(), z(), yRot(), 0.0F);
            if (!born.fudgePositionAfterSizeChange(0.0F, 0.0F)) break;
            level.addFreshEntity(born.spawnReason("EGG"));
        }
        broadcastEntityEvent((byte) 3);
        discard(org.domi.furnace.api.event.entity.EntityRemoveEvent.Cause.HIT);
    }
}
