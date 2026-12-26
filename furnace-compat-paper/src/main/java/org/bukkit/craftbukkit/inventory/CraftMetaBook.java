package org.bukkit.craftbukkit.inventory;

import com.google.common.base.Preconditions;
import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;
import io.papermc.paper.configuration.GlobalConfiguration;
import java.util.AbstractList;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.gson.GsonComponentSerializer;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.md_5.bungee.api.chat.BaseComponent;
import net.md_5.bungee.chat.ComponentSerializer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.serialization.DelegateDeserialization;
import org.bukkit.craftbukkit.util.CraftChatMessage;
import org.bukkit.inventory.meta.BookMeta;
import org.domi.furnace.compat.paper.MetaKind;
import org.spigotmc.ValidateUtils;

/**
 * 책과 깃펜(쪽은 § 글 그대로). 다 쓴 책({@link CraftMetaBookSigned})도 이 클래스를 잇는데, 그쪽의 쪽은 JSON 글이다.
 * {@code pages} 에는 태그에 적힐 꼴 그대로 든다.
 */
@DelegateDeserialization(CraftMetaItem.SerializableMeta.class)
public class CraftMetaBook extends CraftMetaItem implements BookMeta {

    static final ItemMetaKey BOOK_TITLE = new ItemMetaKey("title");
    static final ItemMetaKey BOOK_AUTHOR = new ItemMetaKey("author");
    static final ItemMetaKey BOOK_PAGES = new ItemMetaKey("pages");
    static final ItemMetaKey RESOLVED = new ItemMetaKey("resolved");
    static final ItemMetaKey GENERATION = new ItemMetaKey("generation");
    static final int MAX_PAGES = 100;
    static final int MAX_PAGE_LENGTH = 320;
    static final int MAX_TITLE_LENGTH = 32;

    /** Adventure 는 쓰는 플러그인이 있을 때만 있으므로 이 클래스를 올릴 때가 아니라 처음 쓸 때 만든다. */
    static final class Legacy {
        /** 16색으로 낮추는 변환(제목·지은이는 JSON 이 아니라 § 글이다). */
        static final LegacyComponentSerializer DOWNSAMPLING = LegacyComponentSerializer.builder().character('§').build();

        private Legacy() {}
    }

    protected String title;
    protected String author;
    protected List<String> pages;
    protected Boolean resolved;
    protected Integer generation;
    private BookMeta.Spigot spigot;

    CraftMetaBook(CraftMetaItem meta) {
        super(meta);
        if (!(meta instanceof CraftMetaBook other)) return;
        title = other.title;
        author = other.author;
        resolved = other.resolved;
        generation = other.generation;
        if (other.pages == null) return;
        pages = new ArrayList<>(other.pages.size());
        for (String page : other.pages) {   // 책과 깃펜 ↔ 다 쓴 책은 쪽을 적는 꼴이 다르다
            if (this instanceof CraftMetaBookSigned == other instanceof CraftMetaBookSigned) pages.add(page);
            else if (other instanceof CraftMetaBookSigned) pages.add(CraftChatMessage.fromJSONComponent(page));
            else pages.add(CraftChatMessage.toJSON(CraftChatMessage.fromString(page, true, true)[0]));
        }
    }

    CraftMetaBook(CompoundTag tag) {
        super(tag);
        var limits = GlobalConfiguration.get().itemValidation.book;
        if (tag.contains(BOOK_TITLE.NBT)) title = ValidateUtils.limit(tag.getString(BOOK_TITLE.NBT), limits.title);
        if (tag.contains(BOOK_AUTHOR.NBT)) author = ValidateUtils.limit(tag.getString(BOOK_AUTHOR.NBT), limits.author);
        if (tag.contains(RESOLVED.NBT)) resolved = tag.getBoolean(RESOLVED.NBT);
        if (tag.contains(GENERATION.NBT)) generation = tag.getInt(GENERATION.NBT);
        if (!tag.contains(BOOK_PAGES.NBT)) return;
        ListTag list = tag.getList(BOOK_PAGES.NBT, Tag.TAG_STRING);
        pages = new ArrayList<>(list.size());
        for (int i = 0; i < Math.min(list.size(), MAX_PAGES); i++) pages.add(ValidateUtils.limit(deserializePage(list.getString(i)), limits.page));
    }

