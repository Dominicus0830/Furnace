package net.minecraft.world.entity;

import java.util.UUID;
import net.minecraft.world.level.Level;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.craftbukkit.entity.CraftEntity;
import org.domi.furnace.compat.nms.UnsupportedNmsCall;

/**
 * 엔티티 shim(Mojang 이름, H6 최소 표면): {@code CraftEntity#getHandle()} 이 돌려준다. 서버 엔티티 객체가 아니라 그 Bukkit 객체를 거쳐
 * Furnace 엔티티 핸들(만든 시점의 스냅샷)을 읽는다 — 위치는 그 스냅샷 값이다. 같은 엔티티는 같은 shim 이다(CraftEntity 마다 하나).
 * 바닐라처럼 equals 는 같은 엔티티인가(바닐라는 네트워크 id, 여기는 UUID)다.
 */
class Entity {

    private static final System.Logger LOG = System.getLogger("FurnaceCompat");

    private org.domi.furnace.compat.nms.NmsEntityCommonFields.Scratch furnaceScratch;

    /** 호환 모듈 전용 — 서버에 짝이 없는 잠깐 쓰는 그릇(처음 쓸 때 만든다). */
    public org.domi.furnace.compat.nms.NmsEntityCommonFields.Scratch furnaceScratch() {
        if (furnaceScratch == null) furnaceScratch = new org.domi.furnace.compat.nms.NmsEntityCommonFields.Scratch();
        return furnaceScratch;
    }

    /** 바닐라 번호 발급기: 서버 발급기와 같은 객체다(플러그인이 리플렉션으로 올려 가짜 엔티티 번호를 받는다). 서버가 없으면 따로 센다. */
    private static volatile java.util.concurrent.atomic.AtomicInteger ENTITY_COUNTER = new java.util.concurrent.atomic.AtomicInteger();

    static {
        org.domi.furnace.compat.nms.NmsChunks.bindEntityCounter(counter -> ENTITY_COUNTER = counter);
    }

    /** 월드의 엔티티면 그 Bukkit 객체. {@link EntityType#create} 로 만들어 아직 월드에 없으면 null — 넣는 순간 묶인다. */
    @org.domi.furnace.compat.nms.NmsLinkedField private volatile CraftEntity bukkitEntity;   // Paper 와 같은 이름 — 플러그인이 리플렉션으로 제 CraftEntity 를 넣는다(그 객체도 같은 핸들을 감싼다)
    /** 아직 월드에 없는 엔티티의 상태(T-212). 월드에 넣으면 null. */
    private volatile Detached detached;

    /** Paper 필드: 월드 생성 중에 넣는 엔티티인가(이벤트를 미룬다). 넣을 때 거짓이 된다(Paper addEntity 와 같다). */
    private volatile boolean furnaceGeneration;

    /** 호환 모듈 전용({@code generation} 필드 읽기 — Paper 공개 필드는 리다이렉트로만 닿는다). */
    public boolean furnaceGenerationField() { return furnaceGeneration; }

    /** 호환 모듈 전용({@code generation} 필드 쓰기). */
    public void furnaceSetGenerationField(boolean value) { furnaceGeneration = value; }
    /** 호환 모듈 전용({@code spawnReason} 필드 읽기). 월드 밖에서 저장을 읽었으면(load) 거기 적힌·짐작한 이유가 있다(Paper 와 같다). 플레이어는 늘 DEFAULT. */
    public org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason furnaceSpawnReason() {
        if (this instanceof net.minecraft.world.entity.player.Player) return org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason.DEFAULT;
        String name = (String) furnaceNamedField("Entity#spawnReason", "Entity#spawnReason");
        if (name != null) {
            for (var r : org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason.values()) if (r.name().equals(name)) return r;
        }
        return detached != null && name == null ? null : org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason.DEFAULT;
    }

    /** 호환 모듈 전용({@code spawnReason} 필드 쓰기). */
    public void furnaceSpawnReason(org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason value) {
        furnaceSetNamedField("Entity#spawnReason", "Entity#spawnReason", value == null ? null : value.name());
    }

    /** Paper 필드 {@code Entity.forceDrops} 의 저장 칸 — 서버에 같은 개념이 없는 Paper 쪽 상태라 엔티티마다 제 값을 쥔다(필드 리다이렉트로만 읽고 쓴다). */
    private volatile boolean furnaceForceDrops;

    /** {@code projectileSource} 를 아직 쓴 적 없음을 뜻하는 표지(null 도 쓸 수 있는 값이라 따로 둔다). */
    public static final Object FURNACE_UNSET = new Object();

    /** Paper 필드 {@code Entity.projectileSource} 의 저장 칸(명시한 값, 쓴 적 없으면 {@link #FURNACE_UNSET}) — Paper 쪽 상태. */
    private volatile Object furnaceProjectileSource = FURNACE_UNSET;

    /** 호환 모듈 전용({@code projectileSource} 필드 읽기): 명시한 값 또는 {@link #FURNACE_UNSET}. */
    public Object furnaceProjectileSourceRaw() { return furnaceProjectileSource; }

    /** 호환 모듈 전용({@code projectileSource} 필드 쓰기). */
    public void furnaceSetProjectileSourceRaw(Object value) { furnaceProjectileSource = value; }

    /** 호환 모듈 전용({@code forceDrops} 필드 읽기). */
    public boolean furnaceForceDropsField() { return furnaceForceDrops; }

    /** 호환 모듈 전용({@code forceDrops} 필드 쓰기). */
    public void furnaceSetForceDropsField(boolean value) { furnaceForceDrops = value; }

    /**
     * 생성기 전용 생성자(T-232): 엔티티 객체는 그 종류의 바닐라 클래스로 만든다({@link org.domi.furnace.compat.nms.NmsEntityKinds}). 재료는 표지에 실려 온다 —
     * 월드의 엔티티면 그 Bukkit 객체, {@link EntityType#create} 로 만든 아직 월드에 없는 엔티티면 종류와 레벨(바닐라 생성자처럼 자리 0,0,0·방향 0).
     * 플러그인이 상속해 새 엔티티를 만드는 것은 지원하지 않는다(설계 등급 C, 몹 상속은 T-237 설계 뒤).
     */
    protected Entity(org.domi.furnace.compat.nms.ShimCtor tag) {
        Object p = tag.payload();
        if (p instanceof CraftEntity c) this.bukkitEntity = c;
        else if (p instanceof org.domi.furnace.compat.nms.NmsEntityKinds.Fresh f) this.detached = new Detached(f.type(), f.level(), this);
        else throw new IllegalArgumentException("entity shim made without a Bukkit entity or a fresh entity: " + p);
    }

    /**
     * CraftBukkit 이 더한 메서드: 이 엔티티의 Bukkit 객체. 아직 월드에 넣지 않은 엔티티도 Paper 처럼 그 종류의 CraftEntity 를 준다 —
     * 월드 밖 엔티티의 상태 손잡이({@link org.domi.furnace.compat.nms.DetachedEntityHandle})를 감싸고, 쓰기는 기록해 두었다가 넣을 때 서버가 재생한다.
     * 넣은 뒤에도 같은 객체다(넣기 전에 UUID 로 예약해 스폰 이벤트의 getEntity() 도 이 객체).
     */
    public CraftEntity getBukkitEntity() { return furnaceCraft(); }

    /** 호환 모듈 전용 — 플러그인이 재정의한 {@link #getBukkitEntity} 를 거치지 않는 Furnace 의 Bukkit 객체(CraftEntity 생성자가 쓴다). */
    public CraftEntity furnaceCraft() {
        CraftEntity b = bukkitEntity;
        if (b != null) return b;
        Detached d = detached;
        if (d == null) {   // 방금 넣어졌다
            b = bukkitEntity;
            if (b != null) return b;
            throw notInWorld("Entity#getBukkitEntity");
        }
        return d.craft(this);
    }

    /** 호환 모듈 전용 — 칸에 든 Bukkit 객체 그대로(플러그인이 재정의한 getBukkitEntity 를 거치지 않는다). 아직 월드에 없는 엔티티면 null 일 수 있다. */
    public CraftEntity furnaceBukkitRaw() { return bukkitEntity; }

    /** 월드에 있는 엔티티의 Furnace 핸들(월드 밖 엔티티는 이 shim 의 월드 밖 분기가 따로 답한다 — 여기 오면 UnsupportedNmsCall). */
    private org.domi.furnace.api.entity.Entity f() {
        CraftEntity b = bukkitEntity;
        if (b == null) throw notInWorld("Entity");
        return b.furnaceHandle();
    }

    /** 월드에 있는 엔티티의 자리 값 하나(0~2 좌표, 3 몸, 4 위아래, 5 머리): 주인 스레드면 지금 값 — 목표가 몹 객체를 여러 틱 쥐고 있어도 따라간다. */
    private double furnacePlace(int what) { return org.domi.furnace.compat.nms.NmsChunks.bridge().entityPlaceNow(f(), what); }

    private static UnsupportedNmsCall notInWorld(String what) {
        return new UnsupportedNmsCall(what, "the entity was made with EntityType#create and is not in a world yet - Furnace makes the server entity when"
                + " it is added (ServerLevel#addFreshEntity)");
    }

    public UUID getUUID() {
        Detached d = detached;
        if (d != null) {   // 바닐라 생성자가 UUID 를 고른다 — 세션 엔티티가 같은 씨앗으로 먼저 고른 값(넣은 엔티티와 같다), setUUID·load 가 정했으면 그것
            synchronized (d) { return d.uuid(); }
        }
        return f().uniqueId();
    }

    public String getStringUUID() { return getUUID().toString(); }

    /** 바닐라 {@code level().getServer()} — Furnace 의 월드는 모두 이 서버의 것이다(월드에 아직 없는 엔티티도). */
    public net.minecraft.server.MinecraftServer getServer() { return net.minecraft.server.MinecraftServer.getServer(); }

    public final double getX() { Detached d = detached; return d != null ? d.x : furnacePlace(0); }

    public final double getY() { Detached d = detached; return d != null ? d.y : furnacePlace(1); }

    public final double getZ() { Detached d = detached; return d != null ? d.z : furnacePlace(2); }

    public float getYRot() { Detached d = detached; return d != null ? d.yRot : (float) furnacePlace(3); }

    public float getXRot() { Detached d = detached; return d != null ? d.xRot : (float) furnacePlace(4); }

    /** 바닐라 Entity#getYHeadRot: 살아 있는 엔티티의 머리 방향(그 밖은 0). */
    public float getYHeadRot() {
        Detached d = detached;
        if (d != null) return this instanceof net.minecraft.world.entity.LivingEntity ? d.yHeadRot : 0.0F;
        return f() instanceof org.domi.furnace.api.entity.LivingEntity ? (float) furnacePlace(5) : 0.0F;
    }

    /** CraftBukkit 이 더한 메서드: Bukkit Location 의 yaw 가 되는 값(살아 있는 엔티티는 머리 방향, 그 밖은 몸 방향). */
    public float getBukkitYaw() {
        Detached d = detached;
        if (d != null) return this instanceof net.minecraft.world.entity.LivingEntity ? d.yHeadRot : d.yRot;
        return (float) furnacePlace(5);
    }

    /** 바닐라: 위치(주인 스레드면 지금 값, 아니면 스냅샷). */
    public net.minecraft.world.phys.Vec3 position() { return new net.minecraft.world.phys.Vec3(getX(), getY(), getZ()); }

    /** 바닐라: 발 밑 칸 좌표(각 축 내림). */
    public net.minecraft.core.BlockPos blockPosition() { return net.minecraft.core.BlockPos.containing(getX(), getY(), getZ()); }

    /** 바닐라: 있는 청크 좌표. */
    public net.minecraft.world.level.ChunkPos chunkPosition() { return new net.minecraft.world.level.ChunkPos(blockPosition()); }

    /** 바닐라: 엔티티 종류(키로 같은 객체). */
    public EntityType<?> getType() {
        Detached d = detached;
        return d != null ? d.type : EntityType.of(net.minecraft.resources.ResourceLocation.parse(f().type()));
    }

    /** 이 엔티티가 있는 월드의 shim(아직 월드에 없으면 만들 때 준 레벨). */
    public Level level() {
        Detached d = detached;
        return d != null ? d.level : ((CraftWorld) getBukkitEntity().getWorld()).getHandle();
    }

    /** 바닐라: 지워졌는가(주인 스레드면 지금 값, 아니면 스냅샷 시점; 이 shim 으로 {@link #discard} 했으면 참). */
    public final boolean isRemoved() {
        // 바닐라 생성자로 만든 월드에 없는 플레이어(FAWE 가짜 플레이어): 지워지지 않았다(Paper 는 final 이라 ServerPlayer 가 덮지 않는다)
        if (furnaceOutsideWorld()) return false;
        Detached d = detached;
        return d != null ? d.removed : gone != null || !org.domi.furnace.compat.nms.NmsChunks.bridge().entityValidNow(f());
    }

    /**
     * 접속한 플레이어를 지운다. 서버 플레이어는 월드 엔티티 목록이 아니라 접속 처리기가 쥐고 있어 월드에서만 떼어 낼 수 없다 — 이유가 "내보냄"
     * (DISCARDED·KILLED)이면 연결을 끊는다(Paper 에선 월드에서 빠진 채 연결만 남는 어중간한 상태가 돼 곧 끊긴다). 청크 내림·차원 이동 이유는 서버가
     * 스스로 처리하므로 아무 일도 하지 않는다. 이미 접속이 끊겼으면 아무 일 없다.
     */
    private static void furnaceRemovePlayer(org.domi.furnace.api.entity.Player p, RemovalReason reason) {
        if (reason == RemovalReason.UNLOADED_TO_CHUNK || reason == RemovalReason.UNLOADED_WITH_PLAYER || reason == RemovalReason.CHANGED_DIMENSION) return;
        if (!p.isOnline()) return;
        p.kick(org.domi.furnace.api.text.Text.translatable("disconnect.disconnected"), org.domi.furnace.api.event.player.PlayerKickEvent.Cause.PLUGIN);
    }

    /** 이 shim 이 엔티티를 지운 이유(스냅샷은 그 뒤에도 살아 있는 값이고, 서버 엔티티는 이미 없어 이유를 다시 물을 수 없다). 안 지웠으면 null. */
    private volatile RemovalReason gone;

    /** 호환 모듈 전용 — 이 shim 이 지웠으면 그 이유, 아니면 null. */
    public RemovalReason furnaceGone() { return gone; }

    private org.domi.furnace.api.world.World furnaceWorld() { return ((CraftWorld) getBukkitEntity().getWorld()).furnaceHandle(); }

    /**
     * 바닐라 {@code Entity#save}(T-212): 그 엔티티를 가진 스레드에서 서버가 저장한 NBT("id" 포함, 승객까지)를 tag 에 넣고 참. 승객·플레이어·저장하지 않는
     * 상태·이미 사라진 엔티티는 거짓(tag 는 그대로). 스레드 규칙은 {@link org.domi.furnace.compat.nms.NmsEntities}(FAWE 작업 스레드는 주인을 기다린다).
     * 내용은 서버가 월드에 저장하는 꼴과 같다 — Paper 가 더하는 Bukkit·Spigot·Paper 키(WorldUUID·Spigot.ticksLived·Paper.Origin 등)는 없다.
     */
    public boolean furnaceSave(net.minecraft.nbt.CompoundTag tag) {
        org.domi.furnace.compat.nms.NmsEntityOwner.read(this, "Entity#save");
        if (detached != null) {   // 월드 밖: 세션 엔티티를 저장한다(지워졌거나 탈것에 탔으면 거짓 — 바닐라 save 와 같다)
            if (detached.removed || detached.vehicleNow() != null) return false;
            return detachedSave(tag, true);
        }
        var h = f();
        if (h instanceof org.domi.furnace.api.entity.Player) return false;   // 플레이어는 저장하지 않는 종류(바닐라 getEncodeId null)
        var b = org.domi.furnace.compat.nms.NmsChunks.bridge();
        org.domi.furnace.api.nbt.NbtCompound saved = org.domi.furnace.compat.nms.NmsEntities.call(furnaceWorld(), h, "Entity#save", () -> b.entitySaveNow(h));
        if (saved == null) return false;
        net.minecraft.nbt.CompoundTag t = net.minecraft.nbt.CompoundTag.fromFurnace(saved);
        for (String k : t.keySet()) tag.put(k, t.get(k));
        return true;
    }

    // ------------------------------------------------------------------ 1.21.6 저장 값 형식(ValueOutput·ValueInput): 내용은 NBT 묶음으로 만들어 한 번에 옮긴다

    public boolean save(net.minecraft.world.level.storage.ValueOutput output) {
        org.domi.furnace.compat.nms.NmsEntityOwner.read(this, "Entity#save");
        var tag = new net.minecraft.nbt.CompoundTag();
        boolean saved = furnaceSave(tag);
        if (saved) org.domi.furnace.compat.nms.NmsValueIo.write(output, tag);
        return saved;
    }

    public boolean saveAsPassenger(net.minecraft.world.level.storage.ValueOutput output) {
        org.domi.furnace.compat.nms.NmsEntityOwner.read(this, "Entity#saveAsPassenger");
        var tag = new net.minecraft.nbt.CompoundTag();
        boolean saved = furnaceSaveAsPassenger(tag);
        if (saved) org.domi.furnace.compat.nms.NmsValueIo.write(output, tag);
        return saved;
    }

    public boolean saveAsPassenger(net.minecraft.world.level.storage.ValueOutput output, boolean includeAll, boolean includeNonSaveable, boolean forceSerialization) {
        org.domi.furnace.compat.nms.NmsEntityOwner.read(this, "Entity#saveAsPassenger");
        var tag = new net.minecraft.nbt.CompoundTag();
        boolean saved = furnaceSaveAsPassenger(tag, includeAll, includeNonSaveable, forceSerialization);
        if (saved) org.domi.furnace.compat.nms.NmsValueIo.write(output, tag);
        return saved;
    }

    public void saveWithoutId(net.minecraft.world.level.storage.ValueOutput output) {
        org.domi.furnace.compat.nms.NmsEntityOwner.read(this, "Entity#saveWithoutId");
        org.domi.furnace.compat.nms.NmsValueIo.write(output, furnaceSaveWithoutId(new net.minecraft.nbt.CompoundTag()));
    }

    public void saveWithoutId(net.minecraft.world.level.storage.ValueOutput output, boolean includeAll, boolean includeNonSaveable, boolean forceSerialization) {
        org.domi.furnace.compat.nms.NmsEntityOwner.read(this, "Entity#saveWithoutId");
        org.domi.furnace.compat.nms.NmsValueIo.write(output, furnaceSaveWithoutId(new net.minecraft.nbt.CompoundTag(), includeAll, includeNonSaveable, forceSerialization));
    }

    public void load(net.minecraft.world.level.storage.ValueInput input) {
        org.domi.furnace.compat.nms.NmsEntityOwner.write(this, "Entity#load");
        furnaceLoad(org.domi.furnace.compat.nms.NmsValueIo.tag(input));
    }

    /** 월드 밖 엔티티의 저장: 서버 빈 레벨 세션의 엔티티를 저장한 NBT 를 tag 에 넣는다. 저장하지 않는 종류면 거짓. */
    private boolean detachedSave(net.minecraft.nbt.CompoundTag tag, boolean withId) {
        org.domi.furnace.api.nbt.NbtCompound saved;
        synchronized (detached) { saved = detached.session().save(withId); }
        if (saved == null) return false;
        net.minecraft.nbt.CompoundTag t = net.minecraft.nbt.CompoundTag.fromFurnace(saved);
        for (String k : t.keySet()) tag.put(k, t.get(k));
        // 탄 승객(Passengers)은 서버 샌드박스가 거울 연결로 직접 저장한다(저장하지 않는 것은 빼고 탄 순서로)
        return true;
    }

    /**
     * 바닐라 {@code Entity#discard}(T-212): 지움 이유 DISCARDED 로 지운다 — Paper 도 원인 없는 discard 에는 EntityRemoveEvent 를 내지 않는다. 이미 사라졌으면
     * 아무 일 없다. 스레드 규칙은 {@link #save(net.minecraft.world.level.storage.ValueOutput)} 와 같다(FAWE 는 동기 작업 = 전역 스레드의 빌림 구간에서 부른다).
     */
    public final void discard() {
        org.domi.furnace.compat.nms.NmsEntityOwner.write(this, "Entity#discard");
        Detached d = detached;
        if (d != null) {   // 바닐라: 넣기 전에 지운 엔티티는 addFreshEntity 가 거짓
            d.removed = true;
            d.onRemoved(true, true);
            return;
        }
        var h = f();
        if (h instanceof org.domi.furnace.api.entity.Player p) {
            furnaceRemovePlayer(p, RemovalReason.DISCARDED);
            return;
        }
        var b = org.domi.furnace.compat.nms.NmsChunks.bridge();
        org.domi.furnace.compat.nms.NmsEntities.call(furnaceWorld(), h, "Entity#discard", () -> {
            b.entityDiscardNow(h);
            return null;
        });
        gone = RemovalReason.DISCARDED;
    }

    /**
     * 바닐라 {@code Entity#saveAsPassenger}(NMS shim 5e-3 — Axiom 이 엔티티를 복사할 때 쓴다): {@link #save(net.minecraft.world.level.storage.ValueOutput)} 와 같되 승객이어도 저장한다("id" 와 승객까지).
     * 플레이어·저장하지 않는 지움 이유·이미 사라진 엔티티는 거짓(tag 는 그대로). 스레드 규칙은 {@link #save(net.minecraft.world.level.storage.ValueOutput)} 와 같다.
     */
    public boolean furnaceSaveAsPassenger(net.minecraft.nbt.CompoundTag tag) {
        org.domi.furnace.compat.nms.NmsEntityOwner.read(this, "Entity#saveAsPassenger");
        if (detached != null) return !detached.removed && detachedSave(tag, true);
        var h = f();
        if (h instanceof org.domi.furnace.api.entity.Player) return false;
        var b = org.domi.furnace.compat.nms.NmsChunks.bridge();
        org.domi.furnace.api.nbt.NbtCompound saved = org.domi.furnace.compat.nms.NmsEntities.call(furnaceWorld(), h, "Entity#saveAsPassenger",
                () -> b.entitySaveAsPassengerNow(h));
        if (saved == null) return false;
        net.minecraft.nbt.CompoundTag t = net.minecraft.nbt.CompoundTag.fromFurnace(saved);
        for (String k : t.keySet()) tag.put(k, t.get(k));
        return true;
    }

