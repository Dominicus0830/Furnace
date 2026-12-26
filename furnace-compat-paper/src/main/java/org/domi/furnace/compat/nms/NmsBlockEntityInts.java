package org.domi.furnace.compat.nms;

import net.minecraft.world.level.block.entity.BlockEntity;
import org.domi.furnace.api.nbt.NbtCompound;

/**
 * 필드 리다이렉트 대상(block-entity.spec 의 정수 필드 줄, 2026-12-20): 깔때기 cooldownTime, 장식 책장 lastInteractedSlot, 제작기 craftingTicksRemaining,
 * 신호기 levels, 화로 litTime·litDuration·cookingProgress·cookingTotalTime. 월드의 보기는 서버 블록 엔티티의 같은 이름 정수 필드를 그 칸의 주인 스레드에서 읽고 쓴다({@link NmsBlockEntityFields}).
 * 서버가 필드를 갱신하는 메서드 모양이 Paper 와 달라 짝 증명은 안 되므로(FieldProof 못함) 서버 값을 그대로 따라간다.
 * 떨어진 것은 서버가 저장하는 같은 정수 태그에서 읽고 쓰며, 태그가 없으면 서버 load 와 같은 처음 값(깔때기만 -1)이다.
 */
public final class NmsBlockEntityInts {

    private NmsBlockEntityInts() {}

    private static int get(BlockEntity be, String key, String tag, int absent) {
        if (be.furnaceViewChunk() != null) return (Integer) NmsBlockEntityFields.named(be, key);
        NbtCompound n = be.furnaceDetachedSave();
        return n.contains(tag) ? n.getInt(tag) : absent;
    }

    private static void set(BlockEntity be, String key, String tag, int v) {
        if (be.furnaceViewChunk() != null) {
            NmsBlockEntityFields.setNamed(be, key, v);
            return;
        }
        NbtCompound n = be.furnaceDetachedSave();
        n.putInt(tag, v);
        be.furnaceDetachedLoad(n);
    }

    public static int hopperCooldown(BlockEntity be) { return get(be, "HopperBlockEntity#cooldownTime", "TransferCooldown", -1); }

    public static void hopperCooldown(BlockEntity be, int v) { set(be, "HopperBlockEntity#cooldownTime", "TransferCooldown", v); }

    // 벌집 최대 벌 수(Paper 추가 칸 — 서버 Bukkit API 설정 메서드도 쓰므로 짝 증명이 안 된다). 떨어진 것은 Bukkit.MaxEntities, 없으면 서버 load 처럼 3
    public static int beehiveMaxBees(BlockEntity be) { return get(be, "BeehiveBlockEntity#maxBees", "Bukkit.MaxEntities", 3); }

    public static void beehiveMaxBees(BlockEntity be, int v) { set(be, "BeehiveBlockEntity#maxBees", "Bukkit.MaxEntities", v); }

    public static int bookshelfSlot(BlockEntity be) { return get(be, "ChiseledBookShelfBlockEntity#lastInteractedSlot", "last_interacted_slot", 0); }

    public static void bookshelfSlot(BlockEntity be, int v) { set(be, "ChiseledBookShelfBlockEntity#lastInteractedSlot", "last_interacted_slot", v); }

    public static int crafterTicks(BlockEntity be) { return get(be, "CrafterBlockEntity#craftingTicksRemaining", "crafting_ticks_remaining", 0); }

    public static void crafterTicks(BlockEntity be, int v) { set(be, "CrafterBlockEntity#craftingTicksRemaining", "crafting_ticks_remaining", v); }

    // 화로(서버 틱은 태우기·굽기를 도우미 메서드로 나눠 짝 증명이 안 된다). 떨어진 것은 저장 태그 lit_time_remaining·cooking_time_spent·cooking_total_time(서버 load 와 같이 없으면 0)

    public static int furnaceLitTime(BlockEntity be) { return get(be, "AbstractFurnaceBlockEntity#litTime", "lit_time_remaining", 0); }

    public static void furnaceLitTime(BlockEntity be, int v) { set(be, "AbstractFurnaceBlockEntity#litTime", "lit_time_remaining", v); }

    public static int furnaceCookingProgress(BlockEntity be) { return get(be, "AbstractFurnaceBlockEntity#cookingProgress", "cooking_time_spent", 0); }

    public static void furnaceCookingProgress(BlockEntity be, int v) { set(be, "AbstractFurnaceBlockEntity#cookingProgress", "cooking_time_spent", v); }

    public static int furnaceCookingTotalTime(BlockEntity be) { return get(be, "AbstractFurnaceBlockEntity#cookingTotalTime", "cooking_total_time", 0); }

    public static void furnaceCookingTotalTime(BlockEntity be, int v) { set(be, "AbstractFurnaceBlockEntity#cookingTotalTime", "cooking_total_time", v); }

    /** litDuration(저장 키 lit_total_time)은 필드를 바로 쓴다 — 떨어진 블록 엔티티는 그 객체에 딸린 값이다({@link NmsDetachedFields}). */
    public static int furnaceLitDuration(BlockEntity be) {
        return (Integer) NmsBlockEntityFields.named(be, "AbstractFurnaceBlockEntity#litDuration");
    }

    public static void furnaceLitDuration(BlockEntity be, int v) {
        NmsBlockEntityFields.setNamed(be, "AbstractFurnaceBlockEntity#litDuration", v);
    }

    public static int beaconLevels(BlockEntity be) { return get(be, "BeaconBlockEntity#levels", "Levels", 0); }

    public static void beaconLevels(BlockEntity be, int v) { set(be, "BeaconBlockEntity#levels", "Levels", v); }
}
