package net.minecraft.world.level.block.entity;

import net.minecraft.resources.ResourceLocation;

/**
 * 블록 엔티티 종류 shim(Mojang 이름, T-182). 지금은 레지스트리 값으로만 쓴다 — 청크 패킷의 블록 엔티티 항목(ClientboundLevelChunkPacketData.BlockEntityInfo)과
 * {@code BuiltInRegistries.BLOCK_ENTITY_TYPE}. 종류 상수(CHEST 등)는 레지스트리 값과 같은 객체다.
 */
class BlockEntityType {

    private static final java.util.concurrent.ConcurrentHashMap<String, BlockEntityType<?>> BY_KEY = new java.util.concurrent.ConcurrentHashMap<>();

    // 바닐라 1.21.1 종류 상수. 이름은 필드 이름의 소문자이고, 레지스트리도 같은 객체를 쓴다(furnaceTyped).
    public static final BlockEntityType<BannerBlockEntity> BANNER = typed("minecraft:banner");
    public static final BlockEntityType<BarrelBlockEntity> BARREL = typed("minecraft:barrel");
    public static final BlockEntityType<BeaconBlockEntity> BEACON = typed("minecraft:beacon");
    public static final BlockEntityType<BedBlockEntity> BED = typed("minecraft:bed");
    public static final BlockEntityType<BeehiveBlockEntity> BEEHIVE = typed("minecraft:beehive");
    public static final BlockEntityType<BellBlockEntity> BELL = typed("minecraft:bell");
    public static final BlockEntityType<BlastFurnaceBlockEntity> BLAST_FURNACE = typed("minecraft:blast_furnace");
    public static final BlockEntityType<BrewingStandBlockEntity> BREWING_STAND = typed("minecraft:brewing_stand");
    public static final BlockEntityType<BrushableBlockEntity> BRUSHABLE_BLOCK = typed("minecraft:brushable_block");
    public static final BlockEntityType<CalibratedSculkSensorBlockEntity> CALIBRATED_SCULK_SENSOR = typed("minecraft:calibrated_sculk_sensor");
    public static final BlockEntityType<CampfireBlockEntity> CAMPFIRE = typed("minecraft:campfire");
    public static final BlockEntityType<ChestBlockEntity> CHEST = typed("minecraft:chest");
    public static final BlockEntityType<ChiseledBookShelfBlockEntity> CHISELED_BOOKSHELF = typed("minecraft:chiseled_bookshelf");
    public static final BlockEntityType<CommandBlockEntity> COMMAND_BLOCK = typed("minecraft:command_block");
    public static final BlockEntityType<ComparatorBlockEntity> COMPARATOR = typed("minecraft:comparator");
    public static final BlockEntityType<ConduitBlockEntity> CONDUIT = typed("minecraft:conduit");
    public static final BlockEntityType<DaylightDetectorBlockEntity> DAYLIGHT_DETECTOR = typed("minecraft:daylight_detector");
    public static final BlockEntityType<DecoratedPotBlockEntity> DECORATED_POT = typed("minecraft:decorated_pot");
    public static final BlockEntityType<DispenserBlockEntity> DISPENSER = typed("minecraft:dispenser");
    public static final BlockEntityType<DropperBlockEntity> DROPPER = typed("minecraft:dropper");
    public static final BlockEntityType<EnchantmentTableBlockEntity> ENCHANTING_TABLE = typed("minecraft:enchanting_table");
    public static final BlockEntityType<EnderChestBlockEntity> ENDER_CHEST = typed("minecraft:ender_chest");
    public static final BlockEntityType<TheEndGatewayBlockEntity> END_GATEWAY = typed("minecraft:end_gateway");
    public static final BlockEntityType<TheEndPortalBlockEntity> END_PORTAL = typed("minecraft:end_portal");
    public static final BlockEntityType<FurnaceBlockEntity> FURNACE = typed("minecraft:furnace");
    public static final BlockEntityType<HangingSignBlockEntity> HANGING_SIGN = typed("minecraft:hanging_sign");
    public static final BlockEntityType<HopperBlockEntity> HOPPER = typed("minecraft:hopper");
    public static final BlockEntityType<JigsawBlockEntity> JIGSAW = typed("minecraft:jigsaw");
    public static final BlockEntityType<JukeboxBlockEntity> JUKEBOX = typed("minecraft:jukebox");
    public static final BlockEntityType<LecternBlockEntity> LECTERN = typed("minecraft:lectern");
    public static final BlockEntityType<SpawnerBlockEntity> MOB_SPAWNER = typed("minecraft:mob_spawner");
    public static final BlockEntityType<net.minecraft.world.level.block.piston.PistonMovingBlockEntity> PISTON = typed("minecraft:piston");
    public static final BlockEntityType<SculkCatalystBlockEntity> SCULK_CATALYST = typed("minecraft:sculk_catalyst");
    public static final BlockEntityType<SculkSensorBlockEntity> SCULK_SENSOR = typed("minecraft:sculk_sensor");
    public static final BlockEntityType<SculkShriekerBlockEntity> SCULK_SHRIEKER = typed("minecraft:sculk_shrieker");
    public static final BlockEntityType<ShulkerBoxBlockEntity> SHULKER_BOX = typed("minecraft:shulker_box");
    public static final BlockEntityType<SignBlockEntity> SIGN = typed("minecraft:sign");
    public static final BlockEntityType<SkullBlockEntity> SKULL = typed("minecraft:skull");
    public static final BlockEntityType<SmokerBlockEntity> SMOKER = typed("minecraft:smoker");
    public static final BlockEntityType<StructureBlockEntity> STRUCTURE_BLOCK = typed("minecraft:structure_block");
    public static final BlockEntityType<TrappedChestBlockEntity> TRAPPED_CHEST = typed("minecraft:trapped_chest");

