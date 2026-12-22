// 플러그인 사용자 블록(공개 API CustomBlocks)의 서버 입구. 플러그인 층이 처리기를 끼우고, 등록이 없으면 null 이라 입구마다 volatile 읽기 하나로 끝난다.
// 등록이 없으면 칸의 표시가 남아 있어도 바닐라 길만 돈다(표시는 칸 상태가 바뀔 때 지워지는 것만 컬럼이 맡는다).
package org.domi.furnace.server.block;

import org.domi.furnace.server.entity.ItemStack;

public final class CustomBlockHooks {

    /** 모두 그 칸을 가진 region 스레드에서 불린다. */
    public interface Handler {
        /** state 가 등록된 종류의 바탕 상태인가(싸게 — 칸 표시를 찾기 전 거르기). */
        boolean carrier(int state);

        /** 표시 entry 가 붙은 state 칸의 동작(그 칸 그 표시에 묶인 것), 종류가 등록되지 않았거나 state 가 그 바탕 상태가 아니면 null. */
        BlockBehavior behavior(CustomBlockEntry entry, int state);

        /** 칸에서 표시가 빠졌다(칸 상태가 바뀜). 등록된 종류라 처리했으면 true — 그때 바탕 상태의 바닐라 onRemove 는 부르지 않는다. */
        boolean removed(BlockLevel level, Pos pos, CustomBlockEntry entry, int oldState);

        /** 플레이어가 그 칸을 디뎠다(플레이어 이동의 stepOn 자리). 등록된 종류라 처리했으면 true. */
        boolean playerStepOn(BlockLevel level, Pos pos, CustomBlockEntry entry, int state, org.domi.furnace.server.entity.Player player);

        /** 블록 면 오른쪽 클릭으로 사용자 블록 아이템을 놓는다(BlockItem.place 자리). stack 이 사용자 블록 아이템이 아니면 null. */
        InteractionResult place(BlockLevel level, BlockActor actor, int hand, ItemStack stack, Hit hit);

        /** 청크 무작위 틱 끝: 무작위 틱 받는 종류의 표시마다 바닐라와 같은 확률로(레벨 난수는 쓰지 않는다). */
        void randomTicks(ChunkLevel level, org.domi.furnace.server.world.ChunkColumn col, int x0, int z0, int randomTickSpeed);
    }

    /** 사용자 블록 칸에 묶인 동작이 다는 표시(바닐라 블록과 갈리는 자리 — 오른쪽 클릭 FAIL 은 아이템 사용으로 넘어가지 않는다). */
    public interface Bound {}

    private static volatile Handler handler;

    private CustomBlockHooks() {}

    /** 등록이 없으면 null. */
    public static Handler get() { return handler; }

    public static void install(Handler h) { handler = h; }

    /** 지금 끼운 것이 h 일 때만 뺀다. */
    public static void uninstall(Handler h) { if (handler == h) handler = null; }
}
