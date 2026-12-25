// Paper 1.21.3 API 의 선언(시그니처)과 같다. 값 객체와 빌더의 구현은 org.domi.furnace.compat.paper.datacomponent.
package io.papermc.paper.datacomponent.item;

public interface ResolvableProfile {
    static io.papermc.paper.datacomponent.item.ResolvableProfile resolvableProfile(com.destroystokyo.paper.profile.PlayerProfile playerProfile) { return org.domi.furnace.compat.paper.datacomponent.DataComponentBridge.resolvableProfile(playerProfile); }
    static io.papermc.paper.datacomponent.item.ResolvableProfile.Builder resolvableProfile() { return org.domi.furnace.compat.paper.datacomponent.DataComponentBridge.resolvableProfile(); }
    java.util.UUID uuid();
    String name();
    java.util.Collection<com.destroystokyo.paper.profile.ProfileProperty> properties();
    java.util.concurrent.CompletableFuture<com.destroystokyo.paper.profile.PlayerProfile> resolve();

    interface Builder extends io.papermc.paper.datacomponent.DataComponentBuilder<io.papermc.paper.datacomponent.item.ResolvableProfile> {
        io.papermc.paper.datacomponent.item.ResolvableProfile.Builder name(String text);
        io.papermc.paper.datacomponent.item.ResolvableProfile.Builder uuid(java.util.UUID uUID);
        io.papermc.paper.datacomponent.item.ResolvableProfile.Builder addProperty(com.destroystokyo.paper.profile.ProfileProperty profileProperty);
        io.papermc.paper.datacomponent.item.ResolvableProfile.Builder addProperties(java.util.Collection<com.destroystokyo.paper.profile.ProfileProperty> collection);
    }
}
