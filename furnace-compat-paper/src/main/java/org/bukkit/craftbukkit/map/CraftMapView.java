package org.bukkit.craftbukkit.map;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Level;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.map.MapCursor;
import org.bukkit.map.MapRenderer;
import org.bukkit.map.MapView;
import org.domi.furnace.api.internal.ChunkInternals;
import org.domi.furnace.compat.nms.NmsChunks;

/**
 * Paper CraftMapView: 지도 하나를 플러그인에게 보여 주는 보기. 지도 번호마다 하나(서버 지도 데이터 {@link MapItemSavedData#mapView}) —
 * 그리기 도구 목록과 보는 사람별 판(canvas)을 들고 있다. 그리기 도구가 바닐라 하나뿐이면 서버가 지도를 그대로 보내고, 그 밖이면
 * 서버가 지도 데이터를 보낼 때마다 이 보기를 거쳐 그린다(서버의 {@code mapSetRenderer}).
 */
public final class CraftMapView implements MapView {

    /**
     * 사람별 판의 열쇠는 UUID 다(사람을 안 가리는 판은 null). Paper 는 CraftPlayer 를 열쇠로 들어 한 번 본 사람이 나가도 통째로 남는다.
     * 판 자체는 Paper 처럼 남긴다 — 한 번만 그리는 도구가 다시 들어온 사람에게 같은 그림을 보여 줘야 한다.
     */
    private final Map<UUID, RenderData> renderCache = new HashMap<>();
    private final List<MapRenderer> renderers = new ArrayList<>();
    private final Map<MapRenderer, Map<UUID, CraftMapCanvas>> canvases = new HashMap<>();
    protected final MapItemSavedData worldMap;

    public CraftMapView(MapItemSavedData worldMap) {
        this.worldMap = worldMap;
        addRenderer(new CraftMapRenderer(this, worldMap));
    }

    private static ChunkInternals bridge() { return NmsChunks.bridge(); }

    /** 서버에 있는 지도면 서버의 지금 값, 아직 없으면 데이터 객체의 값. */
    private ChunkInternals.MapInfo info() {
        int id = worldMap.furnaceId();
        if (id >= 0) {
            var live = bridge().mapInfo(id);
            if (live != null) return live;
        }
        return worldMap.furnaceInfo();
    }

    private void push(ChunkInternals.MapInfo info) {
        worldMap.centerX = info.centerX();
        worldMap.centerZ = info.centerZ();
        worldMap.furnaceSetDimension(info.dimension());
        worldMap.scale = info.scale();
        worldMap.trackingPosition = info.trackingPosition();
        worldMap.unlimitedTracking = info.unlimitedTracking();
        worldMap.locked = info.locked();
        int id = worldMap.furnaceId();
        if (id >= 0) bridge().mapUpdate(id, info);
    }

    /** CraftMapCanvas 가 칸을 바꿀 때: 지도를 든 사람에게 그 칸을 다시 보내게 한다. */
    void furnaceMarkColorsDirty(int x, int y) { worldMap.setColorsDirty(x, y); }

    @Override
    public int getId() { return worldMap.furnaceId(); }

    @Override
    public boolean isVirtual() {
        return renderers.size() > 0 && !(renderers.get(0) instanceof CraftMapRenderer);
    }

    @Override
    public Scale getScale() { return Scale.valueOf(info().scale()); }

    @Override
    public void setScale(Scale scale) {
        var i = info();
        push(new ChunkInternals.MapInfo(i.centerX(), i.centerZ(), i.dimension(), scale.getValue(), i.trackingPosition(), i.unlimitedTracking(), i.locked()));
    }

    @Override
    public World getWorld() {
        return Bukkit.getServer().getWorld((net.kyori.adventure.key.Key) NamespacedKey.fromString(info().dimension()));
    }

    @Override
    public void setWorld(World world) {
        var i = info();
        push(new ChunkInternals.MapInfo(i.centerX(), i.centerZ(), world.getKey().toString(), i.scale(), i.trackingPosition(), i.unlimitedTracking(), i.locked()));
    }

    @Override
    public int getCenterX() { return info().centerX(); }

    @Override
    public int getCenterZ() { return info().centerZ(); }

    @Override
    public void setCenterX(int x) {
        var i = info();
        push(new ChunkInternals.MapInfo(x, i.centerZ(), i.dimension(), i.scale(), i.trackingPosition(), i.unlimitedTracking(), i.locked()));
    }

    @Override
    public void setCenterZ(int z) {
        var i = info();
        push(new ChunkInternals.MapInfo(i.centerX(), z, i.dimension(), i.scale(), i.trackingPosition(), i.unlimitedTracking(), i.locked()));
    }

    @Override
    public List<MapRenderer> getRenderers() { return new ArrayList<>(renderers); }

