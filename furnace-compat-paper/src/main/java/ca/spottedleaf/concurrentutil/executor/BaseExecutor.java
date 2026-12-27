package ca.spottedleaf.concurrentutil.executor;

/** 일을 넣고 돌리는 실행기의 공통 모양(concurrentutil 공개 API 시그니처 — 기본 메서드는 껍데기 합치기가 더한다). */
public interface BaseExecutor {

    long getTotalTasksScheduled();

    long getTotalTasksExecuted();

    boolean executeTask() throws IllegalStateException;

    /** 실행기에 넣는 일 하나. */
    interface BaseTask extends Cancellable {

        /** 아직 넣지 않았고 취소되지 않았으면 넣는다. */
        boolean queue();

        @Override
        boolean cancel();

        /** 아직 안 돌았고 취소되지 않았으면 부른 스레드에서 바로 돌린다. */
        boolean execute();
    }
}
