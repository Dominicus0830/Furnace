// 바닐라 MapItemSavedData — 지도 한 장의 저장 데이터: 중심·배율·차원, 128x128 색 바이트, 표식(decoration), 깃발·액자 목록.
// 저장 형식은 바닐라 data/map_<id>.dat({data:{dimension, xCenter, zCenter, scale, colors, trackingPosition, unlimitedTracking, locked, banners, frames}}).
// 여러 region 스레드(지도를 든 플레이어마다)가 같은 지도를 만질 수 있어 변경·읽기 메서드는 모두 잠근다.
package org.domi.furnace.server.map;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Predicate;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.io.nbt.NbtIo;
import org.domi.furnace.server.net.io.nbt.NbtList;
import org.domi.furnace.server.net.protocol.play.MapItemData;
import org.domi.furnace.server.VanillaPort;

@VanillaPort("net.minecraft.world.level.saveddata.maps.MapItemSavedData")
public final class MapData {

    public static final int WIDTH = 128, HEIGHT = 128, MAX_BANNERS_OR_FRAMES = 256;
    public static final String OVERWORLD = "minecraft:overworld", THE_NETHER = "minecraft:the_nether", THE_END = "minecraft:the_end";

    /** MapDecoration(eqn): 종류·위치(-128..127, 절반 칸)·회전(0..15). 이름은 깃발에만 있다. */
    public record Decoration(MapDecorationType type, byte x, byte y, byte rot, Text name) {
        public Decoration {
            rot = (byte) (rot & 15);
        }
    }

    /** 아이템의 map_decorations 컴포넌트 항목(MapDecorations.Entry). */
    public record Marker(MapDecorationType type, double x, double z, float rotation) { }

    /** MapBanner: 깃발 위치·색(DyeColor 순서)·이름(JSON 문자열 그대로 보존). */
    public record Banner(int x, int y, int z, String color, String nameJson) {
        String key() { return "banner-" + x + "," + y + "," + z; }

        MapDecorationType decorationType() {
            for (int i = 0; i < MapDecorationType.DYES.length; i++) if (MapDecorationType.DYES[i].equals(color)) return MapDecorationType.banner(i);
            return MapDecorationType.banner(0);
        }
    }

    /** MapFrame: 액자 위치·방향(그 액자의 2D 방향값 * 90)·엔티티 id. */
    public record Frame(int x, int y, int z, int rotation, int entityId) {
        public static String keyOf(int x, int y, int z) { return "frame-" + x + "," + y + "," + z; }

        String key() { return keyOf(x, y, z); }
    }

    /** 지도를 가진 플레이어 쪽 입력(Player 어댑터 — 시험에서는 가짜). */
    public interface Viewer {
        String name();

        /** Entity.isRemoved. */
        boolean removed();

        String dimension();

        double x();

        double z();

        float yaw();

        /** inventory.contains(predicate) — 칸 전체(갑옷·왼손 포함)에서 하나라도 맞는가. */
        boolean holdsMap(Predicate<ItemStack> predicate);

        /** holdsMap 과 같은 답을 칸 번호로(없으면 -1). hint 는 지난번에 찾은 칸 — 그 칸부터 보면 대부분 한 번에 끝난다. */
        default int findMap(Predicate<ItemStack> predicate, int hint) { return holdsMap(predicate) ? 0 : -1; }

        /** hasMapInvisibilityItemEquipped: 손이 아닌 장비 칸에 #map_invisibility_equipment 를 걸쳤다(남의 지도에 표식이 안 보인다). */
        default boolean hidesMapMarker() { return false; }

        /** 이 지도의 든 사람 목록에 들었다·빠졌다(지도의 잠금 안에서 불린다). */
        default void mapHeld(MapData map) {}

        default void mapDropped(MapData map) {}
    }

    /** 서버를 떠난 사람의 자리. 다음에 이 지도를 든 사람이 갱신할 때 바닐라처럼 표식과 함께 빠진다. */
    private record Gone(String name) implements Viewer {
        @Override public boolean removed() { return true; }
        @Override public String dimension() { return ""; }
        @Override public double x() { return 0; }
        @Override public double z() { return 0; }
        @Override public float yaw() { return 0; }
        @Override public boolean holdsMap(Predicate<ItemStack> predicate) { return false; }
    }