    private final ResourceLocation id;

    /**
     * 바닐라(Paper 는 공개): 이 종류의 블록 엔티티를 갖는 블록들. Furnace 는 서버 블록 표에서 처음 읽을 때 채운다(블록 레지스트리 차례 — Paper 는 종류를
     * 정의할 때 적은 차례다). 바닐라 ImmutableSet 처럼 고칠 수 없다.
     */
    public final java.util.Set<net.minecraft.world.level.block.Block> validBlocks;

    @SuppressWarnings("unchecked")
    private static <T extends BlockEntity> BlockEntityType<T> typed(String key) { return (BlockEntityType<T>) furnaceTyped(new ResourceLocation(key)); }

    /** 호환 모듈 전용: 이 이름의 하나뿐인 값(상수와 레지스트리가 함께 쓴다). */
    public static BlockEntityType<?> furnaceTyped(ResourceLocation key) { return BY_KEY.computeIfAbsent(key.toString(), k -> new BlockEntityType<>(key)); }

    /** 이 모듈 전용. */
    @SuppressWarnings("unchecked")
    public BlockEntityType(ResourceLocation id) {
        this.id = id;
        this.factory = (pos, state) -> (T) org.domi.furnace.compat.nms.NmsBlockEntityClasses.create(id.toString(), pos, state);
        this.validBlocks = new ValidBlocks();
        this.dataType = null;
    }

    /** 바닐라 생성자: 등록하지 않은 종류. 바닐라에서도 등록은 서버가 뜨기 전에만 된다(등록하면 얼린 레지스트리 예외). */
    public BlockEntityType(BlockEntitySupplier<? extends T> factory, java.util.Set<net.minecraft.world.level.block.Block> blocks, com.mojang.datafixers.types.Type<?> type) {
        this.id = null;
        this.factory = factory;
        this.validBlocks = blocks;
        this.dataType = type;
    }

    /** 바닐라 {@code BlockEntitySupplier}: 그 종류의 새 블록 엔티티. */
    @FunctionalInterface
    interface BlockEntitySupplier<T extends BlockEntity> {
        T create(net.minecraft.core.BlockPos pos, net.minecraft.world.level.block.state.BlockState state);
    }

    private final BlockEntitySupplier<? extends T> factory;
    /** 바닐라는 옛 저장 형식 변환표의 종류를 담지만 읽는 곳이 없다. 서버의 종류는 null(바닐라도 변환표가 없으면 null 이다). */
    private final com.mojang.datafixers.types.Type<?> dataType;

    private final class ValidBlocks extends java.util.AbstractSet<net.minecraft.world.level.block.Block> {
        private volatile java.util.Set<net.minecraft.world.level.block.Block> blocks;

        private java.util.Set<net.minecraft.world.level.block.Block> blocks() {
            var b = blocks;
            if (b == null) {
                var out = new java.util.LinkedHashSet<net.minecraft.world.level.block.Block>();
                String key = id.toString();
                for (net.minecraft.world.level.block.Block block : net.minecraft.core.registries.BuiltInRegistries.BLOCK) {
                    if (key.equals(org.domi.furnace.compat.nms.NmsBlockStates.bridge().blockEntityType(block.defaultBlockState().furnaceStateId()))) out.add(block);
                }
                blocks = b = java.util.Collections.unmodifiableSet(out);
            }
            return b;
        }

        @Override
        public java.util.Iterator<net.minecraft.world.level.block.Block> iterator() { return blocks().iterator(); }

        @Override
        public int size() { return blocks().size(); }

        @Override
        public boolean contains(Object o) { return blocks().contains(o); }
    }

    /** 바닐라 create: 이 종류 클래스의 떨어진 블록 엔티티(상태가 그 종류의 블록이 아니어도 만든다). */
    public BlockEntity create(net.minecraft.core.BlockPos pos, net.minecraft.world.level.block.state.BlockState state) {
        return factory.create(pos, state);
    }

    /** 바닐라: 레지스트리 이름(없으면 null). */
    public static ResourceLocation getKey(BlockEntityType<?> type) {
        return net.minecraft.core.registries.BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(type);
    }

    /** 이 모듈 전용: 이름("minecraft:chest"). */
    public ResourceLocation furnaceId() { return id; }

    /** 호환 모듈 전용(N2b-6): 키("minecraft:chest")의 레지스트리 값. 모르는 키면 IllegalArgumentException. */
    public static BlockEntityType<?> furnaceOf(String key) {
        BlockEntityType<?> t = net.minecraft.core.registries.BuiltInRegistries.BLOCK_ENTITY_TYPE.get(new ResourceLocation(key));
        if (t == null) throw new IllegalArgumentException("unknown block entity type: " + key);
        return t;
    }

    /** 바닐라 isValid: 그 블록 상태의 블록이 이 종류의 블록인가(서버 표 기준, N2b-6). */
    public boolean isValid(net.minecraft.world.level.block.state.BlockState state) {
        if (id == null) return validBlocks.contains(state.getBlock());
        return id.toString().equals(org.domi.furnace.compat.nms.NmsBlockStates.bridge().blockEntityType(state.furnaceStateId()));
    }

    @Override
    public String toString() { return "BlockEntityType[" + id + "]"; }
}
