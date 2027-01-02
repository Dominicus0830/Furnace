// 폭죽 효과(FireworkEffect) ↔ 바닐라 저장 모양 {shape, colors:[I;…], fade_colors:[I;…], has_trail, has_twinkle}.
// 폭죽 로켓 메타(CraftMetaFirework)와 폭죽 별 메타(CraftMetaCharge)가 함께 쓴다.
package org.domi.furnace.compat.paper;

import java.util.ArrayList;
import java.util.List;
import org.bukkit.Color;
import org.bukkit.FireworkEffect;
import org.domi.furnace.api.nbt.NbtCompound;

public final class FireworkExplosions {

    private FireworkExplosions() {}

    /** 폭죽 한 효과 → 저장 모양(Paper CraftMetaFirework#getExplosion). */
    public static NbtCompound write(FireworkEffect e) {
        NbtCompound c = new NbtCompound();
        c.putString("shape", switch (e.getType()) {
            case BALL -> "small_ball";
            case BALL_LARGE -> "large_ball";
            case STAR -> "star";
            case CREEPER -> "creeper";
            case BURST -> "burst";
        });
        c.putIntArray("colors", rgb(e.getColors()));
        c.putIntArray("fade_colors", rgb(e.getFadeColors()));
        c.putBoolean("has_trail", e.hasTrail());
        c.putBoolean("has_twinkle", e.hasFlicker());
        return c;
    }

    /** 저장 모양 → 폭죽 효과(모르는 모양은 BALL). */
    public static FireworkEffect read(NbtCompound c) {
        FireworkEffect.Type type = switch (c.getString("shape")) {
            case "large_ball" -> FireworkEffect.Type.BALL_LARGE;
            case "star" -> FireworkEffect.Type.STAR;
            case "creeper" -> FireworkEffect.Type.CREEPER;
            case "burst" -> FireworkEffect.Type.BURST;
            default -> FireworkEffect.Type.BALL;
        };
        return FireworkEffect.builder().with(type).flicker(c.getBoolean("has_twinkle")).trail(c.getBoolean("has_trail"))
                .withColor(colors(ints(c, "colors"))).withFade(colors(ints(c, "fade_colors"))).build();
    }

    /** 색 목록: 바닐라 NbtOps 는 int 배열로도, 정수 목록으로도 적는다. */
    private static int[] ints(NbtCompound c, String key) {
        if (c.get(key) instanceof org.domi.furnace.api.nbt.NbtList l) return l.values().stream().mapToInt(o -> ((Number) o).intValue()).toArray();
        return c.getIntArray(key);
    }

    private static int[] rgb(List<Color> colors) {
        int[] out = new int[colors.size()];
        for (int i = 0; i < out.length; i++) out[i] = colors.get(i).asRGB();
        return out;
    }

    private static List<Color> colors(int[] rgb) {
        List<Color> out = new ArrayList<>(rgb.length);
        for (int v : rgb) out.add(Color.fromRGB(v & 0xFFFFFF));
        return out;
    }
}
