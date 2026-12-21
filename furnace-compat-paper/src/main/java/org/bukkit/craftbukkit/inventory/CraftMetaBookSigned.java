// Bukkit 서명한 책(WRITTEN_BOOK)의 메타 — Paper 1.21.1 CraftMetaBookSigned. 제목·저자·세대·쪽(글 컴포넌트)·해석 여부는 minecraft:written_book_content 컴포넌트에 둔다.
// 메타에서 아직 정하지 않은 값은 컴포넌트에 키가 없는 것으로 나타내고(제목·저자·쪽 목록·세대·해석 여부), 스택에 적용할 때 바닐라 코덱이 요구하는 칸을 기본값으로 채운다.
package org.bukkit.craftbukkit.inventory;

import com.google.common.base.Preconditions;
import com.google.common.collect.ImmutableList;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.configuration.serialization.DelegateDeserialization;
import org.bukkit.craftbukkit.util.CraftChatMessage;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.meta.BookMeta;
import org.domi.furnace.api.item.ItemStack;
import org.domi.furnace.api.nbt.NbtCompound;
import org.domi.furnace.api.nbt.NbtList;
import org.domi.furnace.compat.paper.ItemPdc;
import org.domi.furnace.compat.paper.MetaKind;

@DelegateDeserialization(SerializableMeta.class)
public class CraftMetaBookSigned extends CraftMetaItem implements BookMeta {

    static final int MAX_PAGES = Integer.MAX_VALUE;
    static final int MAX_PAGE_LENGTH = 1024;
    static final int MAX_TITLE_LENGTH = 32;

    /** Paper: 제목·저자 글은 § 서식 문자열로 둔다. */
    public static final LegacyComponentSerializer LEGACY_DOWNSAMPLING_COMPONENT_SERIALIZER = LegacyComponentSerializer.builder().character('§').build();

    private volatile BookMeta.Spigot spigot;

    CraftMetaBookSigned(ItemStack work, EnumSet<ItemFlag> flags, ItemPdc pdc) {
        super(work, flags, pdc);
        CraftMetaBook.normalize(this, CraftMetaBook.WRITTEN);
    }

    @Override
    MetaKind kind() { return MetaKind.WRITTEN_BOOK; }

    private NbtCompound load() {
        NbtCompound c = CraftMetaBook.load(work, CraftMetaBook.WRITTEN);
        return c == null ? new NbtCompound() : c;
    }

    private void save(NbtCompound c) { CraftMetaBook.store(this, CraftMetaBook.WRITTEN, c); }

    /** 쪽 목록(JSON 글을 읽은 것). 쪽 칸이 없으면 null. */
    private List<net.minecraft.network.chat.Component> pagesOrNull() {
        NbtCompound c = load();
        if (!c.contains("pages")) return null;
        List<net.minecraft.network.chat.Component> out = new ArrayList<>();
        NbtList l = c.getList("pages");
        for (int i = 0; i < l.size(); i++) out.add(fromJson(l.getString(i)));
        return out;
    }

    private static net.minecraft.network.chat.Component fromJson(String json) {
        net.minecraft.network.chat.Component c = CraftChatMessage.fromJSONOrNull(json);
        return c != null ? c : net.minecraft.network.chat.Component.literal(json);
    }

    private void storePages(List<net.minecraft.network.chat.Component> pages) {
        NbtCompound c = load();
        if (pages == null) {
            c.remove("pages");
        } else {
            NbtList l = new NbtList();
            for (net.minecraft.network.chat.Component p : pages) l.add(CraftChatMessage.toJSON(p));
            c.putList("pages", l);
        }
        save(c);
    }

    // ------------------------------------------------------------------ 표지

    @Override
    public boolean hasAuthor() { return load().contains("author"); }

    @Override
    public boolean hasTitle() { return load().contains("title"); }

    @Override
    public boolean hasPages() {
        List<net.minecraft.network.chat.Component> p = pagesOrNull();
        return p != null && !p.isEmpty();
    }

    @Override
    public boolean hasGeneration() { return load().getInt("generation") != 0; }

    @Override
    public String getTitle() { NbtCompound c = load(); return c.contains("title") ? c.getString("title") : null; }

    @Override
    public boolean setTitle(String title) {
        NbtCompound c = load();
        if (title == null) {
            c.remove("title");
            save(c);
            return true;
        }
        if (title.length() > MAX_TITLE_LENGTH) return false;
        c.putString("title", title);
        save(c);
        return true;
    }

