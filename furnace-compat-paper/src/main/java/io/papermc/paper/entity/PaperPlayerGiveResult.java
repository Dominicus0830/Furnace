package io.papermc.paper.entity;

import com.google.common.collect.ImmutableList;
import java.util.Collection;
import org.bukkit.entity.Item;
import org.bukkit.inventory.ItemStack;

/** Paper PaperPlayerGiveResult: 넣지 못한 것과 던져진 것. */
public record PaperPlayerGiveResult(Collection<ItemStack> leftovers, Collection<Item> drops) implements PlayerGiveResult {

    public static final PlayerGiveResult EMPTY = new PaperPlayerGiveResult(ImmutableList.of(), ImmutableList.of());
}
