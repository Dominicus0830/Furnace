// 공개 API AttributeLimits: 플러그인별 몫을 적어 두고 가장 큰 값을 서버 속성(Attribute)의 상한으로 건다.
package org.domi.furnace.server.plugin;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import org.domi.furnace.api.entity.attribute.Attribute;
import org.domi.furnace.api.entity.attribute.AttributeLimits;
import org.domi.furnace.api.plugin.FurnacePlugin;

final class AttributeLimitsImpl implements AttributeLimits {
    /** 속성 키 → 플러그인 → 올린 상한. this 로 지킨다. */
    private final Map<String, Map<FurnacePlugin, Double>> raised = new HashMap<>();

    @Override
    public synchronized void raise(FurnacePlugin plugin, Attribute attribute, double max) {
        Objects.requireNonNull(plugin, "plugin");
        if (!Double.isFinite(max)) throw new IllegalArgumentException("max must be finite: " + max);
        var a = server(attribute);
        raised.computeIfAbsent(a.name(), k -> new HashMap<>()).put(plugin, max);
        apply(a);
    }

    @Override
    public synchronized void reset(FurnacePlugin plugin, Attribute attribute) {
        var a = server(attribute);
        var by = raised.get(a.name());
        if (by != null && by.remove(plugin) != null) apply(a);
    }

    @Override
    public double max(Attribute attribute) { return server(attribute).max(); }

    synchronized void removeAll(FurnacePlugin plugin) {
        for (var e : raised.entrySet()) {
            if (e.getValue().remove(plugin) != null) apply(org.domi.furnace.server.attribute.Attribute.byName(e.getKey()));
        }
    }

    /** 플러그인 호스트가 닫힐 때(한 JVM 에 서버를 다시 띄우는 시험) 전역 속성 표를 바닐라로 돌린다. */
    synchronized void clear() {
        for (String name : raised.keySet()) org.domi.furnace.server.attribute.Attribute.byName(name).raiseMax(0);
        raised.clear();
    }

    private void apply(org.domi.furnace.server.attribute.Attribute a) {
        double max = 0;
        for (double v : raised.get(a.name()).values()) max = Math.max(max, v);
        a.raiseMax(max);
    }

    private static org.domi.furnace.server.attribute.Attribute server(Attribute attribute) {
        Objects.requireNonNull(attribute, "attribute");
        var a = org.domi.furnace.server.attribute.Attribute.byName(attribute.key());
        if (a == null) throw new IllegalArgumentException("unknown attribute: " + attribute.key());
        return a;
    }
}
