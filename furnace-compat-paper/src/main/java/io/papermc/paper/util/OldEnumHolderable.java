package io.papermc.paper.util;

import org.bukkit.Keyed;
import org.bukkit.util.OldEnum;

/** Paper OldEnumHolderable: 열거형이었던 레지스트리 값의 Craft 상위 클래스. 이름·순번은 하위 클래스가 갖는다. */
public abstract class OldEnumHolderable<A extends OldEnum<A>, M> implements Holderable<M>, OldEnum<A>, Keyed {

    @Override
    public int compareTo(A other) { return Integer.compare(ordinal(), other.ordinal()); }
}
