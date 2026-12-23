// 비동기 수정자(Furnace 확장) — 소스 하나에서 새 소스 목록을 future 로 돌려준다. region 에서 읽어야 하는 as/at/on 등이 쓴다.
// BuildContexts 가 미완료 future 를 만나면 큐를 멈췄다가 전역 스레드에서 이어 간다. 직접 dispatcher.execute 경로에서는 끝난 future 만 받는다.
package org.domi.furnace.server.command.brigadier;

import java.util.Collection;
import java.util.concurrent.CompletableFuture;

@FunctionalInterface
public interface AsyncRedirectModifier<S> extends RedirectModifier<S> {

    CompletableFuture<Collection<S>> applyAsync(CommandContext<S> context) throws CommandSyntaxException;

    /**
     * 서버 상태를 읽기만 하는가(as·at·if 등). 참이면 소스가 여럿일 때 앞 소스의 답을 기다리지 않고 한꺼번에 물어볼 수 있다 —
     * 답은 여전히 소스 순서대로 받는다. 엔티티를 만드는 summon 처럼 순서가 결과를 바꾸는 수정자는 거짓이어야 한다.
     */
    default boolean readsOnly() { return false; }

    /** m 을 {@link #readsOnly} 로 표시한다. */
    static <S> AsyncRedirectModifier<S> reading(AsyncRedirectModifier<S> m) {
        return new AsyncRedirectModifier<>() {
            @Override public CompletableFuture<Collection<S>> applyAsync(CommandContext<S> context) throws CommandSyntaxException { return m.applyAsync(context); }

            @Override public boolean readsOnly() { return true; }
        };
    }

    @Override
    default Collection<S> apply(CommandContext<S> context) throws CommandSyntaxException {
        CompletableFuture<Collection<S>> f = applyAsync(context);
        if (!f.isDone()) throw new IllegalStateException("an async modifier can only run through the execution core (BuildContexts)");
        try {
            return f.join();
        } catch (java.util.concurrent.CompletionException e) {
            Throwable t = e.getCause();
            if (t instanceof CommandSyntaxException cse) throw cse;
            if (t instanceof RuntimeException re) throw re;
            throw e;
        }
    }
}
