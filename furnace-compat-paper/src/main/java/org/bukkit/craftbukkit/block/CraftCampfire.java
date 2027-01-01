package org.bukkit.craftbukkit.block;

import java.util.ArrayList;
import java.util.List;
import org.bukkit.inventory.ItemStack;
import org.domi.furnace.api.nbt.NbtCompound;
import org.domi.furnace.compat.paper.CompatItems;
import org.domi.furnace.compat.paper.ItemNbtCodec;
import org.domi.furnace.compat.paper.ItemSlot;

/**
 * Paper CraftCampfire: 모닥불 블록 상태. 값은 사본 NBT(바닐라 CampfireBlockEntity 저장 꼴: Items·CookingTimes·CookingTotalTimes, Paper 는
 * Paper.StopCooking)에서 읽어 들고 update 때 적는다. 칸 인덱스 검사는 Paper 처럼 commons-lang Validate 문구를 쓴다.
 */
public class CraftCampfire extends CraftBlockEntityState implements org.bukkit.block.Campfire {

    private static final int SLOTS = 4;

    private final List<org.domi.furnace.api.item.ItemStack> items;
    private final int[] cookingProgress = new int[SLOTS];
    private final int[] cookingTime = new int[SLOTS];
    private final boolean[] stopCooking = new boolean[SLOTS];

    public CraftCampfire(String dimension, org.domi.furnace.api.world.BlockPos pos, org.bukkit.block.data.BlockData data) {
        super(dimension, pos, data);
        NbtCompound n = snapshotNbt();
        items = new ArrayList<>(ItemNbtCodec.readItems(n, SLOTS));
        copy(n.getIntArray("CookingTimes"), cookingProgress);
        copy(n.getIntArray("CookingTotalTimes"), cookingTime);
        byte[] stop = n.getByteArray("Paper.StopCooking");
        for (int i = 0; i < Math.min(stop.length, SLOTS); i++) stopCooking[i] = stop[i] == 1;
    }

    /** Paper: world 의 이 블록 엔티티를 떠 온 상태. */
    public CraftCampfire(org.bukkit.World world, net.minecraft.world.level.block.entity.CampfireBlockEntity tileEntity) {
        this(dimensionOf(world), positionOf(tileEntity), adopt(tileEntity));
    }

    private static void copy(int[] from, int[] to) { System.arraycopy(from, 0, to, 0, Math.min(from.length, to.length)); }

    @Override
    protected void applyToSnapshot() {
        super.applyToSnapshot();
        NbtCompound n = snapshotNbt();
        n.putList("Items", ItemNbtCodec.writeItems(items));
        n.putIntArray("CookingTimes", cookingProgress.clone());
        n.putIntArray("CookingTotalTimes", cookingTime.clone());
        byte[] stop = new byte[SLOTS];
        for (int i = 0; i < SLOTS; i++) stop[i] = (byte) (stopCooking[i] ? 1 : 0);
        n.putByteArray("Paper.StopCooking", stop);
    }

    @Override
    public int getSize() { return items.size(); }

    @Override
    public ItemStack getItem(int index) {
        var stack = items.get(index);
        if (stack.isEmpty()) return null;
        return CompatItems.mirror(new ItemSlot() {
            @Override public org.domi.furnace.api.item.ItemStack get() { return items.get(index); }
            @Override public void set(org.domi.furnace.api.item.ItemStack s) { items.set(index, s); }
        });
    }

    @Override
    public void setItem(int index, ItemStack item) {
        items.set(index, item == null ? org.domi.furnace.api.item.ItemStack.EMPTY : CompatItems.toFurnace(item));
    }

    @Override
    public int getCookTime(int index) { return cookingProgress[index]; }

    @Override
    public void setCookTime(int index, int cookTime) { cookingProgress[index] = cookTime; }

    @Override
    public int getCookTimeTotal(int index) { return cookingTime[index]; }

    @Override
    public void setCookTimeTotal(int index, int cookTimeTotal) { cookingTime[index] = cookTimeTotal; }

    @Override
    public void stopCooking() {
        for (int i = 0; i < stopCooking.length; i++) stopCooking(i);
    }

    @Override
    public void startCooking() {
        for (int i = 0; i < stopCooking.length; i++) startCooking(i);
    }

    @Override
    public boolean stopCooking(int index) {
        checkIndex(index);
        boolean previous = isCookingDisabled(index);
        stopCooking[index] = true;
        return previous;
    }

    @Override
    public boolean startCooking(int index) {
        checkIndex(index);
        boolean previous = isCookingDisabled(index);
        stopCooking[index] = false;
        return previous;
    }

    @Override
    public boolean isCookingDisabled(int index) {
        checkIndex(index);
        return stopCooking[index];
    }

    private static void checkIndex(int index) {
        if (!(-1 < index && index < 4)) throw new IllegalArgumentException("Slot index must be between 0 (incl) to 3 (incl)");
    }
}
