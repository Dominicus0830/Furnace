// Protection 질문의 답.
package org.domi.furnace.api.protection;

/**
 * @param rule   허용되면 {@link Rule#ALLOWED}, 아니면 막은 규칙
 * @param plugin rule 이 PLUGIN 이면 취소한 플러그인 이름, 그 밖에는 null
 */
public record ProtectionResult(Rule rule, String plugin) {

    public enum Rule {
        ALLOWED,
        /** 관전·모험 모드, 또는 운영자 전용 블록(명령 블록 등). */
        GAME_MODE,
        /** 월드 높이 밖. */
        BUILD_HEIGHT,
        WORLD_BORDER,
        SPAWN_PROTECTION,
        /** 서버·월드의 PvP 가 꺼져 있다. */
        PVP,
        /** 같은 팀이고 아군 피해가 꺼져 있다. */
        TEAM,
        /** 대상이 무적이거나 때릴 수 없는 개체다. */
        INVULNERABLE,
        /** 플러그인이 이벤트를 취소했다. */
        PLUGIN
    }

    public static final ProtectionResult ALLOWED = new ProtectionResult(Rule.ALLOWED, null);

    public boolean allowed() { return rule == Rule.ALLOWED; }
}