    /**
     * 서버를 떠난 플레이어를 이름만 남긴 자리로 바꾼다. 바닐라는 다른 사람이 같은 지도를 갱신할 때까지 플레이어를 통째로 붙드는데,
     * 자기만의 지도를 들고 나간 사람은 그때가 오지 않는다. 표식과 순서는 그대로다.
     */
    public synchronized void playerGone(Viewer player) {
        Holding hp = carriedByPlayers.remove(player);
        if (hp == null) return;
        carriedBy.set(carriedBy.indexOf(hp), new Holding(new Gone(player.name())));
    }


    // CraftBukkit(Paper) MapView 가 바꾸므로 final 이 아니다(바닐라 MapItemSavedData 의 공개 필드와 같다) — 읽는 쪽은 아무 스레드
    private volatile int centerX, centerZ;
    private volatile String dimension;
    private volatile byte scale;
    private volatile boolean trackingPosition, unlimitedTracking, locked;
    private final byte[] colors;
    private final List<Holding> carriedBy = new ArrayList<>();
    private final Map<Viewer, Holding> carriedByPlayers = new java.util.HashMap<>();
    private final Map<String, Banner> bannerMarkers = new java.util.HashMap<>();
    private final Map<String, Decoration> decorations = new LinkedHashMap<>();
    private final Map<String, Frame> frameMarkers = new java.util.HashMap<>();
    private int trackedDecorationCount;
    /** setDecorationsDirty 를 부를 때마다 오른다 — 든 사람 모두의 표시를 하나씩 켜는 대신 Holding 이 마지막에 보낸 값과 비교한다. */
    private long decorationsVersion = 1;
    private volatile boolean dirty;

    private MapData(int x, int z, byte scale, boolean tracking, boolean unlimited, boolean locked, String dimension) {
        this(x, z, scale, tracking, unlimited, locked, dimension, new byte[WIDTH * HEIGHT]);
    }

    private MapData(int x, int z, byte scale, boolean tracking, boolean unlimited, boolean locked, String dimension, byte[] colors) {
        this.colors = colors;
        this.scale = scale;
        this.centerX = x;
        this.centerZ = z;
        this.dimension = dimension;
        this.trackingPosition = tracking;
        this.unlimitedTracking = unlimited;
        this.locked = locked;
    }

    /** MapItemSavedData.createFresh: 플레이어 위치를 배율 격자에 맞춰 중심으로 삼는다. */
    public static MapData createFresh(double x, double z, byte scale, boolean tracking, boolean unlimited, String dimension) {
        int size = 128 * (1 << scale);
        int ix = (int) Math.floor((x + 64.0) / size);
        int iz = (int) Math.floor((z + 64.0) / size);
        int cx = ix * size + size / 2 - 64;
        int cz = iz * size + size / 2 - 64;
        return new MapData(cx, cz, scale, tracking, unlimited, false, dimension);
    }

    /**
     * Level.setMapData 로 들어오는 지도: 중심·배율을 그대로 받고(격자에 맞추지 않는다), 색 배열은 **복사하지 않고** 받은 배열 그대로 쓴다 —
     * 플러그인이 쥔 배열과 서버 지도가 같은 배열이어야 이후 직접 쓰기가 보인다(바닐라는 같은 객체를 저장소에 둔다). 길이는 128*128 이어야 한다.
     */
    public static MapData adopt(int centerX, int centerZ, byte scale, boolean tracking, boolean unlimited, boolean locked, String dimension, byte[] colors) {
        if (colors.length != WIDTH * HEIGHT) throw new IllegalArgumentException("map colors must be " + WIDTH * HEIGHT + " bytes, got " + colors.length);
        return new MapData(centerX, centerZ, scale, tracking, unlimited, locked, dimension, colors);
    }

    /** 바닐라 setColorsDirty(x, y): 배열을 직접 고친 뒤 그 칸이 바뀌었음을 알린다(저장 대상으로 올리고 들고 있는 플레이어에게 조각을 보낸다). */
    public synchronized void markColorsDirty(int x, int y) { setColorsDirty(x, y); }

    public int centerX() { return centerX; }

    public int centerZ() { return centerZ; }

    public String dimension() { return dimension; }

    public byte scale() { return scale; }

    public boolean locked() { return locked; }

    /** MapView.setScale/setCenterX/setCenterZ/setWorld/setLocked/setTrackingPosition/setUnlimitedTracking — 값만 바꾼다(저장 표시는 하지 않는다, Paper 와 같다). */
    public void update(int centerX, int centerZ, String dimension, byte scale, boolean tracking, boolean unlimited, boolean locked) {
        this.centerX = centerX;
        this.centerZ = centerZ;
        this.dimension = dimension;
        this.scale = scale;
        this.trackingPosition = tracking;
        this.unlimitedTracking = unlimited;
        this.locked = locked;
    }

