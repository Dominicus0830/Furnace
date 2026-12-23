package org.domi.furnace.compat.nms;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodData;

/** {@code ServerPlayer#restoreFrom} 의 몸통: 옛 플레이어의 값을 Paper 순서대로 베낀다. */
public final class NmsPlayerRestore {

    private NmsPlayerRestore() {}

    public static void restore(ServerPlayer self, ServerPlayer old, boolean alive) {
        for (String k : new String[] {"ticksSinceLastWarning", "warningLevel", "cooldownTicks"}) {
            copy(self, old, "WardenSpawnTracker#" + k);
        }
        NmsGameModes.gameModeForPlayer(self.gameMode, old.gameMode.getGameModeForPlayer());
        NmsGameModes.previousGameModeForPlayer(self.gameMode, old.gameMode.getPreviousGameModeForPlayer());
        if (self.connection != null) self.onUpdateAbilities();   // Paper 는 연결이 없으면(월드 밖 플레이어) 건너뛴다
        self.getAttributes().assignBaseValues(old.getAttributes());
        NmsEntityFields.setNamed(self, "Player#syncAttributes", true);
        if (alive) {
            inventory(self, old);
            self.setHealth(old.getHealth());
            food(self.getFoodData(), old.getFoodData());
            experience(self, old);
            NmsEntityFields.portalProcess(self, NmsEntityFields.portalProcess(old));
        } else if (((net.minecraft.server.level.ServerLevel) self.level()).getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_KEEPINVENTORY) || old.isSpectator()) {
            inventory(self, old);
            experience(self, old);
        }
        NmsEntityFields.enchantmentSeed(self, NmsEntityFields.enchantmentSeed(old));
        var chest = self.getEnderChestInventory();
        var from = old.getEnderChestInventory();
        if (chest != from) {
            for (int i = 0; i < from.getContainerSize(); i++) chest.setItem(i, from.getItem(i).copy());
        }
        copy(self, old, "Player#skinParts");
        NmsEntityServerFields.serverPlayerLastSentExp(self, -1);
        NmsEntityServerFields.serverPlayerLastSentHealth(self, -1.0F);
        NmsEntityServerFields.serverPlayerLastSentFood(self, -1);
        NmsServerFields.seenCredits(self, NmsServerFields.seenCredits(old));
        NmsEntityFields.enteredNetherPosition(self, NmsEntityFields.enteredNetherPosition(old));
        self.setShoulderEntityLeft(old.getShoulderEntityLeft());
        self.setShoulderEntityRight(old.getShoulderEntityRight());
        NmsEntityFields.lastDeathLocation(self, NmsEntityFields.lastDeathLocation(old));
    }

    private static void copy(ServerPlayer self, ServerPlayer old, String key) {
        NmsEntityFields.setNamed(self, key, NmsEntityFields.named(old, key));
    }

    /** 바닐라 {@code Inventory#replaceWith}: 모든 칸과 고른 핫바 칸. */
    private static void inventory(ServerPlayer self, ServerPlayer old) {
        var to = self.getInventory();
        var from = old.getInventory();
        for (int i = 0; i < to.getContainerSize(); i++) to.setItem(i, from.getItem(i));
        to.selected = from.selected;
        to.furnaceSync();
    }

    /** 점수는 Paper 처럼 경험치 셋 뒤에. */
    private static void experience(ServerPlayer self, ServerPlayer old) {
        NmsEntityFields.experienceLevel(self, NmsEntityFields.experienceLevel(old));
        NmsEntityFields.totalExperience(self, NmsEntityFields.totalExperience(old));
        NmsEntityFields.experienceProgress(self, NmsEntityFields.experienceProgress(old));
        copy(self, old, "Player#score");
    }

    private static void food(FoodData to, FoodData from) {
        NmsFoodFields.foodLevel(to, NmsFoodFields.foodLevel(from));
        NmsFoodFields.saturationLevel(to, NmsFoodFields.saturationLevel(from));
        NmsFoodFields.exhaustionLevel(to, NmsFoodFields.exhaustionLevel(from));
        NmsFoodFields.tickTimer(to, NmsFoodFields.tickTimer(from));
        NmsFoodFields.lastFoodLevel(to, NmsFoodFields.lastFoodLevel(from));
        NmsFoodFields.saturatedRegenRate(to, NmsFoodFields.saturatedRegenRate(from));
        NmsFoodFields.unsaturatedRegenRate(to, NmsFoodFields.unsaturatedRegenRate(from));
        NmsFoodFields.starvationRate(to, NmsFoodFields.starvationRate(from));
    }
}
