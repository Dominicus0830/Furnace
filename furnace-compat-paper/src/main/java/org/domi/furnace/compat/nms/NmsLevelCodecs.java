package org.domi.furnace.compat.nms;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.dimension.end.EndDragonFight;
import org.domi.furnace.api.nbt.NbtCompound;

/** 레벨 데이터·게임 이벤트의 Paper 코덱 변환(2026-12-23). DataFixerUpper 타입을 직접 쓰므로 부르는 클래스에서 떼어 놓았다(부를 때만 올라간다). */
public final class NmsLevelCodecs {
    private NmsLevelCodecs() {}

    private static final java.util.Map<String, net.minecraft.core.Holder<net.minecraft.world.level.gameevent.GameEvent>> EVENTS = new java.util.concurrent.ConcurrentHashMap<>();

    /** 이벤트 이름 → 등록표 묶음(Paper 의 GameEvent 코덱이 서버 등록표에서 찾는다). */
    static net.minecraft.core.Holder<net.minecraft.world.level.gameevent.GameEvent> gameEvent(String name) {
        return EVENTS.computeIfAbsent(name, n -> {
            var ops = net.minecraft.server.MinecraftServer.getServer().registryAccess().createSerializationContext(NbtOps.INSTANCE);
            return net.minecraft.world.level.gameevent.GameEvent.CODEC.parse(ops, net.minecraft.nbt.StringTag.valueOf(n))
                    .getOrThrow(m -> new IllegalStateException("unknown game event " + n + ": " + m));
        });
    }

    /** 서버가 저장한 드래곤 전투(바닐라 EndDragonFight.Data 의 저장 꼴). */
    public static EndDragonFight.Data dragonFight(NbtCompound saved) {
        return EndDragonFight.Data.CODEC.parse(NbtOps.INSTANCE, (Tag) CompoundTag.fromFurnace(saved))
                .getOrThrow(m -> new IllegalStateException("the saved dragon fight does not parse: " + m + " in " + saved));
    }
}
