// 물체 엔티티(점화된 TNT·엔드 수정)의 지금 상태 손잡이(Paper TNTPrimed·EnderCrystal 멤버용). 같은 소유 스레드 규칙을 따른다.
package org.domi.furnace.api.entity;

import java.util.UUID;
import org.domi.furnace.api.world.BlockData;
import org.domi.furnace.api.world.BlockPos;

public interface ObjectState extends EntityState {

    // ---- 점화된 TNT

    default int tntFuse() { throw new UnsupportedOperationException("tntFuse"); }

    default void setTntFuse(int ticks) { throw new UnsupportedOperationException("setTntFuse"); }

    /** 불붙인 살아있는 엔티티 UUID. 없으면 null. */
    default UUID tntSource() { throw new UnsupportedOperationException("tntSource"); }

    /** 불붙인 쪽을 바꾼다(null 이면 없앤다). 살아있는 엔티티가 아니거나 못 찾으면 없앤다. */
    default void setTntSource(UUID source) { throw new UnsupportedOperationException("setTntSource"); }

    default BlockData tntBlock() { throw new UnsupportedOperationException("tntBlock"); }

    default void setTntBlock(BlockData data) { throw new UnsupportedOperationException("setTntBlock"); }

    // ---- 엔드 수정

    default boolean crystalShowBottom() { throw new UnsupportedOperationException("crystalShowBottom"); }

    default void setCrystalShowBottom(boolean v) { throw new UnsupportedOperationException("setCrystalShowBottom"); }

    /** 빔 목표 칸. 없으면 null. */
    default BlockPos crystalBeamTarget() { throw new UnsupportedOperationException("crystalBeamTarget"); }

    default void setCrystalBeamTarget(BlockPos pos) { throw new UnsupportedOperationException("setCrystalBeamTarget"); }

    // ---- 엔더의 눈

    default int eyeDespawnTimer() { throw new UnsupportedOperationException("eyeDespawnTimer"); }

    default void setEyeDespawnTimer(int ticks) { throw new UnsupportedOperationException("setEyeDespawnTimer"); }

    default boolean eyeDropItem() { throw new UnsupportedOperationException("eyeDropItem"); }

    default void setEyeDropItem(boolean drop) { throw new UnsupportedOperationException("setEyeDropItem"); }

    default org.domi.furnace.api.item.ItemStack eyeItem() { throw new UnsupportedOperationException("eyeItem"); }

    /** 비어 있으면 엔더의 눈 기본 아이템으로 돌아간다. */
    default void setEyeItem(org.domi.furnace.api.item.ItemStack stack) { throw new UnsupportedOperationException("setEyeItem"); }

    /** 날아갈 목표 x,y,z. */
    default double[] eyeTarget() { throw new UnsupportedOperationException("eyeTarget"); }

    /** 목표 칸을 정한다. resetLife 가 참이면 수명을 0 으로 되돌리고 떨어뜨릴지를 다시 굴린다. */
    default void eyeSignalTo(BlockPos pos, boolean resetLife) { throw new UnsupportedOperationException("eyeSignalTo"); }

    // ---- 떨어진 아이템

    default org.domi.furnace.api.item.ItemStack itemStack() { throw new UnsupportedOperationException("itemStack"); }

    default void setItemStack(org.domi.furnace.api.item.ItemStack stack) { throw new UnsupportedOperationException("setItemStack"); }

    /** 스택이 지금 값과 같으면 바꾸고 참(살아있는 거울 쓰기용). */
    default boolean replaceItemStack(org.domi.furnace.api.item.ItemStack expect, org.domi.furnace.api.item.ItemStack next) { throw new UnsupportedOperationException("replaceItemStack"); }

    default int itemPickupDelay() { throw new UnsupportedOperationException("itemPickupDelay"); }

    default void setItemPickupDelay(int ticks) { throw new UnsupportedOperationException("setItemPickupDelay"); }

    default UUID itemOwner() { throw new UnsupportedOperationException("itemOwner"); }

    default void setItemOwner(UUID owner) { throw new UnsupportedOperationException("setItemOwner"); }

    default UUID itemThrower() { throw new UnsupportedOperationException("itemThrower"); }

    default void setItemThrower(UUID thrower) { throw new UnsupportedOperationException("setItemThrower"); }

    default boolean itemCanMobPickup() { throw new UnsupportedOperationException("itemCanMobPickup"); }

    default void setItemCanMobPickup(boolean v) { throw new UnsupportedOperationException("setItemCanMobPickup"); }

    /** Paper Frictional.frictionState(0 NOT_SET, 1 FALSE, 2 TRUE). */
    default int itemFrictionState() { throw new UnsupportedOperationException("itemFrictionState"); }

    default void setItemFrictionState(int state) { throw new UnsupportedOperationException("setItemFrictionState"); }

    // ---- 불길한 아이템 생성기(Paper CraftOminousItemSpawner)

    default org.domi.furnace.api.item.ItemStack ominousItem() { throw new UnsupportedOperationException("ominousItem"); }

    default void setOminousItem(org.domi.furnace.api.item.ItemStack stack) { throw new UnsupportedOperationException("setOminousItem"); }