    /**
     * Paper {@code saveAsPassenger(tag, includeAll, includeNonSaveable, forceSerialization)}: includeAll 이 거짓이면 새 엔티티의 밑그림이 되게 자리·UUID 를
     * 뺀다(승객까지). includeNonSaveable 은 저장하지 않는 종류도, forceSerialization 은 지워졌거나 남기지 않는(persist=false) 엔티티도 적는다.
     */
    public boolean furnaceSaveAsPassenger(net.minecraft.nbt.CompoundTag tag, boolean includeAll, boolean includeNonSaveable, boolean forceSerialization) {
        org.domi.furnace.compat.nms.NmsEntityOwner.read(this, "Entity#saveAsPassenger");
        var full = new net.minecraft.nbt.CompoundTag();
        if (!furnaceSaveAsPassenger(full)) {
            RemovalReason removed = org.domi.furnace.compat.nms.NmsEntityFields.entityRemovalReason(this);
            if (removed != null && !removed.shouldSave() && !forceSerialization) return false;
            if (!getType().canSerialize() && !includeNonSaveable || !forceSerialization && !org.domi.furnace.compat.nms.NmsEntityFields.entityPersist(this)) return false;   // 강제 저장이면 persist 를 묻지 않는다(접속 플레이어에는 없는 값)
            full = new net.minecraft.nbt.CompoundTag();
            full.putString("id", EntityType.getKey(getType()).toString());
            furnaceSaveWithoutId(full);
        }
        if (!includeAll) org.domi.furnace.compat.nms.NmsEntityCopies.strip(full, full.getStringOr("id", ""));
        for (String k : full.keySet()) tag.put(k, full.get(k));
        return true;
    }

    /** Paper {@code saveWithoutId(tag, includeAll, includeNonSaveable, forceSerialization)}: 빼는 것은 {@link #furnaceSaveAsPassenger(net.minecraft.nbt.CompoundTag, boolean, boolean, boolean)} 와 같다. */
    public net.minecraft.nbt.CompoundTag furnaceSaveWithoutId(net.minecraft.nbt.CompoundTag tag, boolean includeAll, boolean includeNonSaveable, boolean forceSerialization) {
        org.domi.furnace.compat.nms.NmsEntityOwner.read(this, "Entity#saveWithoutId");
        if (includeAll) return furnaceSaveWithoutId(tag);
        var full = furnaceSaveWithoutId(new net.minecraft.nbt.CompoundTag());
        org.domi.furnace.compat.nms.NmsEntityCopies.strip(full, EntityType.getKey(getType()).toString());
        for (String k : full.keySet()) tag.put(k, full.get(k));
        return tag;
    }

    /**
     * 바닐라 {@code Entity#remove(reason)}(NMS shim 5e-3 — Axiom 엔티티 지우기): 그 이유로 지운다(이벤트 없음 — Paper 도 원인이 없으면 EntityRemoveEvent 를
     * 내지 않는다). 아직 월드에 없는 엔티티는 지운 것으로만 표시한다(넣으면 거짓). 플레이어는 지원하지 않는다({@link #discard} 와 같다).
     */
    public void remove(RemovalReason reason) {
        org.domi.furnace.compat.nms.NmsEntityOwner.write(this, "Entity#remove");
        Detached d = detached;
        if (d != null) {
            d.removed = true;
            d.onRemoved(reason.destroy, reason != RemovalReason.UNLOADED_TO_CHUNK);
            return;
        }
        var h = f();
        if (h instanceof org.domi.furnace.api.entity.Player p) {
            furnaceRemovePlayer(p, reason);
            return;
        }
        var b = org.domi.furnace.compat.nms.NmsChunks.bridge();
        org.domi.furnace.compat.nms.NmsEntities.call(furnaceWorld(), h, "Entity#remove", () -> {
            b.entityRemoveNow(h, reason.name());
            return null;
        });
        gone = reason;
    }

    /**
     * Paper {@code Entity#discard(cause)}: {@code remove(DISCARDED, cause)} 와 같다 — 원인이 있으면 지우기 직전 EntityRemoveEvent 를 낸다.
     * 아직 월드에 없는 엔티티도 지우기 직전에 이벤트를 내고 지운 것으로 표시한다.
     */
    public final void discard(org.bukkit.event.entity.EntityRemoveEvent.Cause cause) {
        org.domi.furnace.compat.nms.NmsEntityOwner.write(this, "Entity#discard");
        if (cause == null) {
            discard();
            return;
        }
        remove(RemovalReason.DISCARDED, cause);
    }

    /** Paper {@code Entity#remove(reason, cause)}: 원인이 있으면 지우기 직전 EntityRemoveEvent(취소 없음). 범위는 {@link #remove(RemovalReason)} 와 같다. */
    public void remove(RemovalReason reason, org.bukkit.event.entity.EntityRemoveEvent.Cause cause) {
        org.domi.furnace.compat.nms.NmsEntityOwner.write(this, "Entity#remove");
        if (cause == null) {
            remove(reason);
            return;
        }
        Detached d = detached;
        if (d != null) {   // Paper setRemoved: 지우기 직전에 알린다(월드 밖 엔티티도 — 이미 지워졌어도 원인이 있으면 낸다). 잠금 밖에서 — 처리기는 플러그인 코드다
            org.bukkit.Bukkit.getPluginManager().callEvent(new org.bukkit.event.entity.EntityRemoveEvent(getBukkitEntity(), cause));
            d.removed = true;
            d.onRemoved(true, true);   // remove(DISCARDED, cause)
            return;
        }
        var h = f();
        if (h instanceof org.domi.furnace.api.entity.Player p) {
            furnaceRemovePlayer(p, reason);
            return;
        }
        var b = org.domi.furnace.compat.nms.NmsChunks.bridge();
        org.domi.furnace.compat.nms.NmsEntities.call(furnaceWorld(), h, "Entity#remove", () -> {
            b.entityRemoveNow(h, reason.name(), cause.name());
            return null;
        });
        gone = reason;
    }

    /** 바닐라 Entity: 지워지지 않았는가. LivingEntity 는 체력도 본다. */
    public boolean isAlive() { return !isRemoved(); }

    /** 네트워크 엔티티 id(바닐라 getId — Bukkit getEntityId 와 같은 번호). 아직 월드에 없는 엔티티는 만들 때 받은 번호(넣은 뒤에도 같다). */
    public int getId() {
        if (detached != null) return detached.entityId;
        return f().entityId();
    }

    /**
     * 바닐라 {@code setId}: 아직 월드에 없는 엔티티의 번호를 바꾼다(넣은 뒤에도 그 번호다 — 플러그인이 패킷으로만 보여 주는 가짜 엔티티, 바닐라 recreateFromPacket).
     * 월드에 있는 엔티티는 서버의 추적·지역 표가 번호로 찾으므로 바꿀 수 없다(UnsupportedNmsCall).
     */
    public void setId(int id) {
        org.domi.furnace.compat.nms.NmsEntityOwner.write(this, "Entity#setId");
        Detached d = detached;
        if (d == null) {
            if (id == getId()) return;
            if (furnaceOutsideWorld()) {   // 바닐라 생성자로 만든 플레이어(플러그인 NPC)
                org.domi.furnace.compat.nms.NmsChunks.bridge().renumberDetachedPlayer((org.domi.furnace.api.entity.Player) f(), id);
                return;
            }
            throw new UnsupportedNmsCall("Entity#setId", "the network id of an entity that is already in a world cannot change");
        }
        d.renumber(id);
    }

    /** 바닐라 {@code packetPositionCodec} 칸(클라이언트가 이동 패킷을 풀 때만 쓴다). 얇은 껍데기에는 그 클래스 몸통이 없어 처음 읽을 때 만든다. */
    private volatile Object furnacePositionCodec;

    public Object furnacePositionCodec(java.util.function.Supplier<?> make) {
        Object c = furnacePositionCodec;
        if (c == null) synchronized (this) {
            if ((c = furnacePositionCodec) == null) furnacePositionCodec = c = make.get();
        }
        return c;
    }

    // ------------------------------------------------------------------ 모습·탑승 읽기 (NMS shim 5번 묶음)

    /** 바닐라 getBlockX·Y·Z: 지금 칸 좌표(내림). */
    public final int getBlockX() { return net.minecraft.util.Mth.floor(getX()); }

    public final int getBlockY() { return net.minecraft.util.Mth.floor(getY()); }

    public final int getBlockZ() { return net.minecraft.util.Mth.floor(getZ()); }

    /** 바닐라: 그 레벨의 레지스트리 묶음. */
    public net.minecraft.core.RegistryAccess registryAccess() { return level().registryAccess(); }

    /** 바닐라: 그 레벨의 피해 출처 만들기. */
    public net.minecraft.world.damagesource.DamageSources damageSources() { return level().damageSources(); }

    /** 마지막으로 읽은 모습 — 그 뒤 엔티티가 사라지면 이 값으로 답한다(바닐라도 지운 엔티티의 필드는 그대로 읽힌다). 틀린 스레드에는 쓰지 않는다. */
    private volatile org.domi.furnace.api.internal.ChunkInternals.EntityLook lastLook;

    private static final org.domi.furnace.api.internal.ChunkInternals.EntityLook FRESH =
            new org.domi.furnace.api.internal.ChunkInternals.EntityLook((byte) 0, 0, 0, 0, 0, false, false, 0, null, java.util.List.of(), 0, 0, 0, (byte) 0);

    /**
     * 지금 모습. 플레이어는 아무 스레드에서 최근 값(Paper 처럼 경쟁 읽기). 다른 엔티티는 주인 스레드에서 읽고, 다른 스레드 규칙은
     * {@link org.domi.furnace.compat.nms.NmsEntities}(틱 스레드가 아니면 기다리고, 다른 region·전역 스레드는 ThreadOwnershipException).
     * 아직 월드에 없는 엔티티는 바닐라 생성자의 모습(플래그 0·서 있음·속도 0·탑승 없음). 그때 몸 크기 칸은 0 이다 — 크기는 {@link #furnaceDims} 가 따로 답한다.
     */
    protected org.domi.furnace.api.internal.ChunkInternals.EntityLook furnaceLook(String what) {
        Detached dl = detached;
        if (dl != null) {
            if (dl.data != null) {   // 칸을 꺼내 줬으면 칸이 한 곳의 정답이다(플러그인이 칸에 바로 쓴 깃발·자세도)
                byte flags = org.domi.furnace.compat.nms.NmsEntityData.sharedFlags(dl.data);
                int pose = org.domi.furnace.compat.nms.NmsEntityData.pose(dl.data);
                return flags == 0 && pose == 0 ? FRESH : new org.domi.furnace.api.internal.ChunkInternals.EntityLook(flags, pose, 0, 0, 0, false, false, 0, null, java.util.List.of(), 0, 0, 0, (byte) 0);
            }
            return dl.flags == 0 ? FRESH
                    : new org.domi.furnace.api.internal.ChunkInternals.EntityLook(dl.flags, 0, 0, 0, 0, false, false, 0, null, java.util.List.of(), 0, 0, 0, (byte) 0);
        }
        var h = f();
        var b = org.domi.furnace.compat.nms.NmsChunks.bridge();
        org.domi.furnace.api.internal.ChunkInternals.EntityLook l;
        var own = furnaceOwnData();
        if (own != null) {   // 월드 밖 플레이어: 깃발·자세는 제 칸이 정답, 나머지는 서버 플레이어 값
            l = b.entityLook(h);
            return new org.domi.furnace.api.internal.ChunkInternals.EntityLook(org.domi.furnace.compat.nms.NmsEntityData.sharedFlags(own),
                    org.domi.furnace.compat.nms.NmsEntityData.pose(own), l.knownX(), l.knownY(), l.knownZ(), l.flying(), l.spectator(), l.permissionLevel(),
                    l.vehicle(), l.passengers(), l.bbWidth(), l.bbHeight(), l.eyeHeight(), l.livingFlags());
        }
        try {
            l = h instanceof org.domi.furnace.api.entity.Player ? b.entityLook(h)
                    : org.domi.furnace.compat.nms.NmsEntities.call(furnaceWorld(), h, what, () -> b.entityLook(h));
        } catch (org.domi.furnace.api.concurrent.ThreadOwnershipException wrongThread) {
            throw wrongThread;   // 틀린 스레드는 예전 값으로 덮지 않는다(같은 IllegalStateException 계열이라 먼저 거른다)
        } catch (IllegalStateException gone) {
            l = lastLook;
            if (l == null) throw gone;
            return l;
        }
        lastLook = l;
        return l;
    }

    /**
     * 지금 몸 크기 {너비, 키, 눈높이}. 월드의 엔티티는 {@link #furnaceLook} 의 서버 값. 아직 월드에 없는 엔티티는 서버가 빈 레벨에서 기록을 재생한 엔티티의 값이다
     * (자세·아기·크기 칸에 따른 서버 refreshDimensions 규칙 그대로 — 엔티티 번호·월드 난수는 건드리지 않는다).
     */
    private float[] furnaceDims(String what) {
        Detached dl = detached;
        if (dl != null) {
            synchronized (dl) { return dl.session().dimensions(); }
        }
        var l = furnaceLook(what);
        return new float[] {l.bbWidth(), l.bbHeight(), l.eyeHeight()};
    }

    /**
     * 바닐라 getBoundingBox: 지금 충돌 상자(사본). 월드의 엔티티는 주인 스레드에서 서버 값, 플레이어는 아무 스레드에서 최근 값(Paper 처럼 경쟁 읽기),
     * 아직 월드에 없는 엔티티는 기록을 재생한 서버 엔티티의 값. Paper 는 final 이지만 상속 가능 shim 이라 바닐라처럼 final 이 아니다.
     */
    public net.minecraft.world.phys.AABB getBoundingBox() {
        org.domi.furnace.compat.nms.NmsEntityOwner.read(this, "Entity#getBoundingBox");
        org.domi.furnace.api.world.Aabb b;
        Detached d = detached;
        if (d != null) {
            synchronized (d) { b = d.session().boundingBox(); }
        } else {
            var h = f();
            b = h instanceof org.domi.furnace.api.entity.Player p ? p.boundingBox()
                    : org.domi.furnace.compat.nms.NmsEntities.call(furnaceWorld(), h, "Entity#getBoundingBox", () -> h.stateNow().orElseThrow(
                            () -> new IllegalStateException("entity was removed")).boundingBox());
        }
        return new net.minecraft.world.phys.AABB(b.minX(), b.minY(), b.minZ(), b.maxX(), b.maxY(), b.maxZ());
    }

    /** 바닐라 getBbWidth: 지금 몸 너비. */
    public final float getBbWidth() { org.domi.furnace.compat.nms.NmsEntityOwner.read(this, "Entity#getBbWidth"); return furnaceDims("Entity#getBbWidth")[0]; }

    /** 바닐라 getBbHeight: 지금 몸 키. */
    public final float getBbHeight() { org.domi.furnace.compat.nms.NmsEntityOwner.read(this, "Entity#getBbHeight"); return furnaceDims("Entity#getBbHeight")[1]; }

    /** 바닐라 getEyeHeight(): 지금 눈높이(자세에 따라 — 웅크린 플레이어 1.27). */
    public final float getEyeHeight() { org.domi.furnace.compat.nms.NmsEntityOwner.read(this, "Entity#getEyeHeight"); return furnaceDims("Entity#getEyeHeight")[2]; }

    private boolean sharedFlag(int bit, String what) { return (furnaceLook(what).sharedFlags() & 1 << bit) != 0; }

    /** 바닐라 isCrouching: 자세가 웅크림. */
    public boolean isCrouching() { org.domi.furnace.compat.nms.NmsEntityOwner.read(this, "Entity#isCrouching"); return furnaceLook("Entity#isCrouching").pose() == Pose.CROUCHING.ordinal(); }

    /** 바닐라 isSwimming: 공유 플래그 4. 플레이어는 날거나 관전 중이면 거짓(Player 가 덮는다). */
    public boolean isSwimming() { org.domi.furnace.compat.nms.NmsEntityOwner.read(this, "Entity#isSwimming"); return sharedFlag(4, "Entity#isSwimming"); }

    /** 바닐라 isInvisible: 공유 플래그 5. */
    public boolean isInvisible() { org.domi.furnace.compat.nms.NmsEntityOwner.read(this, "Entity#isInvisible"); return sharedFlag(5, "Entity#isInvisible"); }

    /** 바닐라: 엔티티는 관전자가 아니다(ServerPlayer 가 덮는다). */
    public boolean isSpectator() { return false; }

    /**
     * 바닐라 getKnownMovement: 조종하는 플레이어가 있으면 그가 알린 움직임, 아니면 지금 속도. 플레이어는 클라이언트가 알린 움직임 — Furnace 는 마지막
     * 이동 패킷이 옮긴 거리(새 자리 − 이전 자리)를 쓴다. 바닐라는 처리기가 따로 재는 값이라 한 틱에 이동 패킷이 여럿이거나 순간이동 직후에는 다를 수
     * 있다(가정 — 바닐라 대조 시험 없음).
     */
    public net.minecraft.world.phys.Vec3 getKnownMovement() {
        org.domi.furnace.compat.nms.NmsEntityOwner.read(this, "Entity#getKnownMovement");
        var l = furnaceLook("Entity#getKnownMovement");
        return new net.minecraft.world.phys.Vec3(l.knownX(), l.knownY(), l.knownZ());
    }

    /** 바닐라 getVehicle: 탄 탈것(없으면 null). 탈것은 같은 region 에 있다. */
    public Entity getVehicle() {
        org.domi.furnace.compat.nms.NmsEntityOwner.read(this, "Entity#getVehicle");
        Detached d = detached;
        if (d != null) synchronized (Detached.LINKS) { return d.vehicle; }   // 월드 밖에서 태운 묶음 — loadEntityRecursive 로 태운 묶음(넣을 때 서버가 태운다)
        java.util.UUID v = furnaceLook("Entity#getVehicle").vehicle();
        return v == null ? null : byUuid(v, "Entity#getVehicle");
    }

    /** 호환 모듈 전용: 바닐라 {@code passengers} 필드 값(필드 리다이렉트) — 지금 바로 탄 승객의 변경 불가 목록 사본(탄 순서). */
    public com.google.common.collect.ImmutableList<Entity> furnacePassengersField() {
        Detached d = detached;
        if (d != null) return com.google.common.collect.ImmutableList.copyOf(d.passengersCopy());
        return com.google.common.collect.ImmutableList.copyOf(passengersNow("Entity.passengers"));
    }

    /**
     * 호환 모듈 전용: {@code passengers} 필드 직접 쓰기. 바닐라처럼 역참조·이벤트 없이 목록만 바뀐다. 플러그인이 패킷에만 쓰는 월드 밖 탈것
     * (FancyNpcs 의 앉기용 글자 표시)만 되고, 월드의 엔티티는 서버의 탑승 상태가 어긋나므로 받지 않는다.
     */
    public void furnaceSetPassengersField(java.util.List<Entity> value) {
        Detached d = detached;
        if (d == null) throw new UnsupportedNmsCall("Entity.passengers", "writing the field of an entity in a world is not available - use startRiding or the Bukkit addPassenger API");
        d.replacePassengers(value);
    }

    /** 바닐라 isPassenger: 탈것이 있는가. */
    public boolean isPassenger() {
        org.domi.furnace.compat.nms.NmsEntityOwner.read(this, "Entity#isPassenger");
        Detached d = detached;
        return d != null ? d.vehicleNow() != null : furnaceLook("Entity#isPassenger").vehicle() != null;
    }

    /** 바닐라 hasPassenger(조건): 바로 탄 승객 중 조건에 맞는 것이 있는가. */
    public boolean hasPassenger(java.util.function.Predicate<Entity> predicate) {
        org.domi.furnace.compat.nms.NmsEntityOwner.read(this, "Entity#hasPassenger");
        for (Entity p : passengersNow("Entity#hasPassenger")) if (predicate.test(p)) return true;
        return false;
    }

    /** 바닐라 getSelfAndPassengers: 자기 다음에 승객마다 그 승객과 그 위 승객(깊이 우선, 타는 순서). */
    public java.util.stream.Stream<Entity> getSelfAndPassengers() {
        org.domi.furnace.compat.nms.NmsEntityOwner.read(this, "Entity#getSelfAndPassengers");
        Detached d = detached;
        if (d != null) return java.util.stream.Stream.concat(java.util.stream.Stream.of(this), d.passengersCopy().stream().flatMap(Entity::getSelfAndPassengers));
        return java.util.stream.Stream.concat(java.util.stream.Stream.of(this),
                passengersNow("Entity#getSelfAndPassengers").stream().flatMap(Entity::getSelfAndPassengers));
    }

    /** 바닐라 getIndirectPassengers: 승객과 그 위 승객 모두(자기 빼고). 돌 때마다 지금 승객을 다시 본다(바닐라도 스트림을 새로 만든다). */
    public Iterable<Entity> getIndirectPassengers() {
        org.domi.furnace.compat.nms.NmsEntityOwner.read(this, "Entity#getIndirectPassengers");
        Detached d = detached;
        if (d != null) return () -> d.passengersCopy().stream().flatMap(Entity::getSelfAndPassengers).iterator();
        return () -> passengersNow("Entity#getIndirectPassengers").stream().flatMap(Entity::getSelfAndPassengers).iterator();
    }

    private java.util.List<Entity> passengersNow(String what) {
        var ids = furnaceLook(what).passengers();
        if (ids.isEmpty()) return java.util.List.of();
        java.util.List<Entity> out = new java.util.ArrayList<>(ids.size());
        for (var id : ids) {
            Entity e = byUuid(id, what);
            if (e != null) out.add(e);
        }
        return out;
    }

    /**
     * 이미 만든 Bukkit 객체가 있으면 그것(어느 스레드나 된다), 없으면 그 월드에서 찾는다. 다른 region·전역 스레드에서 다른 region 의 엔티티를 찾아야 하면
     * {@link #furnaceLook} 과 같이 ThreadOwnershipException(조용히 null 을 주면 isPassenger() 참과 모순). 틱 스레드가 아니면 주인 region 을 기다린다.
     * 그 사이 사라진 엔티티는 null(바닐라도 사라진 탈것은 목록에서 빠진다).
     */
    public Entity furnaceByUuid(java.util.UUID id, String what) { return byUuid(id, what); }

