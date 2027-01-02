package org.bukkit.craftbukkit.entity;

import org.bukkit.entity.ArmorStand;
import org.domi.furnace.api.entity.ArmorStandState;
import org.domi.furnace.compat.paper.EntityStates;

/** 갑옷 거치대. 플래그는 Furnace ArmorStandState 로 지금 값을 읽고 쓴다(소유 스레드 규칙은 CraftEntity 와 같다). */
public class CraftArmorStand extends CraftLivingEntity implements ArmorStand {

    /** 호환 모듈 전용(Compat 캐시가 만든다). */
    public CraftArmorStand(org.domi.furnace.api.entity.LivingEntity handle) { super(handle); }

    /** Paper {@code CraftArmorStand(server, entity)}. */
    public CraftArmorStand(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.decoration.ArmorStand entity) { super(server, entity); }

    @Override
    public boolean hasBasePlate() { return EntityStates.read(furnaceHandle(), ArmorStandState.class, ArmorStandState::hasBasePlate, true, "ArmorStand#hasBasePlate"); }

    @Override
    public void setBasePlate(boolean basePlate) { EntityStates.write(furnaceHandle(), ArmorStandState.class, s -> s.setBasePlate(basePlate), "ArmorStand#setBasePlate"); }

    /** Paper 처럼 중력을 끄면 물리도 끈다(갑옷 거치대만의 규칙 — 켜면 마커여도 물리를 켠다). */
    @Override
    public void setGravity(boolean gravity) {
        EntityStates.write(furnaceHandle(), ArmorStandState.class, s -> {
            s.setNoGravity(!gravity);
            s.setNoPhysics(!gravity);
        }, "ArmorStand#setGravity");
    }

    @Override
    public boolean isVisible() { return EntityStates.read(furnaceHandle(), ArmorStandState.class, s -> !s.isInvisible(), true, "ArmorStand#isVisible"); }

    @Override
    public void setVisible(boolean visible) { EntityStates.write(furnaceHandle(), ArmorStandState.class, s -> s.setInvisible(!visible), "ArmorStand#setVisible"); }

    @Override
    public boolean hasArms() { return EntityStates.read(furnaceHandle(), ArmorStandState.class, ArmorStandState::hasArms, false, "ArmorStand#hasArms"); }

    @Override
    public void setArms(boolean arms) { EntityStates.write(furnaceHandle(), ArmorStandState.class, s -> s.setArms(arms), "ArmorStand#setArms"); }

    @Override
    public boolean isSmall() { return EntityStates.read(furnaceHandle(), ArmorStandState.class, ArmorStandState::isSmall, false, "ArmorStand#isSmall"); }

    @Override
    public void setSmall(boolean small) { EntityStates.write(furnaceHandle(), ArmorStandState.class, s -> s.setSmall(small), "ArmorStand#setSmall"); }

    @Override
    public boolean isMarker() { return EntityStates.read(furnaceHandle(), ArmorStandState.class, ArmorStandState::isMarker, false, "ArmorStand#isMarker"); }

    @Override
    public void setMarker(boolean marker) { EntityStates.write(furnaceHandle(), ArmorStandState.class, s -> s.setMarker(marker), "ArmorStand#setMarker"); }

    // ---- 자세(Paper fromNMS·toNMS: 바닐라 도 ↔ Bukkit 라디안, Paper Rotations 는 도 그대로)

    private float[] pose(int index, String what) {
        return EntityStates.read(furnaceHandle(), ArmorStandState.class, s -> s.pose(index), DEFAULT_POSES[index], what);
    }

    private void setPose(int index, double x, double y, double z, String what) {
        float fx = (float) x, fy = (float) y, fz = (float) z;
        EntityStates.write(furnaceHandle(), ArmorStandState.class, s -> s.setPose(index, fx, fy, fz), what);
    }

    /** 바닐라 ArmorStand 기본 자세(도). */
    private static final float[][] DEFAULT_POSES = {
            {0.0F, 0.0F, 0.0F}, {0.0F, 0.0F, 0.0F}, {-10.0F, 0.0F, -10.0F}, {-15.0F, 0.0F, 10.0F}, {-1.0F, 0.0F, -1.0F}, {1.0F, 0.0F, 1.0F}};

