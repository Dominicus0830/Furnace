package org.domi.furnace.compat.nms;

import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.world.item.CrossbowItem;

/**
 * 필드 리다이렉트 {@code CrossbowItem.startSoundPlayed}·{@code midLoadSoundPlayed}: Paper 는 아이템 객체(하나뿐)에 둔 칸 둘이다. shim 아이템 클래스에는 칸이 없어
 * 객체마다 여기 둔다(쏘는 사람이 여럿이어도 같은 칸을 나눠 쓰는 것까지 바닐라와 같다).
 */
public final class NmsCrossbowSounds {

    private NmsCrossbowSounds() {}

    private static final Map<CrossbowItem, boolean[]> PLAYED = Collections.synchronizedMap(new WeakHashMap<>());

    private static boolean[] of(CrossbowItem self) { return PLAYED.computeIfAbsent(self, k -> new boolean[2]); }

    public static boolean startSoundPlayed(CrossbowItem self) { return of(self)[0]; }

    public static void startSoundPlayed(CrossbowItem self, boolean value) { of(self)[0] = value; }

    public static boolean midLoadSoundPlayed(CrossbowItem self) { return of(self)[1]; }

    public static void midLoadSoundPlayed(CrossbowItem self, boolean value) { of(self)[1] = value; }
}
