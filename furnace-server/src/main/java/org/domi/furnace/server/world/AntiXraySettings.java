// 월드 하나의 엑스레이 막기 설정(불변). 이름·기본값은 Paper 1.21.1 paper-world-defaults.yml 의 anticheat.anti-xray 와 같다.
package org.domi.furnace.server.world;

import java.util.List;
import org.domi.furnace.server.config.game.GameKeys;
import org.domi.furnace.server.config.game.GameValues;

/**
 * @param enabled           켜짐(기본 꺼짐)
 * @param engineMode        1 = 숨길 블록을 돌·심층암(네더랙·엔드 돌)으로, 2 = 땅속 전체를 칸마다 무작위 광석으로, 3 = 층마다 한 광석으로
 * @param maxBlockHeight    이 높이 아래만 다룬다(16 의 배수로 내림)
 * @param updateRadius      블록이 드러날 때 진짜 블록을 다시 보내는 둘레(0..2)
 * @param lavaObscures      고인 용암도 가리는 블록으로 본다
 * @param usePermission     paper.antixray.bypass 권한이 있는 플레이어에게는 가리지 않는다
 * @param hiddenBlocks      숨길 블록(모드 2·3 에서는 섞어 넣는 가짜 블록이기도 하다)
 * @param replacementBlocks 모드 2·3 에서 가짜로 바꿀 땅 블록
 */
public record AntiXraySettings(boolean enabled, int engineMode, int maxBlockHeight, int updateRadius, boolean lavaObscures,
                               boolean usePermission, List<String> hiddenBlocks, List<String> replacementBlocks) {

    public static final int HIDE = 1, OBFUSCATE = 2, OBFUSCATE_LAYER = 3;

    public static final AntiXraySettings DEFAULT = new AntiXraySettings(false, HIDE, 64, 2, false, false,
            List.of("copper_ore", "deepslate_copper_ore", "raw_copper_block", "gold_ore", "deepslate_gold_ore", "iron_ore", "deepslate_iron_ore",
                    "raw_iron_block", "coal_ore", "deepslate_coal_ore", "lapis_ore", "deepslate_lapis_ore", "mossy_cobblestone", "obsidian", "chest",
                    "diamond_ore", "deepslate_diamond_ore", "redstone_ore", "deepslate_redstone_ore", "clay", "emerald_ore",
                    "deepslate_emerald_ore", "ender_chest"),
            List.of("stone", "oak_planks", "deepslate"));

    public AntiXraySettings {
        if (engineMode < HIDE || engineMode > OBFUSCATE_LAYER) throw new IllegalArgumentException("engine-mode must be 1, 2 or 3: " + engineMode);
        hiddenBlocks = List.copyOf(hiddenBlocks);
        replacementBlocks = List.copyOf(replacementBlocks);
    }

    /** furnace.yml 의 anti-xray 묶음에서(월드별로 푼 값). */
    public static AntiXraySettings of(GameValues g) {
        return new AntiXraySettings(g.bool(GameKeys.ANTI_XRAY_ENABLED), g.i(GameKeys.ANTI_XRAY_ENGINE_MODE), g.i(GameKeys.ANTI_XRAY_MAX_HEIGHT),
                g.i(GameKeys.ANTI_XRAY_UPDATE_RADIUS), g.bool(GameKeys.ANTI_XRAY_LAVA), g.bool(GameKeys.ANTI_XRAY_PERMISSION),
                g.list(GameKeys.ANTI_XRAY_HIDDEN), g.list(GameKeys.ANTI_XRAY_REPLACEMENT));
    }

    public AntiXraySettings withEnabled(boolean on) {
        return new AntiXraySettings(on, engineMode, maxBlockHeight, updateRadius, lavaObscures, usePermission, hiddenBlocks, replacementBlocks);
    }

    public AntiXraySettings withEngineMode(int mode) {
        return new AntiXraySettings(enabled, mode, maxBlockHeight, updateRadius, lavaObscures, usePermission, hiddenBlocks, replacementBlocks);
    }

    public AntiXraySettings withUsePermission(boolean on) {
        return new AntiXraySettings(enabled, engineMode, maxBlockHeight, updateRadius, lavaObscures, on, hiddenBlocks, replacementBlocks);
    }
}
