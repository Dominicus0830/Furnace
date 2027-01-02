package org.domi.furnace.compat.shimgen.o3;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * Incendo cloud(cloud-paper 의 네이티브 Brigadier 등록)가 서버 시작 때 NMS 에 닿는 길: 루트 레지스트리 → command_argument_type 레지스트리 →
 * ArgumentTypeInfos.BY_CLASS 거꾸로 찾기 → 인자 클래스 → 생성자로 인자 만들기(cloud-bukkit 2.0.1 {@code RegistryReflection}·{@code MinecraftArgumentTypes}·
 * {@code CommandBuildContextSupplier}·{@code BukkitBrigadierMapper} 의 리플렉션 단계). Paper 와 같은 답이 나와야 cloud 가 등록에 실패하지 않는다.
 * 만든 인자는 Furnace 명령 트리 인자 형으로 바뀐다(NativeArgumentTypes).
 */
@Tag("full-shells")
class CloudNativeBrigadierTest {

    private interface Body { void run(Class<?> probe) throws Exception; }

    private static void withProbe(Body body) throws Exception {
        try (URLClassLoader shim = new URLClassLoader("shim", ShimLoaderUrls.urls().toArray(URL[]::new), ClassLoader.getPlatformClassLoader())) {
            Class<?> p = Class.forName(ShimCloudProbe.class.getName(), true, shim);
            ClassLoader old = Thread.currentThread().getContextClassLoader();
            Thread.currentThread().setContextClassLoader(shim);
            try {
                p.getMethod("init").invoke(null);
                try {
                    body.run(p);
                } finally {
                    p.getMethod("close").invoke(null);
                }
            } finally {
                Thread.currentThread().setContextClassLoader(old);
            }
        }
    }

    /** 루트 레지스트리는 비어 있지 않고, 이름으로 찾은 레지스트리가 BuiltInRegistries 의 그 필드와 같은 객체다. */
    @Test
    void rootRegistryHoldsTheBuiltInRegistries() throws Exception {
        withProbe(p -> {
            String keys = (String) p.getMethod("rootKeys").invoke(null);
            for (String k : List.of("minecraft:block", "minecraft:item", "minecraft:entity_type", "minecraft:sound_event", "minecraft:command_argument_type", "minecraft:potion", "minecraft:menu")) {
                assertTrue(keys.contains(k), k + " missing from the root registry: " + keys);
            }
            assertEquals("block=true;item=true;sound_event=true;command_argument_type=true;", p.getMethod("rootIdentity").invoke(null));
        });
    }

    /** command_argument_type 은 Paper 순서(바이트코드) 그대로 54종 — 번호·이름이 바닐라 번호표와 같다. */
    @Test
    void commandArgumentTypeRegistryMatchesVanillaOrder() throws Exception {
        List<String> vanilla = Files.readAllLines(Path.of("../furnace-server/src/main/resources/registries/builtin-1.21.10.txt")).stream()
                .filter(l -> l.startsWith("minecraft:command_argument_type ")).map(l -> l.substring(l.indexOf(' ') + 1)).collect(Collectors.toList());
        assertEquals(54, vanilla.size());
        withProbe(p -> {
            String got = (String) p.getMethod("argumentTypeIds").invoke(null);
            assertEquals(vanilla.stream().map(v -> v.startsWith("brigadier:") ? v : v).collect(Collectors.joining(",")) + ",", got);
        });
    }

    /** cloud 가 쓰는 9종: 클래스를 찾고 cloud 식 생성자로 만들 수 있고 Furnace 인자 형으로 바뀐다. */
    @Test
    void cloudArgumentsAreFoundBuiltAndMapped() throws Exception {
        withProbe(p -> {
            String[][] expect = {
                {"entity", "net.minecraft.commands.arguments.EntityArgument", "ENTITY:0"},
                {"uuid", "net.minecraft.commands.arguments.UuidArgument", "UUID:0"},
                {"vec3", "net.minecraft.commands.arguments.coordinates.Vec3Argument", "VEC3:1"},
                {"vec2", "net.minecraft.commands.arguments.coordinates.Vec2Argument", "VEC2:1"},
                {"item_stack", "net.minecraft.commands.arguments.item.ItemArgument", "ITEM_STACK:0"},
                {"item_predicate", "net.minecraft.commands.arguments.item.ItemPredicateArgument", "ITEM_PREDICATE:0"},
                {"block_predicate", "net.minecraft.commands.arguments.blocks.BlockPredicateArgument", "BLOCK_PREDICATE:0"},
                {"resource_location", "net.minecraft.commands.arguments.ResourceLocationArgument", "RESOURCE_LOCATION:0"},
                {"resource_key", "net.minecraft.commands.arguments.ResourceKeyArgument", "RESOURCE_LOCATION:0"},
            };
            for (String[] e : expect) {
                assertEquals(e[1], ((Class<?>) p.getMethod("argumentClass", String.class).invoke(null, e[0])).getName(), e[0]);
                assertEquals(e[1], p.getMethod("instantiate", String.class).invoke(null, e[0]), e[0]);
                assertEquals(e[2], p.getMethod("furnaceKind", String.class).invoke(null, e[0]), e[0]);
            }
        });
    }
}
