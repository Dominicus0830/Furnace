package net.minecraft.world;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;

/** 용기 열쇠 글자(Mojang 이름, 1.20.1): 이름이 이 글자인 아이템을 들어야 열린다. 빈 글자는 잠기지 않음. */
public class LockCode {

    public static final LockCode NO_LOCK = new LockCode("");
    public static final String TAG_LOCK = "Lock";
    public final String key;

    public LockCode(String key) { this.key = key; }

    /** CraftBukkit: 열쇠에 색 기호(§)가 있으면 이름을 옛 색 글자로 바꿔 견준다. */
    public boolean unlocksWith(ItemStack stack) {
        if (key.isEmpty()) return true;
        if (stack.isEmpty() || !stack.hasCustomHoverName()) return false;
        var name = stack.getHoverName();
        return key.equals(key.indexOf('\u00a7') == -1 ? name.getString() : org.bukkit.craftbukkit.util.CraftChatMessage.fromComponent(name));
    }

    public void addToTag(CompoundTag nbt) { if (!key.isEmpty()) nbt.putString(TAG_LOCK, key); }

    public static LockCode fromTag(CompoundTag nbt) {
        return nbt.contains(TAG_LOCK, 8) ? new LockCode(nbt.getString(TAG_LOCK)) : NO_LOCK;
    }
}
