package net.minecraft.util.thread;

/** 바닐라 재진입 가능한 이벤트 루프(Mojang 이름 shim): {@code doRunTask} 안에서 도는 일의 겹친 수를 센다. 서버 자신의 일은 Furnace 스케줄러가 돌려 여기에 안 잡힌다. */
public abstract class ReentrantBlockableEventLoop<R extends Runnable> extends BlockableEventLoop<R> {

    private int reentrantCount;

    public ReentrantBlockableEventLoop(String name) { super(name); }
}
