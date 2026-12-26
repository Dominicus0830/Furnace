package org.bukkit.craftbukkit.inventory;

import java.util.List;
import java.util.Map;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.gson.GsonComponentSerializer;
import net.minecraft.nbt.CompoundTag;
import org.bukkit.configuration.serialization.DelegateDeserialization;
import org.bukkit.craftbukkit.util.CraftChatMessage;
import org.bukkit.inventory.meta.BookMeta;

/** 다 쓴 책: 쪽이 JSON 글이다. */
@DelegateDeserialization(CraftMetaItem.SerializableMeta.class)
class CraftMetaBookSigned extends CraftMetaBook implements BookMeta {

    CraftMetaBookSigned(CraftMetaItem meta) { super(meta); }

    CraftMetaBookSigned(CompoundTag tag) { super(tag); }

    CraftMetaBookSigned(Map<String, Object> map) { super(map); }

    private CraftMetaBookSigned(Component title, Component author) { super(title, author); }

    @Override
    protected String deserializePage(String pageData) { return CraftChatMessage.fromJSONOrStringToJSON(pageData, false, true, MAX_PAGE_LENGTH, false); }

    @Override
    protected String convertPlainPageToData(String page) { return CraftChatMessage.fromStringToJSON(page, true); }

    @Override
    protected String convertDataToPlainPage(String pageData) { return CraftChatMessage.fromJSONComponent(pageData); }

    @Override
    String componentToData(Component page) { return GsonComponentSerializer.gson().serialize(page); }

    @Override
    Component dataToComponent(String pageData) { return GsonComponentSerializer.gson().deserialize(pageData); }

    @Override
    public CraftMetaBookSigned clone() { return (CraftMetaBookSigned) super.clone(); }

    @Override
    boolean notUncommon(CraftMetaItem meta) { return super.notUncommon(meta) && (meta instanceof CraftMetaBookSigned || isBookEmpty()); }

    @Override
    public BookMetaBuilder toBuilder() { return new CraftMetaBookSignedBuilder(); }

    static final class CraftMetaBookSignedBuilder extends CraftMetaBookBuilder {
        @Override
        protected BookMeta build(Component title, Component author, List<Component> pages) { return filled(new CraftMetaBookSigned(title, author), pages); }
    }
}
