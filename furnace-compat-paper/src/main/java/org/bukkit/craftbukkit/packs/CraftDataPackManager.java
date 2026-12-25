package org.bukkit.craftbukkit.packs;

import com.google.common.base.Preconditions;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.block.BlockType;
import org.bukkit.entity.EntityType;
import org.bukkit.inventory.ItemType;
import org.bukkit.packs.DataPack;
import org.bukkit.packs.DataPackManager;
import org.domi.furnace.compat.paper.Compat;
import org.domi.furnace.api.datapack.DataPacks;
import org.domi.furnace.compat.nms.NmsChunks;
import org.domi.furnace.compat.nms.NmsFeatureFlags;

/** Paper CraftDataPackManager — packs() 위의 보기. 월드별 목록은 Furnace 에 월드별 팩 설정이 없어 서버 선택 목록을 쓴다. */
public class CraftDataPackManager implements DataPackManager {

    /** 만드는 곳은 CraftServer(반사)뿐이다(Paper 의 PackRepository 인자 생성자는 호환 껍데기에 PackRepository 가 없어 두지 않는다). */
    CraftDataPackManager() {}

    private static DataPacks packs() { return Compat.furnace().dataPacks(); }

    @Override
    public Collection<DataPack> getDataPacks() {
        packs().refresh();
        return packs().available().stream().<DataPack>map(CraftDataPack::new).toList();
    }

    @Override
    public DataPack getDataPack(NamespacedKey namespacedKey) {
        Preconditions.checkArgument(namespacedKey != null, "namespacedKey cannot be null");
        return packs().find(namespacedKey.getKey()).<DataPack>map(CraftDataPack::new).orElse(null);
    }

    @Override
    public Collection<DataPack> getEnabledDataPacks(World world) {
        Preconditions.checkArgument(world != null, "world cannot be null");
        return packs().enabled().stream().<DataPack>map(CraftDataPack::new).toList();
    }

    @Override
    public Collection<DataPack> getDisabledDataPacks(World world) {
        Preconditions.checkArgument(world != null, "world cannot be null");
        return packs().available().stream().filter(p -> !p.enabled()).<DataPack>map(CraftDataPack::new).filter(Objects::nonNull).toList();
    }

    @Override
    public boolean isEnabledByFeature(Material material, World world) {
        Preconditions.checkArgument(material != null, "material cannot be null");
        Preconditions.checkArgument(material.isItem() || material.isBlock(), "material need to be a item or block");
        Preconditions.checkArgument(world != null, "world cannot be null");
        return enabled(material.isItem() ? NmsFeatureFlags.item(path(material.getKey())) : NmsFeatureFlags.block(path(material.getKey())), world);
    }

    @Override
    public boolean isEnabledByFeature(ItemType itemType, World world) {
        Preconditions.checkArgument(itemType != null, "itemType cannot be null");
        Preconditions.checkArgument(world != null, "world cannot be null");
        return enabled(NmsFeatureFlags.item(path(itemType.getKey())), world);
    }

    @Override
    public boolean isEnabledByFeature(BlockType blockType, World world) {
        Preconditions.checkArgument(blockType != null, "blockType cannot be null");
        Preconditions.checkArgument(world != null, "world cannot be null");
        return enabled(NmsFeatureFlags.block(path(blockType.getKey())), world);
    }

    @Override
    public boolean isEnabledByFeature(EntityType entityType, World world) {
        Preconditions.checkArgument(entityType != null, "entityType cannot be null");
        Preconditions.checkArgument(world != null, "world cannot be null");
        Preconditions.checkArgument(entityType != EntityType.UNKNOWN, "EntityType.UNKNOWN does not have FeatureFlags");
        return enabled(NmsFeatureFlags.entity(path(entityType.getKey())), world);
    }

    /** 바닐라 1.21.1 에서 기능 플래그가 필요한 아이템·블록·몹은 bundle 플래그의 주머니(bundle) 하나뿐이다. */
    private static boolean enabled(net.minecraft.world.flag.FeatureFlagSet required, World world) {
        return required.isSubsetOf(((org.bukkit.craftbukkit.CraftWorld) world).getHandle().enabledFeatures());
    }

    /** 바닐라 이름의 경로(다른 이름공간이면 빈 글 — 바닐라 기능만). */
    private static String path(NamespacedKey key) { return key.getNamespace().equals("minecraft") ? key.getKey() : ""; }
}
