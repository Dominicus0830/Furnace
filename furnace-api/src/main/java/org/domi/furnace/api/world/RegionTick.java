// region 틱 하나의 보기 — RegionTickStartEvent·RegionTickEndEvent 가 준다(Furnace 전용, Paper·Folia 에는 없다).
// 그 region 을 틱하는 스레드에서, 처리기 안에서만 쓴다. 처리기가 끝난 뒤나 다른 스레드에서 부르면 IllegalStateException.
// 처리기 안에서는 이 region 이 가진 청크의 블록·엔티티를 곧바로 만질 수 있다(entity.stateNow(), 블록 쓰기 — region 작업과 같은 규칙).
// region 은 합쳐지거나 나뉘어 번호·구역이 바뀐다. 틱 사이에 regionId 를 기억해 두고 기대지 않는다.
package org.domi.furnace.api.world;

import java.util.List;
import org.domi.furnace.api.entity.Player;

public interface RegionTick {

    /** 차원 키(minecraft:overworld). */
    String world();

    /** region 번호(같은 차원 안에서 유일. 합쳐지거나 나뉘면 바뀐다). */
    int regionId();

    /** 그 차원의 게임 시간(/time query gametime). /tick freeze 중에는 멈춰 있다. */
    long gameTime();

    /**
     * 이번 틱에 월드가 진행하는가. /tick freeze 중이면 false 다(/tick step·sprint 로 진행하는 틱은 true).
     * false 여도 플레이어 처리·변경 방송은 돈다.
     */
    boolean worldTicking();

    /** 그 청크가 이 region 구역인가(불러와지지 않은 청크도 구역이면 true). */
    boolean owns(int chunkX, int chunkZ);

    /** 이 region 이 가진 불러온 청크 수. */
    int chunkCount();

    /** 이 region 의 플레이어(지금 값 사본). */
    List<Player> players();

    /** 관측 사본({@link World#regions()} 와 같은 값). region 목록 잠금을 잠깐 잡으므로 틱마다 부르지 않는다. */
    RegionInfo info();
}
