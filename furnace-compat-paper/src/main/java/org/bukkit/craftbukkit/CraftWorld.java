package org.bukkit.craftbukkit;

import org.domi.furnace.compat.i18n.CompatLang;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.bukkit.Chunk;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import net.minecraft.server.level.ServerLevel;
import org.domi.furnace.api.Furnace;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.compat.paper.Compat;
import org.domi.furnace.compat.paper.CompatEffects;
import org.domi.furnace.compat.paper.UnsupportedFeature;

/**
 * Furnace 월드 위의 Bukkit World. 같은 차원이면 같은 객체(Compat 캐시) — equals 도 차원 키로 본다.
 * CraftBukkit 과 같은 이름이라 {@code (CraftWorld) world} 캐스트와 {@link #getHandle()} 이 된다(H6).
 */
public class CraftWorld extends CraftRegionAccessor implements World {

    private final org.domi.furnace.api.world.World handle;
    private volatile ServerLevel nms;

    /** 호환 모듈 전용(Compat 캐시가 만든다). */
    public CraftWorld(org.domi.furnace.api.world.World handle) { this.handle = handle; }

    /** Paper {@code getBlockMetadata}: 블록 메타데이터 저장소({@code CraftBlock} 이 쓰는 것과 같은 객체). */
    public org.bukkit.craftbukkit.metadata.BlockMetadataStore getBlockMetadata() { return Compat.blockMetadata(); }

    /** Paper {@code getGameRulesNMS}: 이름 → 바닐라 규칙 열쇠. */
    public synchronized java.util.Map<String, net.minecraft.world.level.GameRules.Key<?>> getGameRulesNMS() {
        if (gameRuleKeys == null) gameRuleKeys = getGameRulesNMS(getHandle().getGameRules());
        return gameRuleKeys;
    }

    /** Paper {@code getGameRulesNMS(GameRules)}: 그 규칙 묶음의 켜진 기능에 있는 규칙. */
    public static java.util.Map<String, net.minecraft.world.level.GameRules.Key<?>> getGameRulesNMS(net.minecraft.world.level.GameRules rules) { return org.domi.furnace.compat.paper.GameRuleMaps.keys(rules); }

    private java.util.Map<String, net.minecraft.world.level.GameRules.Key<?>> gameRuleKeys;
    private java.util.Map<String, net.minecraft.world.level.GameRules.Type<?>> gameRuleDefinitions;

    /** Paper {@code getGameRuleDefinitions}: 이름 → 바닐라 규칙 종류. */
    public synchronized java.util.Map<String, net.minecraft.world.level.GameRules.Type<?>> getGameRuleDefinitions() {
        if (gameRuleDefinitions == null) gameRuleDefinitions = org.domi.furnace.compat.paper.GameRuleMaps.types(getHandle().getGameRules());
        return gameRuleDefinitions;
    }

    private volatile org.bukkit.persistence.PersistentDataContainer pdc;

    @Override
    public org.bukkit.persistence.PersistentDataContainer getPersistentDataContainer() {
        var p = pdc;
        if (p == null) pdc = p = org.domi.furnace.compat.paper.PdcViews.craft(new org.domi.furnace.compat.paper.WorldPdc(handle));
        return p;
    }

    /** CraftBukkit: 이 월드의 꼬리표(PDC)를 level.dat 의 BukkitValues 칸으로. */
    public void storeBukkitValues(net.minecraft.nbt.CompoundTag c) {
        if (getPersistentDataContainer() instanceof org.bukkit.craftbukkit.persistence.CraftPersistentDataContainer p && !p.isEmpty()) c.put("BukkitValues", p.toTagCompound());
    }

    public void readBukkitValues(net.minecraft.nbt.Tag c) {
        if (c instanceof net.minecraft.nbt.CompoundTag tag && getPersistentDataContainer() instanceof org.bukkit.craftbukkit.persistence.CraftPersistentDataContainer p) p.putAll(tag);
    }

    private volatile org.bukkit.WorldBorder worldBorder;

    @Override
    public org.bukkit.WorldBorder getWorldBorder() {
        org.bukkit.WorldBorder b = worldBorder;
        if (b == null) worldBorder = b = new CraftWorldBorder(this);   // Paper 도 월드마다 하나를 쥔다
        return b;
    }

    /** 호환 모듈 전용 — 이 월드의 Furnace 핸들. */
    public org.domi.furnace.api.world.World furnaceHandle() { return handle; }

    /** Paper World#getEntity(UUID) — 찾는 규칙은 {@link Compat#entityByUuid}. */
    @Override
    public org.bukkit.entity.Entity getEntity(java.util.UUID uuid) {
        if (uuid == null) throw new IllegalArgumentException("UUID cannot be null");
        return Compat.entityByUuid(handle, uuid);
    }

    /** NMS 월드 shim. 같은 CraftWorld 는 같은 shim 을 준다(== 비교·Map 키). 멤버는 일부만 있다(docs/feature-parity/compat-h6-2026-11-07.md). */
    public ServerLevel getHandle() {
        ServerLevel l = nms;
        if (l == null) {
            synchronized (this) {
                l = nms;
                if (l == null) nms = l = new ServerLevel(this);
            }
        }
        return l;
    }

    /** 플러그인이 만든 따로 떨어진 레벨(T-203 임시 월드)이면 그 레벨 — 이름은 그 레벨 데이터를 따른다(Paper 와 같다, {@code checkName}). */
    private volatile ServerLevel scratchLevel;

    /** 호환 모듈 전용: 임시 월드의 CraftWorld 를 그것을 만든 ServerLevel(플러그인의 하위 클래스일 수 있다)에 묶는다. 한 번만. */
    public void bindScratch(ServerLevel level) {
        synchronized (this) {
            if (nms != null) throw new IllegalStateException("this world already has a level");
            nms = level;
            scratchLevel = level;
        }
    }

    @Override
    public String getName() {
        ServerLevel s = scratchLevel;
        return s != null ? s.serverLevelData.getLevelName() : handle.name();
    }

    @Override
    public UUID getUID() { return uidOf(handle.dimension()); }

    /** 레벨 키의 월드 UID(getUID 와 같은 값 — 월드가 생기기 전 바이옴 공급자의 WorldInfo 도 쓴다). */
    public static UUID uidOf(String levelKey) { return UUID.nameUUIDFromBytes(("furnace-world:" + levelKey).getBytes(StandardCharsets.UTF_8)); }

    /** Paper: 만들 때 준 바이옴 공급자(T-210). Bukkit 공급자로 만든 월드가 아니면 null. */
    @Override
    public org.bukkit.generator.BiomeProvider getBiomeProvider() {
        return handle.biomeProvider() instanceof org.domi.furnace.compat.paper.BukkitBiomeProviders.Adapted a ? a.bukkit() : null;
    }

    /** Paper: 만들 때 준 Bukkit 생성기(T-217). */
    @Override
    public org.bukkit.generator.ChunkGenerator getGenerator() {
        return handle.generationHooksObject() instanceof org.domi.furnace.compat.paper.BukkitChunkGenerators.Adapted a ? a.bukkit() : null;
    }

    private volatile java.util.List<org.bukkit.generator.BlockPopulator> populators;

    /** Paper CraftWorld#getPopulators — 이 월드(이 핸들)에 하나. 처음 부를 때 서버 장식기로 건다(T-217). */
    @Override
    public java.util.List<org.bukkit.generator.BlockPopulator> getPopulators() {
        var p = populators;
        if (p == null) {
            synchronized (this) {
                p = populators;
                if (p == null) populators = p = org.domi.furnace.compat.paper.BukkitChunkGenerators.populators(this, handle);
            }
        }
        return p;
    }

    @Override
    public NamespacedKey getKey() {
        NamespacedKey k = NamespacedKey.fromString(handle.dimension());
        return k != null ? k : NamespacedKey.minecraft(getName().toLowerCase(java.util.Locale.ROOT));
    }

    @Override
    public Environment getEnvironment() {
        return switch (handle.environment()) {
            case NORMAL -> Environment.NORMAL;
            case NETHER -> Environment.NETHER;
            case THE_END -> Environment.THE_END;
            case CUSTOM -> Environment.CUSTOM;   // 데이터 팩이 더한 차원(loadWorld0 의 dimension -999)
        };
    }

    @Override
    public long getSeed() { return handle.seed(); }

    @Override
    public org.bukkit.WorldType getWorldType() { return handle.isFlat() ? org.bukkit.WorldType.FLAT : org.bukkit.WorldType.NORMAL; }

    @Override
    public boolean canGenerateStructures() { return handle.generatesStructures(); }

    @Override
    public boolean createExplosion(double x, double y, double z, float power) { return createExplosion(x, y, z, power, false); }

    @Override
    public boolean createExplosion(double x, double y, double z, float power, boolean setFire) { return createExplosion(x, y, z, power, setFire, true); }

    @Override
    public boolean createExplosion(double x, double y, double z, float power, boolean setFire, boolean breakBlocks) { return createExplosion(x, y, z, power, setFire, breakBlocks, null); }

    /** Paper: 블록을 안 부수면 NONE, 원인이 없으면 STANDARD, 원인이 있으면 MOB. 원인은 피해에서 빠진다. */
    @Override
    public boolean createExplosion(double x, double y, double z, float power, boolean setFire, boolean breakBlocks, org.bukkit.entity.Entity source) {
        org.domi.furnace.api.world.ExplosionInteraction interaction = !breakBlocks ? org.domi.furnace.api.world.ExplosionInteraction.NONE
                : source == null ? org.domi.furnace.api.world.ExplosionInteraction.STANDARD : org.domi.furnace.api.world.ExplosionInteraction.MOB;
        return handle.createExplosionNow(source == null ? null : ((org.bukkit.craftbukkit.entity.CraftEntity) source).furnaceHandle(), x, y, z, power, setFire, interaction, true);
    }

    @Override
    public boolean createExplosion(org.bukkit.Location loc, float power) { return createExplosion(loc, power, false); }

    @Override
    public boolean createExplosion(org.bukkit.Location loc, float power, boolean setFire) { return createExplosion(loc, power, setFire, true); }

    @Override
    public boolean createExplosion(org.bukkit.Location loc, float power, boolean setFire, boolean breakBlocks) { return createExplosion(loc, power, setFire, breakBlocks, null); }

    @Override
    public boolean createExplosion(org.bukkit.Location loc, float power, boolean setFire, boolean breakBlocks, org.bukkit.entity.Entity source) {
        com.google.common.base.Preconditions.checkArgument(loc != null, "Location is null");
        com.google.common.base.Preconditions.checkArgument(this.equals(loc.getWorld()), "Location not in world");
        return createExplosion(loc.getX(), loc.getY(), loc.getZ(), power, setFire, breakBlocks, source);
    }

    /** Paper: 블록을 안 부수면 NONE, 아니면 MOB(원인이 null 이어도). */
    @Override
    public boolean createExplosion(org.bukkit.entity.Entity source, org.bukkit.Location loc, float power, boolean setFire, boolean breakBlocks, boolean excludeSourceFromDamage) {
        return handle.createExplosionNow(source == null ? null : ((org.bukkit.craftbukkit.entity.CraftEntity) source).furnaceHandle(), loc.getX(), loc.getY(), loc.getZ(), power, setFire,
                breakBlocks ? org.domi.furnace.api.world.ExplosionInteraction.MOB : org.domi.furnace.api.world.ExplosionInteraction.NONE, excludeSourceFromDamage);
    }

    @Override
    public boolean isHardcore() { return handle.isHardcore(); }

    @Override
    public void setHardcore(boolean hardcore) { handle.setHardcore(hardcore); }

    @Override
    public Block getBlockAt(int x, int y, int z) { return org.bukkit.craftbukkit.block.CraftBlock.of(handle.dimension(), new BlockPos(x, y, z)); }

    // Paper CraftRegionAccessor 의 칸 읽기·쓰기 — 같은 칸의 CraftBlock 과 같은 길(setBlockData 는 물리 적용)
    @Override
    public org.bukkit.block.data.BlockData getBlockData(int x, int y, int z) { return getBlockAt(x, y, z).getBlockData(); }

