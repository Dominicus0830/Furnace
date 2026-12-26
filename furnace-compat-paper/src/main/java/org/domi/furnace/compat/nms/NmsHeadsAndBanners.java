package org.domi.furnace.compat.nms;

import com.destroystokyo.paper.profile.ProfileProperty;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtBridge;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.DyeColor;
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

    private static final String OWNER = "SkullBlockEntity#owner", SOUND = "SkullBlockEntity#noteBlockSound", PATTERNS = "BannerBlockEntity#itemPatterns";

    // ------------------------------------------------------------------ 머리

    public static GameProfile owner(BlockEntity be) { return NmsBlockEntityState.same(be, OWNER, savedText(be, OWNER, "SkullOwner"), s -> profile(Snbt.parse(s))); }

    public static void owner(BlockEntity be, GameProfile v) {
        Object tag = v == null ? null : value(v).toNbt();
        setSaved(be, OWNER, "SkullOwner", tag);
        NmsBlockEntityState.remember(be, OWNER, savedText(be, OWNER, "SkullOwner"), v);
    }

    public static ResourceLocation noteBlockSound(BlockEntity be) { return NmsBlockEntityState.name(be, SOUND, "note_block_sound"); }

    public static void noteBlockSound(BlockEntity be, ResourceLocation v) { NmsBlockEntityState.name(be, SOUND, "note_block_sound", v); }

    private static GameProfile profile(Object tag) {
        ProfileValue v = tag instanceof org.domi.furnace.api.nbt.NbtCompound c ? ProfileValue.fromNbt(c) : null;
        if (v == null) throw new IllegalStateException("not a profile: " + tag);
        return profile(v);
    }

    /** 서버 프로필 값 → 바닐라 프로필(머리 아이템 메타도 쓴다). */
    public static GameProfile profile(ProfileValue v) {
        GameProfile out = new GameProfile(v.id(), v.name());
        for (ProfileProperty p : v.properties()) out.getProperties().put(p.getName(), new Property(p.getName(), p.getValue(), p.getSignature()));
        return out;
    }

    /** 바닐라 프로필 → 서버 프로필 값. */
    public static ProfileValue value(GameProfile p) {
        List<ProfileProperty> props = new ArrayList<>();
        for (Property x : p.getProperties().values()) props.add(new ProfileProperty(x.getName(), x.getValue(), x.getSignature()));
        return new ProfileValue(p.getId(), p.getName(), props);
    }

    // ------------------------------------------------------------------ 배너·침대

    /** Paper {@code itemPatterns}: 배너에 붙은 무늬 {@code [{Pattern, Color}]}. 무늬가 없으면 null. */
    public static ListTag itemPatterns(BlockEntity be) {
        return NmsBlockEntityState.same(be, PATTERNS, savedText(be, PATTERNS, "Patterns"), v -> (ListTag) NbtBridge.fromFurnace(Snbt.parse(v)));
    }

    /** Paper {@code patterns}: 바탕색과 무늬로 만든 목록의 기억. 서버 무늬가 그새 바뀌었으면 null 이라 {@code getPatterns} 가 다시 만든다. */
    public static List<?> patterns(BlockEntity be) { return NmsBlockEntityState.same(be, PATTERNS + "List", String.valueOf(savedText(be, PATTERNS, "Patterns")), v -> null); }

    public static void patterns(BlockEntity be, List<?> v) {
        NmsBlockEntityState.remember(be, PATTERNS + "List", String.valueOf(savedText(be, PATTERNS, "Patterns")), v);
    }

    public static void itemPatterns(BlockEntity be, ListTag v) {
        setSaved(be, PATTERNS, "Patterns", v == null ? null : NbtBridge.toFurnace(v));
        NmsBlockEntityState.remember(be, PATTERNS, savedText(be, PATTERNS, "Patterns"), v);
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

    /** 1.20.1 저장 꼴의 한 칸(SkullOwner 는 묶음, Patterns 는 목록)을 SNBT 로. 월드에서는 서버가 API 묶음·자바 목록을 그대로 준다. */
    private static String savedText(BlockEntity be, String key, String tag) {
        Object v = NmsBlockEntityState.read(be, key, n -> n.contains(tag) ? n.get(tag) : null);
        if (v instanceof List<?> l) {
            org.domi.furnace.api.nbt.NbtList out = new org.domi.furnace.api.nbt.NbtList();
            for (Object o : l) out.add(o);
            v = out;
        }
        return v == null ? null : Snbt.write(v);
    }

    private static void setSaved(BlockEntity be, String key, String tag, Object value) {
        Object server = value instanceof org.domi.furnace.api.nbt.NbtList l ? l.values() : value;
        NmsBlockEntityState.write(be, key, server, n -> {
            if (value == null) n.remove(tag);
            else n.put(tag, value);
        });
    }
}
