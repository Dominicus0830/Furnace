package org.domi.furnace.compat.command;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** 진짜 Brigadier 1.3.10 CommandNode 와 같은 필드 이름에 Paper 의 removeCommand 가 더해지는가. */
class BrigadierPatchTest {

    /** 이름으로 자식을 담는 필드 셋만 흉내 낸 것. */
    public static class Node {
        private final Map<String, String> children = new HashMap<>(Map.of("a", "1", "b", "2"));
        private final Map<String, String> literals = new HashMap<>(Map.of("a", "1"));
        private final Map<String, String> arguments = new HashMap<>(Map.of("b", "2"));

        private final java.util.function.Predicate<String> requirement = s -> false;

        public boolean canUse(String s) { return requirement.test(s); }

        public Set<String> names() {
            Set<String> all = new java.util.TreeSet<>(children.keySet());
            literals.keySet().forEach(k -> all.add("literal:" + k));
            arguments.keySet().forEach(k -> all.add("argument:" + k));
            return all;
        }
    }

    @Test
    void addsRemoveCommand() throws Exception {
        byte[] original;
        try (InputStream in = Node.class.getResourceAsStream("BrigadierPatchTest$Node.class")) {
            original = in.readAllBytes();
        }
        byte[] patched = new BrigadierPatch().apply(original);
        Class<?> node = new ClassLoader(getClass().getClassLoader()) {
            Class<?> define() { return defineClass(Node.class.getName(), patched, 0, patched.length); }
        }.define();
        Object instance = node.getConstructor().newInstance();
        node.getMethod("removeCommand", String.class).invoke(instance, "a");
        assertEquals("com.mojang.brigadier.tree.LiteralCommandNode", node.getField("clientNode").getType().getName(), "Paper 의 clientNode 필드");
        java.util.function.Predicate<String> all = s -> true;
        node.getField("requirement").set(instance, all);
        assertEquals(true, node.getMethod("canUse", String.class).invoke(instance, "x"), "Paper 처럼 requirement 를 바꿀 수 있다");
        assertEquals(Set.of("b", "argument:b"), node.getMethod("names").invoke(instance));
        assertEquals(patched.length, new BrigadierPatch().apply(patched).length, "이미 있으면 다시 넣지 않는다");
    }
}
