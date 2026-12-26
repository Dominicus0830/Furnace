// 바닐라 Wolf: 길들이기(뼈 1/3), 앉기, 목걸이 색, 분노(NeutralMob), 구걸. 길들이면 체력 40.
// TODO: 젖어 털기 입자, 죽음 알림.
package org.domi.furnace.server.entity;

import org.domi.furnace.api.event.entity.EntityTargetEvent.TargetReason;
import java.util.UUID;
import org.domi.furnace.server.attribute.Attribute;
import org.domi.furnace.server.attribute.AttributeMap;
import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.entity.damage.DamageType;
import org.domi.furnace.server.entity.ai.goal.*;
import org.domi.furnace.server.item.ItemTags;
import org.domi.furnace.server.item.ItemTools;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.protocol.play.SetEntityData;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.entity.animal.Wolf")
public class Wolf extends TamableAnimal implements NeutralMob {
    /** canBeLeashed(디컴파일 y): 늑대(cgh)는 분노 중이면 못 맨다. */
    @Override
    public boolean canBeLeashed() { return !isAngry(); }


    public static final int DATA_INTERESTED_ID = EntityDataIds.Wolf_DATA_INTERESTED_ID, DATA_COLLAR_COLOR = EntityDataIds.Wolf_DATA_COLLAR_COLOR, DATA_REMAINING_ANGER_TIME = EntityDataIds.Wolf_DATA_REMAINING_ANGER_TIME;

    private boolean isWet, isShaking;
    private float shakeAnim, shakeAnimO;
    private UUID persistentAngerTarget;

    public Wolf(ChunkLevel level, int id) {
        super(EntityType.WOLF, level, id);
        setTame(false, false);
        setPathfindingMalus(org.domi.furnace.server.entity.ai.navigation.PathType.POWDER_SNOW, -1.0F);
        setPathfindingMalus(org.domi.furnace.server.entity.ai.navigation.PathType.DANGER_POWDER_SNOW, -1.0F);
    }

    @Override
    protected void createAttributes(AttributeMap map) {
        super.createAttributes(map);
        map.add(Attribute.MOVEMENT_SPEED, 0.3F).add(Attribute.MAX_HEALTH, 8.0).add(Attribute.ATTACK_DAMAGE, 4.0);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(DATA_INTERESTED_ID, SetEntityData.SERIALIZER_BOOLEAN, false);
        entityData.define(DATA_COLLAR_COLOR, SetEntityData.SERIALIZER_INT, DyeColor.RED.id());
        entityData.define(DATA_REMAINING_ANGER_TIME, SetEntityData.SERIALIZER_INT, 0);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(1, new FloatGoal(this));
        goalSelector.addGoal(1, new TamablePanicGoal(this, 1.5, "minecraft:panic_environmental_causes"));
        goalSelector.addGoal(2, new SitWhenOrderedToDoGoal(this));
        goalSelector.addGoal(3, new WolfAvoidEntityGoal(this, Llama.class, 24.0F, 1.5, 1.5));
        goalSelector.addGoal(4, new LeapAtTargetGoal(this, 0.4F));
        goalSelector.addGoal(5, new MeleeAttackGoal(this, 1.0, true));
        goalSelector.addGoal(6, new FollowOwnerGoal(this, 1.0, 10.0F, 2.0F));
        goalSelector.addGoal(7, new BreedGoal(this, 1.0));
        goalSelector.addGoal(8, new WaterAvoidingRandomStrollGoal(this, 1.0));
        goalSelector.addGoal(9, new BegGoal(this, 8.0F));
        goalSelector.addGoal(10, new LookAtPlayerGoal(this, 8.0F));
        goalSelector.addGoal(10, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new OwnerHurtByTargetGoal(this));
        targetSelector.addGoal(2, new OwnerHurtTargetGoal(this));
        targetSelector.addGoal(3, new HurtByTargetGoal(this).setAlertOthers());
        targetSelector.addGoal(4, new NearestAttackableTargetGoal(this, Player.class, 10, true, false, t -> isAngryAt(t)));
        targetSelector.addGoal(5, new NonTameRandomTargetGoal(this, Animal.class, false, t -> t instanceof Entity e && PREY.contains(e.type().name())));
        targetSelector.addGoal(6, new NonTameRandomTargetGoal(this, Turtle.class, false, Turtle.BABY_ON_LAND_SELECTOR));
        targetSelector.addGoal(7, new NearestAttackableTargetGoal(this, AbstractSkeleton.class, false));
        targetSelector.addGoal(8, new ResetUniversalAngerTargetGoal<>(this, true));
    }

