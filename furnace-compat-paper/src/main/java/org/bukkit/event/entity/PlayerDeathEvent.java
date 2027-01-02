package org.bukkit.event.entity;

import java.util.ArrayList; // api-copy:import
import org.bukkit.damage.DamageSource; // api-copy:import
import org.jetbrains.annotations.ApiStatus; // api-copy:import
import org.jetbrains.annotations.NotNull; // api-copy:import
import org.jetbrains.annotations.Nullable; // api-copy:import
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

    public PlayerDeathEvent(Player player, org.bukkit.damage.DamageSource damageSource, List<ItemStack> drops, int droppedExp, @org.jetbrains.annotations.Nullable Component deathMessage) {
        this(player, damageSource, drops, droppedExp, 0, deathMessage);
    }

    public PlayerDeathEvent(Player player, org.bukkit.damage.DamageSource damageSource, List<ItemStack> drops, int droppedExp, int newExp, @org.jetbrains.annotations.Nullable Component deathMessage) {
        this(player, damageSource, drops, droppedExp, newExp, 0, 0, deathMessage);
    }

    public PlayerDeathEvent(Player player, org.bukkit.damage.DamageSource damageSource, List<ItemStack> drops, int droppedExp, int newExp, int newTotalExp, int newLevel,
                            @org.jetbrains.annotations.Nullable Component deathMessage) {
        this(player, damageSource, drops, droppedExp, newExp, newTotalExp, newLevel, deathMessage, true);
    }

    public PlayerDeathEvent(Player player, org.bukkit.damage.DamageSource damageSource, List<ItemStack> drops, int droppedExp, int newExp, int newTotalExp, int newLevel,
                            @org.jetbrains.annotations.Nullable Component deathMessage, boolean doExpDrop) {
        super(player, damageSource, drops, droppedExp);
        this.newExp = newExp;
        this.newTotalExp = newTotalExp;
        this.newLevel = newLevel;
        deathMessage(deathMessage);
        this.doExpDrop = doExpDrop;
    }

    public PlayerDeathEvent(Player player, org.bukkit.damage.DamageSource damageSource, List<ItemStack> drops, int droppedExp, @org.jetbrains.annotations.Nullable String deathMessage) {
        this(player, damageSource, drops, droppedExp, 0, deathMessage);
    }

    public PlayerDeathEvent(Player player, org.bukkit.damage.DamageSource damageSource, List<ItemStack> drops, int droppedExp, int newExp, @org.jetbrains.annotations.Nullable String deathMessage) {
        this(player, damageSource, drops, droppedExp, newExp, 0, 0, deathMessage);
    }

    public PlayerDeathEvent(Player player, org.bukkit.damage.DamageSource damageSource, List<ItemStack> drops, int droppedExp, int newExp, int newTotalExp, int newLevel,
                            @org.jetbrains.annotations.Nullable String deathMessage) {
        this(player, damageSource, drops, droppedExp, newExp, newTotalExp, newLevel, deathMessage, true);
    }

    public PlayerDeathEvent(Player player, org.bukkit.damage.DamageSource damageSource, List<ItemStack> drops, int droppedExp, int newExp, int newTotalExp, int newLevel,
                            @org.jetbrains.annotations.Nullable String deathMessage, boolean doExpDrop) {
        super(player, damageSource, drops, droppedExp);
        this.newExp = newExp;
        this.newTotalExp = newTotalExp;
        this.newLevel = newLevel;
        this.deathMessage = deathMessage;
        this.doExpDrop = doExpDrop;
    }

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

    // api-copy:begin m27
    @ApiStatus.Internal
    public PlayerDeathEvent(final @NotNull Player player, final @NotNull DamageSource damageSource, final @NotNull List<ItemStack> drops, final int droppedExp, final @Nullable Component deathMessage, final boolean showDeathMessages) {
        this(player, damageSource, drops, droppedExp, 0, deathMessage, showDeathMessages);
    }
    // api-copy:end m27

    // api-copy:begin m28
    @ApiStatus.Internal
    public PlayerDeathEvent(final @NotNull Player player, final @NotNull DamageSource damageSource, final @NotNull List<ItemStack> drops, final int droppedExp, final int newExp, final @Nullable Component deathMessage, final boolean showDeathMessages) {
        this(player, damageSource, drops, droppedExp, newExp, 0, 0, deathMessage, showDeathMessages);
    }
    // api-copy:end m28

    // api-copy:begin m29
    @ApiStatus.Internal
    public PlayerDeathEvent(final @NotNull Player player, final @NotNull DamageSource damageSource, final @NotNull List<ItemStack> drops, final int droppedExp, final int newExp, final int newTotalExp, final int newLevel, final @Nullable Component deathMessage, final boolean showDeathMessages, final boolean doExpDrop) {
        super(player, damageSource, drops, droppedExp);
        this.newExp = newExp;
        this.newTotalExp = newTotalExp;
        this.newLevel = newLevel;
        this.deathMessage = deathMessage;
        this.showDeathMessages = showDeathMessages;
        this.doExpDrop = doExpDrop;
    }
    // api-copy:end m29

    // api-copy:begin m30
    /**
     * Get whether the death message should be shown.
     * By default, this is determined by {@link org.bukkit.GameRule#SHOW_DEATH_MESSAGES}.
     *
     * @return whether the death message should be shown
     * @see #deathMessage()
     * @see #deathScreenMessageOverride()
     */
    public boolean getShowDeathMessages() {
        return showDeathMessages;
    }
    // api-copy:end m30

    // api-copy:begin m31
    /**
     * Set whether the death message should be shown.
     * By default, this is determined by {@link org.bukkit.GameRule#SHOW_DEATH_MESSAGES}.
     *
     * @param displayDeathMessage whether the death message should be shown
     * @see #deathMessage()
     * @see #deathScreenMessageOverride()
     */
    public void setShowDeathMessages(boolean displayDeathMessage) {
        this.showDeathMessages = displayDeathMessage;
    }
    // api-copy:end m31

    // api-copy:begin m32
    /**
     * Overrides the death message that will appear on the death screen of the dying player.
     * By default, this is null.
     * <p>
     * If set to null, death screen message will be same as {@code deathMessage()}.
     * <p>
     * If the message exceeds 256 characters it will be truncated.
     *
     * @param deathScreenMessageOverride Message to appear on the death screen to the dying player.
     */
    public void deathScreenMessageOverride(@Nullable Component deathScreenMessageOverride) {
        this.deathScreenMessageOverride = deathScreenMessageOverride;
    }
    // api-copy:end m32

    // api-copy:begin m33
    /**
     * Get the death message override that will appear on the death screen of the dying player.
     * By default, this is null.
     * <p>
     * If set to null, death screen message will be same as {@code deathMessage()}.
     * <p>
     * @return Message to appear on the death screen to the dying player.
     */
    public @Nullable Component deathScreenMessageOverride() {
        return this.deathScreenMessageOverride;
    }
    // api-copy:end m33
}
