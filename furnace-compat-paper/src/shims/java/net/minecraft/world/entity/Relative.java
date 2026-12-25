package net.minecraft.world.entity;

import java.util.EnumSet;
import java.util.Set;

/**
 * 텔레포트 상대 좌표 표시(NMS shim 5e-3 — Axiom 이 {@code unpack} 으로 패킷의 상대 표시 비트를 푼다).
 * 상수(인자 포함)와 순서는 명세가 정한다. 비트 번호·{@code ALL}·{@code ROTATION}·풀기·묶기는 Paper 1.21.3 jar(javap)와 같다:
 * 비트는 순서 번호와 같고, {@code ALL}·{@code ROTATION}·{@code DELTA} 는 바꿀 수 없는 집합, {@code unpack} 은 새 {@link EnumSet}.
 */
enum Relative {

    public static final Set<Relative> ALL = Set.of(values());
    public static final Set<Relative> ROTATION = Set.of(X_ROT, Y_ROT);
    public static final Set<Relative> DELTA = Set.of(DELTA_X, DELTA_Y, DELTA_Z, ROTATE_DELTA);

    private final int bit;

    Relative(int bit) { this.bit = bit; }

    private int getMask() { return 1 << bit; }

    private boolean isSet(int flags) { return (flags & getMask()) == getMask(); }

    public static Set<Relative> unpack(int flags) {
        Set<Relative> set = EnumSet.noneOf(Relative.class);
        for (Relative m : values()) if (m.isSet(flags)) set.add(m);
        return set;
    }

    @SafeVarargs
    public static Set<Relative> union(Set<Relative>... sets) {
        java.util.HashSet<Relative> out = new java.util.HashSet<>();
        for (Set<Relative> s : sets) out.addAll(s);
        return out;
    }

    public static int pack(Set<Relative> set) {
        int flags = 0;
        for (Relative m : set) flags |= m.getMask();
        return flags;
    }
}
