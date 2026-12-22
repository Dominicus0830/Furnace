// 사용자 블록 종류 등록(Furnace.server().customBlocks()). 플러그인이 꺼지면 그 플러그인 몫은 저절로 지워진다.
package org.domi.furnace.api.world.custom;

import java.util.Collection;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.nbt.NbtCompound;
import org.domi.furnace.api.plugin.FurnacePlugin;
import org.domi.furnace.api.world.BlockData;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.api.world.World;

/**
 * 새 블록 종류를 코드로 정의한다. 사용자 블록은 청크에 <b>바닐라 바탕 상태</b>({@link CustomBlockSpec#carrier()}, 예:
 * {@code minecraft:note_block[instrument=banjo,note=3,powered=false]})로 저장되고 클라이언트는 그 상태나 명세의 appearance 를 본다(겉모양은 자원 팩 몫).
 * 그 칸이 사용자 블록이라는 표시(종류 키 + 데이터)는 청크 영속 데이터({@code ChunkBukkitValues} 의 {@code furnace:custom_blocks})에 따로 남아,
 * Furnace 없이 월드를 열어도 바탕 상태 블록으로 멀쩡히 보인다.
 * <p>표시가 있는 칸은 바탕 상태의 바닐라 동작(음표 블록의 음 바꾸기·악기 바꾸기 등) 대신 {@link CustomBlockBehavior} 가 반응하고,
 * 캐기 속도·맞는 도구는 {@link CustomBlockSpec#breakAs()}, 드롭은 동작·명세가 정한다. 충돌·빛·레드스톤 전도·폭발 저항처럼 상태만으로 정해지는 것은
 * 바탕 상태 그대로다. 피스톤은 사용자 블록을 밀지 못한다.
 * <p>등록한 플러그인이 없으면(꺼짐·삭제) 그 칸은 바탕 상태의 바닐라 블록으로 동작하고 표시는 보관된다 — 다시 등록하면 그대로 되살아난다.
 * 단 바닐라 동작으로 칸의 상태가 바뀌면(음표 블록을 눌러 음이 바뀌는 등) 그때 표시는 지워진다. 칸의 상태가 어떤 길로든 바뀌면 표시도 같이 지워진다.
 * <p>칸마다 아이템을 담거나({@link CustomBlockSpec#inventory}) 매 틱 도는({@link CustomBlockSpec#ticking}) 종류는 바닐라 블록 엔티티와 같은 길을 탄다.
 * 등록이 빠진 동안 아이템 칸은 표시와 함께 잠들어 있고, 그 칸 상태가 바뀌어 표시가 지워지면 내용물을 쏟는다.
 * <p>등록이 하나도 없으면 서버는 바닐라 길만 탄다. 등록·조회는 아무 스레드. 키는 {@code <플러그인 namespace>:<name>}.
 */
public interface CustomBlocks {

    /** 청크 영속 데이터에서 사용자 블록 표시를 두는 키. */
    String CHUNK_DATA_KEY = "furnace:custom_blocks";

    /**
     * 종류를 등록한다. behavior 는 종류마다 하나(바닐라 Block 처럼 칸마다 만들지 않는다 — 칸마다 다른 값은 {@link CustomBlock#data()}).
     * 같은 키가 이미 있거나 바탕 상태가 쓸 수 없는 것(공기·유체·물에 잠긴 상태·블록 엔티티를 가진 블록·모르는 블록)이면 IllegalArgumentException.
     */
    CustomBlockType register(FurnacePlugin plugin, String name, CustomBlockSpec spec, CustomBlockBehavior behavior);

    /** 등록을 지웠으면 true. 놓인 블록은 바탕 상태의 바닐라 블록으로 돌아가고 표시(데이터·아이템 칸 포함)는 남는다. */
    boolean unregister(FurnacePlugin plugin, String name);

    /** 키({@code ns:name})로 찾는다. */
    Optional<CustomBlockType> type(String key);

