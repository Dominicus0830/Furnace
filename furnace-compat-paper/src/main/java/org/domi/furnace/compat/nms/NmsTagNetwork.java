package org.domi.furnace.compat.nms;

import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntList;
import java.lang.reflect.Constructor;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.LayeredRegistryAccess;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import org.domi.furnace.api.Furnace;
import org.domi.furnace.compat.nms.link.LinkTarget;

/**
 * 손 다리: {@code TagNetworkSerialization.serializeTagsToNetwork(LayeredRegistryAccess)}. 바닐라는 네트워크로 보내는 레지스트리마다
 * 태그 → 항목 번호 묶음({@code NetworkPayload})을 만들고 태그가 하나도 없는 레지스트리는 뺀다. Furnace 는 그 내용을 서버가 실제로 클라에 보내는
 * 태그 표({@code GameRegistries.networkTags()})에서 옮긴다 — 플러그인이 이 값으로 직접 만든 태그 패킷이 서버가 보내는 것과 같다.
 * 껍데기 레지스트리를 거치는 바닐라 몸통(RegistrySynchronization)은 몸통 복사가 막혀 있어(마법부여 정적 초기화) 쓰지 않는다.
 */
public final class NmsTagNetwork {

    private NmsTagNetwork() {}

    private static volatile Constructor<?> payloadCtor;

    @LinkTarget(check = "read=any")
    public static Map<ResourceKey<?>, Object> serializeTagsToNetwork(LayeredRegistryAccess<?> layered) {
        Map<ResourceKey<?>, Object> out = new HashMap<>();   // 바닐라 Collectors.toMap 도 HashMap
        for (var reg : Furnace.server().gameRegistries().networkTags().entrySet()) {
            if (reg.getValue().isEmpty()) continue;   // 바닐라 filter(size() > 0)
            Map<ResourceLocation, IntList> tags = new LinkedHashMap<>();
            for (var t : reg.getValue().entrySet()) tags.put(ResourceLocation.parse(t.getKey()), new IntArrayList(t.getValue()));
            out.put(ResourceKey.createRegistryKey(ResourceLocation.parse(reg.getKey())), payload(tags));
        }
        return out;
    }

    /** 껍데기 {@code NetworkPayload(Map)} 생성자(패키지 전용, 몸통은 필드 하나 채우기). 껍데기는 컴파일 뒤에 생기므로 이름으로 찾는다. */
    private static Object payload(Map<ResourceLocation, IntList> tags) {
        try {
            Constructor<?> c = payloadCtor;
            if (c == null) {
                c = Class.forName("net.minecraft.tags.TagNetworkSerialization$NetworkPayload", true, NmsTagNetwork.class.getClassLoader())
                        .getDeclaredConstructor(Map.class);
                c.setAccessible(true);
                payloadCtor = c;
            }
            return c.newInstance(tags);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("TagNetworkSerialization$NetworkPayload(Map) not available", e);
        }
    }
}
