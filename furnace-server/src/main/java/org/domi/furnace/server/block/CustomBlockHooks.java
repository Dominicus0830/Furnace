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

        /**
         * 칸에서 표시가 빠졌다(칸 상태가 바뀜). 등록된 종류라 처리했으면 true — 내용물 쏟기까지 끝낸 것이고, 바탕 상태의 바닐라 onRemove 는 부르지 않는다.
         */
        boolean removed(BlockLevel level, Pos pos, CustomBlockEntry entry, int oldState);

        /** 이 표시의 종류가 아이템 칸이나 틱을 가지면 새 블록 엔티티(CustomBlockEntity), 아니면(등록되지 않은 것 포함) null. */
        org.domi.furnace.server.block.entity.BlockEntity newBlockEntity(CustomBlockEntry entry, Pos pos, int state);

        /** logic 이 지금 등록된 entry 종류의 것인가(등록이 바뀌었으면 거짓 — 블록 엔티티를 내리고 다시 만든다). */
        boolean current(CustomBlockEntry entry, CustomBlockLogic logic);

        /** 등록된 종류의 칸이 복사로 생겼다(표시는 이미 달려 있다). */
        void copied(BlockLevel level, Pos pos, CustomBlockEntry entry);

        /** 플레이어가 그 칸을 디뎠다(플레이어 이동의 stepOn 자리). 등록된 종류라 처리했으면 true. */
        boolean playerStepOn(BlockLevel level, Pos pos, CustomBlockEntry entry, int state, org.domi.furnace.server.entity.Player player);

        /** 블록 면 오른쪽 클릭으로 사용자 블록 아이템을 놓는다(BlockItem.place 자리). stack 이 사용자 블록 아이템이 아니면 null. */
        InteractionResult place(BlockLevel level, BlockActor actor, int hand, ItemStack stack, Hit hit);

        /** 청크 무작위 틱 끝: 무작위 틱 받는 종류의 표시마다 바닐라와 같은 확률로(레벨 난수는 쓰지 않는다). */
        void randomTicks(ChunkLevel level, org.domi.furnace.server.world.ChunkColumn col, int x0, int z0, int randomTickSpeed);

        /** 클라이언트에 다른 상태로 보이는 종류가 있는가(싸게 — 없으면 보내는 길이 칸 표시를 찾지 않는다). */
        boolean anyAppearance();

        /** 표시 entry 가 붙은 state 칸이 클라이언트에 보일 상태(바탕 상태 그대로일 수 있다). 등록되지 않았거나 state 가 그 바탕 상태가 아니면 -1. */
        int appearance(CustomBlockEntry entry, int state);
    }

    /** 사용자 블록 칸에 묶인 동작이 다는 표시(바닐라 블록과 갈리는 자리 — 오른쪽 클릭 FAIL 은 아이템 사용으로 넘어가지 않는다). */
    public interface Bound {}

    private static volatile Handler handler;
    /** 클라이언트 모양 세대: 종류마다 보이는 상태가 바뀔 때 오른다 — 그 전에 만든 청크 본문 캐시는 버린다. */
    private static volatile int epoch;
    /** 그냥 놓인 바닐라 블록의 상태 → 클라이언트에 보일 상태(길이 = 상태 수). 정한 것이 없으면 null. */
    private static volatile int[] vanillaLooks;

    private CustomBlockHooks() {}

    /** 등록이 없으면 null. */
    public static Handler get() { return handler; }

    public static void install(Handler h) { handler = h; }

    /** 지금 끼운 것이 h 일 때만 뺀다. */
    public static void uninstall(Handler h) { if (handler == h) handler = null; }

    public static int epoch() { return epoch; }

    /** 표시 entry 가 붙은 state 칸이 지금 사용자 블록으로 동작하는가(등록된 종류이고 state 가 그 바탕 상태). */
    public static boolean active(CustomBlockEntry entry, int state) {
        Handler h = handler;
        return h != null && h.appearance(entry, state) >= 0;
    }

    /**
     * 표시 없이 놓인 복사 칸에 표시를 단다(구조물 배치·/clone, 블록을 모두 놓은 뒤). 동작하는 종류면 state 로 칸을 맞추고 단 뒤 copied 를 부른다. 등록되지 않은
     * 종류의 칸은 바닐라 블록이므로 칸이 state 그대로일 때만 잠든 표시를 옮긴다(놓는 동안 바닐라 규칙으로 바뀌었으면 원래 칸에서도 지워졌을 표시다).
     */
    public static void finishCopy(BlockLevel level, Pos pos, int state, CustomBlockEntry entry, int flags) {
        boolean active = active(entry, state);
        if (!active && level.getBlockState(pos) != state) return;
        if (level.setCustomBlock(pos, state, entry, flags) && active) notifyCopied(level, pos, entry);
    }

    /** 표시를 단 채 놓은 복사 칸을 동작에 알린다. 그 사이 빠졌으면(생존 조건 등) 아무것도 하지 않는다. */
    public static void notifyCopied(BlockLevel level, Pos pos, CustomBlockEntry entry) {
        Handler h = handler;
        if (h != null && entry.samePlacement(level.customBlockAt(pos))) h.copied(level, pos, entry);
    }

    /** 그냥 놓인 바닐라 블록의 보이는 상태 표(CustomBlocks#showVanillaAs), 없으면 null. 고치지 않는다. */
    public static int[] vanillaLooks() { return vanillaLooks; }

    public static void vanillaLooks(int[] table) { vanillaLooks = table; }

    /** 칸이 없는 것(떨어지는 블록)의 보이는 상태. */
    public static int vanillaLook(int state) {
        int[] t = vanillaLooks;
        return t == null || state < 0 || state >= t.length ? state : t[state];
    }

    /** 보이는 상태가 바뀌었다(등록·해제). 끼우기·빼기 뒤에 부른다. */
    public static synchronized void bumpEpoch() { epoch++; }

    /**
     * 클라이언트에 보낼 그 칸의 상태: 등록된 사용자 블록 칸이면 그 모양, 아니면 그냥 놓인 바닐라 블록의 덮개 표(없으면 state). lx·lz 는 청크 안 0..15.
     * 정한 것이 없으면 volatile 읽기 둘로 끝난다.
     */
    public static int clientState(org.domi.furnace.server.world.ChunkColumn col, int lx, int y, int lz, int state) {
        Handler h = handler;
        int[] looks = vanillaLooks;
        if (mayBeCustom(h, looks, state) && col.hasCustomBlocks()) {
            CustomBlockEntry e = col.customBlockAt(lx, y, lz);
            int shown = e == null ? -1 : h.appearance(e, state);
            if (shown >= 0) return shown;
        }
        return looks == null ? state : looks[state];
    }

    /** 레벨 칸판 {@link #clientState(org.domi.furnace.server.world.ChunkColumn, int, int, int, int)}. */
    public static int clientState(BlockLevel level, Pos pos, int state) {
        Handler h = handler;
        int[] looks = vanillaLooks;
        if (mayBeCustom(h, looks, state)) {
            CustomBlockEntry e = level.customBlockAt(pos);
            int shown = e == null ? -1 : h.appearance(e, state);
            if (shown >= 0) return shown;
        }
        return looks == null ? state : looks[state];
    }

    /** 칸 표시를 찾아볼 까닭이 있는가: 다른 모양의 사용자 블록이 있거나, 덮개 표에서 사용자 블록 칸을 빼야 할 때. */
    private static boolean mayBeCustom(Handler h, int[] looks, int state) { return h != null && (looks != null || h.anyAppearance()) && h.carrier(state); }

    /**
     * 캐기 속도 맞춤 배율: 클라이언트는 보이는 상태로 진행을 예측하므로, 그 칸이 다른 상태로 보이면 서버 진행 / 클라이언트 진행.
     * 아니면(또는 클라이언트가 그 모양을 못 캐면) 1. 둘 다 같은 플레이어 파괴 속도(도구·효과·물속·땅 위)를 곱하므로 캐는 동안 배율이 유지된다.
     */
    public static double breakSpeedFactor(BlockLevel level, Pos pos, int state, BlockActor player, float serverProgress) {
        int shown = clientState(level, pos, state);
        if (shown == state) return 1.0;
        float client = BlockBehaviors.of(shown).getDestroyProgress(shown, player, level, pos);
        if (!(client > 0.0F) || Float.isInfinite(client) || Float.isNaN(serverProgress)) return 1.0;
        return serverProgress / client;
    }
}
