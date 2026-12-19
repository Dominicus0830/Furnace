package net.minecraft.commands.arguments;

import it.unimi.dsi.fastutil.objects.Object2IntMap;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import java.util.Arrays;
import java.util.Collection;

/**
 * 시간 명령 인자(Mojang 이름 shim): 단위 표·보기 목록만 손 조각이다 — Paper 정적 초기화의 표 채우기(put)는 몸통 복사가 옮기지 않아(바뀌는 모음) 바닐라 값을 여기 적는다.
 * 읽기는 바닐라 그대로(오류 상수는 Paper 정적 필드 — 손 조각 컴파일 때는 보이지 않아 이름으로 읽는다). 제안은 Paper 몸통.
 */
class TimeArgument {

    private static final Collection<String> EXAMPLES = Arrays.asList("0d", "0s", "0t", "0");
    private static final Object2IntMap<String> UNITS = new Object2IntOpenHashMap<>();

    static {
        UNITS.put("d", 24000);
        UNITS.put("s", 20);
        UNITS.put("t", 1);
        UNITS.put("", 1);
    }

    final int minimum;

    private TimeArgument(int minimum) {
        this.minimum = minimum;
    }

    public static TimeArgument time() {
        return new TimeArgument(0);
    }

    public static TimeArgument time(int minimum) {
        return new TimeArgument(minimum);
    }

    /** 바닐라: 수 하나와 단위(d·s·t·없음)를 읽어 틱으로 반올림, 최솟값보다 작으면 오류. */
    @Override
    public Integer parse(com.mojang.brigadier.StringReader reader) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        float amount = reader.readFloat();
        String unit = reader.readUnquotedString();
        int factor = UNITS.getOrDefault(unit, 0);
        if (factor == 0) throw ((com.mojang.brigadier.exceptions.SimpleCommandExceptionType) paper("ERROR_INVALID_UNIT")).createWithContext(reader);
        int ticks = Math.round(amount * (float) factor);
        if (ticks < this.minimum) {
            throw ((com.mojang.brigadier.exceptions.Dynamic2CommandExceptionType) paper("ERROR_TICK_COUNT_TOO_LOW")).createWithContext(reader, ticks, this.minimum);
        }
        return ticks;
    }

    private static Object paper(String name) {
        try {
            java.lang.reflect.Field f = TimeArgument.class.getDeclaredField(name);
            f.setAccessible(true);
            Object v = f.get(null);
            if (v != null) return v;
        } catch (ReflectiveOperationException e) {
            // 껍데기 없는 빌드: 같은 번역 키
        }
        return name.equals("ERROR_INVALID_UNIT")
                ? new com.mojang.brigadier.exceptions.SimpleCommandExceptionType(net.minecraft.network.chat.Component.translatable("argument.time.invalid_unit"))
                : new com.mojang.brigadier.exceptions.Dynamic2CommandExceptionType((ticks, min) -> net.minecraft.network.chat.Component.translatableEscape("argument.time.tick_count_too_low", min, ticks));
    }

    @Override
    public Collection<String> getExamples() {
        return EXAMPLES;
    }
}
