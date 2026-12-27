package net.minecraft.world.entity.ai.village.poi;

import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import org.domi.furnace.compat.nms.NmsPoiTypes;

/** 바닐라 관심 지점 종류 열쇠와 상태별 종류 찾기(NMS shim 5d). 상태 대응은 서버의 바닐라 표다. */
class PoiTypes {

    public static final ResourceKey<PoiType> ARMORER = createKey("armorer");
    public static final ResourceKey<PoiType> BUTCHER = createKey("butcher");
    public static final ResourceKey<PoiType> CARTOGRAPHER = createKey("cartographer");
    public static final ResourceKey<PoiType> CLERIC = createKey("cleric");
    public static final ResourceKey<PoiType> FARMER = createKey("farmer");
    public static final ResourceKey<PoiType> FISHERMAN = createKey("fisherman");
    public static final ResourceKey<PoiType> FLETCHER = createKey("fletcher");
    public static final ResourceKey<PoiType> LEATHERWORKER = createKey("leatherworker");
    public static final ResourceKey<PoiType> LIBRARIAN = createKey("librarian");
    public static final ResourceKey<PoiType> MASON = createKey("mason");
    public static final ResourceKey<PoiType> SHEPHERD = createKey("shepherd");
    public static final ResourceKey<PoiType> TOOLSMITH = createKey("toolsmith");
    public static final ResourceKey<PoiType> WEAPONSMITH = createKey("weaponsmith");
    public static final ResourceKey<PoiType> HOME = createKey("home");
    public static final ResourceKey<PoiType> MEETING = createKey("meeting");
    public static final ResourceKey<PoiType> BEEHIVE = createKey("beehive");
    public static final ResourceKey<PoiType> BEE_NEST = createKey("bee_nest");
    public static final ResourceKey<PoiType> NETHER_PORTAL = createKey("nether_portal");
    public static final ResourceKey<PoiType> LODESTONE = createKey("lodestone");
    public static final ResourceKey<PoiType> LIGHTNING_ROD = createKey("lightning_rod");

    private static ResourceKey<PoiType> createKey(String id) {
        return ResourceKey.create(Registries.POINT_OF_INTEREST_TYPE, new ResourceLocation(id));
    }

    /**
     * 바닐라: 관심 지점 종류를 레지스트리에 채운다. 서버가 켜질 때 한 번만 되는 일이라 플러그인이 부르면 Paper 에서도 늘 첫 종류에서
     * {@link IllegalStateException} 이다 — 서버 레지스트리는 잠겨 있고, 플러그인이 만든 레지스트리여도 그 상태가 이미 다른 등록에 들어 있다.
     */
    public static PoiType bootstrap(net.minecraft.core.Registry<PoiType> registry) {
        return register(registry, ARMORER, com.google.common.collect.ImmutableSet.copyOf(net.minecraft.world.level.block.Blocks.BLAST_FURNACE.getStateDefinition().getPossibleStates()), 1, 1);
    }

    private static PoiType register(net.minecraft.core.Registry<PoiType> registry, ResourceKey<PoiType> key, java.util.Set<BlockState> states, int ticketCount, int searchDistance) {
        PoiType type = new PoiType(states, ticketCount, searchDistance);
        net.minecraft.core.Registry.register(registry, key, type);
        registerBlockStates(registry.getHolderOrThrow(key), states);
        return type;
    }

    /** 바닐라: 상태 → 종류 표에 넣는다. 서버의 표는 켜진 뒤 바뀌지 않으므로 이미 든 상태면 바닐라와 같은 예외, 아니면 넣을 수 없다고 알린다. */
    private static void registerBlockStates(Holder<PoiType> type, java.util.Set<BlockState> states) {
        for (BlockState state : states) {
            if (hasPoi(state)) throw new IllegalStateException(String.format(java.util.Locale.ROOT, "%s is defined in more than one PoI type", state));
            throw new org.domi.furnace.compat.nms.UnsupportedNmsCall("PoiTypes#registerBlockStates", "the server's block state to point of interest table is fixed once the server has started");
        }
    }

    /** 바닐라: 그 상태의 관심 지점 종류(레지스트리 손잡이 — 같은 종류면 같은 객체), 없으면 빈 값. */
    public static Optional<Holder<PoiType>> forState(BlockState state) {
        return Optional.ofNullable(NmsPoiTypes.forState(state));
    }

    /** 바닐라: 그 상태가 어느 관심 지점 종류에 드는가. */
    public static boolean hasPoi(BlockState state) {
        return NmsPoiTypes.forState(state) != null;
    }
}
