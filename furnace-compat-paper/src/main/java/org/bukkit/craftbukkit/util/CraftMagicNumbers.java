package org.bukkit.craftbukkit.util;

import org.domi.furnace.api.GameVersion;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import org.bukkit.Material;
import org.bukkit.UnsafeValues;
import org.bukkit.plugin.InvalidPluginException;
import org.bukkit.plugin.PluginDescriptionFile;
import org.domi.furnace.api.Furnace;
import org.domi.furnace.compat.nms.NmsBlocks;
import org.domi.furnace.compat.paper.Compat;
import org.domi.furnace.compat.paper.CompatFormat;
import org.domi.furnace.compat.paper.UnsupportedFeature;

/**
 * {@link UnsafeValues} 구현과 CraftBukkit Material ↔ NMS 블록·아이템 변환(N0). 클래스 이름은 Paper·CraftBukkit 과 같다
 * ({@code Bukkit.getUnsafe().getClass()} 로 서버를 알아보는 코드가 있다). 상태는 없고 부를 때마다 지금 떠 있는 Furnace 서버에 묻는다.
 * CraftBukkit 처럼 블록이 아닌 Material 이면 {@code getBlock} 이 null, 아이템이 아니면 {@code getItem} 이 null 이다.
 */
@SuppressWarnings("deprecation")
public final class CraftMagicNumbers implements UnsafeValues {

    public static final CraftMagicNumbers INSTANCE = new CraftMagicNumbers();

    private CraftMagicNumbers() {}

    private static Furnace f() { return Compat.furnace(); }

    /** Paper: api-version 이 없는 플러그인이 옛 플러그인. */
    public static boolean isLegacy(org.bukkit.plugin.PluginDescriptionFile pdf) { return pdf.getAPIVersion() == null; }

    @Override
    public org.bukkit.damage.DamageSource.Builder createDamageSourceBuilder(org.bukkit.damage.DamageType damageType) {
        return new org.bukkit.craftbukkit.damage.CraftDamageSourceBuilder(damageType);
    }

    @Override
    public org.bukkit.damage.DamageEffect getDamageEffect(String key) { return org.bukkit.craftbukkit.damage.CraftDamageEffect.getById(key); }

    // ---- Material ↔ NMS

    public static Block getBlock(Material material) {
        if (material == null || !material.isBlock()) return null;
        return NmsBlocks.registry().getOptional(net.minecraft.resources.ResourceLocation.parse(material.getKey().toString())).orElse(null);
    }

    public static Item getItem(Material material) {
        if (material == null || !material.isItem()) return null;
        return Item.byKey(material.getKey().toString());
    }

    /** Paper {@code getItem(material, data)}: 옛 상수는 데이터 값으로 가려 현대 아이템을, 현대 상수는 그 아이템. */
    public static Item getItem(Material material, short data) {
        return material.isLegacy() ? getItem(org.domi.furnace.compat.paper.LegacyMaterials.fromLegacyItem(material, data)) : getItem(material);
    }

    /** Paper {@code getMaterialData(item)}: 그 아이템의 옛 종류와 데이터 값. */
    public static org.bukkit.material.MaterialData getMaterialData(Item item) {
        return org.domi.furnace.compat.paper.LegacyMaterials.toLegacyData(getMaterial(item));
    }

    /** Paper {@code getMaterial(state)}: 그 블록 상태의 옛 종류와 데이터 값. */
    public static org.bukkit.material.MaterialData getMaterial(net.minecraft.world.level.block.state.BlockState state) {
        return org.bukkit.craftbukkit.legacy.CraftLegacy.toLegacy(state);
    }

    /** Paper CraftLegacy.toLegacyData(state). */
    public static byte toLegacyData(net.minecraft.world.level.block.state.BlockState state) {
        return org.bukkit.craftbukkit.legacy.CraftLegacy.toLegacyData(state);
    }

    /** 옛 (재료, 데이터) → 상태(Paper: CraftLegacy.fromLegacyData(toLegacy(재료), 데이터)). 표에 없으면 공기. */
    public static net.minecraft.world.level.block.state.BlockState getBlock(Material material, byte data) {
        return ((org.bukkit.craftbukkit.block.data.CraftBlockData) org.domi.furnace.compat.paper.CompatBlockData.fromLegacy(material, data)).getState();
    }

