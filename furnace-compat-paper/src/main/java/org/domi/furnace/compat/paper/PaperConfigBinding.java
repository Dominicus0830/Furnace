// 플러그인이 보는 SpigotConfig·GlobalConfiguration 객체를 켜진 서버의 값과 잇는다. 전역 틱마다: 플러그인이 객체를 바꿨으면 서버에
// 적용하고, 서버 값이 바뀌었으면 객체에 옮긴다. 월드마다 다른 객체(paperConfig())는 처음 만들 때의 값만 담는다.
package org.domi.furnace.compat.paper;

import io.papermc.paper.configuration.GlobalConfiguration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Supplier;
import org.bukkit.ChatColor;
import org.domi.furnace.api.Furnace;
import org.domi.furnace.api.internal.Internals;
import org.domi.furnace.compat.CompatInternals;
import org.domi.furnace.compat.i18n.CompatLang;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spigotmc.SpigotConfig;

final class PaperConfigBinding implements Runnable {

    private static final Logger LOG = LoggerFactory.getLogger("Furnace");
    private static Furnace installed;

    private record Field(String key, Supplier<Object> get, Consumer<String> set) {}

    private final Internals bridge;
    private final List<Field> fields = new ArrayList<>();
    private final Object[] seen;
    private Map<String, String> server;

    static synchronized void install(Furnace furnace) {
        if (installed == furnace) return;
        installed = furnace;
        Internals bridge = CompatInternals.of(furnace);
        bridge.onGlobalTick(new PaperConfigBinding(bridge));
    }

    PaperConfigBinding(Internals bridge) {
        this.bridge = bridge;
        text("messages.whitelist", () -> SpigotConfig.whitelistMessage, v -> SpigotConfig.whitelistMessage = v);
        text("messages.server-full", () -> SpigotConfig.serverFullMessage, v -> SpigotConfig.serverFullMessage = v);
        text("messages.unknown-command", () -> SpigotConfig.unknownCommandMessage, v -> SpigotConfig.unknownCommandMessage = v);
        text("messages.outdated-client", () -> SpigotConfig.outdatedClientMessage, v -> SpigotConfig.outdatedClientMessage = v);
        text("messages.outdated-server", () -> SpigotConfig.outdatedServerMessage, v -> SpigotConfig.outdatedServerMessage = v);
        add("moved-too-quickly-multiplier", () -> SpigotConfig.movedTooQuicklyMultiplier,
                v -> SpigotConfig.movedTooQuicklyMultiplier = Double.parseDouble(v));
        add("moved-wrongly-threshold", () -> SpigotConfig.movedWronglyThreshold, v -> SpigotConfig.movedWronglyThreshold = Double.parseDouble(v));
        flag("commands.log", () -> SpigotConfig.logCommands, v -> SpigotConfig.logCommands = v);
        flag("commands.silent-commandblock-console", () -> SpigotConfig.silentCommandBlocks, v -> SpigotConfig.silentCommandBlocks = v);
        flag("players.disable-saving", () -> SpigotConfig.disablePlayerDataSaving, v -> SpigotConfig.disablePlayerDataSaving = v);
        flag("stats.disable-saving", () -> SpigotConfig.disableStatSaving, v -> SpigotConfig.disableStatSaving = v);
        flag("advancements.disable-saving", () -> SpigotConfig.disableAdvancementSaving, v -> SpigotConfig.disableAdvancementSaving = v);
        flag("log-villager-deaths", () -> SpigotConfig.logVillagerDeaths, v -> SpigotConfig.logVillagerDeaths = v);
        flag("log-named-deaths", () -> SpigotConfig.logNamedDeaths, v -> SpigotConfig.logNamedDeaths = v);
        add("sample-count", () -> SpigotConfig.playerSample, v -> SpigotConfig.playerSample = Integer.parseInt(v));
        add("commands.spam-exclusions", () -> String.join(",", SpigotConfig.spamExclusions), v -> SpigotConfig.spamExclusions = list(v));
        GlobalConfiguration g = GlobalConfiguration.get();
        add("misc.max-joins-per-tick", () -> g.misc.maxJoinsPerTick, v -> g.misc.maxJoinsPerTick = Integer.parseInt(v));
        add("unsupported-settings.allow-piston-duplication", () -> g.unsupportedSettings.allowPistonDuplication,
                v -> g.unsupportedSettings.allowPistonDuplication = Boolean.parseBoolean(v));
        add("item-validation.resolve-selectors-in-books", () -> g.itemValidation.resolveSelectorsInBooks,
                v -> g.itemValidation.resolveSelectorsInBooks = Boolean.parseBoolean(v));
        add("block-updates.disable-noteblock-updates", () -> g.blockUpdates.disableNoteblockUpdates,
                v -> g.blockUpdates.disableNoteblockUpdates = Boolean.parseBoolean(v));
        add("block-updates.disable-tripwire-updates", () -> g.blockUpdates.disableTripwireUpdates,
                v -> g.blockUpdates.disableTripwireUpdates = Boolean.parseBoolean(v));
        add("block-updates.disable-chorus-plant-updates", () -> g.blockUpdates.disableChorusPlantUpdates,
                v -> g.blockUpdates.disableChorusPlantUpdates = Boolean.parseBoolean(v));
        add("block-updates.disable-mushroom-block-updates", () -> g.blockUpdates.disableMushroomBlockUpdates,
                v -> g.blockUpdates.disableMushroomBlockUpdates = Boolean.parseBoolean(v));
        seen = fields.stream().map(f -> f.get.get()).toArray();
        server = bridge.paperSettings();
    }

    /** 쉼표 목록 글 → 플러그인이 보는 목록. */
    private static List<String> list(String text) {
        return new ArrayList<>(java.util.Arrays.stream(text.split(",")).map(String::strip).filter(s -> !s.isEmpty()).toList());
    }

    private void flag(String key, Supplier<Object> get, Consumer<Boolean> set) {
        add(key, get, v -> set.accept(Boolean.parseBoolean(v)));
    }

    private void add(String key, Supplier<Object> get, Consumer<String> set) { fields.add(new Field(key, get, set)); }

    /** 문구: 객체는 § 색 코드(Spigot 처럼), 서버는 설정 파일 원문. */
    private void text(String key, Supplier<Object> get, Consumer<String> set) {
        add(key, get, v -> set.accept(ChatColor.translateAlternateColorCodes('&', v)));
    }

    @Override
    public void run() {
        for (int i = 0; i < seen.length; i++) {
            Field f = fields.get(i);
            Object now = f.get.get();
            if (Objects.equals(now, seen[i])) continue;
            seen[i] = now;
            try {
                bridge.setPaperSetting(f.key, String.valueOf(now));
            } catch (IllegalArgumentException e) {
                LOG.warn(CompatLang.t("compat.config.bad-value", f.key, now));
            }
        }
        Map<String, String> latest = bridge.paperSettings();
        if (latest == server) return;
        for (int i = 0; i < seen.length; i++) {
            Field f = fields.get(i);
            String v = latest.get(f.key);
            if (v == null || v.equals(server.get(f.key))) continue;
            f.set.accept(v);
            seen[i] = f.get.get();
        }
        server = latest;
    }
}
