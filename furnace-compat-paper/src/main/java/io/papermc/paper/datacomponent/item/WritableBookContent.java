// Paper 1.21.3 API 의 선언(시그니처)과 같다. 값 객체와 빌더의 구현은 org.domi.furnace.compat.paper.datacomponent.
package io.papermc.paper.datacomponent.item;

public interface WritableBookContent {
    static io.papermc.paper.datacomponent.item.WritableBookContent.Builder writeableBookContent() { return org.domi.furnace.compat.paper.datacomponent.DataComponentBridge.writeableBookContent(); }
    java.util.List<io.papermc.paper.text.Filtered<String>> pages();

    interface Builder extends io.papermc.paper.datacomponent.DataComponentBuilder<io.papermc.paper.datacomponent.item.WritableBookContent> {
        io.papermc.paper.datacomponent.item.WritableBookContent.Builder addPage(String text);
        io.papermc.paper.datacomponent.item.WritableBookContent.Builder addPages(java.util.List<String> list);
        io.papermc.paper.datacomponent.item.WritableBookContent.Builder addFilteredPage(io.papermc.paper.text.Filtered<String> filtered);
        io.papermc.paper.datacomponent.item.WritableBookContent.Builder addFilteredPages(java.util.List<io.papermc.paper.text.Filtered<String>> list);
    }
}
