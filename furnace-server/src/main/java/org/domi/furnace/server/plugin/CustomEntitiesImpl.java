// 공개 API CustomEntities: 바닐라 바탕 종류 엔티티에 플러그인 동작을 서버 걸개(EntityHooks)로 달고, 종류 키·동작 데이터를 영속 데이터에 저장한다.
package org.domi.furnace.server.plugin;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;
import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.entity.custom.CustomEntities;
import org.domi.furnace.api.entity.custom.CustomEntity;
import org.domi.furnace.api.entity.custom.CustomEntityBehavior;
import org.domi.furnace.api.entity.custom.CustomEntityType;
import org.domi.furnace.api.plugin.FurnacePlugin;
import org.domi.furnace.api.world.Location;
import org.domi.furnace.server.i18n.Lang;
import org.domi.furnace.server.port.PortKinds;

final class CustomEntitiesImpl implements CustomEntities {
    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger(CustomEntitiesImpl.class);

    /** 등록 하나. live 가 거짓이 되면(지움·플러그인 꺼짐) 붙은 걸개가 다음 입구에서 스스로 떨어지거나 같은 키의 새 등록으로 바꿔 단다. */
    static final class Reg {
        final CustomEntityType type;
        final FurnacePlugin plugin;
        volatile boolean live = true;

        Reg(CustomEntityType type, FurnacePlugin plugin) {
            this.type = type;
            this.plugin = plugin;
        }
    }

    private final PluginHost host;
    private final ConcurrentHashMap<String, Reg> regs = new ConcurrentHashMap<>();

    CustomEntitiesImpl(PluginHost host) { this.host = host; }

    @Override
    public CustomEntityType register(FurnacePlugin plugin, String name, String base, Supplier<? extends CustomEntityBehavior> behavior) {
        String key = key(plugin, name);
        Objects.requireNonNull(base, "base");
        String id = base.indexOf(':') < 0 ? "minecraft:" + base : base;
        if (!org.domi.furnace.server.command.arguments.EntityTypes.isKnown(id) || id.equals("minecraft:player") || id.equals("minecraft:fishing_bobber")) {
            throw new IllegalArgumentException("entity type that cannot be spawned: " + base);
        }
        var reg = new Reg(new CustomEntityType(key, id, behavior), plugin);
        if (regs.putIfAbsent(key, reg) != null) throw new IllegalArgumentException("custom entity type already registered: " + key);
        attachLoaded(key);
        return reg.type;
    }

    @Override
    public boolean unregister(FurnacePlugin plugin, String name) {
        Reg r = regs.remove(key(plugin, name));
        if (r == null) return false;
        r.live = false;
        return true;
    }

    void removeAll(FurnacePlugin plugin) {
        for (var it = regs.values().iterator(); it.hasNext(); ) {
            Reg r = it.next();
            if (r.plugin != plugin) continue;
            it.remove();
            r.live = false;
        }
    }

    @Override
    public Optional<CustomEntityType> type(String key) {
        Reg r = regs.get(key);
        return r == null ? Optional.empty() : Optional.of(r.type);
    }

    @Override
    public Collection<CustomEntityType> types() {
        List<CustomEntityType> out = new ArrayList<>();
        for (Reg r : regs.values()) out.add(r.type);
        return out;
    }

    @Override
    public CompletableFuture<Entity> spawn(CustomEntityType type, Location at) {
        Reg r = live(type);
        return host.worldHandle(at.world()).spawnPrepared(r.type.base(), at, e -> prepare(r, e));
    }

    @Override
    public Entity spawnNow(CustomEntityType type, Location at) {
        Reg r = live(type);
        return host.worldHandle(at.world()).spawnPreparedNow(r.type.base(), at, e -> prepare(r, e));
    }

    @Override
    public Optional<CustomEntity> ofNow(Entity entity) {
        Object internal = host.internalsQuiet().entityNow(entity, Object.class);
        return internal instanceof org.domi.furnace.server.entity.Entity e && e.overrides instanceof CustomEntityHooks h ? Optional.ofNullable(h.current()) : Optional.empty();
    }

    /** 새로 만든 엔티티(넣기 전, 주인 스레드): 키를 쓰고 걸개를 단다. attach·spawn 은 목록에 든 뒤(핸들로 찾을 수 있게), 스폰 이벤트 전. */
    private void prepare(Reg r, org.domi.furnace.server.entity.Entity e) {
        e.persistentData(true).putString(org.domi.furnace.server.entity.Entity.CUSTOM_TYPE, r.type.key());
        var h = CustomEntityHooks.create(this, r, e);
        e.overrides = h;
        Runnable prev = e.afterInsert;
        e.afterInsert = () -> {
            if (prev != null) prev.run();
            h.attach(new org.domi.furnace.api.nbt.NbtCompound());
            h.call("spawn", () -> h.behavior().spawn(h));
        };
    }

    /** 영속 데이터에 키가 있는 엔티티가 레벨에 들어왔다(GameEvents#customEntityAdded): 등록돼 있으면 걸개를 달고 저장된 데이터로 attach. */
    void added(org.domi.furnace.server.entity.Entity e) {
        String key = e.customTypeKey();
        Reg r = key == null ? null : regs.get(key);
        if (r == null) return;   // 등록한 플러그인이 없다: 바닐라 바탕 종류로 두고 키·데이터는 보관
        var h = CustomEntityHooks.create(this, r, e);
        e.overrides = h;
        var pdc = e.persistentData(false);
        h.attach(pdc != null && pdc.tags().get(org.domi.furnace.server.entity.Entity.CUSTOM_DATA) instanceof org.domi.furnace.server.net.io.nbt.NbtCompound d
                ? PortKinds.nbtOut(d) : new org.domi.furnace.api.nbt.NbtCompound());
    }

    /**
     * 이미 불러온 엔티티 중 key 를 가진 것에 동작을 단다(각 region 스레드에서): 걸개가 없는 것(등록 전에 불러옴)과 지워진 등록의 걸개가 남은 것(플러그인 다시 읽기).
     * 기다리지 않는다 — 그 사이 틱·저장 입구가 먼저 오면 지워진 걸개는 스스로 바꿔 단다.
     */
    private void attachLoaded(String key) {
        for (var w : host.core().worlds()) {
            w.forEachRegion(r -> {
                var level = r.level();
                if (level == null) return;
                for (var e : level.entities().tickSnapshot()) {
                    if (e.isRemoved() || !key.equals(e.customTypeKey())) continue;
                    if (e.overrides == null) added(e);
                    else if (e.overrides instanceof CustomEntityHooks h && h.retired() && h.key().equals(key)) h.current();
                }
            });
        }
    }

    PluginHost host() { return host; }

    /** 플러그인 콜백 실패는 기록만 한다(청크 불러오기·저장을 막지 않게). */
    static void failed(CustomEntityType type, String what, RuntimeException ex) {
        LOG.warn(Lang.t("plugin.custom-entity-callback-failed", type.key(), what), ex);
    }

    private Reg live(CustomEntityType type) {
        Objects.requireNonNull(type, "type");
        Reg r = regs.get(type.key());
        if (r == null || r.type != type) throw new IllegalArgumentException("custom entity type not registered: " + type.key());
        return r;
    }

    private static String key(FurnacePlugin plugin, String name) {
        Objects.requireNonNull(plugin, "plugin");
        if (name == null || !name.matches("[a-z0-9_./-]+")) throw new IllegalArgumentException("bad custom entity type name: " + name);
        return plugin.description().namespace() + ":" + name;
    }
}
