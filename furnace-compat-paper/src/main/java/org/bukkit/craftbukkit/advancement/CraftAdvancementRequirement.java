package org.bukkit.craftbukkit.advancement;

import java.util.Collections;
import java.util.List;
import org.bukkit.advancement.AdvancementRequirement;

public class CraftAdvancementRequirement implements AdvancementRequirement {

    private final List<String> requirements;

    public CraftAdvancementRequirement(List<String> requirements) { this.requirements = requirements; }

    @Override
    public List<String> getRequiredCriteria() { return Collections.unmodifiableList(requirements); }

    @Override
    public boolean isStrict() { return requirements.size() == 1; }
}
