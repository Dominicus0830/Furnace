package org.bukkit.craftbukkit;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.world.level.gameevent.GameEvent;
import org.bukkit.NamespacedKey;

/**
 * Paper CraftGameEvent: 등록표의 게임 이벤트 하나. {@link org.bukkit.GameEvent} 의 상수도 이 형이고, NMS 값({@link #getHandle()})은 처음 물을 때 서버 등록표에서 찾는다
 * (상수는 서버가 켜지기 전에도 읽힌다).
 */
public class CraftGameEvent extends org.bukkit.GameEvent implements org.bukkit.craftbukkit.util.Handleable<GameEvent> {

    /** NMS 값은 반경만 든 레코드라 반경이 같으면 equals 가 같다 — 객체로 가린다(바닐라 등록표와 같다). */
    private static final Map<GameEvent, org.bukkit.GameEvent> BY_HANDLE = Collections.synchronizedMap(new IdentityHashMap<>());

    private final NamespacedKey key;
    private final int range;
    private final int vibrationLevel;
    private volatile GameEvent handle;

    private CraftGameEvent(NamespacedKey key, int range, int vibrationLevel) {
        this.key = key;
        this.range = range;
        this.vibrationLevel = vibrationLevel;
    }

    /** Paper 생성자. 진동 세기는 같은 이름의 등록된 이벤트 것이고, 없으면 0. */
    public CraftGameEvent(NamespacedKey key, GameEvent handle) {
        this(key, handle.notificationRadius(), level(key));
        this.handle = handle;
    }

    private static int level(NamespacedKey key) {
        org.bukkit.GameEvent known = org.bukkit.GameEvent.getByKey(key);
        return known == null ? 0 : known.getVibrationLevel();
    }

    /** 호환 모듈 전용: 등록표에 있는(또는 플러그인이 더하는) 이벤트. */
    public static org.bukkit.GameEvent furnaceOf(NamespacedKey key, int range, int vibrationLevel) { return new CraftGameEvent(key, range, vibrationLevel); }

    /** Paper: 등록표에 없는 값이면 IllegalStateException. */
    public static org.bukkit.GameEvent minecraftToBukkit(GameEvent minecraft) {
        com.google.common.base.Preconditions.checkArgument(minecraft != null);
        org.bukkit.GameEvent known = BY_HANDLE.get(minecraft);
        if (known != null) return known;
        for (org.bukkit.GameEvent e : org.bukkit.GameEvent.values()) {
            if (((CraftGameEvent) e).getHandle() != minecraft) continue;
            BY_HANDLE.put(minecraft, e);
            return e;
        }
        throw new IllegalStateException("No Bukkit counterpart for the game event " + minecraft + ", is it registered?");
    }

    public static GameEvent bukkitToMinecraft(org.bukkit.GameEvent bukkit) {
        com.google.common.base.Preconditions.checkArgument(bukkit != null);
        return ((CraftGameEvent) bukkit).getHandle();
    }

    @Override
    public GameEvent getHandle() {
        GameEvent h = handle;
        if (h == null) handle = h = org.domi.furnace.compat.nms.NmsLevelCodecs.gameEvent(key.toString()).value();
        return h;
    }

    @Override
    public int getRange() { return range; }

    @Override
    public int getVibrationLevel() { return vibrationLevel; }

    @Override
    public NamespacedKey getKey() { return key; }

    @Override
    public boolean equals(Object other) { return this == other || other instanceof CraftGameEvent e && key.equals(e.key); }

    @Override
    public int hashCode() { return key.hashCode(); }

    @Override
    public String toString() { return "CraftGameEvent{key=" + key + "}"; }
}
