// 사용자 블록 종류 등록(Furnace.server().customBlocks()). 플러그인이 꺼지면 그 플러그인 몫은 저절로 지워진다.
package org.domi.furnace.api.world.custom;

import java.util.Collection;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.nbt.NbtCompound;
import org.domi.furnace.api.plugin.FurnacePlugin;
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

    /** 등록을 지웠으면 true. 놓인 블록은 바탕 상태의 바닐라 블록으로 돌아가고 표시는 남는다. */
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

    /** pos 의 사용자 블록. 등록되지 않은 키의 표시면 빈 값({@link #keyAtNow} 로 키는 읽을 수 있다). 칸을 가진 region 스레드에서만. */
    Optional<CustomBlock> atNow(World world, BlockPos pos);

    /** pos 칸에 남은 사용자 블록 표시의 키(등록 여부와 무관), 없으면 빈 값. 칸을 가진 region 스레드에서만. */
    Optional<String> keyAtNow(World world, BlockPos pos);
}
