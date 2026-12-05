package org.domi.furnace.compat.shimgen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Label;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

/** 짝 카드: isClientSide 가 참일 때만 도는 분기는 바닐라 요약에서 빠진다(서버는 비워 두는 게 맞다). */
class LinkG4CardsClientBranchTest {

    /** void m() { if (level.isClientSide) { client(); } else { server(); } } 와 같은 꼴. */
    private static byte[] cls() {
        ClassWriter cw = new ClassWriter(0);
        cw.visit(Opcodes.V21, Opcodes.ACC_PUBLIC, "net/minecraft/zz/E", null, "java/lang/Object", null);
        MethodVisitor mv = cw.visitMethod(Opcodes.ACC_PUBLIC, "m", "()V", null, null);
        mv.visitCode();
        Label server = new Label(), end = new Label();
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitFieldInsn(Opcodes.GETFIELD, "net/minecraft/world/level/Level", "isClientSide", "Z");
        mv.visitJumpInsn(Opcodes.IFEQ, server);
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitMethodInsn(Opcodes.INVOKEVIRTUAL, "net/minecraft/zz/E", "client", "()V", false);
        mv.visitJumpInsn(Opcodes.GOTO, end);
        mv.visitLabel(server);
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitMethodInsn(Opcodes.INVOKEVIRTUAL, "net/minecraft/zz/E", "server", "()V", false);
        mv.visitLabel(end);
        mv.visitInsn(Opcodes.RETURN);
        mv.visitMaxs(1, 1);
        mv.visitEnd();
        cw.visitEnd();
        return cw.toByteArray();
    }

    @Test
    void clientOnlyBranchIsDropped() {
        LinkG4Cards.Detail d = LinkG4Cards.details(cls()).get("m()V");
        assertTrue(d.calls.contains("E.server"));
        assertFalse(d.calls.contains("E.client"), "클라이언트 분기는 뺀다");
        assertFalse(d.fieldReads.contains("Level.isClientSide"));
        assertEquals(0, d.branches);
    }

    @Test
    void clientOnlyFieldsAreRecognised() {
        assertTrue(LinkG4Cards.clientOnlyField("Slime.squish"));
        assertTrue(LinkG4Cards.clientOnlyField("Vec3.x"));
        assertTrue(LinkG4Cards.clientOnlyField("Slime.oSquish"));
        assertFalse(LinkG4Cards.clientOnlyField("Goat.lowerHeadTick"));
    }
}
