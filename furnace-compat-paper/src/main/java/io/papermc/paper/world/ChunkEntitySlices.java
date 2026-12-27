package io.papermc.paper.world;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.SectionPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.FullChunkStatus;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.AABB;

/**
 * Paper(Moonrise) 청크 하나의 엔티티 묶음. 두 가지로 쓰인다.
 *
 * <ul>
 * <li>서버 청크의 보기({@link #furnaceOf}): 부를 때마다 서버의 지금 엔티티를 읽는다. {@link #getAllEntities} 는 Bukkit {@code Chunk#getEntities} 와 같은 순간·같은
 * 엔티티(그 청크 안, 플레이어 포함)의 NMS 손잡이이고 스레드 규칙도 같다. 넣고 빼는 일은 서버가 엔티티를 옮길 때 스스로 하므로 받지 않는다.</li>
 * <li>플러그인이 만든 빈 묶음(공개 생성자): 넣은 엔티티를 쥐고 있는 자료 구조다.</li>
 * </ul>
 */
public final class ChunkEntitySlices {

    protected final int minSection;
    protected final int maxSection;
    public final int chunkX;
    public final int chunkZ;
    protected final ServerLevel world;
    public FullChunkStatus status;
    protected boolean isTransient;
    private boolean preventStatusUpdates;

    /** 플러그인이 만든 묶음이 쥔 엔티티(넣은 차례), 서버 청크의 보기면 null. */
    private final List<Held> held;

    private record Held(Entity entity, int section) {}

    /** 호환 모듈 전용 — 그 청크의 보기. */
    public static ChunkEntitySlices furnaceOf(ServerLevel level, int chunkX, int chunkZ) {
        return new ChunkEntitySlices(level, chunkX, chunkZ, level.chunkTaskScheduler.chunkHolderManager.furnaceStatus(chunkX, chunkZ),
                level.getMinSection(), level.getMaxSection() - 1, null);
    }

    public ChunkEntitySlices(ServerLevel world, int chunkX, int chunkZ, FullChunkStatus status, int minSection, int maxSection) {
        this(world, chunkX, chunkZ, status, minSection, maxSection, new ArrayList<>());
    }

    private ChunkEntitySlices(ServerLevel world, int chunkX, int chunkZ, FullChunkStatus status, int minSection, int maxSection, List<Held> held) {
        this.world = world;
        this.chunkX = chunkX;
        this.chunkZ = chunkZ;
        this.status = status;
        this.minSection = minSection;
        this.maxSection = maxSection;
        this.held = held;
    }

    private void mustOwn(String what) {
        if (held == null) {
            throw new org.domi.furnace.compat.nms.UnsupportedNmsCall("ChunkEntitySlices#" + what, "this is a view of a loaded chunk - the server moves entities between"
                    + " chunks by itself (spawn, move or remove the entity instead)");
        }
    }

    public List<Entity> getAllEntities() {
        List<Entity> out = new ArrayList<>();
        if (held != null) {
            for (Held h : held) out.add(h.entity);
            return out;
        }
        for (org.bukkit.entity.Entity e : world.getWorld().getChunkAt(chunkX, chunkZ).getEntities()) {
            out.add(((org.bukkit.craftbukkit.entity.CraftEntity) e).getHandle());
        }
        return out;
    }

    public boolean isEmpty() { return held != null ? held.isEmpty() : getAllEntities().isEmpty(); }

    /** 살아 있는 엔티티의 Bukkit 손잡이. */
    public org.bukkit.entity.Entity[] getChunkEntities() {
        List<org.bukkit.entity.Entity> out = new ArrayList<>();
        for (Entity e : getAllEntities()) {
            org.bukkit.entity.Entity bukkit = e.getBukkitEntity();
            if (bukkit != null && bukkit.isValid()) out.add(bukkit);
        }
        return out.toArray(new org.bukkit.entity.Entity[0]);
    }

    // ------------------------------------------------------------------ 상자 안에서 찾기(아래 구역부터, 한 구역 안에서는 들어온 차례)

    private List<Entity> bySection() {
        List<Held> all = new ArrayList<>();
        if (held != null) all.addAll(held);
        else for (Entity e : getAllEntities()) all.add(new Held(e, SectionPos.blockToSectionCoord(e.getBlockY())));
        all.sort(Comparator.comparingInt(h -> Math.max(minSection, Math.min(maxSection, h.section))));
        List<Entity> out = new ArrayList<>(all.size());
        for (Held h : all) out.add(h.entity);
        return out;
    }

