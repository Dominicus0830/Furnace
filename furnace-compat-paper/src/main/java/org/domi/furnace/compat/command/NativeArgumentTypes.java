package org.domi.furnace.compat.command;

import com.mojang.brigadier.arguments.ArgumentType;
import java.lang.reflect.Field;
import org.domi.furnace.api.command.CommandBuilder;
import org.domi.furnace.api.command.VanillaArg;

/**
 * 플러그인이 노드에 직접 건넨 NMS 인자 형식(예: Incendo cloud 가 {@code command_argument_type} 레지스트리로 찾아 만든 {@code EntityArgument})을
 * Furnace 명령 트리의 바닐라 인자 형으로 바꾼다. Paper 는 이 형식을 그대로 클라이언트에 보낸다({@code ArgumentTypeInfos.isClassRecognized}) —
 * Furnace 는 같은 이름의 서버 인자 형(클라이언트에 가는 번호·속성·자동완성·예시는 바닐라 것)으로 잇는다.
 * 클래스는 이름으로 알아본다(전체 껍데기·손 shim 어느 쪽이든 같은 이름). 읽은 값은 NMS 값이 아니라 Furnace API 값이다 —
 * 값을 {@code CommandContext} 에서 NMS 도우미({@code EntityArgument.getEntity})로 꺼내는 플러그인은 아직 못 쓴다(cloud 는 입력 글을 직접 해석해 쓰지 않는다).
 * 서버에 같은 인자 형이 없는 자원 인자({@code ResourceKeyArgument} 등 레지스트리 키)는 가장 가까운 이름 키 인자로 낮춘다(읽기만 느슨해진다).
 */
public final class NativeArgumentTypes {

    private static final String P = "net.minecraft.commands.arguments.";

    private NativeArgumentTypes() {}

    /** 알아보면 그 API 인자 형, 아니면 null. */
    public static CommandBuilder.ArgType furnaceType(ArgumentType<?> t) {
        String n = t.getClass().getName();
        if (!n.startsWith(P)) return null;
        switch (n.substring(P.length())) {
            case "EntityArgument": {
                boolean single = bool(t, "single"), playersOnly = bool(t, "playersOnly");
                return CommandBuilder.ArgType.vanilla(single ? (playersOnly ? VanillaArg.PLAYER : VanillaArg.ENTITY) : (playersOnly ? VanillaArg.PLAYERS : VanillaArg.ENTITIES));
            }
            case "GameProfileArgument": return CommandBuilder.ArgType.vanilla(VanillaArg.GAME_PROFILE);
            case "coordinates.BlockPosArgument": return CommandBuilder.ArgType.vanilla(VanillaArg.BLOCK_POS);
            case "coordinates.Vec3Argument": return CommandBuilder.ArgType.vanilla(VanillaArg.VEC3, bool(t, "centerCorrect") ? 1 : 0);
            case "coordinates.Vec2Argument": return CommandBuilder.ArgType.vanilla(VanillaArg.VEC2, bool(t, "centerCorrect") ? 1 : 0);
            case "coordinates.RotationArgument": return CommandBuilder.ArgType.vanilla(VanillaArg.ROTATION);
            case "blocks.BlockStateArgument": return CommandBuilder.ArgType.vanilla(VanillaArg.BLOCK_STATE);
            case "blocks.BlockPredicateArgument": return CommandBuilder.ArgType.vanilla(VanillaArg.BLOCK_PREDICATE);
            case "item.ItemArgument": return CommandBuilder.ArgType.vanilla(VanillaArg.ITEM_STACK);
            case "item.ItemPredicateArgument": return CommandBuilder.ArgType.vanilla(VanillaArg.ITEM_PREDICATE);
            case "ColorArgument": return CommandBuilder.ArgType.vanilla(VanillaArg.COLOR);
            case "ComponentArgument": return CommandBuilder.ArgType.vanilla(VanillaArg.COMPONENT);
            case "StyleArgument": return CommandBuilder.ArgType.vanilla(VanillaArg.STYLE);
            case "MessageArgument": return CommandBuilder.ArgType.vanilla(VanillaArg.MESSAGE);
            case "ScoreboardSlotArgument": return CommandBuilder.ArgType.vanilla(VanillaArg.SCOREBOARD_SLOT);
            case "ResourceLocationArgument": return CommandBuilder.ArgType.vanilla(VanillaArg.RESOURCE_LOCATION);
            case "RangeArgument$Ints": return CommandBuilder.ArgType.vanilla(VanillaArg.INT_RANGE);
            case "RangeArgument$Floats": return CommandBuilder.ArgType.vanilla(VanillaArg.FLOAT_RANGE);
            case "DimensionArgument": return CommandBuilder.ArgType.vanilla(VanillaArg.DIMENSION);
            case "GameModeArgument": return CommandBuilder.ArgType.vanilla(VanillaArg.GAME_MODE);
            case "HeightmapTypeArgument": return CommandBuilder.ArgType.vanilla(VanillaArg.HEIGHTMAP);
            case "UuidArgument": return CommandBuilder.ArgType.vanilla(VanillaArg.UUID);
            case "ObjectiveCriteriaArgument": return CommandBuilder.ArgType.vanilla(VanillaArg.OBJECTIVE_CRITERIA);
            case "EntityAnchorArgument": return CommandBuilder.ArgType.vanilla(VanillaArg.ENTITY_ANCHOR);
            case "TimeArgument": return CommandBuilder.ArgType.vanilla(VanillaArg.TIME, integer(t, "minimum"));
            // 레지스트리 키 인자: 서버에 같은 인자 형이 없다 — 이름 키 인자로 낮춘다
            case "ResourceKeyArgument":
            case "ResourceArgument":
            case "ResourceOrTagArgument":
            case "ResourceOrTagKeyArgument":
                return CommandBuilder.ArgType.vanilla(VanillaArg.RESOURCE_LOCATION);
            default: return null;
        }
    }

