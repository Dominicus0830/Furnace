// 바닐라 Entity 의 서버 쪽 바탕: 위치·속도·회전·몸통 상자, move(블록 충돌·디딤 블록·낙하·칸 안 블록 동작·속도 계수),
// baseTick(유체 높이와 흐름에 밀리기·눈 높이 유체·불·용암·세계 밑), 엔티티 데이터(0..7), 저장 공통 부분.
// 엔티티는 자기 청크를 가진 region 의 레벨(ChunkLevel)에 들어 있고 그 region 스레드만 만진다.
package org.domi.furnace.server.entity;

import org.domi.furnace.server.i18n.Lang;
import java.util.UUID;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.BlockSounds;
import org.domi.furnace.server.block.BlockBehaviors;
import org.domi.furnace.server.block.BlockInfo;
import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.block.Dir;
import org.domi.furnace.server.block.FluidTicker;
import org.domi.furnace.server.block.Fluids;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.RandomSeeds;
import org.domi.furnace.server.block.RandomSource;
import org.domi.furnace.server.block.Colliders;
import org.domi.furnace.server.block.Shape;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.io.nbt.NbtList;
import org.domi.furnace.server.net.protocol.play.SetEntityData;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.entity.Entity")
public abstract non-sealed class Entity implements Rider {

    /** 엔티티 데이터 번호(Entity.DATA_*): 0 공유 플래그, 1 공기, 2 이름, 3 이름 보임, 4 조용함, 5 중력 없음, 6 자세, 7 얼음 틱. */
    public static final int DATA_SHARED_FLAGS = EntityDataIds.Entity_DATA_SHARED_FLAGS_ID, DATA_AIR_SUPPLY = EntityDataIds.Entity_DATA_AIR_SUPPLY_ID, DATA_CUSTOM_NAME = EntityDataIds.Entity_DATA_CUSTOM_NAME, DATA_CUSTOM_NAME_VISIBLE = EntityDataIds.Entity_DATA_CUSTOM_NAME_VISIBLE, DATA_SILENT = EntityDataIds.Entity_DATA_SILENT,
            DATA_NO_GRAVITY = EntityDataIds.Entity_DATA_NO_GRAVITY, DATA_POSE = EntityDataIds.Entity_DATA_POSE, DATA_TICKS_FROZEN = EntityDataIds.Entity_DATA_TICKS_FROZEN;
    private static final int FLAG_ONFIRE = 0;
    private static final int FIRE_IMMUNE_TICKS = 0;   // getFireImmuneTicks

    /** 제거 이유(Entity.RemovalReason): 저장 안 함(죽음·버림)·저장(내려감)·차원 이동. */
    public enum RemovalReason {
        KILLED(true, false), DISCARDED(true, false), UNLOADED_TO_CHUNK(false, true), UNLOADED_WITH_PLAYER(false, false), CHANGED_DIMENSION(false, false);

        final boolean destroy, save;

        RemovalReason(boolean destroy, boolean save) { this.destroy = destroy; this.save = save; }

        public boolean shouldDestroy() { return destroy; }

        public boolean shouldSave() { return save; }
    }

    /** 엔티티가 받는 피해의 종류(바닐라 DamageSource 중 엔티티 동작이 보는 성질만). */
    public record Damage(String type, boolean fire, boolean explosion, boolean bypassesInvulnerability, ItemStack weapon, boolean creativeSource) {
        public Damage(String type, boolean fire, boolean explosion, boolean bypassesInvulnerability) {
            this(type, fire, explosion, bypassesInvulnerability, null, false);
        }

        public Damage(String type, boolean fire, boolean explosion, boolean bypassesInvulnerability, ItemStack weapon) {
            this(type, fire, explosion, bypassesInvulnerability, weapon, false);
        }

        /** DamageSource.getWeaponItem: 직접 때린 쪽의 주 손 무기(관통 등 방어력 보정이 본다). */
        public Damage withWeapon(ItemStack w) { return new Damage(type, fire, explosion, bypassesInvulnerability, w, creativeSource); }

        /**
         * DamageSource.isCreativePlayer(brk.h): **원인 엔티티**(brk.d() = getEntity — 화살이면 쏜 주인)가 abilities.instabuild 인 플레이어다.
         * 그래서 창조 모드 플레이어가 쏜 화살·삼지창·투척물도 Entity.isInvulnerableTo 의 Invulnerable 항을 뚫는다.
         */
        public Damage withCreativeSource(boolean creative) { return creative == creativeSource ? this : new Damage(type, fire, explosion, bypassesInvulnerability, weapon, creative); }

        /** 플레이어가 직접 때리는 player_attack(바닐라 playerAttack(player)). */
        public static Damage playerAttack(Player p) {
            return new Damage("player_attack", false, false, false).withCreativeSource(p != null && p.vitals().instabuild());
        }

        public static final Damage IN_FIRE = new Damage("in_fire", true, false, false);
        public static final Damage ON_FIRE = new Damage("on_fire", true, false, false);
        public static final Damage LAVA = new Damage("lava", true, false, false);
        public static final Damage HOT_FLOOR = new Damage("hot_floor", true, false, false);
        public static final Damage CRAMMING = new Damage("cramming", false, false, false);
        public static final Damage CACTUS = new Damage("cactus", false, false, false);
        public static final Damage WITHER = new Damage("wither", false, false, false);
        public static final Damage FALL = new Damage("fall", false, false, false);
        public static final Damage STALAGMITE = new Damage("stalagmite", false, false, false);
        public static final Damage SWEET_BERRY_BUSH = new Damage("sweet_berry_bush", false, false, false);
        public static final Damage EXPLOSION = new Damage("explosion", false, true, false);
        public static final Damage OUT_OF_WORLD = new Damage("out_of_world", false, false, true);
        public static final Damage GENERIC = new Damage("generic", false, false, false);
        public static final Damage GENERIC_KILL = new Damage("generic_kill", false, false, true);

        /** 피해 유형 하나에서(성질은 damage_type 태그). */
        public static Damage of(org.domi.furnace.server.entity.damage.DamageType t) {
            return new Damage(t.path(), t.isFire(), t.isExplosion(), t.bypassesInvulnerability());
        }
    }

    protected final EntityType type;
    private final int id;
    /** 플러그인 쪽 감싸개(호환 계층의 Bukkit 엔티티). 엔티티와 수명을 같이 한다 — 서버는 내용을 보지 않는다. */
    private volatile Object pluginView;

    public void retainPluginView(Object view) {
        if (pluginView != view) pluginView = view;
    }

    /** 붙들고 있는 플러그인 쪽 감싸개(없으면 null). */
    public Object pluginView() { return pluginView; }

    protected UUID uuid;
    protected ChunkLevel level;
    protected final RandomSource random;
    protected final SynchedData entityData = new SynchedData(this::onSyncedDataUpdated);

    private double x, y, z;
    private int blockX, blockY, blockZ;
    private long sectionKey;
    public double xo, yo, zo, xOld, yOld, zOld;
    private double vx, vy, vz;
    private float yRot, xRot;
    public float yRotO, xRotO;
    private AABB bb;
    private boolean onGround;
    public boolean horizontalCollision, verticalCollision, verticalCollisionBelow, minorHorizontalCollision;
    /** hurtMarked: 다음 sendChanges 에서 속도를 바로 보낸다. hasImpulse: 이번 갱신 주기를 앞당긴다. */
    public boolean hurtMarked, hasImpulse;
    public boolean noPhysics;
    private double stuckX, stuckY, stuckZ;
    public double fallDistance;
    /** Entity.customData(1.21.5): 아이템의 custom_data 컴포넌트가 옮겨 온 값. NBT "data". */
    public NbtCompound customData;
    protected boolean wasTouchingWater, wasEyeInWater, firstTick = true;
    private double waterHeight, lavaHeight;
    private boolean eyeInWater, eyeInLava;
    private int remainingFireTicks = -FIRE_IMMUNE_TICKS;
    public int tickCount;
    private boolean isInPowderSnow, wasInPowderSnow;
    // 엔티티 활성 범위(EntityActivation, Spigot·Paper EAR). 설정이 꺼져 있으면 읽지도 쓰지도 않는다.
    final byte activationType = EntityActivation.typeOf(this);
    /** 엔티티 활성 범위: 설정과 상관없이 늘 도는 종류인가(생성 때 한 번 — 매 틱 instanceof 열네 번을 피한다). */
    final boolean alwaysActiveKind = EntityActivation.alwaysActiveKind(this);
    long activatedTick = Integer.MIN_VALUE, activatedImmunityTick = Integer.MIN_VALUE;
    /** 플러그인이 활성 범위에서 뺀 엔티티(API Entity#setAlwaysTickActive, 저장 안 함). 주인 region 스레드만 쓴다. */
    public boolean pluginAlwaysActive;
    /** 플러그인이 정한 추적 거리(블록, -1 = 종류·설정 기본, 0 = 추적 안 함)와 갱신 간격(틱, 0 = 종류 기본). 저장 안 함, 주인 region 스레드만 쓴다. */
    public int pluginTrackingRange = -1;
    public int pluginTrackingInterval;
    /** Paper Cap Entity Collisions(T-122): 밀었거나 밀린 횟수. 상한이 꺼져 있으면(-1, 바닐라) 읽지도 쓰지도 않는다. 저장하지 않는다. */
    public int numCollisions;
    /** 비활성인데 20틱 면역 검사로 이번 틱만 돈다 — 제 속도로 움직이는 이동(move SELF)은 건너뛴다(Paper). */
    boolean isTemporarilyActive;
    private boolean invulnerable;
    private RemovalReason removalReason;
    /** Paper pluginRemoved: 플러그인이 Entity#remove 로 지웠다. */
    public boolean pluginRemoved;
    /** mainSupportingBlockPos 와 onGroundNoBlocks(바닐라 checkSupportingBlock). */
    private Pos supportingBlock;
    private boolean onGroundNoBlocks;
    private int inBlockState = -1;
    /** 추적기(region 이 레벨에 넣을 때 만든다). */
    public EntityTracker tracker;
    /** 디버그 구독자에게 마지막으로 보낸 값(구독이 없으면 null). */
    public org.domi.furnace.server.debug.DebugCache debugCache;
    /** EntityStore 틱 목록 안 순번(넣을 때 매긴다 — 작을수록 앞). 같은 저장소 안에서만 뜻이 있다. */
    long storeSeq;
    /** 저장소의 구역 목록에 실제로 들어 있는 구역 키(EntityStore 만 쓴다). */
    long storedSection;
    /** 이 엔티티를 가진 EntityStore(없으면 null) — contains 를 해시 없이(EntityStore.holds). */
    EntityStore store;
    /** 저장소 구역 목록과 그 안의 자리(EntityStore.Section 이 쓴다). 어느 구역에도 없으면 null. */
    EntityStore.Section section;
    int sectionSlot;
    // 탑승(바닐라 Entity.vehicle/passengers/boardingCooldown). 승객이 없으면 공유 빈 목록이라 틱 비용이 없다.
    private Rider vehicle;
    private java.util.List<Rider> passengers = java.util.List.of();
    private int boardingCooldown;

    private static final ThreadLocal<Long> RANDOM_SEED = new ThreadLocal<>();

    /**
     * 엔티티 난수를 그 씨앗으로 만든 엔티티(바닐라 생성자의 난수 선택 — 좀비 주민 직업·UUID 등 — 이 씨앗에 달린다). NMS 로 만든 엔티티의 칸을 빈 레벨에서
     * 미리 볼 때와 월드에 넣을 때 같은 씨앗을 써서 두 엔티티가 같은 생성자 선택을 하게 한다(바닐라는 둘이 같은 객체다). make 가 처음 만드는 엔티티에만 쓴다.
     */
    public static <E extends Entity> E withRandomSeed(long seed, java.util.function.Supplier<E> make) {
        RANDOM_SEED.set(seed);
        try {
            return make.get();
        } finally {
            RANDOM_SEED.remove();
        }
    }

    protected Entity(EntityType type, ChunkLevel level, int id) {
        this.type = type;
        this.level = level;
        this.id = id;
        Long seed = RANDOM_SEED.get();
        RANDOM_SEED.remove();   // 이 엔티티에만(생성자 안에서 만드는 다른 엔티티는 평소대로)
        // 주인 열쇠 = 엔티티 id. UUID 도 이 난수에서 나온다. NMS 로 만든 엔티티는 씨앗을 받는다(withRandomSeed)
        this.random = seed != null ? new org.domi.furnace.server.block.LegacyRandomSource(seed) : RandomSource.createFor(id, RandomSeeds.Purpose.ENTITY);
        this.uuid = randomUuid(random);
        entityData.define(DATA_SHARED_FLAGS, SetEntityData.SERIALIZER_BYTE, (byte) 0);
        entityData.define(DATA_AIR_SUPPLY, SetEntityData.SERIALIZER_INT, getMaxAirSupply());   // 바닐라 define(DATA_AIR_SUPPLY_ID, getMaxAirSupply()) — 아홀로틀 6000·돌고래 4800
        entityData.define(DATA_CUSTOM_NAME, SetEntityData.SERIALIZER_OPTIONAL_COMPONENT, null);   // Optional<Component>, null = 없음
        entityData.define(DATA_CUSTOM_NAME_VISIBLE, SetEntityData.SERIALIZER_BOOLEAN, false);
        entityData.define(DATA_SILENT, SetEntityData.SERIALIZER_BOOLEAN, false);
        entityData.define(DATA_NO_GRAVITY, SetEntityData.SERIALIZER_BOOLEAN, false);
        entityData.define(DATA_POSE, SetEntityData.SERIALIZER_POSE, 0);
        entityData.define(DATA_TICKS_FROZEN, SetEntityData.SERIALIZER_INT, 0);
        defineSynchedData();
        this.dimW = type.width();
        this.dimH = type.height();
        this.dimEye = type.eyeHeight();
        this.bb = makeBb(0, 0, 0);
        setPos(0, 0, 0);
    }

    /** Mth.createInsecureUUID(random). */
    static UUID randomUuid(RandomSource r) {
        long msb = r.nextLong() & -61441L | 16384L;
        long lsb = r.nextLong() & 4611686018427387903L | Long.MIN_VALUE;
        return new UUID(msb, lsb);
    }

    protected void defineSynchedData() {}

    /**
     * 바닐라 onSyncedDataUpdated(accessor): 칸 값이 바뀔 때마다 {@link SynchedData#set} 이 부른다(서버·플러그인 쓰기 같은 길).
     * 바닐라 재정의 33개 중 서버에서 보이는 것만 옮겼다. 클라이언트 쪽만 하는 것(isClientSide 갈래, 애니메이션 상태, 디스플레이 그리기 상태)은 두지 않는다.
     */
    protected void onSyncedDataUpdated(int index) {
        if (index == DATA_POSE) refreshDimensions();
    }

    /**
     * 바닐라 Entity.load 의 회전 읽기 직후 setYHeadRot(yRot)·setYBodyRot(yRot) 자리(readAdditionalSaveData 전).
     * 살아 있는 엔티티만 머리·몸 방향이 있다. 저장 읽기 중 크기 칸 훅(Slime)이 머리 방향을 쓰므로 이 차례여야 한다.
     */
    protected void syncLoadedRotation() {}

    /** 바닐라 refreshDimensions 자리. 기본은 아무것도 안 한다(크기가 상태에 따라 바뀌는 종류만 재정의). */
    protected void refreshDimensions() {}

    // ------------------------------------------------------------------ 기본

    public EntityType type() { return type; }

    public int id() { return id; }

    public UUID uuid() { return uuid; }

    /** setUUID(/data 가 load 뒤 원래 UUID 를 되돌릴 때). */
    public void setUuid(UUID id) { this.uuid = id; }

    public ChunkLevel level() { return level; }

    public void setLevel(ChunkLevel level) { this.level = level; }

    public SynchedData entityData() { return entityData; }

    public RandomSource random() { return random; }

    public double x() { return x; }

    public double y() { return y; }

    public double z() { return z; }

    public int blockX() { return blockX; }

    public int blockY() { return blockY; }

    public int blockZ() { return blockZ; }

    public Pos blockPosition() { return new Pos(blockX, blockY, blockZ); }

    public int chunkX() { return blockX >> 4; }

    public int chunkZ() { return blockZ >> 4; }

    /** SectionPos.asLong(블록 위치 >> 4). */
    public long sectionKey() { return sectionKey; }

    public static long sectionKey(int sx, int sy, int sz) {
        return ((long) sx & 4194303L) << 42 | ((long) sy & 1048575L) | ((long) sz & 4194303L) << 20;
    }

    public double vx() { return vx; }

    public double vy() { return vy; }

    public double vz() { return vz; }

    public void setDeltaMovement(double vx, double vy, double vz) {
        this.vx = vx;
        this.vy = vy;
        this.vz = vz;
    }

    public void addDeltaMovement(double dx, double dy, double dz) { setDeltaMovement(vx + dx, vy + dy, vz + dz); }

    public float yRot() { return yRot; }

    public float xRot() { return xRot; }

    public void setYRot(float v) { if (Float.isFinite(v)) yRot = v; }

    public void setXRot(float v) { if (Float.isFinite(v)) xRot = Math.clamp(v % 360.0F, -90.0F, 90.0F); }

    /** 머리 방향(살아 있는 것만 따로 — 나머지는 0). */
    public float yHeadRot() { return 0.0F; }

    /** Entity.setYHeadRot: 머리가 따로 도는 것만 쓴다. */
    public void setYHeadRot(float v) {}

    public final AABB boundingBox() { return bb; }

    /** 경계 상자를 바꾸는 유일한 길 — 구역이 나란히 든 상자도 같이 고친다. */
    private void boundingBox(AABB b) {
        bb = b;
        if (section != null) section.box(sectionSlot, b);
    }

    /** 바닐라 {@code setBoundingBox}: 경계 상자만 바꾼다(다음 자리 옮김이 다시 만든다). */
    public void setBoundingBox(AABB box) { bb = java.util.Objects.requireNonNull(box); }

    public boolean onGround() { return onGround; }

    public void setOnGround(boolean v) {
        onGround = v;
        checkSupportingBlock(v, null);
    }

    protected float dimW, dimH, dimEye;

    /** 지금 위치로 경계 상자를 다시 만든다(상자 모양이 상태에 따라 바뀌는 몹용). */
    protected final void refreshBoundingBox() { boundingBox(makeBb(x, y, z)); }

    /** Paper {@code Entity#setPosRaw(x, y, z, force)}: 자리를 바꾸고, 자리가 달라졌거나 force 면 충돌 상자도 다시 잰다(걸린 엔티티는 빼고). */
    public final void setPosRaw(double nx, double ny, double nz, boolean force) {
        boolean moved = x != nx || y != ny || z != nz;
        setPosRaw(nx, ny, nz);
        if ((moved || force) && !(this instanceof HangingEntity)) refreshBoundingBox();
    }

    /** Paper {@code Entity.lastDamageCancelled}: 마지막 피해 이벤트가 취소됐나. 폭발이 피해를 주기 전에 지우고 준 뒤에 봐서, 취소됐으면 밀지 않는다. */
    public boolean lastDamageCancelled;

    protected AABB makeBb(double px, double py, double pz) {
        double hw = dimW / 2.0F;
        return new AABB(px - hw, py, pz - hw, px + hw, py + dimH, pz + hw);
    }

    /**
     * 바닐라 refreshDimensions: 몸 크기를 바꾸고(아기 등) 지금 위치 기준으로 상자를 다시 만든 뒤(reapplyPosition), 첫 틱 뒤·물리 있음·새 몸 4 이하이고
     * 너비나 높이가 커졌으면 빈 곳으로 자리를 민다(fudgePositionAfterSizeChange — 플레이어는 이 클래스가 아니라 빠진다). 크기를 다시 재는 자리에서만 부른다.
     */
    protected void setDimensions(float w, float h, float eye) {
        float ow = dimW, oh = dimH;
        dimW = w;
        dimH = h;
        dimEye = eye;
        boundingBox(makeBb(x, y, z));
        if (!firstTick && !noPhysics && w <= 4.0F && h <= 4.0F && (w > ow || h > oh)) fudgePositionAfterSizeChange(ow, oh);
    }

    /**
     * 바닐라 fudgePositionAfterSizeChange(옛 크기): 옛 몸 가운데에서 커진 만큼(+1e-6)의 상자로 새 몸이 들어갈 빈 곳을 찾아 옮긴다. 못 찾고 너비·높이가
     * 둘 다 커졌으면 높이는 옛 높이로 한 번 더(높이 1e-6 상자, 발은 1e-6 위로). 빈 곳 찾기는 이 엔티티의 블록 충돌 문맥.
     */
    boolean fudgePositionAfterSizeChange(float ow, float oh) {
        float nw = dimW, nh = dimH;
        double cx = x, cy = y + (double) oh / 2.0, cz = z;
        double dw = (double) Math.max(0.0F, nw - ow) + 1.0E-6, dh = (double) Math.max(0.0F, nh - oh) + 1.0E-6;
        var ctx = org.domi.furnace.server.block.CollisionContext.of(this);
        double[] p = org.domi.furnace.server.block.FreePosition.find(level, ctx,
                org.domi.furnace.server.block.FreePosition.ofSize(cx, cy, cz, dw, dh, dw), cx, cy, cz, nw, nh, nw);
        if (p != null) {
            setPos(p[0], p[1] + (double) (-nh) / 2.0, p[2]);
            return true;
        }
        if (nw > ow && nh > oh) {
            p = org.domi.furnace.server.block.FreePosition.find(level, ctx,
                    org.domi.furnace.server.block.FreePosition.ofSize(cx, cy, cz, dw, 1.0E-6, dw), cx, cy, cz, nw, oh, nw);
            if (p != null) {
                setPos(p[0], p[1] + (double) (-oh) / 2.0 + 1.0E-6, p[2]);
                return true;
            }
        }
        return false;
    }

    public float bbWidth() { return dimW; }

    public float bbHeight() { return dimH; }

    public double eyeY() { return y + dimEye; }

    /** getEyePosition(): 눈 위치. */
    public final Vec3 getEyePosition() { return new Vec3(x, eyeY(), z); }

    /** getEyePosition(partialTick): 이전 틱과 지금 위치를 섞고 눈높이를 더한다(Mth.lerp 는 a + t*(b-a)). */
    public final Vec3 getEyePosition(float partialTick) {
        double t = partialTick;
        return new Vec3(xo + t * (x - xo), yo + t * (y - yo) + (double) dimEye, zo + t * (z - zo));
    }

    /** getPosition(partialTick). */
    public final Vec3 getPosition(float partialTick) {
        double t = partialTick;
        return new Vec3(xo + t * (x - xo), yo + t * (y - yo), zo + t * (z - zo));
    }

    /** getViewXRot(partialTick): 1 이면 지금 값, 아니면 이전 틱과 섞는다. */
    public float getViewXRot(float partialTick) { return partialTick == 1.0F ? xRot : xRotO + partialTick * (xRot - xRotO); }

    /** getViewYRot(partialTick). */
    public float getViewYRot(float partialTick) { return partialTick == 1.0F ? yRot : yRotO + partialTick * (yRot - yRotO); }

    /** calculateViewVector(xRot, yRot). */
    public final Vec3 calculateViewVector(float xRot, float yRot) { return rotationVector(xRot, yRot); }

    /** 바닐라 Entity.calculateViewVector — 서버 플레이어(Entity 가 아니다)도 같은 식을 쓴다. */
    public static Vec3 rotationVector(float xRot, float yRot) {
        float f = xRot * (float) (Math.PI / 180.0), g = -yRot * (float) (Math.PI / 180.0);
        float h = org.domi.furnace.server.block.Dir.cos(g), i = org.domi.furnace.server.block.Dir.sin(g);
        float j = org.domi.furnace.server.block.Dir.cos(f), k = org.domi.furnace.server.block.Dir.sin(f);
        return new Vec3(i * j, -k, h * j);
    }

    /** getViewVector(partialTick). */
    public final Vec3 getViewVector(float partialTick) { return calculateViewVector(getViewXRot(partialTick), getViewYRot(partialTick)); }

    /** getX(scale)/getY(scale)/getZ(scale): 위치에서 몸 너비·높이의 scale 배만큼. */
    public final double getX(double scale) { return x + (double) dimW * scale; }

    public final double getY(double scale) { return y + (double) dimH * scale; }

    public final double getZ(double scale) { return z + (double) dimW * scale; }

    /** getRandomX(scale): 난수 호출 한 번(nextDouble), 바닐라와 같은 순서. */
    public double getRandomX(double scale) { return getX((2.0 * random.nextDouble() - 1.0) * scale); }

    public double getRandomY() { return getY(random.nextDouble()); }

    public double getRandomZ(double scale) { return getZ((2.0 * random.nextDouble() - 1.0) * scale); }

    /** canBeHitByProjectile: 살아 있고 부딪힐 수 있는가. */
    public boolean canBeHitByProjectile() { return isAlive() && isPickable(); }

    /** distanceToSqr(x, y, z). */
    public double distanceToSqr(double px, double py, double pz) {
        double dx = x - px, dy = y - py, dz = z - pz;
        return dx * dx + dy * dy + dz * dz;
    }

    /** getFluidJumpThreshold: 눈높이가 0.4 보다 낮으면 0, 아니면 0.4. */
    public double getFluidJumpThreshold() { return (double) dimEye < 0.4 ? 0.0 : 0.4; }

    /** getDefaultGravity(기본 0)·getGravity(중력 없음이면 0). */
    public double getDefaultGravity() { return 0.0; }

    public final double getGravity() { return isNoGravity() ? 0.0 : getDefaultGravity(); }

    /** isDescending·isDiscrete: 웅크리는 중인가. */
    public boolean isDescending() { return isShiftKeyDown(); }

    public boolean isDiscrete() { return isShiftKeyDown(); }

    /** isInLiquid: 물·거품 기둥 또는 용암 속. */
    public boolean isInLiquid() { return isInWaterOrBubble() || isInLava(); }

    /** isUnderWater: 눈이 물에 잠겼고 물 속인가. */
    public boolean isUnderWater() { return wasEyeInWater && isInWater(); }

    /** showVehicleHealth: 살아 있는 개체(LivingEntity)면 참. */
    public boolean showVehicleHealth() { return this instanceof LivingEntity; }

    /** shouldShowName: 이름표가 늘 보이게 설정됐는가. */
    public boolean shouldShowName() { return isCustomNameVisible(); }

    /** 바닐라 getEyeHeight: 지금 몸 크기의 눈높이. */
    public float eyeHeight() { return dimEye; }

    public boolean isRemoved() { return removalReason != null; }

    public RemovalReason removalReason() { return removalReason; }

    public boolean isAlive() { return !isRemoved(); }

    /** Paper Entity.valid: 레벨에 들어가 있고 빠지지 않았다(들어가기 전 생성·구조물 배치 중이면 거짓). */
    public final boolean addedToLevel() { return !isRemoved() && level != null && (tracker != null || store != null); }

    public boolean isInvulnerable() { return invulnerable; }

    public void setInvulnerable(boolean v) { invulnerable = v; }

    public boolean isSilent() { return (Boolean) entityData.get(DATA_SILENT); }

    public void setSilent(boolean v) { entityData.set(DATA_SILENT, v); }

    public boolean isNoGravity() { return (Boolean) entityData.get(DATA_NO_GRAVITY); }

    public void setNoGravity(boolean v) { entityData.set(DATA_NO_GRAVITY, v); }

    public boolean fireImmune() { return type.fireImmune(); }

    public boolean isPushedByFluid() { return true; }

    /** 그 엔티티가 움직임으로 블록 동작(압력판·인계선 등)을 일으키지 않는가. */
    public boolean isIgnoringBlockTriggers() { return false; }

    public boolean isSpectator() { return false; }

    public boolean isSteppingCarefully() { return false; }

    public boolean isSuppressingBounce() { return false; }

    // ------------------------------------------------------------------ 위치

    /** setPosRaw: 바뀌면 블록 위치·구역을 갱신하고 레벨에 구역 이동을 알린다. 수가 아닌 자리는 버린다(Paper checkPosition). */
    public final void setPosRaw(double nx, double ny, double nz) {
        if (x == nx && y == ny && z == nz && bb != null) return;
        if (!Double.isFinite(nx) || !Double.isFinite(ny) || !Double.isFinite(nz)) return;
        x = nx;
        y = ny;
        z = nz;
        if (section != null) section.position(sectionSlot, nx, ny, nz);
        if (store != null && this instanceof Mob) store.pathsChanged();
        int bx = floor(nx), by = floor(ny), bz = floor(nz);
        if (bx != blockX || by != blockY || bz != blockZ) {
            blockX = bx;
            blockY = by;
            blockZ = bz;
            inBlockState = -1;
        }
        long key = sectionKey(bx >> 4, by >> 4, bz >> 4);
        if (key != sectionKey) {
            sectionKey = key;
            if (level != null && (tracker != null || store != null)) level.entitySectionChanged(this);
        }
    }

    public void setPos(double nx, double ny, double nz) {
        setPosRaw(nx, ny, nz);
        boundingBox(makeBb(nx, ny, nz));
    }

    /** Paper {@code Entity.preserveMotion}: 참이면 다음 {@link #moveTo} 한 번은 속도를 남긴다(처음 자리를 잡을 때 — 저장하지 않는다). */
    public boolean preserveMotion = true;

    /** moveTo(x, y, z, yRot, xRot): 이전 위치까지 맞춘다. Paper 처럼 처음 한 번이 아니면 속도를 지운다(순간이동하면 멈춘다). */
    public void moveTo(double nx, double ny, double nz, float yr, float xr) {
        if (preserveMotion) preserveMotion = false;
        else setDeltaMovement(0.0, 0.0, 0.0);
        setPosRaw(nx, ny, nz);
        setYRot(yr);
        setXRot(xr);
        setOldPosAndRot();
        setPos(nx, ny, nz);
    }

    public final void setOldPosAndRot() {
        xo = xOld = x;
        yo = yOld = y;
        zo = zOld = z;
        yRotO = yRot;
        xRotO = xRot;
    }

    /**
     * Entity.teleportRelative(dx, dy, dz) → teleportTo(x + dx, …): 서버 레벨에서는 moveTo(회전 그대로) 뒤 승객 자리를 다시 맞춘다
     * (teleportPassengers). 주인 region 스레드에서만 부른다.
     */
    public void teleportRelative(double dx, double dy, double dz) { teleportTo(x + dx, y + dy, z + dz); }

    /**
     * Entity.teleportTo(level, x, y, z, relatives, yRot, xRot, …) 의 같은 레벨 경로: 위아래 각을 ±90 으로 자르고 속도 0(상대 축이면 지금 속도)인 전이로
     * 승객째 옮긴다. 주인 region 스레드에서만 부른다.
     */
    public void teleportSameLevel(double nx, double ny, double nz, int relatives, float yr, float xr) {
        teleportSameDimension(new TeleportTransition(level, nx, ny, nz, yr, Math.clamp(xr, -90.0F, 90.0F), relatives));
    }

    /** Entity.teleportTo(x, y, z): moveTo(회전 그대로) 뒤 승객 자리를 다시 맞춘다(teleportPassengers). 주인 region 스레드에서만 부른다. */
    public void teleportTo(double nx, double ny, double nz) {
        moveTo(nx, ny, nz, yRot, xRot);
        reapplyPosition();
        clearMovementThisTick();
    }

    /** Entity.teleportPassengers: 나와 내 승객 사슬 전체의 승객을 탈것 위치에 다시 놓는다. */
    public void reapplyPosition() { reapplyPosition(this); }

    public static void reapplyPosition(Rider v) {
        for (Rider r : v.passengers()) {
            v.positionRider(r);
            reapplyPosition(r);
        }
    }

    /** absMoveTo(x, y, z, yRot, xRot): x·z 를 ±3e7 로 자르고 이전 위치까지 맞춘 뒤 회전(yRot % 360, xRot 은 ±90 으로 잘라 % 360). */
    public void absMoveTo(double nx, double ny, double nz, float yr, float xr) {
        double cx = Math.clamp(nx, -3.0E7, 3.0E7), cz = Math.clamp(nz, -3.0E7, 3.0E7);
        xo = cx;
        yo = ny;
        zo = cz;
        setPos(cx, ny, cz);
        setYRot(yr % 360.0F);
        setXRot(Math.clamp(xr, -90.0F, 90.0F) % 360.0F);
        yRotO = yRot;
        xRotO = xRot;
    }

    // ------------------------------------------------------------------ 틱

    public void tick() { baseTick(); }

    /**
     * 플러그인 NMS 하위 클래스의 재정의 걸개(T-237): 호환 계층이 그 엔티티를 넣을 때 주인 스레드에서 단다. 공개 API 사용자 엔티티 종류(CustomEntities)도
     * 여기 단다(종류 키는 영속 데이터에 저장돼 불러올 때 다시 단다). 없으면 null(보통 엔티티는 입구마다 null 검사 하나). 주인 region 스레드에서만 읽고 쓴다.
     */
    public EntityHooks overrides;

    /**
     * 레벨 목록에 들어간 직후·스폰 이벤트 전에 한 번 부를 일(호환 계층이 넣기 전에 부른 이식 줄 설정자 재생). 넣는 주인 스레드에서 쓰고 읽는다. 저장하지 않는다.
     */
    public Runnable afterInsert;

    /** 바닐라가 {@code tick()} 을 가상 호출하는 자리(틱 고리·{@link #rideTick})의 입구: 플러그인이 재정의했으면 그것, 아니면 {@link #tick}. */
    public final void tickEntry() {
        var o = overrides;
        if (o != null && o.has(EntityHooks.TICK)) o.tick();
        else tick();
    }

    /** 바닐라가 {@code rideTick()} 을 가상 호출하는 자리({@code ServerLevel#tickPassenger})의 입구. */
    public final void rideTickEntry() {
        var o = overrides;
        if (o != null && o.has(EntityHooks.RIDE_TICK)) o.rideTick();
        else rideTick();
    }

    /** 바닐라가 {@code handlePortal()} 을 가상 호출하는 자리(baseTick·떨어지는 블록·수레 틱)의 입구. */
    protected final void handlePortalEntry() {
        var o = overrides;
        if (o != null && o.has(EntityHooks.HANDLE_PORTAL)) o.handlePortal();
        else handlePortal();
    }

    /** 바닐라가 탈것의 {@code dismountsUnderwater()} 를 묻는 자리(LivingEntity.baseTick — 눈이 물에 잠긴 승객)의 입구. */
    public final boolean dismountsUnderwaterEntry() {
        var o = overrides;
        return o != null && o.has(EntityHooks.DISMOUNTS_UNDERWATER) ? o.dismountsUnderwater() : dismountsUnderwater();
    }

    /**
     * 걸개 메서드의 서버 기본 몸통 한 번(T-237 — 플러그인 재정의 안의 {@code super.x()}): 그 메서드의 걸개를 거치지 않는다. 주인 region 스레드.
     * 하위 클래스가 자기 걸개를 더한다({@link LivingEntity#isAffectedByFluids}).
     */
    public Object defaultCall(int hook, java.util.List<Object> args) {
        switch (hook) {
            case EntityHooks.TICK -> { noArgs(hook, args); tick(); return null; }
            case EntityHooks.RIDE_TICK -> { noArgs(hook, args); rideTick(); return null; }
            case EntityHooks.HANDLE_PORTAL -> { noArgs(hook, args); handlePortal(); return null; }
            case EntityHooks.DISMOUNTS_UNDERWATER -> { noArgs(hook, args); return dismountsUnderwater(); }
            case EntityHooks.MOVE -> {
                if (args.size() != 4) throw new IllegalArgumentException("move takes a mover and dx, dy, dz: " + args);
                int mover = (Integer) args.get(0);
                if (mover < MOVER_SELF || mover > MOVER_SHULKER) throw new IllegalArgumentException("mover " + mover);
                moveBody(mover, (Double) args.get(1), (Double) args.get(2), (Double) args.get(3));
                return null;
            }
            default -> throw new IllegalArgumentException("hook " + hook + " is not a hook of " + type.name());
        }
    }

    /** 호환 계층({@code EntityEdit.VirtualCall}): 인자 없는 바닐라 가상 메서드 한 번. 소유 region 스레드에서만. */
    public void virtualCall(String method) {
        if (method.equals("baseTick")) baseTick();
        else throw new IllegalArgumentException(type.name() + " has no " + method + "()");
    }

    /** 호환 계층({@code EntityEdit.SaveAdditional}): 종류가 적는 저장 키만(바닐라 {@code addAdditionalSaveData}). */
    public final NbtCompound additionalSaveData() {
        NbtCompound tag = new NbtCompound();
        addAdditionalSaveData(tag);
        return tag;
    }

    /** 호환 계층({@code EntityEdit.ReadAdditional}): 종류가 읽는 저장 키만(바닐라 {@code readAdditionalSaveData}). */
    public final void additionalSaveData(NbtCompound tag) { readAdditionalSaveData(tag); }

    protected static void noArgs(int hook, java.util.List<Object> args) {
        if (!args.isEmpty()) throw new IllegalArgumentException("hook " + hook + " takes no arguments: " + args);
    }

    /** 활성 범위 밖이라 tick 대신 도는 틱(Spigot inactiveTick). 기본은 아무것도 안 한다. */
    public void inactiveTick() {}

    /** Entity.checkDespawn: 기본은 아무것도 안 한다(Mob 이 덮는다). 엔티티 틱 앞에서 섹션 판정만으로 불린다(ChunkLevel.tickEntities). */
    public void checkDespawn() {}

    public void baseTick() {
        inBlockState = -1;
        if (vehicle != null && vehicle.isRemoved()) stopRiding();
        if (boardingCooldown > 0) boardingCooldown--;
        handlePortalEntry();
        if (canSpawnSprintParticle()) spawnSprintParticle();
        wasInPowderSnow = isInPowderSnow;
        isInPowderSnow = false;
        updateInWaterStateAndDoFluidPushing();
        updateFluidOnEyes();
        updateSwimming();
        if (remainingFireTicks > 0) {
            if (fireImmune()) {
                setRemainingFireTicks(remainingFireTicks - 4);
            } else {
                if (remainingFireTicks % 20 == 0 && !isInLava()) hurt(Damage.ON_FIRE, 1.0F);
                setRemainingFireTicks(remainingFireTicks - 1);
            }
        }
        if (isInLava()) {
            fallDistance *= 0.5;
        } else {
            lastLavaContact = null;   // Paper
        }
        checkBelowWorld();
        setSharedFlagOnFire(remainingFireTicks > 0);
        firstTick = false;
        tickLeash();
    }

    /** baseTick 끝의 Leashable.tickLeash 자리(서버 전용). 끈 달 수 있는 몹만 재정의한다. */
    protected void tickLeash() {}

    // ------------------------------------------------------------------ 포털

    /** 포털 재사용 대기(바닐라 portalCooldown). */
    public int portalCooldown;
    protected PortalProcessor portalProcess;

    public PortalProcessor portalProcess() { return portalProcess; }

    /** 플러그인(NMS {@code portalProcess} 쓰기)이 처리기를 바꾼다(null 은 없앰). 주인 스레드에서. */
    public void portalProcess(PortalProcessor p) { this.portalProcess = p; }

    /**
     * Paper changeDimension 의 관문 판정(portalProcess.isSamePortal(END_GATEWAY) 이고 들어간 칸이 TheEndGatewayBlockEntity): 그 관문 칸, 아니면 null.
     * 소유 region 스레드에서.
     */
    public Pos endGatewayEntry() {
        PortalProcessor p = portalProcess;
        if (p == null || level == null || !(p.portal() instanceof org.domi.furnace.server.block.types.EndGatewayBlock)) return null;
        Pos at = p.getEntryPosition();
        return level.getBlockEntity(at) instanceof org.domi.furnace.server.block.entity.EndGatewayBlockEntity ? at : null;
    }

    /** getDimensionChangingDelay: 넘어간 뒤 포털을 다시 못 쓰는 틱. 첫 승객이 플레이어면 플레이어 값(10). */
    public int getDimensionChangingDelay() {
        return !passengers.isEmpty() && passengers.get(0) instanceof Player ? Player.DIMENSION_CHANGING_DELAY : 300;
    }

    /** getKnownMovement: 살아 있고 플레이어가 조종하면 그 플레이어가 알린 움직임, 아니면 지금 속도. */
    public Vec3 getKnownMovement() { return isAlive() && getControllingPassenger() instanceof Player p ? p.getKnownMovement() : new Vec3(vx(), vy(), vz()); }

    /** getInputVector(입력, 속도, 방향): 길이 1 을 넘으면 줄이고 방향만큼 돌린다. */
    static Vec3 getInputVector(Vec3 v, float speed, float yaw) {
        double d = v.lengthSqr();
        if (d < 1.0E-7) return Vec3.ZERO;
        v = (d > 1.0 ? v.normalize() : v).scale(speed);
        float sin = org.domi.furnace.server.entity.ai.control.Mth.sin(yaw * (float) (Math.PI / 180.0)), cos = org.domi.furnace.server.entity.ai.control.Mth.cos(yaw * (float) (Math.PI / 180.0));
        return new Vec3(v.x() * cos - v.z() * sin, v.y(), v.z() * cos + v.x() * sin);
    }

    public void setPortalCooldown() { portalCooldown = getDimensionChangingDelay(); }

    public boolean isOnPortalCooldown() { return portalCooldown > 0; }

    /** canUsePortal(allowPassengers): 탄 것이 아니고(허용 시 예외) 살아 있다. */
    public boolean canUsePortal(boolean allowPassengers) { return (allowPassengers || vehicle == null) && isAlive(); }

    /** canTeleport(old, new): 엔드에서 오버월드로는, 크레딧을 아직 못 본 플레이어가 타고 있으면 갈 수 없다. */
    public boolean canTeleport(ChunkLevel from, ChunkLevel to) { return canTeleport(from.dimension(), to.dimension()); }

    /** 차원 이름판(목적 레벨이 다른 스레드 소유일 때). */
    public boolean canTeleport(String from, String to) {
        if (from.equals("minecraft:the_end") && to.equals("minecraft:overworld")) {
            for (Rider r : passengers()) if (r instanceof Player p && !p.seenCredits) return false;
        }
        return true;
    }

    /** setAsInsidePortal: 대기 중이면 대기만 다시 채우고, 다른 포털이면 새로 시작, 같은 포털이면 이번 틱에 처음 닿은 자리만 적는다. */
    public void setAsInsidePortal(Portal portal, Pos pos) {
        if (isOnPortalCooldown()) {
            setPortalCooldown();
        } else if (portalProcess == null || !portalProcess.isSamePortal(portal)) {
            portalProcess = new PortalProcessor(portal, pos);
        } else if (!portalProcess.isInsidePortalThisTick()) {
            portalProcess.updateEntryPosition(pos);
            portalProcess.setAsInsidePortalThisTick(true);
        }
    }

    /**
     * handlePortal: 대기를 줄이고, 시간이 차면 대기를 걸고 목적지로 넘어간다. 오래 벗어나 있으면 잊는다.
     * 서버(다른 차원이 다른 region 스레드 소유)에서는 원천 쪽 계획만 여기서 만들고 목적 차원 스레드로 넘긴다(travelAcross).
     */
    protected void handlePortal() {
        if (level == null) return;
        if (portalCooldown > 0) portalCooldown--;
        if (portalProcess == null) return;
        if (portalProcess.processPortalTeleportation(level, this, canUsePortal(false))) {
            setPortalCooldown();
            var travel = level.dimensionTravel();
            int cause = portalProcess.portal() instanceof org.domi.furnace.server.block.types.EndPortalBlock ? org.domi.furnace.server.plugin.GameEvents.PORTAL_END
                    : portalProcess.portal().withinLevel() ? org.domi.furnace.server.plugin.GameEvents.PORTAL_GATEWAY : org.domi.furnace.server.plugin.GameEvents.PORTAL_NETHER;
            if (travel != null && portalProcess.portal().withinLevel()) {
                if (!level.gameEvents().entityPortal(this, level.dimension(), cause)) return;   // 플러그인 EntityPortalEvent 취소
                teleportWithinLevel(portalProcess.portal(), portalProcess.getEntryPosition(), travel);
                return;
            }
            if (travel != null) {
                boolean[] cancelled = {false};
                PortalTravel plan = portalProcess.prepareTravel(level, Traveler.of(this), this, cancelled);
                if (cancelled[0]) portalProcess = null;
                if (plan == null || plan.targetDimension().equals(level.dimension()) || !travel.isLevelEnabled(plan.targetDimension())) return;
                if (plan.exit() == null && level.gameEvents().listensEntityPortal()) {
                    // 엔드에서 나가는 문: 도착 높이는 목적 차원만 안다 — 거기서 정해 돌아온 뒤 묻는다(다음 틱에 떠난다)
                    final String sourceDim = level.dimension();
                    final EntityTasks q = apiTasks();
                    final int why = cause;
                    final PositionMoveRotation from = PositionMoveRotation.of(this);
                    travel.travel(plan, (target, t) -> {
                        if (t == null) return;
                        var at = t.absoluteFrom(from);
                        var exit = new PortalTravel.Exit(t.newLevel().dimension(), at.x(), at.y(), at.z(), at.yRot(), at.xRot(), 0, true, 0);
                        q.schedule(() -> {
                            if (isRemoved() || level == null || !level.dimension().equals(sourceDim)) return;
                            askThenTravel(org.domi.furnace.server.block.types.EndPortalBlock.redirected(Traveler.of(this), exit), travel, why);
                        }, null, 0, 0);
                    });
                    return;
                }
                askThenTravel(plan, travel, cause);
                return;
            }
            TeleportTransition t = portalProcess.getPortalDestination(level, this);
            if (t != null) {
                ChunkLevel target = t.newLevel();
                if (target == level || target.dimension().equals(level.dimension()) || canTeleport(level, target)) changeDimension(t);
            }
        } else if (portalProcess.hasExpired()) {
            portalProcess = null;
        }
    }

    /** EntityPortalEvent(취소·바뀐 도착 자리·반경)를 묻고 떠난다. */
    private void askThenTravel(PortalTravel plan, org.domi.furnace.server.block.LevelServices.DimensionTravel travel, int cause) {
        if (plan.exit() == null) {
            if (canTeleport(level.dimension(), plan.targetDimension()) && level.gameEvents().entityPortal(this, plan.targetDimension(), cause)) travelAcross(plan, travel);
            return;
        }
        PortalTravel.Exit to = level.gameEvents().entityPortal(this, plan.exit(), cause);
        // Paper 는 엔드로 가는 문의 단상을 이벤트 앞에서 만든다 — 취소하거나 다른 곳으로 돌려도 단상은 새로 깔린다
        if (plan.createRadius() > 0 && cause == org.domi.furnace.server.plugin.GameEvents.PORTAL_END && !plan.exit().equals(to)) travel.travel(plan, (target, t) -> { });
        if (to == null || !isAlive() || isRemoved() || !travel.isLevelEnabled(to.dimension())) return;
        PortalTravel go = to.equals(plan.exit()) ? plan : plan.redirect().apply(to);
        if (go.targetDimension().equals(level.dimension()) || canTeleport(level.dimension(), go.targetDimension())) travelAcross(go, travel);
    }

    /**
     * 다른 스레드 소유 차원으로(바닐라 changeDimension 의 create + restoreFrom + addDuringTeleport): 승객을 내리고 저장 데이터를 떠서 이쪽은
     * CHANGED_DIMENSION 으로 뺀 뒤, 목적 region 스레드에서 같은 종류를 새로 만들어 넣는다. 승객도 같은 목적지로 함께 건너가 새 탈것에
     * 다시 탄다(carryPassengers). 목적지가 없으면 원천에 되돌린다.
     */
    private void travelAcross(PortalTravel plan, org.domi.furnace.server.block.LevelServices.DimensionTravel travel) {
        if (level.gameEvents().listensEntityChangeDimension()) {
            final String sourceDim = level.dimension();
            final Pos gateway = endGatewayEntry();   // 바닐라는 같은 틱 안이라 지금 본다(돌아올 때는 포털 처리가 끝났을 수 있다)
            final EntityTasks q = apiTasks();   // 소유 스레드에서 미리 만든다(목적 스레드에서 처음 만들면 depart 와 겹쳐 은퇴되지 않는 대기열이 생길 수 있다)
            travel.travel(plan, (target, t) -> returnWithDestination(q, t, travel, sourceDim, gateway));
            return;
        }
        moveAcross(arrive -> travel.travel(plan, arrive), travel, null, plan.targetDimension());
    }

    /**
     * 플러그인이 차원 이동 이벤트를 들을 때의 차원문 경로(Paper Entity#changeDimension 순서): 목적 region 스레드에서 정한 목적지(지옥문은 찾거나 만든 뒤)를
     * 들고 이 엔티티를 따라가는 대기열로 이 엔티티의 region 스레드에 돌아와(다음 틱) 떠나기 전에 EntityTeleportEvent·EntityPortalExitEvent 를 부르고,
     * 이벤트가 정한 도착 위치로 건넌다. 바닐라는 한 틱 안에 동기로 하지만 Furnace 는 목적 차원이 다른 스레드라 목적지 준비(청크 읽기·지옥문 찾기) 뒤
     * 다음 틱에 떠난다(듣는 처리기가 없으면
     * 이 길을 타지 않는다). 그 사이 엔티티가 사라졌거나 목적지가 없으면 아무 일도 없다(바닐라도 목적지가 없으면 그대로).
     */
    private void returnWithDestination(EntityTasks q, TeleportTransition t, org.domi.furnace.server.block.LevelServices.DimensionTravel travel, String sourceDim, Pos gateway) {
        if (t == null) return;
        q.schedule(() -> {
            if (isRemoved() || level == null || !level.dimension().equals(sourceDim)) return;
            leaveAfterEvents(t, travel, gateway);
        }, null, 0, 0);
    }

    /**
     * 원천 region 스레드에서: changeDimension 의 이벤트(죽는 중이면 null) 뒤 도착 위치가 바뀌었으면 그 자리로, 아니면 정한 목적지로 건넌다.
     * 바닐라는 포털 처리(handlePortal) 안이라 portalProcess 가 있어 EntityPortalExitEvent 도 부른다 — 한 틱 뒤인 여기서도 그대로 부른다.
     */
    private void leaveAfterEvents(TeleportTransition t, org.domi.furnace.server.block.LevelServices.DimensionTravel travel, Pos gateway) {
        if (!isAlive()) return;   // Paper changeDimension 맨 앞: 죽는 중이면 null
        var at = t.absoluteFrom(PositionMoveRotation.of(this));
        var to = new org.domi.furnace.server.plugin.GameEvents.Arrival(t.newLevel().dimension(), at.x(), at.y(), at.z(), at.yRot(), at.xRot(), at.vx(), at.vy(), at.vz());
        var a = level.gameEvents().entityChangeDimension(this, to, gateway, true);
        if (a == null || isRemoved()) return;
        if (!a.dimension().equals(level.dimension()) && !travel.isLevelEnabled(a.dimension())) return;   // 처리기가 띄우지 않은 월드로 보냈다
        final String dest = a.dimension();
        final double ax = a.x(), ay = a.y(), az = a.z(), vx = a.vx(), vy = a.vy(), vz = a.vz();
        final float yr = a.yaw(), xr = a.pitch();
        // 처리기가 아무것도 바꾸지 않았으면 전이도 그대로(상대 축까지) — 승객은 그 값에 제 지금 값을 더한다
        final boolean same = a.equals(to);
        PortalTravel fixed = new PortalTravel(dest, floor(ax), floor(az), 0, 0, lvl -> same ? t : t.redirected(lvl, ax, ay, az, vx, vy, vz, yr, xr));
        if (dest.equals(level.dimension())) {
            // 같은 레벨(엔드 관문, 또는 처리기가 떠나온 월드로 돌렸다): 관문 경로처럼 목적 칸 region 에 같은 종류를 새로 만든다(teleportWithinLevel)
            moveAcross(arrive -> travel.withLoadedChunks(floor(ax), floor(az), 0,
                    lvl -> arrive.accept(lvl, lvl == null ? null : fixed.complete().apply(lvl))), travel, null, dest);
        } else {
            moveAcross(arrive -> travel.travel(fixed, arrive), travel, null, dest);
        }
    }

    /**
     * Entity.teleportSetPosition: 지금 값에 상대 축을 더해 닿을 자리·시선(머리도 같은 쪽)·속도를 정하고, 앞 위치와 이번 틱의 이동 기록을 새 자리에서
     * 다시 시작한다. 승객 자리는 맞추지 않는다(승객은 먼저 제 전이로 옮겨졌다).
     */
    public void teleportSetPosition(PositionMoveRotation change, int relatives) {
        PositionMoveRotation to = PositionMoveRotation.calculateAbsolute(PositionMoveRotation.of(this), change, relatives);
        setPosRaw(to.x(), to.y(), to.z());
        setYRot(to.yRot());
        setYHeadRot(to.yRot());
        setXRot(to.xRot());
        setPos(x, y, z);   // reapplyPosition
        setOldPosAndRot();
        setDeltaMovement(to.vx(), to.vy(), to.vz());
        recordedMoveCount = 0;
    }

    /** Entity.forceSetRotation: 시선과 머리를 앞 값까지 한꺼번에 돌린다. */
    public void forceSetRotation(float yr, float xr) {
        setYRot(yr);
        setYHeadRot(yr);
        setXRot(xr);
        yRotO = yRot;
        xRotO = xRot;
    }

    /**
     * Entity.teleport 의 같은 레벨 쪽(teleportSameDimension): 탈것에서 내리고, 승객이 먼저 제 어긋남을 지킨 채 옮겨진 뒤 내가 옮겨진다.
     * 탄 플레이어에게는 탈것이 닿은 자리를 바로 알린다. 도착 뒤 처리(티켓)는 부르는 쪽 몫이다. 주인 region 스레드에서만 부른다.
     */
    public void teleportSameDimension(TeleportTransition t) { teleportSameDimension(t, false); }

    private void teleportSameDimension(TeleportTransition t, boolean asPassenger) {
        beforeDimensionChange();
        if (!asPassenger) stopRidingForced(this, org.domi.furnace.api.event.entity.DismountReason.TELEPORT);
        for (Rider r : passengers) {
            if (r instanceof Entity e) {
                e.teleportSameDimension(t.forPassenger(x, y, z, yRot, xRot, e.x(), e.y(), e.z(), e.yRot(), e.xRot()), true);
            } else if (r instanceof Player p) {
                p.teleportAsPassenger(t.forPassenger(x, y, z, yRot, xRot, p.x(), p.y(), p.z(), p.yaw(), p.pitch()));
            }
        }
        teleportSetPosition(t.change(), t.relatives());
        if (!asPassenger) sendTeleportToRidingPlayers(t);
        afterDimensionArrival();
    }

    /** sendTeleportTransitionToRidingPlayers: 조종하는 플레이어에게는 전이 그대로(상대 축), 나머지에게는 닿은 값. */
    private void sendTeleportToRidingPlayers(TeleportTransition t) {
        Rider driver = getControllingPassenger();
        forEachIndirectPlayer(this, p -> {
            PositionMoveRotation c = p == driver ? t.change() : PositionMoveRotation.of(this);
            p.send(new org.domi.furnace.server.net.protocol.play.TeleportEntity(id, c.x(), c.y(), c.z(), c.vx(), c.vy(), c.vz(), c.yRot(), c.xRot(),
                    p == driver ? t.relatives() : 0, onGround));
        });
    }

    private static void forEachIndirectPlayer(Rider v, java.util.function.Consumer<Player> f) {
        for (Rider r : v.passengers()) {
            if (r instanceof Player p) f.accept(p);
            forEachIndirectPlayer(r, f);
        }
    }

    /**
     * 같은 레벨 안으로 보내는 포털(엔드 관문): 바닐라는 같은 엔티티를 그 자리로 옮기지만(changeDimension 의 같은 차원 쪽), 출구가
     * 다른 region 스레드 소유일 수 있어 다른 차원 이동과 같이 이쪽에서 빼고 목적지 region 에 같은 종류를 새로 만든다(UUID·저장 데이터 유지).
     * 승객도 함께 옮겨 다시 태운다. 목적지가 없으면 원래 자리에 되살린다.
     */
    private void teleportWithinLevel(Portal portal, Pos entry, org.domi.furnace.server.block.LevelServices.DimensionTravel travel) {
        final ChunkLevel src = level;
        final Traveler tr = Traveler.of(this);
        if (src.gameEvents().listensEntityChangeDimension()) {   // 출구를 먼저 정하고 돌아와 이벤트 뒤 떠난다(travelAcross 와 같다)
            final String sourceDim = src.dimension();
            final Pos gateway = endGatewayEntry();
            final EntityTasks q = apiTasks();
            portal.travelWithinLevel(src, entry, tr, (target, t) -> returnWithDestination(q, t, travel, sourceDim, gateway));
            return;
        }
        moveAcross(arrive -> portal.travelWithinLevel(src, entry, tr, arrive), travel, null, src.dimension());
    }

    /**
     * 명령 텔레포트의 다른 레벨 경로(바닐라 Entity.teleportTo(ServerLevel, …) → teleport(전이)): 위아래 각을 ±90 으로 자르고 {@link #teleportAcross} 로 보낸다.
     * 소유 region 스레드에서 부른다. 목적 차원 길이 없으면(시험 레벨) 거짓. done 은 도착(또는 되돌림) 뒤 목적·원천 region 스레드에서 한 번 불린다.
     */
    public boolean teleportToDimension(String dimension, double tx, double ty, double tz, float yaw, float pitch, Runnable done) {
        return teleportAcross(dimension, new TeleportTransition(null, tx, ty, tz, yaw, Math.clamp(pitch, -90.0F, 90.0F), 0), done);
    }

    /** 플러그인 teleport 의 다른 월드 경로(Paper CraftEntity#teleport → Entity#teleport(TeleportTransition(레벨, 위치, 속도, 회전, DO_NOTHING))). */
    public boolean changeDimensionTo(String dimension, double tx, double ty, double tz, float yRot, float xRot, double vx, double vy, double vz, Runnable done) {
        return teleportAcross(dimension, new TeleportTransition(null, tx, ty, tz, vx, vy, vz, yRot, xRot), done);
    }

    /**
     * 다른 차원의 정해진 자리로 보낸다(바닐라 Entity.teleport(전이) 의 teleportCrossDimension): 탈것에서 내리고 승객째, 같은 종류를 목적 차원에 새로
     * 만들어 저장 데이터를 옮긴 뒤(UUID 유지) 전이대로 놓고 승객을 다시 태운다. t 의 newLevel 은 비워 둔다(목적 region 스레드에서 채운다). 소유 region
     * 스레드에서 부르고, 시작하지 못하면(종료 저장 기준점 뒤·길 없음) 거짓. done 은 도착(또는 되돌림) 뒤 목적·원천 region 스레드에서 한 번 불린다.
     */
    public boolean teleportAcross(String dimension, TeleportTransition t, Runnable done) {
        if (level == null || isRemoved()) return false;
        var travel = level.dimensionTravel();
        if (travel == null || travel.frozen()) return false;   // 종료 저장 기준점 뒤 — 옮기지 않는다
        PositionMoveRotation at = t.absoluteFrom(PositionMoveRotation.of(this));
        PortalTravel plan = new PortalTravel(dimension, floor(at.x()), floor(at.z()), 0, 0,
                lvl -> new TeleportTransition(lvl, t.x(), t.y(), t.z(), t.vx(), t.vy(), t.vz(), t.yRot(), t.xRot(), t.relatives(),
                        t.portalSound(), t.ticketPos(), t.missingRespawnBlock(), t.ticketAtArrival()));
        moveAcross(arrive -> travel.travel(plan, arrive), travel, done, dimension);
        return true;
    }

    /** changeDimension 이 끝난 뒤 옛 쪽에서 부르는 훅(바닐라 FallingBlockEntity.changeDimension 의 재정의 자리). 기본은 아무것도 안 한다. */
    protected void afterChangedDimension(String from, String to) {}

    /** changeDimension 맨 앞(원천 region 스레드, 저장 데이터를 뜨기 전): 바닐라 AbstractVillager.changeDimension 의 stopTrading 자리. 기본은 아무것도 안 한다. */
    protected void beforeDimensionChange() {}

    /**
     * changeDimension 이 다 끝난 뒤(닿은 region 스레드, 도착한 엔티티에): 바닐라 ItemEntity(둘레 아이템과 합치기)·PrimedTnt(usedPortal)의 재정의가 super 뒤에
     * 하는 일. 기본은 아무것도 안 한다.
     */
    protected void afterDimensionArrival() {}

    /** 탈것과 함께 건너가는 것 하나(떠난 쪽에서 뜬 상태). 엔티티는 저장 데이터로, 플레이어는 원천 region 에서 떼어 낸 그대로 옮긴다. */
    private sealed interface Carried permits CarriedEntity, CarriedPlayer { }

    /** 떠난 엔티티: 저장 데이터·포털 대기·종류, 그리고 함께 건너가는 그 승객들(바닐라 getPassengers 순서). */
    private record CarriedEntity(NbtCompound tag, int cooldown, PortalProcessor process, String typeName,
                                 java.util.List<Carried> passengers, EntityTasks tasks,
                                 double x, double y, double z, float yRot, float xRot) implements Carried { }

    private record CarriedPlayer(Player player, double x, double y, double z, float yRot, float xRot) implements Carried { }

    /**
     * 바닐라 teleportCrossDimension 의 떠나는 쪽(원천 region 스레드): getPassengers 를 먼저 뜨고 내 탈것에서 내리고 승객을 내린 뒤,
     * 승객마다 같은 목적지로 changeDimension(엔티티는 저장 데이터를 떠서 빼고, 플레이어는 원천 region 에서 뗀다 — 떼지 못하면
     * 내려놓기만 한다). 그다음 나를 떠서 CHANGED_DIMENSION 으로 뺀다.
     */
    private CarriedEntity depart(org.domi.furnace.server.block.LevelServices.DimensionTravel travel, String targetDimension) {
        beforeDimensionChange();
        java.util.List<Rider> riders = passengers;
        stopRidingForced(this, org.domi.furnace.api.event.entity.DismountReason.DIMENSION_CHANGE);
        ejectPassengers(org.domi.furnace.api.event.entity.DismountReason.DIMENSION_CHANGE);
        java.util.List<Carried> carried = new java.util.ArrayList<>(riders.size());
        try {
            for (Rider r : riders) {
                if (r instanceof Entity e) {
                    if (!e.isRemoved() && e.level != null) carried.add(e.depart(travel, targetDimension));
                } else if (r instanceof Player p) {
                    var cp = new CarriedPlayer(p, p.x(), p.y(), p.z(), p.yaw(), p.pitch());
                    if (travel.departPassenger(p)) carried.add(cp);
                }
            }
            final NbtCompound tag = saveWithoutId(new NbtCompound());
            CarriedEntity self = new CarriedEntity(tag, portalCooldown, portalProcess, type.name(), java.util.List.copyOf(carried), apiTasks,
                    x, y, z, yRot, xRot);
            final String fromDimension = level.dimension();
            setRemoved(RemovalReason.CHANGED_DIMENSION);
            afterChangedDimension(fromDimension, targetDimension);
            return self;
        } catch (RuntimeException ex) {
            // 떼어 낸 승객 플레이어가 어느 region 에도 없는 채로 남지 않게 — 제자리 region 에 내린 채로 되돌린다
            for (Carried c : carried) forEachCarriedPlayer(c, p -> travel.returnPassenger(p, level, null));
            throw ex;
        }
    }

    /** 이 떠난 것(승객의 승객까지)에 든 플레이어마다. */
    private static void forEachCarriedPlayer(Carried c, java.util.function.Consumer<Player> f) {
        if (c instanceof CarriedPlayer cp) f.accept(cp.player());
        else if (c instanceof CarriedEntity ce) for (Carried r : ce.passengers()) forEachCarriedPlayer(r, f);
    }

    private void moveAcross(java.util.function.Consumer<java.util.function.BiConsumer<ChunkLevel, TeleportTransition>> route,
                            org.domi.furnace.server.block.LevelServices.DimensionTravel travel,
                            Runnable done, String targetDimension) {
        if (travel.frozen()) {   // 종료 저장 기준점 뒤: 떠나지 않는다(저장된 차원과 나중 차원 사이에서 둘이 되거나 사라지지 않게)
            if (done != null) done.run();
            return;
        }
        final double ox = x, oz = z;
        // 떠나서 도착(또는 되돌림 작업 넣기)까지 원천 월드가 센다 — 종료 저장 기준점이 차원·관문 이동 모두 끝나기를 기다린다
        travel.departing();
        final CarriedEntity self;
        try {
            self = depart(travel, targetDimension);
        } catch (RuntimeException ex) {
            travel.settled();
            EntityTasks t = apiTasks;
            if (t != null && isRemoved()) t.retire();   // 빠진 뒤 던졌다 — 이어 받을 엔티티가 없다
            throw ex;
        }
        final java.util.concurrent.atomic.AtomicBoolean called = new java.util.concurrent.atomic.AtomicBoolean();
        try {
            route.accept((target, t) -> {
                if (!called.compareAndSet(false, true)) return;
                try {
                    if (target == null || t == null) {   // 갈 곳이 없다 — 원래 자리에 승객째 되살린다
                        travel.runAtSource(floor(ox), floor(oz), src -> restore(src, self, travel));
                    } else {
                        // 바닐라 teleportCrossDimension: 새 엔티티를 만들었으면 닿은 레벨만 resetEmptyTime. 되살림은 부르지 않는다
                        if (arrive(target, t, travel, self) != null) target.resetEmptyTime();
                    }
                } finally {
                    travel.settled();
                    if (done != null) done.run();
                }
            });
        } catch (RuntimeException ex) {
            // 목적지 찾기를 시작하다 던졌다(도착 콜백 전) — 승객째 원래 자리에 되살리고 위로 올린다
            if (called.compareAndSet(false, true)) {
                try {
                    travel.runAtSource(floor(ox), floor(oz), src -> restore(src, self, travel));
                } finally {
                    travel.settled();
                    if (done != null) done.run();
                }
            }
            throw ex;
        }
    }

    /**
     * 바닐라 teleportCrossDimension 의 도착 쪽(목적 레벨 스레드): 승객이 먼저 제 전이(calculatePassengerTransition)로 건너가고(승객의 승객도 같은 순서), 같은
     * 종류를 새로 만들어 저장 데이터를 옮겨 놓고 넣은 뒤, 건너간 승객을 startRiding(새 탈것, true)로 다시 태우고 도착 뒤 처리(포털 티켓)를 한다.
     * 승객 플레이어는 연결이 차원 이동 패킷을 보내고 목적 region 에 편입될 때 다시 탄다. 만들지 못하면 null(승객은 내린 채로 건너간다).
     */
    private static Entity arrive(ChunkLevel target, TeleportTransition t, org.domi.furnace.server.block.LevelServices.DimensionTravel travel,
                                 CarriedEntity c) {
        Entity e = null;
        try {
            java.util.List<Entity> riders = new java.util.ArrayList<>(c.passengers().size());
            for (Carried r : c.passengers()) {
                if (!(r instanceof CarriedEntity ce)) continue;
                try {   // 승객 하나가 실패해도 나머지(와 그 안의 플레이어)는 건너간다 — arrive 가 제 플레이어를 꼭 보낸다
                    Entity n = arrive(target, t.forPassenger(c.x(), c.y(), c.z(), c.yRot(), c.xRot(), ce.x(), ce.y(), ce.z(), ce.yRot(), ce.xRot()), travel, ce);
                    if (n != null) riders.add(n);
                } catch (RuntimeException ex) {
                    org.slf4j.LoggerFactory.getLogger(Entity.class).error(Lang.t("portal.passenger-arrive-failed", ce.typeName()), ex);
                }
            }
            Entity made = Entities.create(target, c.typeName());
            if (made != null) {
                made.inheritApiTasks(c.tasks());   // restoreFrom 의 setHandle — 저장 데이터보다 먼저(Paper 순서)
                made.load(c.tag());
                made.portalCooldown = c.cooldown();
                made.portalProcess = c.process();
                made.teleportSetPosition(t.change(), t.relatives());
                boolean added = target.addFreshEntity(made);
                if (!added && c.tasks() != null) c.tasks().retire();   // 넣지 못했다(UUID 겹침 등) — 대기열도 끝낸다
                e = made;
                for (Entity r : riders) r.startRiding(made, true);
                target.afterDimensionTransition(t);
                if (added) made.afterDimensionArrival();
            }
            return e;
        } finally {
            retireUnclaimed(c);
            // 뗀 승객 플레이어는 무슨 일이 있어도 한 번 보낸다(탈것을 못 넣었으면 null — 태우지 않는다)
            for (Carried r : c.passengers()) {
                if (r instanceof CarriedPlayer p) {
                    travel.arrivePassenger(p.player(), target, t.forPassenger(c.x(), c.y(), c.z(), c.yRot(), c.xRot(), p.x(), p.y(), p.z(), p.yRot(), p.xRot()), e);
                }
            }
        }
    }

    /** 바로 탄 승객 중 플레이어(승객의 승객 쪽 플레이어는 그 승객의 arrive/restore 가 맡는다). */
    private static java.util.List<Player> carriedPlayers(CarriedEntity c) {
        java.util.List<Player> out = new java.util.ArrayList<>(0);
        for (Carried r : c.passengers()) if (r instanceof CarriedPlayer cp) out.add(cp.player());
        return out;
    }

    /** 갈 곳이 없을 때(원천 레벨 스레드): 승객부터 원래 자리에 되살리고 나를 되살린 뒤 다시 태운다(바닐라는 목적지가 없으면 아무 일도 없다). */
    private static Entity restore(ChunkLevel src, CarriedEntity c, org.domi.furnace.server.block.LevelServices.DimensionTravel travel) {
        java.util.List<Player> players = carriedPlayers(c);
        Entity back = null;
        try {
            java.util.List<Entity> riders = new java.util.ArrayList<>(c.passengers().size());
            for (Carried r : c.passengers()) {
                if (!(r instanceof CarriedEntity ce)) continue;
                try {
                    Entity n = restore(src, ce, travel);
                    if (n != null) riders.add(n);
                } catch (RuntimeException ex) {
                    org.slf4j.LoggerFactory.getLogger(Entity.class).error(Lang.t("portal.passenger-revive-failed", ce.typeName()), ex);
                }
            }
            Entity made = Entities.create(src, c.typeName());
            if (made != null) {
                made.inheritApiTasks(c.tasks());
                made.load(c.tag());
                made.portalCooldown = c.cooldown();
                made.portalProcess = c.process();
                if (!src.addFreshEntity(made) && c.tasks() != null) c.tasks().retire();
                back = made;
                for (Entity r : riders) r.startRiding(made, true);
            }
            return back;
        } finally {
            retireUnclaimed(c);
            for (Player p : players) travel.returnPassenger(p, src, back);
        }
    }

    /**
     * 떠난 엔티티의 플러그인 대기열을 새 엔티티가 이어 받지 못했으면(종류를 못 만들었거나 도중에 던졌다) 여기서 끝낸다 — 옛 엔티티는 CHANGED_DIMENSION 으로
     * 빠질 때 retire 하지 않았다. 이어 받은 뒤 넣기에 실패한 경우는 addFreshEntity 가 이미 retire 했다.
     */
    private static void retireUnclaimed(CarriedEntity c) {
        EntityTasks t = c.tasks();
        if (t != null && !(t.owner() instanceof Entity e && e.apiTasks == t && !e.isRemoved())) t.retire();
    }

    /**
     * changeDimension: 같은 차원이면 제자리 이동, 다른 차원이면 같은 종류를 새로 만들어 저장 데이터를 옮기고(restoreFrom) 이쪽은
     * CHANGED_DIMENSION 으로 뺀다. 목적 레벨을 같은 스레드에서 쓸 수 있을 때(시험 레벨)의 경로. 바닐라처럼 승객(엔티티)을 먼저 같은 목적지로
     * 보내고 새 탈것에 강제로 다시 태운다. 플레이어 승객은 이 경로에 연결이 없어 내려놓기만 한다.
     */
    public Entity changeDimension(TeleportTransition t) { return changeDimension(t, false); }

    /** 이 객체를 다른 차원으로 보낸 이동. 보던 관전자가 따라간다(1.21.8 teleportSpectators). */
    private volatile TeleportTransition movedBy;

    public TeleportTransition movedBy() { return movedBy; }

    private Entity changeDimension(TeleportTransition t, boolean asPassenger) {
        if (isRemoved()) return null;
        ChunkLevel target = t.newLevel();
        if (target == level) {
            teleportSameDimension(t, asPassenger);
            target.afterDimensionTransition(t);
            return this;
        }
        beforeDimensionChange();
        java.util.List<Rider> riders = passengers;
        if (!asPassenger) stopRidingForced(this, org.domi.furnace.api.event.entity.DismountReason.DIMENSION_CHANGE);
        ejectPassengers(org.domi.furnace.api.event.entity.DismountReason.DIMENSION_CHANGE);
        java.util.List<Entity> moved = new java.util.ArrayList<>(riders.size());
        for (Rider r : riders) {
            if (r instanceof Entity pe) {
                Entity n = pe.changeDimension(t.forPassenger(x, y, z, yRot, xRot, pe.x(), pe.y(), pe.z(), pe.yRot(), pe.xRot()), true);
                if (n != null) moved.add(n);
            }
        }
        Entity e = Entities.create(target, type.name());
        if (e == null) return null;
        e.restoreFrom(this);
        movedBy = t;
        setRemoved(RemovalReason.CHANGED_DIMENSION);
        afterChangedDimension(level.dimension(), target.dimension());
        e.teleportSetPosition(t.change(), t.relatives());
        if (!target.addFreshEntity(e)) {
            EntityTasks tasks = e.apiTasks;
            if (tasks != null) tasks.retire();   // 넣지 못했다 — 이어 받은 대기열도 끝낸다
        }
        for (Entity n : moved) n.startRiding(e, true);
        target.resetEmptyTime();
        target.afterDimensionTransition(t);
        e.afterDimensionArrival();
        return e;
    }

    /** restoreFrom: 저장 데이터·UUID·포털 상태를 그대로 옮긴다. */
    protected void restoreFrom(Entity old) {
        inheritApiTasks(old.apiTasks);   // Paper: bukkitEntity.setHandle(this) 가 맨 앞
        NbtCompound tag = old.saveWithoutId(new NbtCompound());
        load(tag);
        portalCooldown = old.portalCooldown;
        portalProcess = old.portalProcess;
    }

    public void checkBelowWorld() {
        var rules = level.toggles();   // Paper Entity.checkBelowWorld(월드별 허공 피해 켬·최소 높이 오프셋)
        if (rules.voidEnabled() && y < level.minBuildHeight() + rules.voidOffset()) onBelowWorld();
        else if (level.dimensionType().hasCeiling() && aboveRoof(level.game(), y)) onBelowWorld();
    }

    /** furnace.yml nether-roof: 천장 있는 월드에서 이 높이부터 허공처럼 다룬다(Paper nether-ceiling-void-damage-height). */
    public static boolean aboveRoof(org.domi.furnace.server.config.game.GameValues game, double y) {
        int from = game.i(org.domi.furnace.server.config.game.GameKeys.NETHER_ROOF_DAMAGE);
        return from >= 0 && y >= from;
    }

    protected void onBelowWorld() { discard(org.domi.furnace.api.event.entity.EntityRemoveEvent.Cause.OUT_OF_WORLD); }

    /** Paper Entity.lastLavaContact: 마지막 유체 훑기에서 닿은 용암 칸(훑는 순서로 마지막), 용암 밖이면 null. 용암 피해의 블록이다. */
    private Pos lastLavaContact;

    /** 플러그인(NMS shim)용 lastLavaContact 읽기·쓰기. 소유 region 스레드만. */
    public Pos lastLavaContactPos() { return lastLavaContact; }

    public void setLastLavaContactPos(Pos p) { lastLavaContact = p; }

    public void lavaIgnite() {
        if (!fireImmune()) {
            // Paper: 생물이 아직 불붙지 않았으면 EntityCombustByBlockEvent(용암 칸, 15초), 아니면 이벤트 없이 15초
            if (this instanceof LivingEntity && remainingFireTicks <= 0) {
                float d = Combust.event(level, this, 15.0F, null, lastLavaContact, true);
                if (!Float.isNaN(d)) igniteForSeconds(d, false);
            } else {
                igniteForSeconds(15.0F, false);
            }
        }
    }

    public void lavaHurt() {
        if (!fireImmune()) {
            // Paper: lava().directBlock(level, lastLavaContact) — 칸을 모르면(용암 가마솥) 블록 없는 EntityDamageByBlockEvent
            boolean hurt = lastLavaContact == null ? hurt(Damage.LAVA, 4.0F)
                    : org.domi.furnace.server.entity.damage.DamageContext.run(org.domi.furnace.server.entity.damage.DamageContext.Extras.block(lastLavaContact), () -> hurt(Damage.LAVA, 4.0F));
            if (hurt && shouldPlayLavaHurtSound() && !isSilent()) playSound("minecraft:entity.generic.burn", 0.4F, 2.0F + random.nextFloat() * 0.4F);
        }
    }

    /** 용암에 다쳤을 때 타는 소리를 내는가. 떨어진 아이템은 덜 자주 낸다. */
    protected boolean shouldPlayLavaHurtSound() { return true; }

    /** Paper igniteForSeconds(초): EntityCombustEvent(블록·엔티티 없는 것)를 부르고, 취소가 아니면 그 시간만큼 붙인다. */
    public final void igniteForSeconds(float seconds) { igniteForSeconds(seconds, true); }

    /** Paper igniteForSeconds(초, callEvent): callEvent 가 거짓이면 이미 이벤트를 부른 자리다. */
    public final void igniteForSeconds(float seconds, boolean callEvent) {
        if (callEvent) {
            seconds = Combust.event(level, this, seconds, null, null, false);
            if (Float.isNaN(seconds)) return;
        }
        igniteForTicks(floor(seconds * 20.0F));
    }

    public void igniteForTicks(int ticks) {
        if (remainingFireTicks < ticks) setRemainingFireTicks(ticks);
        if (!freezeLocked && getTicksFrozen() > 0) setTicksFrozen(0);   // clearFreeze
    }

    public void setRemainingFireTicks(int t) { remainingFireTicks = fireTicksChange(this, level == null ? null : level.gameEvents(), remainingFireTicks, t, fireImmune()); }

    /** 저절로 줄어드는 것(-1, 불 면역이면 -4)과 안 타는 값끼리의 변화는 빼고 플러그인 EntityFireTicksChangeEvent 를 거친다. */
    static int fireTicksChange(Object holder, org.domi.furnace.server.plugin.GameEvents events, int old, int t, boolean immune) {
        if (events == null || t == old || t == old - 1 || (immune && t == old - 4) || (t <= 0 && old <= 0)) return t;
        return events.fireTicksChange(holder, old, t);
    }

    public int remainingFireTicks() { return remainingFireTicks; }

    public void clearFire() { setRemainingFireTicks(0); }

    /** extinguishFire: 타고 있었으면 소리를 내고 끈다. */
    public void extinguishFire() {
        if (isOnFire()) playEntityOnFireExtinguishedSound();
        clearFire();
    }

    public boolean isOnFire() { return !fireImmune() && remainingFireTicks > 0; }

    /** Pose 번호(net.minecraft.world.entity.Pose 순서). */
    public static final int POSE_STANDING = 0, POSE_FALL_FLYING = 1, POSE_SLEEPING = 2, POSE_SWIMMING = 3, POSE_SPIN_ATTACK = 4, POSE_CROUCHING = 5,
            POSE_LONG_JUMPING = 6, POSE_DYING = 7, POSE_CROAKING = 8, POSE_USING_TONGUE = 9, POSE_SITTING = 10, POSE_ROARING = 11, POSE_SNIFFING = 12,
            POSE_EMERGING = 13, POSE_DIGGING = 14, POSE_SLIDING = 15, POSE_SHOOTING = 16, POSE_INHALING = 17;

    public int getPose() { return (Integer) entityData.get(DATA_POSE); }

    /** Entity.isCrouching: 자세가 웅크리기다(여우는 제 표지). */
    public boolean isCrouching() { return getPose() == POSE_CROUCHING; }

    /**
     * Paper {@code Entity.fixedPose}: 참이면 {@link #setPose} 가 자세를 바꾸지 않는다(플러그인 setPose(pose, true) — AI·서버도 못 바꾼다). 저장하지 않는다.
     */
    public boolean fixedPose;

    /**
     * Paper setPose: 고정 자세면 그대로, 같은 자세면 아무것도 하지 않고, 아니면 플러그인 EntityPoseChangeEvent(취소 없음)를 낸 뒤 바꾼다.
     * 구조물 생성 중 몹(DetachedMobLevel — Paper {@code generation})은 이벤트가 없다.
     */
    public void setPose(int pose) {
        if (fixedPose || pose == getPose()) return;
        if (level != null) level.gameEvents().entityPoseChange(this, pose);
        entityData.set(DATA_POSE, pose);
    }

    private static final int FLAG_SPRINTING = 3;

    public boolean isSprinting() { return ((Byte) entityData.get(DATA_SHARED_FLAGS) & 1 << FLAG_SPRINTING) != 0; }

    public void setSprinting(boolean v) { setSharedFlag(FLAG_SPRINTING, v); }

    private static final int FLAG_INVISIBLE = 5;

    public boolean isInvisible() { return ((Byte) entityData.get(DATA_SHARED_FLAGS) & 1 << FLAG_INVISIBLE) != 0; }

    public void setInvisible(boolean v) { if (!persistentInvisibility) setSharedFlag(FLAG_INVISIBLE, v); }

    /** Paper Entity.persistentInvisibility(NBT Bukkit.invisible): 플러그인이 정한 투명 — 켜져 있으면 setInvisible(상태 효과 갱신)이 비트를 바꾸지 않는다. */
    public boolean persistentInvisibility;

    /** Paper Entity.persist(NBT Bukkit.persist): false 면 청크와 함께 저장하지 않는다. */
    public boolean persist = true;

    /** Paper Entity.freezeLocked(NBT Paper.FreezeLock): 언 틱을 가루눈·불·시간이 바꾸지 않는다. */
    public boolean freezeLocked;

    /** Paper CraftEntity#setInvisible: 고정 값을 바꾸고 비트를 그대로 넣는다. */
    public void setInvisibleFixed(boolean v) {
        persistentInvisibility = v;
        setSharedFlag(FLAG_INVISIBLE, v);
    }

    private static final int FLAG_SWIMMING = 4;

    public boolean isSwimming() { return ((Byte) entityData.get(DATA_SHARED_FLAGS) & 1 << FLAG_SWIMMING) != 0; }

    public void setSwimming(boolean v) {
        // Paper Entity.setSwimming: 살아 있는 개체의 값이 바뀔 때만 EntityToggleSwimEvent, 취소하면 그대로
        if (level != null && this instanceof LivingEntity && isSwimming() != v && !level.gameEvents().entityToggleSwim(this, v)) return;
        setSharedFlag(FLAG_SWIMMING, v);
    }

    private static final int FLAG_FALL_FLYING = 7;

    /** 공유 깃발 7(겉날개 활공 — Paper LivingEntity#isGliding). */
    public boolean isFallFlyingFlag() { return ((Byte) entityData.get(DATA_SHARED_FLAGS) & 1 << FLAG_FALL_FLYING) != 0; }

    public void setFallFlyingFlag(boolean v) { setSharedFlag(FLAG_FALL_FLYING, v); }

    /**
     * Entity.updateSwimming: 헤엄 중이면 질주·물에 닿음·탈것 없음이 이어지는 동안, 아니면 질주하며 물속(눈이 물 아래)이고
     * 탈것이 없고 발 칸이 물일 때 시작한다(몹은 대개 질주하지 않아 항상 거짓). 헤엄 자세 전환은 몹에게 없다(Player 쪽 PlayerPose).
     */
    protected void updateSwimming() {
        if (isSwimming()) setSwimming(isSprinting() && isInWater() && !isPassenger());
        else setSwimming(isSprinting() && wasEyeInWater && isInWater() && !isPassenger() && level.isWaterAt(blockPosition()));
    }

    /** setSharedFlagOnFire: 불 표시는 실제 불 또는 HasVisualFire. */
    public void setSharedFlagOnFire(boolean on) { setSharedFlag(FLAG_ONFIRE, on || hasVisualFire); }

    private static final int FLAG_GLOWING = 6;
    /** Entity.hasGlowingTag(NBT "Glowing"). */
    private boolean hasGlowingTag;
    /** Entity.hasVisualFire(NBT "HasVisualFire"): 불 없이 불붙은 모습. */
    private boolean hasVisualFire;

    public final boolean hasGlowingTag() { return hasGlowingTag; }

    /** setGlowingTag: 공유 플래그 6 = isCurrentlyGlowing(). */
    public final void setGlowingTag(boolean v) {
        hasGlowingTag = v;
        setSharedFlag(FLAG_GLOWING, isCurrentlyGlowing());
    }

    /** isCurrentlyGlowing(서버): 태그 값. LivingEntity 는 발광 효과도 본다. */
    public boolean isCurrentlyGlowing() { return hasGlowingTag; }

    protected boolean getSharedFlag(int flag) { return ((Byte) entityData.get(DATA_SHARED_FLAGS) & 1 << flag) != 0; }

    /** checkFallDistanceAccumulation: 천천히 내려가는 중이면(y 속도 > -0.5) 낙하 거리를 1 까지만 둔다. */
    protected void checkSlowFallDistance() {
        if (vy() > -0.5 && fallDistance > 1.0) fallDistance = 1.0;
    }

    /** 공유 플래그 바이트 전체(바닐라 DATA_SHARED_FLAGS — 호환 계층의 모습 읽기). */
    public final byte sharedFlagsByte() { return (Byte) entityData.get(DATA_SHARED_FLAGS); }

    /** LivingEntity.updateGlowingStatus 용. */
    protected final void syncGlowingFlag() {
        boolean g = isCurrentlyGlowing();
        if (getSharedFlag(FLAG_GLOWING) != g) setSharedFlag(FLAG_GLOWING, g);
    }

    public boolean hasVisualFire() { return hasVisualFire; }

    public void setHasVisualFire(boolean v) { hasVisualFire = v; }

    protected void setSharedFlag(int flag, boolean on) {
        byte b = (Byte) entityData.get(DATA_SHARED_FLAGS);
        entityData.set(DATA_SHARED_FLAGS, (byte) (on ? b | 1 << flag : b & ~(1 << flag)));
    }

    /**
     * hurt(source, amount): 피해를 받았는가. 바닐라 {@code Entity#hurt} 가상 호출 자리의 입구 — 플러그인 하위 클래스가 재정의했으면(T-237) 그것을,
     * 아니면 {@link #hurtBody}. 하위 클래스는 몸통({@code hurtBody}·{@link #hurtByBody}·{@link #hurtByViaBody})을 덮는다.
     */
    public final boolean hurt(Damage source, float amount) {
        return hurtHooked() ? overrides.hurt(source, amount, null, null, null) : hurtBody(source, amount);
    }

    /** 기본 엔티티는 무적 검사만 하고 받지 않는다. */
    protected boolean hurtBody(Damage source, float amount) {
        return !isInvulnerableTo(source) && false;
    }

    /** 서버 기본 피해 몸통을 걸개 없이 도는 중(플러그인 재정의 안의 {@code super.hurt}) — 몸통 안의 입구 호출이 걸개로 되돌아가지 않게. */
    private int hurtDefaultDepth;

    /** 이 피해 입구가 플러그인 재정의로 가는가(T-237). */
    protected final boolean hurtHooked() {
        var o = overrides;
        return o != null && hurtDefaultDepth == 0 && o.has(EntityHooks.HURT);
    }

    /**
     * 플러그인 재정의 안의 {@code super.hurt(source, amount)}(T-237): 걸개 없이 서버 피해를 한 번 돈다. 위치가 있으면 생물은 {@code hurtBySource}(바닐라 /damage 와 같은 길),
     * 그 밖에는 직접 엔티티가 있으면 {@link #hurtByVia}, 때린 쪽이 있으면 {@link #hurtBy}, 없으면 {@link #hurt}. 주인 region 스레드.
     */
    public final boolean hurtDefault(Damage source, float amount, Targetable attacker, Entity direct, org.domi.furnace.server.entity.damage.DamageSource positioned) {
        hurtDefaultDepth++;
        try {
            if (positioned != null && positioned.position() != null && this instanceof LivingEntity le) return le.hurtBySource(positioned, amount);
            if (direct != null) return hurtByVia(source, amount, attacker, direct);
            if (attacker != null) return hurtBy(source, amount, attacker);
            return hurt(source, amount);
        } finally {
            hurtDefaultDepth--;
        }
    }

    /** 이 피해가 통하지 않는가. 비생물은 기본 규칙 그대로이고 생물이 마법 부여 면역을 더한다. */
    public boolean isInvulnerableTo(Damage source) { return isInvulnerableToBase(source); }

    /** Entity.isInvulnerableToBase: 빠졌거나, 무적(우회 태그·창조 모드 플레이어의 직접 공격이 아님)이거나, 불 피해에 불 면역이거나, 낙하(#is_fall) 피해에 #fall_damage_immune 종류. */
    protected final boolean isInvulnerableToBase(Damage source) {
        return isRemoved() || invulnerable && !source.bypassesInvulnerability() && !source.creativeSource() || source.fire() && fireImmune()
                || typeInTag("minecraft:fall_damage_immune") && org.domi.furnace.server.entity.damage.DamageType.keyHasTag(source.type(), "is_fall");
    }

    /** markHurt: 다음 추적 갱신에서 속도를 바로 보낸다. */
    public void markHurt() { hurtMarked = true; }

    /** 때린 쪽이 있는 피해(플레이어가 액자·그림을 칠 때)의 입구 — 걸개는 {@link #hurt} 와 같다. */
    public final boolean hurtBy(Damage source, float amount, Targetable attacker) {
        return hurtHooked() ? overrides.hurt(source, amount, attacker, null, null) : hurtByBody(source, amount, attacker);
    }

    /** 기본은 hurt. */
    protected boolean hurtByBody(Damage source, float amount, Targetable attacker) { return hurt(source, amount); }

    /**
     * Paper CraftEventFactory.handleNonLivingEntityDamageEvent: 생물이 아닌 엔티티 피해 이벤트(BASE 하나)를 부르고, 취소됐거나
     * (cancelOnZero 이고 처리기 뒤 피해가 0)이면 true. startCancelled 면 처음부터 취소된 채로 부른다(Paper 보이지 않는 갑옷 거치대).
     * 직접 엔티티는 부른 쪽이 DamageContext 로 건 것, 없으면 원인 엔티티.
     */
    protected final boolean nonLivingDamageCancelled(Damage source, float amount, Targetable attacker, boolean cancelOnZero, boolean startCancelled) {
        if (level == null) return startCancelled;
        Rider causing = attacker instanceof Rider r ? r : null;
        Rider direct = this instanceof LivingEntity le && le.directCause() != null ? le.directCause() : causing;
        float d = level.gameEvents().nonLivingDamage(this, source.type(), amount, causing, direct, startCancelled);
        if (Float.isNaN(d)) lastDamageCancelled = true;
        return Float.isNaN(d) || cancelOnZero && d == 0.0F;
    }

    /** 직접 원인 엔티티(투사체)가 있는 피해의 입구 — 걸개는 {@link #hurt} 와 같다. */
    public final boolean hurtByVia(Damage source, float amount, Targetable attacker, Entity direct) {
        return hurtHooked() ? overrides.hurt(source, amount, attacker, direct, null) : hurtByViaBody(source, amount, attacker, direct);
    }

    /** 기본은 hurtBy(직접 원인을 보는 엔티티가 재정의). */
    protected boolean hurtByViaBody(Damage source, float amount, Targetable attacker, Entity direct) { return hurtBy(source, amount, attacker); }

    /**
     * Entity.isAttackable: 플레이어 공격(Player.attack)이 먼저 이것을 보고, 거짓이면 쿨다운·소리·소모 없이 그대로 끝난다.
     * 바닐라는 경험치 구슬·아이템·떨어지는 블록·끝의 눈·폭죽·화살(튕길 수 있는 투사체 제외)만 거짓이다.
     */
    public boolean isAttackable() { return true; }

    /** Entity.skipAttackInteraction: true 면 일반 공격 피해 대신 이 엔티티가 직접 처리한다(액자·그림). */
    public boolean skipAttackInteraction(Player attacker) { return false; }

    /** 플레이어가 이 엔티티를 보게 됐다/보지 않게 됐다(보스 바 등). */
    public void onStartSeenBy(Player p) {}

    public void onStopSeenBy(Player p) {}

    /** Entity.thunderHit: 번개에 맞으면 불이 붙고(이미 붙었으면 시간 연장) 5 피해. */
    public void thunderHit(ChunkLevel level, LightningBolt bolt) {
        remainingFireTicks++;
        if (remainingFireTicks == 0) {
            // Paper EntityCombustByEntityEvent(번개, 8초): 취소면 +1 을 되돌린다
            float d = Combust.event(level, this, 8.0F, bolt, null, false);
            if (Float.isNaN(d)) setRemainingFireTicks(remainingFireTicks - 1);
            else igniteForSeconds(d, false);
        }
        org.domi.furnace.server.entity.damage.DamageContext.run(org.domi.furnace.server.entity.damage.DamageContext.Extras.damager(bolt), () -> hurt(new Damage("lightning_bolt", false, false, false), 5.0F));   // Paper customEventDamager(번개)
    }

    /** causeFallDamage: 기본 엔티티는 낙하 피해를 받지 않고, 승객에게 넘긴다(fall_damage_immune 종류는 넘기지 않는다). */
    public boolean causeFallDamage(double distance, float multiplier, Damage source) {
        if (typeInTag("minecraft:fall_damage_immune")) return false;
        if (!passengers.isEmpty()) for (Rider r : passengers) {
            if (r instanceof Entity e) e.causeFallDamage(distance, multiplier, source);
            else if (r instanceof Player p) p.causeFallDamageAsPassenger(distance, multiplier, source);
        }
        return false;
    }

    // ------------------------------------------------------------------ 엔티티끼리 밀기(Entity.push)

    /** isPushable: 다른 엔티티가 밀 수 있다(기본 아니오). */
    public boolean isPushable() { return false; }

    /**
     * canBeCollidedWith: 다른 엔티티가 올라서고 부딪히는 단단한 몸(바닐라 1.21.1: 배·셜커). 덮어쓰는 종류는 HardCollider 를 달아야 한다 —
     * 충돌 후보 훑기가 그 구역 목록만 본다(HardColliderTest 가 확인).
     */
    public boolean canBeCollidedWith() { return false; }

    /** canCollideWith(other): 상대가 단단하고 같은 탈것 무리가 아니면 부딪힌다. 배·수레(canVehicleCollide)·윈드 차지가 덮어쓴다. */
    public boolean canCollideWith(Entity other) { return other.canBeCollidedWith() && !isPassengerOfSameVehicle(other); }

    /** canCollideWith(플레이어): 플레이어는 canBeCollidedWith 가 거짓이라 기본은 거짓. 배·수레는 밀 수 있는 플레이어에 막힌다. */
    public boolean canCollideWithPlayer(Player p) { return false; }

    /** canCollideWith 가 상대의 canBeCollidedWith 가 참일 때만 참일 수 있는가(배·수레만 아니다) — 충돌 후보를 HardCollider 만 훑는다. */
    public boolean collidesOnlyWithHardColliders() { return true; }

    /** 월드에 들어왔다고 알렸는가(EntityAddToWorldEvent·EntityRemoveFromWorldEvent 를 짝 맞춘다). region 을 넘어도 그대로. */
    public boolean worldKnown;

    /** 스폰 이벤트를 부르는 중(월드에 넣기 전): Paper 처럼 그동안 isValid·isInWorld 는 거짓이다. */
    public boolean spawnPending;

    /** Paper spawnAtLocation(ItemEntity): EntityDropItemEvent 를 거쳐 넣는다. 취소면 null. */
    public ItemEntity dropItemEntity(ItemEntity item) {
        if (!level.gameEvents().entityDropItem(this, item)) return null;
        level.addFreshEntity(item);
        return item;
    }

    /** push(dx, dy, dz): 속도에 더하고 이번 갱신을 앞당긴다. */
    public void push(double dx, double dy, double dz) {
        setDeltaMovement(vx + dx, vy + dy, vz + dz);
        hasImpulse = true;
    }

    /** Paper push(dx, dy, dz, pusher): 때려서 미는 것 — 앞에서 EntityPushedByEntityAttackEvent(벡터를 바꾸거나 취소할 수 있다). */
    public void pushBy(double dx, double dy, double dz, Rider pusher) {
        double[] k = level.gameEvents().entityPushedByAttack(this, pusher, new double[] {dx, dy, dz});
        if (k != null) push(k[0], k[1], k[2]);
    }

    /** push(entity): 같은 탈것이 아니고 둘 다 물리가 있으면 가로로 서로 민다(가까울수록 세게, 0.05 배). */
    public void push(Entity e) {
        if (isPassengerOfSameVehicle(e) || e.noPhysics || noPhysics) return;
        if (level.game().bool(org.domi.furnace.server.config.game.GameKeys.ONLY_PLAYERS_COLLIDE)) return;   // 둘 다 플레이어가 아니다(플레이어는 pushByPlayer)
        double dx = e.x - x, dz = e.z - z;
        double d = Math.max(Math.abs(dx), Math.abs(dz));
        if (d >= 0.01F) {
            d = Math.sqrt(d);
            dx /= d;
            dz /= d;
            double f = 1.0 / d;
            if (f > 1.0) f = 1.0;
            dx *= f;
            dz *= f;
            dx *= 0.05F;
            dz *= 0.05F;
            if (!isVehicle() && isPushable()) push(-dx, 0.0, -dz);
            if (!e.isVehicle() && e.isPushable()) e.push(dx, 0.0, dz);
        }
    }

    /**
     * 플레이어와 서로 미는 Entity.push: 내 몫과 플레이어 몫(서버 속도 그림자에 더함).
     * 바닐라 push(other) 의 this=플레이어, other=나.
     */
    public void pushByPlayer(Player p) {
        if (isPassengerOfSameVehicle(p) || noPhysics) return;
        double dx = x - p.x(), dz = z - p.z();
        double d = Math.max(Math.abs(dx), Math.abs(dz));
        if (d >= 0.01F) {
            d = Math.sqrt(d);
            dx /= d;
            dz /= d;
            double f = 1.0 / d;
            if (f > 1.0) f = 1.0;
            dx *= f;
            dz *= f;
            dx *= 0.05F;
            dz *= 0.05F;
            if (!isVehicle() && isPushable()) push(dx, 0.0, dz);
            if (p.isPushableByEntities()) p.addDeltaMovement(-dx, 0.0, -dz);   // 플레이어 몫: 서버 속도 그림자에 더한다(패킷 없음)
        }
    }

    /** Entity.getTeam: 점수판 이름(UUID 문자열)이 든 팀. 팀이 하나도 없으면 락 없이 null. */
    public org.domi.furnace.server.scores.PlayerTeam getTeam() {
        var b = level == null ? null : level.scoreboard();
        return b == null || !b.hasTeams() ? null : b.getPlayersTeam(uuid.toString());
    }

    public void resetFallDistance() { fallDistance = 0.0; }

    /** 소리 분류(SoundSource) — 기본 neutral, 적대 몹은 hostile. */
    public String soundSource() { return "neutral"; }

    public void playSound(String sound, float volume, float pitch) {
        if (!isSilent()) level.playSound(null, x, y, z, sound, soundSource(), volume, pitch);
    }

    // ------------------------------------------------------------------ 제거

    /** 바닐라 discard: 원인 없음(Paper 도 EntityRemoveEvent 를 내지 않는다). */
    public final void discard() { discard(null); }

    /** Paper discard(원인): DISCARDED 로 지우고, 원인이 있으면 EntityRemoveEvent. */
    public final void discard(org.domi.furnace.api.event.entity.EntityRemoveEvent.Cause cause) { remove(RemovalReason.DISCARDED, cause); }

    /** Entity.kill: KILLED 로 제거하고(Paper 원인 DEATH) entity_die 게임 이벤트. */
    public void kill() {
        remove(RemovalReason.KILLED, org.domi.furnace.api.event.entity.EntityRemoveEvent.Cause.DEATH);
        gameEvent(org.domi.furnace.server.world.gameevent.GameEvent.ENTITY_DIE);
    }

    /** 바닐라 remove(이유): 원인 없음. 덮을 때는 {@link #remove(RemovalReason, org.domi.furnace.api.event.entity.EntityRemoveEvent.Cause)} 를 덮는다. */
    public final void remove(RemovalReason reason) { remove(reason, null); }

    /** Paper remove(이유, 원인). */
    public void remove(RemovalReason reason, org.domi.furnace.api.event.entity.EntityRemoveEvent.Cause cause) { setRemoved(reason, cause); }

    /** Entity.removeAfterChangingDimensions: 차원 이동으로 빠질 때 끈 달린 것은 끈을 푼다(Leashable.dropLeash(true, false)). */
    protected void removeAfterChangingDimensions() {}

    public final void setRemoved(RemovalReason reason) { setRemoved(reason, null); }

    /**
     * Paper setRemoved(이유, 원인): 원인이 있으면 먼저 EntityRemoveEvent(취소 없음, 이미 지워졌어도 Paper 처럼 낸다)를 내고 지운다.
     * 플레이어는 이 클래스가 아니라 내지 않는다(Paper 도 ServerPlayer 는 건너뛴다).
     */
    public final void setRemoved(RemovalReason reason, org.domi.furnace.api.event.entity.EntityRemoveEvent.Cause cause) {
        if (cause != null && level != null) level.gameEvents().entityRemove(this, cause);
        if (removalReason == null) removalReason = reason;
        EntityTasks tasks = apiTasks;
        // 플러그인 EntityScheduler: 남은 작업 대신 retired. 차원 이동(CHANGED_DIMENSION)은 Paper Entity#setRemoved 처럼 retire 하지 않는다 —
        // 새로 만든 엔티티가 대기열을 이어 받는다(inheritApiTasks). 이어 받지 못하면 그 길이 retire 한다
        if (tasks != null && removalReason != RemovalReason.CHANGED_DIMENSION) tasks.retire();
        if (removalReason == RemovalReason.CHANGED_DIMENSION) removeAfterChangingDimensions();
        if (removalReason.shouldDestroy()) stopRidingForced(this, org.domi.furnace.api.event.entity.DismountReason.REMOVED);
        if (!passengers.isEmpty()) for (Rider r : passengers) stopRidingForced(r, org.domi.furnace.api.event.entity.DismountReason.VEHICLE_REMOVED);
        // 바닐라 onDestroyed → Scoreboard.entityRemoved: 죽거나 지워지면 점수와 팀에서 뺀다(차원 이동·언로드는 아님, 플레이어는 Entity 가 아니다)
        if (level != null && worldKnown && removalReason.shouldDestroy()) {
            var board = level.scoreboard();
            if (board != null) board.entityRemoved(uuid.toString());
        }
        if (level != null) level.entityRemoved(this);
        var hooks = overrides;
        if (hooks != null) hooks.removed(this);
        entityData().unwatch();   // 플러그인 칸 보기(D5): 빠진 엔티티의 사본 갱신을 멈춘다
        onRemoval(reason);
    }

    /** Entity.onRemoval: 월드에서 빠진 바로 뒤 이번에 넘어온 이유로 불린다. 종류별 뒷정리는 여기에 둔다. */
    protected void onRemoval(RemovalReason reason) {}

    // ------------------------------------------------------------------ 이동(바닐라 Entity.move)

    public static final int MOVER_SELF = 0, MOVER_PLAYER = 1, MOVER_PISTON = 2, MOVER_SHULKER_BOX = 3, MOVER_SHULKER = 4;

    /**
     * 바닐라 {@code move(MoverType, Vec3)} 의 입구: 플러그인 하위 클래스가 재정의했으면 그것(T-237), 아니면 {@link #moveBody}. 서버의 모든 이동 자리(자기 이동·피스톤·
     * 셜커 상자·셜커·탄 플레이어)가 이 이름으로 부른다. 종류별 차이는 {@link #moveBody} 를 재정의한다.
     */
    public final void move(int mover, double dx, double dy, double dz) {
        var o = overrides;
        if (o != null && o.has(EntityHooks.MOVE)) o.move(mover, dx, dy, dz);
        else moveBody(mover, dx, dy, dz);
    }

    /** 바닐라 wasOnFire: 마지막 move 가 시작할 때 불타고 있었는가. */
    public boolean wasOnFire;

    /** 바닐라 {@code Entity#move} 몸통(종류별 재정의는 이것을). */
    protected void moveBody(int mover, double dx, double dy, double dz) {
        if (noPhysics) {
            setPos(x + dx, y + dy, z + dz);
            return;
        }
        wasOnFire = isOnFire();
        // Paper EAR: 이동 값이 제 속도 그대로인가(바닐라 코드의 movement == getDeltaMovement() — 호출부가 move(SELF, vx(), vy(), vz()) 를 넘긴다)
        boolean ownVelocity = isTemporarilyActive && mover == MOVER_SELF && dx == vx && dy == vy && dz == vz;
        if (mover == MOVER_PISTON) {
            EntityActivation.immunize(this, 20);   // Paper EAR: 피스톤에 밀리면 20틱 활성(꺼져 있으면 아무것도)
            double[] lim = limitPistonMovement(dx, dy, dz);
            if (lim == null) return;
            dx = lim[0];
            dy = lim[1];
            dz = lim[2];
            // movement.equals(Vec3.ZERO): Double.compare 라 +0.0 셋일 때만
            if (Double.compare(dx, 0.0) == 0 && Double.compare(dy, 0.0) == 0 && Double.compare(dz, 0.0) == 0) return;
        }
        if (stuckX * stuckX + stuckY * stuckY + stuckZ * stuckZ > 1.0E-7) {
            dx *= stuckX;
            dy *= stuckY;
            dz *= stuckZ;
            stuckX = stuckY = stuckZ = 0.0;
            setDeltaMovement(0.0, 0.0, 0.0);
            ownVelocity = false;   // 바닐라는 movement 를 새 벡터로 바꾼다
        }
        // Paper EAR: 잠깐 깨운 비활성 엔티티는 제 속도 이동을 하지 않고 멈춘다(아이템 빼고)
        if (ownVelocity && !(this instanceof ItemEntity)) {
            setDeltaMovement(0.0, 0.0, 0.0);
            return;
        }
        double[] m = collide(dx, dy, dz);
        double mx = m[0], my = m[1], mz = m[2];
        double lenSqr = mx * mx + my * my + mz * mz;
        if (lenSqr > 1.0E-7 || dx * dx + dy * dy + dz * dz - lenSqr < 1.0E-7) {
            // 한 틱에 한 칸 넘게 떨어질 때 지나친 물·거미줄·덩굴도 낙하 거리를 끊는다
            if (fallDistance != 0.0 && lenSqr >= 1.0 && org.domi.furnace.server.block.Clip.crossesFallResetting(level, x, y, z, x + mx, y + my, z + mz)) resetFallDistance();
            addMovement(x, y, z, x + mx, y + my, z + mz, true);
            setPos(x + mx, y + my, z + mz);
        }
        boolean collX = !equalish(dx, mx), collZ = !equalish(dz, mz);
        horizontalCollision = collX || collZ;
        // 1.21.4: 세로로 움직이지 않았고 스스로 움직이는 것도 아니면(NoAI·플레이어가 모는 탈것) 세로 충돌·땅 상태를 건드리지 않는다
        if (Math.abs(dy) > 0.0 || isControlledByLocalInstance()) {
            verticalCollision = dy != my;
            verticalCollisionBelow = verticalCollision && dy < 0.0;
            onGround = verticalCollisionBelow;
            checkSupportingBlock(verticalCollisionBelow, new double[] {mx, my, mz});
        }
        minorHorizontalCollision = false;
        Pos onPos = getOnPosLegacy();
        int onState = level.getBlockState(onPos);
        // 클라이언트가 모는 것의 낙하는 이동 패킷의 onGround 로 잰다(VehicleMoves → doCheckFallDamage)
        if (!isControlledByClient()) checkFallDamage(my, onGround, onState, onPos);
        if (isRemoved()) return;
        if (horizontalCollision) setDeltaMovement(collX ? 0.0 : vx, vy, collZ ? 0.0 : vz);
        if (dy != my && isControlledByLocalInstance()) BlockBehaviors.at(level, onPos, onState).updateEntityAfterFallOn(level, this);
        if (horizontalCollision && level.gameEvents().listensVehicleBlockCollision() && isBukkitVehicle()) vehicleHitBlock(dx, dy, dz, mx, mz);
        applyMovementEmission(onPos, onState, mx, my, mz, dx, dy, dz);
        if (isRemoved()) return;
        float f = getBlockSpeedFactor();
        setDeltaMovement(vx * f, vy, vz * f);
    }

    // ------------------------------------------------------------------ 지나간 블록의 효과(바닐라 Entity.applyEffectsFromBlocks)

    private static final int MOVE_STRIDE = 7, MAX_MOVEMENTS = 100;

    /** 이번 틱의 이동(movementThisTick): 출발·도착 좌표 여섯 개와 축별로 나눌지(1.0). 거의 움직이지 않는 것은 배열을 만들지 않는다. */
    private double[] recordedMoves;
    private int recordedMoveCount;

    /** 이 엔티티가 블록의 효과를 받는가: 지워지지 않았고 물리가 있을 때. 벡스가 덮는다. */
    protected boolean isAffectedByBlocks() { return !isRemoved() && !noPhysics; }

    /** addMovementThisTick: 100개가 차면 앞의 둘을 하나(축별로 나누지 않음)로 합친다. */
    private void addMovement(double fx, double fy, double fz, double tx, double ty, double tz, boolean byAxis) {
        double[] m = recordedMoves;
        if (recordedMoveCount >= MAX_MOVEMENTS) {
            System.arraycopy(m, MOVE_STRIDE + 3, m, 3, 3);
            m[6] = 0.0;
            System.arraycopy(m, MOVE_STRIDE * 2, m, MOVE_STRIDE, (recordedMoveCount - 2) * MOVE_STRIDE);
            recordedMoveCount--;
        }
        int at = recordedMoveCount * MOVE_STRIDE;
        if (m == null) m = recordedMoves = new double[MOVE_STRIDE];
        else if (at == m.length) m = recordedMoves = java.util.Arrays.copyOf(m, at * 2);
        m[at] = fx;
        m[at + 1] = fy;
        m[at + 2] = fz;
        m[at + 3] = tx;
        m[at + 4] = ty;
        m[at + 5] = tz;
        m[at + 6] = byAxis ? 1.0 : 0.0;
        recordedMoveCount++;
    }

    /** 받아들이지 않은 이동(탈것 패킷 거절·피스톤)의 기록을 뺀다. */
    public void removeLatestMovementRecording() { if (recordedMoveCount > 0) recordedMoveCount--; }

    public void clearMovementThisTick() { recordedMoveCount = 0; }

    /** 적어 둔 이동이 지나간 블록의 효과를 받는다(마지막 도착 자리와 지금 자리가 다르면 그 사이도). 이동하는 종류는 틱마다 이동 뒤에 스스로 부른다. */
    public void applyEffectsFromBlocks() {
        int n = recordedMoveCount;
        if (n == 0) {
            applyEffectsFromBlocks(xOld, yOld, zOld, x, y, z);
            return;
        }
        int last = (n - 1) * MOVE_STRIDE;
        double lx = recordedMoves[last + 3], ly = recordedMoves[last + 4], lz = recordedMoves[last + 5];
        if ((x - lx) * (x - lx) + (y - ly) * (y - ly) + (z - lz) * (z - lz) > (double) 9.9999994E-11F) addMovement(lx, ly, lz, x, y, z, false);
        double[] m = recordedMoves;
        int count = recordedMoveCount;
        recordedMoves = null;   // 도는 동안 새로 적히는 이동과 섞이지 않게 떼어 둔다
        recordedMoveCount = 0;
        applyEffects(m, count);
    }

    /** 한 이동만 본다(적어 둔 이동은 그대로 둔다). */
    public void applyEffectsFromBlocks(double fx, double fy, double fz, double tx, double ty, double tz) {
        applyEffects(new double[] {fx, fy, fz, tx, ty, tz, 0.0}, 1);
    }

    /** 디딘 블록의 stepOn → 지나간 칸의 entityInside → 모은 효과 적용 → 비에 불 끄기. */
    private void applyEffects(double[] moves, int count) {
        if (!isAffectedByBlocks()) return;
        if (onGround) {
            Pos onPos = getOnPosLegacy();
            int onState = level.getBlockState(onPos);
            var behavior = BlockBehaviors.at(level, onPos, onState);
            var hook = org.domi.furnace.server.block.VanillaBlockHooks.of(behavior, onState);
            if (hook == null || !hook.stepOn(level, onPos, onState, this)) behavior.stepOn(level, onPos, onState, this);
        }
        boolean onFire = isOnFire(), freezing = getTicksFrozen() > 0;
        int fireBefore = remainingFireTicks;
        if (insideEffects != null) insideEffects.begin();
        checkInsideBlocks(moves, count);
        if (insideEffects != null) insideEffects.applyAndClear(this::isAlive);
        if (isInRain()) clearFire();
        if (onFire && !isOnFire() || freezing && getTicksFrozen() <= 0) playEntityOnFireExtinguishedSound();
        if (!isOnFire() && remainingFireTicks <= fireBefore) setRemainingFireTicks(-FIRE_IMMUNE_TICKS);
    }

    /** 블록·유체의 entityInside 가 효과를 맡기는 곳(처음 닿을 때 만든다). */
    private InsideBlockEffectApplier insideEffects;
    private boolean checkingInsideBlocks;
    /** 지금 보고 있는 칸의 걸음 번호(처음 만들 때 맞춘다). */
    private int insideStep;

    public InsideBlockEffectApplier insideEffects() {
        if (insideEffects == null) {
            insideEffects = new InsideBlockEffectApplier(this::applyInsideEffect);
            if (checkingInsideBlocks) {
                insideEffects.begin();
                insideEffects.advanceStep(insideStep);
            }
        }
        return insideEffects;
    }

    private void applyInsideEffect(InsideBlockEffectApplier.Type type, Pos at) {
        switch (type) {
            case FREEZE -> {
                setIsInPowderSnow(true);
                if (canFreeze() && !freezeLocked) setTicksFrozen(Math.min(TICKS_REQUIRED_TO_FREEZE, getTicksFrozen() + 1));
            }
            case FIRE_IGNITE -> org.domi.furnace.server.block.types.BaseFireBlock.fireIgnite(level, this, at);
            case LAVA_IGNITE -> lavaIgnite();
            case EXTINGUISH -> clearFire();
        }
    }

    /** 바닐라 Entity.pistonDeltas·pistonDeltasGameTime: 한 게임 틱에 피스톤이 한 축으로 미는 총량을 ±0.51 로 묶는다. */
    private final double[] pistonDeltas = new double[3];
    private long pistonDeltasGameTime;

    /** limitPistonMovement: 한 축만 본다(x → y → z 순). 남은 양이 1e-5 이하면 null(=Vec3.ZERO, 움직이지 않음). */
    private double[] limitPistonMovement(double dx, double dy, double dz) {
        if (dx * dx + dy * dy + dz * dz <= 1.0E-7) return new double[] {dx, dy, dz};
        long t = level.gameTime();
        if (t != pistonDeltasGameTime) {
            java.util.Arrays.fill(pistonDeltas, 0.0);
            pistonDeltasGameTime = t;
        }
        int axis;
        double d;
        if (dx != 0.0) { axis = 0; d = dx; }
        else if (dy != 0.0) { axis = 1; d = dy; }
        else if (dz != 0.0) { axis = 2; d = dz; }
        else return null;
        double c = Math.clamp(d + pistonDeltas[axis], -0.51, 0.51);
        double m = c - pistonDeltas[axis];
        pistonDeltas[axis] = c;
        if (Math.abs(m) <= 1.0E-5F) return null;
        return new double[] {axis == 0 ? m : 0.0, axis == 1 ? m : 0.0, axis == 2 ? m : 0.0};
    }

    /** mainSupportingBlockPos(없으면 null). */
    public Pos supportingBlockPos() { return supportingBlock; }

    /** isSupportedBy: mainSupportingBlockPos 가 그 칸인가. */
    public boolean isSupportedBy(Pos pos) { return supportingBlock != null && supportingBlock.equals(pos); }

    /** getPistonPushReaction 이 IGNORE 인가(구름·표시·상호작용·마커·불길한 아이템 생성기·마커 갑옷 거치대). 기본 NORMAL. */
    public boolean ignoresPistonPush() { return false; }

    // ------------------------------------------------------------------ 이동 방출(바닐라 Entity.move 의 MovementEmission 부분)

    /** moveDist·flyDist, nextStep. */
    public float moveDist, flyDist;
    protected float nextStep = 1.0F;

    /** Entity.MovementEmission: 소리·게임 이벤트를 내는가. */
    public enum MovementEmission {
        NONE(false, false), SOUNDS(true, false), EVENTS(false, true), ALL(true, true);

        final boolean sounds, events;

        MovementEmission(boolean sounds, boolean events) {
            this.sounds = sounds;
            this.events = events;
        }

        public boolean emitsAnything() { return sounds || events; }

        public boolean emitsEvents() { return events; }

        public boolean emitsSounds() { return sounds; }
    }

    /**
     * getMovementEmission: 바닐라 기본은 ALL 이지만 여기서는 비생물(아이템·투사체·수레 등)이 대부분 NONE/EVENTS 라 기본을 NONE 으로 두고
     * LivingEntity 가 ALL 로 덮는다. TODO(엔티티): 보트·수레(EVENTS) 등 비생물 쪽은 아직 NONE.
     */
    protected MovementEmission getMovementEmission() { return MovementEmission.NONE; }

    /** nextStep(): (int) moveDist + 1. */
    protected float nextStep() { return (int) moveDist + 1; }

    /** isFlapping: 날갯짓 몹(박쥐·앵무새 등)이 덮는다. */
    protected boolean isFlapping() { return false; }

    protected void onFlap() {}

    /** Entity.gameEvent(event): 자기 위치에서, 자기를 출처로. */
    public void gameEvent(org.domi.furnace.server.world.gameevent.GameEvent event) { gameEvent(event, this); }

    public void gameEvent(org.domi.furnace.server.world.gameevent.GameEvent event, Object source) {
        if (level != null) level.gameEvent(event, new Vec3(x, y, z), org.domi.furnace.server.world.gameevent.GameEventContext.of(source));
    }

    /** dampensVibrations: 양털 아이템 등. */
    public boolean dampensVibrations() { return false; }

    /** getControllingPassenger 가 있으면 그것, 아니면 자기(waterSwimSound). */
    protected String getSwimSound() { return "minecraft:entity.generic.swim"; }

    /** waterSwimSound → playSwimSound: 난수 두 번(높이). */
    protected void waterSwimSound() {
        Rider ctl = getControllingPassenger();
        Entity e = ctl instanceof Entity ce ? ce : this;
        float f = e == this ? 0.35F : 0.4F;
        float f1 = Math.min(1.0F, (float) Math.sqrt(e.vx * e.vx * 0.2F + e.vy * e.vy + e.vz * e.vz * 0.2F) * f);
        playSwimSound(f1);
    }

    /** Entity.playSwimSound: 높이 난수 두 번. 거북(×1.5)·해골말(땅 위 0.3 고정, 아니면 min(0.1, ×25))이 크기를 바꾼다. */
    public void playSwimSound(float volume) {
        playSound(getSwimSound(), volume, 1.0F + (random.nextFloat() - random.nextFloat()) * 0.4F);
    }

    private static final int POWDER_SNOW = B.id("powder_snow");

    private void applyMovementEmission(Pos legacyOnPos, int legacyOnState, double mx, double my, double mz, double dx, double dy, double dz) {
        MovementEmission em = getMovementEmission();
        if (!em.emitsAnything() || isPassenger()) return;
        Pos onPos = getOnPos();
        int onState = level.getBlockState(onPos);
        boolean climbable = B.isTag(onState, "minecraft:climbable") || B.is(onState, POWDER_SNOW);
        float moved = (float) (Math.sqrt(mx * mx + my * my + mz * mz) * 0.6F), walked = (float) (Math.sqrt(mx * mx + mz * mz) * 0.6F);
        moveDist += climbable ? moved : walked;
        flyDist += moved;
        if (moveDist > nextStep && !B.isAir(onState)) {
            boolean same = onPos.equals(legacyOnPos);
            boolean any = vibrationAndSoundEffectsFromBlock(legacyOnPos, legacyOnState, em.emitsSounds(), same, dy);
            if (!same) any |= vibrationAndSoundEffectsFromBlock(onPos, onState, false, em.emitsEvents(), dy);
            if (any) {
                nextStep = nextStep();
            } else if (isInWater()) {
                nextStep = nextStep();
                if (em.emitsSounds()) waterSwimSound();
                if (em.emitsEvents()) gameEvent(org.domi.furnace.server.world.gameevent.GameEvent.SWIM);
            }
        } else if (B.isAir(onState)) {
            if (isFlapping()) {
                onFlap();
                if (em.emitsEvents()) gameEvent(org.domi.furnace.server.world.gameevent.GameEvent.FLAP);
            }
        }
    }

    /** crystalSoundIntensity·lastCrystalSoundPlayTick: 자수정 군집 위를 걸을 때 울림 소리의 세기와 마지막으로 울린 틱. */
    private float crystalSoundIntensity;
    private int lastCrystalSoundPlayTick;

    /** Entity.walkingStepSound(pos, state): 걸음 소리 한 번, 그 뒤 자수정 군집 위면 울림(chime). */
    protected void walkingStepSound(Pos pos, int state) {
        playStepSound(pos, state);
        if (shouldPlayAmethystStepSound(state)) playAmethystStepSound();
    }

    /** Entity.playStepSound(pos, state): 밟은 블록의 SoundType 걸음 소리, 크기 ×0.15. 몹별 소리는 덮어쓴다(액체 검사는 1.21.1 에 없다). */
    protected void playStepSound(Pos pos, int state) {
        BlockSounds.SoundType t = BlockSounds.get().of(state);
        playSound(t.stepSound(), t.volume() * 0.15F, t.pitch());
    }

    /** Entity.playCombinationStepSounds(주, 부): 주 블록 걸음 소리(×0.15)와 부 블록의 소리를 작게(playMuffledStepSound). */
    protected void playCombinationStepSounds(int primary, int secondary) {
        BlockSounds.SoundType t = BlockSounds.get().of(primary);
        playSound(t.stepSound(), t.volume() * 0.15F, t.pitch());
        playMuffledStepSound(secondary);
    }

    /** Entity.playMuffledStepSound(state): 크기 ×0.05, 높이 ×0.8. */
    protected void playMuffledStepSound(int state) {
        BlockSounds.SoundType t = BlockSounds.get().of(state);
        playSound(t.stepSound(), t.volume() * 0.05F, t.pitch() * 0.8F);
    }

    /** Entity.getPrimaryStepSoundBlockPos(pos): 위 칸이 inside_step_sound_blocks 또는 combination_step_sound_blocks 면 위 칸. */
    protected Pos getPrimaryStepSoundBlockPos(Pos pos) {
        Pos above = pos.above();
        int s = level.getBlockState(above);
        return B.isTag(s, "minecraft:inside_step_sound_blocks") || B.isTag(s, "minecraft:combination_step_sound_blocks") ? above : pos;
    }

    /** Entity.shouldPlayAmethystStepSound: crystal_sound_blocks 이고 마지막 울림으로부터 20틱 이상. */
    private boolean shouldPlayAmethystStepSound(int state) {
        return B.isTag(state, "minecraft:crystal_sound_blocks") && tickCount >= lastCrystalSoundPlayTick + 20;
    }

    /** Entity.playAmethystStepSound: 세기는 0.997^(지난 틱)로 식고 걸을 때마다 0.07 오른다(최대 1). 난수는 한 번. */
    private void playAmethystStepSound() {
        crystalSoundIntensity *= (float) Math.pow(0.997, tickCount - lastCrystalSoundPlayTick);
        crystalSoundIntensity = Math.min(1.0F, crystalSoundIntensity + 0.07F);
        float pitch = 0.5F + crystalSoundIntensity * random.nextFloat() * 1.2F;
        float volume = 0.1F + crystalSoundIntensity * 1.2F;
        playSound("minecraft:block.amethyst_block.chime", volume, pitch);
        lastCrystalSoundPlayTick = tickCount;
    }

    /** vibrationAndSoundEffectsFromBlock. */
    private boolean vibrationAndSoundEffectsFromBlock(Pos pos, int state, boolean playStepSound, boolean broadcastGameEvent, double wantedDy) {
        if (B.isAir(state)) return false;
        boolean climbable = B.isTag(state, "minecraft:climbable") || B.is(state, POWDER_SNOW);
        if ((onGround() || climbable || getPose() == POSE_CROUCHING && wantedDy == 0.0) && !isSwimming()) {
            if (playStepSound) walkingStepSound(pos, state);
            if (broadcastGameEvent) {
                level.gameEvent(org.domi.furnace.server.world.gameevent.GameEvent.STEP, new Vec3(x, y, z),
                        org.domi.furnace.server.world.gameevent.GameEventContext.of(this, state));
            }
            return true;
        }
        return false;
    }

    /** 이 엔티티가 가진 이동 게임 이벤트 리스너(워든·알레이). 없으면 null. */
    public org.domi.furnace.server.world.gameevent.DynamicGameEventListener<?> dynamicGameEventListener() { return null; }

    /** Entity.updateDynamicGameEventListener: 리스너가 둘 이상인 엔티티(알레이: 진동 + 주크박스)는 재정의한다. */
    public java.util.List<org.domi.furnace.server.world.gameevent.DynamicGameEventListener<?>> dynamicGameEventListeners() {
        var l = dynamicGameEventListener();
        return l == null ? java.util.List.of() : java.util.List.of(l);
    }

    /** Mth.equal(double, double): 차이가 1e-5 보다 작은가. */
    static boolean equalish(double a, double b) { return Math.abs(b - a) < 1.0E-5F; }

    public void playEntityOnFireExtinguishedSound() {
        playSound("minecraft:entity.generic.extinguish_fire", 0.7F, 1.6F + (random.nextFloat() - random.nextFloat()) * 0.4F);
    }

    private static final int LAVA = B.id("lava"), WATER = B.id("water"), BUBBLE_COLUMN = B.id("bubble_column"),
            HONEY_BLOCK = B.id("honey_block"), FROSTED_ICE = B.id("frosted_ice"), ICE = B.id("ice");

    public boolean isInWater() { return wasTouchingWater; }

    public boolean isInLava() { return !firstTick && lavaHeight > 0.0; }

    public boolean isInBubbleColumn() { return B.is(inBlockState(), BUBBLE_COLUMN); }

    public boolean isInRain() {
        return level.isRainingAt(blockPosition()) || level.isRainingAt(new Pos(floor(x), floor(bb.maxY()), floor(z)));
    }

    /** Entity.isInWaterOrRain: 물에 닿았거나 비를 맞는다(거품 기둥은 따로 보지 않는다). */
    public boolean isInWaterOrRain() { return isInWater() || isInRain(); }

    public boolean isInWaterRainOrBubble() { return isInWater() || isInRain() || isInBubbleColumn(); }

    public boolean isInPowderSnow() { return isInPowderSnow; }

    public boolean isInWaterOrBubble() { return isInWater() || isInBubbleColumn(); }

    public void setIsInPowderSnow(boolean v) { isInPowderSnow = v; }

    public boolean wasInPowderSnow() { return wasInPowderSnow; }

    /** Entity.isFreezing. */
    public boolean isFreezing() { return getTicksFrozen() > 0; }

    /** 바닐라 Entity.TICKS_REQUIRED_TO_FREEZE(getTicksRequiredToFreeze): 140틱이면 완전히 언다. */
    public static final int TICKS_REQUIRED_TO_FREEZE = 140;

    /** getTicksFrozen: 동기화 데이터 DATA_TICKS_FROZEN(클라이언트가 얼음 화면·하트를 그린다). */
    public int getTicksFrozen() { return (Integer) entityData.get(DATA_TICKS_FROZEN); }

    public void setTicksFrozen(int ticks) { entityData.set(DATA_TICKS_FROZEN, ticks); }

    /** getPercentFrozen: min(ticksFrozen, 140) / 140. */
    public float getPercentFrozen() { return (float) Math.min(getTicksFrozen(), TICKS_REQUIRED_TO_FREEZE) / (float) TICKS_REQUIRED_TO_FREEZE; }

    public boolean isFullyFrozen() { return getTicksFrozen() >= TICKS_REQUIRED_TO_FREEZE; }

    /** Entity.canFreeze(bsr.dC): #freeze_immune_entity_types 가 아니다. 생물은 방어구 검사를 더한다. */
    public boolean canFreeze() { return !typeInTag("minecraft:freeze_immune_entity_types"); }

    /** getInBlockState: 발 칸의 블록 상태(틱마다 캐시). */
    public int inBlockState() {
        if (inBlockState < 0) inBlockState = level.getBlockState(blockPosition());
        return inBlockState;
    }

    /** onAboveBubbleCol(down): 거품 기둥 수면 — 아래로면 최대 -0.9 까지 -0.03, 위로면 최대 1.8 까지 +0.1. */
    public void onAboveBubbleCol(boolean down) {
        double d = org.domi.furnace.server.block.types.BubbleColumnBlock.aboveVy(down, vy);
        setDeltaMovement(vx, d, vz);
    }

    /** onInsideBubbleColumn(down): 기둥 안 — 아래로면 최대 -0.3 까지 -0.03, 위로면 최대 0.7 까지 +0.06. 낙하 거리를 지운다. */
    public void onInsideBubbleColumn(boolean down) {
        double d = org.domi.furnace.server.block.types.BubbleColumnBlock.insideVy(down, vy);
        setDeltaMovement(vx, d, vz);
        resetFallDistance();
    }

    /**
     * 1.21.6 Entity.interact 의 가위 몫(mobInteract 보다 먼저): 이 엔티티에 걸린 끈을 모두 끊고, 끈이 없으면 웅크리지 않았을 때 몹의 깎을 수 있는
     * 장비(equippable.can_be_sheared) 하나를 떨군다. 처리했으면 가위가 1 닳고 true.
     */
    public boolean shearInteract(Player p, int hand, ItemStack held) {
        if (held.isEmpty() || !isAlive() || !org.domi.furnace.server.item.ItemTools.itemName(held).equals("minecraft:shears")) return false;
        if (shearOffLeashes(p)) {
            p.damageHeld(level, hand, held, 1);
            return true;
        }
        return this instanceof Mob mob && mob.canShearEquipment(p) && !p.sneaking() && mob.shearEquipment(p, hand, held);
    }

    /** shearOffAllLeashConnections: 내가 묶여 있거나 내게 묶인 것(둘레 16칸)의 끈을 끊어 떨군다. */
    boolean shearOffLeashes(Player p) {
        boolean any = false;
        if (this instanceof Leashable self && self.isLeashed()) {
            self.dropLeash(true, true);
            any = true;
        }
        for (Entity e : level.getEntitiesOfClass(Entity.class, boundingBox().inflate(16.0, 16.0, 16.0), o -> o instanceof Leashable l && l.getLeashHolder() == this)) {
            ((Leashable) e).dropLeash(true, true);
            any = true;
        }
        if (any) {
            gameEvent(org.domi.furnace.server.world.gameevent.GameEvent.SHEAR, p);
            level.playSound(null, x(), y(), z(), "minecraft:item.shears.snip", "players", 1.0F, 1.0F);
        }
        return any;
    }

    /** 바닐라 `instanceof LivingEntity`(압력판 감도·블록 동작 대상). {@link LivingEntity} 가 참으로 덮어쓴다. */
    public boolean isLiving() { return false; }

    /** mayInteract(level, pos): 플레이어가 아니면 언제나 참. */
    public boolean mayInteract(org.domi.furnace.server.block.BlockLevel level, Pos pos) { return true; }

    /** level.broadcastEntityEvent(entity, event): 보는 사람에게 엔티티 이벤트. */
    public void broadcastEntityEvent(byte event) {
        if (tracker != null) tracker.broadcast(new org.domi.furnace.server.net.protocol.play.EntityEvent(id, event));
    }

    /** makeStuckInBlock(state, multiplier): 낙하 거리를 지우고 다음 이동을 그만큼 줄인다. */
    public void makeStuckInBlock(double mx, double my, double mz) {
        resetFallDistance();
        stuckX = mx;
        stuckY = my;
        stuckZ = mz;
    }

    /** 다음 이동에 걸린 stuckSpeedMultiplier(시험용, 0 이면 없음). */
    public double[] stuckSpeedMultiplier() { return new double[] {stuckX, stuckY, stuckZ}; }

    /** 바닐라 stuckSpeedMultiplier 필드 대입(값만). */
    public void stuckSpeedMultiplier(double[] v) {
        stuckX = v[0];
        stuckY = v[1];
        stuckZ = v[2];
    }

    /** Entity.maxUpStep: 걸어 오를 수 있는 높이. 기본 0, LivingEntity 는 step_height 속성. */
    public float maxUpStep() { return 0.0F; }

    /**
     * Entity.collide(movement) 1.21.1: 엔티티 충돌(배·셜커 등 getEntityCollisions)·월드 보더·블록 충돌로 줄인 이동. 바닥(또는 낙하 착지)에서
     * 옆으로 막히면 충돌 모양의 Y 좌표로 만든 후보 높이(step 이하)를 낮은 것부터 시도해 더 멀리 가는 첫 높이로 오른다.
     */
    protected double[] collide(double dx, double dy, double dz) {
        return collideMove(level, this, bb, onGround(), maxUpStep(), dx, dy, dz);
    }

    /**
     * Entity.collide 본체 — self(엔티티 또는 플레이어)의 상자·땅 위 여부·오르기 높이로 부른다(플레이어 이동 검증도 쓴다). self 는 엔티티 충돌 후보
     * (canCollideWith)·월드 보더 가까움(self 위치)·블록 문맥(엔티티일 때, 가루눈)에 쓰인다.
     */
    public static double[] collideMove(org.domi.furnace.server.block.ChunkLevel level, Rider self, AABB box, boolean onGround, float step,
                                       double dx, double dy, double dz) {
        // 엔티티 모양은 처음 이동 상자로 한 번만 모아 오르기 탐색에도 그대로 쓴다(바닐라 collide 의 var3)
        AABB swept = box.expandTowards(dx, dy, dz);
        var entityShapes = level.entityCollisions(self, swept);
        double[] r = dx * dx + dy * dy + dz * dz == 0.0 ? new double[] {dx, dy, dz}
                : collideWithShapes(dx, dy, dz, box, collectColliders(level, self, entityShapes, swept));
        boolean cx = dx != r[0], cy = dy != r[1], cz = dz != r[2];
        boolean below = cy && dy < 0.0;
        if (step > 0.0F && (below || onGround) && (cx || cz)) {
            AABB base = below ? box.move(0.0, r[1], 0.0) : box;
            AABB search = base.expandTowards(dx, step, dz);
            if (!below) search = search.expandTowards(0.0, -1.0E-5F, 0.0);
            var stepShapes = collectColliders(level, self, entityShapes, search);
            for (float h : stepHeightCandidates(base, stepShapes, step, (float) r[1])) {
                double[] c = collideWithShapes(dx, h, dz, base, stepShapes);
                if (c[0] * c[0] + c[2] * c[2] > r[0] * r[0] + r[2] * r[2]) {
                    c[1] -= box.minY() - base.minY();
                    return c;
                }
            }
        }
        return r;
    }

    /**
     * Entity.collideBoundingBox(self, movement, box, level, getEntityCollisions(self, box + movement)): 오르기 없이 엔티티·보더·블록 충돌만
     * (플레이어 겉날개 비행이 쓴다).
     */
    public static double[] collideBoundingBox(org.domi.furnace.server.block.ChunkLevel level, Rider self, AABB box, double dx, double dy, double dz) {
        AABB swept = box.expandTowards(dx, dy, dz);
        return collideWithShapes(dx, dy, dz, box, collectColliders(level, self, level.entityCollisions(self, swept), swept));
    }

    /**
     * Entity.collectColliders(self, level, entityShapes, box): 엔티티 모양 → (self 가 보더 가까이면) 보더 모양 → 블록 모양, 이 순서.
     * 블록 모양은 칸마다 옮긴 모양을 만들지 않고 (모양, 칸)으로 든다(Colliders).
     */
    static Colliders collectColliders(org.domi.furnace.server.block.ChunkLevel level, Rider self, java.util.List<Shape> entityShapes, AABB box) {
        Shape border = self == null ? null : level.borderCollision(self.x(), self.z(), box);
        Colliders out = new Colliders(entityShapes.size() + 8);
        for (int i = 0, n = entityShapes.size(); i < n; i++) out.add(entityShapes.get(i));
        if (border != null) out.add(border);
        level.blockCollisions(self, box, out);   // 플레이어도 자기 문맥(비계·가루눈)으로
        return out;
    }

    /** stepHeightCandidates 를 월드 좌표 모양 목록으로(시험용). */
    static float[] stepHeightCandidates(AABB base, java.util.List<Shape> shapes, float step, float dy) {
        return stepHeightCandidates(base, Colliders.of(shapes), step, dy);
    }

    /**
     * collectCandidateStepUpHeights: 모양들의 Y 좌표 - base.minY 중 0 이상·step 이하·(float)dy 아닌 값, 오름차순(같은 값은 하나).
     * 바닐라는 VoxelShape 격자 좌표 전부를 쓴다. 엔티티 상자·보더 모양은 격자가 바닐라와 같아 그대로 쓰고(exactYCoords),
     * 블록 모양은 상자들의 minY/maxY 만 쓴다(오를 높이인 윗면은 둘 다 포함).
     */
    static float[] stepHeightCandidates(AABB base, Colliders shapes, float step, float dy) {
        float[][] buf = {new float[16]};
        int n = shapes.stepHeights(base.minY(), step, dy, buf, 0);
        float[] a = buf[0];
        java.util.Arrays.sort(a, 0, n);   // Float.compare 순서(-0.0 < 0.0) — 예전 TreeSet<Float> 와 같다
        int m = 0;
        for (int i = 0; i < n; i++) {
            if (m == 0 || Float.compare(a[m - 1], a[i]) != 0) a[m++] = a[i];
        }
        return java.util.Arrays.copyOf(a, m);
    }

    /** Entity.collideWithShapes 를 월드 좌표 모양 목록으로. */
    public static double[] collideWithShapes(double dx, double dy, double dz, AABB box, java.util.List<Shape> shapes) {
        return collideWithShapes(dx, dy, dz, box, Colliders.of(shapes));
    }

    /** Entity.collideWithShapes: y 먼저, 그다음 |x| < |z| 면 z·x, 아니면 x·z. */
    public static double[] collideWithShapes(double dx, double dy, double dz, AABB box, Colliders shapes) {
        if (shapes.isEmpty()) return new double[] {dx, dy, dz};
        if (dy != 0.0) {
            dy = shapes.collide(1, box, dy);
            if (dy != 0.0) box = box.move(0.0, dy, 0.0);
        }
        boolean zFirst = Math.abs(dx) < Math.abs(dz);
        if (zFirst && dz != 0.0) {
            dz = shapes.collide(2, box, dz);
            if (dz != 0.0) box = box.move(0.0, 0.0, dz);
        }
        if (dx != 0.0) {
            dx = shapes.collide(0, box, dx);
            if (!zFirst && dx != 0.0) box = box.move(dx, 0.0, 0.0);
        }
        if (!zFirst && dz != 0.0) dz = shapes.collide(2, box, dz);
        return new double[] {dx, dy, dz};
    }

    /** checkSupportingBlock(onGround, movement): 디딘 블록 위치(가장 가까운 충돌 블록)를 기억한다. */
    protected void checkSupportingBlock(boolean ground, double[] movement) {
        if (ground) {
            AABB below = new AABB(bb.minX(), bb.minY() - 1.0E-6, bb.minZ(), bb.maxX(), bb.minY(), bb.maxZ());
            Pos found = level.findSupportingBlock(this, below, x, y, z);
            if (found != null || onGroundNoBlocks) {
                supportingBlock = found;
            } else if (movement != null) {
                supportingBlock = level.findSupportingBlock(this, below.move(-movement[0], 0.0, -movement[2]), x, y, z);
                found = supportingBlock;
            }
            onGroundNoBlocks = found == null;
        } else {
            onGroundNoBlocks = false;
            supportingBlock = null;
        }
    }

    /** Entity.canSpawnSprintParticle: 달리는 중이고 물·용암 밖이며 웅크리지 않은 산 것. */
    public boolean canSpawnSprintParticle() { return isSprinting() && !isInWater() && !isSpectator() && !isCrouching() && !isInLava() && isAlive(); }

    /** Entity.spawnSprintParticle: 서버에서는 보내는 것 없이 엔티티 난수 두 번만 쓴다(발밑이 보이는 블록일 때). */
    protected void spawnSprintParticle() {
        if (SprintParticles.visible(level.getBlockState(getOnPosLegacy()))) {
            random.nextDouble();
            random.nextDouble();
        }
    }

    /** getOnPosLegacy: 0.2 아래. */
    public Pos getOnPosLegacy() { return getOnPos(0.2F); }

    /** getBlockPosBelowThatAffectsMyMovement: 0.500001 아래. */
    public Pos getBlockPosBelowThatAffectsMyMovement() { return getOnPos(0.500001F); }

    public Pos getOnPos() { return getOnPos(1.0E-5F); }

    protected Pos getOnPos(float below) { return onPos(level, supportingBlock, x, y, z, below); }

    /** getOnPos(below) 본문: 받침 블록이 있으면 그것(울타리·담장·문은 below 가 작을 때만), 아니면 발 아래 칸. 플레이어 물리 그림자도 쓴다. */
    public static Pos onPos(ChunkLevel level, Pos supportingBlock, double x, double y, double z, float below) {
        if (supportingBlock != null) {
            if (!(below > 1.0E-5F)) return supportingBlock;
            int s = level.getBlockState(supportingBlock);
            boolean keep = (double) below <= 0.5 && B.isTag(s, "minecraft:fences") || B.isTag(s, "minecraft:walls")
                    || B.behavior(s) instanceof org.domi.furnace.server.block.types.FenceGateBlock;
            return keep ? supportingBlock : new Pos(supportingBlock.x(), floor(y - below), supportingBlock.z());
        }
        return new Pos(floor(x), floor(y - below), floor(z));
    }

    /** setOnGroundWithMovement(onGround, movement): 땅 상태와 디딘 블록만 바꾼다(옆 막힘은 그대로). */
    public void setOnGroundWithMovement(boolean ground, double dx, double dy, double dz) {
        onGround = ground;
        checkSupportingBlock(ground, new double[] {dx, dy, dz});
    }

    /** doCheckFallDamage: 클라이언트가 보낸 이동의 낙하 처리(탈것). 둘레 청크가 덜 올라왔으면 아무것도 안 한다. */
    public final void doCheckFallDamage(double dx, double dy, double dz, boolean ground) {
        if (touchingUnloadedChunk()) return;
        checkSupportingBlock(ground, new double[] {dx, dy, dz});
        Pos pos = getOnPosLegacy();
        checkFallDamage(dy, ground, level.getBlockState(pos), pos);
    }

    /** checkFallDamage(dy, onGround, state, pos). */
    protected void checkFallDamage(double dy, boolean ground, int state, Pos pos) {
        // 1.21.5: 땅에 닿은 이동의 낙하량도 먼저 더한 뒤 착지를 처리한다(물속에서는 쌓지 않는다)
        if (!isInWater() && dy < 0.0) fallDistance -= (float) dy;
        if (ground) {
            if (fallDistance > 0.0) {
                BlockBehaviors.of(state).fallOn(level, state, pos, this, fallDistance);
                int hit = supportingBlock != null ? level.getBlockState(supportingBlock) : state;
                level.gameEvent(org.domi.furnace.server.world.gameevent.GameEvent.HIT_GROUND, new Vec3(x, y, z),
                        org.domi.furnace.server.world.gameevent.GameEventContext.of(this, hit));
            }
            resetFallDistance();
        }
    }

    /** Bukkit Vehicle: 보트·광산 수레·말 무리·돼지·스트라이더. */
    private boolean isBukkitVehicle() {
        return this instanceof Boat || this instanceof AbstractMinecart || this instanceof AbstractHorse || this instanceof Pig || this instanceof Strider;
    }

    /** CraftBukkit Entity.move 의 VehicleBlockCollisionEvent: 막힌 쪽 이웃 칸이 공기가 아니면. */
    private void vehicleHitBlock(double dx, double dy, double dz, double mx, double mz) {
        Pos at = new Pos(floor(x), floor(y), floor(z));
        if (dx > mx) at = at.offset(1, 0, 0);
        else if (dx < mx) at = at.offset(-1, 0, 0);
        else if (dz > mz) at = at.offset(0, 0, 1);
        else if (dz < mz) at = at.offset(0, 0, -1);
        if (!B.isAir(level.getBlockState(at))) level.gameEvents().vehicleBlockCollision(this, at, dx, dy, dz);
    }

    /** 아직 들어가 보지 않은 칸인지 가린다. 이동이 둘 이상일 때만 쓴다. */
    private java.util.HashSet<Pos> visitedBlocks;

    /** checkInsideBlocks: 이동마다(축별 이동은 축 조각마다) 지나간 칸의 entityInside 를 한 번씩 부른다. 로드되지 않은 칸은 공기로 읽혀 건너뛴다. */
    private void checkInsideBlocks(double[] m, int count) {
        boolean several = count > 1;
        if (!several && m[6] == 1.0) {
            int axes = (m[0] != m[3] ? 1 : 0) + (m[1] != m[4] ? 1 : 0) + (m[2] != m[5] ? 1 : 0);
            several = axes > 1;
        }
        java.util.HashSet<Pos> visited = !several ? null : visitedBlocks == null ? visitedBlocks = new java.util.HashSet<>() : visitedBlocks;
        checkingInsideBlocks = true;
        try {
            for (int i = 0; i < count; i++) {
                int at = i * MOVE_STRIDE;
                if (m[at + 6] == 1.0) {
                    BoxTraversal.byAxis(m[at], m[at + 1], m[at + 2], m[at + 3], m[at + 4], m[at + 5],
                            (fx, fy, fz, tx, ty, tz) -> checkInsideAlong(fx, fy, fz, tx, ty, tz, visited));
                } else {
                    checkInsideAlong(m[at], m[at + 1], m[at + 2], m[at + 3], m[at + 4], m[at + 5], visited);
                }
            }
        } finally {
            checkingInsideBlocks = false;
            if (visited != null) visited.clear();
        }
    }

    /** 이동 조각 하나가 지나간 칸들. */
    private void checkInsideAlong(double fx, double fy, double fz, double tx, double ty, double tz, java.util.HashSet<Pos> visited) {
        AABB box = makeBb(tx, ty, tz).deflate(1.0E-5F);   // 지금 상자가 아니라 이 이동의 도착 자리 상자
        if (!level.debugWants(org.domi.furnace.server.debug.DebugKind.ENTITY_BLOCK_INTERSECTIONS)
                && BoxTraversal.isLong(fx, fy, fz, tx, ty, tz) && BoxTraversal.onlyAir(level, fx, fy, fz, tx, ty, tz, box)) return;
        boolean heard = level.gameEvents().listensInsideBlock();
        BoxTraversal.forEach(fx, fy, fz, tx, ty, tz, box, (p, step) -> {
            if (!isAlive()) return false;
            insideCell(p, step, fx, fy, fz, tx, ty, tz, visited, heard);
            return true;
        });
    }

    /** 칸 하나: 공기·이미 본 칸은 건너뛰고, 모양이 한 칸 전체가 아닌 블록은 지나온 몸통이 그 모양에 닿았을 때만. 그다음 유체. */
    private void insideCell(Pos p, int step, double fx, double fy, double fz, double tx, double ty, double tz, java.util.HashSet<Pos> visited, boolean heard) {
        int s = level.getBlockState(p);
        if (B.isAir(s)) {
            debugIntersection(p, org.domi.furnace.server.debug.DebugValues.Intersection.IN_AIR);
            return;
        }
        var shape = org.domi.furnace.server.block.InsideBlocks.shape(s, level, p);
        boolean inBlock = shape == null || BoxTraversal.touches(makeBb(fx, fy, fz), fx, fy, fz, tx, ty, tz, p, shape);
        int f = level.getFluidState(p);
        boolean inFluid = !Fluids.isEmpty(f) && BoxTraversal.touchesFluid(makeBb(fx, fy, fz), fx, fy, fz, tx, ty, tz, p, FluidTicker.height(f, level, p));
        // 1.21.10 은 닿은 칸만 본 것으로 적는다 — 스치기만 한 칸은 다음 조각이 다시 본다
        if (!inBlock && !inFluid || visited != null && !visited.add(p)) return;
        if (inBlock) {
            insideStep = step;
            if (insideEffects != null) insideEffects.advanceStep(step);
            // Paper EntityInsideBlockEvent: 취소하면 블록의 동작만 건너뛴다(부르는 자리가 블록의 entityInside 안이라)
            if (!heard || !org.domi.furnace.server.block.InsideBlocks.reacts(s) || level.gameEvents().entityInsideBlock(this, p)) {
                BlockBehaviors.of(s).entityInside(s, level, p, this);
            }
            onInsideBlock(s);
        }
        if (inFluid) insideFluid(p, step, f);
        debugIntersection(p, inFluid ? org.domi.furnace.server.debug.DebugValues.Intersection.IN_FLUID
                : org.domi.furnace.server.debug.DebugValues.Intersection.IN_BLOCK);
    }

    private void insideFluid(Pos p, int step, int f) {
        insideStep = step;
        var effects = insideEffects();
        effects.advanceStep(step);
        if (Fluids.isWater(f)) {
            effects.apply(InsideBlockEffectApplier.Type.EXTINGUISH, p);
        } else {
            lastLavaContact = p;   // Paper
            effects.apply(InsideBlockEffectApplier.Type.LAVA_IGNITE, p);
            effects.runAfter(InsideBlockEffectApplier.Type.LAVA_IGNITE, this::lavaHurt);
        }
    }

    private void debugIntersection(Pos p, org.domi.furnace.server.debug.DebugValues.Intersection v) {
        var kind = org.domi.furnace.server.debug.DebugKind.ENTITY_BLOCK_INTERSECTIONS;
        if (level.debugWants(kind)) level.debugBlockValue(p, kind, v);
    }

    /** 칸 하나의 entityInside 뒤에 불린다(엔더 진주가 던진 사람의 발전 과제에 쓴다). */
    protected void onInsideBlock(int state) {}

    /** getBlockSpeedFactor: 발 칸(물·거품 기둥이 아니고 1.0 이면 아래 칸)의 속도 계수. */
    protected float getBlockSpeedFactor() {
        float f = feetSpeedFactor(level.getBlockState(blockPosition()));
        return Float.isNaN(f) ? belowSpeedFactor(level, getBlockPosBelowThatAffectsMyMovement()) : f;
    }

    /**
     * getBlockSpeedFactor 의 발 칸 단계: 물·거품 기둥이면 그 칸 계수, 아니면 계수. 계수가 1.0 이라 아래 칸을 봐야 하면 NaN
     * (아래 칸 위치를 미리 계산하지 않게 — 몹마다 이동마다 블록 읽기 하나를 아낀다). 몹·플레이어 물리 그림자가 함께 쓴다.
     */
    public static float feetSpeedFactor(int feetState) {
        float f = BlockInfo.get().speedFactor(B.block(feetState));
        if (!B.is(feetState, WATER) && !B.is(feetState, BUBBLE_COLUMN)) return (double) f == 1.0 ? Float.NaN : f;
        return f;
    }

    /** getBlockSpeedFactor 의 아래 칸 단계. */
    public static float belowSpeedFactor(ChunkLevel level, Pos below) { return BlockInfo.get().speedFactor(B.block(level.getBlockState(below))); }

    /** 디딘 블록의 미끄러움(아이템·생물이 쓴다). */
    protected float frictionBelow() {
        return BlockInfo.get().friction(B.block(level.getBlockState(getBlockPosBelowThatAffectsMyMovement())));
    }

    /** applyGravity. */
    protected void applyGravity() {
        double g = isNoGravity() ? 0.0 : defaultGravity();
        if (g != 0.0) setDeltaMovement(vx, vy - g, vz);
    }

    protected double defaultGravity() { return 0.0; }

    /** 투사체가 맞출 수 있는 엔티티인가(Entity.isPickable). 생물만 기본 참. */
    public boolean isPickable() { return false; }

    public int getAirSupply() { return (Integer) entityData.get(DATA_AIR_SUPPLY); }

    /** Paper Entity.setAirSupply: 월드에 있으면 EntityAirChangeEvent 를 부른다. 취소면 지금 값을 다시 보낸다. */
    public void setAirSupply(int v) {
        if (tracker != null && level != null && level.gameEvents().listensAirChange()) {
            int amount = level.gameEvents().entityAirChange(this, v);
            if (amount == org.domi.furnace.server.plugin.GameEvents.AIR_CANCELLED) {
                if (getAirSupply() != v) entityData.set(DATA_AIR_SUPPLY, getAirSupply(), true);
                return;
            }
            v = amount;
        }
        entityData.set(DATA_AIR_SUPPLY, v);
    }

    public int getMaxAirSupply() { return 300; }

    /** Paper Entity.maxAirTicks(NBT Bukkit.MaxAirSupply): 플러그인이 바꾼 최대 공기. -1 이면 종류 기본값(getMaxAirSupply — Paper getDefaultMaxAirSupply). */
    public int maxAirTicks = -1;

    /** Paper getMaxAirSupply = maxAirTicks: 숨 쉬기·물속 공기 계산이 보는 최대 공기. */
    public final int maxAirSupplyNow() { return maxAirTicks >= 0 ? maxAirTicks : getMaxAirSupply(); }

    public boolean hasCustomName() { return entityData.get(DATA_CUSTOM_NAME) != null; }

    /** 이 엔티티가 아이템으로 바뀔 때의 아이템 한 개(minecraft: 이름). 붙인 이름이 있으면 아이템도 그 이름을 갖는다. */
    protected final ItemStack namedItem(String item) {
        ItemStack s = new ItemStack(org.domi.furnace.server.item.ItemContext.id("minecraft:item", item), 1);
        return hasCustomName() ? org.domi.furnace.server.item.ItemTools.with(s, "minecraft:custom_name", org.domi.furnace.server.item.Codecs.textValue(getCustomName())) : s;
    }

    public org.domi.furnace.api.text.Text getCustomName() { return (org.domi.furnace.api.text.Text) entityData.get(DATA_CUSTOM_NAME); }

    // ------------------------------------------------------------------ 컴포넌트(바닐라 1.21.5 Entity.get·applyImplicitComponents)
    // 값은 아이템 패치와 같은 정규 꼴이다(이름 = 텍스트 값, custom_data = NbtCompound, 변형 = 등록 이름).

    /** applyComponentsFromItemStack: 아이템의 컴포넌트(패치 + 기본값)를 이 엔티티에 옮긴다. */
    public final void applyComponentsFromItemStack(ItemStack stack) { applyImplicitComponents(stack); }

    protected void applyImplicitComponents(ItemStack stack) {
        applyImplicitComponentIfPresent(stack, "minecraft:custom_name");
        applyImplicitComponentIfPresent(stack, "minecraft:custom_data");
    }

    protected final boolean applyImplicitComponentIfPresent(ItemStack stack, String type) {
        Object value = org.domi.furnace.server.item.ItemTools.component(stack, type);
        return value != null && applyImplicitComponent(type, value);
    }

    /** 이 종류가 받는 컴포넌트면 넣고 true. 하위 클래스는 자기 것을 먼저 보고 super 로 넘긴다. */
    protected boolean applyImplicitComponent(String type, Object value) {
        switch (type) {
            case "minecraft:custom_name" -> setCustomName(org.domi.furnace.server.item.Codecs.text(value));
            case "minecraft:custom_data" -> customData = (NbtCompound) org.domi.furnace.server.net.io.nbt.NbtTags.copy(value);
            default -> { return false; }
        }
        return true;
    }

    public final void setComponent(String type, Object value) { applyImplicitComponent(type, value); }

    /** 바닐라 Entity.get(DataComponentType): 없으면 null. */
    public Object component(String type) {
        return switch (type) {
            case "minecraft:custom_name" -> hasCustomName() ? org.domi.furnace.server.item.Codecs.textValue(getCustomName()) : null;
            case "minecraft:custom_data" -> customData;
            default -> null;
        };
    }

    /** setCustomName(null = 지움). */
    public void setCustomName(org.domi.furnace.api.text.Text name) {
        entityData.set(DATA_CUSTOM_NAME, name);
        onCustomNameChanged();
    }

    /** 이름이 바뀐 뒤(보스 바 이름 갱신 등). */
    protected void onCustomNameChanged() {}

    public boolean isCustomNameVisible() { return (Boolean) entityData.get(DATA_CUSTOM_NAME_VISIBLE); }

    public void setCustomNameVisible(boolean v) { entityData.set(DATA_CUSTOM_NAME_VISIBLE, v); }

    /** Entity.getName: 커스텀 이름, 없으면 종류 이름. */
    public org.domi.furnace.api.text.Text getName() {
        var n = getCustomName();
        return n != null ? n : typeText();
    }

    /** Entity.getTypeName: 이름이 없을 때 쓰는 종류 이름. */
    protected org.domi.furnace.api.text.Text typeText() { return typeName(type); }

    static org.domi.furnace.api.text.Text typeName(EntityType type) {
        String n = type.name();
        int i = n.indexOf(':');
        return org.domi.furnace.api.text.Text.translatable("entity." + n.substring(0, i) + "." + n.substring(i + 1));
    }

    /** Entity.ignoreExplosion: 이 폭발이 건드리지 않는 엔티티. */
    public boolean ignoreExplosion(org.domi.furnace.server.block.Explosion explosion) { return false; }

    /** getBlockExplosionResistance: 내가 일으킨 폭발에서 그 블록의 저항(기본 그대로). */
    public float blockExplosionResistance(ChunkLevel level, Pos pos, int state, float resistance) { return resistance; }

    /** shouldBlockExplode: 내가 일으킨 폭발이 그 블록을 부수는가(기본 예). */
    public boolean shouldBlockExplode(ChunkLevel level, Pos pos, int state, float power) { return true; }

    /**
     * shouldBlockExplode 가 지금 기본값 그대로인가(참이면 폭발 광선이 칸마다 묻지 않는다). 그것을 덮는 종류는 이것도 덮는다.
     * 거짓이면 칸마다 처음 한 번만 묻는다 — 답은 그 칸과 윗칸의 블록만으로 정해지고(둘 다 공기면 예) 남은 세기는 보지 않아야 한다.
     */
    public boolean plainBlockExplosion() { return true; }

    /** 폭발 밀림 방향 계산에 쓰는 높이: 바닐라 getEyeY(점화된 TNT 만 발치). */
    public double eyeYForExplosion() { return eyeY(); }

    /**
     * moveTowardsClosestSpace(x, y, z): 블록에 끼었으면 가까운 빈 쪽(북·남·서·동·위 중 꽉 찬 블록이 아닌 곳)으로 민다.
     */
    protected void moveTowardsClosestSpace(double px, double py, double pz) {
        int bx = floor(px), by = floor(py), bz = floor(pz);
        double fx = px - bx, fy = py - by, fz = pz - bz;
        int best = Dir.UP;
        double bestDist = Double.MAX_VALUE;
        for (int dir : new int[] {Dir.NORTH, Dir.SOUTH, Dir.WEST, Dir.EAST, Dir.UP}) {
            Pos n = new Pos(bx + Dir.DX[dir], by + Dir.DY[dir], bz + Dir.DZ[dir]);
            if (!B.isCollisionShapeFullBlock(level.getBlockState(n))) {
                int axis = Dir.axis(dir);
                double v = axis == Dir.AXIS_X ? fx : axis == Dir.AXIS_Y ? fy : fz;
                double d = Dir.positive(dir) ? 1.0 - v : v;
                if (d < bestDist) {
                    bestDist = d;
                    best = dir;
                }
            }
        }
        float speed = random.nextFloat() * 0.2F + 0.1F;
        float step = Dir.positive(best) ? 1.0F : -1.0F;
        double mx = vx * 0.75, my = vy * 0.75, mz = vz * 0.75;
        switch (Dir.axis(best)) {
            case Dir.AXIS_X -> setDeltaMovement(step * speed, my, mz);
            case Dir.AXIS_Y -> setDeltaMovement(mx, step * speed, mz);
            default -> setDeltaMovement(mx, my, step * speed);
        }
    }

    // ------------------------------------------------------------------ 유체(바닐라 updateInWaterStateAndDoFluidPushing)

    protected boolean updateInWaterStateAndDoFluidPushing() {
        waterHeight = lavaHeight = 0.0;
        updateInWaterStateAndDoWaterCurrentPushing();
        if (sawNoFluid) return isInWater();   // 물을 찾으며 본 칸에 유체가 하나도 없었다 — 같은 칸을 용암으로 다시 볼 것 없다(아직 상자도 블록도 그대로다)
        double lavaSpeed = level.ultraWarm() ? 0.007 : 0.0023333333333333335;
        boolean inLava = updateFluidHeightAndDoFluidPushing(false, lavaSpeed);
        return isInWater() || inLava;
    }

    void updateInWaterStateAndDoWaterCurrentPushing() {
        if (updateFluidHeightAndDoFluidPushing(true, 0.014)) {
            if (!wasTouchingWater && !firstTick) doWaterSplashEffect();
            resetFallDistance();
            wasTouchingWater = true;
        } else {
            wasTouchingWater = false;
        }
    }

    /**
     * doWaterSplashEffect: 물에 처음 들어갈 때 첨벙 소리(입자는 서버에서 보내지 않는다)와 splash 게임 이벤트.
     * 세기는 조종하는 승객이 있으면 그 승객의 움직임 × 0.9, 없으면 내 움직임 × 0.2.
     */
    protected void doWaterSplashEffect() {
        Rider ctl = getControllingPassenger();
        double mx = vx, my = vy, mz = vz;
        float k = 0.2F;
        if (ctl instanceof Entity ce) {
            mx = ce.vx; my = ce.vy; mz = ce.vz;
            k = 0.9F;
        } else if (ctl instanceof Player cp) {
            double[] m = cp.knownMovement();
            mx = m[0]; my = m[1]; mz = m[2];
            k = 0.9F;
        }
        float f = Math.min(1.0F, (float) Math.sqrt(mx * mx * 0.2F + my * my + mz * mz * 0.2F) * k);
        playSound(f < 0.25F ? swimSplashSound() : swimHighSpeedSplashSound(), f, 1.0F + (random.nextFloat() - random.nextFloat()) * 0.4F);
        float w = bbWidth();
        for (int i = 0; (float) i < 1.0F + w * 20.0F; i++) {
            random.nextDouble();
            random.nextDouble();
            random.nextDouble();
        }
        for (int i = 0; (float) i < 1.0F + w * 20.0F; i++) {
            random.nextDouble();
            random.nextDouble();
        }
        gameEvent(org.domi.furnace.server.world.gameevent.GameEvent.SPLASH);
    }

    protected String swimSplashSound() { return "minecraft:entity.generic.splash"; }

    protected String swimHighSpeedSplashSound() { return "minecraft:entity.generic.splash"; }

    /** Paper Entity.getSwimSound0·getSwimSplashSound0·getSwimHighSpeedSplashSound0: 바깥에서 읽는 헤엄 소리(헤엄·천천히 입수·빠르게 입수). */
    public final String[] swimSounds() { return new String[] {getSwimSound(), swimSplashSound(), swimHighSpeedSplashSound()}; }

    /** CraftBukkit LivingEntity.collidableExemptions 에 other 가 있는가(생물만 목록이 있다). 밀 후보를 고를 때 양쪽을 본다. */
    public boolean collisionExempt(Rider other) { return false; }

    public double fluidHeight(boolean water) { return water ? waterHeight : lavaHeight; }

    /** updateFluidHeightAndDoFluidPushing(tag, speed): 걸친 유체 칸의 높이를 재고 흐름 쪽으로 민다. */
    private final double[] fluidScratch = new double[7];
    /** 마지막으로 물을 찾은 때 몸통이 걸친 칸이 모두 유체 없는 칸이었다. */
    private boolean sawNoFluid;

    public boolean updateFluidHeightAndDoFluidPushing(boolean water, double speed) {
        sawNoFluid = false;
        if (touchingUnloadedChunk()) return false;
        double[] out = fluidScratch;
        boolean found = scanFluid(level, bb, water, isPushedByFluid(), isPlayer(), vx, vz, speed, out);
        if (out[0] != 0.0 || out[1] != 0.0 || out[2] != 0.0) setDeltaMovement(vx + out[0], vy + out[1], vz + out[2]);
        if (water) {
            waterHeight = out[3];
            sawNoFluid = out[4] == 0.0;
        } else {
            lavaHeight = out[3];
            if (!Double.isNaN(out[4])) lastLavaContact = new Pos((int) out[4], (int) out[5], (int) out[6]);   // Paper: 찾았을 때만 바꾼다
        }
        return found;
    }

    /**
     * Entity.updateFluidHeightAndDoFluidPushing 의 계산(touchingUnloadedChunk 검사는 부른 쪽): 몸통을 0.001 줄여 걸친 유체 칸의 가장 높은 표면(높이)과
     * 흐름 평균을 잰다. out = {속도에 더할 dx, dy, dz, 유체 높이}. 반환 = 유체에 닿았는가. 몹·플레이어(서버 물리 그림자)가 함께 쓴다.
     * out 이 7칸 이상이면 out[4..6] 에 닿은 용암 칸 중 훑는 순서로 마지막 칸(Paper lastLavaContact, 없으면 NaN)을, 물이면 out[4] 에 어느 유체든 있던 칸 수를 쓴다.
     */
    public static boolean scanFluid(ChunkLevel level, AABB bb, boolean water, boolean pushed, boolean player, double vx, double vz, double speed, double[] out) {
        AABB box = bb.deflate(0.001);
        int x0 = floor(box.minX()), x1 = ceil(box.maxX()), y0 = floor(box.minY()), y1 = ceil(box.maxY()), z0 = floor(box.minZ()), z1 = ceil(box.maxZ());
        double height = 0.0;
        boolean found = false;
        double fx = 0, fy = 0, fz = 0;
        int count = 0;
        boolean more = out.length >= 7, lava = !water && more;
        int wet = 0;
        if (lava) out[4] = out[5] = out[6] = Double.NaN;
        for (int bx = x0; bx < x1; bx++) {
            for (int by = y0; by < y1; by++) {
                for (int bz = z0; bz < z1; bz++) {
                    Pos p = new Pos(bx, by, bz);
                    int fluid = level.getFluidState(p);
                    if (fluid != Fluids.EMPTY) wet++;
                    if (water ? !Fluids.isWater(fluid) : !Fluids.isLava(fluid)) continue;
                    double top = (float) by + FluidTicker.height(fluid, level, p);
                    if (top >= box.minY()) {
                        found = true;
                        if (lava) {
                            out[4] = bx;
                            out[5] = by;
                            out[6] = bz;
                        }
                        height = Math.max(top - box.minY(), height);
                        if (pushed) {
                            double[] flow = FluidTicker.flow(level, p, fluid);
                            if (height < 0.4) {
                                flow[0] *= height;
                                flow[1] *= height;
                                flow[2] *= height;
                            }
                            fx += flow[0];
                            fy += flow[1];
                            fz += flow[2];
                            count++;
                        }
                    }
                }
            }
        }
        if (water && more) out[4] = wet;
        out[0] = out[1] = out[2] = 0.0;
        if (Math.sqrt(fx * fx + fy * fy + fz * fz) > 0.0) {
            if (count > 0) {
                fx *= 1.0 / count;
                fy *= 1.0 / count;
                fz *= 1.0 / count;
            }
            if (!player) {
                double len = Math.sqrt(fx * fx + fy * fy + fz * fz);
                if (len < 1.0E-4) {
                    fx = fy = fz = 0.0;
                } else {
                    fx /= len;
                    fy /= len;
                    fz /= len;
                }
            }
            fx *= speed;
            fy *= speed;
            fz *= speed;
            if (Math.abs(vx) < 0.003 && Math.abs(vz) < 0.003 && Math.sqrt(fx * fx + fy * fy + fz * fz) < 0.0045000000000000005) {
                double len = Math.sqrt(fx * fx + fy * fy + fz * fz);
                if (len < 1.0E-4) {
                    fx = fy = fz = 0.0;
                } else {
                    fx = fx / len * 0.0045000000000000005;
                    fy = fy / len * 0.0045000000000000005;
                    fz = fz / len * 0.0045000000000000005;
                }
            }
            out[0] = fx;
            out[1] = fy;
            out[2] = fz;
        }
        out[3] = height;
        return found;
    }

    public boolean isPlayer() { return false; }

    /** touchingUnloadedChunk: 몸통(1 넓힌) 아래 청크가 다 로드됐는가의 반대. */
    public boolean touchingUnloadedChunk() {
        AABB box = bb.inflate(1.0);
        return !level.hasChunksAt(floor(box.minX()), floor(box.minZ()), ceil(box.maxX()), ceil(box.maxZ()));
    }

    /** updateFluidOnEyes: 눈 높이가 유체 표면 아래인가. */
    private void updateFluidOnEyes() {
        wasEyeInWater = eyeInWater;
        eyeInWater = eyeInLava = false;
        double eye = eyeY() - 0.11111111F;
        Pos p = new Pos(floor(x), floor(eye), floor(z));
        int fluid = level.getFluidState(p);
        double top = (float) p.y() + FluidTicker.height(fluid, level, p);
        if (top > eye && !Fluids.isEmpty(fluid)) {
            eyeInWater = Fluids.isWater(fluid);
            eyeInLava = Fluids.isLava(fluid);
        }
    }

    public boolean isEyeInWater() { return eyeInWater; }

    /** isEyeInFluid(lava). */
    public boolean isEyeInLava() { return eyeInLava; }

    // ------------------------------------------------------------------ 저장(Entity.saveWithoutId / load)

    /** saveWithoutId: 공통 필드 뒤 addAdditionalSaveData. */
    public NbtCompound saveWithoutId(NbtCompound tag) {
        NbtList pos = new NbtList((byte) 6);
        pos.add(vehicle != null ? vehicle.x() : x);   // 탄 것은 탈것의 x·z
        pos.add(y);
        pos.add(vehicle != null ? vehicle.z() : z);
        tag.put("Pos", pos);
        NbtList motion = new NbtList((byte) 6);
        motion.add(vx);
        motion.add(vy);
        motion.add(vz);
        tag.put("Motion", motion);
        NbtList rot = new NbtList((byte) 5);
        rot.add(yRot);
        rot.add(xRot);
        tag.put("Rotation", rot);
        tag.putDouble("fall_distance", fallDistance);
        tag.putShort("Fire", (short) remainingFireTicks);
        tag.putShort("Air", (short) (int) (Integer) entityData.get(DATA_AIR_SUPPLY));
        tag.putBoolean("OnGround", onGround);
        tag.putBoolean("Invulnerable", invulnerable);
        tag.putInt("PortalCooldown", portalCooldown);
        tag.putIntArray("UUID", uuidToInts(uuid));
        if (hasCustomName()) tag.put("CustomName", org.domi.furnace.server.item.Codecs.textNbt(getCustomName()));
        if (isCustomNameVisible()) tag.putBoolean("CustomNameVisible", true);
        if (isSilent()) tag.putBoolean("Silent", true);
        if (isNoGravity()) tag.putBoolean("NoGravity", true);
        if (customData != null && !customData.tags().isEmpty()) tag.putCompound("data", customData);
        if (hasGlowingTag) tag.putBoolean("Glowing", true);
        int frozen = (Integer) entityData.get(DATA_TICKS_FROZEN);
        if (frozen > 0) tag.putInt("TicksFrozen", frozen);
        if (hasVisualFire) tag.putBoolean("HasVisualFire", true);
        if (!persist) tag.putBoolean("Bukkit.persist", false);   // Paper 더한 키: 기본값이 아닐 때만
        if (persistentInvisibility) tag.putBoolean("Bukkit.invisible", true);
        if (org.domi.furnace.server.entity.view.EntityViewRules.isHiddenByDefaultBy(org.domi.furnace.server.entity.view.EntityViewRules.NO_PLUGIN, uuid)) tag.putBoolean("Bukkit.visibleByDefault", false);
        if (freezeLocked) tag.putBoolean("Paper.FreezeLock", true);
        if (spawnReason != null) tag.putString("Paper.SpawnReason", spawnReason);
        if (spawnedViaMobSpawner) tag.putBoolean("Paper.FromMobSpawner", true);
        if (fromNetherPortal) tag.putBoolean("Paper.FromNetherPortal", true);
        if (spawnOrigin != null) {   // Paper Entity#getOrigin: NBT Paper.Origin(x,y,z). 월드는 Paper 가 UUID 라 Furnace 는 차원 키를 따로 쓴다
            NbtList o = new NbtList(org.domi.furnace.server.net.io.nbt.NbtIo.TAG_DOUBLE);
            for (double d : spawnOrigin) o.add(d);
            tag.put("Paper.Origin", o);
            OriginWorld.write(tag, spawnOriginWorld);
        }
        if (maxAirSupplyNow() != getMaxAirSupply()) tag.putInt("Bukkit.MaxAirSupply", maxAirSupplyNow());
        if (!commandTags.isEmpty()) {
            NbtList tagList = new NbtList(org.domi.furnace.server.net.io.nbt.NbtIo.TAG_STRING);
            for (String t : commandTags) tagList.add(t);
            tag.put("Tags", tagList);
        }
        addAdditionalSaveData(tag);
        var hooks = overrides;
        if (hooks != null) hooks.beforeSave(this);   // 사용자 엔티티 종류: 동작 데이터를 영속 데이터에
        NbtCompound pdc = persistentData;
        if (pdc != null && !pdc.tags().isEmpty()) tag.putCompound("BukkitValues", pdc.copy());   // 플러그인 영속 데이터(Paper 와 같은 키)
        if (!passengers.isEmpty()) {
            NbtList list = new NbtList(org.domi.furnace.server.net.io.nbt.NbtIo.TAG_COMPOUND);
            for (Rider r : passengers) {
                if (!(r instanceof Entity e)) continue;   // 플레이어는 자기 데이터에 저장된다
                NbtCompound t = e.saveAsPassenger();
                if (t != null) list.add(t);
            }
            if (list.size() > 0) tag.put("Passengers", list);
        }
        return tag;
    }

    /** EntityType.canSerialize: 번개처럼 저장하지 않는 종류는 false. */
    public boolean shouldSave() { return true; }

    /** Entity.onlyOpCanSetNbt: 아이템의 entity_data 를 관리자만 적용할 수 있는 종류(명령 블록 수레). */
    public boolean onlyOpCanSetNbt() { return false; }

    /** Entity.save: 탄 것은 탈것이 저장한다(null). 아니면 saveAsPassenger(승객까지 재귀). */
    public NbtCompound save() { return vehicle != null ? null : saveAsPassenger(); }

    public void load(NbtCompound tag) {
        NbtList pos = tag.getList("Pos"), motion = tag.getList("Motion"), rot = tag.getList("Rotation");
        double mx = motion == null || motion.size() < 3 ? 0 : num(motion, 0);
        double my = motion == null || motion.size() < 3 ? 0 : num(motion, 1);
        double mz = motion == null || motion.size() < 3 ? 0 : num(motion, 2);
        setDeltaMovement(Math.abs(mx) > 10.0 ? 0.0 : mx, Math.abs(my) > 10.0 ? 0.0 : my, Math.abs(mz) > 10.0 ? 0.0 : mz);
        hasImpulse = true;
        double px = pos == null || pos.size() < 3 ? 0 : num(pos, 0);
        double py = pos == null || pos.size() < 3 ? 0 : num(pos, 1);
        double pz = pos == null || pos.size() < 3 ? 0 : num(pos, 2);
        px = Math.clamp(px, -3.0000512E7, 3.0000512E7);
        py = Math.clamp(py, -2.0E7, 2.0E7);
        pz = Math.clamp(pz, -3.0000512E7, 3.0000512E7);
        setPosRaw(px, py, pz);
        xo = xOld = px;
        yo = yOld = py;
        zo = zOld = pz;
        float yr = rot == null || rot.size() < 2 ? 0 : (float) num(rot, 0), xr = rot == null || rot.size() < 2 ? 0 : (float) num(rot, 1);
        setYRot(yr);
        setXRot(xr);
        yRotO = yRot;
        xRotO = xRot;
        syncLoadedRotation();
        fallDistance = tag.getDouble("fall_distance");
        remainingFireTicks = tag.getShort("Fire");
        if (tag.contains("Air")) entityData.set(DATA_AIR_SUPPLY, (int) tag.getShort("Air"));
        onGround = tag.getBoolean("OnGround");
        invulnerable = tag.getBoolean("Invulnerable");
        portalCooldown = tag.getIntOr0("PortalCooldown");
        if (tag.tags().get("UUID") instanceof int[] u && u.length == 4) uuid = new UUID((long) u[0] << 32 | u[1] & 0xFFFFFFFFL, (long) u[2] << 32 | u[3] & 0xFFFFFFFFL);
        if (Double.isFinite(x) && Double.isFinite(y) && Double.isFinite(z)) setPos(x, y, z);
        var customName = org.domi.furnace.server.item.Codecs.textOrNull(tag.tags().get("CustomName"));   // 없거나 읽지 못하면 이름을 지운다
        if (customName != null || entityData.get(DATA_CUSTOM_NAME) != null) {
            entityData.set(DATA_CUSTOM_NAME, customName);
            onCustomNameChanged();
        }
        setCustomNameVisible(tag.getBoolean("CustomNameVisible"));
        entityData.set(DATA_SILENT, tag.getBoolean("Silent"));
        entityData.set(DATA_NO_GRAVITY, tag.getBoolean("NoGravity"));
        customData = tag.tags().get("data") instanceof NbtCompound c ? c : null;
        setGlowingTag(tag.getBoolean("Glowing"));
        entityData.set(DATA_TICKS_FROZEN, tag.getIntOr0("TicksFrozen"));
        hasVisualFire = tag.getBoolean("HasVisualFire");
        persist = !tag.contains("Bukkit.persist") || tag.getBoolean("Bukkit.persist");
        if (tag.contains("Bukkit.invisible")) {
            boolean inv = tag.getBoolean("Bukkit.invisible");
            setInvisible(inv);
            persistentInvisibility = inv;
        }
        if (tag.contains("Bukkit.visibleByDefault") && !tag.getBoolean("Bukkit.visibleByDefault")) {
            org.domi.furnace.server.entity.view.EntityViewRules.setHiddenByDefault(org.domi.furnace.server.entity.view.EntityViewRules.NO_PLUGIN, uuid, true, apiTasks(), false);
        }
        if (tag.contains("Paper.FreezeLock")) freezeLocked = tag.getBoolean("Paper.FreezeLock");
        spawnedViaMobSpawner = tag.getBoolean("Paper.FromMobSpawner");
        fromNetherPortal = tag.getBoolean("Paper.FromNetherPortal");
        if (tag.contains("Paper.SpawnReason")) spawnReason = tag.getString("Paper.SpawnReason");
        if (spawnReason == null) {   // Paper: 이유가 없는 옛 저장은 스포너 표시·사라지지 않는 동물에서 짐작한다
            boolean animal = this instanceof Mob m && (this instanceof Animal || this instanceof AbstractFish) && !m.removeWhenFarAway(0.0);
            spawnReason = spawnedViaMobSpawner ? "SPAWNER" : animal && !tag.getBoolean("PersistenceRequired") ? "NATURAL" : "DEFAULT";
        }
        if (tag.tags().get("Paper.Origin") instanceof NbtList o && o.size() == 3 && o.get(0) instanceof Double && o.get(1) instanceof Double && o.get(2) instanceof Double) {
            spawnOrigin = new double[] {(Double) o.get(0), (Double) o.get(1), (Double) o.get(2)};
            spawnOriginWorld = OriginWorld.read(tag);
        }
        if (tag.contains("Bukkit.MaxAirSupply")) maxAirTicks = tag.getIntOr0("Bukkit.MaxAirSupply");
        commandTags.clear();
        if (tag.tags().get("Tags") instanceof NbtList tagList) {
            int n = Math.min(tagList.size(), 1024);
            for (int i = 0; i < n; i++) commandTags.add(tagList.get(i) instanceof String t ? t : "");
        }
        readAdditionalSaveData(tag);
        persistentData = tag.tags().get("BukkitValues") instanceof NbtCompound pdc && !pdc.tags().isEmpty() ? pdc.copy() : null;
    }

    // ------------------------------------------------------------------ 플러그인(EntityScheduler·영속 데이터)

    private volatile EntityTasks apiTasks;
    /** 플러그인 영속 데이터(BukkitValues) — 소유 region 스레드에서만. 없으면 null. */
    private NbtCompound persistentData;

    private java.lang.ref.WeakReference<Entity> weakSelf;

    /** 자기를 가리키는 약한 참조 하나 — 플러그인 손잡이를 만들 때마다 새로 만들지 않는다(소유 스레드). */
    public java.lang.ref.WeakReference<Entity> weakSelf() {
        var w = weakSelf;
        if (w == null) weakSelf = w = new java.lang.ref.WeakReference<>(this);
        return w;
    }

    /** 플러그인 작업 대기열(처음 부를 때 만든다, 아무 스레드). */
    public EntityTasks apiTasks() {
        EntityTasks t = apiTasks;
        if (t != null) return t;
        synchronized (this) {
            if (apiTasks == null) {
                apiTasks = new EntityTasks(this);
                if (removalReason != null) apiTasks.retire();
            }
            return apiTasks;
        }
    }

    /**
     * Paper restoreFrom 의 CraftEntity#setHandle: 차원을 건너며 빠진 옛 엔티티의 플러그인 작업 대기열을 이 새 엔티티가 이어 받는다 — 플러그인이 쥔 핸들의
     * 지금 상태·EntityScheduler 가 새 엔티티를 따라간다. 레벨에 넣기 전에(새 엔티티의 레벨 스레드에서) 부른다. 넣지 못하면 addFreshEntity 가 retire 한다.
     */
    void inheritApiTasks(EntityTasks t) {
        if (t == null) return;
        synchronized (this) {
            if (apiTasks != null && apiTasks != t) {   // 새 엔티티에 벌써 대기열이 생겼다(있을 수 없다) — 옛 것은 이어 받지 못한다
                t.retire();
                return;
            }
            apiTasks = t;
        }
        if (t.owner() instanceof Entity old && old.pluginView != null) retainPluginView(old.pluginView);   // 플러그인 쪽 객체도 따라온다(그 안의 마지막 피해 등)
        t.rebind(this);
    }

    /** 대기열이 있으면(없으면 null). 소유 region 스레드가 틱마다. */
    public EntityTasks apiTasksOrNull() { return apiTasks; }

    /** 원인 사슬(B4): 이 엔티티를 만들었거나 켠 원인. 원인 추적이 켜져 있을 때만 적힌다(plugin.Causes.tracking). 저장하지 않는다. */
    private org.domi.furnace.api.event.cause.CauseChain origin;

    /** 적힌 원인, 없으면 바닐라가 아는 만큼(derivedOrigin — 투사체·TNT 의 주인). 엔티티 자신은 들어 있지 않다. */
    public org.domi.furnace.api.event.cause.CauseChain origin() {
        return origin != null ? origin : derivedOrigin();
    }

    /** 넣기(addFreshEntity) 전에 소유 스레드에서. null 이면 지운다. */
    public void setOrigin(org.domi.furnace.api.event.cause.CauseChain origin) { this.origin = origin; }

    /** 적힌 원인이 없을 때 — 기본은 모름. 주인을 아는 엔티티가 덮어쓴다. */
    protected org.domi.furnace.api.event.cause.CauseChain derivedOrigin() { return org.domi.furnace.api.event.cause.CauseChain.NONE; }

    /** 영속 데이터의 사용자 엔티티 종류 키(furnace:custom_type). 없으면 null — 소유 region 스레드에서만. */
    public final String customTypeKey() {
        NbtCompound pdc = persistentData;
        return pdc != null && pdc.tags().get(CUSTOM_TYPE) instanceof String k ? k : null;
    }

    /** 사용자 엔티티 종류 키·동작 데이터의 영속 데이터 이름(공개 API CustomEntities). */
    public static final String CUSTOM_TYPE = "furnace:custom_type", CUSTOM_DATA = "furnace:custom_data";

    /** 영속 데이터(BukkitValues) 전체를 바꾼다(비어 있으면 없앤다 — load 가 BukkitValues 를 읽는 것과 같은 규칙). */
    public void replacePersistentData(NbtCompound values) {
        persistentData = values == null || values.tags().isEmpty() ? null : values.copy();
    }

    /** 영속 데이터 — create 면 없을 때 빈 것을 만든다. 소유 region 스레드에서만. */
    public NbtCompound persistentData(boolean create) {
        if (persistentData == null && create) persistentData = new NbtCompound();
        return persistentData;
    }

    private static double num(NbtList list, int i) { return list.get(i) instanceof Number n ? n.doubleValue() : 0.0; }

    protected abstract void addAdditionalSaveData(NbtCompound tag);

    protected abstract void readAdditionalSaveData(NbtCompound tag);

    /** {@link #uuidToInts} 의 반대. */
    public static UUID uuidFromInts(int[] u) { return new UUID((long) u[0] << 32 | u[1] & 0xFFFFFFFFL, (long) u[2] << 32 | u[3] & 0xFFFFFFFFL); }

    static int[] uuidToInts(UUID u) {
        long m = u.getMostSignificantBits(), l = u.getLeastSignificantBits();
        return new int[] {(int) (m >> 32), (int) m, (int) (l >> 32), (int) l};
    }

    // ------------------------------------------------------------------ 탑승(바닐라 Entity 의 vehicle/passengers 부분)

    @Override
    public final Rider vehicle() { return vehicle; }

    @Override
    public final boolean isPassenger() { return vehicle != null; }

    @Override
    public final java.util.List<Rider> passengers() { return passengers; }

    @Override
    public final boolean isVehicle() { return !passengers.isEmpty(); }

    @Override
    public void setVehicleField(Rider v) { vehicle = v; }

    @Override
    public void setPassengersField(java.util.List<Rider> list) { passengers = list; }

    @Override
    public final org.domi.furnace.server.block.ChunkLevel levelNow() { return level; }

    @Override
    public void setBoardingCooldown(int ticks) { boardingCooldown = ticks; }

    public int boardingCooldown() { return boardingCooldown; }

    @Override
    public float riderYRot() { return yRot; }

    @Override public float riderXRot() { return xRot; }

    @Override public String dimensionKey() { return level.dimension(); }

    @Override public String typeName() { return type.name(); }

    /** 선택자 name=: 이름 문자열(커스텀 이름이 없으면 종류 이름, 예: Zombie). */
    @Override public String selectorName() { return getName().getString(); }

    /** 바닐라 Entity.getDisplayName: 팀 서식(접두사·이름·접미사·색) + 엔티티 호버(show_entity: 종류·UUID·이름) + 삽입 텍스트(UUID). */
    @Override public org.domi.furnace.api.text.Text displayName() {
        var n = getName();
        return org.domi.furnace.server.scores.PlayerTeam.formatNameForTeam(getTeam(), n)
                .hoverEvent(org.domi.furnace.api.text.HoverEvent.showEntity(type.name(), uuid(), n))
                .insertion(uuid().toString());
    }

    // ------------------------------------------------------------------ 명령 태그(Entity.tags, NBT "Tags")

    /** 바닐라 Entity.tags: HashSet 순서가 저장·목록 순서가 된다. */
    private final java.util.Set<String> commandTags = new java.util.HashSet<>();

    @Override public java.util.Set<String> getTags() { return java.util.Collections.unmodifiableSet(commandTags); }

    @Override public boolean addTag(String tag) { return commandTags.size() < 1024 && commandTags.add(tag); }

    @Override public boolean removeTag(String tag) { return commandTags.remove(tag); }

    private static final int FLAG_SHIFT_KEY_DOWN = 1;

    @Override
    public boolean isShiftKeyDown() { return ((Byte) entityData.get(DATA_SHARED_FLAGS) & 1 << FLAG_SHIFT_KEY_DOWN) != 0; }

    public void setShiftKeyDown(boolean v) { setSharedFlag(FLAG_SHIFT_KEY_DOWN, v); }

    /**
     * Entity.shouldBeSaved 의 탈것 부분(Paper): 승객이 아니고, 플레이어를 태운 탈것이 아니다 — 하나만 태운 탈것은 그 플레이어 데이터의
     * RootVehicle 로 저장되고, 둘 이상이면 마지막 하나가 나갈 때 그렇게 된다.
     */
    public final boolean savedWithChunk() { return vehicle == null && !carriesPlayer(); }

    /** startRiding(vehicle) = startRiding(vehicle, false). */
    public boolean startRiding(Rider v) { return startRiding(v, false); }

    /** startRiding(vehicle, force): 승객 쪽 canRide·탈것 쪽 canAddPassenger 를 보고(force 면 생략) 탄다. */
    public boolean startRiding(Rider v, boolean force) { return mount(this, v, force); }

    /**
     * 월드에 아직 넣지 않은 묶음 안에서 강제로 태우기(바닐라 loadEntityRecursive 의 startRiding(vehicle, true)). 탑승 이벤트는 내지 않는다 — Paper 는 탈것이
     * 월드에 든 뒤(valid)에만 VehicleEnterEvent·EntityMountEvent 를 부르므로, 묶음째 넣을 엔티티끼리 태울 때는 이벤트가 없다.
     */
    public boolean startRidingBeforeAdd(Entity v) { return mount(this, v, true, false); }

    /**
     * 월드 밖(샌드박스) 엔티티끼리의 탑승 맞춤: 이벤트 없이 startRiding(v, force) 의 규칙(같은 탈것·순환·canRide·canAddPassenger)을 그대로 본다.
     * 호환 계층이 월드 밖에서 서로 태운 연결을 샌드박스에도 거울처럼 두어 종류별 규칙(보트 2명·수레 1명 등)과 다시 타기 기다림(boardingCooldown)이 바닐라와 같게 한다.
     */
    public boolean mountInSandbox(Entity v, boolean force) { return mount(this, v, force, false); }

    /** 월드 밖 엔티티가 탈것에서 내린다(연결만 끊는다 — 내릴 자리로 옮기지 않는다). 타 있었으면 true. */
    public boolean dismountInSandbox() {
        if (!isPassenger()) return false;
        removeVehicle();
        return true;
    }

    /** 월드 밖 엔티티의 승객을 모두 내린다(연결만 — 뒤에서부터). 있었으면 true. */
    public boolean ejectInSandbox() {
        if (passengers.isEmpty()) return false;
        for (int i = passengers.size() - 1; i >= 0; i--) {
            Rider p = passengers.get(i);
            p.setVehicleField(null);
            removePassenger(this, p);
        }
        return true;
    }

    /**
     * 바닐라 Entity.startRiding 본문(Rider 공용): 같은 탈것이면 거짓, 탈것이 승객을 못 받으면 거짓, 탈것 사슬에 내가 있으면 거짓.
     * 이미 탔으면 내리고, 자세를 서기로 바꾸고, 연결한다. 끝에서 탈것 + 승객 전체의 플레이어에게 started_riding.
     * 부르는 스레드가 두 쪽을 모두 가져야 한다. 승객이 다른 region 에 있었으면 그 자리에서 탈것의 region 으로 옮긴다.
     */
    static boolean mount(Rider r, Rider v, boolean force) { return mount(r, v, force, true); }

    private static boolean mount(Rider r, Rider v, boolean force, boolean events) {
        if (v == r.vehicle() || v == r) return false;
        // 바닐라 startRiding 첫 줄(레벨이 다르면 거짓). 사라진 플레이어(죽고 20틱 뒤·퇴장)는 바닐라에서 레벨에 없는 것이라 탈것·승객이 될 수 없다
        if (v instanceof Player || r instanceof Player) {
            if (events && !r.dimensionKey().equals(v.dimensionKey())) return false;
            if (v instanceof Player && v.isRemoved() || r instanceof Player && r.isRemoved()) return false;
        }
        if (v instanceof Entity ve && !ve.couldAcceptPassenger()) return false;
        if (!force && !(v instanceof Entity ve && ve.shouldSave())) return false;   // 저장하지 않는 종류(플레이어·낚시찌)에는 강제로만 탄다(Paper)
        if (r.hasIndirectPassenger(v)) return false;
        if (!force && !(r.canRide(v) && (v instanceof Entity ve ? ve.canAddPassenger(r) : !v.isVehicle()))) return false;
        if (events && !gameEventsOf(v).entityMount(r, v)) return false;   // 플러그인 VehicleEnterEvent·EntityMountEvent 취소
        if (r.isPassenger()) dismount(r, org.domi.furnace.api.event.entity.DismountReason.SWITCH_VEHICLE);
        if (r instanceof Entity e) e.setPose(POSE_STANDING);
        r.setVehicleField(v);
        addPassenger(v, r);
        notifyStartedRiding(v);
        if (events) org.domi.furnace.server.world.Region.gatherRiders(r);
        return true;
    }

    private static org.domi.furnace.server.plugin.GameEvents gameEventsOf(Rider r) {
        if (r instanceof Player p) return p.gameEvents();
        var level = ((Entity) r).level;
        return level == null ? org.domi.furnace.server.plugin.GameEvents.NONE : level.gameEvents();
    }

    /** 바닐라 startRiding 끝: 탈것과 그 승객들(getIndirectPassengers) 중 플레이어마다 started_riding. */
    private static void notifyStartedRiding(Rider v) {
        java.util.List<Rider> all = new java.util.ArrayList<>();
        v.collectIndirectPassengers(all);
        for (Rider p : all) if (p instanceof Player pl) pl.triggerAdvancement(a -> a.triggerPlayerOnly("minecraft:started_riding"));
    }

    /** canRide(vehicle): 웅크리지 않았고 다시 타기 기다림이 끝났다. */
    @Override
    public boolean canRide(Rider v) { return !isShiftKeyDown() && boardingCooldown <= 0; }

    /** canAddPassenger: 기본은 승객이 없을 때만. */
    protected boolean canAddPassenger(Rider r) { return passengers.isEmpty(); }

    /** couldAcceptPassenger. */
    protected boolean couldAcceptPassenger() { return true; }

    /** addPassenger: 서버에서 플레이어는 첫 승객이 플레이어가 아니면 맨 앞에 넣는다(조종자가 된다). 그 승객을 출처로 entity_mount. */
    private static void addPassenger(Rider v, Rider r) {
        if (r.vehicle() != v) throw new IllegalStateException("Use x.startRiding(y), not y.addPassenger(x)");
        java.util.List<Rider> passengers = v.passengers();
        if (passengers.isEmpty()) {
            v.setPassengersField(java.util.List.of(r));
        } else {
            java.util.ArrayList<Rider> l = new java.util.ArrayList<>(passengers);
            if (r instanceof Player && !(v.firstPassenger() instanceof Player)) l.add(0, r);
            else l.add(r);
            v.setPassengersField(java.util.List.copyOf(l));
        }
        ridingGameEvent(v, org.domi.furnace.server.world.gameevent.GameEvent.ENTITY_MOUNT, r);
    }

    /** 탈것 자리에서 승객을 출처로 내는 게임 이벤트. */
    private static void ridingGameEvent(Rider v, org.domi.furnace.server.world.gameevent.GameEvent event, Rider r) {
        var level = v.levelNow();
        if (level != null) level.gameEvent(event, new Vec3(v.x(), v.y(), v.z()), org.domi.furnace.server.world.gameevent.GameEventContext.of(r));
    }

    /** removePassenger: 빼고 그 승객의 다시 타기 기다림을 60 틱으로, 그 승객을 출처로 entity_dismount. */
    private static void removePassenger(Rider v, Rider r) {
        java.util.List<Rider> passengers = v.passengers();
        if (r.vehicle() == v) throw new IllegalStateException("Use x.stopRiding(y), not y.removePassenger(x)");
        if (passengers.size() == 1 && passengers.get(0) == r) {
            v.setPassengersField(java.util.List.of());
        } else {
            java.util.ArrayList<Rider> l = new java.util.ArrayList<>(passengers.size());
            for (Rider p : passengers) if (p != r) l.add(p);
            v.setPassengersField(java.util.List.copyOf(l));
        }
        r.setBoardingCooldown(60);
        ridingGameEvent(v, org.domi.furnace.server.world.gameevent.GameEvent.ENTITY_DISMOUNT, r);
    }

    /** removeVehicle: 연결만 끊는다. */
    public final void removeVehicle() { unlinkVehicle(this); }

    static void unlinkVehicle(Rider r) {
        Rider v = r.vehicle();
        if (v != null) {
            boolean forced = r.dismountForced() || v.isRemoved();
            var reason = r.dismountReason();
            if (reason == null) reason = v.isRemoved() ? org.domi.furnace.api.event.entity.DismountReason.VEHICLE_REMOVED : org.domi.furnace.api.event.entity.DismountReason.OTHER;
            if (!gameEventsOf(v).entityDismount(r, v, !forced, reason) && !forced) return;   // 플러그인 VehicleExitEvent·EntityDismountEvent 취소
            r.setVehicleField(null);
            removePassenger(v, r);
        }
    }

    /** stopRiding: 기본은 removeVehicle(살아 있는 것은 내릴 자리로 옮긴다 — LivingEntity). */
    @Override
    public void stopRiding() { removeVehicle(); }

    private boolean dismountForced;

    /** Paper Entity#getOrigin: 이 엔티티가 처음 월드에 들어간 자리(청크에서 읽혀 들어온 것은 저장된 값, 없으면 null). */
    private double[] spawnOrigin;
    /** spawnOrigin 의 월드 UID(Paper.OriginWorld, null 이면 지금 있는 월드). */
    private java.util.UUID spawnOriginWorld;

    public double[] spawnOrigin() { return spawnOrigin == null ? null : spawnOrigin.clone(); }

    public java.util.UUID spawnOriginWorld() { return spawnOriginWorld; }

    /** 호환 계층(Paper 필드 {@code origin}): 처음 자리를 바꾼다(null 이면 모름). */
    public void spawnOrigin(double[] at) { spawnOrigin = at == null ? null : at.clone(); }

    /** 처음 레벨에 넣을 때 한 번(이미 있으면 그대로) — 바닐라 밖 Paper 규칙. */
    public void markOrigin(String dimension) {
        if (spawnOrigin != null) return;
        spawnOrigin = new double[] {x, y, z};
        spawnOriginWorld = OriginWorld.uid(dimension);
    }

    /** 플러그인 CreatureSpawnEvent 의 스폰 이유(CraftBukkit SpawnReason 이름). 레벨에 넣기 전에 정하며, 없으면 DEFAULT. */
    private String spawnReason;
    /** Paper: 스포너(시련 스포너 포함)·네더 차원문 블록이 낳은 엔티티 표시(NBT Paper.FromMobSpawner·Paper.FromNetherPortal). */
    public boolean spawnedViaMobSpawner, fromNetherPortal;

    public String spawnReason() { return spawnReason == null ? "DEFAULT" : spawnReason; }

    public Entity spawnReason(String reason) { spawnReason = reason; return this; }

    /** 이번 스폰 이벤트에만 실을 이유(없으면 null) — Paper {@code addFreshEntity(entity, reason)} 의 이벤트는 엔티티가 든 이유가 아니라 이 인자를 싣는다. */
    private String spawnEventReason;

    /** 스폰 이벤트에 실을 이유. */
    public String spawnEventReason() { return spawnEventReason == null ? spawnReason() : spawnEventReason; }

    /** Paper {@code ServerLevel#addEntity(entity, reason)} 의 머리: 이유가 아직 없으면 이것이 되고, 이미 있으면(저장에서 읽음 …) 이벤트에만 싣는다. */
    public void addingWithReason(String reason) {
        if (spawnReason == null) spawnReason = reason;
        spawnEventReason = reason;
    }

    /** 넣기가 끝났다 — 다시 넣을 때는 든 이유로 돌아간다. */
    public void addedWithReason() { spawnEventReason = null; }

    @Override public boolean dismountForced() { return dismountForced; }

    @Override public void setDismountForced(boolean forced) { dismountForced = forced; }

    private org.domi.furnace.api.event.entity.DismountReason dismountReason;

    @Override public org.domi.furnace.api.event.entity.DismountReason dismountReason() { return dismountReason; }

    @Override public void setDismountReason(org.domi.furnace.api.event.entity.DismountReason reason) { dismountReason = reason; }

    /** 까닭을 달고 stopRiding. */
    public static void dismount(Rider r, org.domi.furnace.api.event.entity.DismountReason reason) {
        var was = r.dismountReason();
        r.setDismountReason(reason);
        try { r.stopRiding(); } finally { r.setDismountReason(was); }
    }

    /** 까닭을 달고 {@link #stopRidingForced(Rider)}. */
    public static void stopRidingForced(Rider r, org.domi.furnace.api.event.entity.DismountReason reason) {
        var was = r.dismountReason();
        r.setDismountReason(reason);
        try { stopRidingForced(r); } finally { r.setDismountReason(was); }
    }

    /**
     * 호환 계층({@code EntityEdit.StopRiding}): Paper {@code stopRiding(suppressCancellation)}, unlinkOnly 면 {@code removeVehicle(suppressCancellation)}
     * (내릴 자리로 옮기지 않고 탑승만 끊는다).
     */
    public static void leaveVehicle(Rider r, boolean suppressCancellation, boolean unlinkOnly) {
        var reason = r.dismountReason();
        boolean forced = r.dismountForced();
        r.setDismountReason(org.domi.furnace.api.event.entity.DismountReason.PLUGIN);
        if (suppressCancellation) r.setDismountForced(true);
        try {
            if (unlinkOnly) unlinkVehicle(r); else r.stopRiding();
        } finally {
            r.setDismountForced(forced);
            r.setDismountReason(reason);
        }
    }

    /** 플러그인 EntityDismountEvent 를 취소할 수 없는 stopRiding(CraftBukkit stopRiding(true)). */
    public static void stopRidingForced(Rider r) {
        boolean was = r.dismountForced();
        r.setDismountForced(true);
        try { r.stopRiding(); } finally { r.setDismountForced(was); }
    }

    /** ejectPassengers: 뒤에서부터 내린다. */
    public void ejectPassengers() { ejectPassengers(org.domi.furnace.api.event.entity.DismountReason.EJECT); }

    public void ejectPassengers(org.domi.furnace.api.event.entity.DismountReason reason) { ejectPassengers(this, reason); }

    /** ejectPassengers(엔티티·플레이어 공용). */
    public static void ejectPassengers(Rider v, org.domi.furnace.api.event.entity.DismountReason reason) {
        java.util.List<Rider> passengers = v.passengers();
        for (int i = passengers.size() - 1; i >= 0; i--) if (passengers.get(i).vehicle() == v) stopRidingForced(passengers.get(i), reason);
    }

    /**
     * LivingEntity.dismountVehicle 의 내릴 자리: 승객이 지워졌으면 그 자리, 탈것이 남아 있고 차원문 블록 위가 아니면 탈것이 정한 자리, 아니면
     * 제자리에서 둘 중 높은 y — 몸이 4 이하면 거기서 가장 가까운 빈 곳.
     */
    static Vec3 dismountSpot(Rider r, Rider v) {
        if (r.isRemoved()) return new Vec3(r.x(), r.y(), r.z());
        var level = r.levelNow();
        if (!v.isRemoved() && (level == null || !org.domi.furnace.server.block.B.isTag(level.getBlockState(v.blockPosition()), "minecraft:portals"))) {
            return v.getDismountLocationForPassenger(r);
        }
        double py = Math.max(r.y(), v.y());
        float w = r.bbWidth(), h = r.bbHeight();
        if (level == null || w > 4.0F || h > 4.0F) return new Vec3(r.x(), py, r.z());
        double half = h / 2.0, cy = py + half;
        double[] free = org.domi.furnace.server.block.FreePosition.find(level, org.domi.furnace.server.block.CollisionContext.of(r),
                org.domi.furnace.server.block.FreePosition.ofSize(r.x(), cy, r.z(), w, h, w), r.x(), cy, r.z(), w, h, w);
        return free == null ? new Vec3(r.x(), py, r.z()) : new Vec3(free[0], free[1] - half, free[2]);
    }

    @Override
    public final void positionRider(Rider r) {
        if (hasPassenger(r)) placeRider(r);
    }

    /** positionRider(passenger, moveFunction): 승객 위치 = 탈것의 승객 부착점 − 승객의 탈것 부착점. 덮어쓰는 종류는 뒤에 몸 회전 등을 더 맞춘다. */
    protected void placeRider(Rider r) {
        Vec3 at = getPassengerRidingPosition(r);
        Vec3 off = r.vehicleAttachmentPoint(this);
        r.setRidingPos(at.x() - off.x(), at.y() - off.y(), at.z() - off.z());
    }

    /** getPassengerRidingPosition: 위치 + getPassengerAttachmentPoint(승객, 몸 크기, 1). */
    public Vec3 getPassengerRidingPosition(Rider r) { return new Vec3(x, y, z).add(getPassengerAttachmentPoint(r, 1.0F)); }

    /** getPassengerAttachmentPoint(passenger, dimensions, scale): 기본은 그 승객 순번의 부착점. */
    protected Vec3 getPassengerAttachmentPoint(Rider r, float scale) { return getDefaultPassengerAttachmentPoint(r); }

    /** getDefaultPassengerAttachmentPoint(vehicle, passenger, attachments): 승객 순번(없으면 -1 → 0 번)으로 고른다. */
    protected final Vec3 getDefaultPassengerAttachmentPoint(Rider r) {
        return EntityAttachments.passenger(type, passengers.indexOf(r), yRot, dimH, dimensionScale());
    }

    /** getVehicleAttachmentPoint(vehicle): 종류의 탈것 부착점. */
    @Override
    public Vec3 vehicleAttachmentPoint(Rider v) { return EntityAttachments.vehicle(type, yRot, dimensionScale()); }

    @Override
    public void setRidingPos(double nx, double ny, double nz) { setPos(nx, ny, nz); }

    /** 지금 몸 크기가 종류 크기의 몇 배인가(EntityDimensions.scale — 부착점에 곱한다). */
    protected float dimensionScale() { return 1.0F; }

    /** dismountTo: 내린 자리로 옮긴다. */
    public void dismountTo(double nx, double ny, double nz) { teleportTo(nx, ny, nz); }

    /** getCollisionHorizontalEscapeVector(vehicleWidth, passengerWidth, yaw): 그 방향으로 두 몸이 겹치지 않을 만큼(사각형 가장자리까지). */
    protected static Vec3 collisionHorizontalEscapeVector(double vehicleWidth, double passengerWidth, float yaw) {
        double d = (vehicleWidth + passengerWidth + 1.0E-5F) / 2.0;
        float f = -org.domi.furnace.server.entity.ai.control.Mth.sin(yaw * (float) (Math.PI / 180.0));
        float g = org.domi.furnace.server.entity.ai.control.Mth.cos(yaw * (float) (Math.PI / 180.0));
        float h = Math.max(Math.abs(f), Math.abs(g));
        return new Vec3(f * d / h, 0.0, g * d / h);
    }

    /** getDismountLocationForPassenger: 기본은 내 몸통 꼭대기 가운데. */
    @Override
    public Vec3 getDismountLocationForPassenger(Rider r) { return new Vec3(x, bb.maxY(), z); }

    /** getControllingPassenger: 조종하는 승객(기본 없음). */
    @Override
    public Rider getControllingPassenger() { return null; }

    /** isEffectiveAi: 스스로 움직이는가. NoAI 몹과 표시 갑옷 거치대가 덮는다. */
    protected boolean isEffectiveAi() { return true; }

    /** isControlledByClient: 조종하는 승객이 플레이어거나, 그 승객도 플레이어가 조종하고 있는가. */
    public boolean isControlledByClient() {
        Rider ctl = getControllingPassenger();
        return ctl instanceof Player || ctl instanceof Entity e && e.isControlledByClient();
    }

    /** isControlledByLocalInstance(서버): 플레이어가 조종하면 거짓(움직임은 클라이언트가 정한다), 아니면 스스로 움직이는가. */
    public final boolean isControlledByLocalInstance() { return !(getControllingPassenger() instanceof Player) && isEffectiveAi(); }

    public final boolean hasControllingPassenger() { return getControllingPassenger() != null; }

    /** getControlledVehicle: 내가 조종하는 탈것. */
    public final Entity getControlledVehicle() { return vehicle instanceof Entity v && v.getControllingPassenger() == this ? v : null; }

    /** dismountsUnderwater: dismounts_underwater 종류 태그. */
    public boolean dismountsUnderwater() { return typeInTag("minecraft:dismounts_underwater"); }

    @Override
    public boolean canControlVehicle() { return !typeInTag("minecraft:non_controlling_rider"); }

    public boolean typeInTag(String tag) {
        int[] ids = EntityTypeTags.ids(tag);
        if (ids == null) return false;
        for (int i : ids) if (i == type.id()) return true;
        return false;
    }

    /** rideTick: 속도를 지우고 틱한 뒤 탈것이 다시 자리를 잡아 준다. */
    public void rideTick() {
        setDeltaMovement(0.0, 0.0, 0.0);
        tickEntry();
        if (vehicle != null) vehicle.positionRider(this);
    }

    /** 승객을 저장할 묶음(saveAsPassenger): 저장하지 않는 상태면 null. */
    public NbtCompound saveAsPassenger() {
        if (!shouldSave() || !persist) return null;   // Paper: persist 가 꺼졌으면 저장하지 않는다
        if (isRemoved() && !removalReason.shouldSave()) return null;
        NbtCompound tag = new NbtCompound();
        tag.putString("id", type.name());
        return saveWithoutId(tag);
    }

    // ------------------------------------------------------------------ 추적(ServerEntity 가 쓴다)

    /** 스폰 패킷의 data 칸(getAddEntityPacket). 대부분 0. */
    public int spawnData() { return 0; }

    /** 스폰 패킷의 위치 칸(getAddEntityPacket): 보통은 추적기가 마지막으로 잡은 자리, 걸린 엔티티는 붙은 블록 자리다. */
    public double spawnX(double base) { return base; }

    public double spawnY(double base) { return base; }

    public double spawnZ(double base) { return base; }

    /** trackingPosition: 추적기가 이동 델타를 재는 자리. 그림만 블록 자리다. */
    public double trackingX() { return x(); }

    public double trackingY() { return y(); }

    public double trackingZ() { return z(); }

    /** 스폰 패킷을 add_entity 대신 따로 보내는 종류(경험치 구슬 등)의 패킷. 기본 null. */
    public org.domi.furnace.server.net.protocol.Packet customSpawnPacket(double baseX, double baseY, double baseZ) { return null; }

    /** 시야 갱신 대상인가(broadcastToPlayer). */
    public boolean broadcastToPlayer(Player p) { return true; }

    /** 플레이어가 닿았을 때(playerTouch). */
    public void playerTouch(Player p) {}

    // ------------------------------------------------------------------ 수학

    public static int floor(double v) {
        int i = (int) v;
        return v < i ? i - 1 : i;
    }

    public static int floor(float v) {
        int i = (int) v;
        return v < i ? i - 1 : i;
    }

    public static int ceil(double v) {
        int i = (int) v;
        return v > i ? i + 1 : i;
    }

    @Override
    public String toString() {
        return getClass().getSimpleName() + "[" + id + " " + String.format("%.2f, %.2f, %.2f", x, y, z) + "]";
    }

    /** getPickResult: 가운데 클릭으로 고를 아이템(기본은 없음). region 스레드. */
    public ItemStack pickResult() { return ItemStack.EMPTY; }

    /** 그 이름의 아이템 하나(없으면 빈 스택) — 엔티티 이름은 싣지 않는다. */
    protected static ItemStack plainItem(String item) {
        Integer id = org.domi.furnace.server.item.ItemContext.installed() ? org.domi.furnace.server.item.ItemContext.id("minecraft:item", item) : null;
        return id == null ? ItemStack.EMPTY : new ItemStack(id, 1);
    }
}