    @Override
    public org.bukkit.Material getType(int x, int y, int z) { return getBlockAt(x, y, z).getType(); }

    @Override
    public void setBlockData(int x, int y, int z, org.bukkit.block.data.BlockData blockData) {
        getBlockAt(x, y, z).setBlockData(blockData);
    }

    @Override
    public org.bukkit.ChunkSnapshot getEmptyChunkSnapshot(int x, int z, boolean includeBiome, boolean includeBiomeTempRain) {
        var cap = handle.emptyChunkCapture(x, z, includeBiome || includeBiomeTempRain);
        return new CraftChunkSnapshot(x, z, getName(), org.domi.furnace.compat.paper.SnapshotCells.of(cap), true, includeBiome, includeBiomeTempRain, getFullTime());
    }

    @Override
    public Chunk getChunkAt(int x, int z) { return scratchLevel != null ? new CraftChunk(this, x, z) : new CraftChunk(handle.dimension(), x, z); }

    /** Paper 플러그인 티켓은 반경 2(수준 31) PLUGIN_TICKET, 값=플러그인. */
    private static final int PLUGIN_TICKET_LEVEL = 31;

    private static org.domi.furnace.api.plugin.FurnacePlugin ownerOf(org.bukkit.plugin.Plugin plugin) {
        return org.domi.furnace.compat.paper.PluginLoaders.of(plugin.getClass().getClassLoader());
    }

    /** Paper CraftWorld#warnUnsafeChunk: 월드 끝(±1875000 청크) 밖이면 그 호출 플러그인의 로거로 경고(디버그 스택 덤프는 서버에 디버그 모드가 없어 생략). */
    private static void warnUnsafeChunk(String what, int x, int z) {
        if (x > 1875000 || z > 1875000 || x < -1875000 || z < -1875000) {
            var caller = org.domi.furnace.compat.nms.NmsTickets.callerAdapter();
            if (caller != null) caller.logger().warning("Plugin is %s at (%s, %s), this might cause issues.".formatted(what, x, z));
        }
    }

    @Override
    public boolean addPluginChunkTicket(int x, int z, org.bukkit.plugin.Plugin plugin) {
        warnUnsafeChunk("adding a faraway chunk ticket", x, z);
        com.google.common.base.Preconditions.checkArgument(plugin != null, "null plugin");
        com.google.common.base.Preconditions.checkArgument(plugin.isEnabled(), "plugin is not enabled");
        boolean added = org.domi.furnace.compat.nms.NmsTickets.addFor(getHandle(), net.minecraft.server.level.TicketType.PLUGIN_TICKET,
                new net.minecraft.world.level.ChunkPos(x, z), PLUGIN_TICKET_LEVEL, plugin, ownerOf(plugin));
        if (added) {
            getChunkAt(x, z);
            return true;
        }
        return false;
    }

    @Override
    public boolean removePluginChunkTicket(int x, int z, org.bukkit.plugin.Plugin plugin) {
        com.google.common.base.Preconditions.checkNotNull(plugin, "null plugin");
        return org.domi.furnace.compat.nms.NmsTickets.removeFor(getHandle(), net.minecraft.server.level.TicketType.PLUGIN_TICKET,
                new net.minecraft.world.level.ChunkPos(x, z), PLUGIN_TICKET_LEVEL, plugin);
    }

    @Override
    public void removePluginChunkTickets(org.bukkit.plugin.Plugin plugin) {
        com.google.common.base.Preconditions.checkNotNull(plugin, "null plugin");
        org.domi.furnace.compat.nms.NmsTickets.removeAllFor(getHandle(), net.minecraft.server.level.TicketType.PLUGIN_TICKET, PLUGIN_TICKET_LEVEL, plugin);
    }

    @Override
    public java.util.Collection<org.bukkit.plugin.Plugin> getPluginChunkTickets(int x, int z) {
        return java.util.List.copyOf(org.domi.furnace.compat.nms.NmsTickets.valuesAt(getHandle(), net.minecraft.server.level.TicketType.PLUGIN_TICKET,
                new net.minecraft.world.level.ChunkPos(x, z)));
    }

    @Override
    public java.util.Map<org.bukkit.plugin.Plugin, java.util.Collection<Chunk>> getPluginChunkTickets() {
        java.util.Map<org.bukkit.plugin.Plugin, java.util.Collection<Chunk>> out = new java.util.HashMap<>();
        for (var e : org.domi.furnace.compat.nms.NmsTickets.<org.bukkit.plugin.Plugin>valuesIn(getHandle(), net.minecraft.server.level.TicketType.PLUGIN_TICKET).entrySet()) {
            java.util.List<Chunk> chunks = new java.util.ArrayList<>();
            for (net.minecraft.world.level.ChunkPos pos : e.getValue()) chunks.add(getChunkAt(pos.x, pos.z));
            out.put(e.getKey(), java.util.List.copyOf(chunks));
        }
        return java.util.Map.copyOf(out);
    }

    @Override
    public org.bukkit.entity.Entity spawnEntity(org.bukkit.Location loc, org.bukkit.entity.EntityType type) {
        return spawn0(loc, type.getEntityClass(), null, org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason.CUSTOM, true);
    }

    @Override
    public org.bukkit.entity.Entity spawnEntity(org.bukkit.Location loc, org.bukkit.entity.EntityType type, boolean randomizeData) {
        return spawn0(loc, type.getEntityClass(), null, org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason.CUSTOM, randomizeData);
    }

    @Override
    public org.bukkit.entity.LightningStrike strikeLightning(org.bukkit.Location loc) { return strikeLightning0(loc, false); }

    @Override
    public org.bukkit.entity.LightningStrike strikeLightningEffect(org.bukkit.Location loc) { return strikeLightning0(loc, true); }

    private org.bukkit.entity.LightningStrike strikeLightning0(org.bukkit.Location loc, boolean effect) {
        if (loc == null) throw new IllegalArgumentException("Location cannot be null");
        return (org.bukkit.entity.LightningStrike) Compat.entity(handle.strikeLightningNow(Compat.location(loc), effect));
    }

    @Override
    public org.bukkit.entity.Arrow spawnArrow(org.bukkit.Location location, org.bukkit.util.Vector direction, float speed, float spread) {
        return spawnArrow(location, direction, speed, spread, org.bukkit.entity.Arrow.class);
    }

    @Override
    public <T extends org.bukkit.entity.AbstractArrow> T spawnArrow(org.bukkit.Location location, org.bukkit.util.Vector direction, float speed, float spread, Class<T> clazz) {
        com.google.common.base.Preconditions.checkArgument(location != null, "Location cannot be null");
        com.google.common.base.Preconditions.checkArgument(direction != null, "Vector cannot be null");
        com.google.common.base.Preconditions.checkArgument(clazz != null, "clazz Entity for the arrow cannot be null");
        String key = org.bukkit.entity.TippedArrow.class.isAssignableFrom(clazz) ? "minecraft:arrow"
                : org.bukkit.entity.SpectralArrow.class.isAssignableFrom(clazz) ? "minecraft:spectral_arrow"
                : org.bukkit.entity.Trident.class.isAssignableFrom(clazz) ? "minecraft:trident" : "minecraft:arrow";
        var e = handle.spawnArrowNow(key, Compat.location(location), direction.getX(), direction.getY(), direction.getZ(), speed, spread);
        org.bukkit.entity.AbstractArrow out = (org.bukkit.entity.AbstractArrow) Compat.entity(e);
        if (org.bukkit.entity.TippedArrow.class.isAssignableFrom(clazz)) ((org.bukkit.entity.Arrow) out).setBasePotionType(org.bukkit.potion.PotionType.WATER);   // Paper: 팁 화살은 물병 기본 효과
        return clazz.cast(out);
    }

    @Override
    public org.bukkit.Location findLightningRod(org.bukkit.Location location) {
        return findLightning(location, false);
    }

    @Override
    public org.bukkit.Location findLightningTarget(org.bukkit.Location location) {
        return findLightning(location, true);
    }

    private org.bukkit.Location findLightning(org.bukkit.Location loc, boolean target) {
        if (loc == null) throw new IllegalArgumentException("Location cannot be null");
        var found = handle.findLightningNow(Compat.location(loc), target);
        return found == null ? null : Compat.location(found);
    }

    @Override
    public boolean isChunkForceLoaded(int x, int z) { return handle.isChunkForced(x, z); }

    @Override
    public void setChunkForceLoaded(int x, int z, boolean forced) {
        warnUnsafeChunk("forceloading a faraway chunk", x, z);
        // 바닐라 setChunkForced 는 새로 붙잡은 청크를 그 자리에서 올린다. 주 스레드 구간에서만 기다린다 — region 스레드는 자기 region 의 로드를 기다리면 스스로 막는다
        if (handle.setChunkForced(x, z, forced) && forced) org.domi.furnace.compat.nms.NmsChunks.bridge().loadChunkForPrimary(handle, x, z);
    }

    @Override
    public java.util.Collection<org.bukkit.Chunk> getForceLoadedChunks() {
        java.util.Set<org.bukkit.Chunk> out = new java.util.HashSet<>();
        for (long k : handle.forcedChunkKeys()) out.add(getChunkAt((int) k, (int) (k >> 32)));
        return java.util.Collections.unmodifiableCollection(out);
    }

    @Override
    public org.bukkit.entity.FallingBlock spawnFallingBlock(org.bukkit.Location location, org.bukkit.block.data.BlockData data) throws IllegalArgumentException {
        com.google.common.base.Preconditions.checkArgument(location != null, "Location cannot be null");
        com.google.common.base.Preconditions.checkArgument(data != null, "BlockData cannot be null");
        org.domi.furnace.api.entity.Entity e = handle.spawnFallingBlockNow(Compat.location(location), ((org.bukkit.craftbukkit.block.data.CraftBlockData) data).furnace());
        return (org.bukkit.entity.FallingBlock) Compat.entity(e);
    }

    @Override
    public org.bukkit.entity.FallingBlock spawnFallingBlock(org.bukkit.Location location, org.bukkit.material.MaterialData data) throws IllegalArgumentException {
        com.google.common.base.Preconditions.checkArgument(data != null, "MaterialData cannot be null");
        return spawnFallingBlock(location, data.getItemType(), data.getData());
    }

    @Override
    public org.bukkit.entity.FallingBlock spawnFallingBlock(org.bukkit.Location location, org.bukkit.Material material, byte data) throws IllegalArgumentException {
        com.google.common.base.Preconditions.checkArgument(location != null, "Location cannot be null");
        com.google.common.base.Preconditions.checkArgument(material != null, "Material cannot be null");
        com.google.common.base.Preconditions.checkArgument(material.isBlock(), "Material.%s must be a block", material);
        return spawnFallingBlock(location, material.createBlockData());
    }

    @Override
    public <T extends org.bukkit.entity.Entity> T spawn(org.bukkit.Location location, Class<T> clazz) { return spawn(location, clazz, (java.util.function.Consumer<? super T>) null); }

    @Override
    public <T extends org.bukkit.entity.Entity> T spawn(org.bukkit.Location location, Class<T> clazz, java.util.function.Consumer<? super T> function) {
        return spawn0(location, clazz, function, org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason.CUSTOM, true);
    }

    @Override
    public <T extends org.bukkit.entity.Entity> T spawn(org.bukkit.Location location, Class<T> clazz, java.util.function.Consumer<? super T> function,
            org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason reason) {
        return spawn0(location, clazz, function, reason, true);
    }

    @Override
    public <T extends org.bukkit.entity.Entity> T spawn(org.bukkit.Location location, Class<T> clazz, boolean randomizeData, java.util.function.Consumer<? super T> function) {
        return spawn0(location, clazz, function, org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason.CUSTOM, randomizeData);
    }

    @Override
    public <T extends org.bukkit.entity.LivingEntity> T spawn(org.bukkit.Location location, Class<T> clazz,
            org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason reason, boolean randomizeData, java.util.function.Consumer<? super T> function) {
        return spawn0(location, clazz, function, reason, randomizeData);
    }