    /** Bukkit Material 열거형에 없는 블록(데이터 팩·플러그인 블록)이면 null. */
    public static Material getMaterial(Block block) { return block == null ? null : Material.matchMaterial(block.furnaceKey().toString()); }

    /** CraftBukkit 처럼 null·Bukkit Material 열거형에 없는 아이템이면 AIR(블록 쪽은 null). */
    public static Material getMaterial(Item item) {
        Material m = item == null ? null : Material.matchMaterial(item.furnaceKey());
        return m != null ? m : Material.AIR;
    }

    // ---- UnsafeValues

    /** 1.21.1 의 SharedConstants 값(바닐라 서버 jar version.json 의 world_version). */
    static int dataVersionOf(String minecraftVersion) {
        if (GameVersion.MINECRAFT.equals(minecraftVersion)) return GameVersion.DATA_VERSION;
        throw new UnsupportedFeature("UnsafeValues#getDataVersion", "there is no data version table for Minecraft " + minecraftVersion);
    }

    /** Paper CraftLegacy.toLegacy: 옛 상수면 그대로, 아니면 대응하는 LEGACY_ 상수(러너가 Paper 에서 뽑은 표). */
    @Override
    public Material toLegacy(Material material) { return org.domi.furnace.compat.paper.LegacyMaterials.toLegacy(material); }

    /** Paper CraftLegacy.fromLegacy(Material): 현대 상수면 그대로, 옛 상수면 데이터 0 의 블록 우선 대응. */
    @Override
    public Material fromLegacy(Material material) { return org.domi.furnace.compat.paper.LegacyMaterials.fromLegacy(material); }

    /** Paper CraftLegacy.fromLegacy(MaterialData): 옛 상수와 데이터 값의 현대 상수. */
    @Override
    public Material fromLegacy(org.bukkit.material.MaterialData material) { return fromLegacy(material, false); }

    @Override
    public Material fromLegacy(org.bukkit.material.MaterialData material, boolean itemPriority) {
        return org.domi.furnace.compat.paper.LegacyMaterials.fromLegacy(material.getItemType(), material.getData(), itemPriority);
    }

    /** Paper: CraftBlockData.fromData(CraftMagicNumbers.getBlock(material, data)). */
    @Override
    public org.bukkit.block.data.BlockData fromLegacy(Material material, byte data) {
        return org.domi.furnace.compat.paper.CompatBlockData.fromLegacy(material, data);
    }

    @Override
    public Material getMaterial(String material, int version) {
        com.google.common.base.Preconditions.checkArgument(material != null, "material == null");
        com.google.common.base.Preconditions.checkArgument(version <= getDataVersion(), "Newer version! Server downgrades are not supported!");
        if (version == getDataVersion()) return Material.getMaterial(material);
        var fixer = org.domi.furnace.api.Furnace.server().dataFixer();
        String name = material.toLowerCase(java.util.Locale.ROOT);
        String fixed = fixer.fixItemName("minecraft:" + name, version);
        if (fixed.equals("minecraft:" + name)) fixed = fixer.fixBlockName("minecraft:" + name, version);
        return Material.matchMaterial(fixed);
    }

    private int dataVersionOfTag(net.minecraft.nbt.CompoundTag tag) {
        int version = tag.getInt("DataVersion");
        com.google.common.base.Preconditions.checkArgument(version <= getDataVersion(), "Newer version! Server downgrades are not supported!");
        return version;
    }

    private byte[] serializeNbtToBytes(net.minecraft.nbt.CompoundTag tag) {
        tag.putInt("DataVersion", getDataVersion());
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        try {
            net.minecraft.nbt.NbtIo.writeCompressed(tag, out);
        } catch (java.io.IOException e) {
            throw new RuntimeException(e);
        }
        return out.toByteArray();
    }

    private net.minecraft.nbt.CompoundTag deserializeNbtFromBytes(byte[] data) {
        try {
            return net.minecraft.nbt.NbtIo.readCompressed(new java.io.ByteArrayInputStream(data), net.minecraft.nbt.NbtAccounter.unlimitedHeap());
        } catch (java.io.IOException e) {
            throw new RuntimeException(e);
        }
    }