    /** 플러그인(MapView 그리기 도구)이 정한 그리기. 있으면 Holding 이 색·표식을 이것에서 받는다(Paper HoldingPlayer.nextUpdatePacket). */
    public interface Renderer {
        /** 128*128 색 바이트와 표식. 보는 사람마다 다를 수 있다. */
        Rendered render(Viewer viewer);
    }

    /** 그려진 결과: 색 배열(128*128)과 보이는 표식(Paper MapCursor.isVisible). */
    public record Rendered(byte[] colors, List<Decoration> cursors) { }

    private volatile Renderer renderer;

    public void renderer(Renderer r) { this.renderer = r; }

    public Renderer renderer() { return renderer; }

    public boolean trackingPosition() { return trackingPosition; }

    public boolean unlimitedTracking() { return unlimitedTracking; }

    /** 색 바이트 배열(직접 읽기 — 쓰기는 updateColor/setColor 로). */
    public byte[] colors() { return colors; }

    public synchronized byte color(int x, int y) { return colors[x + y * WIDTH]; }

    public boolean isDirty() { return dirty; }

    public void setDirty(boolean d) { dirty = d; }

    public void setDirty() { dirty = true; }

    // ------------------------------------------------------------------ 저장

    /** MapItemSavedData.load: dimension 이 없으면(옛 시험 파일) 오버월드로 읽는다. */
    public static MapData load(NbtCompound tag) {
        String dim = tag.tags().get("dimension") instanceof String s ? s : OVERWORLD;
        int x = tag.getIntOr0("xCenter"), z = tag.getIntOr0("zCenter");
        byte scale = (byte) Math.clamp(tag.getIntOr0("scale"), 0, 4);
        boolean tracking = !(tag.tags().get("trackingPosition") instanceof Number) || tag.getBoolean("trackingPosition");
        boolean unlimited = tag.getBoolean("unlimitedTracking"), locked = tag.getBoolean("locked");
        MapData d = new MapData(x, z, scale, tracking, unlimited, locked, dim);
        if (tag.tags().get("colors") instanceof byte[] c && c.length == WIDTH * HEIGHT) System.arraycopy(c, 0, d.colors, 0, c.length);
        if (tag.tags().get("banners") instanceof NbtList banners) {
            for (Object o : banners.items()) {
                if (!(o instanceof NbtCompound b) || !(b.tags().get("pos") instanceof int[] p) || p.length < 3) continue;
                String color = b.tags().get("color") instanceof String s ? s : "white";
                Object nameTag = b.tags().get("name");
                String name = nameTag == null ? null : org.domi.furnace.server.item.FlatText.ofTag(nameTag);
                Banner banner = new Banner(p[0], p[1], p[2], color, name);
                d.bannerMarkers.put(banner.key(), banner);
                d.addDecoration(banner.decorationType(), null, banner.key(), p[0], p[2], 180.0, name == null ? null : org.domi.furnace.server.item.FlatText.parse(name));
            }
        }
        if (tag.tags().get("frames") instanceof NbtList frames) {
            for (Object o : frames.items()) {
                if (!(o instanceof NbtCompound f) || !(f.tags().get("pos") instanceof int[] p) || p.length < 3) continue;
                Frame frame = new Frame(p[0], p[1], p[2], f.getIntOr0("rotation"), f.getIntOr0("entity_id"));
                d.frameMarkers.put(frame.key(), frame);
                d.addDecoration(MapDecorationType.FRAME, null, "frame-" + frame.entityId(), p[0], p[2], frame.rotation(), null);
            }
        }
        d.dirty = false;   // 읽은 직후는 저장할 것이 없다
        return d;
    }

