package org.domi.furnace.compat.nms;

import com.destroystokyo.paper.profile.ProfileProperty;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import com.mojang.authlib.properties.PropertyMap;
import com.mojang.datafixers.util.Either;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.level.block.entity.BannerPatternLayers;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.domi.furnace.api.nbt.Snbt;
import org.domi.furnace.compat.paper.ProfileValue;

/**
 * 필드 리다이렉트 대상(block-entity.spec, 2026-12-22): 머리의 {@code owner}·{@code noteBlockSound}, 배너의 {@code patterns}·{@code baseColor}·
 * {@code serialisingForNetwork}, 침대의 {@code color}. 머리 주인과 배너 무늬는 서버 저장 꼴(SNBT)을 Paper 값으로 바꾸고, 서버 값이 그대로면 같은 객체를 준다.
 * 바탕 색·침대 색은 바닐라가 만들 때 블록에서 정하고 서버 동작에는 쓰지 않는 값이라 이 객체에 딸린 값이다(처음은 블록의 색).
 */
public final class NmsHeadsAndBanners {

    private NmsHeadsAndBanners() {}

    private static final String OWNER = "SkullBlockEntity#profile", SOUND = "SkullBlockEntity#noteBlockSound", PATTERNS = "BannerBlockEntity#patterns";

    // ------------------------------------------------------------------ 머리

    public static ResolvableProfile owner(BlockEntity be) { return NmsBlockEntityState.same(be, OWNER, savedText(be, OWNER, "profile"), s -> profile(Snbt.parse(s))); }

    public static void owner(BlockEntity be, ResolvableProfile v) {
        Object tag = v == null ? null : value(v).toNbt();
        setSavedText(be, OWNER, "profile", tag);
        NmsBlockEntityState.remember(be, OWNER, savedText(be, OWNER, "profile"), v);
    }

    public static ResourceLocation noteBlockSound(BlockEntity be) { return NmsBlockEntityState.name(be, SOUND, "note_block_sound"); }

    public static void noteBlockSound(BlockEntity be, ResourceLocation v) { NmsBlockEntityState.name(be, SOUND, "note_block_sound", v); }

    private static ResolvableProfile profile(Object tag) {
        ProfileValue v = ProfileValue.fromNbt(tag);
        if (v == null) throw new IllegalStateException("not a profile: " + tag);
        return profile(v);
    }

    /** 서버 프로필 값 → 바닐라 값(정해진 것이면 Static, 이름·UUID 하나뿐이면 Dynamic — ResolvableProfile 코덱과 같은 갈래. 머리 아이템 메타의 {@code profile} 칸도 쓴다). */
    public static ResolvableProfile profile(ProfileValue v) {
        PropertyMap props = Profiles.map(v.properties());
        if (v.name() != null && v.id() != null) return ResolvableProfile.createResolved(new GameProfile(v.id(), v.name(), props));
        if (props.isEmpty() && v.name() != null) return ResolvableProfile.createUnresolved(v.name());
        if (props.isEmpty() && v.id() != null) return ResolvableProfile.createUnresolved(v.id());
        return new ResolvableProfile.Static(Either.right(new ResolvableProfile.Partial(Optional.ofNullable(v.name()), Optional.ofNullable(v.id()), props)),
                PlayerSkin.Patch.EMPTY);
    }

    /** 바닐라 값 → 서버 프로필 값. */
    public static ProfileValue value(ResolvableProfile p) {
        return p.unpack().map(full -> new ProfileValue(full.id(), full.name(), list(full.properties())),
                part -> new ProfileValue(part.id().orElse(null), part.name().orElse(null), list(part.properties())));
    }

    private static List<ProfileProperty> list(PropertyMap map) {
        List<ProfileProperty> props = new ArrayList<>();
        for (Property x : map.values()) props.add(Profiles.paper(x));
        return props;
    }

    // ------------------------------------------------------------------ 배너·침대

    public static BannerPatternLayers patterns(BlockEntity be) {
        String s = savedText(be, PATTERNS, "patterns");
        return NmsBlockEntityState.same(be, PATTERNS, s == null ? "[]" : s, v -> v.equals("[]") ? BannerPatternLayers.EMPTY
                : NmsComponentCodecs.decode(BannerPatternLayers.CODEC, "minecraft:banner_patterns", v));
    }

    public static void patterns(BlockEntity be, BannerPatternLayers v) {
        String s = NmsComponentCodecs.encode(BannerPatternLayers.CODEC, "minecraft:banner_patterns", java.util.Objects.requireNonNull(v, "banner patterns"));
        setSavedText(be, PATTERNS, "patterns", s.equals("[]") ? null : Snbt.parse(s));
        String now = savedText(be, PATTERNS, "patterns");
        NmsBlockEntityState.remember(be, PATTERNS, now == null ? "[]" : now, v);
    }

    public static DyeColor bannerBase(BlockEntity be) { return color(be, "BannerBlockEntity#baseColor"); }

    public static void bannerBase(BlockEntity be, DyeColor v) { be.furnaceSetOwn("BannerBlockEntity#baseColor", v); }

    public static DyeColor bed(BlockEntity be) { return color(be, "BedBlockEntity#color"); }

    public static void bed(BlockEntity be, DyeColor v) { be.furnaceSetOwn("BedBlockEntity#color", v); }

    private static DyeColor color(BlockEntity be, String key) { return (DyeColor) be.furnaceOwn(key, () -> NmsBlockFields.color(be.getBlockState().getBlock())); }

    /** Paper: 네트워크로 보내는 중인가 — 저장 메서드가 부르는 동안만 참으로 바꾼다. */
    @SuppressWarnings("unchecked")
    public static ThreadLocal<Boolean> serialisingForNetwork(BlockEntity be) {
        return (ThreadLocal<Boolean>) be.furnaceOwn("BannerBlockEntity#serialisingForNetwork", () -> ThreadLocal.withInitial(() -> Boolean.FALSE));
    }

    // ------------------------------------------------------------------ 저장 꼴 SNBT 한 칸

    private static String savedText(BlockEntity be, String key, String tag) {
        return (String) NmsBlockEntityState.read(be, key, n -> n.contains(tag) ? Snbt.write(n.get(tag)) : null);
    }

    private static void setSavedText(BlockEntity be, String key, String tag, Object value) {
        NmsBlockEntityState.write(be, key, value == null ? null : Snbt.write(value), n -> {
            if (value == null) n.remove(tag);
            else n.put(tag, value);
        });
    }
}