    private Entity byUuid(java.util.UUID id, String what) {
        CraftEntity cached = org.domi.furnace.compat.paper.Compat.cachedEntity(id);
        if (cached != null) return cached.getHandle();
        var w = furnaceWorld();
        java.util.Optional<org.domi.furnace.api.entity.Entity> now;
        try {
            now = w.entityByUuidNow(id);
        } catch (org.domi.furnace.api.concurrent.ThreadOwnershipException wrongThread) {
            if (org.domi.furnace.compat.thread.PrimaryThread.isPrimary() || org.domi.furnace.api.Furnace.server().scheduler().isTickThread()) {
                throw new org.domi.furnace.api.concurrent.ThreadOwnershipException(what + ": entity " + id + " belongs to another region - call it on its"
                        + " owning region (current thread: " + Thread.currentThread().getName() + ")");
            }
            var e = org.domi.furnace.compat.paper.Compat.entityByUuid(w, id);   // 틱 스레드가 아니다: 주인 region 에 물어 기다린다
            return e instanceof CraftEntity c ? c.getHandle() : null;
        }
        var e = now.map(org.domi.furnace.compat.paper.Compat::entity).orElse(null);
        return e instanceof CraftEntity c ? c.getHandle() : null;
    }

    // ------------------------------------------------------------------ 월드의 엔티티 바꾸기 (NMS shim 5b — Axiom 엔티티 조작)

    /**
     * 월드에 있는 엔티티에 바닐라 조작 하나. 스레드 규칙은 {@link #save(net.minecraft.world.level.storage.ValueOutput)} 와 같다({@link org.domi.furnace.compat.nms.NmsEntities}). 플레이어는 저장 읽기만
     * 되고(아무 스레드), 이동·탑승은 UnsupportedNmsCall — 플레이어는 접속 처리기를 거쳐 움직인다. 엔티티가 사라졌거나 서버가 거절한 조작도 UnsupportedNmsCall.
     */
    private Object furnaceEdit(String what, org.domi.furnace.api.internal.ChunkInternals.EntityEdit op) {
        if (detached != null) throw notInWorld(what);
        if (furnaceOwnEdit(op)) return null;
        var h = f();
        var b = org.domi.furnace.compat.nms.NmsChunks.bridge();
        boolean player = h instanceof org.domi.furnace.api.entity.Player;
        if (player && !(op instanceof org.domi.furnace.api.internal.ChunkInternals.EntityEdit.SaveWithoutId
                || op instanceof org.domi.furnace.api.internal.ChunkInternals.EntityEdit.SaveAdditional
                || op instanceof org.domi.furnace.api.internal.ChunkInternals.EntityEdit.ReadAdditional
                || op instanceof org.domi.furnace.api.internal.ChunkInternals.EntityEdit.GetNamedField
                || op instanceof org.domi.furnace.api.internal.ChunkInternals.EntityEdit.SetNamedField
                || op instanceof org.domi.furnace.api.internal.ChunkInternals.EntityEdit.TeleportSameLevel
                || op instanceof org.domi.furnace.api.internal.ChunkInternals.EntityEdit.StartRiding
                || op instanceof org.domi.furnace.api.internal.ChunkInternals.EntityEdit.StopRiding
                || op instanceof org.domi.furnace.api.internal.ChunkInternals.EntityEdit.EjectPassengers
                || op instanceof org.domi.furnace.api.internal.ChunkInternals.EntityEdit.OnPortal
                || op instanceof org.domi.furnace.api.internal.ChunkInternals.EntityEdit.OnCooldowns
                || op instanceof org.domi.furnace.api.internal.ChunkInternals.EntityEdit.Die
                || op instanceof org.domi.furnace.api.internal.ChunkInternals.EntityEdit.SetFlag
                || op instanceof org.domi.furnace.api.internal.ChunkInternals.EntityEdit.SetDataFlag
                || op instanceof org.domi.furnace.api.internal.ChunkInternals.EntityEdit.SetTicksFrozen
                || op instanceof org.domi.furnace.api.internal.ChunkInternals.EntityOp.SetData
                || op instanceof org.domi.furnace.api.internal.ChunkInternals.EntityEdit.SetPos
                || op instanceof org.domi.furnace.api.internal.ChunkInternals.EntityEdit.SetPosRaw
                || op instanceof org.domi.furnace.api.internal.ChunkInternals.EntityEdit.SetRot
                || op instanceof org.domi.furnace.api.internal.ChunkInternals.EntityEdit.SetYHeadRot
                || op instanceof org.domi.furnace.api.internal.ChunkInternals.EntityEdit.TeleportTo
                || op instanceof org.domi.furnace.api.internal.ChunkInternals.EntityEdit.SetPose
                || op instanceof org.domi.furnace.api.internal.ChunkInternals.EntityEdit.StartUsingItem
                || op instanceof org.domi.furnace.api.internal.ChunkInternals.EntityEdit.StopUsingItem
                || op instanceof org.domi.furnace.api.internal.ChunkInternals.EntityEdit.AnimateHurt
                || op instanceof org.domi.furnace.api.internal.ChunkInternals.EntityEdit.DefaultCall
                || op instanceof org.domi.furnace.api.internal.ChunkInternals.EntityEdit.PlayerTick
                || op instanceof org.domi.furnace.api.internal.ChunkInternals.EntityEdit.OnCombat)) {
            throw new UnsupportedNmsCall(what, "moving or mounting a connected player this way is not supported - use the Bukkit API (teleport, addPassenger)");
        }
        try {
            if (player) return furnaceQueuedOnRefusal(what, h, op);
            return org.domi.furnace.compat.nms.NmsEntities.call(furnaceWorld(), h, what, () -> b.entityEditNow(h, op));
        } catch (org.domi.furnace.api.concurrent.ThreadOwnershipException wrongThread) {
            throw wrongThread;
        } catch (IllegalArgumentException | IllegalStateException refused) {
            throw new UnsupportedNmsCall(what, String.valueOf(refused.getMessage()));
        }
    }

    /**
     * 플러그인이 만들어 접속시킨 플레이어(인형)는 접속 직후 아직 region 에 들기 전이거나 다른 region 에 있다. 결과가 없는 설정은 그 플레이어
     * 대기열에 넣고 넘어간다(틱 스레드는 기다리지 않는다). 데이터 칸 쓰기는 "바뀜"으로 답한다. 접속한 사람 플레이어는 그대로 거절한다.
     */
    private Object furnaceQueuedOnRefusal(String what, org.domi.furnace.api.entity.Entity h, org.domi.furnace.api.internal.ChunkInternals.EntityEdit op) {
        try {
            return furnacePlayerEdit(what, h, op);
        } catch (org.domi.furnace.api.concurrent.ThreadOwnershipException notOwner) {
            boolean data = op instanceof org.domi.furnace.api.internal.ChunkInternals.EntityOp.SetData
                    || op instanceof org.domi.furnace.api.internal.ChunkInternals.EntityEdit.SetDataFlag;
            if (!(this instanceof net.minecraft.server.level.ServerPlayer made && made.furnacePluginMade()) || !(data
                    || op instanceof org.domi.furnace.api.internal.ChunkInternals.EntityEdit.SetNamedField
                    || op instanceof org.domi.furnace.api.internal.ChunkInternals.EntityEdit.SetPos
                    || op instanceof org.domi.furnace.api.internal.ChunkInternals.EntityEdit.SetPosRaw
                    || op instanceof org.domi.furnace.api.internal.ChunkInternals.EntityEdit.SetRot
                    || op instanceof org.domi.furnace.api.internal.ChunkInternals.EntityEdit.SetYHeadRot
                    || op instanceof org.domi.furnace.api.internal.ChunkInternals.EntityEdit.SetPose
                    || op instanceof org.domi.furnace.api.internal.ChunkInternals.EntityEdit.SetFlag
                    || op instanceof org.domi.furnace.api.internal.ChunkInternals.EntityEdit.SetTicksFrozen
                    || op instanceof org.domi.furnace.api.internal.ChunkInternals.EntityEdit.StopRiding
                    || op instanceof org.domi.furnace.api.internal.ChunkInternals.EntityEdit.TeleportTo
                    || op instanceof org.domi.furnace.api.internal.ChunkInternals.EntityEdit.TeleportSameLevel)) {
                throw notOwner;
            }
            var b = org.domi.furnace.compat.nms.NmsChunks.bridge();
            org.domi.furnace.compat.CompatInternals.get().withEntity(h, Object.class, ignored -> b.entityEditNow(h, op)).whenComplete((done, failed) -> {
                if (failed != null) org.slf4j.LoggerFactory.getLogger("Furnace").warn(org.domi.furnace.compat.i18n.CompatLang.t("compat.plugin-player-write-failed", what), failed);
            });
            return data ? Boolean.TRUE : null;
        }
    }

    /**
     * 월드 밖 플레이어(바닐라 생성자의 {@code ServerPlayer} — 플러그인 NPC)만 덮는다. 그 객체는 어느 region 에도 없어 주인 스레드가 없고 Paper 처럼
     * 필드 쓰기일 뿐이므로 제가 하고 참을 돌려준다. 거짓이면 접속한 플레이어와 같은 길을 간다.
     */
    protected boolean furnaceOwnEdit(org.domi.furnace.api.internal.ChunkInternals.EntityEdit op) { return false; }

    /** 호환 모듈 전용 — 바닐라 생성자로 만든, 어느 월드에도 없는 플레이어 객체인가(Player 가 덮는다). */
    public boolean furnaceOutsideWorld() { return false; }

    /** 월드 밖 플레이어의 {@link #load}·{@link #saveWithoutId}(Player 가 덮는다). */
    protected void furnaceOutsideLoad(net.minecraft.nbt.CompoundTag tag) { throw new IllegalStateException(); }

    protected net.minecraft.nbt.CompoundTag furnaceOutsideSave(net.minecraft.nbt.CompoundTag tag) { throw new IllegalStateException(); }

    /** 월드 밖 플레이어만 덮는다: 제가 드는 칸(그 밖은 null). */
    protected net.minecraft.network.syncher.SynchedEntityData furnaceOwnData() { return null; }

    /**
     * 접속한 플레이어에 대한 조작: 플레이어를 가진 region 스레드면 곧바로, 아니면 비 틱 스레드가 그 region 에 맡기고 기다린다(틱 스레드가 다른 region 을
     * 기다리면 교착이라 그때는 주인 검사 예외 그대로).
     */
    private static Object furnacePlayerEdit(String what, org.domi.furnace.api.entity.Entity h, org.domi.furnace.api.internal.ChunkInternals.EntityEdit op) {
        var b = org.domi.furnace.compat.nms.NmsChunks.bridge();
        if (op instanceof org.domi.furnace.api.internal.ChunkInternals.EntityEdit.SaveWithoutId
                || op instanceof org.domi.furnace.api.internal.ChunkInternals.EntityEdit.SaveAdditional) return b.entityEditNow(h, op);
        try {
            return b.entityEditNow(h, op);
        } catch (org.domi.furnace.api.concurrent.ThreadOwnershipException notOwner) {
            if (org.domi.furnace.compat.thread.PrimaryThread.isPrimary() || org.domi.furnace.api.Furnace.server().scheduler().isTickThread()) throw notOwner;
            try {
                return org.domi.furnace.compat.CompatInternals.get().withEntity(h, Object.class, ignored -> b.entityEditNow(h, op))
                        .get(org.domi.furnace.compat.nms.NmsOwner.WAIT_SECONDS, java.util.concurrent.TimeUnit.SECONDS);
            } catch (InterruptedException ie) {
                Thread.currentThread().interrupt();
                throw new UnsupportedNmsCall(what, "interrupted while waiting for the owning region of the player");
            } catch (java.util.concurrent.ExecutionException | java.util.concurrent.TimeoutException ex) {
                throw new UnsupportedNmsCall(what, "the owning region of the player did not finish: " + ex);
            }
        }
    }

    /** 호환 모듈 전용({@link org.domi.furnace.compat.nms.NmsLinkedNavigation}): 서버 몹 길찾기의 조작 하나. 월드 밖이면 UnsupportedNmsCall, 스레드 규칙은 다른 조작과 같다. */
    public Object furnaceNavEdit(String what, org.domi.furnace.api.internal.ChunkInternals.NavEdit edit) {
        Detached d = detached;
        if (d == null) return furnaceEdit(what, new org.domi.furnace.api.internal.ChunkInternals.EntityEdit.OnNav(edit));
        // 월드 밖(생성자 안의 setCanOpenDoors 등): 길찾기 자신의 값은 샌드박스 몹에서 읽고, 쓰기는 기록해 넣을 때 잇는다. 길 찾기·움직이기는 월드가 있어야 한다
        var in = edit instanceof org.domi.furnace.api.internal.ChunkInternals.NavEdit.On on ? on.edit() : edit;
        try {
            return switch (in) {
                case org.domi.furnace.api.internal.ChunkInternals.NavEdit.SetFlag f -> d.navigate(edit);
                case org.domi.furnace.api.internal.ChunkInternals.NavEdit.SetNumber n -> d.navigate(edit);
                case org.domi.furnace.api.internal.ChunkInternals.NavEdit.SetNamedField f -> d.navigate(edit);
                case org.domi.furnace.api.internal.ChunkInternals.NavEdit.Select s -> d.navigate(edit);
                case org.domi.furnace.api.internal.ChunkInternals.NavEdit.Kind k -> d.readNavigation(edit);
                case org.domi.furnace.api.internal.ChunkInternals.NavEdit.Held h -> d.readNavigation(edit);
                case org.domi.furnace.api.internal.ChunkInternals.NavEdit.Test t -> d.readNavigation(edit);
                case org.domi.furnace.api.internal.ChunkInternals.NavEdit.Get g -> d.readNavigation(edit);
                case org.domi.furnace.api.internal.ChunkInternals.NavEdit.GetPath g -> d.readNavigation(edit);
                case org.domi.furnace.api.internal.ChunkInternals.NavEdit.GetNamedField g -> d.readNavigation(edit);
                default -> throw notInWorld(what);
            };
        } catch (IllegalArgumentException refused) {
            throw new UnsupportedNmsCall(what, String.valueOf(refused.getMessage()));
        }
    }

    /** 호환 모듈 전용({@code Mob#getPathfindingMalus}·{@code setPathfindingMalus}): 서버 몹 길 종류 비용 표의 읽기·쓰기 하나. 규칙은 {@link #furnaceNavEdit} 와 같다. */
    public Object furnaceMalusEdit(String what, String type, boolean set, float value) {
        return furnaceEdit(what, new org.domi.furnace.api.internal.ChunkInternals.EntityEdit.OnMalus(type, set, value));
    }

    /** 호환 모듈 전용(Paper {@code valid}·{@code inWorld} 필드): 월드에 들어가 지워지지 않았는가. 월드 밖(만들기만 한) 엔티티는 거짓 — Paper 도 {@code addFreshEntity} 전에는 거짓이다. */
    public boolean furnaceInWorld() {
        if (detached != null || bukkitEntity == null) return false;
        return org.domi.furnace.compat.nms.NmsChunks.bridge().entityValidNow(f());
    }

    /** 호환 모듈 전용(Paper {@code Entity.dimensions} 필드): 지금 몸 크기 {너비, 키, 눈높이}(서버 값 또는 월드 밖 재생 값). */
    public float[] furnaceDimsField() { return furnaceDims("Entity#dimensions"); }

    /** 호환 모듈 전용({@link org.domi.furnace.compat.nms.NmsLinkedSensing}): 서버 몹의 시야 확인 하나(틱마다 비우는 캐시 포함). 규칙은 {@link #furnaceNavEdit} 와 같다. */
    public boolean furnaceSightEdit(String what, java.util.UUID target) {
        return (Boolean) furnaceEdit(what, new org.domi.furnace.api.internal.ChunkInternals.EntityEdit.OnSight(target));
    }

    /** 호환 모듈 전용(손 {@code EnderDragonPhaseManager}): 서버 엔더 드래곤 단계 관리자의 조작 하나(op 는 EntityEdit.OnDragonPhase). 규칙은 {@link #furnaceNavEdit} 와 같다. */
    public Object furnaceDragonPhaseEdit(String what, String op, int id) {
        return furnaceEdit(what, new org.domi.furnace.api.internal.ChunkInternals.EntityEdit.OnDragonPhase(op, id));
    }

    /** 호환 모듈 전용: 드래곤 단계 onHurt(피해 종류·직접 맞힌 엔티티·피해량을 싣는다). 규칙은 {@link #furnaceDragonPhaseEdit} 와 같다. */
    public Object furnaceDragonPhaseEdit(String what, String op, int id, java.util.UUID target, double[] vec, String type) {
        return furnaceEdit(what, new org.domi.furnace.api.internal.ChunkInternals.EntityEdit.OnDragonPhase(op, id, target, vec, type));
    }

    /** 호환 모듈 전용: 드래곤 단계 조작 중 대상·벡터를 싣는 것(setTarget·setTargetVec). 규칙은 {@link #furnaceDragonPhaseEdit} 와 같다. */
    public Object furnaceDragonPhaseEdit(String what, String op, int id, java.util.UUID target, double[] vec) {
        return furnaceEdit(what, new org.domi.furnace.api.internal.ChunkInternals.EntityEdit.OnDragonPhase(op, id, target, vec));
    }

    /** 호환 모듈 전용({@link org.domi.furnace.compat.nms.NmsLinkedWalkAnimation}·손 {@code LivingEntity#calculateEntityAnimation}): 서버 생물 걷기 애니메이션 상태의 조작 하나(op 는 EntityEdit.OnWalk). 규칙은 {@link #furnaceNavEdit} 와 같다. */
    public Object furnaceWalkEdit(String what, String op, float a, float b) { return furnaceWalkEdit(what, op, a, b, 0.0F); }

    public Object furnaceWalkEdit(String what, String op, float a, float b, float c) {
        return furnaceEdit(what, new org.domi.furnace.api.internal.ChunkInternals.EntityEdit.OnWalk(op, a, b, c));
    }

    /** 호환 모듈 전용: 접속한 플레이어의 shim 인가(월드 밖 엔티티·아직 Bukkit 객체가 없는 엔티티는 아니다). */
    public boolean furnaceIsConnectedPlayer() {
        return detached == null && bukkitEntity != null && f() instanceof org.domi.furnace.api.entity.Player;
    }

    /** 호환 모듈 전용(NmsMobEffectOps): 효과 조작 하나. 규칙은 {@link #furnaceNavEdit} 와 같다. */
    public Object furnaceEffectEdit(String what, org.domi.furnace.api.internal.ChunkInternals.EntityEdit op) { return furnaceEdit(what, op); }

    /** 호환 모듈 전용(손 {@code Animal#spawnChildFromBreeding}): 서버 동물의 번식 하나(op 는 EntityEdit.OnBreed). 규칙은 {@link #furnaceNavEdit} 와 같다. */
    public Object furnaceBreedEdit(String what, org.domi.furnace.api.internal.ChunkInternals.EntityEdit.OnBreed op) { return furnaceEdit(what, op); }

    /** 서버에 대응 값이 없는 Paper 필드의 자기 칸(키별 값, NmsPaperEntityValues). */
    private volatile java.util.concurrent.ConcurrentHashMap<String, Object> furnacePaperValues;

    /** 호환 모듈 전용: 서버에 대응이 없는 Paper 필드 값(없으면 null). */
    public Object furnacePaperValue(String key) {
        var m = furnacePaperValues;
        return m == null ? null : m.get(key);
    }

    /** 호환 모듈 전용: 그 칸의 객체 하나(처음 물을 때 만들고 늘 같은 객체 — 바닐라 final 필드의 보기). */
    @SuppressWarnings("unchecked")
    public <T> T furnacePaperValue(String key, java.util.function.Supplier<T> make) {
        Object v = furnacePaperValue(key);
        if (v == null) {
            synchronized (this) {
                v = furnacePaperValue(key);
                if (v == null) furnaceSetPaperValue(key, v = make.get());
            }
        }
        return (T) v;
    }

    /** 월드 밖에서 꺼내 간 서버 배열(명세 배열 필드 — 원소 쓰기는 기록되지 않아 넣기 직전에 내용을 통째로 기록한다). */
    private java.util.Map<String, Object> furnaceDetachedArrays;

    /**
     * 호환 모듈 전용: 바닐라에서 final 인 배열 필드 — 서버 배열 그 자체라 원소를 고치면 곧 서버 값이다. 월드 밖이면 임시 서버 엔티티의 배열이고, 고친 내용은
     * 월드에 넣을 때 옮겨진다(넣은 뒤에는 필드를 다시 읽어야 새 서버 배열이다).
     */
    public Object furnaceArrayField(String what, String key) {
        Detached d = detached;
        if (d == null) return furnaceNamedField(what, key);
        synchronized (d) {
            if (furnaceDetachedArrays == null) furnaceDetachedArrays = new java.util.HashMap<>();
            Object v = furnaceDetachedArrays.get(key);
            if (v == null) furnaceDetachedArrays.put(key, v = furnaceNamedField(what, key));
            return v;
        }
    }

    /** 월드에 넣기 직전: 넣을 기록에 아직 없는 월드 밖 상태(장비 목록에 놓은 뒤 고친 스택·배열 원소)를 적는다. */
    private void furnaceFlushDetached() {
        if (this instanceof LivingEntity held) held.furnaceFlushEquipment();
        var arrays = furnaceDetachedArrays;
        if (arrays != null) arrays.forEach((key, v) -> furnaceSetNamedField(key, key, org.domi.furnace.compat.nms.NmsEntityFields.copyOf(v)));
    }

    /** 월드에 들어간 직후: 서버 쪽이 이제야 생긴 보기를 잇는다. */
    private void furnaceAttached() {
        var portal = furnaceRestoredPortal;
        if (portal != null) {
            furnaceRestoredPortal = null;
            furnaceRestorePortal(portal);
        }
        furnaceDetachedArrays = null;
        org.domi.furnace.compat.nms.NmsLeashes.attached(this);
        if (furnacePaperValue("WitherBoss#bossEvent") instanceof org.domi.furnace.compat.nms.NmsLiveBossEvent bar) bar.attached(this);
    }

