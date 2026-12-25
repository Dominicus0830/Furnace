package org.domi.furnace.compat.nms;

import net.minecraft.network.chat.Component;
import net.minecraft.world.LockCode;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.domi.furnace.api.nbt.NbtCompound;

/**
 * 필드 리다이렉트 대상(block-entity.spec 의 {@code lockKey =>}·{@code name =>} 줄, 2026-12-19): 용기 블록 엔티티(BaseContainerBlockEntity)의
 * Paper 필드 {@code lockKey}(LockCode)와 {@code name}(Component, 이름이 없으면 null).
 * 월드의 보기는 서버 용기의 {@code lock}(열쇠 조건, 없으면 null — 저장 꼴로 주고받는다)·{@code customName}(JSON 글)을 그 칸의 주인 스레드에서 읽고 쓴다
 * ({@link NmsBlockEntityFields} — 스레드 규칙은 같음). 떨어진 것은 저장 꼴의 {@code lock}·{@code CustomName} 에서 읽고 쓴다.
 * 바닐라 {@code LockCode.fromTag} 처럼 없거나 못 읽는 조건은 잠기지 않음({@code NO_LOCK}), 쓸 때도 잠기지 않음이면 서버에는 null 로 둔다.
 */
public final class NmsContainerNameLock {

    private NmsContainerNameLock() {}

    private static final String LOCK = "ContainerBlockEntity#lock";
    private static final String LOCK_TAG = "lock";
    private static final String NAME = "ContainerBlockEntity#customName";

    private static boolean inWorld(BlockEntity be) { return be.furnaceViewChunk() != null; }

    public static LockCode lockKey(BlockEntity be) { return lock(be, LOCK); }

    public static void lockKey(BlockEntity be, LockCode code) { setLock(be, code, LOCK); }

    public static Component name(BlockEntity be) { return nameOf(be, NAME, "CustomName"); }

    public static void name(BlockEntity be, Component name) { setName(be, name, NAME, "CustomName"); }

    /** 배너(BannerBlockEntity.name, 서버 customName JSON). */
    public static Component bannerName(BlockEntity be) { return nameOf(be, "BannerBlockEntity#customName", "CustomName"); }

    public static void bannerName(BlockEntity be, Component name) { setName(be, name, "BannerBlockEntity#customName", "CustomName"); }

    /** 신호기(BeaconBlockEntity.name·lockKey, 서버 customName·lock). */
    public static Component beaconName(BlockEntity be) { return nameOf(be, "BeaconBlockEntity#customName", "CustomName"); }

    public static void beaconName(BlockEntity be, Component name) { setName(be, name, "BeaconBlockEntity#customName", "CustomName"); }

    public static LockCode beaconLockKey(BlockEntity be) { return lock(be, "BeaconBlockEntity#lock"); }

    public static void beaconLockKey(BlockEntity be, LockCode code) { setLock(be, code, "BeaconBlockEntity#lock"); }

    /** 머리(SkullBlockEntity.customName, 저장 꼴 키는 소문자 custom_name). */
    public static Component skullName(BlockEntity be) { return nameOf(be, "SkullBlockEntity#customName", "custom_name"); }

    public static void skullName(BlockEntity be, Component name) { setName(be, name, "SkullBlockEntity#customName", "custom_name"); }

    /** 마법 부여대(EnchantingTableBlockEntity.name): 서버가 그 블록 엔티티를 두지 않아 월드의 보기는 없다 — 월드 밖 저장 꼴만. */
    public static Component enchantingName(BlockEntity be) { return nameOf(be, "EnchantingTableBlockEntity#customName", "CustomName"); }

    public static void enchantingName(BlockEntity be, Component name) { setName(be, name, "EnchantingTableBlockEntity#customName", "CustomName"); }

    private static LockCode lock(BlockEntity be, String key) {
        NbtCompound saved = inWorld(be) ? (NbtCompound) NmsBlockEntityFields.named(be, key) : be.furnaceDetachedSave();
        return saved == null || !(saved.get(LOCK_TAG) instanceof NbtCompound c) ? LockCode.NO_LOCK : NmsBlockEntityCodecs.lock(c);
    }

    private static void setLock(BlockEntity be, LockCode code, String key) {
        NbtCompound c = code == null || code.equals(LockCode.NO_LOCK) ? null : NmsBlockEntityCodecs.save(code);
        if (inWorld(be)) {
            NmsBlockEntityFields.setNamed(be, key, c == null ? null : new NbtCompound().putCompound(LOCK_TAG, c));
            return;
        }
        NbtCompound n = be.furnaceDetachedSave();
        if (c == null) n.remove(LOCK_TAG); else n.putCompound(LOCK_TAG, c);
        be.furnaceDetachedLoad(n);
    }

    private static Component nameOf(BlockEntity be, String key, String tag) {
        String json = inWorld(be) ? (String) NmsBlockEntityFields.named(be, key) : be.furnaceDetachedSave().getString(tag);
        return json == null || json.isEmpty() ? null : Component.Serializer.fromJson(json, null);
    }

    private static void setName(BlockEntity be, Component name, String key, String tag) {
        String json = name == null ? null : Component.Serializer.toJson(name, null);
        if (inWorld(be)) {
            NmsBlockEntityFields.setNamed(be, key, json);
            return;
        }
        NbtCompound n = be.furnaceDetachedSave();
        if (json == null) n.remove(tag); else n.putString(tag, json);
        be.furnaceDetachedLoad(n);
    }
}