    private org.bukkit.util.EulerAngle angle(int index, String what) {
        float[] r = pose(index, what);
        return new org.bukkit.util.EulerAngle(Math.toRadians(r[0]), Math.toRadians(r[1]), Math.toRadians(r[2]));
    }

    private void setAngle(int index, org.bukkit.util.EulerAngle pose, String what) {
        setPose(index, (float) Math.toDegrees(pose.getX()), (float) Math.toDegrees(pose.getY()), (float) Math.toDegrees(pose.getZ()), what);
    }

    private io.papermc.paper.math.Rotations rotations(int index, String what) {
        float[] r = pose(index, what);
        return io.papermc.paper.math.Rotations.ofDegrees(r[0], r[1], r[2]);
    }

    private void setRotations(int index, io.papermc.paper.math.Rotations rot, String what) { setPose(index, rot.x(), rot.y(), rot.z(), what); }

    @Override
    public org.bukkit.util.EulerAngle getBodyPose() { return angle(ArmorStandState.POSE_BODY, "ArmorStand#getBodyPose"); }

    @Override
    public void setBodyPose(org.bukkit.util.EulerAngle pose) { setAngle(ArmorStandState.POSE_BODY, pose, "ArmorStand#setBodyPose"); }

    @Override
    public org.bukkit.util.EulerAngle getLeftArmPose() { return angle(ArmorStandState.POSE_LEFT_ARM, "ArmorStand#getLeftArmPose"); }

    @Override
    public void setLeftArmPose(org.bukkit.util.EulerAngle pose) { setAngle(ArmorStandState.POSE_LEFT_ARM, pose, "ArmorStand#setLeftArmPose"); }

    @Override
    public org.bukkit.util.EulerAngle getRightArmPose() { return angle(ArmorStandState.POSE_RIGHT_ARM, "ArmorStand#getRightArmPose"); }

    @Override
    public void setRightArmPose(org.bukkit.util.EulerAngle pose) { setAngle(ArmorStandState.POSE_RIGHT_ARM, pose, "ArmorStand#setRightArmPose"); }

    @Override
    public org.bukkit.util.EulerAngle getLeftLegPose() { return angle(ArmorStandState.POSE_LEFT_LEG, "ArmorStand#getLeftLegPose"); }

    @Override
    public void setLeftLegPose(org.bukkit.util.EulerAngle pose) { setAngle(ArmorStandState.POSE_LEFT_LEG, pose, "ArmorStand#setLeftLegPose"); }

    @Override
    public org.bukkit.util.EulerAngle getRightLegPose() { return angle(ArmorStandState.POSE_RIGHT_LEG, "ArmorStand#getRightLegPose"); }

    @Override
    public void setRightLegPose(org.bukkit.util.EulerAngle pose) { setAngle(ArmorStandState.POSE_RIGHT_LEG, pose, "ArmorStand#setRightLegPose"); }

    @Override
    public org.bukkit.util.EulerAngle getHeadPose() { return angle(ArmorStandState.POSE_HEAD, "ArmorStand#getHeadPose"); }

    @Override
    public void setHeadPose(org.bukkit.util.EulerAngle pose) { setAngle(ArmorStandState.POSE_HEAD, pose, "ArmorStand#setHeadPose"); }

    @Override
    public io.papermc.paper.math.Rotations getBodyRotations() { return rotations(ArmorStandState.POSE_BODY, "ArmorStand#getBodyRotations"); }

    @Override
    public void setBodyRotations(io.papermc.paper.math.Rotations rotations) { setRotations(ArmorStandState.POSE_BODY, rotations, "ArmorStand#setBodyRotations"); }

    @Override
    public io.papermc.paper.math.Rotations getLeftArmRotations() { return rotations(ArmorStandState.POSE_LEFT_ARM, "ArmorStand#getLeftArmRotations"); }

    @Override
    public void setLeftArmRotations(io.papermc.paper.math.Rotations rotations) { setRotations(ArmorStandState.POSE_LEFT_ARM, rotations, "ArmorStand#setLeftArmRotations"); }

    @Override
    public io.papermc.paper.math.Rotations getRightArmRotations() { return rotations(ArmorStandState.POSE_RIGHT_ARM, "ArmorStand#getRightArmRotations"); }

    @Override
    public void setRightArmRotations(io.papermc.paper.math.Rotations rotations) { setRotations(ArmorStandState.POSE_RIGHT_ARM, rotations, "ArmorStand#setRightArmRotations"); }

