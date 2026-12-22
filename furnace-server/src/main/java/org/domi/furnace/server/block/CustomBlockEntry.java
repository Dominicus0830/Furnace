// 사용자 블록 표시 하나(공개 API CustomBlocks): 종류 키 + 칸 데이터. 청크 컬럼이 칸마다 들고, 칸의 상태가 바뀌면 컬럼이 지운다.
// 불변으로 다룬다 — 데이터를 바꿀 때는 새 표시로 갈아 끼운다(컬럼 사본이 같은 표시를 같이 들어도 안전하게).
package org.domi.furnace.server.block;

import java.util.Objects;
import org.domi.furnace.server.net.io.nbt.NbtCompound;

/** @param data 칸 데이터(빈 것일 수 있다). 넣은 뒤 고치지 않는다. */
public record CustomBlockEntry(String key, NbtCompound data) {
    public CustomBlockEntry {
        Objects.requireNonNull(key, "key");
        if (data == null) data = new NbtCompound();
    }
}
