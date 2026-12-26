package net.minecraft.world.level.block.state;

import java.util.Map;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.properties.Property;

/**
 * 블록 상태 하나(Mojang 이름 shim, N0). 상태 번호마다 객체가 하나라 바닐라처럼 {@code ==} 로 비교된다
 * ({@code Block.stateById}·{@code setValue}·{@code defaultBlockState} 모두 같은 표에서 꺼낸다).
 */
class BlockState {

    /**
     * 바닐라: {@code {Name: "minecraft:…", Properties: {…}}} 꼴 코덱({@link org.domi.furnace.compat.nms.NmsCodecs#blockState}). 서버 제공 라이브러리 묶음
     * datafixerupper 가 이 클래스가 처음 쓰일 때 보이지 않으면 null 이다(그 묶음을 쓰는 플러그인이 없는 서버 — 부를 플러그인도 없다).
     * 한 번만 정해도 되는 까닭: 호환 jar 가 서명에 DFU 를 쓰므로 DFU 는 호환 핵심 묶음이고, 서버는 첫 플러그인을 올리기 전에 호환 jar 와 핵심 묶음을
     * 함께 공유 로더에 붙인다({@code PluginBootstrapper.compatCore}) — 이 클래스가 처음 쓰일 수 있는 때보다 앞이다. 그때 못 붙였으면(Mojang 라이브러리 꺼짐·
     * 받기 실패) 그 뒤로도 붙이지 않는다. {@code StateHolder.propertiesCodec} 도 같은 순서에 기댄다.
     */
    public static final com.mojang.serialization.Codec<BlockState> CODEC = createCodec();

    private static com.mojang.serialization.Codec<BlockState> createCodec() {
        if (!org.domi.furnace.compat.nms.NmsDfu.visible()) return null;
        try {
            return org.domi.furnace.compat.nms.NmsCodecs.blockState();
        } catch (LinkageError e) {
            org.domi.furnace.compat.nms.NmsDfu.markBroken(e);
            return null;
        }
    }

    /** Paper: getBukkitMaterial 이 처음 부를 때 채우는 Material 캐시(진짜 필드 — Paper 몸통이 그대로 읽고 쓴다). */
    org.bukkit.Material cachedMaterial;

    /** 호환 모듈 전용 — 블록 shim 이 상태 표를 만들 때만 쓴다. */
    public BlockState(Block owner, Map<Property<?>, Comparable<?>> values, int furnaceStateId) { super(owner, values, furnaceStateId); }

    /**
     * Paper 생성자. 플러그인이 새로 만든 상태는 같은 속성값의 서버 상태 번호를 가져 읽기(속성·블록 성질)가 그대로 된다.
     * 객체는 Paper 처럼 표준 상태와 {@code ==} 가 아니고 블록 표에도 들어가지 않는다.
     */
    public BlockState(Block owner, it.unimi.dsi.fastutil.objects.Reference2ObjectArrayMap<Property<?>, Comparable<?>> values,
            com.mojang.serialization.MapCodec<BlockState> propertiesCodec) { super(owner, values, propertiesCodec); }

    @Override
    protected BlockState asState() { return this; }

    /** 바닐라 getCloneItemStack(level, pos, includeData): 블록이 정한 가운데 클릭 아이템. */
    public net.minecraft.world.item.ItemStack getCloneItemStack(net.minecraft.world.level.LevelReader level, net.minecraft.core.BlockPos pos, boolean includeData) {
        return getBlock().furnaceCloneItemStack(level, pos, this, includeData);
    }

}
