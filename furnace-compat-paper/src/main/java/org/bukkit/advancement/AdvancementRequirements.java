package org.bukkit.advancement;

import java.util.List;

/** Paper 1.21.3 AdvancementRequirements — 과제를 마치려면 모든 묶음을 채워야 한다. */
public interface AdvancementRequirements {

    List<AdvancementRequirement> getRequirements();
}
