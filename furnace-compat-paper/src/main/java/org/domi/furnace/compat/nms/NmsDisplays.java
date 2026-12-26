package org.domi.furnace.compat.nms;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;

/** 표시 엔티티의 필드 가운데 다른 값에서 늘 다시 나오는 것(2026-12-23). */
public final class NmsDisplays {

    private NmsDisplays() {}

    private static final EntityDataAccessor<Float> WIDTH = NmsEntityData.accessor(Display.class, "DATA_WIDTH_ID");
    private static final EntityDataAccessor<Float> HEIGHT = NmsEntityData.accessor(Display.class, "DATA_HEIGHT_ID");
    private static final EntityDataAccessor<ItemStack> ITEM = NmsEntityData.accessor(Display.ItemDisplay.class, "DATA_ITEM_STACK_ID");

    /** 바닐라 {@code Display#updateCulling} 이 위치·크기가 바뀔 때마다 적는 상자. 폭이나 높이가 0 이면 바닐라는 옛 상자를 그대로 둔다(안 쓰는 값) — 여기서는 처음 값이다. */
    public static AABB cullingBoundingBox(Display self) {
        float width = self.getEntityData().get(WIDTH), height = self.getEntityData().get(HEIGHT);
        if (width == 0.0F || height == 0.0F) return new AABB(0.0, 0.0, 0.0, 0.0, 0.0, 0.0);
        float half = width / 2.0F;
        double x = self.getX(), y = self.getY(), z = self.getZ();
        return new AABB(x - half, y, z - half, x + half, y + height, z + half);
    }

    /** 이 필드를 쓰는 곳은 {@code updateCulling} 하나고 늘 위와 같은 상자를 적으므로 따로 담지 않는다. */
    public static void cullingBoundingBox(Display self, AABB value) {}

    /** 바닐라 {@code updateOrientation} 이 돌아볼 때마다 적는 회전. */
    public static org.joml.Quaternionf orientation(Display self) {
        return new org.joml.Quaternionf().rotationYXZ(-0.017453292F * self.getYRot(), 0.017453292F * self.getXRot(), 0.0F);
    }

    /** 바닐라 생성자가 만드는 칸: 읽고 쓰는 것이 이 엔티티의 아이템. */
    public static SlotAccess slot(Display.ItemDisplay self) {
        return new SlotAccess() {
            @Override
            public ItemStack get() { return self.getEntityData().get(ITEM); }

            @Override
            public boolean set(ItemStack stack) {
                self.getEntityData().set(ITEM, stack);
                return true;
            }
        };
    }
}
