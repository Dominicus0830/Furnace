package org.domi.furnace.compat.nms;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;

/**
 * 필드 리다이렉트 대상(block-core2.spec 의 {@code =>} 줄): 블록·블록 상태 shim 의 Paper 인스턴스 필드를 서버의 고정 블록 속성 표 값으로 보여 준다.
 * 값은 모두 고정 표라 어느 스레드에서 읽어도 된다(pure).
 */
public final class NmsBlockFields {

    private NmsBlockFields() {}

    private static final net.minecraft.resources.ResourceKey<net.minecraft.core.Registry<Object>> LOOT_TABLE =
            net.minecraft.resources.ResourceKey.createRegistryKey(net.minecraft.resources.ResourceLocation.withDefaultNamespace("loot_table"));

    private static int stateId(BlockBehaviour self) { return ((Block) self).defaultBlockState().furnaceStateId(); }

    /** 바닐라 Block.defaultBlockState 필드: 블록 표가 정한 기본 상태(손 Block.defaultBlockState() 와 같은 객체). */
    public static net.minecraft.world.level.block.state.BlockState defaultState(Block self) { return self.defaultBlockState(); }

    public static boolean hasCollision(BlockBehaviour self) { return NmsBlockStates.bridge().blockHasCollision(stateId(self)); }

    public static float speedFactor(BlockBehaviour self) { return NmsBlockStates.bridge().blockSpeedFactor(stateId(self)); }

    public static float explosionResistance(BlockBehaviour self) { return NmsBlockStates.bridge().blockExplosionResistance(stateId(self)); }

    public static void explosionResistance(BlockBehaviour self, float value) { NmsBlockStates.bridge().setBlockExplosionResistance(stateId(self), value); }

    public static float jumpFactor(BlockBehaviour self) { return NmsBlockStates.bridge().blockJumpFactor(stateId(self)); }

    public static boolean dynamicShape(BlockBehaviour self) { return NmsBlockStates.bridge().blockDynamicShape(stateId(self)); }

    public static boolean isRandomlyTicking(BlockBehaviour self) { return NmsBlockStates.bridge().blockRandomTicksProperty(stateId(self)); }

    public static boolean ignitedByLava(BlockBehaviour.BlockStateBase self) { return NmsBlockStates.bridge().blockIgnitedByLava(self.furnaceStateId()); }

    /**
     * 바닐라 BlockStateBase.liquid = 블록 속성 Properties.liquid(). 1.21.1 바닐라·Paper Blocks 에서 liquid() 를 부르는 블록은 물·용암·거품 기둥
     * 셋뿐(Paper Blocks 바이트코드로 확인)이고 속성은 데이터로 바뀌지 않는다.
     */
    public static boolean stateLiquid(BlockBehaviour.BlockStateBase self) {
        Block b = self.getBlock();
        return b == net.minecraft.world.level.block.Blocks.WATER || b == net.minecraft.world.level.block.Blocks.LAVA
                || b == net.minecraft.world.level.block.Blocks.BUBBLE_COLUMN;
    }

    /** 바닐라 BlockBehaviour.properties: 블록 속성 묶음 — 서버 블록 표로 다시 짠 Properties(블록마다 한 객체, {@link NmsBlockBehaviourProperties}). */
    public static BlockBehaviour.Properties properties(BlockBehaviour self) { return NmsBlockBehaviourProperties.of((Block) self); }

    /** 바닐라 BlockBehaviour.requiredFeatures = 블록 속성의 requiredFeatures(속성 묶음과 같은 객체). */
    public static net.minecraft.world.flag.FeatureFlagSet requiredFeatures(BlockBehaviour self) {
        return (net.minecraft.world.flag.FeatureFlagSet) NmsBlockBehaviourProperties.field(properties(self), "requiredFeatures");
    }

    /** 바닐라 BlockStateBase.offsetFunction = 블록 속성의 offsetFunction(없으면 null — 속성 묶음과 같은 객체). */
    public static BlockBehaviour.OffsetFunction stateOffsetFunction(BlockBehaviour.BlockStateBase self) {
        return (BlockBehaviour.OffsetFunction) NmsBlockBehaviourProperties.field(properties(self.getBlock()), "offsetFunction");
    }

    /** 바닐라 BlockBehaviour.drops: 드롭 표 열쇠(서버가 바닐라에서 뽑은 위치 — noLootTable 은 minecraft:empty 라 빈 값). */
    public static java.util.Optional<net.minecraft.resources.ResourceKey<?>> drops(BlockBehaviour self) {
        String id = NmsBlockStates.bridge().blockLootTable(stateId(self));
        if (id == null) throw new IllegalStateException("no loot table for " + self);
        return id.equals("minecraft:empty") ? java.util.Optional.empty() : java.util.Optional.of(lootTable(id));
    }

