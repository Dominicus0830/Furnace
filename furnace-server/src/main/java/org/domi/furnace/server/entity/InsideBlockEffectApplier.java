// 바닐라 1.21.8 InsideBlockEffectApplier.StepBasedCollector: 지나간 칸의 효과를 모아 걸음(step)마다 정해진 차례로 적용한다.
package org.domi.furnace.server.entity;

import java.util.ArrayList;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;

import org.domi.furnace.server.block.Pos;

/** 주인 region 스레드 전용. 모으는 중이 아니면(칸 순회 밖에서 블록의 entityInside 를 직접 부른 경우) 바로 적용한다. */
public final class InsideBlockEffectApplier {

    /** 선언 차례가 한 걸음 안의 적용 차례다. */
    public enum Type { FREEZE, FIRE_IGNITE, LAVA_IGNITE, EXTINGUISH }

    private static final Type[] TYPES = Type.values();

    private record Effect(Type type, Pos at) {}

    private final BiConsumer<Type, Pos> effect;
    private final Effect[] pending = new Effect[TYPES.length];
    @SuppressWarnings("unchecked")
    private final ArrayList<Runnable>[] before = new ArrayList[TYPES.length], after = new ArrayList[TYPES.length];
    private final ArrayList<Object> collected = new ArrayList<>();
    private int lastStep = -1;
    private boolean collecting;

    /** @param effect 효과 하나를 엔티티(또는 플레이어)에게 적용한다. 둘째 인자는 효과를 낸 칸(없으면 null). */
    public InsideBlockEffectApplier(BiConsumer<Type, Pos> effect) { this.effect = effect; }

    public void begin() { collecting = true; }

    public void advanceStep(int step) {
        if (lastStep != step) {
            lastStep = step;
            flushStep();
        }
    }

    public void apply(Type type, Pos at) {
        if (collecting) pending[type.ordinal()] = new Effect(type, at);
        else effect.accept(type, at);
    }

    public void runBefore(Type type, Runnable r) { add(before, type, r); }

    public void runAfter(Type type, Runnable r) { add(after, type, r); }

    private void add(ArrayList<Runnable>[] to, Type type, Runnable r) {
        if (!collecting) {
            r.run();
            return;
        }
        int i = type.ordinal();
        if (to[i] == null) to[i] = new ArrayList<>(1);
        to[i].add(r);
    }

    private void flushStep() {
        for (int i = 0; i < TYPES.length; i++) {
            drain(before[i]);
            if (pending[i] != null) {
                collected.add(pending[i]);
                pending[i] = null;
            }
            drain(after[i]);
        }
    }

    private void drain(ArrayList<Runnable> from) {
        if (from == null || from.isEmpty()) return;
        collected.addAll(from);
        from.clear();
    }

    /** 모은 차례대로 적용한다. 그 사이에 죽거나 사라지면 남은 것은 버린다. */
    public void applyAndClear(BooleanSupplier alive) {
        flushStep();
        collecting = false;
        for (int i = 0; i < collected.size() && alive.getAsBoolean(); i++) {
            Object o = collected.get(i);
            if (o instanceof Effect e) effect.accept(e.type(), e.at());
            else ((Runnable) o).run();
        }
        collected.clear();
        lastStep = -1;
    }
}
