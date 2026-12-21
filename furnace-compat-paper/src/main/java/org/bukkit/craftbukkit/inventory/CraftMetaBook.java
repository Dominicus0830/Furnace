// Bukkit 책과 깃펜(WRITABLE_BOOK)의 메타 — Paper 1.21.1 CraftMetaBook. 쪽(문자열, 최대 100쪽·쪽마다 1024자)은 minecraft:writable_book_content 컴포넌트에 둔다.
// 이 메타는 BookMeta 도 구현하지만(Paper 와 같다) 제목·저자·세대는 없다(has* 는 false, 설정은 무시).
package org.bukkit.craftbukkit.inventory;

import com.google.common.base.Preconditions;
import com.google.common.collect.ImmutableList;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.configuration.serialization.DelegateDeserialization;
import org.bukkit.craftbukkit.util.CraftChatMessage;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.meta.BookMeta;
import org.bukkit.inventory.meta.WritableBookMeta;
import org.domi.furnace.api.item.ItemStack;
import org.domi.furnace.api.nbt.NbtCompound;
import org.domi.furnace.api.nbt.NbtList;
import org.domi.furnace.api.nbt.Snbt;
import org.domi.furnace.compat.paper.ItemPdc;
import org.domi.furnace.compat.paper.MetaKind;

@DelegateDeserialization(SerializableMeta.class)
public class CraftMetaBook extends CraftMetaItem implements BookMeta, WritableBookMeta {

    static final int MAX_PAGES = 100;
    static final int MAX_PAGE_LENGTH = 1024;

    private volatile BookMeta.Spigot spigot;

    CraftMetaBook(ItemStack work, EnumSet<ItemFlag> flags, ItemPdc pdc) {
        super(work, flags, pdc);
        normalize(this, WRITABLE);
    }

    @Override
    MetaKind kind() { return MetaKind.WRITABLE_BOOK; }

    /** 쪽 목록의 사본(쪽 칸이 없으면 null — Paper 의 pages==null). */
    private List<String> pagesOrNull() { return strings(load(work, WRITABLE)); }

    private void store(List<String> pages) {
        if (pages == null) {
            clearComponent(WRITABLE);
            return;
        }
        NbtCompound c = new NbtCompound();
        putStrings(c, pages);
        // 쪽이 빈 목록이어도 컴포넌트는 남는다(Paper: 빈 쪽 목록은 비어 있지 않은 책)
        store(this, WRITABLE, c);
    }

    // ------------------------------------------------------------------ 책 모양 — 제목·저자·세대는 없다

    @Override
    public boolean hasAuthor() { return false; }

    @Override
    public boolean hasTitle() { return false; }

    @Override
    public boolean hasPages() {
        List<String> p = pagesOrNull();
        return p != null && !p.isEmpty();
    }

    @Override
    public boolean hasGeneration() { return false; }

    @Override
    public String getTitle() { return null; }

    @Override
    public boolean setTitle(String title) { return false; }

    @Override
    public String getAuthor() { return null; }

    @Override
    public void setAuthor(String author) {}

    @Override
    public Generation getGeneration() { return null; }

    @Override
    public void setGeneration(Generation generation) {}

    @Override
    public Component title() { return null; }

    @Override
    public BookMeta title(Component title) { return this; }

    @Override
    public Component author() { return null; }

    @Override
    public BookMeta author(Component author) { return this; }

    // ------------------------------------------------------------------ 쪽

    @Override
    public Component page(int page) {
        Preconditions.checkArgument(isValidPage(page), "Invalid page number (%s/%s)", page, getPageCount());
        return LegacyComponentSerializer.legacySection().deserialize(pagesOrNull().get(page - 1));
    }

    @Override
    public void page(int page, Component data) {
        Preconditions.checkArgument(isValidPage(page), "Invalid page number (%s/%s)", page, getPageCount());
        if (data == null) data = Component.empty();
        List<String> pages = pagesOrNull();
        pages.set(page - 1, LegacyComponentSerializer.legacySection().serialize(data));
        store(pages);
    }

    @Override
    public List<Component> pages() {
        List<String> pages = pagesOrNull();
        if (pages == null) return ImmutableList.of();
        LegacyComponentSerializer legacy = LegacyComponentSerializer.legacySection();
        return pages.stream().map(legacy::deserialize).collect(ImmutableList.toImmutableList());
    }

