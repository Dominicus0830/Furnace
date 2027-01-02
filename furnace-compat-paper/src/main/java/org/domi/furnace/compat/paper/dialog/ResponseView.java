package org.domi.furnace.compat.paper.dialog;

import io.papermc.paper.dialog.DialogResponseView;
import net.kyori.adventure.nbt.api.BinaryTagHolder;
import org.domi.furnace.api.nbt.NbtCompound;

/** 대화 창의 입력 값(누름 알림의 compound). */
record ResponseView(NbtCompound values) implements DialogResponseView {
    @Override public BinaryTagHolder payload() { return BinaryTagHolder.binaryTagHolder(values.toString()); }
    @Override public String getText(String key) { return values.get(key) instanceof String s ? s : null; }
    @Override public Boolean getBoolean(String key) { return values.get(key) instanceof Number n ? n.byteValue() != 0 : null; }
    @Override public Float getFloat(String key) { return values.get(key) instanceof Number n ? n.floatValue() : null; }
}