    private static boolean touches(Entity e, AABB box) {
        AABB b = e.getBoundingBox();
        return b.minX < box.maxX && b.maxX > box.minX && b.minY < box.maxY && b.maxY > box.minY && b.minZ < box.maxZ && b.maxZ > box.minZ;
    }

    @SuppressWarnings("unchecked")
    private <T> void collect(Entity except, AABB box, List<? super T> into, Predicate<Entity> kind, Predicate<? super T> predicate, boolean parts) {
        for (Entity e : bySection()) {
            if (e == except || !touches(e, box)) continue;
            if (kind.test(e) && (predicate == null || predicate.test((T) e))) into.add((T) e);
            if (!parts || !(e instanceof EnderDragon dragon)) continue;
            for (Entity part : dragon.getSubEntities()) {
                if (part == except || !touches(part, box) || !kind.test(part)) continue;
                if (predicate == null || predicate.test((T) part)) into.add((T) part);
            }
        }
    }

    /** 다른 엔티티가 뚫지 못하는 것(보트·셜커 등). */
    public void getHardCollidingEntities(Entity except, AABB box, List<Entity> into, Predicate<? super Entity> predicate) {
        this.<Entity>collect(except, box, into, org.domi.furnace.compat.nms.NmsEntitySections::isHardColliding, predicate, false);
    }

    /** 드래곤 부위까지. */
    public void getEntities(Entity except, AABB box, List<Entity> into, Predicate<? super Entity> predicate) {
        this.<Entity>collect(except, box, into, e -> true, predicate, true);
    }

    public void getEntitiesWithoutDragonParts(Entity except, AABB box, List<Entity> into, Predicate<? super Entity> predicate) {
        this.<Entity>collect(except, box, into, e -> true, predicate, false);
    }

    /** 그 종류만(null 이면 모두). */
    public <T extends Entity> void getEntities(EntityType<?> type, AABB box, List<? super T> into, Predicate<? super T> predicate) {
        this.<T>collect(null, box, into, e -> type == null || e.getType() == type, predicate, false);
    }

    /** 그 클래스만(드래곤 부위까지). */
    public <T extends Entity> void getEntities(Class<? extends T> clazz, Entity except, AABB box, List<? super T> into, Predicate<? super T> predicate) {
        this.<T>collect(except, box, into, clazz::isInstance, predicate, true);
    }

    // ------------------------------------------------------------------ 넣고 빼기(플러그인이 만든 묶음만)

    /** 이미 들어 있으면 거짓. */
    public boolean addEntity(Entity entity, int chunkSection) {
        mustOwn("addEntity");
        for (Held h : held) if (h.entity == entity) return false;
        return held.add(new Held(entity, chunkSection));
    }

    public boolean removeEntity(Entity entity, int chunkSection) {
        mustOwn("removeEntity");
        return held.removeIf(h -> h.entity == entity);
    }

    /** 이 묶음의 엔티티를 다른 묶음에도 넣는다. */
    public void mergeInto(ChunkEntitySlices slices) {
        for (Entity e : getAllEntities()) slices.addEntity(e, SectionPos.blockToSectionCoord(e.getBlockY()));
    }

    public boolean isTransient() { return isTransient; }

    public void setTransient(boolean value) {
        mustOwn("setTransient");
        isTransient = value;
    }

    public boolean isPreventingStatusUpdates() { return preventStatusUpdates; }

    public boolean startPreventingStatusUpdates() {
        mustOwn("startPreventingStatusUpdates");
        boolean before = preventStatusUpdates;
        preventStatusUpdates = true;
        return before;
    }

    public void stopPreventingStatusUpdates(boolean before) {
        mustOwn("stopPreventingStatusUpdates");
        preventStatusUpdates = before;
    }

    // ------------------------------------------------------------------ 저장·이벤트

    /** 저장 파일에 들어가는 꼴(저장할 것이 없으면 null). */
    public CompoundTag save() {
        List<Entity> keep = new ArrayList<>();
        for (Entity e : getAllEntities()) if (e.shouldBeSaved()) keep.add(e);
        return keep.isEmpty() ? null
                : net.minecraft.world.level.chunk.storage.EntityStorage.saveEntityChunk(keep, new ChunkPos(chunkX, chunkZ), world);
    }

    public void callEntitiesLoadEvent() {
        org.bukkit.craftbukkit.event.CraftEventFactory.callEntitiesLoadEvent(world, new ChunkPos(chunkX, chunkZ), getAllEntities());
    }

    public void callEntitiesUnloadEvent() {
        org.bukkit.craftbukkit.event.CraftEventFactory.callEntitiesUnloadEvent(world, new ChunkPos(chunkX, chunkZ), getAllEntities());
    }
}
