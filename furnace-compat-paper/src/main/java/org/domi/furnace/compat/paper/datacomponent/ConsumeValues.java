// io.papermc.paper.datacomponent.item.consumable.ConsumeEffect 의 값 객체.
package org.domi.furnace.compat.paper.datacomponent;

import io.papermc.paper.datacomponent.item.consumable.ConsumeEffect;
import io.papermc.paper.registry.set.RegistryKeySet;
import java.util.List;
import net.kyori.adventure.key.Key;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

final class ConsumeValues {

    private ConsumeValues() {}

    record Apply(List<PotionEffect> effects, float probability) implements ConsumeEffect.ApplyStatusEffects {
        Apply {
            effects = List.copyOf(effects);
            Checks.check(probability >= 0 && probability <= 1, "probability must be between 0-1, was %s", probability);
        }
    }

    record Remove(RegistryKeySet<PotionEffectType> removeEffects) implements ConsumeEffect.RemoveStatusEffects {}

    record ClearAll() implements ConsumeEffect.ClearAllStatusEffects {}

    record Teleport(float diameter) implements ConsumeEffect.TeleportRandomly {
        Teleport {
            Checks.check(diameter > 0, "diameter must be positive, was %s", diameter);
        }
    }

    record Play(Key sound) implements ConsumeEffect.PlaySound {}
}