    private static final java.util.Set<String> PREY = java.util.Set.of("minecraft:sheep", "minecraft:rabbit", "minecraft:fox");

    public DyeColor getCollarColor() { return DyeColor.byId((Integer) entityData.get(DATA_COLLAR_COLOR)); }

    public void setCollarColor(DyeColor c) { entityData.set(DATA_COLLAR_COLOR, c.id()); }

    public boolean isInterested() { return (Boolean) entityData.get(DATA_INTERESTED_ID); }

    /** 바닐라 Wolf.isWet: 물·비에 젖었다가 아직 털지 않았다. */
    public boolean isWet() { return isWet; }

    /** 바닐라 Wolf.getTailAngle: 화나면 1.5393804, 길들였으면 (0.55 - 잃은 체력 비율 * 0.4) * π, 아니면 π/5. */
    public float getTailAngle() {
        if (isAngry()) return 1.5393804F;
        if (isTame()) {
            float max = maxHealth();
            float lost = (max - health()) / max;
            return (0.55F - lost * 0.4F) * (float) Math.PI;
        }
        return (float) Math.PI / 5F;
    }

    public void setIsInterested(boolean v) { entityData.set(DATA_INTERESTED_ID, v); }

    @Override
    protected void applyTamingSideEffects() {
        if (isTame()) {
            attributes().get(Attribute.MAX_HEALTH).setBaseValue(40.0);
            setHealth(40.0F);
        } else {
            attributes().get(Attribute.MAX_HEALTH).setBaseValue(8.0);
        }
    }

    /** 바닐라 이름 그대로(NMS shim 이 읽는다): 먹이를 든 플레이어를 볼 때 머리 기울기. */
    private float interestedAngle, interestedAngleO;

    @Override
    public void tick() {
        super.tick();
        interestedAngleO = interestedAngle;
        if (isInterested()) interestedAngle += (1.0F - interestedAngle) * 0.4F;
        else interestedAngle += (0.0F - interestedAngle) * 0.4F;
        if (!isWet && isInWaterRainOrBubble() ) isWet = true;
        if (isWet && !isInWaterRainOrBubble() && !isShaking && !getNavigation().isInProgress() && onGround()) {
            isShaking = true;
            shakeAnim = 0.0F;
            shakeAnimO = 0.0F;
            broadcastEntityEvent((byte) 8);
        }
        if (isShaking) {
            if (shakeAnim == 0.0F) {   // cgh:191 털기 시작 틱에 소리와 ENTITY_ACTION(소리 높이는 난수 두 번)
                playSound("entity.wolf.shake", 0.4F, (random.nextFloat() - random.nextFloat()) * 0.2F + 1.0F);
                gameEvent(org.domi.furnace.server.world.gameevent.GameEvent.ENTITY_ACTION);
            }
            shakeAnimO = shakeAnim;
            shakeAnim += 0.05F;
            if (shakeAnimO >= 2.0F) {
                isWet = false;
                isShaking = false;
                shakeAnimO = 0.0F;
                shakeAnim = 0.0F;
            }
        }
        updatePersistentAnger(level.gameRule("universalAnger"));
    }

    @Override
    protected boolean hurtByBody(Damage source, float amount, Targetable attacker) {
        if (isInvulnerableTo(source)) return false;
        setOrderedToSit(false);
        return super.hurtByBody(source, amount, attacker);
    }

    @Override
    public boolean doHurtTarget(Targetable t) {
        return super.doHurtTarget(t);
    }

