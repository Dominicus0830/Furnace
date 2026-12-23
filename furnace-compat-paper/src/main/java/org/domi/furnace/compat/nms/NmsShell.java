package org.domi.furnace.compat.nms;

import org.domi.furnace.compat.i18n.CompatLang;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 전체 껍데기(T-260)의 던지는 몸통이 부르는 곳. 플러그인 바이트코드의 직접 호출은 {@link NmsLinker} 가 링크 때 덫으로 바꾸므로 여기에는
 * 리플렉션({@code Method.invoke}·{@code Field.get})이나 변환되지 않은 코드로 들어온 호출만 온다. 값을 지어내지 않고 늘 던지며,
 * 덫과 같은 {@code compat gaps} 표({@link NmsGaps})에 센다 — 던지는 길에서만 세므로 정상 경로 비용은 0이다.
 */
public final class NmsShell {
    private static final Logger LOG = LoggerFactory.getLogger("Furnace");
    private static final Set<String> WARNED = ConcurrentHashMap.newKeySet();
    private static final AtomicInteger STATIC_VALUE_FAILURES = new AtomicInteger();
    private static final AtomicInteger CTOR_VALUE_FAILURES = new AtomicInteger();
    static final String WHY = "only the shape exists in Furnace yet (full shell, T-260)";

    private NmsShell() {}

    /** 던질 예외를 돌려준다(껍데기 몸통: {@code throw NmsShell.unsupported("소유.이름(서술자)")}). */
    public static RuntimeException unsupported(String target) {
        String plugin = NmsCaller.pluginName();
        String who = plugin == null ? "?" : plugin;
        NmsGaps.trapped(who, target, target.indexOf('(') >= 0 ? UnsupportedNmsLink.METHOD : UnsupportedNmsLink.FIELD);
        if (WARNED.add(who + '\0' + target)) LOG.warn(CompatLang.t("compat.nms-unsupported-call", who, "reflection", target, WHY));
        return new UnsupportedNmsCall(target, WHY);
    }

    /** 옮긴 Paper 몸통이 서버를 끄려던 자리(생성기가 {@code System.exit} 대신 넣는다): 자료를 읽던 플러그인에게만 실패를 알린다. */
    public static void refuseExit(int status) {
        throw new IllegalStateException("the data was refused and Paper would stop the server here (exit " + status + "); Furnace keeps running");
    }

    /**
     * 클래스 초기화가 껍데기 덫으로 실패한 것인가(첫 번째는 {@link UnsupportedNmsLink.Klass}, 그다음부터는 JVM 의 NoClassDefFoundError —
     * 둘 다 NoClassDefFoundError). 이름의 클래스(또는 그 상위)에 덫 표지가 있어야 한다 — 다른 정적 초기화 실패는 그대로 둔다.
     */
    public static boolean isInitTrap(Throwable t, String className) {
        if (!(t instanceof ExceptionInInitializerError || t instanceof NoClassDefFoundError)) return false;
        return className != null && NmsSymbols.RUNTIME.initTrapped(className.replace('.', '/'));
    }

    /**
     * NMS 밖 범위(Bukkit API·Paper 내부·Mojang) 껍데기 가운데 값 없는 필드를 가진 것의 클래스 초기화가 부른다. 연결기 덫은 그 범위의 필드 참조를 보지
     * 않으므로, 필드가 조용히 null/0 을 주는 대신 클래스 초기화를 실패시킨다. Error 를 돌려주므로 JVM 이 싸지 않고 그대로 낸다(JVMS 5.5) —
     * 첫 번부터 {@link NoClassDefFoundError}(덫 계측 포함 {@link UnsupportedNmsLink.Klass})라 껍데기가 없던 때의 "클래스 없음"과 같은 종류다.
     */
    /**
     * 몸통 복사(BodyCopies)가 Paper 정적 초기화에서 옮긴 값 조각 하나가 던졌을 때 껍데기 {@code <clinit>} 의 잡는 곳이 부른다. 클래스 초기화 전체를
     * 실패시키지 않고(그러면 클래스의 다른 멤버까지 못 쓴다) 그 조각의 필드만 옮기기 전처럼 빈 채로 둔다. 클래스마다 한 번 경고한다.
     */
    public static void staticValueFailed(Class<?> owner, Throwable t) {
        STATIC_VALUE_FAILURES.incrementAndGet();
        if (WARNED.add("static-value\0" + owner.getName())) LOG.warn(CompatLang.t("compat.nms-static-value-failed", owner.getName(), t.getClass().getName(), t.getMessage()));
        else LOG.debug("static value of {} failed", owner.getName(), t);
    }

    /**
     * 몸통 복사의 생성자 필드 채우기(CtorFills)가 손 shim 생성자에서 돌린 Paper 생성자 조각 하나가 던졌을 때 부른다. 손 객체 만들기는
     * 이어지고(예전처럼) 그 필드만 빈 채로 둔다. 클래스마다 한 번 경고한다.
     */
    public static void ctorValueFailed(Class<?> owner, Throwable t) {
        CTOR_VALUE_FAILURES.incrementAndGet();
        if (WARNED.add("ctor-value\0" + owner.getName())) LOG.warn(CompatLang.t("compat.nms-ctor-value-failed", owner.getName(), t.getClass().getName(), t.getMessage()));
        else LOG.debug("constructor value of {} failed", owner.getName(), t);
    }

    /** 지금까지 실패한 생성자 필드 조각 수(시험·진단용). */
    public static int ctorValueFailures() { return CTOR_VALUE_FAILURES.get(); }

    /** 지금까지 실패한 정적 값 조각 수(시험·진단용). */
    public static int staticValueFailures() { return STATIC_VALUE_FAILURES.get(); }

    public static Error unsupportedClass(String className) {
        String plugin = NmsCaller.pluginName();
        String who = plugin == null ? "?" : plugin;
        NmsGaps.trapped(who, className, UnsupportedNmsLink.CLASS);
        if (WARNED.add(who + '\0' + className)) LOG.warn(CompatLang.t("compat.nms-unsupported-call", who, "class init", className, WHY));
        return UnsupportedNmsLink.of(UnsupportedNmsLink.CLASS, className, className + " - " + WHY);
    }
}
