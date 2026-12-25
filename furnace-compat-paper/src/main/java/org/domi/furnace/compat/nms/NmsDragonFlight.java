package org.domi.furnace.compat.nms;

import net.minecraft.world.entity.boss.enderdragon.DragonFlightHistory;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;

/**
 * 필드 리다이렉트 대상(entity-fields.spec 의 {@code flightHistory =>} 줄): 바닐라 {@code EnderDragon.flightHistory} 를 서버 드래곤의 비행 기록 배열
 * ({@code positions} 64칸 {요, y}, {@code posPointer})에 잇는 보기. 기록 하나의 요는 서버도 float 로 넣은 값이다.
 */
public final class NmsDragonFlight extends DragonFlightHistory {

    private static final int MASK = LENGTH - 1;

    private final EnderDragon dragon;

    private NmsDragonFlight(EnderDragon dragon) { this.dragon = dragon; }

    /** 드래곤마다 늘 같은 보기. */
    public static DragonFlightHistory of(EnderDragon self) {
        if (self.furnacePaperValue("EnderDragon#flightHistory") instanceof NmsDragonFlight have) return have;
        NmsDragonFlight made = new NmsDragonFlight(self);
        self.furnaceSetPaperValue("EnderDragon#flightHistory", made);
        return made;
    }

    private double[][] rows() { return (double[][]) dragon.furnaceArrayField("EnderDragon#positions", "EnderDragon#positions"); }

    private int head() { return (Integer) NmsEntityFields.named(dragon, "EnderDragon#posPointer"); }

    private void head(int v) { NmsEntityFields.setNamed(dragon, "EnderDragon#posPointer", v); }

    private static void put(double[] row, double y, float yRot) {
        row[0] = yRot;
        row[1] = y;
    }

    @Override
    public void copyFrom(DragonFlightHistory other) {
        if (other == this) return;
        double[][] rows = rows();
        // 바닐라는 칸과 머리를 그대로 옮긴다. 다른 기록의 머리는 볼 수 없으니 가장 오래된 것부터 채우고 머리를 끝에 둔다(get(age) 는 같다)
        for (int age = 0; age < LENGTH; age++) {
            Sample s = other.get(age);
            put(rows[MASK - age], s.y(), s.yRot());
        }
        head(MASK);
    }

    @Override
    public void record(double y, float yRot) {
        double[][] rows = rows();
        int head = head();
        if (head < 0) for (double[] row : rows) put(row, y, yRot);
        if (++head == LENGTH) head = 0;
        put(rows[head], y, yRot);
        head(head);
    }

    @Override
    public Sample get(int age) {
        double[] row = rows()[head() - age & MASK];
        return new Sample(row[1], (float) row[0]);
    }
}
