// 바닐라 LockCode(1.21.2~): 용기·신호기의 잠금은 "이 조건에 맞는 아이템을 들면 열린다" 는 아이템 술어다. 저장 이름은 소문자 lock.
package org.domi.furnace.server.item;

import java.util.Map;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.api.text.serializer.JsonTextSerializer;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.net.io.nbt.NbtCompound;

/** 잠기지 않음(NO_LOCK)은 null 로 둔다. {@code tag} 는 읽은 술어 그대로 — 저장·컴포넌트로 되돌려 쓴다(고치지 않는다). */
@VanillaPort("net.minecraft.world.LockCode")
public final class LockCode {

    public static final String KEY = "lock";
    private static final String CUSTOM_NAME = "minecraft:custom_name";

    private final NbtCompound tag;
    private final ItemPredicates.Test predicate;

    private LockCode(NbtCompound tag, ItemPredicates.Test predicate) {
        this.tag = tag;
        this.predicate = predicate;
    }

    /** 술어 값(컴포넌트 minecraft:lock 도 같은 꼴) → 잠금. 묶음이 아니거나 읽지 못하는 술어면 null(NO_LOCK). */
    public static LockCode of(Object value) {
        if (!(value instanceof NbtCompound c)) return null;
        try {
            NbtCompound own = c.copy();
            return new LockCode(own, ItemPredicates.parse(own, RegistryView.SERVER));
        } catch (RuntimeException badPredicate) {
            return null;
        }
    }

    /** fromTag: 블록 엔티티 저장 꼴의 lock. */
    public static LockCode fromTag(NbtCompound blockEntity) { return of(blockEntity.tags().get(KEY)); }

    /** addToTag. */
    public static void addToTag(LockCode lock, NbtCompound blockEntity) { if (lock != null) blockEntity.putCompound(KEY, lock.tag.copy()); }

    /** 이 이름(글자 그대로)을 단 아이템만 여는 잠금. null·빈 글이면 null. */
    public static LockCode named(String name) {
        if (name == null || name.isEmpty()) return null;
        NbtCompound components = new NbtCompound();
        components.putString(CUSTOM_NAME, JsonTextSerializer.json().serialize(Text.text(name)));
        NbtCompound t = new NbtCompound();
        t.putCompound("components", components);
        return of(t);
    }

    /** 이름으로 잠갔으면 그 이름의 글자, 다른 조건이면 빈 글(Paper Lockable.getLock). */
    public String keyName() {
        if (!(tag.tags().get("components") instanceof NbtCompound c)) return "";
        for (Map.Entry<String, Object> e : c.tags().entrySet()) {
            if (!CUSTOM_NAME.equals(e.getKey()) && !"custom_name".equals(e.getKey()) || !(e.getValue() instanceof String json)) continue;
            try {
                return FlatText.parse(json).getString();
            } catch (RuntimeException badName) {
                return "";
            }
        }
        return "";
    }

    public NbtCompound toTag() { return tag.copy(); }

    /** unlocksWith: 잠기지 않았거나(null) 든 아이템이 술어에 맞는가. */
    public static boolean unlocksWith(LockCode lock, ItemStack held) { return lock == null || lock.predicate.test(ItemView.of(held)); }

    @Override public String toString() { return "LockCode" + Snbt.write(tag); }
}
