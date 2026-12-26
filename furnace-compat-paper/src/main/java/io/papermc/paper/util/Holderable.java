package io.papermc.paper.util;

import net.minecraft.core.Holder;
import org.bukkit.craftbukkit.util.Handleable;

/** Paper Holderable: 레지스트리 Holder 로 감싼 Craft 값. */
public interface Holderable<M> extends Handleable<M> {

    Holder<M> getHolder();

    @Override
    default M getHandle() { return getHolder().value(); }
}
