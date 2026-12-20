package org.bukkit.block;

import java.util.List;
import org.bukkit.entity.Entity;

/** Paper 1.21.1 EntityBlockStorage: 엔티티(벌)를 담아 두는 블록 상태. */
public interface EntityBlockStorage<T extends Entity> extends TileState {

    /** 담을 수 있는 한도만큼 찼는가. */
    boolean isFull();

    /** 담긴 엔티티 수. */
    int getEntityCount();

    /** 한도(기본 3). */
    int getMaxEntities();

    /** 한도를 바꾼다(0 이하면 IllegalArgumentException). */
    void setMaxEntities(int max);

    /** 담긴 엔티티를 모두 내보낸다(놓인 상태에서만 나온다). 나온 엔티티. */
    List<T> releaseEntities();

    /** 엔티티를 담는다(이 상태의 사본에만 담기고 update 때 실린다). */
    void addEntity(T entity);

    /** 담긴 엔티티를 모두 비운다. */
    void clearEntities();
}
