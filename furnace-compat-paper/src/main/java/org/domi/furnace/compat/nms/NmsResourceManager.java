package org.domi.furnace.compat.nms;

import net.minecraft.server.packs.resources.IoSupplier;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Predicate;
import java.util.stream.Stream;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.resources.CloseableResourceManager;
import net.minecraft.server.packs.resources.Resource;
import org.domi.furnace.api.internal.Internals;

/**
 * 켜진 데이터 팩 위의 자원 관리자(바닐라 {@code MultiPackResourceManager} 모양, 2026-12-20): 조회는 서버 자원 관리자로 간다 — 같은 팩 순서·같은
 * 덮어쓰기·같은 바이트. 자원의 출처는 팩 이름만 든 {@link NmsPackRepository.Opened}({@code sourcePackId}). 서버가 자원 관리자를 가지므로 닫기는 할 일이 없다.
 */
final class NmsResourceManager implements CloseableResourceManager {

    private final Internals.DataResources view;
    /** 켜진 팩(아래 → 위). 이 보기가 사는 동안 바뀌지 않는다(다시 읽으면 새 보기). */
    private final Map<String, PackResources> packs;

    NmsResourceManager(Internals.DataResources view) {
        this.view = view;
        Map<String, PackResources> p = new LinkedHashMap<>();
        for (String id : view.packIds()) p.put(id, new NmsPackRepository.Opened(id));
        this.packs = java.util.Collections.unmodifiableMap(p);
    }

    private Resource resource(Internals.DataResources.Resource r) {
        PackResources source = packs.get(r.packId());
        if (source == null) source = new NmsPackRepository.Opened(r.packId());
        return new Resource(source, supplier(r.open()));
    }

    /** 서버의 열기를 바닐라 {@code IoSupplier} 로. 없으면 null. */
    static IoSupplier<InputStream> supplier(java.util.concurrent.Callable<InputStream> open) {
        if (open == null) return null;
        return () -> {
            try {
                return open.call();
            } catch (IOException e) {
                throw NmsResourceManager.<RuntimeException>sneaky(e);   // 바닐라 IoSupplier.get 은 IOException 을 던진다(틀에는 throws 가 없다)
            } catch (RuntimeException e) {
                throw e;
            } catch (Exception e) {
                throw NmsResourceManager.<RuntimeException>sneaky(new IOException(e));
            }
        };
    }

    @SuppressWarnings("unchecked")
    private static <E extends Throwable> E sneaky(Throwable t) throws E { throw (E) t; }

    @Override
    public Optional<Resource> getResource(ResourceLocation id) { return view.resource(id.toString()).map(this::resource); }

    @Override
    public Set<String> getNamespaces() { return new LinkedHashSet<>(view.namespaces()); }

    @Override
    public List<Resource> getResourceStack(ResourceLocation id) {
        List<Resource> out = new ArrayList<>();
        for (var r : view.stack(id.toString())) out.add(resource(r));
        return out;
    }

    @Override
    public Map<ResourceLocation, Resource> listResources(String dir, Predicate<ResourceLocation> filter) {
        Map<ResourceLocation, Resource> out = new TreeMap<>();
        view.list(dir, s -> filter.test(ResourceLocation.parse(s))).forEach((k, v) -> out.put(ResourceLocation.parse(k), resource(v)));
        return out;
    }

    @Override
    public Map<ResourceLocation, List<Resource>> listResourceStacks(String dir, Predicate<ResourceLocation> filter) {
        Map<ResourceLocation, List<Resource>> out = new TreeMap<>();
        view.listStacks(dir, s -> filter.test(ResourceLocation.parse(s))).forEach((k, v) -> {
            List<Resource> list = new ArrayList<>(v.size());
            for (var r : v) list.add(resource(r));
            out.put(ResourceLocation.parse(k), list);
        });
        return out;
    }

    @Override
    public Stream<PackResources> listPacks() { return List.copyOf(packs.values()).stream(); }

    @Override
    public void close() {}
}
