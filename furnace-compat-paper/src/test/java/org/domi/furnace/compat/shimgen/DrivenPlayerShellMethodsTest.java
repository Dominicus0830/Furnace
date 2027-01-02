package org.domi.furnace.compat.shimgen;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.File;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

/**
 * 메서드 표({@code driven-player-1.21.10.tsv})가 실행 때 보이는 껍데기의 재정의 가능한 메서드를 빠뜨리지 않는가. 서명표 캐시가 있어야 해서
 * {@code fullShellsTest} 가 돈다.
 */
@Tag("full-shells")
class DrivenPlayerShellMethodsTest {

    private static final String[] CHAIN = {"net/minecraft/server/level/ServerPlayer", "net/minecraft/world/entity/player/Player",
            "net/minecraft/world/entity/LivingEntity", "net/minecraft/world/entity/Entity"};

    /** 껍데기에서만 재정의할 수 있는 것: Paper 는 {@code final}(앞 셋)이거나 그 서술자가 없다 — Paper 로 컴파일한 플러그인은 재정의하지 않는다. */
    private static final Set<String> SHELL_ONLY = Set.of("getBoundingBox()Lnet/minecraft/world/phys/AABB;", "getMaxHealth()F",
            "getDimensions(Lnet/minecraft/world/entity/Pose;)Lnet/minecraft/world/entity/EntityDimensions;",
            "getBukkitEntity()Lorg/bukkit/craftbukkit/entity/CraftLivingEntity;");

    @Test
    void tableMatchesTheShellMethods() throws Exception {
        List<URL> urls = new ArrayList<>();
        for (String p : System.getProperty("furnace.fullShells.classpath").split(File.pathSeparator)) if (!p.isBlank()) urls.add(Path.of(p).toUri().toURL());
        Set<String> shell = new LinkedHashSet<>();
        try (URLClassLoader cl = new URLClassLoader(urls.toArray(URL[]::new), ClassLoader.getPlatformClassLoader())) {
            for (String c : CHAIN) {
                try (var in = cl.getResourceAsStream(c + ".class")) {
                    new ClassReader(in).accept(new ClassVisitor(Opcodes.ASM9) {
                        @Override
                        public MethodVisitor visitMethod(int access, String name, String desc, String signature, String[] exceptions) {
                            // furnace… 는 shim 이 더한 도우미(Paper 에 없다)
                            if ((access & (Opcodes.ACC_STATIC | Opcodes.ACC_PRIVATE | Opcodes.ACC_SYNTHETIC | Opcodes.ACC_FINAL)) == 0
                                    && !name.startsWith("<") && !name.startsWith("furnace")) {
                                shell.add(((access & (Opcodes.ACC_PUBLIC | Opcodes.ACC_PROTECTED)) == 0 ? hash(name) : name) + desc);
                            }
                            return null;
                        }
                    }, ClassReader.SKIP_CODE);
                }
            }
        }
        Set<String> table = new LinkedHashSet<>();
        try (var in = DrivenPlayerShellMethodsTest.class.getResourceAsStream("/furnace-compat-nms/driven-player-1.21.10.tsv")) {
            new String(in.readAllBytes(), StandardCharsets.UTF_8).lines().filter(l -> !l.startsWith("#") && !l.isBlank())
                    .forEach(l -> table.add(l.split("\t")[1]));
        }
        Set<String> missing = new TreeSet<>(shell);
        missing.removeAll(table);
        Set<String> gone = new TreeSet<>(table);
        gone.removeAll(shell);
        // shim 은 Entity#getBukkitSender 를 CommandSource 의 default 로 준다(클래스에는 없지만 플러그인 하위 클래스는 재정의할 수 있다 — 표에 남긴다)
        gone.remove("getBukkitSender(Lnet/minecraft/commands/CommandSourceStack;)Lorg/bukkit/command/CommandSender;");
        assertEquals(new TreeSet<>(SHELL_ONLY) + " []", missing + " " + gone, "methods only in the shells / only in the table");
    }

    private static String hash(String name) {
        try {
            return "#" + HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(name.getBytes(StandardCharsets.UTF_8)), 0, 5);
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new AssertionError(e);
        }
    }
}
