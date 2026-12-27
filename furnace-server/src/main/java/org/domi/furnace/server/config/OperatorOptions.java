// 운영 옵션(furnace.properties) — 바닐라와 결과가 달라지는 것은 모두 기본이 바닐라 동작이다. 서버 하나에 한 벌, 기동 때 정해진다.
package org.domi.furnace.server.config;

import org.domi.furnace.server.i18n.Lang;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import java.util.function.Consumer;

/**
 * strictChatOrder: true(바닐라)면 순서가 어긋난 채팅(시각이 이전 메시지보다 앞)을 만나면 접속을 끊는다(multiplayer.disconnect.out_of_order_chat).
 *   false 면 그 메시지(또는 명령)만 버리고 서명 체인은 이어 간다.
 * unsignedChatAsSystem: true 면 플레이어 채팅을 서명 없는 시스템 메시지로 보낸다(클라이언트 채팅 신고·"Not Secure" 표시 대상이 아니게 된다). 기본 false.
 * serverBrand: 클라이언트 F3 의 서버 브랜드와 level.dat ServerBrands. 기본은 Furnace 의 기존 값.
 * announceSleepStatus: false 면 자는 사람 수("x/y 명 자는 중")·"밤을 건너뛰는 중" 액션바를 보내지 않는다. 기본 true(바닐라).
 * motdFormat: server.properties 의 motd 를 어떻게 읽을지. plain(기본, 바닐라 — 글자 그대로, § 코드는 클라이언트가 해석) | legacy(& 색 코드·&#RRGGBB) | markup(MiniMessage 식 태그: <gradient:red:blue>…</gradient>).
 *   잘못된 마크업은 경고 후 글자 그대로 보낸다.
 * gravityBlockPortalDupe: true 면 바닐라처럼 엔드 포털로 넘어간 중력 블록(모래·자갈·모루 …)의 옛 엔티티가 그 틱에 마저 돌아 제자리에도 블록을 놓는다(복제).
 *   false 면 넘어간 뒤 옛 엔티티는 더 돌지 않아 복제되지 않는다. 기본 false(Paper 1.20.1).
 * sendNamespacedCommands: true(기본, Paper 와 같다)면 바닐라 명령의 "minecraft:이름" 별칭을 접속자에게 보내 자동완성에 보인다.
 *   false 면 클라이언트 명령 트리와 명령 이름 자동완성에서 빼지만(Paper spigot.yml commands.send-namespaced) 서버에서는 여전히 실행된다.
 * commandRegionDrain: true(기본)면 명령 큐가 도는 동안 region 에 보낸 급한 작업을 다음 틱을 기다리지 않고 곧바로 돌린다(예산: 전역 틱당 명령 블록 예산 20ms 와 공유,
 *   넘으면 예전처럼 다음 틱). 결과는 바닐라와 같고 #tick 함수가 리전 접근 때문에 틱을 건너뛰지 않는다. false 면 region 접근 한 줄이 한 틱씩 걸린다(예전 동작).
 * confirmInterrupt: true 면 콘솔 Ctrl+C(SIGINT) 를 한 번 누르면 안내만 하고, interruptConfirmSeconds 안에 한 번 더 눌러야 종료한다. 기본 false(바로 저장 후 종료).
 * tickWhenEmpty: 플레이어도 /forceload 청크도 없는 차원의 엔티티·블록 엔티티(바닐라 ServerLevel.emptyTime). vanilla 면 300 틱 뒤 쉬고(바닐라),
 *   always 면 늘 돈다(CraftBukkit·Paper 기본 — flag1 = true || …). auto(기본)면 Bukkit 형식 플러그인이 올라와 있을 때만 always, 아니면 vanilla.
 * unknownCommandMessage: 쓰는 쪽이 모르는(또는 권한 없는) 명령에 보내는 말. 기본은 Paper 1.20.1(spigot.yml messages.unknown-command), 빈 글자면 바닐라 구문 오류.
 */
