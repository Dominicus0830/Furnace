package org.domi.furnace.compat.nms;

import net.minecraft.world.level.block.entity.BlockEntity;
import org.domi.furnace.api.nbt.NbtCompound;

/**
 * 필드 리다이렉트 대상(block-entity.spec, 2026-12-22): 모닥불의 {@code cookingProgress}·{@code cookingTime}·{@code stopCooking}(바닐라·Paper final 배열 네 칸).
 * 그 칸의 주인 스레드(플러그인 이벤트·동기 작업)에는 서버의 배열 자체를 주므로 {@code be.cookingTime[0] = 5} 가 바로 서버에 닿는다. 다른 스레드에는 그때 값의 사본을 준다 —
 * 배열은 보기로 감쌀 수 없고 region 스레드 밖에서 서버 배열을 만지게 둘 수 없다(Paper 도 비동기에서는 블록 엔티티를 주지 않는다). 월드 밖은 이 객체의 배열이고 저장·싣기에 함께 간다.
 */
public final class NmsCampfires {

    private NmsCampfires() {}

    public static int[] progress(BlockEntity be) { return (int[]) array(be, 1); }

    public static int[] time(BlockEntity be) { return (int[]) array(be, 2); }

    public static boolean[] stop(BlockEntity be) { return (boolean[]) array(be, 3); }

    private static Object array(BlockEntity be, int i) {
        if (!NmsBlockEntityState.inWorld(be)) {
            Own own = (Own) be.furnaceOwn("CampfireBlockEntity#arrays", () -> new Own(be.furnaceDetachedSave()));
            return i == 1 ? own.progress : i == 2 ? own.time : own.stop;
        }
        Object[] a = (Object[]) NmsBlockEntityFields.named(be, "CampfireBlockEntity#arrays");
        if (a[0] == Thread.currentThread()) return a[i];
        return a[i] instanceof int[] n ? n.clone() : ((boolean[]) a[i]).clone();
    }

    /** 월드 밖 모닥불의 배열(저장 꼴 CookingTimes·CookingTotalTimes·Paper.StopCooking). */
    private static final class Own implements NmsDetachedPart {
        final int[] progress = new int[4], time = new int[4];
        final boolean[] stop = new boolean[4];

        Own(NbtCompound saved) { load(saved); }

        @Override
        public void load(NbtCompound in) {
            copy(in.getIntArray("CookingTimes"), progress);
            copy(in.getIntArray("CookingTotalTimes"), time);
            if (in.get("Paper.StopCooking") instanceof byte[] b) for (int i = 0; i < Math.min(4, b.length); i++) stop[i] = b[i] != 0;
        }

        private static void copy(int[] from, int[] to) { System.arraycopy(from, 0, to, 0, Math.min(from.length, to.length)); }

        @Override
        public void save(NbtCompound out) {
            out.putIntArray("CookingTimes", progress.clone());
            out.putIntArray("CookingTotalTimes", time.clone());
            byte[] b = new byte[4];
            boolean any = false;
            for (int i = 0; i < 4; i++) {
                b[i] = (byte) (stop[i] ? 1 : 0);
                any |= stop[i];
            }
            if (any) out.putByteArray("Paper.StopCooking", b);
            else out.remove("Paper.StopCooking");
        }
    }
}
