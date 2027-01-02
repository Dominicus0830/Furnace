// 시험 인스턴스 블록 화면의 실행·내보내기 단추(바닐라 TestInstanceBlockEntity.runTest·exportTest).
package org.domi.furnace.server.gametest;

import java.io.IOException;
import java.nio.file.Path;
import org.domi.furnace.server.data.ResourceId;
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

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(TestActions.class);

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
    /** 바닐라 exportTest: 저장한 뒤 generated 의 .nbt 를 SNBT 로 옮겨 적는다. */
    public static void export(TestInstanceBlockEntity be, RegionLevel level, Consumer<Text> feedback) {
        String name = be.saveTest(level, feedback);
        if (name == null) return;
        ResourceId id = ResourceId.tryParse(name);
        Path nbt = TestInstanceBlockEntity.manager(level).pathOf(id);
        try {
            Path out = StructureSnbt.convert(nbt, id.path(), StructureSnbt.EXPORT_DIR.resolve(id.namespace()).resolve("structure"));
            log.info("Converted {} from NBT to SNBT", id.path());
            feedback.accept(Text.text("Exported " + id + " to " + out.toAbsolutePath()));
        } catch (IOException e) {
            log.error("Couldn't convert {} from NBT to SNBT at {}", id.path(), nbt, e);
            feedback.accept(Text.text("Failed to export " + nbt).color(NamedTextColor.RED));
        }
    }
}
