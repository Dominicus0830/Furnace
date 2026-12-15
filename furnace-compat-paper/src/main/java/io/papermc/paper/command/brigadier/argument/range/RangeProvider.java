package io.papermc.paper.command.brigadier.argument.range;

import com.google.common.collect.Range;

/** Paper API: 범위 인자의 값. */
public sealed interface RangeProvider<T extends Comparable<?>> permits DoubleRangeProvider, IntegerRangeProvider {

    Range<T> range();
}
