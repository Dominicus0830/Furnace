package org.bukkit.craftbukkit.block;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.JukeboxInventory;
import org.domi.furnace.api.nbt.NbtCompound;
import org.domi.furnace.compat.paper.BlockInventories;
import org.domi.furnace.compat.paper.Compat;
import org.domi.furnace.compat.paper.CompatItems;
import org.domi.furnace.compat.paper.ItemNbtCodec;

/**
 * 블록 엔티티 jukebox 의 블록 상태(Paper CraftJukebox 이름). 음반은 사본 NBT 의 RecordItem 에 두고(사본 인벤토리를 만들었으면 그 칸 0 이 원본),
 * 재생 여부·시작·정지·꺼내기는 놓인 상태일 때 진짜 월드의 주크박스에 곧바로 건다(그 칸의 region 스레드에서).
 */
public class CraftJukebox extends org.bukkit.craftbukkit.block.CraftBlockEntityState implements org.bukkit.block.Jukebox {

    private JukeboxInventory snapshotInv;

    public CraftJukebox(String dimension, org.domi.furnace.api.world.BlockPos pos, org.bukkit.block.data.BlockData data) { super(dimension, pos, data); }

    /** Paper: world 의 이 블록 엔티티를 떠 온 상태. */
    public CraftJukebox(org.bukkit.World world, net.minecraft.world.level.block.entity.JukeboxBlockEntity tileEntity) {
        this(dimensionOf(world), positionOf(tileEntity), adopt(tileEntity));
    }

    @Override
    public JukeboxInventory getSnapshotInventory() {
        if (snapshotInv == null) {
            var tmp = new NbtCompound();
            var item = ItemNbtCodec.readRecord(snapshotNbt());
            if (!item.isEmpty()) {
                var items = new org.domi.furnace.api.nbt.NbtList();
                items.add(ItemNbtCodec.writeItems(java.util.List.of(item)).getCompound(0));
                tmp.putList("Items", items);
            }
            snapshotInv = (JukeboxInventory) BlockInventories.snapshot("minecraft:jukebox", tmp, () -> null, null);
        }
        return snapshotInv;
    }

    @Override
    public JukeboxInventory getInventory() {
        if (!isPlaced()) return getSnapshotInventory();
        var live = BlockInventories.live(dimension(), position());
        if (live == null) {
            throw new org.domi.furnace.compat.paper.UnsupportedFeature("CraftJukebox#getInventory", "the jukebox block entity is gone");
        }
        return (JukeboxInventory) live;
    }

    @Override
    protected void applyToSnapshot() {
        super.applyToSnapshot();
        if (snapshotInv == null) return;
        var list = BlockInventories.itemsNbt(snapshotInv);
        if (list.isEmpty()) {
            snapshotNbt().remove("RecordItem");
        } else {
            var e = list.getCompound(0).copy();
            e.remove("Slot");
            snapshotNbt().putCompound("RecordItem", e);
        }
    }

    @Override
    public boolean update(boolean force, boolean applyPhysics) {
        boolean result = super.update(force, applyPhysics);
        if (result && isPlaced() && getType() == Material.JUKEBOX) Compat.furnace().world(dimension()).jukeboxRefreshNow(position());   // Paper: 틀거나 멈추는 신호를 주변에 보낸다
        return result;
    }

    @Override
    public Material getPlaying() { return getRecord().getType(); }

    @Override
    public void setPlaying(Material record) {
        if (record == null || !record.isItem()) record = Material.AIR;
        setRecord(new ItemStack(record));
    }

    @Override
    public boolean hasRecord() { return getBlockData().getAsString().contains("has_record=true") && !getPlaying().isAir(); }

    @Override
    public ItemStack getRecord() {
        if (snapshotInv != null) {
            ItemStack s = snapshotInv.getItem(0);
            return s == null ? new ItemStack(Material.AIR) : s.clone();
        }
        var f = ItemNbtCodec.readRecord(snapshotNbt());
        return f.isEmpty() ? new ItemStack(Material.AIR) : CompatItems.copyOf(f);
    }

    @Override
    public void setRecord(ItemStack record) {
        var f = CompatItems.toFurnace(record);
        ItemNbtCodec.writeRecord(snapshotNbt(), f);
        snapshotNbt().putBoolean("IsPlaying", !f.isEmpty()).putLong("RecordStartTick", snapshotNbt().getLong("TickCount"));   // Paper: 넣으면 처음부터 트는 상태다
        if (snapshotInv != null) snapshotInv.setItem(0, f.isEmpty() ? null : CompatItems.copyOf(f));
        boolean has = !f.isEmpty();
        setBlockData(Bukkit.createBlockData(getBlockData().getAsString().replace("has_record=" + !has, "has_record=" + has)));
    }

    @Override
    public boolean isPlaying() {
        requirePlaced();
        return Compat.furnace().world(dimension()).jukeboxPlayingNow(position()).orElse(false);
    }

    @Override
    public boolean startPlaying() {
        requirePlaced();
        return Compat.furnace().world(dimension()).jukeboxStartNow(position());
    }

    @Override
    public void stopPlaying() {
        requirePlaced();
        Compat.furnace().world(dimension()).jukeboxStopNow(position());
    }

    @Override
    public boolean eject() {
        requirePlaced();
        return Compat.furnace().world(dimension()).jukeboxEjectNow(position());
    }
}
