package org.domi.furnace.compat.nms;

import com.destroystokyo.paper.antixray.ChunkPacketBlockController;
import io.papermc.paper.configuration.WorldConfiguration;
import io.papermc.paper.configuration.type.EngineMode;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.chunk.LevelChunk;
import org.domi.furnace.api.world.World;
import org.domi.furnace.api.world.WorldSettings;

/**
 * 플러그인이 Paper 이름으로 읽는 엑스레이 막기 값(voxy 는 설정을, Axiom 은 조절기의 shouldModify 를 본다). 가리는 일은 서버가 한다.
 * furnace.yml 의 anti-xray 묶음에서 월드를 처음 물을 때 한 번 읽는다 — Paper 처럼 도는 중에 바뀌지 않는다.
 */
public final class AntiXrayView {

    private AntiXrayView() {}

    public static void fill(WorldConfiguration.Anticheat.AntiXray out, World world) {
        WorldSettings s = world.settings();
        if (s == null) return;   // 서버 없이 만든 월드(시험)
        out.enabled = s.getBoolean("anti-xray.enabled");
        out.engineMode = EngineMode.valueOf(s.getInt("anti-xray.engine-mode"));
        out.maxBlockHeight = s.getInt("anti-xray.max-block-height");
        out.updateRadius = s.getInt("anti-xray.update-radius");
        out.lavaObscures = s.getBoolean("anti-xray.lava-obscures");
        out.usePermission = s.getBoolean("anti-xray.use-permission");
        out.hiddenBlocks = blocks(s.get("anti-xray.hidden-blocks"));
        out.replacementBlocks = blocks(s.get("anti-xray.replacement-blocks"));
    }

    /** 설정의 블록 이름을 Paper 1.21.1 의 타입(List&lt;Block&gt;)으로. 모르는 이름은 건너뛴다. */
    private static List<Block> blocks(Object names) {
        List<Block> out = new ArrayList<>();
        for (Object name : (List<?>) names) {
            ResourceLocation key = ResourceLocation.tryParse((String) name);
            if (key != null) BuiltInRegistries.BLOCK.getOptional(key).ifPresent(out::add);
        }
        return List.copyOf(out);
    }

    /** 켜진 월드의 조절기. 꺼진 월드는 Paper 처럼 아무것도 안 하는 것. */
    public static ChunkPacketBlockController controller(World world) {
        WorldSettings s = world.settings();
        return s == null || !s.getBoolean("anti-xray.enabled") ? ChunkPacketBlockController.NO_OPERATION_INSTANCE : new On(s.getBoolean("anti-xray.use-permission"));
    }

    private static final class On extends ChunkPacketBlockController {
        private final boolean usePermission;

        On(boolean usePermission) { this.usePermission = usePermission; }

        @Override
        public boolean shouldModify(ServerPlayer player, LevelChunk chunk) { return !usePermission || !player.getBukkitEntity().hasPermission("paper.antixray.bypass"); }
    }
}
