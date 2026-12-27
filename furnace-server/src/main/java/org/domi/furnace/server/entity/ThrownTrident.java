// 바닐라 ThrownTrident: 던진 삼지창. 피해 8, 맞히면 튕겨 나가고(속도 ×(-0.01,-0.1,-0.01)), 충성 마법이 있으면 던진 뒤 주인에게 돌아온다.
// 집전(channeling): 뇌우 중 하늘이 보이는 대상을 맞히면 번개(피뢰침은 블록 쪽이 맡는다). 꿰뚫기(impaling)·날카로움류는 생물 종류로 피해를 더한다.
package org.domi.furnace.server.entity;

import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.item.ItemTools;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.protocol.play.SetEntityData;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.entity.projectile.ThrownTrident")
public class ThrownTrident extends AbstractArrow {
    public static final int DATA_LOYALTY = EntityDataIds.ThrownTrident_ID_LOYALTY, DATA_FOIL = EntityDataIds.ThrownTrident_ID_FOIL;
    private ItemStack tridentItem = new ItemStack(org.domi.furnace.server.item.ItemContext.id("minecraft:item", "trident"), 1);
    private boolean dealtDamage;
    public int clientSideReturnTridentTickCount;

    public ThrownTrident(ChunkLevel level, int id) {
        super(EntityType.TRIDENT, level, id);
        setSoundEvent("item.trident.hit_ground");
        setBaseDamage(8.0);   // Paper: 삼지창 기본 피해
    }

    public ThrownTrident(ChunkLevel level, int id, Targetable owner, ItemStack stack) {
        this(level, id);
        startAt(owner);
        tridentItem = stack;
        entityData.set(DATA_LOYALTY, loyaltyOf(stack));
        entityData.set(DATA_FOIL, ItemTools.isEnchanted(stack));   // ItemStack.hasFoil
    }

    /** Paper CraftTrident.setItem·손에서 닳은 삼지창으로 바꾸기: 충성·빛남은 그대로 둔다. */
    public void setTridentItem(ItemStack stack) { tridentItem = stack; }

    @Override public ItemStack getPickupItem() { return tridentItem; }

    public byte getLoyalty() { return (Byte) entityData.get(DATA_LOYALTY); }

    public void setLoyalty(byte v) { entityData.set(DATA_LOYALTY, v); }

    public boolean isFoil() { return (Boolean) entityData.get(DATA_FOIL); }

    public void setFoil(boolean v) { entityData.set(DATA_FOIL, v); }

    public boolean dealtDamage() { return dealtDamage; }

    public void setDealtDamage(boolean v) { dealtDamage = v; }

