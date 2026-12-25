package org.domi.furnace.api.internal;

import java.util.Set;

/**
 * Paper 에서는 바닐라 명령이 아니라 Bukkit 명령 지도의 서버 명령인 것. 플러그인의 같은 이름 명령은 "플러그인:이름" 으로만 올라가고
 * 이름 그대로는 서버 것이 돈다(예: TabTPS 를 깔아도 {@code /tps}·{@code /mspt} 는 서버 것).
 */
public final class PaperServerCommands {

    public static final Set<String> NAMES = Set.of("version", "ver", "about", "plugins", "pl", "reload", "rl", "timings", "tps", "mspt");

    private PaperServerCommands() {}
}
