// 불러온 플러그인 목록·상태.
package org.domi.furnace.api.plugin;

import java.util.Collection;

public interface PluginManager {

    Collection<FurnacePlugin> plugins();

    /** 이름(대소문자 무시)으로, 없으면 null. */
    FurnacePlugin plugin(String name);

    boolean isEnabled(String name);

    /** 켜진 플러그인을 끈다(명령·이벤트·작업·권한 첨부가 모두 정리된다). */
    void disable(FurnacePlugin plugin);

    /**
     * 불러왔지만 꺼져 있는 플러그인을 켠다(아직 켜지 않았거나 {@link #disable} 로 끈 것).
     * 이미 켜져 있거나 이 서버가 불러온 플러그인이 아니면 아무 일도 없다.
     * 켜기에 실패하면 서버 로그에 남기고 다시 끈다(시작 때와 같다).
     *
     * <p>다시 켤 때 돌아오는 것은 {@code onEnable} 과 설명 파일의 권한·명령뿐이다.
     * 부트스트랩과 {@code onLoad} 에서 한 등록(수명주기 처리기, 플러그인 레지스트리 정의, 월드젠 훅)은 끌 때 지워져 되살아나지 않는다.
     * 그런 플러그인은 서버를 다시 켜거나 {@link #reload} 를 쓴다.
     */
    default void enable(FurnacePlugin plugin) { throw new UnsupportedOperationException("this server cannot re-enable plugins"); }

    /**
     * 플러그인 하나를 끄고 불러온 목록에서도 뺀다(같은 jar 는 나중에 다시 불러올 수 있다). 이 서버가 불러온 플러그인이 아니면 아무 일도 없다.
     * 이 플러그인에 기대는 다른 플러그인은 건드리지 않는다.
     */
    default void unload(FurnacePlugin plugin) { throw new UnsupportedOperationException("this server cannot unload plugins"); }

    /** 플러그인 로거의 수준을 바꾼다(서버 설정 plugins.log-level.<이름> 으로 시작값을 줄 수 있다). */
    void setLogLevel(String pluginName, java.util.logging.Level level);

    /** 개발 모드(furnace.properties plugins.dev-mode=true)인가. 개발 모드는 jar 사본을 읽고(원본을 언제든 덮어써도 된다) 자동 감시를 켤 수 있다. */
    default boolean devMode() { return false; }

    /**
     * 플러그인 하나를 다시 읽는다. 그 플러그인을 끄고(자동 정리 포함) jar 를 새 클래스로더로 다시 읽어 켠다.
     * 그 플러그인에 기대는 플러그인(depend·softdepend·loadbefore 로 걸렸거나 실제로 그 jar 의 클래스를 가져다 쓴 플러그인)도 함께 다시 읽는다.
     * 불러오지 않은 이름이라도 plugins/ 에 그 이름의 jar 가 있으면 새로 불러오고, jar 가 없어졌으면 내리기만 한다.
     * 작업은 전역 스레드에서 돌고, 결과는 다시 켠 플러그인 이름이다(켠 순서).
     */
    default java.util.concurrent.CompletableFuture<java.util.List<String>> reload(String name) {
        return java.util.concurrent.CompletableFuture.failedFuture(new UnsupportedOperationException("this server cannot reload plugins"));
    }

    /**
     * 플러그인 전체를 다시 읽는다: 모두 끄고 plugins/ 를 다시 훑어(새 jar 포함, 없어진 jar 는 내림) 서버 시작과 같은 순서로 불러와 켠다.
     * 작업은 전역 스레드에서 돌고, 결과는 켜진 플러그인 이름이다(켠 순서).
     */
    default java.util.concurrent.CompletableFuture<java.util.List<String>> reloadAll() {
        return java.util.concurrent.CompletableFuture.failedFuture(new UnsupportedOperationException("this server cannot reload plugins"));
    }

    /**
     * jar 하나를 지금 불러온다(켜지 않고 onLoad 도 부르지 않는다 — Bukkit {@code PluginManager#loadPlugin} 과 같은 몫). 같은 이름이 꺼진 채 남아 있으면 바꾼다.
     * 켜져 있거나 필수 의존이 없으면 IllegalStateException, 플러그인 jar 가 아니면 IllegalArgumentException.
     */
    default FurnacePlugin loadFile(java.nio.file.Path jar) { throw new UnsupportedOperationException("this server cannot load plugins at runtime"); }

    /** 모든 플러그인을 켠 순서의 반대로 끄고 목록에서 뺀다(Bukkit {@code PluginManager#clearPlugins}). 그 뒤 {@link #loadFile} 로 다시 부를 수 있다. */
    default void unloadAll() { throw new UnsupportedOperationException("this server cannot unload plugins"); }
}