    /** 전리품 표 열쇠. Registries.LOOT_TABLE 은 껍데기 멤버라 손 코드가 이름으로 못 부른다 — 열쇠는 내부 표로 같은 객체가 된다. */
    static net.minecraft.resources.ResourceKey<?> lootTable(String id) {
        return net.minecraft.resources.ResourceKey.create(LOOT_TABLE, net.minecraft.resources.ResourceLocation.parse(id));
    }

    /** 바닐라 FlowerPotBlock.potted: 화분에 든 블록(빈 화분은 공기) — 블록 정의 인자 potted. */
    public static Block potted(net.minecraft.world.level.block.FlowerPotBlock self) { return NmsBlocks.get(param(self, "potted")); }

    /** 바닐라 LiquidBlock.fluid: 물·용암 원천 유체 — 블록 정의 인자 fluid. */
    public static net.minecraft.world.level.material.FlowingFluid fluid(net.minecraft.world.level.block.LiquidBlock self) {
        return switch (param(self, "fluid")) {
            case "minecraft:water" -> net.minecraft.world.level.material.Fluids.WATER;
            case "minecraft:lava" -> net.minecraft.world.level.material.Fluids.LAVA;
            default -> throw new IllegalStateException("unknown liquid block fluid: " + self);
        };
    }

    /**
     * 바닐라 GrowingPlantBlock.growthDirection: 하위 클래스 생성자가 넘기는 상수(Paper 바이트코드로 확인) — 늘어진 덩굴·동굴 덩굴은 아래,
     * 다시마·뒤틀린 덩굴은 위.
     */
    public static net.minecraft.core.Direction growthDirection(net.minecraft.world.level.block.GrowingPlantBlock self) {
        String id = ((Block) self).furnaceKey().toString();
        return switch (id) {
            case "minecraft:weeping_vines", "minecraft:weeping_vines_plant", "minecraft:cave_vines", "minecraft:cave_vines_plant" -> net.minecraft.core.Direction.DOWN;
            case "minecraft:kelp", "minecraft:kelp_plant", "minecraft:twisting_vines", "minecraft:twisting_vines_plant" -> net.minecraft.core.Direction.UP;
            default -> throw new IllegalStateException("unknown growing plant: " + id);
        };
    }

    /**
     * 바닐라 GrowingPlantBlock.shape: 하위 클래스 생성자가 넘기는 고정 모양 — getShape 가 상태와 상관없이 이 값을 돌려주므로 기본 상태의 바깥 모양
     * (서버가 바닐라에서 뽑은 상자)과 같다.
     */
    public static net.minecraft.world.phys.shapes.VoxelShape growingShape(net.minecraft.world.level.block.GrowingPlantBlock self) {
        return ((Block) self).defaultBlockState().getShape(null, net.minecraft.core.BlockPos.ZERO);
    }

    // ───────────── 블록 정의 인자로 정해지는 하위 클래스 필드(12-05 3차) ─────────────

    /** 색 블록(깃발·침대·카펫·색유리·셜커 상자)의 color: 블록 정의 인자 color. 색 없는 셜커 상자는 바닐라처럼 null. */
    public static net.minecraft.world.item.DyeColor color(Block self) {
        String c = NmsBlockStates.bridge().blockParam(stateId(self), "color");
        if (c == null) return null;
        net.minecraft.world.item.DyeColor d = net.minecraft.world.item.DyeColor.byName(c, null);
        if (d == null) throw new IllegalStateException("unknown dye color " + c + " of " + self);
        return d;
    }

    private static final java.util.concurrent.ConcurrentHashMap<Block, net.minecraft.world.level.block.MultifaceSpreader> SPREADERS =
            new java.util.concurrent.ConcurrentHashMap<>();

    /** 바닐라 GlowLichenBlock.spreader: 생성자가 만드는 {@code new MultifaceSpreader(this)}(블록마다 같은 객체). */
    public static net.minecraft.world.level.block.MultifaceSpreader lichenSpreader(Block self) {
        return SPREADERS.computeIfAbsent(self, b -> new net.minecraft.world.level.block.MultifaceSpreader((net.minecraft.world.level.block.MultifaceBlock) b));
    }

    private static final java.util.concurrent.ConcurrentHashMap<Block, Object[]> VEIN_SPREADERS = new java.util.concurrent.ConcurrentHashMap<>();

    public static net.minecraft.world.level.block.MultifaceSpreader veinSpreader(Block self) {
        return (net.minecraft.world.level.block.MultifaceSpreader) veinSpreaders(self)[0];
    }