    /** MapItemSavedData.CODEC — data 안쪽 컴파운드. 기본값 칸과 빈 목록은 바닐라처럼 적지 않는다. */
    public synchronized NbtCompound save() {
        NbtCompound tag = new NbtCompound();
        tag.putString("dimension", dimension);
        tag.putInt("xCenter", centerX);
        tag.putInt("zCenter", centerZ);
        if (scale != 0) tag.putByte("scale", scale);
        tag.putByteArray("colors", colors.clone());
        if (!trackingPosition) tag.putBoolean("trackingPosition", false);
        if (unlimitedTracking) tag.putBoolean("unlimitedTracking", true);
        if (locked) tag.putBoolean("locked", true);
        if (!bannerMarkers.isEmpty()) {
            NbtList banners = new NbtList(NbtIo.TAG_COMPOUND);
            for (Banner b : bannerMarkers.values()) {
                NbtCompound c = new NbtCompound();
                c.putIntArray("pos", new int[] {b.x(), b.y(), b.z()});
                c.putString("color", b.color());
                if (b.nameJson() != null) c.put("name", org.domi.furnace.server.item.FlatText.toTag(b.nameJson()));
                banners.add(c);
            }
            tag.putList("banners", banners);
        }
        if (!frameMarkers.isEmpty()) {
            NbtList frames = new NbtList(NbtIo.TAG_COMPOUND);
            for (Frame f : frameMarkers.values()) {
                NbtCompound c = new NbtCompound();
                c.putIntArray("pos", new int[] {f.x(), f.y(), f.z()});
                c.putInt("rotation", f.rotation());
                c.putInt("entity_id", f.entityId());
                frames.add(c);
            }
            tag.putList("frames", frames);
        }
        return tag;
    }

    // ------------------------------------------------------------------ 복사

    /** MapItemSavedData.locked(): 잠근 복사본(깃발·표식·색 그대로, 액자 목록은 없다). */
    public synchronized MapData lockedCopy() {
        MapData d = new MapData(centerX, centerZ, scale, trackingPosition, unlimitedTracking, true, dimension);
        d.bannerMarkers.putAll(bannerMarkers);
        d.decorations.putAll(decorations);
        d.trackedDecorationCount = trackedDecorationCount;
        System.arraycopy(colors, 0, d.colors, 0, colors.length);
        return d;
    }

    /** MapItemSavedData.scaled(): 배율 + 1(최대 4)의 새 지도(같은 중심 칸의 더 큰 격자), 색은 비어 있다. */
    public MapData scaled() {
        return createFresh(centerX, centerZ, (byte) Math.clamp(scale + 1, 0, 4), trackingPosition, unlimitedTracking, dimension);
    }

    // ------------------------------------------------------------------ 색

    /** updateColor(x, y, color): 바뀌었으면 쓰고 참. */
    public synchronized boolean updateColor(int x, int y, byte color) {
        if (colors[x + y * WIDTH] != color) {
            setColor(x, y, color);
            return true;
        }
        return false;
    }

    public synchronized void setColor(int x, int y, byte color) {
        colors[x + y * WIDTH] = color;
        setColorsDirty(x, y);
    }

    private void setColorsDirty(int x, int y) {
        setDirty();
        for (Holding h : carriedBy) h.markColorsDirty(x, y);
    }

    /** 바닐라 setDecorationsDirty(): 들고 있는 사람 모두에게 표식을 다시 보내게 한다(저장 표시는 깃발·액자가 바뀐 곳에서 따로). */
    public synchronized void setDecorationsDirty() {
        decorationsVersion++;
    }

    /** checkBanners(level, x, z): 그 열의 깃발이 사라졌으면 표식을 지운다. bannerAt 은 그 칸에 지금 깃발 블록이 있는가. */
    public synchronized void checkBanners(java.util.function.BiPredicate<int[], Banner> stillThere, int x, int z) {
        if (bannerMarkers.isEmpty()) return;
        var it = bannerMarkers.values().iterator();
        while (it.hasNext()) {
            Banner b = it.next();
            if (b.x() == x && b.z() == z && !stillThere.test(new int[] {b.x(), b.y(), b.z()}, b)) {
                it.remove();
                removeDecoration(b.key());
                setDirty();
            }
        }
    }

    // ------------------------------------------------------------------ 표식

    public synchronized Map<String, Decoration> decorations() { return new LinkedHashMap<>(decorations); }

    public synchronized Frame frame(int x, int y, int z) { return frameMarkers.get(Frame.keyOf(x, y, z)); }

    public synchronized Iterable<Banner> banners() { return new ArrayList<>(bannerMarkers.values()); }

