package org.bukkit.craftbukkit.entity;

import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import org.bukkit.Location;
import org.bukkit.Server;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.domi.furnace.compat.CompatInternals;
import org.domi.furnace.compat.paper.Compat;
import org.domi.furnace.compat.paper.EntityPdc;
import org.domi.furnace.compat.paper.EntityStates;
import org.bukkit.metadata.MetadataValue;
import org.bukkit.plugin.Plugin;
import org.domi.furnace.api.entity.EntityState;
import org.domi.furnace.api.entity.EntityValues;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.compat.paper.UnsupportedFeature;

/**
 * Furnace 엔티티 핸들 위의 Bukkit Entity. 위치·상태는 핸들을 만든 시점 값일 수 있다(Furnace 규칙).
 * CraftBukkit 과 같은 이름·계층(CraftEntity ← CraftLivingEntity ← CraftHumanEntity ← CraftPlayer)이라
 * {@code ((CraftEntity) e).getHandle()} 이 된다(H6). 같은 엔티티(UUID)는 Compat 캐시가 같은 객체를 주고, 새 스냅샷 핸들이 오면 갈아 끼운다.
 */
public class CraftEntity implements Entity {

    /** Furnace 핸들은 만든 순간의 스냅샷이다 — 같은 엔티티의 새 스냅샷이 오면 {@link #furnaceHandle(org.domi.furnace.api.entity.Entity)} 로 바꾼다. */
    private volatile org.domi.furnace.api.entity.Entity handle;
    /** NMS 엔티티(Paper 와 같은 이름 — 플러그인 하위 클래스의 getHandle 이 읽는다). 처음 {@link #getHandle} 때 만든다. */
    protected volatile net.minecraft.world.entity.Entity entity;
    /** Paper 필드: 이 서버(시험용으로 서버를 다른 것으로 바꿔 끼웠으면 null). */
    protected final org.bukkit.craftbukkit.CraftServer server;

    /** 호환 모듈 전용(Compat 캐시가 만든다). */
    public CraftEntity(org.domi.furnace.api.entity.Entity handle) {
        this.handle = handle;
        this.server = org.bukkit.Bukkit.getServer() instanceof org.bukkit.craftbukkit.CraftServer s ? s : null;
    }

    /**
     * Paper {@code CraftEntity(server, entity)}: 플러그인이 NMS 엔티티의 Bukkit 객체를 새로 만든다. 이 객체는 {@code entity} 를 NMS 엔티티로 들고,
     * 상태는 그 엔티티의 원래 Bukkit 객체와 같은 핸들을 본다(새 스냅샷·저장 값·스케줄러도 같이 쓴다). 플러그인이 재정의한 {@code getBukkitEntity} 는 거치지 않는다.
     */
    public CraftEntity(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.Entity entity) {
        CraftEntity source = entity.furnaceCraft();
        CraftEntity root = source.twinOf == null ? source : source.twinOf;
        this.handle = root.furnaceHandle();
        this.server = server;
        this.entity = entity;
        root.addTwin(this);
    }

    /** 같은 엔티티의 원래 Bukkit 객체(플러그인이 생성자로 만든 객체만). */
    private volatile CraftEntity twinOf;
    private java.util.List<java.lang.ref.WeakReference<CraftEntity>> twins;

    private void addTwin(CraftEntity twin) {
        synchronized (this) {
            twin.twinOf = this;
            if (twins == null) twins = new java.util.ArrayList<>(1);
            twins.removeIf(r -> r.get() == null);
            twins.add(new java.lang.ref.WeakReference<>(twin));
        }
    }

    /** 호환 모듈 전용 — 원래 객체와의 연결을 끊는다(이 객체가 그 엔티티의 CraftPlayer 자리를 대신할 때). */
    protected final void furnaceUntwin() { twinOf = null; }

    /** 원래 객체(생성자로 만든 것이 아니면 자신). */
    protected final CraftEntity furnaceRoot() { CraftEntity r = twinOf; return r == null ? this : r; }

    /** 호환 모듈 전용 — 지금 들고 있는 Furnace 핸들. */
    public org.domi.furnace.api.entity.Entity furnaceHandle() { return handle; }

    /** Paper CraftEntity: 엔티티에 보낸 컴포넌트는 아무 데도 가지 않는다. 플레이어는 CraftPlayer 가 덮어쓴다. */
    private static final Spigot SILENT = new Spigot() {
        @Override
        public void sendMessage(net.md_5.bungee.api.chat.BaseComponent component) {}

        @Override
        public void sendMessage(net.md_5.bungee.api.chat.BaseComponent... components) {}

        @Override
        public void sendMessage(java.util.UUID sender, net.md_5.bungee.api.chat.BaseComponent component) {}

        @Override
        public void sendMessage(java.util.UUID sender, net.md_5.bungee.api.chat.BaseComponent... components) {}
    };

    @Override
    public Spigot spigot() { return SILENT; }

    /**
     * 호환 모듈 전용 — 같은 엔티티의 더 새 스냅샷으로 바꾼다(UUID 가 같아야 한다). 지금 것보다 먼저 만든 스냅샷({@code snapshotStamp} 이 작다)은
     * 버린다 — 늦게 도착한 옛 이벤트 객체가 새 위치·체력을 되돌리지 않게. 순번을 모르는(0) 핸들은 늘 받는다.
     */
    public synchronized void furnaceHandle(org.domi.furnace.api.entity.Entity fresh) {
        org.domi.furnace.api.entity.Entity cur = handle;
        if (!fresh.uniqueId().equals(cur.uniqueId())) throw new IllegalArgumentException("handle of another entity: " + fresh.uniqueId() + " != " + cur.uniqueId());
        long f = fresh.snapshotStamp(), c = cur.snapshotStamp();
        if (f != 0 && c != 0 && f < c) return;
        handle = fresh;
        if (twins != null) {
            for (var ref : twins) {
                CraftEntity twin = ref.get();
                if (twin != null && twin.twinOf == this) twin.furnaceHandle(fresh);
            }
        }
    }

    /** 호환 모듈 전용 — 이미 만든 NMS 엔티티 shim(없으면 null, 만들지 않는다). */
    public net.minecraft.world.entity.Entity peekHandle() { return entity; }

    /**
     * NMS 엔티티 shim. 같은 CraftEntity 는 같은 shim 을 준다(== 비교·Map 키). shim 의 멤버는 일부만 있다 —
     * 없는 멤버는 호출할 때 NoSuchMethodError/NoSuchFieldError, 있지만 못 하는 것은 UnsupportedNmsCall(docs/feature-parity/compat-h6-2026-11-07.md).
     */
    public net.minecraft.world.entity.Entity getHandle() {
        net.minecraft.world.entity.Entity n = entity;
        if (n == null) {
            synchronized (this) {
                n = entity;
                if (n == null) entity = n = createHandle();
            }
        }
        return n;
    }

    /**
     * 호환 모듈 전용(T-212): NMS 로 만들어 막 월드에 넣은 엔티티의 shim 을 이 엔티티의 {@link #getHandle()} 로 삼는다(Paper 는 그 객체 자체다).
     * 넣는 동안 이벤트 처리기가 이미 shim 을 만들었으면 그것을 둔다 — 두 shim 은 같은 엔티티라 equals 가 참이다.
     */
    public synchronized void adoptHandle(net.minecraft.world.entity.Entity shim) {
        if (entity == null) entity = shim;
    }

    /**
     * Paper: 이 Bukkit 객체가 보는 엔티티를 바꾼다 — 그 뒤 모든 물음과 쓰기는 새 엔티티로 간다. 접속한 플레이어의 객체는 접속에 묶여 있어 다른 엔티티로 못 옮긴다.
     */
    public void setHandle(net.minecraft.world.entity.Entity next) {
        org.domi.furnace.api.entity.Entity to = ((CraftEntity) next.getBukkitEntity()).furnaceHandle();
        synchronized (this) {
            if (this instanceof CraftPlayer && !to.uniqueId().equals(handle.uniqueId())) {
                throw new org.domi.furnace.compat.nms.UnsupportedNmsCall("CraftEntity#setHandle", "a player object is bound to its connection and cannot be pointed at another entity");
            }
            handle = to;
            entity = next;
        }
    }

