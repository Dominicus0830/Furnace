package org.bukkit.craftbukkit.util;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import net.minecraft.nbt.ByteTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.FloatTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.nbt.ShortTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import org.domi.furnace.api.nbt.Snbt;

/**
 * NBT ↔ 설정 파일 값(Paper 1.20.1 과 같은 꼴). 묶음은 맵, 목록은 목록, 글은 글자 그대로, int 는 "5i", 나머지는 SNBT 글이다.
 * 글이 숫자처럼 생기면 되읽을 때 바닐라 SNBT 규칙으로 풀렸다가 int·double 만 글로 돌아온다(Paper 가 그렇게 한다).
 */
public class CraftNBTTagConfigSerializer {

    private static final Pattern ARRAY = Pattern.compile("^\\[.*]");
    private static final String FRACTION = "[-+]?(?:[0-9]+[.]?|[0-9]*[.][0-9]+)(?:e[-+]?[0-9]+)?";
    private static final String WHOLE = "[-+]?(?:0|[1-9][0-9]*)";
    private static final Pattern INTEGER = number(WHOLE + "i");
    private static final Pattern DOUBLE = number(FRACTION + "d");
    private static final Pattern DOUBLE_BARE = number("[-+]?(?:[0-9]+[.]|[0-9]*[.][0-9]+)(?:e[-+]?[0-9]+)?");
    private static final Pattern FLOAT = number(FRACTION + "f");
    private static final Pattern BYTE = number(WHOLE + "b");
    private static final Pattern LONG = number(WHOLE + "l");
    private static final Pattern SHORT = number(WHOLE + "s");
    private static final Pattern INT_BARE = number(WHOLE);

    private static Pattern number(String regex) { return Pattern.compile(regex, Pattern.CASE_INSENSITIVE); }

    public static Object serialize(Tag base) {
        if (base instanceof CompoundTag compound) {
            Map<String, Object> out = new HashMap<>();
            for (String key : compound.getAllKeys()) out.put(key, serialize(compound.get(key)));
            return out;
        }
        if (base instanceof ListTag list) {
            List<Object> out = new ArrayList<>();
            for (int i = 0; i < list.size(); i++) out.add(serialize(list.get(i)));
            return out;
        }
        if (base instanceof StringTag) return base.getAsString();
        return base instanceof IntTag ? base + "i" : base.toString();
    }

    @SuppressWarnings("unchecked")
    public static Tag deserialize(Object object) {
        if (object instanceof Map<?, ?> map) {
            CompoundTag out = new CompoundTag();
            for (Map.Entry<String, Object> e : ((Map<String, Object>) map).entrySet()) out.put(e.getKey(), deserialize(e.getValue()));
            return out;
        }
        if (object instanceof List<?> list) {
            ListTag out = new ListTag();
            for (Object e : list) out.add(deserialize(e));
            return out;
        }
        if (object instanceof String text) return fromText(text);
        throw new RuntimeException("Could not deserialize NBTBase");
    }

    private static Tag fromText(String text) {
        if (ARRAY.matcher(text).matches()) return array(text);
        if (INTEGER.matcher(text).matches()) return IntTag.valueOf(Integer.parseInt(text.substring(0, text.length() - 1)));
        if (DOUBLE.matcher(text).matches()) return DoubleTag.valueOf(Double.parseDouble(text.substring(0, text.length() - 1)));
        Tag scalar = scalar(text);
        if (scalar instanceof IntTag) return StringTag.valueOf(scalar.getAsString());
        if (scalar instanceof DoubleTag d) return StringTag.valueOf(String.valueOf(d.getAsDouble()));
        return scalar;
    }

    /** "[B;…]"·"[I;…]"·"[L;…]" 만 읽는다. 대괄호로 감싼 다른 글은 Paper 처럼 실패한다. */
    private static Tag array(String text) {
        Exception cause = null;
        try {
            Object v = Snbt.readValue(text, 0).value();
            if (v instanceof byte[] || v instanceof int[] || v instanceof long[]) {
                CompoundTag holder = CompoundTag.fromFurnace(new org.domi.furnace.api.nbt.NbtCompound().put("v", v));
                return holder.get("v");
            }
        } catch (RuntimeException e) {
            cause = e;
        }
        throw new RuntimeException("Could not deserialize found list ", cause);
    }

    /** 바닐라 TagParser 가 따옴표 없는 낱말을 푸는 규칙. */
    private static Tag scalar(String text) {
        String body = text.isEmpty() ? text : text.substring(0, text.length() - 1);
        try {
            if (FLOAT.matcher(text).matches()) return FloatTag.valueOf(Float.parseFloat(body));
            if (BYTE.matcher(text).matches()) return ByteTag.valueOf(Byte.parseByte(body));
            if (LONG.matcher(text).matches()) return LongTag.valueOf(Long.parseLong(body));
            if (SHORT.matcher(text).matches()) return ShortTag.valueOf(Short.parseShort(body));
            if (INT_BARE.matcher(text).matches()) return IntTag.valueOf(Integer.parseInt(text));
            if (DOUBLE.matcher(text).matches()) return DoubleTag.valueOf(Double.parseDouble(body));
            if (DOUBLE_BARE.matcher(text).matches()) return DoubleTag.valueOf(Double.parseDouble(text));
            if ("true".equalsIgnoreCase(text)) return ByteTag.ONE;
            if ("false".equalsIgnoreCase(text)) return ByteTag.ZERO;
        } catch (NumberFormatException tooBig) {
            // 범위를 넘는 수는 글이다
        }
        return StringTag.valueOf(text);
    }
}
