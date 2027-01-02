package org.domi.furnace.compat.nms;

import java.util.LinkedHashSet;
import java.util.Set;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.timers.TimerCallback;
import net.minecraft.world.level.timers.TimerCallbacks;
import net.minecraft.world.level.timers.TimerQueue;
import org.domi.furnace.api.internal.LevelInternals.ScheduledCall;

/**
 * 서버의 예약 함수(바닐라 {@code PrimaryLevelData.scheduledEvents} — /schedule, 2026-12-23): 서버 큐의 보기다. 바닐라가 아는 두 일(함수·함수 태그)만 넣을 수 있다 —
 * 서버가 그 일을 직접 돌리고 저장하기 때문이다. 예약은 주 오버월드에만 있다(다른 월드의 큐는 비어 있다).
 */
public final class NmsScheduledEvents extends TimerQueue<MinecraftServer> {

    private static final String FUNCTION = "minecraft:function", FUNCTION_TAG = "minecraft:function_tag";

    private final boolean main;

    public NmsScheduledEvents(boolean main) {
        super(TimerCallbacks.SERVER_CALLBACKS);
        this.main = main;
    }

    private java.util.List<ScheduledCall> calls() { return main ? NmsLevels.bridge().scheduledCalls() : java.util.List.of(); }

    @Override
    public void schedule(String name, long time, TimerCallback<MinecraftServer> callback) {
        if (!main) throw new UnsupportedNmsCall("TimerQueue#schedule", "scheduled events run only in the main overworld");
        CompoundTag saved = (CompoundTag) TimerCallbacks.SERVER_CALLBACKS.codec().encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, callback).getOrThrow();
        String type = saved.getStringOr("Type", "");
        if (!type.equals(FUNCTION) && !type.equals(FUNCTION_TAG)) {
            throw new UnsupportedNmsCall("TimerQueue#schedule", "the server only runs scheduled functions and function tags, not " + type);
        }
        NmsLevels.bridge().scheduleCall(new ScheduledCall(name, time, type.equals(FUNCTION_TAG), saved.getStringOr("Name", "")));
    }

    @Override
    public int remove(String name) { return main ? NmsLevels.bridge().removeScheduledCalls(name) : 0; }

    @Override
    public Set<String> getEventsIds() {
        Set<String> out = new LinkedHashSet<>();
        for (ScheduledCall c : calls()) out.add(c.name());
        return java.util.Collections.unmodifiableSet(out);
    }

    @Override
    public ListTag store() {
        var copy = new TimerQueue<>(TimerCallbacks.SERVER_CALLBACKS);
        for (ScheduledCall c : calls()) {
            CompoundTag saved = new CompoundTag();
            saved.putString("Type", c.tag() ? FUNCTION_TAG : FUNCTION);
            saved.putString("Name", c.id());
            copy.schedule(c.name(), c.time(), TimerCallbacks.SERVER_CALLBACKS.codec().parse(net.minecraft.nbt.NbtOps.INSTANCE, saved).getOrThrow());
        }
        return copy.store();
    }

    @Override
    public void tick(MinecraftServer server, long time) {
        throw new UnsupportedNmsCall("TimerQueue#tick", "the server runs its scheduled functions itself");
    }
}
