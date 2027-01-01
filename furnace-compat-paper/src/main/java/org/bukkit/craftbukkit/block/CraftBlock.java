package org.bukkit.craftbukkit.block;

import java.util.Objects;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.BlockData;
import org.domi.furnace.api.concurrent.ThreadOwnershipException;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.compat.CompatInternals;
import org.domi.furnace.compat.paper.Compat;
import org.domi.furnace.compat.paper.CompatBlockData;
import org.domi.furnace.compat.paper.CompatBlockStates;
import org.domi.furnace.compat.paper.CompatItems;
import org.domi.furnace.compat.paper.Owned;
import org.domi.furnace.compat.nms.UnsupportedNmsCall;
import org.domi.furnace.compat.paper.UnsupportedFeature;

/**
 * Paper CraftBlock(월드의 한 칸, Bukkit {@link org.bukkit.block.Block} 구현). 월드가 주는 Block({@code World#getBlockAt}·이벤트의 블록·
 * {@code getRelative})이 이 클래스다(NMS shim 5번 묶음 — VeinMiner 가 {@code (CraftBlock) block} 으로 바꾼다). T-264 P2c: 옛 CompatBlock 의 몸통을
 * 합쳐 Paper 처럼 상위가 Object 다. 정적 {@link #at}(T-198)과 {@code getCraftWorld}·{@code getPosition} 이 있다.
 */
public class CraftBlock implements Block {

    private final String dimension;
    private final BlockPos pos;
    /** 이벤트가 "놓일 블록"처럼 아직 월드에 없는 상태를 보일 때만 값이 있다(없으면 월드의 지금 블록을 읽는다). */
    private final org.domi.furnace.api.world.BlockData shown;

    protected CraftBlock(String dimension, BlockPos pos) { this(dimension, pos, null); }

    /** Paper 생성자. 서버 월드만 — 생성 영역의 블록은 서버 월드를 읽게 되어 틀린 값이 나온다. */
    public CraftBlock(net.minecraft.world.level.LevelAccessor world, net.minecraft.core.BlockPos position) {
        this(levelDimension(world), new BlockPos(position.getX(), position.getY(), position.getZ()), null);
    }

    private static String levelDimension(net.minecraft.world.level.LevelAccessor world) {
        if (!(world instanceof net.minecraft.world.level.Level level)) {
            throw new UnsupportedNmsCall("CraftBlock#<init>", "a block of a world generation region has no server block behind it");
        }
        return ((org.bukkit.craftbukkit.CraftWorld) level.getWorld()).furnaceHandle().dimension();
    }