    public static net.minecraft.world.level.block.MultifaceSpreader sameSpaceSpreader(Block self) {
        return (net.minecraft.world.level.block.MultifaceSpreader) veinSpreaders(self)[1];
    }

    /** 바닐라 SculkVeinBlock 생성자의 퍼짐 둘. 설정 클래스는 Paper 몸통 그대로인 안쪽 클래스라 반사로 만든다. */
    private static Object[] veinSpreaders(Block self) {
        return VEIN_SPREADERS.computeIfAbsent(self, b -> {
            try {
                ClassLoader loader = b.getClass().getClassLoader();
                String vein = "net.minecraft.world.level.block.SculkVeinBlock";
                Class<?> veinClass = Class.forName(vein, false, loader);
                Class<?> typeClass = Class.forName("net.minecraft.world.level.block.MultifaceSpreader$SpreadType", false, loader);
                Class<?> configClass = Class.forName("net.minecraft.world.level.block.MultifaceSpreader$SpreadConfig", false, loader);
                var config = Class.forName(vein + "$SculkVeinSpreaderConfig", true, loader)
                        .getDeclaredConstructor(veinClass, typeClass.arrayType());
                config.setAccessible(true);
                var spreader = Class.forName("net.minecraft.world.level.block.MultifaceSpreader", true, loader).getConstructor(configClass);
                Object all = java.lang.reflect.Array.newInstance(typeClass, typeClass.getEnumConstants().length);
                for (int i = 0; i < typeClass.getEnumConstants().length; i++) java.lang.reflect.Array.set(all, i, typeClass.getEnumConstants()[i]);
                Object samePosition = java.lang.reflect.Array.newInstance(typeClass, 1);
                java.lang.reflect.Array.set(samePosition, 0, typeClass.getEnumConstants()[0]);
                return new Object[] {
                        spreader.newInstance(config.newInstance(b, all)),
                        spreader.newInstance(config.newInstance(b, samePosition))};
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException("SculkVeinBlock spreaders", e);
            }
        });
    }

    public static float amethystHeight(Block self) { return Float.parseFloat(param(self, "height")); }

    public static float amethystWidth(Block self) { return Float.parseFloat(param(self, "width")); }

    /** {@code CrossCollisionBlock.shapes}: 상태 → 겉모양(값은 서버 모양 — 상태의 getShape 와 같다). */
    public static java.util.function.Function<net.minecraft.world.level.block.state.BlockState, net.minecraft.world.phys.shapes.VoxelShape> crossShapes(Block self) {
        return s -> s.getShape(net.minecraft.world.level.EmptyBlockGetter.INSTANCE, net.minecraft.core.BlockPos.ZERO);
    }

    /** {@code CrossCollisionBlock.collisionShapes}: 상태 → 충돌 모양. */
    public static java.util.function.Function<net.minecraft.world.level.block.state.BlockState, net.minecraft.world.phys.shapes.VoxelShape> crossCollisionShapes(Block self) {
        return s -> s.getCollisionShape(net.minecraft.world.level.EmptyBlockGetter.INSTANCE, net.minecraft.core.BlockPos.ZERO);
    }

    /** 바닐라 LiquidBlock.stateCache: level 0..8 의 유체 상태. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static java.util.List<net.minecraft.world.level.material.FluidState> liquidStates(Block self) {
        net.minecraft.world.level.block.state.properties.Property level = self.getStateDefinition().getProperty("level");
        java.util.List<net.minecraft.world.level.material.FluidState> out = new java.util.ArrayList<>(9);
        for (int n = 0; n <= 8; n++) out.add(((net.minecraft.world.level.block.state.BlockState) self.defaultBlockState().setValue(level, (Comparable) n)).getFluidState());
        return out;
    }

    /** 정의 인자 falling_dust_color({@code #AARRGGBB}). */
    public static net.minecraft.util.ColorRGBA dustColor(Block self) {
        return new net.minecraft.util.ColorRGBA(Integer.parseUnsignedInt(param(self, "falling_dust_color").substring(1), 16));
    }

    public static net.minecraft.world.level.block.CandleBlock candleBlock(Block self) { return (net.minecraft.world.level.block.CandleBlock) blockParam(self, "candle"); }

    /** 바닐라 1.21.1 덩굴·발광 이끼·스컬크 정맥은 {@code isFaceSupported} 가 모든 면에 참이라 돌리기·뒤집기가 다 된다. */
    public static boolean multifaceTurns(Block self) { return true; }

    /** 인자가 가리키는 블록(감염 블록의 숙주·콘크리트 가루의 굳은 블록·죽은 산호·덫줄 갈고리·후렴 줄기·솔질 뒤 블록 등). */
    private static Block blockParam(Block self, String name) { return NmsBlocks.get(param(self, name)); }

