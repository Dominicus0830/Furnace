// Paper 1.21.3 API 의 선언(시그니처)과 같다. 값 객체와 빌더의 구현은 org.domi.furnace.compat.paper.datacomponent.
package io.papermc.paper.datacomponent.item;

public interface MapDecorations {
    static io.papermc.paper.datacomponent.item.MapDecorations mapDecorations(java.util.Map<String, io.papermc.paper.datacomponent.item.MapDecorations.DecorationEntry> map) { return mapDecorations().putAll(map).build(); }
    static io.papermc.paper.datacomponent.item.MapDecorations.Builder mapDecorations() { return org.domi.furnace.compat.paper.datacomponent.DataComponentBridge.mapDecorations(); }
    static io.papermc.paper.datacomponent.item.MapDecorations.DecorationEntry decorationEntry(org.bukkit.map.MapCursor.Type type, double coordinate, double coordinate2, float amount) { return org.domi.furnace.compat.paper.datacomponent.DataComponentBridge.decorationEntry(type, coordinate, coordinate2, amount); }
    io.papermc.paper.datacomponent.item.MapDecorations.DecorationEntry decoration(String text);
    java.util.Map<String, io.papermc.paper.datacomponent.item.MapDecorations.DecorationEntry> decorations();

    interface Builder extends io.papermc.paper.datacomponent.DataComponentBuilder<io.papermc.paper.datacomponent.item.MapDecorations> {
        io.papermc.paper.datacomponent.item.MapDecorations.Builder put(String text, io.papermc.paper.datacomponent.item.MapDecorations.DecorationEntry decorationEntry);
        io.papermc.paper.datacomponent.item.MapDecorations.Builder putAll(java.util.Map<String, io.papermc.paper.datacomponent.item.MapDecorations.DecorationEntry> map);
    }

    interface DecorationEntry {
        org.bukkit.map.MapCursor.Type type();
        double x();
        double z();
        float rotation();
    }
}