    // ---- RegionAccessor 의 읽기(2026-12-23, Paper CraftRegionAccessor 본문과 같은 규칙)

    @Override
    public org.bukkit.block.BlockState getBlockState(int x, int y, int z) { return getBlockAt(x, y, z).getState(); }

    @Override
    public io.papermc.paper.block.fluid.FluidData getFluidData(int x, int y, int z) {
        return io.papermc.paper.block.fluid.PaperFluidData.createData(getHandle().getFluidState(new net.minecraft.core.BlockPos(x, y, z)));
    }

    @Override
    public io.papermc.paper.world.MoonPhase getMoonPhase() { return io.papermc.paper.world.MoonPhase.getPhase(getFullTime() / 24000L); }

    /** Paper: 두 자리 사이를 블록 충돌 상자가 가로막지 않는가(다른 월드거나 128칸보다 멀면 거짓, 유체는 보지 않는다). */
    @Override
    public boolean lineOfSightExists(org.bukkit.Location from, org.bukkit.Location to) {
        com.google.common.base.Preconditions.checkArgument(from != null, "from parameter in lineOfSightExists cannot be null");
        com.google.common.base.Preconditions.checkArgument(to != null, "to parameter in lineOfSightExists cannot be null");
        if (from.getWorld() != to.getWorld()) return false;
        var way = to.toVector().subtract(from.toVector());
        double far = way.lengthSquared();
        if (far > 128.0 * 128.0) return false;
        return far == 0.0 || rayTraceBlocks(from, way, Math.sqrt(far), org.bukkit.FluidCollisionMode.NEVER, true) == null;
    }

    /** Paper: 그 상자에 블록 충돌 상자나 부딪히는 엔티티(보트·셜커)가 있는가. 월드 경계는 보지 않는다. */
    @Override
    public boolean hasCollisionsIn(org.bukkit.util.BoundingBox box) {
        var at = new net.minecraft.world.phys.AABB(box.getMinX(), box.getMinY(), box.getMinZ(), box.getMaxX(), box.getMaxY(), box.getMaxZ());
        return ca.spottedleaf.moonrise.patches.collisions.CollisionUtil.getCollisions(getHandle(), null, at, null, null,
                ca.spottedleaf.moonrise.patches.collisions.CollisionUtil.COLLISION_FLAG_CHECK_ONLY, null, null);
    }

    private <T extends org.bukkit.entity.Entity> T spawn0(org.bukkit.Location location, Class<T> clazz, java.util.function.Consumer<? super T> function,
            org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason reason, boolean randomizeData) {
        com.google.common.base.Preconditions.checkArgument(location != null, "Location cannot be null");
        com.google.common.base.Preconditions.checkArgument(clazz != null, "Entity class cannot be null");
        var target = org.domi.furnace.compat.paper.SpawnTarget.of(this, clazz);
        var before = target.prepare();
        org.domi.furnace.api.entity.Entity e = handle.spawnWithSetupNow(target.type().getKey().toString(), Compat.location(location), reason.name(), randomizeData, made -> {
            org.bukkit.entity.Entity bukkit = Compat.entity(made);
            if (before != null) before.accept(bukkit);
            if (function != null) function.accept(clazz.cast(bukkit));
        });
        return clazz.cast(Compat.entity(e));
    }

    /** Paper CraftRegionAccessor#createEntity(location, clazz): 만들기만 한다. 월드에는 {@link #addEntity} 로 넣는다. */
    @Override
    public <T extends org.bukkit.entity.Entity> T createEntity(org.bukkit.Location location, Class<T> clazz) throws IllegalArgumentException {
        @SuppressWarnings("unchecked") T out = (T) makeEntity(location, clazz).getBukkitEntity();
        return out;
    }

    /** 만드는 일은 {@link #spawn} 과 같은 서버 길(종류별 생성자)이 하고, 그 엔티티의 NBT 로 월드 밖 엔티티를 만든다. location 칸을 가진 region 스레드에서만 된다. */
    @Override
    public net.minecraft.world.entity.Entity makeEntity(org.bukkit.Location location, Class<? extends org.bukkit.entity.Entity> clazz) throws IllegalArgumentException {
        com.google.common.base.Preconditions.checkArgument(location != null, "Location cannot be null");
        com.google.common.base.Preconditions.checkArgument(clazz != null, "Entity class cannot be null");
        var target = org.domi.furnace.compat.paper.SpawnTarget.of(this, clazz);
        var data = handle.createEntityDataNow(target.type().getKey().toString(), Compat.location(location), true);
        net.minecraft.world.entity.Entity made = net.minecraft.world.entity.EntityType.furnaceCreate(net.minecraft.nbt.CompoundTag.fromFurnace(data), getHandle(), net.minecraft.world.entity.EntitySpawnReason.LOAD)
                .orElseThrow(() -> new IllegalArgumentException("Cannot spawn an entity for " + clazz.getName()));
        if (target.prepare() != null) target.prepare().accept(made.getBukkitEntity());
        return made;
    }

    /** Paper CraftRegionAccessor#addEntity(entity): 스폰 이유 CUSTOM 으로 승객과 함께 넣는다. */
    @Override
    public <T extends org.bukkit.entity.Entity> T addEntity(T entity) {
        com.google.common.base.Preconditions.checkArgument(!entity.isInWorld(), "Entity has already been added to a world");
        net.minecraft.world.entity.Entity nms = ((org.bukkit.craftbukkit.entity.CraftEntity) entity).getHandle();
        if (nms.level() != getHandle()) {
            nms = nms.teleport(new net.minecraft.world.level.portal.TeleportTransition(getHandle(), nms, net.minecraft.world.level.portal.TeleportTransition.DO_NOTHING));
        }
        getHandle().tryAddFreshEntityWithPassengers(nms, org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason.CUSTOM);
        @SuppressWarnings("unchecked") T out = (T) nms.getBukkitEntity();
        return out;
    }

    // ---- 메타데이터(월드 UID 로)

    @Override
    public void setMetadata(String metadataKey, org.bukkit.metadata.MetadataValue newMetadataValue) { Compat.worldMetadata().setMetadata(this, metadataKey, newMetadataValue); }

    @Override
    public java.util.List<org.bukkit.metadata.MetadataValue> getMetadata(String metadataKey) { return Compat.worldMetadata().getMetadata(this, metadataKey); }

    @Override
    public boolean hasMetadata(String metadataKey) { return Compat.worldMetadata().hasMetadata(this, metadataKey); }

    @Override
    public void removeMetadata(String metadataKey, org.bukkit.plugin.Plugin owningPlugin) { Compat.worldMetadata().removeMetadata(this, metadataKey, owningPlugin); }

    // ---- 주변 엔티티·광선 판정: Paper 1.21.1 CraftWorld 본문과 같은 규칙(검사 문구·순서 포함)

    @Override
    public java.util.Collection<org.bukkit.entity.Entity> getNearbyEntities(org.bukkit.Location loc, double x, double y, double z) {
        return getNearbyEntities(loc, x, y, z, null);
    }

    @Override
    public java.util.Collection<org.bukkit.entity.Entity> getNearbyEntities(org.bukkit.Location loc, double x, double y, double z,
            java.util.function.Predicate<? super org.bukkit.entity.Entity> filter) {
        check(loc != null, "Location cannot be null");
        check(this.equals(loc.getWorld()), "Location cannot be in a different world");
        return getNearbyEntities(org.bukkit.util.BoundingBox.of(loc, x, y, z), filter);
    }

    @Override
    public java.util.Collection<org.bukkit.entity.Entity> getNearbyEntities(org.bukkit.util.BoundingBox box) { return getNearbyEntities(box, null); }

    @Override
    public java.util.Collection<org.bukkit.entity.Entity> getNearbyEntities(org.bukkit.util.BoundingBox box,
            java.util.function.Predicate<? super org.bukkit.entity.Entity> filter) {
        check(box != null, "BoundingBox cannot be null");
        var found = handle.entitiesInBoxNow(new org.domi.furnace.api.world.Aabb(box.getMinX(), box.getMinY(), box.getMinZ(), box.getMaxX(), box.getMaxY(), box.getMaxZ()));
        java.util.List<org.bukkit.entity.Entity> out = new ArrayList<>(found.size());
        for (var e : found) {
            org.bukkit.entity.Entity b = Compat.entity(e);
            if (filter == null || filter.test(b)) out.add(b);
        }
        return out;
    }

    private static void check(boolean ok, String message) {
        if (!ok) throw new IllegalArgumentException(message);
    }

    @Override
    public org.bukkit.util.RayTraceResult rayTraceEntities(org.bukkit.Location start, org.bukkit.util.Vector direction, double maxDistance) {
        return rayTraceEntities(start, direction, maxDistance, null);
    }

    @Override
    public org.bukkit.util.RayTraceResult rayTraceEntities(org.bukkit.Location start, org.bukkit.util.Vector direction, double maxDistance, double raySize) {
        return rayTraceEntities(start, direction, maxDistance, raySize, null);
    }

    @Override
    public org.bukkit.util.RayTraceResult rayTraceEntities(org.bukkit.Location start, org.bukkit.util.Vector direction, double maxDistance,
            java.util.function.Predicate<? super org.bukkit.entity.Entity> filter) {
        return rayTraceEntities(start, direction, maxDistance, 0.0D, filter);
    }

    @Override
    public org.bukkit.util.RayTraceResult rayTraceEntities(org.bukkit.Location start, org.bukkit.util.Vector direction, double maxDistance, double raySize,
            java.util.function.Predicate<? super org.bukkit.entity.Entity> filter) {
        return rayTraceEntities((io.papermc.paper.math.Position) start, direction, maxDistance, raySize, filter);
    }

    @Override
    public org.bukkit.util.RayTraceResult rayTraceEntities(io.papermc.paper.math.Position start, org.bukkit.util.Vector direction, double maxDistance, double raySize,
            java.util.function.Predicate<? super org.bukkit.entity.Entity> filter) {
        checkRay(start, direction);
        if (maxDistance < 0.0D) return null;
        org.bukkit.util.Vector startPos = start.toVector();
        org.bukkit.util.Vector dir = direction.clone().normalize().multiply(maxDistance);
        org.bukkit.util.BoundingBox aabb = org.bukkit.util.BoundingBox.of(startPos, startPos).expandDirectional(dir).expand(raySize);
        java.util.Collection<org.bukkit.entity.Entity> entities = getNearbyEntities(aabb, filter);

        org.bukkit.entity.Entity nearestHitEntity = null;
        org.bukkit.util.RayTraceResult nearestHitResult = null;
        double nearestDistanceSq = Double.MAX_VALUE;
        for (org.bukkit.entity.Entity entity : entities) {
            org.bukkit.util.BoundingBox boundingBox = entity.getBoundingBox().expand(raySize);
            org.bukkit.util.RayTraceResult hitResult = boundingBox.rayTrace(startPos, direction, maxDistance);
            if (hitResult != null) {
                double distanceSq = startPos.distanceSquared(hitResult.getHitPosition());
                if (distanceSq < nearestDistanceSq) {
                    nearestHitEntity = entity;
                    nearestHitResult = hitResult;
                    nearestDistanceSq = distanceSq;
                }
            }
        }
        return nearestHitEntity == null ? null : new org.bukkit.util.RayTraceResult(nearestHitResult.getHitPosition(), nearestHitEntity, nearestHitResult.getHitBlockFace());
    }

    @Override
    public org.bukkit.util.RayTraceResult rayTraceBlocks(org.bukkit.Location start, org.bukkit.util.Vector direction, double maxDistance) {
        return rayTraceBlocks(start, direction, maxDistance, org.bukkit.FluidCollisionMode.NEVER, false);
    }

    @Override
    public org.bukkit.util.RayTraceResult rayTraceBlocks(org.bukkit.Location start, org.bukkit.util.Vector direction, double maxDistance,
            org.bukkit.FluidCollisionMode fluidCollisionMode) {
        return rayTraceBlocks(start, direction, maxDistance, fluidCollisionMode, false);
    }