    @Override
    public String getAuthor() { NbtCompound c = load(); return c.contains("author") ? c.getString("author") : null; }

    @Override
    public void setAuthor(String author) {
        NbtCompound c = load();
        if (author == null) c.remove("author");
        else c.putString("author", author);
        save(c);
    }

    @Override
    public Generation getGeneration() { return Generation.values()[load().getInt("generation")]; }

    @Override
    public void setGeneration(Generation generation) {
        NbtCompound c = load();
        c.putInt("generation", generation == null ? 0 : generation.ordinal());
        save(c);
    }

    /** 해석 여부(Paper 확장 — 서명 때 명령·선택자 글을 풀었는가). */
    public boolean isResolved() { return load().contains("resolved"); }

    public void setResolved(boolean resolved) {
        NbtCompound c = load();
        c.putBoolean("resolved", resolved);
        save(c);
    }

    // ------------------------------------------------------------------ 쪽(문자열)

    @Override
    public String getPage(int page) {
        Preconditions.checkArgument(isValidPage(page), "Invalid page number (%s)", page);
        return CraftChatMessage.fromComponent(pagesOrNull().get(page - 1));
    }

    @Override
    public void setPage(int page, String text) {
        Preconditions.checkArgument(isValidPage(page), "Invalid page number (%s/%s)", page, getPageCount());
        String newText = validatePage(text);
        List<net.minecraft.network.chat.Component> pages = pagesOrNull();
        pages.set(page - 1, CraftChatMessage.fromStringOrEmpty(newText, true));
        storePages(pages);
    }

    @Override
    public void setPages(String... pages) { setPages(java.util.Arrays.asList(pages)); }

    @Override
    public void addPage(String... pages) {
        for (String page : pages) internalAddPage(CraftChatMessage.fromStringOrEmpty(validatePage(page), true));
    }

    String validatePage(String page) {
        if (page == null) page = "";
        else if (page.length() > MAX_PAGE_LENGTH) page = page.substring(0, MAX_PAGE_LENGTH);
        return page;
    }

    void internalAddPage(net.minecraft.network.chat.Component page) {
        List<net.minecraft.network.chat.Component> pages = pagesOrNull();
        if (pages == null) pages = new ArrayList<>();
        if (pages.size() < MAX_PAGES) pages.add(page);
        storePages(pages);
    }

    @Override
    public int getPageCount() {
        List<net.minecraft.network.chat.Component> p = pagesOrNull();
        return p == null ? 0 : p.size();
    }

    @Override
    public List<String> getPages() {
        List<net.minecraft.network.chat.Component> p = pagesOrNull();
        if (p == null) return ImmutableList.of();
        return p.stream().map(CraftChatMessage::fromComponent).collect(ImmutableList.toImmutableList());
    }

    @Override
    public void setPages(List<String> pages) {
        if (pages.isEmpty()) {
            storePages(null);
            return;
        }
        if (pagesOrNull() != null) storePages(new ArrayList<>());
        for (String page : pages) addPage(page);
    }

    boolean isValidPage(int page) { return page > 0 && page <= getPageCount(); }

    // ------------------------------------------------------------------ 쪽(글 컴포넌트)

    @Override
    public net.kyori.adventure.text.Component title() {
        String t = getTitle();
        return t == null ? null : LEGACY_DOWNSAMPLING_COMPONENT_SERIALIZER.deserialize(t);
    }

    @Override
    public BookMeta title(net.kyori.adventure.text.Component title) {
        setTitle(title == null ? null : LEGACY_DOWNSAMPLING_COMPONENT_SERIALIZER.serialize(title));
        return this;
    }

    @Override
    public net.kyori.adventure.text.Component author() {
        String a = getAuthor();
        return a == null ? null : LEGACY_DOWNSAMPLING_COMPONENT_SERIALIZER.deserialize(a);
    }

    @Override
    public BookMeta author(net.kyori.adventure.text.Component author) {
        setAuthor(author == null ? null : LEGACY_DOWNSAMPLING_COMPONENT_SERIALIZER.serialize(author));
        return this;
    }

    @Override
    public net.kyori.adventure.text.Component page(int page) {
        Preconditions.checkArgument(isValidPage(page), "Invalid page number (%s/%s)", page, getPageCount());
        return io.papermc.paper.adventure.PaperAdventure.asAdventure(pagesOrNull().get(page - 1));
    }

