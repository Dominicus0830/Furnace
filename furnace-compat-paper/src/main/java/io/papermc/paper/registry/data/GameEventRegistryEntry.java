package io.papermc.paper.registry.data;

import io.papermc.paper.registry.RegistryBuilder;
import org.bukkit.GameEvent;
import org.jetbrains.annotations.ApiStatus;

/** Paper API: 게임 이벤트 레지스트리 항목의 데이터. */
@ApiStatus.Experimental
@ApiStatus.NonExtendable
public interface GameEventRegistryEntry {

    /** 알림 반경(블록). */
    int range();

    /** 게임 이벤트 항목 빌더. range 를 설정하지 않고 읽거나 만들면 IllegalStateException("range has not been configured"). */
    @ApiStatus.Experimental
    @ApiStatus.NonExtendable
    interface Builder extends GameEventRegistryEntry, RegistryBuilder<GameEvent> {

        Builder range(int range);
    }
}