    @Override
    public org.bukkit.util.RayTraceResult rayTraceBlocks(org.bukkit.Location start, org.bukkit.util.Vector direction, double maxDistance,
            org.bukkit.FluidCollisionMode fluidCollisionMode, boolean ignorePassableBlocks) {
        return rayTraceBlocks(start, direction, maxDistance, fluidCollisionMode, ignorePassableBlocks, null);
    }

    @Override
    public org.bukkit.util.RayTraceResult rayTraceBlocks(io.papermc.paper.math.Position start, org.bukkit.util.Vector direction, double maxDistance,
            org.bukkit.FluidCollisionMode fluidCollisionMode, boolean ignorePassableBlocks, java.util.function.Predicate<? super Block> canCollide) {
        checkRay(start, direction);
        check(fluidCollisionMode != null, "FluidCollisionMode cannot be null");
        if (maxDistance < 0.0D) return null;
        org.bukkit.util.Vector dir = direction.clone().normalize().multiply(maxDistance);
        var fluid = switch (fluidCollisionMode) {
            case ALWAYS -> org.domi.furnace.api.world.FluidPick.ANY;
            case SOURCE_ONLY -> org.domi.furnace.api.world.FluidPick.SOURCE_ONLY;
            case NEVER -> org.domi.furnace.api.world.FluidPick.NONE;
        };
        java.util.function.Predicate<BlockPos> pass = canCollide == null ? null : p -> canCollide.test(getBlockAt(p.x(), p.y(), p.z()));
        var hit = handle.rayTraceBlocksNow(start.x(), start.y(), start.z(), start.x() + dir.getX(), start.y() + dir.getY(), start.z() + dir.getZ(), fluid, ignorePassableBlocks, pass);
        if (hit.isEmpty()) return null;
        var h = hit.get();
        return new org.bukkit.util.RayTraceResult(new org.bukkit.util.Vector(h.x(), h.y(), h.z()), getBlockAt(h.pos().x(), h.pos().y(), h.pos().z()),
                org.bukkit.block.BlockFace.valueOf(h.face().name()));
    }

    @Override
    public org.bukkit.util.RayTraceResult rayTrace(org.bukkit.Location start, org.bukkit.util.Vector direction, double maxDistance,
            org.bukkit.FluidCollisionMode fluidCollisionMode, boolean ignorePassableBlocks, double raySize, java.util.function.Predicate<? super org.bukkit.entity.Entity> filter) {
        return rayTrace(start, direction, maxDistance, fluidCollisionMode, ignorePassableBlocks, raySize, filter, null);
    }

    @Override
    public org.bukkit.util.RayTraceResult rayTrace(io.papermc.paper.math.Position start, org.bukkit.util.Vector direction, double maxDistance,
            org.bukkit.FluidCollisionMode fluidCollisionMode, boolean ignorePassableBlocks, double raySize, java.util.function.Predicate<? super org.bukkit.entity.Entity> filter,
            java.util.function.Predicate<? super Block> canCollide) {
        org.bukkit.util.RayTraceResult blockHit = rayTraceBlocks(start, direction, maxDistance, fluidCollisionMode, ignorePassableBlocks, canCollide);
        org.bukkit.util.Vector startVec = null;
        double blockHitDistance = maxDistance;
        // 블록을 맞았으면 엔티티 탐색 거리를 거기까지로 줄인다
        if (blockHit != null) {
            startVec = start.toVector();
            blockHitDistance = startVec.distance(blockHit.getHitPosition());
        }
        org.bukkit.util.RayTraceResult entityHit = rayTraceEntities(start, direction, blockHitDistance, raySize, filter);
        if (blockHit == null) return entityHit;
        if (entityHit == null) return blockHit;
        double entityHitDistanceSquared = startVec.distanceSquared(entityHit.getHitPosition());
        return entityHitDistanceSquared < blockHitDistance * blockHitDistance ? entityHit : blockHit;
    }

    /** Paper CraftWorld 의 시작점·방향 검사(문구까지 같다). */
    private void checkRay(io.papermc.paper.math.Position start, org.bukkit.util.Vector direction) {
        check(start != null, "Location start cannot be null");
        check(!(start instanceof org.bukkit.Location location) || this.equals(location.getWorld()), "Location start cannot be in a different world");
        check(start.isFinite(), "Location start is not finite");
        check(direction != null, "Vector direction cannot be null");
        direction.checkFinite();
        check(direction.lengthSquared() > 0, "Direction's magnitude (" + direction.lengthSquared() + ") need to be greater than 0");
    }

    @Override
    public boolean unloadChunk(int x, int z, boolean save) { return handle.unloadChunkNow(x, z); }   // Paper 1.21.1: save=false 여도 변경이 저장된다(실측)

    @Override
    public boolean unloadChunkRequest(int x, int z) { return true; }   // 서버는 틱마다 유휴 청크를 내린다(티켓 없는 로드는 유예 뒤 퇴출)

    @Override
    public boolean isChunkLoaded(int x, int z) { return handle.isChunkLoaded(x, z); }

    @Override
    public void loadChunk(Chunk chunk) { loadChunk(chunk.getX(), chunk.getZ()); }

    @Override
    public void loadChunk(int x, int z) { loadChunk(x, z, true); }

    /** Paper CraftWorld#loadChunk: 동기로 올린다. 소유 스레드로 넘겨 기다린다(최대 60초). */
    @Override
    public boolean loadChunk(int x, int z, boolean generate) {
        warnUnsafeChunk("loading a faraway chunk", x, z);
        if (isChunkLoaded(x, z)) return true;
        // 주 스레드(동기 작업·onEnable)는 이 자리에서 올린다 — 이미 빌린 region 의 청크를 비동기로 기다리면 그 region 이 쉬어 끝나지 않는다
        if (org.domi.furnace.compat.thread.PrimaryThread.isPrimary()) {
            if (!generate && !isChunkGenerated(x, z)) return false;
            if (org.domi.furnace.compat.nms.NmsChunks.bridge().loadChunkForPrimary(handle, x, z)) return true;
        }
        return awaitFor(handle.loadChunkAsync(x, z, generate), 60);
    }

    @Override
    public boolean isChunkInUse(int x, int z) { return isChunkLoaded(x, z); }

    @Override
    @Deprecated
    public boolean regenerateChunk(int x, int z) {
        throw new UnsupportedOperationException("Not supported in this Minecraft version! Unless you can fix it, this is not a bug :)");
    }

    @Override
    public void sendGameEvent(org.bukkit.entity.Entity sourceEntity, org.bukkit.GameEvent data, org.bukkit.util.Vector position) {
        java.util.Objects.requireNonNull(data, "data");
        java.util.Objects.requireNonNull(position, "position");
        java.util.UUID src = sourceEntity == null ? null : sourceEntity.getUniqueId();   // Paper: (CraftEntity) 캐스트
        BlockPos at = new BlockPos(position.getBlockX(), position.getBlockY(), position.getBlockZ());
        awaitFor(owned(at).sendGameEvent(data.getKey().toString(), at, src), 10);
    }

    @Override
    public int getEntityCount() { return awaitFor(whole().entityCounts(), 10).total(); }

    @Override
    public int getTileEntityCount() { return awaitFor(whole().blockEntityCounts(), 10)[1]; }

    @Override
    public int getTickableTileEntityCount() { return awaitFor(whole().blockEntityCounts(), 10)[2]; }

    @Override
    public int getChunkCount() { return awaitFor(whole().blockEntityCounts(), 10)[0]; }

    @Override
    public boolean refreshChunk(int x, int z) { return handle.refreshChunk(x, z); }

    /** Paper CraftWorld#isChunkGenerated(II): 로드됐거나 디스크 청크 상태가 full. */
    @Override
    public boolean isChunkGenerated(int x, int z) { return handle.isChunkGeneratedNow(x, z); }

    /** Paper CraftWorld#getLoadedChunks: 지금 로드된 청크마다 Chunk 하나. */
    @Override
    public Chunk[] getLoadedChunks() {
        int[] c = handle.loadedChunkCoords();
        Chunk[] out = new Chunk[c.length / 2];
        for (int i = 0; i < out.length; i++) out[i] = getChunkAt(c[2 * i], c[2 * i + 1]);
        return out;
    }

    @Override
    public int getSeaLevel() { return handle.seaLevel(); }

    /** Paper CraftWorld: 차원 타입 값을 그대로 돌려준다(isFixedTime=hasFixedTime, isDayTime=Level.isDay). */
    @Override
    public boolean hasSkyLight() { return handle.hasSkyLight(); }
    @Override
    public boolean hasCeiling() { return handle.hasCeiling(); }
    @Override
    public boolean isUltraWarm() { return handle.isUltraWarm(); }
    @Override
    public boolean isNatural() { return handle.isNatural(); }
    @Override
    public boolean isBedWorks() { return handle.isBedWorks(); }
    @Override
    public boolean isRespawnAnchorWorks() { return handle.isRespawnAnchorWorks(); }
    @Override
    public boolean isPiglinSafe() { return handle.isPiglinSafe(); }
    @Override
    public boolean hasRaids() { return handle.hasRaids(); }

    // ---- 습격(Paper CraftWorld#getRaid·getRaids·locateNearestRaid) — 습격은 region 이 들고 있어 소유 스레드로 넘겨 기다린다(최대 10초)

    /**
     * 그 칸의 region 을 먼저 이 스레드가 갖게 한 핸들(서버 스레드면 빌린다) — 이어 부르는 서버 메서드가 그 자리에서 끝나 {@link #awaitFor} 가 기다리지 않는다.
     * 비동기 스레드는 갖지 못하고 예전처럼 기다린다.
     */
    private org.domi.furnace.api.world.World owned(BlockPos at) {
        ((org.domi.furnace.api.concurrent.ThreadOwner) handle.scheduler(at)).isOwnerThread();
        return handle;
    }

    /** {@link #owned} 의 월드 전체 판 — region 을 모두 갖게 한 핸들(Paper 는 주 스레드가 월드를 다 갖고 있다). */
    private org.domi.furnace.api.world.World whole() {
        org.domi.furnace.compat.nms.NmsLevels.bridge().claimWorld(handle);
        return handle;
    }

    private static <T> T awaitRaids(java.util.concurrent.CompletableFuture<T> f) { return awaitFor(f, 10); }

    private static <T> T awaitFor(java.util.concurrent.CompletableFuture<T> f, int seconds) {
        try {
            return f.isDone() ? f.join() : f.get(seconds, java.util.concurrent.TimeUnit.SECONDS);
        } catch (java.util.concurrent.ExecutionException | java.util.concurrent.CompletionException e) {
            throw e.getCause() instanceof RuntimeException r ? r : new IllegalStateException(e.getCause());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        } catch (java.util.concurrent.TimeoutException e) {
            throw new IllegalStateException("world lookup did not finish in time", e);
        }
    }

    // ---- 구조물(Paper CraftWorld#getStructures·hasStructureAt) — 소유 스레드에서 이미 올라와 있으면 곧바로, 아니면 청크를 불러 온 뒤 읽는다(최대 60초)

    private java.util.List<org.domi.furnace.api.world.StructureStartInfo> structureStartsAt(int x, int z) {
        try {
            var now = handle.structureStartsNow(x, z);
            if (now.isPresent()) return now.get();
        } catch (org.domi.furnace.api.concurrent.ThreadOwnershipException notOwner) {
            // 다른 스레드: 아래에서 소유 스레드로 넘긴다
        }
        return awaitFor(handle.structureStarts(x, z), 60);
    }

    private java.util.List<org.bukkit.generator.structure.GeneratedStructure> generatedStructures(int x, int z, java.util.function.Predicate<org.domi.furnace.api.world.StructureStartInfo> keep) {
        java.util.List<org.bukkit.generator.structure.GeneratedStructure> out = new java.util.ArrayList<>();
        for (var info : structureStartsAt(x, z)) {
            if (keep.test(info)) out.add(new org.bukkit.craftbukkit.generator.structure.CraftGeneratedStructure(handle.dimension(), info));
        }
        return out;
    }

    @Override
    public java.util.Collection<org.bukkit.generator.structure.GeneratedStructure> getStructures(int x, int z) { return generatedStructures(x, z, i -> true); }

