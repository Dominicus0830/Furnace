package io.papermc.paper.registry.data;

import io.papermc.paper.registry.data.util.Checks;
import java.util.OptionalInt;

/** Paper PaperGameEventRegistryEntry·PaperBuilder 자리. */
public class PaperGameEventRegistryEntry implements GameEventRegistryEntry {

    protected OptionalInt range = OptionalInt.empty();

    public PaperGameEventRegistryEntry() {
    }

    public PaperGameEventRegistryEntry(final int range) {
        this.range = OptionalInt.of(range);
    }

    @Override
    public int range() { return Checks.asConfigured(this.range, "range"); }

    public static final class PaperBuilder extends PaperGameEventRegistryEntry implements GameEventRegistryEntry.Builder {

        public PaperBuilder() {
        }

        public PaperBuilder(final int range) {
            super(range);
        }

        @Override
        public Builder range(final int range) {
            this.range = OptionalInt.of(Checks.asArgumentMin(range, "range", 0));
            return this;
        }
    }
}
