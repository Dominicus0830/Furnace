package org.domi.furnace.compat.nms;

import java.util.stream.Stream;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.storage.CommandStorage;
import org.domi.furnace.compat.CompatInternals;

/**
 * 바닐라 {@code MinecraftServer#getCommandStorage}(명령 저장소 — /data storage·loot 의 storage 값·글 요소 storage 가 읽는 곳)를 서버 명령 저장소에 잇는다.
 * 껍데기 {@link CommandStorage}(Paper 몸통)의 하위 클래스라 Paper 코드가 보는 형식 그대로다. 서버 저장소가 잠금으로 지키므로 아무 스레드.
 *
 * <p>{@code get} 은 서버 값의 사본이다 — 바뀐 것은 {@code set} 으로 넣는다(바닐라 /data·loot 경로도 늘 get → 고침 → set 이다).
 * 바닐라는 같은 compound 객체를 돌려줘 set 없이 고쳐도 메모리에서는 보이지만, 저장소를 더럽힘으로 표시하지 않아 저장되지는 않는다.
 */
public final class NmsCommandStorage extends CommandStorage {

    private static volatile NmsCommandStorage instance;

    private NmsCommandStorage() { super(null); }

    /** 서버에 하나(바닐라도 서버가 하나를 만들어 쥔다). */
    public static NmsCommandStorage get() {
        var s = instance;
        if (s != null) return s;
        synchronized (NmsCommandStorage.class) {
            if (instance == null) instance = new NmsCommandStorage();
            return instance;
        }
    }

    @Override
    public CompoundTag get(ResourceLocation id) { return CompoundTag.fromFurnace(CompatInternals.get().commandStorageGet(id.toString())); }

    @Override
    public void set(ResourceLocation id, CompoundTag tag) { CompatInternals.get().commandStorageSet(id.toString(), tag.furnace()); }

    @Override
    public Stream<ResourceLocation> keys() { return CompatInternals.get().commandStorageKeys().stream().map(ResourceLocation::parse); }
}