    @Override
    public io.papermc.paper.math.Rotations getLeftLegRotations() { return rotations(ArmorStandState.POSE_LEFT_LEG, "ArmorStand#getLeftLegRotations"); }

    @Override
    public void setLeftLegRotations(io.papermc.paper.math.Rotations rotations) { setRotations(ArmorStandState.POSE_LEFT_LEG, rotations, "ArmorStand#setLeftLegRotations"); }

    @Override
    public io.papermc.paper.math.Rotations getRightLegRotations() { return rotations(ArmorStandState.POSE_RIGHT_LEG, "ArmorStand#getRightLegRotations"); }

    @Override
    public void setRightLegRotations(io.papermc.paper.math.Rotations rotations) { setRotations(ArmorStandState.POSE_RIGHT_LEG, rotations, "ArmorStand#setRightLegRotations"); }

    @Override
    public io.papermc.paper.math.Rotations getHeadRotations() { return rotations(ArmorStandState.POSE_HEAD, "ArmorStand#getHeadRotations"); }

    @Override
    public void setHeadRotations(io.papermc.paper.math.Rotations rotations) { setRotations(ArmorStandState.POSE_HEAD, rotations, "ArmorStand#setHeadRotations"); }

    // ---- 장비(Paper: getEquipment 를 거친다)

    @Override
    public org.bukkit.inventory.EntityEquipment getEquipment() { return super.getEquipment(); }

    @Override
    public org.bukkit.inventory.ItemStack getItemInHand() { return getEquipment().getItemInHand(); }

    @Override
    public void setItemInHand(org.bukkit.inventory.ItemStack item) { getEquipment().setItemInHand(item); }

    @Override
    public org.bukkit.inventory.ItemStack getBoots() { return getEquipment().getBoots(); }

    @Override
    public void setBoots(org.bukkit.inventory.ItemStack item) { getEquipment().setBoots(item); }

    @Override
    public org.bukkit.inventory.ItemStack getLeggings() { return getEquipment().getLeggings(); }

    @Override
    public void setLeggings(org.bukkit.inventory.ItemStack item) { getEquipment().setLeggings(item); }

    @Override
    public org.bukkit.inventory.ItemStack getChestplate() { return getEquipment().getChestplate(); }

    @Override
    public void setChestplate(org.bukkit.inventory.ItemStack item) { getEquipment().setChestplate(item); }

    @Override
    public org.bukkit.inventory.ItemStack getHelmet() { return getEquipment().getHelmet(); }

    @Override
    public void setHelmet(org.bukkit.inventory.ItemStack item) { getEquipment().setHelmet(item); }

    @Override
    public org.bukkit.inventory.ItemStack getItem(org.bukkit.inventory.EquipmentSlot slot) {
        if (slot == null) throw new IllegalArgumentException("slot");
        if (slot == org.bukkit.inventory.EquipmentSlot.BODY) throw new IllegalArgumentException("Cannot get body item");
        return getEquipment().getItem(slot);
    }

    @Override
    public void setItem(org.bukkit.inventory.EquipmentSlot slot, org.bukkit.inventory.ItemStack item) {
        if (slot == null) throw new IllegalArgumentException("slot");
        if (slot == org.bukkit.inventory.EquipmentSlot.BODY) throw new IllegalArgumentException("Cannot set body item");
        switch (slot) {
            case HAND -> getEquipment().setItemInMainHand(item);
            case OFF_HAND -> getEquipment().setItemInOffHand(item);
            case FEET -> setBoots(item);
            case LEGS -> setLeggings(item);
            case CHEST -> setChestplate(item);
            case HEAD -> setHelmet(item);
            default -> throw new UnsupportedOperationException(slot.name());
        }
    }

    // ---- 잠긴 칸(바닐라 disabledSlots 비트 — 칸 번호는 EquipmentSlot.getFilterFlag)

    private int disabledBits() { return EntityStates.read(furnaceHandle(), ArmorStandState.class, ArmorStandState::disabledSlots, 0, "ArmorStand#getDisabledSlots"); }

    private void setDisabledBits(java.util.function.IntUnaryOperator op, String what) {
        EntityStates.write(furnaceHandle(), ArmorStandState.class, s -> s.setDisabledSlots(op.applyAsInt(s.disabledSlots())), what);
    }

