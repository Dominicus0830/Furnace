package org.domi.furnace.compat.nms;

import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import org.domi.furnace.api.internal.BlockStateInternals;

/**
 * 바닐라 BlockBehaviour.properties(블록 속성 묶음)를 서버 블록 표로 다시 짠다(12-05, 필드 리다이렉트 {@code properties => NmsBlockFields.properties}).
 * 빌더 메서드는 Paper 몸통 복사라 필드에 들어가는 값은 바닐라 빌더가 넣는 것과 같다. 블록마다 처음 물을 때 한 번 만든다(블록 표는 고정).
 * 값 필드는 서버 표(경도·저항·마찰·소리·지도 색·빛·밀기·악기 …), 술어는 서버의 상태별 판정(빈 세계 원점 — 서버 자신이 쓰는 값)이다.
 * 피스톤 반응은 블록 속성 값(상태의 getPistonPushReaction 은 Paper 가 부술 수 없는 블록을 BLOCK 으로 바꾼 값이라 쓰지 않는다).
 * 정답기 BlockStateOracleTest 의 blockProperties 가 블록 1,060개 전부를 바닐라와 견준다.
 */
final class NmsBlockBehaviourProperties {

    private NmsBlockBehaviourProperties() {}

    private static final ConcurrentHashMap<Block, BlockBehaviour.Properties> CACHE = new ConcurrentHashMap<>();

    static BlockBehaviour.Properties of(Block block) { return CACHE.computeIfAbsent(block, NmsBlockBehaviourProperties::build); }

