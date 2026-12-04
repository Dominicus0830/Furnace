package org.domi.furnace.compat.nms;

import org.domi.furnace.compat.i18n.CompatLang;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 변환된 플러그인 바이트코드가 shim 에 없는 NMS 심볼 자리에서 부르는 덫(설계 H5 5.1, H7a). 그 호출이 <b>실행될 때만</b> 던지므로
 * 그 기능을 안 쓰는 플러그인은 멀쩡히 돈다. 던지는 것은 JVM 이 냈을 링크 오류의 하위({@link UnsupportedNmsLink}) — 기능 감지가 깨지지 않는다.
 * 같은 (플러그인, 대상)은 첫 번째만 WARN, 나머지는 DEBUG.
 */
public final class NmsTrap {

    private static final Logger LOG = LoggerFactory.getLogger("Furnace");
    private static final Set<String> WARNED = ConcurrentHashMap.newKeySet();
    private static final Set<String> HUSK_WARNED = ConcurrentHashMap.newKeySet();

    private NmsTrap() {}

    /**
     * 늘 던진다(반환형이 void 라 호출 뒤에 원래 반환값 자리를 채우는 코드가 남지만 실행되지 않는다).
     *
     * @param plugin 플러그인 이름
     * @param site   호출 위치(클래스#메서드:줄)
     * @param target 대상 심볼(점 이름, 예: net.minecraft.world.level.chunk.LevelChunk#getFluidState(..))
     * @param why    이유·대체(등급 문구)
     * @param kind   {@link UnsupportedNmsLink#CLASS}·{@code METHOD}·{@code FIELD}·{@code ACCESS}
     */
    public static void call(String plugin, String site, String target, String why, int kind) {
        Error e = UnsupportedNmsLink.of(kind, target,
                "Not in the Furnace NMS shim: " + target + " - " + why + " (plugin=" + plugin + ", call site=" + site + ")");
        if (otherVersionSite(site)) {
            // 다른 버전용 모듈(버전 고르기가 찔러 보는 v1_21_9·v26_1 어댑터 등) 안의 호출은 1.21.1 몫이 아니다 — 같은 대상의 1.21.1 몫 경고는 남겨 둔다
            LOG.debug("Unsupported NMS call (other version module): plugin={}, call site={}, target={}", plugin, site, target);
        } else {
            NmsGaps.trapped(plugin, target, kind);   // compat gaps 표(T-233) — 덫 안에서만 센다
            if (WARNED.add(plugin + '\0' + target)) {
                LOG.warn(CompatLang.t("compat.nms-unsupported-call", plugin, site, target, why));
            } else {
                LOG.debug("Unsupported NMS call: plugin={}, call site={}, target={}", plugin, site, target);
            }
        }
        throw e;
    }

    /** 호출 위치({@code 점.이름.클래스#메서드:줄})의 클래스가 다른 버전용 모듈인가. */
    static boolean otherVersionSite(String site) {
        if (site == null) return false;
        int hash = site.indexOf('#');
        return NmsCompatReport.otherVersion((hash < 0 ? site : site.substring(0, hash)).replace('.', '/'));
    }

    /**
     * 껍데기 클래스(NMS 를 상속해 정의만 한 플러그인 클래스 — NmsLinker)의 생성자: 정의 거부 때와 같은 문구의 UnsupportedNmsCall.
     * 실제로 만들려 할 때 (플러그인, 클래스)당 처음 한 번만 WARN 을 남긴다(정의할 때는 실패한 것이 없어 알리지 않는다).
     */
    public static RuntimeException husk(String plugin, String cls, String parent, String why, String message) {
        NmsGaps.huskBuilt(plugin, parent);
        if (HUSK_WARNED.add(plugin + '\0' + cls)) {
            LOG.warn(CompatLang.t("compat.nms-class-husk", plugin, cls, parent, why));
        } else {
            LOG.debug("Plugin {}: husk class {} constructed again", plugin, cls);
        }
        return new UnsupportedNmsCall("husk construction", message);
    }

    /** 없는 클래스로의 {@code checkcast}: JVM 처럼 null 은 클래스를 찾지 않고 통과한다(호출 뒤에 aconst_null 이 결과 자리를 채운다). */
    public static void castNull(Object value, String plugin, String site, String target, String why) {
        if (value != null) call(plugin, site, target, why, UnsupportedNmsLink.CLASS);
    }

    /** 없는 클래스로의 {@code instanceof}: JVM 처럼 null 은 false(0), 아니면 덫. */
    public static int instanceOfNull(Object value, String plugin, String site, String target, String why) {
        if (value != null) call(plugin, site, target, why, UnsupportedNmsLink.CLASS);
        return 0;
    }

    /** 시험용: 경고 기록을 지운다. */
    public static void resetWarnings() { WARNED.clear(); HUSK_WARNED.clear(); NmsGaps.reset(); }
}