    /** 호환 모듈 전용(Paper restoreFrom 의 setHandle): 이 Bukkit 객체의 NMS 엔티티를 바꾼다. */
    public synchronized void furnaceShim(net.minecraft.world.entity.Entity shim) { entity = shim; }

    /** 이 엔티티 종류의 바닐라 클래스로 shim 을 만든다(T-232, 종류 표). 플레이어는 CraftPlayer 가 ServerPlayer 를 준다. */
    protected net.minecraft.world.entity.Entity createHandle() { return org.domi.furnace.compat.nms.NmsEntityKinds.create(this); }

    @Override
    public UUID getUniqueId() { return handle.uniqueId(); }

    @Override
    public org.bukkit.entity.SpawnCategory getSpawnCategory() {
        return switch (handle.spawnCategory().name()) {
            case "MONSTER" -> org.bukkit.entity.SpawnCategory.MONSTER;
            case "CREATURE" -> org.bukkit.entity.SpawnCategory.ANIMAL;
            case "AMBIENT" -> org.bukkit.entity.SpawnCategory.AMBIENT;
            case "AXOLOTLS" -> org.bukkit.entity.SpawnCategory.AXOLOTL;
            case "UNDERGROUND_WATER_CREATURE" -> org.bukkit.entity.SpawnCategory.WATER_UNDERGROUND_CREATURE;
            case "WATER_CREATURE" -> org.bukkit.entity.SpawnCategory.WATER_ANIMAL;
            case "WATER_AMBIENT" -> org.bukkit.entity.SpawnCategory.WATER_AMBIENT;
            case "MISC" -> org.bukkit.entity.SpawnCategory.MISC;
            default -> org.bukkit.entity.SpawnCategory.MISC;
        };
    }

    @Override
    public java.util.Set<org.bukkit.entity.Player> getTrackedBy() {
        java.util.Set<org.bukkit.entity.Player> out = new java.util.LinkedHashSet<>();
        for (java.util.UUID id : CompatInternals.get().trackingPlayers(furnaceHandle())) {
            org.bukkit.entity.Player p = org.bukkit.Bukkit.getPlayer(id);
            if (p != null) out.add(p);
        }
        return java.util.Collections.unmodifiableSet(out);
    }

    @Override
    public java.util.Set<org.bukkit.entity.Player> getTrackedPlayers() { return getTrackedBy(); }

    @Override
    public String getScoreboardEntryName() { return this instanceof org.bukkit.entity.Player p ? p.getName() : getUniqueId().toString(); }

    /** Paper: 처음 월드에 들어간 자리(아직이면 null). 월드는 저장된 UID(Paper.OriginWorld)가 있으면 그 월드, 없으면 지금 월드. */
    @Override
    public org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason getEntitySpawnReason() {
        if (handle instanceof org.domi.furnace.api.entity.Player) return org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason.DEFAULT;
        String name = EntityStates.read(handle, EntityState.class, EntityState::entitySpawnReason, null, "Entity#getEntitySpawnReason");
        if (name == null) return null;
        for (var r : org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason.values()) if (r.name().equals(name)) return r;
        return org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason.DEFAULT;
    }

    @Override
    public boolean isTicking() {
        Location l = getLocation();
        var world = ((org.bukkit.craftbukkit.CraftWorld) l.getWorld()).furnaceHandle();
        return world.chunkLoadLevelNow(l.getBlockX() >> 4, l.getBlockZ() >> 4) == org.domi.furnace.api.world.ChunkLoadLevel.ENTITY_TICKING;
    }

    @Override
    public Location getOrigin() {
        double[] o;
        java.util.UUID world;
        if (handle instanceof org.domi.furnace.api.entity.Player pl) {   // 플레이어는 상태 쓰기 API 없이 값 접근자로 읽는다(어느 스레드에서나)
            o = pl.spawnOrigin();
            world = pl.spawnOriginWorld();
        } else {
            o = EntityStates.read(handle, EntityState.class, EntityState::spawnOrigin, null, "Entity#getOrigin");
            world = EntityStates.read(handle, EntityState.class, EntityState::spawnOriginWorld, null, "Entity#getOrigin");
        }
        if (o == null) return null;
        World w = getWorld();
        if (world != null) w = org.bukkit.Bukkit.getWorld(world);   // Paper 와 같다(저장된 월드가 없으면 null 월드)
        return new Location(w, o[0], o[1], o[2]);
    }

    /**
     * 마지막으로 취소되지 않은 피해 이벤트. 이벤트가 이 객체를(때린 쪽도) 들고 있어 서버 전체 표에 두면 나간 플레이어·사라진 몹이 통째로 남는다.
     * 그래서 이 객체의 칸에 둔다(이 객체는 엔티티가 사는 동안 엔티티가 붙든다 — {@code Entity#retainPluginView}).
     */
    private volatile org.bukkit.event.entity.EntityDamageEvent lastDamageCause;

    /** Paper CraftEntity.getEntity: NMS 엔티티의 Bukkit 객체(플러그인이 재정의한 {@code getBukkitEntity} 는 거치지 않는다). */
    public static CraftEntity getEntity(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.Entity entity) {
        return entity.furnaceCraft();
    }

    @Override
    public org.bukkit.event.entity.EntityDamageEvent getLastDamageCause() { return furnaceRoot().lastDamageCause; }

    @Override
    public void setLastDamageCause(org.bukkit.event.entity.EntityDamageEvent event) { furnaceRoot().lastDamageCause = event; }

    /**
     * 지금 위치. 소유 스레드(이벤트 처리기·entityScheduler 작업·옛 동기 작업의 빌림 구간)면 엔티티의 지금 값을 읽는다 — CraftBukkit 의 NMS 엔티티는
     * 살아 있는 객체라 {@code teleport} 직후 {@code getLocation} 이 바뀐 값을 준다. 소유 스레드가 아니거나 상태 손잡이가 없는 플레이어면 핸들 시점 값
     * (플레이어 핸들은 그 자체가 지금 값이다) — 예외 없이 가려서 자주 불러도 싸다. 사라진 몹은 핸들을 만든 시점 값(마지막 값을 따로 들지 않는다).
     * T-078: 중간 Furnace 위치·캡처 람다·핸들 시점 값의 미리 만들기를 없애 Bukkit {@link Location} 하나만 만든다.
     */
    @Override
    public org.bukkit.util.Vector getVelocity() {
        var v = getHandle().getDeltaMovement();
        return new org.bukkit.util.Vector(v.x, v.y, v.z);
    }

    @Override
    public void setVelocity(org.bukkit.util.Vector velocity) {
        if (velocity == null) throw new IllegalArgumentException("velocity");
        velocity.checkFinite();
        var nms = getHandle();
        nms.setDeltaMovement(velocity.getX(), velocity.getY(), velocity.getZ());
        nms.furnaceSetField("Entity#setVelocity", org.domi.furnace.api.internal.ChunkInternals.EntityField.HURT_MARKED, true);   // Paper: hurtMarked = true
    }

    @Override
    public Location getLocation() {
        var h = handle;
        if (EntityStates.live(h)) {
            try {
                Location now = EntityStates.read(h, EntityState.class, CraftEntity::liveBukkitLocation, null, "Entity#getLocation");
                if (now != null) return now;
            } catch (org.domi.furnace.api.concurrent.ThreadOwnershipException | UnsupportedFeature raced) {
                // 핸들 시점 값으로
            }
        }
        // Paper: yaw = getBukkitYaw() — 살아 있는 엔티티는 머리 방향(getYHeadRot), 그 밖은 몸 방향
        var l = h.location();
        return new Location(Compat.world(l.world()), l.x(), l.y(), l.z(), h.headYaw(), l.pitch());
    }

    private static Location liveBukkitLocation(EntityState st) {
        var n = st.location();
        return new Location(Compat.world(n.world()), n.x(), n.y(), n.z(), st.headYaw(), n.pitch());
    }

    @Override
    public int getEntityId() { return handle.entityId(); }

