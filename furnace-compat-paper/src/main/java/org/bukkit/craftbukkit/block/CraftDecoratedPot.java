package org.bukkit.craftbukkit.block;

/** 장식 항아리 블록 상태. 1.20.1 NBT 의 sherds 는 뒤·왼쪽·오른쪽·앞 순서의 아이템 이름 목록이다. */
public class CraftDecoratedPot extends org.bukkit.craftbukkit.block.CraftBlockEntityState implements org.bukkit.block.DecoratedPot {

    public CraftDecoratedPot(String dimension, org.domi.furnace.api.world.BlockPos pos, org.bukkit.block.data.BlockData data) { super(dimension, pos, data); }

    /** Paper: world 의 이 블록 엔티티를 떠 온 상태. */
    public CraftDecoratedPot(org.bukkit.World world, net.minecraft.world.level.block.entity.DecoratedPotBlockEntity tileEntity) {
        this(dimensionOf(world), positionOf(tileEntity), adopt(tileEntity));
    }

    private static final String BRICK = "minecraft:brick";

    private java.util.List<String> sherds() {
        var list = snapshotNbt().getList("sherds");
        var out = new java.util.ArrayList<String>(4);
        for (int i = 0; i < 4; i++) out.add(i < list.size() ? list.getString(i) : BRICK);
        return out;
    }

    private static org.bukkit.Material material(String id) {
        org.bukkit.Material m = org.bukkit.Material.matchMaterial(id);
        return m == null ? org.bukkit.Material.BRICK : m;
    }

    @Override
    public void setSherd(org.bukkit.block.DecoratedPot.Side side, org.bukkit.Material sherd) {
        com.google.common.base.Preconditions.checkArgument(side != null, "face must not be null");
        com.google.common.base.Preconditions.checkArgument(sherd == null || sherd == org.bukkit.Material.BRICK
                || org.bukkit.Tag.ITEMS_DECORATED_POT_SHERDS.isTagged(sherd), "sherd is not a valid sherd material: %s", sherd);
        var all = sherds();
        all.set(side.ordinal(), sherd == null ? BRICK : sherd.getKey().toString());
        snapshotNbt().putList("sherds", org.domi.furnace.api.nbt.NbtList.ofStrings(all));
    }

    @Override
    public org.bukkit.Material getSherd(org.bukkit.block.DecoratedPot.Side side) {
        com.google.common.base.Preconditions.checkArgument(side != null, "face must not be null");
        return material(sherds().get(side.ordinal()));
    }

    @Override
    public java.util.Map<org.bukkit.block.DecoratedPot.Side, org.bukkit.Material> getSherds() {
        var out = new java.util.EnumMap<org.bukkit.block.DecoratedPot.Side, org.bukkit.Material>(org.bukkit.block.DecoratedPot.Side.class);
        for (var side : org.bukkit.block.DecoratedPot.Side.values()) out.put(side, getSherd(side));
        return out;
    }

    @Override
    public java.util.List<org.bukkit.Material> getShards() { return sherds().stream().map(CraftDecoratedPot::material).toList(); }
}
