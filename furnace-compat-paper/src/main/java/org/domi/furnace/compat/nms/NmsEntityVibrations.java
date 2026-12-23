package org.domi.furnace.compat.nms;

import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.util.Objects;
import java.util.Optional;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.gameevent.DynamicGameEventListener;
import net.minecraft.world.level.gameevent.GameEventListener;
import net.minecraft.world.level.gameevent.vibrations.VibrationInfo;
import net.minecraft.world.level.gameevent.vibrations.VibrationSelector;
import net.minecraft.world.level.gameevent.vibrations.VibrationSystem;
import org.domi.furnace.api.nbt.NbtCompound;

/**
 * 알레이·워든의 진동 부품(2026-12-22, 블록 쪽 짝은 {@link NmsBlockEntityParts}): 자료의 네 필드({@code => bound})가 서버 몹의 진동 자료이고,
 * 사용자·듣개는 Paper 안쪽 클래스 그대로다. 몹마다 늘 같은 객체를 준다(바닐라 final 필드).
 */
public final class NmsEntityVibrations {

    private NmsEntityVibrations() {}

    private static final String CURRENT = "Data#currentVibration", CANDIDATE = "VibrationSelector#currentVibrationData", SELECTION = "Data#selectionStrategy";

    /** 자료와 선택기가 함께 쓰는 손잡이. 서버 값이 그대로면 지난번과 같은 객체를 준다. */
    private static final class Handle implements NmsBoundView {
        private final Entity mob;
        private final VibrationSelector selector;
        private final Object[] saved = new Object[2], values = new Object[2];

        Handle(Entity mob) {
            this.mob = mob;
            this.selector = (VibrationSelector) NmsBoundBehaviors.allocate(VibrationSelector.class);
            NmsBoundCalls.bind(selector, this);
        }

        @Override
        public boolean furnaceBound() { return true; }

        @Override
        public synchronized Object furnaceBoundField(String key) {
            if (key.equals(SELECTION)) return selector;
            Object now = NmsEntityFields.named(mob, key);
            int i = slot(key);
            if (i < 0) return now;
            if (values[i] != null && Objects.equals(saved[i], now)) return values[i];
            NbtCompound n = (NbtCompound) now;
            return keep(i, n, n == null ? null : i == 0 ? NmsBlockEntityCodecs.vibration(n) : NmsBlockEntityParts.candidate(n));
        }

        @Override
        public synchronized void furnaceSetBoundField(String key, Object value) {
            if (key.equals(SELECTION)) throw new UnsupportedNmsCall(key, "this field is final in Paper");
            int i = slot(key);
            if (i < 0) {
                NmsEntityFields.setNamed(mob, key, value);
                return;
            }
            NmsEntityFields.setNamed(mob, key, i == 1 ? NmsBlockEntityParts.candidate((Optional<?>) value) : value == null ? null : NmsBlockEntityCodecs.vibration((VibrationInfo) value));
            keep(i, NmsEntityFields.named(mob, key), value);
        }

        private Object keep(int i, Object now, Object value) {
            saved[i] = now;
            return values[i] = value;
        }

        private static int slot(String key) { return key.equals(CURRENT) ? 0 : key.equals(CANDIDATE) ? 1 : -1; }
    }

    /** {@code vibrationData}: 지금 오는 진동·남은 틱·후보·입자 다시 보내기가 서버 값이다. */
    public static VibrationSystem.Data data(Entity mob) {
        return mob.furnacePaperValue("vibrationData", () -> {
            var d = (VibrationSystem.Data) NmsBoundBehaviors.allocate(VibrationSystem.Data.class);
            NmsBoundCalls.bind(d, new Handle(mob));
            return d;
        });
    }

    /** 자료 통째 대입(Paper readAdditionalSaveData): 넣은 자료의 값을 서버에 옮긴다. 필드가 주는 객체는 늘 서버에 묶인 보기다. */
    public static void data(Entity mob, VibrationSystem.Data v) {
        VibrationSystem.Data to = data(mob);
        if (v == to) return;
        VibrationInfo current = v.getCurrentVibration();
        int travel = v.getTravelTimeInTicks();
        boolean reload = v.shouldReloadVibrationParticle();
        NmsEntityFields.setNamed(mob, CANDIDATE, NmsBlockEntityCodecs.selector(v.getSelectionStrategy()));
        to.setCurrentVibration(current);
        to.setTravelTimeInTicks(travel);
        to.setReloadVibrationParticle(reload);
    }

    public static VibrationSystem.User allayUser(Entity mob) { return user(mob, "animal.allay.Allay$VibrationUser"); }

    public static VibrationSystem.User wardenUser(Entity mob) { return user(mob, "monster.warden.Warden$VibrationUser"); }

    private static VibrationSystem.User user(Entity mob, String cls) { return mob.furnacePaperValue("vibrationUser", () -> (VibrationSystem.User) paper(cls, mob)); }

    /** 진동 듣개(알레이 {@code dynamicVibrationListener}·워든 {@code dynamicGameEventListener}). */
    public static DynamicGameEventListener<?> listener(Entity mob) {
        return mob.furnacePaperValue("vibrationListener", () -> new DynamicGameEventListener<>(new VibrationSystem.Listener((VibrationSystem) (Object) mob)));
    }

    /** 주크박스 듣개(알레이 — 반경 10 은 바닐라 {@code JUKEBOX_PLAY} 의 알림 반경). */
    public static DynamicGameEventListener<?> jukeboxListener(Entity mob) {
        return mob.furnacePaperValue("jukeboxListener", () -> new DynamicGameEventListener<>((GameEventListener) paper("animal.allay.Allay$JukeboxListener",
                mob, allayUser(mob).getPositionSource(), net.minecraft.world.level.gameevent.GameEvent.JUKEBOX_PLAY.value().notificationRadius())));
    }

    /** Paper 의 안쪽 클래스 객체(전체 껍데기에만 있다). */
    private static Object paper(String name, Object... args) {
        String full = "net.minecraft.world.entity." + name;
        try {
            for (Constructor<?> c : Class.forName(full, true, NmsEntityVibrations.class.getClassLoader()).getDeclaredConstructors()) {
                if (c.getParameterCount() != args.length) continue;
                c.setAccessible(true);
                return c.newInstance(args);
            }
            throw new UnsupportedNmsCall(full, "no constructor with " + args.length + " arguments");
        } catch (InvocationTargetException e) {
            if (e.getCause() instanceof RuntimeException r) throw r;
            if (e.getCause() instanceof Error r) throw r;
            throw new IllegalStateException(e.getCause());
        } catch (ReflectiveOperationException e) {
            throw new UnsupportedNmsCall(full, "the Paper shell of this class is not on the class path");
        }
    }
}
