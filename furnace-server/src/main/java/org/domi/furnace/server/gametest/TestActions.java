// 시험 인스턴스 블록 화면의 실행·내보내기 단추(바닐라 TestInstanceBlockEntity.runTest·exportTest).
package org.domi.furnace.server.gametest;

import java.util.List;
import java.util.function.Consumer;
import org.domi.furnace.api.text.NamedTextColor;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.server.ServerCore;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.entity.TestInstanceBlockEntity;
import org.domi.furnace.server.command.CommandSource;
import org.domi.furnace.server.world.RegionLevel;

@VanillaPort("net.minecraft.world.level.block.entity.TestInstanceBlockEntity")
public final class TestActions {

    private TestActions() {}

    public static void run(ServerCore server, TestInstanceBlockEntity be, RegionLevel level, Consumer<Text> feedback) {
        Pos p = be.pos();
        TestDefinitions.Instance test = be.definition();
        if (test == null) {
            feedback.accept(Text.translatable("test_instance_block.error.no_test", p.x(), p.y(), p.z()).color(NamedTextColor.RED));
            return;
        }
        be.placeStructure(level).thenCompose(ok -> be.onSelf(level, l -> {
            if (!ok) {
                feedback.accept(Text.translatable("test_instance_block.error.no_test_structure", p.x(), p.y(), p.z()).color(NamedTextColor.RED));
                return;
            }
            GameTestRunner.stopCurrent();
            FailedTests.forget();
            feedback.accept(Text.translatable("test_instance_block.starting", test.id()));
            GameTestInfo info = new GameTestInfo(test, be.data().rotation(), l.world(), GameTestInfo.Retry.NONE);
            info.testBlockPos(p);
            GameTestRunner.of(server, l.world(), List.of(info), null).startAndReport(CommandSource.console(server).withLevel(l.world()));
        }));
    }

    /**
     * 바닐라는 개발 트리(Minecraft.Server/src/test/convertables/data)에 SNBT 를 쓴다. 배포 서버에는 그 트리가 없으므로 저장만 하고 SNBT 내보내기는
     * 실패로 알린다.
     */
    public static void export(TestInstanceBlockEntity be, RegionLevel level, Consumer<Text> feedback) {
        String name = be.saveTest(level, feedback);
        if (name != null) feedback.accept(Text.text("Failed to export " + name).color(NamedTextColor.RED));
    }
}
