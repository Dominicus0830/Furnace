// 바닐라 Pig: 당근·감자·사탕무를 좋아하고 안장을 얹고 탈 수 있다. 당근 낚싯대를 들면 조종(가속 ItemBasedSteering). 클라이언트가 움직임을 정하고 서버는 move_vehicle 로 받는다.
package org.domi.furnace.server.entity;

import org.domi.furnace.server.attribute.Attribute;
import org.domi.furnace.server.attribute.AttributeMap;
import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.entity.ai.goal.*;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.item.ItemTags;
import org.domi.furnace.server.item.ItemTools;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.protocol.play.SetEntityData;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.entity.animal.Pig")
public class Pig extends Animal implements ImplicitComponents {
    public static final int DATA_BOOST_TIME = EntityDataIds.Pig_DATA_BOOST_TIME, DATA_VARIANT_ID = EntityDataIds.Pig_DATA_VARIANT_ID;

    public Pig(ChunkLevel level, int id) { super(EntityType.PIG, level, id); }

    @Override
    protected void createAttributes(AttributeMap map) {
        super.createAttributes(map);
        map.add(Attribute.MAX_HEALTH, 10.0).add(Attribute.MOVEMENT_SPEED, 0.25);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(DATA_BOOST_TIME, SetEntityData.SERIALIZER_INT, 0);
        entityData.define(DATA_VARIANT_ID, SetEntityData.SERIALIZER_PIG_VARIANT, SpawnVariants.defaultIndex(SpawnVariants.PIG, "minecraft:temperate"));
    }

    public int variant() { return (Integer) entityData.get(DATA_VARIANT_ID); }

    public void setVariant(int v) { entityData.set(DATA_VARIANT_ID, v); }

    @Override
    public GroupData finalizeSpawn(org.domi.furnace.server.block.RandomSource r, DifficultyInstance difficulty, GroupData data) {
        int v = SpawnVariants.select(level, SpawnVariants.PIG, blockPosition(), r);
        if (v >= 0) setVariant(v);
        return super.finalizeSpawn(r, difficulty, data);
    }

    @Override
    public Object componentValue(String id) {
        return switch (id) {
            case "minecraft:pig/variant" -> SpawnVariants.idAt(SpawnVariants.PIG, variant(), "minecraft:temperate");
            default -> null;
        };
    }

    @Override
    public void applyImplicitComponents(java.util.function.Function<String, Object> components) {
        int v = SpawnVariants.componentIndex(SpawnVariants.PIG, components.apply("minecraft:pig/variant"));
        if (v >= 0) setVariant(v);
    }

    @Override
    protected void addAdditionalSaveData(NbtCompound tag) {
        super.addAdditionalSaveData(tag);
        tag.putString("variant", SpawnVariants.idAt(SpawnVariants.PIG, variant(), "minecraft:temperate"));
    }