    /**
     * MapItemSavedData.toggleBanner(level, pos): 지도 안(표식 칸 환산 ±63)의 깃발이면 — 이미 같은 깃발 표식이 있으면 지우고, 없으면(상한 미만일 때) 더한다.
     * banner 는 MapBanner.fromWorld(그 칸에 깃발 블록 엔티티가 없으면 null), dayTime 은 레벨 시각(네더 지도에서 표식이 돈다). 바뀌었으면 참.
     */
    public boolean toggleBanner(int x, int z, Banner banner, long dayTime) { return toggleBanner(x, z, banner, dayTime, -1); }

    /** 표식 상한을 준 것(Paper maps.item-frame-cursor-limit 은 깃발에도 걸린다). -1 = 바닐라의 256. */
    public synchronized boolean toggleBanner(int x, int z, Banner banner, long dayTime, int cursorLimit) {
        double d = x + 0.5, e = z + 0.5;
        int i = 1 << scale;
        double f = (d - centerX) / i, g = (e - centerZ) / i;
        if (f >= -63.0 && g >= -63.0 && f <= 63.0 && g <= 63.0) {
            if (banner == null) return false;
            if (banner.equals(bannerMarkers.get(banner.key()))) {
                bannerMarkers.remove(banner.key());
                removeDecoration(banner.key());
                setDirty();
                return true;
            }
            if (!isTrackedCountOverLimit(cursorLimit < 0 ? MAX_BANNERS_OR_FRAMES : cursorLimit)) {
                bannerMarkers.put(banner.key(), banner);
                addDecoration(banner.decorationType(), dayTime, banner.key(), d, e, 180.0, banner.nameJson() == null ? null : org.domi.furnace.server.item.FlatText.parse(banner.nameJson()));
                setDirty();
                return true;
            }
        }
        return false;
    }

    /** isExplorationMap: 탐험 지도 표식(mansion·monument·village·trial_chambers …)이 하나라도 있다. */
    public synchronized boolean isExplorationMap() {
        for (Decoration d : decorations.values()) if (d.type().explorationMapElement()) return true;
        return false;
    }

    /** 바닐라 trackedDecorationCount(세는 표식 수). */
    public synchronized int trackedDecorationCount() { return trackedDecorationCount; }

    /** 공개 맵 decorations.put(id, d) 그대로(바닐라 직접 쓰기 — 개수·저장·보내기 표시 없음). 있던 표식을 돌려준다. */
    public synchronized Decoration putDecorationRaw(String id, Decoration d) { return decorations.put(id, d); }

    /** 공개 맵 decorations.remove(id) 그대로. */
    public synchronized Decoration removeDecorationRaw(String id) { return decorations.remove(id); }

    /** 공개 맵 decorations.clear() 그대로. */
    public synchronized void clearDecorationsRaw() { decorations.clear(); }

    /**
     * 서버에 없던 지도(바닐라 locked() 사본·load() 로 읽은 것)를 둔 뒤 그 지도가 가진 표식·깃발·액자·개수를 옮긴다. 이 지도의 것을 모두 바꾼다.
     */
    public synchronized void adoptMarkers(Map<String, Decoration> decos, List<Banner> banners, List<Frame> frames, int trackedCount) {
        decorations.clear();
        decorations.putAll(decos);
        bannerMarkers.clear();
        for (Banner b : banners) bannerMarkers.put(b.key(), b);
        frameMarkers.clear();
        for (Frame f : frames) frameMarkers.put(f.key(), f);
        trackedDecorationCount = trackedCount;
        setDirty();
    }

    /** 지금 액자 기록의 사본. 아무 스레드. */
    public synchronized List<Frame> frames() { return new ArrayList<>(frameMarkers.values()); }

    /** 세는 표식 수를 이 값으로(바닐라 addClientSideDecorations 가 표식을 바꾸며 다시 센 수). */
    public synchronized void trackedDecorationCount(int count) { trackedDecorationCount = count; }

    /** isTrackedCountOverLimit(256). */
    public synchronized boolean isTrackedCountOverLimit(int limit) { return trackedDecorationCount >= limit; }

    /** 바닐라 removeDecoration(id): 지우고 세는 표식이면 개수를 줄이고 보내기 표시. */
    public synchronized void removeDecoration(String id) {
        Decoration d = decorations.remove(id);
        if (d != null && d.type().trackCount()) trackedDecorationCount--;
        setDecorationsDirty();
    }

