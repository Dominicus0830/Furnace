// 명령을 실행하는 자리(바닐라 CommandSourceStack 의 보이는 부분): 보낸 쪽, 월드·좌표·시선, 실행 엔티티.
// /execute as·at·positioned·rotated 로 바뀐 값이 그대로 들어온다. 리다이렉트 수정자가 서버가 준 것을 돌려주면 그대로(권한·결과 콜백 포함),
// 직접 만든 것을 돌려주면 원래 출처에 월드·좌표·시선·실행 엔티티만 바꿔 쓴다.
package org.domi.furnace.api.command;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.world.World;

public interface CommandSourceView {

    /** 명령을 처음 보낸 쪽(플레이어·콘솔). execute as 로 실행 엔티티가 바뀌어도 그대로다. */
    CommandSender sender();

    /** 실행 월드. */
    World world();

    double x();

    double y();

    double z();

    /** 시선 요(도). */
    float yaw();

    /** 시선 피치(도). */
    float pitch();

    /** 실행 엔티티(execute as 로 바뀐 것 포함). 콘솔처럼 없으면 null. */
    Entity executor();

    /** 이 자리의 권한 단계(0~4). 직접 만든 자리에서 비어 있으면 {@link #base()} 나 보낸 쪽의 단계를 쓴다. */
    default java.util.OptionalInt permissionLevel() { return java.util.OptionalInt.empty(); }

    /** 서버가 준 자리에서 일부만 바꿔 만든 자리면 그 바탕(권한·결과 콜백을 이어받는다). 없으면 null. */
    default CommandSourceView base() { return null; }
}
