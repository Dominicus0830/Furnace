package io.papermc.paper.chunk.system.entity;

import io.papermc.paper.world.ChunkEntitySlices;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;

/**
 * Paper 월드 엔티티 찾기 자리(N2b-6 — 플러그인이 쓰는 것만): {@code ServerLevel#getEntityLookup()}. 청크별 엔티티 묶음
 * ({@link #getChunk}), 엔티티 넣기({@link #addNewEntity}), 상자 안 찾기.
 */
public final class EntityLookup implements net.minecraft.world.level.entity.LevelEntityGetter<Entity> {

    public final ServerLevel world;

    /** Paper: callback 은 넣고 뺄 때의 알림 — 서버가 스스로 하므로 부르지 않는다. */
    public EntityLookup(ServerLevel level, net.minecraft.world.level.entity.LevelCallback<Entity> callback) { this.world = level; }

    /** Paper: 네트워크 id 로 찾기({@link ServerLevel#getEntity(int)} 와 같다). */
    @Override
    public Entity get(int id) { return world.getEntity(id); }

    /** Paper: UUID 로 찾기({@link ServerLevel#getEntity(java.util.UUID)} 와 같다). */
    @Override
    public Entity get(java.util.UUID uuid) { return world.getEntity(uuid); }

    /** Paper: 이 월드의 엔티티 전부(부른 때의 스냅샷 — {@code Level#getEntities().getAll()} 과 같다). */
    @Override
    public Iterable<Entity> getAll() {
        java.util.List<Entity> out = new java.util.ArrayList<>();
        for (var e : world.getWorld().furnaceHandle().entitiesSnapshot()) {
            out.add(((org.bukkit.craftbukkit.entity.CraftEntity) org.domi.furnace.compat.paper.Compat.entity(e)).getHandle());
        }
        return out;
    }

    /** Paper: 이 월드의 엔티티 전부(사본). */
    public Entity[] getAllCopy() {
        java.util.List<Entity> out = new java.util.ArrayList<>();
        for (Entity e : getAll()) out.add(e);
        return out.toArray(new Entity[0]);
    }

    /** Paper: 그 종류의 엔티티를 하나씩 넘긴다(받는 쪽이 그만두라고 할 때까지). */
    public <U extends Entity> void get(net.minecraft.world.level.entity.EntityTypeTest<Entity, U> test, net.minecraft.util.AbortableIterationConsumer<U> consumer) {
        for (Entity e : getAll()) {
            U cast = tryCast(test, e);
            if (cast != null && consumer.accept(cast).shouldAbort()) return;
        }
    }

    /** {@code EntityTypeTest#tryCast} — 생성 틀에는 없는 추상 메서드라(전체 껍데기에만 있다) 이름으로 부른다. */
    private static final class TryCast {
        static final java.lang.invoke.MethodHandle CALL;

        static {
            try {
                CALL = java.lang.invoke.MethodHandles.publicLookup().findVirtual(net.minecraft.world.level.entity.EntityTypeTest.class, "tryCast",
                        java.lang.invoke.MethodType.methodType(Object.class, Object.class));
            } catch (ReflectiveOperationException e) {
                throw new ExceptionInInitializerError(e);
            }
        }
    }

    @SuppressWarnings("unchecked")
    private static <U extends Entity> U tryCast(net.minecraft.world.level.entity.EntityTypeTest<Entity, U> test, Entity e) {
        try {
            return (U) TryCast.CALL.invoke(test, e);
        } catch (RuntimeException | Error x) {
            throw x;
        } catch (Throwable x) {
            throw new IllegalStateException(x);
        }
    }

    /** Paper: 색인을 고치는 중인 엔티티가 아니면 참. 서버는 한 번에 옮기므로 플러그인 코드에서는 늘 참이다. */
    public boolean canRemoveEntity(Entity entity) { return true; }

    /** Paper: 그 UUID 의 엔티티가 있는가. */
    public boolean hasEntity(java.util.UUID uuid) { return get(uuid) != null; }

    /** 그 청크가 로드돼 있으면 그 청크의 엔티티 묶음, 아니면 null(Paper: 엔티티 묶음이 없으면 null). */
    public ChunkEntitySlices getChunk(int chunkX, int chunkZ) {
        return world.getChunkSource().hasChunk(chunkX, chunkZ) ? ChunkEntitySlices.furnaceOf(world, chunkX, chunkZ) : null;
    }

    /** 올라와 있는 청크의 묶음. 서버는 엔티티 묶음만 따로 만들지 않으므로 청크가 없으면 거절한다. */
    public ChunkEntitySlices getOrCreateChunk(int chunkX, int chunkZ) {
        return world.chunkTaskScheduler.chunkHolderManager.getOrCreateEntityChunk(chunkX, chunkZ, false);
    }

    /**
     * Paper: 이벤트 없이 엔티티를 월드에 넣는다(T-212 — FAWE 가 엔티티 이벤트를 끈 붙여 넣기에 쓴다). {@code EntityType#create} 로 만든 엔티티만 넣고,
     * 같은 UUID 가 이미 있거나 넣기 전에 지웠거나 이미 월드에 있으면 거짓. 스폰 이유·generation 필드는 건드리지 않는다(Paper 와 같다).
     */
    public boolean addNewEntity(Entity entity) { return entity.furnaceAddToWorld(world, null, false); }

