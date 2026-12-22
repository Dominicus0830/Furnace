package org.domi.furnace.compat.nms;

import org.domi.furnace.api.nbt.NbtCompound;

/**
 * 월드 밖 블록 엔티티가 자기 저장 꼴 말고 따로 드는 살아 있는 객체(모닥불 배열처럼 플러그인이 받아 안에서 고치는 것, 2026-12-22).
 * 저장 꼴을 만들 때 {@link #save} 가 지금 값을 싣고, 새 내용을 실으면 {@link #load} 가 같은 객체에 옮긴다(바닐라 loadAdditional 도 같은 배열에 옮겨 적는다).
 */
public interface NmsDetachedPart {
    void save(NbtCompound out);

    void load(NbtCompound in);
}
