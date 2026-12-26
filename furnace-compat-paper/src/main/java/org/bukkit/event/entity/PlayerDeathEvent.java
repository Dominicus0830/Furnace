package org.bukkit.event.entity;

import org.bukkit.GameMode;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import java.util.List;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/**
 * 플레이어 사망. 사망 메시지·인벤토리 유지·레벨 유지·떨어뜨릴 아이템·떨어뜨릴 경험치·리스폰 경험치(newExp·newLevel·newTotalExp)·남길 아이템(getItemsToKeep)·
 * 경험치 드롭 여부(shouldDropExperience)·취소·되살릴 체력은 Furnace 이벤트에 잇는다(바꾸면 반영된다). 처리기는 EntityDeathEvent 와 같은 목록을 쓴다(Bukkit 과 같다).
 * getDrops() 는 Paper 1.21.1 처럼 keepInventory 와 독립이다: 목록에 남은 아이템은 keepInventory 가 true 여도 떨어지고, keepInventory 가 false 면 인벤토리를 비운다
 * (getItemsToKeep 과 같은 아이템 칸만 남는다). 취소하면 죽지 않는다(체력이 0 이하면 getReviveHealth 로).
 */
public class PlayerDeathEvent extends EntityDeathEvent {

    private String deathMessage;
    private boolean keepInventory;
    private boolean keepLevel;
    private int newExp;
    private int newLevel;
    private int newTotalExp;
    private final List<ItemStack> itemsToKeep = new java.util.ArrayList<>();
    private boolean doExpDrop = true;

















    @Override
    public Player getEntity() { return (Player) entity; }

    /** Paper. */
    public Player getPlayer() { return getEntity(); }

    /** § 서식 문자열, null 이면 알리지 않는다. */
    public String getDeathMessage() { return deathMessage; }

    public void setDeathMessage(String deathMessage) { this.deathMessage = deathMessage; }

    /** Paper: 같은 메시지의 Component 형(없으면 null). */
    public @org.jetbrains.annotations.Nullable Component deathMessage() { return deathMessage == null ? null : LegacyComponentSerializer.legacySection().deserialize(deathMessage); }

    public void deathMessage(@org.jetbrains.annotations.Nullable Component message) { deathMessage = message == null ? null : LegacyComponentSerializer.legacySection().serialize(message); }

    public boolean getKeepInventory() { return keepInventory; }

    public void setKeepInventory(boolean keepInventory) { this.keepInventory = keepInventory; }

    public boolean getKeepLevel() { return keepLevel; }

    public void setKeepLevel(boolean keepLevel) { this.keepLevel = keepLevel; }

    /** 리스폰 때(keepLevel 이 false 일 때) 줄 경험치. 떨어뜨릴 양은 {@link #getDroppedExp()}. 기본 0. */
    public int getNewExp() { return newExp; }

    public void setNewExp(int exp) { this.newExp = exp; }

    public int getNewLevel() { return newLevel; }

    public void setNewLevel(int level) { this.newLevel = level; }

    public int getNewTotalExp() { return newTotalExp; }

    public void setNewTotalExp(int totalExp) { this.newTotalExp = totalExp; }

    /**
     * Paper: 죽을 때 인벤토리에 남길 아이템(keepInventory 가 false 일 때만). 인벤토리 칸과 같은 아이템(개수까지)이면 그 칸을 남기고,
     * 맞는 칸이 없으면 새로 넣는다. getDrops() 에서도 빼야 복제되지 않는다.
     */
    public List<ItemStack> getItemsToKeep() { return itemsToKeep; }

    /** Paper: 죽은 자리에 경험치 구슬을 낼지(기본 true). */
    public boolean shouldDropExperience() { return doExpDrop; }

    public void setShouldDropExperience(boolean doExpDrop) { this.doExpDrop = doExpDrop; }

    private net.kyori.adventure.text.Component adventure$deathMessage;

    public PlayerDeathEvent(@NotNull final Player player, @NotNull final List<ItemStack> drops, final int droppedExp, @Nullable final net.kyori.adventure.text.Component adventure$deathMessage) {
        this(player, drops, droppedExp, 0, adventure$deathMessage, null);
    }

    public PlayerDeathEvent(@NotNull final Player player, @NotNull final List<ItemStack> drops, final int droppedExp, final int newExp, @Nullable final net.kyori.adventure.text.Component adventure$deathMessage, @Nullable String deathMessage) {
        this(player, drops, droppedExp, newExp, 0, 0, adventure$deathMessage, deathMessage);
    }

    public PlayerDeathEvent(@NotNull final Player player, @NotNull final List<ItemStack> drops, final int droppedExp, final int newExp, final int newTotalExp, final int newLevel, @Nullable final net.kyori.adventure.text.Component adventure$deathMessage, @Nullable String deathMessage) {
        this(player, drops, droppedExp, newExp, newTotalExp, newLevel, adventure$deathMessage, deathMessage, true);
    }

    public PlayerDeathEvent(@NotNull final Player player, @NotNull final List<ItemStack> drops, final int droppedExp, final int newExp, final int newTotalExp, final int newLevel, @Nullable final net.kyori.adventure.text.Component adventure$deathMessage, @Nullable String deathMessage, boolean doExpDrop) {
        super(player, drops, droppedExp);
        this.newExp = newExp;
        this.newTotalExp = newTotalExp;
        this.newLevel = newLevel;
        this.deathMessage = deathMessage;
        this.adventure$deathMessage = adventure$deathMessage;
        this.doExpDrop = doExpDrop;
    }

    // Paper end

    public PlayerDeathEvent(@NotNull final Player player, @NotNull final List<ItemStack> drops, final int droppedExp, @Nullable final String deathMessage) {
        this(player, drops, droppedExp, 0, deathMessage);
    }

    @Deprecated // Paper
    public PlayerDeathEvent(@NotNull final Player player, @NotNull final List<ItemStack> drops, final int droppedExp, final int newExp, @Nullable final String deathMessage) {
        this(player, drops, droppedExp, newExp, 0, 0, deathMessage);
    }

    @Deprecated // Paper
    public PlayerDeathEvent(@NotNull final Player player, @NotNull final List<ItemStack> drops, final int droppedExp, final int newExp, final int newTotalExp, final int newLevel, @Nullable final String deathMessage) {
        this(player, drops, droppedExp, newExp, newTotalExp, newLevel, deathMessage, true);
    }

    @Deprecated // Paper
    public PlayerDeathEvent(@NotNull final Player player, @NotNull final List<ItemStack> drops, final int droppedExp, final int newExp, final int newTotalExp, final int newLevel, @Nullable final String deathMessage, boolean doExpDrop) {
        super(player, drops, droppedExp);
        this.newExp = newExp;
        this.newTotalExp = newTotalExp;
        this.newLevel = newLevel;
        this.deathMessage = deathMessage;
        this.adventure$deathMessage = deathMessage != null ? net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer.legacySection().deserialize(deathMessage) : null; // Paper
    }

    // Paper start //TODO: add translation API to drop String deathMessage in favor of just Adventure
    private static String getDeathMessageString(net.kyori.adventure.text.Component component) {
        return net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer.legacySection().serialize(component);
    }
}