public record OperatorOptions(boolean strictChatOrder, boolean unsignedChatAsSystem, String serverBrand,
                              boolean announceSleepStatus, boolean confirmInterrupt, int interruptConfirmSeconds,
                              String motdFormat, boolean gravityBlockPortalDupe, boolean sendNamespacedCommands, boolean commandRegionDrain,
                              String tickWhenEmpty, String unknownCommandMessage) {

    public static final String DEFAULT_UNKNOWN_COMMAND = "Unknown command. Type \"/help\" for help.";

    /** 모르는 명령 말을 기본(Paper)으로 두는 생성자. */
    public OperatorOptions(boolean strictChatOrder, boolean unsignedChatAsSystem, String serverBrand, boolean announceSleepStatus,
                           boolean confirmInterrupt, int interruptConfirmSeconds, String motdFormat, boolean gravityBlockPortalDupe,
                           boolean sendNamespacedCommands, boolean commandRegionDrain, String tickWhenEmpty) {
        this(strictChatOrder, unsignedChatAsSystem, serverBrand, announceSleepStatus, confirmInterrupt, interruptConfirmSeconds, motdFormat,
                gravityBlockPortalDupe, sendNamespacedCommands, commandRegionDrain, tickWhenEmpty, DEFAULT_UNKNOWN_COMMAND);
    }

    public static final String TICK_WHEN_EMPTY_AUTO = "auto", TICK_WHEN_EMPTY_VANILLA = "vanilla", TICK_WHEN_EMPTY_ALWAYS = "always";

    /** tickWhenEmpty 를 기본(auto)으로 두는 생성자. */
    public OperatorOptions(boolean strictChatOrder, boolean unsignedChatAsSystem, String serverBrand, boolean announceSleepStatus,
                           boolean confirmInterrupt, int interruptConfirmSeconds, String motdFormat, boolean gravityBlockPortalDupe,
                           boolean sendNamespacedCommands, boolean commandRegionDrain) {
        this(strictChatOrder, unsignedChatAsSystem, serverBrand, announceSleepStatus, confirmInterrupt, interruptConfirmSeconds, motdFormat,
                gravityBlockPortalDupe, sendNamespacedCommands, commandRegionDrain, TICK_WHEN_EMPTY_AUTO);
    }

    /** commandRegionDrain 을 기본(true)으로 두는 생성자. */
    public OperatorOptions(boolean strictChatOrder, boolean unsignedChatAsSystem, String serverBrand, boolean announceSleepStatus,
                           boolean confirmInterrupt, int interruptConfirmSeconds, String motdFormat, boolean gravityBlockPortalDupe,
                           boolean sendNamespacedCommands) {
        this(strictChatOrder, unsignedChatAsSystem, serverBrand, announceSleepStatus, confirmInterrupt, interruptConfirmSeconds, motdFormat,
                gravityBlockPortalDupe, sendNamespacedCommands, true, TICK_WHEN_EMPTY_AUTO);
    }

    /** sendNamespacedCommands 를 기본(true)으로 두는 짧은 생성자. */
    public OperatorOptions(boolean strictChatOrder, boolean unsignedChatAsSystem, String serverBrand, boolean announceSleepStatus,
                           boolean confirmInterrupt, int interruptConfirmSeconds, String motdFormat, boolean gravityBlockPortalDupe) {
        this(strictChatOrder, unsignedChatAsSystem, serverBrand, announceSleepStatus, confirmInterrupt, interruptConfirmSeconds, motdFormat,
                gravityBlockPortalDupe, true);
    }

    public static final String DEFAULT_BRAND = "Furnace";
    public static final OperatorOptions DEFAULT = new OperatorOptions(true, false, DEFAULT_BRAND, true, false, 5, "plain", false, true, true,
            TICK_WHEN_EMPTY_AUTO, DEFAULT_UNKNOWN_COMMAND);

    private static volatile OperatorOptions current = DEFAULT;

    /** 지금 적용 중인 옵션(기동 때 {@link #install} 로 바뀐다). */
    public static OperatorOptions current() { return current; }

    public static void install(OperatorOptions o) { current = o == null ? DEFAULT : o; }

    public static OperatorOptions load(Path path) {
        return load(path, ConfigLoader.log()::warn);
    }

    static OperatorOptions load(Path path, Consumer<String> warn) {
        if (!Files.exists(path)) return DEFAULT;
        return from(FurnaceProps.read(path), warn);
    }

    static OperatorOptions from(Properties props, Consumer<String> warn) {
        boolean strict = bool(props, "chat.strict-order", DEFAULT.strictChatOrder);
        boolean asSystem = bool(props, "chat.unsigned-as-system", DEFAULT.unsignedChatAsSystem);
        String brand = props.getProperty("server-brand", "").strip();
        if (brand.isEmpty()) brand = DEFAULT_BRAND;
        boolean announce = bool(props, "announce-sleep-status", DEFAULT.announceSleepStatus);
        boolean confirm = bool(props, "confirm-interrupt", DEFAULT.confirmInterrupt);
        int seconds = DEFAULT.interruptConfirmSeconds;
        String raw = props.getProperty("confirm-interrupt-seconds");
        if (raw != null) {
            try {
                seconds = Integer.parseInt(raw.strip());
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException(Lang.t("cfg.not-number", "confirm-interrupt-seconds", raw), e);
            }
            if (seconds < 1 || seconds > 60) {
                throw new IllegalArgumentException(Lang.t("cfg.out-of-range", "confirm-interrupt-seconds", seconds, 1, 60));
            }
        }
        String motdFormat = props.getProperty("motd-format", DEFAULT.motdFormat).strip().toLowerCase(java.util.Locale.ROOT);
        if (!motdFormat.equals("plain") && !motdFormat.equals("legacy") && !motdFormat.equals("markup")) {
            throw new IllegalArgumentException(Lang.t("cfg.invalid-choice", "motd-format", motdFormat, "plain, legacy, markup"));
        }
        boolean gravityDupe = bool(props, "gravity-block-portal-dupe", DEFAULT.gravityBlockPortalDupe);
        boolean sendNamespaced = bool(props, "commands.send-namespaced", DEFAULT.sendNamespacedCommands);
        boolean regionDrain = bool(props, "commands.region-drain", DEFAULT.commandRegionDrain);
        String tickWhenEmpty = props.getProperty("world.tick-when-empty", DEFAULT.tickWhenEmpty).strip().toLowerCase(java.util.Locale.ROOT);
        if (!tickWhenEmpty.equals(TICK_WHEN_EMPTY_AUTO) && !tickWhenEmpty.equals(TICK_WHEN_EMPTY_VANILLA) && !tickWhenEmpty.equals(TICK_WHEN_EMPTY_ALWAYS)) {
            throw new IllegalArgumentException(Lang.t("cfg.invalid-choice", "world.tick-when-empty", tickWhenEmpty, "auto, vanilla, always"));
        }
        if (asSystem) warn.accept(Lang.t("cfg.unsigned-as-system"));
        return new OperatorOptions(strict, asSystem, brand, announce, confirm, seconds, motdFormat, gravityDupe, sendNamespaced, regionDrain, tickWhenEmpty,
                props.getProperty("commands.unknown-message", DEFAULT.unknownCommandMessage).strip());
    }

    private static boolean bool(Properties props, String key, boolean def) {
        String v = props.getProperty(key);
        if (v == null) return def;
        v = v.strip();
        if (!v.equalsIgnoreCase("true") && !v.equalsIgnoreCase("false")) {
            throw new IllegalArgumentException(Lang.t("cfg.invalid-bool", key, v));
        }
        return Boolean.parseBoolean(v);
    }
}