    public static Block hostBlock(Block self) { return blockParam(self, "host"); }

    public static Block concrete(Block self) { return blockParam(self, "concrete"); }

    public static Block deadBlock(Block self) { return blockParam(self, "dead"); }

    public static Block hook(Block self) { return blockParam(self, "hook"); }

    public static Block plant(Block self) { return blockParam(self, "plant"); }

    public static Block turnsInto(Block self) { return blockParam(self, "turns_into"); }

    public static Block requiredBlock(Block self) { return blockParam(self, "grows_on"); }

    /** 계단의 base: 정의 인자 base_state 의 블록(바닐라 생성자는 baseState.getBlock()). */
    public static Block stairBase(Block self) { return blockParam(self, "base_state/Name"); }

    /** 계단의 baseState: 정의 인자 base_state(1.21.1 계단 56개 모두 이름만 — 바닐라 Blocks 가 기본 상태를 넘긴다). 상태 속성이 붙은 정의는 아직 모른다고 던진다. */
    public static net.minecraft.world.level.block.state.BlockState stairBaseState(Block self) {
        if (NmsBlockStates.bridge().blockParam(stateId(self), "base_state/Properties") != null) {
            throw new IllegalStateException("stair base_state with properties is not modelled: " + self);
        }
        return stairBase(self).defaultBlockState();
    }

    public static int ticksToStayPressed(Block self) { return Integer.parseInt(param(self, "ticks_to_stay_pressed")); }

    public static int maxWeight(Block self) { return Integer.parseInt(param(self, "max_weight")); }

    public static boolean automatic(Block self) { return Boolean.parseBoolean(param(self, "automatic")); }

    public static boolean spawnParticles(Block self) { return Boolean.parseBoolean(param(self, "spawn_particles")); }

    public static int campfireDamage(Block self) { return Integer.parseInt(param(self, "fire_damage")); }

    /** 횃불 불꽃 입자: 정의 인자 particle_options(1.21.1 은 불꽃·영혼 불꽃 둘). */
    public static net.minecraft.core.particles.SimpleParticleType flameParticle(Block self) {
        return switch (param(self, "particle_options")) {
            case "minecraft:flame" -> net.minecraft.core.particles.ParticleTypes.FLAME;
            case "minecraft:soul_fire_flame" -> net.minecraft.core.particles.ParticleTypes.SOUL_FIRE_FLAME;
            default -> throw new IllegalStateException("unknown torch particle of " + self);
        };
    }

    private static <T> net.minecraft.resources.ResourceKey<T> key(String registry, String id) {
        net.minecraft.resources.ResourceKey<net.minecraft.core.Registry<T>> r =
                net.minecraft.resources.ResourceKey.createRegistryKey(net.minecraft.resources.ResourceLocation.withDefaultNamespace(registry));
        return net.minecraft.resources.ResourceKey.create(r, net.minecraft.resources.ResourceLocation.parse(id));
    }

    /** 균류·거대 버섯의 지형지물 열쇠(정의 인자 feature, worldgen/configured_feature 레지스트리). */
    public static net.minecraft.resources.ResourceKey<?> feature(Block self) { return key("worldgen/configured_feature", param(self, "feature")); }

    /** 줄기·붙은 줄기의 열매·붙은 줄기·줄기(block 레지스트리)·씨앗(item 레지스트리) 열쇠. */
    public static net.minecraft.resources.ResourceKey<?> fruit(Block self) { return key("block", param(self, "fruit")); }

    public static net.minecraft.resources.ResourceKey<?> attachedStem(Block self) { return key("block", param(self, "attached_stem")); }

    public static net.minecraft.resources.ResourceKey<?> stem(Block self) { return key("block", param(self, "stem")); }

    public static net.minecraft.resources.ResourceKey<?> seed(Block self) { return key("item", param(self, "seed")); }

    /** 레일 isStraight: 바닐라 생성자 상수(RailBlock 만 거짓 — 전동·감지·활성 레일은 참, Paper 바이트코드로 확인). */
    public static boolean railStraight(Block self) { return !self.furnaceKey().toString().equals("minecraft:rail"); }

    /** 불 피해(BaseFireBlock 생성자 상수): 불 1, 영혼 불 2(Paper 바이트코드). */
    public static float fireDamage(Block self) {
        return switch (self.furnaceKey().toString()) {
            case "minecraft:fire" -> 1.0F;
            case "minecraft:soul_fire" -> 2.0F;
            default -> throw new IllegalStateException("unknown fire block: " + self);
        };
    }

