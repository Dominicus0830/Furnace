// 플러그인이 보는 월드 게임 설정(WorldSettings) — 읽기는 월드의 GameValues 배열에서, 쓰기는 GameSettings 의 플러그인 자리로.
package org.domi.furnace.server.plugin;

import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import org.domi.furnace.api.plugin.FurnacePlugin;
import org.domi.furnace.api.world.WorldSettings;
import org.domi.furnace.server.config.game.GameKey;
import org.domi.furnace.server.config.game.GameKeys;
import org.domi.furnace.server.config.game.GameSettings;

record WorldSettingsImpl(String world) implements WorldSettings {

    @Override public Set<String> keys() {
        Set<String> out = new LinkedHashSet<>();
        for (GameKey k : GameKeys.all()) out.add(k.path());
        return out;
    }

    @Override public Object get(String key) { return get(key, null); }

    @Override public Object get(String key, String type) {
        GameKey k = GameKeys.byPath(key);
        int id = k == null || type == null || k.scope() == null ? -1 : k.scope().idOf(type);
        if (k == null || type != null && id < 0) return GameSettings.current().explain(key, world, type).value();   // 스위치, 아니면 이유를 담은 예외
        return GameSettings.current().holder(world).get().value(k, id);
    }

    @Override public Setting describe(String key, String type) {
        GameSettings.Explained e = GameSettings.current().explain(key, world, type);
        return new Setting(e.value(), Optional.ofNullable(e.where()));
    }

    @Override public void set(FurnacePlugin owner, String key, Object value) { set(owner, key, null, value); }

    @Override public void set(FurnacePlugin owner, String key, String type, Object value) {
        Objects.requireNonNull(owner, "owner");
        GameSettings.current().pluginSet(owner, owner.name(), key, world, type, Objects.requireNonNull(value, "value"));
    }

    @Override public void reset(FurnacePlugin owner, String key, String type) {
        Objects.requireNonNull(owner, "owner");
        GameSettings.current().pluginSet(owner, owner.name(), key, world, type, null);
    }
}