    @Override
    public boolean interact(Player p, int hand, ItemStack held, org.domi.furnace.server.world.Region region) {
        String name = held.isEmpty() ? "" : ItemTools.itemName(held);
        if (isTame()) {
            if (isFood(held) && health() < attributeValueF(Attribute.MAX_HEALTH)) {
                usePlayerItem(p, hand, held);
                float nutrition = ItemTools.component(held, "minecraft:food") instanceof java.util.Map<?, ?> f && f.get("nutrition") instanceof Number n ? n.floatValue() : 1.0F;
                heal(2.0F * nutrition, org.domi.furnace.api.event.entity.EntityRegainHealthEvent.RegainReason.EATING);
                return true;
            }
            boolean dye = name.endsWith("_dye") && isOwnedBy(p);
            if (!dye) {
                // 몸통 칸 늑대 갑옷(cgh.b): 장착 -> 가위로 벗기기 -> 아르마딜로 비늘 수리 -> 기본 상호작용/앉기
                if (name.equals("minecraft:wolf_armor") && isOwnedBy(p) && getItemBySlot(EquipmentSlot.BODY).isEmpty() && !isBaby()) {
                    setBodyArmorItem(held.withCount(1));
                    var inv = p.inventory();
                    inv.set(hand == 0 ? inv.heldWindowSlot() : 45, held.withCount(held.count() - 1));   // split(1): 크리에이티브도 줄어든다
                    p.swing(hand, true);   // SUCCESS
                    return true;
                }
                if (name.equals("minecraft:shears") && isOwnedBy(p) && hasArmor()
                        && (ItemTools.enchantmentLevel(getItemBySlot(EquipmentSlot.BODY), "minecraft:binding_curse") == 0 || p.hasInfiniteMaterials())) {
                    hurtHeldItem(p, hand, held, 1);
                    playSound("item.armor.unequip_wolf", 1.0F, 1.0F);
                    ItemStack body = getItemBySlot(EquipmentSlot.BODY);
                    setBodyArmorItem(ItemStack.EMPTY);
                    spawnAtLocation(body);
                    p.swing(hand, true);   // SUCCESS
                    return true;
                }
                if (name.equals("minecraft:armadillo_scute") && isInSittingPose() && hasArmor() && isOwnedBy(p)
                        && ItemTools.isDamageable(getItemBySlot(EquipmentSlot.BODY)) && ItemTools.damage(getItemBySlot(EquipmentSlot.BODY)) > 0) {
                    held = held.withCount(held.count() - 1);   // stack.shrink(1): 크리에이티브도 줄인다
                    var inv = p.inventory();
                    inv.set(hand == 0 ? inv.heldWindowSlot() : 45, held);
                    playSound("item.wolf_armor.repair", 1.0F, 1.0F);
                    ItemStack body = getItemBySlot(EquipmentSlot.BODY);
                    int repair = (int) (ItemTools.maxDamage(body) * 0.125F);
                    updateItemSlot(EquipmentSlot.BODY, ItemTools.withDamage(body, Math.max(0, ItemTools.damage(body) - repair)));
                    p.swing(hand, true);   // SUCCESS
                    return true;
                }
                boolean handled = super.interact(p, hand, held, region);
                if (!handled && isOwnedBy(p)) {
                    setOrderedToSit(!isOrderedToSit());
                    jumping = false;
                    navigation.stop();
                    setTarget(null, TargetReason.FORGOT_TARGET, true);
                    itemlessInteraction = true;   // SUCCESS_NO_ITEM_USED: 앉히기는 손에 든 것을 쓰지 않은 상호작용
                    p.swing(hand, true);   // SUCCESS
                    return true;
                }
                return handled;
            }
            String c = name.substring("minecraft:".length(), name.length() - "_dye".length());
            for (DyeColor d : DyeColor.values()) {
                if (d.key().equals(c) && d != getCollarColor()) {
                    int color = level.gameEvents().entityDye(this, p, d.id());   // Paper EntityDyeEvent
                    if (color < 0) return false;
                    setCollarColor(DyeColor.byId(color));
                    usePlayerItem(p, hand, held);
                    p.swing(hand, true);   // SUCCESS
                    return true;
                }
            }
            return super.interact(p, hand, held, region);
        } else if (name.equals("minecraft:bone") && !isAngry()) {
            usePlayerItem(p, hand, held);
            tryToTame(p);
            p.swing(hand, true);   // SUCCESS
            return true;
        }
        return super.interact(p, hand, held, region);
    }