    @Override
    public BookMeta pages(List<Component> pages) {
        if (pagesOrNull() != null) store(new ArrayList<>());
        for (Component page : pages) addPages(page);
        return this;
    }

    @Override
    public BookMeta pages(Component... pages) {
        if (pagesOrNull() != null) store(new ArrayList<>());
        addPages(pages);
        return this;
    }

    @Override
    public void addPages(Component... pages) {
        List<String> list = pagesOrNull();
        if (list == null) list = new ArrayList<>();
        for (Component page : pages) {
            if (list.size() >= MAX_PAGES) break;
            if (page == null) page = Component.empty();
            list.add(LegacyComponentSerializer.legacySection().serialize(page));
        }
        store(list);
    }

    @Override
    public BookMetaBuilder toBuilder() { return new CraftMetaBookBuilder(); }

    @Override
    public String getPage(int page) {
        Preconditions.checkArgument(isValidPage(page), "Invalid page number (%s)", page);
        return pagesOrNull().get(page - 1);
    }

    @Override
    public void setPage(int page, String text) {
        Preconditions.checkArgument(isValidPage(page), "Invalid page number (%s/%s)", page, getPageCount());
        List<String> pages = pagesOrNull();
        pages.set(page - 1, validatePage(text));
        store(pages);
    }

    @Override
    public void setPages(String... pages) { setPages(java.util.Arrays.asList(pages)); }

    @Override
    public void addPage(String... pages) {
        for (String page : pages) internalAddPage(validatePage(page));
    }

    String validatePage(String page) {
        if (page == null) page = "";
        else if (page.length() > MAX_PAGE_LENGTH) page = page.substring(0, MAX_PAGE_LENGTH);
        return page;
    }

    void internalAddPage(String page) {
        List<String> pages = pagesOrNull();
        if (pages == null) pages = new ArrayList<>();
        if (pages.size() < MAX_PAGES) pages.add(page);
        store(pages);
    }

    @Override
    public int getPageCount() {
        List<String> p = pagesOrNull();
        return p == null ? 0 : p.size();
    }

    @Override
    public List<String> getPages() {
        List<String> p = pagesOrNull();
        return p == null ? ImmutableList.of() : ImmutableList.copyOf(p);
    }

    @Override
    public void setPages(List<String> pages) {
        if (pages.isEmpty()) {
            store(null);
            return;
        }
        if (pagesOrNull() != null) store(new ArrayList<>());
        for (String page : pages) addPage(page);
    }

    boolean isValidPage(int page) { return page > 0 && page <= getPageCount(); }

    @Override
    public CraftMetaBook clone() { return (CraftMetaBook) super.clone(); }

    // ------------------------------------------------------------------ 직렬화

    @Override
    void serializeKind(Map<String, Object> out) {
        List<String> pages = pagesOrNull();
        if (pages != null) out.put("pages", ImmutableList.copyOf(pages));
    }

    @Override
    void deserializeKind(Map<String, Object> map) {
        Object raw = map.get("pages");
        if (!(raw instanceof Iterable<?> it)) return;
        store(new ArrayList<>());
        for (Object page : it) {
            if (page instanceof String s) internalAddPage(validatePage(s));
        }
    }

    @Override
    ItemStack finishApply(ItemStack r) { return r; }

    @Override
    public BookMeta.Spigot spigot() {
        BookMeta.Spigot s = spigot;
        if (s == null) spigot = s = new SpigotMeta();
        return s;
    }

    // ------------------------------------------------------------------ Spigot(BungeeCord 채팅 컴포넌트) — Paper CraftMetaBook.SpigotMeta

    /** 컴포넌트 클래스(net.md_5)는 그 라이브러리를 쓰는 플러그인이 있을 때만 있다 — 이 안쪽 클래스는 spigot() 을 부를 때 처음 올라간다. */
    private class SpigotMeta extends BookMeta.Spigot {

        private String pageToJSON(String page) { return CraftChatMessage.toJSON(CraftChatMessage.fromString(page, true, true)[0]); }

        private String componentsToPage(net.md_5.bungee.api.chat.BaseComponent[] components) {
            return CraftChatMessage.fromComponent(CraftChatMessage.fromJSONOrNull(net.md_5.bungee.chat.ComponentSerializer.toString(components)));
        }