    private static byte loyaltyOf(ItemStack stack) { return (byte) ItemTools.enchantmentLevel(stack, "minecraft:loyalty"); }   // 바닐라처럼 바이트로 자른다(127 을 넘으면 음수)

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(DATA_LOYALTY, SetEntityData.SERIALIZER_BYTE, (byte) 0);
        entityData.define(DATA_FOIL, SetEntityData.SERIALIZER_BOOLEAN, false);
    }

    @Override
    public void tick() {
        if (inGroundTime > 4) dealtDamage = true;
        Targetable owner = getOwner();
        int loyalty = (Byte) entityData.get(DATA_LOYALTY);
        if (loyalty > 0 && (dealtDamage || isNoPhysics()) && owner != null) {
            if (!(owner.isAlive() && !(owner instanceof Player p && p.gameMode() == org.domi.furnace.server.world.GameMode.SPECTATOR))) {
                if (pickup == Pickup.ALLOWED) {
                    var ie = new ItemEntity(level, level.nextEntityId(), x(), y() + 0.1F, z(), getPickupItem());
                    ie.setDefaultPickUpDelay();
                    dropItemEntity(ie);
                }
                discard(org.domi.furnace.api.event.entity.EntityRemoveEvent.Cause.DROP);
            } else {
                setNoPhysics(true);
                double dx = owner.x() - x(), dy = owner.eyeY() - y(), dz = owner.z() - z();
                setPosRaw(x(), y() + dy * 0.015 * loyalty, z());
                double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
                double d = 0.05 * loyalty;
                double ux = len < 1.0E-4 ? 0.0 : dx / len, uy = len < 1.0E-4 ? 0.0 : dy / len, uz = len < 1.0E-4 ? 0.0 : dz / len;
                setDeltaMovement(vx() * 0.95 + ux * d, vy() * 0.95 + uy * d, vz() * 0.95 + uz * d);
                if (clientSideReturnTridentTickCount == 0) playSound("item.trident.return", 10.0F, 1.0F);
                clientSideReturnTridentTickCount++;
            }
        }
        super.tick();
    }

    @Override
    protected Hit findHitEntity(double fx, double fy, double fz, double tx, double ty, double tz) {
        return dealtDamage ? null : super.findHitEntity(fx, fy, fz, tx, ty, tz);
    }

    @Override
    protected void onHitEntity(Hit hit) {
        Targetable target = hit.target();
        float damage = (float) getBaseDamage();   // Paper: 기본 8.0, 플러그인 setDamage 가 바꾼다
        if (target instanceof LivingEntity le) damage += Enchants.damageBonus(tridentItem, le.getMobType());
        else if (target instanceof Player) damage += Enchants.damageBonus(tridentItem, MobType.UNDEFINED);
        Targetable owner = getOwner();
        Damage dmg = new Damage("trident", false, false, false);
        dealtDamage = true;
        float amount = damage;
        boolean hurt;
        if (target instanceof LivingEntity le) hurt = le.hurtByVia(dmg, amount, owner, this);
        else if (target instanceof EntityTarget w) hurt = w.entity.hurtByVia(dmg, amount, owner, this);   // 생물이 아닌 것: 삼지창도 화살이라 직접 원인·주인을 넘긴다
        else if (target instanceof Player pl) hurt = pl.hurtByVia(dmg, amount, owner, this);   // 화살과 같은 길: 주인이 플레이어면 죽인 공로·pvp 를 그 플레이어로 본다
        else hurt = org.domi.furnace.server.entity.damage.DamageContext.run(org.domi.furnace.server.entity.damage.DamageContext.Extras.direct(this), () -> target.hurtByMob(dmg, amount, owner instanceof Mob m ? m : null));   // 플레이어 등: 이벤트 직접 엔티티는 이 투사체(Paper)
        if (hurt) {
            if (target instanceof Entity e && e.type() == EntityType.ENDERMAN) return;
            enchantDamageEffects(owner, target);
        }
        setDeltaMovement(vx() * -0.01, vy() * -0.1, vz() * -0.01);
        if (level.isThundering() && isChanneling() && level.canSeeSky(target.blockPosition())) {
            var at = target.blockPosition();
            var bolt = new LightningBolt(level, level.nextEntityId());
            bolt.moveTo(at.x() + 0.5, at.y(), at.z() + 0.5, bolt.yRot(), bolt.xRot());
            if (owner instanceof Player op) bolt.setCause(op);
            level.strikeLightning(bolt, org.domi.furnace.server.plugin.GameEvents.LIGHTNING_TRIDENT);
            playSound("item.trident.thunder", 5.0F, 1.0F);
        } else {
            playSound("item.trident.hit", 1.0F, 1.0F);
        }
    }

    /** 집전 마법이 있는가(피뢰침 블록도 묻는다). */
    public boolean isChanneling() { return ItemTools.enchantmentLevel(tridentItem, "minecraft:channeling") > 0; }

    /** ThrownTrident.playerTouch: 소유자이거나 소유자가 없을 때만. */
    @Override
    public void playerTouch(Player player) {
        if (ownedBy(player) || getOwner() == null) super.playerTouch(player);
    }

    @Override protected float waterInertia() { return 0.99F; }

    @Override
    protected int despawnTicks(org.domi.furnace.server.config.game.GameValues g) { return g.i(org.domi.furnace.server.config.game.GameKeys.TRIDENT_DESPAWN); }

    @Override
    protected void tickDespawn() {
        if (pickup != Pickup.ALLOWED || (Byte) entityData.get(DATA_LOYALTY) <= 0) super.tickDespawn();
    }

    @Override
    protected void addAdditionalSaveData(NbtCompound tag) {
        super.addAdditionalSaveData(tag);
        tag.putCompound("Trident", ItemStackNbt.write(tridentItem));
        tag.putBoolean("DealtDamage", dealtDamage);
    }

    @Override
    protected void readAdditionalSaveData(NbtCompound tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("Trident", 10)) tridentItem = ItemStackNbt.read(tag.getCompound("Trident"));
        dealtDamage = tag.getBoolean("DealtDamage");
        entityData.set(DATA_LOYALTY, loyaltyOf(tridentItem));
    }
}
