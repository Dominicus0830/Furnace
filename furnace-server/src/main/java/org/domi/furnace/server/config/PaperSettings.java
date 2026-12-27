// Paper·Spigot·Bukkit 설정 파일에 있던 것 가운데 서버 전체에 한 벌인 값(furnace.properties). 키 이름은 원래 이름을 따르고, 기본값은 Paper 1.20.1 이다.
// 월드·종류마다 다른 게임 규칙 값은 여기 넣지 않는다(server/config/game).
package org.domi.furnace.server.config;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.api.text.serializer.LegacyTextSerializer;
import org.domi.furnace.server.attribute.Attribute;
import org.domi.furnace.server.i18n.Lang;

/**
 * whitelistMessage·serverFullMessage·unknownCommandMessage: spigot.yml messages.* (& 색 코드). 비우면 바닐라 번역 문구(클라이언트 언어).
 * outdatedClientMessage·outdatedServerMessage: {0} 자리에 서버 버전. shutdownMessage: bukkit.yml settings.shutdown-message.
 * allowEnd: bukkit.yml settings.allow-end. false 면 엔드 차원을 켜지 않는다.
 * max*: spigot.yml settings.attribute.*.max — 명령·플러그인·저장 파일이 올릴 수 있는 속성 상한.
 * disable*Updates: paper-global.yml block-updates.* — 켜면 그 블록이 이웃에 반응해 모양을 바꾸지 않는다(리소스 팩 블록 플러그인용).
 */
public record PaperSettings(String whitelistMessage, String serverFullMessage, String unknownCommandMessage,
                            String outdatedClientMessage, String outdatedServerMessage, String shutdownMessage, boolean allowEnd,
                            double maxHealth, double maxMovementSpeed, double maxAttackDamage,
                            boolean disableNoteblockUpdates, boolean disableTripwireUpdates, boolean disableChorusPlantUpdates,
                            boolean disableMushroomBlockUpdates) {

    public static final String WHITELIST = "messages.whitelist", SERVER_FULL = "messages.server-full",
            UNKNOWN_COMMAND = "messages.unknown-command", OUTDATED_CLIENT = "messages.outdated-client",
            OUTDATED_SERVER = "messages.outdated-server", SHUTDOWN = "shutdown-message", ALLOW_END = "allow-end",
            MAX_HEALTH = "attribute.max-health.max", MAX_MOVEMENT_SPEED = "attribute.movement-speed.max",
            MAX_ATTACK_DAMAGE = "attribute.attack-damage.max",
            NOTEBLOCK = "block-updates.disable-noteblock-updates", TRIPWIRE = "block-updates.disable-tripwire-updates",
            CHORUS = "block-updates.disable-chorus-plant-updates", MUSHROOM = "block-updates.disable-mushroom-block-updates";

    /** 속성 상한으로 받는 가장 큰 값. */
    private static final double LIMIT = 1.0e9;

    public static final PaperSettings DEFAULT = new PaperSettings("You are not whitelisted on this server!", "The server is full!",
            "Unknown command. Type \"/help\" for help.", "Outdated client! Please use {0}", "Outdated server! I'm still on {0}",
            "Server closed", true, 2048, 2048, 2048, false, false, false, false);

    private static volatile PaperSettings current = DEFAULT;

    public static PaperSettings current() { return current; }

    public static void install(PaperSettings s) {
        current = s == null ? DEFAULT : s;
        Attribute.MAX_HEALTH.configureMax(current.maxHealth);
        Attribute.MOVEMENT_SPEED.configureMax(current.maxMovementSpeed);
        Attribute.ATTACK_DAMAGE.configureMax(current.maxAttackDamage);
    }

    /** 설정 문구(& 색 코드, \\n 은 줄바꿈)를 Text 로. 비었으면 vanilla 를 쓴다. */
    public static Text message(String raw, Text vanilla) {
        if (raw.isEmpty()) return vanilla;
        StringBuilder s = new StringBuilder(raw.replace("\\n", "\n"));
        for (int i = 0; i + 1 < s.length(); i++) {   // Bukkit translateAlternateColorCodes('&')
            if (s.charAt(i) == '&' && "0123456789AaBbCcDdEeFfKkLlMmNnOoRrXx".indexOf(s.charAt(i + 1)) >= 0) {
                s.setCharAt(i, '\u00a7');
                s.setCharAt(i + 1, Character.toLowerCase(s.charAt(i + 1)));
            }
        }
        return LegacyTextSerializer.section().deserialize(s.toString());
    }

    public Text whitelistText() {
        return message(whitelistMessage, Text.translatable("multiplayer.disconnect.not_whitelisted"));
    }

    public Text serverFullText() {
        return message(serverFullMessage, Text.translatable("multiplayer.disconnect.server_full"));
    }

    public Text shutdownText() {
        return message(shutdownMessage, Text.translatable("multiplayer.disconnect.server_shutdown"));
    }

    /** 다른 판의 접속을 거절하는 문구. 바닐라는 1.17 보다 옛 클라이언트에 outdated_client, 그 밖에 incompatible. */
    public Text outdatedText(int clientProtocol, int serverProtocol, String version) {
        String raw = clientProtocol < serverProtocol ? outdatedClientMessage : outdatedServerMessage;
        if (raw.isEmpty()) {
            return Text.translatable(clientProtocol < 754 ? "multiplayer.disconnect.outdated_client" : "multiplayer.disconnect.incompatible", version);
        }
        return message(raw.replace("{0}", version), Text.empty());
    }

    public static PaperSettings load(Path file) {
        if (!Files.exists(file)) return DEFAULT;
        return from(FurnaceProps.read(file));
    }

    /** 잘못된 값(true/false 가 아님·숫자가 아님·범위 밖)은 IllegalArgumentException. */
    public static PaperSettings from(Properties p) {
        PaperSettings d = DEFAULT;
        return new PaperSettings(text(p, WHITELIST, d.whitelistMessage), text(p, SERVER_FULL, d.serverFullMessage),
                text(p, UNKNOWN_COMMAND, d.unknownCommandMessage), text(p, OUTDATED_CLIENT, d.outdatedClientMessage),
                text(p, OUTDATED_SERVER, d.outdatedServerMessage), text(p, SHUTDOWN, d.shutdownMessage),
                OptionKeys.strictBool(p, ALLOW_END, d.allowEnd),
                number(p, MAX_HEALTH, d.maxHealth), number(p, MAX_MOVEMENT_SPEED, d.maxMovementSpeed),
                number(p, MAX_ATTACK_DAMAGE, d.maxAttackDamage),
                OptionKeys.strictBool(p, NOTEBLOCK, d.disableNoteblockUpdates), OptionKeys.strictBool(p, TRIPWIRE, d.disableTripwireUpdates),
                OptionKeys.strictBool(p, CHORUS, d.disableChorusPlantUpdates), OptionKeys.strictBool(p, MUSHROOM, d.disableMushroomBlockUpdates));
    }

    private static String text(Properties p, String key, String def) {
        String v = p.getProperty(key);
        return v == null ? def : v.strip();
    }

    private static double number(Properties p, String key, double def) {
        String v = p.getProperty(key);
        if (v == null) return def;
        double n;
        try {
            n = Double.parseDouble(v.strip());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(Lang.t("cfg.not-number", key, v), e);
        }
        if (!(n >= 1 && n <= LIMIT)) throw new IllegalArgumentException(Lang.t("cfg.out-of-range", key, v, 1, (long) LIMIT));
        return n;
    }
}
