package io.papermc.paper.registry.data;

import io.papermc.paper.registry.data.util.Checks;
import java.util.OptionalInt;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import org.domi.furnace.api.registry.PaintingVariant;
import org.domi.furnace.compat.paper.AdventureBridge;

/** Paper PaperPaintingVariantRegistryEntry·PaperBuilder 자리. */
public class PaperPaintingVariantRegistryEntry implements PaintingVariantRegistryEntry {

    protected OptionalInt width = OptionalInt.empty();
    protected OptionalInt height = OptionalInt.empty();
    protected Component title;
    protected Component author;
    protected Key assetId;

    public PaperPaintingVariantRegistryEntry() {
    }

    public PaperPaintingVariantRegistryEntry(final PaintingVariant v) {
        this.width = OptionalInt.of(v.width());
        this.height = OptionalInt.of(v.height());
        this.title = v.title() == null ? null : AdventureBridge.component(v.title());
        this.author = v.author() == null ? null : AdventureBridge.component(v.author());
        this.assetId = Key.key(v.assetId());
    }

    @Override
    public int width() { return Checks.asConfigured(this.width, "width"); }

    @Override
    public int height() { return Checks.asConfigured(this.height, "height"); }

    @Override
    public Component title() { return this.title; }

    @Override
    public Component author() { return this.author; }

    @Override
    public Key assetId() { return Checks.asConfigured(this.assetId, "assetId"); }

    public static final class PaperBuilder extends PaperPaintingVariantRegistryEntry implements PaintingVariantRegistryEntry.Builder {

        public PaperBuilder() {
        }

        public PaperBuilder(final PaintingVariant v) {
            super(v);
        }

        @Override
        public Builder width(final int width) {
            this.width = OptionalInt.of(Checks.asArgumentRange(width, "width", 1, 16));
            return this;
        }

        @Override
        public Builder height(final int height) {
            this.height = OptionalInt.of(Checks.asArgumentRange(height, "height", 1, 16));
            return this;
        }

        @Override
        public Builder title(final Component title) {
            this.title = title;
            return this;
        }

        @Override
        public Builder author(final Component author) {
            this.author = author;
            return this;
        }

        @Override
        public Builder assetId(final Key assetId) {
            this.assetId = Checks.asArgument(assetId, "assetId");
            return this;
        }

        public PaintingVariant toDefinition() {
            return new PaintingVariant(width(), height(), assetId().asString(),
                    title() == null ? null : AdventureBridge.text(title()), author() == null ? null : AdventureBridge.text(author()));
        }
    }
}
