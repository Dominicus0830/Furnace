// 바닐라 LargeFireball: 가스트가 쏘는 큰 불덩이. 맞으면 폭발(Paper: 세기 bukkitYield, 불 isIncendiary = 만들 때 mobGriefing)하고 맞은 대상에 6 피해.
package org.domi.furnace.server.entity;

import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.net.io.nbt.NbtCompound;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.entity.projectile.LargeFireball")
public class LargeFireball extends Fireball implements ProjectileSolid {
    private int explosionPower = 1;

    public LargeFireball(ChunkLevel level, int id) {
        super(EntityType.FIREBALL, level, id);
        isIncendiary = level != null && level.gameRule("mobGriefing");   // Paper: 만들 때의 mobGriefing
    }

    /** redirectable_projectile 태그(fireball): 플레이어가 때릴 수 있다. */
    @Override public boolean isPickable() { return true; }

    public void setExplosionPower(int p) { explosionPower = p; }

    public int explosionPower() { return explosionPower; }

    @Override
    protected void onHit(Hit hit) {
        super.onHit(hit);
        // Paper: ExplosionPrimeEvent(세기 bukkitYield, 불 isIncendiary). 취소해도 불덩이는 사라진다
        var prime = level.gameEvents().explosionPrime(this, bukkitYield, isIncendiary);
        if (prime != null) level.explode(this, x(), y(), z(), prime.radius(), prime.fire(), level.destroyType("MOB"));
        discard(org.domi.furnace.api.event.entity.EntityRemoveEvent.Cause.HIT);
    }

    @Override
    protected void onHitEntity(Hit hit) {
        Targetable target = hit.target();
        Targetable owner = getOwner();
        Damage dmg = new Damage("fireball", true, false, false);
        if (EntityTarget.unwrap(target) instanceof Entity le) le.hurtByVia(dmg, 6.0F, owner, this);
        else org.domi.furnace.server.entity.damage.DamageContext.run(org.domi.furnace.server.entity.damage.DamageContext.Extras.direct(this), () -> target.hurtByMob(dmg, 6.0F, owner instanceof Mob m ? m : null));   // 플레이어 등: 이벤트 직접 엔티티는 이 투사체(Paper)
    }

    @Override
    protected void addAdditionalSaveData(NbtCompound tag) {
        super.addAdditionalSaveData(tag);
        tag.putByte("ExplosionPower", (byte) explosionPower);
    }

    @Override
    protected void readAdditionalSaveData(NbtCompound tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("ExplosionPower")) {
            explosionPower = tag.getByte("ExplosionPower");
            bukkitYield = explosionPower;
        }
    }
}
