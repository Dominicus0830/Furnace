package org.domi.furnace.compat.nms.port.fake;

/** 시험용 이동 제어(진짜 생성자는 던진다 — 껍데기는 할당 뒤 mob 만 채운다). */
public class MoveControl {
    protected final net.minecraft.world.entity.Mob mob;

    protected MoveControl() { throw new IllegalStateException("shell constructors throw"); }

    /** 채운 자기 필드(플러그인이 new 한 껍데기는 이 값으로 답한다). */
    public double wantedX = 7.5;
}
