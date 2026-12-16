package org.bukkit.inventory.meta.components;

import java.util.Collection;
import java.util.List;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.configuration.serialization.ConfigurationSerializable;

public interface ToolComponent extends ConfigurationSerializable {

    float getDefaultMiningSpeed();

    void setDefaultMiningSpeed(float speed);

    int getDamagePerBlock();

    void setDamagePerBlock(int damage);

    List<ToolRule> getRules();

    void setRules(List<ToolRule> rules);

    ToolRule addRule(Material block, Float speed, Boolean correctForDrops);

    ToolRule addRule(Collection<Material> blocks, Float speed, Boolean correctForDrops);

    ToolRule addRule(Tag<Material> tag, Float speed, Boolean correctForDrops);

    boolean removeRule(ToolRule rule);

    public interface ToolRule extends ConfigurationSerializable {

        Collection<Material> getBlocks();

        void setBlocks(Material block);

        void setBlocks(Collection<Material> blocks);

        void setBlocks(Tag<Material> tag);

        Float getSpeed();

        void setSpeed(Float speed);

        Boolean isCorrectForDrops();

        void setCorrectForDrops(Boolean correct);
    }
}