    /** 호환 모듈 전용: 서버에 대응이 없는 Paper 필드 값 쓰기. */
    public void furnaceSetPaperValue(String key, Object value) {
        var m = furnacePaperValues;
        if (m == null) {
            synchronized (this) {
                m = furnacePaperValues;
                if (m == null) furnacePaperValues = m = new java.util.concurrent.ConcurrentHashMap<>();
            }
        }
        if (value == null) m.remove(key);
        else m.put(key, value);
    }

    /** 명령 블록 수레의 getCommandBlock 보기(수레마다 같은 객체 — 월드에 들어가며 해시가 바뀌는 엔티티라 맵 열쇠로 못 쓴다). */
    private volatile Object furnaceCommandBlockView;

    /** 호환 모듈 전용: 이 수레의 명령 블록 보기(없으면 make 로 한 번 만든다). */
    public Object furnaceCommandBlockView(java.util.function.Function<Entity, Object> make) {
        Object v = furnaceCommandBlockView;
        if (v == null) {
            synchronized (this) {
                v = furnaceCommandBlockView;
                if (v == null) furnaceCommandBlockView = v = make.apply(this);
            }
        }
        return v;
    }

    /** 호환 모듈 전용: 아직 월드에 없는 엔티티인가(명령 블록 수레 보기가 값을 자기 칸에 두고 기록할지 가른다). */
    public boolean furnaceCommandBlockDetached() { return detached != null; }

    /**
     * 호환 모듈 전용: 명령 블록 수레의 BaseCommandBlock 필드 하나(op 는 EntityEdit.OnCommandBlock). 월드에 있으면 서버 수레에 하고(스레드 규칙은 {@link #furnaceEdit}),
     * 월드 밖이면 쓰기는 기록해 넣을 때 서버가 재생하고 읽기는 부르지 않는다(보기가 자기 칸 값을 든다).
     */
    public Object furnaceCommandBlockEdit(String what, org.domi.furnace.api.internal.ChunkInternals.EntityEdit.OnCommandBlock op) {
        if (detached != null) {
            if (op.write()) detachedFor(what).add(op);
            return null;
        }
        return furnaceEdit(what, op);
    }

    /** 전리품 용기 엔티티(상자 수레·상자 배)의 lootableData 보기(엔티티마다 같은 객체 — {@link #furnaceCommandBlockView} 와 같은 까닭으로 엔티티 자신의 칸). */
    private volatile Object furnaceLootableView;

    /** 호환 모듈 전용: 이 엔티티의 lootableData 보기(없으면 make 로 한 번 만든다). */
    public Object furnaceLootableView(java.util.function.Function<Entity, Object> make) {
        Object v = furnaceLootableView;
        if (v == null) {
            synchronized (this) {
                v = furnaceLootableView;
                if (v == null) furnaceLootableView = v = make.apply(this);
            }
        }
        return v;
    }

    /** 호환 모듈 전용: 전리품 용기 엔티티의 다시 채우기 기록 조작 하나(op 는 EntityEdit.OnLootable, 스레드 규칙은 {@link #furnaceEdit}). 월드 밖이면 UnsupportedNmsCall — 보기가 부르지 않는다. */
    public Object furnaceLootableEdit(String what, org.domi.furnace.api.internal.ChunkInternals.EntityEdit.OnLootable op) {
        return furnaceEdit(what, op);
    }

    /** 호환 모듈 전용: 아직 월드에 없는 엔티티가 지금까지 기록한 조작의 사본(월드에 있으면 null). 서버가 같은 엔티티를 버리는 용도로 한 번 더 만들 때 쓴다. */
    public java.util.List<org.domi.furnace.api.internal.ChunkInternals.EntityOp> furnaceDetachedOps() {
        Detached d = detached;
        if (d == null) return null;
        synchronized (d) { return java.util.List.copyOf(d.ops); }
    }

    /** 호환 모듈 전용: 월드 밖 엔티티의 종류 이름(월드에 있으면 null). */
    public String furnaceDetachedKind() {
        Detached d = detached;
        return d == null ? null : EntityType.getKey(d.type).toString();
    }

    public Object furnaceBreedEdit(String what, String op, java.util.UUID partner) {
        return furnaceEdit(what, new org.domi.furnace.api.internal.ChunkInternals.EntityEdit.OnBreed(op, partner));
    }

    /** 호환 모듈 전용({@link org.domi.furnace.compat.nms.NmsLinkedGossipContainer}): 서버 주민 소문 표의 조작 하나(op 는 EntityEdit.OnGossip). 규칙은 {@link #furnaceNavEdit} 와 같다. */
    public Object furnaceGossipEdit(String what, String op, java.util.UUID target, int type, int value) {
        return furnaceEdit(what, new org.domi.furnace.api.internal.ChunkInternals.EntityEdit.OnGossip(op, target, type, value));
    }

    /** 호환 모듈 전용({@link org.domi.furnace.compat.nms.NmsLinkedItemCooldowns}): 서버 플레이어 아이템 재사용 대기 표의 조작 하나(op 는 EntityEdit.OnCooldowns). 규칙은 {@link #furnaceNavEdit} 와 같다. */
    public Object furnaceCooldownsEdit(String what, String op, String item, int ticks) {
        return furnaceEdit(what, new org.domi.furnace.api.internal.ChunkInternals.EntityEdit.OnCooldowns(op, item, ticks));
    }

    /**
     * 호환 모듈 전용({@link org.domi.furnace.compat.nms.NmsLinkedPortalProcessor}·필드 리다이렉트 {@code Entity.portalProcess}): 서버 포털 처리기의 조작 하나
     * (op 는 EntityEdit.OnPortal, 플레이어 포함). 월드 밖 엔티티는 처리기가 없다 — {@code state} 는 null, 나머지는 UnsupportedNmsCall. 규칙은 {@link #furnaceNavEdit} 와 같다.
     */
    public Object furnacePortalEdit(String what, org.domi.furnace.api.internal.ChunkInternals.EntityEdit.OnPortal op) {
        if (detached != null && op.op().equals("state")) return null;
        return furnaceEdit(what, op);
    }

    /** 호환 모듈 전용({@link org.domi.furnace.compat.nms.NmsLinkedSteering}): 서버 돼지·스트라이더 막대 가속 상태의 조작 하나(op 는 EntityEdit.OnSteering). 규칙은 {@link #furnaceNavEdit} 와 같다. */
    public Object furnaceSteeringEdit(String what, String op, int value) {
        Detached d = detached;
        var edit = new org.domi.furnace.api.internal.ChunkInternals.EntityEdit.OnSteering(op, value);
        return d == null ? furnaceEdit(what, edit) : d.edit(what, edit, edit.reading());
    }

    /** 호환 모듈 전용({@link org.domi.furnace.compat.nms.NmsLinkedAnger}): 서버 워든 분노 관리의 조작 하나(op 는 EntityEdit.OnAnger). 규칙은 {@link #furnaceNavEdit} 와 같다. */
    public Object furnaceAngerEdit(String what, String op, java.util.UUID target, int amount) {
        return furnaceEdit(what, new org.domi.furnace.api.internal.ChunkInternals.EntityEdit.OnAnger(op, target, amount));
    }

    /** 호환 모듈 전용(필드 리다이렉트 {@code Raider.raid}): 서버 습격자가 속한 습격의 공개 사본(없으면 null). 규칙은 {@link #furnaceNavEdit} 와 같다. */
    public org.domi.furnace.api.world.RaidInfo furnaceRaidEdit(String what) {
        if (detached != null) return null;   // 습격에는 월드에서만 들어간다(바닐라 새 습격자의 raid 는 null)
        return (org.domi.furnace.api.world.RaidInfo) furnaceEdit(what, new org.domi.furnace.api.internal.ChunkInternals.EntityEdit.OnRaid());
    }

    /** 호환 모듈 전용({@link org.domi.furnace.compat.nms.NmsLinkedOffers}): 서버 상인의 거래 목록 조작 하나(op 는 EntityEdit.OnOffers). 규칙은 {@link #furnaceNavEdit} 와 같다. */
    @SuppressWarnings("unchecked")
    public Object furnaceOffersEdit(String what, String op, java.util.List<org.domi.furnace.api.entity.MerchantRecipe> recipes, Runnable pull) {
        return furnaceEdit(what, new org.domi.furnace.api.internal.ChunkInternals.EntityEdit.OnOffers(op, recipes, pull));
    }

    /** 호환 모듈 전용({@link org.domi.furnace.compat.nms.NmsEntityContainer}): 서버 엔티티의 칸에 대한 작업 하나를 주인 스레드에서 돈다. 월드 밖이면 UnsupportedNmsCall. */
    public <T> T furnaceContainerCall(String what, java.util.function.Function<org.domi.furnace.api.inventory.Inventory, T> task) {
        if (detached != null) throw notInWorld(what);
        var h = f();
        return org.domi.furnace.compat.nms.NmsEntities.call(furnaceWorld(), h, what,
                () -> task.apply(h.containerNow().orElseThrow(() -> new UnsupportedNmsCall(what, "the entity has no inventory"))));
    }

    /** 호환 모듈 전용({@link org.domi.furnace.compat.nms.NmsLinkedEquipment}): 서버 생물의 장비 상태에 대한 작업 하나를 주인 스레드에서 돈다. 월드 밖이면 UnsupportedNmsCall. */
    public <T> T furnaceEquipmentCall(String what, java.util.function.Function<org.domi.furnace.api.entity.LivingEntityState, T> task) {
        if (detached != null) throw notInWorld(what);
        var h = f();
        return org.domi.furnace.compat.nms.NmsEntities.call(furnaceWorld(), h, what, () -> {
            var st = h.stateNow().orElseThrow(() -> new UnsupportedNmsCall(what, "the entity is gone"));
            if (!(st instanceof org.domi.furnace.api.entity.LivingEntityState l)) throw new UnsupportedNmsCall(what, "the entity has no equipment");
            return task.apply(l);
        });
    }

    /** 호환 모듈 전용({@link org.domi.furnace.compat.nms.NmsLinkedControls}): 서버 몹 제어(which — ControlEdit.MOVE 등)의 조작 하나. 규칙은 {@link #furnaceNavEdit} 와 같다. */
    public Object furnaceControlEdit(String what, int which, org.domi.furnace.api.internal.ChunkInternals.ControlEdit edit) {
        return furnaceEdit(what, new org.domi.furnace.api.internal.ChunkInternals.EntityEdit.OnControl(which, edit));
    }

    /**
     * 호환 모듈 전용({@link org.domi.furnace.compat.nms.NmsLinkedBrain}): 서버 몹 두뇌의 조작 하나. 스레드 규칙은 다른 조작과 같다. 월드 밖이면 기억·활동·일정은 샌드박스 몹에서
     * 읽고 쓰기는 기록해 넣을 때 다시 하며, 월드가 필요한 것(틱·행동·감지)은 UnsupportedNmsCall.
     */
    public Object furnaceBrainEdit(String what, org.domi.furnace.api.internal.ChunkInternals.BrainEdit edit) {
        Detached d = detached;
        var op = new org.domi.furnace.api.internal.ChunkInternals.EntityEdit.OnBrain(edit);
        return d == null ? furnaceEdit(what, op) : d.edit(what, op, edit.reading());
    }

    /** 호환 모듈 전용(소유 규칙 {@link org.domi.furnace.compat.nms.NmsEntityOwner}): 월드에 있는 엔티티의 Furnace 핸들, 아직 월드에 없으면 null. */
    public org.domi.furnace.api.entity.Entity furnaceHandleOrNull() { return detached != null ? null : f(); }

    /** 호환 모듈 전용(이식 줄 {@code detached=read|write}): 아직 월드에 없고 넣는 중도 아니면 이 엔티티의 월드 밖 손잡이, 아니면 null. */
    public org.domi.furnace.api.entity.Entity furnaceDetachedPort() {
        Detached d = detached;
        if (d == null) return null;
        d.craft(this);
        synchronized (d) { return d.adding || d.pending != null || d.sealedTarget != null ? null : d.handle; }
    }

    /** 호환 모듈 전용: 넣는 중(서버가 넣을 엔티티를 정한 뒤 스폰 이벤트 전)이면 그 엔티티 핸들, 아니면 null. */
    public org.domi.furnace.api.entity.Entity furnaceAddingHandle() {
        Detached d = detached;
        if (d == null) return null;
        synchronized (d) {
            return d.adding ? d.pending : null;
        }
    }

    /**
     * 호환 모듈 전용(이식 줄 설정자): 월드 밖 엔티티면 그 호출을 기록했다가 넣을 때 재생하고 true. 월드의 엔티티·넣는 중이면 false.
     * 쓰기 소유 규칙은 다른 월드 밖 쓰기와 같다.
     */
    public boolean furnaceDeferUntilAdded(String what, Runnable replay) {
        Detached d = detached;
        if (d == null) return false;
        org.domi.furnace.compat.nms.NmsEntityOwner.write(this, what);
        synchronized (d) {
            if (d.adding) return false;
            d.deferred.add(replay);
        }
        return true;
    }

    /**
     * 호환 모듈 전용: 바닐라 {@code clearContent}(상자 배·상자/깔때기 수레 — 연결 명세가 {@code NmsEntityOps} 로 잇는다). 주인 스레드에서 서버가 전리품 표를 풀고
     * 칸을 비운다. 아직 월드에 없는 엔티티는 UnsupportedNmsCall(칸은 넣을 때 서버가 만든다).
     */
    public void furnaceClearContent() { furnaceEdit("Clearable#clearContent", new org.domi.furnace.api.internal.ChunkInternals.EntityEdit.ClearContent()); }

    /** 바닐라 1.21.5 {@code DataComponentGetter}: 엔티티에 붙은 이름과 custom_data. 종류마다의 변종은 하위 클래스가 더한다. */
    @SuppressWarnings("unchecked")
    public <T> T get(net.minecraft.core.component.DataComponentType<? extends T> type) {
        org.domi.furnace.compat.nms.NmsEntityOwner.read(this, "Entity#get");
        if (type == net.minecraft.core.component.DataComponents.CUSTOM_NAME) {
            var name = getBukkitEntity().customName();
            return name == null ? null : (T) io.papermc.paper.adventure.PaperAdventure.asVanilla(name);
        }
        if (type != net.minecraft.core.component.DataComponents.CUSTOM_DATA) return null;
        var tag = furnaceSaveWithoutId(new net.minecraft.nbt.CompoundTag());
        return (T) net.minecraft.world.item.component.CustomData.of(tag.getCompoundOrEmpty("data"));
    }

    /** 바닐라 {@code saveWithoutId(tag)}: "id" 없는 저장 NBT 를 tag 에 넣고 tag 를 돌려준다(/data get entity 와 같은 내용). */
    public net.minecraft.nbt.CompoundTag furnaceSaveWithoutId(net.minecraft.nbt.CompoundTag tag) {
        org.domi.furnace.compat.nms.NmsEntityOwner.read(this, "Entity#saveWithoutId");
        if (detached != null) {
            detachedSave(tag, false);
            return tag;
        }
        if (furnaceOutsideWorld()) return furnaceOutsideSave(tag);
        var saved = (org.domi.furnace.api.nbt.NbtCompound) furnaceEdit("Entity#saveWithoutId", new org.domi.furnace.api.internal.ChunkInternals.EntityEdit.SaveWithoutId());
        net.minecraft.nbt.CompoundTag t = net.minecraft.nbt.CompoundTag.fromFurnace(saved);
        for (String k : t.keySet()) tag.put(k, t.get(k));
        return tag;
    }

    /**
     * 바닐라 {@code addAdditionalSaveData(tag)}: 종류마다 재정의한 저장 — 서버 엔티티의 같은 가상 메서드가 적은 키를 tag 에 넣는다. 바닐라에선 추상이고 종류마다 몸통이
     * 있지만, 생성기(ServerVirtuals)가 모든 종류의 몸통을 이 부름으로 만들고 서버의 가상 호출이 그 종류의 것을 돈다. 플러그인 하위 클래스의 {@code super} 도 같다.
     */
    protected void furnaceAddAdditional(net.minecraft.world.level.storage.ValueOutput output) {
        org.domi.furnace.compat.nms.NmsEntityOwner.read(this, "Entity#addAdditionalSaveData");
        Detached d = detached;
        org.domi.furnace.api.nbt.NbtCompound saved;
        if (d != null) {
            synchronized (d) { saved = d.session().saveAdditional(); }
        } else {
            saved = (org.domi.furnace.api.nbt.NbtCompound) furnaceEdit("Entity#addAdditionalSaveData", new org.domi.furnace.api.internal.ChunkInternals.EntityEdit.SaveAdditional());
        }
        org.domi.furnace.compat.nms.NmsValueIo.write(output, net.minecraft.nbt.CompoundTag.fromFurnace(saved));
    }

    /** 바닐라 {@code readAdditionalSaveData(tag)}: 서버 엔티티의 같은 가상 메서드 한 번({@link #furnaceAddAdditional} 와 같은 규칙). 접속한 플레이어도 된다. */
    protected void furnaceReadAdditional(net.minecraft.world.level.storage.ValueInput input) {
        var tag = org.domi.furnace.compat.nms.NmsValueIo.tag(input);
        org.domi.furnace.compat.nms.NmsEntityOwner.write(this, "Entity#readAdditionalSaveData");
        furnaceSet("Entity#readAdditionalSaveData", new org.domi.furnace.api.internal.ChunkInternals.EntityEdit.ReadAdditional(tag.furnace()));
        if (detached != null) furnaceDetachedLoaded(tag);
    }

    /** 바닐라 {@code baseTick()}: 서버 엔티티의 같은 가상 메서드 한 번(물·불·공기·포털 …). 월드 밖과 접속한 플레이어는 UnsupportedNmsCall. */
    public void baseTick() {
        org.domi.furnace.compat.nms.NmsEntityOwner.write(this, "Entity#baseTick");
        furnaceVirtualCall("baseTick");
    }

    /** 인자 없는 바닐라 가상 메서드 하나를 서버 엔티티에서 한 번 돈다({@code EntityEdit.VirtualCall}). 종류별 재정의는 서버 쪽 가상 호출이 고른다. */
    protected void furnaceVirtualCall(String method) {
        furnaceEdit("Entity#" + method, new org.domi.furnace.api.internal.ChunkInternals.EntityEdit.VirtualCall(method));
    }

    protected void furnaceDie(org.domi.furnace.api.internal.EntityOverrides.Hurt source) {
        furnaceEdit("LivingEntity#die", new org.domi.furnace.api.internal.ChunkInternals.EntityEdit.Die(source));
    }

    /** 바닐라 {@code setPosRaw}: 자리만 바꾼다(이전 자리·회전은 그대로). */
    public final void setPosRaw(double x, double y, double z) {
        org.domi.furnace.compat.nms.NmsEntityOwner.write(this, "Entity#setPosRaw");
        setPosRaw(x, y, z, false);
    }

    /** Paper {@code setPosRaw(x, y, z, force)}: 자리가 그대로여도 force 면 충돌 상자를 다시 잰다. */
    public final void setPosRaw(double x, double y, double z, boolean force) {
        org.domi.furnace.compat.nms.NmsEntityOwner.write(this, "Entity#setPosRaw");
        Detached d = detached;
        if (d != null) {   // 아직 월드에 없는 엔티티: 자리만 기억하고 넣을 때 옮긴다(FancyNpcs 의 플레이어 아닌 NPC)
            d.x = x;
            d.y = y;
            d.z = z;
            d.add(new org.domi.furnace.api.internal.ChunkInternals.EntityEdit.SetPos(x, y, z));
            return;
        }
        furnaceEdit("Entity#setPosRaw", new org.domi.furnace.api.internal.ChunkInternals.EntityEdit.SetPosRaw(x, y, z, force));
    }

    /**
     * 바닐라 {@code teleportTo(level, x, y, z, 상대, yRot, xRot)}: 같은 레벨이면 moveTo(위아래 각은 ±90 으로 자름)·승객 자리·머리 각도를 맞추고 참. 플레이어가
     * 아닌 엔티티에서 바닐라도 상대 표시는 쓰지 않는다. 다른 레벨이면 승객을 내리고 그 레벨에 같은 종류를 새로 만들어 저장 데이터를 옮긴다(이벤트 없음).
     * 닿는 것은 목적지 region 이 받을 때라 참은 "떠났다"는 뜻이고, 이 객체는 Paper 와 달리 그대로 건너간 엔티티를 가리킨다.
     */
    public final boolean teleportTo(net.minecraft.server.level.ServerLevel level, double x, double y, double z, java.util.Set<Relative> relative,
                              float yRot, float xRot, boolean resetCamera) {
        org.domi.furnace.compat.nms.NmsEntityOwner.write(this, "Entity#teleportTo");
        if (detached == null && !java.util.Objects.equals(level.getWorld().furnaceHandle(), furnaceWorld())) {
            return (Boolean) furnaceEdit("Entity#teleportTo", new org.domi.furnace.api.internal.ChunkInternals.EntityEdit.TeleportToLevel(
                    level.getWorld().furnaceHandle().dimension(), x, y, z, yRot, xRot));
        }
        furnaceEdit("Entity#teleportTo", new org.domi.furnace.api.internal.ChunkInternals.EntityEdit.TeleportSameLevel(x, y, z, yRot, xRot));
        return true;
    }

    /**
     * Paper {@code Entity#teleport}: 이벤트(EntityTeleportEvent, 포털 안이면 관문·EntityPortalExitEvent)를 내고 승객째 그 레벨로 옮긴다. 옮기지 않았으면 null.
     * 닿는 것은 목적지 region 이 받을 때라 {@code postTeleportTransition} 도 닿은 뒤 그 region 에서 부른다. Paper 는 새 객체를 주지만 여기서는 이 객체가 건너간
     * 엔티티를 그대로 가리킨다. 플레이어는 ServerPlayer 가 덮는다.
     */
    public Entity teleport(net.minecraft.world.level.portal.TeleportTransition transition) {
        org.domi.furnace.compat.nms.NmsEntityOwner.write(this, "Entity#teleport");
        return furnaceTeleport(transition);
    }

