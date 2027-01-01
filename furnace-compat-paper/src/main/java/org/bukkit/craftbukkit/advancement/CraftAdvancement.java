package org.bukkit.craftbukkit.advancement;

import com.google.common.collect.ImmutableList;
import java.util.Collection;
import java.util.Collections;
import java.util.Objects;
import net.kyori.adventure.text.Component;
import org.bukkit.NamespacedKey;
import org.bukkit.advancement.Advancement;
import org.domi.furnace.api.advancement.Advancements;
import org.domi.furnace.compat.paper.AdventureBridge;
import org.domi.furnace.compat.paper.Compat;

/**
 * Paper CraftAdvancement: 발전 과제 하나. 과제는 id 로 가리키고 읽을 때마다 서버의 현재 목록에서 찾는다(데이터 팩을 다시 읽어도 새 정의를 본다).
 */
public class CraftAdvancement implements Advancement {

    private final String key;
    /** 플러그인이 감싼 손잡이({@code AdvancementHolder#toBukkit}). 서버 목록에서 만든 것은 null — 부를 때 지금 목록에서 찾는다. */
    private final net.minecraft.advancements.AdvancementHolder handle;

    public CraftAdvancement(String key) {
        this.key = key;
        this.handle = null;
    }

    /** Paper 생성자. */
    public CraftAdvancement(net.minecraft.advancements.AdvancementHolder handle) {
        this.key = handle.id().toString();
        this.handle = handle;
    }

    /** Paper getHandle: 이 과제의 NMS 손잡이(서버 목록의 것 — {@code MinecraftServer#getAdvancements} 의 {@code get} 과 같은 객체). */
    public net.minecraft.advancements.AdvancementHolder getHandle() {
        if (handle != null) return handle;
        var now = org.domi.furnace.compat.nms.NmsServerResources.advancements(net.minecraft.server.MinecraftServer.getServer()).get(net.minecraft.resources.ResourceLocation.parse(key));
        return Objects.requireNonNull(now, () -> "Advancement not loaded: " + key);
    }

    /** 서버 목록에 있는 과제만 감싼다. 없으면 null(Paper getAdvancement). */
    public static CraftAdvancement of(String key) {
        return api().get(key) == null ? null : new CraftAdvancement(key);
    }

    private static Advancements api() { return Compat.furnace().advancements(); }


    private Advancements.Info info() { return Objects.requireNonNull(api().get(key), () -> "Advancement not loaded: " + key); }

    @Override
    public NamespacedKey getKey() {
        return NamespacedKey.fromString(key);
    }

    @Override
    public Collection<String> getCriteria() {
        return Collections.unmodifiableCollection(info().criteria());
    }

    @Override
    public org.bukkit.advancement.AdvancementRequirements getRequirements() {
        return new CraftAdvancementRequirements(info().requirements());
    }

    @Override
    public io.papermc.paper.advancement.AdvancementDisplay getDisplay() {
        var d = info().display();
        return d == null ? null : new io.papermc.paper.advancement.PaperAdvancementDisplay(d, () -> getHandle().value().display().orElse(null));
    }

    @SuppressWarnings("removal")
    public org.bukkit.advancement.AdvancementDisplay getDisplay0() {
        var d = getHandle().value().display().orElse(null);
        return d == null ? null : new CraftAdvancementDisplay(d);
    }

    @Override
    public Component displayName() {
        return AdventureBridge.component(info().name());
    }

    @Override
    public Advancement getParent() {
        var parent = info().parent();
        return parent == null ? null : of(parent);
    }

    @Override
    public Collection<Advancement> getChildren() {
        ImmutableList.Builder<Advancement> out = ImmutableList.builder();
        for (String child : api().children(key)) {
            var c = of(child);
            if (c != null) out.add(c);
        }
        return out.build();
    }

    @Override
    public Advancement getRoot() {
        return new CraftAdvancement(Objects.requireNonNull(api().root(key), () -> "Advancement not in tree: " + key));
    }

    @Override
    public boolean equals(Object o) { return o instanceof CraftAdvancement c && c.key.equals(key); }

    @Override
    public int hashCode() { return key.hashCode(); }
}
