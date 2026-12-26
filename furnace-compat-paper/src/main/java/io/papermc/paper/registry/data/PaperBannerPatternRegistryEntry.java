package io.papermc.paper.registry.data;

import io.papermc.paper.registry.data.util.Checks;
import net.kyori.adventure.key.Key;
import org.domi.furnace.api.registry.BannerPatternDefinition;

/** Paper PaperBannerPatternRegistryEntry·PaperBuilder 자리. */
public class PaperBannerPatternRegistryEntry implements BannerPatternRegistryEntry {

    protected Key assetId;
    protected String translationKey;

    public PaperBannerPatternRegistryEntry() {
    }

    public PaperBannerPatternRegistryEntry(final BannerPatternDefinition d) {
        this.assetId = Key.key(d.assetId());
        this.translationKey = d.translationKey();
    }

    @Override
    public Key assetId() { return Checks.asConfigured(this.assetId, "assetId"); }

    @Override
    public String translationKey() { return Checks.asConfigured(this.translationKey, "translationKey"); }

    public static final class PaperBuilder extends PaperBannerPatternRegistryEntry implements BannerPatternRegistryEntry.Builder {

        public PaperBuilder() {
        }

        public PaperBuilder(final BannerPatternDefinition d) {
            super(d);
        }

        @Override
        public Builder assetId(final Key assetId) {
            this.assetId = Checks.asArgument(assetId, "assetId");
            return this;
        }

        @Override
        public Builder translationKey(final String translationKey) {
            this.translationKey = Checks.asArgument(translationKey, "translationKey");
            return this;
        }

        public BannerPatternDefinition toDefinition() { return new BannerPatternDefinition(assetId().asString(), translationKey()); }
    }
}
