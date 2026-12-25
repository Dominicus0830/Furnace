package org.domi.furnace.compat.nms;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class SpigotClassAliasesTest {

    @Test
    void mojangPluginsFindSpigotClassNamesByReflection() {
        String packet = "net.minecraft.network.protocol.login.ClientboundLoginFinishedPacket";
        assertEquals(packet, CraftNames.resolve("net.minecraft.network.protocol.login.PacketLoginOutSuccess", "Geyser-Spigot"));
        assertEquals("[L" + packet + ";", CraftNames.resolve("[Lnet.minecraft.network.protocol.login.PacketLoginOutSuccess;", "Geyser-Spigot"));
        assertEquals(packet, CraftNames.resolve(packet, "Geyser-Spigot"));
        // 이미 있는 Mojang 이름은 같은 Spigot 이름이 있어도 그대로
        assertEquals("net.minecraft.world.Container", CraftNames.resolve("net.minecraft.world.Container", "x"));
        assertEquals("net.minecraft.server.PacketLoginOutSuccess", CraftNames.resolve("net.minecraft.server.PacketLoginOutSuccess", "x"));
    }
}
