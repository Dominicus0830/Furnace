package org.bukkit.entity;

import java.util.Collection;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

/** 살아 있는 엔티티. 효과·AI·밀림은 엔티티를 가진 region 스레드에서 지금 값을 읽고 쓴다(Entity 의 스레드 규칙과 같다). */
public interface LivingEntity extends Entity, io.papermc.paper.entity.Frictional, org.bukkit.attribute.Attributable, Damageable, org.bukkit.projectiles.ProjectileSource {

    // getHealth·getMaxHealth·setHealth 는 Paper 처럼 Damageable 에 선언돼 있다.

    /** Paper 는 LivingEntity 에 다시 선언한다(Entity 의 것과 같다). */
    @Override
    boolean isInvisible();

    @Override
    void setInvisible(boolean invisible);

    /** 주 손을 휘두른다(보는 플레이어와 본인에게 animate). */
    void swingMainHand();

    void swingOffHand();

    /** HAND 면 주 손, OFF_HAND 면 보조 손, 그 밖(null 포함)은 IllegalArgumentException(Paper 문구). */
    default void swingHand(org.bukkit.inventory.EquipmentSlot hand) {
        String message = String.format("Expected a valid hand, got \"%s\" instead!", hand);
        if (hand == null || !hand.isHand()) throw new IllegalArgumentException(message);
        if (hand == org.bukkit.inventory.EquipmentSlot.HAND) swingMainHand();
        else swingOffHand();
    }

    /** 맞는 흔들림 애니메이션(yaw 0 = 앞에서 맞음)을 보여 준다. 피해는 없다. */
    void playHurtAnimation(float yaw);

    /** 마지막으로 맞은 방향(도). 플레이어가 아니면 0. */
    float getHurtDirection();

    /** 마지막으로 맞은 방향을 넣는다. 플레이어가 아니면 UnsupportedOperationException. */
    @Deprecated
    void setHurtDirection(float hurtDirection);

    /** 밀림 예외 목록. 살아 있는 목록이라 더하고 빼면 곧바로 듣는다. */
    @org.jetbrains.annotations.NotNull
    java.util.Set<java.util.UUID> getCollidableExemptions();

    /** 이 칸의 장비가 부서지는 모습을 보는 플레이어 모두에게 보낸다(아이템은 그대로). */
    void broadcastSlotBreak(@org.jetbrains.annotations.NotNull org.bukkit.inventory.EquipmentSlot slot);

    /** 이 칸의 장비가 부서지는 모습을 그 플레이어들에게만 보낸다. */
    void broadcastSlotBreak(@org.jetbrains.annotations.NotNull org.bukkit.inventory.EquipmentSlot slot, @org.jetbrains.annotations.NotNull java.util.Collection<Player> players);

    /** 아이템 묶음 전체를 줍는 모습. */
    default void playPickupItemAnimation(@org.jetbrains.annotations.NotNull Item item) { playPickupItemAnimation(item, item.getItemStack().getAmount()); }

    /** 이 생물이 그 아이템을 줍는 모습을 보여 준다(아이템은 그대로 남는다). */
    void playPickupItemAnimation(@org.jetbrains.annotations.NotNull Item item, int quantity);

    /** 대상을 때린다(플레이어는 근접 공격, 몹은 doHurtTarget). */
    void attack(Entity target);

    /** 장비 칸(Paper: 플레이어는 인벤토리, 그 밖은 엔티티 장비). */
    org.bukkit.inventory.EntityEquipment getEquipment();

    /** 효과를 건다(바닐라 addEffect — 더 센·더 긴 쪽으로 갱신). Paper 처럼 늘 true. */
    boolean addPotionEffect(PotionEffect effect);

    /** @deprecated force 는 쓰지 않는다(Paper 와 같다). */
    @Deprecated
    boolean addPotionEffect(PotionEffect effect, boolean force);

    boolean addPotionEffects(Collection<PotionEffect> effects);

    boolean hasPotionEffect(PotionEffectType type);

    /** 걸린 그 종류의 효과(없으면 null). */
    PotionEffect getPotionEffect(PotionEffectType type);

    void removePotionEffect(PotionEffectType type);

    Collection<PotionEffect> getActivePotionEffects();

