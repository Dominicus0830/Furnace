package org.bukkit.entity;

import java.util.Collection;
import java.util.Set;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.MainHand;
import org.bukkit.inventory.Merchant;
import org.bukkit.inventory.meta.FireworkMeta;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import org.bukkit.GameMode;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

public interface HumanEntity extends LivingEntity, AnimalTamer, InventoryHolder {

    /** 리스폰 지점 칸(블록이 있는지는 보지 않는다). 없거나 그 차원이 없으면 null. */
    org.bukkit.Location getPotentialBedLocation();

    @Override
    PlayerInventory getInventory();

    /** 엔더 상자(27칸). 어느 엔더 상자를 열든 같은 칸이다. */
    org.bukkit.inventory.Inventory getEnderChest();

    /** Paper: 사람 엔티티의 장비는 인벤토리 그 자체. */
    @Override
    org.bukkit.inventory.EntityEquipment getEquipment();

    /** 옛 이름: 주 손 아이템(비어 있어도 null 이 아니라 공기 스택). */
    ItemStack getItemInHand();

    void setItemInHand(ItemStack item);

    GameMode getGameMode();

    void setGameMode(GameMode mode);

    /**
     * 그 인벤토리를 창으로 연다. Furnace 는 플러그인이 만든 인벤토리(Bukkit.createInventory)만 열 수 있다. 여는 일은 연결 스레드에서
     * 이뤄지므로 InventoryOpenEvent 가 취소돼도 창 객체를 돌려준다(Paper 는 null).
     */
    org.bukkit.inventory.InventoryView openInventory(org.bukkit.inventory.Inventory inventory);

    /** Paper: 이미 만든 창(InventoryView)을 이 사람에게 연다. 창의 주인이 이 사람이어야 한다(아니면 IllegalArgumentException). */
    void openInventory(org.bukkit.inventory.InventoryView inventory);

    /** 주민과 거래하는 창을 연다. 다른 사람이 거래 중이면 force 일 때만 연다(그 사람 창은 닫힌다). 열 수 없으면 null. */
    org.bukkit.inventory.InventoryView openMerchant(org.bukkit.entity.Villager trader, boolean force);

    /** 상인(주민·떠돌이 상인·Bukkit.createMerchant)과 거래하는 창을 연다. 규칙은 {@link #openMerchant(org.bukkit.entity.Villager, boolean)} 와 같다. */
    org.bukkit.inventory.InventoryView openMerchant(org.bukkit.inventory.Merchant merchant, boolean force);

    /** 커서에 든 아이템(없으면 빈 공기 스택). 쓰면 열린 창의 커서 칸이 바뀐다. */
    org.bukkit.inventory.ItemStack getItemOnCursor();

    /** 커서 아이템을 바꾸고 클라이언트에 바로 알린다. */
    void setItemOnCursor(org.bukkit.inventory.ItemStack item);

    /** 제작대 창을 연다. location 이 null 이면 플레이어 위치, force 가 아니면 그 칸이 제작대가 아닐 때 null. */
    org.bukkit.inventory.InventoryView openWorkbench(org.bukkit.Location location, boolean force);

    org.bukkit.inventory.InventoryView openEnchanting(org.bukkit.Location location, boolean force);

    org.bukkit.inventory.InventoryView openAnvil(org.bukkit.Location location, boolean force);

    org.bukkit.inventory.InventoryView openCartographyTable(org.bukkit.Location location, boolean force);

    org.bukkit.inventory.InventoryView openGrindstone(org.bukkit.Location location, boolean force);

    org.bukkit.inventory.InventoryView openLoom(org.bukkit.Location location, boolean force);

    org.bukkit.inventory.InventoryView openSmithingTable(org.bukkit.Location location, boolean force);

    org.bukkit.inventory.InventoryView openStonecutter(org.bukkit.Location location, boolean force);

    /** 열린 창을 닫는다(플레이어 인벤토리만 보이게). */
    void closeInventory();

    /** Paper: 사유를 붙여 닫는다. Furnace 의 InventoryCloseEvent 사유는 늘 UNKNOWN 이다. */
    default void closeInventory(org.bukkit.event.inventory.InventoryCloseEvent.Reason reason) { closeInventory(); }

    /** 지금 열린 창(아무것도 없으면 플레이어 인벤토리 창). */
    org.bukkit.inventory.InventoryView getOpenInventory();

    /** 다음 레벨까지 필요한 경험치 점수(바닐라 getXpNeededForNextLevel). */
    int getExpToLevel();

    /** Paper 1.21.1 은 아무것도 하지 않고 false 를 돌려준다. */
    boolean setWindowProperty(org.bukkit.inventory.InventoryView.Property prop, int value);

    int getFoodLevel();

    void setFoodLevel(int value);

    float getSaturation();

    void setSaturation(float value);

    float getExhaustion();

    void setExhaustion(float value);