    CraftMetaBook(Map<String, Object> map) {
        super(map);
        setAuthor(SerializableMeta.getString(map, BOOK_AUTHOR.BUKKIT, true));
        setTitle(SerializableMeta.getString(map, BOOK_TITLE.BUKKIT, true));
        Iterable<?> from = SerializableMeta.getObject(Iterable.class, map, BOOK_PAGES.BUKKIT, true);
        if (from != null) {
            pages = new ArrayList<>();
            for (Object page : from) if (page instanceof String s) internalAddPage(deserializePage(s));
        }
        resolved = SerializableMeta.getObject(Boolean.class, map, RESOLVED.BUKKIT, true);
        generation = SerializableMeta.getObject(Integer.class, map, GENERATION.BUKKIT, true);
    }

    CraftMetaBook(Component title, Component author) {
        super((CraftMetaItem) Bukkit.getItemFactory().getItemMeta(Material.WRITABLE_BOOK));
        this.title = title == null ? null : Legacy.DOWNSAMPLING.serialize(title);
        this.author = author == null ? null : Legacy.DOWNSAMPLING.serialize(author);
    }

    // ------------------------------------------------------------------ 쪽을 적는 꼴(다 쓴 책이 바꾼다)

    /** 저장물에 적힌 쪽을 다듬는다. */
    protected String deserializePage(String pageData) { return validatePage(pageData); }

    protected String convertPlainPageToData(String page) { return page; }

    protected String convertDataToPlainPage(String pageData) { return pageData; }

    String componentToData(Component page) { return LegacyComponentSerializer.legacySection().serialize(page); }

    Component dataToComponent(String pageData) { return LegacyComponentSerializer.legacySection().deserialize(pageData); }

    // ------------------------------------------------------------------ 메타 공통

    @Override
    void applyToItem(CompoundTag itemData) {
        super.applyToItem(itemData);
        if (hasTitle()) itemData.putString(BOOK_TITLE.NBT, title);
        if (hasAuthor()) itemData.putString(BOOK_AUTHOR.NBT, author);
        if (pages != null) {
            ListTag list = new ListTag();
            for (String page : pages) list.add(StringTag.valueOf(page));
            itemData.put(BOOK_PAGES.NBT, list);
        }
        if (resolved != null) itemData.putBoolean(RESOLVED.NBT, resolved);
        if (generation != null) itemData.putInt(GENERATION.NBT, generation);
    }

    @Override
    boolean isEmpty() { return super.isEmpty() && isBookEmpty(); }

    boolean isBookEmpty() { return pages == null && !hasAuthor() && !hasTitle() && !hasGeneration() && resolved == null; }

    @Override
    boolean applicableTo(Material type) {
        MetaKind kind = MetaKind.of(type);
        return kind == MetaKind.WRITTEN_BOOK || kind == MetaKind.WRITABLE_BOOK;
    }

    @Override
    public CraftMetaBook clone() {
        CraftMetaBook c = (CraftMetaBook) super.clone();
        if (pages != null) c.pages = new ArrayList<>(pages);
        c.spigot = null;   // 사본 자신을 보는 것으로 새로 만든다
        return c;
    }

    @Override
    int applyHash() {
        int original = super.applyHash();
        int hash = original;
        if (hasTitle()) hash = 61 * hash + title.hashCode();
        if (hasAuthor()) hash = 61 * hash + 13 * author.hashCode();
        if (pages != null) hash = 61 * hash + 17 * pages.hashCode();
        if (resolved != null) hash = 61 * hash + 17 * resolved.hashCode();
        if (hasGeneration()) hash = 61 * hash + 19 * generation.hashCode();
        return original != hash ? CraftMetaBook.class.hashCode() ^ hash : hash;
    }

    @Override
    boolean equalsCommon(CraftMetaItem meta) {
        if (!super.equalsCommon(meta)) return false;
        return !(meta instanceof CraftMetaBook that)
                || Objects.equals(title, that.title) && Objects.equals(author, that.author) && Objects.equals(pages, that.pages)
                && Objects.equals(resolved, that.resolved) && Objects.equals(generation, that.generation);
    }

    @Override
    boolean notUncommon(CraftMetaItem meta) { return super.notUncommon(meta) && (meta instanceof CraftMetaBook || isBookEmpty()); }

