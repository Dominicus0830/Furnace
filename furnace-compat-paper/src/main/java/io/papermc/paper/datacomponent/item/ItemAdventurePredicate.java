// Paper 1.21.3 API 의 선언(시그니처)과 같다. 값 객체와 빌더의 구현은 org.domi.furnace.compat.paper.datacomponent.
package io.papermc.paper.datacomponent.item;

public interface ItemAdventurePredicate extends io.papermc.paper.datacomponent.item.ShownInTooltip<ItemAdventurePredicate> {
    static io.papermc.paper.datacomponent.item.ItemAdventurePredicate itemAdventurePredicate(java.util.List<io.papermc.paper.block.BlockPredicate> list) { return itemAdventurePredicate().addPredicates(list).build(); }
    static io.papermc.paper.datacomponent.item.ItemAdventurePredicate.Builder itemAdventurePredicate() { return org.domi.furnace.compat.paper.datacomponent.DataComponentBridge.itemAdventurePredicate(); }
    java.util.List<io.papermc.paper.block.BlockPredicate> predicates();

    interface Builder extends io.papermc.paper.datacomponent.item.ShownInTooltip.Builder<Builder>, io.papermc.paper.datacomponent.DataComponentBuilder<io.papermc.paper.datacomponent.item.ItemAdventurePredicate> {
        io.papermc.paper.datacomponent.item.ItemAdventurePredicate.Builder addPredicate(io.papermc.paper.block.BlockPredicate blockPredicate);
        io.papermc.paper.datacomponent.item.ItemAdventurePredicate.Builder addPredicates(java.util.List<io.papermc.paper.block.BlockPredicate> list);
    }
}