    private static BlockBehaviour.Properties build(Block block) {
        BlockStateInternals bridge = NmsBlockStates.bridge();
        BlockState d = block.defaultBlockState();
        int id = d.furnaceStateId();
        BlockBehaviour.Properties p = BlockBehaviour.Properties.of();
        p.setId(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.BLOCK, block.furnaceKey()));
        p.mapColor((java.util.function.Function<BlockState, net.minecraft.world.level.material.MapColor>) s -> s.getMapColor(null, null));
        if (!bridge.blockHasCollision(id)) p.noCollission();
        if (!d.canOcclude()) p.noOcclusion();
        p.friction(block.getFriction());
        p.speedFactor(bridge.blockSpeedFactor(id));
        p.jumpFactor(bridge.blockJumpFactor(id));
        p.sound(NmsBlockFields.soundType(block));
        p.lightLevel(s -> s.getLightEmission());
        p.destroyTime(NmsBlockStates.table().destroySpeed()[id]);
        p.explosionResistance(block.getExplosionResistance());
        if (d.requiresCorrectToolForDrops()) p.requiresCorrectToolForDrops();
        if (bridge.blockRandomTicksProperty(id)) p.randomTicks();
        if (bridge.blockDynamicShape(id)) p.dynamicShape();
        drops(p, block, bridge.blockLootTable(id));
        if (bridge.blockIgnitedByLava(id)) p.ignitedByLava();
        if (NmsBlockFields.stateLiquid(d)) p.liquid();
        int force = bridge.blockForceSolid(id);
        if ((force & 1) != 0) p.forceSolidOn();
        if ((force & 2) != 0) p.forceSolidOff();
        p.pushReaction(net.minecraft.world.level.material.PushReaction.values()[NmsBlockStates.table().pushReaction()[id]]);
        if (d.isAir()) p.air();
        if (NmsFeatureFlags.block(block.furnaceKey().getPath()) != net.minecraft.world.flag.FeatureFlags.VANILLA_SET) p.requiredFeatures(net.minecraft.world.flag.FeatureFlags.WINTER_DROP);
        p.isValidSpawn(spawn(bridge.blockSpawnRule(id)));
        p.isRedstoneConductor((s, level, pos) -> s.isRedstoneConductor(level, pos));
        p.isSuffocating((s, level, pos) -> flag(s, BlockStateInternals.SUFFOCATING));
        p.isViewBlocking((s, level, pos) -> flag(s, BlockStateInternals.VIEW_BLOCKING));
        p.hasPostProcess((s, level, pos) -> s.hasPostProcess(level, pos));
        p.emissiveRendering((s, level, pos) -> flag(s, BlockStateInternals.EMISSIVE));
        String offset = bridge.blockOffsetType(id);
        if ("xz".equals(offset)) p.offsetType(BlockBehaviour.OffsetType.XZ);
        else if ("xyz".equals(offset)) p.offsetType(BlockBehaviour.OffsetType.XYZ);
        if (!bridge.blockTerrainParticles(id)) p.noTerrainParticles();
        p.instrument(net.minecraft.world.level.block.state.properties.NoteBlockInstrument.valueOf(bridge.blockInstrument(id)));
        if (d.canBeReplaced()) p.replaceable();
        // 벽에 붙는 짝처럼 다른 블록의 이름을 쓰는 것(바닐라 Blocks 의 wallVariant)
        String description = block.getDescriptionId();
        if (!description.equals(net.minecraft.Util.makeDescriptionId("block", block.furnaceKey()))) p.overrideDescription(description);
        return p;
    }

    private static final ConcurrentHashMap<String, java.lang.invoke.VarHandle> FIELDS = new ConcurrentHashMap<>();

    /** Properties 의 패키지 비공개 필드 읽기(바닐라 BlockBehaviour·BlockStateBase 생성자가 옮겨 담는 값 — 같은 객체를 돌려준다). */
    static Object field(BlockBehaviour.Properties p, String name) {
        return FIELDS.computeIfAbsent(name, n -> {
            try {
                java.lang.reflect.Field f = BlockBehaviour.Properties.class.getDeclaredField(n);
                return java.lang.invoke.MethodHandles.privateLookupIn(BlockBehaviour.Properties.class, java.lang.invoke.MethodHandles.lookup())
                        .unreflectVarHandle(f);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException("Properties." + n, e);
            }
        }).get(p);
    }

    private static boolean flag(BlockState s, int bit) { return (NmsBlockStates.table().flags()[s.furnaceStateId()] & bit) != 0; }

    /** 드롭 표: 자기 이름 표(blocks/<이름>)면 바닐라 기본(null — BlockBehaviour 가 처음 물을 때 만든다), 빈 표면 noLootTable, 아니면 그 표로 overrideLootTable. */
    private static void drops(BlockBehaviour.Properties p, Block block, String loot) {
        net.minecraft.resources.ResourceLocation k = block.furnaceKey();
        if (loot == null || loot.equals(k.getNamespace() + ":blocks/" + k.getPath())) return;
        if (loot.equals("minecraft:empty")) {
            p.noLootTable();
            return;
        }
        net.minecraft.resources.ResourceLocation t = net.minecraft.resources.ResourceLocation.parse(loot);
        if (!t.getPath().startsWith("blocks/")) throw new IllegalStateException("block loot table outside blocks/: " + loot + " for " + k);
        p.overrideLootTable(java.util.Optional.of(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.LOOT_TABLE, t)));
    }

    /** 생성 가능 술어(서버 SpawnPlacements.spawnRule 의 꼴 — 바닐라 Blocks 의 never·always·ocelotOrParrot·얼음·마그마·기본). */
    private static BlockBehaviour.StateArgumentPredicate<net.minecraft.world.entity.EntityType<?>> spawn(String rule) {
        if (rule == null) throw new IllegalStateException("no spawn rule");
        return switch (rule) {
            case "never" -> (s, level, pos, type) -> false;
            case "always" -> (s, level, pos, type) -> true;
            case "ocelot_parrot" -> (s, level, pos, type) -> type == net.minecraft.world.entity.EntityType.OCELOT || type == net.minecraft.world.entity.EntityType.PARROT;
            case "polar_bear" -> (s, level, pos, type) -> type == net.minecraft.world.entity.EntityType.POLAR_BEAR;
            case "fire_immune" -> (s, level, pos, type) -> type.fireImmune();
            default -> (s, level, pos, type) -> s.isFaceSturdy(level, pos, net.minecraft.core.Direction.UP) && s.getLightEmission() < 14;
        };
    }
}
