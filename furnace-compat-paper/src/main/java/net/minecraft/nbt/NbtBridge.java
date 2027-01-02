package net.minecraft.nbt;

import java.util.HashMap;
import java.util.Map;
import org.domi.furnace.api.nbt.NbtCompound;
import org.domi.furnace.api.nbt.NbtList;

/** 호환 모듈 전용: NMS 태그 shim ↔ Furnace 공개 NBT 값(깊은 사본). 수·문자열은 박싱 값, 배열은 사본, 리스트·묶음은 새 객체. */
public final class NbtBridge {

    private NbtBridge() {}

    public static Object toFurnace(Tag t) {
        return switch (t) {
            case ByteTag b -> b.byteValue();
            case ShortTag s -> s.shortValue();
            case IntTag i -> i.intValue();
            case LongTag l -> l.longValue();
            case FloatTag f -> f.floatValue();
            case DoubleTag d -> d.doubleValue();
            case StringTag s -> s.value();
            case ByteArrayTag a -> a.getAsByteArray().clone();
            case IntArrayTag a -> a.getAsIntArray().clone();
            case LongArrayTag a -> a.getAsLongArray().clone();
            case ListTag l -> {
                NbtList out = new NbtList();
                // Furnace 리스트는 한 종류만 담는다. 섞인 리스트는 이진 꼴처럼 감싼 묶음 리스트가 된다
                byte type = l.identifyRawElementType();
                for (Tag e : l) out.add(toFurnace(ListTag.wrapIfNeeded(type, e)));
                yield out;
            }
            case CompoundTag c -> {
                NbtCompound out = new NbtCompound();
                for (String k : c.keySet()) out.put(k, toFurnace(c.get(k)));
                yield out;
            }
            default -> throw new IllegalArgumentException("tag that cannot be converted to a Furnace NBT value: " + t.getClass().getName());
        };
    }

    public static Tag fromFurnace(Object v) {
        return switch (v) {
            case Byte b -> ByteTag.valueOf(b);
            case Short s -> ShortTag.valueOf(s);
            case Integer i -> IntTag.valueOf(i);
            case Long l -> LongTag.valueOf(l);
            case Float f -> FloatTag.valueOf(f);
            case Double d -> DoubleTag.valueOf(d);
            case String s -> StringTag.valueOf(s);
            case byte[] a -> new ByteArrayTag(a.clone());
            case int[] a -> new IntArrayTag(a.clone());
            case long[] a -> new LongArrayTag(a.clone());
            case NbtList l -> {
                ListTag out = new ListTag();
                for (Object e : l.values()) out.addAndUnwrap(fromFurnace(e));
                yield out;
            }
            case NbtCompound c -> {
                Map<String, Tag> m = new HashMap<>();
                for (String k : c.keys()) m.put(k, fromFurnace(c.get(k)));
                yield new CompoundTag(m);
            }
            default -> throw new IllegalArgumentException("not an NBT value: " + v.getClass().getName());
        };
    }
}
