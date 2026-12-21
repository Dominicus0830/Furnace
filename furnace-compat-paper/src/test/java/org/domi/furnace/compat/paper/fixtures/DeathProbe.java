package org.domi.furnace.compat.paper.fixtures;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/** 사망 드롭 시험 플러그인(Bukkit 리스너)이 남기는 기록과, 시험이 고르는 동작 방식. */
public final class DeathProbe {

    public static final List<String> LOG = new CopyOnWriteArrayList<>();
    /** 사망 이벤트의 getDamageSource 기록(LOG 와 따로 — 드롭 시험이 LOG 전체를 견준다). */
    public static final List<String> SOURCES = new CopyOnWriteArrayList<>();
    public static volatile String mode = "";
    public static volatile Throwable failure;

    private DeathProbe() {}

    public static void reset() {
        LOG.clear();
        SOURCES.clear();
        mode = "";
        failure = null;
    }

    /** Bukkit DamageSource 를 한 줄로(종류 키·원인·직접 엔티티 종류·명시 위치). */
    public static String source(org.bukkit.damage.DamageSource ds) {
        var at = ds.getDamageLocation();
        return ds.getDamageType().getKey() + " causing=" + (ds.getCausingEntity() == null ? null : ds.getCausingEntity().getType())
                + " direct=" + (ds.getDirectEntity() == null ? null : ds.getDirectEntity().getType())
                + " at=" + (at == null ? null : at.getX() + "," + at.getY() + "," + at.getZ());
    }
}
