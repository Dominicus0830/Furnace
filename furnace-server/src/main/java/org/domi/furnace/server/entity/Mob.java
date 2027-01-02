// 바닐라 Mob: 몹 플래그(NoAI·왼손잡이·공격 중)와 영속(PersistenceRequired). AI·길찾기는 아직 없다.
package org.domi.furnace.server.entity;

import org.domi.furnace.server.config.game.GameKeys;
import org.domi.furnace.server.config.game.GameValues;
import org.domi.furnace.api.event.entity.UnleashReason;
import org.domi.furnace.api.event.entity.EntityTargetEvent.TargetReason;
import org.domi.furnace.server.item.ItemTools;
import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.attribute.Attribute;
import org.domi.furnace.server.entity.ai.GoalSelector;
import org.domi.furnace.server.entity.ai.control.BodyRotationControl;
import org.domi.furnace.server.entity.ai.control.JumpControl;
import org.domi.furnace.server.entity.ai.control.LookControl;
import org.domi.furnace.server.entity.ai.control.MoveControl;
import org.domi.furnace.server.entity.ai.navigation.GroundPathNavigation;
import org.domi.furnace.server.entity.ai.navigation.PathNavigation;
import org.domi.furnace.server.entity.ai.navigation.PathType;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.protocol.play.SetEntityData;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.entity.Mob")
public abstract class Mob extends LivingEntity implements Leashable {

    /** Mob.DATA_MOB_FLAGS_ID = 15: 1 NoAI, 2 왼손잡이, 4 공격 중. */
    public static final int DATA_MOB_FLAGS = EntityDataIds.Mob_DATA_MOB_FLAGS_ID;

    protected boolean persistenceRequired;
    /** xpReward: 종류별 기본 경험치(적대 몹 5, 동물은 별도 규칙, 주민 0). */
    protected int xpReward;
    protected final GoalSelector goalSelector = new GoalSelector();
    /** 호환 계층 몹 목표 조작 기록의 ref → 서버 목표·감싼 목표(몹 목표 설계 M3). 월드에 넣기 전 재생에만 쓰고, 넣은 뒤 비운다. 주인 스레드(또는 샌드박스 잠금)만. */
    public java.util.Map<Object, Object> compatGoalRefs;
    protected final GoalSelector targetSelector = new GoalSelector();
    protected LookControl lookControl;
    protected MoveControl moveControl;
    protected JumpControl jumpControl;
    protected BodyRotationControl bodyRotationControl;
    protected PathNavigation navigation;
    /** 브레인을 쓰는 몹이 생성자에서 채운다. 없으면 null. */
    protected org.domi.furnace.server.entity.ai.brain.Brain<? extends Mob> brain;
    private final java.util.EnumMap<PathType, Float> pathfindingMalus = new java.util.EnumMap<>(PathType.class);

    protected Mob(EntityType type, ChunkLevel level, int id) {
        super(type, level, id);
        lookControl = new LookControl(this);
        moveControl = new MoveControl(this);
        jumpControl = new JumpControl(this);
        bodyRotationControl = new BodyRotationControl(this);
        navigation = createNavigation(level);
        registerGoals();
    }

    /** 종류별 목표 등록(vanilla registerGoals). 하위 클래스 필드는 아직 초기화 전이므로 쓰지 말 것. */
    protected void registerGoals() {}

    @Override
    protected void createAttributes(org.domi.furnace.server.attribute.AttributeMap map) {   // Mob.createMobAttributes
        super.createAttributes(map);
        map.add(Attribute.FOLLOW_RANGE, 16.0);
    }

    /** 다른 region 으로 넘어가면(adoptEntity) 길찾기도 새 레벨을 보게 한다 — 생성 때 레벨에 묶여 있으면 옛 region 청크를 읽는다. */
    @Override
    public void setLevel(ChunkLevel level) {
        super.setLevel(level);
        if (navigation != null) navigation.setLevel(level);
    }

    protected PathNavigation createNavigation(ChunkLevel level) { return new GroundPathNavigation(this, level); }

    /** getNavigation: 내가 조종하는 탈것이 몹이면 그 탈것의 길찾기. */
    /** 바닐라 {@code Mob.navigation} 필드 그대로(탄 탈것 것이 아니라 이 몹의 것 — 호환 필드 리다이렉트). */
    public PathNavigation navigationField() { return navigation; }

    /** 몹이 따로 쥔 길찾기(익사체의 물·땅)의 필드 이름들. 없으면 빈 목록. */
    public java.util.List<String> heldNavigations() { return java.util.List.of(); }

    /** {@link #heldNavigations} 의 길찾기 하나. */
    public PathNavigation heldNavigation(String field) { throw new IllegalArgumentException(type().name() + " holds no navigation " + field); }

    /** 바닐라 {@code navigation} 대입: 몹이 쥔 길찾기 하나로 바꾼다. */
    public void useNavigation(String field) { switchNavigation(heldNavigation(field)); }

    /** 쓰는 길찾기를 바꾼다. */
    protected final void switchNavigation(PathNavigation to) {
        navigation = to;
        pathChanged();
    }

    /** 이 몹 길찾기의 길이 바뀌었거나 다시 찾기 대상이 됐다 — 저장소가 모아 둔 범위({@link PathNavigation#recomputeReach})를 버리게 한다. */
    public final void pathChanged() {
        if (store != null) store.pathsChanged();
    }

    public PathNavigation getNavigation() { return getControlledVehicle() instanceof Mob m ? m.getNavigation() : navigation; }

    /** Mob.getControllingPassenger: AI 가 있고 첫 승객이 조종할 수 있는 몹이면 그 몹. */
    @Override
    public Rider getControllingPassenger() {
        Rider r = firstPassenger();
        return !isNoAi() && r instanceof Mob m && m.canControlVehicle() ? m : null;
    }

    /** updateControlFlags: 몹이 나를 조종하면 이동·시선·점프 목표를 끈다(보트 안이면 점프도). */
    protected void updateControlFlags() {
        boolean noController = !(getControllingPassenger() instanceof Mob);
        boolean notInBoat = !(vehicle() instanceof Boat);
        goalSelector.setControlFlag(org.domi.furnace.server.entity.ai.Goal.Flag.MOVE, noController);
        goalSelector.setControlFlag(org.domi.furnace.server.entity.ai.Goal.Flag.JUMP, noController && notInBoat);
        goalSelector.setControlFlag(org.domi.furnace.server.entity.ai.Goal.Flag.LOOK, noController);
    }

    public org.domi.furnace.server.entity.ai.brain.Brain<? extends Mob> getBrain() { return brain; }

    /** Mob.onPathfindingStart / onPathfindingDone: 길찾기 앞뒤 훅(꿀벌 등이 비용을 바꾼다). */
    public void onPathfindingStart() {}

    public void onPathfindingDone() {}

    /** getPathfindingMalus: 내가 조종하는 탈것이 몹이고 승객에게 비용을 물려주면(스트라이더) 그 탈것의 비용표를 쓴다. */
    public float getPathfindingMalus(PathType type) {
        Mob owner = getControlledVehicle() instanceof Mob m && m.shouldPassengersInheritMalus() ? m : this;
        Float f = owner.pathfindingMalus.get(type);
        return f == null ? type.malus() : f;
    }

    /** shouldPassengersInheritMalus: 기본 거짓(스트라이더만 참). */
    public boolean shouldPassengersInheritMalus() { return false; }

    public void setPathfindingMalus(PathType type, float malus) { pathfindingMalus.put(type, malus); }

    /** 플러그인 칸 판정 훅(없으면 null — 바닐라 그대로). */
    private org.domi.furnace.server.entity.ai.navigation.PathTypeHook pathTypeHook;

    public org.domi.furnace.server.entity.ai.navigation.PathTypeHook pathTypeHook() { return pathTypeHook; }

    public void setPathTypeHook(org.domi.furnace.server.entity.ai.navigation.PathTypeHook hook) { pathTypeHook = hook; }

    /** 서 있는 칸으로 칠 수 있는 유체인가(canStandOnFluid) — 기본 아니오. */
    public boolean canStandOnFluid(int fluid) { return false; }

    // ------------------------------------------------------------------ 장비

    public static final float DEFAULT_EQUIPMENT_DROP_CHANCE = 0.085F;
    /** DropChances.PRESERVE_ITEM_DROP_CHANCE: 반드시 그대로 떨구는 확률. */
    public static final float GUARANTEED_DROP_CHANCE = 2.0F;
    private static final EquipmentSlot[] SLOTS = EquipmentSlot.values();
    /** 바닐라 EntityEquipment·DropChances: 칸 순번마다 아이템과 드롭 확률. */
    private final ItemStack[] equipment = new ItemStack[SLOTS.length];
    private final float[] dropChances = new float[SLOTS.length];

    {
        java.util.Arrays.fill(equipment, ItemStack.EMPTY);
        java.util.Arrays.fill(dropChances, DEFAULT_EQUIPMENT_DROP_CHANCE);
    }

    private boolean canPickUpLoot;

    @Override
    public ItemStack getItemBySlot(EquipmentSlot slot) { return equipment[slot.ordinal()]; }

    /** Mob.setItemSlot: 칸을 바꾸고 onEquipItem(old, new). */
    @Override
    public void setItemSlot(EquipmentSlot slot, ItemStack stack) {
        onEquipItem(slot, storeItemSlot(slot, stack), stack);
    }

    /** 제자리 수정(LivingEntity.updateItemSlot) — 장착 소리·게임 이벤트 없이 칸만 바꾼다. */
    @Override
    public void updateItemSlot(EquipmentSlot slot, ItemStack stack) { storeItemSlot(slot, stack); }

    private ItemStack storeItemSlot(EquipmentSlot slot, ItemStack stack) {
        ItemStack old = equipment[slot.ordinal()];
        equipment[slot.ordinal()] = stack;
        return old;
    }

    public float getEquipmentDropChance(EquipmentSlot slot) { return dropChances[slot.ordinal()]; }

    /** DropChances.withEquipmentChance: 음수는 거절한다. */
    public void setDropChance(EquipmentSlot slot, float chance) {
        if (chance < 0.0F) throw new IllegalArgumentException("Tried to set invalid equipment chance " + chance + " for " + slot);
        dropChances[slot.ordinal()] = chance;
    }

    /** Mob.isSaddled: 안장 칸에 그 칸용 아이템이 있다. */
    public boolean isSaddled() { return hasValidEquippableItemForSlot(EquipmentSlot.SADDLE); }

