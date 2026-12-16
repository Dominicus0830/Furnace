// 거래 창(minecraft:merchant)의 상대 상인과 지금 거래 상태. entity 와 custom 중 하나만 있다.
// selectedIndex 는 마지막으로 고른 거래 번호(바닐라 MerchantContainer.selectionHint), activeIndex 는 지불 칸에 맞는 거래 번호(없으면 -1)이고
// 부를 때마다 지금 값을 읽는다(창은 거래할 때마다 바뀐다).
package org.domi.furnace.api.inventory;

import java.util.function.IntSupplier;
import org.domi.furnace.api.entity.CustomMerchant;
import org.domi.furnace.api.entity.Merchant;

public record MerchantLink(Merchant entity, CustomMerchant custom, IntSupplier selectedIndex, IntSupplier activeIndex) {

    public MerchantLink {
        if ((entity == null) == (custom == null)) throw new IllegalArgumentException("exactly one of entity and custom");
    }
}
