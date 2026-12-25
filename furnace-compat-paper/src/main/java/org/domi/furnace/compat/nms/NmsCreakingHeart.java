package org.domi.furnace.compat.nms;

import java.util.UUID;
import net.minecraft.world.entity.monster.creaking.CreakingTransient;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;

/**
 * 필드 리다이렉트 대상(block-entity.spec 의 크리킹 심장 줄): 불러낸 크리킹, 틱 세기 둘, 입자가 향하는 자리, 비교기 신호. 월드의 보기는 서버 심장의 같은 이름
 * 필드를 그 칸의 주인 스레드에서 읽고 쓴다. 바닐라가 저장하지 않는 값이라 월드 밖의 것은 그 객체가 쥔 값이다.
 */
public final class NmsCreakingHeart {

    private NmsCreakingHeart() {}

    private static final String CREAKING = "CreakingHeartBlockEntity#creaking", TICKER = "CreakingHeartBlockEntity#ticker", EMITTER = "CreakingHeartBlockEntity#emitter",
            TARGET = "CreakingHeartBlockEntity#emitterTarget", SIGNAL = "CreakingHeartBlockEntity#outputSignal";

    /** 심장이 불러낸 크리킹. 사라졌으면 null(바닐라는 지워진 객체를 쥐고 있다가 다음 검사 때 비운다). */
    public static CreakingTransient creaking(BlockEntity be) {
        if (!NmsBlockEntityState.inWorld(be)) return (CreakingTransient) be.furnaceOwn(CREAKING, () -> null);
        return (CreakingTransient) NmsBlockEntityParts.living(be, (UUID) NmsBlockEntityFields.named(be, CREAKING));
    }

    public static void creaking(BlockEntity be, CreakingTransient v) {
        if (NmsBlockEntityState.inWorld(be)) NmsBlockEntityFields.setNamed(be, CREAKING, NmsBlockEntityParts.handle(v, CREAKING));
        else be.furnaceSetOwn(CREAKING, v);
    }

    public static Vec3 emitterTarget(BlockEntity be) {
        if (!NmsBlockEntityState.inWorld(be)) return (Vec3) be.furnaceOwn(TARGET, () -> null);
        double[] v = (double[]) NmsBlockEntityFields.named(be, TARGET);
        return v == null ? null : new Vec3(v[0], v[1], v[2]);
    }

    public static void emitterTarget(BlockEntity be, Vec3 v) {
        if (NmsBlockEntityState.inWorld(be)) NmsBlockEntityFields.setNamed(be, TARGET, v == null ? null : new double[] {v.x, v.y, v.z});
        else be.furnaceSetOwn(TARGET, v);
    }

    public static int ticker(BlockEntity be) { return number(be, TICKER); }

    public static void ticker(BlockEntity be, int v) { number(be, TICKER, v); }

    public static int emitter(BlockEntity be) { return number(be, EMITTER); }

    public static void emitter(BlockEntity be, int v) { number(be, EMITTER, v); }

    public static int outputSignal(BlockEntity be) { return number(be, SIGNAL); }

    public static void outputSignal(BlockEntity be, int v) { number(be, SIGNAL, v); }

    private static int number(BlockEntity be, String key) {
        return (Integer) (NmsBlockEntityState.inWorld(be) ? NmsBlockEntityFields.named(be, key) : be.furnaceOwn(key, () -> 0));
    }

    private static void number(BlockEntity be, String key, int v) {
        if (NmsBlockEntityState.inWorld(be)) NmsBlockEntityFields.setNamed(be, key, v);
        else be.furnaceSetOwn(key, v);
    }
}