    /** 지금 월드(소유 스레드면 지금 값, 아니면 핸들 시점 값). 위치를 만들지 않는다. */
    @Override
    public World getWorld() {
        var h = handle;
        if (EntityStates.live(h)) {
            try {
                String dim = EntityStates.read(h, EntityState.class, CraftEntity::liveDimension, null, "Entity#getWorld");
                if (dim != null) return Compat.world(dim);
            } catch (org.domi.furnace.api.concurrent.ThreadOwnershipException | UnsupportedFeature raced) {
                // 핸들 시점 값으로
            }
        }
        return Compat.world(h.location().world());
    }

    private static String liveDimension(EntityState st) { return st.location().world(); }

    /**
     * 소유 스레드면 지금 값, 아니면 핸들 시점 값. Paper 처럼 살아 있는 엔티티는 {@code isAlive() && valid} 라 체력이 0 이하인(죽는 중) 몹도 false —
     * remove 직후·setHealth(0) 직후 곧바로 false 다.
     */
    @Override
    public boolean isValid() {
        // 플레이어: Paper 는 isAlive 를 본다 — 죽어서 되살아나기를 기다리는 동안 false(isDead true)
        if (handle instanceof org.domi.furnace.api.entity.Player p) return p.isValid() && p.health() > 0f;
        if (!EntityStates.live(handle)) return handle.isValid();
        try {
            return EntityStates.read(handle, EntityState.class,
                    s -> s.isValid() && (!(s instanceof org.domi.furnace.api.entity.LivingEntityState l) || l.health() > 0f), false, "Entity#isValid");
        } catch (org.domi.furnace.api.concurrent.ThreadOwnershipException | UnsupportedFeature raced) {
            return handle.isValid();
        }
    }

    @Override
    public boolean isDead() {
        if (isValid()) return false;
        if (!EntityStates.live(handle)) return true;
        try {
            return !EntityStates.read(handle, EntityState.class, EntityState::isSpawning, false, "Entity#isDead");
        } catch (org.domi.furnace.api.concurrent.ThreadOwnershipException | UnsupportedFeature raced) {
            return true;
        }
    }

    /** Paper isInWorld: 월드에 붙어 있으면 true(죽는 중이라도 지워지기 전까지). */
    @Override
    public boolean isInWorld() {
        if (!EntityStates.live(handle)) return handle.isValid();
        try {
            return EntityStates.read(handle, EntityState.class, EntityState::isValid, false, "Entity#isInWorld");
        } catch (org.domi.furnace.api.concurrent.ThreadOwnershipException | UnsupportedFeature raced) {
            return handle.isValid();
        }
    }

    /** 소유 스레드면 지금 이름, 아니면(또는 상태 손잡이가 없는 플레이어면) 핸들 시점 이름. */
    @Override
    public String getCustomName() {
        var h = handle;
        if (EntityStates.live(h)) {
            try {
                String now = EntityStates.read(h, EntityState.class, CraftEntity::liveCustomName, GONE, "Entity#getCustomName");
                if (now != GONE) return now;
            } catch (org.domi.furnace.api.concurrent.ThreadOwnershipException | UnsupportedFeature notNow) {
                // 핸들 시점 이름으로
            }
        }
        return Compat.legacy(h.customName());
    }

    /** "사라졌다"를 뜻하는 표지(null 은 이름 없음이라 값과 구별해야 한다). 문자열 내용이 아니라 동일성으로만 비교한다. */
    @SuppressWarnings("StringOperationCanBeSimplified")

    /** Paper: 이름(표시)·UUID·권한 검사 포인터(처음 물을 때 만든다). */
    protected net.kyori.adventure.pointer.Pointers adventure$pointers;

    @Override
    public net.kyori.adventure.pointer.Pointers pointers() {
        if (adventure$pointers == null) {
            adventure$pointers = net.kyori.adventure.pointer.Pointers.builder()
                    .withDynamic(net.kyori.adventure.identity.Identity.DISPLAY_NAME, this::name)
                    .withDynamic(net.kyori.adventure.identity.Identity.UUID, this::getUniqueId)
                    .withStatic(net.kyori.adventure.permission.PermissionChecker.POINTER, this::permissionValue)
                    .build();
        }
        return adventure$pointers;
    }

    private static final String GONE = new String("\0gone");

    private static String liveCustomName(EntityState s) { return Compat.legacy(s.customName()); }

    /** Paper customName(): 붙인 이름 글(서식 그대로), 없으면 null. 읽는 때는 {@link #getCustomName()} 과 같다. */
    @Override
    public net.kyori.adventure.text.Component customName() { return org.domi.furnace.compat.paper.AdventureBridge.component(customNameText()); }

    /** Paper customName(Component): 길이를 자르지 않는다(Paper 와 같다 — 256 자 제한은 문자열 판만). */
    @Override
    public void customName(net.kyori.adventure.text.Component customName) {
        Text text = org.domi.furnace.compat.paper.AdventureBridge.text(customName);
        EntityStates.write(handle, EntityState.class, s -> s.setCustomName(text), "Entity#customName");
    }

    /** 지금 붙은 이름 글 — 소유 스레드면 지금 값, 아니면 핸들 시점 값. */
    private Text customNameText() {
        var h = handle;
        if (EntityStates.live(h)) {
            try {
                Object now = EntityStates.read(h, EntityState.class, s -> (Object) s.customName(), GONE, "Entity#customName");
                if (now != GONE) return (Text) now;
            } catch (org.domi.furnace.api.concurrent.ThreadOwnershipException | UnsupportedFeature notNow) {
                // 핸들 시점 이름으로
            }
        }
        return h.customName();
    }

    /** Paper name(): 붙인 이름이 있으면 그 글, 없으면 종류 번역 글(바닐라 Entity.getName — entity.&lt;이름공간&gt;.&lt;이름&gt;). */
    @Override
    public net.kyori.adventure.text.Component name() {
        Text custom = customNameText();
        if (custom != null) return org.domi.furnace.compat.paper.AdventureBridge.component(custom);
        String type = handle.type();
        int c = type.indexOf(':');
        return net.kyori.adventure.text.Component.translatable("entity." + type.substring(0, c) + "." + type.substring(c + 1));
    }

    @Override
    public String getTypeKey() { return handle.type(); }

    @Override
    public io.papermc.paper.threadedregions.scheduler.EntityScheduler getScheduler() {
        if (twinOf != null) return twinOf.getScheduler();
        io.papermc.paper.threadedregions.scheduler.EntityScheduler s = scheduler;
        if (s == null) scheduler = s = org.domi.furnace.compat.paper.CompatPaperSchedulers.entity(this);   // Paper CraftEntity.apiScheduler 처럼 엔티티당 하나
        return s;
    }

    private volatile io.papermc.paper.threadedregions.scheduler.EntityScheduler scheduler;

    @Override
    public CompletableFuture<Boolean> teleportAsync(Location location) {
        return teleportAsyncWithCause(location, org.bukkit.event.player.PlayerTeleportEvent.TeleportCause.PLUGIN);
    }

    /** 원인을 실은 비동기 텔레포트(Paper 의 2인자 teleportAsync 는 Entity 인터페이스 기본 메서드라 Craft 쪽 서술자를 늘리지 않는다). */
    public CompletableFuture<Boolean> teleportAsyncWithCause(Location location, org.bukkit.event.player.PlayerTeleportEvent.TeleportCause cause) {
        if (handle instanceof org.domi.furnace.compat.nms.DetachedEntityHandle d && d.stillDetached()) return teleportAsyncDetached(d, location);
        return handle.teleport(Compat.location(location), cause.name());
    }