    /** 지금 등록된 종류 전부(복사본). */
    Collection<CustomBlockType> types();

    /**
     * type 블록을 pos 에 놓는다(바닐라 setBlock 플래그 3 — 이웃 갱신·클라이언트 알림). 칸을 가진 region 스레드에서 돌고, 놓았으면 true 로 끝난다.
     * 이미 그 바탕 상태면 상태는 그대로 두고 표시만 단다. data 는 처음 데이터(null 이면 빈 것). 놓은 뒤 {@link CustomBlockBehavior#placed} 를 placer 와 함께 부른다.
     * 이벤트는 부르지 않는다(보호 검사는 부르는 플러그인 몫). 청크가 로드돼 있지 않거나 높이 밖이면 false.
     */
    CompletableFuture<Boolean> place(World world, BlockPos pos, CustomBlockType type, NbtCompound data, Player placer);

    /** {@link #place} 의 동기판. pos 칸을 가진 region 스레드에서만(아니면 ThreadOwnershipException). */
    boolean placeNow(World world, BlockPos pos, CustomBlockType type, NbtCompound data, Player placer);

    /**
     * <b>그냥 놓인 바닐라 블록</b>을 클라이언트에 다른 상태로 보인다(열쇠 상태 → 보일 상태). 자원 팩이 음표 블록 상태 하나를 사용자 블록 모양으로 쓰면,
     * 진짜 음표 블록이 우연히 그 상태가 됐을 때도 사용자 블록처럼 보인다 — 그 상태를 다른 음표 블록 상태로 보이게 해 겹치지 않게 한다.
     * <pre>{@code customBlocks().showVanillaAs(plugin, Map.of(
     *     BlockData.parse("minecraft:note_block[instrument=banjo,note=3]"), BlockData.of("minecraft:note_block")));}</pre>
     * 서버 안(소리·조율·레드스톤·저장·플러그인이 읽는 상태)은 진짜 상태 그대로다. 등록된 사용자 블록 칸에는 적용하지 않는다(그 칸은 명세의 appearance).
     * 이어서 바꾸지 않는다(A→B, B→C 여도 A 는 B 로 보인다). 여러 개는 한 번에 넘기는 편이 싸다 — 부를 때마다 불러온 청크를 훑어 다시 보낸다.
     * <p>두 상태는 {@link CustomBlockSpec#appearance} 와 같은 조건(충돌·빛·미끄러짐·오르기·못 캐는지)을 지켜야 하고 블록 엔티티·유체·공기는 안 된다. 어긋나거나
     * 다른 플러그인이 이미 바꾼 상태면 IllegalArgumentException(하나라도 틀리면 아무것도 바꾸지 않는다). 같은 플러그인이 다시 정하면 덮어쓴다.
     * 플러그인이 꺼지면 저절로 지워진다. 아무 스레드.
     */
    void showVanillaAs(FurnacePlugin plugin, java.util.Map<BlockData, BlockData> looks);

    /** {@link #showVanillaAs} 로 정한 plugin 의 것을 모두 지운다. */
    void clearVanillaLooks(FurnacePlugin plugin);

    /** 그냥 놓인 state 가 클라이언트에 보이는 상태(바꾸지 않았으면 state 그대로, 적지 않은 속성은 기본값으로 채운 것). */
    BlockData vanillaLook(BlockData state);

    /** pos 의 사용자 블록. 등록되지 않은 키의 표시면 빈 값({@link #keyAtNow} 로 키는 읽을 수 있다). 칸을 가진 region 스레드에서만. */
    Optional<CustomBlock> atNow(World world, BlockPos pos);

    /** pos 칸에 남은 사용자 블록 표시의 키(등록 여부와 무관), 없으면 빈 값. 칸을 가진 region 스레드에서만. */
    Optional<String> keyAtNow(World world, BlockPos pos);
}