    /** 이 틱(엔티티 나이)이 되면 아이템을 내보낸다. */
    default long ominousSpawnItemAfterTicks() { throw new UnsupportedOperationException("ominousSpawnItemAfterTicks"); }

    default void setOminousSpawnItemAfterTicks(long ticks) { throw new UnsupportedOperationException("setOminousSpawnItemAfterTicks"); }

    default boolean itemUnlimitedLifetime() { throw new UnsupportedOperationException("itemUnlimitedLifetime"); }

    /** 끄면 나이를 지금까지 산 틱으로 되돌린다(Paper). */
    default void setItemUnlimitedLifetime(boolean v) { throw new UnsupportedOperationException("setItemUnlimitedLifetime"); }

    /** 나이(틱) 직접 쓰기: willAge 쪽 Paper 값(0 또는 -32768)용. */
    default void setItemAge(int age) { throw new UnsupportedOperationException("setItemAge"); }

    default int itemHealth() { throw new UnsupportedOperationException("itemHealth"); }

    default void setItemHealth(int health) { throw new UnsupportedOperationException("setItemHealth"); }

    // ---- 떨어지는 블록

    default BlockData fallingBlock() { throw new UnsupportedOperationException("fallingBlock"); }

    /** 블록 상태를 바꾼다(타일 데이터는 비운다). 바뀌었으면 보는 사람에게 다시 스폰한다. */
    default void setFallingBlock(BlockData data) { throw new UnsupportedOperationException("setFallingBlock"); }

    /** 내려앉은 뒤 블록 엔티티에 덮을 데이터. 없으면 null. */
    default org.domi.furnace.api.nbt.NbtCompound fallingTileData() { throw new UnsupportedOperationException("fallingTileData"); }

    default void setFallingTileData(org.domi.furnace.api.nbt.NbtCompound tag) { throw new UnsupportedOperationException("setFallingTileData"); }

    default boolean fallingDropItem() { throw new UnsupportedOperationException("fallingDropItem"); }

    default void setFallingDropItem(boolean v) { throw new UnsupportedOperationException("setFallingDropItem"); }

    default boolean fallingCancelDrop() { throw new UnsupportedOperationException("fallingCancelDrop"); }

    default void setFallingCancelDrop(boolean v) { throw new UnsupportedOperationException("setFallingCancelDrop"); }

    default boolean fallingHurtEntities() { throw new UnsupportedOperationException("fallingHurtEntities"); }

    default void setFallingHurtEntities(boolean v) { throw new UnsupportedOperationException("setFallingHurtEntities"); }

    default float fallingDamagePerBlock() { throw new UnsupportedOperationException("fallingDamagePerBlock"); }

    /** 0 보다 크면 피해 주기도 켠다(Paper). */
    default void setFallingDamagePerBlock(float damage) { throw new UnsupportedOperationException("setFallingDamagePerBlock"); }

    default int fallingMaxDamage() { throw new UnsupportedOperationException("fallingMaxDamage"); }

    /** 0 보다 크면 피해 주기도 켠다(Paper). */
    default void setFallingMaxDamage(int damage) { throw new UnsupportedOperationException("setFallingMaxDamage"); }

    default boolean fallingAutoExpire() { throw new UnsupportedOperationException("fallingAutoExpire"); }

    default void setFallingAutoExpire(boolean v) { throw new UnsupportedOperationException("setFallingAutoExpire"); }

    // ---- 걸이(액자·그림) — 방향은 Direction 서수(0 DOWN·1 UP·2 NORTH·3 SOUTH·4 WEST·5 EAST)

    default int hangingDirection() { throw new UnsupportedOperationException("hangingDirection"); }

    /** Paper CraftHanging.setFacingDirection: force 가 아니고 못 붙으면 되돌리고 false. */
    default boolean setHangingDirection(int direction, boolean force) { throw new UnsupportedOperationException("setHangingDirection"); }

    // ---- 액자

    default org.domi.furnace.api.item.ItemStack frameItem() { throw new UnsupportedOperationException("frameItem"); }

    default void setFrameItem(org.domi.furnace.api.item.ItemStack stack, boolean playSound) { throw new UnsupportedOperationException("setFrameItem"); }

    default int frameRotation() { throw new UnsupportedOperationException("frameRotation"); }

    default void setFrameRotation(int rotation) { throw new UnsupportedOperationException("setFrameRotation"); }

    default float frameDropChance() { throw new UnsupportedOperationException("frameDropChance"); }

    default void setFrameDropChance(float chance) { throw new UnsupportedOperationException("setFrameDropChance"); }

    default boolean frameFixed() { throw new UnsupportedOperationException("frameFixed"); }

    default void setFrameFixed(boolean fixed) { throw new UnsupportedOperationException("setFrameFixed"); }

    // ---- 그림

    /** 그림 종류의 이름(예 minecraft:kebab). */
    default String paintingVariant() { throw new UnsupportedOperationException("paintingVariant"); }

    /** Paper CraftPainting.setArt: force 가 아니고 못 붙으면 되돌리고 false. */
    default boolean setPaintingVariant(String variant, boolean force) { throw new UnsupportedOperationException("setPaintingVariant"); }
}