    @Override
    public void addRenderer(MapRenderer renderer) {
        if (!renderers.contains(renderer)) {
            renderers.add(renderer);
            canvases.put(renderer, new HashMap<>());
            renderer.initialize(this);
            furnaceSyncRenderer();
        }
    }

    @Override
    public boolean removeRenderer(MapRenderer renderer) {
        if (renderers.contains(renderer)) {
            renderers.remove(renderer);
            for (Map.Entry<UUID, CraftMapCanvas> entry : canvases.get(renderer).entrySet()) {
                for (int x = 0; x < 128; ++x) {
                    for (int y = 0; y < 128; ++y) {
                        entry.getValue().setPixel(x, y, (byte) -1);
                    }
                }
            }
            canvases.remove(renderer);
            furnaceSyncRenderer();
            return true;
        }
        return false;
    }

    private boolean isContextual() {
        for (MapRenderer renderer : renderers) {
            if (renderer.isContextual()) return true;
        }
        return false;
    }

    public RenderData render(CraftPlayer player) {
        boolean context = isContextual();
        UUID id = player == null ? null : player.getUniqueId();
        RenderData render = renderCache.get(context ? id : null);
        if (render == null) {
            render = new RenderData();
            renderCache.put(context ? id : null, render);
        }
        if (context && renderCache.containsKey(null)) renderCache.remove(null);

        Arrays.fill(render.buffer, (byte) 0);
        render.cursors.clear();

        for (MapRenderer renderer : renderers) {
            CraftMapCanvas canvas = canvases.get(renderer).get(renderer.isContextual() ? id : null);
            if (canvas == null) {
                canvas = new CraftMapCanvas(this);
                canvases.get(renderer).put(renderer.isContextual() ? id : null, canvas);
            }

            canvas.setBase(render.buffer);
            try {
                renderer.render(this, canvas, player);
            } catch (Throwable ex) {
                Bukkit.getLogger().log(Level.SEVERE, "Could not render map using renderer " + renderer.getClass().getName(), ex);
            }

            byte[] buf = canvas.getBuffer();
            for (int i = 0; i < buf.length; ++i) {
                byte color = buf[i];
                // 투명(-1 의 앞쪽 값)이 아닌 칸만 덮어쓴다
                if (color >= 0 || color <= -49) render.buffer[i] = color;
            }

            for (int i = 0; i < canvas.getCursors().size(); ++i) {
                render.cursors.add(canvas.getCursors().getCursor(i));
            }
        }
        return render;
    }

    @Override
    public boolean isTrackingPosition() { return info().trackingPosition(); }

    @Override
    public void setTrackingPosition(boolean trackingPosition) {
        var i = info();
        push(new ChunkInternals.MapInfo(i.centerX(), i.centerZ(), i.dimension(), i.scale(), trackingPosition, i.unlimitedTracking(), i.locked()));
    }

    @Override
    public boolean isUnlimitedTracking() { return info().unlimitedTracking(); }

    @Override
    public void setUnlimitedTracking(boolean unlimited) {
        var i = info();
        push(new ChunkInternals.MapInfo(i.centerX(), i.centerZ(), i.dimension(), i.scale(), i.trackingPosition(), unlimited, i.locked()));
    }

    @Override
    public boolean isLocked() { return info().locked(); }

    @Override
    public void setLocked(boolean locked) {
        var i = info();
        push(new ChunkInternals.MapInfo(i.centerX(), i.centerZ(), i.dimension(), i.scale(), i.trackingPosition(), i.unlimitedTracking(), locked));
    }

    /** 서버에 보기 객체의 그리기를 알린다: 바닐라 그리기 하나뿐이면 서버 그림(null), 아니면 이 보기를 거쳐 그린다(Paper shouldUseVanillaMap). */
    public void furnaceSyncRenderer() {
        int id = worldMap.furnaceId();
        if (id < 0) return;
        boolean vanilla = renderers.size() == 1 && renderers.get(0).getClass() == CraftMapRenderer.class;
        bridge().mapSetRenderer(id, vanilla ? null : viewer -> furnaceRender((CraftPlayer) org.domi.furnace.compat.paper.Compat.player(viewer)));
    }

    private ChunkInternals.MapRender furnaceRender(CraftPlayer player) {
        RenderData data = render(player);
        return new ChunkInternals.MapRender(data.buffer, toInfos(data.cursors));
    }

    /** 보이는 표식만 보낸다(Paper nextUpdatePacket·sendMap). */
    public static List<ChunkInternals.MapCursorInfo> toInfos(List<MapCursor> cursors) {
        List<ChunkInternals.MapCursorInfo> out = new ArrayList<>();
        for (MapCursor c : cursors) {
            if (!c.isVisible()) continue;
            out.add(new ChunkInternals.MapCursorInfo(CraftMapCursor.CraftType.toName(c.getType()), c.getX(), c.getY(), c.getDirection(),
                    c.caption() == null ? null : org.domi.furnace.compat.paper.AdventureBridge.text(c.caption())));
        }
        return out;
    }
}