    /** 바닐라 EquipmentSlot.getFilterFlag: 주 손 0, 발 1, 다리 2, 가슴 3, 머리 4, 보조 손 5, 몸 6. */
    private static int filterFlag(org.bukkit.inventory.EquipmentSlot slot) {
        return switch (slot) {
            case HAND -> 0;
            case FEET -> 1;
            case LEGS -> 2;
            case CHEST -> 3;
            case HEAD -> 4;
            case OFF_HAND -> 5;
            case BODY -> 6;
            case SADDLE -> 7;
        };
    }

    @Override
    public java.util.Set<org.bukkit.inventory.EquipmentSlot> getDisabledSlots() {
        java.util.Set<org.bukkit.inventory.EquipmentSlot> out = new java.util.HashSet<>();
        for (org.bukkit.inventory.EquipmentSlot slot : org.bukkit.inventory.EquipmentSlot.values()) if (isSlotDisabled(slot)) out.add(slot);
        return out;
    }

    @Override
    public void setDisabledSlots(org.bukkit.inventory.EquipmentSlot... slots) {
        int bits = 0;
        for (org.bukkit.inventory.EquipmentSlot slot : slots) {
            if (slot == org.bukkit.inventory.EquipmentSlot.OFF_HAND) continue;
            int f = filterFlag(slot);
            bits += (1 << f) + (1 << f + 8) + (1 << f + 16);
        }
        int value = bits;
        setDisabledBits(old -> value, "ArmorStand#setDisabledSlots");
    }

    @Override
    public void addDisabledSlots(org.bukkit.inventory.EquipmentSlot... slots) {
        java.util.Set<org.bukkit.inventory.EquipmentSlot> now = getDisabledSlots();
        java.util.Collections.addAll(now, slots);
        setDisabledSlots(now.toArray(new org.bukkit.inventory.EquipmentSlot[0]));
    }

    @Override
    public void removeDisabledSlots(org.bukkit.inventory.EquipmentSlot... slots) {
        java.util.Set<org.bukkit.inventory.EquipmentSlot> now = getDisabledSlots();
        for (org.bukkit.inventory.EquipmentSlot slot : slots) now.remove(slot);
        setDisabledSlots(now.toArray(new org.bukkit.inventory.EquipmentSlot[0]));
    }

    @Override
    public boolean isSlotDisabled(org.bukkit.inventory.EquipmentSlot slot) {
        int f = filterFlag(slot);
        return (disabledBits() & 1 << f) != 0 || (slot == org.bukkit.inventory.EquipmentSlot.HAND || slot == org.bukkit.inventory.EquipmentSlot.OFF_HAND) && !hasArms();
    }

    @Override
    public void addEquipmentLock(org.bukkit.inventory.EquipmentSlot slot, LockType lockType) {
        int bit = 1 << filterFlag(slot) + lockType.ordinal() * 8;
        setDisabledBits(old -> old | bit, "ArmorStand#addEquipmentLock");
    }

    @Override
    public void removeEquipmentLock(org.bukkit.inventory.EquipmentSlot slot, LockType lockType) {
        int bit = 1 << filterFlag(slot) + lockType.ordinal() * 8;
        setDisabledBits(old -> old & ~bit, "ArmorStand#removeEquipmentLock");
    }

    @Override
    public boolean hasEquipmentLock(org.bukkit.inventory.EquipmentSlot slot, LockType lockType) {
        return (disabledBits() & 1 << filterFlag(slot) + lockType.ordinal() * 8) != 0;
    }

    // ---- Paper 움직임·틱 끄기

    @Override
    public boolean canMove() { return EntityStates.read(furnaceHandle(), ArmorStandState.class, ArmorStandState::canMove, true, "ArmorStand#canMove"); }

    @Override
    public void setCanMove(boolean move) { EntityStates.write(furnaceHandle(), ArmorStandState.class, s -> s.setCanMove(move), "ArmorStand#setCanMove"); }

    @Override
    public boolean canTick() { return EntityStates.read(furnaceHandle(), ArmorStandState.class, ArmorStandState::canTick, true, "ArmorStand#canTick"); }

    @Override
    public void setCanTick(boolean tick) { EntityStates.write(furnaceHandle(), ArmorStandState.class, s -> s.setCanTick(tick), "ArmorStand#setCanTick"); }
}
