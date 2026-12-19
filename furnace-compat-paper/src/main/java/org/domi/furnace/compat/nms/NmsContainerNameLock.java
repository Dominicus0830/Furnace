package org.domi.furnace.compat.nms;

import net.minecraft.network.chat.Component;
import net.minecraft.world.LockCode;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.domi.furnace.api.nbt.NbtCompound;

/**
 * 필드 리다이렉트 대상(block-entity.spec 의 {@code lockKey =>}·{@code name =>} 줄, 2026-12-19): 용기 블록 엔티티(BaseContainerBlockEntity)의
 * Paper 필드 {@code lockKey}(LockCode)와 {@code name}(Component, 이름이 없으면 null).
 * 월드의 보기는 서버 용기의 {@code lock}(열쇠 글자, 없으면 null)·{@code customName}(JSON 글)을 그 칸의 주인 스레드에서 읽고 쓴다
 * ({@link NmsBlockEntityFields} — 스레드 규칙은 같음). 떨어진 것은 저장 꼴의 {@code Lock}·{@code CustomName} 에서 읽고 쓴다.
 * 바닐라 {@code LockCode.fromTag} 처럼 빈 열쇠는 잠기지 않음({@code NO_LOCK}), 쓸 때도 잠기지 않음이면 서버에는 null 로 둔다.
 */
public final class NmsContainerNameLock {

    private NmsContainerNameLock() {}

    private static final String LOCK = "ContainerBlockEntity#lock";
    private static final String NAME = "ContainerBlockEntity#customName";

    private static boolean inWorld(BlockEntity be) { return be.furnaceViewChunk() != null; }

    /** 바닐라 LockCode.NO_LOCK — 얇은 껍데기(일반 시험)에서는 정적 값이 비어 있어 같은 값(빈 열쇠)을 새로 만든다. */
    private static LockCode noLock() { return LockCode.NO_LOCK != null ? LockCode.NO_LOCK : new LockCode(""); }

    public static LockCode lockKey(BlockEntity be) {
        String key = inWorld(be) ? (String) NmsBlockEntityFields.named(be, LOCK) : be.furnaceDetachedSave().getString("Lock");
        return key == null || key.isEmpty() ? noLock() : new LockCode(key);
    }

    public static void lockKey(BlockEntity be, LockCode code) {
        String key = code == null || code.key().isEmpty() ? null : code.key();
        if (inWorld(be)) {
            NmsBlockEntityFields.setNamed(be, LOCK, key);
            return;
        }
        NbtCompound n = be.furnaceDetachedSave();
        if (key == null) n.remove("Lock"); else n.putString("Lock", key);
        be.furnaceDetachedLoad(n);
    }

    public static Component name(BlockEntity be) {
        String json = inWorld(be) ? (String) NmsBlockEntityFields.named(be, NAME) : be.furnaceDetachedSave().getString("CustomName");
        return json == null || json.isEmpty() ? null : Component.Serializer.fromJson(json, null);
    }

    public static void name(BlockEntity be, Component name) {
        String json = name == null ? null : Component.Serializer.toJson(name, null);
        if (inWorld(be)) {
            NmsBlockEntityFields.setNamed(be, NAME, json);
            return;
        }
        NbtCompound n = be.furnaceDetachedSave();
        if (json == null) n.remove("CustomName"); else n.putString("CustomName", json);
        be.furnaceDetachedLoad(n);
    }
}
