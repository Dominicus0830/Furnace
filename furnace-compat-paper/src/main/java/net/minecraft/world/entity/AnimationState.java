package net.minecraft.world.entity;

import java.util.function.Consumer;

/**
 * 몸짓 재생 시각(Mojang 이름, 바닐라 1.21.3 과 같은 동작): 시작한 틱만 든다. 멈춤은 {@code Integer.MIN_VALUE}.
 * 종류별 화면 전용 필드({@code => client})가 이것을 든다.
 */
public class AnimationState {

    private static final int STOPPED = Integer.MIN_VALUE;

    private int startTick = STOPPED;

    public void start(int tick) { startTick = tick; }

    public void startIfStopped(int tick) {
        if (!isStarted()) start(tick);
    }

    public void animateWhen(boolean running, int tick) {
        if (running) startIfStopped(tick);
        else stop();
    }

    public void stop() { startTick = STOPPED; }

    public void ifStarted(Consumer<AnimationState> consumer) {
        if (isStarted()) consumer.accept(this);
    }

    public void fastForward(int ticks, float speed) {
        if (isStarted()) startTick -= (int) ((float) ticks * speed);
    }

    /** 시작한 뒤 흐른 시간(밀리초, 1틱 = 50). */
    public long getTimeInMillis(float age) { return (long) ((age - (float) startTick) * 50.0F); }

    public boolean isStarted() { return startTick != STOPPED; }

    public void copyFrom(AnimationState other) { startTick = other.startTick; }
}
