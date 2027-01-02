// 바닐라 명령 인자 형(Paper ArgumentTypes 자리). CommandBuilder.ArgType.vanilla(kind) 로 노드에 쓰거나 CommandRegistry.parseVanilla 로 바로 읽는다.
// 읽은 값은 형마다 아래 표의 값이다. 실행 자리(출처)가 있어야 끝나는 값(선택자·좌표·프로필)은 resolve(출처) 로 푼다.
package org.domi.furnace.api.command;

import java.util.List;
import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.entity.ProfileData;
import org.domi.furnace.api.math.Vector3d;
import org.domi.furnace.api.nbt.NbtCompound;
import org.domi.furnace.api.world.BlockData;
import org.domi.furnace.api.world.BlockPos;

public enum VanillaArg {
    /** 엔티티 하나({@link Selector}, 정확히 하나가 아니면 풀 때 오류). */
    ENTITY,
    /** 엔티티 여럿({@link Selector}, 없으면 빈 목록). */
    ENTITIES,
    /** 플레이어 하나({@link Selector}). */
    PLAYER,
    /** 플레이어 여럿({@link Selector}). */
    PLAYERS,
    /** 프로필 목록({@link Profiles}). */
    GAME_PROFILE,
    /** 블록 좌표({@link BlockCoordinates}). */
    BLOCK_POS,
    /** 좌표({@link Coordinates}). option 1 이면 정수 x·z 를 블록 가운데(+0.5)로 맞춘다. */
    VEC3,
    /** 두 좌표 "x z"({@link Coordinates}, 높이는 출처 기준). option 1 이면 정수 x·z 를 블록 가운데(+0.5)로 맞춘다. */
    VEC2,
    /** 블록 상태({@link BlockInput}). */
    BLOCK_STATE,
    /** 블록 조건(예: {@code stone}, {@code #logs[axis=y]}). 값은 {@link BlockCondition}. */
    BLOCK_PREDICATE,
    /** 아이템 하나({@link org.domi.furnace.api.item.ItemStack}, 개수 1). */
    ITEM_STACK,
    /** 아이템 조건({@code Predicate<ItemStack>}). */
    ITEM_PREDICATE,
    /** 이름 있는 색 이름(String, "red" 따위). */
    COLOR,
    /** 글({@link org.domi.furnace.api.text.Text}). */
    COMPONENT,
    /** 글 모양({@link org.domi.furnace.api.text.Style}). */
    STYLE,
    /** 채팅 메시지({@link Message}). */
    MESSAGE,
    /** 점수판 표시 자리 이름(String, "sidebar.team.red" 따위). */
    SCOREBOARD_SLOT,
    /** 이름공간 키(String, "minecraft:stone" 꼴). */
    RESOURCE_LOCATION,
    /** 정수 범위({@link Range}). */
    INT_RANGE,
    /** 실수 범위({@link Range}). */
    FLOAT_RANGE,
    /** 월드({@link org.domi.furnace.api.world.World}, 없는 차원이면 읽기 오류). */
    DIMENSION,
    /** 게임 모드({@link org.domi.furnace.api.entity.GameMode}). */
    GAME_MODE,
    /** 높이 지도 이름(String, 바닐라 열거 이름 "WORLD_SURFACE" 따위). */
    HEIGHTMAP,
    /** UUID. */
    UUID,
    /** 점수 기준 이름(String). */
    OBJECTIVE_CRITERIA,
    /** 바라볼 자리(String, "FEET"·"EYES"). */
    ENTITY_ANCHOR,
    /** 틱 수(Integer). option 은 최소 틱. */
    TIME,
    /** 구조물 뒤집기(String, 바닐라 열거 이름 "NONE"·"LEFT_RIGHT"·"FRONT_BACK"). */
    TEMPLATE_MIRROR,
    /** 구조물 돌리기(String, 바닐라 열거 이름 "NONE"·"CLOCKWISE_90"·"CLOCKWISE_180"·"COUNTERCLOCKWISE_90"). */
    TEMPLATE_ROTATION,
    /** 바닐라 RotationArgument("yaw pitch"). 값은 {@link Coordinates} — x 가 pitch, y 가 yaw(바닐라 WorldCoordinates 와 같은 자리). */
    ROTATION,
    /** 바닐라 ColumnPosArgument("x z", 정수). 값은 {@link Coordinates} — x·z 만 쓴다. */
    COLUMN_POS,
    /** 바닐라 AngleArgument. 값은 {@link Angle}. */
    ANGLE,
    /** 바닐라 SwizzleArgument("xyz" 의 부분 집합). 값은 {@code Set<String>}("x"·"y"·"z"). */
    SWIZZLE,
    /** 바닐라 HexColorArgument("F00"·"FF0000"). 값은 Integer(불투명 ARGB). */
    HEX_COLOR,
    /** 바닐라 ResourceArgument(레지스트리 값의 id). 값은 String("minecraft:sharpness" 꼴) — 있는지는 읽는 쪽이 본다. 레지스트리 이름이 필요하다. */
    RESOURCE,
    /** 바닐라 ResourceKeyArgument(레지스트리 키). 값은 String. 레지스트리 이름이 필요하다. */
    RESOURCE_KEY;

    /** 엔티티 선택자. 출처의 권한·위치로 푼다. 틀리면 {@link CommandParseException}(문구만, 입력 자리 없음). */
    public interface Selector {
        List<Entity> resolve(CommandSourceView source);

        /** 선택자가 한 종류만 고르면(@p·@a·@r, 부정 아닌 {@code type=}) 그 종류 이름, 아니면 null. */
        default String onlyType() { return null; }
    }

    /** 프로필 인자. 이름이면 사용자 캐시, 선택자면 접속한 플레이어. */
    public interface Profiles {
        List<ProfileData> resolve(CommandSourceView source);
    }

    /** 블록 좌표(~·^ 는 출처 기준). */
    public interface BlockCoordinates {
        BlockPos resolve(CommandSourceView source);
    }

    /** 좌표(~·^ 는 출처 기준). */
    public interface Coordinates {
        Vector3d resolve(CommandSourceView source);
    }

    /** 각도(~ 는 출처의 yaw 기준, -180~180). */
    public interface Angle {
        float resolve(CommandSourceView source);
    }

    /** 블록 조건의 판정. 청크가 안 읽혔으면 null. 그 칸의 region 스레드에서 부른다. */
    public interface BlockCondition {
        Boolean test(org.domi.furnace.api.world.World world, BlockPos pos);
    }

    /** 블록 상태와 블록 엔티티 NBT(없으면 null). */
    public record BlockInput(BlockData state, NbtCompound tag) {}

    /** 범위. 끝이 없으면 null. */
    public record Range(Double min, Double max) {}

    /** 채팅 메시지 인자. 서명 메시지로 푸는 것은 {@code ChatInternals#commandMessage}. */
    public interface Message {
        /** 입력 그대로의 글. */
        String text();
    }
}
