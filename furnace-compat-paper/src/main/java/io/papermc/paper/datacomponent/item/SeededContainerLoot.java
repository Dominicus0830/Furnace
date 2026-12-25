// Paper 1.21.3 API 의 선언(시그니처)과 같다. 값 객체와 빌더의 구현은 org.domi.furnace.compat.paper.datacomponent.
package io.papermc.paper.datacomponent.item;

public interface SeededContainerLoot {
    static io.papermc.paper.datacomponent.item.SeededContainerLoot seededContainerLoot(net.kyori.adventure.key.Key key, long seed) { return seededContainerLoot(key).seed(seed).build(); }
    static io.papermc.paper.datacomponent.item.SeededContainerLoot.Builder seededContainerLoot(net.kyori.adventure.key.Key key) { return org.domi.furnace.compat.paper.datacomponent.DataComponentBridge.seededContainerLoot(key); }
    net.kyori.adventure.key.Key lootTable();
    long seed();

    interface Builder extends io.papermc.paper.datacomponent.DataComponentBuilder<io.papermc.paper.datacomponent.item.SeededContainerLoot> {
        io.papermc.paper.datacomponent.item.SeededContainerLoot.Builder lootTable(net.kyori.adventure.key.Key key);
        io.papermc.paper.datacomponent.item.SeededContainerLoot.Builder seed(long seed);
    }
}
