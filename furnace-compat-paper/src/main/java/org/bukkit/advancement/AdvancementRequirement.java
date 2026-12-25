package org.bukkit.advancement;

import java.util.List;

/** Paper 1.21.3 AdvancementRequirement — 이 가운데 하나를 채우면 되는 기준 묶음. */
public interface AdvancementRequirement {

    List<String> getRequiredCriteria();

    /** 기준이 하나뿐이라 그것을 꼭 채워야 하는가. */
    boolean isStrict();
}