    /** Paper biomeToBiomeBase: Bukkit 바이옴의 NMS holder. */
    public static net.minecraft.core.Holder<net.minecraft.world.level.biome.Biome> biomeToBiomeBase(
            net.minecraft.core.Registry<net.minecraft.world.level.biome.Biome> registry, org.bukkit.block.Biome bio) {
        if (bio == null || bio == org.bukkit.block.Biome.CUSTOM) return null;
        return registry.getHolderOrThrow(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.BIOME,
                net.minecraft.resources.ResourceLocation.parse(bio.getKey().toString())));
    }

    /** 호환 모듈 전용 — shown 은 아래 showing 참고(밖에서는 CraftAccess 로 부른다). */
    CraftBlock(String dimension, BlockPos pos, org.domi.furnace.api.world.BlockData shown) {
        this.dimension = dimension;
        this.pos = pos;
        this.shown = shown;
    }

    /**
     * 설치 직전 이벤트용 — CraftBukkit 은 블록을 놓은 뒤에 BlockPlaceEvent 를 부르므로 getBlock().getType() 이 놓인 블록이다. Furnace 는 놓기 전에
     * 부르니 이 칸이 놓일 상태를 보이는 블록을 준다(이벤트가 끝나도 그 상태를 계속 보인다 — 취소돼도 되돌아가지 않는다).
     */
    static CraftBlock showing(String dimension, BlockPos pos, org.domi.furnace.api.world.BlockData shown) { return new CraftBlock(dimension, pos, shown); }

    private org.domi.furnace.api.world.BlockData currentData() {
        if (shown != null) return shown;
        var block = furnaceBlock();
        try {
            return block.data();
        } catch (ThreadOwnershipException notOwner) {
            // Paper 는 비동기 작업의 블록 읽기를 막지 않는다(JustTPA 의 안전 위치 검사) — 틱 스레드가 아니면 주인이 낸 공개본에서 읽는다.
            if (org.domi.furnace.compat.thread.PrimaryThread.isPrimary() || org.domi.furnace.api.Furnace.server().scheduler().isTickThread()) throw notOwner;
            return offThreadData();
        }
    }

    /**
     * 틱 밖 스레드의 읽기: 주인이 틱마다 내는 공개본을 쓴다(처음 한 번만 한 틱쯤 기다리고 그 뒤는 곧바로 — 매번 region 작업을 보내면 비동기 타이머가
     * 겹쳐 돈다). 올라와 있지 않으면 Paper 처럼 올린 뒤 읽는다.
     */
    private org.domi.furnace.api.world.BlockData offThreadData() {
        var world = furnaceWorld();
        var chunks = org.domi.furnace.compat.nms.NmsChunks.bridge();
        var view = chunks.awaitChunkView(world, pos.chunkX(), pos.chunkZ());
        if (view == null) {
            world.loadChunkAsync(pos.chunkX(), pos.chunkZ(), true).orTimeout(60, java.util.concurrent.TimeUnit.SECONDS).join();
            view = chunks.awaitChunkView(world, pos.chunkX(), pos.chunkZ());
        }
        if (view == null) throw new IllegalStateException("the chunk is not loaded: " + pos);
        int state;
        try {
            state = view.stateId(pos.x() & 15, pos.y(), pos.z() & 15);
        } catch (IndexOutOfBoundsException outside) {
            return new org.domi.furnace.api.world.BlockData("minecraft:void_air", java.util.Map.of());   // Paper: 높이 밖
        }
        return org.domi.furnace.api.Furnace.server().blockTypes().byStateId(state)
                .orElseThrow(() -> new IllegalStateException("state id unknown to the server"));
    }

    private org.domi.furnace.api.world.Block furnaceBlock() { return Compat.furnace().world(dimension).block(pos); }

    @Override
    public World getWorld() { return Compat.world(dimension); }

    @Override
    public int getX() { return pos.x(); }

    @Override
    public int getY() { return pos.y(); }

    @Override
    public int getZ() { return pos.z(); }

    @Override
    public Location getLocation() { return new Location(getWorld(), pos.x(), pos.y(), pos.z()); }

    @Override
    public Location getLocation(Location loc) {
        if (loc != null) {
            loc.setWorld(getWorld());
            loc.setX(pos.x());
            loc.setY(pos.y());
            loc.setZ(pos.z());
            loc.setYaw(0);
            loc.setPitch(0);
        }
        return loc;
    }

    @Override
    public Chunk getChunk() { return new org.bukkit.craftbukkit.CraftChunk(dimension, pos.chunkX(), pos.chunkZ()); }

    @Override
    public Material getType() {
        Material now = shown == null ? Compat.ownedMaterial(dimension, pos) : null;
        return now != null ? now : Compat.material(currentData().type());
    }

    @Override
    public BlockData getBlockData() { return CompatBlockData.of(currentData()); }

    /** Paper(CraftBukkit): 그 칸의 NMS 블록 상태 — Geyser 류가 읽는다. */
    public net.minecraft.world.level.block.state.BlockState getNMS() { return ((org.bukkit.craftbukkit.block.data.CraftBlockData) getBlockData()).getState(); }

    /** Paper(CraftBukkit): 그 칸의 NMS 유체 상태. */
    public net.minecraft.world.level.material.FluidState getNMSFluid() { return getNMS().getFluidState(); }

    @Override
    public org.bukkit.block.BlockState getState() { return CompatBlockStates.create(dimension, pos, CompatBlockData.of(currentData())); }

    @Override
    public org.bukkit.block.BlockState getState(boolean useSnapshot) {
        org.bukkit.block.BlockState s = getState();
        // Paper getState(false): 블록 엔티티를 사본 없이 감싼다 — Furnace 는 영속 데이터만 살아 있는 블록 엔티티로 읽고 쓴다
        if (!useSnapshot && s instanceof org.bukkit.craftbukkit.block.CraftBlockEntityState t) t.makeLive();
        return s;
    }

    private org.domi.furnace.api.world.World furnaceWorld() { return Compat.furnace().world(dimension); }

    @Override
    public byte getLightLevel() { return (byte) furnaceWorld().lightLevelNow(pos); }

    @Override
    public byte getLightFromSky() { return (byte) furnaceWorld().skyLightNow(pos); }

    @Override
    public byte getLightFromBlocks() { return (byte) furnaceWorld().blockLightNow(pos); }

    /** null 은 "도구 검사 없음"으로 그대로 넘기고, 공기 등 빈 아이템은 빈손으로(Paper asNMSCopy 와 같다). */
    private static org.domi.furnace.api.item.ItemStack tool(org.bukkit.inventory.ItemStack item) {
        return item == null ? null : CompatItems.toFurnace(item);
    }

    @Override
    public boolean breakNaturally() { return breakNaturally(null); }

    @Override
    public boolean breakNaturally(org.bukkit.inventory.ItemStack tool) { return breakNaturally(tool, false); }

    @Override
    public boolean breakNaturally(boolean triggerEffect, boolean dropExperience) { return breakNaturally(null, triggerEffect, dropExperience); }

    @Override
    public boolean breakNaturally(org.bukkit.inventory.ItemStack tool, boolean triggerEffect, boolean dropExperience) {
        return furnaceWorld().breakNaturallyNow(pos, tool(tool), triggerEffect, dropExperience);
    }

    @Override
    public boolean applyBoneMeal(org.bukkit.block.BlockFace face) {
        return furnaceWorld().applyBoneMealNow(pos, face.name().toLowerCase(java.util.Locale.ROOT));
    }

    @Override
    public java.util.Collection<org.bukkit.inventory.ItemStack> getDrops() { return getDrops(null); }

    @Override
    public java.util.Collection<org.bukkit.inventory.ItemStack> getDrops(org.bukkit.inventory.ItemStack tool) {
        java.util.List<org.bukkit.inventory.ItemStack> out = new java.util.ArrayList<>();
        for (var d : furnaceWorld().dropsNow(pos, tool(tool))) out.add(CompatItems.copyOf(d));
        return out;
    }

    @Override
    public java.util.Collection<org.bukkit.inventory.ItemStack> getDrops(org.bukkit.inventory.ItemStack tool, org.bukkit.entity.Entity entity) {
        org.domi.furnace.api.entity.Entity e = entity == null ? null
                : entity instanceof org.bukkit.craftbukkit.entity.CraftPlayer p ? p.furnaceHandle()
                : ((org.bukkit.craftbukkit.entity.CraftEntity) entity).furnaceHandle();
        java.util.List<org.bukkit.inventory.ItemStack> out = new java.util.ArrayList<>();
        for (var d : furnaceWorld().dropsNow(pos, tool(tool), e)) out.add(CompatItems.copyOf(d));
        return out;
    }

    /** Paper: 드롭이 하나라도 있으면 맞는 도구. */
    @Override
    public boolean isValidTool(org.bukkit.inventory.ItemStack itemStack) { return getDrops(itemStack).size() != 0; }

    // ---- 상태 속성(바닐라 상태 표 — BlockStateInternals)

    private int stateId() { return Compat.furnace().blockTypes().stateId(currentData()); }

    private static org.domi.furnace.api.internal.BlockStateInternals states() { return CompatInternals.get().blockStates(); }

    private boolean flag(int bit) {
        int id = stateId();
        return id >= 0 && (states().table().flags()[id] & bit) != 0;
    }

    /** Paper: BlockState.blocksMotion(). */
    @Override
    public boolean isSolid() { return flag(org.domi.furnace.api.internal.BlockStateInternals.BLOCKS_MOTION); }

    /** Paper: BlockState.isSolid()(legacySolid). */
    @Override
    public boolean isBuildable() { return flag(org.domi.furnace.api.internal.BlockStateInternals.LEGACY_SOLID); }

    /** Paper: BlockState.ignitedByLava(). */
    @Override
    public boolean isBurnable() {
        int id = stateId();
        return id >= 0 && states().blockIgnitedByLava(id);
    }

    /** Paper: BlockState.canBeReplaced(). */
    @Override
    public boolean isReplaceable() { return flag(org.domi.furnace.api.internal.BlockStateInternals.REPLACEABLE); }

    /** Paper: 블록 속성 hasCollision. */
    @Override
    public boolean isCollidable() {
        int id = stateId();
        return id >= 0 && states().blockHasCollision(id);
    }

    /** Paper BlockStateBase.getPistonPushReaction: 부술 수 없는 블록은 BLOCK, 아니면 블록 속성 값. */
    @Override
    public org.bukkit.block.PistonMoveReaction getPistonMoveReaction() { return CompatBlockData.of(currentData()).getPistonMoveReaction(); }

    /** Paper: Block.getDescriptionId(). */
    @Override
    public String getTranslationKey() { return getType().getBlockTranslationKey(); }

    /** Paper: BlockState.getSoundType()(서버 블록 소리 표). */
    @Override
    public org.bukkit.SoundGroup getBlockSoundGroup() { return soundGroup(stateId()); }

    /** Paper: 블록 기본 상태의 소리(옛 API). */
    @Override
    @SuppressWarnings("deprecation")
    public com.destroystokyo.paper.block.BlockSoundGroup getSoundGroup() {
        var types = Compat.furnace().blockTypes();
        int def = types.stateId(new org.domi.furnace.api.world.BlockData(currentData().type(), java.util.Map.of()));
        return com.destroystokyo.paper.block.CraftBlockSoundGroup.of(soundGroup(def));
    }

    private static org.bukkit.SoundGroup soundGroup(int stateId) {
        String row = states().blockSoundType(stateId);
        if (row == null) throw new IllegalStateException("no sound type for state " + stateId);
        return org.bukkit.craftbukkit.CraftSoundGroup.of(row);
    }

    // ---- 모양(월드 문맥 — 소유 스레드)

    /** Paper: 빈 충돌 문맥의 충돌 모양이 비었는가. */
    @Override
    public boolean isPassable() { return furnaceWorld().blockShapeNow(pos, true).length == 0; }

    /** Paper: 외곽선 모양의 바깥 상자를 월드 좌표로(빈 모양이면 크기 0 상자). */
    @Override
    public org.bukkit.util.BoundingBox getBoundingBox() {
        double[] b = furnaceWorld().blockShapeNow(pos, false);
        if (b.length == 0) return new org.bukkit.util.BoundingBox();
        double minX = Double.POSITIVE_INFINITY, minY = Double.POSITIVE_INFINITY, minZ = Double.POSITIVE_INFINITY;
        double maxX = Double.NEGATIVE_INFINITY, maxY = Double.NEGATIVE_INFINITY, maxZ = Double.NEGATIVE_INFINITY;
        for (int i = 0; i + 5 < b.length; i += 6) {
            minX = Math.min(minX, b[i]); minY = Math.min(minY, b[i + 1]); minZ = Math.min(minZ, b[i + 2]);
            maxX = Math.max(maxX, b[i + 3]); maxY = Math.max(maxY, b[i + 4]); maxZ = Math.max(maxZ, b[i + 5]);
        }
        return new org.bukkit.util.BoundingBox(getX() + minX, getY() + minY, getZ() + minZ, getX() + maxX, getY() + maxY, getZ() + maxZ);
    }

    @Override
    public org.bukkit.util.VoxelShape getCollisionShape() { return org.bukkit.craftbukkit.util.CraftVoxelShape.of(furnaceWorld().blockShapeNow(pos, true)); }

    /** Paper CraftBlock.rayTrace 그대로의 검사·순서(이 칸 하나만). */
    @Override
    public org.bukkit.util.RayTraceResult rayTrace(Location start, org.bukkit.util.Vector direction, double maxDistance, org.bukkit.FluidCollisionMode fluidCollisionMode) {
        if (start == null) throw new IllegalArgumentException("Location start cannot be null");
        if (!getWorld().equals(start.getWorld())) throw new IllegalArgumentException("Location start cannot be a different world");
        start.checkFinite();
        if (direction == null) throw new IllegalArgumentException("Vector direction cannot be null");
        direction.checkFinite();
        if (!(direction.lengthSquared() > 0)) throw new IllegalArgumentException(String.format("Direction's magnitude (%s) must be greater than 0", direction.lengthSquared()));
        if (fluidCollisionMode == null) throw new IllegalArgumentException("FluidCollisionMode cannot be null");
        if (maxDistance < 0.0D) return null;
        org.bukkit.util.Vector dir = direction.clone().normalize().multiply(maxDistance);
        var fluid = switch (fluidCollisionMode) {
            case ALWAYS -> org.domi.furnace.api.world.FluidPick.ANY;
            case SOURCE_ONLY -> org.domi.furnace.api.world.FluidPick.SOURCE_ONLY;
            case NEVER -> org.domi.furnace.api.world.FluidPick.NONE;
        };
        var hit = furnaceWorld().rayTraceBlockNow(pos, start.getX(), start.getY(), start.getZ(), start.getX() + dir.getX(), start.getY() + dir.getY(),
                start.getZ() + dir.getZ(), fluid);
        if (hit.isEmpty()) return null;
        var h = hit.get();
        return new org.bukkit.util.RayTraceResult(new org.bukkit.util.Vector(h.x(), h.y(), h.z()), getWorld().getBlockAt(h.pos().x(), h.pos().y(), h.pos().z()),
                org.bukkit.block.BlockFace.valueOf(h.face().name()));
    }

    /** Paper: data 상태가 이 칸에 버틸 수 있는가(BlockState.canSurvive). */
    @Override
    public boolean canPlace(BlockData data) {
        if (data == null) throw new IllegalArgumentException("BlockData cannot be null");
        return furnaceWorld().canSurviveNow(pos, ((org.bukkit.craftbukkit.block.data.CraftBlockData) data).furnace());
    }

    /** Paper: BlockState.getDestroyProgress(player, level, pos). */
    @Override
    public float getBreakSpeed(org.bukkit.entity.Player player) {
        if (player == null) throw new IllegalArgumentException("player cannot be null");
        return furnaceWorld().destroyProgressNow(pos, ((org.bukkit.craftbukkit.entity.CraftPlayer) player).furnaceHandle());
    }

    @Override
    public void tick() { furnaceWorld().blockTickNow(pos); }

    @Override
    public void randomTick() { furnaceWorld().randomTickNow(pos); }

    @Override
    public void fluidTick() { furnaceWorld().fluidTickNow(pos); }

    // ---- 바이옴 기후

    @Override
    public org.bukkit.block.Biome getComputedBiome() { return getWorld().getComputedBiome(getX(), getY(), getZ()); }

    /** Paper: 흔든 바이옴(Level.getBiome(pos))의 이 칸 온도. */
    @Override
    public double getTemperature() {
        String biome = ((org.bukkit.craftbukkit.CraftWorld) getWorld()).computedBiomeKey(getX(), getY(), getZ());
        return Compat.furnace().gameRegistries().biomeTemperature(biome, getX(), getY(), getZ());
    }

    @Override
    public double getHumidity() { return getWorld().getHumidity(getX(), getY(), getZ()); }

    // ---- 레드스톤(Paper CraftBlock 그대로)

    /** Paper blockFaceToNotch: 여섯 면만, 나머지(SELF·대각)는 null(신호 질의가 NullPointerException). */
    private static org.domi.furnace.api.world.Direction dir(org.bukkit.block.BlockFace face) {
        return switch (face.name()) {
            case "DOWN", "UP", "NORTH", "SOUTH", "WEST", "EAST" -> org.domi.furnace.api.world.Direction.valueOf(face.name());
            default -> null;
        };
    }

    @Override
    public boolean isBlockPowered() { return furnaceWorld().directSignalToNow(pos) > 0; }

    @Override
    public boolean isBlockIndirectlyPowered() { return furnaceWorld().hasNeighborSignalNow(pos); }

    @Override
    public boolean isBlockFacePowered(org.bukkit.block.BlockFace face) { return furnaceWorld().signalNow(pos, dir(face)) > 0; }

    /** Paper: 그 면 신호, 그 면 이웃이 레드스톤 가루면 가루 세기(옛 데이터 값 = power)와 큰 쪽. */
    @Override
    public boolean isBlockFaceIndirectlyPowered(org.bukkit.block.BlockFace face) {
        int power = furnaceWorld().signalNow(pos, dir(face));
        Block relative = getRelative(face);
        if (relative.getType() == Material.REDSTONE_WIRE) return Math.max(power, wirePower(relative.getBlockData())) > 0;
        return power > 0;
    }

    private static int wirePower(BlockData data) { return wirePower(((org.bukkit.craftbukkit.block.data.CraftBlockData) data).furnace()); }

    /** 레드스톤 가루의 power 속성(적지 않았으면 상태 번호로 채운 값). */
    private static int wirePower(org.domi.furnace.api.world.BlockData data) {
        String v = data.properties().get("power");
        if (v == null) {
            var types = Compat.furnace().blockTypes();
            v = types.byStateId(types.stateId(data)).map(d -> d.properties().get("power")).orElse("0");
        }
        return Integer.parseInt(v);
    }

    /** Paper CraftBlock.getPower: 레드스톤 가루면 그 세기와 큰 쪽, 아니면 그대로. */
    private static int power(int power, org.domi.furnace.api.world.BlockData neighbor) {
        if (!neighbor.type().equals("minecraft:redstone_wire")) return power;
        return Math.max(wirePower(neighbor), power);
    }

    @Override
    public int getBlockPower(org.bukkit.block.BlockFace face) {
        int power = 0;
        var w = furnaceWorld();
        int x = getX(), y = getY(), z = getZ();
        org.bukkit.block.BlockFace[] faces = {org.bukkit.block.BlockFace.DOWN, org.bukkit.block.BlockFace.UP, org.bukkit.block.BlockFace.EAST,
                org.bukkit.block.BlockFace.WEST, org.bukkit.block.BlockFace.NORTH, org.bukkit.block.BlockFace.SOUTH};
        for (org.bukkit.block.BlockFace f : faces) {
            if (face != f && face != org.bukkit.block.BlockFace.SELF) continue;
            BlockPos n = new BlockPos(x + f.getModX(), y + f.getModY(), z + f.getModZ());
            if (w.signalNow(n, dir(f)) > 0) power = power(power, w.block(n).data());
        }
        if (power > 0) return power;
        return (face == org.bukkit.block.BlockFace.SELF ? isBlockIndirectlyPowered() : isBlockFaceIndirectlyPowered(face)) ? 15 : 0;
    }

    @Override
    public int getBlockPower() { return getBlockPower(org.bukkit.block.BlockFace.SELF); }

    @Override
    public void setType(Material type) { setBlockData(CompatBlockData.create(type), true); }

    @Override
    public void setType(Material type, boolean applyPhysics) { setBlockData(CompatBlockData.create(type), applyPhysics); }

    @Override
    public void setBlockData(BlockData data) { setBlockData(data, true); }

    @Override
    public void setBlockData(BlockData data, boolean applyPhysics) {
        Objects.requireNonNull(data, "BlockData cannot be null");
        if (!(data instanceof org.bukkit.craftbukkit.block.data.CraftBlockData d)) throw new IllegalArgumentException("not a BlockData created by Furnace: " + data.getClass().getName());
        if (!applyPhysics) {
            setWithoutPhysics(d);
            return;
        }
        var block = furnaceBlock();
        boolean set;
        try {
            set = block.set(d.furnace());
        } catch (ThreadOwnershipException notOwner) {
            Owned.write(block.setAsync(d.furnace()), "Block#setBlockData" + pos);
            return;
        }
        // 바닐라 setBlock 은 같은 상태면 false 다 — 이미 그 상태면 할 일이 없는 것(Paper 도 조용히 끝난다)
        if (!set && !sameAsNow(block, d.furnace())) throw new IllegalStateException("could not change the block - the chunk is not loaded or the height is out of range (Furnace does not load chunks synchronously): " + pos);
    }

    /** Paper {@code CraftBlock.setTypeAndData(applyPhysics=false)}: 플래그 2(알림) | 16(모양 갱신 없음) | 1024(onPlace 없음). */
    private void setWithoutPhysics(org.bukkit.craftbukkit.block.data.CraftBlockData d) {
        int state = Compat.furnace().blockTypes().stateId(d.furnace());
        var world = furnaceWorld();
        try {
            if (writeWithoutPhysics(world, state)) return;   // 바뀌었다 — 거짓이면 이미 그 상태거나 못 놓은 것이라 아래에서 가린다
        } catch (ThreadOwnershipException notOwner) {
            Owned.write(world.scheduler(pos).execute(() -> writeWithoutPhysics(world, state)), "Block#setBlockData" + pos);
            return;
        }
        if (!sameAsNow(furnaceBlock(), d.furnace())) throw new IllegalStateException("could not change the block - the chunk is not loaded or the height is out of range (Furnace does not load chunks synchronously): " + pos);
    }

    private boolean writeWithoutPhysics(org.domi.furnace.api.world.World world, int state) {
        return org.domi.furnace.compat.nms.NmsChunks.bridge().setBlockNow(world, pos.x(), pos.y(), pos.z(), state, 2 | 16 | 1024, 512);
    }

    /** 지금 칸이 그 상태인가. 공기뿐인 구역에 다른 종류의 공기를 놓으면 바닐라는 조용히 그대로 둔다(LevelChunk.setBlockState) — 그것도 된 것으로 본다. */
    private static boolean sameAsNow(org.domi.furnace.api.world.Block block, org.domi.furnace.api.world.BlockData want) {
        try {
            var now = block.data();
            return now.equals(want) || isAir(now) && isAir(want);
        } catch (IllegalStateException notLoaded) {
            return false;
        }
    }

    private static boolean isAir(org.domi.furnace.api.world.BlockData d) {
        return switch (d.type()) {
            case "minecraft:air", "minecraft:cave_air", "minecraft:void_air" -> true;
            default -> false;
        };
    }

    @Override
    public boolean isEmpty() { return getType().isAir(); }

    @Override
    public boolean isLiquid() {
        Material m = getType();
        return m == Material.WATER || m == Material.LAVA;
    }

    @Override
    public Block getRelative(int modX, int modY, int modZ) { return new CraftBlock(dimension, pos.offset(modX, modY, modZ)); }

    @Override
    public Block getRelative(BlockFace face) { return getRelative(face.getModX(), face.getModY(), face.getModZ()); }

    @Override
    public Block getRelative(BlockFace face, int distance) { return getRelative(face.getModX() * distance, face.getModY() * distance, face.getModZ() * distance); }

    @Override
    public BlockFace getFace(Block block) {
        if (block == null || !block.getWorld().equals(getWorld())) return null;
        for (BlockFace f : BlockFace.values()) {
            if (block.getX() - getX() == f.getModX() && block.getY() - getY() == f.getModY() && block.getZ() - getZ() == f.getModZ()) return f;
        }
        return null;
    }

    @Override
    public boolean equals(Object o) { return o instanceof CraftBlock b && b.pos.equals(pos) && b.dimension.equals(dimension); }

    @Override
    public int hashCode() { return pos.hashCode() * 31 + dimension.hashCode(); }

    @Override
    public String toString() { return "CraftBlock{world=" + dimension + ",x=" + pos.x() + ",y=" + pos.y() + ",z=" + pos.z() + "}"; }

    // ---- 메타데이터(월드 UID 와 칸으로 — 블록이 바뀌어도 칸에 남는다)

    @Override
    public void setMetadata(String metadataKey, org.bukkit.metadata.MetadataValue newMetadataValue) { Compat.blockMetadata().setMetadata(this, metadataKey, newMetadataValue); }

    @Override
    public java.util.List<org.bukkit.metadata.MetadataValue> getMetadata(String metadataKey) { return Compat.blockMetadata().getMetadata(this, metadataKey); }

    @Override
    public boolean hasMetadata(String metadataKey) { return Compat.blockMetadata().hasMetadata(this, metadataKey); }

    @Override
    public void removeMetadata(String metadataKey, org.bukkit.plugin.Plugin owningPlugin) { Compat.blockMetadata().removeMetadata(this, metadataKey, owningPlugin); }

    // ---- Paper CraftBlock 의 NMS 쪽 표면

    /** 호환 모듈 전용 — 월드가 주는 블록(Paper 처럼 {@code getWorld().getBlockAt}·이벤트의 블록이 CraftBlock 이다). */
    public static CraftBlock of(String dimension, org.domi.furnace.api.world.BlockPos pos) { return new CraftBlock(dimension, pos); }

    /** Paper: NMS 방향 → Bukkit 면(null 이면 SELF). 이름이 같다(enum switch 의 합성 클래스를 만들지 않으려고 이름으로). */
    public static org.bukkit.block.BlockFace notchToBlockFace(net.minecraft.core.Direction notch) {
        return notch == null ? org.bukkit.block.BlockFace.SELF : org.bukkit.block.BlockFace.valueOf(notch.name());
    }

    /** Paper: Bukkit 면 → NMS 방향(여섯 면이 아니거나 null 이면 null). */
    public static net.minecraft.core.Direction blockFaceToNotch(org.bukkit.block.BlockFace face) {
        if (face == null) return null;
        for (net.minecraft.core.Direction d : net.minecraft.core.Direction.values()) if (d.name().equals(face.name())) return d;
        return null;
    }

    /** Paper: 이 블록이 있는 월드(CraftWorld). */
    public org.bukkit.craftbukkit.CraftWorld getCraftWorld() { return (org.bukkit.craftbukkit.CraftWorld) getWorld(); }

    /** Paper: 칸 좌표(NMS BlockPos). */
    public net.minecraft.core.BlockPos getPosition() { return new net.minecraft.core.BlockPos(getX(), getY(), getZ()); }

    /** Paper CraftBlock.getHandle(): 이 블록이 있는 서버 월드(NMS shim). */
    public net.minecraft.world.level.LevelAccessor getHandle() { return ((org.bukkit.craftbukkit.CraftWorld) getWorld()).getHandle(); }

    /** Paper CraftBlock.at(world, pos): 그 월드 그 칸의 Block. world 는 서버 월드(Level)여야 한다. */
    public static CraftBlock at(net.minecraft.world.level.LevelAccessor world, net.minecraft.core.BlockPos pos) {
        if (!(world instanceof net.minecraft.world.level.Level level)) {
            throw new org.domi.furnace.compat.nms.UnsupportedNmsCall("CraftBlock#at(" + (world == null ? "null" : world.getClass().getSimpleName()) + ")",
                    "only a server world (Level) is supported");
        }
        return new CraftBlock(level.getWorld().furnaceHandle().dimension(), new org.domi.furnace.api.world.BlockPos(pos.getX(), pos.getY(), pos.getZ()));
    }
}
