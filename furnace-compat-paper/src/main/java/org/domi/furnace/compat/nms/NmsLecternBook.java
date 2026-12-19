package org.domi.furnace.compat.nms;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.domi.furnace.compat.paper.ItemNbtCodec;

/**
 * 필드 리다이렉트 대상(block-entity.spec 의 {@code book =>} 줄, 2026-12-19): 독서대 블록 엔티티의 바닐라 {@code book} 필드 읽기.
 * 월드의 보기는 서버 독서대의 책을 그 칸의 주인 스레드에서 읽는다({@code ChunkAccess#furnaceBlockInventory} — 서버의 독서대 한 칸 인벤토리, 책 서명 풀이까지 끝난 값).
 * 떨어진 것은 저장 꼴의 {@code Book} 항목에서 읽는다. 읽을 때마다 그때의 값 사본이다 — 바닐라처럼 같은 객체를 주고받는 것은 아니며,
 * 책을 바꾸는 길은 서버의 칸 쓰기(setBook + has_book 상태)뿐이라 필드 대입은 이어 주지 않는다(쓰기 접근자 없음 — 거절).
 */
public final class NmsLecternBook {

    private NmsLecternBook() {}

    public static ItemStack book(BlockEntity self) {
        org.domi.furnace.api.item.ItemStack now;
        if (self.furnaceViewChunk() != null) {
            now = self.furnaceViewChunk().furnaceBlockInventory(self, "LecternBlockEntity#book", inv -> {
                try {
                    return inv.get(0).join();
                } catch (java.util.concurrent.CompletionException e) {
                    if (e.getCause() instanceof RuntimeException r) throw r;
                    throw e;
                }
            });
        } else {
            now = ItemNbtCodec.readBook(self.furnaceDetachedSave());
        }
        return now == null || now.isEmpty() ? ItemStack.EMPTY : ItemStack.fromFurnace(now, now.amount());
    }
}
