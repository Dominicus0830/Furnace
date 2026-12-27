package co.aikar.timings;

/**
 * Paper 서버 {@code MinecraftTimings} 중 바닐라 몸통이 부르는 것(2026-12-05): 행동·감지기 생성자가 받는 Timing. Paper 기본값은 시간 측정 꺼짐
 * ({@code timings.enabled=false})이라 받은 Timing 의 시작·멈춤은 아무 일도 하지 않는다 — Furnace 는 시간 측정 보고가 없으므로 늘 그 상태다.
 * 이 클래스는 Paper 서버 쪽이라 껍데기 세계에 없다(손 클래스).
 */
public final class MinecraftTimings {
    // Paper 의 측정 칸: 꺼진 시간 측정에서는 모두 아무 일도 하지 않는다.
    public static final Timing serverOversleep = NullTimingHandler.NULL;
    public static final Timing playerListTimer = NullTimingHandler.NULL;
    public static final Timing commandFunctionsTimer = NullTimingHandler.NULL;
    public static final Timing connectionTimer = NullTimingHandler.NULL;
    public static final Timing tickablesTimer = NullTimingHandler.NULL;
    public static final Timing minecraftSchedulerTimer = NullTimingHandler.NULL;
    public static final Timing bukkitSchedulerTimer = NullTimingHandler.NULL;
    public static final Timing bukkitSchedulerPendingTimer = NullTimingHandler.NULL;
    public static final Timing bukkitSchedulerFinishTimer = NullTimingHandler.NULL;
    public static final Timing chunkIOTickTimer = NullTimingHandler.NULL;
    public static final Timing timeUpdateTimer = NullTimingHandler.NULL;
    public static final Timing serverCommandTimer = NullTimingHandler.NULL;
    public static final Timing savePlayers = NullTimingHandler.NULL;
    public static final Timing tickEntityTimer = NullTimingHandler.NULL;
    public static final Timing tickTileEntityTimer = NullTimingHandler.NULL;
    public static final Timing packetProcessTimer = NullTimingHandler.NULL;
    public static final Timing scheduledBlocksTimer = NullTimingHandler.NULL;
    public static final Timing structureGenerationTimer = NullTimingHandler.NULL;
    public static final Timing processQueueTimer = NullTimingHandler.NULL;
    public static final Timing processTasksTimer = NullTimingHandler.NULL;
    public static final Timing playerCommandTimer = NullTimingHandler.NULL;
    public static final Timing entityActivationCheckTimer = NullTimingHandler.NULL;
    public static final Timing antiXrayUpdateTimer = NullTimingHandler.NULL;
    public static final Timing antiXrayObfuscateTimer = NullTimingHandler.NULL;
    public static final Timing distanceManagerTick = NullTimingHandler.NULL;
    public static final Timing scoreboardScoreSearch = NullTimingHandler.NULL;
    public static final Timing midTickChunkTasks = NullTimingHandler.NULL;

    private MinecraftTimings() {}

    /** Paper: {@code Timings.ofSafe("## Behavior - " + name)} — 꺼진 시간 측정에서는 재지 않는다. */
    public static Timing getBehaviorTimings(String name) { return NullTimingHandler.NULL; }

    /** Paper: {@code Timings.ofSafe("## Sensor - " + name + " (Default rate: " + rate + ")")} — 꺼진 시간 측정에서는 재지 않는다. */
    public static Timing getSensorTimings(String name, int rate) { return NullTimingHandler.NULL; }

    /** Paper: {@code Timings.ofSafe("Minecraft", "## tickTileEntity - " + type)} — 꺼진 시간 측정에서는 재지 않는다. */
    public static Timing getTileEntityTimings(net.minecraft.world.level.block.entity.BlockEntity entity) { return NullTimingHandler.NULL; }

    /** Paper: 예약 작업마다의 칸 — 꺼진 시간 측정에서는 재지 않는다(아래도 같다). */
    public static Timing getInternalTaskName(String taskName) { return NullTimingHandler.NULL; }

    public static Timing getPluginTaskTimings(org.bukkit.scheduler.BukkitTask bukkitTask, long period) { return NullTimingHandler.NULL; }

    public static Timing getEntityTimings(String entityType, String type) { return NullTimingHandler.NULL; }

    public static Timing getCancelTasksTimer() { return NullTimingHandler.NULL; }

    public static Timing getCancelTasksTimer(org.bukkit.plugin.Plugin plugin) { return NullTimingHandler.NULL; }

    public static void stopServer() {}

    public static Timing getBlockTiming(net.minecraft.world.level.block.Block block) { return NullTimingHandler.NULL; }

    public static Timing getPacketTiming(net.minecraft.network.protocol.Packet<?> packet) { return NullTimingHandler.NULL; }

    public static Timing getCommandFunctionTiming(net.minecraft.commands.CommandFunction function) { return NullTimingHandler.NULL; }
}
