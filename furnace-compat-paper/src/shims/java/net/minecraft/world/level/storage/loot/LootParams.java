package net.minecraft.world.level.storage.loot;

import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.util.context.ContextKey;
import net.minecraft.util.context.ContextKeySet;
import net.minecraft.util.context.ContextMap;

/** 전리품 매개변수(바닐라 {@code LootParams}). 굴리기는 {@link LootTable} 이 서버 다리로 한다. */
class LootParams {

    private final ServerLevel level;
    private final ContextMap params;
    private final Map<ResourceLocation, DynamicDrop> dynamicDrops;
    private final float luck;

    public LootParams(ServerLevel level, ContextMap params, Map<ResourceLocation, DynamicDrop> dynamicDrops, float luck) {
        this.level = level;
        this.params = params;
        this.dynamicDrops = dynamicDrops;
        this.luck = luck;
    }

    public ServerLevel getLevel() { return level; }

    public ContextMap contextMap() { return params; }

    public void addDynamicDrops(ResourceLocation id, Consumer<ItemStack> output) {
        DynamicDrop drop = dynamicDrops.get(id);
        if (drop != null) drop.add(output);
    }

    public float getLuck() { return luck; }

    /** 호환 모듈 전용: 동적 드롭을 API 값 소비자 꼴로(서버가 표의 dynamic 항목에서 부른다). */
    Map<String, Consumer<Consumer<org.domi.furnace.api.item.ItemStack>>> furnaceDynamicDrops() {
        Map<String, Consumer<Consumer<org.domi.furnace.api.item.ItemStack>>> out = new java.util.LinkedHashMap<>();
        for (var e : dynamicDrops.entrySet()) {
            DynamicDrop d = e.getValue();
            out.put(e.getKey().toString(), apiOut -> d.add(nms -> apiOut.accept(nms.furnaceValue())));
        }
        return out;
    }

    @FunctionalInterface
    public interface DynamicDrop {
        void add(Consumer<ItemStack> output);
    }

    public static class Builder {
        private final ServerLevel level;
        private final ContextMap.Builder params = new ContextMap.Builder();
        private final Map<ResourceLocation, DynamicDrop> dynamicDrops = new java.util.HashMap<>();
        private float luck;

        public Builder(ServerLevel level) { this.level = level; }

        public ServerLevel getLevel() { return level; }

        public <T> Builder withParameter(ContextKey<T> param, T value) {
            params.withParameter(param, value);
            return this;
        }

        public <T> Builder withOptionalParameter(ContextKey<T> param, T value) {
            params.withOptionalParameter(param, value);
            return this;
        }

        public <T> T getParameter(ContextKey<T> param) { return params.getParameter(param); }

        public <T> T getOptionalParameter(ContextKey<T> param) { return params.getOptionalParameter(param); }

        public Builder withDynamicDrop(ResourceLocation id, DynamicDrop drop) {
            DynamicDrop previous = dynamicDrops.put(id, drop);
            if (previous != null) throw new IllegalStateException("Duplicated dynamic drop '" + dynamicDrops + "'");
            return this;
        }

        public Builder withLuck(float luck) {
            this.luck = luck;
            return this;
        }

        public LootParams create(ContextKeySet paramSet) { return new LootParams(level, params.create(paramSet), dynamicDrops, luck); }
    }
}
