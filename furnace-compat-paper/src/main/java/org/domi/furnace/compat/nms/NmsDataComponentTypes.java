package org.domi.furnace.compat.nms;

import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import org.domi.furnace.api.Furnace;

/**
 * 데이터 컴포넌트 종류 레지스트리 shim(Geyser 가 번호 ↔ 종류 표로 쓴다). 번호 순서는 서버 내장 레지스트리 목록(바닐라 번호 = 네트워크 번호)이고,
 * 종류 객체는 {@link DataComponents#furnaceType} 의 것(상수와 같은 객체)이다. 기본값 없는 레지스트리다.
 */
public final class NmsDataComponentTypes {

    private NmsDataComponentTypes() {}

    private static volatile NmsMappedRegistry<DataComponentType<?>> registry;

    public static Registry<DataComponentType<?>> registry() {
        NmsMappedRegistry<DataComponentType<?>> r = registry;
        if (r == null) {
            synchronized (NmsDataComponentTypes.class) {
                r = registry;
                if (r == null) {
                    r = new NmsMappedRegistry<>(Registries.DATA_COMPONENT_TYPE) {
                        // Paper 몸통(DataComponents 정적 초기화)이 만든 종류는 그 이름 자리에 잇는다 — 값은 받은 종류의 코덱으로 저장 꼴과 주고받는다.
                        // 서버 목록에 없는 이름은 바닐라 얼린 레지스트리처럼 거절한다.
                        @Override
                        protected DataComponentType<?> bootstrapValue(ResourceKey<DataComponentType<?>> k, DataComponentType<?> value) {
                            if (!paperBuilt(k, value)) return super.bootstrapRegister(k, value).value();
                            String id = k.location().toString();
                            if (!Furnace.server().gameRegistries().builtIn("minecraft:data_component_type").contains(id)) {
                                throw new IllegalStateException("Registry is already frozen (trying to add key " + k + ")");
                            }
                            DataComponentType<?> t = DataComponents.furnaceConnect(id, value);
                            replaceValue(k.location(), t);   // 이미 채운 뒤면(같은 스레드의 초기화 도중 읽힘) 값 없는 종류 자리를 갈아 끼운다
                            return t;
                        }

                        @Override
                        protected Holder.Reference<DataComponentType<?>> bootstrapRegister(ResourceKey<DataComponentType<?>> k, DataComponentType<?> value) {
                            if (!paperBuilt(k, value)) return super.bootstrapRegister(k, value);
                            DataComponentType<?> t = bootstrapValue(k, value);
                            beforeRead();
                            var h = super.bootstrapRegister(k, value);
                            if (h.value() != t) throw new IllegalStateException("Registry is already frozen (trying to add key " + k + ")");
                            return h;
                        }

                        private boolean paperBuilt(ResourceKey<DataComponentType<?>> k, DataComponentType<?> value) {
                            return !(value instanceof DataComponents.Raw) && !(value instanceof DataComponents.Type<?, ?>) && k != null
                                    && k.registry().equals(key().location());
                        }
                    };
                    // 레지스트리 객체를 먼저 두고 값은 처음 읽을 때 만든다 — 값 클래스의 초기화가 BuiltInRegistries 필드를 읽어도 빈 값이 아니게(바닐라 부트스트랩 순서)
                    r.fillOnFirstRead(reg -> {
                        var ids = Furnace.server().gameRegistries().builtIn("minecraft:data_component_type");
                        if (ids.isEmpty()) throw new IllegalStateException("the server did not provide the data component type registry list");
                        for (String id : ids) reg.add(ResourceLocation.parse(id), DataComponents.furnaceRegister(id));
                    });
                    registry = r;
                }
            }
        }
        return r;
    }
}
