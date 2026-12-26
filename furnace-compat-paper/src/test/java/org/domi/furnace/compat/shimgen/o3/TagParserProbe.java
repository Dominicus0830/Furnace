package org.domi.furnace.compat.shimgen.o3;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

/** {@link TagParserShellTest} 가 격리 로더에서 부른다: SNBT 파서의 옮긴 목록 읽기 몸통(1.20.1 은 깊이 한도가 없다). */
public final class TagParserProbe {

    private TagParserProbe() {}

    public static List<String> run() throws Exception {
        List<String> failures = new ArrayList<>();
        Class<?> parser = Class.forName("net.minecraft.nbt.TagParser");
        Method readList = parser.getDeclaredMethod("readList");
        readList.setAccessible(true);

        Object p = parser.getConstructor(com.mojang.brigadier.StringReader.class).newInstance(new com.mojang.brigadier.StringReader("[1,[2],3]"));
        try {
            readList.invoke(p);
            failures.add("섞인 종류 목록이 통과함");
        } catch (InvocationTargetException expected) {
            // 바닐라: 목록 원소 종류가 섞이면 문법 오류
        }
        p = parser.getConstructor(com.mojang.brigadier.StringReader.class).newInstance(new com.mojang.brigadier.StringReader("[1,2,3]"));
        Object tag = readList.invoke(p);
        if (!"[1,2,3]".equals(String.valueOf(tag))) failures.add("목록 = " + tag);
        return failures;
    }
}
