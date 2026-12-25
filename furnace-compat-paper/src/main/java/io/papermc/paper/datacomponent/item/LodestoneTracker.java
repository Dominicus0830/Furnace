// Paper 1.21.3 API 의 선언(시그니처)과 같다. 값 객체와 빌더의 구현은 org.domi.furnace.compat.paper.datacomponent.
package io.papermc.paper.datacomponent.item;

public interface LodestoneTracker {
    static io.papermc.paper.datacomponent.item.LodestoneTracker lodestoneTracker(org.bukkit.Location location, boolean flag) { return lodestoneTracker().location(location).tracked(flag).build(); }
    static io.papermc.paper.datacomponent.item.LodestoneTracker.Builder lodestoneTracker() { return org.domi.furnace.compat.paper.datacomponent.DataComponentBridge.lodestoneTracker(); }
    org.bukkit.Location location();
    boolean tracked();

    interface Builder extends io.papermc.paper.datacomponent.DataComponentBuilder<io.papermc.paper.datacomponent.item.LodestoneTracker> {
        io.papermc.paper.datacomponent.item.LodestoneTracker.Builder location(org.bukkit.Location location);
        io.papermc.paper.datacomponent.item.LodestoneTracker.Builder tracked(boolean flag);
    }
}
