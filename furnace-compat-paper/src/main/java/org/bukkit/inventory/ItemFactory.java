package org.bukkit.inventory;

import org.bukkit.Server;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.meta.BookMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.inventory.meta.ItemMeta;

/**
 * 아이템 메타를 만들고 비교하는 공장(Paper 1.21.1 ItemFactory, {@code Bukkit.getItemFactory()}). 종류별 메타(머리·현수막·가죽 방어구 …)는
 * 여기서 아이템 종류를 보고 골라 준다. BungeeCord hoverContentOf 와 RegistryKeySet 판 enchantWithLevels 는 아직 없다.
 */
public interface ItemFactory {

    /** 그 재료의 새 빈 메타. 공기는 null, 아이템이 아닌 재료는 일반 메타. */
    ItemMeta getItemMeta(Material material);

    /** 이 메타를 그 스택에 붙일 수 있는가. 스택이 null 이면 false, 이 계층이 만들지 않은 메타면 IllegalArgumentException. */
    boolean isApplicable(ItemMeta meta, ItemStack stack) throws IllegalArgumentException;

    boolean isApplicable(ItemMeta meta, Material material) throws IllegalArgumentException;

    /** 두 메타가 같은가. 한쪽이 null 이면 다른 쪽이 비어 있는지 본다. */
    boolean equals(ItemMeta meta1, ItemMeta meta2) throws IllegalArgumentException;

    /** 그 스택 종류에 맞는 메타로 옮긴다(공기면 null). 종류가 맞으면 같은 객체일 수 있다. */
    ItemMeta asMetaFor(ItemMeta meta, ItemStack stack) throws IllegalArgumentException;

    ItemMeta asMetaFor(ItemMeta meta, Material material) throws IllegalArgumentException;

    /** 가죽 방어구의 기본 색(0xA06540). */
    Color getDefaultLeatherColor();

    /** 아이템 문자열({@code minecraft:stone[...]})로 스택을 만든다. 아직 지원하지 않는다. */
    ItemStack createItemStack(String input) throws IllegalArgumentException;

    /** 그 몹의 스폰 알. 알이 없는 몹과 UNKNOWN 은 null. */
    Material getSpawnEgg(EntityType type);







    /** 아직 지원하지 않는다. */
    ItemStack enchantWithLevels(ItemStack itemStack, int levels, boolean allowTreasure, java.util.Random random);

    /** 서버 언어(en_us)로 편 아이템 이름(붙인 이름은 보지 않는다). Paper 확장. */
    @Deprecated
    String getI18NDisplayName(ItemStack item);

    /** 채팅에 넣는 아이템 이름(바닐라 ItemStack.getDisplayName — [이름], 희귀도 색, show_item 호버). Paper 확장. */
    net.kyori.adventure.text.Component displayName(ItemStack itemStack);

    /** 스택의 show_item 호버(op 로 고칠 수 있다). Paper 확장. */
    net.kyori.adventure.text.event.HoverEvent<net.kyori.adventure.text.event.HoverEvent.ShowItem> asHoverEvent(ItemStack item,
            java.util.function.UnaryOperator<net.kyori.adventure.text.event.HoverEvent.ShowItem> op);

    /** 서버가 읽을 때 하는 변환을 거친 사본. Furnace 는 옛 형식을 따로 변환하지 않아 사본 그대로다. */
    ItemStack ensureServerConversions(ItemStack item);

    /**
     * Apply a material change for an item meta. Do not use under any
     * circumstances.
     *
     * @param meta meta
     * @param material material
     * @return updated material
     * @throws IllegalArgumentException if bad material or data
     * @deprecated for internal use only
     */
    @Deprecated
    @NotNull
    Material updateMaterial(@NotNull final ItemMeta meta, @NotNull final Material material) throws IllegalArgumentException;
}
