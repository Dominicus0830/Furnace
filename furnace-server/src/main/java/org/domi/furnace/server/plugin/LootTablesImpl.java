// 공개 API LootTables: 다리(ChunkInternalsImpl)와 같은 굴리기·채우기 코드를 서버 LootParams 로 부른다.
package org.domi.furnace.server.plugin;

import java.util.List;
import java.util.Objects;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.item.ItemStack;
import org.domi.furnace.api.loot.LootContext;
import org.domi.furnace.api.loot.LootTables;
import org.domi.furnace.api.world.World;
import org.domi.furnace.server.loot.LootParams;

final class LootTablesImpl implements LootTables {
    private final PluginHost host;
    private final ChunkInternalsImpl chunks;

    LootTablesImpl(PluginHost host, ChunkInternalsImpl chunks) {
        this.host = host;
        this.chunks = chunks;
    }

    @Override
    public void register(org.domi.furnace.api.plugin.FurnacePlugin plugin, String table, String json) {
        Objects.requireNonNull(plugin, "plugin");
        Objects.requireNonNull(json, "json");
        data().editLootTable(plugin, key(table), false, before -> json);
    }

    @Override
    public void modify(org.domi.furnace.api.plugin.FurnacePlugin plugin, String table, java.util.function.UnaryOperator<String> editor) {
        Objects.requireNonNull(plugin, "plugin");
        Objects.requireNonNull(editor, "editor");
        data().editLootTable(plugin, key(table), true, editor);
    }

    @Override
    public boolean unregister(org.domi.furnace.api.plugin.FurnacePlugin plugin, String table) {
        Objects.requireNonNull(plugin, "plugin");
        return data().removeLootEdits(plugin, key(table));
    }

    /** 플러그인이 꺼질 때. */
    void removeAll(org.domi.furnace.api.plugin.FurnacePlugin plugin) {
        var dp = host.core().dataPacks();
        if (dp != null) dp.removeLootEdits(plugin, null);
    }

    private org.domi.furnace.server.data.DataPackManager data() {
        var dp = host.core().dataPacks();
        if (dp == null) throw new IllegalStateException("this server has no data packs");
        return dp;
    }

    @Override
    public boolean exists(String table) {
        var dp = host.core().dataPacks();
        return dp != null && dp.loot() != null && dp.loot().has(key(table));
    }

    @Override
    public List<ItemStack> roll(String table, LootContext context, long seed) {
        return chunks.rollLoot(world(context), key(table), params(context), seed, false);
    }

    @Override
    public List<ItemStack> fill(String table, LootContext context, long seed, List<ItemStack> contents) {
        Objects.requireNonNull(contents, "contents");
        var l = context.location();
        return chunks.fillLoot(world(context), key(table), params(context), seed, contents, true, null,
                context.thisEntity(), context.killer(), new double[] {l.x(), l.y(), l.z()}, context.luck());
    }

    private World world(LootContext c) {
        World w = host.world(c.location().world());
        if (w == null) throw new IllegalArgumentException("unknown world: " + c.location().world());
        return w;
    }

    private static String key(String table) {
        Objects.requireNonNull(table, "table");
        return table.indexOf(':') < 0 ? "minecraft:" + table : table;
    }

    /** 바닐라 몹 드롭(LivingEntity.dropFromLootTable)처럼 죽인 쪽을 공격자·직접 공격자로, 플레이어면 마지막 피해 플레이어로도 싣는다. */
    private static LootParams params(LootContext c) {
        var lp = new LootParams();
        var l = c.location();
        lp.with(LootParams.ORIGIN, new double[] {l.x(), l.y(), l.z()});
        if (c.tool() != null && !c.tool().isEmpty()) {
            lp.with(LootParams.TOOL, org.domi.furnace.server.ServerCore.toLootStack(ApiConvert.item(c.tool())));
        }
        lp.with(LootParams.THIS_ENTITY, ChunkInternalsImpl.lootEntity(c.thisEntity()));
        var killer = ChunkInternalsImpl.lootEntity(c.killer());
        lp.with(LootParams.ATTACKING_ENTITY, killer);
        lp.with(LootParams.DIRECT_ATTACKING_ENTITY, killer);
        if (c.killer() instanceof Player) lp.with(LootParams.LAST_DAMAGE_PLAYER, killer);
        lp.luck(c.luck());
        return lp;
    }
}
