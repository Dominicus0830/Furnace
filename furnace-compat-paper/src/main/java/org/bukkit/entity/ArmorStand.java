package org.bukkit.entity;

/**
 * 갑옷 거치대. 플래그는 엔티티를 가진 region 스레드에서 지금 값을 읽고 쓴다(Entity 의 스레드 규칙).
 * 장비·자세(EulerAngle)·장비 잠금·canMove·canTick 은 아직 없다.
 */
public interface ArmorStand extends LivingEntity {

    boolean hasBasePlate();

    void setBasePlate(boolean basePlate);

    /** 보이는가(NBT Invisible 의 반대). */
    boolean isVisible();

    void setVisible(boolean visible);

    boolean hasArms();

    void setArms(boolean arms);

    boolean isSmall();

    void setSmall(boolean small);

    /** 마커: 판정 상자가 없다(클릭·충돌 안 됨). */
    boolean isMarker();

    void setMarker(boolean marker);

    // ---- 자세(Bukkit 은 라디안 EulerAngle, Paper 는 도 Rotations — 바닐라 값은 도)

    org.bukkit.util.EulerAngle getBodyPose();

    void setBodyPose(org.bukkit.util.EulerAngle pose);

    org.bukkit.util.EulerAngle getLeftArmPose();

    void setLeftArmPose(org.bukkit.util.EulerAngle pose);

    org.bukkit.util.EulerAngle getRightArmPose();

    void setRightArmPose(org.bukkit.util.EulerAngle pose);

    org.bukkit.util.EulerAngle getLeftLegPose();

    void setLeftLegPose(org.bukkit.util.EulerAngle pose);

    org.bukkit.util.EulerAngle getRightLegPose();

    void setRightLegPose(org.bukkit.util.EulerAngle pose);

    org.bukkit.util.EulerAngle getHeadPose();

    void setHeadPose(org.bukkit.util.EulerAngle pose);

    io.papermc.paper.math.Rotations getBodyRotations();

    void setBodyRotations(io.papermc.paper.math.Rotations rotations);

    io.papermc.paper.math.Rotations getLeftArmRotations();

    void setLeftArmRotations(io.papermc.paper.math.Rotations rotations);

    io.papermc.paper.math.Rotations getRightArmRotations();

    void setRightArmRotations(io.papermc.paper.math.Rotations rotations);

    io.papermc.paper.math.Rotations getLeftLegRotations();

    void setLeftLegRotations(io.papermc.paper.math.Rotations rotations);

    io.papermc.paper.math.Rotations getRightLegRotations();

    void setRightLegRotations(io.papermc.paper.math.Rotations rotations);

    io.papermc.paper.math.Rotations getHeadRotations();

    void setHeadRotations(io.papermc.paper.math.Rotations rotations);

    // ---- 장비

    @Override
    org.bukkit.inventory.EntityEquipment getEquipment();

    @Deprecated
    org.bukkit.inventory.ItemStack getItemInHand();

    @Deprecated
    void setItemInHand(org.bukkit.inventory.ItemStack item);

    @Deprecated
    org.bukkit.inventory.ItemStack getBoots();

    @Deprecated
    void setBoots(org.bukkit.inventory.ItemStack item);

    @Deprecated
    org.bukkit.inventory.ItemStack getLeggings();

    @Deprecated
    void setLeggings(org.bukkit.inventory.ItemStack item);

    @Deprecated
    org.bukkit.inventory.ItemStack getChestplate();

    @Deprecated
    void setChestplate(org.bukkit.inventory.ItemStack item);

    @Deprecated
    org.bukkit.inventory.ItemStack getHelmet();

    @Deprecated
    void setHelmet(org.bukkit.inventory.ItemStack item);

    /** BODY 면 IllegalArgumentException("Cannot get body item"). */
    org.bukkit.inventory.ItemStack getItem(org.bukkit.inventory.EquipmentSlot slot);

    void setItem(org.bukkit.inventory.EquipmentSlot slot, org.bukkit.inventory.ItemStack item);

    // ---- 잠긴 칸(바닐라 DisabledSlots)

    java.util.Set<org.bukkit.inventory.EquipmentSlot> getDisabledSlots();

    /** 보조 손은 건너뛴다(Paper). 칸마다 막힘·꺼내기·넣기 셋 다 잠근다. */
    void setDisabledSlots(org.bukkit.inventory.EquipmentSlot... slots);

    void addDisabledSlots(org.bukkit.inventory.EquipmentSlot... slots);

    void removeDisabledSlots(org.bukkit.inventory.EquipmentSlot... slots);

    /** 바닐라 isDisabled: 잠겼거나 팔이 없는데 손 칸이다. */
    boolean isSlotDisabled(org.bukkit.inventory.EquipmentSlot slot);

    void addEquipmentLock(org.bukkit.inventory.EquipmentSlot slot, LockType lockType);

    void removeEquipmentLock(org.bukkit.inventory.EquipmentSlot slot, LockType lockType);

    boolean hasEquipmentLock(org.bukkit.inventory.EquipmentSlot slot, LockType lockType);

    // ---- Paper 움직임·틱 끄기

    boolean canMove();

    void setCanMove(boolean move);

    boolean canTick();

    void setCanTick(boolean tick);

    /** 잠금 종류(비트 = 칸 번호 + 순서 × 8). */
    enum LockType {
        ADDING_OR_CHANGING,
        REMOVING_OR_CHANGING,
        ADDING
    }
}
