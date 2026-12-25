// Paper 1.21.3 API 와 같다.
package io.papermc.paper.block;

import io.papermc.paper.registry.set.RegistryKeySet;
import org.bukkit.block.BlockType;

public interface BlockPredicate {
    static Builder predicate() {
        class BuilderImpl implements Builder {
            private RegistryKeySet<BlockType> blocks;

            @Override
            public Builder blocks(RegistryKeySet<BlockType> blocks) {
                this.blocks = blocks;
                return this;
            }

            @Override
            public BlockPredicate build() {
                record BlockPredicateImpl(RegistryKeySet<BlockType> blocks) implements BlockPredicate {}
                return new BlockPredicateImpl(this.blocks);
            }
        }
        return new BuilderImpl();
    }

    RegistryKeySet<BlockType> blocks();

    interface Builder {
        Builder blocks(RegistryKeySet<BlockType> blocks);

        BlockPredicate build();
    }
}