    @Override
    public byte[] serializeItem(org.bukkit.inventory.ItemStack item) {
        com.google.common.base.Preconditions.checkNotNull(item, "null cannot be serialized");
        com.google.common.base.Preconditions.checkArgument(item.getType() != Material.AIR, "air cannot be serialized");
        var api = org.domi.furnace.compat.paper.CompatItems.toFurnace(item);
        return serializeNbtToBytes(net.minecraft.nbt.CompoundTag.fromFurnace(org.domi.furnace.compat.nms.NmsChunks.bridge().itemToNbt(api)));
    }

    @Override
    public org.bukkit.inventory.ItemStack deserializeItem(byte[] data) {
        com.google.common.base.Preconditions.checkNotNull(data, "null cannot be deserialized");
        com.google.common.base.Preconditions.checkArgument(data.length > 0, "cannot deserialize nothing");
        net.minecraft.nbt.CompoundTag tag = deserializeNbtFromBytes(data);
        int version = dataVersionOfTag(tag);
        var nbt = tag.furnace();
        if (version < getDataVersion()) nbt = org.domi.furnace.api.Furnace.server().dataFixer().fixItemStack(nbt, version);
        var stack = org.domi.furnace.compat.nms.NmsChunks.bridge().itemFromNbt(nbt);
        if (stack == null) throw new IllegalArgumentException("Could not parse the item");
        return org.domi.furnace.compat.paper.CompatItems.copyOf(stack);
    }

    @Override
    public byte[] serializeEntity(org.bukkit.entity.Entity entity) {
        com.google.common.base.Preconditions.checkNotNull(entity, "null cannot be serialized");
        com.google.common.base.Preconditions.checkArgument(entity instanceof org.bukkit.craftbukkit.entity.CraftEntity, "only CraftEntities can be serialized");
        net.minecraft.nbt.CompoundTag tag = new net.minecraft.nbt.CompoundTag();
        // Paper Entity#serializeEntity: 승객을 잠시 떼고 save — 승객은 저장하지 않는다.
        ((org.bukkit.craftbukkit.entity.CraftEntity) entity).getHandle().save(tag);
        tag.remove("Passengers");
        return serializeNbtToBytes(tag);
    }

    @Override
    public org.bukkit.entity.Entity deserializeEntity(byte[] data, org.bukkit.World world, boolean preserveUUID) {
        return deserializeEntity(data, world, preserveUUID, false);
    }

    @Override
    public com.google.gson.JsonObject serializeItemAsJson(org.bukkit.inventory.ItemStack itemStack) {
        return org.domi.furnace.compat.paper.CompatItemJson.serialize(itemStack);
    }

    @Override
    public org.bukkit.inventory.ItemStack deserializeItemFromJson(com.google.gson.JsonObject data) throws IllegalArgumentException {
        return org.domi.furnace.compat.paper.CompatItemJson.deserialize(data);
    }

    @Override
    public int getDataVersion() { return dataVersionOf(f().minecraftVersion()); }

    @Override
    public org.bukkit.advancement.Advancement loadAdvancement(org.bukkit.NamespacedKey key, String advancement) {
        com.google.common.base.Preconditions.checkArgument(org.bukkit.Bukkit.getAdvancement(key) == null, "Advancement %s already exists", key);
        if (!f().advancements().load(key.toString(), advancement)) return null;
        return org.bukkit.Bukkit.getAdvancement(key);
    }

    @Override
    public boolean removeAdvancement(org.bukkit.NamespacedKey key) { return f().advancements().deleteFile(key.toString()); }

    @Override
    public int getProtocolVersion() { return f().packets().protocolVersion(); }

    @Override
    public boolean isSupportedApiVersion(String apiVersion) {
        if (apiVersion == null) return false;
        return !CompatFormat.isNewerThanServerApi(apiVersion);
    }

    @Override
    public void checkSupported(PluginDescriptionFile pdf) throws InvalidPluginException {
        String v = pdf.getAPIVersion();
        if (CompatFormat.isNewerThanServerApi(v)) throw new InvalidPluginException("Unsupported API version " + v);
    }

