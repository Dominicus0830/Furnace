// 이 파일은 tools/compat/gen-paper-registry-keys.py 가 만든다 — 손으로 고치지 않는다.
// Paper API 1.21.1 VillagerProfessionKeys: 레지스트리 항목마다 키 상수 하나(이름 = 키 대문자).
package io.papermc.paper.registry.keys;

import io.papermc.paper.registry.RegistryKey;
import io.papermc.paper.registry.TypedKey;
import net.kyori.adventure.key.Key;

public final class VillagerProfessionKeys {

    public static final TypedKey<org.bukkit.entity.Villager.Profession> ARMORER = create(Key.key("armorer"));
    public static final TypedKey<org.bukkit.entity.Villager.Profession> BUTCHER = create(Key.key("butcher"));
    public static final TypedKey<org.bukkit.entity.Villager.Profession> CARTOGRAPHER = create(Key.key("cartographer"));
    public static final TypedKey<org.bukkit.entity.Villager.Profession> CLERIC = create(Key.key("cleric"));
    public static final TypedKey<org.bukkit.entity.Villager.Profession> FARMER = create(Key.key("farmer"));
    public static final TypedKey<org.bukkit.entity.Villager.Profession> FISHERMAN = create(Key.key("fisherman"));
    public static final TypedKey<org.bukkit.entity.Villager.Profession> FLETCHER = create(Key.key("fletcher"));
    public static final TypedKey<org.bukkit.entity.Villager.Profession> LEATHERWORKER = create(Key.key("leatherworker"));
    public static final TypedKey<org.bukkit.entity.Villager.Profession> LIBRARIAN = create(Key.key("librarian"));
    public static final TypedKey<org.bukkit.entity.Villager.Profession> MASON = create(Key.key("mason"));
    public static final TypedKey<org.bukkit.entity.Villager.Profession> NITWIT = create(Key.key("nitwit"));
    public static final TypedKey<org.bukkit.entity.Villager.Profession> NONE = create(Key.key("none"));
    public static final TypedKey<org.bukkit.entity.Villager.Profession> SHEPHERD = create(Key.key("shepherd"));
    public static final TypedKey<org.bukkit.entity.Villager.Profession> TOOLSMITH = create(Key.key("toolsmith"));
    public static final TypedKey<org.bukkit.entity.Villager.Profession> WEAPONSMITH = create(Key.key("weaponsmith"));

    private static TypedKey<org.bukkit.entity.Villager.Profession> create(final Key key) {
        return TypedKey.create(RegistryKey.VILLAGER_PROFESSION, key);
    }

    private VillagerProfessionKeys() {
    }
}
