package org.bukkit.craftbukkit.block;

import org.bukkit.DyeColor;
import org.bukkit.block.sign.Side;
import org.bukkit.block.sign.SignSide;
import org.bukkit.craftbukkit.block.sign.CraftSignSide;

/** Paper CraftSign: 표지판(sign·hanging_sign 블록 엔티티)의 상태. 면 없는 메서드는 앞면, 밀랍은 is_waxed. */
public class CraftSign extends CraftBlockEntityState implements org.bukkit.block.Sign {

    private final CraftSignSide front;
    private final CraftSignSide back;

    public CraftSign(String dimension, org.domi.furnace.api.world.BlockPos pos, org.bukkit.block.data.BlockData data) {
        super(dimension, pos, data);
        this.front = new CraftSignSide(snapshotNbt(), "front_text");
        this.back = new CraftSignSide(snapshotNbt(), "back_text");
    }

    /** Paper: world 의 이 블록 엔티티를 떠 온 상태. */
    public CraftSign(org.bukkit.World world, net.minecraft.world.level.block.entity.SignBlockEntity tileEntity) {
        this(dimensionOf(world), positionOf(tileEntity), adopt(tileEntity));
    }

    @Override
    public String[] getLines() { return front.getLines(); }

    @Override
    public String getLine(int index) { return front.getLine(index); }

    @Override
    public void setLine(int index, String line) { front.setLine(index, line); }

    @Override
    public boolean isEditable() { return !isWaxed(); }

    @Override
    public void setEditable(boolean editable) { setWaxed(!editable); }

    @Override
    public boolean isWaxed() { return snapshotNbt().getBoolean("is_waxed"); }

    @Override
    public void setWaxed(boolean waxed) { snapshotNbt().putBoolean("is_waxed", waxed); }

    @Override
    public boolean isGlowingText() { return front.isGlowingText(); }

    @Override
    public void setGlowingText(boolean glowing) { front.setGlowingText(glowing); }

    @Override
    public DyeColor getColor() { return front.getColor(); }

    @Override
    public void setColor(DyeColor color) { front.setColor(color); }

    @Override
    public SignSide getSide(Side side) {
        if (side == null) throw new IllegalArgumentException("side == null");
        return switch (side) {
            case FRONT -> front;
            case BACK -> back;
        };
    }

    @Override
    protected void applyToSnapshot() {
        front.applyTo();
        back.applyTo();
    }

    /** Paper: 표지판 네 줄. 모자라거나 null 인 줄은 빈 글. */
    public static net.minecraft.network.chat.Component[] sanitizeLines(java.util.List<? extends net.kyori.adventure.text.Component> lines) {
        net.minecraft.network.chat.Component[] out = new net.minecraft.network.chat.Component[4];
        for (int i = 0; i < 4; i++) {
            out[i] = i < lines.size() && lines.get(i) != null
                    ? io.papermc.paper.adventure.PaperAdventure.asVanilla((net.kyori.adventure.text.Component) lines.get(i))
                    : net.minecraft.network.chat.Component.literal("");
        }
        return out;
    }

    @Override
    public java.util.List<net.kyori.adventure.text.Component> lines() { return getSide(org.bukkit.block.sign.Side.FRONT).lines(); }

    @Override
    public net.kyori.adventure.text.Component line(int index) { return getSide(org.bukkit.block.sign.Side.FRONT).line(index); }

    @Override
    public void line(int index, net.kyori.adventure.text.Component line) { getSide(org.bukkit.block.sign.Side.FRONT).line(index, line); }

    /** 바닐라 1.20.1 SignBlockEntity#isFacingFrontText: 판 가운데에서 본 방향이 글 앞면에서 90도 안이면 앞면. */
    @Override
    public org.bukkit.block.sign.Side getInteractableSideFor(double x, double z) {
        var data = getBlockData();
        float yaw = 0;
        double cx = 0.5, cz = 0.5;
        if (data instanceof org.bukkit.block.data.Rotatable rotatable) {
            var v = rotatable.getRotation().getDirection();
            yaw = (float) Math.toDegrees(Math.atan2(-v.getX(), v.getZ()));
            yaw = Math.round(yaw / 22.5F) * 22.5F;
        } else if (data instanceof org.bukkit.block.data.Directional directional) {
            var face = directional.getFacing();
            yaw = switch (face) {
                case WEST -> 90;
                case NORTH -> 180;
                case EAST -> 270;
                default -> 0;
            };
            if (data.getMaterial().getKey().getKey().endsWith("_wall_sign") && !data.getMaterial().getKey().getKey().endsWith("_wall_hanging_sign")) {
                cx -= face.getModX() * 0.4375;
                cz -= face.getModZ() * 0.4375;
            }
        }
        double angle = Math.toDegrees(Math.atan2(z - (getZ() + cz), x - (getX() + cx))) - 90;
        double diff = ((yaw - angle) % 360 + 540) % 360 - 180;
        return Math.abs(diff) <= 90 ? org.bukkit.block.sign.Side.FRONT : org.bukkit.block.sign.Side.BACK;
    }

    /** Paper applyTo(SignBlockEntity): 이 상태의 글·색·왁스를 블록 엔티티에 싣는다(월드에 반영은 부른 쪽). */
    public void applyTo(net.minecraft.world.level.block.entity.SignBlockEntity sign) {
        sign.load(getSnapshotNBT());
    }
}