    /** DropChances.withGuaranteedDrop: 죽으면 그대로 떨군다. */
    public void setGuaranteedDrop(EquipmentSlot slot) { setDropChance(slot, GUARANTEED_DROP_CHANCE); }

    /**
     * ItemStack.interactLivingEntity 의 Equippable.equipOnTarget: 우클릭으로 입히는 장비(안장·하네스)를 하나 써서(크리에이티브여도 줄어든다) 이 몹에 얹는다.
     * 얹었으면 죽을 때 반드시 떨구게 한다. 아니면 거짓.
     */
    public boolean equipOnInteract(Player p, int hand, ItemStack held) {
        var eq = org.domi.furnace.server.item.Equippable.of(held);
        if (eq == null || !eq.equipOnInteract() || !isEquippableInSlot(held, eq.slot()) || !getItemBySlot(eq.slot()).isEmpty() || !isAlive()) return false;
        setItemSlot(eq.slot(), held.withCount(1));
        setGuaranteedDrop(eq.slot());
        var inv = p.inventory();
        inv.update(hand == 0 ? inv.heldWindowSlot() : 45, held, held.withCount(held.count() - 1));
        return true;
    }

    /** Mob.canShearEquipment: 누가 타고 있으면 못 벗긴다(늑대는 주인만). */
    protected boolean canShearEquipment(Player p) { return !isVehicle(); }