    /**
     * Paper {@code CraftEntity#teleportAsync} 를 아직 월드에 없는 엔티티에: 목적지 월드에서 옮긴 뒤 몸이 닿을 칸들을 읽고(생성 포함), 다 읽히면
     * {@link #teleportDetached}(같은 월드는 옮김, 다른 월드는 Paper 처럼 경고만 하고 참)의 결과로 끝낸다. 던지면 예외로 끝난다.
     */
    private CompletableFuture<Boolean> teleportAsyncDetached(org.domi.furnace.compat.nms.DetachedEntityHandle d, Location location) {
        if (location == null) throw new IllegalArgumentException("location");
        location.checkFinite();
        Location to = location.clone();   // 부른 뒤 바뀌어도 영향 없게
        org.bukkit.World dest = java.util.Objects.requireNonNull(to.getWorld(), "world");
        var box = getBoundingBox();
        double halfW = (box.getMaxX() - box.getMinX()) / 2;
        int minX = (int) Math.floor(to.getX() - halfW) >> 4, maxX = (int) Math.floor(to.getX() + halfW) >> 4;
        int minZ = (int) Math.floor(to.getZ() - halfW) >> 4, maxZ = (int) Math.floor(to.getZ() + halfW) >> 4;
        java.util.List<CompletableFuture<?>> loads = new java.util.ArrayList<>();
        for (int cx = minX; cx <= maxX; cx++) for (int cz = minZ; cz <= maxZ; cz++) loads.add(dest.getChunkAtAsync(cx, cz, true));
        CompletableFuture<Boolean> ret = new CompletableFuture<>();
        CompletableFuture.allOf(loads.toArray(new CompletableFuture<?>[0])).whenComplete((v, failure) -> {
            if (failure != null) {
                ret.completeExceptionally(failure);
                return;
            }
            // Paper 는 칸이 읽힌 뒤 메인 스레드에서 teleport(이벤트 포함)를 부른다 — 전역 스레드로 넘겨 주 스레드 구간으로 돌린다(칸 읽기 스레드에서 플러그인 이벤트가 나가지 않게)
            org.domi.furnace.api.Furnace.server().scheduler().global().execute(() -> {
                try (var primary = org.domi.furnace.compat.thread.PrimaryThread.enter()) {
                    ret.complete(teleportDetached(d, to));
                } catch (Throwable t) {
                    DETACHED_LOG.log(System.Logger.Level.ERROR, "Failed to teleport entity " + this + ": " + t, t);
                    ret.completeExceptionally(t);
                }
            });
        });
        return ret;
    }

    /**
     * Paper 와 같은 결과 규칙: 사라졌거나 승객이 타고 있거나 플레이어의 PlayerTeleportEvent 가 취소됐으면 false, 아니면 탈것에서 내리고 옮겨 true.
     * 엔티티를 가진 region 스레드(플레이어는 어느 스레드나)에서는 곧바로 진짜 결과를 돌려준다. 그 스레드가 아니면(Paper 라면 주 스레드가
     * 아니라는 오류인 호출) 옮기기를 맡기고 핸들이 아직 살아 있으면 true — 결과가 필요하면 teleportAsync.
     */
    @Override
    public boolean teleport(Location location) { return teleport(location, org.bukkit.event.player.PlayerTeleportEvent.TeleportCause.PLUGIN); }

    /** TeleportFlag → Entity.TP_* 비트. */
    private static int flagBits(io.papermc.paper.entity.TeleportFlag[] flags) {
        int bits = 0;
        for (var f : flags) {
            if (f == io.papermc.paper.entity.TeleportFlag.EntityState.RETAIN_VEHICLE) bits |= org.domi.furnace.api.entity.Entity.TP_RETAIN_VEHICLE;
            else if (f == io.papermc.paper.entity.TeleportFlag.EntityState.RETAIN_PASSENGERS) bits |= org.domi.furnace.api.entity.Entity.TP_RETAIN_PASSENGERS;
            else if (f == io.papermc.paper.entity.TeleportFlag.EntityState.RETAIN_OPEN_INVENTORY) bits |= org.domi.furnace.api.entity.Entity.TP_RETAIN_OPEN_INVENTORY;
            else if (f == io.papermc.paper.entity.TeleportFlag.Relative.VELOCITY_X) bits |= org.domi.furnace.api.entity.Entity.TP_RELATIVE_VELOCITY_X;
            else if (f == io.papermc.paper.entity.TeleportFlag.Relative.VELOCITY_Y) bits |= org.domi.furnace.api.entity.Entity.TP_RELATIVE_VELOCITY_Y;
            else if (f == io.papermc.paper.entity.TeleportFlag.Relative.VELOCITY_Z) bits |= org.domi.furnace.api.entity.Entity.TP_RELATIVE_VELOCITY_Z;
            else if (f == io.papermc.paper.entity.TeleportFlag.Relative.VELOCITY_ROTATION) bits |= org.domi.furnace.api.entity.Entity.TP_RELATIVE_VELOCITY_ROTATION;
        }
        return bits;
    }

    @Override
    public boolean teleport(Location location, org.bukkit.event.player.PlayerTeleportEvent.TeleportCause cause, io.papermc.paper.entity.TeleportFlag... teleportFlags) {
        if (location == null) throw new IllegalArgumentException("location cannot be null");
        int bits = flagBits(teleportFlags);
        if (bits == 0 || handle instanceof org.domi.furnace.compat.nms.DetachedEntityHandle d && d.stillDetached()) return teleport(location, cause);
        var to = Compat.location(location);
        try {
            return handle.teleportNow(to, cause.name(), bits);
        } catch (org.domi.furnace.api.concurrent.ThreadOwnershipException notOwner) {
            handle.teleport(to, cause.name(), bits);
            return handle.isValid();
        }
    }

    @Override
    public CompletableFuture<Boolean> teleportAsync(Location location, org.bukkit.event.player.PlayerTeleportEvent.TeleportCause cause, io.papermc.paper.entity.TeleportFlag... teleportFlags) {
        int bits = flagBits(teleportFlags);
        if (bits == 0 || handle instanceof org.domi.furnace.compat.nms.DetachedEntityHandle d && d.stillDetached()) return teleportAsyncWithCause(location, cause);
        return handle.teleport(Compat.location(location), cause.name(), bits);
    }

    @Override
    public boolean teleport(Location location, org.bukkit.event.player.PlayerTeleportEvent.TeleportCause cause) {
        if (location == null) throw new IllegalArgumentException("location cannot be null");
        if (handle instanceof org.domi.furnace.compat.nms.DetachedEntityHandle d && d.stillDetached()) return teleportDetached(d, location);
        var to = Compat.location(location);
        try {
            return handle.teleportNow(to, cause.name());
        } catch (org.domi.furnace.api.concurrent.ThreadOwnershipException notOwner) {
            handle.teleport(to, cause.name());
            return handle.isValid();
        }
    }

    /**
     * Paper {@code CraftEntity#teleport} 를 아직 월드에 없는 엔티티에 그대로: 승객이 있거나 지워졌으면 거짓, {@code EntityTeleportEvent}(이벤트가 위치를 바꿀 수 있고
     * 취소하면 거짓), 탈것에서 내리고(월드 밖끼리 태운 것도) {@code moveTo} 와 머리 각도를 맞춘다(shim 이 기록해 넣을 때 재생). 다른 월드로는 옮길 수 없다(Paper 는 {@code changeDimension} 이 새 엔티티를
     * 만드는 월드의 일이라 월드 밖 엔티티에는 UnsupportedFeature).
     */
    private static final System.Logger DETACHED_LOG = System.getLogger("FurnaceCompat");

    private boolean teleportDetached(org.domi.furnace.compat.nms.DetachedEntityHandle d, Location location) {
        location.checkFinite();
        var nms = getHandle();
        if (nms.isRemoved()) return false;   // Paper: 지워졌으면 늘 거짓(다른 월드·탑승보다 먼저)
        if (d.isVehicle()) return false;   // Paper: 승객이 있으면 거짓(RETAIN_PASSENGERS 가 아니면)
        var event = new org.bukkit.event.entity.EntityTeleportEvent(this, getLocation(), location);
        org.bukkit.Bukkit.getPluginManager().callEvent(event);
        if (event.isCancelled() || event.getTo() == null) return false;
        location = event.getTo();
        d.dismount();   // Paper: 탈것에 타 있으면 내리고 옮긴다
        if (location.getWorld() != null && !location.getWorld().equals(getWorld())) {
            // Paper: 다른 월드는 changeDimension 에 맡기는데, 월드에 들어 있지 않은(valid 가 아닌) 엔티티는 "Illegal Entity Teleport" 경고만 남기고 아무것도 옮기지 않는다.
            // CraftEntity#teleport 는 그 결과를 보지 않고 참을 돌려준다.
            DETACHED_LOG.log(System.Logger.Level.WARNING, "Illegal Entity Teleport " + this + " to " + location.getWorld().getName() + ":" + location.getX() + ", " + location.getY() + ", " + location.getZ());
            return true;
        }
        nms.snapTo(location.getX(), location.getY(), location.getZ(), location.getYaw(), location.getPitch());
        nms.setYHeadRot(location.getYaw());   // SPIGOT-619: 머리 각도도 맞춘다
        return true;
    }

