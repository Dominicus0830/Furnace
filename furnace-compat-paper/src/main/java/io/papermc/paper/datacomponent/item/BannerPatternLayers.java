// Paper 1.21.3 API 의 선언(시그니처)과 같다. 값 객체와 빌더의 구현은 org.domi.furnace.compat.paper.datacomponent.
package io.papermc.paper.datacomponent.item;

public interface BannerPatternLayers {
    static io.papermc.paper.datacomponent.item.BannerPatternLayers bannerPatternLayers(java.util.List<org.bukkit.block.banner.Pattern> list) { return bannerPatternLayers().addAll(list).build(); }
    static io.papermc.paper.datacomponent.item.BannerPatternLayers.Builder bannerPatternLayers() { return org.domi.furnace.compat.paper.datacomponent.DataComponentBridge.bannerPatternLayers(); }
    java.util.List<org.bukkit.block.banner.Pattern> patterns();

    interface Builder extends io.papermc.paper.datacomponent.DataComponentBuilder<io.papermc.paper.datacomponent.item.BannerPatternLayers> {
        io.papermc.paper.datacomponent.item.BannerPatternLayers.Builder add(org.bukkit.block.banner.Pattern pattern);
        io.papermc.paper.datacomponent.item.BannerPatternLayers.Builder addAll(java.util.List<org.bukkit.block.banner.Pattern> list);
    }
}