    /** GrowingPlantHeadBlock.growPerTickProbability(생성자 상수): 다시마 0.14, 늘어진·뒤틀린·동굴 덩굴 0.1. */
    public static double growPerTickProbability(Block self) {
        return switch (self.furnaceKey().toString()) {
            case "minecraft:kelp" -> 0.14;
            case "minecraft:weeping_vines", "minecraft:twisting_vines", "minecraft:cave_vines" -> 0.1;
            default -> throw new IllegalStateException("unknown growing plant head: " + self);
        };
    }

    /** GrowingPlantBlock.scheduleFluidTicks(생성자 상수): 다시마·다시마 줄기만 참. */
    public static boolean scheduleFluidTicks(Block self) {
        String id = self.furnaceKey().toString();
        return id.equals("minecraft:kelp") || id.equals("minecraft:kelp_plant");
    }

    /** 상자 블록의 블록 엔티티 종류 공급자(바닐라 생성자 람다): 그 블록의 서버 블록 엔티티 종류. */
    public static java.util.function.Supplier<net.minecraft.world.level.block.entity.BlockEntityType<?>> chestEntityType(Block self) {
        String id = NmsBlockStates.bridge().blockEntityType(stateId(self));
        if (id == null) throw new IllegalStateException("chest block without a block entity: " + self);
        net.minecraft.world.level.block.entity.BlockEntityType<?> t =
                net.minecraft.core.registries.BuiltInRegistries.BLOCK_ENTITY_TYPE.getValue(net.minecraft.resources.ResourceLocation.parse(id));
        return () -> t;
    }

    private static volatile it.unimi.dsi.fastutil.objects.Object2IntMap<Block> igniteOdds, burnOdds;

    /**
     * 바닐라 FireBlock.igniteOdds·burnOdds: bootStrap 의 setFlammable 표(서버 fire 표). 읽기 전용 — 플러그인의 setFlammable 은 서버 불에
     * 닿지 않으므로 조용히 따로 적히지 않게 던진다.
     */
    public static it.unimi.dsi.fastutil.objects.Object2IntMap<Block> igniteOdds(Block self) {
        var m = igniteOdds;
        if (m == null) igniteOdds = m = fireOdds(true);
        return m;
    }

    public static it.unimi.dsi.fastutil.objects.Object2IntMap<Block> burnOdds(Block self) {
        var m = burnOdds;
        if (m == null) burnOdds = m = fireOdds(false);
        return m;
    }

    private static it.unimi.dsi.fastutil.objects.Object2IntMap<Block> fireOdds(boolean ignite) {
        it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap<Block> m = new it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap<>();
        var bridge = NmsBlockStates.bridge();
        for (Block b : net.minecraft.core.registries.BuiltInRegistries.BLOCK) {
            int ig = bridge.blockFireOdds(b.defaultBlockState().furnaceStateId(), true), bu = bridge.blockFireOdds(b.defaultBlockState().furnaceStateId(), false);
            if (ig != 0 || bu != 0) m.put(b, ignite ? ig : bu);
        }
        return it.unimi.dsi.fastutil.objects.Object2IntMaps.unmodifiable(m);
    }

    /**
     * 바닐라 ComposterBlock.COMPOSTABLES(아이템 → 단계가 오를 확률, 없으면 -1): 바닐라는 부트스트랩이 채운다. 클래스 초기화는 블록 표를 만드는 도중일 수 있어
     * 서버 퇴비 표에서 처음 쓸 때 짠다. 읽기 전용 — 플러그인이 넣어도 서버 퇴비통에 닿지 않으므로 조용히 따로 적히지 않게 던진다.
     */
    @SuppressWarnings("unchecked")
    public static it.unimi.dsi.fastutil.objects.Object2FloatMap<net.minecraft.world.level.ItemLike> compostables() {
        class Lazy implements java.lang.reflect.InvocationHandler {
            private volatile it.unimi.dsi.fastutil.objects.Object2FloatMap<net.minecraft.world.level.ItemLike> table;

            @Override
            public Object invoke(Object proxy, java.lang.reflect.Method m, Object[] args) throws Throwable {
                var t = table;
                if (t == null) table = t = compostTable();
                try {
                    return m.invoke(t, args);
                } catch (java.lang.reflect.InvocationTargetException e) {
                    throw e.getCause();
                }
            }
        }
        return (it.unimi.dsi.fastutil.objects.Object2FloatMap<net.minecraft.world.level.ItemLike>) java.lang.reflect.Proxy.newProxyInstance(
                NmsBlockFields.class.getClassLoader(), new Class<?>[] {it.unimi.dsi.fastutil.objects.Object2FloatMap.class}, new Lazy());
    }

