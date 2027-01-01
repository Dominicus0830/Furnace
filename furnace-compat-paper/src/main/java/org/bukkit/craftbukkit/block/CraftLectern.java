package org.bukkit.craftbukkit.block;

/** 블록 엔티티 lectern 의 블록 상태(Paper CraftLectern 이름). */
public class CraftLectern extends org.bukkit.craftbukkit.block.CraftBlockEntityState implements org.bukkit.block.Lectern {

    private int page;
    private final int pageCount;

    public CraftLectern(String dimension, org.domi.furnace.api.world.BlockPos pos, org.bukkit.block.data.BlockData data) {
        super(dimension, pos, data);
        this.pageCount = pageCountOf(snapshotNbt().getCompound("Book"));
        this.page = Math.clamp(snapshotNbt().getInt("Page"), 0, Math.max(pageCount - 1, 0));
    }

    /** Paper: world 의 이 블록 엔티티를 떠 온 상태. */
    public CraftLectern(org.bukkit.World world, net.minecraft.world.level.block.entity.LecternBlockEntity tileEntity) {
        this(dimensionOf(world), positionOf(tileEntity), adopt(tileEntity));
    }

    /** 바닐라 LecternBlockEntity.pageCountOf: 책 아이템 컴포넌트의 pages 길이(쓴 책·쓸 수 있는 책). */
    private static int pageCountOf(org.domi.furnace.api.nbt.NbtCompound book) {
        var components = book.getCompound("components");
        for (String comp : new String[] {"minecraft:written_book_content", "minecraft:writable_book_content"}) {
            if (components.get(comp) instanceof org.domi.furnace.api.nbt.NbtCompound c && c.get("pages") instanceof org.domi.furnace.api.nbt.NbtList l) return l.size();
        }
        return 0;
    }

    @Override
    protected void applyToSnapshot() {
        super.applyToSnapshot();
        snapshotNbt().putInt("Page", page);
    }

    @Override public int getPage() { return page; }

    /** Paper LecternBlockEntity.setPage: Mth.clamp(page, 0, pageCount - 1) — 책이 없으면(쪽 0) 상한이 -1 이라 -1 이 된다. */
    @Override
    public void setPage(int page) {
        int max = pageCount - 1;
        this.page = page < 0 ? 0 : Math.min(page, max);
    }
}