        @Override
        public net.md_5.bungee.api.chat.BaseComponent[] getPage(int page) {
            Preconditions.checkArgument(isValidPage(page), "Invalid page number");
            return net.md_5.bungee.chat.ComponentSerializer.parse(pageToJSON(pagesOrNull().get(page - 1)));
        }

        @Override
        public void setPage(int page, net.md_5.bungee.api.chat.BaseComponent... text) {
            if (!isValidPage(page)) throw new IllegalArgumentException("Invalid page number " + page + "/" + getPageCount());
            if (text == null) text = new net.md_5.bungee.api.chat.BaseComponent[0];
            List<String> pages = pagesOrNull();
            pages.set(page - 1, componentsToPage(text));
            store(pages);
        }

        @Override
        public void setPages(net.md_5.bungee.api.chat.BaseComponent[]... pages) { setPages(java.util.Arrays.asList(pages)); }

        @Override
        public void addPage(net.md_5.bungee.api.chat.BaseComponent[]... pages) {
            for (net.md_5.bungee.api.chat.BaseComponent[] page : pages) {
                if (page == null) page = new net.md_5.bungee.api.chat.BaseComponent[0];
                internalAddPage(componentsToPage(page));
            }
        }

        @Override
        public List<net.md_5.bungee.api.chat.BaseComponent[]> getPages() {
            List<String> raw = pagesOrNull();
            if (raw == null) return ImmutableList.of();
            return ImmutableList.copyOf(new java.util.AbstractList<net.md_5.bungee.api.chat.BaseComponent[]>() {
                @Override
                public net.md_5.bungee.api.chat.BaseComponent[] get(int index) { return net.md_5.bungee.chat.ComponentSerializer.parse(pageToJSON(raw.get(index))); }

                @Override
                public int size() { return raw.size(); }
            });
        }

        @Override
        public void setPages(List<net.md_5.bungee.api.chat.BaseComponent[]> pages) {
            if (pages.isEmpty()) {
                store(null);
                return;
            }
            if (pagesOrNull() != null) store(new ArrayList<>());
            for (net.md_5.bungee.api.chat.BaseComponent[] page : pages) addPage(page);
        }
    }

    // ------------------------------------------------------------------ 책 메타 공용 도우미(CraftMetaBookSigned·CraftMetaKnowledgeBook 도 쓴다)
    // 종류별 값은 메타 안에 따로 두지 않고 컴포넌트(SNBT)에 둔다(CraftMetaItem 설계). 메타에서 아직 정하지 않은 값은 키가 없는 것으로 나타낸다.


    static final String WRITABLE = "minecraft:writable_book_content";
    static final String WRITTEN = "minecraft:written_book_content";
    static final String RECIPES = "minecraft:recipes";


    /** 컴포넌트가 있으면 그 내용(바닐라 코덱의 {raw, filtered} 모양은 raw 만 남긴 사본), 없으면 null. */
    static NbtCompound load(ItemStack work, String id) {
        String raw = work.components().get(id);
        if (raw == null || !(Snbt.parse(raw) instanceof NbtCompound c)) return null;
        NbtCompound out = new NbtCompound();
        for (String key : c.keys()) {
            Object v = c.get(key);
            if (key.equals("title")) {
                out.putString("title", rawString(v));
            } else if (key.equals("pages") && v instanceof NbtList pages) {
                NbtList list = new NbtList();
                for (Object page : pages.values()) list.add(rawString(page));
                out.putList("pages", list);
            } else if (key.equals("generation")) {
                int g = v instanceof Number n ? n.intValue() : 0;
                if (g != 0) out.putInt("generation", g);
            } else if (key.equals("resolved")) {
                if (v instanceof Number n && n.byteValue() != 0) out.putBoolean("resolved", true);
            } else {
                out.put(key, v);
            }
        }
        return out;
    }

    /** Filterable: 글자 그대로이거나 {raw, filtered?}. */
    private static String rawString(Object v) {
        if (v instanceof NbtCompound c) return c.getString("raw");
        return v instanceof String s ? s : "";
    }

    /** 컴포넌트를 쓴다. 비었으면(키가 하나도 없으면) 지운다. */
    static void store(CraftMetaItem meta, String id, NbtCompound c) {
        if (c != null) {
            if (c.contains("generation") && c.getInt("generation") == 0) c.remove("generation");
            if (c.contains("resolved") && !c.getBoolean("resolved")) c.remove("resolved");
        }
        if (c == null || c.size() == 0) meta.clearComponent(id);
        else meta.setComponent(id, Snbt.write(c));
    }