    /**
     * Entity.attemptToShearEquipment: 가위로 우클릭하면 can_be_sheared 장비 하나를 벗겨 떨군다(귀속 저주는 크리에이티브만).
     * 벗겼으면 참 — 부르는 쪽은 mobInteract 를 건너뛴다.
     */
    public boolean shearEquipment(Player p, int hand, ItemStack held) {
        if (held.isEmpty() || !org.domi.furnace.server.item.ItemTools.itemName(held).equals("minecraft:shears")
                || !isAlive() || p.sneaking() || !canShearEquipment(p)) return false;
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            ItemStack worn = getItemBySlot(slot);
            var eq = worn.isEmpty() ? null : org.domi.furnace.server.item.Equippable.of(worn);
            if (eq == null || !eq.canBeSheared()) continue;
            if (org.domi.furnace.server.item.ItemTools.enchantmentLevel(worn, "minecraft:binding_curse") > 0 && !p.vitals().isCreative()) continue;
            hurtHeldItem(p, hand, held, 1);
            setItemSlot(slot, ItemStack.EMPTY);
            setGuaranteedDrop(slot);   // setItemSlotAndDropWhenKilled
            gameEvent(org.domi.furnace.server.world.gameevent.GameEvent.SHEAR, p);
            if (!isSilent()) level.playSound(null, x(), y(), z(), eq.shearingSound(), soundSource(), 1.0F, 1.0F);
            var at = EntityAttachments.passenger(type(), 0, 0.0F, bbHeight(), dimensionScale());
            spawnAtLocation(worn, (float) at.y());
            var item = org.domi.furnace.server.ServerCore.lootStackOf(worn);
            var ent = KillCredit.lootOf(this);
            p.triggerAdvancement(a -> a.triggerItemEntity("minecraft:player_sheared_equipment", item, ent));
            return true;
        }
        return false;
    }

    /** Bukkit Steerable.setSaddle(CraftPig·CraftStrider): 안장 칸에 안장을 넣거나 비운다. */
    public void setSaddled(boolean v) { setItemSlot(EquipmentSlot.SADDLE, v ? new ItemStack(org.domi.furnace.server.item.ItemContext.id("minecraft:item", "minecraft:saddle"), 1) : ItemStack.EMPTY); }

    public boolean isWearingBodyArmor() { return hasValidEquippableItemForSlot(EquipmentSlot.BODY); }

    private boolean hasValidEquippableItemForSlot(EquipmentSlot slot) {
        ItemStack s = getItemBySlot(slot);
        return !s.isEmpty() && isEquippableInSlot(s, slot);
    }

    @Override
    public boolean canPickUpLoot() { return canPickUpLoot; }

    @Override
    protected boolean canDispenserEquipIntoSlot(EquipmentSlot slot) { return canPickUpLoot(); }

    public void setCanPickUpLoot(boolean v) { canPickUpLoot = v; }

    /**
     * Mob.dropCustomDeathLoot → 장비 드롭: 칸마다 드롭 확률(0 이면 안 떨굼, 1 초과면 반드시)로, 플레이어가 잡았거나 확률이 1 초과일 때 떨군다.
     * 닳는 아이템은 내구도가 무작위로 더 닳는다. TODO(약탈 인챈트로 확률 보정, 장비 떨굼 방지 인챈트).
     */
    @Override
    protected void dropCustomDeathLoot(Damage source, boolean byPlayer) {
        super.dropCustomDeathLoot(source, byPlayer);
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            ItemStack stack = getItemBySlot(slot);
            float chance = getEquipmentDropChance(slot);
            if (chance == 0.0F) continue;
            boolean preserve = chance > 1.0F;
            if (!stack.isEmpty() && (byPlayer || preserve) && random.nextFloat() < chance) {
                if (!preserve && org.domi.furnace.server.item.ItemTools.isDamageable(stack)) {
                    int max = org.domi.furnace.server.item.ItemTools.maxDamage(stack);
                    stack = org.domi.furnace.server.item.ItemTools.withDamage(stack, max - random.nextInt(1 + random.nextInt(Math.max(max - 3, 1))));
                }
                spawnAtLocation(stack);
                afterDeathDrop(() -> setItemSlot(slot, ItemStack.EMPTY));   // 사망 이벤트가 취소되면 장비는 그대로(Paper)
            }
        }
    }

    /** Mob.getExperienceReward: xpReward 가 있으면 장비(드롭 확률 1 이하)마다 1+nextInt(3) 추가(칸 번호 순, 안장 칸은 뺌). */
    @Override
    protected int getExperienceReward() {
        if (xpReward > 0) {
            int i = xpReward;
            for (EquipmentSlot slot : SLOTS) {
                if (slot.canIncreaseExperience() && !getItemBySlot(slot).isEmpty() && getEquipmentDropChance(slot) <= 1.0F) i += 1 + random.nextInt(3);
            }
            return i;
        }
        return xpReward;
    }

    // ------------------------------------------------------------------ 생성(finalizeSpawn)

    private static final String RANDOM_SPAWN_BONUS_ID = "minecraft:random_spawn_bonus";

    /** Mob.mobInteract: 플레이어가 우클릭했을 때. 처리했으면 true. */
    public boolean interact(Player p, int hand, ItemStack held, org.domi.furnace.server.world.Region region) { return false; }

    /** 마지막으로 처리한 우클릭이 손에 든 것을 쓰지 않았는가(InteractionResult.Success.withoutItem). 소유 region 스레드 전용. */
    protected boolean itemlessInteraction;

    /** {@link #itemlessInteraction} 을 읽고 지운다 — player_interacted_with_entity 에 빈 아이템을 넘길지. */
    public boolean takeItemlessInteraction() {
        boolean r = itemlessInteraction;
        itemlessInteraction = false;
        return r;
    }

    /** stack.hurtAndBreak(amount, player, hand): 손에 든 도구의 내구도를 깎는다(다 닳으면 부서진다). */
    protected void hurtHeldItem(Player p, int hand, ItemStack held, int amount) {
        var inv = p.inventory();
        int ws = hand == 0 ? inv.heldWindowSlot() : 45;
        var actor = new org.domi.furnace.server.block.PlayerActor(p, hand == 0 ? held : ItemStack.EMPTY, hand == 1 ? held : ItemStack.EMPTY, 0);
        org.domi.furnace.server.block.BlockBreaking.hurtAndBreak(level, actor, hand, held, amount);
        if (actor.handChanged(hand)) inv.update(ws, held, actor.itemInHand(hand));
    }

    /** stack.hurtAndBreak(amount, mob, slot): 몹이 든 도구의 내구도를 깎는다(내구성은 레벨 난수, 다 닳으면 하나 줄고 부서짐). */
    protected void hurtEquipped(EquipmentSlot slot, int amount) {
        ItemStack stack = getItemBySlot(slot);
        if (!ItemTools.isDamageable(stack)) return;
        if (amount > 0) {
            int unbreaking = ItemTools.enchantmentLevel(stack, "minecraft:unbreaking");
            if (unbreaking > 0) {
                boolean armor = org.domi.furnace.server.item.ItemContext.isInTag("minecraft:item", "minecraft:enchantable/armor", stack.itemId());
                float chance = armor ? (2.0F + 2.0F * (unbreaking - 1)) / (10.0F + 5.0F * (unbreaking - 1)) : (float) unbreaking / (2.0F + (unbreaking - 1));
                int removed = 0;
                for (int j = 0; j < amount; j++) if (level.random().nextFloat() < chance) removed++;
                amount -= removed;
            }
            if (amount <= 0) return;
        }
        int newDamage = ItemTools.damage(stack) + amount;
        ItemStack damaged = ItemTools.withDamage(stack, newDamage);
        // hurtAndBreak 는 스택을 그 자리에서 고친다(부서져도 shrink) — 장착 이벤트 없음
        if (newDamage >= ItemTools.maxDamage(stack)) updateItemSlot(slot, damaged.withCount(damaged.count() - 1));
        else updateItemSlot(slot, damaged);
    }

    /** usePlayerItem(player, hand, stack): 크리에이티브가 아니면 손에 든 것 하나를 소비한다(stack.consume(1, player)). */
    protected void usePlayerItem(Player p, int hand, ItemStack held) {
        if (p.vitals().instabuild()) return;
        var inv = p.inventory();
        int ws = hand == 0 ? inv.heldWindowSlot() : 45;
        inv.update(ws, held, held.withCount(held.count() - 1));
    }

    /** Entity.getFluidJumpThreshold: 눈높이가 0.4 미만이면 0, 아니면 0.4. */
    public double getFluidJumpThreshold() { return dimEye < 0.4 ? 0.0 : 0.4; }

    /** Mob.convertTo(type, keepEquipment): 이 몹 자리에 대신 쓸 새 몹(target)에게 상태를 넘겨 추가하고 자신은 지운다. */
    public <T extends Mob> T convertTo(T target, boolean keepEquipment) { return convertTo(target, keepEquipment, "DEFAULT"); }

    /** convertTo 에 플러그인 CreatureSpawnEvent 의 스폰 이유(CraftBukkit SpawnReason 이름)를 붙인 것. */
    public <T extends Mob> T convertTo(T target, boolean keepEquipment, String spawnReason) {
        return convertTo(target, keepEquipment, keepEquipment, spawnReason);
    }

    /** 바닐라 ConversionType.SINGLE: 자리·속도·승객·장비·피격 상태를 옮기고 {@link #copyOnConversion} 을 한다. */
    public <T extends Mob> T convertTo(T target, boolean keepEquipment, boolean preserveCanPickUpLoot, String spawnReason) {
        return convertTo(target, keepEquipment, preserveCanPickUpLoot, spawnReason, t -> {});
    }

    /** afterCopy 는 상태를 옮긴 뒤, 월드에 넣기 전에 돈다(바닐라 convertTo 의 마무리 함수). */
    public <T extends Mob> T convertTo(T target, boolean keepEquipment, boolean preserveCanPickUpLoot, String spawnReason,
            java.util.function.Consumer<? super T> afterCopy) {
        if (isRemoved() || target == null) return null;
        target.spawnReason(spawnReason);
        target.moveTo(x(), y(), z(), yRot(), xRot());
        target.setDeltaMovement(vx(), vy(), vz());
        if (keepEquipment) {
            for (EquipmentSlot slot : EquipmentSlot.values()) {
                ItemStack item = getItemBySlot(slot);
                if (!item.isEmpty()) {
                    target.setItemSlot(slot, item);
                    updateItemSlot(slot, ItemStack.EMPTY);   // copyAndClear: 옛 몹 칸은 제자리에서 비운다(이벤트 없음)
                    target.setDropChance(slot, getEquipmentDropChance(slot));
                }
            }
        }
        target.fallDistance = fallDistance;
        target.setFallFlyingFlag(isFallFlyingFlag());
        target.lastHurtByPlayerTime = lastHurtByPlayerTime;
        target.hurtTime = hurtTime;
        target.yBodyRot = yBodyRot;
        target.setOnGround(onGround());
        getSleepingPos().ifPresent(target::setSleepingPos);
        Rider holder = getLeashHolder();
        copyOnConversion(target, preserveCanPickUpLoot, getTeam());
        afterCopy.accept(target);
        if (!level.gameEvents().entityTransform(this, target, spawnReason)) return null;   // Paper EntityTransformEvent 취소(장비는 이미 옮겨진 채, Paper 와 같다)
        level.addFreshEntity(target);
        if (holder != null) target.setLeashedTo(holder, true);
        if (!passengers().isEmpty()) {   // 첫 승객은 새 몹으로 옮겨 탄다
            Rider passenger = passengers().get(0);
            passenger.stopRiding();
            passenger.setBoardingCooldown(0);
            passenger.startRiding(target, false);
        }
        if (isPassenger()) {   // 탄 채로 바뀌면 새 몹이 그 탈것에 탄다
            Rider v = vehicle();
            stopRiding();
            target.startRiding(v, true);
        }
        discard(org.domi.furnace.api.event.entity.EntityRemoveEvent.Cause.TRANSFORMATION);
        return target;
    }

    /** 바닐라 ConversionType.convertCommon: 바뀐 몹에게 넘기는 것(흡수·효과·나이·이름·태그·팀 등). */
    void copyOnConversion(Mob target, boolean preserveCanPickUpLoot, org.domi.furnace.server.scores.PlayerTeam team) {
        target.setAbsorptionAmount(getAbsorptionAmount());
        for (var effect : java.util.List.copyOf(getActiveEffects())) {
            target.addEffect(new org.domi.furnace.server.effect.MobEffectInstance(effect), org.domi.furnace.api.event.entity.EntityPotionEffectEvent.Cause.CONVERSION);
        }
        if (isBaby()) target.setBabyForConversion(true);
        if (this instanceof AgeableMob from && target instanceof AgeableMob to) {
            to.setAge(from.getAge());
            to.forcedAge = from.forcedAge;
            to.forcedAgeTimer = from.forcedAgeTimer;
        }
        var angryAt = org.domi.furnace.server.entity.ai.brain.MemoryModuleType.ANGRY_AT;
        if (getBrain() != null && target.getBrain() != null && getBrain().hasMemoryValue(angryAt)) target.getBrain().setMemory(angryAt, getBrain().getMemory(angryAt));
        if (preserveCanPickUpLoot) target.setCanPickUpLoot(canPickUpLoot());
        target.setLeftHanded(isLeftHanded());
        target.setNoAi(isNoAi());
        if (persistenceRequired) target.persistenceRequired = true;
        if (hasCustomName()) target.setCustomName(getCustomName());
        Object customData = component("minecraft:custom_data");   // COMPONENTS_TO_COPY = custom_name, custom_data
        if (customData != null) target.setComponent("minecraft:custom_data", customData);
        target.setCustomNameVisible(isCustomNameVisible());   // 1.21.8: 이름이 없어도 넘긴다
        target.setSharedFlagOnFire(isOnFire());
        target.setInvulnerable(isInvulnerable());
        target.setNoGravity(isNoGravity());
        target.portalCooldown = portalCooldown;
        target.setSilent(isSilent());
        for (String tag : getTags()) target.addTag(tag);
        if (team != null) {   // 팀은 바꾸기 전에 잡은 것 — 여럿으로 나뉠 때 옛 몹은 한 번만 빠진다
            level.scoreboard().addPlayerToTeam(target.uuid().toString(), team);
            if (getTeam() == team) level.scoreboard().removePlayerFromTeam(uuid().toString(), team);
        }
        if (this instanceof Zombie from && from.canBreakDoors() && target instanceof Zombie to) to.setCanBreakDoors(true);
    }

    /**
     * 바닐라 Mob.dropPreservedEquipment(filter): 필터를 통과하지 못하는 장비(보존할 것)의 칸을 모아 돌려주고,
     * 통과하는 장비는 드롭 확률이 1.0 을 넘을 때만 칸을 비우고 바닥에 떨군다.
     */
    protected java.util.Set<EquipmentSlot> dropPreservedEquipment(java.util.function.Predicate<ItemStack> filter) {
        java.util.Set<EquipmentSlot> kept = new java.util.HashSet<>();
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            ItemStack item = getItemBySlot(slot);
            if (item.isEmpty()) continue;
            if (!filter.test(item)) kept.add(slot);
            else if ((double) getEquipmentDropChance(slot) > 1.0) {
                setItemSlot(slot, ItemStack.EMPTY);
                spawnAtLocation(item);
            }
        }
        return kept;
    }

    /** Entity.killedEntity: 이 몹이 죽였을 때(false 면 죽은 쪽의 드롭을 막는다). */
    public boolean killedEntity(LivingEntity victim) { return true; }

    /** 변환된 몹을 아기로 만든다(AgeableMob·Zombie 가 덮어쓴다). */
    protected void setBabyForConversion(boolean baby) {}

    /** Mob.isHolding(item): 두 손 중 하나에 그 아이템이 있다. */
    public boolean isHolding(String itemName) {
        for (EquipmentSlot slot : new EquipmentSlot[] {EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND}) {
            ItemStack s = getItemBySlot(slot);
            if (!s.isEmpty() && org.domi.furnace.server.item.ItemTools.itemName(s).equals(itemName)) return true;
        }
        return false;
    }

    /** Mob.lookAt(target, yMax, xMax): 몸을 대상으로 돌린다(몹 시선 제어와는 별도로 yRot/xRot 직접). */
    public void faceTarget(Targetable t, float maxYRotIncrease, float maxXRotIncrease) {
        double dx = t.x() - x(), dz = t.z() - z();
        double dy = t.eyeY() - eyeY();
        double h = Math.sqrt(dx * dx + dz * dz);
        float yaw = (float) (org.domi.furnace.server.entity.ai.control.Mth.atan2(dz, dx) * (double) (180.0F / (float) Math.PI)) - 90.0F;
        float pitch = (float) (-(org.domi.furnace.server.entity.ai.control.Mth.atan2(dy, h) * (double) (180.0F / (float) Math.PI)));
        setXRot(rotateTo(xRot(), pitch, maxXRotIncrease));
        setYRot(rotateTo(yRot(), yaw, maxYRotIncrease));
    }

    private static float rotateTo(float cur, float tgt, float max) {
        float diff = org.domi.furnace.server.entity.ai.control.Mth.wrapDegrees(tgt - cur);
        if (diff > max) diff = max;
        if (diff < -max) diff = -max;
        return cur + diff;
    }

    /** ProjectileUtil.getWeaponHoldingHand: 주 손에 있으면 0, 아니면 1. */
    public int getWeaponHoldingHand(String itemName) {
        ItemStack s = getItemBySlot(EquipmentSlot.MAINHAND);
        return !s.isEmpty() && org.domi.furnace.server.item.ItemTools.itemName(s).equals(itemName) ? 0 : 1;
    }

    /** Mob.spawnAnim: 나타날 때 연기 입자(엔티티 이벤트 20). */
    public void spawnAnim() { broadcastEntityEvent((byte) 20); }

    // ------------------------------------------------------------------ 아이템 줍기

    /** Mob.aiStep: 줍기 가능한 몹은 주변(1, 0, 1)의 아이템 엔티티를 장비로 주워 든다. */
    @Override
    protected void aiStep() {
        super.aiStep();
        if (canPickUpLoot() && isAlive() && level.gameRule("mobGriefing")) {
            for (ItemEntity ie : level.getEntitiesOfClass(ItemEntity.class, boundingBox().inflate(1.0, 0.0, 1.0), x -> true)) {
                if (!ie.isRemoved() && !ie.getItem().isEmpty() && !ie.hasPickUpDelay() && wantsToPickUp(ie.getItem()) && ie.canMobPickup) pickUpItem(ie);
            }
        }
    }

    public boolean canHoldItem(ItemStack stack) { return true; }

    /** BehaviorUtils.isHoldingUsableProjectileWeapon: 손에 든 발사 무기를 이 몹이 쓸 수 있다(석궁 든 피글린 등). */
    public boolean isHoldingUsableProjectileWeapon() { return false; }

    public boolean wantsToPickUp(ItemStack stack) { return canHoldItem(stack); }

    /** Mob.getEquipmentSlotForItem: 이름으로 방어구 칸을 고르고 나머지는 주 손. */
    public final EquipmentSlot equipmentSlotFor(ItemStack stack) { return DispenserEquip.slotFor(this, stack); }

    /**
     * EquipmentUser.equip(EquipmentTable): 장비 전리품 표({loot_table, slot_drop_chances?})를 몹 위치·몹 자신으로(시드 0) 평가해, 나온 아이템마다
     * resolveSlot 으로 칸을 고른다 — 빈 것은 건너뛰고, 장착 아이템(Equipable)은 그 칸(이미 채웠으면 건너뜀), 나머지는 주 손(이미 채웠으면 건너뜀).
     * 칸의 limit(방어구·몸 칸은 1개)로 자르고, slot_drop_chances(숫자 하나 = 모든 칸, 또는 칸 이름 → 숫자)에 그 칸이 있으면 떨굼 확률을 바꾼다.
     */
    public void equip(ChunkLevel level, NbtCompound table) {
        if (!(table.tags().get("loot_table") instanceof String lootTable) || lootTable.equals("minecraft:empty")) return;
        java.util.Map<EquipmentSlot, Float> chances = new java.util.EnumMap<>(EquipmentSlot.class);
        Object sdc = table.tags().get("slot_drop_chances");
        if (sdc instanceof Number num) {
            for (EquipmentSlot s : EquipmentSlot.values()) chances.put(s, num.floatValue());
        } else if (sdc instanceof NbtCompound c) {
            for (EquipmentSlot s : EquipmentSlot.values()) if (c.tags().get(s.slotName()) instanceof Number num) chances.put(s, num.floatValue());
        }
        java.util.List<ItemStack> items = level.lootItems(lootTable, new double[] {x(), y(), z()}, lootEntity(), 0.0F, 0L, null);
        java.util.List<EquipmentSlot> used = new java.util.ArrayList<>();
        for (ItemStack item : items) {
            EquipmentSlot slot = resolveEquipSlot(item, used);
            if (slot == null) continue;
            setItemSlot(slot, slot.type() == EquipmentSlot.Type.HAND ? item : item.withCount(Math.min(item.count(), 1)));
            Float chance = chances.get(slot);
            if (chance != null) setDropChance(slot, chance);
            used.add(slot);
        }
    }

    /** EquipmentUser.resolveSlot: 빈 것은 null, Equipable 이면 그 칸(이미 썼으면 null), 아니면 주 손(이미 썼으면 null). */
    static EquipmentSlot resolveEquipSlot(ItemStack stack, java.util.List<EquipmentSlot> used) {
        if (stack.isEmpty()) return null;
        EquipmentSlot e = DispenserEquip.equipableSlot(stack);
        if (e != null) return used.contains(e) ? null : e;
        return used.contains(EquipmentSlot.MAINHAND) ? null : EquipmentSlot.MAINHAND;
    }

    /** Mob.canReplaceCurrentItem: 든 것(existing)보다 나은 것(candidate)인가. 방어구 칸은 방어력, 주 손은 무기끼리 견주고 그 밖의 칸은 안 바꾼다. */
    protected boolean canReplaceCurrentItem(ItemStack candidate, ItemStack existing, EquipmentSlot slot) {
        if (existing.isEmpty()) return true;
        if (slot.type() != EquipmentSlot.Type.HAND) return compareArmor(candidate, existing, slot);
        return slot == EquipmentSlot.MAINHAND && compareWeapons(candidate, existing, slot);
    }

    /** compareArmor: 벗을 수 없는 것(귀속 저주)은 안 바꾸고, 방어력 → 강도 → {@link #canReplaceEqualItem}. */
    private boolean compareArmor(ItemStack candidate, ItemStack existing, EquipmentSlot slot) {
        if (ItemTools.enchantmentLevel(existing, "minecraft:binding_curse") > 0) return false;
        double a = approximateAttributeWith(candidate, Attribute.ARMOR, slot), b = approximateAttributeWith(existing, Attribute.ARMOR, slot);
        if (a != b) return a > b;
        a = approximateAttributeWith(candidate, Attribute.ARMOR_TOUGHNESS, slot);
        b = approximateAttributeWith(existing, Attribute.ARMOR_TOUGHNESS, slot);
        return a != b ? a > b : canReplaceEqualItem(candidate, existing);
    }

    /** compareWeapons: 좋아하는 무기 태그에 든 쪽 → 공격력 → {@link #canReplaceEqualItem}. */
    private boolean compareWeapons(ItemStack candidate, ItemStack existing, EquipmentSlot slot) {
        String preferred = preferredWeaponTag();
        if (preferred != null) {
            boolean has = org.domi.furnace.server.item.ItemTags.is(existing, preferred);
            if (has != org.domi.furnace.server.item.ItemTags.is(candidate, preferred)) return !has;
        }
        double a = approximateAttributeWith(candidate, Attribute.ATTACK_DAMAGE, slot), b = approximateAttributeWith(existing, Attribute.ATTACK_DAMAGE, slot);
        return a != b ? a > b : canReplaceEqualItem(candidate, existing);
    }

    /** getPreferredWeaponType: 좋아하는 무기의 아이템 태그. 없으면 null. */
    public String preferredWeaponTag() { return null; }

    /** ItemAttributeModifiers.compute(속성 기본값, 칸): 바닐라는 어떤 속성의 수정자인지 가리지 않고 그 칸의 수정자를 모두 더한다. */
    private double approximateAttributeWith(ItemStack stack, Attribute attribute, EquipmentSlot slot) {
        double base = attributes().has(attribute) ? attributes().baseValue(attribute) : 0.0, d = base;
        for (ItemTools.AttributeEntry e : ItemTools.attributeEntries(stack)) {
            if (!ItemTools.slotGroupMatches(e.slot(), slot.slotName())) continue;
            d += switch (e.operation()) {
                case "add_multiplied_base" -> e.amount() * base;
                case "add_multiplied_total" -> e.amount() * d;
                default -> e.amount();
            };
        }
        return d;
    }

    /** Mob.canReplaceEqualItem: 인챈트 가짓수가 많은 쪽 → 덜 닳은 쪽 → 붙인 이름이 있는 쪽. */
    public boolean canReplaceEqualItem(ItemStack candidate, ItemStack existing) {
        int a = enchantmentCount(candidate), b = enchantmentCount(existing);
        if (a != b) return a > b;
        a = ItemTools.damage(candidate);
        b = ItemTools.damage(existing);
        if (a != b) return a < b;
        return ItemTools.component(candidate, "minecraft:custom_name") != null && ItemTools.component(existing, "minecraft:custom_name") == null;
    }

    private static int enchantmentCount(ItemStack s) {
        return org.domi.furnace.server.item.EnchantTools.levels(s, org.domi.furnace.server.item.EnchantTools.ENCHANTMENTS).size();
    }

    /** Mob.equipItemIfPossible: 알맞은 칸에 장비로 든다(방어구 칸이 안 되면 주 손). 든 만큼을 돌려준다. */
    public ItemStack equipItemIfPossible(ItemStack stack) { return equipItemIfPossible(stack, null); }

    /** CraftBukkit 이 더한 판: 바닥에서 줍는 중이면 ie 의 EntityPickupItemEvent 를 묻는다(못 들 물건이면 취소된 채로 — 처리기가 풀면 든다). */
    public ItemStack equipItemIfPossible(ItemStack stack, ItemEntity ie) {
        EquipmentSlot slot = equipmentSlotFor(stack);
        if (!isEquippableInSlot(stack, slot)) return ItemStack.EMPTY;
        ItemStack current = getItemBySlot(slot);
        boolean flag = canReplaceCurrentItem(stack, current, slot);
        if (slot.type() == EquipmentSlot.Type.HUMANOID_ARMOR && !flag) {
            slot = EquipmentSlot.MAINHAND;
            current = getItemBySlot(slot);
            flag = current.isEmpty();
        }
        boolean canPickup = flag && canHoldItem(stack);
        if (ie != null) canPickup = level.gameEvents().mobPickup(this, ie, 0, !canPickup);
        if (canPickup) {
            double d = getEquipmentDropChance(slot);
            if (!current.isEmpty() && Math.max(random.nextFloat() - 0.1F, 0.0F) < d) spawnAtLocation(current);
            if (slot.type() == EquipmentSlot.Type.HUMANOID_ARMOR && stack.count() > 1) {
                ItemStack one = stack.withCount(1);
                setItemSlotAndDropWhenKilled(slot, one);
                return one;
            }
            setItemSlotAndDropWhenKilled(slot, stack);
            return stack;
        }
        return ItemStack.EMPTY;
    }

    /** setItemSlotAndDropWhenKilled: 장비로 들고, 죽으면 확실히 떨구며(드롭 확률 2.0 → 줍는 것은 무조건) 사라지지 않게 한다. */
    public void setItemSlotAndDropWhenKilled(EquipmentSlot slot, ItemStack stack) {
        setItemSlot(slot, stack);
        setDropChance(slot, 2.0F);
        persistenceRequired = true;
    }

    protected void pickUpItem(ItemEntity ie) {
        ItemStack stack = ie.getItem();
        ItemStack equipped = equipItemIfPossible(stack, ie);
        if (!equipped.isEmpty()) {
            onItemPickup(ie);
            ie.broadcastTake(this, equipped.count());
            ItemStack left = stack.withCount(stack.count() - equipped.count());
            if (left.isEmpty()) ie.discard(org.domi.furnace.api.event.entity.EntityRemoveEvent.Cause.PICKUP);
            else ie.setItem(left);
        }
    }

    /** LivingEntity.onItemPickup: 던진 쪽이 플레이어면 thrown_item_picked_up_by_entity. */
    public void onItemPickup(ItemEntity ie) { AdvTriggers.pickedUpByEntity(ie, ie.getItem(), this); }

    /** Mob.removeWhenFarAway: 멀리 있으면 사라져도 되나(기본 참, 동물은 거짓). */
    public boolean removeWhenFarAway(double distSqr) { return true; }

    public boolean isPersistenceRequired() { return persistenceRequired; }

    /** Mob.setPersistenceRequired. */
    public void setPersistenceRequired() { persistenceRequired = true; }

    /** Paper Mob.setPersistenceRequired(boolean) — Bukkit setRemoveWhenFarAway 가 쓴다. */
    public void setPersistenceRequired(boolean required) { persistenceRequired = required; }

    /** Mob.dropPreservedEquipment(): 드롭 확률이 1 초과인(반드시 떨구는) 장비를 칸에서 빼 바닥에 떨군다. 시련 생성기가 몹을 치울 때 쓴다. */
    public void dropPreservedEquipment() {
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            ItemStack stack = getItemBySlot(slot);
            if (stack.isEmpty()) continue;
            if (getEquipmentDropChance(slot) > 1.0) {
                setItemSlot(slot, ItemStack.EMPTY);
                spawnAtLocation(stack);
            }
        }
    }

    /** 몹 수 세기에서 빠지는가(유지 몹). */
    public boolean isPersistentForCaps() { return persistenceRequired || requiresCustomPersistence(); }

    /** Mob.requiresCustomPersistence: 탄 몹은 사라지지 않는다. */
    protected boolean requiresCustomPersistence() { return isPassenger(); }

    /** Mob.shouldDespawnInPeaceful: 기본 거짓. Monster·Ghast·Phantom·Slime 이 참으로, Piglin 이 다시 거짓으로 덮는다. */
    protected boolean shouldDespawnInPeaceful() { return false; }

    /** furnace.yml mob-despawn 을 이 몹에 맞게 풀어 둔 값(거리의 제곱). 설정 한 벌이 바뀌면(다시 읽기·다른 월드) 다시 푼다. */
    private GameValues despawnRules;
    private double despawnFarSqr, despawnNearSqr;
    private int despawnIdle;
    /** 이 거리 안에 한 사람이라도 있으면 사라질 일이 없다(바닐라 32). 즉시 사라지는 거리가 더 짧으면 그쪽. */
    private double despawnGuardDist;

    private void applyDespawnRules(GameValues g) {
        despawnRules = g;
        int id = EntityType.registryId(type.name());
        int far = g.i(GameKeys.DESPAWN_HARD, id), near = g.i(GameKeys.DESPAWN_SOFT, id);
        despawnFarSqr = far < 0 ? Double.POSITIVE_INFINITY : (double) far * far;
        // -1: 가끔 사라지는 것만 끈다. 가까우면 무행동 시계를 되돌리는 거리(배회 AI 가 본다)는 바닐라 그대로 둔다.
        double n = near < 0 ? org.domi.furnace.server.entity.spawn.MobCategory.NO_DESPAWN_DISTANCE : near;
        despawnNearSqr = n * n;
        despawnGuardDist = far < 0 ? n : Math.min(n, far);
        despawnIdle = near < 0 ? Integer.MAX_VALUE : g.i(GameKeys.DESPAWN_IDLE, id);
    }

    /** 지난번 checkDespawn 에서 가까이(despawnNearSqr) 있던 플레이어 — 아직 despawnGuardDist 안에 있으면 가장 가까운 사람을 찾지 않아도 결과가 같다. */
    private Player despawnGuard;
    /** 지난번에 즉시 사라지는 거리(despawnFarSqr) 안에 있던 플레이어. 둘레에 가까운 사람이 없어도 이 사람이 아직 그 안이면 가장 가까운 사람까지의 거리는 난수가 맞은 틱에만 필요하다. */
    private Player despawnFarGuard;

    /** Mob.checkDespawn: 평화로움이면 적대 몹 제거, 아니면 가장 가까운 플레이어와의 거리로 사라질지 정한다(128 넘으면 즉시, 32 넘고 600틱 무행동이면 1/800). */
    @Override
    public void checkDespawn() {
        if (level.difficulty() == 0 && shouldDespawnInPeaceful()) {
            discard(org.domi.furnace.api.event.entity.EntityRemoveEvent.Cause.DESPAWN);
        } else if (!isPersistenceRequired() && !requiresCustomPersistence()) {
            GameValues g = level.game();
            if (g != despawnRules) applyDespawnRules(g);
            if (despawnGuard != null && level.affectsSpawningWithin(despawnGuard, this, despawnGuardDist)) {
                // 가장 가까운 플레이어는 이보다도 가깝다 — 아래를 그대로 밟아도 난수 한 번과 noActionTime 만 남는다
                if (noActionTime > despawnIdle) random.nextInt(800);
                noActionTime = 0;
                return;
            }
            despawnGuard = null;
            Player nearest = null;
            if (despawnFarGuard != null && despawnNearSqr <= despawnFarSqr && level.affectsSpawningWithin(despawnFarGuard, this, Math.sqrt(despawnFarSqr))) {
                nearest = level.getNearestPlayerAffectingSpawning(this, Math.sqrt(despawnNearSqr));   // 좁은 둘레만 — 사람이 많으면 128 블록 안을 다 보는 값이 크다
                if (nearest == null) {   // 가장 가까운 사람은 두 거리 사이에 있다
                    if (noActionTime > despawnIdle && random.nextInt(800) == 0) {
                        nearest = level.getNearestPlayerAffectingSpawning(this, -1.0);
                        double d = nearest == null ? 0.0 : distSqr(nearest);
                        if (d > despawnNearSqr && removeWhenFarAway(d)) discard(org.domi.furnace.api.event.entity.EntityRemoveEvent.Cause.DESPAWN);
                    }
                    return;
                }
            }
            if (nearest == null) nearest = level.getNearestPlayerAffectingSpawning(this, -1.0);
            despawnFarGuard = null;
            if (nearest != null) {
                double d = distSqr(nearest);
                if (d <= despawnFarSqr) despawnFarGuard = nearest;
                if (d > despawnFarSqr && removeWhenFarAway(d)) discard(org.domi.furnace.api.event.entity.EntityRemoveEvent.Cause.DESPAWN);
                if (noActionTime > despawnIdle && random.nextInt(800) == 0 && d > despawnNearSqr && removeWhenFarAway(d)) discard(org.domi.furnace.api.event.entity.EntityRemoveEvent.Cause.DESPAWN);
                else if (d < despawnNearSqr) {
                    noActionTime = 0;
                    despawnGuard = nearest;
                }
            }
        } else {
            noActionTime = 0;
            despawnGuard = despawnFarGuard = null;
        }
    }

    private double distSqr(Player p) {
        double dx = p.x() - x(), dy = p.y() - y(), dz = p.z() - z();
        return dx * dx + dy * dy + dz * dz;
    }

    @Override
    public void tick() {
        // checkDespawn 은 여기서 부르지 않는다 — 바닐라처럼 레벨 엔티티 틱이 tick 앞에서, 시뮬레이션 거리 밖 몹에도 부른다(ChunkLevel.tickEntities)
        super.tick();
        if (!isRemoved() && tickCount % 5 == 0) updateControlFlags();
    }

    // ---- 자연 스폰 훅(NaturalSpawner)

    /** Mob.checkSpawnRules(level, reason): 이 몹 개체의 추가 검사(기본 참). */
    public boolean checkSpawnRules(ChunkLevel level, org.domi.furnace.server.entity.spawn.SpawnReason reason) { return true; }

    /** Mob.checkSpawnObstruction: 몸이 액체 안이 아니고 플레이어와 겹치지 않는다. */
    public boolean checkSpawnObstruction(ChunkLevel level) { return !level.containsAnyLiquid(boundingBox()) && level.isUnobstructed(org.domi.furnace.server.entity.spawn.NaturalSpawner.shapeOf(boundingBox())); }

    /** Mob.getMaxSpawnClusterSize: 한 번에 자연 스폰되는 최대 수. */
    public int getMaxSpawnClusterSize() { return 4; }

    /** Mob.isMaxGroupSizeReached: 이 수만큼 한 무리로 났으면 무리를 끊는다. */
    public boolean isMaxGroupSizeReached(int size) { return false; }

    /** 무리 데이터를 이어 주는 finalizeSpawn(AgeableMob·떼 물고기가 덮어쓴다). */
    public Object finalizeSpawnGroup(org.domi.furnace.server.block.RandomSource r, DifficultyInstance difficulty, Object group) {
        finalizeSpawn(r, difficulty);
        return group;
    }

    /** 스폰 이유를 아는 finalizeSpawn(바닐라 finalizeSpawn(level, difficulty, spawnType, data)). 기본은 이유를 보지 않는다. */
    public Object finalizeSpawnGroup(org.domi.furnace.server.block.RandomSource r, DifficultyInstance difficulty, Object group,
            org.domi.furnace.server.entity.spawn.SpawnReason reason) {
        return finalizeSpawnGroup(r, difficulty, group);
    }

    /** Entity.getLightLevelDependentMagicValue: 눈 높이 칸의 밝기 곡선(차원의 기본 밝기 포함 — 네더 0.1). 청크가 없으면 0. */
    public float getLightLevelDependentMagicValue() {
        Pos pos = new Pos((int) Math.floor(x()), (int) Math.floor(eyeY()), (int) Math.floor(z()));
        return level.hasChunkAt(pos) ? level.getLightLevelDependentMagicValue(pos) : 0.0F;
    }

    /** Mob.isSunBurnTick: 낮에 하늘이 뚫린 곳에서 비·물에 젖지 않았을 때 가끔 참. */
    /** Paper CraftMob.isInDaylight 가 부른다(몹 난수를 쓴다). */
    public boolean sunBurnTick() { return isSunBurnTick(); }

    protected boolean isSunBurnTick() {
        if (!level.isDay()) return false;
        float f = getLightLevelDependentMagicValue();
        Pos pos = new Pos((int) Math.floor(x()), (int) Math.floor(eyeY()), (int) Math.floor(z()));
        boolean wet = isInWaterOrRain() || isInPowderSnow() || wasInPowderSnow();   // 바닐라: 가루눈에서 막 나온 틱도 젖은 것으로 본다
        return f > 0.5F && random.nextFloat() * 30.0F < (f - 0.4F) * 2.0F && !wet && level.canSeeSky(pos);
    }

    public boolean isLeftHanded() { return ((Byte) entityData.get(DATA_MOB_FLAGS) & 2) != 0; }

    public void setLeftHanded(boolean v) {
        byte b = (Byte) entityData.get(DATA_MOB_FLAGS);
        entityData.set(DATA_MOB_FLAGS, (byte) (v ? b | 2 : b & ~2));
    }

    /** 스폰 직후 주변 소리를 내기 위한 접근자(EntityType.spawn 의 playAmbientSound). */
    public String ambientSoundForSpawn() { return getAmbientSound(); }

    /** Mob.finalizeSpawn: 따라가기 범위에 영구 무작위 보너스(삼각분포)와 왼손잡이(5%). 레벨 난수를 쓴다. */
    public void finalizeSpawn(org.domi.furnace.server.block.RandomSource levelRandom, DifficultyInstance difficulty) {
        var follow = attributes().get(Attribute.FOLLOW_RANGE);
        if (!follow.hasModifier(RANDOM_SPAWN_BONUS_ID)) {
            follow.addOrReplaceModifier(new org.domi.furnace.server.attribute.AttributeModifier(RANDOM_SPAWN_BONUS_ID,
                    levelRandom.triangle(0.0, 0.11485000000000001), org.domi.furnace.server.attribute.AttributeModifier.ADD_MULTIPLIED_BASE));
        }
        setLeftHanded(levelRandom.nextFloat() < 0.05F);
    }

    /** Mob.getEquipmentForSlot(slot, tier): 방어구 재질 등급 0 가죽 · 1 금 · 2 사슬 · 3 철 · 4 다이아몬드. */
    public static String getEquipmentForSlot(EquipmentSlot slot, int tier) {
        String piece = switch (slot) {
            case HEAD -> "helmet";
            case CHEST -> "chestplate";
            case LEGS -> "leggings";
            case FEET -> "boots";
            default -> null;
        };
        if (piece == null || tier < 0 || tier > 4) return null;
        return "minecraft:" + new String[] {"leather", "golden", "chainmail", "iron", "diamond"}[tier] + "_" + piece;
    }

    protected static ItemStack stackOf(String item) {
        Integer id = org.domi.furnace.server.item.ItemContext.id("minecraft:item", item.replace("minecraft:", ""));
        return id == null ? ItemStack.EMPTY : new ItemStack(id, 1);
    }

    private static final java.util.List<EquipmentSlot> EQUIPMENT_POPULATION_ORDER =
            java.util.List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET);

    /**
     * Mob.populateDefaultEquipmentSlots: 0.15 × 특수 배율 확률로 방어구 등급을 정하고(최대 +3 단계, 확률 0.095씩),
     * 머리 → 가슴 → 다리 → 발 순으로 채운다(난이도 어려움 0.1, 아니면 0.25 확률로 중간에 멈춤).
     */
    protected void populateDefaultEquipmentSlots(org.domi.furnace.server.block.RandomSource r, DifficultyInstance difficulty) {
        if (r.nextFloat() < 0.15F * difficulty.specialMultiplier()) {
            int tier = r.nextInt(2);
            float stop = level.difficulty() == 3 ? 0.1F : 0.25F;
            if (r.nextFloat() < 0.095F) tier++;
            if (r.nextFloat() < 0.095F) tier++;
            if (r.nextFloat() < 0.095F) tier++;
            boolean first = true;
            for (EquipmentSlot slot : EQUIPMENT_POPULATION_ORDER) {
                ItemStack cur = getItemBySlot(slot);
                if (!first && r.nextFloat() < stop) break;
                first = false;
                if (cur.isEmpty()) {
                    String item = getEquipmentForSlot(slot, tier);
                    if (item != null) setItemSlot(slot, stackOf(item));
                }
            }
        }
    }

    /** VanillaEnchantmentProviders.MOB_SPAWN_EQUIPMENT. */
    public static final String MOB_SPAWN_EQUIPMENT = "minecraft:mob_spawn_equipment";

    /**
     * Mob.populateDefaultEquipmentEnchantments: 손(0.25)·방어구(0.5) × 특수 배율 확률로 마법 부여 제공자 mob_spawn_equipment 를 건다.
     * 난수는 호출자가 넘긴 것(finalizeSpawn 의 레벨 난수)만 쓴다. 데이터 팩이 없으면 확률 굴림만 하고 아무것도 걸지 않는다.
     */
    protected void populateDefaultEquipmentEnchantments(org.domi.furnace.server.block.RandomSource r, DifficultyInstance difficulty) {
        enchantSpawnedWeapon(r, difficulty);
        enchantSpawnedArmor(r, difficulty);
    }

    /** Mob.enchantSpawnedWeapon: 주 손 0.25 확률. */
    protected void enchantSpawnedWeapon(org.domi.furnace.server.block.RandomSource r, DifficultyInstance difficulty) {
        enchantSpawnedEquipment(EquipmentSlot.MAINHAND, r, 0.25F, difficulty);
    }

    /** Mob.enchantSpawnedArmor 를 방어구 칸 순서대로. */
    protected void enchantSpawnedArmor(org.domi.furnace.server.block.RandomSource r, DifficultyInstance difficulty) {
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            if (slot.type() == EquipmentSlot.Type.HUMANOID_ARMOR) enchantSpawnedEquipment(slot, r, 0.5F, difficulty);
        }
    }

    /** Mob.enchantSpawnedEquipment: 확률을 넘기면 EnchantmentHelper.enchantItemFromProvider 로 걸고 그 칸에 다시 놓는다. */
    private void enchantSpawnedEquipment(EquipmentSlot slot, org.domi.furnace.server.block.RandomSource r, float chance, DifficultyInstance difficulty) {
        ItemStack s = getItemBySlot(slot);
        if (!s.isEmpty() && r.nextFloat() < chance * difficulty.specialMultiplier()) {
            updateItemSlot(slot, org.domi.furnace.server.item.EnchantTools.enchantFromProvider(s, level.lootData(), MOB_SPAWN_EQUIPMENT,
                    difficulty.specialMultiplier(), r));
        }
    }

    // ------------------------------------------------------------------ 제한 구역(restrictTo)

    private Pos restrictCenter = Pos.ZERO;
    private int restrictRadius = -1;

    public boolean isWithinRestriction(Pos pos) {
        if (restrictRadius == -1) return true;
        long dx = pos.x() - restrictCenter.x(), dy = pos.y() - restrictCenter.y(), dz = pos.z() - restrictCenter.z();
        return (double) (dx * dx + dy * dy + dz * dz) < (double) (restrictRadius * restrictRadius);
    }

    public void restrictTo(Pos center, int radius) {
        restrictCenter = center;
        restrictRadius = radius;
    }

    public Pos getRestrictCenter() { return restrictCenter; }

    public float getRestrictRadius() { return restrictRadius; }

    public void clearRestriction() { restrictRadius = -1; }

    public boolean hasRestriction() { return restrictRadius != -1; }

    // ------------------------------------------------------------------ 대상·전투

    protected Targetable target;
    private final java.util.Set<Integer> seenTargets = new java.util.HashSet<>(), unseenTargets = new java.util.HashSet<>();

    public Targetable getTarget() { return target; }

    /** Mob.getTargetFromBrain: 브레인 몹의 공격 대상은 ATTACK_TARGET 기억이다. */
    protected Targetable getTargetFromBrain() {
        return brain == null ? null : brain.getMemory(org.domi.furnace.server.entity.ai.brain.MemoryModuleType.ATTACK_TARGET).orElse(null);
    }

    /**
     * 바닐라 setTarget(target): Paper 처럼 까닭 UNKNOWN 으로 세 인자 꼴을 부른다(대상을 잃는 것이면 이벤트 까닭은 FORGOT_TARGET·TARGET_DIED).
     * 돌려줌: 바꿨는가(같은 대상·취소면 false — CraftBukkit 처럼 하위 클래스는 super 가 false 면 부수 효과를 건너뛴다).
     */
    public boolean setTarget(Targetable t) { return setTarget(t, TargetReason.UNKNOWN, true); }

    /**
     * Paper setTarget(target, reason, fireEvent): 같은 대상이면 아무 일도 없이 false. fireEvent 면 EntityTargetLivingEntityEvent(취소면 false,
     * 처리기가 대상을 바꿀 수 있다). 바닐라 setTarget 을 재정의하는 몹(크리퍼·여우)은 한 인자 꼴을, Paper 가 세 인자 꼴을 재정의한 몹(엔더맨·좀비 피글린)은
     * 이 꼴을 재정의한다 — 까닭을 주는 Paper 호출 자리는 이 꼴을 바로 불러 한 인자 재정의를 건너뛴다(Paper 와 같다).
     */
    public boolean setTarget(Targetable t, TargetReason reason, boolean fireEvent) {
        if (t == target) return false;
        if (fireEvent) {
            if (reason == TargetReason.UNKNOWN && target != null && t == null) {
                reason = target.isAlive() ? TargetReason.FORGOT_TARGET : TargetReason.TARGET_DIED;
            }
            var outcome = level.gameEvents().entityTarget(this, t, reason == null ? TargetReason.UNKNOWN : reason);
            if (outcome.cancelled()) return false;
            t = outcome.target();
        }
        target = t;
        return true;
    }

    protected boolean hasTarget() { return target != null; }

    /** Mob.canAttackType: 가스트만 빼고 모두. */
    public boolean canAttackType(Targetable t) { return !(t instanceof Ghast); }

    public boolean isAggressive() { return ((Byte) entityData.get(DATA_MOB_FLAGS) & 4) != 0; }

    public void setAggressive(boolean v) {
        byte b = (Byte) entityData.get(DATA_MOB_FLAGS);
        entityData.set(DATA_MOB_FLAGS, (byte) (v ? b | 4 : b & ~4));
    }

    /** Sensing.hasLineOfSight: 틱마다 비우는 캐시. */
    public boolean hasLineOfSight(Targetable t) {
        if (seenTargets.contains(t.id())) return true;
        if (unseenTargets.contains(t.id())) return false;
        boolean seen = rayHasLineOfSight(t);
        (seen ? seenTargets : unseenTargets).add(t.id());
        return seen;
    }

    /** 아이템 같은 비생물 엔티티까지의 시선(Mob.hasLineOfSight(Entity), 캐시 없음). */
    public boolean hasLineOfSightToEntity(Entity e) {
        return lineOfSight(level, org.domi.furnace.server.block.CollisionContext.of(this), x(), eyeY(), z(), e.x(), e.eyeY(), e.z(), false);
    }

    /** LivingEntity.hasLineOfSight: 눈에서 눈까지(128칸 안) 충돌 모양에 안 막힌다. */
    private boolean rayHasLineOfSight(Targetable t) {
        if (t instanceof Player p && !level.dimension().equals(p.dimension())) return false;   // 다른 레벨로 간 플레이어(엔티티는 건너가면 새 객체다)
        return lineOfSight(level, org.domi.furnace.server.block.CollisionContext.of(this), x(), eyeY(), z(), t.x(), t.eyeY(), t.z(), false);
    }

    private static final double MELEE_REACH = Math.sqrt(2.04F) - 0.6F;

    /** getAttackBoundingBox: 탔으면 탈것 몸통까지 가로로 넓힌다. */
    protected AABB getAttackBoundingBox() {
        Rider v = vehicle();
        AABB b = boundingBox();
        if (v == null) return b;
        AABB o = v.boundingBox();
        return new AABB(Math.min(b.minX(), o.minX()), b.minY(), Math.min(b.minZ(), o.minZ()), Math.max(b.maxX(), o.maxX()), b.maxY(), Math.max(b.maxZ(), o.maxZ()));
    }

    /** isWithinMeleeAttackRange: 내 몸통을 가로로 (루트 2.04 − 0.6) 넓힌 상자가 상대 몸통과 겹친다. */
    public boolean isWithinMeleeAttackRange(Targetable t) {
        return getAttackBoundingBox().inflate(MELEE_REACH, 0.0, MELEE_REACH).intersects(t.boundingBox());
    }

    /**
     * Mob.doHurtTarget(btp.D): 공격력 속성 + 주 손 무기의 마법 부여 피해(날카로움·강타·살충·찌르기, dae.a modifyDamage)로 때리고, 맞으면
     * 밀치기(attack_knockback + 밀치기 마법, getKnockback)·되받는 감속·공격 후 효과(맞은 쪽 가시, 무기의 화염·살충)·마지막으로 때린 대상 기록.
     * 돌풍(wind_burst)의 공격 후 반동은 플레이어 경로만 있다.
     */
    public boolean doHurtTarget(Targetable t) {
        ItemStack weapon = getItemBySlot(EquipmentSlot.MAINHAND);
        float damage = (float) attributeValue(Attribute.ATTACK_DAMAGE);
        damage += PlayerMelee.enchantDamageBonus(weapon, t);
        var source = Damage.of(MaceSmash.damageType(this, weapon, org.domi.furnace.server.entity.damage.DamageType.MOB_ATTACK));
        damage += MaceSmash.attackDamageBonus(this, weapon);
        boolean hurt = t.hurtByMob(source.withWeapon(weapon), damage, this);
        if (hurt) {
            float kb = (float) attributeValue(Attribute.ATTACK_KNOCKBACK) + ItemTools.enchantmentLevel(weapon, "minecraft:knockback");
            if (kb > 0.0F) {
                t.knockback(kb * 0.5F, org.domi.furnace.server.entity.ai.control.Mth.sin(yRot() * (float) (Math.PI / 180.0)), -org.domi.furnace.server.entity.ai.control.Mth.cos(yRot() * (float) (Math.PI / 180.0)), this, "ENTITY_ATTACK");
                setDeltaMovement(vx() * 0.6, vy(), vz() * 0.6);
            }
            if (t instanceof LivingEntity || t instanceof Player) MaceSmash.hurtEnemy(this, weapon, t);   // ItemStack.hurtEnemy
            EnchantEffects.thorns(level, t, this);   // doPostAttackEffects: 맞은 쪽 장비의 가시
            PlayerMelee.igniteByWeapon(level, this, t, weapon);
            PlayerMelee.baneSlowness(t, weapon);
            setLastHurtMob(t);
            playAttackSound();
        }
        return hurt;
    }

    /** Mob.playAttackSound: 때린 뒤의 소리(판다·아홀로틀·살인 토끼). */
    protected void playAttackSound() {}

    /** Mob.getMaxFallDistance: 대상이 없으면 3, 있으면 체력과 난이도에 따라. */
    public int getMaxFallDistance() {
        if (!hasTarget()) return (int) Math.floor(3.0F);
        int i = (int) (health() - maxHealth() * 0.33F);
        i -= (3 - level.difficulty()) * 4;
        if (i < 0) i = 0;
        return (int) Math.floor(i + 3.0F);
    }

    public boolean isInLiquid() { return isInWaterOrBubble() || isInLava(); }


    /** Mob.tickHeadTurn: 몸통 회전은 BodyRotationControl 이 정한다(걸음 거리 인자는 그대로). */
    @Override
    protected void tickHeadTurn(float targetBody) { bodyRotationControl.clientTick(); }

    public LookControl getLookControl() { return lookControl; }

    /** Mob.clampHeadRotationToBody: 머리를 몸에서 getMaxHeadYRot 안으로 당긴다. */
    protected void clampHeadRotationToBody() {
        float max = getMaxHeadYRot(), head = yHeadRot();
        float diff = org.domi.furnace.server.entity.ai.control.Mth.wrapDegrees(yBodyRot() - head);
        yHeadRotField(head + diff - Math.clamp(diff, -max, max));
    }

    public MoveControl getMoveControl() { return getControlledVehicle() instanceof Mob m ? m.getMoveControl() : moveControl; }

    public JumpControl getJumpControl() { return jumpControl; }

    /** 바닐라 {@code Mob.moveControl} 필드 그대로(탄 탈것 것이 아니라 이 몹의 것 — 호환 묶인 제어 보기, 2026-12-16). */
    public MoveControl moveControlField() { return moveControl; }

    /** 바닐라 {@code Mob.bodyRotationControl} 필드 그대로(호환 묶인 제어 보기). */
    public BodyRotationControl bodyRotationControlField() { return bodyRotationControl; }

    public GoalSelector goalSelector() { return goalSelector; }

    public GoalSelector targetSelector() { return targetSelector; }

    public int getHeadRotSpeed() { return 10; }

    /** Mob.onAttributeUpdated: 따라가기·유혹 거리가 바뀌면 길찾기 방문 상한을 다시 잡는다. */
    @Override
    protected void onAttributeUpdated(Attribute a) {
        super.onAttributeUpdated(a);
        if (a == Attribute.FOLLOW_RANGE || a == Attribute.TEMPT_RANGE) getNavigation().updatePathfinderMaxVisitedNodes();
    }

    public int getMaxHeadXRot() { return 40; }

    public int getMaxHeadYRot() { return 75; }

    /** 길찾기가 진행 중인가 — 아직 내비게이션이 없다. */
    public boolean navigationIsInProgress() { return getNavigation().isInProgress(); }

    @Override
    public void setSpeed(float v) {
        super.setSpeed(v);
        setZza(v);
    }

    /** 가끔(1000 중 ambientSoundTime 미만) 주변 소리를 낸다. */
    protected int ambientSoundTime;

    /** 테스트용: 기본 경험치. */
    public int xpRewardForTest() { return xpReward; }

    public int getAmbientSoundInterval() { return 80; }

    protected void resetAmbientSoundTime() { ambientSoundTime = -getAmbientSoundInterval(); }

    @Override
    public void baseTick() {
        super.baseTick();
        if (isAlive() && random.nextInt(1000) < ambientSoundTime++) {
            resetAmbientSoundTime();
            playAmbientSound();
        }
    }

    /** Mob.playAmbientSound: 주변 소리를 낸다(여우 등이 재정의). */
    public void playAmbientSound() { makeSound(getAmbientSound()); }

    @Override
    protected void playHurtSound(Damage source) {
        resetAmbientSoundTime();
        super.playHurtSound(source);
    }

    @Override
    protected boolean isEffectiveAi() { return !isNoAi(); }

    /** Paper Mob.aware: 거짓이면 AI(감지·목표·길찾기·이동·시선)를 건너뛰고 점프 제어만 돈다(Bukkit.Aware — 기본 참, 거짓일 때만 저장). */
    public boolean aware = true;
    /** furnace.yml mobs.spawner-nerfed-mobs-should-jump 를 켠 때만: aware 가 거짓이어도 도는 뜨기 목표. */
    public org.domi.furnace.server.entity.ai.goal.FloatGoal nerfedFloat;

    /** Mob.customServerAiStep(vanilla fm — serverAiStep): 감지 → 목표 선택(2틱에 한 번만 전체) → 내비게이션 → 몹 틱 → 제어 순. */
    @Override
    protected final void serverAiStep() {
        noActionTime++;
        if (!aware) {
            if (nerfedFloat != null && nerfedFloat.canUse()) nerfedFloat.tick();
            jumpControl.tick();
            return;
        }
        seenTargets.clear();
        unseenTargets.clear();
        int i = tickCount + id();
        if (i % 2 != 0 && tickCount > 1) {
            targetSelector.tickRunningGoals(false);
            goalSelector.tickRunningGoals(false);
        } else {
            targetSelector.tick();
            goalSelector.tick();
        }
        navigation.tick();
        customServerAiStep();
        moveControl.tick();
        lookControl.tick();
        jumpControl.tick();
        // TODO(디버그 정보): sendDebugPackets
    }

    protected void customServerAiStep() {}

    @Override
    public void virtualCall(String method) {
        if (method.equals("customServerAiStep")) customServerAiStep();
        else super.virtualCall(method);
    }

    /** Paper Mob.inactiveTick: 활성 범위 밖이면 목표 선택·표적 선택을 각자 3번에 한 번만 돌린다. */
    @Override
    public void inactiveTick() {
        super.inactiveTick();
        if (goalSelector.inactiveTick()) goalSelector.tick();
        if (targetSelector.inactiveTick()) targetSelector.tick();
    }

    /** Mob.stopInPlace: 길찾기를 멈추고 이동 입력을 0 으로. */
    public void stopInPlace() {
        navigation.stop();
        setXxa(0.0F);
        setYya(0.0F);
        setSpeed(0.0F);
        setDeltaMovement(0.0, 0.0, 0.0);
    }




    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(DATA_MOB_FLAGS, SetEntityData.SERIALIZER_BYTE, (byte) 0);
    }

    public boolean isNoAi() { return ((Byte) entityData.get(DATA_MOB_FLAGS) & 1) != 0; }

    public void setNoAi(boolean v) {
        byte b = (Byte) entityData.get(DATA_MOB_FLAGS);
        entityData.set(DATA_MOB_FLAGS, (byte) (v ? b | 1 : b & ~1));
    }

    // ------------------------------------------------------------------ 가죽끈(btk Leashable + btp 재정의)

    /** LeashData.leashHolder(a). 플레이어 또는 매듭 등 엔티티. */
    private Rider leashHolder;
    /** LeashData.delayedLeashInfo(b): 저장에서 읽은 UUID 또는 울타리 Pos. 붙잡은 쪽이 로드되면 setLeashedTo 로 바뀐다. */
    private Object leashPending;
    /** 붙잡은 쪽이 이 region 저장소에 있는 것을 본 적이 있다. */
    private boolean holderSeenHere;

    /** isLeashed(N_): 붙잡은 쪽이 있다. */
    public boolean isLeashed() { return leashHolder != null; }

    /** mayBeLeashed(O_): 끈 정보가 있다(저장에서 읽어 아직 못 이은 것 포함). */
    public boolean mayBeLeashed() { return leashHolder != null || leashPending != null; }

    public Rider getLeashHolder() { return leashHolder; }

    @Override public Object leashPending() { return leashPending; }

    @Override
    public void leashData(Rider holder, Object pending) {
        leashHolder = holder;
        holderSeenHere = holder instanceof Entity he && level != null && level.entities().contains(he);
        leashPending = pending;
    }

    /** canBeLeashed(y): 적대 몹(Enemy)은 못 맨다. */
    public boolean canBeLeashed() { return !(this instanceof Enemy); }

    /** canHaveALeashAttachedToIt(q). */
    public boolean canHaveALeashAttachedToIt() { return canBeLeashed() && !isLeashed(); }

    static boolean holderAlive(Rider r) {
        return r instanceof Entity e ? e.isAlive() : r instanceof Player p && p.isAlive() && !p.isDisconnected();
    }

    static java.util.UUID holderUuid(Rider r) { return r instanceof Entity e ? e.uuid() : ((Player) r).uuid(); }

    /** Entity.distanceTo: float 로 계산한다. */
    static float distanceTo(Entity self, Rider o) {
        float f = (float) (self.x() - o.x()), g = (float) (self.y() - o.y()), h = (float) (self.z() - o.z());
        return (float) Math.sqrt(f * f + g * g + h * h);
    }

    @Override
    protected void removeAfterChangingDimensions() {
        if (isLeashed()) unleash(UnleashReason.UNKNOWN, false, false);
    }

    /** setLeashedTo(holder, broadcast)(b): 이으면 타고 있던 탈것에서 내린다. */
    public void setLeashedTo(Rider holder, boolean broadcast) {
        leashHolder = holder;
        holderSeenHere = holder instanceof Entity he && level.entities().contains(he);
        leashPending = null;
        if (broadcast && tracker != null) tracker.broadcast(new org.domi.furnace.server.net.protocol.play.SetEntityLink(id(), holder.id()));
        if (isPassenger()) stopRiding();
    }

    /** dropLeash(broadcast, dropItem)(a): 풀고, 끈 아이템을 떨구고, 풀렸다고 알린다. */
    public void dropLeash(boolean broadcast, boolean dropItem) {
        if (leashHolder != null) {
            leashHolder = null;
            onLeashRemoved();
            if (dropItem) spawnAtLocation(stackOf("lead"));
            if (broadcast && tracker != null) tracker.broadcast(new org.domi.furnace.server.net.protocol.play.SetEntityLink(id(), 0));
        }
    }

    /** Mob.onLeashRemoved: 끈 정보가 없어지면 제한 구역도 푼다. */
    @Override
    public void onLeashRemoved() {
        if (!mayBeLeashed()) clearRestriction();
    }

    /** leashTooFarBehaviour(z): 10칸 넘으면 끊고 이동 목표를 끈다. */
    protected void leashTooFarBehaviour() {
        unleash(UnleashReason.DISTANCE, true, true);
        goalSelector.disableControlFlag(org.domi.furnace.server.entity.ai.Goal.Flag.MOVE);
    }

    /** a(holder, dist): 거리마다 불리는 검사. false 면 이번 틱 당김 처리를 건너뛴다. */
    protected boolean checkLeashDistance(Rider holder, float dist) { return true; }

    /** elasticRangeLeashBehaviour(b): 6칸 넘으면 속도를 더한다. */
    protected void elasticRangeLeashBehaviour(Rider holder, float dist) {
        double dx = (holder.x() - x()) / dist, dy = (holder.y() - y()) / dist, dz = (holder.z() - z()) / dist;
        addDeltaMovement(Math.copySign(dx * dx * 0.4, dx), Math.copySign(dy * dy * 0.4, dy), Math.copySign(dz * dz * 0.4, dz));
    }

    /** closeRangeLeashBehaviour(b(bsr)): 기본은 아무것도 안 한다. */
    protected void closeRangeLeashBehaviour(Rider holder) {}

    /** startRiding 재정의(btp:1242): 타게 되면 끈을 푼다. */
    @Override
    public boolean startRiding(Rider v, boolean force) {
        boolean ok = super.startRiding(v, force);
        if (ok && isLeashed()) unleash(UnleashReason.UNKNOWN, true, true);
        return ok;
    }

    /** Leashable.tickLeash(b_) + restoreLeashFromSave. 서버에서 baseTick 끝에 돈다. */
    @Override
    protected void tickLeash() {
        if (leashPending != null) restoreLeashFromSave();
        if (leashHolder == null) return;
        // 다른 region 의 엔티티는 읽지 않는다. 이 region 저장소에 있는 붙잡은 쪽만 살아 있는지 본다(있다가 없어졌으면 지워지거나 떠난 것).
        if (leashHolder instanceof Entity he) {
            if (level.entities().contains(he)) {
                holderSeenHere = true;
            } else {
                if (holderSeenHere) unleashGone();
                return;
            }
        }
        if (!isAlive() || !holderAlive(leashHolder)) unleashGone();
        Rider holder = leashHolder;
        if (holder == null) return;
        if (holder instanceof Player p && !p.dimensionKey().equals(level.dimension())) return;   // 플레이어는 위치 읽기만 허용
        float dist = distanceTo(this, holder);
        if (!checkLeashDistance(holder, dist)) return;
        if (dist > level.game().d(org.domi.furnace.server.config.game.GameKeys.MAX_LEASH_DISTANCE)) {   // Paper misc.max-leash-distance
            leashTooFarBehaviour();
        } else if (dist > 6.0) {
            elasticRangeLeashBehaviour(holder, dist);
            checkSlowFallDistance();
        } else {
            closeRangeLeashBehaviour(holder);
        }
    }

    private void restoreLeashFromSave() {
        if (leashPending instanceof java.util.UUID id) {
            Rider e = level.entities().get(id);
            if (e == null) e = level.playerByUuid(id);
            if (e != null) { setLeashedTo(e, true); return; }
        } else if (leashPending instanceof Pos pos) {
            setLeashedTo(LeashFenceKnotEntity.getOrCreateKnot(level, pos), true);
            return;
        }
        if (tickCount > 100) {
            spawnAtLocation(stackOf("lead"));
            leashPending = null;
        }
    }

    @Override
    protected void addAdditionalSaveData(NbtCompound tag) {
        super.addAdditionalSaveData(tag);
        if (brain != null) tag.putCompound("Brain", brain.save());
        tag.putBoolean("CanPickUpLoot", canPickUpLoot);
        tag.putBoolean("PersistenceRequired", persistenceRequired);
        NbtCompound worn = new NbtCompound(), chances = new NbtCompound();   // EntityEquipment.CODEC·DropChances.CODEC: 빈 칸·기본 확률은 적지 않는다
        for (EquipmentSlot slot : SLOTS) {
            if (!getItemBySlot(slot).isEmpty()) worn.putCompound(slot.slotName(), ItemStackNbt.write(getItemBySlot(slot)));
            if (getEquipmentDropChance(slot) != DEFAULT_EQUIPMENT_DROP_CHANCE) chances.putFloat(slot.slotName(), getEquipmentDropChance(slot));
        }
        if (!worn.tags().isEmpty()) tag.putCompound("equipment", worn);
        if (!chances.tags().isEmpty()) tag.putCompound("drop_chances", chances);
        Object leash = Leashable.holderPluginRemoved(leashHolder) ? null : leashHolder instanceof LeashFenceKnotEntity k ? k.pos() : leashHolder != null ? holderUuid(leashHolder) : leashPending;
        if (leash instanceof java.util.UUID u) {
            NbtCompound c = new NbtCompound();
            c.putIntArray("UUID", Entity.uuidToInts(u));
            tag.putCompound("leash", c);
        } else if (leash instanceof Pos pos) {
            tag.putIntArray("leash", new int[]{pos.x(), pos.y(), pos.z()});
        }
        if (hasRestriction()) {   // 끈·영역 제한도 저장한다(home_radius·home_pos)
            tag.putInt("home_radius", restrictRadius);
            tag.putIntArray("home_pos", new int[]{restrictCenter.x(), restrictCenter.y(), restrictCenter.z()});
        }
        tag.putBoolean("LeftHanded", ((Byte) entityData.get(DATA_MOB_FLAGS) & 2) != 0);
        if (deathLootTable != null) tag.putString("DeathLootTable", deathLootTable);
        if (deathLootTableSeed != 0L) tag.putLong("DeathLootTableSeed", deathLootTableSeed);
        if (isNoAi()) tag.putBoolean("NoAI", true);
        if (!aware) tag.putBoolean("Bukkit.Aware", false);
    }

    @Override
    protected void readAdditionalSaveData(NbtCompound tag) {
        super.readAdditionalSaveData(tag);
        if (brain != null && tag.tags().get("Brain") instanceof NbtCompound b) brain.load(b);
        if (tag.contains("CanPickUpLoot")) canPickUpLoot = tag.getBoolean("CanPickUpLoot");   // Paper: 없으면 그대로(바닐라 1.21.4 는 끔)
        persistenceRequired = tag.getBoolean("PersistenceRequired");
        // 태그에 없는 칸은 비우고 확률은 기본으로 돌린다
        NbtCompound worn = tag.tags().get("equipment") instanceof NbtCompound c ? c : null;
        NbtCompound chances = tag.tags().get("drop_chances") instanceof NbtCompound c ? c : null;
        for (EquipmentSlot slot : SLOTS) {
            equipment[slot.ordinal()] = worn != null && worn.tags().get(slot.slotName()) instanceof NbtCompound c ? ItemStackNbt.read(c) : ItemStack.EMPTY;
            dropChances[slot.ordinal()] = chances != null && chances.tags().get(slot.slotName()) instanceof Number n && n.floatValue() >= 0.0F
                    ? n.floatValue() : DEFAULT_EQUIPMENT_DROP_CHANCE;
        }
        readLeash(Leashable.savedLeash(tag.tags().get("leash")));
        restrictRadius = tag.tags().get("home_radius") instanceof Number n ? n.intValue() : -1;
        if (restrictRadius >= 0) restrictCenter = tag.tags().get("home_pos") instanceof int[] a && a.length == 3 ? new Pos(a[0], a[1], a[2]) : Pos.ZERO;
        deathLootTable = tag.tags().get("DeathLootTable") instanceof String lt ? lt : null;
        deathLootTableSeed = tag.tags().get("DeathLootTableSeed") instanceof Number n ? n.longValue() : 0L;
        byte b = (byte) ((tag.getBoolean("LeftHanded") ? 2 : 0));
        entityData.set(DATA_MOB_FLAGS, b);
        setNoAi(tag.getBoolean("NoAI"));
        if (tag.tags().containsKey("Bukkit.Aware")) aware = tag.getBoolean("Bukkit.Aware");
    }

    /** getPickResult: 이 종류의 스폰 알(없는 종류는 빈 스택). */
    @Override public ItemStack pickResult() { return plainItem(type().name() + "_spawn_egg"); }

    /** Mob.jumpInLiquid: 뜨지 않는 길찾기면 0.3 만큼 밀어 올린다. */
    @Override
    protected void jumpInLiquid(boolean lava) {
        if (getNavigation().canFloat()) super.jumpInLiquid(lava);
        else setDeltaMovement(vx(), vy() + 0.3, vz());
    }
}
