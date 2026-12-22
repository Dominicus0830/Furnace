package net.minecraft.world.entity;

import java.util.function.Consumer;

/**
 * 몸짓 재생 시각(Mojang 이름, 바닐라 1.21.1 과 같은 동작). 시각은 밀리초(20틱 = 1000), 멈춤은 {@code Long.MAX_VALUE}.
 * 종류별 화면 전용 필드({@code => client})가 이것을 든다.
 */
public class AnimationState {

    private static final long STOPPED = Long.MAX_VALUE;

    private long lastTime = STOPPED;
    private long accumulatedTime;

    public void start(int age) {
        lastTime = age * 1000L / 20L;
        accumulatedTime = 0L;
    }

    public void startIfStopped(int age) {
        if (!isStarted()) start(age);
    }

    public void animateWhen(boolean running, int age) {
        if (running) startIfStopped(age);
        else stop();
    }

    public void stop() { lastTime = STOPPED; }

    public void ifStarted(Consumer<AnimationState> consumer) {
        if (isStarted()) consumer.accept(this);
    }

    /** ageInTicks 까지 흐른 시간을 배속으로 더한다. */
    public void updateTime(float ageInTicks, float speed) {
        if (!isStarted()) return;
        long now = net.minecraft.util.Mth.lfloor(ageInTicks * 1000.0F / 20.0F);
        accumulatedTime += (long) ((now - lastTime) * speed);
        lastTime = now;
    }

    public void fastForward(int ticks, float speed) {
        if (isStarted()) accumulatedTime += (long) (ticks * 1000 * speed) / 20L;
    }

    public long getAccumulatedTime() { return accumulatedTime; }

    public boolean isStarted() { return lastTime != STOPPED; }
}