    /** Paper: 포화가 있을 때 회복 주기(틱, 기본 10). */
    int getSaturatedRegenRate();

    void setSaturatedRegenRate(int ticks);

    /** Paper: 포화 없이 허기 18 이상일 때 회복 주기(틱, 기본 80). */
    int getUnsaturatedRegenRate();

    void setUnsaturatedRegenRate(int ticks);

    /** Paper: 허기 0 일 때 굶주림 피해 주기(틱, 기본 80). */
    int getStarvationRate();

    void setStarvationRate(int ticks);

    int getEnchantmentSeed();

    void setEnchantmentSeed(int seed);

    int getSleepTicks();

    boolean isDeeplySleeping();

    /** 자고 있지 않으면 IllegalStateException("Not sleeping"). */
    org.bukkit.Location getBedLocation();

    /** 공격 충전(0~1, 바닐라 getAttackStrengthScale(0.5)). */
    float getAttackCooldown();

    org.bukkit.inventory.MainHand getMainHand();

    boolean isBlocking();

    boolean hasCooldown(org.bukkit.Material material);

    int getCooldown(org.bukkit.Material material);

    void setCooldown(org.bukkit.Material material, int ticks);

    org.bukkit.Location getLastDeathLocation();

    void setLastDeathLocation(org.bukkit.Location location);

    // ---- 레시피 발견(Paper)

    boolean discoverRecipe(org.bukkit.NamespacedKey recipe);

    /** 새로 배운 레시피 수(없는 키는 건너뛴다). */
    int discoverRecipes(java.util.Collection<org.bukkit.NamespacedKey> recipes);

    boolean undiscoverRecipe(org.bukkit.NamespacedKey recipe);

    int undiscoverRecipes(java.util.Collection<org.bukkit.NamespacedKey> recipes);

    boolean hasDiscoveredRecipe(org.bukkit.NamespacedKey recipe);

    java.util.Set<org.bukkit.NamespacedKey> getDiscoveredRecipes();

    /** 폭죽 로켓을 몸에 붙여 쏜다(겉날개로 날고 있으면 가속). 스폰이 취소되면 null. */
    @org.jetbrains.annotations.Nullable
    Firework fireworkBoost(@org.jetbrains.annotations.NotNull org.bukkit.inventory.ItemStack fireworkItemStack);



    /** @deprecated Paper: openSign(Sign, Side) 를 쓴다. */
    @Deprecated
    default void openSign(org.bukkit.block.Sign sign) {
        this.openSign(sign, org.bukkit.block.sign.Side.FRONT);
    }

    /** Paper openSign: 그 표지판의 글 편집 화면을 연다(같은 월드의 놓인 표지판만). */
    void openSign(org.bukkit.block.Sign sign, org.bukkit.block.sign.Side side);

    /** Paper sleep: 그 위치의 침대에서 자게 한다. force 면 침대 판정의 문제를 무시한다. 침대가 아니거나 막히면 false. */
    boolean sleep(org.bukkit.Location location, boolean force);

    /** Paper wakeup: 깨운다(자고 있지 않으면 IllegalStateException). setSpawnLocation 은 그 차원 자는 사람 목록을 다시 세는지(Paper 와 같은 자리). */
    void wakeup(boolean setSpawnLocation);

    /** Paper dropItem: 든 칸에서 하나(dropAll 이면 전부) 던진다. 던졌으면 true. */
    boolean dropItem(boolean dropAll);

    /** Paper: 어깨(왼쪽)에 앉은 몹을 월드 밖 엔티티로 만들어 돌려준다. 비었으면 null. */
    org.bukkit.entity.Entity getShoulderEntityLeft();

    /** Paper: 왼쪽 어깨에 이 엔티티를 앉히고(NBT 로 저장) 원래 엔티티는 지운다. null 이면 비운다. */
    void setShoulderEntityLeft(org.bukkit.entity.Entity entity);

    org.bukkit.entity.Entity getShoulderEntityRight();

    void setShoulderEntityRight(org.bukkit.entity.Entity entity);

    /** Paper: 왼쪽 어깨 몹을 지금 세상에 내려놓고 그 엔티티를 돌려준다. 비었거나 못 세우면 null. */
    org.bukkit.entity.Entity releaseLeftShoulderEntity();

    org.bukkit.entity.Entity releaseRightShoulderEntity();

    /** Paper: 이 플레이어가 던져 둔 낚시찌(없으면 null). */
    @org.jetbrains.annotations.Nullable
    FishHook getFishHook();

    /**
     * Gets the item that the player is using (eating food, drawing back a bow,
     * blocking, etc.)
     *
     * @return the item being used by the player, or null if they are not using
     * an item
     * @deprecated Deprecated in favor of {@link LivingEntity#getActiveItem()}
     */
    @Deprecated // Paper
    @Nullable
    public ItemStack getItemInUse();
}
