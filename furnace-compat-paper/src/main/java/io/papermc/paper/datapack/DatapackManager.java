// Paper 1.21.1 DatapackManager — Server#getDatapackManager.
package io.papermc.paper.datapack;

import org.checkerframework.checker.nullness.qual.NonNull;

import java.util.Collection;

public interface DatapackManager {





    /** 알려진 모든 팩(바꿀 수 없는 사본). */
    Collection<Datapack> getPacks();

    /** 켜진 팩(적용 순서). */
    Collection<Datapack> getEnabledPacks();
}