    /** 호환 모듈 전용: {@link #teleport} 의 몸통. 아이템·낙하 블록·TNT 가 옮긴 뒤 하는 일은 서버 엔티티가 닿을 때 스스로 한다. */
    public Entity furnaceTeleport(net.minecraft.world.level.portal.TeleportTransition t) {
        boolean gone = detached != null || !isAlive();
        if (gone) {   // Paper: 죽었거나 월드에 없으면 경고만 남기고 null
            System.getLogger("Entity").log(System.Logger.Level.WARNING, "Illegal Entity Teleport " + this + " to " + t.newLevel() + ":" + t.position(), new Throwable());
            return null;
        }
        double[] at = org.domi.furnace.compat.nms.NmsEntityOps.absolute(this, t);
        boolean moved = (Boolean) furnaceEdit("Entity#teleport", new org.domi.furnace.api.internal.ChunkInternals.EntityEdit.ChangeDimension(
                t.newLevel().getWorld().furnaceHandle().dimension(), at[0], at[1], at[2], (float) at[3], at[5], at[6], at[7],
                () -> t.postTeleportTransition().onTransition(this)));
        return moved ? this : null;
    }

    /** 바닐라 {@code Entity#setRemoved(이유)}: 원인 없이 — 이벤트를 내지 않는다. */
    public final void setRemoved(RemovalReason reason) {
        org.domi.furnace.compat.nms.NmsEntityOwner.write(this, "Entity#setRemoved");
        setRemoved(reason, null);
    }

    /**
     * Paper {@code Entity#setRemoved(이유, 원인)}: 하위 종류의 {@code remove} 재정의(보관함 쏟기 등)를 거치지 않고 지운다. 원인이 있으면 지우기 직전 EntityRemoveEvent.
     * 월드 밖 엔티티와 접속한 플레이어는 {@link #remove(RemovalReason)} 와 같다.
     */
    public final void setRemoved(RemovalReason reason, org.bukkit.event.entity.EntityRemoveEvent.Cause cause) {
        org.domi.furnace.compat.nms.NmsEntityOwner.write(this, "Entity#setRemoved");
        if (detached != null || f() instanceof org.domi.furnace.api.entity.Player) {
            remove(reason, cause);
            return;
        }
        if (isRemoved()) return;
        furnaceEdit("Entity#setRemoved", new org.domi.furnace.api.internal.ChunkInternals.EntityEdit.SetRemoved(reason.name(), cause == null ? null : cause.name()));
        gone = reason;
    }

    /** 바닐라 {@code setYHeadRot}: 살아 있는 엔티티의 머리 각도(다른 엔티티는 바닐라도 아무 일 없다). */
    public void setYHeadRot(float yHeadRot) {
        org.domi.furnace.compat.nms.NmsEntityOwner.write(this, "Entity#setYHeadRot");
        Detached d = detached;
        if (d != null) {   // 아직 월드에 없는 엔티티: 넣을 때 재생한다(Axiom 이 loadEntityRecursive 의 처리 함수에서 부른다)
            d.yHeadRot = yHeadRot;
            d.add(new org.domi.furnace.api.internal.ChunkInternals.EntityOp.SetYHeadRot(yHeadRot));
            return;
        }
        furnaceEdit("Entity#setYHeadRot", new org.domi.furnace.api.internal.ChunkInternals.EntityEdit.SetYHeadRot(yHeadRot));
    }

    // ------------------------------------------------------------------ 단순 설정 (엔티티 영역 구멍 — FancyNpcs·LagFixer·GSit 등)

    /**
     * 단순 설정 하나: 월드의 엔티티는 주인 스레드에서 서버가 바로 바꾸고({@link #furnaceEdit} 와 같은 규칙 — 접속한 플레이어는 UnsupportedNmsCall),
     * 아직 월드에 없는 엔티티는 기록했다가 넣을 때 서버가 차례로 재생한다.
     */
    private void furnaceSet(String what, org.domi.furnace.api.internal.ChunkInternals.EntityOp op) {
        Detached d = detached;
        if (d != null) {
            d.add(op);
            return;
        }
        try {
            furnaceEdit(what, (org.domi.furnace.api.internal.ChunkInternals.EntityEdit) op);
        } catch (UnsupportedNmsCall e) {
            // Paper 는 사라진 엔티티의 필드를 바꿔도 조용하다(죽은 객체에 쓸 뿐) — 결과 없는 설정만 넘긴다
            if (!String.valueOf(e.getMessage()).contains("the entity is gone")) throw e;
        }
    }

    private void furnaceSetFlag(String what, org.domi.furnace.api.internal.ChunkInternals.EntityFlag flag, boolean value) {
        Detached d = detached;
        if (d != null) {
            if (flag == org.domi.furnace.api.internal.ChunkInternals.EntityFlag.ON_GROUND) d.onGround = value;
            // 열거형 switch 를 쓰지 않는다: javac 가 Entity$1 을 만들어 Paper 의 Entity$1(회전·대칭 표)을 가린다
            int bit = switch (flag.name()) {
                case "ON_FIRE" -> 0;
                case "INVISIBLE" -> 5;
                case "GLOWING_TAG" -> 6;
                default -> -1;
            };
            if (bit >= 0) d.flags = (byte) (value ? d.flags | 1 << bit : d.flags & ~(1 << bit));
        }
        furnaceSet(what, new org.domi.furnace.api.internal.ChunkInternals.EntityEdit.SetFlag(flag, value));
    }

    /** 바닐라 {@code Entity#setPos(x, y, z)}: 자리와 경계 상자(회전·이전 자리는 그대로). */
    public void setPos(double x, double y, double z) {
        org.domi.furnace.compat.nms.NmsEntityOwner.write(this, "Entity#setPos");
        Detached d = detached;
        if (d != null) {
            d.x = x;
            d.y = y;
            d.z = z;
        }
        furnaceSet("Entity#setPos", new org.domi.furnace.api.internal.ChunkInternals.EntityEdit.SetPos(x, y, z));
    }

    /** 바닐라 {@code Entity#setPos(Vec3)}. */
    public final void setPos(net.minecraft.world.phys.Vec3 pos) {
        org.domi.furnace.compat.nms.NmsEntityOwner.write(this, "Entity#setPos");
        setPos(pos.x, pos.y, pos.z);
    }

    /**
     * Paper {@code Entity#setPose}: 고정 자세({@code fixedPose})면 그대로, 같은 자세면 아무것도 안 하고, 아니면 플러그인 EntityPoseChangeEvent 뒤 바꾼다.
     * 서버 엔티티의 setPose 를 그대로 부른다(월드 밖 엔티티는 기록했다가 넣을 때 재생). 접속한 플레이어는 UnsupportedNmsCall(플레이어 자세는 서버가 매 틱 계산).
     */
    public void setPose(Pose pose) {
        org.domi.furnace.compat.nms.NmsEntityOwner.write(this, "Entity#setPose");
        furnaceSet("Entity#setPose", new org.domi.furnace.api.internal.ChunkInternals.EntityEdit.SetPose(pose.ordinal()));
    }

    /** 바닐라 {@code Entity#setRot(yRot, xRot)}: 각각 360 으로 나눈 나머지. */
    public void setRot(float yRot, float xRot) {
        org.domi.furnace.compat.nms.NmsEntityOwner.write(this, "Entity#setRot");
        setYRot(yRot % 360.0F);
        setXRot(xRot % 360.0F);
    }

    /** 바닐라 {@code Entity#setYRot}: 유한하지 않은 값은 기록을 남기고 버린다. */
    public void setYRot(float yRot) {
        org.domi.furnace.compat.nms.NmsEntityOwner.write(this, "Entity#setYRot");
        if (!Float.isFinite(yRot)) {
            org.slf4j.LoggerFactory.getLogger(Entity.class).error("Invalid entity rotation: {}, discarding.", yRot);
            return;
        }
        Detached d = detached;
        if (d != null) d.yRot = yRot;
        furnaceSet("Entity#setYRot", new org.domi.furnace.api.internal.ChunkInternals.EntityEdit.SetRot(yRot, null));
    }

    /** 바닐라 {@code Entity#setXRot}: 유한하지 않은 값은 기록을 남기고 버린다. */
    public void setXRot(float xRot) {
        org.domi.furnace.compat.nms.NmsEntityOwner.write(this, "Entity#setXRot");
        if (!Float.isFinite(xRot)) {
            org.slf4j.LoggerFactory.getLogger(Entity.class).error("Invalid entity rotation: {}, discarding.", xRot);
            return;
        }
        Detached d = detached;
        if (d != null) d.xRot = xRot;
        furnaceSet("Entity#setXRot", new org.domi.furnace.api.internal.ChunkInternals.EntityEdit.SetRot(null, xRot));
    }

    /** 바닐라 {@code Entity#teleportTo(x, y, z)}: 지금 각도로 그 자리에 놓고 승객도 따라 옮긴다. 접속한 플레이어는 UnsupportedNmsCall(Bukkit teleport). */
    public void teleportTo(double x, double y, double z) {
        org.domi.furnace.compat.nms.NmsEntityOwner.write(this, "Entity#teleportTo");
        if (detached != null) {   // 승객은 넣을 때 서버가 태우며 자리를 맞춘다
            snapTo(x, y, z, getYRot(), getXRot());
            return;
        }
        furnaceEdit("Entity#teleportTo", new org.domi.furnace.api.internal.ChunkInternals.EntityEdit.TeleportTo(x, y, z));
    }

    /** 바닐라 {@code Entity#setInvisible}(공유 플래그 5). */
    public void setInvisible(boolean invisible) {
        org.domi.furnace.compat.nms.NmsEntityOwner.write(this, "Entity#setInvisible");
        furnaceSetFlag("Entity#setInvisible", org.domi.furnace.api.internal.ChunkInternals.EntityFlag.INVISIBLE, invisible);
    }

    /** 바닐라 {@code Entity#setGlowingTag}(공유 플래그 6). */
    public final void setGlowingTag(boolean glowing) {
        org.domi.furnace.compat.nms.NmsEntityOwner.write(this, "Entity#setGlowingTag");
        furnaceSetFlag("Entity#setGlowingTag", org.domi.furnace.api.internal.ChunkInternals.EntityFlag.GLOWING_TAG, glowing);
    }

    /** 바닐라 {@code Entity#setSharedFlagOnFire}(공유 플래그 0 = 값 또는 HasVisualFire). */
    public void setSharedFlagOnFire(boolean onFire) {
        org.domi.furnace.compat.nms.NmsEntityOwner.write(this, "Entity#setSharedFlagOnFire");
        furnaceSetFlag("Entity#setSharedFlagOnFire", org.domi.furnace.api.internal.ChunkInternals.EntityFlag.ON_FIRE, onFire);
    }

    /** 바닐라 {@code Entity#setSilent}. */
    public void setSilent(boolean silent) {
        org.domi.furnace.compat.nms.NmsEntityOwner.write(this, "Entity#setSilent");
        furnaceSetFlag("Entity#setSilent", org.domi.furnace.api.internal.ChunkInternals.EntityFlag.SILENT, silent);
    }

    /** 바닐라 {@code Entity#onGround}. 아직 월드에 없는 엔티티는 새 객체 값(거짓, 또는 {@link #setOnGround} 로 넣은 값) — 패킷 생성자가 읽는다. */
    public boolean onGround() {
        org.domi.furnace.compat.nms.NmsEntityOwner.read(this, "Entity#onGround");
        Detached d = detached;
        return d != null ? d.onGround : getBukkitEntity().isOnGround();
    }

    /** 바닐라 {@code Entity#setOnGround}. */
    public void setOnGround(boolean onGround) {
        org.domi.furnace.compat.nms.NmsEntityOwner.write(this, "Entity#setOnGround");
        furnaceSetFlag("Entity#setOnGround", org.domi.furnace.api.internal.ChunkInternals.EntityFlag.ON_GROUND, onGround);
    }

    /** 바닐라 {@code Entity#setCustomNameVisible}. */
    public void setCustomNameVisible(boolean visible) {
        org.domi.furnace.compat.nms.NmsEntityOwner.write(this, "Entity#setCustomNameVisible");
        furnaceSetFlag("Entity#setCustomNameVisible", org.domi.furnace.api.internal.ChunkInternals.EntityFlag.CUSTOM_NAME_VISIBLE, visible);
    }

    /** 바닐라 {@code Entity#setCustomName}(null 이면 지움). */
    public void setCustomName(net.minecraft.network.chat.Component name) {
        org.domi.furnace.compat.nms.NmsEntityOwner.write(this, "Entity#setCustomName");
        furnaceSet("Entity#setCustomName", new org.domi.furnace.api.internal.ChunkInternals.EntityEdit.SetCustomName(
                name == null ? null : net.minecraft.network.chat.Component.furnace(name)));
    }

    /** 바닐라 {@code Entity#setTicksFrozen}. */
    public void setTicksFrozen(int ticks) {
        org.domi.furnace.compat.nms.NmsEntityOwner.write(this, "Entity#setTicksFrozen");
        furnaceSet("Entity#setTicksFrozen", new org.domi.furnace.api.internal.ChunkInternals.EntityEdit.SetTicksFrozen(ticks));
    }

    // ------------------------------------------------------------------ 필드 리다이렉트·속도 (설계 shell-refs-and-field-redirect 4장, PR E1)

    /**
     * 호환 모듈 전용({@link org.domi.furnace.compat.nms.NmsEntityFields}): 바닐라 인스턴스 필드 하나 읽기. 월드의 엔티티는 주인 스레드에서 서버 값
     * ({@link #furnaceEdit} 와 같은 스레드 규칙), 아직 월드에 없는 엔티티는 재생 상태(지금까지 쓴 값·load 한 값, 아무것도 없으면 바닐라 생성 직후 값).
     * 접속한 플레이어는 서버 속도 그림자(PlayerMotion)와 hurtMarked 로 이어진다(어느 스레드에서든 읽고, 쓰기는 주인 스레드 작업 순서로).
     */
    public Object furnaceField(String what, org.domi.furnace.api.internal.ChunkInternals.EntityField field) {
        Detached d = detached;
        if (d != null) {
            synchronized (d) { return d.session().field(field); }
        }
        if (f() instanceof org.domi.furnace.api.entity.Player p) {
            // 플레이어(접속·가짜): 서버 플레이어가 스스로 잠가 어느 스레드에서든
            return org.domi.furnace.compat.nms.NmsChunks.bridge().playerField(p, field);
        }
        return furnaceEdit(what, new org.domi.furnace.api.internal.ChunkInternals.EntityEdit.GetField(field));
    }

    /** 호환 모듈 전용: 바닐라 인스턴스 필드 하나 쓰기(스레드·월드 밖 규칙은 {@link #furnaceField}, 월드 밖은 기록했다가 넣을 때 재생). */
    public void furnaceSetField(String what, org.domi.furnace.api.internal.ChunkInternals.EntityField field, Object value) {
        if (detached == null && f() instanceof org.domi.furnace.api.entity.Player p) {
            org.domi.furnace.compat.nms.NmsChunks.bridge().setPlayerField(p, field, value);
            return;
        }
        furnaceSet(what, new org.domi.furnace.api.internal.ChunkInternals.EntityEdit.SetField(field, value));
    }

    /**
     * 호환 모듈 전용({@link org.domi.furnace.compat.nms.NmsEntityFields#named}): 서버 엔티티 클래스의 같은 이름 원시형 필드 읽기(명세 {@code => server} 줄).
     * 스레드·월드 밖 규칙은 {@link #furnaceField} 와 같다. 접속한 플레이어는 아직 UnsupportedNmsCall(플레이어 필드는 서버가 잠금으로 따로 다룬다 — E2).
     */
    public Object furnaceNamedField(String what, String key) {
        Detached d = detached;
        if (d != null) {
            synchronized (d) { return d.session().namedField(key); }
        }
        if (f() instanceof org.domi.furnace.api.entity.Player) {
            var old = furnaceOldPosField(key);   // xo·yo·zo: 서버 플레이어 모션이 틱 시작 자리를 들고 있다
            if (old != null) return furnaceField(what, old);   // 나머지는 서버의 플레이어 표(PlayerNamedFields) — 없는 이름은 UnsupportedNmsCall
        }
        return furnaceEdit(what, new org.domi.furnace.api.internal.ChunkInternals.EntityEdit.GetNamedField(key));
    }

    /** 이 엔티티의 {@code random} 보기(한 번 만든다 — 바닐라처럼 같은 객체). */
    private volatile net.minecraft.util.RandomSource furnaceRandomView;

    /** 호환 모듈 전용: 바닐라 {@code Entity.random} 필드 값(필드 리다이렉트). 서버 엔티티 난수를 그대로 돌리는 보기. */
    public net.minecraft.util.RandomSource furnaceRandomField() {
        net.minecraft.util.RandomSource v = furnaceRandomView;
        if (v == null) {
            synchronized (this) {
                v = furnaceRandomView;
                if (v == null) furnaceRandomView = v = new org.domi.furnace.compat.nms.NmsEntityRandom(this);
            }
        }
        return v;
    }

    /** 서버 난수 보기 위의 호출 한 번(월드 밖이면 세션 잠금 안에서 샌드박스 난수로 돌리고 상태를 기록해 넣을 때 잇는다). */
    private volatile org.domi.furnace.api.internal.ChunkInternals.EntityRandomView furnaceAttachedRandom;

    public <T> T furnaceRandomCall(String what, java.util.function.Function<org.domi.furnace.api.internal.ChunkInternals.EntityRandomView, T> call) {
        Detached d = detached;
        if (d != null) {
            synchronized (d) {
                var r = d.session().random();
                T v = call.apply(r);
                d.add(r.state());
                return v;
            }
        }
        org.domi.furnace.compat.nms.NmsEntityOwner.write(this, what);
        var h = f();
        var b = org.domi.furnace.compat.nms.NmsChunks.bridge();
        // 주인 스레드에서 돌린다(작업 스레드면 주인 region 에 맡겨 기다린다 — 플레이어도 같은 길)
        return org.domi.furnace.compat.nms.NmsEntities.call(furnaceWorld(), h, what, () -> {
            var r = furnaceAttachedRandom;
            if (r == null) {
                furnaceAttachedRandom = r = (org.domi.furnace.api.internal.ChunkInternals.EntityRandomView)
                        b.entityEditNow(h, new org.domi.furnace.api.internal.ChunkInternals.EntityEdit.GetRandom());
            }
            return call.apply(r);
        });
    }

    /** 호환 모듈 전용: {@link #furnaceNamedField} 의 쓰기(월드 밖은 기록했다가 넣을 때 재생). */
    public void furnaceSetNamedField(String what, String key, Object value) {
        if (detached == null && f() instanceof org.domi.furnace.api.entity.Player) {
            var old = furnaceOldPosField(key);
            if (old != null) {
                furnaceSetField(what, old, value);
                return;
            }
        }
        furnaceSet(what, new org.domi.furnace.api.internal.ChunkInternals.EntityEdit.SetNamedField(key, value));
    }

    /** 접속한 플레이어도 잇는 이름 필드: {@code Entity#xo·yo·zo}(지난 틱 시작 자리). 나머지는 null. */
    private static org.domi.furnace.api.internal.ChunkInternals.EntityField furnaceOldPosField(String key) {
        return switch (key) {
            case "Entity#xo" -> org.domi.furnace.api.internal.ChunkInternals.EntityField.OLD_X;
            case "Entity#yo" -> org.domi.furnace.api.internal.ChunkInternals.EntityField.OLD_Y;
            case "Entity#zo" -> org.domi.furnace.api.internal.ChunkInternals.EntityField.OLD_Z;
            default -> null;
        };
    }

    /** 바닐라 {@code Entity#getDeltaMovement}: 엔티티의 지금 속도(사본). */
    public net.minecraft.world.phys.Vec3 getDeltaMovement() {
        org.domi.furnace.compat.nms.NmsEntityOwner.read(this, "Entity#getDeltaMovement");
        double[] v = (double[]) furnaceField("Entity#getDeltaMovement", org.domi.furnace.api.internal.ChunkInternals.EntityField.DELTA_MOVEMENT);
        return new net.minecraft.world.phys.Vec3(v[0], v[1], v[2]);
    }

    /** 바닐라 {@code Entity#setDeltaMovement(Vec3)}. */
    public void setDeltaMovement(net.minecraft.world.phys.Vec3 velocity) {
        org.domi.furnace.compat.nms.NmsEntityOwner.write(this, "Entity#setDeltaMovement");
        furnaceSetField("Entity#setDeltaMovement", org.domi.furnace.api.internal.ChunkInternals.EntityField.DELTA_MOVEMENT,
                new double[] {velocity.x, velocity.y, velocity.z});
    }

    /** 바닐라 {@code Entity#setDeltaMovement(x, y, z)}: {@code setDeltaMovement(new Vec3(x, y, z))}. */
    public void setDeltaMovement(double x, double y, double z) {
        org.domi.furnace.compat.nms.NmsEntityOwner.write(this, "Entity#setDeltaMovement");
        setDeltaMovement(new net.minecraft.world.phys.Vec3(x, y, z));
    }

    /** 바닐라 {@code Entity#addDeltaMovement(Vec3)}: {@code setDeltaMovement(getDeltaMovement().add(v))}. */
    public void addDeltaMovement(net.minecraft.world.phys.Vec3 v) {
        org.domi.furnace.compat.nms.NmsEntityOwner.write(this, "Entity#addDeltaMovement");
        if (detached == null && f() instanceof org.domi.furnace.api.entity.Player p) {   // 플레이어: 읽고 더하기를 서버 쪽 한 작업으로(다른 region 에서 연달아 불러도 안 사라진다)
            org.domi.furnace.compat.nms.NmsChunks.bridge().addPlayerDeltaMovement(p, v.x, v.y, v.z);
            return;
        }
        setDeltaMovement(getDeltaMovement().add(v));
    }

    /** 바닐라 {@code Entity#getTicksRequiredToFreeze}: 140. */
    public int getTicksRequiredToFreeze() { return 140; }

    /** 바닐라 {@code startRiding(vehicle)}: 강제 없이. */
    public boolean startRiding(Entity vehicle) { org.domi.furnace.compat.nms.NmsEntityOwner.write(this, "Entity#startRiding"); return startRiding(vehicle, false); }

