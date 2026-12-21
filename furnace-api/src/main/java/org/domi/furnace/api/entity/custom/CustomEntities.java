// 사용자 엔티티 종류 등록(Furnace.server().customEntities()). 플러그인이 꺼지면 그 플러그인 몫은 저절로 지워진다.
package org.domi.furnace.api.entity.custom;

import java.util.Collection;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;
import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.plugin.FurnacePlugin;
import org.domi.furnace.api.world.Location;

/**
 * 새 엔티티 종류를 코드로 정의한다. 사용자 엔티티는 서버 안에서도 클라이언트에게도 <b>바닐라 바탕 종류</b>(예: {@code minecraft:zombie})로 살고,
 * 플러그인이 준 {@link CustomEntityBehavior} 가 그 위에서 틱·피해·저장을 바꾼다. 바탕 종류의 바닐라 동작(물리·AI·소리·드롭)은 동작이 기본 몸통을
 * 부르는 한 그대로다. 종류 키와 동작 데이터는 엔티티 영속 데이터({@code BukkitValues} 의 {@code furnace:custom_type}·{@code furnace:custom_data})에
 * 저장되므로 재시작·청크 내림·차원 이동 뒤에도 같은 동작이 다시 붙는다. 등록한 플러그인이 없으면 엔티티는 바닐라 바탕 종류로 남고 키·데이터는 그대로 보관된다.
 * 등록·조회는 아무 스레드. 키는 {@code <플러그인 namespace>:<name>}.
 */
public interface CustomEntities {

    /**
     * 종류를 등록한다. base 는 소환할 수 있는 바닐라 종류 id(이름공간 없으면 minecraft), behavior 는 엔티티 하나마다 새 동작 객체를 만든다.
     * 이미 불러온 엔티티 중 이 키를 가진 것(플러그인이 늦게 켜졌거나 다시 읽힌 경우)에도 곧바로 동작을 단다(각 region 스레드에서, 저장된 데이터로 attach).
     * 같은 키가 이미 있거나 base 가 소환할 수 없는 종류(플레이어·낚시찌·모르는 id)면 IllegalArgumentException.
     */
    CustomEntityType register(FurnacePlugin plugin, String name, String base, Supplier<? extends CustomEntityBehavior> behavior);

    /** 등록을 지웠으면 true. 이미 붙은 엔티티의 동작은 떼어지고(바닐라 바탕 종류로 돌아감) 키·데이터는 남는다. */
    boolean unregister(FurnacePlugin plugin, String name);

    /** 키({@code ns:name})로 찾는다. */
    Optional<CustomEntityType> type(String key);

    /** 지금 등록된 종류 전부(복사본). */
    Collection<CustomEntityType> types();

    /**
     * type 엔티티를 at 에 만든다. {@link org.domi.furnace.api.world.World#spawnEntity} 와 같은 길(바탕 종류를 /summon 처럼 만들고 몹은 finalizeSpawn)로 만든 뒤
     * 동작을 달고 {@link CustomEntityBehavior#attach}·{@link CustomEntityBehavior#spawn} 을 부르고, 그다음 EntitySpawnEvent 를 거친다. 취소되면 null 로 완료.
     * 청크가 로드돼 있지 않으면 IllegalStateException 으로 완료된다.
     */
    CompletableFuture<Entity> spawn(CustomEntityType type, Location at);

    /** {@link #spawn} 의 동기판. at 칸을 가진 region 스레드에서만(아니면 ThreadOwnershipException). */
    Entity spawnNow(CustomEntityType type, Location at);

    /** 그 엔티티에 붙은 사용자 동작. 엔티티를 가진 region 스레드에서만(아니면 ThreadOwnershipException). 사용자 엔티티가 아니거나 종류가 등록 안 됐으면 빈 값. */
    Optional<CustomEntity> ofNow(Entity entity);
}