    /** 모든 효과를 지운다. 지운 것이 있으면 true. */
    boolean clearActivePotionEffects();

    /** AI 를 켜고 끈다(몹만 — 다른 엔티티는 아무 일도 없다, Paper 와 같다). */
    void setAI(boolean ai);

    /** AI 가 켜져 있는가(몹이 아니면 false). */
    boolean hasAI();

    /** 다른 엔티티에 밀리고 미는가(저장되지 않는다). */
    void setCollidable(boolean collidable);

    boolean isCollidable();

    /** Paper: generic 피해를 받을 때 나는 소리(없으면 null). */
    org.bukkit.Sound getHurtSound();

    /** Paper: 죽을 때 소리(없으면 null). */
    org.bukkit.Sound getDeathSound();

    org.bukkit.Sound getDrinkingSound(org.bukkit.inventory.ItemStack itemStack);

    org.bukkit.Sound getEatingSound(org.bukkit.inventory.ItemStack itemStack);

    org.bukkit.inventory.ItemStack damageItemStack(org.bukkit.inventory.ItemStack stack, int amount);

    void damageItemStack(org.bukkit.inventory.EquipmentSlot slot, int amount);

    /** Paper: 떨어진 높이(칸)에 맞는 낙하 소리 — 4 칸 넘으면 큰 소리. */
    org.bukkit.Sound getFallDamageSound(int fallHeight);

    org.bukkit.Sound getFallDamageSoundSmall();

    org.bukkit.Sound getFallDamageSoundBig();

    /** Paper 1.21.1: 이 엔티티가 그 장비 칸을 쓸 수 있는가(바닐라 LivingEntity.canUseSlot). */
    boolean canUseEquipmentSlot(org.bukkit.inventory.EquipmentSlot slot);

    /** Paper: 시선 방향 maxDistance(1~120) 안에서 처음 맞는 엔티티(블록에 가리면 null). */
    default org.bukkit.entity.Entity getTargetEntity(int maxDistance) { return getTargetEntity(maxDistance, false); }

    org.bukkit.entity.Entity getTargetEntity(int maxDistance, boolean ignoreBlocks);

    @Deprecated(forRemoval = true)
    default com.destroystokyo.paper.entity.TargetEntityInfo getTargetEntityInfo(int maxDistance) { return getTargetEntityInfo(maxDistance, false); }

    @Deprecated(forRemoval = true)
    com.destroystokyo.paper.entity.TargetEntityInfo getTargetEntityInfo(int maxDistance, boolean ignoreBlocks);

    default org.bukkit.util.RayTraceResult rayTraceEntities(int maxDistance) { return rayTraceEntities(maxDistance, false); }

    org.bukkit.util.RayTraceResult rayTraceEntities(int maxDistance, boolean ignoreBlocks);

    /** Paper: 두뇌 기억 읽기(등록되지 않았거나 비었으면 null). 몹이 아닌 생물은 늘 null. */
    <T> T getMemory(org.bukkit.entity.memory.MemoryKey<T> memoryKey);

    /** Paper: 두뇌 기억 쓰기(null 이면 지움, 등록되지 않은 기억은 무시). */
    <T> void setMemory(org.bukkit.entity.memory.MemoryKey<T> memoryKey, T memoryValue);

    /** 지금 자세의 눈 높이(웅크리면 낮다). */
    double getEyeHeight();

    /** Paper 와 같이 ignorePose 는 보지 않는다. */
    double getEyeHeight(boolean ignorePose);

    /** 발 위치에 눈 높이를 더한 위치(바라보는 방향 그대로). */
    org.bukkit.Location getEyeLocation();

    /** 멀리 떨어지면 사라질 수 있는가(Paper: 몹이고 PersistenceRequired 가 아닐 때만 true). */
    boolean getRemoveWhenFarAway();

    /** 멀리 떨어지면 사라질 수 있게 한다(몹만 — 다른 엔티티는 아무 일도 없다). */
    void setRemoveWhenFarAway(boolean remove);

    // ---- 공기·무적·피해(Paper)

    /** 바닐라 LivingEntity.knockback 처럼 밀친다(넉백 저항 적용). */
    void knockback(double strength, double directionX, double directionZ);

    int getRemainingAir();

