package org.domi.furnace.compat.shimgen.o3;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStream;
import java.net.URL;
import java.net.URLClassLoader;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.zip.ZipFile;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.Handle;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;

/** 종류별 CraftBukkit BlockData 클래스(Paper 몸통)가 서버가 주는 BlockData 와 같은 답을 하는지({@link ShimBlockDataKindsProbe}). */
@Tag("full-shells")
class CraftBlockDataKindsShellTest {

    /** Paper CraftBlockData 정적 초기화의 register(블록 클래스, 만들기) 짝: NMS 블록 클래스 → CraftBukkit 클래스. */
    private static Map<String, String> registered() throws Exception {
        Map<String, String> out = new TreeMap<>();
        try (ZipFile z = new ZipFile(System.getProperty("furnace.fullShells.paperJar"));
             InputStream in = z.getInputStream(z.getEntry("org/bukkit/craftbukkit/block/data/CraftBlockData.class"))) {
            new ClassReader(in.readAllBytes()).accept(new ClassVisitor(Opcodes.ASM9) {
                @Override
                public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
                    if (!name.equals("<clinit>")) return null;
                    return new MethodVisitor(Opcodes.ASM9) {
                        private String block;

                        @Override
                        public void visitLdcInsn(Object value) { if (value instanceof Type t) block = t.getClassName(); }

                        @Override
                        public void visitInvokeDynamicInsn(String n, String d, Handle bsm, Object... args) {
                            if (block != null && args.length > 1 && args[1] instanceof Handle h) out.put(block, h.getOwner().replace('/', '.'));
                            block = null;
                        }
                    };
                }
            }, 0);
        }
        return out;
    }

    @Test
    void kindClassesAnswerLikeTheServerData() throws Exception {
        Map<String, String> kinds = registered();
        assertTrue(kinds.size() > 100, "registered kinds: " + kinds.size());
        ClassLoader old = Thread.currentThread().getContextClassLoader();
        try (URLClassLoader shim = new URLClassLoader("shim", ShimLoaderUrls.urls().toArray(URL[]::new), ClassLoader.getPlatformClassLoader())) {
            Class<?> p = Class.forName(ShimBlockDataKindsProbe.class.getName(), true, shim);
            assertTrue(p.getClassLoader() == shim, "probe must come from the isolated loader");
            Thread.currentThread().setContextClassLoader(shim);
            assertEquals(List.of(), p.getMethod("run", Map.class).invoke(null, kinds));
        } finally {
            Thread.currentThread().setContextClassLoader(old);
        }
    }
}