    /** 종류는 엔티티가 사는 동안 안 바뀐다 — 처음 한 번만 문자열을 정규화해 찾고 객체에 붙여 둔다(T-078). 없는 종류는 붙이지 않고 매번 같은 예외. */
    private volatile org.bukkit.entity.EntityType kind;

    @Override
    public org.bukkit.entity.EntitySnapshot createSnapshot() { return CraftEntitySnapshot.create(this); }

    /** Paper CraftEntity#copy(level): 위치·UUID 를 뺀 저장 태그로 새 엔티티(승객까지). */
    private net.minecraft.world.entity.Entity copy(net.minecraft.world.level.Level level) {
        var tag = new net.minecraft.nbt.CompoundTag();
        getHandle().furnaceSaveAsPassenger(tag, false, true, true);
        return net.minecraft.world.entity.EntityType.loadEntityRecursive(tag, level, net.minecraft.world.entity.EntitySpawnReason.LOAD, java.util.function.Function.identity());
    }

    @Override
    public org.bukkit.entity.Entity copy() {
        var copy = copy(getHandle().level());
        com.google.common.base.Preconditions.checkArgument(copy != null, "Error creating new entity.");
        return copy.getBukkitEntity();
    }

    @Override
    public org.bukkit.entity.Entity copy(Location location) {
        com.google.common.base.Preconditions.checkArgument(location.getWorld() != null, "Location has no world");
        var level = ((org.bukkit.craftbukkit.CraftWorld) location.getWorld()).getHandle();
        var copy = copy(level);
        com.google.common.base.Preconditions.checkArgument(copy != null, "Error creating new entity.");
        copy.setPos(location.getX(), location.getY(), location.getZ());
        level.addFreshEntityWithPassengers(copy, org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason.CUSTOM);   // World#addEntity
        return copy.getBukkitEntity();
    }

    @Override
    public String getAsString() {
        var tag = new net.minecraft.nbt.CompoundTag();
        return getHandle().furnaceSaveAsPassenger(tag, false, false, false) ? tag.toString() : null;
    }

    /**
     * Paper: 월드·자리·방향을 넣고, 아직 월드에 없으면 스폰한다. 이미 월드에 있는 엔티티는 false 이고, Paper 는 이때도 자리를 바꿔 버리지만(다른 월드면
     * 엔티티가 망가진다) 여기서는 건드리지 않는다.
     */
    @Override
    public boolean spawnAt(Location location, org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason reason) {
        com.google.common.base.Preconditions.checkNotNull(location, "location cannot be null");
        com.google.common.base.Preconditions.checkNotNull(reason, "reason cannot be null");
        var nms = getHandle();
        if (!nms.furnaceNotInWorld()) return false;
        nms.setPos(location.getX(), location.getY(), location.getZ());
        nms.setYRot(location.getYaw());   // setRot(yaw, pitch)
        nms.setXRot(location.getPitch());
        return ((org.bukkit.craftbukkit.CraftWorld) location.getWorld()).getHandle().addFreshEntity(nms, reason);
    }

    @Override
    public boolean collidesAt(Location location) {
        return st(s -> s.collidesAt(location.getX(), location.getY(), location.getZ()), false, "Entity#collidesAt");
    }

    @Override
    public boolean wouldCollideUsing(org.bukkit.util.BoundingBox b) {
        var box = new org.domi.furnace.api.world.Aabb(b.getMinX(), b.getMinY(), b.getMinZ(), b.getMaxX(), b.getMaxY(), b.getMaxZ());
        return st(s -> s.collidesIn(box), false, "Entity#wouldCollideUsing");
    }

    @Override
    public void broadcastHurtAnimation(java.util.Collection<org.bukkit.entity.Player> players) {
        com.google.common.base.Preconditions.checkArgument(!players.contains(this), "Cannot broadcast hurt animation to self without a yaw");
        for (org.bukkit.entity.Player p : players) ((CraftPlayer) p).sendHurtAnimation(0.0F, this);
    }

    @Override
    public org.bukkit.Sound getSwimSound() { return sound(st(org.domi.furnace.api.entity.EntityValues::swimSound, "minecraft:entity.generic.swim", "Entity#getSwimSound")); }

    @Override
    public org.bukkit.Sound getSwimSplashSound() {
        return sound(st(org.domi.furnace.api.entity.EntityValues::swimSplashSound, "minecraft:entity.generic.splash", "Entity#getSwimSplashSound"));
    }

    @Override
    public org.bukkit.Sound getSwimHighSpeedSplashSound() {
        return sound(st(org.domi.furnace.api.entity.EntityValues::swimHighSpeedSplashSound, "minecraft:entity.generic.splash", "Entity#getSwimHighSpeedSplashSound"));
    }

    private static org.bukkit.Sound sound(String key) { return org.bukkit.Sound.byKey(org.bukkit.NamespacedKey.fromString(key)); }

    @Override
    public net.kyori.adventure.text.Component teamDisplayName() {
        Text t = st(org.domi.furnace.api.entity.EntityValues::teamDisplayName, null, "Entity#teamDisplayName");
        return t == null ? name() : org.domi.furnace.compat.paper.AdventureBridge.component(t);
    }

    @Override
    public org.bukkit.entity.EntityType getType() {
        org.bukkit.entity.EntityType t = kind;
        if (t != null) return t;
        String key = handle.type();
        t = org.bukkit.entity.EntityType.fromKey(key);
        if (t == null) t = org.bukkit.entity.EntityType.UNKNOWN;   // Paper 처럼 enum 에 없는 종류(플러그인이 더한 엔티티)
        return kind = t;
    }

    /** 소유 스레드면 지금 충돌 상자, 아니면(또는 상태 손잡이가 없는 플레이어면) 핸들의 상자(플레이어는 최근 값). */
    private org.domi.furnace.api.world.Aabb currentBox() {
        if (!EntityStates.live(handle)) return handle.boundingBox();   // 소유 스레드가 아니거나 상태 손잡이가 없는 플레이어: 예외 없이 핸들 값
        try {
            return EntityStates.read(handle, EntityState.class, EntityState::boundingBox, handle.boundingBox(), "Entity#getBoundingBox");
        } catch (org.domi.furnace.api.concurrent.ThreadOwnershipException | UnsupportedFeature notNow) {
            return handle.boundingBox();
        }
    }

    @Override
    public org.bukkit.util.BoundingBox getBoundingBox() {
        var b = currentBox();
        return new org.bukkit.util.BoundingBox(b.minX(), b.minY(), b.minZ(), b.maxX(), b.maxY(), b.maxZ());
    }

    @Override
    public java.util.List<org.bukkit.entity.Entity> getNearbyEntities(double x, double y, double z) {
        var found = handle.world().entitiesInBoxNow(currentBox().inflate(x, y, z));
        java.util.List<org.bukkit.entity.Entity> out = new java.util.ArrayList<>(found.size());
        for (var e : found) {
            if (!e.uniqueId().equals(handle.uniqueId())) out.add(Compat.entity(e));
        }
        return out;
    }

    @Override
    public void setCustomName(String name) {
        if (name != null && name.length() > 256) name = name.substring(0, 256);   // Paper 의 길이 제한
        Text text = name == null || name.isEmpty() ? null : Compat.text(name);
        EntityStates.write(handle, EntityState.class, s -> s.setCustomName(text), "Entity#setCustomName");
    }

    @Override
    public boolean isCustomNameVisible() { return EntityStates.read(handle, EntityState.class, EntityState::isCustomNameVisible, false, "Entity#isCustomNameVisible"); }

    @Override
    public void setCustomNameVisible(boolean flag) { EntityStates.write(handle, EntityState.class, s -> s.setCustomNameVisible(flag), "Entity#setCustomNameVisible"); }