    /**
     * 그 형의 손수 읽기(parse)가 전체 껍데기에서 바닐라 값을 내는가(2026-12-19 조사 — NmsCommandsShellTest): 엔티티 선택자(손 조각), 좌표·색·점수판 칸·
     * 리소스 이름·범위·게임 모드·높이 지도·UUID·점수 기준(Paper 몸통), 프로필·메시지(선택자 읽개 손 조각)·차원·시선 기준·시간·글자 모양(손 조각)·문자 덩어리·블록 상태.
     * 나머지(아이템·블록 조건·아이템 조건·자원 키 계열)는 아직 API 값으로 준다.
     */
    public static boolean readsNmsValue(ArgumentType<?> t) {
        String n = t.getClass().getName();
        return n.startsWith(P) && NMS_VALUES.contains(n.substring(P.length()));
    }

    private static final java.util.Set<String> NMS_VALUES = java.util.Set.of(
            "EntityArgument", "coordinates.BlockPosArgument", "coordinates.Vec3Argument", "coordinates.Vec2Argument", "ColorArgument",
            "ScoreboardSlotArgument", "ResourceLocationArgument", "RangeArgument$Ints", "RangeArgument$Floats", "GameModeArgument",
            "HeightmapTypeArgument", "UuidArgument", "ObjectiveCriteriaArgument",
            // 2026-12-19 2편: 선택자 읽개 손 조각(프로필·메시지), 차원·시선 기준·시간·글자 모양 손 조각, 문자 덩어리·블록 상태는 Paper 몸통
            "GameProfileArgument", "MessageArgument", "DimensionArgument", "EntityAnchorArgument", "TimeArgument", "StyleArgument", "ComponentArgument",
            "blocks.BlockStateArgument");

    private static boolean bool(Object o, String field) {
        try {
            return field(o, field).getBoolean(o);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Cannot read " + field + " of " + o.getClass().getName(), e);
        }
    }

    private static int integer(Object o, String field) {
        try {
            return field(o, field).getInt(o);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Cannot read " + field + " of " + o.getClass().getName(), e);
        }
    }

    private static Field field(Object o, String name) throws NoSuchFieldException {
        Field f = o.getClass().getDeclaredField(name);
        f.setAccessible(true);
        return f;
    }
}
