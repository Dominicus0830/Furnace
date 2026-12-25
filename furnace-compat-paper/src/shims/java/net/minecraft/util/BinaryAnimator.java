package net.minecraft.util;

/** 켜짐·꺼짐 사이를 틱마다 한 칸씩 오가는 값(Mojang 이름 shim, 손 조각). 아홀로틀의 네 동작이 하나씩 든다 — 화면에서만 쓰는 값이라 서버와 이을 것이 없다. */
class BinaryAnimator {

    private final int animationLength;
    private final BinaryAnimator.EasingFunction easingFunction;
    private int ticks;
    private int ticksOld;

    public BinaryAnimator(int length, BinaryAnimator.EasingFunction easing) {
        animationLength = length;
        easingFunction = easing;
    }

    public BinaryAnimator(int length) { this(length, x -> x); }

    public void tick(boolean on) {
        ticksOld = ticks;
        ticks = on ? Math.min(Math.max(ticks, animationLength), ticks + 1) : Math.max(Math.min(ticks, 0), ticks - 1);
    }

    /** 이번 틱과 앞 틱 사이의 자리(0~1). */
    public float getFactor(float partialTick) { return easingFunction.apply(Mth.lerp(partialTick, ticksOld, ticks) / animationLength); }

    public interface EasingFunction {
        float apply(float x);
    }
}