    @Override
    public String getMainLevelName() {
        for (var w : f().worlds()) if ("minecraft:overworld".equals(w.dimension())) return w.name();
        throw new IllegalStateException("the overworld does not exist yet");
    }

    @Override
    public int nextEntityId() { return f().packets().nextEntityId(); }

    /**
     * Paper 의 매핑 지문(Spigot 이름 매핑 판) — 플러그인이 "같은 판의 서버인가"를 이 문자열로 확인한다(SkinsRestorer 등, 리플렉션).
     * 값은 이 판 Paper 서버 바이트코드의 상수 그대로(gradle/minecraft.properties 의 mc.paperMappings).
     */
    public String getMappingsVersion() { return org.domi.furnace.api.GameVersion.PAPER_MAPPINGS; }

    /**
     * Paper: 더 받는 것이 있는 통계는 "minecraft.custom:minecraft.&lt;Bukkit 키&gt;"(Paper 그대로 — 바닐라 기준 이름이 아니다), 없는 통계는 바닐라 사용자 통계 이름
     * (CraftStatistic 대응표: Stat.getName = "minecraft.custom:minecraft.&lt;바닐라 이름&gt;").
     */
    @Override
    public String getStatisticCriteriaKey(org.bukkit.Statistic statistic) {
        if (statistic.getType() != org.bukkit.Statistic.Type.UNTYPED) return "minecraft.custom:minecraft." + statistic.getKey().getKey();
        return "minecraft.custom:minecraft." + org.domi.furnace.compat.paper.BukkitStatistics.vanillaCustomStat(statistic);
    }

    /** Paper: 사본에 컴포넌트를 덧붙여 그 메타를 stack 에 쓴다. 문법 오류는 "Exception modifying ItemStack" 오류 로그(메타는 그대로 다시 쓴다). */
    @Override
    public org.bukkit.inventory.ItemStack modifyItemStack(org.bukkit.inventory.ItemStack stack, String arguments) {
        var copy = org.domi.furnace.compat.paper.CompatItems.toFurnace(stack);
        try {
            copy = org.domi.furnace.compat.nms.NmsChunks.bridge().applyItemArguments(copy, arguments);
        } catch (IllegalArgumentException e) {
            org.slf4j.LoggerFactory.getLogger(CraftMagicNumbers.class).error("Exception modifying ItemStack", new Throwable(e));
        }
        stack.setItemMeta(org.domi.furnace.compat.paper.CompatItems.copyOf(copy).getItemMeta());
        return stack;
    }

    @Override
    public com.google.common.collect.Multimap<org.bukkit.attribute.Attribute, org.bukkit.attribute.AttributeModifier> getDefaultAttributeModifiers(
            Material material, org.bukkit.inventory.EquipmentSlot slot) {
        org.bukkit.inventory.ItemType item = material.asItemType();
        com.google.common.base.Preconditions.checkArgument(item != null, material + " is not an item and does not have default attributes");
        return item.getDefaultAttributeModifiers(slot);
    }

    @Override
    public org.bukkit.NamespacedKey getBiomeKey(org.bukkit.RegionAccessor accessor, int x, int y, int z) {
        return org.domi.furnace.compat.paper.CompatBiomes.get(accessor, x, y, z);
    }

    /** Paper: BuiltInRegistries.ENTITY_TYPE.get(키) — 없는 키는 기본값 minecraft:pig. */
    private static java.util.Map<String, Double> defaultEntityAttributes(org.bukkit.NamespacedKey key) {
        var reg = f().gameRegistries();
        String id = key.toString();
        if (!reg.builtIn("minecraft:entity_type").contains(id)) id = "minecraft:pig";
        return reg.defaultEntityAttributes(id);
    }

    @Override
    public boolean hasDefaultEntityAttributes(org.bukkit.NamespacedKey bukkitEntityKey) { return defaultEntityAttributes(bukkitEntityKey) != null; }