    /** 바닐라 {@code startRiding(vehicle, force)}: 탔으면 참. 탈것은 월드 엔티티나 접속한 플레이어. */
    public boolean startRiding(Entity vehicle, boolean force) {
        org.domi.furnace.compat.nms.NmsEntityOwner.write(this, "Entity#startRiding");
        if (detached != null || vehicle.detached != null) {
            // 한쪽만 월드 밖인 탑승은 Paper 도 뜻이 정해진 동작이 아니다(월드 밖 승객이 월드 탈것의 승객 목록에 끼고 어느 쪽도 틱·저장이 맞지 않는다) — 분명히 던진다
            if (detached == null && vehicle.detached != null) {
                // 월드의 엔티티(플레이어 등)가 아직 월드에 없는 탈것에 탄다(GSit: startRiding 뒤 spawn). 탈것을 넣은 직후(스폰 이벤트 전) 서버가 태운다.
                // 규칙 판정은 그때 서버가 하므로 여기서는 바로 참 — 넣기가 실패하면 승객 약속은 버린다
                vehicle.detached.addPendingRider(this, force);
                return true;
            }
            if (detached == null || vehicle.detached == null) throw notInWorld("Entity#startRiding between an entity in a world and one that is not");
            return detached.linkRide(vehicle.detached, force);
        }
        return (Boolean) furnaceEdit("Entity#startRiding", new org.domi.furnace.api.internal.ChunkInternals.EntityEdit.StartRiding(vehicle.f(), force));
    }

    /** 바닐라 {@code stopRiding}: 탈것에서 내린다. */
    public void stopRiding() {
        org.domi.furnace.compat.nms.NmsEntityOwner.write(this, "Entity#stopRiding");
        if (detached != null) { detached.linkDismount(); return; }
        furnaceEdit("Entity#stopRiding", new org.domi.furnace.api.internal.ChunkInternals.EntityEdit.StopRiding());
    }

    /** Paper {@code stopRiding(suppressCancellation)}: 참이면 플러그인이 내리기를 취소할 수 없다. */
    public void stopRiding(boolean suppressCancellation) {
        org.domi.furnace.compat.nms.NmsEntityOwner.write(this, "Entity#stopRiding");
        furnaceLeaveVehicle("Entity#stopRiding", suppressCancellation, false);
    }

    /** 바닐라 {@code removeVehicle}: 탑승만 끊는다(살아 있는 엔티티를 내릴 자리로 옮기지 않는다 — {@link #stopRiding} 과 다른 점). */
    public void removeVehicle() {
        org.domi.furnace.compat.nms.NmsEntityOwner.write(this, "Entity#removeVehicle");
        furnaceLeaveVehicle("Entity#removeVehicle", false, true);
    }

    /** Paper {@code removeVehicle(suppressCancellation)}. */
    public void removeVehicle(boolean suppressCancellation) {
        org.domi.furnace.compat.nms.NmsEntityOwner.write(this, "Entity#removeVehicle");
        furnaceLeaveVehicle("Entity#removeVehicle", suppressCancellation, true);
    }

    private void furnaceLeaveVehicle(String what, boolean suppressCancellation, boolean unlinkOnly) {
        if (detached != null) { detached.linkDismount(); return; }
        furnaceEdit(what, new org.domi.furnace.api.internal.ChunkInternals.EntityEdit.StopRiding(suppressCancellation, unlinkOnly));
    }

    /** 호환 모듈 전용: 몹 종류별 조작 하나({@code EntityEdit.MobCall}). 월드 밖은 기록했다가 넣을 때 재생한다. */
    public void furnaceMobCall(String what, String op, int n, boolean a, boolean b) {
        org.domi.furnace.compat.nms.NmsEntityOwner.write(this, what);
        furnaceSet(what, new org.domi.furnace.api.internal.ChunkInternals.EntityEdit.MobCall(op, n, a, b));
    }

    /** 바닐라 {@code ejectPassengers}: 탄 것을 모두 내린다. */
    public void ejectPassengers() {
        org.domi.furnace.compat.nms.NmsEntityOwner.write(this, "Entity#ejectPassengers");
        if (detached != null) { detached.linkEject(); return; }
        furnaceEdit("Entity#ejectPassengers", new org.domi.furnace.api.internal.ChunkInternals.EntityEdit.EjectPassengers());
    }

    // ------------------------------------------------------------------ 엔티티 데이터 (엔티티 데이터 설계 3.2 — FancyNpcs)

    /**
     * 바닐라 {@code getEntityData}. 아직 월드에 없는 엔티티: 서버가 그 종류를 빈 레벨에서 만들어 지금까지의 조작을 재생한 칸으로 채운 바닐라 모양
     * {@link net.minecraft.network.syncher.SynchedEntityData}(itemsById·DataItem 반사 그대로). 같은 엔티티는 같은 객체이고, 조작이 붙으면 그 자리에서
     * 다시 채운다. {@code set} 은 차례대로 기록돼 월드에 넣을 때 서버 칸에 그대로 쓰인다(종류별 훅을 지난다). 반사로 DataItem 값을 바로 고친 것은
     * 기록되지 않는다. 월드의 엔티티(플레이어 제외)는 서버가 주인 스레드에서 갱신하는 최근 사본을 보는 {@link org.domi.furnace.compat.nms.NmsWorldEntityData}
     * (설계 D5 — 처음 한 번만 주인 region 을 기다리고, 그 뒤 읽기는 막히지 않는다). 접속한 플레이어는 서버가 틱마다 갈아 끼우는 전체 사본.
     */
    public net.minecraft.network.syncher.SynchedEntityData getEntityData() {
        org.domi.furnace.compat.nms.NmsEntityOwner.read(this, "Entity#getEntityData");
        Detached d = detached;
        if (d == null) {
            var own = furnaceOwnData();
            return own != null ? own : worldEntityData();
        }
        synchronized (d) {
            if (d.data == null) {
                var session = d.session();
                d.data = org.domi.furnace.compat.nms.NmsEntityData.build(this, d.kind(), session);
            }
            return d.data;
        }
    }

    private static UnsupportedNmsCall worldEntityData(String what) {
        return new UnsupportedNmsCall(what, "this data slot object belonged to the entity before it was added to a world and no longer reaches it -"
                + " call getEntityData() again for the slots of the entity in the world");
    }

    /** 월드 엔티티의 칸 보기(D5). 처음 한 번 주인 스레드에서 서버 보기를 받는다(같은 엔티티는 서버도 같은 보기를 준다). */
    private volatile org.domi.furnace.compat.nms.NmsWorldEntityData worldData;

    private net.minecraft.network.syncher.SynchedEntityData worldEntityData() {
        var w = worldData;
        if (w != null) return w;
        var h = f();
        var b = org.domi.furnace.compat.nms.NmsChunks.bridge();
        org.domi.furnace.api.internal.ChunkInternals.WatchedEntityData watched;
        try {
            // 플레이어: 아무 스레드(소유 스레드가 틱마다 갈아 끼우는 사본 — 플레이어의 다른 읽기와 같은 규칙)
            watched = h instanceof org.domi.furnace.api.entity.Player ? b.watchEntityData(h)
                    : org.domi.furnace.compat.nms.NmsEntities.call(furnaceWorld(), h, "Entity#getEntityData", () -> b.watchEntityData(h));
        } catch (org.domi.furnace.api.concurrent.ThreadOwnershipException wrongThread) {
            throw wrongThread;
        } catch (IllegalArgumentException | IllegalStateException refused) {
            throw new UnsupportedNmsCall("Entity#getEntityData", String.valueOf(refused.getMessage()));
        }
        synchronized (this) {
            if (worldData == null) worldData = org.domi.furnace.compat.nms.NmsWorldEntityData.of(this, EntityType.getKey(getType()).toString(), watched);
            return worldData;
        }
    }

    /**
     * 호환 모듈 전용(몹 목표 설계 M1): 월드에 있는 이 엔티티의 주인 스레드에서 {@code task} 를 돌린다. 규칙은 다른 월드 엔티티 조작과 같다
     * (주인이면 바로, 틱이 아닌 스레드는 주인을 기다림, 다른 region·전역 스레드는 ThreadOwnershipException). 아직 월드에 없으면 UnsupportedNmsCall.
     */
    public <T> T furnaceOnOwner(String what, java.util.function.Function<org.domi.furnace.api.entity.Entity, T> task) {
        if (detached != null) throw notInWorld(what);
        var h = f();
        return org.domi.furnace.compat.nms.NmsEntities.call(furnaceWorld(), h, what, () -> task.apply(h));
    }

    /**
     * 호환 모듈 전용(몹 목표 설계 M3): 선택기 조작 하나의 경로. 월드의 엔티티면 {@link #furnaceOnOwner} 로 {@code world}. 아직 월드에 없으면 {@code sandbox}
     * (아무 스레드 — 잠금은 {@link org.domi.furnace.compat.nms.NmsGoals.Sandbox#locked}). 넣는 도중 스폰 이벤트 전에 넣을 엔티티가 정해지면 그 엔티티로
     * {@code world}(이벤트 처리기가 넣기 전 객체를 써도 넣을 엔티티를 본다 — 설계 검토 3).
     */
    public <T> T furnaceGoals(String what, java.util.function.Function<org.domi.furnace.api.entity.Entity, T> world,
                              java.util.function.Function<org.domi.furnace.compat.nms.NmsGoals.Sandbox, T> sandbox) {
        for (;;) {
            Detached d = detached;
            if (d == null) return furnaceOnOwner(what, world);
            var pending = d.pending;
            if (pending != null) return org.domi.furnace.compat.nms.NmsEntities.call(d.addWorld, pending, what, () -> world.apply(pending));
            try {
                return sandbox.apply(d.goals());
            } catch (org.domi.furnace.compat.nms.NmsGoals.Moved moved) {
                // 넣을 엔티티가 막 정해졌다 — 다시 고른다
            }
        }
    }

    /** 호환 모듈 전용(월드 엔티티 칸 쓰기, D5): 주인 스레드에서 서버 칸 조작 하나. 규칙은 다른 월드 엔티티 조작과 같다. 서버 칸이 바뀌었으면 참. */
    public boolean furnaceDataEdit(String what, org.domi.furnace.api.internal.ChunkInternals.EntityEdit op) { return Boolean.TRUE.equals(furnaceEdit(what, op)); }

    /** 호환 모듈 전용: {@code SynchedEntityData#set} 이 값을 바꾸기 전에 부른다. 월드에 넣은 뒤 남은 칸 객체에 쓰면 UnsupportedNmsCall(서버에 닿지 않는 쓰기를 막는다). */
    public void furnaceBeforeDataSet() {
        org.domi.furnace.compat.nms.NmsEntityOwner.write(this, "SynchedEntityData#set");
        if (detached == null && furnaceOwnData() == null) throw worldEntityData("SynchedEntityData#set");
    }

    /**
     * 호환 모듈 전용: {@code SynchedEntityData#set} 이 값을 바꾼 뒤(바닐라 onSyncedDataUpdated 자리) 부른다. 쓰기를 차례대로 기록하고 칸을 서버 재생으로 다시 채운다.
     * 바닐라 종류별 훅(크기·상자)은 월드에 넣을 때 서버가 같은 차례로 돌린다(기록은 force — 바닐라에서 훅이 불린 쓰기만 기록되므로 재생도 훅을 부른다).
     */
    public void furnaceDataWritten(net.minecraft.network.syncher.EntityDataAccessor<?> accessor, Object value) {
        Detached d = detached;
        if (d == null) {
            if (furnaceOwnData() != null) return;   // 월드 밖 플레이어: 값은 이미 제 칸에 있다(바닐라처럼 그것으로 끝)
            throw worldEntityData("SynchedEntityData#set");
        }
        d.add(org.domi.furnace.compat.nms.NmsEntityData.setOp(accessor, value));
    }

    /** 바닐라 {@code SyncedDataHolder#onSyncedDataUpdated(accessor)}: 칸 쓰기 훅. shim 엔티티의 칸 쓰기는 {@link #furnaceDataWritten} 이 받는다(바닐라 훅 효과는 서버가 낸다). */
    public void onSyncedDataUpdated(net.minecraft.network.syncher.EntityDataAccessor<?> accessor) {}

    /** 바닐라 {@code SyncedDataHolder#onSyncedDataUpdated(list)}: 클라이언트가 받은 값에 반응한다 — 서버에서는 불리지 않는다. */
    public void onSyncedDataUpdated(java.util.List<net.minecraft.network.syncher.SynchedEntityData.DataValue<?>> values) {}

    // ------------------------------------------------------------------ 아직 월드에 없는 엔티티 (T-212: FAWE //paste -e)

    /**
     * 바닐라 {@code Entity#load(tag)}. {@link EntityType#create} 로 만든 엔티티는 조작을 기록해 두었다가 월드에 넣을 때 서버 엔티티에 같은 차례로 재생한다.
     * 월드의 엔티티는 주인 스레드에서 바로 싣는다(/data 와 같은 길) — 단 tag 의 UUID 가 지금과 다르면 UnsupportedNmsCall(서버의 엔티티 색인이 깨진다).
     */
    public void furnaceLoad(net.minecraft.nbt.CompoundTag tag) {
        org.domi.furnace.compat.nms.NmsEntityOwner.write(this, "Entity#load");
        if (furnaceOutsideWorld()) {
            furnaceOutsideLoad(tag);
            return;
        }
        if (detached == null) {
            furnaceEdit("Entity#load", new org.domi.furnace.api.internal.ChunkInternals.EntityEdit.Load(tag.furnace()));
            return;
        }
        Detached d = detachedFor("Entity#load");
        d.add(new org.domi.furnace.api.internal.ChunkInternals.EntityOp.Load(tag.furnace()));
        // 바닐라 load 의 자리·방향·UUID(넣을 region 을 고르고 게터가 같은 값을 주게)
        net.minecraft.nbt.ListTag pos = tag.getListOrEmpty("Pos"), rot = tag.getListOrEmpty("Rotation");
        d.x = clamp(pos.getDoubleOr(0, 0.0), 3.0000512E7);
        d.y = clamp(pos.getDoubleOr(1, 0.0), 2.0E7);
        d.z = clamp(pos.getDoubleOr(2, 0.0), 3.0000512E7);
        float yr = rot.getFloatOr(0, 0.0F), xr = rot.getFloatOr(1, 0.0F);
        if (Float.isFinite(yr)) d.yRot = yr;
        if (Float.isFinite(xr)) d.xRot = xr;
        int[] uuid = tag.getIntArray("UUID").orElse(null);
        if (uuid != null && uuid.length == 4) d.uuid = new java.util.UUID((long) uuid[0] << 32 | uuid[1] & 0xFFFFFFFFL, (long) uuid[2] << 32 | uuid[3] & 0xFFFFFFFFL);
        furnaceDetachedLoaded(tag);
    }

    /** 아직 월드에 없는 엔티티의 {@link #load} 뒤: 종류별 조각이 바닐라 readAdditionalSaveData 의 값(걸이 방향 등)을 읽어 게터가 같은 값을 주게 한다. */
    protected void furnaceDetachedLoaded(net.minecraft.nbt.CompoundTag tag) {}

    /** 종류별 조각 전용: 아직 월드에 없는 엔티티인가(EntityType#create 로 만들어 넣기 전). */
    public boolean furnaceNotInWorld() { return detached != null; }

    /**
     * 아직 월드 밖인 엔티티가 엔티티 참조 필드(낚싯찌 hookedIn·로켓 attachedToEntity)에 넣은 객체. 서버 샌드박스는 다른 엔티티를 찾지 못해 그 값이 null 이라,
     * Paper 처럼 넣은 객체를 돌려주려고 여기 든다(처음 쓸 때 만든다). 월드에 들어간 뒤에는 서버 값(UUID → 레벨)이 정답이라 읽지 않는다.
     */
    private volatile java.util.concurrent.ConcurrentHashMap<String, Entity> furnaceDetachedRefs;

    /** 호환 모듈 전용: 월드 밖이면 그 참조 필드에 넣은 객체(없으면 null)를 {@code out[0]} 에 두고 참, 월드 안이면 거짓. */
    public boolean furnaceDetachedRef(String key, Entity[] out) {
        if (detached == null) return false;
        var m = furnaceDetachedRefs;
        out[0] = m == null ? null : m.get(key);
        return true;
    }

    /** 호환 모듈 전용: 월드 밖이면 참조 필드에 넣은 객체를 기억한다(서버 기록·재생은 부르는 쪽이 따로 한다). */
    public void furnaceRememberDetachedRef(String key, Entity value) {
        if (detached == null) return;
        synchronized (this) {
            if (furnaceDetachedRefs == null) furnaceDetachedRefs = new java.util.concurrent.ConcurrentHashMap<>();
        }
        if (value == null) furnaceDetachedRefs.remove(key);
        else furnaceDetachedRefs.put(key, value);
    }

    /** 종류별 조각 전용: 아직 월드에 없는 엔티티의 각도(바닐라 setDirection 이 바꾸는 yRot·xRot). */
    protected void furnaceDetachedRot(float yRot, float xRot) {
        Detached d = detachedFor("Entity#setRot");
        d.yRot = yRot;
        d.xRot = xRot;
    }

    /** 종류별 조각 전용: 아직 월드에 없는 엔티티에 조작 하나를 기록한다(넣을 때 서버가 차례로 재생). */
    protected void furnaceDetachedOp(String what, org.domi.furnace.api.internal.ChunkInternals.EntityOp op) { detachedFor(what).add(op); }

    /** 종류별 조각 전용: 월드에 있는 엔티티에 바닐라 조작 하나({@link #furnaceEdit} 와 같은 스레드 규칙). */
    protected Object furnaceEditOf(String what, org.domi.furnace.api.internal.ChunkInternals.EntityEdit op) { return furnaceEdit(what, op); }

    /** 바닐라 {@code Entity#absSnapTo(x, y, z, yRot, xRot)}. 아직 월드에 없는 엔티티에만 된다({@link #load} 와 같은 규칙). */
    public void absSnapTo(double x, double y, double z, float yRot, float xRot) {
        org.domi.furnace.compat.nms.NmsEntityOwner.write(this, "Entity#absSnapTo");
        if (detached == null && f() instanceof org.domi.furnace.api.entity.Player) {   // Paper: 서버 자리·각도만 바꾸고 이전 값도 맞춘다
            setPos(Math.clamp(x, -3.0E7, 3.0E7), y, Math.clamp(z, -3.0E7, 3.0E7));
            setYRot(yRot % 360.0F);
            setXRot(Math.clamp(xRot, -90.0F, 90.0F) % 360.0F);
            // setOldPosAndRot: 틱 시작 자리·각도도 맞춘다(이름 있는 칸으로 — 껍데기의 xo 등은 서버를 비추지 않는다)
            furnaceSetNamedField("Entity#xOld", "Entity#xOld", getX());
            furnaceSetNamedField("Entity#yOld", "Entity#yOld", getY());
            furnaceSetNamedField("Entity#zOld", "Entity#zOld", getZ());
            furnaceSetNamedField("Entity#yRotO", "Entity#yRotO", getYRot());
            furnaceSetNamedField("Entity#xRotO", "Entity#xRotO", getXRot());
            return;
        }
        Detached d = detachedFor("Entity#absSnapTo");
        d.add(new org.domi.furnace.api.internal.ChunkInternals.EntityOp.AbsMoveTo(x, y, z, yRot, xRot));
        d.x = Math.clamp(x, -3.0E7, 3.0E7);
        d.y = y;
        d.z = Math.clamp(z, -3.0E7, 3.0E7);
        d.yRot = yRot % 360.0F;
        d.xRot = Math.clamp(xRot, -90.0F, 90.0F) % 360.0F;
    }

    /**
     * 바닐라 {@code Entity#moveTo(pos)}: 방향은 그대로 두고 그 자리로 옮긴다(이벤트·탈것 내림 없는 "자리 바꿈"). 월드의 엔티티는 Furnace 가 자리만 바꾸는 길이
     * teleport 뿐이라 그것으로 옮긴다 — 부른 스레드가 주인이면 곧바로, 아니면 주인에게 맡긴다(Bukkit {@code teleport} 와 같은 규칙). 플레이어는 클라이언트에
     * 알리는 길이 teleport 라 UnsupportedNmsCall 이다. 아직 월드에 없는 엔티티는 {@link #absSnapTo} 처럼 기록해 넣을 때 재생한다.
     */
    public void snapTo(net.minecraft.world.phys.Vec3 pos, float yRot, float xRot) { snapTo(pos.x, pos.y, pos.z, yRot, xRot); }

