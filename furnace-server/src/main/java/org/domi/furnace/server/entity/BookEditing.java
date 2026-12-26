// 책과 깃펜(바닐라 1.20.1 ServerGamePacketListenerImpl.handleEditBook): edit_book 이 오면 그 칸의 깃펜 책을 고친다.
//  - 제목이 없으면 저장(updateBookContents): 태그의 pages(최대 100쪽)만 바꾼다.
//  - 제목이 있으면 서명(signBook): 태그를 그대로 옮긴 written_book 에 author·filtered_title·title 과 쪽(글자 그대로의 글 JSON)을 단다. resolved 는 달지 않는다.
// 순수 변환만 한다(아이템 칸 반영은 호출하는 쪽). 글자 걸러내기(text filtering)는 없으므로 filtered_title 은 제목과 같고 filtered_pages 는 없다.
package org.domi.furnace.server.entity;

import java.util.ArrayList;
import java.util.List;
import java.util.function.UnaryOperator;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.item.ItemTools;
import org.domi.furnace.server.net.io.nbt.NbtIo;
import org.domi.furnace.server.net.io.nbt.NbtList;

public final class BookEditing {
    private BookEditing() { }

    /** edit_book 이 받아들이는 칸: 핫바 0~8 과 보조 손 40(Inventory.isHotbarSlot || 40). */
    public static boolean validSlot(int slot) { return slot >= 0 && slot <= 8 || slot == 40; }

    /** 패킷 칸 번호 → 창 칸 번호(핫바 36~44, 보조 손 45). */
    public static int windowSlot(int slot) { return slot == 40 ? 45 : 36 + slot; }

    private static boolean is(ItemStack s, String name) { return !s.isEmpty() && ItemTools.itemName(s).equals(name); }

    /** 깃펜 책의 쪽(글자 그대로). 깃펜 책이 아니거나 내용이 없으면 빈 목록. */
    public static List<String> pagesOf(ItemStack book) {
        List<String> out = new ArrayList<>();
        if (!is(book, "minecraft:writable_book")) return out;
        NbtList pages = book.tag().getList("pages", NbtIo.TAG_STRING);
        for (int i = 0; i < pages.size(); i++) out.add(pages.getString(i));
        return out;
    }

    private static NbtList pages(List<String> pages, UnaryOperator<String> op) {
        NbtList list = new NbtList(NbtIo.TAG_STRING);
        for (String page : pages.subList(0, Math.min(100, pages.size()))) list.add(op.apply(page));
        return list;
    }

    /** updateBookContents: 깃펜 책이면 쪽만 바꾼 새 스택, 아니면 null. 쪽은 앞의 100개만. */
    public static ItemStack write(ItemStack book, List<String> pages) {
        if (!is(book, "minecraft:writable_book")) return null;
        return book.edit(t -> t.putList("pages", pages(pages, UnaryOperator.identity())));
    }

    /** signBook: 깃펜 책이면 서명한 책, 아니면 null. */
    public static ItemStack sign(ItemStack book, String title, List<String> pages, String author) { return sign(book, title, pages, author, null); }

    /** signBook, 쪽 글을 따로 받는다(null 이면 pages 를 글자 그대로의 글로 쓴다 — PlayerEditBookEvent 에서 플러그인이 서식 있는 쪽을 넣었을 때). */
    public static ItemStack sign(ItemStack book, String title, List<String> pages, String author, List<Text> pageTexts) {
        if (!is(book, "minecraft:writable_book")) return null;
        NbtList list = pageTexts != null ? pages(pageTexts.stream().map(Text::toJson).toList(), UnaryOperator.identity())
                : pages(pages, page -> Text.text(page).toJson());   // Component.literal(page)
        return new ItemStack(ItemContext.id("minecraft:item", "written_book"), book.count(), book.tag()).edit(t -> {
            t.putString("author", author);
            t.putString("filtered_title", title);
            t.putString("title", title);
            t.putList("pages", list);
        });
    }

    /** Paper PaperAdventure.asItemStack(Book): 서명된 책 1개 — 제목·저자 그대로, 쪽은 글 그대로(개수 제한 없음). */
    public static ItemStack shownBook(String title, String author, List<Text> pages) {
        NbtList list = new NbtList(NbtIo.TAG_STRING);
        for (Text page : pages) list.add(page.toJson());
        return new ItemStack(ItemContext.id("minecraft:item", "written_book"), 1).edit(t -> {
            t.putString("title", title);
            t.putString("author", author);
            t.putList("pages", list);
        });
    }
}
