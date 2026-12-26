// D2 시험용 플러그인: 부트스트랩에서 게임 레지스트리 항목·태그를 더하고, 켜질 때 게임 규칙·마법부여 끄기·난이도 프로필을 건다.
package org.domi.furnace.server.plugin;

import org.domi.furnace.api.Furnace;
import org.domi.furnace.api.plugin.FurnacePlugin;
import org.domi.furnace.api.plugin.bootstrap.BootstrapContext;
import org.domi.furnace.api.plugin.bootstrap.PluginBootstrap;
import org.domi.furnace.api.plugin.lifecycle.LifecycleEvents;
import org.domi.furnace.api.world.Difficulty;
import org.domi.furnace.api.world.DifficultyProfile;
import org.domi.furnace.api.world.GameRule;

public final class TestGameBoots {

    private TestGameBoots() {}

    public static volatile RuntimeException badKey;
    public static volatile RuntimeException builtin;
    public static volatile GameRule<Boolean> pvp;
    public static volatile GameRule<Integer> lives;

    public static final class GameBoot implements PluginBootstrap {
        @Override
        public void bootstrap(BootstrapContext ctx) {
            ctx.lifecycle().register(LifecycleEvents.GAME_REGISTRIES, reg -> {
                reg.json("minecraft:trim_material", "game:moon", "{\"asset_name\":\"moon\",\"description\":\"Moon\",\"ingredient\":\"minecraft:quartz\",\"item_model_index\":0.15}");
                reg.addToTag("minecraft:item", "minecraft:music_discs", "minecraft:stick");
                reg.addToTag("minecraft:enchantment", "game:swords", "minecraft:sharpness");
                reg.registerBiome("glow", org.domi.furnace.api.worldgen.BiomeDefinition.builder().temperature(0.1f).build());   // 같은 훅의 W2 몫
                try {
                    reg.json("minecraft:trim_material", "other:moon", "{\"asset_name\":\"moon\",\"description\":\"Moon\",\"ingredient\":\"minecraft:quartz\",\"item_model_index\":0.15}");
                } catch (RuntimeException e) {
                    badKey = e;
                }
                try {
                    reg.json("minecraft:enchantment", "game:zap", "{}");
                } catch (RuntimeException e) {
                    builtin = e;
                }
            });
        }
    }

    public static final class Game extends FurnacePlugin {
        @Override
        public void onEnable() {
            Furnace f = server();
            pvp = f.gameRules().registerBoolean(this, "pvpArena", true);
            lives = f.gameRules().registerInt(this, "game:lives", 3, 1, 10);
            f.gameRegistries().disableEnchantment(this, "minecraft:mending");
            f.difficulty().setProfile(this, new DifficultyProfile("game:brutal", Difficulty.HARD, 2.0F, 1.5F));
        }
    }
}