    @Override
    public org.bukkit.attribute.Attributable getDefaultEntityAttributes(org.bukkit.NamespacedKey bukkitEntityKey) {
        var supplier = defaultEntityAttributes(bukkitEntityKey);
        com.google.common.base.Preconditions.checkArgument(supplier != null, bukkitEntityKey + " doesn't have default attributes");
        return new io.papermc.paper.attribute.UnmodifiableAttributeMap(supplier);
    }

    @Override
    public void setBiomeKey(org.bukkit.RegionAccessor accessor, int x, int y, int z, org.bukkit.NamespacedKey biomeKey) {
        org.domi.furnace.compat.paper.CompatBiomes.set(accessor, x, y, z, biomeKey);
    }

    // ---- 번역 키·빈 스택·수리 재료(Paper CraftMagicNumbers 그대로)

    @Override
    public String getTranslationKey(org.bukkit.inventory.ItemStack itemStack) {
        return org.domi.furnace.compat.paper.ItemTranslationKeys.of(itemStack.asFurnace());
    }

    @Override
    public String getTranslationKey(org.bukkit.entity.EntityType type) {
        com.google.common.base.Preconditions.checkArgument(type.getName() != null, "Invalid name of EntityType %s for translation key", type);
        return "entity.minecraft." + type.getName();
    }

    @Override
    public String getTranslationKey(org.bukkit.attribute.Attribute attribute) { return attribute.getTranslationKey(); }

    @Override
    public String getItemTranslationKey(Material material) { return material.getItemTranslationKey(); }

    @Override
    public String getBlockTranslationKey(Material material) { return material.getBlockTranslationKey(); }

    @Override
    public org.bukkit.inventory.ItemStack createEmptyStack() { return org.domi.furnace.compat.paper.CompatItems.plain(Material.AIR, 0); }

    @Override
    public boolean isValidRepairItemStack(org.bukkit.inventory.ItemStack itemToBeRepaired, org.bukkit.inventory.ItemStack repairMaterial) {
        if (!itemToBeRepaired.getType().isItem() || !repairMaterial.getType().isItem()) return false;
        return f().gameRegistries().isValidRepairItem(itemToBeRepaired.getType().getKey().toString(), repairMaterial.getType().getKey().toString());
    }

    @Override
    public java.util.List<net.kyori.adventure.text.Component> computeTooltipLines(org.bukkit.inventory.ItemStack itemStack,
            io.papermc.paper.inventory.tooltip.TooltipContext tooltipContext, org.bukkit.entity.Player player) {
        com.google.common.base.Preconditions.checkArgument(tooltipContext != null, "tooltipContext cannot be null");
        var lines = org.domi.furnace.compat.nms.NmsChunks.bridge().tooltipLines(itemStack == null ? null : itemStack.asFurnace(),
                tooltipContext.isAdvanced(), tooltipContext.isCreative(),
                player == null ? null : ((org.bukkit.craftbukkit.entity.CraftPlayer) player).furnaceHandle());
        return lines.stream().map(org.domi.furnace.compat.paper.AdventureBridge::component).toList();
    }

    @Override
    public net.kyori.adventure.text.serializer.gson.GsonComponentSerializer gsonComponentSerializer() {
        return net.kyori.adventure.text.serializer.gson.GsonComponentSerializer.gson();
    }

    @Override
    public net.kyori.adventure.text.serializer.gson.GsonComponentSerializer colorDownsamplingGsonComponentSerializer() {
        return net.kyori.adventure.text.serializer.gson.GsonComponentSerializer.colorDownsamplingGson();
    }

    @Override
    public net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer legacyComponentSerializer() {
        return net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer.legacySection();
    }

    @Override
    public net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer plainTextSerializer() {
        return net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText();
    }

    @Override
    public net.kyori.adventure.text.Component resolveWithContext(net.kyori.adventure.text.Component component, org.bukkit.command.CommandSender context,
                                                                 org.bukkit.entity.Entity scoreboardSubject, boolean bypassPermissions) throws java.io.IOException {
        return io.papermc.paper.adventure.PaperAdventure.resolveWithContext(component, context, scoreboardSubject, bypassPermissions);
    }

    @Override
    public net.kyori.adventure.text.flattener.ComponentFlattener componentFlattener() { return io.papermc.paper.adventure.PaperAdventure.FLATTENER; }