    @Override
    ImmutableMap.Builder<String, Object> serialize(ImmutableMap.Builder<String, Object> builder) {
        super.serialize(builder);
        if (hasTitle()) builder.put(BOOK_TITLE.BUKKIT, title);
        if (hasAuthor()) builder.put(BOOK_AUTHOR.BUKKIT, author);
        if (pages != null) builder.put(BOOK_PAGES.BUKKIT, ImmutableList.copyOf(pages));
        if (resolved != null) builder.put(RESOLVED.BUKKIT, resolved);
        if (generation != null) builder.put(GENERATION.BUKKIT, generation);
        return builder;
    }

    // ------------------------------------------------------------------ 제목·지은이·세대

    @Override
    public boolean hasAuthor() { return author != null; }

    @Override
    public boolean hasTitle() { return title != null; }

    @Override
    public boolean hasPages() { return pages != null && !pages.isEmpty(); }

    @Override
    public boolean hasGeneration() { return generation != null; }

    @Override
    public String getTitle() { return title; }

    @Override
    public boolean setTitle(String title) {
        if (title != null && title.length() > MAX_TITLE_LENGTH) return false;
        this.title = title;
        return true;
    }

    @Override
    public String getAuthor() { return author; }

    @Override
    public void setAuthor(String author) { this.author = author; }

    @Override
    public Generation getGeneration() { return generation == null ? null : Generation.values()[generation]; }

    @Override
    public void setGeneration(Generation generation) { this.generation = generation == null ? null : generation.ordinal(); }

    public boolean isResolved() { return resolved != null && resolved; }

    public void setResolved(boolean resolved) { this.resolved = resolved; }

    @Override
    public Component title() { return title == null ? null : Legacy.DOWNSAMPLING.deserialize(title); }

    @Override
    public BookMeta title(Component title) {
        setTitle(title == null ? null : Legacy.DOWNSAMPLING.serialize(title));
        return this;
    }

    @Override
    public Component author() { return author == null ? null : Legacy.DOWNSAMPLING.deserialize(author); }

    @Override
    public BookMeta author(Component author) {
        setAuthor(author == null ? null : Legacy.DOWNSAMPLING.serialize(author));
        return this;
    }

    // ------------------------------------------------------------------ 쪽(Adventure)

    @Override
    public Component page(int page) {
        Preconditions.checkArgument(isValidPage(page), "Invalid page number");
        return dataToComponent(pages.get(page - 1));
    }

    @Override
    public void page(int page, Component data) {
        if (!isValidPage(page)) throw new IllegalArgumentException("Invalid page number " + page + "/" + getPageCount());
        pages.set(page - 1, componentToData(data == null ? Component.empty() : data));
    }

    @Override
    public List<Component> pages() {
        return pages == null ? ImmutableList.of() : pages.stream().map(this::dataToComponent).collect(ImmutableList.toImmutableList());
    }

    @Override
    public BookMeta pages(List<Component> pages) {
        if (this.pages != null) this.pages.clear();
        for (Component page : pages) addPages(page);
        return this;
    }

    @Override
    public BookMeta pages(Component... pages) {
        if (this.pages != null) this.pages.clear();
        addPages(pages);
        return this;
    }

    @Override
    public void addPages(Component... pages) {
        if (this.pages == null) this.pages = new ArrayList<>();
        for (Component page : pages) {
            if (this.pages.size() >= MAX_PAGES) return;
            this.pages.add(componentToData(page == null ? Component.empty() : page));
        }
    }

    // ------------------------------------------------------------------ 쪽(§ 글)

    @Override
    public String getPage(int page) {
        Preconditions.checkArgument(isValidPage(page), "Invalid page number (%s)", page);
        return convertDataToPlainPage(pages.get(page - 1));
    }

    @Override
    public void setPage(int page, String text) {
        Preconditions.checkArgument(isValidPage(page), "Invalid page number (%s/%s)", page, getPageCount());
        pages.set(page - 1, convertPlainPageToData(validatePage(text)));
    }

    @Override
    public void setPages(String... pages) { setPages(Arrays.asList(pages)); }

    @Override
    public void addPage(String... pages) {
        for (String page : pages) internalAddPage(convertPlainPageToData(validatePage(page)));
    }

    String validatePage(String page) {
        if (page == null) return "";
        return page.length() > MAX_PAGE_LENGTH ? page.substring(0, MAX_PAGE_LENGTH) : page;
    }

    private void internalAddPage(String page) {
        if (pages == null) pages = new ArrayList<>();
        else if (pages.size() >= MAX_PAGES) return;
        pages.add(page);
    }

    @Override
    public int getPageCount() { return pages == null ? 0 : pages.size(); }

