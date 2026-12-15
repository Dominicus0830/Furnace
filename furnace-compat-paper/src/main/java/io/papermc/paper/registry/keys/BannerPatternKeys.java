// 이 파일은 tools/compat/gen-paper-registry-keys.py 가 만든다 — 손으로 고치지 않는다.
// Paper API 1.21.1 BannerPatternKeys: 레지스트리 항목마다 키 상수 하나(이름 = 키 대문자).
package io.papermc.paper.registry.keys;

import io.papermc.paper.registry.RegistryKey;
import io.papermc.paper.registry.TypedKey;
import net.kyori.adventure.key.Key;

public final class BannerPatternKeys {

    public static final TypedKey<org.bukkit.block.banner.PatternType> BASE = create(Key.key("base"));
    public static final TypedKey<org.bukkit.block.banner.PatternType> BORDER = create(Key.key("border"));
    public static final TypedKey<org.bukkit.block.banner.PatternType> BRICKS = create(Key.key("bricks"));
    public static final TypedKey<org.bukkit.block.banner.PatternType> CIRCLE = create(Key.key("circle"));
    public static final TypedKey<org.bukkit.block.banner.PatternType> CREEPER = create(Key.key("creeper"));
    public static final TypedKey<org.bukkit.block.banner.PatternType> CROSS = create(Key.key("cross"));
    public static final TypedKey<org.bukkit.block.banner.PatternType> CURLY_BORDER = create(Key.key("curly_border"));
    public static final TypedKey<org.bukkit.block.banner.PatternType> DIAGONAL_LEFT = create(Key.key("diagonal_left"));
    public static final TypedKey<org.bukkit.block.banner.PatternType> DIAGONAL_RIGHT = create(Key.key("diagonal_right"));
    public static final TypedKey<org.bukkit.block.banner.PatternType> DIAGONAL_UP_LEFT = create(Key.key("diagonal_up_left"));
    public static final TypedKey<org.bukkit.block.banner.PatternType> DIAGONAL_UP_RIGHT = create(Key.key("diagonal_up_right"));
    public static final TypedKey<org.bukkit.block.banner.PatternType> FLOW = create(Key.key("flow"));
    public static final TypedKey<org.bukkit.block.banner.PatternType> FLOWER = create(Key.key("flower"));
    public static final TypedKey<org.bukkit.block.banner.PatternType> GLOBE = create(Key.key("globe"));
    public static final TypedKey<org.bukkit.block.banner.PatternType> GRADIENT = create(Key.key("gradient"));
    public static final TypedKey<org.bukkit.block.banner.PatternType> GRADIENT_UP = create(Key.key("gradient_up"));
    public static final TypedKey<org.bukkit.block.banner.PatternType> GUSTER = create(Key.key("guster"));
    public static final TypedKey<org.bukkit.block.banner.PatternType> HALF_HORIZONTAL = create(Key.key("half_horizontal"));
    public static final TypedKey<org.bukkit.block.banner.PatternType> HALF_HORIZONTAL_BOTTOM = create(Key.key("half_horizontal_bottom"));
    public static final TypedKey<org.bukkit.block.banner.PatternType> HALF_VERTICAL = create(Key.key("half_vertical"));
    public static final TypedKey<org.bukkit.block.banner.PatternType> HALF_VERTICAL_RIGHT = create(Key.key("half_vertical_right"));
    public static final TypedKey<org.bukkit.block.banner.PatternType> MOJANG = create(Key.key("mojang"));
    public static final TypedKey<org.bukkit.block.banner.PatternType> PIGLIN = create(Key.key("piglin"));
    public static final TypedKey<org.bukkit.block.banner.PatternType> RHOMBUS = create(Key.key("rhombus"));
    public static final TypedKey<org.bukkit.block.banner.PatternType> SKULL = create(Key.key("skull"));
    public static final TypedKey<org.bukkit.block.banner.PatternType> SMALL_STRIPES = create(Key.key("small_stripes"));
    public static final TypedKey<org.bukkit.block.banner.PatternType> SQUARE_BOTTOM_LEFT = create(Key.key("square_bottom_left"));
    public static final TypedKey<org.bukkit.block.banner.PatternType> SQUARE_BOTTOM_RIGHT = create(Key.key("square_bottom_right"));
    public static final TypedKey<org.bukkit.block.banner.PatternType> SQUARE_TOP_LEFT = create(Key.key("square_top_left"));
    public static final TypedKey<org.bukkit.block.banner.PatternType> SQUARE_TOP_RIGHT = create(Key.key("square_top_right"));
    public static final TypedKey<org.bukkit.block.banner.PatternType> STRAIGHT_CROSS = create(Key.key("straight_cross"));
    public static final TypedKey<org.bukkit.block.banner.PatternType> STRIPE_BOTTOM = create(Key.key("stripe_bottom"));
    public static final TypedKey<org.bukkit.block.banner.PatternType> STRIPE_CENTER = create(Key.key("stripe_center"));
    public static final TypedKey<org.bukkit.block.banner.PatternType> STRIPE_DOWNLEFT = create(Key.key("stripe_downleft"));
    public static final TypedKey<org.bukkit.block.banner.PatternType> STRIPE_DOWNRIGHT = create(Key.key("stripe_downright"));
    public static final TypedKey<org.bukkit.block.banner.PatternType> STRIPE_LEFT = create(Key.key("stripe_left"));
    public static final TypedKey<org.bukkit.block.banner.PatternType> STRIPE_MIDDLE = create(Key.key("stripe_middle"));
    public static final TypedKey<org.bukkit.block.banner.PatternType> STRIPE_RIGHT = create(Key.key("stripe_right"));
    public static final TypedKey<org.bukkit.block.banner.PatternType> STRIPE_TOP = create(Key.key("stripe_top"));
    public static final TypedKey<org.bukkit.block.banner.PatternType> TRIANGLE_BOTTOM = create(Key.key("triangle_bottom"));
    public static final TypedKey<org.bukkit.block.banner.PatternType> TRIANGLE_TOP = create(Key.key("triangle_top"));
    public static final TypedKey<org.bukkit.block.banner.PatternType> TRIANGLES_BOTTOM = create(Key.key("triangles_bottom"));
    public static final TypedKey<org.bukkit.block.banner.PatternType> TRIANGLES_TOP = create(Key.key("triangles_top"));

    public static TypedKey<org.bukkit.block.banner.PatternType> create(final Key key) {
        return TypedKey.create(RegistryKey.BANNER_PATTERN, key);
    }

    private BannerPatternKeys() {
    }
}
