package net.minecraft.world.level.saveddata.maps;

import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import org.bukkit.craftbukkit.map.CraftMapView;
import org.domi.furnace.api.internal.ChunkInternals;
import org.domi.furnace.compat.nms.NmsMapDecorationsView;

/**
 * 지도 저장 데이터(Mojang 이름 shim). 서버 지도({@code MapStore})의 **살아 있는 보기**다: {@link #colors} 는 서버 지도가 쓰는 배열 그 자체라 쓰면 바로 서버 지도가 바뀌고
 * (바닐라와 같다 — 플러그인이 공개 배열에 직접 그린다), 직접 고친 칸은 {@link #setColorsDirty}로 알려 저장 대상에 올리고 지도를 든 플레이어에게 보낸다.
 * 중심·차원·배율·추적·잠금은 Paper 처럼 MapView 가 바꿀 수 있다(서버 지도에도 반영). 표식({@link #decorations})·깃발·액자·들고 있는 사람 쓰기는 서버 지도에
 * 바로 닿는다(표식 쓰기 다리 {@code ChunkInternals.MapEdit}). 들고 있는 사람 목록(carriedBy·carriedByPlayers)은 서버 목록을 읽기만 하는 보기다.
 * <p>{@link #createFresh} 로 만든 지도는 아직 서버에 없는(번호 없는) 객체이고 {@code Level#setMapData} 로 서버에 둔 뒤 같은 배열을 공유한다.
 * {@code Level#getMapData} 는 부를 때마다 새 보기 객체를 주므로(같은 번호여도 객체가 다르다) 객체 동일성 비교는 하지 않는다.
 */
public class MapItemSavedData extends net.minecraft.world.level.saveddata.SavedData {

    public int centerX;
    public int centerZ;
    public ResourceKey<Level> dimension;
    public byte scale;
    public boolean trackingPosition;
    public boolean unlimitedTracking;
    public boolean locked;
    /** 바닐라 공개 필드: 128*128 색 바이트(서버 지도의 배열 그대로). */
    public byte[] colors;
    /** CraftBukkit 이 더한 필드. */
    public final CraftMapView mapView;
    /**
     * 바닐라 공개 필드: 표식(이름 → 표식). 서버 지도의 표식 맵의 살아 있는 보기다 — 직접 쓰기는 바닐라처럼 개수·보내기 표시를 하지 않는다
     * ({@link NmsMapDecorationsView}).
     */
    public final java.util.Map<String, MapDecoration> decorations;
    private final NmsMapCarriers carriers = new NmsMapCarriers(this);
    /** Paper 공개 필드: 깃발 표식(id → 깃발). 읽을 때마다 {@link #getBanners} 를 비춘다 — 넣고 빼는 것은 {@link #toggleBanner} 라 직접 쓰면 UnsupportedOperationException. */
    public final java.util.Map<String, MapBanner> bannerMarkers = new java.util.AbstractMap<>() {
        @Override
        public java.util.Set<java.util.Map.Entry<String, MapBanner>> entrySet() {
            var out = new java.util.LinkedHashMap<String, MapBanner>();
            for (MapBanner b : getBanners()) out.put("banner-" + b.getPos().getX() + "," + b.getPos().getY() + "," + b.getPos().getZ(), b);   // 바닐라 MapBanner#getId
            return java.util.Collections.unmodifiableMap(out).entrySet();
        }
    };
    /** 바닐라 공개 필드: 이 지도를 든 사람들. 서버 목록을 읽을 때마다 비춘다 — 넣고 빼는 것은 서버({@link #tickCarriedBy}·{@link #getHoldingPlayer})가 해서 직접 쓰면 UnsupportedOperationException. */
    public final java.util.List<HoldingPlayer> carriedBy = carriers.list();
    /** 바닐라 공개 필드: 플레이어 → 든 사람({@link #carriedBy} 와 같은 보기). */
    public final java.util.Map<net.minecraft.world.entity.player.Player, HoldingPlayer> carriedByPlayers = carriers.map();
    /** 서버에 붙기 전({@link #locked} 사본, {@link #load} 로 읽은 것)의 깃발·액자·세는 표식 수 — 붙일 때 서버 지도로 옮긴다. */
    private java.util.List<ChunkInternals.MapBannerInfo> detachedBanners = java.util.List.of();
    private java.util.List<ChunkInternals.MapFrameInfo> detachedFrames = java.util.List.of();
    private int detachedTrackedCount;