    /** hasArmor(cgh.gA): 몸통 칸이 늑대 갑옷이다. */
    public boolean hasArmor() { return ItemTools.itemName(getItemBySlot(EquipmentSlot.BODY)).equals("minecraft:wolf_armor"); }

    /** Mob.setBodyArmorItem: 몸통 칸을 넣는다(떨굼 확률 2) — 장착 소리·equip/unequip 은 setItemSlot 의 onEquipItem 이. */
    public void setBodyArmorItem(ItemStack s) { setItemSlotAndDropWhenKilled(EquipmentSlot.BODY, s); }

    private boolean armorAbsorbs(Damage source) { return hasArmor() && !DamageType.keyHasTag(source.type(), "bypasses_wolf_armor"); }

    @Override protected String getHurtSound(Damage source) { return armorAbsorbs(source) ? "item.wolf_armor.damage" : "entity.wolf.hurt"; }

    /** Crackiness.WOLF_ARMOR.byDamage: 남은 비율(float) < 0.32 매우 금, < 0.69 금, < 0.95 약간 금, 아니면 없음. 닳는 아이템이 아니면 0. */
    static int crackiness(ItemStack s) {
        if (!ItemTools.isDamageable(s)) return 0;
        int max = ItemTools.maxDamage(s);
        float f = (float) (max - ItemTools.damage(s)) / max;
        return f < 0.32F ? 3 : f < 0.69F ? 2 : f < 0.95F ? 1 : 0;
    }

    /**
     * Paper Wolf.actuallyHurt(source, f, event): 갑옷을 입고 bypasses_wolf_armor 가 아니면 늑대는 체력 대신 갑옷이 ceil(f)(최종 피해) 만큼 닳고
     * false 를 돌려준다 — hurt 도 false 로 끝나 밀려남·소리·발전 과제가 없다(Paper). 금 단계가 바뀌면 깨지는 소리와 비늘 입자(20개).
     */
    @Override
    protected boolean actuallyHurt(Damage source, float amount) {
        if (!armorAbsorbs(source)) return super.actuallyHurt(source, amount);
        ItemStack body = getItemBySlot(EquipmentSlot.BODY);
        int before = crackiness(body);
        hurtEquipped(EquipmentSlot.BODY, (int) Math.ceil(amount));
        if (before != crackiness(getItemBySlot(EquipmentSlot.BODY))) {
            playSound("item.wolf_armor.crack", 1.0F, 1.0F);
            level.sendParticles(new org.domi.furnace.server.net.protocol.play.ParticleOptions.Item(
                    new ItemStack(org.domi.furnace.server.item.ItemContext.id("minecraft:item", "armadillo_scute"), 1)),
                    x(), y() + 1.0, z(), 20, 0.2, 0.1, 0.2, 0.1);
        }
        return false;
    }

    private void tryToTame(Player p) {
        if (random.nextInt(3) == 0 && tameAllowed(p)) {
            tame(p);
            navigation.stop();
            setTarget(null);
            setOrderedToSit(true);
            broadcastEntityEvent((byte) 7);
        } else {
            broadcastEntityEvent((byte) 6);
        }
    }

    private float attributeValueF(Attribute a) { return (float) attributeValue(a); }

    @Override public boolean isFood(ItemStack s) { return ItemTags.is(s, "minecraft:wolf_food"); }

    @Override
    public boolean canMate(Animal o) {
        if (o == this) return false;
        if (!isTame()) return false;
        if (!(o instanceof Wolf w)) return false;
        if (!w.isTame()) return false;
        return w.isInSittingPose() ? false : isInLove() && w.isInLove();
    }

    @Override
    public AgeableMob getBreedOffspring(ChunkLevel level, AgeableMob partner) {
        Wolf child = new Wolf(level, level.nextEntityId());
        if (partner instanceof Wolf) {
            if (isTame()) {
                child.setOwnerUUID(getOwnerUUID());
                child.setTame(true, true);
                child.setCollarColor(random.nextBoolean() ? getCollarColor() : ((Wolf) partner).getCollarColor());
            }
        }
        return child;
    }

