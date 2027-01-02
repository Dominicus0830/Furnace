// 바닐라 VersionCommand — 서버가 따르는 마인크래프트 판의 값을 보여 준다(전용 서버는 권한 2).
package org.domi.furnace.server.command.builtin;

import static org.domi.furnace.server.command.Commands.literal;

import java.time.OffsetDateTime;
import java.util.Date;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.command.CommandSource;
import org.domi.furnace.server.command.brigadier.CommandDispatcher;

@VanillaPort("net.minecraft.server.commands.VersionCommand")
public final class VersionCommand {
    private VersionCommand() {}

    public static void register(CommandDispatcher<CommandSource> d) {
        d.register(literal("version").requires(CommandSource.needs(2)).executes(c -> {
            CommandSource s = c.getSource();
            s.sendSystemMessage(Text.translatable("commands.version.header"));
            s.sendSystemMessage(line("id", GameVersion.MINECRAFT));
            s.sendSystemMessage(line("name", GameVersion.MINECRAFT));
            s.sendSystemMessage(line("data", GameVersion.DATA_VERSION));
            s.sendSystemMessage(line("series", "main"));
            s.sendSystemMessage(Text.translatable("commands.version.protocol", GameVersion.PROTOCOL, "0x" + Integer.toHexString(GameVersion.PROTOCOL)));
            // 바닐라는 Date 를 그대로 글로 바꾼다(서버 시간대)
            s.sendSystemMessage(line("build_time", Text.text(Date.from(OffsetDateTime.parse(GameVersion.BUILD_TIME).toInstant()).toString())));
            s.sendSystemMessage(line("pack.resource", GameVersion.PACK_FORMAT_RESOURCE));
            s.sendSystemMessage(line("pack.data", GameVersion.PACK_FORMAT_DATA));
            s.sendSystemMessage(Text.translatable("commands.version.stable.yes"));
            return 1;
        }));
    }

    private static Text line(String key, Object value) {
        return Text.translatable("commands.version." + key, value);
    }
}