    /**
     * addDecoration(type, level, id, x, z, rot, name): 지도 칸으로 환산해 넣는다. 지도 밖이면 플레이어는 가장자리 표식(PLAYER_OFF_MAP,
     * 무제한 추적이면 멀리서도 PLAYER_OFF_LIMITS)으로, 나머지는 무제한 추적일 때만 남긴다. dayTime: 네더 지도의 회전 흔들림용(레벨 시각 — 레벨 없이 부르면 null).
     */
    public synchronized void addDecoration(MapDecorationType type, Long dayTime, String id, double x, double z, double rot, Text name) {
        int i = 1 << scale;
        float f = (float) (x - centerX) / i;
        float g = (float) (z - centerZ) / i;
        boolean inside = f >= -63.0F && g >= -63.0F && f <= 63.0F && g <= 63.0F;
        byte d;
        if (type != MapDecorationType.PLAYER) {
            if (!inside && !unlimitedTracking) {
                removeDecoration(id);
                return;
            }
            d = decorationRotation(dayTime, rot);
        } else if (inside) {
            d = decorationRotation(dayTime, rot);
        } else {
            if (Math.abs(f) < 320.0F && Math.abs(g) < 320.0F) {
                type = MapDecorationType.PLAYER_OFF_MAP;
            } else if (unlimitedTracking) {
                type = MapDecorationType.PLAYER_OFF_LIMITS;
            } else {
                removeDecoration(id);
                return;
            }
            d = 0;
        }
        Decoration nd = new Decoration(type, clampMapCoordinate(f), clampMapCoordinate(g), d, name);
        Decoration old = decorations.put(id, nd);
        if (!nd.equals(old)) {
            if (old != null && old.type().trackCount()) trackedDecorationCount--;
            if (type.trackCount()) trackedDecorationCount++;
            setDecorationsDirty();
        }
    }

    private byte decorationRotation(Long dayTime, double rot) {
        if (THE_NETHER.equals(dimension) && dayTime != null) {   // 네더 지도의 표식은 시각에 따라 돈다(바닐라 Level.NETHER)
            int k = (int) (dayTime / 10L);
            return (byte) (k * k * 34187121 + k * 121 >> 15 & 15);
        }
        rot += rot < 0.0 ? -8.0 : 8.0;
        return (byte) (rot * 16.0 / 360.0);
    }

    private static byte clampMapCoordinate(float v) {
        if (v <= -63.0F) return -128;
        return v >= 63.0F ? 127 : (byte) (v * 2.0F + 0.5);
    }

    /** MapItemSavedData.addDecorationsNbt/addTargetDecoration 의 데이터 쪽: 액자에 걸린 지도를 위해 액자 표식을 지운다(removedFromFrame). */
    public synchronized void removedFromFrame(int x, int y, int z, int entityId) {
        removeDecoration("frame-" + entityId);
        frameMarkers.remove(Frame.keyOf(x, y, z));
        setDirty();
    }

    // ------------------------------------------------------------------ 들고 있는 플레이어

    /** 이 스택과 같은 지도인가 — 같은 스택이거나, 지도 아이템이고 map_id 가 같다(MapItemSavedData.mapMatcher). */
    private static Predicate<ItemStack> mapMatcher(ItemStack stack, Integer mapId) {
        return s -> s == stack || (MapItems.isFilledMap(s) && Objects.equals(mapId, MapItems.mapId(s)));
    }

    /**
     * tickCarriedBy(player, stack): 이 플레이어를 들고 있는 사람으로 등록하고, 같은 지도를 가진 사람마다 위치 표식을 갱신하며,
     * 안 가진/사라진 사람은 뺀다. frame 이 있으면 액자 속 지도(액자 표식 갱신, 플레이어 표식은 안 단다). stackMarkers 는 스택의 map_decorations.
     */
    public void tickCarriedBy(Viewer player, ItemStack stack, Integer mapId, Frame frame, Long dayTime, Map<String, Marker> stackMarkers) {
        tickCarriedBy(player, stack, mapId, frame, dayTime, stackMarkers, true, -1);
    }

    /** 액자 표식 상한이 없는 것(바닐라). */
    synchronized boolean tickCarriedBy(Viewer player, ItemStack stack, Integer mapId, Frame frame, Long dayTime, Map<String, Marker> stackMarkers,
            boolean scanRemoved) {
        return tickCarriedBy(player, stack, mapId, frame, dayTime, stackMarkers, scanRemoved, -1);
    }

