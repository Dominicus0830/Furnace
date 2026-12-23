package net.minecraft.core;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceKey;
import org.domi.furnace.compat.nms.NmsMergedRegistries;
import org.domi.furnace.compat.nms.NmsRegistryLayer;

/**
 * 층으로 쌓은 레지스트리 묶음(Mojang 이름 shim). {@code MinecraftServer#registries()} 가 돌려준다. 층마다 자기 레지스트리만 갖고, 같은 레지스트리가 두 층에 있으면
 * 바닐라처럼 예외다. 서버 것({@link #furnaceServer})의 층은 서버 묶음 하나({@link RegistryAccess#SERVER})를 층마다 거른 보기다({@link NmsRegistryLayer}).
 */
public class LayeredRegistryAccess<T> {

    private final List<T> keys;
    private final List<RegistryAccess.Frozen> values;
    private final RegistryAccess.Frozen composite;

    /** 바닐라: 층마다 빈 묶음을 가진 것. {@link #replaceFrom} 으로 채운다. */
    public LayeredRegistryAccess(List<T> keys) { this(keys, java.util.Collections.nCopies(keys.size(), NmsMergedRegistries.EMPTY)); }

    private LayeredRegistryAccess(List<T> keys, List<RegistryAccess.Frozen> values) {
        this.keys = List.copyOf(keys);
        this.values = List.copyOf(values);
        this.composite = composite(this.values);
    }

    /** 호환 모듈 전용: 서버의 네 층. */
    public static LayeredRegistryAccess<net.minecraft.server.RegistryLayer> furnaceServer() {
        List<RegistryAccess.Frozen> layers = new ArrayList<>();
        for (int i = 0; i < NmsRegistryLayer.COUNT; i++) layers.add(new NmsRegistryLayer(i, i + 1));
        return new LayeredRegistryAccess<>(List.of(net.minecraft.server.RegistryLayer.values()), layers);
    }

    private int getLayerIndexOrThrow(T layer) {
        int i = keys.indexOf(layer);
        if (i == -1) throw new IllegalStateException("Can't find " + layer + " inside " + keys);
        return i;
    }

    public RegistryAccess.Frozen getLayer(T layer) { return values.get(getLayerIndexOrThrow(layer)); }

    /** 그 층을 읽는 동안 보이는 묶음 — 그 앞의 층들. */
    public RegistryAccess.Frozen getAccessForLoading(T layer) { return getCompositeAccessForLayers(0, getLayerIndexOrThrow(layer)); }

    /** 그 층부터 끝까지. */
    public RegistryAccess.Frozen getAccessFrom(T layer) { return getCompositeAccessForLayers(getLayerIndexOrThrow(layer), values.size()); }

    private RegistryAccess.Frozen getCompositeAccessForLayers(int from, int to) { return composite(values.subList(from, to)); }

    public LayeredRegistryAccess<T> replaceFrom(T layer, RegistryAccess.Frozen... with) { return replaceFrom(layer, Arrays.asList(with)); }

    /** 바닐라: 그 층부터 새 묶음들로 바꾼 새 객체. 모자란 뒤쪽 층은 빈 묶음이 된다. */
    public LayeredRegistryAccess<T> replaceFrom(T layer, List<RegistryAccess.Frozen> with) {
        int at = getLayerIndexOrThrow(layer);
        if (with.size() > values.size() - at) throw new IllegalStateException("Too many values to replace");
        List<RegistryAccess.Frozen> out = new ArrayList<>(values.subList(0, at));
        out.addAll(with);
        while (out.size() < values.size()) out.add(NmsMergedRegistries.EMPTY);
        return new LayeredRegistryAccess<>(keys, out);
    }

    /** 모든 층을 합친 묶음. */
    public RegistryAccess.Frozen compositeAccess() { return composite; }

    /** 층들을 합친다. 모두 서버의 이어진 층이면 넓은 보기 하나로 두어(네 층 모두면 서버 묶음 그 자체) 레지스트리를 미리 만들지 않는다. */
    private static RegistryAccess.Frozen composite(List<RegistryAccess.Frozen> layers) {
        RegistryAccess.Frozen server = NmsRegistryLayer.join(layers);
        if (server != null) return server;
        Map<ResourceKey<? extends Registry<?>>, RegistryAccess.RegistryEntry<?>> all = new LinkedHashMap<>();
        for (RegistryAccess.Frozen l : layers) {
            l.registries().forEach(e -> {
                if (all.put(e.key(), e) != null) throw new IllegalStateException("Duplicated registry " + e.key());
            });
        }
        return new NmsMergedRegistries(all);
    }
}
