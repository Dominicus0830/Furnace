package org.domi.furnace.compat.nms;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.io.InputStream;
import net.minecraft.ChatFormatting;
import net.minecraft.util.StringRepresentable;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;

/** 도미니코의 12-22 시작 로그: Java 26 에서 NMS 심볼 판정이 전부 틀리던 것과 Paper 정적 값 경고. */
class NmsNewJavaStartupTest {

    @Test
    void asmReadsNewJavaClassFiles() throws IOException {
        byte[] bytes;
        try (InputStream in = Object.class.getResourceAsStream("Object.class")) {
            bytes = in.readAllBytes();
        }
        for (int major : new int[] {69, 70}) {   // Java 25, 26
            bytes[7] = (byte) major;
            assertDoesNotThrow(() -> new ClassReader(bytes), "class file major " + major);
        }
    }

    @Test
    void unfrozenRegistryAccessFreezes() {
        net.minecraft.core.RegistryAccess open = new net.minecraft.core.RegistryAccess() {
            @Override
            public <E> java.util.Optional<net.minecraft.core.Registry<E>> registry(net.minecraft.resources.ResourceKey<? extends net.minecraft.core.Registry<? extends E>> key) {
                return java.util.Optional.empty();
            }

            @Override
            public java.util.stream.Stream<net.minecraft.core.RegistryAccess.RegistryEntry<?>> registries() {
                return java.util.stream.Stream.empty();
            }
        };
        net.minecraft.core.RegistryAccess.Frozen frozen = open.freeze();
        assertEquals(0, frozen.registries().count());
        assertSame(frozen, frozen.freeze());
    }

    @Test
    void chatFormattingIsStringRepresentable() {
        assertEquals("dark_blue", ((StringRepresentable) (Object) ChatFormatting.DARK_BLUE).getSerializedName());
    }
}