    /**
     * 위와 같다. 액자 하나를 보는 사람마다 잇달아 부를 때(MapItems.tickFrame) 앞 부름이 사라진 사람을 하나도 못 찾았으면 scanRemoved 를 거짓으로 준다
     * — 그 사이 늘어난 사람은 player 뿐이라 전체를 다시 훑지 않는다. 사라진 사람을 뺐으면 참(뺀 자리 다음 사람은 이번에 건너뛰므로 다음 부름이 봐야 한다).
     */
    synchronized boolean tickCarriedBy(Viewer player, ItemStack stack, Integer mapId, Frame frame, Long dayTime, Map<String, Marker> stackMarkers,
            boolean scanRemoved, int frameCursorLimit) {
        Holding hp = carriedByPlayers.get(player);
        if (hp == null) {
            hp = new Holding(player);
            carriedByPlayers.put(player, hp);
            carriedBy.add(hp);
            player.mapHeld(this);
        }
        Predicate<ItemStack> matcher = mapMatcher(stack, mapId);
        if (!hp.holds(matcher)) removeDecoration(player.name());
        boolean framed = frame != null, dropped = false;
        if (scanRemoved || player.removed()) for (int i = 0; i < carriedBy.size(); i++) {
            Holding h = carriedBy.get(i);
            String name = h.player.name();
            if (!h.player.removed() && (framed || h.holds(matcher))) {   // 액자면 인벤토리(41칸)를 볼 것도 없다
                if (!framed && h.player.dimension().equals(dimension) && trackingPosition) {
                    addDecoration(MapDecorationType.PLAYER, dayTime, name, h.player.x(), h.player.z(), h.player.yaw(), null);
                }
            } else {
                carriedByPlayers.remove(h.player);
                carriedBy.remove(i);
                h.player.mapDropped(this);
                removeDecoration(name);
                dropped = true;
            }
            if (!player.equals(h.player) && h.player.hidesMapMarker()) removeDecoration(name);
        }
        if (framed && trackingPosition) {
            Frame existing = frameMarkers.get(frame.key());
            if (existing != null && frame.entityId() != existing.entityId() && frameMarkers.containsKey(existing.key())) {
                removeDecoration("frame-" + existing.entityId());
            }
            boolean frameChanged = !frame.equals(frameMarkers.put(frame.key(), frame));
            if (frameCursorLimit < 0 || decorations.size() < frameCursorLimit) {   // Paper maps.item-frame-cursor-limit
                addDecoration(MapDecorationType.FRAME, dayTime, "frame-" + frame.entityId(), frame.x(), frame.z(), frame.rotation(), null);
            }
            if (frameChanged) setDirty();
        }
        if (stackMarkers != null && !stackMarkers.isEmpty() && !decorations.keySet().containsAll(stackMarkers.keySet())) {
            for (var e : stackMarkers.entrySet()) {
                if (!decorations.containsKey(e.getKey())) {
                    Marker m = e.getValue();
                    addDecoration(m.type(), dayTime, e.getKey(), m.x(), m.z(), m.rotation(), null);
                }
            }
        }
        return dropped;
    }

    /** 이 플레이어의 들고 있는 상태(없으면 만든다 — 갱신 격자 단계 step 을 올릴 때). */
    public synchronized Holding holding(Viewer player) {
        Holding hp = carriedByPlayers.get(player);
        if (hp == null) {
            hp = new Holding(player);
            carriedByPlayers.put(player, hp);
            carriedBy.add(hp);
            player.mapHeld(this);
        }
        return hp;
    }

    /** 든 사람 하나에게만 그 칸의 색을(x 가 음수면 표식을) 다시 보낸다. 든 사람이 아니면 할 일이 없다. */
    public synchronized void markHolderDirty(Viewer player, int x, int y) {
        Holding hp = carriedByPlayers.get(player);
        if (hp == null) return;
        if (x < 0) hp.markDecorationsDirty();
        else hp.markColorsDirty(x, y);
    }

    /** 든 사람 하나에게 아직 안 보낸 사각형(시작 x·y, 너비, 높이). 든 사람이 아니면 지도 전체. */
    public synchronized int[] holderDirtyRect(Viewer player) {
        Holding hp = carriedByPlayers.get(player);
        if (hp == null) return new int[] {0, 0, WIDTH, WIDTH};
        return new int[] {hp.minDirtyX, hp.minDirtyY, hp.maxDirtyX + 1 - hp.minDirtyX, hp.maxDirtyY + 1 - hp.minDirtyY};
    }

    /** 지금 들고 있는 사람들(carriedBy 순서의 사본). 아무 스레드. */
    public synchronized List<Viewer> carriers() {
        var out = new ArrayList<Viewer>(carriedBy.size());
        for (Holding h : carriedBy) out.add(h.player);
        return out;
    }