    @Override
    @SuppressWarnings("deprecation")
    public net.kyori.adventure.text.serializer.plain.PlainComponentSerializer plainComponentSerializer() { return io.papermc.paper.adventure.PaperAdventure.PLAIN; }

    /** Paper: Material.getCreativeCategory → ItemType.getCreativeCategory 는 늘 BUILDING_BLOCKS(아이템이 아니면 null). */
    @Override
    public org.bukkit.inventory.CreativeCategory getCreativeCategory(Material material) {
        return material.isItem() ? org.bukkit.inventory.CreativeCategory.BUILDING_BLOCKS : null;
    }

    /** Paper 1.21.4: 생성 알 색은 클라이언트 자료가 됐다 — 알이 있으면 예외, 없으면 null. */
    @Override
    public org.bukkit.Color getSpawnEggLayerColor(org.bukkit.entity.EntityType entityType, int layer) {
        if (org.bukkit.Material.matchMaterial(entityType.getKey() + "_spawn_egg") != null) throw new UnsupportedOperationException();
        return null;
    }

    /** Paper: 레지스트리 물약을 찾아(없으면 NoSuchElementException) 그 효과·강화·연장 값을 돌려준다. */
    @Override
    public org.bukkit.potion.PotionType.InternalPotionData getInternalPotionData(org.bukkit.NamespacedKey key) {
        var type = org.bukkit.potion.PotionType.byKey(key);
        if (type == null) throw new java.util.NoSuchElementException("No value present");
        return new org.bukkit.potion.PotionType.InternalPotionData() {
            @Override public org.bukkit.potion.PotionEffectType getEffectType() { return type.getEffectType(); }
            @Override public java.util.List<org.bukkit.potion.PotionEffect> getPotionEffects() { return type.getPotionEffects(); }
            @Override public boolean isInstant() { return type.isInstant(); }
            @Override public boolean isUpgradeable() { return type.isUpgradeable(); }
            @Override public boolean isExtendable() { return type.isExtendable(); }
            @Override public int getMaxLevel() { return type.getMaxLevel(); }
        };
    }

    /** Paper: 엔티티 종류·유체 태그만. 태그가 없으면 null, 있으면 지금 내용을 읽는 이름 붙은 태그(데이터 팩 리로드 뒤 새 내용). */
    @Override
    public <A extends org.bukkit.Keyed, M> io.papermc.paper.registry.tag.Tag<A> getTag(io.papermc.paper.registry.tag.TagKey<A> tagKey) {
        var registryKey = tagKey.registryKey();
        if (registryKey != io.papermc.paper.registry.RegistryKey.ENTITY_TYPE && registryKey != io.papermc.paper.registry.RegistryKey.FLUID) {
            throw new UnsupportedOperationException(registryKey + " doesn't have tags");
        }
        String registry = registryKey.key().asString();
        String tag = tagKey.key().asString();
        var values = org.domi.furnace.compat.paper.CompatTags.registries().tag(registry, tag);
        if (values.isEmpty()) return null;
        return new io.papermc.paper.registry.set.NamedRegistryKeySetImpl<>(tagKey, () ->
                org.domi.furnace.compat.paper.CompatTags.registries().tag(registry, tag).orElse(java.util.List.of()).stream()
                        .map(id -> io.papermc.paper.registry.TypedKey.create(registryKey, net.kyori.adventure.key.Key.key(id))).toList());
    }

    @Override
    public String getTimingsServerName() { return "Unknown Server"; }

    @Override
    public void reportTimings() {}

    @Override
    public String get(Class<?> aClass, String value) { return value; }

    @Override
    public <T extends org.bukkit.Keyed> T get(org.bukkit.Registry<T> registry, org.bukkit.NamespacedKey namespacedKey) { return registry.get(namespacedKey); }

    @Override
    public byte[] processClass(PluginDescriptionFile pdf, String path, byte[] clazz) { return clazz; }

    @Override
    public io.papermc.paper.plugin.lifecycle.event.LifecycleEventManager<org.bukkit.plugin.Plugin> createPluginLifecycleEventManager(
            org.bukkit.plugin.java.JavaPlugin plugin, java.util.function.BooleanSupplier registrationCheck) {
        return new org.domi.furnace.compat.lifecycle.PluginLifecycleManager<>(plugin, registrationCheck);
    }

