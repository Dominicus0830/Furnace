package org.domi.furnace.compat.shimgen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Handle;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

/** 거울 바로 읽기 금지 검사(설계 shell-refs-and-field-redirect-2026-11-27 4.2-5, 검토 9): 껍데기 jar·호환 코드가 리다이렉트 거울을 GETFIELD·PUTFIELD·핸들로 만지면 잡는다. */
class RedirectFieldChecksTest {

    static final List<RedirectFieldChecks.Redirect> REDIRECTS = List.of(new RedirectFieldChecks.Redirect("net/minecraft/zz/Thing", "hurt", "I"));

    /** 메서드 run 하나에 명령 하나를 넣은 클래스. */
    static byte[] cls(String name, String superName, java.util.function.Consumer<MethodVisitor> body, String method) {
        ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        cw.visit(Opcodes.V21, Opcodes.ACC_PUBLIC, name, null, superName, null);
        MethodVisitor mv = cw.visitMethod(Opcodes.ACC_PUBLIC, method, method.equals("<init>") ? "()V" : "()V", null, null);
        mv.visitCode();
        body.accept(mv);
        mv.visitInsn(Opcodes.RETURN);
        mv.visitMaxs(0, 0);
        mv.visitEnd();
        cw.visitEnd();
        return cw.toByteArray();
    }

    static void get(MethodVisitor mv, String owner) {
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitFieldInsn(Opcodes.GETFIELD, owner, "hurt", "I");
        mv.visitInsn(Opcodes.POP);
    }

    static Map<String, String> supers = Map.of(
            "net/minecraft/zz/Thing", "java/lang/Object",
            "net/minecraft/zz/Sub", "net/minecraft/zz/Thing",
            "net/minecraft/zz/Other", "java/lang/Object");

    static List<String> check(Map<String, byte[]> classes) { return RedirectFieldChecks.check(classes, supers::get, REDIRECTS); }

    @Test
    void readsThroughTheDeclaringClassOrASubclassAreCaught() {
        Map<String, byte[]> c = new HashMap<>();
        c.put("a/Fill", cls("a/Fill", "java/lang/Object", mv -> get(mv, "net/minecraft/zz/Sub"), "run"));
        c.put("a/Direct", cls("a/Direct", "java/lang/Object", mv -> get(mv, "net/minecraft/zz/Thing"), "run"));
        List<String> p = check(c);
        assertEquals(2, p.size(), p::toString);
        assertTrue(p.get(0).startsWith("a/Direct.run()V: reads the mirror of redirected field net/minecraft/zz/Thing#hurt"), p.get(0));
    }

    @Test
    void unrelatedOwnersStaticsAndTheMirrorDefaultAreAllowed() {
        Map<String, byte[]> c = new HashMap<>();
        c.put("a/Other", cls("a/Other", "java/lang/Object", mv -> get(mv, "net/minecraft/zz/Other"), "run"));
        c.put("a/Static", cls("a/Static", "java/lang/Object", mv -> {
            mv.visitFieldInsn(Opcodes.GETSTATIC, "net/minecraft/zz/Thing", "hurt", "I");
            mv.visitInsn(Opcodes.POP);
        }, "run"));
        // final 거울의 기본값 넣기(생성기가 내는 초기화 블록) — 선언 클래스 생성자의 PUTFIELD
        c.put("net/minecraft/zz/Thing", cls("net/minecraft/zz/Thing", "java/lang/Object", mv -> {
            mv.visitVarInsn(Opcodes.ALOAD, 0);
            mv.visitInsn(Opcodes.ICONST_0);
            mv.visitFieldInsn(Opcodes.PUTFIELD, "net/minecraft/zz/Thing", "hurt", "I");
        }, "<init>"));
        assertEquals(List.of(), check(c));
    }

    @Test
    void unknownSupersAndHandlesAreCaught() {
        Map<String, byte[]> c = new HashMap<>();
        c.put("a/Unknown", cls("a/Unknown", "java/lang/Object", mv -> get(mv, "net/minecraft/zz/Gone"), "run"));
        c.put("a/Handle", cls("a/Handle", "java/lang/Object", mv -> {
            mv.visitLdcInsn(new Handle(Opcodes.H_PUTFIELD, "net/minecraft/zz/Sub", "hurt", "I", false));
            mv.visitInsn(Opcodes.POP);
        }, "run"));
        c.put("a/Put", cls("a/Put", "java/lang/Object", mv -> {
            mv.visitVarInsn(Opcodes.ALOAD, 0);
            mv.visitInsn(Opcodes.ICONST_1);
            mv.visitFieldInsn(Opcodes.PUTFIELD, "net/minecraft/zz/Thing", "hurt", "I");
        }, "<init>"));
        List<String> p = check(c);
        assertEquals(3, p.size(), p::toString);
        assertTrue(p.get(0).contains("a field handle names the mirror"), p.get(0));
        assertTrue(p.get(1).startsWith("a/Put.<init>()V: writes"), "생성자라도 선언 클래스가 아니면 잡는다: " + p.get(1));
        assertTrue(p.get(2).startsWith("a/Unknown.run()V: reads"), "모르는 상위를 지나면 닿는다고 본다: " + p.get(2));
    }
}
