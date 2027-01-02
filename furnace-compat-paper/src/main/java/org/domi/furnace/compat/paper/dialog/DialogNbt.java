package org.domi.furnace.compat.paper.dialog;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import org.domi.furnace.api.item.ItemComponents;
import org.domi.furnace.api.item.ItemSupport;
import org.domi.furnace.api.nbt.NbtCompound;
import org.domi.furnace.api.nbt.NbtList;
import org.domi.furnace.api.nbt.Snbt;
import org.domi.furnace.compat.paper.AdventureBridge;
import org.domi.furnace.compat.paper.CompatItems;
import org.domi.furnace.compat.paper.ItemNbtCodec;
import org.bukkit.inventory.ItemStack;
import org.bukkit.craftbukkit.CraftDialog;

/** 대화 창 값 → 바닐라 {@code server.dialog} 코덱의 NBT. 기본값 줄이기와 검사는 서버(DialogData)가 한다. */
final class DialogNbt {
    private DialogNbt() {}

    static Object text(Component c) {
        var holder = new org.domi.furnace.api.item.ItemStack("minecraft:stone", 1);
        var s = ItemSupport.get().set(holder, ItemComponents.CUSTOM_NAME, AdventureBridge.text(c));
        return Snbt.parse(s.components().get("minecraft:custom_name"));
    }

    static NbtCompound item(ItemStack item) {
        return ItemNbtCodec.toNbt(CompatItems.toFurnace(item));
    }

    static NbtList list(java.util.List<?> values) {
        NbtList out = new NbtList();
        for (Object v : values) out.add(v);
        return out;
    }

    static NbtCompound clickEvent(ClickEvent e) {
        NbtCompound out = new NbtCompound().putString("type", "minecraft:" + e.action().toString());
        switch (e.action()) {
            case OPEN_URL -> out.putString("url", e.value());
            case RUN_COMMAND, SUGGEST_COMMAND -> out.putString("command", e.value());
            case CHANGE_PAGE -> out.putInt("page", ((ClickEvent.Payload.Int) e.payload()).integer());
            case COPY_TO_CLIPBOARD -> out.putString("value", e.value());
            case SHOW_DIALOG -> out.put("dialog", CraftDialog.holder(((ClickEvent.Payload.Dialog) e.payload()).dialog()));
            case CUSTOM -> {
                ClickEvent.Payload.Custom custom = (ClickEvent.Payload.Custom) e.payload();
                out.putString("id", custom.key().asString());
                out.put("payload", Snbt.parse(custom.nbt().string()));
            }
            default -> throw new IllegalArgumentException("Click action " + e.action() + " cannot be used in a dialog");
        }
        return out;
    }
}