    @Override
    public boolean hasGravity() { return EntityStates.read(handle, EntityState.class, s -> !s.isNoGravity(), true, "Entity#hasGravity"); }

    @Override
    public void setGravity(boolean gravity) { EntityStates.write(handle, EntityState.class, s -> s.setNoGravity(!gravity), "Entity#setGravity"); }

    @Override
    public boolean isInvulnerable() { return EntityStates.read(handle, EntityState.class, EntityState::isInvulnerable, false, "Entity#isInvulnerable"); }

    @Override
    public void setInvulnerable(boolean flag) { EntityStates.write(handle, EntityState.class, s -> s.setInvulnerable(flag), "Entity#setInvulnerable"); }

    @Override
    public int getFireTicks() { return EntityStates.read(handle, EntityState.class, EntityState::fireTicks, 0, "Entity#getFireTicks"); }

    @Override
    public void setFireTicks(int ticks) { EntityStates.write(handle, EntityState.class, s -> s.setFireTicks(ticks), "Entity#setFireTicks"); }

    /** Paper 는 바닐라 Entity.tags 집합 그 자체를 준다 — 여기서는 더하기·빼기가 엔티티로 가는 보기(읽기는 그때의 태그). */
    @Override
    public java.util.Set<String> getScoreboardTags() { return new org.domi.furnace.compat.paper.ScoreboardTagView(this::scoreboardTagsNow, this::addScoreboardTag, this::removeScoreboardTag); }

    @Override
    public boolean addScoreboardTag(String tag) { return EntityStates.change(handle, EntityState.class, s -> s.addTag(tag), false, "Entity#addScoreboardTag"); }

    @Override
    public boolean removeScoreboardTag(String tag) { return EntityStates.change(handle, EntityState.class, s -> s.removeTag(tag), false, "Entity#removeScoreboardTag"); }

    /** 지금 태그 사본(사라졌으면 빈 집합). 플레이어는 CraftPlayer 가 덮는다. */
    protected java.util.Set<String> scoreboardTagsNow() {
        return EntityStates.read(handle, EntityState.class, EntityState::tags, java.util.Set.of(), "Entity#getScoreboardTags");
    }

    @Override
    public boolean isSilent() { return EntityStates.read(handle, EntityState.class, EntityState::isSilent, false, "Entity#isSilent"); }

    @Override
    public void setSilent(boolean flag) { EntityStates.write(handle, EntityState.class, s -> s.setSilent(flag), "Entity#setSilent"); }

    // ---- 자세(Paper getPose·setPose(pose, fixed)·hasFixedPose — 바닐라 Pose 번호 = Bukkit 순서)

    /** 소유 스레드면 지금 값, 아니면 핸들 시점 값(플레이어는 최근 값). */
    @Override
    public org.bukkit.entity.Pose getPose() {
        org.domi.furnace.api.entity.Pose p = EntityStates.live(handle) ? EntityStates.read(handle, EntityState.class, EntityState::pose, handle.pose(), "Entity#getPose") : handle.pose();
        return org.bukkit.entity.Pose.values()[p.id()];
    }

    /** 소유 스레드면 곧바로(Paper 와 같다), 아니면 소유 스레드로 예약. 플레이어는 보이는 자세 고정·풀기. */
    @Override
    public void setPose(org.bukkit.entity.Pose pose, boolean fixed) {
        java.util.Objects.requireNonNull(pose, "Pose cannot be null");
        var p = org.domi.furnace.api.entity.Pose.byId(pose.ordinal());
        if (handle instanceof org.domi.furnace.api.entity.Player) handle.setPose(p, fixed);
        else EntityStates.write(handle, EntityState.class, s -> s.setPose(p, fixed), "Entity#setPose");
    }

    /** 소유 스레드면 지금 값, 아니면 핸들 시점 값. */
    @Override
    public boolean hasFixedPose() {
        return EntityStates.live(handle) ? EntityStates.read(handle, EntityState.class, EntityState::fixedPose, handle.fixedPose(), "Entity#hasFixedPose") : handle.fixedPose();
    }

    /** Paper isCurrentlyGlowing: 발광 태그, 살아 있으면 발광 효과도. */
    @Override
    public boolean isGlowing() {
        return EntityStates.read(handle, EntityState.class, s -> s.hasGlowingTag()
                || s instanceof org.domi.furnace.api.entity.LivingEntityState l && l.effect("minecraft:glowing").isPresent(), false, "Entity#isGlowing");
    }

    @Override
    public void setGlowing(boolean flag) { EntityStates.write(handle, EntityState.class, s -> s.setGlowingTag(flag), "Entity#setGlowing"); }

    @Override
    public void playEffect(org.bukkit.EntityEffect type) {
        if (type == null) throw new IllegalArgumentException("Type cannot be null");
        if (type.getApplicableClasses().stream().anyMatch(c -> c.isInstance(this))) stWrite(s -> s.playEntityEvent(type.getData()), "Entity#playEffect");
    }

    @Override
    public boolean isVisibleByDefault() { return org.domi.furnace.api.Furnace.server().entityViews().isVisibleByDefault(handle); }

    @Override
    public void setVisibleByDefault(boolean visible) { org.domi.furnace.api.Furnace.server().entityViews().setVisibleByDefault(null, handle, visible); }

    // ---- 탑승

    @Override
    public java.util.List<org.bukkit.entity.Entity> getPassengers() {
        if (handle instanceof org.domi.furnace.api.entity.Player p) {   // 플레이어는 상태 손잡이 없이
            java.util.List<org.bukkit.entity.Entity> out = new java.util.ArrayList<>();
            for (var r : p.passengers()) out.add(Compat.entity(r));
            return out;
        }
        return EntityStates.read(handle, EntityState.class, s -> {
            java.util.List<org.bukkit.entity.Entity> out = new java.util.ArrayList<>();
            for (var p : s.passengers()) out.add(Compat.entity(p));
            return out;
        }, new java.util.ArrayList<>(), "Entity#getPassengers");
    }

    @Override
    public boolean addPassenger(org.bukkit.entity.Entity passenger) {
        if (passenger == null) throw new IllegalArgumentException("Entity passenger cannot be null");
        if (this.equals(passenger)) throw new IllegalArgumentException("Entity cannot ride itself.");
        var p = furnace(passenger);
        if (handle instanceof org.domi.furnace.api.entity.Player self) return self.addPassenger(p);
        return EntityStates.change(handle, EntityState.class, s -> s.addPassenger(p), false, "Entity#addPassenger");
    }

    @Override
    public boolean removePassenger(org.bukkit.entity.Entity passenger) {
        if (passenger == null) throw new IllegalArgumentException("Entity passenger cannot be null");
        var p = furnace(passenger);
        // Paper 는 승객 쪽 stopRiding 을 부르고 늘 true — 그 승객이 다른 탈것에 타 있어도 내린다
        if (p instanceof org.domi.furnace.api.entity.Player rider) {
            try {
                rider.leaveVehicle();
            } catch (org.domi.furnace.api.concurrent.ThreadOwnershipException notOwner) {   // 결과가 필요 없다 — 그 플레이어의 스레드로 예약
                rider.entityScheduler().execute(rider::leaveVehicle, null, 1L);
            }
            return true;
        }
        EntityStates.write(p, EntityState.class, EntityState::leaveVehicle, "Entity#removePassenger");
        return true;
    }

    @Override
    public boolean isEmpty() {
        if (handle instanceof org.domi.furnace.api.entity.Player p) return p.passengers().isEmpty();
        return EntityStates.read(handle, EntityState.class, s -> s.passengers().isEmpty(), true, "Entity#isEmpty");
    }

    @Override
    public boolean eject() {
        if (handle instanceof org.domi.furnace.api.entity.Player p) return p.ejectPassengers();
        return EntityStates.change(handle, EntityState.class, EntityState::ejectPassengers, false, "Entity#eject");
    }

    @Override
    public org.bukkit.entity.Entity getVehicle() {
        if (handle instanceof org.domi.furnace.api.entity.Player p) return p.vehicle().map(Compat::entity).orElse(null);   // 플레이어는 상태 손잡이 없이
        return EntityStates.read(handle, EntityState.class, s -> s.vehicle().map(Compat::entity).orElse(null), null, "Entity#getVehicle");
    }