    /** 컴포넌트가 있으면 같은 내용을 정규 모양으로 다시 쓴다(같은 책이 어디서 왔든 equals 가 같도록). */
    static void normalize(CraftMetaItem meta, String id) {
        NbtCompound c = load(meta.work, id);
        if (c != null) meta.setComponent(id, Snbt.write(c));
    }

    /** 쪽 목록(문자열). 컴포넌트에 쪽 칸이 없으면 null. */
    static List<String> strings(NbtCompound c) {
        if (c == null || !c.contains("pages")) return null;
        List<String> out = new ArrayList<>();
        NbtList l = c.getList("pages");
        for (int i = 0; i < l.size(); i++) out.add(l.getString(i));
        return out;
    }

    static void putStrings(NbtCompound c, List<String> pages) {
        if (pages == null) {
            c.remove("pages");
            return;
        }
        NbtList l = new NbtList();
        for (String p : pages) l.add(p);
        c.putList("pages", l);
    }

    /**
     * 책 메타끼리 옮길 때 쪽을 따라가게 한다(Paper 의 CraftMetaBook(CraftMetaItem)·CraftMetaBookSigned(CraftMetaItem) 생성자):
     * 서명한 책 → 책과 깃펜은 쪽 글을 § 서식 문자열로, 책과 깃펜 → 서명한 책은 § 서식 문자열을 글로 바꾼다. 제목·저자·세대는 가져가지 않는다.
     */
    static ItemStack convertPages(MetaKind from, MetaKind to, ItemStack source, ItemStack w) {
        if (from == MetaKind.WRITTEN_BOOK && to == MetaKind.WRITABLE_BOOK) {
            NbtCompound c = load(source, WRITTEN);
            if (c == null || !c.contains("pages")) return w;
            List<String> out = new ArrayList<>();
            NbtList l = c.getList("pages");
            for (int i = 0; i < l.size(); i++) {
                net.minecraft.network.chat.Component page = org.bukkit.craftbukkit.util.CraftChatMessage.fromJSONOrNull(l.getString(i));
                out.add(org.bukkit.craftbukkit.util.CraftChatMessage.fromComponent(page));
            }
            NbtCompound n = new NbtCompound();
            putStrings(n, out);
            return w.withComponent(WRITABLE, Snbt.write(n));
        }
        if (from == MetaKind.WRITABLE_BOOK && to == MetaKind.WRITTEN_BOOK) {
            List<String> pages = strings(load(source, WRITABLE));
            if (pages == null) return w;
            NbtList l = new NbtList();
            for (String p : pages) l.add(org.bukkit.craftbukkit.util.CraftChatMessage.toJSON(org.bukkit.craftbukkit.util.CraftChatMessage.fromString(p, true, true)[0]));
            NbtCompound n = new NbtCompound();
            n.putList("pages", l);
            return w.withComponent(WRITTEN, Snbt.write(n));
        }
        return w;
    }

    // ------------------------------------------------------------------ 만드는 틀

    static class CraftMetaBookBuilder implements BookMetaBuilder {

        protected final List<Component> pages = new ArrayList<>();

        @Override
        public BookMetaBuilder title(Component title) { return this; }

        @Override
        public BookMetaBuilder author(Component author) { return this; }

        @Override
        public BookMetaBuilder addPage(Component page) {
            pages.add(page);
            return this;
        }

        @Override
        public BookMetaBuilder pages(Component... pages) {
            java.util.Collections.addAll(this.pages, pages);
            return this;
        }

        @Override
        public BookMetaBuilder pages(java.util.Collection<Component> pages) {
            this.pages.addAll(pages);
            return this;
        }

        @Override
        public BookMeta build() {
            CraftMetaBook meta = (CraftMetaBook) CraftMetaItem.of(MetaKind.WRITABLE_BOOK, new ItemStack("minecraft:writable_book", 1));
            LegacyComponentSerializer legacy = LegacyComponentSerializer.legacySection();
            List<String> strings = new ArrayList<>();
            for (Component p : pages.subList(0, Math.min(MAX_PAGES, pages.size()))) strings.add(legacy.serialize(p));
            meta.store(strings);
            return meta;
        }
    }
}
