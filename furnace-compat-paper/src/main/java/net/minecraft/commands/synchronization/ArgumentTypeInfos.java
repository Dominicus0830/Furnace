package net.minecraft.commands.synchronization;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 명령 인자 형식 ↔ 정보 표(Mojang 이름 shim). Paper 처럼 첫 선언 필드가 {@code BY_CLASS}(인자 클래스 → 그 형식의 정보)다 —
 * Incendo cloud 등이 이 필드를 {@code getDeclaredFields()[0]} 로 읽어 {@code command_argument_type} 레지스트리의 값과 견준다.
 * 표는 레지스트리({@code BuiltInRegistries.COMMAND_ARGUMENT_TYPE})를 처음 읽을 때 {@link org.domi.furnace.compat.nms.NmsArgumentTypes} 가
 * Paper {@code ArgumentTypeInfos.bootstrap} 와 같은 순서·같은 정보 객체로 채운다. 값 형식은 정보 하나로 같은 객체가 두 곳(레지스트리·이 표)에 있다.
 * 나머지 멤버({@code byClass}·{@code unpack}·{@code isClassRecognized} 등)는 Paper 몸통이 이 표를 읽는다.
 */
public class ArgumentTypeInfos {

    private static final Map<Class<?>, Object> BY_CLASS = new ConcurrentHashMap<>();

    /** 부트스트랩 전용(Furnace 도우미) — 인자 클래스의 정보를 표에 넣는다. */
    public static void furnaceRegister(Class<?> argumentClass, Object info) { BY_CLASS.put(argumentClass, info); }
}