    @Override
    public void page(int page, net.kyori.adventure.text.Component data) {
        Preconditions.checkArgument(isValidPage(page), "Invalid page number (%s/%s)", page, getPageCount());
        List<net.minecraft.network.chat.Component> pages = pagesOrNull();
        pages.set(page - 1, io.papermc.paper.adventure.PaperAdventure.asVanillaNullToEmpty(data));
        storePages(pages);
    }

    @Override
    public List<net.kyori.adventure.text.Component> pages() {
        List<net.minecraft.network.chat.Component> p = pagesOrNull();
        if (p == null) return ImmutableList.of();
        return p.stream().map(io.papermc.paper.adventure.PaperAdventure::asAdventure).collect(ImmutableList.toImmutableList());
    }

    @Override
    public BookMeta pages(List<net.kyori.adventure.text.Component> pages) {
        if (pagesOrNull() != null) storePages(new ArrayList<>());
        for (net.kyori.adventure.text.Component page : pages) addPages(page);
        return this;
    }

    @Override
    public BookMeta pages(net.kyori.adventure.text.Component... pages) {
        if (pagesOrNull() != null) storePages(new ArrayList<>());
        addPages(pages);
        return this;
    }

    @Override
    public void addPages(net.kyori.adventure.text.Component... pages) {
        List<net.minecraft.network.chat.Component> list = pagesOrNull();
        if (list == null) list = new ArrayList<>();
        for (net.kyori.adventure.text.Component page : pages) {
            if (list.size() >= MAX_PAGES) break;
            list.add(io.papermc.paper.adventure.PaperAdventure.asVanillaNullToEmpty(page));
        }
        storePages(list);
    }

    @Override
    public BookMetaBuilder toBuilder() { return new CraftMetaBookSignedBuilder(); }

    @Override
    public CraftMetaBookSigned clone() { return (CraftMetaBookSigned) super.clone(); }

    // ------------------------------------------------------------------ 적용·직렬화

    /** 바닐라 코덱이 요구하는 제목·저자·쪽 목록을 기본값(빈 글)으로 채운다(Paper applyToItem: 제목 EMPTY, 저자 "", 쪽 목록 빈 목록). */
    @Override
    ItemStack finishApply(ItemStack r) {
        NbtCompound c = CraftMetaBook.load(r, CraftMetaBook.WRITTEN);
        if (c == null) return r;
        if (!c.contains("title")) c.putString("title", "");
        if (!c.contains("author")) c.putString("author", "");
        if (!c.contains("pages")) c.putList("pages", new NbtList());
        return r.withComponent(CraftMetaBook.WRITTEN, org.domi.furnace.api.nbt.Snbt.write(c));
    }

    @Override
    void serializeKind(Map<String, Object> out) {
        NbtCompound c = load();
        if (c.contains("title")) out.put("title", c.getString("title"));
        if (c.contains("author")) out.put("author", c.getString("author"));
        List<net.minecraft.network.chat.Component> pages = pagesOrNull();
        if (pages != null) {
            List<String> json = new ArrayList<>(pages.size());
            for (net.minecraft.network.chat.Component p : pages) json.add(CraftChatMessage.toJSON(p));
            out.put("pages", ImmutableList.copyOf(json));
        }
        if (isResolved()) out.put("resolved", Boolean.TRUE);
        if (hasGeneration()) out.put("generation", load().getInt("generation"));
    }

    @Override
    void deserializeKind(Map<String, Object> map) {
        setAuthor(string(map.get("author"), "author"));
        setTitle(string(map.get("title"), "title"));
        Object raw = map.get("pages");
        if (raw != null) {
            if (!(raw instanceof Iterable<?> it)) throw new IllegalArgumentException("pages(" + raw + ") is not a valid " + Iterable.class);
            storePages(new ArrayList<>());
            for (Object page : it) {
                if (page instanceof String s) internalAddPage(CraftChatMessage.fromJSONOrString(s, false, true, MAX_PAGE_LENGTH, false));
            }
        }
        Object resolved = map.get("resolved");
        if (resolved != null) {
            if (!(resolved instanceof Boolean b)) throw new IllegalArgumentException("resolved(" + resolved + ") is not a valid " + Boolean.class);
            setResolved(b);
        }
        Object generation = map.get("generation");
        if (generation != null) {
            if (!(generation instanceof Integer g)) throw new IllegalArgumentException("generation(" + generation + ") is not a valid " + Integer.class);
            NbtCompound c = load();
            c.putInt("generation", g);
            save(c);
        }
    }