    void setRemainingAir(int ticks);

    int getMaximumAir();

    void setMaximumAir(int ticks);

    int getNoDamageTicks();

    void setNoDamageTicks(int ticks);

    int getMaximumNoDamageTicks();

    void setMaximumNoDamageTicks(int ticks);

    double getLastDamage();

    void setLastDamage(double damage);

    /** 처치 공로를 가진 플레이어(없으면 null). */
    Player getKiller();

    void setKiller(Player killer);

    // ---- 움직임 상태

    boolean isGliding();

    void setGliding(boolean gliding);

    boolean isSwimming();

    void setSwimming(boolean swimming);

    boolean isSleeping();

    /** 아이템을 쓰는 중인가(Paper CraftLivingEntity: getHandle().isUsingItem()). */
    boolean isHandRaised();

    boolean isClimbing();

    boolean isJumping();

    void setJumping(boolean jumping);

    boolean getCanPickupItems();

    void setCanPickupItems(boolean pickup);

    boolean canBreatheUnderwater();

    int getShieldBlockingDelay();

    void setShieldBlockingDelay(int delay);

    // ---- 몸에 박힌 화살·벌침(Paper)

    /** 다음 화살이 빠질 때까지 남은 틱(바닐라 removeArrowTime). */
    int getArrowCooldown();

    void setArrowCooldown(int ticks);

    /** 몸에 박힌 화살 수. */
    int getArrowsInBody();

    /** getArrowsInBody 와 같다(Spigot 이름). */
    int getArrowsStuck();

    void setArrowsStuck(int arrows);

    /** 0 이상. 화살 수 변경 이벤트를 낸다(fireEvent 가 거짓이면 엔티티 데이터만 바꾼다). */
    default void setArrowsInBody(int count) { setArrowsInBody(count, true); }

    void setArrowsInBody(int count, boolean fireEvent);

    /** 다음 화살이 빠질 때까지 남은 틱(getArrowCooldown 과 같다). */
    int getNextArrowRemoval();

    /** 0 이상이어야 한다. */
    void setNextArrowRemoval(int ticks);

    int getBeeStingersInBody();

    /** 0 이상이어야 한다. */
    void setBeeStingersInBody(int count);

    int getBeeStingerCooldown();

    void setBeeStingerCooldown(int ticks);

    int getNextBeeStingerRemoval();

    /** 0 이상이어야 한다. */
    void setNextBeeStingerRemoval(int ticks);

    // ---- 행동 시간·몸 방향·이동 입력·급류(Paper)

    /** 아무 행동 없이 지난 틱(바닐라 noActionTime). */
    int getNoActionTicks();

    /** 0 이상이어야 한다. */
    void setNoActionTicks(int ticks);

    float getBodyYaw();

    void setBodyYaw(float bodyYaw);

    /** 이동 입력: 앞(zza)·옆(xxa)·위(yya). */
    float getForwardsMovement();

    float getSidewaysMovement();

    float getUpwardsMovement();

    boolean isRiptiding();

    void setRiptiding(boolean riptiding);

    /** Paper CraftLivingEntity 는 목줄이 없는 생물로 늘 false 를 돌려준다. */
    boolean isLeashed();

    /** Paper CraftLivingEntity 는 목줄을 못 맨다: 늘 false. */
    boolean setLeashHolder(Entity holder);

    /** Paper CraftLivingEntity 는 목줄이 없는 생물이라 늘 IllegalStateException("Entity not leashed"). */
    Entity getLeashHolder() throws IllegalStateException;

    // ---- 쓰는 중인 아이템(Paper)

    boolean hasActiveItem();

    /** 쓰는 아이템(쓰지 않으면 빈 칸). */
    org.bukkit.inventory.ItemStack getActiveItem();

    /** 쓰는 손(쓰지 않으면 HAND). */
    org.bukkit.inventory.EquipmentSlot getActiveItemHand();

    /** 쓰기 시작한 뒤 지난 틱. */
    int getActiveItemUsedTime();

    /** 쓰는 아이템의 남은 틱. */
    int getActiveItemRemainingTime();

    /** 0 이상, 쓰는 아이템의 사용 시간 이하여야 한다. */
    void setActiveItemRemainingTime(int ticks);

    void clearActiveItem();

