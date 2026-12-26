package co.aikar.util;

import com.google.common.base.Function;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Paper API {@code JSONUtil}. json-simple 대신 같은 모양의 Map·List 를 만든다. */
@SuppressWarnings({"unchecked", "rawtypes"})
public final class JSONUtil {
    private JSONUtil() {}

    public static JSONPair pair(String key, Object obj) { return new JSONPair(key, obj); }

    public static JSONPair pair(long key, Object obj) { return new JSONPair(String.valueOf(key), obj); }

    public static Map<String, Object> createObject(JSONPair... data) { return appendObjectData(new LinkedHashMap(), data); }

    public static Map<String, Object> appendObjectData(Map parent, JSONPair... data) {
        for (JSONPair p : data) parent.put(p.key, p.val);
        return parent;
    }

    public static List toArray(Object... data) { return new ArrayList<>(Arrays.asList(data)); }

    public static <E> List toArrayMapper(E[] collection, Function<E, Object> mapper) { return toArrayMapper(Arrays.asList(collection), mapper); }

    public static <E> List toArrayMapper(Iterable<E> collection, Function<E, Object> mapper) {
        List out = new ArrayList();
        for (E e : collection) {
            Object o = mapper.apply(e);
            if (o != null) out.add(o);
        }
        return out;
    }

    public static <E> Map toObjectMapper(E[] collection, Function<E, JSONPair> mapper) { return toObjectMapper(Arrays.asList(collection), mapper); }

    public static <E> Map toObjectMapper(Iterable<E> collection, Function<E, JSONPair> mapper) {
        Map out = new LinkedHashMap();
        for (E e : collection) {
            JSONPair p = mapper.apply(e);
            if (p != null) out.put(p.key, p.val);
        }
        return out;
    }

    public static class JSONPair {
        final String key;
        final Object val;

        JSONPair(String key, Object val) {
            this.key = key;
            this.val = val;
        }
    }
}
