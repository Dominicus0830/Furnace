package net.minecraft.stats;

import java.util.Objects;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;

/**
 * 통계 하나(Mojang 이름 shim, 12-05): 통계 종류·값·표시 형식을 쥔 점수판 기준. 바닐라 1.21.1 몸통 그대로(이름 = 종류.이름:값.이름, 같음·해시는 이름).
 * 통계 종류(StatType)·통계 표(Stats)는 껍데기 몸통 복사가 이 생성자·접근자로 돈다.
 */
class Stat {

    private final StatFormatter formatter;
    private final T value;
    private final StatType<T> type;

    /** 생성기 전용 생성자(바닐라에 없음). 이름 없는 기준. */
    protected Stat(org.domi.furnace.compat.nms.ShimCtor tag) {
        super(tag);
        this.formatter = null;
        this.value = null;
        this.type = null;
    }

    protected Stat(StatType<T> type, T value, StatFormatter formatter) {
        super(buildName(type, value));
        this.type = type;
        this.formatter = formatter;
        this.value = value;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    public static <T> String buildName(StatType<T> type, T value) {
        // 바닐라 BuiltInRegistries.STAT_TYPE — 손 내장 레지스트리 표에 없는 부트스트랩 레지스트리라 이름으로 꺼낸다
        net.minecraft.core.Registry statTypes = RegistryAccess.SERVER.registryOrThrow(Registries.STAT_TYPE);
        return locationToKey(statTypes.getKey(type)) + ":" + locationToKey(type.getRegistry().getKey(value));
    }

    private static <T> String locationToKey(ResourceLocation id) { return id.toString().replace(':', '.'); }

    public StatType<T> getType() { return type; }

    public T getValue() { return value; }

    public String format(int value) { return formatter.format(value); }

    @Override
    public boolean equals(Object o) { return this == o || o instanceof Stat && Objects.equals(this.getName(), ((Stat<?>) o).getName()); }

    @Override
    public int hashCode() { return getName().hashCode(); }

    @Override
    public String toString() { return "Stat{name=" + getName() + ", formatter=" + formatter + "}"; }
}