    public void snapTo(net.minecraft.core.BlockPos pos, float yRot, float xRot) { snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, yRot, xRot); }

    public void snapTo(net.minecraft.world.phys.Vec3 pos) { snapTo(pos.x, pos.y, pos.z); }

    /** 바닐라 {@code Entity#moveTo(x, y, z)}: 방향은 그대로. {@link #moveTo(net.minecraft.world.phys.Vec3)} 참고. */
    public void snapTo(double x, double y, double z) { snapTo(x, y, z, getYRot(), getXRot()); }

    /** 바닐라 {@code Entity#moveTo(x, y, z, yRot, xRot)}. {@link #moveTo(net.minecraft.world.phys.Vec3)} 참고. */
    public void snapTo(double x, double y, double z, float yRot, float xRot) {
        Detached d = detached;
        if (d != null) {
            org.domi.furnace.compat.nms.NmsEntityOwner.write(this, "Entity#snapTo");
            d.add(new org.domi.furnace.api.internal.ChunkInternals.EntityOp.MoveTo(x, y, z, yRot, xRot));
            d.at(x, y, z, yRot, xRot);
            return;
        }
        if (f() instanceof org.domi.furnace.api.entity.Player) {   // 바닐라: 좌표·각도만 바꾸고 클라이언트에는 알리지 않는다(Paper CraftPlayer 도 그대로 부른다)
            furnaceEdit("Entity#snapTo", new org.domi.furnace.api.internal.ChunkInternals.EntityEdit.TeleportSameLevel(x, y, z, yRot, xRot));
            return;
        }
        getBukkitEntity().teleport(new org.bukkit.Location(getBukkitEntity().getWorld(), x, y, z, yRot, xRot));
    }

    /** 바닐라 {@code Entity#setUUID}. 아직 월드에 없는 엔티티에만 된다({@link #load} 와 같은 규칙). */
    public void setUUID(UUID uuid) {
        org.domi.furnace.compat.nms.NmsEntityOwner.write(this, "Entity#setUUID");
        Detached d = detachedFor("Entity#setUUID");
        d.add(new org.domi.furnace.api.internal.ChunkInternals.EntityOp.SetUuid(uuid));
        d.uuid = uuid;
    }

    private Detached detachedFor(String what) {
        Detached d = detached;
        if (d == null) {
            throw new UnsupportedNmsCall(what, "only an entity made with EntityType#create (not in a world yet) can be changed this way - for an entity in"
                    + " a world use the Bukkit API or Furnace Entity#editNbt");
        }
        return d;
    }

    private static double clamp(double v, double bound) { return Math.clamp(v, -bound, bound); }

    /**
     * 호환 모듈 전용: Paper {@code ServerLevel#addEntity}(events = 참: {@code addFreshEntity(entity, reason)}) 와 {@code EntityLookup#addNewEntity}(거짓: 이벤트 없음).
     * 그 자리의 주인 region 에서 서버 엔티티를 만들어 기록한 조작을 재생해 넣고, 넣었으면 이 shim 을 그 엔티티의 {@code getHandle()} 로 묶는다.
     */
    public boolean furnaceAddToWorld(net.minecraft.server.level.ServerLevel level, org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason reason, boolean events) {
        return furnaceAddResult(level, reason, events) == AddResult.ADDED;
    }

    /** 넣기 결과: 넣음, 같은 UUID 가 이미 있음(서버가 거절), 그 밖의 거절(이벤트 취소·지워짐·청크 없음). */
    enum AddResult { ADDED, UUID_TAKEN, REFUSED }

    private AddResult furnaceAddResult(net.minecraft.server.level.ServerLevel level, org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason reason, boolean events) {
        if (events) furnaceGeneration = false;
        Detached d = detached;
        if (d == null) {
            if (!events) return AddResult.UUID_TAKEN;   // Paper: 이미 있는 UUID 라 거절
            LOG.log(System.Logger.Level.ERROR, "Attempted Double World add on " + this, new Throwable());
            return AddResult.ADDED;
        }
        if (d.removed) return AddResult.REFUSED;
        if (events && this instanceof net.minecraft.world.entity.item.ItemEntity item) {
            // Paper ServerLevel#addEntity: 지운 것 다음에 빈 아이템이면 거짓, 그다음 captureDrops 가 차 있으면 세상에 넣지 않고 목록에 싣고 참(스폰 이벤트 없음)
            var capture = level.furnaceCaptureDrops();
            if (capture != null) {
                if (item.getItem().isEmpty()) return AddResult.REFUSED;
                capture.add(item);
                return AddResult.ADDED;
            }
        }
        String id = EntityType.getKey(d.type).toString();
        int x = (int) Math.floor(d.x), y = (int) Math.floor(d.y), z = (int) Math.floor(d.z);
        var world = level.getWorld().furnaceHandle();
        furnaceFlushDetached();
        var ops = d.beginAdd(world);
        String why = events && reason != null ? reason.name() : null;   // 엔티티가 든 이유가 없을 때만 그 이유도 된다(서버 addingWithReason)
        var b = org.domi.furnace.compat.nms.NmsChunks.bridge();
        org.domi.furnace.api.internal.ChunkInternals.NmsEntityAdd r;
        try {
            r = org.domi.furnace.compat.nms.NmsOwner.call(world, x, y, z, "ServerLevel#addFreshEntity", () -> b.addNmsEntityNow(world, x, z, id, ops, why, events));
        } catch (RuntimeException | Error ex) {
            d.endAdd(false);
            throw ex;
        }
        if (r.added() == null) {
            if (r.discarded()) d.removed = true;   // Paper doEntityAddEventCalling: 이벤트 취소·처리기가 지움이면 그 엔티티를 discard
            d.endAdd(false);
            if (r.discarded()) d.onRemoved(true, true);
            return r.uuidTaken() ? AddResult.UUID_TAKEN : AddResult.REFUSED;
        }
        CraftEntity c = d.addedCraft(r.added());
        c.adoptHandle(this);
        bukkitEntity = c;
        detached = null;
        d.endAdd(true);
        furnaceAttached();
        return AddResult.ADDED;
    }

    /**
     * Paper {@code tryAddFreshEntityWithPassengers} 의 넣기 부분: 서버가 UUID 겹침으로 거절했으면 거짓(사전 검사와 넣기 사이에 다른 region 이 같은 UUID 를 쥔 경우도 —
     * Paper 의 한 스레드 순서로는 검사가 먼저 거짓이 된 것과 같다), 스폰 이벤트 취소는 Paper 처럼 참.
     */
    public boolean furnaceTryAddWithPassengers(net.minecraft.server.level.ServerLevel level, org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason reason) {
        if (furnaceHasDetachedPassengers()) return furnaceAddToWorldWithPassengers(level, reason) != org.domi.furnace.api.internal.ChunkInternals.GroupResult.UUID_TAKEN;
        return furnaceAddResult(level, reason, true) != AddResult.UUID_TAKEN;
    }

    // ------------------------------------------------------------------ 플러그인 하위 클래스의 걸개 메서드 (T-237)

    /**
     * 바닐라 {@code tick()}: 월드의 엔티티면 서버의 기본 틱을 한 번 돈다(걸개를 거치지 않는다). 플러그인 하위 클래스 재정의 안의 {@code super.tick()} 이
     * 여기로 온다 — 서버 틱 고리는 재정의를 걸개({@link org.domi.furnace.compat.nms.NmsEntityOverrides})로 부른다. 주인 region 스레드 규칙은 다른 조작과 같다.
     * 아직 월드에 없는 엔티티는 틱할 레벨이 없어 UnsupportedNmsCall(바닐라도 레벨에 넣기 전에는 서버가 틱하지 않는다).
     */
    public void tick() { furnaceDefaultCall("Entity#tick", org.domi.furnace.api.internal.EntityOverrides.TICK); }

    /** 바닐라 {@code rideTick()}: 월드의 엔티티면 서버의 기본 승객 틱 한 번(그 안의 tick 은 걸개를 본다 — 바닐라의 가상 호출처럼). 월드 밖은 UnsupportedNmsCall. */
    public void rideTick() { furnaceDefaultCall("Entity#rideTick", org.domi.furnace.api.internal.EntityOverrides.RIDE_TICK); }

    /**
     * 바닐라 {@code move(MoverType, Vec3)}: 월드의 엔티티면 서버의 기본 이동 한 번(충돌·발걸음·블록 안 효과 — 하위 클래스의 {@code super.move}). 월드 밖은 UnsupportedNmsCall
     * (바닐라도 레벨의 충돌을 본다).
     */
    public void move(MoverType type, net.minecraft.world.phys.Vec3 movement) {
        furnaceDefaultCall("Entity#move", org.domi.furnace.api.internal.EntityOverrides.MOVE, type.ordinal(), movement.x, movement.y, movement.z);
    }

    /** 바닐라 {@code handlePortal()}: 월드의 엔티티면 서버의 기본 포털 처리 한 번. 월드 밖은 UnsupportedNmsCall. */
    protected void handlePortal() { furnaceDefaultCall("Entity#handlePortal", org.domi.furnace.api.internal.EntityOverrides.HANDLE_PORTAL); }

    /**
     * 바닐라 {@code hurtServer(ServerLevel, DamageSource, float)}: 월드의 엔티티면 서버 피해 한 번(무적·피해 이벤트·방어·죽음 — 하위 클래스의 {@code super.hurtServer}, 바닐라 엔티티를 직접 칠 때도).
     * 서버가 걸개로 넘긴 출처를 그대로 주면 원래 서버 값 그대로 쓴다. 월드 밖은 UnsupportedNmsCall(피해를 처리할 월드가 없다).
     */
    public boolean hurtServer(net.minecraft.server.level.ServerLevel level, net.minecraft.world.damagesource.DamageSource source, float amount) {
        return (Boolean) furnaceDefaultCall("Entity#hurtServer", org.domi.furnace.api.internal.EntityOverrides.HURT,
                org.domi.furnace.compat.nms.NmsEntityOverrides.hurtOf(source, amount));
    }

    /** 바닐라(1.21.2): 서버 레벨이면 {@link #hurtServer} 를 부른다. */
    public final void hurt(net.minecraft.world.damagesource.DamageSource source, float amount) { hurtOrSimulate(source, amount); }

    /** 바닐라: 서버 레벨이면 {@link #hurtServer}, 아니면 {@link #hurtClient}. */
    public final boolean hurtOrSimulate(net.minecraft.world.damagesource.DamageSource source, float amount) {
        return level() instanceof net.minecraft.server.level.ServerLevel level ? hurtServer(level, source, amount) : hurtClient(source);
    }

    public boolean hurtClient(net.minecraft.world.damagesource.DamageSource source) { return false; }

    /** 걸개 메서드의 서버 기본 몸통 한 번({@code EntityEdit.DefaultCall}). */
    private Object furnaceDefaultCall(String what, int hook, Object... args) {
        return furnaceEdit(what, new org.domi.furnace.api.internal.ChunkInternals.EntityEdit.DefaultCall(hook, java.util.List.of(args)));
    }

    /**
     * Paper {@code Entity#restoreFrom(original)}: original 의 Bukkit 객체가 이 엔티티를 따라오고, original 의 저장 데이터(UUID·PDC 포함, "Dimension" 빼고)를 읽고,
     * 포털 처리 상태를 옮긴다. 저장 데이터를 먼저 읽는다 — 월드의 엔티티는 UUID 를 바꿀 수 없어 {@link #load} 가 거절하면 아무것도 바뀌지 않는다.
     */
    public void restoreFrom(Entity original) { furnaceRestoreBase(original); }

    /** 호환 모듈 전용: {@link #restoreFrom} 의 몸통(하위 종류의 연결 함수가 {@code super.restoreFrom} 대신 부른다). */
    public void furnaceRestoreBase(Entity original) {
        org.domi.furnace.compat.nms.NmsEntityOwner.write(this, "Entity#restoreFrom");
        net.minecraft.nbt.CompoundTag tag = original.furnaceSaveWithoutId(new net.minecraft.nbt.CompoundTag());
        tag.remove("Dimension");
        Object portal = original.furnacePortalEdit("Entity#portalProcess", new org.domi.furnace.api.internal.ChunkInternals.EntityEdit.OnPortal("state", 0));
        furnaceLoad(tag);
        furnaceTakeBukkit(original);
        furnaceRestorePortal((org.domi.furnace.api.internal.ChunkInternals.EntityEdit.PortalState) portal);
    }

    /** 월드 밖 엔티티에 옮긴 포털 처리 상태 — 넣을 때({@link #furnaceAttached}) 서버 처리기에 싣는다. */
    private volatile org.domi.furnace.api.internal.ChunkInternals.EntityEdit.PortalState furnaceRestoredPortal;

    private void furnaceRestorePortal(org.domi.furnace.api.internal.ChunkInternals.EntityEdit.PortalState s) {
        if (detached != null) {
            furnaceRestoredPortal = s;
            return;
        }
        var op = s == null ? new org.domi.furnace.api.internal.ChunkInternals.EntityEdit.OnPortal("clear", 0)
                : new org.domi.furnace.api.internal.ChunkInternals.EntityEdit.OnPortal("set", 0, s.portal(), s.x(), s.y(), s.z(), s.time(), s.inside());
        furnacePortalEdit("Entity#portalProcess", op);
    }

    /**
     * Paper restoreFrom 의 {@code CraftEntity#setHandle}: 플러그인이 쥔 original 의 Bukkit 객체가 이제 이 엔티티를 가리킨다. original shim 은 옛 서버 엔티티를
     * 보는 새 Bukkit 객체를 따로 갖는다(Paper 는 옛 객체가 같은 Bukkit 객체를 계속 가리킨다 — 그러면 original 을 지우는 호출이 새 엔티티를 지우게 된다).
     * 접속한 플레이어의 Bukkit 객체는 접속에 묶여 옮기지 않는다. 옛 엔티티에 이미 예약한 엔티티 스케줄러 작업은 옛 엔티티에 남는다(Paper 는 따라온다).
     */
    private void furnaceTakeBukkit(Entity original) {
        if (original == this || this instanceof net.minecraft.world.entity.player.Player || original instanceof net.minecraft.world.entity.player.Player) return;
        CraftEntity moved = original.bukkitEntity;
        if (moved == null) return;
        Detached from = original.detached, to = detached;
        // 종류가 다르면 CraftEntity 의 클래스가 맞지 않는다(Paper 도 그 뒤 호출이 ClassCastException 이다) — 옮기지 않는다
        if (getType() != original.getType()) return;
        if (from != null) {   // 둘 다 월드 밖이거나, original 만 월드 밖
            synchronized (from) {
                from.craft = null;
                from.handle = null;
            }
        } else {
            CraftEntity kept = org.domi.furnace.compat.paper.Compat.detachedEntity(moved.furnaceHandle());
            kept.adoptHandle(original);
            original.bukkitEntity = kept;
        }
        if (to != null) {
            synchronized (to) {
                if (to.handle == null) to.handle = org.domi.furnace.compat.nms.DetachedEntityHandle.create(to);
                to.craft = moved;
                moved.furnaceHandle(to.handle);
            }
        } else {
            org.domi.furnace.compat.paper.Compat.bindEntity(moved, f());
            bukkitEntity = moved;
        }
        moved.furnaceShim(this);
    }

    /** 호환 모듈 전용: 이 엔티티가 고른 UUID(아직 월드에 없고 정하지 않았으면 null — 넣을 때 무작위로 정해진다). */
    public UUID furnaceKnownUuid() {
        Detached d = detached;
        return d != null ? d.uuid : f().uniqueId();
    }

    /** 이 패키지 전용: 바닐라 loadEntityRecursive 의 강제 태우기 — 둘 다 아직 월드에 없을 때 기록만 하고 넣을 때 서버가 태운다. */
    void furnaceRideDetached(Entity vehicle) {
        Detached d = detachedFor("Entity#startRiding"), v = vehicle.detachedFor("Entity#startRiding");
        d.linkRide(v, true);   // loadEntityRecursive 는 강제로 태운다(거절되면 연결하지 않는다 — 순환·같은 탈것)
    }

    /** 호환 모듈 전용: 아직 월드에 없는 승객이 달려 있는가. */
    public boolean furnaceHasDetachedPassengers() {
        Detached d = detached;
        return d != null && !d.passengersCopy().isEmpty();
    }

    /**
     * 호환 모듈 전용: Paper {@code addFreshEntityWithPassengers(entity, reason)} 를 {@code EntityType#loadEntityRecursive} 로 만든 탈것·승객 묶음에.
     * 뿌리 자리의 주인 region 에서 서버가 묶음을 만들어 태운 뒤 함께 넣는다(이벤트 냄). 넣은 엔티티마다 이 shim 들을 그 엔티티의 getHandle 로 묶는다.
     * 스폰 이벤트를 하나라도 취소하면 묶음 전체를 넣지 않는다(Paper 는 하나씩 넣는다 — user-todo 5e-3 ②).
     */
    public org.domi.furnace.api.internal.ChunkInternals.GroupResult furnaceAddToWorldWithPassengers(net.minecraft.server.level.ServerLevel level, org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason reason) {
        Detached d = detached;
        if (d == null || d.removed) {
            return switch (furnaceAddResult(level, reason, true)) {
                case ADDED -> org.domi.furnace.api.internal.ChunkInternals.GroupResult.ADDED;
                case UUID_TAKEN -> org.domi.furnace.api.internal.ChunkInternals.GroupResult.UUID_TAKEN;
                case REFUSED -> org.domi.furnace.api.internal.ChunkInternals.GroupResult.CANCELLED;   // 지워진 엔티티 등 — 아무것도 안 넣었다
            };
        }
        java.util.List<Entity> order = getSelfAndPassengers().toList();
        for (Entity e : order) {
            e.furnaceGeneration = false;
        }
        int x = (int) Math.floor(d.x), y = (int) Math.floor(d.y), z = (int) Math.floor(d.z);
        var world = level.getWorld().furnaceHandle();
        var spec = furnaceSpec(world);
        String why = reason == null ? null : reason.name();
        var b = org.domi.furnace.compat.nms.NmsChunks.bridge();
        org.domi.furnace.api.internal.ChunkInternals.NmsGroupAdd group;
        try {
            group = org.domi.furnace.compat.nms.NmsOwner.call(world, x, y, z, "ServerLevel#addFreshEntityWithPassengers",
                    () -> b.addNmsEntityWithPassengersNow(world, x, z, spec, why));
        } catch (RuntimeException | Error ex) {
            for (Entity e : order) e.detached.endAdd(false);
            throw ex;
        }
        var added = group.added();
        for (int i = 0; i < order.size(); i++) {
            var h = added.get(i);
            Entity e = order.get(i);
            Detached ed = e.detached;
            if (h == null) {
                ed.endAdd(false);
                continue;
            }
            CraftEntity c = ed.addedCraft(h);
            c.adoptHandle(e);
            e.bukkitEntity = c;
            e.detached = null;
            ed.endAdd(true);
            e.furnaceAttached();
        }
        return group.result();
    }

    /** 넣을 묶음(넣기를 시작한다 — 끝은 {@link Detached#endAdd}). */
    private org.domi.furnace.api.internal.ChunkInternals.NmsEntitySpec furnaceSpec(org.domi.furnace.api.world.World world) {
        Detached d = detached;
        java.util.List<Entity> riders = d.passengersCopy();
        java.util.List<org.domi.furnace.api.internal.ChunkInternals.NmsEntitySpec> ps = new java.util.ArrayList<>(riders.size());
        for (Entity p : riders) ps.add(p.furnaceSpec(world));
        furnaceFlushDetached();
        return new org.domi.furnace.api.internal.ChunkInternals.NmsEntitySpec(EntityType.getKey(d.type).toString(), d.beginAdd(world), ps);
    }

    /** 바닐라 지움 이유(이름·순서·두 판정이 1.21.1 과 같다). */
    public enum RemovalReason {
        KILLED(true, false), DISCARDED(true, false), UNLOADED_TO_CHUNK(false, true), UNLOADED_WITH_PLAYER(false, false), CHANGED_DIMENSION(false, false);

        private final boolean destroy, save;

        RemovalReason(boolean destroy, boolean save) {
            this.destroy = destroy;
            this.save = save;
        }

        public boolean shouldDestroy() { return destroy; }

        public boolean shouldSave() { return save; }
    }

    /** 아직 월드에 없는 엔티티의 상태. 바닐라 생성자처럼 자리 0,0,0·방향 0 에서 시작한다. 한 스레드가 만들고 넣는다(FAWE 동기 작업). */
    private static final class Detached implements org.domi.furnace.compat.nms.DetachedEntityHandle.Backing {
        final EntityType<?> type;
        final Level level;
        final java.util.List<org.domi.furnace.api.internal.ChunkInternals.EntityOp> ops = new java.util.ArrayList<>();
        double x, y, z;
        float yRot, xRot, yHeadRot;
        UUID uuid;
        boolean removed, onGround;
        /** 바닐라 생성자 뒤 바꾼 공유 플래그(불 0·투명 5·발광 6) — 게터가 바닐라와 같은 값을 주게 한다. */
        byte flags;
        final java.util.List<Entity> passengers = new java.util.ArrayList<>();
        Entity vehicle;
        /** 월드 밖 상태 손잡이(처음 {@code getBukkitEntity()} 때 만든다)와 그것을 감싼 Bukkit 엔티티. 잠금 안에서 만든다. */
        private org.domi.furnace.compat.nms.DetachedEntityHandle handle;
        private CraftEntity craft;
        /** 넣기가 끝난 뒤의 서버 엔티티(넣은 뒤 옛 핸들·속성 객체의 쓰기를 거기로 넘긴다). */
        private volatile org.domi.furnace.api.entity.Entity sealedTarget;

        /** 이 엔티티의 Bukkit 엔티티(처음이면 만든다). shim 을 그 getHandle() 로 삼는다. */
        synchronized CraftEntity craft(Entity shim) {
            if (craft == null) {
                handle = org.domi.furnace.compat.nms.DetachedEntityHandle.create(this);
                craft = org.domi.furnace.compat.paper.Compat.detachedEntity(handle);
                craft.adoptHandle(shim);
            }
            return craft;
        }

        /**
         * Paper {@code LivingEntity#addEffect}·{@code removeEffect}·{@code removeAllEffects} 의 EntityPotionEffectEvent: 월드 밖 엔티티도 부른 때 낸다(월드 검사 없음).
         * 서버 세션이 효과를 바꾸는 호출 안에서(그 스레드·세션 잠금 안에서) 부른다. -1 취소, 아니면 덮을지(1/0). 재생(넣을 때)은 이 결정을 이벤트 없이 쓴다.
         */
        private int potionDecision(org.domi.furnace.api.entity.MobEffect oldEffect, org.domi.furnace.api.entity.MobEffect newEffect,
                                   org.domi.furnace.api.event.entity.EntityPotionEffectEvent.Cause cause,
                                   org.domi.furnace.api.event.entity.EntityPotionEffectEvent.Action action, boolean override) {
            if (!(craft(shim) instanceof org.bukkit.entity.LivingEntity le)) return override ? 1 : 0;
            var ev = new org.bukkit.event.entity.EntityPotionEffectEvent(le,
                    oldEffect == null ? null : org.bukkit.craftbukkit.entity.CraftLivingEntity.toBukkit(oldEffect),
                    newEffect == null ? null : org.bukkit.craftbukkit.entity.CraftLivingEntity.toBukkit(newEffect),
                    org.bukkit.event.entity.EntityPotionEffectEvent.Cause.valueOf(cause.name()),
                    org.bukkit.event.entity.EntityPotionEffectEvent.Action.valueOf(action.name()), override);
            org.bukkit.Bukkit.getPluginManager().callEvent(ev);
            return ev.isCancelled() ? -1 : ev.isOverride() ? 1 : 0;
        }

        // ---- DetachedEntityHandle.Backing

        @Override public Object lock() { return this; }

        @Override
        public UUID uuid() {
            UUID u = uuid;
            return u != null ? u : session().entityUuid();
        }

        @Override public String kind() { return EntityType.getKey(type).toString(); }
        @Override public int entityId() { return entityId; }
        @Override public void recordApplied(org.domi.furnace.api.internal.ChunkInternals.EntityOp op) { ops.add(op); }

        @Override
        public org.domi.furnace.api.world.Location location() {
            return new org.domi.furnace.api.world.Location(level.getWorld().furnaceHandle().dimension(), x, y, z, yRot, xRot);
        }

        @Override
        public synchronized Object recordForResult(org.domi.furnace.api.internal.ChunkInternals.EntityOp op) {
            session();
            replay(op);   // 순서: 세션에 먼저(실패하면 기록하지 않는다)
            Object r = session.lastResult();
            ops.add(op);
            return r;
        }

        @Override
        public org.domi.furnace.api.entity.Entity target() {
            org.domi.furnace.api.entity.Entity p = pending;
            return p != null ? p : sealedTarget;
        }

        @Override public synchronized boolean adding() { return adding; }

        @Override public boolean removed() { return removed; }

        @Override public synchronized void markRemoved() { removed = true; }

        private final org.domi.furnace.compat.nms.DeferredEntityTasks tasks = new org.domi.furnace.compat.nms.DeferredEntityTasks();

        @Override public org.domi.furnace.compat.nms.DeferredEntityTasks deferredTasks() { return tasks; }

        @Override public void retireTasks() { onRemoved(true, true); }   // 핸들의 remove(= discard): 내리고 승객을 내보내고 스케줄러 retire

        /**
         * 지웠다고 표시한 뒤(Paper setRemoved): 지움 이유가 destroy 면 탄 탈것에서 내리고(stopRiding), 내리는 이유가 아니면(청크 언로드 제외) 승객을 모두 내린 뒤 스케줄러를 retire 한다.
         * 잠금 밖에서 부른다(retired 콜백은 플러그인 코드).
         */
        void onRemoved(boolean destroy, boolean ejectRiders) {
            if (destroy) linkDismount();
            if (ejectRiders) linkEject();
            tasks.retire();
        }

        /** 월드 밖 엔티티끼리의 탑승 연결을 바꿀 때(탈것·승객 두 엔티티의 목록을 함께 바꾸므로) 잡는 전역 잠금. 잠금 순서는 늘 (shim·세션 잠금 → LINKS)이고 이 잠금 안에서는 다른 잠금을 잡지 않는다(서버 탑승 거울은 세션 잠금 없이 돈다). */
        static final Object LINKS = new Object();

        /** 탈것·승객 목록은 LINKS 안에서만 읽는다(읽는 쪽은 사본을 쓴다). */
        Entity vehicleNow() { synchronized (LINKS) { return vehicle; } }

        java.util.List<Entity> passengersCopy() { synchronized (LINKS) { return new java.util.ArrayList<>(passengers); } }

        void replacePassengers(java.util.List<Entity> value) {
            synchronized (LINKS) {
                passengers.clear();
                passengers.addAll(value);
            }
        }

        @Override public boolean hasLinks() { synchronized (LINKS) { return vehicle != null || !passengers.isEmpty(); } }

        private static org.domi.furnace.api.entity.Entity apiOf(Entity e) {
            Detached d = e.detached;
            d.craft(e);
            synchronized (d) { return d.handle; }
        }

        @Override public Object bukkitEntity() { return craft(shim); }

        @Override
        public java.util.List<org.domi.furnace.api.entity.Entity> linkedPassengers() {
            java.util.List<Entity> ps = passengersCopy();
            java.util.List<org.domi.furnace.api.entity.Entity> out = new java.util.ArrayList<>(ps.size());
            for (Entity p : ps) if (p.detached != null) out.add(apiOf(p));
            return out;
        }

        @Override
        public org.domi.furnace.api.entity.Entity linkedVehicle() {
            Entity v = vehicleNow();
            return v == null || v.detached == null ? null : apiOf(v);
        }

        /** Paper startRiding(vehicle, true) 의 월드 밖 판: 같은 탈것이면 거짓, 탈것 사슬에 내가 있으면 거짓, 타 있으면 먼저 내리고 태운다(월드 밖은 valid 가 아니라 탑승 이벤트가 없다). */
        @Override
        public boolean linkRide(org.domi.furnace.compat.nms.DetachedEntityHandle.Backing vehicleBacking, boolean force) {
            Detached v = (Detached) vehicleBacking;
            // 세션은 LINKS 를 잡기 전에 연다 — 효과 처리기(PR 699 potionHook)는 shim·세션 잠금을 쥔 채 플러그인 코드를 부르고, 그 코드가 addPassenger 로 LINKS 를 기다릴 수 있다.
            // LINKS 안에서 shim·세션 잠금을 기다리면 그 순서가 뒤집혀 교착한다. 그래서 순서는 늘 (shim·세션 잠금 → LINKS) 이고 LINKS 안에서는 다른 잠금을 잡지 않는다.
            org.domi.furnace.api.internal.ChunkInternals.DetachedEntityData mine, theirs;
            synchronized (this) { mine = session(); }
            synchronized (v) { theirs = v.session(); }
            synchronized (LINKS) {
                if (v.shim == vehicle) return false;
                for (Entity e = v.shim; e.detached != null && e.detached.vehicle != null; e = e.detached.vehicle) if (e.detached.vehicle == shim) return false;
                // 규칙 판정(force 가 아니면 canRide·canAddPassenger — 보트 2명·수레 1명·다시 타기 기다림)은 서버: 두 샌드박스에 같은 연결을 거울처럼 둔다
                if (!mine.ride(theirs, force)) return false;
                if (vehicle != null && vehicle.detached != null) vehicle.detached.passengers.remove(shim);
                vehicle = v.shim;
                v.passengers.add(shim);
                return true;
            }
        }

        @Override
        public boolean linkDismount() {
            synchronized (LINKS) {
                if (vehicle == null) return false;
                if (vehicle.detached != null) vehicle.detached.passengers.remove(shim);
                vehicle = null;
                var mine = sessionIfOpen();
                if (mine != null) mine.dismount();   // 샌드박스의 거울(다시 타기 기다림 60 도 거기서 센다)
                return true;
            }
        }

        @Override
        public boolean linkEject() {
            synchronized (LINKS) {
                if (passengers.isEmpty()) return false;
                var mine = sessionIfOpen();
                if (mine != null) mine.eject();
                for (int i = passengers.size() - 1; i >= 0; i--) {   // 바닐라 ejectPassengers: 뒤에서부터
                    Entity p = passengers.get(i);
                    if (p.detached != null) p.detached.vehicle = null;
                }
                passengers.clear();
                return true;
            }
        }

        /** 스폰 이벤트 전 서버가 넣을 엔티티를 알릴 때: 그 엔티티를 이미 만든 Bukkit 엔티티에 묶고(UUID 예약) 쓰기를 넘기기 시작한다. */
        private void bind(org.domi.furnace.api.entity.Entity fresh) {
            pending = fresh;
            CraftEntity c;
            synchronized (this) {
                c = craft;
            }
            if (c != null) {
                Object prev = org.domi.furnace.compat.paper.Compat.bindEntity(c, fresh);
                synchronized (this) {
                    boundPrevious = prev;
                    boundUuid = fresh.uniqueId();
                }
            }
        }

        /** 넣기 전에 부른 이식 줄 설정자(부른 차례). 넣을 엔티티가 목록에 든 뒤 스폰 이벤트 전에 재생한다(Peers.entity 가 pending 을 본다). 넣기가 실패해도 남겨 다음 넣기에 다시 쓴다. */
        final java.util.List<Runnable> deferred = new java.util.ArrayList<>();

        /** 묶기 전 UUID 표 칸(넣기가 실패하면 되돌린다)과 그 UUID. */
        private Object boundPrevious;
        private UUID boundUuid;

        /** {@link #getEntityData()} 를 부른 뒤의 칸(엔티티 데이터 설계 3.2). 서버가 빈 레벨에서 ops 를 재생해 채운다 — 조작이 붙을 때마다 다시 채운다. */
        net.minecraft.network.syncher.SynchedEntityData data;
        /** data 를 채우는 서버 재생 상태 — 조작이 붙으면 그 조작만 재생한다(처음부터 다시 재생하지 않는다). */
        volatile org.domi.furnace.api.internal.ChunkInternals.DetachedEntityData session;

        /** 바닐라 생성자가 받은 엔티티 번호(서버 전역 발급기에서 만들 때 잡는다). 넣은 뒤에도 같은 번호다. */
        volatile int entityId;

        /** 이 월드 밖 엔티티의 shim(효과 이벤트의 Bukkit 엔티티를 {@link #craft} 로 얻는다). */
        private final Entity shim;

        /** 레벨 없이 만든 엔티티의 번호(서버 번호와 겹치지 않게 음수). */
        private static final java.util.concurrent.atomic.AtomicInteger NO_LEVEL_IDS = new java.util.concurrent.atomic.AtomicInteger();

        Detached(EntityType<?> type, Level level, Entity shim) {
            this.type = type;
            this.level = level;
            this.shim = shim;
            // 바닐라 Entity 생성자: 번호(Entity.ENTITY_COUNTER)를 만들 때 받는다 — 같은 순서로 서버 발급기에서 받아 넣을 때 EntityId 로 같은 번호를 쓴다
            if (level == null) {
                // 레벨 없이 만든 엔티티(플러그인이 필드·메타데이터 모양만 알아보려고 new Marker(type, null) 처럼 만든다): 서버 번호를 쓰지 않는다(월드에 넣을 수도 없다)
                this.entityId = NO_LEVEL_IDS.decrementAndGet();
                return;
            }
            var world = ((net.minecraft.server.level.ServerLevel) level).getWorld().furnaceHandle();
            this.entityId = org.domi.furnace.compat.nms.NmsChunks.bridge().reserveEntityId(world, EntityType.getKey(type).toString());
            ops.add(new org.domi.furnace.api.internal.ChunkInternals.EntityOp.EntityId(entityId));
        }

        /**
         * 조작 하나를 기록한다. 재생 상태가 있으면(칸을 꺼내 줬거나 선택기를 봤으면) 그 조작을 서버에서 재생하고, 칸을 꺼내 줬으면 그 자리에서 다시 채운다
         * (setter·load 의 칸 효과가 바닐라처럼 바로 보이게).
         */
        synchronized void add(org.domi.furnace.api.internal.ChunkInternals.EntityOp op) {
            ops.add(op);
            replay(op);
        }

        /** 길찾기 쓰기 하나: 샌드박스가 받아들인 것만 기록한다. */
        synchronized Object navigate(org.domi.furnace.api.internal.ChunkInternals.NavEdit edit) {
            var op = new org.domi.furnace.api.internal.ChunkInternals.EntityEdit.OnNav(edit);
            session().apply(op);
            ops.add(op);
            return null;
        }

        /** 월드의 엔티티와 같은 조작 하나를 월드 밖에서: 읽기는 샌드박스 엔티티에서 읽고, 쓰기는 샌드박스에 하고 기록해 넣을 때 다시 한다. */
        synchronized <E extends org.domi.furnace.api.internal.ChunkInternals.EntityEdit & org.domi.furnace.api.internal.ChunkInternals.EntityOp> Object edit(
                String what, E op, boolean reading) {
            if (adding) throw notInWorld(what);
            try {
                return reading ? session().readEdit(op) : recordForResult(op);
            } catch (IllegalArgumentException refused) {
                throw new UnsupportedNmsCall(what, String.valueOf(refused.getMessage()));
            }
        }

        synchronized Object readNavigation(org.domi.furnace.api.internal.ChunkInternals.NavEdit read) { return session().navigation(read); }

        /** moveTo 뒤의 거울 자리(바닐라 {@code setYRot}·{@code setXRot}: 각도를 자르지 않고, 유한하지 않으면 그대로 둔다). */
        void at(double x, double y, double z, float yRot, float xRot) {
            this.x = x;
            this.y = y;
            this.z = z;
            if (Float.isFinite(yRot)) this.yRot = this.yHeadRot = yRot;   // Paper: 끝에 setYHeadRot(yRot)
            if (Float.isFinite(xRot)) this.xRot = xRot;
        }

        /** 번호를 바꾼다: 맨 앞 묶음의 EntityId 기록도 바꿔 넣을 때 같은 번호로 만든다(레벨 없이 만든 엔티티는 기록이 없다 — 월드에 못 넣는다). */
        synchronized void renumber(int id) {
            entityId = id;
            for (int i = 0; i < ops.size(); i++) {
                if (ops.get(i) instanceof org.domi.furnace.api.internal.ChunkInternals.EntityOp.EntityId) {
                    ops.set(i, new org.domi.furnace.api.internal.ChunkInternals.EntityOp.EntityId(id));
                    return;
                }
            }
        }

        private void replay(org.domi.furnace.api.internal.ChunkInternals.EntityOp op) {
            if (data != null) org.domi.furnace.compat.nms.NmsEntityData.refresh(data, kind(), session, op);
            else if (session != null) session.apply(op);
        }

        /** 이미 열린 샌드박스 세션(없으면 null — 탑승 연결을 만들면 둘 다 열리므로 없으면 연결도 없었다). */
        private org.domi.furnace.api.internal.ChunkInternals.DetachedEntityData sessionIfOpen() { return session; }

        /** 서버 재생 상태(처음이면 연다). 잠금 안에서. */
        @Override
        public org.domi.furnace.api.internal.ChunkInternals.DetachedEntityData session() {
            if (session == null) {
                // 생성자 난수 선택(좀비 주민 직업 등)을 미리 본 칸과 넣은 엔티티가 같게: 엔티티 난수 씨앗을 정해 맨 앞에 둔다(바닐라 RandomSource.create() 처럼 씨앗 없는 난수)
                // (맨 앞 묶음은 EntityId 하나 — 그 앞에 둔다)
                if (ops.stream().limit(2).noneMatch(o -> o instanceof org.domi.furnace.api.internal.ChunkInternals.EntityOp.EntityRandom)) {
                    ops.add(0, new org.domi.furnace.api.internal.ChunkInternals.EntityOp.EntityRandom(java.util.concurrent.ThreadLocalRandom.current().nextLong()));
                }
                session = org.domi.furnace.compat.nms.NmsEntityData.open(kind(), ops);
                session.potionHook(this::potionDecision);
            }
            return session;
        }

        // ---- 몹 목표(M3): 선택기는 재생 상태의 샌드박스 몹을 본다. 넣는 동안(adding) 다른 스레드의 조작은 거절하고, 스폰 이벤트 전 넣을 엔티티가 정해지면(pending) 그쪽으로.

        /** 넣는 중(주인 스레드가 ops 를 가져간 뒤 결과까지). 잠금 안에서 바꾼다. */
        boolean adding;
        /** 넣는 중 재생을 마친 넣을 엔티티(스폰 이벤트 전에 서버가 알린다). */
        volatile org.domi.furnace.api.entity.Entity pending;
        volatile org.domi.furnace.api.world.World addWorld;
        /** 넣기 결과를 알려 줄 목표 재료. */
        final java.util.List<org.domi.furnace.compat.nms.NmsGoals.Backing> goalBackings = new java.util.ArrayList<>();
        private GoalBox goals;

        synchronized GoalBox goals() {
            if (goals == null) goals = new GoalBox();
            return goals;
        }

        /** 월드의 엔티티가 이 월드 밖 엔티티에 타기로 했다(넣은 직후 태운다). 넣기 결과가 나오면 비운다. */
        private final java.util.List<Object[]> pendingRiders = new java.util.ArrayList<>();

        synchronized void addPendingRider(Entity rider, boolean force) { pendingRiders.add(new Object[] {rider, force}); }

        /** 넣기 시작: 기록을 가져가고 넣을 엔티티를 받을 훅을 붙인다. */
        synchronized java.util.List<org.domi.furnace.api.internal.ChunkInternals.EntityOp> beginAdd(org.domi.furnace.api.world.World world) {
            adding = true;
            addWorld = world;
            var out = new java.util.ArrayList<>(ops);
            var overrides = org.domi.furnace.compat.nms.NmsEntityOverrides.of(shim);   // 플러그인 하위 클래스의 재정의(T-237)
            if (overrides != null) out.add(new org.domi.furnace.api.internal.ChunkInternals.EntityOp.Overrides(overrides));
            out.add(new org.domi.furnace.api.internal.ChunkInternals.EntityOp.AddHook(this::bind));
            if (!deferred.isEmpty()) {   // 넣기 전에 부른 이식 줄 설정자: 목록에 든 뒤(핸들로 찾을 수 있을 때)·스폰 이벤트 전에 재생
                var replay = java.util.List.copyOf(deferred);
                out.add(new org.domi.furnace.api.internal.ChunkInternals.EntityOp.AfterInsert(h -> { for (Runnable r : replay) r.run(); }));
            }
            if (!pendingRiders.isEmpty()) {   // 넣은 직후·스폰 이벤트 전에 승객을 태운다(탈것은 이미 레벨 목록에 있다)
                var riders = java.util.List.copyOf(pendingRiders);
                out.add(new org.domi.furnace.api.internal.ChunkInternals.EntityOp.AfterInsert(h -> {
                    for (Object[] r : riders) {
                        ((Entity) r[0]).furnaceEdit("Entity#startRiding", new org.domi.furnace.api.internal.ChunkInternals.EntityEdit.StartRiding(h, (Boolean) r[1]));
                    }
                }));
            }
            return java.util.List.copyOf(out);
        }

        /** 넣은 엔티티의 Bukkit 엔티티: 넣기 전에 만든 것이 있으면 그것(예약), 없으면 보통 길. */
        synchronized CraftEntity addedCraft(org.domi.furnace.api.entity.Entity fresh) {
            if (craft != null) return craft;
            return (CraftEntity) org.domi.furnace.compat.paper.Compat.entity(fresh);
        }

        /** 넣기 끝: 목표 재료의 경로를 정리한다(실패면 샌드박스로). */
        void endAdd(boolean added) {
            CraftEntity revert = null;
            org.domi.furnace.api.entity.Entity was;
            synchronized (this) {
                for (var b : goalBackings) org.domi.furnace.compat.nms.NmsGoals.addFinished(b, added);
                if (added) goalBackings.clear();
                was = pending;
                if (added) sealedTarget = was;
                else if (craft != null) {
                    revert = craft;
                    // 확인과 되돌림을 한 잠금 안에서: 취소·UUID 겹침으로 넣지 못했으면 UUID 표를 묶기 전으로
                    if (boundUuid != null) org.domi.furnace.compat.paper.Compat.unbindEntity(craft, boundUuid, boundPrevious);
                }
                boundUuid = null;
                boundPrevious = null;
                pendingRiders.clear();
                pending = null;
                adding = false;
            }
            // 넣지 못했으면(취소·실패) Paper 처럼 월드 밖 그대로 — Bukkit 엔티티가 다시 월드 밖 핸들을 가리킨다
            if (revert != null && was != null) revert.furnaceHandle(handle);
            if (added && was != null) tasks.forwardTo(was);   // 쌓아 둔 스케줄러 예약은 넣은 엔티티로(잠금 밖에서)
        }

        final class GoalBox implements org.domi.furnace.compat.nms.NmsGoals.Sandbox {
            @Override
            public <T> T locked(String what, java.util.function.Function<org.domi.furnace.api.internal.ChunkInternals.MobGoals, T> task) {
                synchronized (Detached.this) {
                    if (adding) {
                        if (pending != null) throw new org.domi.furnace.compat.nms.NmsGoals.Moved();
                        throw new org.domi.furnace.compat.nms.UnsupportedNmsCall(what, "the mob is being added to a world on another thread - call it after the add");
                    }
                    var g = session().mobGoals();
                    if (g == null) throw new org.domi.furnace.compat.nms.UnsupportedNmsCall(what, "entity " + kind() + " is not a mob on the server");
                    return task.apply(g);
                }
            }

            @Override
            public void record(org.domi.furnace.api.internal.ChunkInternals.EntityOp op) {
                if (!Thread.holdsLock(Detached.this)) throw new IllegalStateException("goal edit outside the lock");
                session();
                Detached.this.replay(op);   // 순서: 샌드박스에 먼저(실패하면 기록하지 않는다)
                ops.add(op);
            }

            @Override
            public Object ref(Object ref) { return session().goalRef(ref); }

            @Override
            public void track(org.domi.furnace.compat.nms.NmsGoals.Backing b) { goalBackings.add(b); }
        }
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        return detached == null && o instanceof Entity e && e.detached == null && e.getUUID().equals(getUUID());
    }

    @Override
    public int hashCode() { return detached != null ? System.identityHashCode(this) : getUUID().hashCode(); }

    @Override
    public String toString() {
        Detached d = detached;
        if (d != null) {
            return String.format(java.util.Locale.ROOT, "%s['%s'/%s, l='%s', x=%.2f, y=%.2f, z=%.2f]", getClass().getSimpleName(), EntityType.getKey(d.type),
                    d.uuid, d.level, d.x, d.y, d.z);
        }
        var l = f().location();
        return String.format(java.util.Locale.ROOT, "%s['%s'/%s, l='%s', x=%.2f, y=%.2f, z=%.2f]", getClass().getSimpleName(), getBukkitEntity().getName(), getUUID(), l.world(), getX(), getY(), getZ());
    }

    /** Paper: 사망 이벤트의 전리품 한 줄(원래 아이템·Bukkit 보기·떨구는 법). 플러그인이 다른 종류로 바꾸면 원래 떨구는 법을 쓰지 않는다. */
    public record DefaultDrop(net.minecraft.world.item.Item item, org.bukkit.inventory.ItemStack stack,
                              java.util.function.Consumer<net.minecraft.world.item.ItemStack> dropConsumer) {
        public DefaultDrop(net.minecraft.world.item.ItemStack stack, java.util.function.Consumer<net.minecraft.world.item.ItemStack> dropConsumer) {
            this(stack.getItem(), org.bukkit.craftbukkit.inventory.CraftItemStack.asCraftMirror(stack), dropConsumer);
        }

        public void runConsumer(java.util.function.Consumer<org.bukkit.inventory.ItemStack> fallback) {
            if (dropConsumer == null || org.bukkit.craftbukkit.inventory.CraftItemType.bukkitToMinecraft(stack.getType()) != item) {
                fallback.accept(stack);
            } else {
                dropConsumer.accept(org.bukkit.craftbukkit.inventory.CraftItemStack.asNMSCopy(stack));
            }
        }
    }
}
