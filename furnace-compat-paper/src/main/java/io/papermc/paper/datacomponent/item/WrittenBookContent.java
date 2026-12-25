// Paper 1.21.3 API 의 선언(시그니처)과 같다. 값 객체와 빌더의 구현은 org.domi.furnace.compat.paper.datacomponent.
package io.papermc.paper.datacomponent.item;

public interface WrittenBookContent {
    static io.papermc.paper.datacomponent.item.WrittenBookContent.Builder writtenBookContent(String text, String text2) { return writtenBookContent(io.papermc.paper.text.Filtered.of(text, null), text2); }
    static io.papermc.paper.datacomponent.item.WrittenBookContent.Builder writtenBookContent(io.papermc.paper.text.Filtered<String> filtered, String text) { return org.domi.furnace.compat.paper.datacomponent.DataComponentBridge.writtenBookContent(filtered, text); }
    io.papermc.paper.text.Filtered<String> title();
    String author();
    int generation();
    java.util.List<io.papermc.paper.text.Filtered<net.kyori.adventure.text.Component>> pages();
    boolean resolved();

    interface Builder extends io.papermc.paper.datacomponent.DataComponentBuilder<io.papermc.paper.datacomponent.item.WrittenBookContent> {
        io.papermc.paper.datacomponent.item.WrittenBookContent.Builder title(String text);
        io.papermc.paper.datacomponent.item.WrittenBookContent.Builder filteredTitle(io.papermc.paper.text.Filtered<String> filtered);
        io.papermc.paper.datacomponent.item.WrittenBookContent.Builder author(String text);
        io.papermc.paper.datacomponent.item.WrittenBookContent.Builder generation(int value);
        io.papermc.paper.datacomponent.item.WrittenBookContent.Builder resolved(boolean flag);
        io.papermc.paper.datacomponent.item.WrittenBookContent.Builder addPage(net.kyori.adventure.text.ComponentLike componentLike);
        io.papermc.paper.datacomponent.item.WrittenBookContent.Builder addPages(java.util.List<? extends net.kyori.adventure.text.ComponentLike> list);
        io.papermc.paper.datacomponent.item.WrittenBookContent.Builder addFilteredPage(io.papermc.paper.text.Filtered<? extends net.kyori.adventure.text.ComponentLike> filtered);
        io.papermc.paper.datacomponent.item.WrittenBookContent.Builder addFilteredPages(java.util.List<io.papermc.paper.text.Filtered<? extends net.kyori.adventure.text.ComponentLike>> list);
    }
}