    @Override
    public boolean isInsideVehicle() {
        if (handle instanceof org.domi.furnace.api.entity.Player p) return p.vehicle().isPresent();
        return EntityStates.read(handle, EntityState.class, s -> s.vehicle().isPresent(), false, "Entity#isInsideVehicle");
    }

    @Override
    public boolean leaveVehicle() {
        if (handle instanceof org.domi.furnace.api.entity.Player p) return p.leaveVehicle();
        return EntityStates.change(handle, EntityState.class, EntityState::leaveVehicle, false, "Entity#leaveVehicle");
    }

    // ---- Paper Entity 값(바닐라·Paper 필드 — 소유 스레드면 지금 값, 쓰기는 소유 스레드로)

    /** 값 읽기: 플레이어는 핸들이 곧 값, 그 밖은 소유 스레드의 상태 손잡이. */
    private <T> T st(java.util.function.Function<org.domi.furnace.api.entity.EntityValues, T> f, T dflt, String what) {
        if (handle instanceof org.domi.furnace.api.entity.Player p) return f.apply(p);
        return EntityStates.read(handle, EntityState.class, f, dflt, what);
    }

    private void stWrite(java.util.function.Consumer<org.domi.furnace.api.entity.EntityValues> f, String what) {
        if (handle instanceof org.domi.furnace.api.entity.Player p) f.accept(p);
        else EntityStates.write(handle, EntityState.class, f, what);
    }

    @Override
    public double getX() { return getLocation().getX(); }

    @Override
    public double getY() { return getLocation().getY(); }

    @Override
    public double getZ() { return getLocation().getZ(); }

    @Override
    public float getYaw() { return getLocation().getYaw(); }

    @Override
    public float getPitch() { return getLocation().getPitch(); }

    /** Paper: 유한한지 보고 정규화한 뒤 몸·지난 방향·머리 방향. */
    @Override
    public void setRotation(float yaw, float pitch) {
        org.bukkit.util.NumberConversions.checkFinite(pitch, "pitch not finite");
        org.bukkit.util.NumberConversions.checkFinite(yaw, "yaw not finite");
        float y = Location.normalizeYaw(yaw), x = Location.normalizePitch(pitch);
        stWrite(s -> s.setRotation(y, x), "Entity#setRotation");
    }

    @Override
    public double getHeight() { return st(EntityValues::bbHeight, 0.0F, "Entity#getHeight"); }

    @Override
    public double getWidth() { return st(EntityValues::bbWidth, 0.0F, "Entity#getWidth"); }

    /** Paper: CraftBlock.notchToBlockFace(getMotionDirection()). */
    @Override
    public org.bukkit.block.BlockFace getFacing() {
        int d = st(EntityValues::motionDirection, 3, "Entity#getFacing");
        return switch (d) {
            case 0 -> org.bukkit.block.BlockFace.DOWN;
            case 1 -> org.bukkit.block.BlockFace.UP;
            case 2 -> org.bukkit.block.BlockFace.NORTH;
            case 3 -> org.bukkit.block.BlockFace.SOUTH;
            case 4 -> org.bukkit.block.BlockFace.WEST;
            case 5 -> org.bukkit.block.BlockFace.EAST;
            default -> org.bukkit.block.BlockFace.SELF;
        };
    }

    /** Paper: PistonMoveReaction.getById(바닐라 PushReaction 순서) — 엔티티는 NORMAL(MOVE) 아니면 IGNORE. */
    @Override
    public org.bukkit.block.PistonMoveReaction getPistonMoveReaction() {
        return st(EntityValues::ignoresPistonPush, false, "Entity#getPistonMoveReaction") ? org.bukkit.block.PistonMoveReaction.IGNORE : org.bukkit.block.PistonMoveReaction.MOVE;
    }

    @Override
    public boolean isOnGround() { return st(EntityValues::onGround, false, "Entity#isOnGround"); }

    @Override
    public boolean isInWater() { return st(EntityValues::inWater, false, "Entity#isInWater"); }

    @Override
    public boolean isInRain() { return st(EntityValues::inRain, false, "Entity#isInRain"); }

    @Override
    public boolean isInBubbleColumn() { return st(EntityValues::inBubbleColumn, false, "Entity#isInBubbleColumn"); }

    @Override
    public boolean isInWaterOrRain() { return st(s -> s.inWater() || s.inRain(), false, "Entity#isInWaterOrRain"); }

    @Override
    public boolean isInWaterOrBubbleColumn() { return st(s -> s.inWater() || s.inBubbleColumn(), false, "Entity#isInWaterOrBubbleColumn"); }

    @Override
    public boolean isInWaterOrRainOrBubbleColumn() { return st(s -> s.inWater() || s.inRain() || s.inBubbleColumn(), false, "Entity#isInWaterOrRainOrBubbleColumn"); }

    @Override
    public boolean isInLava() { return st(EntityValues::inLava, false, "Entity#isInLava"); }

    @Override
    public boolean isUnderWater() { return st(EntityValues::underWater, false, "Entity#isUnderWater"); }

    @Override
    public boolean isInPowderedSnow() { return st(EntityValues::inPowderSnow, false, "Entity#isInPowderedSnow"); }

    @Override
    public int getTicksLived() { return st(EntityValues::ticksLived, 0, "Entity#getTicksLived"); }

    @Override
    public void setTicksLived(int value) {
        if (value <= 0) throw new IllegalArgumentException(String.format("Age value (%s) must be greater than 0", value));
        stWrite(s -> s.setTicksLived(value), "Entity#setTicksLived");
    }

    @Override
    public float getFallDistance() { return st(EntityValues::fallDistance, 0.0F, "Entity#getFallDistance"); }

    @Override
    public void setFallDistance(float distance) { stWrite(s -> s.setFallDistance(distance), "Entity#setFallDistance"); }

    @Override
    public int getPortalCooldown() { return st(EntityValues::portalCooldown, 0, "Entity#getPortalCooldown"); }

    @Override
    public void setPortalCooldown(int cooldown) { stWrite(s -> s.setPortalCooldown(cooldown), "Entity#setPortalCooldown"); }

    @Override
    public int getFreezeTicks() { return st(EntityValues::ticksFrozen, 0, "Entity#getFreezeTicks"); }

    @Override
    public void setFreezeTicks(int ticks) {
        if (ticks < 0) throw new IllegalArgumentException(String.format("Ticks (%s) cannot be less than 0", ticks));
        stWrite(s -> s.setTicksFrozen(ticks), "Entity#setFreezeTicks");
    }

    /** 바닐라 getTicksRequiredToFreeze = 140. */
    @Override
    public int getMaxFreezeTicks() { return 140; }

    @Override
    public boolean isFrozen() { return getFreezeTicks() >= getMaxFreezeTicks(); }

    @Override
    public void lockFreezeTicks(boolean locked) { stWrite(s -> s.setFreezeLocked(locked), "Entity#lockFreezeTicks"); }

    @Override
    public boolean isFreezeTickingLocked() { return st(EntityValues::freezeLocked, false, "Entity#isFreezeTickingLocked"); }

    @Override
    public int getMaxFireTicks() { return st(EntityValues::fireImmuneTicks, 1, "Entity#getMaxFireTicks"); }

    @Override
    public boolean isVisualFire() { return st(EntityValues::visualFire, false, "Entity#isVisualFire"); }

    @Override
    public void setVisualFire(boolean fire) { stWrite(s -> s.setVisualFire(fire), "Entity#setVisualFire"); }

    @Override
    public boolean isInvisible() { return st(EntityValues::isInvisible, false, "Entity#isInvisible"); }

    @Override
    public void setInvisible(boolean invisible) { stWrite(s -> s.setInvisible(invisible), "Entity#setInvisible"); }

    @Override
    public boolean isPersistent() { return st(EntityValues::persistent, true, "Entity#isPersistent"); }

    @Override
    public void setPersistent(boolean persistent) { stWrite(s -> s.setPersistent(persistent), "Entity#setPersistent"); }

