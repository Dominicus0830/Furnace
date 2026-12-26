package io.papermc.paper.registry.data;

import io.papermc.paper.registry.data.util.Checks;
import java.util.Locale;
import org.bukkit.craftbukkit.damage.CraftDamageEffect;
import org.bukkit.damage.DamageEffect;
import org.bukkit.damage.DamageScaling;
import org.bukkit.damage.DeathMessageType;
import org.domi.furnace.api.registry.DamageTypeDefinition;

/** Paper PaperDamageTypeRegistryEntry·PaperBuilder 자리. */
public class PaperDamageTypeRegistryEntry implements DamageTypeRegistryEntry {

    protected String messageId;
    protected Float exhaustion;
    protected DamageScaling damageScaling;
    protected DamageEffect damageEffect = DamageEffect.HURT;
    protected DeathMessageType deathMessageType = DeathMessageType.DEFAULT;

    public PaperDamageTypeRegistryEntry() {
    }

    public PaperDamageTypeRegistryEntry(final DamageTypeDefinition d) {
        this.messageId = d.messageId();
        this.exhaustion = d.exhaustion();
        this.damageScaling = DamageScaling.valueOf(d.scaling().toUpperCase(Locale.ROOT));
        this.damageEffect = CraftDamageEffect.getById(d.effects());
        this.deathMessageType = DeathMessageType.valueOf(d.deathMessageType().toUpperCase(Locale.ROOT));
    }

    @Override
    public String messageId() { return Checks.asConfigured(this.messageId, "messageId"); }

    @Override
    public float exhaustion() { return Checks.asConfigured(this.exhaustion, "exhaustion"); }

    @Override
    public DamageScaling damageScaling() { return Checks.asConfigured(this.damageScaling, "scaling"); }

    @Override
    public DamageEffect damageEffect() { return this.damageEffect; }

    @Override
    public DeathMessageType deathMessageType() { return this.deathMessageType; }

    public static final class PaperBuilder extends PaperDamageTypeRegistryEntry implements DamageTypeRegistryEntry.Builder {

        public PaperBuilder() {
        }

        public PaperBuilder(final DamageTypeDefinition d) {
            super(d);
        }

        @Override
        public Builder messageId(final String messageId) {
            this.messageId = Checks.asArgument(messageId, "messageId");
            return this;
        }

        @Override
        public Builder exhaustion(final float exhaustion) {
            this.exhaustion = exhaustion;
            return this;
        }

        @Override
        public Builder damageScaling(final DamageScaling scaling) {
            this.damageScaling = Checks.asArgument(scaling, "scaling");
            return this;
        }

        @Override
        public Builder damageEffect(final DamageEffect effect) {
            this.damageEffect = Checks.asArgument(effect, "effect");
            return this;
        }

        @Override
        public Builder deathMessageType(final DeathMessageType deathMessageType) {
            this.deathMessageType = Checks.asArgument(deathMessageType, "deathMessageType");
            return this;
        }

        public DamageTypeDefinition toDefinition() {
            return new DamageTypeDefinition(messageId(), exhaustion(), damageScaling().name().toLowerCase(Locale.ROOT),
                    ((CraftDamageEffect) damageEffect()).getSerializedName(), deathMessageType().name().toLowerCase(Locale.ROOT));
        }
    }
}