    /** CraftBukkit 이 더한 필드: 그 차원 월드의 UUID(저장할 때 채운다). */
    public java.util.UUID uniqueId;
    /** CraftBukkit 이 더한 필드: 이 지도의 이름({@code map_번호}, 아직 서버에 없으면 null). */
    public String id;

    /** 서버 지도의 번호(아직 서버에 없으면 -1). */
    private volatile int furnaceId;

    private MapItemSavedData(int id, int centerX, int centerZ, ResourceKey<Level> dimension, byte scale, boolean tracking, boolean unlimited, boolean locked, byte[] colors) {
        this.furnaceId = id;
        this.id = id < 0 ? null : "map_" + id;
        this.centerX = centerX;
        this.centerZ = centerZ;
        this.dimension = dimension;
        this.scale = scale;
        this.trackingPosition = tracking;
        this.unlimitedTracking = unlimited;
        this.locked = locked;
        this.colors = colors;
        this.decorations = new NmsMapDecorationsView(this::furnaceId);
        this.mapView = new CraftMapView(this);
    }

    /** 바닐라의 비공개 생성자: 아직 서버에 없는 빈 지도. */
    private MapItemSavedData(int centerX, int centerZ, byte scale, boolean tracking, boolean unlimited, boolean locked, ResourceKey<Level> dimension) {
        this(-1, centerX, centerZ, dimension, scale, tracking, unlimited, locked, new byte[128 * 128]);
    }

    /** 바닐라 createForClient: 받는 쪽이 만드는 빈 지도(중심 0·0, 추적 없음). 번호가 없다. */
    public static MapItemSavedData createForClient(byte scale, boolean locked, ResourceKey<Level> dimension) {
        return new MapItemSavedData(0, 0, scale, false, false, locked, dimension);
    }

    /**
     * 바닐라 load: 저장 꼴을 읽은, 아직 서버에 없는 지도(표식·깃발·액자까지). 차원은 이름이거나 옛 번호(-1·0·1), CraftBukkit 이 번호로 적은 플러그인 월드(10 이상 + UUID)다.
     */
    public static MapItemSavedData load(net.minecraft.nbt.CompoundTag tag) {
        net.minecraft.nbt.CompoundTag read = tag.copy();
        read.putString("dimension", dimensionName(tag));
        ChunkInternals.MapContents c = org.domi.furnace.compat.nms.NmsChunks.bridge().mapRead(read.furnace());
        ChunkInternals.MapInfo i = c.info();
        MapItemSavedData d = new MapItemSavedData(-1, i.centerX(), i.centerZ(), dimensionOf(i.dimension()), i.scale(), i.trackingPosition(), i.unlimitedTracking(), i.locked(), c.colors());
        for (var e : c.decorations().entrySet()) d.decorations.put(e.getKey(), NmsMapDecorationsView.toNms(e.getValue()));
        d.detachedBanners = c.banners();
        d.detachedFrames = c.frames();
        d.detachedTrackedCount = c.trackedCount();
        return d;
    }

    /** 저장 꼴의 dimension 칸을 차원 이름으로(Paper load 의 앞부분). 읽을 수 없으면 바닐라처럼 예외. */
    private static String dimensionName(net.minecraft.nbt.CompoundTag tag) {
        net.minecraft.nbt.Tag raw = tag.get("dimension");
        if (raw instanceof net.minecraft.nbt.NumericTag n) {
            int number = n.getAsInt();
            if (number >= 10) {
                long least = tag.getLong("UUIDLeast"), most = tag.getLong("UUIDMost");
                org.bukkit.World world = least != 0L && most != 0L ? org.bukkit.Bukkit.getWorld(new java.util.UUID(most, least)) : null;
                return world == null ? "bukkit:_invalidworld_" : "minecraft:" + world.getName().toLowerCase(java.util.Locale.ENGLISH);
            }
            if (number == -1) return "minecraft:the_nether";
            if (number == 0) return "minecraft:overworld";
            if (number == 1) return "minecraft:the_end";
        } else if (raw instanceof net.minecraft.nbt.StringTag s) {
            ResourceLocation name = ResourceLocation.tryParse(s.getAsString());
            if (name != null) return name.toString();
        }
        throw new IllegalArgumentException("Invalid map dimension: " + raw);
    }