    @Override
    public boolean wantsToAttack(Targetable target, Targetable owner) {
        if (target instanceof Entity e) {
            String t = e.type().name();
            if (t.equals("minecraft:creeper") || t.equals("minecraft:ghast") || t.equals("minecraft:armor_stand")) return false;
            if (e instanceof Wolf w) return !w.isTame() || w.getOwner() != owner;
        }
        // 플레이어끼리 때릴 수 없으면(주인 쪽 pvp 꺼짐·같은 팀이고 아군 피해 꺼짐) 주인의 적이 플레이어라도 공격하지 않는다
        if (target instanceof Player tp && owner instanceof Player op && !op.canHarmPlayer(tp, level.pvp())) return false;
        if (target instanceof AbstractHorse h && h.isTamed()) return false;
        return !(target instanceof TamableAnimal ta && ta.isTame());
    }

    @Override public boolean canAttackTarget(Targetable t) { return canAttackType(t); }

    @Override public int getRemainingPersistentAngerTime() { return (Integer) entityData.get(DATA_REMAINING_ANGER_TIME); }

    @Override public void setRemainingPersistentAngerTime(int t) { entityData.set(DATA_REMAINING_ANGER_TIME, t); }

    @Override public UUID getPersistentAngerTarget() { return persistentAngerTarget; }

    @Override public void setPersistentAngerTarget(UUID u) { persistentAngerTarget = u; }

    /** 바닐라 PERSISTENT_ANGER_TIME = TimeUtil.rangeOfSeconds(20, 39) — 초가 아니라 틱 400~780. */
    private static final org.domi.furnace.server.entity.ai.behavior.UniformInt PERSISTENT_ANGER_TIME = org.domi.furnace.server.entity.ai.behavior.UniformInt.of(400, 780);

    @Override public void startPersistentAngerTimer() { setRemainingPersistentAngerTime(PERSISTENT_ANGER_TIME.sample(random)); }

    @Override protected float getSoundVolume() { return 0.4F; }

    @Override
    public String getAmbientSound() {
        if (isAngry()) return "entity.wolf.growl";
        if (random.nextInt(3) == 0) return isTame() && health() < 20.0F ? "entity.wolf.whine" : "entity.wolf.pant";
        return "entity.wolf.ambient";
    }


    @Override protected String getDeathSound() { return "entity.wolf.death"; }

    @Override
    protected void addAdditionalSaveData(NbtCompound tag) {
        super.addAdditionalSaveData(tag);
        tag.putByte("CollarColor", (byte) getCollarColor().id());
        addPersistentAngerSaveData(tag);
    }

    @Override
    protected void readAdditionalSaveData(NbtCompound tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("CollarColor")) setCollarColor(DyeColor.byId(tag.getByte("CollarColor")));
        readPersistentAngerSaveData(tag);
    }

    /** 무리 크기(Mob.getMaxSpawnClusterSize)는 자연 스폰 때 쓴다. */
    public int maxSpawnClusterSize() { return 8; }
    @Override public int getMaxSpawnClusterSize() { return 8; }

    /** 바닐라 Wolf.WolfAvoidEntityGoal: 길들지 않은 늑대는 힘(1~5)이 난수(0~4) 이상인 라마를 피하고, 피하는 동안 대상을 버린다. */
    final class WolfAvoidEntityGoal extends AvoidEntityGoal {
        WolfAvoidEntityGoal(Wolf wolf, Class<? extends Targetable> cls, float dist, double walk, double sprint) { super(wolf, cls, dist, walk, sprint); }

        @Override
        public boolean canUse() {
            return super.canUse() && toAvoid instanceof Llama llama ? !isTame() && avoidLlama(llama) : false;
        }

        private boolean avoidLlama(Llama llama) { return llama.getStrength() >= random.nextInt(5); }

        @Override
        public void start() {
            setTarget(null);
            super.start();
        }

        @Override
        public void tick() {
            setTarget(null);
            super.tick();
        }
    }

    /** Wolf.playStepSound: wolf.step 크기 0.15(블록 소리를 쓰지 않는다). */
    @Override
    protected void playStepSound(org.domi.furnace.server.block.Pos pos, int state) { playSound("minecraft:entity.wolf.step", 0.15F, 1.0F); }
}
