package org.bukkit.craftbukkit.packs;

import org.bukkit.packs.DataPackManager;

/** 호환 계층 안에서만 쓰는 Craft 팩 객체 공장(Paper 와 같은 공개 서술자를 지키려고 생성자를 패키지 안에 둔다). */
public final class CompatPacks {

    private CompatPacks() {}

    public static DataPackManager dataPackManager() { return new CraftDataPackManager(); }
}
