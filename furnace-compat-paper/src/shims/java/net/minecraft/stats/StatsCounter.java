package net.minecraft.stats;

/** {@code new StatsCounter()}: 서버와 이어지지 않은 제 통계 표를 드는 것(바닐라 생성자). 읽기·쓰기 몸통은 Paper 것이 이 표로 돈다. */
class StatsCounter {

    private it.unimi.dsi.fastutil.objects.Object2IntMap<Stat<?>> furnaceOwn;

    /** 생성기 전용 생성자(바닐라에 없음) — 서버 것을 보는 하위 클래스가 쓴다. */
    protected StatsCounter(org.domi.furnace.compat.nms.ShimCtor tag) { super(); }

    public StatsCounter() {
        super();
        it.unimi.dsi.fastutil.objects.Object2IntMap<Stat<?>> map = it.unimi.dsi.fastutil.objects.Object2IntMaps.synchronize(new it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap<>());
        map.defaultReturnValue(0);
        furnaceOwn = map;
    }

    /** 호환 모듈 전용: 제 표(서버 통계 보기면 null). */
    public it.unimi.dsi.fastutil.objects.Object2IntMap<Stat<?>> furnaceOwnStats() { return furnaceOwn; }
}