    /** HAND 또는 OFF_HAND 만. 손이 비었거나 이미 쓰는 중이면 아무 일도 없다. */
    void startUsingItem(org.bukkit.inventory.EquipmentSlot hand);

    void completeUsingActiveItem();

    /** @deprecated Paper 는 getActiveItem 을 쓰라고 한다. 쓰지 않으면 null. */
    @Deprecated
    org.bukkit.inventory.ItemStack getItemInUse();

    /** @deprecated Paper 이름 그대로 남은 틱을 돌려준다(getActiveItemRemainingTime 과 같다). */
    @Deprecated
    int getItemInUseTicks();

    /** @deprecated 남은 틱을 그대로 정한다. */
    @Deprecated
    void setItemInUseTicks(int ticks);

    /** @deprecated getActiveItemHand 와 같다. */
    @Deprecated
    default org.bukkit.inventory.EquipmentSlot getHandRaised() { return getActiveItemHand(); }

    /** @deprecated getActiveItemUsedTime 과 같다. */
    @Deprecated
    default int getHandRaisedTime() { return getActiveItemUsedTime(); }

    /** @deprecated getActiveItemRemainingTime 과 같다. */
    @Deprecated
    default int getItemUseRemainingTime() { return getActiveItemRemainingTime(); }

    // ---- 시선(Paper)

    /** 눈에서 바라보는 쪽으로 블록 광선(유체 무시). */
    org.bukkit.util.RayTraceResult rayTraceBlocks(double maxDistance);

    org.bukkit.util.RayTraceResult rayTraceBlocks(double maxDistance, org.bukkit.FluidCollisionMode fluidCollisionMode);

    /** 시선 위 블록들(투명 집합이 null 이면 공기만 투명). 최대 거리는 120 으로 잘린다. */
    java.util.List<org.bukkit.block.Block> getLineOfSight(java.util.Set<org.bukkit.Material> transparent, int maxDistance);

    org.bukkit.block.Block getTargetBlock(java.util.Set<org.bukkit.Material> transparent, int maxDistance);

    java.util.List<org.bukkit.block.Block> getLastTwoTargetBlocks(java.util.Set<org.bukkit.Material> transparent, int maxDistance);

    /** @deprecated Paper 1.21.1 은 태그를 쓰라며 UnsupportedOperationException 을 던진다. */
    @Deprecated
    EntityCategory getCategory();

    org.bukkit.block.Block getTargetBlockExact(int maxDistance);

    org.bukkit.block.Block getTargetBlockExact(int maxDistance, org.bukkit.FluidCollisionMode fluidCollisionMode);

    default org.bukkit.block.Block getTargetBlock(int maxDistance) { return getTargetBlock(maxDistance, com.destroystokyo.paper.block.TargetBlockInfo.FluidMode.NEVER); }

    org.bukkit.block.Block getTargetBlock(int maxDistance, com.destroystokyo.paper.block.TargetBlockInfo.FluidMode fluidMode);

    default org.bukkit.block.BlockFace getTargetBlockFace(int maxDistance) { return getTargetBlockFace(maxDistance, org.bukkit.FluidCollisionMode.NEVER); }

    org.bukkit.block.BlockFace getTargetBlockFace(int maxDistance, com.destroystokyo.paper.block.TargetBlockInfo.FluidMode fluidMode);

    org.bukkit.block.BlockFace getTargetBlockFace(int maxDistance, org.bukkit.FluidCollisionMode fluidMode);

    default com.destroystokyo.paper.block.TargetBlockInfo getTargetBlockInfo(int maxDistance) {
        return getTargetBlockInfo(maxDistance, com.destroystokyo.paper.block.TargetBlockInfo.FluidMode.NEVER);
    }

    com.destroystokyo.paper.block.TargetBlockInfo getTargetBlockInfo(int maxDistance, com.destroystokyo.paper.block.TargetBlockInfo.FluidMode fluidMode);

    /** 눈과 그 엔티티의 눈 사이가 충돌 모양으로 막히지 않았는가(바닐라 hasLineOfSight — 128 블록 넘거나 다른 월드면 false). */
    boolean hasLineOfSight(Entity other);

    boolean hasLineOfSight(org.bukkit.Location location);
}