    @Override
    public List<String> getPages() {
        return pages == null ? ImmutableList.of() : pages.stream().map(this::convertDataToPlainPage).collect(ImmutableList.toImmutableList());
    }

    @Override
    public void setPages(List<String> pages) {
        if (pages.isEmpty()) {
            this.pages = null;
            return;
        }
        if (this.pages != null) this.pages.clear();
        for (String page : pages) addPage(page);
    }

    private boolean isValidPage(int page) { return page > 0 && page <= getPageCount(); }

    // ------------------------------------------------------------------ 만들기 도우미

    @Override
    public BookMetaBuilder toBuilder() { return new CraftMetaBookBuilder(); }

    static class CraftMetaBookBuilder implements BookMetaBuilder {
        private Component title;
        private Component author;
        private final List<Component> pages = new ArrayList<>();

        @Override
        public BookMetaBuilder title(Component title) {
            this.title = title;
            return this;
        }

        @Override
        public BookMetaBuilder author(Component author) {
            this.author = author;
            return this;
        }

        @Override
        public BookMetaBuilder addPage(Component page) {
            pages.add(page);
            return this;
        }

        @Override
        public BookMetaBuilder pages(Component... pages) {
            Collections.addAll(this.pages, pages);
            return this;
        }

        @Override
        public BookMetaBuilder pages(Collection<Component> pages) {
            this.pages.addAll(pages);
            return this;
        }

        @Override
        public BookMeta build() { return build(title, author, pages); }

        protected BookMeta build(Component title, Component author, List<Component> pages) { return filled(new CraftMetaBook(title, author), pages); }

        /** 쪽이 없어도 빈 목록을 둔다(Paper). */
        static CraftMetaBook filled(CraftMetaBook book, List<Component> pages) {
            book.pages = new ArrayList<>();
            for (Component page : pages.subList(0, Math.min(MAX_PAGES, pages.size()))) book.pages.add(book.componentToData(page));
            return book;
        }
    }

    // ------------------------------------------------------------------ Spigot(BungeeCord 채팅 컴포넌트)

    @Override
    public BookMeta.Spigot spigot() {
        BookMeta.Spigot s = spigot;
        if (s == null) spigot = s = new SpigotMeta();
        return s;
    }

    /** 컴포넌트 클래스(net.md_5)는 그 라이브러리를 쓰는 플러그인이 있을 때만 있다 — 이 안쪽 클래스는 spigot() 을 부를 때 처음 올라간다. */
    private class SpigotMeta extends BookMeta.Spigot {

        private String pageToJSON(String page) {
            if (CraftMetaBook.this instanceof CraftMetaBookSigned) return page;
            return CraftChatMessage.toJSON(CraftChatMessage.fromString(page, true, true)[0]);
        }

        private String componentsToPage(BaseComponent[] components) {
            String json = ComponentSerializer.toString(components);
            return CraftMetaBook.this instanceof CraftMetaBookSigned ? json : CraftChatMessage.fromJSONComponent(json);
        }

        @Override
        public BaseComponent[] getPage(int page) {
            Preconditions.checkArgument(isValidPage(page), "Invalid page number");
            return ComponentSerializer.parse(pageToJSON(pages.get(page - 1)));
        }

        @Override
        public void setPage(int page, BaseComponent... text) {
            if (!isValidPage(page)) throw new IllegalArgumentException("Invalid page number " + page + "/" + getPageCount());
            pages.set(page - 1, componentsToPage(text == null ? new BaseComponent[0] : text));
        }

        @Override
        public void setPages(BaseComponent[]... pages) { setPages(Arrays.asList(pages)); }

        @Override
        public void addPage(BaseComponent[]... pages) {
            for (BaseComponent[] page : pages) internalAddPage(componentsToPage(page == null ? new BaseComponent[0] : page));
        }

        @Override
        public List<BaseComponent[]> getPages() {
            if (pages == null) return ImmutableList.of();
            List<String> copy = ImmutableList.copyOf(pages);
            return new AbstractList<>() {
                @Override
                public BaseComponent[] get(int index) { return ComponentSerializer.parse(pageToJSON(copy.get(index))); }

                @Override
                public int size() { return copy.size(); }
            };
        }

        @Override
        public void setPages(List<BaseComponent[]> newPages) {
            if (newPages.isEmpty()) {
                pages = null;
                return;
            }
            if (pages != null) pages.clear();
            for (BaseComponent[] page : newPages) addPage(page);
        }
    }
}
