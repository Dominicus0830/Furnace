// Bukkit BookMeta — 깃펜 책(Paper BOOK). 쪽은 minecraft:writable_book_content 의 pages[].raw 글자 그대로이고, 서명된 책(CraftMetaBookSigned)이 이 틀을 이어 받는다.
// 한계는 Paper 와 같다: 쪽 100개(MAX_PAGES), 깃펜 책 쪽 1024자, 제목 32자.
package org.bukkit.craftbukkit.inventory;

import com.google.common.base.Preconditions;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import net.kyori.adventure.text.Component;
import org.bukkit.configuration.serialization.DelegateDeserialization;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.meta.BookMeta;
import org.domi.furnace.api.item.ItemStack;
import org.domi.furnace.api.nbt.NbtCompound;
import org.domi.furnace.api.nbt.NbtList;
import org.domi.furnace.api.nbt.Snbt;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.api.text.serializer.JsonTextSerializer;
import org.domi.furnace.compat.paper.AdventureBridge;
import org.domi.furnace.compat.paper.Compat;
import org.domi.furnace.compat.paper.ItemPdc;
import org.domi.furnace.compat.paper.MetaKind;

@DelegateDeserialization(SerializableMeta.class)
public class CraftMetaBook extends CraftMetaItem implements BookMeta {

    static final String WRITABLE = "minecraft:writable_book_content";
    static final int MAX_PAGES = 100;
    static final int MAX_PAGE_LENGTH = 1024;
    static final int MAX_TITLE_LENGTH = 32;

    CraftMetaBook(ItemStack work, EnumSet<ItemFlag> flags, ItemPdc pdc) {
        super(work, flags, pdc);
    }

    @Override
    MetaKind kind() { return MetaKind.BOOK; }

    /** 이 메타가 맡는 내용 컴포넌트 id. */
    String contentId() { return WRITABLE; }

    final NbtCompound content() {
        String raw = work.components().get(contentId());
        return raw != null && Snbt.parse(raw) instanceof NbtCompound c ? c : new NbtCompound();
    }

    final void storeContent(NbtCompound c) {
        if (c.isEmpty()) clearComponent(contentId());
        else setComponent(contentId(), Snbt.write(c));
    }

    /** 쪽 하나를 컴포넌트에서 읽은 글자(깃펜 책은 그대로, 서명한 책은 JSON). */
    final List<String> rawPages() {
        List<String> out = new ArrayList<>();
        NbtList l = content().getList("pages");
        for (Object o : l.values()) {
            if (o instanceof NbtCompound c) out.add(c.getString("raw"));
            else if (o instanceof String s) out.add(s);
        }
        return out;
    }

    final void storeRawPages(List<String> pages) {
        NbtCompound c = content();
        if (pages.isEmpty()) c.remove("pages");
        else {
            NbtList l = new NbtList();
            for (String p : pages) l.add(new NbtCompound().putString("raw", p));
            c.putList("pages", l);
        }
        storeContent(c);
    }

    /** 쪽 글자 → 저장 글자(깃펜 책은 그대로). */
    String encodePage(String data) { return data; }

    /** 저장 글자 → 쪽 글자(Bukkit 문자열 API). */
    String decodePage(String raw) { return raw; }

    String encodePage(Component data) { return AdventureBridge.text(data).toJson(); }

    Component decodePageComponent(String raw) { return net.kyori.adventure.text.Component.text(raw); }

    @Override public boolean hasTitle() { return false; }
    @Override public String getTitle() { return null; }
    @Override public boolean setTitle(String title) { return false; }
    @Override public Component title() { return null; }
    @Override public BookMeta title(Component title) { return this; }
    @Override public boolean hasAuthor() { return false; }
    @Override public String getAuthor() { return null; }
    @Override public void setAuthor(String author) { }
    @Override public Component author() { return null; }
    @Override public BookMeta author(Component author) { return this; }
    @Override public boolean hasGeneration() { return false; }
    @Override public Generation getGeneration() { return null; }
    @Override public void setGeneration(Generation generation) { }

    @Override
    public boolean hasPages() { return !rawPages().isEmpty(); }

    private void checkIndex(int page, int size) {
        Preconditions.checkArgument(page > 0 && page <= size, "Invalid page number %s/%s", page, size);
    }

    @Override
    public String getPage(int page) {
        List<String> l = rawPages();
        checkIndex(page, l.size());
        return decodePage(l.get(page - 1));
    }

    @Override
    public void setPage(int page, String data) {
        List<String> l = rawPages();
        checkIndex(page, l.size());
        l.set(page - 1, encodePage(limit(data)));
        storeRawPages(l);
    }

    String limit(String data) {
        String d = data == null ? "" : data;
        return d.length() > MAX_PAGE_LENGTH ? d.substring(0, MAX_PAGE_LENGTH) : d;
    }

    @Override
    public List<String> getPages() {
        List<String> out = new ArrayList<>();
        for (String r : rawPages()) out.add(decodePage(r));
        return List.copyOf(out);
    }

    @Override
    public void setPages(List<String> pages) {
        storeRawPages(List.of());
        addPage(pages.toArray(new String[0]));
    }

    @Override
    public void setPages(String... pages) { setPages(java.util.Arrays.asList(pages)); }

    @Override
    public void addPage(String... pages) {
        List<String> l = rawPages();
        for (String p : pages) {
            if (l.size() >= MAX_PAGES) break;
            l.add(encodePage(limit(p)));
        }
        storeRawPages(l);
    }

    @Override
    public int getPageCount() { return rawPages().size(); }

    @Override
    public Component page(int page) {
        List<String> l = rawPages();
        checkIndex(page, l.size());
        return decodePageComponent(l.get(page - 1));
    }

    @Override
    public void page(int page, Component data) {
        List<String> l = rawPages();
        checkIndex(page, l.size());
        l.set(page - 1, encodePage(data));
        storeRawPages(l);
    }

    @Override
    public List<Component> pages() {
        List<Component> out = new ArrayList<>();
        for (String r : rawPages()) out.add(decodePageComponent(r));
        return List.copyOf(out);
    }

    @Override
    public BookMeta pages(List<Component> pages) {
        storeRawPages(List.of());
        return addPages(pages.toArray(new Component[0]));
    }

    @Override
    public BookMeta pages(Component... pages) { return pages(java.util.Arrays.asList(pages)); }

    @Override
    public BookMeta addPages(Component... pages) {
        List<String> l = rawPages();
        for (Component p : pages) {
            if (l.size() >= MAX_PAGES) break;
            l.add(encodePage(p));
        }
        storeRawPages(l);
        return this;
    }

    @Override
    public CraftMetaBook clone() { return (CraftMetaBook) super.clone(); }

    @Override
    void serializeKind(Map<String, Object> out) {
        if (hasPages()) out.put("pages", getPages());
    }

    @Override
    void deserializeKind(Map<String, Object> map) {
        Object pages = map.get("pages");
        if (pages == null) return;
        if (!(pages instanceof Iterable<?> it)) throw new IllegalArgumentException("pages(" + pages + ") is not a valid " + Iterable.class);
        List<String> l = new ArrayList<>();
        for (Object o : it) l.add(String.valueOf(o));
        setPages(l);
    }
}
