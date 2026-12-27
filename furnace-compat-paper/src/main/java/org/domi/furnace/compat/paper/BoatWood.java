package org.domi.furnace.compat.paper;

/**
 * 보트 종류와 옛 나무 종류 바꾸기. enum switch 를 CraftBoat 안에 두면 합성 클래스 {@code CraftBoat$1} 이 생겨 Paper 의 같은 번호 클래스를 가리므로 여기 둔다.
 */
public final class BoatWood {
    private BoatWood() {}

    /** Paper getTreeSpecies: 가문비·자작·정글·아카시아·짙은 참나무만 따로, 나머지는 GENERIC. */
    public static org.bukkit.TreeSpecies species(org.bukkit.entity.Boat.Type type) {
        return switch (type) {
            case SPRUCE -> org.bukkit.TreeSpecies.REDWOOD;
            case BIRCH -> org.bukkit.TreeSpecies.BIRCH;
            case JUNGLE -> org.bukkit.TreeSpecies.JUNGLE;
            case ACACIA -> org.bukkit.TreeSpecies.ACACIA;
            case DARK_OAK -> org.bukkit.TreeSpecies.DARK_OAK;
            default -> org.bukkit.TreeSpecies.GENERIC;
        };
    }

    public static org.bukkit.entity.Boat.Type type(org.bukkit.TreeSpecies species) {
        return switch (species) {
            case REDWOOD -> org.bukkit.entity.Boat.Type.SPRUCE;
            case BIRCH -> org.bukkit.entity.Boat.Type.BIRCH;
            case JUNGLE -> org.bukkit.entity.Boat.Type.JUNGLE;
            case ACACIA -> org.bukkit.entity.Boat.Type.ACACIA;
            case DARK_OAK -> org.bukkit.entity.Boat.Type.DARK_OAK;
            default -> org.bukkit.entity.Boat.Type.OAK;
        };
    }
}