    /** Paper: 이 월드의 엔티티 수(부른 때의 스냅샷). */
    private int furnaceCount() { return world.getWorld().furnaceHandle().entitiesSnapshot().size(); }

    /** Paper: 색인 크기를 늘어놓은 문자열. 서버는 색인 하나라 id·UUID·올라온 수가 같고, 구역 표는 없다(0). */
    public String getDebugInfo() {
        int n = furnaceCount();
        return "count_id:" + n + ",count_uuid:" + n + ",count_accessible:" + n + ",region_count:0";
    }

    /** Paper: 저장 파일에서 읽은 그 청크의 엔티티를 이벤트 없이 넣는다. */
    public void addLegacyChunkEntities(java.util.List<Entity> entities) { addChunkEntities(entities); }

    /** Paper: 엔티티 저장 파일에서 읽은 것(위와 같다). */
    public void addEntityChunkEntities(java.util.List<Entity> entities) { addChunkEntities(entities); }

    /** Paper: 월드 생성이 만든 그 청크의 엔티티를 이벤트 없이 넣는다(위와 같다). */
    public void addWorldGenChunkEntities(java.util.List<Entity> entities) { addChunkEntities(entities); }

    private void addChunkEntities(java.util.List<Entity> entities) {
        for (Entity e : entities) {
            if (e.isPassenger()) continue;   // 탈것을 넣을 때 함께 들어간다
            for (Entity one : e.getSelfAndPassengers().toList()) addNewEntity(one);
        }
    }

    /** Paper: 상자와 겹치는, 다른 엔티티가 뚫지 못하는 엔티티(보트·셜커 등 — except 가 부딪힐 수 있는 것). */
    public void getHardCollidingEntities(Entity except, net.minecraft.world.phys.AABB box, java.util.List<Entity> into,
                                         java.util.function.Predicate<? super Entity> predicate) {
        io.papermc.paper.util.CollisionUtil.furnaceHardCollidingEntities(world, except, box, e -> {
            if (predicate == null || predicate.test(e)) into.add(e);
            return false;
        });
    }

    // ------------------------------------------------------------------ 상자 안 엔티티 찾기(Paper Level#getEntities·getEntitiesOfClass 몸통이 부른다)
    // 설계 docs/compat/level-shim-roots-design-2026-12-16.md 4.1. 서버 World#entitiesInBoxNow(바닐라 Level.getEntities(null, box) — 충돌 상자가 겹치는 것,
    // 경계만 닿는 것 제외)를 NMS shim 으로 바꿔 거른다. region 스레드·전역 빌림 구간은 그 메서드 그대로, 비동기 스레드는 색인 사본(Paper 는 잡지 않는다). 차례는 서버(바닐라) 차례다
    // — Paper 는 청크·구역 차례(의도한 차이). 드래곤 부위는 서버가 주는 대로.

    /** 상자와 겹치는 이 월드의 NMS 엔티티(서버 차례). */
    private java.util.List<Entity> inBox(net.minecraft.world.phys.AABB box) {
        var found = org.domi.furnace.compat.nms.NmsChunks.bridge().entitiesInBoxAnyThread(world.getWorld().furnaceHandle(),
                new org.domi.furnace.api.world.Aabb(box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ));
        java.util.List<Entity> out = new java.util.ArrayList<>(found.size());
        for (var e : found) out.add(((org.bukkit.craftbukkit.entity.CraftEntity) org.domi.furnace.compat.paper.Compat.entity(e)).getHandle());
        return out;
    }

    /** 술어를 거쳐 담는다. */
    @SuppressWarnings("unchecked")
    private static <T> void collect(java.util.List<Entity> found, Entity except, java.util.function.Predicate<Entity> accept, java.util.List<? super T> into,
                                       java.util.function.Predicate<? super T> predicate) {
        for (Entity e : found) {
            if (e == except || !accept.test(e)) continue;
            if (predicate != null && !predicate.test((T) e)) continue;
            into.add((T) e);
        }
    }

    /** Paper: 상자와 겹치는 엔티티(except 빼고, 드래곤 부위 포함). */
    public void getEntities(Entity except, net.minecraft.world.phys.AABB box, java.util.List<Entity> into, java.util.function.Predicate<? super Entity> predicate) {
        collect(inBox(box), except, e -> true, into, predicate);
    }

    /** Paper: 드래곤 부위를 빼고. */
    public void getEntitiesWithoutDragonParts(Entity except, net.minecraft.world.phys.AABB box, java.util.List<Entity> into,
                                              java.util.function.Predicate<? super Entity> predicate) {
        collect(inBox(box), except, e -> !(e instanceof net.minecraft.world.entity.boss.EnderDragonPart), into, predicate);
    }

    /** Paper: 그 종류의 엔티티(type 이 null 이면 모든 종류). */
    public <T extends Entity> void getEntities(net.minecraft.world.entity.EntityType<?> type, net.minecraft.world.phys.AABB box, java.util.List<? super T> into,
                                               java.util.function.Predicate<? super T> predicate) {
        collect(inBox(box), null, e -> type == null || e.getType() == type, into, predicate);
    }

    /** Paper: 그 클래스의 엔티티(except 빼고, 드래곤 부위 포함). */
    public <T extends Entity> void getEntities(Class<? extends T> clazz, Entity except, net.minecraft.world.phys.AABB box, java.util.List<? super T> into,
                                               java.util.function.Predicate<? super T> predicate) {
        collect(inBox(box), except, clazz::isInstance, into, predicate);
    }

}
