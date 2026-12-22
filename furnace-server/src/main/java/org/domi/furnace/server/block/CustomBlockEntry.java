// 사용자 블록 표시 하나(공개 API CustomBlocks): 종류 키 + 칸 데이터 + 놓인 자리(Cell). 청크 컬럼이 칸마다 들고, 칸의 상태가 바뀌면 컬럼이 지운다.
// 키·데이터는 불변으로 다룬다 — 데이터를 바꿀 때는 새 표시로 갈아 끼운다(Cell 은 이어 간다 — 같은 놓임이라는 표시).
package org.domi.furnace.server.block;

import java.util.Objects;
import org.domi.furnace.server.block.entity.BlockEntity;
import org.domi.furnace.server.block.entity.ContainerBlockEntity;
import org.domi.furnace.server.net.io.nbt.NbtCompound;

/** @param data 칸 데이터(빈 것일 수 있다). 넣은 뒤 고치지 않는다. */
public record CustomBlockEntry(String key, NbtCompound data, Cell cell) {

    /** 놓인 자리 하나의 살아 있는 것. 그 칸을 가진 region 스레드에서만(불러오는 중에는 아직 아무도 안 보는 청크의 스레드). */
    public static final class Cell {
        /** 등록된 종류가 아이템 칸·틱을 가질 때의 블록 엔티티, 없으면 null. */
        private BlockEntity entity;
        /** 블록 엔티티로 올리지 않은 저장 NBT(등록이 없는 동안 그대로 보관), 없으면 null. */
        private NbtCompound stored;

        public BlockEntity entity() { return entity; }

        public NbtCompound stored() { return stored; }

        /** 블록 엔티티로 올렸다. stored 는 그 안으로 들어갔으면 비운다. */
        public void attach(BlockEntity be, boolean tookStored) {
            entity = be;
            if (tookStored) stored = null;
        }

        /** 블록 엔티티를 내려 저장 꼴로 둔다. */
        public void detach() {
            NbtCompound now = savedEntity();
            entity = null;
            stored = now;
        }

        /** 저장할 블록 엔티티 NBT, 없거나 비었으면 null. */
        public NbtCompound savedEntity() {
            if (!(entity instanceof ContainerBlockEntity c)) return stored == null ? null : stored.copy();   // 틱만 받는 것은 저장할 것이 없다
            NbtCompound tag = c.saveWithoutMetadata();
            return tag.tags().isEmpty() ? null : tag;
        }
    }

    public CustomBlockEntry {
        Objects.requireNonNull(key, "key");
        if (data == null) data = new NbtCompound();
        if (cell == null) cell = new Cell();
    }

    /** 새로 놓인 표시. */
    public CustomBlockEntry(String key, NbtCompound data) { this(key, data, null); }

    /** 불러온 표시: stored 는 저장된 블록 엔티티 NBT(null 가능). */
    public static CustomBlockEntry loaded(String key, NbtCompound data, NbtCompound stored) {
        var e = new CustomBlockEntry(key, data, null);
        e.cell.stored = stored;
        return e;
    }

    /** 같은 놓임의 데이터만 바꾼 표시. */
    public CustomBlockEntry withData(NbtCompound data) { return new CustomBlockEntry(key, data, cell); }

    /** 같은 놓임인가(데이터만 바뀐 것 포함). */
    public boolean samePlacement(CustomBlockEntry other) { return other != null && other.cell == cell; }
}
