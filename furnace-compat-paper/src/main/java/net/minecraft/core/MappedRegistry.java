package net.minecraft.core;

import com.mojang.serialization.Lifecycle;
import it.unimi.dsi.fastutil.objects.ObjectList;
import it.unimi.dsi.fastutil.objects.Reference2IntOpenHashMap;
import java.util.Map;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import org.domi.furnace.compat.nms.NmsShellRef;

/**
 * 바닐라 MappedRegistry 의 손 참조 틀. 실행 때는 전체 껍데기(Paper 생성자·몸통 복사)가 이 클래스를 가린다 — 플러그인이 만드는
 * {@code new MappedRegistry<>(…)} 는 Paper 그대로 돈다. 이 클래스는 껍데기 jar 가 없는 축소 빌드·시험의 대체물이다.
 * Furnace 레지스트리 shim({@link org.domi.furnace.compat.nms.NmsMappedRegistry})이 이 클래스의 하위라 플러그인이
 * {@code (MappedRegistry<?>) registry} 로 캐스팅하고 {@code frozen} 필드를 리플렉션으로 풀 수 있다(Paper 에서 바이옴을 늦게 넣는 길 — Terra).
 * 껍데기와 같은 이름·서술자의 생성자·필드만 둔다(하위 클래스가 부르는 것 — 껍데기 참조 검사가 살아 있는지 본다).
 */
@NmsShellRef
public abstract class MappedRegistry<T> implements WritableRegistry<T> {

    // 바닐라 필드 이름 그대로(플러그인이 리플렉션으로 바꾼다). 값은 하위 클래스가 리플렉션으로 넣는다(껍데기에서도 같은 길).
    private boolean frozen;
    private final ObjectList<Holder.Reference<T>> byId = null;
    private final Reference2IntOpenHashMap<T> toId = null;
    private final Map<ResourceLocation, Holder.Reference<T>> byLocation = null;
    private final Map<ResourceKey<T>, Holder.Reference<T>> byKey = null;
    private final Map<T, Holder.Reference<T>> byValue = null;
    private volatile Map<TagKey<T>, HolderSet.Named<T>> tags = null;

    public MappedRegistry(ResourceKey<? extends Registry<T>> key, Lifecycle lifecycle) {
        this(key, lifecycle, false);
    }

    public MappedRegistry(ResourceKey<? extends Registry<T>> key, Lifecycle lifecycle, boolean intrusive) {
    }
}