    /** getUpdatePacket(mapId, player): 이 플레이어가 아직 이 지도를 든 것으로 등록돼 있지 않으면 null. */
    public synchronized MapItemData getUpdatePacket(int mapId, Viewer player) {
        Holding hp = carriedByPlayers.get(player);
        return hp == null ? null : hp.nextUpdatePacket(mapId);
    }

    /** 바닐라 HoldingPlayer — 플레이어별로 바뀐 사각형·표식 갱신 여부와 갱신 격자 단계. */
    public final class Holding {
        public final Viewer player;
        private boolean dirtyData = true;
        private int minDirtyX = 0, minDirtyY = 0, maxDirtyX = 127, maxDirtyY = 127;
        /** 이 사람에게 마지막으로 표식을 보낼 때의 decorationsVersion. 0 이면 아직(또는 다시 보내야 함). */
        private long sentDecorations;
        /** 이 지도를 지난번에 찾은 인벤토리 칸. */
        private int mapSlot = -1;
        private int tick;
        /** 이 플레이어가 이 지도를 갱신한 횟수 — 열 격자 (x & 15) == (step & 15) 에 쓴다. */
        public int step;

        Holding(Viewer player) { this.player = player; }

        private MapItemData.Patch createPatch() { return createPatch(colors); }

        private MapItemData.Patch createPatch(byte[] source) {
            int x = minDirtyX, y = minDirtyY;
            int w = maxDirtyX + 1 - minDirtyX, h = maxDirtyY + 1 - minDirtyY;
            byte[] data = new byte[w * h];
            for (int i = 0; i < w; i++) {
                for (int j = 0; j < h; j++) data[i + j * w] = source[x + i + (y + j) * WIDTH];
            }
            return new MapItemData.Patch(x, y, w, h, data);
        }

        /**
         * 플러그인 그리기 도구가 있는 지도(Paper HoldingPlayer.nextUpdatePacket 의 비바닐라 가지): 바뀐 색이 없으면 5틱마다만 보고,
         * 보낼 때마다 보는 사람의 그림을 새로 받아 색 조각은 바뀐 사각형만, 표식은 5틱마다 그림의 보이는 표식 전부를 보낸다.
         */
        private MapItemData nextRenderedPacket(int mapId, Renderer r) {
            if (!dirtyData && tick % 5 != 0) {
                tick++;
                return null;
            }
            Rendered rendered = r.render(player);
            MapItemData.Patch patch;
            if (dirtyData) {
                dirtyData = false;
                patch = createPatch(rendered.colors());
            } else {
                patch = null;
            }
            List<Decoration> decos;
            if (tick++ % 5 == 0) {
                sentDecorations = decorationsVersion;
                decos = new ArrayList<>(rendered.cursors());
            } else {
                decos = null;
            }
            return decos == null && patch == null ? null : new MapItemData(mapId, scale, locked, decos, patch);
        }

        MapItemData nextUpdatePacket(int mapId) {
            Renderer r = renderer;
            if (r != null) return nextRenderedPacket(mapId, r);
            MapItemData.Patch patch;
            if (dirtyData) {
                dirtyData = false;
                patch = createPatch();
            } else {
                patch = null;
            }
            List<Decoration> decos;
            if (sentDecorations != decorationsVersion && tick++ % 5 == 0) {
                sentDecorations = decorationsVersion;
                decos = new ArrayList<>(decorations.values());
            } else {
                decos = null;
            }
            return decos == null && patch == null ? null : new MapItemData(mapId, scale, locked, decos, patch);
        }

        void markColorsDirty(int x, int y) {
            if (dirtyData) {
                minDirtyX = Math.min(minDirtyX, x);
                minDirtyY = Math.min(minDirtyY, y);
                maxDirtyX = Math.max(maxDirtyX, x);
                maxDirtyY = Math.max(maxDirtyY, y);
            } else {
                dirtyData = true;
                minDirtyX = x;
                minDirtyY = y;
                maxDirtyX = x;
                maxDirtyY = y;
            }
        }

        void markDecorationsDirty() { sentDecorations = 0; }

        boolean holds(Predicate<ItemStack> matcher) {
            int slot = player.findMap(matcher, mapSlot);
            if (slot < 0) return false;
            mapSlot = slot;
            return true;
        }
    }
}
