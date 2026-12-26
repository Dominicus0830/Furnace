// Bukkit.createMerchant 가 돌려주는 상인(Paper CraftMerchantCustom): 제목과 거래 목록만 있다. 거래 목록은 서버가 쥐고 쓰면 곧바로 반영된다.
package org.bukkit.craftbukkit.inventory;

import org.domi.furnace.api.entity.CustomMerchant;
import org.domi.furnace.compat.paper.AdventureBridge;
import org.domi.furnace.compat.paper.Compat;

public class CraftMerchantCustom extends CraftMerchant {

    public CraftMerchantCustom(String title) {
        this(Compat.furnace().createMerchant(title == null ? org.domi.furnace.api.text.Text.empty() : Compat.text(title)));
    }

    public CraftMerchantCustom(net.kyori.adventure.text.Component title) {
        this(Compat.furnace().createMerchant(AdventureBridge.textOrEmpty(title)));
    }

    private CraftMerchantCustom(CustomMerchant handle) {
        super(handle);
        handle.attach(this);
    }

    /** 서버 쪽 상인에 붙은 이 객체(같은 상인은 늘 같은 객체). */
    public static CraftMerchantCustom of(CustomMerchant handle) {
        return handle.attachment() instanceof CraftMerchantCustom c ? c : new CraftMerchantCustom(handle);
    }

    @Override
    public String toString() { return "CraftMerchantCustom"; }
}