    @Override
    protected void readAdditionalSaveData(NbtCompound tag) {
        super.readAdditionalSaveData(tag);
        if (tag.tags().get("variant") instanceof String s) {
            int i = SpawnVariants.indexOf(SpawnVariants.PIG, s);
            if (i >= 0) setVariant(i);
        }
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new PanicGoal(this, 1.25));
        goalSelector.addGoal(3, new BreedGoal(this, 1.0));
        goalSelector.addGoal(4, new TemptGoal(this, 1.2, s -> ItemTools.itemName(s).equals("minecraft:carrot_on_a_stick"), false));
        goalSelector.addGoal(4, new TemptGoal(this, 1.2, s -> ItemTags.is(s, "minecraft:pig_food"), false));
        goalSelector.addGoal(5, new FollowParentGoal(this, 1.1));
        goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 1.0));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, 6.0F));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
    }

    @Override
    public boolean isFood(ItemStack s) { return ItemTags.is(s, "minecraft:pig_food"); }

    @Override
    public void thunderHit(org.domi.furnace.server.block.ChunkLevel level, LightningBolt bolt) {
        if (level.difficulty() != 0) {
            ZombifiedPiglin piglin = new ZombifiedPiglin(level, level.nextEntityId());
            if (getItemBySlot(EquipmentSlot.MAINHAND).isEmpty()) {
                piglin.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(org.domi.furnace.server.item.ItemContext.id("minecraft:item", "minecraft:golden_sword"), 1));
            }
            piglin.persistenceRequired = true;
            piglin.setCanPickUpLoot(canPickUpLoot());   // ConversionParams.preserveCanPickUpLoot
            piglin.setDeltaMovement(vx(), vy(), vz());
            // Paper PigZapEvent. 뒤의 EntityTransformEvent 는 Furnace 플러그인 몫이다(convertTo 가 부른다)
            if (!level.gameEvents().entityZap(this, bolt, piglin)) return;
            convertTo(piglin, false, "LIGHTNING");
        } else {
            super.thunderHit(level, bolt);
        }
    }

    private final ItemBasedSteering steering = new ItemBasedSteering(entityData, DATA_BOOST_TIME);

    public ItemBasedSteering steering() { return steering; }

    @Override
    public boolean canUseSlot(EquipmentSlot slot) { return slot != EquipmentSlot.SADDLE ? super.canUseSlot(slot) : isAlive() && !isBaby(); }

    @Override
    protected boolean canDispenserEquipIntoSlot(EquipmentSlot slot) { return slot == EquipmentSlot.SADDLE || super.canDispenserEquipIntoSlot(slot); }

    @Override
    protected String getEquipSound(EquipmentSlot slot, ItemStack stack, org.domi.furnace.server.item.Equippable equip) {
        return slot == EquipmentSlot.SADDLE ? "minecraft:entity.pig.saddle" : super.getEquipSound(slot, stack, equip);
    }

    /** 소유권 전제: 호출은 탄 플레이어의 스레드이고, 탄 돼지와 플레이어는 같은 region 이다(가정: 탑승 중 region 이 갈리지 않는다). */
    /** Pig.boost: ItemBasedSteering.boost(엔티티 난수). */
    public boolean boost() { return steering.boost(random); }

    /** Pig.getControllingPassenger: 안장이 있고 첫 승객이 당근 낚싯대를 들고 있는 플레이어면 그 플레이어, 아니면 Mob 기본. */
    @Override
    public Rider getControllingPassenger() {
        if (isSaddled() && firstPassenger() instanceof Player p && ItemBasedSteering.isHolding(p, "minecraft:carrot_on_a_stick")) return p;
        return super.getControllingPassenger();
    }

    /** Pig.tickRidden: 탄 플레이어의 방향(pitch 는 절반)을 따르고 가속 시간을 진행한다. */
    @Override
    protected void tickRidden(Player p) {
        super.tickRidden(p);
        setYRot(p.yaw());
        setXRot(p.pitch() * 0.5F);
        yHeadRot = yBodyRot = yRot();
        yRotO = yRot();
        steering.tickBoost();
    }

    @Override
    public boolean interact(Player p, int hand, ItemStack held, org.domi.furnace.server.world.Region region) {
        // Pig.mobInteract(cfv:85): 먹이가 아니고 안장이 있고 승객이 없고 웅크리지 않았으면 탄다
        if (!isFood(held) && isSaddled() && !isVehicle() && !p.sneaking()) {
            p.startRiding(this, false);
            return true;
        }
        if (super.interact(p, hand, held, region)) return true;
        return isEquippableInSlot(held, EquipmentSlot.SADDLE) && equipOnInteract(p, hand, held);
    }

    @Override
    public AgeableMob getBreedOffspring(ChunkLevel level, AgeableMob partner) {
        Pig child = new Pig(level, level.nextEntityId());
        if (partner instanceof Pig p) child.setVariant(random.nextBoolean() ? variant() : p.variant());
        return child;
    }

    @Override public String getAmbientSound() { return "entity.pig.ambient"; }

    @Override protected String getHurtSound(Damage source) { return "entity.pig.hurt"; }

    @Override protected String getDeathSound() { return "entity.pig.death"; }

    /** Pig.playStepSound: pig.step 크기 0.15(블록 소리를 쓰지 않는다). */
    @Override
    protected void playStepSound(org.domi.furnace.server.block.Pos pos, int state) { playSound("minecraft:entity.pig.step", 0.15F, 1.0F); }

    /** Pig.getDismountLocationForPassenger: 보는 방향 둘레 여덟 칸에서 바닥이 맞고 몸이 끼지 않는 곳, 없으면 몸통 꼭대기. */
    @Override
    public Vec3 getDismountLocationForPassenger(Rider r) {
        int[][] offsets = AbstractMinecart.offsetsForDirection(org.domi.furnace.server.block.Dir.fromYRot(yRot()));
        org.domi.furnace.server.block.Pos pos = blockPosition();
        for (float[] body : DismountHelper.dismountBounds(r)) {
            double hw = body[0] / 2.0F;
            for (int[] off : offsets) {
                org.domi.furnace.server.block.Pos m = new org.domi.furnace.server.block.Pos(pos.x() + off[0], pos.y(), pos.z() + off[1]);
                double h = DismountHelper.blockFloorHeight(level, m);
                if (!DismountHelper.isBlockFloorValid(h)) continue;
                Vec3 at = new Vec3(m.x() + 0.5, m.y() + h, m.z() + 0.5);
                if (DismountHelper.canDismountTo(level, r, new AABB(at.x() - hw, at.y(), at.z() - hw, at.x() + hw, at.y() + body[1], at.z() + hw))) return at;
            }
        }
        return super.getDismountLocationForPassenger(r);
    }
}