    @Override
    public <B extends org.bukkit.Keyed> B get(io.papermc.paper.registry.RegistryKey<B> registry, org.bukkit.NamespacedKey key) {
        return io.papermc.paper.registry.RegistryAccess.registryAccess().getRegistry(registry).get(key);
    }

    @Override
    public byte[] serializeEntity(org.bukkit.entity.Entity entity, io.papermc.paper.entity.EntitySerializationFlag... serializationFlags) {
        com.google.common.base.Preconditions.checkNotNull(entity, "null cannot be serialized");
        com.google.common.base.Preconditions.checkArgument(entity instanceof org.bukkit.craftbukkit.entity.CraftEntity, "Only CraftEntities can be serialized");
        var flags = java.util.Set.of(serializationFlags);
        boolean passengers = flags.contains(io.papermc.paper.entity.EntitySerializationFlag.PASSENGERS);
        boolean force = flags.contains(io.papermc.paper.entity.EntitySerializationFlag.FORCE);
        com.google.common.base.Preconditions.checkArgument(force || (entity.isValid() && entity.isPersistent()),
                "Cannot serialize invalid or non-persistent entity %s(%s) without the FORCE flag", entity.getType(), entity.getUniqueId());
        if (entity instanceof org.bukkit.entity.Player) {
            com.google.common.base.Preconditions.checkArgument(flags.contains(io.papermc.paper.entity.EntitySerializationFlag.PLAYER),
                    "Cannot serialize player(%s) without the PLAYER flag", entity.getUniqueId());
        }
        net.minecraft.nbt.CompoundTag tag = new net.minecraft.nbt.CompoundTag();
        if (!((org.bukkit.craftbukkit.entity.CraftEntity) entity).getHandle().save(tag)) throw new IllegalArgumentException("Couldn't serialize entity");
        if (!passengers) tag.remove("Passengers");
        return serializeNbtToBytes(tag);
    }

    /** 묶음 전체(승객 포함)의 UUID 를 지운다(Paper deserializeEntity 의 preserveUUID 거짓). */
    private static void removeUuids(net.minecraft.nbt.CompoundTag tag) {
        tag.remove("UUID");
        if (!tag.contains("Passengers", net.minecraft.nbt.Tag.TAG_LIST)) return;
        net.minecraft.nbt.ListTag riders = tag.getList("Passengers", net.minecraft.nbt.Tag.TAG_COMPOUND);
        for (int i = 0; i < riders.size(); i++) removeUuids(riders.getCompound(i));
    }

    @Override
    public org.bukkit.entity.Entity deserializeEntity(byte[] data, org.bukkit.World world, boolean preserveUUID, boolean preservePassengers) {
        com.google.common.base.Preconditions.checkNotNull(data, "null cannot be deserialized");
        com.google.common.base.Preconditions.checkArgument(data.length > 0, "Cannot deserialize empty data");
        net.minecraft.nbt.CompoundTag tag = deserializeNbtFromBytes(data);
        int version = dataVersionOfTag(tag);
        if (version < getDataVersion()) tag = net.minecraft.nbt.CompoundTag.fromFurnace(org.domi.furnace.api.Furnace.server().dataFixer().fixEntity(tag.furnace(), version));
        if (!preservePassengers) tag.remove("Passengers");
        if (!preserveUUID) removeUuids(tag);
        var level = ((org.bukkit.craftbukkit.CraftWorld) world).getHandle();
        var reason = net.minecraft.world.entity.EntitySpawnReason.LOAD;
        net.minecraft.world.entity.Entity root = preservePassengers
                ? net.minecraft.world.entity.EntityType.loadEntityRecursive(tag, level, reason, e -> e)   // 승객은 강제로 태운 묶음으로
                : net.minecraft.world.entity.EntityType.create(tag, level, reason).orElse(null);
        if (root == null) throw new IllegalArgumentException("An ID was not found for the data. Did you downgrade?");
        return root.getBukkitEntity();
    }
}
