// S→C test_instance_block_status: 시험 설명 글과 (QUERY 면) 구조물 크기.
package org.domi.furnace.server.gametest;

import io.netty.buffer.ByteBuf;
import org.domi.furnace.api.text.NamedTextColor;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.net.io.Types;
import org.domi.furnace.server.net.protocol.Packet;
import org.domi.furnace.server.net.protocol.PacketIds;
import org.domi.furnace.server.world.World;

@VanillaPort("net.minecraft.network.protocol.game.ClientboundTestInstanceBlockStatus")
public record TestStatusPacket(Text status, int[] size) implements Packet {

    public static final int ID = PacketIds.PLAY_CLIENTBOUND_TEST_INSTANCE_BLOCK_STATUS;

    public static TestStatusPacket of(World world, String testId, boolean withSize) {
        TestDefinitions.Instance test = testId == null ? null : TestRegistry.instance(testId).orElse(null);
        Text text = test == null ? Text.translatable("test_instance.description.no_test").color(NamedTextColor.RED) : describe(test);
        return new TestStatusPacket(text, test != null && withSize ? GameTestInfo.structureSize(world, test) : null);
    }

    /** GameTestInstance.describe: 종류 줄, (function 이면 함수 줄), 구조물·환경 줄. */
    static Text describe(TestDefinitions.Instance test) {
        boolean function = test.type().equals("minecraft:function");
        Text out = row("test_instance.description.type", Text.translatable(function ? "test_instance.type.function" : "test_instance.type.block_based"));
        if (function) out = out.append(row("test_instance.description.function", Text.text(test.function())));
        String environment = test.environment().startsWith("{") ? "[unregistered]" : test.environment();
        return out.append(row("test_instance.description.structure", Text.text(test.structure())))
                .append(row("test_instance.description.batch", Text.text(environment)));
    }

    private static Text row(String key, Text value) {
        return Text.translatable(key, value.color(NamedTextColor.BLUE)).append(Text.text("\n"));
    }

    @Override
    public int id() { return ID; }

    @Override
    public void write(ByteBuf buf) {
        buf.writeBytes(status.networkNbt());
        buf.writeBoolean(size != null);
        if (size != null) for (int v : size) Types.writeVarInt(buf, v);
    }
}