    private static String string(Object v, String key) {
        if (v == null) return null;
        if (!(v instanceof String s)) throw new IllegalArgumentException(key + "(" + v + ") is not a valid " + String.class);
        return s;
    }

    @Override
    public BookMeta.Spigot spigot() {
        BookMeta.Spigot s = spigot;
        if (s == null) spigot = s = new SpigotMeta();
        return s;
    }

    // ------------------------------------------------------------------ Spigot(BungeeCord 채팅 컴포넌트) — Paper CraftMetaBookSigned.SpigotMeta

    /** 컴포넌트 클래스(net.md_5)는 그 라이브러리를 쓰는 플러그인이 있을 때만 있다 — 이 안쪽 클래스는 spigot() 을 부를 때 처음 올라간다. */
    private class SpigotMeta extends BookMeta.Spigot {

        private net.minecraft.network.chat.Component componentsToPage(net.md_5.bungee.api.chat.BaseComponent[] components) {
            return CraftChatMessage.fromJSON(net.md_5.bungee.chat.ComponentSerializer.toString(components));
        }

        @Override
        public net.md_5.bungee.api.chat.BaseComponent[] getPage(int page) {
            Preconditions.checkArgument(isValidPage(page), "Invalid page number");
            return net.md_5.bungee.chat.ComponentSerializer.parse(CraftChatMessage.toJSON(pagesOrNull().get(page - 1)));
        }

        @Override
        public void setPage(int page, net.md_5.bungee.api.chat.BaseComponent... text) {
            if (!isValidPage(page)) throw new IllegalArgumentException("Invalid page number " + page + "/" + getPageCount());
            if (text == null) text = new net.md_5.bungee.api.chat.BaseComponent[0];
            List<net.minecraft.network.chat.Component> pages = pagesOrNull();
            pages.set(page - 1, componentsToPage(text));
            storePages(pages);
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
            List<net.minecraft.network.chat.Component> raw = pagesOrNull();
            if (raw == null) return ImmutableList.of();
            return ImmutableList.copyOf(new java.util.AbstractList<net.md_5.bungee.api.chat.BaseComponent[]>() {
                @Override
                public net.md_5.bungee.api.chat.BaseComponent[] get(int index) {
                    return net.md_5.bungee.chat.ComponentSerializer.parse(CraftChatMessage.toJSON(raw.get(index)));
                }

                @Override
                public int size() { return raw.size(); }
            });
        }

        @Override
        public void setPages(List<net.md_5.bungee.api.chat.BaseComponent[]> pages) {
            if (pages.isEmpty()) {
                storePages(null);
                return;
            }
            if (pagesOrNull() != null) storePages(new ArrayList<>());
            for (net.md_5.bungee.api.chat.BaseComponent[] page : pages) addPage(page);
        }
    }

    // ------------------------------------------------------------------ 만드는 틀

    static final class CraftMetaBookSignedBuilder extends CraftMetaBook.CraftMetaBookBuilder {

        private net.kyori.adventure.text.Component title;
        private net.kyori.adventure.text.Component author;

        @Override
        public BookMetaBuilder title(net.kyori.adventure.text.Component title) {
            this.title = title;
            return this;
        }

        @Override
        public BookMetaBuilder author(net.kyori.adventure.text.Component author) {
            this.author = author;
            return this;
        }

        @Override
        public BookMeta build() {
            CraftMetaBookSigned meta = (CraftMetaBookSigned) CraftMetaItem.of(MetaKind.WRITTEN_BOOK, new ItemStack("minecraft:written_book", 1));
            // Paper 의 생성자는 제목 길이를 검사하지 않고 그대로 담는다
            NbtCompound c = meta.load();
            if (title != null) c.putString("title", LEGACY_DOWNSAMPLING_COMPONENT_SERIALIZER.serialize(title));
            if (author != null) c.putString("author", LEGACY_DOWNSAMPLING_COMPONENT_SERIALIZER.serialize(author));
            meta.save(c);
            List<net.minecraft.network.chat.Component> list = new ArrayList<>();
            for (net.kyori.adventure.text.Component p : pages.subList(0, Math.min(MAX_PAGES, pages.size()))) {
                list.add(io.papermc.paper.adventure.PaperAdventure.asVanilla(p));
            }
            meta.storePages(list);
            return meta;
        }
    }
}
