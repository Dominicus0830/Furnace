package co.aikar.timings;

/**
 * Paper 서버 {@code MinecraftTimings} 중 바닐라 몸통이 부르는 것(2026-12-05): 행동·감지기 생성자가 받는 Timing. Paper 기본값은 시간 측정 꺼짐
 * ({@code timings.enabled=false})이라 받은 Timing 의 시작·멈춤은 아무 일도 하지 않는다 — Furnace 는 시간 측정 보고가 없으므로 늘 그 상태다.
 * 이 클래스는 Paper 서버 쪽이라 껍데기 세계에 없다(손 클래스).
 */
public final class MinecraftTimings {
    private MinecraftTimings() {}

    /** Paper: {@code Timings.ofSafe("## Behavior - " + name)} — 꺼진 시간 측정에서는 재지 않는다. */
    public static Timing getBehaviorTimings(String name) { return NullTimingHandler.NULL; }

    /** Paper: {@code Timings.ofSafe("## Sensor - " + name + " (Default rate: " + rate + ")")} — 꺼진 시간 측정에서는 재지 않는다. */
    public static Timing getSensorTimings(String name, int rate) { return NullTimingHandler.NULL; }

    /** Paper: {@code Timings.ofSafe("Minecraft", "## tickTileEntity - " + type)} — 꺼진 시간 측정에서는 재지 않는다. */
    public static Timing getTileEntityTimings(net.minecraft.world.level.block.entity.BlockEntity entity) { return NullTimingHandler.NULL; }

    /** Paper: {@code Timings.ofSafe("Command Function - " + id)} — 꺼진 시간 측정에서는 재지 않는다. */
    public static Timing getCommandFunctionTiming(net.minecraft.commands.CommandFunction function) { return NullTimingHandler.NULL; }
}