    @Override
    public java.util.Collection<org.bukkit.generator.structure.GeneratedStructure> getStructures(int x, int z, org.bukkit.generator.structure.Structure structure) {
        com.google.common.base.Preconditions.checkArgument(structure != null, "Structure cannot be null");
        String key = structure.getKey().toString();
        return generatedStructures(x, z, i -> i.structure().equals(key));
    }

    @Override
    public boolean hasStructureAt(io.papermc.paper.math.Position position, org.bukkit.generator.structure.Structure structure) {
        int bx = position.blockX(), by = position.blockY(), bz = position.blockZ();
        String key = structure.getKey().toString();
        for (var info : structureStartsAt(bx >> 4, bz >> 4)) {
            if (!info.structure().equals(key)) continue;   // 바닐라 structureHasPieceAt: 조각 하나라도 칸을 담으면(전체 상자는 보지 않는다)
            for (var piece : info.pieces()) if (piece.contains(bx, by, bz)) return true;
        }
        return false;
    }

    @Override
    public org.bukkit.boss.DragonBattle getEnderDragonBattle() {
        return handle.hasDragonFight() ? new org.bukkit.craftbukkit.boss.CraftDragonBattle(handle.dimension()) : null;
    }

    @Override
    public org.bukkit.Raid getRaid(int id) {
        for (var info : awaitRaids(whole().allRaids())) if (info.id() == id) return new CraftRaid(info);
        return null;
    }

    @Override
    public java.util.List<org.bukkit.Raid> getRaids() {
        java.util.List<org.bukkit.Raid> out = new java.util.ArrayList<>();
        for (var info : awaitRaids(whole().allRaids())) out.add(new CraftRaid(info));
        return out;
    }

    @Override
    public org.bukkit.Raid locateNearestRaid(org.bukkit.Location location, int radius) {
        com.google.common.base.Preconditions.checkArgument(location != null, "Location cannot be null");
        com.google.common.base.Preconditions.checkArgument(radius >= 0, "Radius value cannot be negative");
        BlockPos at = new BlockPos((int) Math.floor(location.getX()), (int) Math.floor(location.getY()), (int) Math.floor(location.getZ()));
        var found = awaitRaids(owned(at).raidNear(at, radius));
        return found.isPresent() ? new CraftRaid(found.get()) : null;
    }
    @Override
    public double getCoordinateScale() { return handle.coordinateScale(); }
    @Override
    public int getLogicalHeight() { return handle.logicalHeight(); }
    @Override
    public boolean isFixedTime() { return handle.hasFixedTime(); }
    @Override
    public boolean isDayTime() { return handle.isDayTime(); }

    /** Paper: Difficulty.getByValue(ordinal). */
    @Override
    public org.bukkit.Difficulty getDifficulty() {
        return org.bukkit.Difficulty.getByValue(handle.difficulty().ordinal());
    }

    /** Paper: MinecraftServer.setDifficulty(level, Difficulty.byId(value), true) — 잠금을 무시하고, 하드코어면 HARD. */
    @Override
    public void setDifficulty(org.bukkit.Difficulty difficulty) {
        handle.setDifficulty(org.domi.furnace.api.world.Difficulty.values()[difficulty.getValue()]);
    }

    /** Paper CraftWorld#save: AsyncCatcher("world save")·checkSaveState 뒤 이 월드만 저장(기록 줄에 넣는 일은 저장 스레드가 한다). */
    @Override
    public void save() {
        org.spigotmc.AsyncCatcher.catchOp("world save");
        if (org.bukkit.Bukkit.getServer() instanceof CraftServer cs) cs.checkSaveState();
        handle.save();
    }

    @Override
    public boolean isAutoSave() { return handle.autoSave(); }

    @Override
    public void setAutoSave(boolean value) { handle.setAutoSave(value); }

    /** 결과는 그 청크의 region 스레드에서 완료된다. 저장된 청크가 없고 gen 이 거짓이면 null(Paper 와 같다). */
    @Override
    public java.util.concurrent.CompletableFuture<Chunk> getChunkAtAsync(int x, int z, boolean gen, boolean urgent) {
        return handle.loadChunkAsync(x, z, gen).thenApply(loaded -> loaded ? getChunkAt(x, z) : null);
    }

    /** Paper CraftSpawnCategory#toNMS — Bukkit 종류 → Furnace 스폰 종류(MISC 는 한도가 없다). */
    private static org.domi.furnace.api.worldgen.SpawnCategory limitCategory(org.bukkit.entity.SpawnCategory c) {
        if (c == null) throw new IllegalArgumentException("SpawnCategory cannot be null");
        return switch (c) {
            case MONSTER -> org.domi.furnace.api.worldgen.SpawnCategory.MONSTER;
            case ANIMAL -> org.domi.furnace.api.worldgen.SpawnCategory.CREATURE;
            case WATER_ANIMAL -> org.domi.furnace.api.worldgen.SpawnCategory.WATER_CREATURE;
            case WATER_AMBIENT -> org.domi.furnace.api.worldgen.SpawnCategory.WATER_AMBIENT;
            case WATER_UNDERGROUND_CREATURE -> org.domi.furnace.api.worldgen.SpawnCategory.UNDERGROUND_WATER_CREATURE;
            case AMBIENT -> org.domi.furnace.api.worldgen.SpawnCategory.AMBIENT;
            case AXOLOTL -> org.domi.furnace.api.worldgen.SpawnCategory.AXOLOTLS;
            default -> throw new IllegalArgumentException("SpawnCategory." + c + " are not supported");
        };
    }

    @Override
    public boolean getPVP() { return handle.isPvp(); }

    @Override
    public void setPVP(boolean pvp) { handle.setPvp(pvp); }

    @Override
    public boolean isVoidDamageEnabled() { return handle.isVoidDamageEnabled(); }

    @Override
    public void setVoidDamageEnabled(boolean enabled) { handle.setVoidDamageEnabled(enabled); }

    @Override
    public float getVoidDamageAmount() { return handle.voidDamageAmount(); }

    @Override
    public void setVoidDamageAmount(float amount) { handle.setVoidDamageAmount(amount); }

    @Override
    public double getVoidDamageMinBuildHeightOffset() { return handle.voidDamageMinBuildHeightOffset(); }

    @Override
    public void setVoidDamageMinBuildHeightOffset(double minBuildHeightOffset) { handle.setVoidDamageMinBuildHeightOffset(minBuildHeightOffset); }

    @Override
    public boolean getAllowAnimals() { return handle.allowsAnimalSpawns(); }

    @Override
    public boolean getAllowMonsters() { return handle.allowsMonsterSpawns(); }

    @Override
    public void setSpawnFlags(boolean allowMonsters, boolean allowAnimals) { handle.setSpawnFlags(allowMonsters, allowAnimals); }

    @Override
    public long getTicksPerSpawns(org.bukkit.entity.SpawnCategory category) { return handle.spawnIntervalTicks(limitCategory(category)); }

    @Override
    public void setTicksPerSpawns(org.bukkit.entity.SpawnCategory category, int ticksPerCategorySpawn) {
        handle.setSpawnIntervalTicks(limitCategory(category), ticksPerCategorySpawn);
    }

    @Override
    public int getSpawnLimit(org.bukkit.entity.SpawnCategory category) {
        var c = limitCategory(category);
        var policy = handle.spawnPolicy();
        // Paper getSpawnLimitUnsafe: 월드 값이 없으면(음수) 서버 값
        return policy.hasCategoryCap(c) ? policy.categoryCap(c) : org.bukkit.Bukkit.getServer().getSpawnLimit(category);
    }

    /** 자연 스폰의 상한 계산(NaturalSpawner 의 Paper 몸통)이 부른다. Paper: 종류를 검사하지 않고, 상한이 없는 종류(MISC)는 -1. */
    public final int getSpawnLimitUnsafe(org.bukkit.entity.SpawnCategory category) {
        return category == org.bukkit.entity.SpawnCategory.MISC ? -1 : getSpawnLimit(category);
    }

    /** 음수는 월드 값 지움(Paper 도 음수면 서버 기본값을 쓴다). 큰 값도 Paper 처럼 그대로 쓴다. */
    @Override
    public void setSpawnLimit(org.bukkit.entity.SpawnCategory category, int limit) {
        var c = limitCategory(category);
        if (limit < 0) handle.spawnPolicy().resetCategoryCap(c);
        else handle.spawnPolicy().setCategoryCap(c, limit);
    }

    @Override
    public List<Player> getPlayers() {
        List<Player> out = new ArrayList<>();
        for (var p : Furnace.server().onlinePlayers()) {
            if (p.location().world().equals(handle.dimension())) out.add(Compat.player(p));
        }
        return out;
    }

    /** Paper CraftWorld: 이 월드의 플레이어에게 보낸다. */
    @Override
    public void sendPluginMessage(org.bukkit.plugin.Plugin source, String channel, byte[] message) {
        org.bukkit.plugin.messaging.StandardMessenger.validatePluginMessage(org.bukkit.Bukkit.getMessenger(), source, channel, message);
        for (Player player : getPlayers()) player.sendPluginMessage(source, channel, message);
    }

    @Override
    public java.util.Set<String> getListeningPluginChannels() {
        java.util.Set<String> result = new java.util.HashSet<>();
        for (Player player : getPlayers()) result.addAll(player.getListeningPluginChannels());
        return result;
    }

    // ---- 시간·날씨·스폰·폴더(T-141) — Paper CraftWorld 와 같은 계산. 쓰기는 이 월드에만 듣는다.

    // ---- 거리(T-141 E4c): Paper RegionizedPlayerChunkLoader 의 월드 값(tick = 시뮬레이션 거리, load = 시야 거리 + 1). 이 월드에만 듣는다

    @Override
    public int getViewDistance() { return handle.viewDistance(); }

    @Override
    public int getSimulationDistance() { return Math.min(handle.simulationDistance(), handle.viewDistance() + 1); }

    @Override
    public int getSendViewDistance() { return handle.sendViewDistance(); }

    @Override
    public void setViewDistance(int viewDistance) {
        if (viewDistance < 2 || viewDistance > 32) throw new IllegalArgumentException("View distance " + viewDistance + " is out of range of [2, 32]");
        handle.setViewDistance(viewDistance);
    }

    @Override
    public void setSimulationDistance(int simulationDistance) {
        if (simulationDistance < 2 || simulationDistance > 32) {
            throw new IllegalArgumentException("Simulation distance " + simulationDistance + " is out of range of [2, 32]");
        }
        handle.setSimulationDistance(simulationDistance);
    }

    @Override
    public void setSendViewDistance(int viewDistance) { handle.setSendViewDistance(viewDistance); }

    @Override
    public long getTime() {
        long time = getFullTime() % 24000;
        if (time < 0) time += 24000;
        return time;
    }

    @Override
    public void setTime(long time) {
        long full = getFullTime();   // 한 번만 읽는다(사이에 전역 틱이 끼어도 한 값으로 계산)
        long margin = (time - full) % 24000;
        if (margin < 0) margin += 24000;
        setFullTime(full + margin);
    }

    @Override
    public long getFullTime() { return handle.dayTime(); }

    @Override
    public void setFullTime(long time) { handle.setDayTime(time); }

    @Override
    public long getGameTime() { return handle.gameTime(); }

    @Override
    public boolean hasStorm() { return handle.weather().raining(); }

    @Override
    public void setStorm(boolean hasStorm) { handle.setWeather(hasStorm, null, 0, null, 0); }

    @Override
    public int getWeatherDuration() { return handle.weather().rainTime(); }

    @Override
    public void setWeatherDuration(int duration) { handle.setWeather(null, null, duration, null, null); }

    @Override
    public boolean isThundering() { return handle.weather().thundering(); }

    @Override
    public void setThundering(boolean thundering) { handle.setWeather(null, thundering, null, 0, 0); }

    @Override
    public int getThunderDuration() { return handle.weather().thunderTime(); }

    @Override
    public void setThunderDuration(int duration) { handle.setWeather(null, null, null, duration, null); }

