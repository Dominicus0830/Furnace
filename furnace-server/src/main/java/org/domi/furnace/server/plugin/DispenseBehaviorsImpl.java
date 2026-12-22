// 공개 API DispenseBehaviors: 다리 registerDispense 와 같은 서버 등록(DispenseBehaviors.registerPlugin)에 건다. 누가 걸었는지 적어 두고 꺼질 때 되돌린다.
package org.domi.furnace.server.plugin;

import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import org.domi.furnace.api.item.DispenseBehavior;
import org.domi.furnace.api.item.DispenseBehaviors;
import org.domi.furnace.api.plugin.FurnacePlugin;
import org.domi.furnace.api.world.BlockPos;

final class DispenseBehaviorsImpl implements DispenseBehaviors {
    private final PluginHost host;
    /** 아이템 키 → 건 플러그인. */
    private final Map<String, FurnacePlugin> owners = new ConcurrentHashMap<>();

    DispenseBehaviorsImpl(PluginHost host) { this.host = host; }

    @Override
    public synchronized void register(FurnacePlugin plugin, String item, DispenseBehavior behavior) {
        Objects.requireNonNull(plugin, "plugin");
        Objects.requireNonNull(behavior, "behavior");
        String key = key(item);
        org.domi.furnace.server.block.dispenser.DispenseBehaviors.registerPlugin(key, (source, stack) -> {
            WorldHandle h = host.worldHandle(source.level().dimension());
            var pos = source.pos();
            var items = h.handle().itemRegistry();
            var out = behavior.dispense(h, new BlockPos(pos.x(), pos.y(), pos.z()), source.slot(), ApiConvert.item(stack, items));
            return out == null ? stack : ApiConvert.item(out, items);
        });
        owners.put(key, plugin);
    }

    @Override
    public synchronized boolean unregister(FurnacePlugin plugin, String item) {
        String key = key(item);
        if (owners.get(key) != plugin) return false;
        owners.remove(key);
        org.domi.furnace.server.block.dispenser.DispenseBehaviors.unregisterPlugin(key);
        return true;
    }

    synchronized void removeAll(FurnacePlugin plugin) {
        for (var e : Map.copyOf(owners).entrySet()) if (e.getValue() == plugin) unregister(plugin, e.getKey());
    }

    private static String key(String item) {
        Objects.requireNonNull(item, "item");
        return item.indexOf(':') < 0 ? "minecraft:" + item : item;
    }
}
