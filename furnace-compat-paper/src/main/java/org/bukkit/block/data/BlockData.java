package org.bukkit.block.data;

import org.bukkit.Location;
import org.bukkit.Server;
import org.bukkit.SoundGroup;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.BlockState;
import org.bukkit.block.BlockSupport;
import org.bukkit.block.PistonMoveReaction;
import org.bukkit.block.structure.Mirror;
import org.bukkit.block.structure.StructureRotation;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import org.bukkit.Material;

/**
 * 블록 종류 + 속성(상태). 사본 값이다. 종류별 하위 인터페이스(Directional·Waterlogged 등)는 아직 없고, 문자열 상태로 다룬다.
 */
public interface BlockData extends Cloneable {

    Material getMaterial();

    /** 모든 속성을 적은 문자열(minecraft:oak_stairs[facing=north,half=bottom,…], 속성 이름순). */
    String getAsString();

    /** hideUnspecified 가 참이면 문자열에서 만들 때 적지 않은 속성은 뺀다(세상에서 읽은 것은 모두 적혀 있다). */
    String getAsString(boolean hideUnspecified);

    /** other 의 적힌 속성이 모두 이 상태와 같고 종류가 같으면 참. */
    boolean matches(BlockData other);

    BlockData clone();

    /** 이 블록 데이터를 놓을 때 쓰는 아이템 재료(아이템이 없는 블록은 AIR). */
    org.bukkit.Material getPlacementMaterial();



    /** 문자열로 만든 {@code data} 가 적은 속성만 이 데이터 위에 덮은 새 데이터. */
    BlockData merge(BlockData data);

    /** 빛 방출 세기(0~15). */
    int getLightEmission();

    /** 블록이 빛을 가리는가(바닐라 canOcclude). */
    boolean isOccluding();

    /** 무작위 틱을 받는 블록인가. */
    boolean isRandomlyTicked();

    /** 바닐라 피스톤 반응(부술 수 없는 블록은 BLOCK). */
    org.bukkit.block.PistonMoveReaction getPistonMoveReaction();

    /** 블록 소리 묶음. */
    org.bukkit.SoundGroup getSoundGroup();



    /** 맞는 도구가 있어야 드롭이 나오는가. */
    boolean requiresCorrectToolForDrops();

    /** tool 이 이 상태의 맞는 도구인가(맞는 도구가 필요 없는 블록이면 항상 참). */
    /** Paper: 도구로 이 블록 상태를 캘 때의 속도(효율 인챈트 없이). */
    default float getDestroySpeed(org.bukkit.inventory.ItemStack itemStack) { return getDestroySpeed(itemStack, false); }

    /** Paper: 도구로 이 블록 상태를 캘 때의 속도. considerEnchants 면 효율 인챈트를 더한다. */
    float getDestroySpeed(org.bukkit.inventory.ItemStack itemStack, boolean considerEnchants);

    boolean isPreferredTool(org.bukkit.inventory.ItemStack tool);

    /** 빈 세계에서 그 면이 support 를 받칠 만큼 단단한가. face 는 6방향만. */
    boolean isFaceSturdy(org.bukkit.block.BlockFace face, org.bukkit.block.BlockSupport support);

    /** 이 상태로 놓이지 않은 블록 상태를 만든다(블록 엔티티가 있는 블록이면 Chest·Sign 등 그 형, 위치 0,0,0). Paper 와 같다. */
    org.bukkit.block.BlockState createBlockState();
}