    @Override
    public boolean isClearWeather() { return !hasStorm() && !isThundering(); }

    @Override
    public void setClearWeatherDuration(int duration) { handle.setWeather(null, null, null, null, duration); }

    @Override
    public int getClearWeatherDuration() { return handle.weather().clearWeatherTime(); }

    @Override
    public org.bukkit.Location getSpawnLocation() {
        org.domi.furnace.api.world.Location l = handle.spawnLocation();
        return new org.bukkit.Location(this, l.x(), l.y(), l.z(), l.yaw(), 0.0F);
    }

    @Override
    public boolean setSpawnLocation(org.bukkit.Location location) {
        if (location == null) throw new IllegalArgumentException("location");
        return equals(location.getWorld()) && setSpawnLocation(location.getBlockX(), location.getBlockY(), location.getBlockZ(), location.getYaw());
    }

    @Override
    public boolean setSpawnLocation(int x, int y, int z, float angle) {
        return handle.setSpawnLocation(x, y, z, angle);
    }

    @Override
    public java.io.File getWorldFolder() {
        // Paper: level.dat 이 있는 월드 폴더(네더 환경 추가 월드도 <이름>/ — 청크는 그 아래 DIM-1). 플러그인은 여기에 DIM-1 을 붙여 청크를 찾는다.
        // 네더·엔드 폴더를 옮기지 못해 아직 주 월드 폴더 안에 있으면(BukkitWorldImport KEPT) 차원 폴더를 준다 — 주 월드 폴더를 주면 region/ 이 오버월드 청크라 지우는 플러그인이 위험하다.
        java.nio.file.Path level = handle.levelFolder();
        var main = Compat.furnace().world("minecraft:overworld");
        boolean shared = main == null || level.equals(main.levelFolder());
        return (shared ? handle.folder() : level).toFile();
    }

    @Override
    public List<org.bukkit.entity.Entity> getEntities() {
        List<org.bukkit.entity.Entity> out = new ArrayList<>();
        for (var e : handle.entitiesSnapshot()) out.add(Compat.entity(e));
        return out;
    }

    @Override
    public List<org.bukkit.entity.LivingEntity> getLivingEntities() {
        List<org.bukkit.entity.LivingEntity> out = new ArrayList<>();
        for (var e : handle.entitiesSnapshot()) if (Compat.entity(e) instanceof org.bukkit.entity.LivingEntity l) out.add(l);
        return out;
    }

    @Override
    public org.bukkit.entity.Item dropItem(org.bukkit.Location loc, org.bukkit.inventory.ItemStack item, java.util.function.Consumer<? super org.bukkit.entity.Item> function) {
        return drop(loc, item, false, function);
    }

    @Override
    public org.bukkit.entity.Item dropItemNaturally(org.bukkit.Location loc, org.bukkit.inventory.ItemStack item, java.util.function.Consumer<? super org.bukkit.entity.Item> function) {
        return drop(loc, item, true, function);
    }

    private org.bukkit.entity.Item drop(org.bukkit.Location loc, org.bukkit.inventory.ItemStack item, boolean naturally, java.util.function.Consumer<? super org.bukkit.entity.Item> function) {
        if (loc == null) throw new IllegalArgumentException("Location cannot be null");
        if (item == null) throw new IllegalArgumentException("ItemStack cannot be null");
        org.bukkit.entity.Item[] out = new org.bukkit.entity.Item[1];
        org.domi.furnace.api.entity.Entity e = handle.dropItemNow(Compat.location(loc), org.domi.furnace.compat.paper.CompatItems.toFurnace(item), naturally, h -> {
            out[0] = (org.bukkit.entity.Item) Compat.entity(h);
            if (function != null) function.accept(out[0]);
        });
        // Paper 는 스폰이 취소돼도 만든 Item 을 돌려준다(isValid 거짓)
        return out[0] != null ? out[0] : e == null ? null : (org.bukkit.entity.Item) Compat.entity(e);
    }

    @Override
    public java.util.Set<org.bukkit.FeatureFlag> getFeatureFlags() {
        return org.domi.furnace.compat.paper.CompatDatapacks.flags(new java.util.LinkedHashSet<>(
                org.domi.furnace.compat.nms.NmsChunks.bridge().enabledFeatureFlags()));
    }

    @Override
    public java.util.Collection<org.bukkit.Material> getInfiniburn() {
        String tag = org.domi.furnace.compat.nms.NmsChunks.bridge().dimensionTypeExtras(handle).infiniburn();   // 플러그인·데이터 팩이 만든 차원 타입도
        var t = org.bukkit.Bukkit.getTag(org.bukkit.Tag.REGISTRY_BLOCKS, NamespacedKey.fromString(tag), org.bukkit.Material.class);
        return t == null ? new java.util.HashSet<>() : new java.util.HashSet<>(t.getValues());   // Paper: getTagOrEmpty 를 HashSet 으로
    }

    @Override
    public int getMinHeight() {
        return org.domi.furnace.compat.nms.NmsChunks.bridge().minY(handle);
    }

    @Override
    public int getMaxHeight() {
        var bridge = org.domi.furnace.compat.nms.NmsChunks.bridge();
        return bridge.minY(handle) + bridge.height(handle);
    }

    // ---- 게임 규칙(T-141 E4a): Paper 1.21.3 CraftWorld 와 같은 검사·이벤트 순서. 값은 이 월드의 게임 규칙에 읽고 쓴다

    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger("Furnace");
    private static final java.util.Map<String, org.domi.furnace.api.world.GameRule<?>> VANILLA_RULES = new java.util.HashMap<>();

    static {
        for (org.bukkit.GameRule<?> r : org.bukkit.GameRule.values())
            VANILLA_RULES.put(r.getName(), r.getType() == Boolean.class ? org.domi.furnace.api.world.GameRule.bool(r.getName()) : org.domi.furnace.api.world.GameRule.integer(r.getName()));
    }

    /** 켜진 기능의 규칙(getGameRulesNMS). 없으면 null. */
    private static org.domi.furnace.api.world.GameRule<?> gameRule(String name) {
        var r = VANILLA_RULES.get(name);
        return r != null && gameRules().find(name).isPresent() ? r : null;
    }

    /** 바닐라 GameRules#getRule: 없는 규칙이면 예외. */
    private static org.domi.furnace.api.world.GameRule<?> requireGameRule(String name) {
        var r = gameRule(name);
        if (r == null) throw new IllegalArgumentException("Tried to access invalid game rule");
        return r;
    }

    private static org.domi.furnace.api.world.GameRuleRegistry gameRules() { return Compat.furnace().gameRules(); }

    @Override
    public String getGameRuleValue(String rule) {
        if (rule == null) return null;
        return String.valueOf(handle.gameRule(requireGameRule(rule)));
    }

    @Override
    public boolean setGameRuleValue(String rule, String value) {
        if (rule == null || value == null) return false;
        if (!isGameRule(rule)) return false;
        var event = new io.papermc.paper.event.world.WorldGameRuleChangeEvent(this, null, org.bukkit.GameRule.getByName(rule), value);
        if (!event.callEvent()) return false;
        deserialize(VANILLA_RULES.get(rule), event.getValue());
        return true;
    }

    @Override
    public String[] getGameRules() { return VANILLA_RULES.keySet().stream().filter(n -> gameRule(n) != null).toArray(String[]::new); }

    @Override
    public boolean isGameRule(String rule) {
        if (rule == null) throw new IllegalArgumentException("String rule cannot be null");
        if (rule.isEmpty()) throw new IllegalArgumentException("String rule cannot be empty");
        return gameRule(rule) != null;
    }

    @Override
    public <T> T getGameRuleValue(org.bukkit.GameRule<T> rule) {
        if (rule == null) throw new IllegalArgumentException("GameRule cannot be null");
        return rule.getType().cast(handle.gameRule(requireGameRule(rule.getName())));
    }

    @Override
    public <T> T getGameRuleDefault(org.bukkit.GameRule<T> rule) {
        if (rule == null) throw new IllegalArgumentException("GameRule cannot be null");
        return rule.getType().cast(gameRules().defaultValue(VANILLA_RULES.get(rule.getName())));
    }

    @Override
    public <T> boolean setGameRule(org.bukkit.GameRule<T> rule, T newValue) {
        if (rule == null) throw new IllegalArgumentException("GameRule cannot be null");
        if (newValue == null) throw new IllegalArgumentException("GameRule value cannot be null");
        if (!isGameRule(rule.getName())) return false;
        var event = new io.papermc.paper.event.world.WorldGameRuleChangeEvent(this, null, rule, String.valueOf(newValue));
        if (!event.callEvent()) return false;
        deserialize(VANILLA_RULES.get(rule.getName()), event.getValue());
        return true;
    }

    /** 바닐라 GameRules.Value#deserialize: 불리언은 Boolean.parseBoolean, 정수는 빈 문자열·숫자 아님이면 0(숫자 아님은 경고 한 줄). */
    @SuppressWarnings("unchecked")
    private void deserialize(org.domi.furnace.api.world.GameRule<?> rule, String value) {
        if (rule.type() == Boolean.class) {
            handle.setGameRule((org.domi.furnace.api.world.GameRule<Boolean>) rule, Boolean.parseBoolean(value));
            return;
        }
        int v = 0;
        if (!value.isEmpty()) {
            try {
                v = Integer.parseInt(value);
            } catch (NumberFormatException e) {
                LOG.warn("Failed to parse integer {}", value);
            }
        }
        handle.setGameRule((org.domi.furnace.api.world.GameRule<Integer>) rule, v);
    }

    @Override
    public boolean getKeepSpawnInMemory() { return getGameRuleValue(org.bukkit.GameRule.SPAWN_CHUNK_RADIUS) > 0; }

    @Override
    public void setKeepSpawnInMemory(boolean keepLoaded) {
        if (keepLoaded) setGameRule(org.bukkit.GameRule.SPAWN_CHUNK_RADIUS, getGameRuleDefault(org.bukkit.GameRule.SPAWN_CHUNK_RADIUS));
        else setGameRule(org.bukkit.GameRule.SPAWN_CHUNK_RADIUS, 0);
    }

    // ---- 나무 생성(T-141 E5) — Paper 1.21.1 CraftWorld·CraftRegionAccessor#generateTree

    /** CraftWorld.rand: generateTree(loc, type) 가 쓰는 서버 공용 난수(시드 없음). */
    private static final java.util.Random RAND = new java.util.Random();
    private static final java.util.Set<String> WARNED = java.util.concurrent.ConcurrentHashMap.newKeySet();

    /** CraftRegionAccessor#generateTree 의 TreeType → TreeFeatures 표(CHORUS_PLANT 는 따로). 플러그인 월드는 늘 "보통 월드"라 균류는 planted. */
    public static String treeFeature(org.bukkit.TreeType type) {   // 호환 모듈 전용(시험이 표를 확인한다)
        return switch (type) {
            case BIG_TREE -> "minecraft:fancy_oak";
            case BIRCH -> "minecraft:birch";
            case REDWOOD -> "minecraft:spruce";
            case TALL_REDWOOD -> "minecraft:pine";
            case JUNGLE -> "minecraft:mega_jungle_tree";
            case SMALL_JUNGLE -> "minecraft:jungle_tree_no_vine";
            case COCOA_TREE -> "minecraft:jungle_tree";
            case JUNGLE_BUSH -> "minecraft:jungle_bush";
            case RED_MUSHROOM -> "minecraft:huge_red_mushroom";
            case BROWN_MUSHROOM -> "minecraft:huge_brown_mushroom";
            case SWAMP -> "minecraft:swamp_oak";
            case ACACIA -> "minecraft:acacia";
            case DARK_OAK -> "minecraft:dark_oak";
            case MEGA_REDWOOD -> "minecraft:mega_spruce";
            case MEGA_PINE -> "minecraft:mega_pine";
            case TALL_BIRCH -> "minecraft:super_birch_bees_0002";
            case CHORUS_PLANT -> null;
            case CRIMSON_FUNGUS -> "minecraft:crimson_fungus_planted";
            case WARPED_FUNGUS -> "minecraft:warped_fungus_planted";
            case AZALEA -> "minecraft:azalea_tree";
            case MANGROVE -> "minecraft:mangrove";
            case TALL_MANGROVE -> "minecraft:tall_mangrove";
            case CHERRY -> "minecraft:cherry";
            case PALE_OAK -> "minecraft:pale_oak";
            case PALE_OAK_CREAKING -> "minecraft:pale_oak_creaking";
            case TREE, CUSTOM -> "minecraft:oak";
        };
    }

