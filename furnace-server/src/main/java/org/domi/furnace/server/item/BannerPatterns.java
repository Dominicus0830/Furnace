// 현수막 무늬 이름 ↔ NBT 의 짧은 이름(바닐라 1.20.1 BannerPatterns 등록 표의 hashname).
package org.domi.furnace.server.item;

import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.io.nbt.NbtIo;
import org.domi.furnace.server.net.io.nbt.NbtList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import org.domi.furnace.server.VanillaPort;

@VanillaPort({"net.minecraft.world.level.block.entity.BannerPatterns", "net.minecraft.world.level.block.entity.BannerPattern"})
public final class BannerPatterns {
    private BannerPatterns() {}

    private static final Map<String, String> HASH = new LinkedHashMap<>();
    private static final Map<String, String> NAME = new HashMap<>();

    static {
        String[] t = {
                "base:b", "square_bottom_left:bl", "square_bottom_right:br", "square_top_left:tl", "square_top_right:tr",
                "stripe_bottom:bs", "stripe_top:ts", "stripe_left:ls", "stripe_right:rs", "stripe_center:cs", "stripe_middle:ms",
                "stripe_downright:drs", "stripe_downleft:dls", "small_stripes:ss", "cross:cr", "straight_cross:sc", "triangle_bottom:bt",
                "triangle_top:tt", "triangles_bottom:bts", "triangles_top:tts", "diagonal_left:ld", "diagonal_up_right:rd",
                "diagonal_up_left:lud", "diagonal_right:rud", "circle:mc", "rhombus:mr", "half_vertical:vh", "half_horizontal:hh",
                "half_vertical_right:vhr", "half_horizontal_bottom:hhb", "border:bo", "curly_border:cbo", "gradient:gra",
                "gradient_up:gru", "bricks:bri", "globe:glb", "creeper:cre", "skull:sku", "flower:flo", "mojang:moj", "piglin:pig"};
        for (String e : t) {
            int c = e.indexOf(':');
            HASH.put("minecraft:" + e.substring(0, c), e.substring(c + 1));
            NAME.put(e.substring(c + 1), "minecraft:" + e.substring(0, c));
        }
    }

    /** BannerBlockEntity.getPatternCount: BlockEntityTag.Patterns 의 겹 수. */
    public static int count(ItemStack s) {
        NbtCompound be = ItemTools.blockEntityTag(s);
        return be == null ? 0 : be.getList("Patterns", NbtIo.TAG_COMPOUND).size();
    }

    /** BannerBlockEntity.removeLastPattern: 마지막 겹을 지운다. 겹이 없어지면 Patterns 를, 그래서 BlockEntityTag 가 비면 그것도 지운다. */
    public static ItemStack removeLast(ItemStack s) {
        if (count(s) == 0) return s;
        NbtCompound be = ItemTools.blockEntityTag(s).copy();
        NbtList old = be.getList("Patterns", NbtIo.TAG_COMPOUND), left = new NbtList(NbtIo.TAG_COMPOUND);
        for (int i = 0; i < old.size() - 1; i++) left.add(old.getCompound(i));
        if (left.size() == 0) be.remove("Patterns");
        else be.putList("Patterns", left);
        return ItemTools.withBlockEntityTag(s, "minecraft:banner", be);
    }

    /** "minecraft:creeper" → "cre". 모르면 null. */
    public static String hash(String pattern) { return HASH.get(pattern); }

    /** "cre" → "minecraft:creeper"(BannerPattern.byHash). 모르면 null. */
    public static String byHash(String hash) { return NAME.get(hash); }
}