    private static it.unimi.dsi.fastutil.objects.Object2FloatMap<net.minecraft.world.level.ItemLike> compostTable() {
        var m = new it.unimi.dsi.fastutil.objects.Object2FloatOpenHashMap<net.minecraft.world.level.ItemLike>();
        m.defaultReturnValue(-1F);
        var server = org.domi.furnace.compat.paper.Compat.furnace().gameRegistries();
        for (var item : net.minecraft.core.registries.BuiltInRegistries.ITEM) {
            float chance = server.compostChance(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item).toString());
            if (chance >= 0F) m.put(item, chance);
        }
        return it.unimi.dsi.fastutil.objects.Object2FloatMaps.unmodifiable(m);
    }

    /** 바닐라 Door·TrapDoor·Button·PressurePlate 블록의 type: 정의 인자 block_set_type 이름의 바닐라 블록 묶음 종류. */
    public static net.minecraft.world.level.block.state.properties.BlockSetType blockSetType(Block self) {
        String n = param(self, "block_set_type");
        return net.minecraft.world.level.block.state.properties.BlockSetType.values().filter(t -> t.name().equals(n)).findFirst()
                .orElseThrow(() -> new IllegalStateException("unknown block set type " + n));
    }

    /** 바닐라 FenceGate·Sign 블록의 type: 정의 인자 wood_type 이름의 바닐라 나무 종류. */
    public static net.minecraft.world.level.block.state.properties.WoodType woodType(Block self) {
        String n = param(self, "wood_type");
        return net.minecraft.world.level.block.state.properties.WoodType.values().filter(t -> t.name().equals(n)).findFirst()
                .orElseThrow(() -> new IllegalStateException("unknown wood type " + n));
    }

    /** 바닐라 WeatheringCopper* 블록의 weatherState: 정의 인자 weathering_state. */
    public static net.minecraft.world.level.block.WeatheringCopper.WeatherState weatherState(Block self) {
        String n = param(self, "weathering_state");
        for (var w : net.minecraft.world.level.block.WeatheringCopper.WeatherState.values()) if (w.getSerializedName().equals(n)) return w;
        throw new IllegalStateException("unknown weathering state " + n);
    }

    /**
     * 바닐라 AbstractSkullBlock.type: 정의 인자 kind 이름의 바닐라 머리 종류(SkullBlock.Types). 코덱에 kind 가 없는 블록(위더 해골·플레이어 머리·
     * 피글린 벽 머리)은 하위 클래스 생성자가 상수를 넘긴다(Paper 바이트코드로 확인) — 블록 이름의 머리 종류.
     */
    public static net.minecraft.world.level.block.SkullBlock.Type skullType(Block self) {
        String n = NmsBlockStates.bridge().blockParam(stateId(self), "kind");
        if (n == null) {
            String id = self.furnaceKey().getPath();
            n = id.startsWith("wither_skeleton_") ? "wither_skeleton" : id.startsWith("player_") ? "player" : id.startsWith("piglin_") ? "piglin" : null;
            if (n == null) throw new IllegalStateException("block " + self + " has no skull kind");
        }
        for (var t : net.minecraft.world.level.block.SkullBlock.Types.values()) if (t.getSerializedName().equals(n)) return t;
        throw new IllegalStateException("unknown skull kind " + n);
    }

    private static volatile java.util.Map<String, net.minecraft.world.level.block.SoundType> soundTypes;

    /**
     * 바닐라 BlockBehaviour.soundType(블록 속성의 sound): 서버 블록 소리 표의 크기·높이·다섯 소리와 같은 바닐라 SoundType 상수(껍데기 정적 값).
     * 바닐라 몸통이 {@code == SoundType.WOOD} 처럼 신원으로 견주므로 새 객체가 아니라 상수를 준다.
     */
    public static net.minecraft.world.level.block.SoundType soundType(net.minecraft.world.level.block.state.BlockBehaviour self) {
        String t = NmsBlockStates.bridge().blockSoundType(stateId(self));
        if (t == null) throw new IllegalStateException("block " + self + " has no sound type");
        return soundTypeConstant(t);
    }

    /** 서버 블록 소리 표 한 줄("크기 높이 부서짐 걸음 놓음 침 떨어짐")과 같은 바닐라 SoundType 상수. */
    public static net.minecraft.world.level.block.SoundType soundTypeConstant(String t) {
        var m = soundTypes;
        if (m == null) soundTypes = m = soundTypeConstants();
        var c = m.get(t);
        if (c == null) throw new IllegalStateException("no vanilla sound type " + t);
        return c;
    }

    private static java.util.Map<String, net.minecraft.world.level.block.SoundType> soundTypeConstants() {
        java.util.Map<String, net.minecraft.world.level.block.SoundType> m = new java.util.HashMap<>();
        for (java.lang.reflect.Field f : net.minecraft.world.level.block.SoundType.class.getFields()) {
            if (!java.lang.reflect.Modifier.isStatic(f.getModifiers()) || f.getType() != net.minecraft.world.level.block.SoundType.class) continue;
            try {
                var c = (net.minecraft.world.level.block.SoundType) f.get(null);
                if (c == null) continue;
                // 서버 표와 같은 꼴(float 의 문자열 + 소리 이름). 같은 꼴 상수가 둘이면 앞 선언(바닐라 블록이 쓰는 쪽은 정답기가 확인)
                m.putIfAbsent(c.getVolume() + " " + c.getPitch() + " " + c.getBreakSound().location() + " " + c.getStepSound().location() + " "
                        + c.getPlaceSound().location() + " " + c.getHitSound().location() + " " + c.getFallSound().location(), c);
            } catch (IllegalAccessException e) {
                throw new IllegalStateException(e);
            }
        }
        return java.util.Map.copyOf(m);
    }

    private static String param(Block self, String name) {
        String v = NmsBlockStates.bridge().blockParam(stateId(self), name);
        if (v == null) throw new IllegalStateException("block " + self + " has no definition parameter " + name);
        return v;
    }

    /** 바닐라 FlowerPotBlock.POTTED_BY_CONTENT(생성자가 넣는 내용물 → 화분 표, 빈 화분은 공기): 화분 블록마다 정의 인자 potted. */
    public static java.util.Map<Block, Block> pottedByContent() {
        return new NmsLazyMap<>(() -> {
            java.util.Map<Block, Block> m = new java.util.HashMap<>();
            for (Block b : net.minecraft.core.registries.BuiltInRegistries.BLOCK)
                if (b instanceof net.minecraft.world.level.block.FlowerPotBlock pot) m.put(potted(pot), b);
            return m;
        });
    }

    /** 바닐라 InfestedBlock.BLOCK_BY_HOST_BLOCK(생성자가 넣는 숙주 → 감염 블록 표, 같음 비교). */
    public static java.util.Map<Block, Block> infestedByHost() {
        return new NmsLazyMap<>(() -> {
            java.util.Map<Block, Block> m = new java.util.IdentityHashMap<>();
            for (Block b : net.minecraft.core.registries.BuiltInRegistries.BLOCK)
                if (b instanceof net.minecraft.world.level.block.InfestedBlock) m.put(hostBlock(b), b);
            return m;
        });
    }

    /** 바닐라 DropExperienceBlock.xpRange: 정의 인자 experience(수 하나 = 고정, 묶음 = minecraft:uniform 범위). */
    public static net.minecraft.util.valueproviders.IntProvider xpRange(Block self) {
        if (self instanceof net.minecraft.world.level.block.SculkBlock) return net.minecraft.util.valueproviders.ConstantInt.of(1);   // 바닐라 SculkBlock 생성자 상수(정의 인자 없음)
        String type = NmsBlockStates.bridge().blockParam(stateId(self), "experience/type");
        if (type == null) return net.minecraft.util.valueproviders.ConstantInt.of(Integer.parseInt(param(self, "experience")));
        if (!type.equals("minecraft:uniform")) throw new IllegalStateException("unknown experience provider " + type + " of " + self);
        return net.minecraft.util.valueproviders.UniformInt.of(Integer.parseInt(param(self, "experience/min_inclusive")),
                Integer.parseInt(param(self, "experience/max_inclusive")));
    }

    /** 바닐라 BonemealableFeaturePlacerBlock.feature: 정의 인자 feature. */
    public static net.minecraft.resources.ResourceKey<net.minecraft.world.level.levelgen.feature.ConfiguredFeature<?, ?>> bonemealFeature(Block self) {
        return net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.CONFIGURED_FEATURE,
                net.minecraft.resources.ResourceLocation.parse(param(self, "feature")));
    }

    /** 바닐라 PistonBaseBlock.isSticky: 정의 인자 sticky. */
    public static boolean pistonSticky(Block self) { return Boolean.parseBoolean(param(self, "sticky")); }

    /** 바닐라 SaplingBlock.treeGrower: 정의 인자 tree 의 이름 — 정적 상수(TreeGrower.OAK …)와 같은 객체. */
    public static net.minecraft.world.level.block.grower.TreeGrower treeGrower(Block self) {
        String n = param(self, "tree");
        try {   // 나무 이름과 상수 이름이 같다(oak → OAK) — Paper 처럼 == 로 견줄 수 있는 같은 객체
            return (net.minecraft.world.level.block.grower.TreeGrower) Class.forName("net.minecraft.world.level.block.grower.TreeGrower", true,
                    NmsBlockFields.class.getClassLoader()).getField(n.toUpperCase(java.util.Locale.ROOT)).get(null);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("unknown tree " + n + " of " + self, e);
        }
    }

    /** 바닐라 AbstractCauldronBlock.interactions: 물·가루눈은 정의 인자 interactions, 빈 가마솥·용암은 생성자 상수. */
    public static net.minecraft.core.cauldron.CauldronInteraction.InteractionMap cauldronInteractions(Block self) {
        return switch (self.furnaceKey().toString()) {
            case "minecraft:cauldron" -> NmsCauldrons.constant("EMPTY");
            case "minecraft:lava_cauldron" -> NmsCauldrons.constant("LAVA");
            default -> {
                String n = param(self, "interactions");
                var map = NmsCauldrons.named(n);
                if (map == null) throw new IllegalStateException("unknown cauldron table " + n + " of " + self);
                yield map;
            }
        };
    }

    /** 바닐라 LayeredCauldronBlock.precipitationType: 정의 인자 precipitation(rain·snow). */
    public static net.minecraft.world.level.biome.Biome.Precipitation precipitation(Block self) {
        String n = param(self, "precipitation");
        for (var p : net.minecraft.world.level.biome.Biome.Precipitation.values()) if (p.name().toLowerCase(java.util.Locale.ROOT).equals(n)) return p;
        throw new IllegalStateException("unknown precipitation " + n + " of " + self);
    }

    /** 바닐라 FlowerBlock.suspiciousStewEffects: 정의 인자 suspicious_stew_effects 의 효과·길이(길이 없으면 코덱 기본 160틱), 차례 그대로. */
    public static net.minecraft.world.item.component.SuspiciousStewEffects stewEffects(Block self) {
        var bridge = NmsBlockStates.bridge();
        java.util.List<net.minecraft.world.item.component.SuspiciousStewEffects.Entry> out = new java.util.ArrayList<>();
        String open = bridge.blockParam(stateId(self), "open");
        if (open != null) {
            // 1.21.4 EyeblossomBlock: 정의에 효과가 없고 생성자가 종류(OPEN=실명 11초, CLOSED=멀미 7초)에서 넣는다
            boolean o = Boolean.parseBoolean(open);
            var effect = o ? net.minecraft.world.effect.MobEffects.BLINDNESS : net.minecraft.world.effect.MobEffects.CONFUSION;
            out.add(new net.minecraft.world.item.component.SuspiciousStewEffects.Entry(effect, o ? 220 : 140));
            return new net.minecraft.world.item.component.SuspiciousStewEffects(out);
        }
        for (int i = 0; ; i++) {
            String id = bridge.blockParam(stateId(self), "suspicious_stew_effects/" + i + "/id");
            if (id == null) break;
            String d = bridge.blockParam(stateId(self), "suspicious_stew_effects/" + i + "/duration");
            var effect = net.minecraft.core.registries.BuiltInRegistries.MOB_EFFECT.get(net.minecraft.resources.ResourceLocation.parse(id))
                    .orElseThrow(() -> new IllegalStateException("unknown effect " + id + " of " + self));
            out.add(new net.minecraft.world.item.component.SuspiciousStewEffects.Entry(effect, d == null ? 160 : Integer.parseInt(d)));
        }
        if (out.isEmpty()) throw new IllegalStateException("flower " + self + " has no suspicious stew effects");
        return new net.minecraft.world.item.component.SuspiciousStewEffects(out);
    }

    /** 바닐라 BlockStateBase.isRandomlyTicking 캐시: 블록 동작의 isRandomlyTicking(state) 값(서버 블록 동작 표). */
    public static boolean stateRandomlyTicking(BlockBehaviour.BlockStateBase self) { return self.isRandomlyTicking(); }

    /** 바닐라 CrossCollisionBlock.PROPERTY_BY_DIRECTION: 수평 네 방향 → 같은 이름의 불리언 속성(PipeBlock 표의 수평 부분). */
    public static java.util.Map<net.minecraft.core.Direction, net.minecraft.world.level.block.state.properties.BooleanProperty> horizontalProperties() {
        var map = new java.util.EnumMap<net.minecraft.core.Direction, net.minecraft.world.level.block.state.properties.BooleanProperty>(net.minecraft.core.Direction.class);
        map.put(net.minecraft.core.Direction.NORTH, net.minecraft.world.level.block.state.properties.BlockStateProperties.NORTH);
        map.put(net.minecraft.core.Direction.EAST, net.minecraft.world.level.block.state.properties.BlockStateProperties.EAST);
        map.put(net.minecraft.core.Direction.SOUTH, net.minecraft.world.level.block.state.properties.BlockStateProperties.SOUTH);
        map.put(net.minecraft.core.Direction.WEST, net.minecraft.world.level.block.state.properties.BlockStateProperties.WEST);
        return java.util.Collections.unmodifiableMap(map);
    }
}