    /** 바닐라 save: 이 지도의 모든 값을 tag 에 적고 그 tag 를 돌려준다. 서버에 둔 지도는 지금 서버 값이다. 월드 UUID 는 Paper 처럼 덧붙인다. */
    public net.minecraft.nbt.CompoundTag save(net.minecraft.nbt.CompoundTag tag) {
        var bridge = org.domi.furnace.compat.nms.NmsChunks.bridge();
        int id = furnaceId;
        ChunkInternals.MapContents now = id >= 0 ? bridge.mapContents(id) : null;
        if (now == null) {
            var decos = new java.util.LinkedHashMap<String, ChunkInternals.MapCursorInfo>();
            for (var e : decorations.entrySet()) decos.put(e.getKey(), NmsMapDecorationsView.toInfo(e.getValue()));
            now = new ChunkInternals.MapContents(furnaceInfo(), colors, decos, detachedBanners, detachedFrames, detachedTrackedCount);
        }
        // 겉모양(중심·차원·배율·추적·잠금)은 이 객체의 공개 필드가 바닐라 값이다
        now = new ChunkInternals.MapContents(furnaceInfo(), now.colors(), now.decorations(), now.banners(), now.frames(), now.trackedCount());
        net.minecraft.nbt.CompoundTag made = net.minecraft.nbt.CompoundTag.fromFurnace(bridge.mapWrite(now));
        for (String key : made.getAllKeys()) tag.put(key, made.get(key));
        if (uniqueId == null) {
            for (org.bukkit.World w : org.bukkit.Bukkit.getWorlds()) {
                if (((org.bukkit.craftbukkit.CraftWorld) w).getHandle().dimension() == dimension) {
                    uniqueId = w.getUID();
                    break;
                }
            }
        }
        if (uniqueId != null) {
            tag.putLong("UUIDLeast", uniqueId.getLeastSignificantBits());
            tag.putLong("UUIDMost", uniqueId.getMostSignificantBits());
        }
        return tag;
    }

    /** 바닐라 getUpdatePacket: 이 플레이어에게 아직 안 보낸 색 조각·표식(없으면 null, 든 사람이 아니어도 null). 꺼낸 것은 서버도 보낸 것으로 친다. 그 플레이어의 주인 스레드. */
    public net.minecraft.network.protocol.Packet<?> getUpdatePacket(int mapId, net.minecraft.world.entity.player.Player player) {
        int id = furnaceId;
        if (id < 0) return null;   // 서버에 없는 지도는 든 사람이 없다
        var u = org.domi.furnace.compat.nms.NmsChunks.bridge().mapTakeUpdate(id, ((net.minecraft.server.level.ServerPlayer) player).getBukkitEntity().furnaceHandle());
        if (u == null) return null;
        java.util.List<MapDecoration> decos = u.decorations() == null ? null : u.decorations().stream().map(NmsMapDecorationsView::toNms).toList();
        int[] p = u.patch();
        return new net.minecraft.network.protocol.game.ClientboundMapItemDataPacket(mapId, u.scale(), u.locked(), decos, p == null ? null : new MapPatch(p[0], p[1], p[2], p[3], u.colors()));
    }

    /** 바닐라 addClientSideDecorations: 표식을 이 목록으로 통째로 바꾸고(이름 icon-번호) 세는 표식 수를 다시 센다. */
    public void addClientSideDecorations(java.util.List<MapDecoration> icons) {
        decorations.clear();
        int tracked = 0;
        for (int i = 0; i < icons.size(); i++) {
            MapDecoration d = icons.get(i);
            decorations.put("icon-" + i, d);
            if (d.getType().shouldTrackCount()) tracked++;
        }
        int id = furnaceId;
        if (id < 0) detachedTrackedCount = tracked;
        else edit(id, new ChunkInternals.MapEdit.TrackedCount(tracked));
    }

