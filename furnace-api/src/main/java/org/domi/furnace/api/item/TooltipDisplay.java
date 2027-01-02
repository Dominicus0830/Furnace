// minecraft:tooltip_display. 아이템 설명에서 숨길 것: 설명 전체(hideTooltip) 또는 컴포넌트마다의 줄(hiddenComponents — "minecraft:enchantments" 꼴). 불변.
package org.domi.furnace.api.item;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

public record TooltipDisplay(boolean hideTooltip, Set<String> hiddenComponents) {

    public static final TooltipDisplay DEFAULT = new TooltipDisplay(false, Set.of());

    public TooltipDisplay {
        LinkedHashSet<String> s = new LinkedHashSet<>();
        for (String c : hiddenComponents) s.add(key(c));
        hiddenComponents = Collections.unmodifiableSet(s);
    }

    private static String key(String c) { return c.indexOf(':') < 0 ? "minecraft:" + c : c; }

    public TooltipDisplay withHideTooltip(boolean hide) { return new TooltipDisplay(hide, hiddenComponents); }

    /** 컴포넌트 하나의 줄을 숨기거나 다시 보인다. */
    public TooltipDisplay withHidden(String component, boolean hidden) {
        LinkedHashSet<String> s = new LinkedHashSet<>(hiddenComponents);
        if (hidden) s.add(key(component)); else s.remove(key(component));
        return new TooltipDisplay(hideTooltip, s);
    }

    /** 그 컴포넌트의 줄이 설명에 나오는가. */
    public boolean shows(String component) { return !hideTooltip && !hiddenComponents.contains(key(component)); }
}
