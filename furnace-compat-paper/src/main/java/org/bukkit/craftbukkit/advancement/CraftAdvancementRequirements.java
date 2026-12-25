package org.bukkit.craftbukkit.advancement;

import java.util.List;
import org.bukkit.advancement.AdvancementRequirement;
import org.bukkit.advancement.AdvancementRequirements;

public class CraftAdvancementRequirements implements AdvancementRequirements {

    private final List<List<String>> requirements;

    public CraftAdvancementRequirements(List<List<String>> requirements) { this.requirements = requirements; }

    @Override
    public List<AdvancementRequirement> getRequirements() {
        return requirements.stream().<AdvancementRequirement>map(CraftAdvancementRequirement::new).toList();
    }
}
