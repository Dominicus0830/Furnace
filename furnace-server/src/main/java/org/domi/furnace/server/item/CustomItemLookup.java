// 사용자 아이템 키(공개 API CustomItems·CustomBlocks 의 아이템)를 아이템 인자(/give·/item …)가 찾는 서버 입구. 플러그인 층이 끼우고, 꺼낼 아이템이 없으면 null 이라
// 바닐라 레지스트리만 본다.
package org.domi.furnace.server.item;

import java.util.Collection;
import org.domi.furnace.server.data.ResourceId;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.net.io.nbt.NbtCompound;

public final class CustomItemLookup {

    /** 아무 스레드. */
    public interface Handler {
        /** 키의 아이템 하나(키를 단 것), 없으면 null. */
        ItemStack lookup(String key);

        /** 명령 제안에 넣을 키. */
        Collection<ResourceId> keys();
    }

    private static final String CUSTOM_DATA = "minecraft:custom_data", VALUES = "PublicBukkitValues",
            KEY = org.domi.furnace.api.item.ItemBehaviors.CUSTOM_ITEM_KEY;

    private static volatile Handler handler;

    private CustomItemLookup() {}

    /** 꺼낼 아이템이 없으면 null. */
    public static Handler get() { return handler; }

    public static void install(Handler h) { handler = h; }

    /** 지금 끼운 것이 h 일 때만 뺀다(다른 서버 인스턴스가 끼운 것은 그대로). */
    public static void uninstall(Handler h) { if (handler == h) handler = null; }

    /** 등록된 키의 아이템 하나, 없으면 null. */
    public static ItemStack find(String key) {
        Handler h = handler;
        return h == null ? null : h.lookup(key);
    }

    /** 스택의 사용자 아이템 키(custom_data.PublicBukkitValues 의 furnace:custom_item), 없으면 null. API 스택으로 바꾸지 않고 서버 값에서 바로 읽는다. */
    public static String keyOf(ItemStack s) {
        return s.patch().isEmpty() ? null : keyIn(s.patch().entries().get(CUSTOM_DATA));
    }

    private static String keyIn(Object customData) {
        return customData instanceof NbtCompound root && root.tags().get(VALUES) instanceof NbtCompound v && v.tags().get(KEY) instanceof String k ? k : null;
    }

    /** custom_data 값(없으면 null)에 키를 단 사본. 이미 그 키면 그대로. */
    public static Object withKey(Object customData, String key) {
        if (key.equals(keyIn(customData))) return customData;
        NbtCompound root = customData instanceof NbtCompound c ? c.copy() : new NbtCompound();
        NbtCompound values = root.tags().get(VALUES) instanceof NbtCompound v ? v.copy() : new NbtCompound();
        values.put(KEY, key);
        root.put(VALUES, values);
        return root;
    }
}
