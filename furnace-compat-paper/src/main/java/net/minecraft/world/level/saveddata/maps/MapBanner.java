package net.minecraft.world.level.saveddata.maps;

import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.entity.BannerBlockEntity;

/** 지도 깃발 표식(Mojang 이름, 1.20.1): 자리·바탕색·붙인 이름. {@code MapItemSavedData#getBanners} 가 서버 깃발 목록으로 만든다. */
public class MapBanner {

    private final BlockPos pos;
    private final DyeColor color;
    private final Component name;

    public MapBanner(BlockPos pos, DyeColor color, Component name) {
        this.pos = pos;
        this.color = color;
        this.name = name;
    }

    public static MapBanner load(CompoundTag nbt) {
        CompoundTag at = nbt.getCompound("Pos");
        BlockPos pos = new BlockPos(at.getInt("X"), at.getInt("Y"), at.getInt("Z"));
        DyeColor color = DyeColor.byName(nbt.getString("Color"), DyeColor.WHITE);
        return new MapBanner(pos, color, nbt.contains("Name") ? Component.Serializer.fromJson(nbt.getString("Name")) : null);
    }

    public static MapBanner fromWorld(BlockGetter blockView, BlockPos blockPos) {
        if (!(blockView.getBlockEntity(blockPos) instanceof BannerBlockEntity banner)) return null;
        return new MapBanner(blockPos, org.domi.furnace.compat.nms.NmsHeadsAndBanners.bannerBase(banner), org.domi.furnace.compat.nms.NmsContainerNameLock.bannerName(banner));
    }

    public BlockPos getPos() { return pos; }

    public DyeColor getColor() { return color; }

    /** 표식 종류 이름은 {@code BANNER_<색>} 이다. */
    public MapDecoration.Type getDecoration() { return MapDecoration.Type.valueOf("BANNER_" + color.name()); }

    public Component getName() { return name; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        MapBanner b = (MapBanner) o;
        return Objects.equals(pos, b.pos) && color == b.color && Objects.equals(name, b.name);
    }

    @Override
    public int hashCode() { return Objects.hash(pos, color, name); }

    public CompoundTag save() {
        CompoundTag nbt = new CompoundTag();
        CompoundTag at = new CompoundTag();
        at.putInt("X", pos.getX());
        at.putInt("Y", pos.getY());
        at.putInt("Z", pos.getZ());
        nbt.put("Pos", at);
        nbt.putString("Color", color.getName());
        if (name != null) nbt.putString("Name", Component.Serializer.toJson(name));
        return nbt;
    }

    public String getId() { return "banner-" + pos.getX() + "," + pos.getY() + "," + pos.getZ(); }
}
