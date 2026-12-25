// 용기를 여는 열쇠 조건(바닐라 LockCode, 1.21.2 부터 아이템 술어). 잠기지 않음(NO_LOCK)은 null 로 둔다.
// 저장 꼴은 소문자 "lock" 칸의 ItemPredicate 묶음이고, 컴포넌트 minecraft:lock 의 정규 값도 같은 모양이다.
package org.domi.furnace.server.item;

import com.google.gson.JsonPrimitive;
import java.util.Map;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.net.io.nbt.NbtCompound;

@VanillaPort("net.minecraft.world.LockCode")
public final class LockCode {

    public static final String TAG_LOCK = "lock";

    private final Map<String, Object> predicate;
    private final ItemPredicates.Test test;

    private LockCode(Map<String, Object> predicate) {
        this.predicate = predicate;
        this.test = ItemPredicates.parse(predicate, RegistryView.SERVER);
    }

    /** 술어 값(정규 값·JSON 꼴·NBT 꼴) → 열쇠 조건. 없거나 빈 술어면 null(잠기지 않음), 잘못된 술어면 예외. */
    public static LockCode of(Object predicate) {
        if (predicate == null) return null;
        Map<String, Object> m = Val.map(ItemPredicates.CODEC.normalize(predicate));
        return m.isEmpty() ? null : new LockCode(m);
    }

    /** 이름이 이 글자인 아이템만 여는 조건(custom_name 이 꾸밈 없는 그 글자 — 모루로 지은 이름과 같다). */
    public static LockCode named(String text) { return ofName(new JsonPrimitive(text).toString()); }

    /** custom_name 이 이 JSON 글과 같은 아이템만 여는 조건. */
    public static LockCode ofName(String nameJson) {
        return of(Map.of("components", Map.of("minecraft:custom_name", nameJson)));
    }

    /** fromTag: 없거나 읽지 못하면 잠기지 않음. */
    public static LockCode load(NbtCompound tag) {
        if (!(tag.tags().get(TAG_LOCK) instanceof NbtCompound c)) return null;
        try {
            return of(c);
        } catch (CodecException bad) {
            return null;
        }
    }

    /** addToTag: 잠기지 않았으면 쓰지 않는다. */
    public static void save(NbtCompound tag, LockCode lock) {
        if (lock != null) tag.put(TAG_LOCK, ItemPredicates.CODEC.toNbt(lock.predicate));
    }

    /** unlocksWith: 잠기지 않았으면 늘 열린다. 빈 손도 조건으로 시험한다. */
    public static boolean unlocks(LockCode lock, ItemStack held) {
        return lock == null || lock.test.test(ItemView.of(held));
    }

    /** 컴포넌트 minecraft:lock 의 정규 값. */
    public Object predicate() { return predicate; }

    /** 조건에 적힌 아이템 이름의 글자(이름 조건이 없으면 null) — 플러그인에게 보이는 열쇠 이름. */
    public String keyName() { return keyName(predicate); }

    /** 술어 정규 값에 적힌 아이템 이름의 글자(이름 조건이 없으면 null). */
    public static String keyName(Object predicate) {
        String json = keyNameJson(predicate);
        return json == null ? null : FlatText.parse(json).getString();
    }

    /** 술어 정규 값에 적힌 아이템 이름(JSON, 이름 조건이 없으면 null). */
    public static String keyNameJson(Object predicate) {
        Object components = Val.map(predicate).get("components");
        return components != null && Val.map(components).get("minecraft:custom_name") instanceof String s ? s : null;
    }

    @Override
    public boolean equals(Object o) { return o instanceof LockCode l && Val.same(predicate, l.predicate); }

    @Override
    public int hashCode() { return Val.hash(predicate); }

    @Override
    public String toString() { return "LockCode" + predicate; }
}