    private static ResourceKey<Level> dimensionOf(String name) {
        return ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION, new ResourceLocation(name));
    }

    /** 번호마다 보기 하나(같은 번호는 늘 같은 객체 — 플러그인이 객체를 열쇠로 기억해도 되고, 옛 객체 쓰기가 새 지도로 가지 않는다). */
    private static final java.util.concurrent.ConcurrentHashMap<Integer, MapItemSavedData> VIEWS = new java.util.concurrent.ConcurrentHashMap<>();

    /**
     * 호환 모듈 전용 — 그 번호의 보기(없는 번호면 null). 서버 지도의 색 배열이 바뀌었으면(지도가 새로 놓임) 새 보기를 만들어 바꾼다.
     * {@code Level#setMapData} 로 넣은 객체는 그대로 돌려준다.
     */
    public static MapItemSavedData furnaceOf(int id, ChunkInternals.MapInfo info) {
        byte[] colors = org.domi.furnace.compat.nms.NmsChunks.bridge().mapColors(id);
        if (colors == null) {
            VIEWS.remove(id);
            return null;
        }
        MapItemSavedData cached = VIEWS.get(id);
        if (cached != null && cached.colors == colors) return cached;
        MapItemSavedData made = new MapItemSavedData(id, info.centerX(), info.centerZ(), dimensionOf(info.dimension()), info.scale(), info.trackingPosition(),
                info.unlimitedTracking(), info.locked(), colors);
        VIEWS.put(id, made);
        return made;
    }

    /**
     * 바닐라 createFresh: 위치를 배율 격자에 맞춘 중심의 빈 지도. 색은 모두 0(투명). 번호가 없다 — {@code Level#setMapData} 로 서버에 둔다.
     */
    public static MapItemSavedData createFresh(double x, double z, byte scale, boolean trackingPosition, boolean unlimitedTracking, ResourceKey<Level> dimension) {
        int size = 128 * (1 << scale);
        int ix = (int) Math.floor((x + 64.0) / size);
        int iz = (int) Math.floor((z + 64.0) / size);
        int cx = ix * size + size / 2 - 64;
        int cz = iz * size + size / 2 - 64;
        return new MapItemSavedData(-1, cx, cz, dimension, scale, trackingPosition, unlimitedTracking, false, new byte[128 * 128]);
    }

    /** 호환 모듈 전용 — {@code Level#setMapData} 가 서버에 둘 값(중심·차원·배율·추적·잠금). */
    public ChunkInternals.MapInfo furnaceInfo() {
        return new ChunkInternals.MapInfo(centerX, centerZ, dimension.location().toString(), scale, trackingPosition, unlimitedTracking, locked);
    }

    /** 호환 모듈 전용 — 서버 지도의 번호(아직 서버에 없으면 -1). */
    public int furnaceId() { return furnaceId; }

    /** 호환 모듈 전용 — 차원을 이름(minecraft:overworld)으로 바꾼다(MapView.setWorld). */
    public void furnaceSetDimension(String name) { this.dimension = dimensionOf(name); }

    /** 호환 모듈 전용 — 서버에 둔 뒤 그 번호에 붙는다(이후 직접 고친 칸을 서버에 알린다). */
    public void furnaceAttach(int id) {
        // 붙기 전에 든 표식·깃발·개수(locked 사본·직접 쓴 표식)를 서버 지도로 옮긴다 — 바닐라는 같은 객체를 저장소에 두므로 그대로 남는다
        var view = (NmsMapDecorationsView) decorations;
        var decos = new java.util.LinkedHashMap<String, ChunkInternals.MapCursorInfo>();
        for (var e : view.detachedEntries().entrySet()) decos.put(e.getKey(), NmsMapDecorationsView.toInfo(e.getValue()));
        org.domi.furnace.compat.nms.NmsChunks.bridge().mapEdit(id, new ChunkInternals.MapEdit.Adopt(decos, detachedBanners, detachedFrames, detachedTrackedCount));
        view.detachedEntries().clear();
        detachedBanners = java.util.List.of();
        detachedFrames = java.util.List.of();
        detachedTrackedCount = 0;
        this.furnaceId = id;
        this.id = "map_" + id;
        VIEWS.put(id, this);
        mapView.furnaceSyncRenderer();   // 서버에 두기 전에 플러그인이 더한 그리기 도구를 서버에 알린다
    }

    /** 바닐라 setColor: 칸 하나를 쓰고 바뀐 칸으로 알린다(0 <= x, y < 128). */
    public void setColor(int x, int y, byte color) {
        colors[x + y * 128] = color;
        setColorsDirty(x, y);
    }

    /** 바닐라 updateColor: 다르면 쓰고 참. */
    public boolean updateColor(int x, int y, byte color) {
        if (colors[x + y * 128] == color) return false;
        setColor(x, y, color);
        return true;
    }

    /** 바닐라 setColorsDirty: 배열을 직접 고친 칸을 알린다. 서버에 없는 지도(번호 없음)는 둘 때 통째로 올라가므로 할 일이 없다. */
    public void setColorsDirty(int x, int y) {
        int id = furnaceId;
        if (id >= 0) org.domi.furnace.compat.nms.NmsChunks.bridge().mapMarkColorsDirty(id, x, y);
    }

    /** 바닐라 SavedData#setDirty: 저장 표시만 한다(플레이어에게 다시 보내지 않는다). 번호가 없는 지도는 둘 때 통째로 올라가므로 할 일이 없다. */
    public void setDirty() {
        int id = furnaceId;
        if (id >= 0) org.domi.furnace.compat.nms.NmsChunks.bridge().mapMarkDirty(id);
    }

    // ------------------------------------------------------------------ 표식 쓰기 다리(서버 지도에 바로 닿는다)

    /** 서버 지도 번호. 아직 서버에 두지 않은 지도의 표식 쓰기(레벨이 필요한 것)는 바닐라와 달리 할 곳이 없어 IllegalStateException. */
    private int attachedId(String what) {
        int id = furnaceId;
        if (id < 0) throw new IllegalStateException("MapItemSavedData#" + what + ": the map data is not stored on the server yet (Level#setMapData first)");
        return id;
    }

    private static Object edit(int id, ChunkInternals.MapEdit e) { return org.domi.furnace.compat.nms.NmsChunks.bridge().mapEdit(id, e); }

    /** 레벨 접근자의 월드(바닐라는 레벨 그 자체를 쓴다). */
    private static org.domi.furnace.api.world.World worldOf(net.minecraft.world.level.LevelAccessor level, String what) {
        if (level instanceof Level l) return l.getWorld().furnaceHandle();
        if (level instanceof net.minecraft.world.level.ServerLevelAccessor s) return s.getLevel().getWorld().furnaceHandle();
        throw new org.domi.furnace.compat.nms.UnsupportedNmsCall("MapItemSavedData#" + what, "the level (" + level.getClass().getName() + ") is not a server level");
    }

    /**
     * 바닐라 tickCarriedBy(player, stack): 이 플레이어를 들고 있는 사람으로 올리고 위치 표식·액자 표식·스택의 Decorations 표식을 갱신한다.
     * 서버 지도의 같은 처리를 부른다(그 플레이어의 주인 스레드).
     */
    public void tickCarriedBy(net.minecraft.world.entity.player.Player player, net.minecraft.world.item.ItemStack stack) {
        int id = attachedId("tickCarriedBy");
        int[] frame = null;
        if (stack.isFramed()) {
            var f = stack.getFrame();
            // 바닐라는 itemFrame.getPos()(걸린 칸). 액자의 위치는 그 칸 중심에서 방향 반대로 0.46875 라 내림한 칸(blockPosition)이 늘 같다
            var pos = f.blockPosition();
            frame = new int[] {pos.getX(), pos.getY(), pos.getZ(), f.getDirection().get2DDataValue() * 90, f.getId()};
        }
        var handle = ((net.minecraft.server.level.ServerPlayer) player).getBukkitEntity().furnaceHandle();
        edit(id, new ChunkInternals.MapEdit.TickCarriedBy(handle, stack.furnaceValue(), frame));
    }

    /** 바닐라 removeDecoration(id): 지우고 세는 표식이면 개수를 줄이고 보내기 표시. */
    private void removeDecoration(String id) {
        edit(attachedId("removeDecoration"), new ChunkInternals.MapEdit.Remove(id));
    }

    /**
     * 바닐라 addDecoration(type, level, id, x, z, rotation, name): 월드 좌표를 지도 칸으로 바꿔 넣는다. 네더 지도의 회전은 레벨이 있을 때 그 레벨 시각으로 정한다.
     */
    private void addDecoration(MapDecoration.Type type, net.minecraft.world.level.LevelAccessor level, String id, double x, double z,
                               double rotation, net.minecraft.network.chat.Component name) {
        Long dayTime = level == null ? null : level.dayTime();
        edit(attachedId("addDecoration"), new ChunkInternals.MapEdit.Add(NmsMapDecorationsView.typeName(type), dayTime, id, x, z, rotation,
                name == null ? null : net.minecraft.network.chat.Component.furnace(name)));
    }

    /** 바닐라 setDecorationsDirty(): 저장 표시 + 들고 있는 사람 모두에게 표식을 다시 보낸다. 서버에 없는 지도는 둘 때 통째로 올라간다. */
    public void setDecorationsDirty() {
        int id = furnaceId;
        if (id >= 0) edit(id, new ChunkInternals.MapEdit.DecorationsDirty());
    }

    /** 바닐라 toggleBanner(level, pos): 지도 안 깃발이면 표식을 넣거나 뺀다. 그 칸 청크의 주인 스레드. 바뀌었으면 true. */
    public boolean toggleBanner(net.minecraft.world.level.LevelAccessor level, net.minecraft.core.BlockPos pos) {
        Object r = edit(attachedId("toggleBanner"), new ChunkInternals.MapEdit.ToggleBanner(worldOf(level, "toggleBanner"), pos.getX(), pos.getY(), pos.getZ()));
        return Boolean.TRUE.equals(r);
    }

    /** 바닐라 checkBanners(world, x, z): 그 열에서 사라진 깃발의 표식을 지운다. 그 칸 청크의 주인 스레드. */
    public void checkBanners(net.minecraft.world.level.BlockGetter world, int x, int z) {
        if (!(world instanceof net.minecraft.world.level.LevelAccessor level)) {
            throw new org.domi.furnace.compat.nms.UnsupportedNmsCall("MapItemSavedData#checkBanners", "the block getter (" + world.getClass().getName() + ") is not a server level");
        }
        edit(attachedId("checkBanners"), new ChunkInternals.MapEdit.CheckBanners(worldOf(level, "checkBanners"), x, z));
    }

    /** 바닐라 getBanners(): 깃발 표식들. */
    public java.util.Collection<MapBanner> getBanners() {
        int id = furnaceId;
        var infos = id < 0 ? detachedBanners : org.domi.furnace.compat.nms.NmsChunks.bridge().mapBanners(id);
        var out = new java.util.ArrayList<MapBanner>(infos.size());
        for (var b : infos) {
            out.add(new MapBanner(new net.minecraft.core.BlockPos(b.x(), b.y(), b.z()), net.minecraft.world.item.DyeColor.byName(b.color(), net.minecraft.world.item.DyeColor.WHITE),
                    b.name() == null ? null : net.minecraft.network.chat.Component.fromFurnace(b.name())));
        }
        return out;
    }

    /** 바닐라 removedFromFrame(pos, entityId): 액자 표식과 액자 기록을 지운다. */
    public void removedFromFrame(net.minecraft.core.BlockPos pos, int entityId) {
        edit(attachedId("removedFromFrame"), new ChunkInternals.MapEdit.RemovedFromFrame(pos.getX(), pos.getY(), pos.getZ(), entityId));
    }

    /** 바닐라 isExplorationMap(): 탐험 지도 표식이 하나라도 있다. */
    public boolean isExplorationMap() {
        for (MapDecoration d : decorations.values()) {
            if (d.getType() == MapDecoration.Type.MANSION || d.getType() == MapDecoration.Type.MONUMENT) return true;
        }
        return false;
    }

    /** 바닐라 getDecorations(): decorations.values(). */
    public Iterable<MapDecoration> getDecorations() { return decorations.values(); }

    /** 바닐라 isTrackedCountOverLimit(limit): 세는 표식 수가 한도 이상. */
    public boolean isTrackedCountOverLimit(int limit) {
        int id = furnaceId;
        return (id < 0 ? detachedTrackedCount : org.domi.furnace.compat.nms.NmsChunks.bridge().mapTrackedCount(id)) >= limit;
    }

    /**
     * 바닐라 locked(): 잠긴 사본(중심·배율·추적·차원 그대로, 색·깃발·표식·세는 수 복사, 저장 표시). 아직 번호 없는 객체이고 Level#setMapData 로 두면
     * 깃발·표식·세는 수가 서버 지도로 옮겨진다.
     */
    public MapItemSavedData locked() {
        MapItemSavedData d = new MapItemSavedData(-1, centerX, centerZ, dimension, scale, trackingPosition, unlimitedTracking, true, colors.clone());
        int id = furnaceId;
        if (id >= 0) {
            d.detachedBanners = java.util.List.copyOf(org.domi.furnace.compat.nms.NmsChunks.bridge().mapBanners(id));
            d.detachedTrackedCount = org.domi.furnace.compat.nms.NmsChunks.bridge().mapTrackedCount(id);
        } else {
            d.detachedBanners = detachedBanners;
            d.detachedTrackedCount = detachedTrackedCount;
        }
        d.decorations.putAll(decorations);
        return d;
    }

    /** 바닐라 getHoldingPlayer(player): 든 사람으로 올리고(이미 있으면 그대로) 그 객체. 그 플레이어의 주인 스레드. */
    public HoldingPlayer getHoldingPlayer(net.minecraft.world.entity.player.Player player) {
        org.domi.furnace.compat.nms.NmsChunks.bridge().mapHold(attachedId("getHoldingPlayer"), ((net.minecraft.server.level.ServerPlayer) player).getBukkitEntity().furnaceHandle());
        return carriers.of(player);
    }

    /** 지도를 든 사람 하나. 무엇을 다시 보낼지는 서버가 세므로 여기에는 누구인지와 플러그인이 올리는 갱신 횟수만 있다. */
    public class HoldingPlayer {
        public final net.minecraft.world.entity.player.Player player;
        /** 바닐라 step: 이 사람이 지도를 갱신한 횟수(MapItem#update 가 올린다). */
        public int step;

        HoldingPlayer(net.minecraft.world.entity.player.Player player) { this.player = player; }

        private org.domi.furnace.api.entity.Player handle() { return ((net.minecraft.server.level.ServerPlayer) player).getBukkitEntity().furnaceHandle(); }

        /** 바닐라 markColorsDirty: 이 사람에게만 그 칸의 색을 다시 보낸다. */
        void markColorsDirty(int x, int y) { org.domi.furnace.compat.nms.NmsChunks.bridge().mapMarkHolder(attachedId("HoldingPlayer#markColorsDirty"), handle(), x, y); }

        /** 바닐라 markDecorationsDirty: 이 사람에게만 표식을 다시 보낸다. */
        private void markDecorationsDirty() { org.domi.furnace.compat.nms.NmsChunks.bridge().mapMarkHolder(attachedId("HoldingPlayer#markDecorationsDirty"), handle(), -1, -1); }

        /** 바닐라 createPatch: 이 사람에게 아직 안 보낸 사각형을 넘긴 색에서 잘라 낸다. */
        private MapPatch createPatch(byte[] buffer) {
            int[] r = org.domi.furnace.compat.nms.NmsChunks.bridge().mapHolderRect(attachedId("HoldingPlayer#createPatch"), handle());
            byte[] cut = new byte[r[2] * r[3]];
            for (int y = 0; y < r[3]; y++) System.arraycopy(buffer, r[0] + (r[1] + y) * 128, cut, y * r[2], r[2]);
            return new MapPatch(r[0], r[1], r[2], r[3], cut);
        }

        /** 바닐라 nextUpdatePacket: 이 사람에게 아직 안 보낸 것({@link MapItemSavedData#getUpdatePacket}). */
        net.minecraft.network.protocol.Packet<?> nextUpdatePacket(int mapId) { return MapItemSavedData.this.getUpdatePacket(mapId, player); }
    }

    /** 지도 색 조각(시작 x·y, 너비, 높이, 색 바이트). 패킷에 쓸 때 바닐라는 네 수를 바이트 하나씩(아래 8비트)만 쓴다. */
    public static class MapPatch {
        public final int startX;
        public final int startY;
        public final int width;
        public final int height;
        public final byte[] mapColors;

        public MapPatch(int startX, int startY, int width, int height, byte[] mapColors) {
            this.startX = startX;
            this.startY = startY;
            this.width = width;
            this.height = height;
            this.mapColors = mapColors;
        }

        /** 바닐라: 조각을 그 지도에 칠한다. */
        public void applyToMap(MapItemSavedData map) {
            for (int x = 0; x < width; x++) for (int y = 0; y < height; y++) map.setColor(startX + x, startY + y, mapColors[x + y * width]);
        }
    }
}