    @Override
    public boolean generateTree(org.bukkit.Location location, org.bukkit.TreeType type) { return generateTree(location, RAND, type); }

    @Override
    public boolean generateTree(org.bukkit.Location location, java.util.Random random, org.bukkit.TreeType type) {
        return placeTree(location, random, type, true).placed();
    }

    @Override
    public boolean generateTree(org.bukkit.Location location, java.util.Random random, org.bukkit.TreeType type,
            java.util.function.Consumer<? super org.bukkit.block.BlockState> stateConsumer) {
        return generateTree(location, random, type, stateConsumer == null ? null : (java.util.function.Predicate<org.bukkit.block.BlockState>) state -> {
            stateConsumer.accept(state);
            return true;
        });
    }

    /** Paper: 나무를 월드에 놓지 않고 센 뒤, 칸마다 술어가 참인 것만 놓는다. 술어가 null 이면 그냥 키운다. */
    @Override
    public boolean generateTree(org.bukkit.Location location, java.util.Random random, org.bukkit.TreeType type,
            java.util.function.Predicate<? super org.bukkit.block.BlockState> statePredicate) {
        if (statePredicate == null) return generateTree(location, random, type);
        var r = placeTree(location, random, type, false);
        for (var w : r.writes()) {
            org.bukkit.block.BlockState state = getBlockAt(w.pos().x(), w.pos().y(), w.pos().z()).getState();
            state.setBlockData(org.domi.furnace.compat.paper.CompatBlockData.of(w.data()));
            if (statePredicate.test(state)) state.update(true, true);
        }
        return r.placed();
    }

    @Override
    public boolean generateTree(org.bukkit.Location location, org.bukkit.TreeType type, org.bukkit.BlockChangeDelegate delegate) {
        var r = placeTree(location, RAND, type, false);
        if (!r.placed()) return false;
        // Paper: 기록한 칸마다 delegate.setBlockData 뒤 실제 월드 칸에 notifyAndUpdatePhysics — 그 칸이 안 바뀌었으면 Furnace 는 이웃 갱신을 하지 않는다(맥락 노트)
        for (var w : r.writes()) delegate.setBlockData(w.pos().x(), w.pos().y(), w.pos().z(), org.domi.furnace.compat.paper.CompatBlockData.of(w.data()));
        return true;
    }

    private org.domi.furnace.api.world.FeaturePlacement placeTree(org.bukkit.Location location, java.util.Random random, org.bukkit.TreeType type, boolean apply) {
        BlockPos pos = new BlockPos(location.getBlockX(), location.getBlockY(), location.getBlockZ());
        String id = treeFeature(type);
        if (!handle.isChunkLoaded(pos.chunkX(), pos.chunkZ())) {
            // Paper 는 동기로 불러와 키운다. Furnace 는 나무가 닿지 못한 청크와 같이 실패로 둔다(맥락 노트)
            if (WARNED.add("unloaded")) LOG.warn(CompatLang.t("compat.generate-tree-unloaded", pos.chunkX(), pos.chunkZ()));
            return new org.domi.furnace.api.world.FeaturePlacement(false, List.of());
        }
        try {
            return id == null ? handle.growChorusPlantNow(pos, random, apply) : handle.placeFeatureNow(id, pos, random, apply);
        } catch (UnsupportedOperationException e) {
            // Furnace 가 아직 구현하지 않은 feature(Noop): 다른 나무로 바꿔 키우지 않고 실패로 둔다(AGENTS.md 규칙 3)
            if (WARNED.add(type.name())) LOG.warn(CompatLang.t("compat.generate-tree-failed", type, e.getMessage()));
            return new org.domi.furnace.api.world.FeaturePlacement(false, List.of());
        }
    }

    // ---- 소리·입자(H4 묶음 C) — Paper CraftWorld 와 같이 null 인자는 조용히 넘어간다

    @Override
    public void playSound(org.bukkit.Location location, org.bukkit.Sound sound, org.bukkit.SoundCategory category, float volume, float pitch, long seed) {
        if (sound == null) return;
        playSound(location, CompatEffects.key(sound), category, volume, pitch, seed);
    }

    @Override
    public void playSound(org.bukkit.Location location, String sound, org.bukkit.SoundCategory category, float volume, float pitch, long seed) {
        if (location == null || sound == null || category == null) return;
        handle.playSound(CompatEffects.sound(sound, category, volume, pitch), location.getX(), location.getY(), location.getZ(), seed);
    }

    @Override
    public void playSound(org.bukkit.entity.Entity entity, org.bukkit.Sound sound, org.bukkit.SoundCategory category, float volume, float pitch, long seed) {
        if (sound == null) return;
        playSound(entity, CompatEffects.key(sound), category, volume, pitch, seed);
    }

    @Override
    public void playSound(org.bukkit.entity.Entity entity, String sound, org.bukkit.SoundCategory category, float volume, float pitch, long seed) {
        if (!(entity instanceof org.bukkit.craftbukkit.entity.CraftEntity ce) || sound == null || category == null) return;
        org.domi.furnace.api.entity.Entity fe = ce.furnaceHandle();
        if (!fe.location().world().equals(handle.dimension())) return;   // Paper: 다른 월드의 엔티티면 아무 일도 없다
        handle.playSound(CompatEffects.sound(sound, category, volume, pitch), fe, seed);
    }

    // ---- 레벨 이벤트(Paper CraftWorld#playEffect) — 같은 월드에서 (int) 거리² ≤ radius² 인 플레이어에게 level_event

    @Override
    public <T> void playEffect(org.bukkit.Location loc, org.bukkit.Effect effect, T data, int radius) {
        CraftEffect.checkData(effect, data);
        playEffect(loc, effect, CraftEffect.getDataValue(effect, data), radius);
    }

    @Override
    public void playEffect(org.bukkit.Location location, org.bukkit.Effect effect, int data, int radius) {
        if (effect == null) throw new IllegalArgumentException("Effect cannot be null");
        if (location == null) throw new IllegalArgumentException("Location cannot be null");
        if (location.getWorld() == null) throw new IllegalArgumentException("World of Location cannot be null");
        var packet = CraftEffect.packet(location, effect, data);
        int r2 = radius * radius;
        for (Player player : getPlayers()) {
            if (!(player instanceof org.bukkit.craftbukkit.entity.CraftPlayer cp) || !cp.furnaceHandle().isOnline()) continue;
            if (!location.getWorld().equals(player.getWorld())) continue;
            if ((int) player.getLocation().distanceSquared(location) <= r2) cp.furnaceHandle().sendPacket(packet);
        }
    }

    @Override
    public <T> void spawnParticle(org.bukkit.Particle particle, List<Player> receivers, Player source, double x, double y, double z, int count,
                                  double offsetX, double offsetY, double offsetZ, double extra, T data, boolean force) {
        org.domi.furnace.api.world.ParticleEffect effect = CompatEffects.particle(particle, data);
        List<org.domi.furnace.api.entity.Player> to = null;
        if (receivers != null) {
            to = new ArrayList<>(receivers.size());
            for (Player p : receivers) {
                if (p instanceof org.bukkit.craftbukkit.entity.CraftPlayer cp) to.add(cp.furnaceHandle());
            }
        }
        handle.spawnParticle(effect, to, x, y, z, count, offsetX, offsetY, offsetZ, extra, force);
    }

    // ---- 바이옴(H4 묶음 C)

    @Override
    public org.bukkit.block.Biome getBiome(int x, int y, int z) {
        String key = biomeKey(x, y, z);
        NamespacedKey k = NamespacedKey.fromString(key);
        org.bukkit.block.Biome b = k == null ? null : org.bukkit.block.Biome.byKey(k);
        return b != null ? b : org.bukkit.block.Biome.CUSTOM;   // CraftBlock.biomeBaseToBiome: 레지스트리에 없는 바이옴은 CUSTOM
    }

    /** Paper: 바이옴 관리자가 흔든 칸(Level.getBiome(pos)). 로드되지 않은 청크는 getBiome 과 같은 규칙. */
    @Override
    public org.bukkit.block.Biome getComputedBiome(int x, int y, int z) { return bukkitBiome(computedBiomeKey(x, y, z)); }

    @Override
    public org.bukkit.generator.BiomeProvider vanillaBiomeProvider() { return new org.domi.furnace.compat.paper.VanillaBiomeProvider(getName()); }

    /** 흔든 바이옴 키(CraftBlock 도 쓴다). */
    public String computedBiomeKey(int x, int y, int z) {
        return loading(x, z, () -> handle.computedBiomeNow(new BlockPos(x, y, z)), "computed biome");
    }

    /**
     * region 틱 스레드는 청크를 기다릴 수 없다(올리는 일이 그 틱을 기다려 서로 멈춘다). 주 스레드(동기 작업·onEnable)와 틱 밖 스레드는 된다.
     */
    static void checkCanWaitForChunk(String what) {
        if (!org.domi.furnace.compat.thread.PrimaryThread.isPrimary() && org.domi.furnace.api.Furnace.server().scheduler().isTickThread()) {
            throw new org.domi.furnace.compat.paper.UnsupportedFeature("reading the " + what + " of an unloaded chunk from a region thread",
                    "a region tick thread cannot wait for a chunk to load - use World#getChunkAtAsync");
        }
    }

    /** Paper 는 안 읽힌 청크를 그 자리에서 올리고 답한다 — 비어 있으면 {@link #loadChunk} 로 올린 뒤 다시 읽는다. */
    private <T> T loading(int x, int z, java.util.function.Supplier<java.util.Optional<T>> read, String what) {
        var value = read.get();
        if (value.isEmpty()) {
            checkCanWaitForChunk(what);
            loadChunk(x >> 4, z >> 4, true);
            value = read.get();
        }
        return value.orElseThrow(() -> new IllegalStateException("could not load chunk " + (x >> 4) + ", " + (z >> 4) + " to read the " + what));
    }

    private static org.bukkit.block.Biome bukkitBiome(String key) {
        NamespacedKey k = NamespacedKey.fromString(key);
        org.bukkit.block.Biome b = k == null ? null : org.bukkit.block.Biome.byKey(k);
        return b != null ? b : org.bukkit.block.Biome.CUSTOM;
    }

    private String biomeKey(int x, int y, int z) {
        return loading(x, z, () -> handle.biomeNow(new BlockPos(x, y, z)), "biome");
    }

    @Override
    public double getTemperature(int x, int y, int z) {
        return org.domi.furnace.compat.paper.Compat.furnace().gameRegistries().biomeTemperature(biomeKey(x, y, z), x, y, z);
    }

    @Override
    public double getTemperature(int x, int z) { return getTemperature(x, 0, z); }

    @Override
    public double getHumidity(int x, int y, int z) { return org.domi.furnace.compat.paper.Compat.furnace().gameRegistries().biomeDownfall(biomeKey(x, y, z)); }

    @Override
    public double getHumidity(int x, int z) { return getHumidity(x, 0, z); }

    @Override
    public void setBiome(int x, int y, int z, org.bukkit.block.Biome biome) {
        if (biome == null) throw new IllegalArgumentException("Biome cannot be null");
        if (biome == org.bukkit.block.Biome.CUSTOM) throw new IllegalArgumentException("Cannot set the biome to CUSTOM");
        handle.setBiomeNow(new BlockPos(x, y, z), biome.getKey().toString());   // 로드되지 않은 청크면 Paper 처럼 아무 일도 없다
    }

    /** UnsafeValues#setBiomeKey 용: 키로 바로 그 칸 바이옴을 바꾼다(로드되지 않은 청크면 아무 일도 없다). */
    public void setBiomeKey(int x, int y, int z, String biomeKey) { handle.setBiomeNow(new BlockPos(x, y, z), biomeKey); }

