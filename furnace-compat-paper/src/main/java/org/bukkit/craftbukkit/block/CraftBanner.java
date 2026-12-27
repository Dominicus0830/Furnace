package org.bukkit.craftbukkit.block;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.bukkit.DyeColor;
import org.bukkit.block.banner.Pattern;
import org.bukkit.block.banner.PatternType;
import org.domi.furnace.api.nbt.NbtCompound;
import org.domi.furnace.api.nbt.NbtList;

/**
 * Paper CraftBanner: 현수막 블록 엔티티 NBT(바닐라 BannerBlockEntity — Patterns: [{Pattern: "bs", Color: 14}]) 사본 위에서 무늬를 읽고 쓴다.
 * 바탕 색은 블록 종류에서 오고 NBT 에 없어서, setBaseColor 는 이 상태 안에서만 바뀐다(Paper 도 블록 엔티티 필드만 바꿔 저장·다시 읽기에서 사라진다).
 * 모르는 짧은 이름의 무늬도 Paper 처럼 종류가 null 인 겹으로 들고 있다(그대로 update 하면 NullPointerException).
 */
@SuppressWarnings("deprecation")
public class CraftBanner extends CraftBlockEntityState implements org.bukkit.block.Banner {

    private DyeColor base;
    private List<Pattern> patterns;

    public CraftBanner(String dimension, org.domi.furnace.api.world.BlockPos pos, org.bukkit.block.data.BlockData data) {
        super(dimension, pos, data);
        base = colorOfBlock(((org.bukkit.craftbukkit.block.data.CraftBlockData) data).furnace().type());
        patterns = read(snapshotNbt().getList("Patterns"));
    }

    /** Paper: world 의 이 블록 엔티티를 떠 온 상태. */
    public CraftBanner(org.bukkit.World world, net.minecraft.world.level.block.entity.BannerBlockEntity tileEntity) {
        this(dimensionOf(world), positionOf(tileEntity), adopt(tileEntity));
    }

    /** minecraft:light_gray_wall_banner → LIGHT_GRAY. */
    private static DyeColor colorOfBlock(String block) {
        String path = block.substring(block.indexOf(':') + 1);
        path = path.endsWith("_wall_banner") ? path.substring(0, path.length() - "_wall_banner".length())
                : path.endsWith("_banner") ? path.substring(0, path.length() - "_banner".length()) : path;
        DyeColor c = dye(path);
        return c == null ? DyeColor.WHITE : c;
    }

    private static DyeColor dye(String vanillaName) {
        for (DyeColor c : DyeColor.values()) if (c.name().toLowerCase(Locale.ROOT).equals(vanillaName)) return c;
        return null;
    }

    private static List<Pattern> read(NbtList layers) {
        List<Pattern> out = new ArrayList<>();
        for (int i = 0; i < layers.size(); i++) {
            NbtCompound layer = layers.getCompound(i);
            out.add(new Pattern(DyeColor.getByWoolData((byte) layer.getInt("Color")), PatternType.getByIdentifier(layer.getString("Pattern"))));
        }
        return out;
    }

    @Override
    public DyeColor getBaseColor() { return base; }

    @Override
    public void setBaseColor(DyeColor color) {
        if (color == null) throw new IllegalArgumentException("color");
        base = color;
    }

    @Override
    public List<Pattern> getPatterns() { return new ArrayList<>(patterns); }

    @Override
    public void setPatterns(List<Pattern> patterns) { this.patterns = new ArrayList<>(patterns); }

    @Override
    public void addPattern(Pattern pattern) { patterns.add(pattern); }

    @Override
    public Pattern getPattern(int i) { return patterns.get(i); }

    @Override
    public Pattern removePattern(int i) { return patterns.remove(i); }

    @Override
    public void setPattern(int i, Pattern pattern) { patterns.set(i, pattern); }

    @Override
    public int numberOfPatterns() { return patterns.size(); }

    /** 무늬 겹을 바닐라 저장 모양으로. 무늬가 없어도 Paper 처럼 빈 목록을 적는다. */
    @Override
    protected void applyToSnapshot() {
        super.applyToSnapshot();
        NbtList out = new NbtList();
        for (Pattern p : patterns) {
            NbtCompound layer = new NbtCompound();
            layer.putInt("Color", p.getColor().getWoolData());
            layer.putString("Pattern", p.getPattern().getIdentifier());
            out.add(layer);
        }
        snapshotNbt().putList("Patterns", out);
    }
}
