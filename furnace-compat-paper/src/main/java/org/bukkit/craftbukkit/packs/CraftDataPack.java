package org.bukkit.craftbukkit.packs;

import java.util.Set;
import java.util.stream.Collectors;
import org.bukkit.FeatureFlag;
import org.bukkit.NamespacedKey;
import org.bukkit.craftbukkit.util.CraftChatMessage;
import org.bukkit.packs.DataPack;
import org.domi.furnace.api.datapack.DataPacks;
import org.domi.furnace.compat.paper.AdventureBridge;
import org.domi.furnace.compat.paper.CompatDatapacks;

/** Paper CraftDataPack — 서버 데이터 팩 하나의 보기(Furnace.dataPacks() 사본 위). 만드는 곳은 {@link CraftDataPackManager} 뿐이다. */
public class CraftDataPack implements DataPack {

    private final DataPacks.Pack handle;
    /** 플러그인이 건넨 NMS 팩(Paper 생성자). 서버 팩이면 null. */
    private final net.minecraft.server.packs.repository.Pack nms;

    /** Paper 생성자: NMS 팩을 그대로 감싼다. */
    public CraftDataPack(net.minecraft.server.packs.repository.Pack handler) {
        this.handle = null;
        this.nms = handler;
    }

    CraftDataPack(DataPacks.Pack handle) {
        this.handle = handle;
        this.nms = null;
    }

    public net.minecraft.server.packs.repository.Pack getHandle() {
        if (nms != null) return nms;
        return org.domi.furnace.compat.nms.NmsPackRepository.packRepository(net.minecraft.server.dedicated.DedicatedServer.INSTANCE).getPack(handle.id());
    }

    public String getRawId() { return nms != null ? nms.getId() : this.handle.id(); }

    @Override
    public String getTitle() { return nms != null ? org.bukkit.craftbukkit.util.CraftChatMessage.fromComponent(nms.getTitle()) : legacy(this.handle.title()); }

    @Override
    public String getDescription() { return nms != null ? org.bukkit.craftbukkit.util.CraftChatMessage.fromComponent(nms.getDescription()) : legacy(this.handle.description()); }

    private static String legacy(org.domi.furnace.api.text.Text t) {
        return net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer.legacySection().serialize(AdventureBridge.component(t));
    }

    @Override
    public int getPackFormat() {
        return nms != null ? org.domi.furnace.compat.nms.NmsPackRepository.formats(nms)[0] : this.handle.packFormat();
    }

    @Override
    public int getMinSupportedPackFormat() {
        return nms != null ? org.domi.furnace.compat.nms.NmsPackRepository.formats(nms)[1] : this.handle.minFormat();
    }

    @Override
    public int getMaxSupportedPackFormat() {
        return nms != null ? org.domi.furnace.compat.nms.NmsPackRepository.formats(nms)[2] : this.handle.maxFormat();
    }

    @Override
    public boolean isRequired() { return nms != null ? nms.isRequired() : this.handle.required(); }

    @Override
    public Compatibility getCompatibility() {
        if (nms != null) return org.domi.furnace.compat.nms.NmsPackRepository.compatibility(nms);
        return switch (this.handle.compatibility()) {
            case COMPATIBLE -> Compatibility.COMPATIBLE;
            case TOO_NEW -> Compatibility.NEW;
            case TOO_OLD, UNKNOWN -> Compatibility.OLD;
        };
    }

    /** Paper: 부를 때의 선택 목록에 이 id 가 있는가. */
    @Override
    public boolean isEnabled() {
        return org.domi.furnace.compat.paper.Compat.furnace().dataPacks().find(this.getRawId()).map(DataPacks.Pack::enabled).orElse(false);
    }

    @Override
    public Source getSource() {
        if (nms != null) return org.domi.furnace.compat.nms.NmsPackRepository.source(nms);
        return switch (this.handle.source()) {
            case BUILT_IN -> Source.BUILT_IN;
            case FEATURE -> Source.FEATURE;
            case WORLD -> Source.WORLD;
            case SERVER -> Source.SERVER;
            default -> Source.DEFAULT;
        };
    }

    @Override
    public Set<FeatureFlag> getRequestedFeatures() { return nms != null ? CompatDatapacks.flags(org.domi.furnace.compat.nms.NmsPackRepository.featureNames(nms)) : CompatDatapacks.flags(this.handle.requestedFeatures()); }

    @Override
    public NamespacedKey getKey() { return NamespacedKey.fromString(this.getRawId()); }

    @Override
    public String toString() {
        String requested = this.getRequestedFeatures().stream().map(feature -> feature.getKey().toString()).collect(Collectors.joining(","));
        return "CraftDataPack{rawId=" + this.getRawId() + ",id=" + this.getKey() + ",title=" + this.getTitle() + ",description=" + this.getDescription()
                + ",packformat=" + this.getPackFormat() + ",minSupportedPackFormat=" + this.getMinSupportedPackFormat() + ",maxSupportedPackFormat=" + this.getMaxSupportedPackFormat()
                + ",compatibility=" + this.getCompatibility() + ",source=" + this.getSource() + ",enabled=" + this.isEnabled() + ",requestedFeatures=[" + requested + "]}";
    }
}
