// Bukkit BookMeta — 서명된 책(Paper BOOK_SIGNED). minecraft:written_book_content 의 title·author·generation·pages 를 읽고 쓴다.
// 쪽은 텍스트 컴포넌트 JSON 으로 저장하고, 문자열 API 는 § 서식 글자로 오간다. 제목은 32자까지.
package org.bukkit.craftbukkit.inventory;

import java.util.EnumSet;
import java.util.Map;
import net.kyori.adventure.text.Component;
import org.bukkit.configuration.serialization.DelegateDeserialization;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.meta.BookMeta;
import org.domi.furnace.api.item.ItemStack;
import org.domi.furnace.api.nbt.NbtCompound;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.api.text.serializer.JsonTextSerializer;
import org.domi.furnace.compat.paper.AdventureBridge;
import org.domi.furnace.compat.paper.Compat;
import org.domi.furnace.compat.paper.ItemPdc;
import org.domi.furnace.compat.paper.MetaKind;

@DelegateDeserialization(SerializableMeta.class)
public class CraftMetaBookSigned extends CraftMetaBook {

    static final String WRITTEN = "minecraft:written_book_content";

    CraftMetaBookSigned(ItemStack work, EnumSet<ItemFlag> flags, ItemPdc pdc) {
        super(work, flags, pdc);
    }

    @Override
    MetaKind kind() { return MetaKind.BOOK_SIGNED; }

    @Override
    String contentId() { return WRITTEN; }

    private static Text parse(String raw) {
        String t = raw.strip();
        if (t.startsWith("{") || t.startsWith("[") || t.startsWith("\"")) {
            try {
                return JsonTextSerializer.json().deserialize(t);
            } catch (RuntimeException e) {
                // 아래 글자 그대로로
            }
        }
        return Text.text(raw);
    }

    @Override
    String encodePage(String data) { return Compat.text(data).toJson(); }

    @Override
    String decodePage(String raw) { return Compat.legacy(parse(raw)); }

    @Override
    Component decodePageComponent(String raw) { return AdventureBridge.component(parse(raw)); }

    @Override
    String limit(String data) { return data == null ? "" : data; }

    @Override
    public boolean hasTitle() { return content().get("title") != null; }

    @Override
    public String getTitle() { return hasTitle() ? titleRaw() : null; }

    private String titleRaw() { return content().get("title") instanceof NbtCompound c ? c.getString("raw") : String.valueOf(content().get("title")); }

    @Override
    public boolean setTitle(String title) {
        NbtCompound c = content();
        if (title == null) {
            c.remove("title");
            storeContent(c);
            return true;
        }
        if (title.length() > MAX_TITLE_LENGTH) return false;
        c.put("title", new NbtCompound().putString("raw", title));
        storeContent(c);
        return true;
    }

    @Override
    public Component title() { return hasTitle() ? Component.text(titleRaw()) : null; }

    @Override
    public BookMeta title(Component title) {
        if (title == null) setTitle(null);
        else setTitle(net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText().serialize(title));
        return this;
    }

    @Override
    public boolean hasAuthor() { return content().get("author") != null; }

    @Override
    public String getAuthor() { return hasAuthor() ? content().getString("author") : null; }

    @Override
    public void setAuthor(String author) {
        NbtCompound c = content();
        if (author == null) c.remove("author");
        else c.putString("author", author);
        storeContent(c);
    }

    @Override
    public Component author() { return hasAuthor() ? Component.text(getAuthor()) : null; }

    @Override
    public BookMeta author(Component author) {
        setAuthor(author == null ? null : net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText().serialize(author));
        return this;
    }

    @Override
    public boolean hasGeneration() { return content().get("generation") != null; }

    @Override
    public Generation getGeneration() {
        if (!hasGeneration()) return null;
        int g = content().getInt("generation");
        return g >= 0 && g < Generation.values().length ? Generation.values()[g] : null;
    }

    @Override
    public void setGeneration(Generation generation) {
        NbtCompound c = content();
        if (generation == null) c.remove("generation");
        else c.putInt("generation", generation.ordinal());
        storeContent(c);
    }

    @Override
    public CraftMetaBookSigned clone() { return (CraftMetaBookSigned) super.clone(); }

    @Override
    void serializeKind(Map<String, Object> out) {
        if (hasTitle()) out.put("title", getTitle());
        if (hasAuthor()) out.put("author", getAuthor());
        if (hasGeneration()) out.put("generation", content().getInt("generation"));
        if (hasPages()) out.put("pages", rawPagesJson());
    }

    private java.util.List<String> rawPagesJson() { return rawPages(); }

    @Override
    void deserializeKind(Map<String, Object> map) {
        Object t = map.get("title");
        if (t != null) setTitle(String.valueOf(t));
        Object a = map.get("author");
        if (a != null) setAuthor(String.valueOf(a));
        Object g = map.get("generation");
        if (g instanceof Integer i && i >= 0 && i < Generation.values().length) setGeneration(Generation.values()[i]);
        Object pages = map.get("pages");
        if (pages instanceof Iterable<?> it) {
            java.util.List<String> l = new java.util.ArrayList<>();
            for (Object o : it) l.add(String.valueOf(o));
            storeRawPages(l);
        }
    }
}
