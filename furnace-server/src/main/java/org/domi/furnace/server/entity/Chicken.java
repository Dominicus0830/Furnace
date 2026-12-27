// 바닐라 Chicken: 알을 낳고(6000~11999틱), 느리게 떨어지고, 씨앗을 좋아한다. 닭 기수면 알을 낳지 않고 멀어지면 사라지며 태운 것의 몸 방향을 맞춘다.
package org.domi.furnace.server.entity;

import org.domi.furnace.server.attribute.Attribute;
import org.domi.furnace.server.attribute.AttributeMap;
import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.entity.ai.goal.*;
import org.domi.furnace.server.entity.ai.navigation.PathType;
import org.domi.furnace.server.net.io.nbt.NbtCompound;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.entity.animal.Chicken")
public class Chicken extends Animal {
    private boolean chickenJockey;
    private int eggTime = random.nextInt(6000) + 6000;

    public Chicken(ChunkLevel level, int id) {
        super(EntityType.CHICKEN, level, id);
        setPathfindingMalus(PathType.WATER, 0.0F);
    }

    @Override
    protected void createAttributes(AttributeMap map) {
        super.createAttributes(map);
        map.add(Attribute.MAX_HEALTH, 4.0).add(Attribute.MOVEMENT_SPEED, 0.25);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new PanicGoal(this, 1.4));
        goalSelector.addGoal(2, new BreedGoal(this, 1.0));
        goalSelector.addGoal(3, new TemptGoal(this, 1.0, s -> MobItems.is(s, "minecraft:wheat_seeds", "minecraft:melon_seeds", "minecraft:pumpkin_seeds", "minecraft:beetroot_seeds", "minecraft:torchflower_seeds", "minecraft:pitcher_pod"), false));
        goalSelector.addGoal(4, new FollowParentGoal(this, 1.1));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 1.0));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, 6.0F));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
    }

    /** 날갯짓 상태(바닐라 이름 그대로). flapSpeed 는 다음 날갯짓까지의 거리(nextFlap)를 정한다. */
    private float flap, flapSpeed, oFlapSpeed, oFlap, flapping = 1.0F, nextFlap = 1.0F;

    @Override
    protected boolean isFlapping() { return flyDist > nextFlap; }

    @Override
    protected void onFlap() {
        nextFlap = flyDist + flapSpeed / 2.0F;
    }

    @Override
    protected void aiStep() {
        super.aiStep();
        oFlap = flap;
        oFlapSpeed = flapSpeed;
        flapSpeed = Math.clamp(flapSpeed + (onGround() ? -1.0F : 4.0F) * 0.3F, 0.0F, 1.0F);
        if (!onGround() && flapping < 1.0F) flapping = 1.0F;
        flapping *= 0.9F;
        if (!onGround() && vy() < 0.0) setDeltaMovement(vx(), vy() * 0.6, vz());
        flap += flapping * 2.0F;
        if (isAlive() && !isBaby() && !chickenJockey && --eggTime <= 0) {
            playSound("entity.chicken.egg", 1.0F, (random.nextFloat() - random.nextFloat()) * 0.2F + 1.0F);
            spawnAtLocation(new ItemStack(org.domi.furnace.server.item.ItemContext.id("minecraft:item", "egg"), 1));
            gameEvent(org.domi.furnace.server.world.gameevent.GameEvent.ENTITY_PLACE);   // cfj:61
            eggTime = random.nextInt(6000) + 6000;
        }
    }

    public int eggTime() { return eggTime; }

    public void setEggTime(int t) { eggTime = t; }

    public boolean isChickenJockey() { return chickenJockey; }

    public void setChickenJockey(boolean v) { chickenJockey = v; }

    /** Chicken.removeWhenFarAway: 기수를 태운 닭만 멀어지면 사라진다. */
    @Override
    public boolean removeWhenFarAway(double distSqr) { return chickenJockey; }

    /** Chicken.positionRider: 몸 가운데 높이에서 0.1 뒤, 승객의 몸을 내 몸 방향으로. */
    @Override
    protected void placeRider(Rider r) {
        float sin = org.domi.furnace.server.entity.ai.control.Mth.sin(yBodyRot * (float) (Math.PI / 180.0));
        float cos = org.domi.furnace.server.entity.ai.control.Mth.cos(yBodyRot * (float) (Math.PI / 180.0));
        r.setRidingPos(x() + 0.1F * sin, getY(0.5) + r.getMyRidingOffset() + 0.0, z() - 0.1F * cos);
        if (r instanceof LivingEntity le) le.yBodyRot = yBodyRot;
    }

    @Override
    public boolean isFood(ItemStack s) { return MobItems.is(s, "minecraft:wheat_seeds", "minecraft:melon_seeds", "minecraft:pumpkin_seeds", "minecraft:beetroot_seeds", "minecraft:torchflower_seeds", "minecraft:pitcher_pod"); }

    @Override
    public AgeableMob getBreedOffspring(ChunkLevel level, AgeableMob partner) { return new Chicken(level, level.nextEntityId()); }

    @Override
    protected int getExperienceReward() { return chickenJockey ? 10 : super.getExperienceReward(); }

    @Override public String getAmbientSound() { return "entity.chicken.ambient"; }

    @Override protected String getHurtSound(Damage source) { return "entity.chicken.hurt"; }

    @Override protected String getDeathSound() { return "entity.chicken.death"; }

    @Override
    protected void addAdditionalSaveData(NbtCompound tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("IsChickenJockey", chickenJockey);
        tag.putInt("EggLayTime", eggTime);
    }

    @Override
    protected void readAdditionalSaveData(NbtCompound tag) {
        super.readAdditionalSaveData(tag);
        chickenJockey = tag.getBoolean("IsChickenJockey");
        if (tag.contains("EggLayTime")) eggTime = tag.getInt("EggLayTime");
    }

    /** Chicken.playStepSound: chicken.step 크기 0.15(블록 소리를 쓰지 않는다). */
    @Override
    protected void playStepSound(org.domi.furnace.server.block.Pos pos, int state) { playSound("minecraft:entity.chicken.step", 0.15F, 1.0F); }

    /** getStandingEyeHeight(1.20.1). */
    @Override
    protected float getStandingEyeHeight(int pose, EntityDimensions d) { return isBaby() ? d.height() * 0.85F : d.height() * 0.92F; }
}
