package org.bukkit.craftbukkit;

import io.papermc.paper.dialog.Dialog;
import net.kyori.adventure.dialog.DialogLike;
import org.bukkit.NamespacedKey;
import org.domi.furnace.api.nbt.NbtCompound;

/** 대화 창: 레지스트리({@code minecraft:dialog})의 것은 키만, 플러그인이 만든 것은 정의(NBT)를 갖는다. */
public final class CraftDialog implements Dialog {
    private final NamespacedKey key;
    private final NbtCompound inline;

    public CraftDialog(NamespacedKey key) { this.key = key; this.inline = null; }

    public CraftDialog(NbtCompound inline) { this.key = null; this.inline = inline; }

    /** 서버에 보일 때 넘기는 글: 키 또는 SNBT. */
    public String spec() { return inline == null ? key.toString() : inline.toString(); }

    /** 다른 정의 안에 넣는 값(키 문자열 또는 compound). */
    public static Object holder(DialogLike dialog) {
        if (!(dialog instanceof CraftDialog d)) throw new IllegalArgumentException("Not a dialog of this server: " + dialog);
        return d.inline == null ? d.key.toString() : d.inline.copy();
    }

    @SuppressWarnings("removal")
    @Override
    public NamespacedKey getKey() {
        if (key == null) throw new IllegalStateException("This dialog is not registered and has no key");
        return key;
    }

    @Override
    public String toString() { return "Dialog{" + spec() + '}'; }
}
