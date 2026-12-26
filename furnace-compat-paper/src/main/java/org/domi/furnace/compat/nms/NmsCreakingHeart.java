package org.domi.furnace.compat.nms;

import com.mojang.datafixers.util.Either;
import java.util.UUID;
import net.minecraft.world.entity.monster.creaking.Creaking;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;

/**
 * 필드 리다이렉트 대상(block-entity.spec 의 크리킹 심장 줄): 불러낸 크리킹, 틱 세기 둘, 입자가 향하는 자리, 비교기 신호. 월드의 보기는 서버 심장의 같은 이름
 * 필드를 그 칸의 주인 스레드에서 읽고 쓴다. 바닐라가 저장하지 않는 값이라 월드 밖의 것은 그 객체가 쥔 값이다.
 */
@SuppressWarnings("unchecked")
public final class NmsCreakingHeart {

    private NmsCreakingHeart() {}

    private static final String CREAKING = "CreakingHeartBlockEntity#creakingInfo", TICKER = "CreakingHeartBlockEntity#ticker", EMITTER = "CreakingHeartBlockEntity#emitter",
            TARGET = "CreakingHeartBlockEntity#emitterTarget", SIGNAL = "CreakingHeartBlockEntity#outputSignal",
            EXISTED = "CreakingHeartBlockEntity#ticksExisted";

    /**
     * 심장이 지키는 크리킹: 만난 뒤에는 그 엔티티, 불러온 직후나 못 찾을 때는 UUID, 없으면 null. 서버 심장은 두 값 가운데 하나만 갖고, 사라진 크리킹은 다음 검사
     * 때 UUID 로 바꾼다.
     */
    public static Either<Creaking, UUID> creakingInfo(BlockEntity be) {
        if (!NmsBlockEntityState.inWorld(be)) return (Either<Creaking, UUID>) be.furnaceOwn(CREAKING, () -> null);
        UUID id = (UUID) NmsBlockEntityFields.named(be, CREAKING);
        if (id == null) return null;
        return NmsBlockEntityParts.living(be, id) instanceof Creaking c ? Either.left(c) : Either.right(id);
    }

    public static void creakingInfo(BlockEntity be, Either<Creaking, UUID> v) {
        if (!NmsBlockEntityState.inWorld(be)) {
            be.furnaceSetOwn(CREAKING, v);
            return;
        }
        NmsBlockEntityFields.setNamed(be, CREAKING, v == null ? null : v.map(c -> NmsBlockEntityParts.handle(c, CREAKING), id -> id));
    }

    /** 살아 있던 틱 수(처음 30틱은 불러온 크리킹을 기다린다). */
    public static long ticksExisted(BlockEntity be) {
        return (Long) (NmsBlockEntityState.inWorld(be) ? NmsBlockEntityFields.named(be, EXISTED) : be.furnaceOwn(EXISTED, () -> 0L));
    }

    public static void ticksExisted(BlockEntity be, long v) {
        if (NmsBlockEntityState.inWorld(be)) NmsBlockEntityFields.setNamed(be, EXISTED, v);
        else be.furnaceSetOwn(EXISTED, v);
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