    @Override
    public boolean hasNoPhysics() {
        var h = handle;
        if (h instanceof org.domi.furnace.api.entity.Player) return h.noPhysics();
        return EntityStates.read(h, EntityState.class, EntityState::noPhysics, false, "Entity#hasNoPhysics");
    }

    @Override
    public void setNoPhysics(boolean noPhysics) {
        var h = handle;
        if (h instanceof org.domi.furnace.api.entity.Player) h.setNoPhysics(noPhysics);
        else EntityStates.write(h, EntityState.class, s -> s.setNoPhysics(noPhysics), "Entity#setNoPhysics");
    }

    @Override
    public boolean isSneaking() { return st(EntityValues::sneaking, false, "Entity#isSneaking"); }

    @Override
    public void setSneaking(boolean sneak) { stWrite(s -> s.setSneaking(sneak), "Entity#setSneaking"); }

    @Override
    @Deprecated
    public org.bukkit.entity.Entity getPassenger() {
        var list = getPassengers();
        return list.isEmpty() ? null : list.get(0);
    }

    /** Paper: 자기 자신은 안 되고, 있던 승객을 내린 뒤 강제 없이 태운다(바닐라 startRiding(vehicle)). */
    @Override
    @Deprecated
    public boolean setPassenger(org.bukkit.entity.Entity passenger) {
        if (this.equals(passenger)) throw new IllegalArgumentException("Entity cannot ride itself.");
        if (!isEmpty()) eject();
        CraftEntity c = (CraftEntity) passenger;
        return c.getHandle().startRiding(getHandle());
    }

    @Override
    public boolean teleport(org.bukkit.entity.Entity destination) { return teleport(destination.getLocation()); }

    @Override
    public boolean teleport(org.bukkit.entity.Entity destination, org.bukkit.event.player.PlayerTeleportEvent.TeleportCause cause) {
        return teleport(destination.getLocation(), cause);
    }

    static org.domi.furnace.api.entity.Entity furnace(org.bukkit.entity.Entity e) {
        if (e instanceof CraftEntity c) return c.furnaceHandle();
        throw new IllegalArgumentException("Entity implementation unknown to Furnace: " + e.getClass().getName());
    }

    // ---- 메타데이터(메모리에만 — Paper 처럼 엔티티는 UUID, 플레이어는 이름으로 가른다)

    @Override
    public void setMetadata(String metadataKey, MetadataValue newMetadataValue) {
        if (this instanceof org.bukkit.entity.Player p) Compat.playerMetadata().setMetadata(p, metadataKey, newMetadataValue);
        else Compat.entityMetadata().setMetadata(this, metadataKey, newMetadataValue);
    }

    @Override
    public java.util.List<MetadataValue> getMetadata(String metadataKey) {
        return this instanceof org.bukkit.entity.Player p ? Compat.playerMetadata().getMetadata(p, metadataKey) : Compat.entityMetadata().getMetadata(this, metadataKey);
    }

    @Override
    public boolean hasMetadata(String metadataKey) {
        return this instanceof org.bukkit.entity.Player p ? Compat.playerMetadata().hasMetadata(p, metadataKey) : Compat.entityMetadata().hasMetadata(this, metadataKey);
    }

    @Override
    public void removeMetadata(String metadataKey, Plugin owningPlugin) {
        if (this instanceof org.bukkit.entity.Player p) Compat.playerMetadata().removeMetadata(p, metadataKey, owningPlugin);
        else Compat.entityMetadata().removeMetadata(this, metadataKey, owningPlugin);
    }

    /** Paper CraftEntity.persistentDataContainer 처럼 엔티티당 하나 — 부를 때마다 같은 객체. */
    @Override
    public org.bukkit.craftbukkit.persistence.CraftPersistentDataContainer getPersistentDataContainer() {   // Paper 와 같은 좁은 반환형
        if (twinOf != null) return twinOf.getPersistentDataContainer();
        org.bukkit.craftbukkit.persistence.CraftPersistentDataContainer c = pdc;
        if (c == null) {
            synchronized (this) {
                if ((c = pdc) == null) pdc = c = org.domi.furnace.compat.paper.PdcViews.craft(new EntityPdc(() -> handle));
            }
        }
        return c;
    }

    private volatile org.bukkit.craftbukkit.persistence.CraftPersistentDataContainer pdc;

    @Override
    public void remove() {
        // 아직 월드에 없는 엔티티: Paper CraftEntity#remove 와 같다 — discard(생성 중이면 원인 없음, 아니면 PLUGIN → 지우기 직전 EntityRemoveEvent)
        if (handle instanceof org.domi.furnace.compat.nms.DetachedEntityHandle d && d.stillDetached()) {
            var nms = getHandle();
            org.domi.furnace.compat.nms.NmsEntityFields.pluginRemoved(nms, true);
            nms.discard(nms.furnaceGenerationField() ? null : org.bukkit.event.entity.EntityRemoveEvent.Cause.PLUGIN);
            return;
        }
        // 소유 스레드면 곧바로 지운다(Paper 처럼 바로 뒤의 isValid 가 false), 아니면 소유 스레드로 예약. 플레이어는 상태 손잡이가 없어 핸들 경로
        try {
            EntityStates.write(handle, EntityState.class, EntityState::remove, "Entity#remove");
        } catch (UnsupportedFeature noState) {
            handle.remove();
        }
    }

    // ---- CommandSender / Permissible: 플레이어가 아닌 엔티티는 메시지를 받지 않고 권한이 없다(Bukkit 과 같다)

    @Override
    public void sendMessage(String message) {}

    @Override
    public void sendMessage(String... messages) {}

    @Override
    public Server getServer() { return org.bukkit.Bukkit.getServer(); }

    /** 이름 없는 몹의 기본 이름 — 종류 키만으로 정해지므로 처음 한 번만 만든다(T-078). */
    private volatile String defaultName;

    @Override
    public String getName() {
        String custom = getCustomName();
        if (custom != null) return custom;
        String d = defaultName;
        if (d == null) defaultName = d = defaultName(handle.type());
        return d;
    }

    /** 종류 키 → 기본 이름("minecraft:iron_golem" → "Iron Golem"). */
    static String defaultName(String type) {
        String path = type.substring(type.indexOf(':') + 1);
        StringBuilder sb = new StringBuilder();
        for (String w : path.split("_")) {
            if (w.isEmpty()) continue;
            if (sb.length() > 0) sb.append(' ');
            sb.append(w.substring(0, 1).toUpperCase(Locale.ROOT)).append(w.substring(1));
        }
        return sb.toString();
    }

    @Override
    public boolean isOp() { return false; }

    @Override
    public void setOp(boolean value) { throw new UnsupportedOperationException("an entity cannot be an operator"); }

    @Override
    public boolean isPermissionSet(String name) { return false; }

    @Override
    public boolean hasPermission(String name) { return false; }

    @Override
    public boolean equals(Object o) { return o instanceof CraftEntity e && e.handle.uniqueId().equals(handle.uniqueId()); }

    @Override
    public int hashCode() { return handle.uniqueId().hashCode(); }

    @Override
    public String toString() { return "CraftEntity{type=" + handle.type() + ",uuid=" + handle.uniqueId() + "}"; }

    /** 바닐라 Entity#lookAt: 눈·발 자리에서 그 점을 보는 방향으로 돌린다. */
    @Override
    public void lookAt(double x, double y, double z, io.papermc.paper.entity.LookAnchor entityAnchor) {
        com.google.common.base.Preconditions.checkArgument(entityAnchor != null, "entityAnchor cannot be null");
        Location from = getLocation();
        double eye = entityAnchor == io.papermc.paper.entity.LookAnchor.EYES ? getHandle().getEyeHeight() : 0.0;
        double dx = x - from.getX(), dy = y - (from.getY() + eye), dz = z - from.getZ();
        double flat = Math.sqrt(dx * dx + dz * dz);
        float pitch = net.minecraft.util.Mth.wrapDegrees((float) -(net.minecraft.util.Mth.atan2(dy, flat) * 57.2957763671875));
        float yaw = net.minecraft.util.Mth.wrapDegrees((float) (net.minecraft.util.Mth.atan2(dz, dx) * 57.2957763671875) - 90.0F);
        setRotation(yaw, pitch);
    }
}