    // ---- World 와 RegionAccessor 가 함께 기본 몸을 주는 멤버 — 월드는 World 쪽 몸을 쓴다(P2c-2)

    @Override
    public <T extends org.bukkit.entity.Entity> java.util.Collection<T> getEntitiesByClass(Class<T> cls) { return World.super.getEntitiesByClass(cls); }

    @Override
    @SuppressWarnings("unchecked")
    public <T extends org.bukkit.entity.Entity> java.util.Collection<T> getEntitiesByClass(Class<T>... classes) { return (java.util.Collection<T>) getEntitiesByClasses(classes); }

    @Override
    public java.util.Collection<org.bukkit.entity.Entity> getEntitiesByClasses(Class<?>... classes) { return World.super.getEntitiesByClasses(classes); }

    @Override
    public org.bukkit.block.Biome getBiome(org.bukkit.Location location) { return World.super.getBiome(location); }

    @Override
    public void setBiome(org.bukkit.Location location, org.bukkit.block.Biome biome) { World.super.setBiome(location, biome); }

    // ---- 높이 지도(RegionAccessor, P2c-2)

    /**
     * Paper CraftWorld#getHighestBlockYAt: 그 청크 높이 지도의 첫 빈 칸 - 1(바닐라 ChunkAccess#getHeight). 다 만든 청크에 없는 생성 단계
     * 지도(*_WG)는 바닐라가 그 자리에서 지금 블록으로 만들어 답한다 — 술어가 같은 살아 있는 지도(WORLD_SURFACE_WG↔WORLD_SURFACE 는 NOT_AIR,
     * OCEAN_FLOOR_WG↔OCEAN_FLOOR 는 MATERIAL_MOTION_BLOCKING, 바닐라 1.21.1 Heightmap$Types 로 확인)와 그 순간 값이 같다. 남는 차이: 바닐라는 한 번
     * 만든 *_WG 지도를 청크가 내려갈 때까지 갱신하지 않아 그 뒤 블록 변화에 낡은 값을 주고, Furnace 는 늘 지금 값을 준다. Paper 는 로드 안 된
     * 청크는 Paper 처럼 그 자리에서 올린다(getBiome 과 같다).
     */
    @Override
    public int getHighestBlockYAt(int x, int z, org.bukkit.HeightMap heightMap) {
        org.bukkit.HeightMap live = switchWorldgen(heightMap);
        return loading(x, z, () -> {
            int first = org.domi.furnace.compat.nms.NmsChunks.bridge().firstAvailableNow(handle, live.name(), x, z);
            return first == Integer.MIN_VALUE ? java.util.Optional.<Integer>empty() : java.util.Optional.of(first);
        }, "heightmap") - 1;
    }

    /** 생성 단계 지도 → 술어가 같은 살아 있는 지도(if 사슬: enum switch 의 합성 클래스가 Paper 의 CraftWorld$N 이름과 부딪힌다). */
    private static org.bukkit.HeightMap switchWorldgen(org.bukkit.HeightMap heightMap) {
        if (heightMap == org.bukkit.HeightMap.WORLD_SURFACE_WG) return org.bukkit.HeightMap.WORLD_SURFACE;
        if (heightMap == org.bukkit.HeightMap.OCEAN_FLOOR_WG) return org.bukkit.HeightMap.OCEAN_FLOOR;
        return heightMap;
    }

    @Override
    public boolean equals(Object o) { return o instanceof CraftWorld w && w.handle.dimension().equals(handle.dimension()); }

    @Override
    public int hashCode() { return handle.dimension().hashCode(); }

    @Override
    public String toString() { return "CraftWorld{name=" + getName() + "}"; }

    // ---- 바이옴·구조물 찾기(Paper CraftWorld#locateNearest*)

    @Override
    public org.bukkit.util.BiomeSearchResult locateNearestBiome(org.bukkit.Location origin, int radius, org.bukkit.block.Biome... biomes) {
        return locateNearestBiome(origin, radius, 32, 64, biomes);
    }

    @Override
    public org.bukkit.util.BiomeSearchResult locateNearestBiome(org.bukkit.Location origin, int radius, int horizontalInterval, int verticalInterval,
                                                                org.bukkit.block.Biome... biomes) {
        java.util.Set<String> keys = new java.util.HashSet<>();
        for (org.bukkit.block.Biome biome : biomes) {
            if (biome == null || biome == org.bukkit.block.Biome.CUSTOM) throw new IllegalArgumentException("Cannot convert '" + biome + "' to a minecraft biome");
            keys.add(biome.getKey().toString());
        }
        var found = handle.locateBiomeNow((int) Math.floor(origin.getX()), (int) Math.floor(origin.getY()), (int) Math.floor(origin.getZ()), radius,
                horizontalInterval, verticalInterval, keys);
        if (found.isEmpty()) return null;
        var f = found.get();
        return new org.bukkit.craftbukkit.util.CraftBiomeSearchResult(bukkitBiome(f.biome()), new org.bukkit.Location(this, f.x(), f.y(), f.z()));
    }

    @Override
    public org.bukkit.util.StructureSearchResult locateNearestStructure(org.bukkit.Location origin, org.bukkit.generator.structure.Structure structure, int radius,
                                                                        boolean findUnexplored) {
        return locateNearestStructure(origin, java.util.List.of(structure), radius, findUnexplored);
    }

    @Override
    public org.bukkit.util.StructureSearchResult locateNearestStructure(org.bukkit.Location origin, org.bukkit.generator.structure.StructureType structureType,
                                                                        int radius, boolean findUnexplored) {
        java.util.List<org.bukkit.generator.structure.Structure> structures = new java.util.ArrayList<>();
        for (org.bukkit.generator.structure.Structure structure : org.bukkit.Registry.STRUCTURE) {
            if (structure.getStructureType() == structureType) structures.add(structure);
        }
        return locateNearestStructure(origin, structures, radius, findUnexplored);
    }

    private org.bukkit.util.StructureSearchResult locateNearestStructure(org.bukkit.Location origin, java.util.List<org.bukkit.generator.structure.Structure> structures,
                                                                         int radius, boolean findUnexplored) {
        java.util.List<String> keys = new java.util.ArrayList<>();
        for (org.bukkit.generator.structure.Structure structure : structures) keys.add(structure.getKey().toString());
        var found = handle.locateStructureNow((int) Math.floor(origin.getX()), (int) Math.floor(origin.getY()), (int) Math.floor(origin.getZ()), radius, findUnexplored, keys);
        if (found.isEmpty()) return null;
        var f = found.get();
        return new org.bukkit.craftbukkit.util.CraftStructureSearchResult(org.bukkit.Registry.STRUCTURE.getOrThrow(org.bukkit.NamespacedKey.fromString(f.structure())),
                new org.bukkit.Location(this, f.x(), f.y(), f.z()));
    }

    @Override
    @Deprecated
    public org.bukkit.Location locateNearestStructure(org.bukkit.Location origin, org.bukkit.StructureType structureType, int radius, boolean findUnexplored) {
        org.bukkit.util.StructureSearchResult result = null;
        if (structureType == org.bukkit.StructureType.MINESHAFT) {
            result = locateNearestStructure(origin, org.bukkit.generator.structure.StructureType.MINESHAFT, radius, findUnexplored);
        } else if (structureType == org.bukkit.StructureType.VILLAGE) {
            result = locateNearestStructure(origin, java.util.List.of(org.bukkit.generator.structure.Structure.VILLAGE_DESERT, org.bukkit.generator.structure.Structure.VILLAGE_PLAINS,
                    org.bukkit.generator.structure.Structure.VILLAGE_SAVANNA, org.bukkit.generator.structure.Structure.VILLAGE_SNOWY, org.bukkit.generator.structure.Structure.VILLAGE_TAIGA),
                    radius, findUnexplored);
        } else if (structureType == org.bukkit.StructureType.NETHER_FORTRESS) {
            result = locateNearestStructure(origin, org.bukkit.generator.structure.StructureType.FORTRESS, radius, findUnexplored);
        } else if (structureType == org.bukkit.StructureType.STRONGHOLD) {
            result = locateNearestStructure(origin, org.bukkit.generator.structure.StructureType.STRONGHOLD, radius, findUnexplored);
        } else if (structureType == org.bukkit.StructureType.JUNGLE_PYRAMID) {
            result = locateNearestStructure(origin, org.bukkit.generator.structure.StructureType.JUNGLE_TEMPLE, radius, findUnexplored);
        } else if (structureType == org.bukkit.StructureType.OCEAN_RUIN) {
            result = locateNearestStructure(origin, org.bukkit.generator.structure.StructureType.OCEAN_RUIN, radius, findUnexplored);
        } else if (structureType == org.bukkit.StructureType.DESERT_PYRAMID) {
            result = locateNearestStructure(origin, org.bukkit.generator.structure.StructureType.DESERT_PYRAMID, radius, findUnexplored);
        } else if (structureType == org.bukkit.StructureType.IGLOO) {
            result = locateNearestStructure(origin, org.bukkit.generator.structure.StructureType.IGLOO, radius, findUnexplored);
        } else if (structureType == org.bukkit.StructureType.SWAMP_HUT) {
            result = locateNearestStructure(origin, org.bukkit.generator.structure.StructureType.SWAMP_HUT, radius, findUnexplored);
        } else if (structureType == org.bukkit.StructureType.OCEAN_MONUMENT) {
            result = locateNearestStructure(origin, org.bukkit.generator.structure.StructureType.OCEAN_MONUMENT, radius, findUnexplored);
        } else if (structureType == org.bukkit.StructureType.END_CITY) {
            result = locateNearestStructure(origin, org.bukkit.generator.structure.StructureType.END_CITY, radius, findUnexplored);
        } else if (structureType == org.bukkit.StructureType.WOODLAND_MANSION) {
            result = locateNearestStructure(origin, org.bukkit.generator.structure.StructureType.WOODLAND_MANSION, radius, findUnexplored);
        } else if (structureType == org.bukkit.StructureType.BURIED_TREASURE) {
            result = locateNearestStructure(origin, org.bukkit.generator.structure.StructureType.BURIED_TREASURE, radius, findUnexplored);
        } else if (structureType == org.bukkit.StructureType.SHIPWRECK) {
            result = locateNearestStructure(origin, org.bukkit.generator.structure.StructureType.SHIPWRECK, radius, findUnexplored);
        } else if (structureType == org.bukkit.StructureType.PILLAGER_OUTPOST) {
            result = locateNearestStructure(origin, org.bukkit.generator.structure.Structure.PILLAGER_OUTPOST, radius, findUnexplored);
        } else if (structureType == org.bukkit.StructureType.NETHER_FOSSIL) {
            result = locateNearestStructure(origin, org.bukkit.generator.structure.StructureType.NETHER_FOSSIL, radius, findUnexplored);
        } else if (structureType == org.bukkit.StructureType.RUINED_PORTAL) {
            result = locateNearestStructure(origin, org.bukkit.generator.structure.StructureType.RUINED_PORTAL, radius, findUnexplored);
        } else if (structureType == org.bukkit.StructureType.BASTION_REMNANT) {
            result = locateNearestStructure(origin, org.bukkit.generator.structure.Structure.BASTION_REMNANT, radius, findUnexplored);
        }
        return result == null ? null : result.getLocation();
    }

    /** Paper save(flush): flush 면 디스크에 쓸 때까지 기다린다. */
    @Override
    public void save(boolean flush) {
        org.spigotmc.AsyncCatcher.catchOp("world save");
        if (org.bukkit.Bukkit.getServer() instanceof CraftServer cs) cs.checkSaveState();
        var saved = handle.save();
        if (flush) saved.join();
    }

    @Override
    public org.bukkit.util.RayTraceResult rayTrace(java.util.function.Consumer<io.papermc.paper.raytracing.PositionedRayTraceConfigurationBuilder> builderConsumer) {
        var b = new io.papermc.paper.raytracing.PositionedRayTraceConfigurationBuilderImpl();
        builderConsumer.accept(b);
        return b.run(this);
    }
}
