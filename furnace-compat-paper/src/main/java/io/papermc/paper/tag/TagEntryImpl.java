package io.papermc.paper.tag;

import net.kyori.adventure.key.Key;

record TagEntryImpl<T>(Key key, boolean isTag, boolean isRequired) implements TagEntry<T> {
}
