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

    public static final org.bukkit.UnsafeValues INSTANCE = new CraftMagicNumbers();

    private CraftMagicNumbers() {}

    private static Furnace f() { return Compat.furnace(); }

    /** Paper: api-version 이 없는 플러그인이 옛 플러그인. */
    public static boolean isLegacy(org.bukkit.plugin.PluginDescriptionFile pdf) { return pdf.getAPIVersion() == null; }

    // ---- Material ↔ NMS

    public static Block getBlock(Material material) {
        if (material == null || !material.isBlock()) return null;
        return NmsBlocks.registry().getOptional(new net.minecraft.resources.ResourceLocation(material.getKey().toString())).orElse(null);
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
        return org.domi.furnace.compat.paper.LegacyMaterials.toLegacy(getMaterial(state.getBlock())).getNewData(toLegacyData(state));
    }

    /** Paper CraftLegacy.toLegacyData(state). */
    public static byte toLegacyData(net.minecraft.world.level.block.state.BlockState state) {
        return org.domi.furnace.compat.paper.LegacyBlockData.of(org.bukkit.craftbukkit.block.data.CraftBlockData.fromData(state).getAsString());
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

    /** Paper CraftLegacy.fromLegacy(Material): 현대 상수면 그대로, 옛 상수면 대응하는 현대 상수(데이터 0). */
    @Override
    public Material fromLegacy(Material material) { return org.domi.furnace.compat.paper.LegacyMaterials.fromLegacy(material); }

    /** Paper CraftLegacy.fromLegacy(MaterialData): 아이템 형이 옛 상수면 데이터 값까지 보고 현대 상수로. */
    @Override
    public Material fromLegacy(org.bukkit.material.MaterialData material) { return fromLegacy(material, false); }

    @Override
    public Material fromLegacy(org.bukkit.material.MaterialData material, boolean itemPriority) {
        return org.domi.furnace.compat.paper.LegacyMaterials.fromLegacy(material, itemPriority);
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
            return net.minecraft.nbt.NbtIo.readCompressed(new java.io.ByteArrayInputStream(data));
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
        // Paper: 모르는 아이템이면 오류 대신 빈 스택
        return org.domi.furnace.compat.paper.CompatItems.copyOf(stack == null ? org.domi.furnace.api.item.ItemStack.EMPTY : stack);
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
        com.google.common.base.Preconditions.checkNotNull(data, "null cannot be deserialized");
        com.google.common.base.Preconditions.checkArgument(data.length > 0, "cannot deserialize nothing");
        net.minecraft.nbt.CompoundTag tag = deserializeNbtFromBytes(data);
        int version = dataVersionOfTag(tag);
        if (version < getDataVersion()) tag = net.minecraft.nbt.CompoundTag.fromFurnace(org.domi.furnace.api.Furnace.server().dataFixer().fixEntity(tag.furnace(), version));
        if (!preserveUUID) tag.remove("UUID");
        return net.minecraft.world.entity.EntityType.create(tag, ((org.bukkit.craftbukkit.CraftWorld) world).getHandle())
                .orElseThrow(() -> new IllegalArgumentException("An ID was not found for the data. Did you downgrade?")).getBukkitEntity();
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

    /** 사본의 태그를 arguments(SNBT 묶음)로 바꾼 메타를 stack 에 쓴다. 읽을 수 없으면 심각 로그만 남기고 메타는 그대로 다시 쓴다. */
    @Override
    public org.bukkit.inventory.ItemStack modifyItemStack(org.bukkit.inventory.ItemStack stack, String arguments) {
        var nms = org.bukkit.craftbukkit.inventory.CraftItemStack.asNMSCopy(stack);
        try {
            var tag = net.minecraft.nbt.TagParser.parseTag(arguments);
            if (!nms.isEmpty()) nms.setTag(tag);
        } catch (Exception ex) {   // 읽기 오류(CommandSyntaxException). 형 이름을 적으면 Brigadier 없는 서버에서 이 클래스가 안 올라간다
            if (ex instanceof RuntimeException r && !(ex instanceof org.domi.furnace.compat.nms.UnsupportedNmsCall)) throw r;
            java.util.logging.Logger.getLogger(CraftMagicNumbers.class.getName()).log(java.util.logging.Level.SEVERE, null, ex);
        }
        stack.setItemMeta(org.bukkit.craftbukkit.inventory.CraftItemStack.getItemMeta(nms));
        return stack;
    }

    @Override
    public com.google.common.collect.Multimap<org.bukkit.attribute.Attribute, org.bukkit.attribute.AttributeModifier> getItemAttributes(
            Material material, org.bukkit.inventory.EquipmentSlot slot) {
        com.google.common.base.Preconditions.checkArgument(getItem(material) != null, "%s is not an item and therefore does not have attributes", material);
        return getDefaultAttributeModifiers(material, slot);
    }

    @Override
    public com.google.common.collect.Multimap<org.bukkit.attribute.Attribute, org.bukkit.attribute.AttributeModifier> getDefaultAttributeModifiers(
            Material material, org.bukkit.inventory.EquipmentSlot slot) {
        var out = com.google.common.collect.ImmutableMultimap.<org.bukkit.attribute.Attribute, org.bukkit.attribute.AttributeModifier>builder();
        getItem(material).getDefaultAttributeModifiers(org.bukkit.craftbukkit.CraftEquipmentSlot.getNMS(slot)).forEach((attribute, m) -> out.put(
                org.bukkit.craftbukkit.attribute.CraftAttributeMap.fromMinecraft(net.minecraft.core.registries.BuiltInRegistries.ATTRIBUTE.getKey(attribute).toString()),
                new org.bukkit.attribute.AttributeModifier(m.getId(), m.getName(), m.getAmount(),
                        org.bukkit.attribute.AttributeModifier.Operation.values()[m.getOperation().toValue()], slot)));
        return out.build();
    }

    @Override
    public boolean isCollidable(Material material) {
        com.google.common.base.Preconditions.checkArgument(material.isBlock(), material + " is not a block");
        return org.domi.furnace.compat.nms.NmsBlockFields.hasCollision(getBlock(material));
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
        return org.domi.furnace.compat.paper.ItemTranslationKeys.of(org.domi.furnace.compat.paper.CompatItems.toFurnace(itemStack));
    }

    @Override
    public String getTranslationKey(org.bukkit.entity.EntityType type) {
        com.google.common.base.Preconditions.checkArgument(type.getName() != null, "Invalid name of EntityType %s for translation key", type);
        return "entity.minecraft." + type.getName();
    }

    @Override
    public String getItemTranslationKey(Material material) { return org.domi.furnace.compat.paper.ItemTranslationKeys.item(material); }

    @Override
    public String getBlockTranslationKey(Material material) { return org.domi.furnace.compat.paper.ItemTranslationKeys.block(material); }

    @Override
    public boolean isValidRepairItemStack(org.bukkit.inventory.ItemStack itemToBeRepaired, org.bukkit.inventory.ItemStack repairMaterial) {
        if (!itemToBeRepaired.getType().isItem() || !repairMaterial.getType().isItem()) return false;
        return f().gameRegistries().isValidRepairItem(itemToBeRepaired.getType().getKey().toString(), repairMaterial.getType().getKey().toString());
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

    /** Paper 1.20.1 은 아이템이 아니어도 늘 BUILDING_BLOCKS 를 준다. */
    @Override
    public org.bukkit.inventory.CreativeCategory getCreativeCategory(Material material) {
        return org.bukkit.inventory.CreativeCategory.BUILDING_BLOCKS;
    }

    @Override
    public String getTimingsServerName() { return "Unknown Server"; }

    @Override
    public void reportTimings() {}

    @Override
    public byte[] processClass(PluginDescriptionFile pdf, String path, byte[] clazz) { return clazz; }

    @Override
    public io.papermc.paper.inventory.ItemRarity getItemRarity(Material material) {
        com.google.common.base.Preconditions.checkArgument(material.isItem(), material + " is not an item, and rarity does not apply to blocks");
        var item = getItem(material);
        return io.papermc.paper.inventory.ItemRarity.values()[item.getRarity(new net.minecraft.world.item.ItemStack(item)).ordinal()];
    }

    @Override
    public io.papermc.paper.inventory.ItemRarity getItemStackRarity(org.bukkit.inventory.ItemStack itemStack) {
        var nms = org.bukkit.craftbukkit.inventory.CraftItemStack.asNMSCopy(itemStack);
        return io.papermc.paper.inventory.ItemRarity.values()[getItem(itemStack.getType()).getRarity(nms).ordinal()];
    }

    @Override
    public org.bukkit.FeatureFlag getFeatureFlag(org.bukkit.NamespacedKey key) {
        com.google.common.base.Preconditions.checkArgument(key != null, "NamespacedKey cannot be null");
        return () -> key;
    }
}
