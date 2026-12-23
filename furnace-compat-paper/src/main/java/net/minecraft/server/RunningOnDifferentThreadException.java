package net.minecraft.server;

/** 바닐라: 패킷 처리를 그 스레드로 넘겼으니 지금 처리를 멈추라는 신호(스택 없음, 객체 하나). */
public final class RunningOnDifferentThreadException extends RuntimeException {

    public static final RunningOnDifferentThreadException RUNNING_ON_DIFFERENT_THREAD = new RunningOnDifferentThreadException();

    private RunningOnDifferentThreadException() { setStackTrace(new StackTraceElement[0]); }

    @Override
    public synchronized Throwable fillInStackTrace() {
        setStackTrace(new StackTraceElement[0]);
        return this;
    }
}
