package org.bukkit.util;

import java.util.Collection;

/** 블록 모양(상자 모음). */
public interface VoxelShape {

    /** 모양을 이루는 상자들(블록 원점 기준). */
    Collection<BoundingBox> getBoundingBoxes();

    /** 상자 중 하나라도 other 와 겹치는가. */
    boolean overlaps(BoundingBox other);
}
