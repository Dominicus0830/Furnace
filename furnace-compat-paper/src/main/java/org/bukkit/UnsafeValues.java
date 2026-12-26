package org.bukkit;

import org.bukkit.attribute.Attribute;
import org.bukkit.entity.EntityType;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.InvalidPluginException;
import org.bukkit.plugin.PluginDescriptionFile;

/**
 * Bukkit·Paper 의 "내부 값" 창구({@link Bukkit#getUnsafe()}). 실제 구현은 Paper 처럼
 * {@code org.bukkit.craftbukkit.util.CraftMagicNumbers}. 이름·서명은 Paper 1.21.1 API 와 같다.
 *
 * <p>여기 있는 것만 지원한다. 레거시 Material 변환(toLegacy·fromLegacy)·{@code modifyItemStack}·{@code processClass}·
 * 아이템 바이트 직렬화 같은 나머지 멤버는 아직 없어서, 부르면 JVM 이 {@code NoSuchMethodError} 를 낸다
 * (조용히 틀린 값을 주지 않는다).
 */
@Deprecated
public interface UnsafeValues {

    /** Paper: 피해 출처 만들개(DamageSource#builder 가 부른다). */
    org.bukkit.damage.DamageSource.Builder createDamageSourceBuilder(org.bukkit.damage.DamageType damageType);

    /** Paper: 피해 효과(소리)를 직렬화 이름으로 찾는다(hurt·thorns·drowning·burning·poking·freezing), 없으면 null. */
    org.bukkit.damage.DamageEffect getDamageEffect(String key);

    /** Paper: 통계의 점수판 기준 이름(통계 기준 만들기 Criteria.statistic 이 쓴다). */
    String getStatisticCriteriaKey(Statistic statistic);

    /** 이 서버의 저장 데이터 버전(1.21.1 = 3955). adventure-platform 같은 라이브러리가 JSON 형식을 고를 때 쓴다. */
    int getDataVersion();

    /**
     * Paper: 과제 JSON 을 지금 서버에 더하고 bukkit 데이터 팩 폴더에 저장한다. 이미 있는 키면 IllegalArgumentException,
     * 틀린 JSON 이면 JsonSyntaxException·JsonParseException. 더한 과제를 돌려준다.
     */
    org.bukkit.advancement.Advancement loadAdvancement(NamespacedKey key, String advancement);

    /** Paper: loadAdvancement 가 쓴 파일만 지운다(지금 서버의 과제는 그대로, 다음 리로드부터 빠진다). 지웠으면 true. */
    boolean removeAdvancement(NamespacedKey key);

    /** 클라이언트 프로토콜 번호(1.21.1 = 767). Paper API. */
    int getProtocolVersion();

    /**
     * 그 api-version 을 이 서버가 받는가(Paper API): null 이면 false, 서버 API(1.21.1)보다 새로우면 false.
     * 읽을 수 없는 값이면 IllegalArgumentException.
     */
    boolean isSupportedApiVersion(String apiVersion);

    /** 그 플러그인의 api-version 이 서버보다 새로우면 InvalidPluginException("Unsupported API version ..."). */
    void checkSupported(PluginDescriptionFile pdf) throws InvalidPluginException;

    /** 주 월드(오버월드) 레벨 이름 — server.properties 의 level-name. Paper API. */
    String getMainLevelName();

    /** 서버 엔티티와 겹치지 않는 새 엔티티 번호(패킷으로만 보이는 엔티티용). Paper API. */
    int nextEntityId();

    /** 스택의 번역 키(바닐라 Item.getDescriptionId(stack) — 자석 나침반·물약·물약 화살·바탕색 방패는 스택에 따라 다르다). */
    String getTranslationKey(org.bukkit.inventory.ItemStack itemStack);

    /** 엔티티 종류의 번역 키(entity.minecraft.&lt;이름&gt;). 이름이 없는 종류(UNKNOWN)는 IllegalArgumentException. */
    String getTranslationKey(org.bukkit.entity.EntityType type);

    /** 속성의 번역 키(바닐라 Attribute.getDescriptionId). */
    String getTranslationKey(org.bukkit.attribute.Attribute attribute);

    /** 아이템 번역 키(아이템이 아니면 null) = {@link Material#getItemTranslationKey()}. */
    String getItemTranslationKey(Material material);

    /** 블록 번역 키(블록이 아니면 null) = {@link Material#getBlockTranslationKey()}. */
    String getBlockTranslationKey(Material material);

    /** Paper: 옛 데이터 버전의 아이템 이름을 지금 Material 로(서버보다 새 버전이면 IllegalArgumentException). */
    Material getMaterial(String material, int version);

    /** Paper: 아이템을 gzip NBT 바이트로(DataVersion 포함). 공기·null 은 IllegalArgumentException·NullPointerException. */
    byte[] serializeItem(org.bukkit.inventory.ItemStack item);

    /** Paper: {@link #serializeItem} 의 반대(옛 DataVersion 은 올려서 읽는다). */
    org.bukkit.inventory.ItemStack deserializeItem(byte[] data);

    /** Paper: 엔티티를 승객 없이 gzip NBT 바이트로. */
    byte[] serializeEntity(org.bukkit.entity.Entity entity);

    default org.bukkit.entity.Entity deserializeEntity(byte[] data, World world) { return deserializeEntity(data, world, false); }

    /** Paper: 월드에 넣지 않은 새 엔티티(preserveUUID 가 거짓이면 UUID 를 새로 정한다). */
    org.bukkit.entity.Entity deserializeEntity(byte[] data, World world, boolean preserveUUID);

    /** Paper: 아이템을 바닐라 ItemStack.CODEC 의 JSON 꼴로(+DataVersion). CustomData 는 SNBT 문자열. 빈 스택이면 IllegalArgumentException. */
    com.google.gson.JsonObject serializeItemAsJson(org.bukkit.inventory.ItemStack itemStack);

    /** Paper: {@link #serializeItemAsJson} 의 반대(옛 DataVersion 이면 고쳐 읽는다). 읽을 수 없으면 IllegalArgumentException. */
    org.bukkit.inventory.ItemStack deserializeItemFromJson(com.google.gson.JsonObject data) throws IllegalArgumentException;

    /** Paper: 그 칸의 바이옴 키(월드는 흔든 값). */
    NamespacedKey getBiomeKey(RegionAccessor accessor, int x, int y, int z);

    /** Paper 1.21.3: 열거에 없는 바이옴을 뜻하는 값. */
    default org.bukkit.block.Biome getCustomBiome() { return org.bukkit.block.Biome.CUSTOM; }

    /** Paper: 명령 아이템 문법(아이템[컴포넌트=값])의 컴포넌트를 stack 에 덧붙이고 그 stack 을 돌려준다. 읽을 수 없으면 오류 로그만 남긴다. */
    org.bukkit.inventory.ItemStack modifyItemStack(org.bukkit.inventory.ItemStack stack, String arguments);

    /** Paper: 재료의 그 칸 기본 속성 수정자. 아이템이 아니면 IllegalArgumentException. */
    com.google.common.collect.Multimap<org.bukkit.attribute.Attribute, org.bukkit.attribute.AttributeModifier> getDefaultAttributeModifiers(
            Material material, org.bukkit.inventory.EquipmentSlot slot);

    /** Paper: 키로 그 칸 바이옴을 바꾼다. 없는 키는 IllegalStateException. */
    void setBiomeKey(RegionAccessor accessor, int x, int y, int z, NamespacedKey biomeKey);

    /** Paper: 그 엔티티 종류에 기본 속성이 있는가(살아 있는 엔티티). 모르는 키는 기본 종류(돼지)로 본다(Paper DefaultedRegistry 그대로). */
    boolean hasDefaultEntityAttributes(NamespacedKey entityKey);

    /** Paper: 그 엔티티 종류의 기본 속성(바꿀 수 없는 보기). 없으면 IllegalArgumentException. */
    org.bukkit.attribute.Attributable getDefaultEntityAttributes(NamespacedKey entityKey);

    /** 빈 스택(공기, 개수 0). */
    org.bukkit.inventory.ItemStack createEmptyStack();

    /** 이 재료로 이 아이템을 모루에서 고칠 수 있는가(바닐라 Item.isValidRepairItem). 둘 중 하나가 아이템이 아니면 false. */
    boolean isValidRepairItemStack(org.bukkit.inventory.ItemStack itemToBeRepaired, org.bukkit.inventory.ItemStack repairMaterial);

    /** Paper: 아이템 설명 줄(바닐라 ItemStack.getTooltipLines) — 고급·창작 표시는 tooltipContext, player 는 보는 플레이어(null 가능). */
    java.util.List<net.kyori.adventure.text.Component> computeTooltipLines(org.bukkit.inventory.ItemStack itemStack,
            io.papermc.paper.inventory.tooltip.TooltipContext tooltipContext, org.bukkit.entity.Player player);

    /** Adventure 기본 JSON 직렬기(GsonComponentSerializer.gson()). */
    net.kyori.adventure.text.serializer.gson.GsonComponentSerializer gsonComponentSerializer();

    /** 1.16 이전 클라이언트용 색 줄임 JSON 직렬기(GsonComponentSerializer.colorDownsamplingGson()). */
    net.kyori.adventure.text.serializer.gson.GsonComponentSerializer colorDownsamplingGsonComponentSerializer();

    /** § 색 코드 직렬기(LegacyComponentSerializer.legacySection()). */
    net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer legacyComponentSerializer();

    /** 글자만 뽑는 직렬기(PlainTextComponentSerializer.plainText()). */
    net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer plainTextSerializer();

    /** Paper: 글 안의 선택자·점수·NBT 를 보내는 쪽(context)의 자리·권한으로 풀어 쓴다(바닐라 ComponentUtils.updateForEntity). 명령 오류는 IOException. */
    net.kyori.adventure.text.Component resolveWithContext(net.kyori.adventure.text.Component component, org.bukkit.command.CommandSender context,
                                                          org.bukkit.entity.Entity scoreboardSubject, boolean bypassPermissions) throws java.io.IOException;

    /** Paper 내부: JavaPlugin 의 수명주기 관리자를 만든다(registrationCheck 가 false 면 등록을 거부). */
    io.papermc.paper.plugin.lifecycle.event.LifecycleEventManager<org.bukkit.plugin.Plugin> createPluginLifecycleEventManager(
            org.bukkit.plugin.java.JavaPlugin plugin, java.util.function.BooleanSupplier registrationCheck);

    /** Paper 평탄기(번역 키는 서버 언어 en_us 로 푼다). */
    net.kyori.adventure.text.flattener.ComponentFlattener componentFlattener();

    /** Paper 의 평문 직렬기(위 평탄기를 쓴다). */
    @Deprecated
    net.kyori.adventure.text.serializer.plain.PlainComponentSerializer plainComponentSerializer();

    /** Paper timings.server-name 설정(기본 "Unknown Server"). Furnace 에는 timings 설정이 없어 늘 기본값이다. */
    String getTimingsServerName();

    /** Paper: timings 보고서 만들기. timings 는 Paper 기본값처럼 꺼져 있어 보낼 것이 없다. */
    void reportTimings();

    /** Paper: 옛 이름(마법부여 등)을 지금 이름으로 바꾼다. 지금 API 판이라 이름은 그대로다. */
    String get(Class<?> aClass, String value);

    /** Paper: 레지스트리에서 키로 값을 찾는다(없으면 null). */
    <T extends org.bukkit.Keyed> T get(org.bukkit.Registry<T> registry, NamespacedKey namespacedKey);

    /** Paper: 플러그인 클래스 바이트를 올리기 전에 옛 API 호출을 지금 것으로 바꾼다. Furnace 는 올릴 때 바꾸지 않아 그대로 돌려준다. */
    byte[] processClass(PluginDescriptionFile pdf, String path, byte[] clazz);

    /** Paper: 아이템의 창작 모드 분류(아이템이 아니면 null). 1.21.1 Paper 는 모든 아이템을 BUILDING_BLOCKS 로 돌려준다. */
    @Deprecated
    org.bukkit.inventory.CreativeCategory getCreativeCategory(Material material);

    /** Paper: 레지스트리 태그(엔티티 종류·유체만 지원). 없는 태그면 null, 다른 레지스트리면 UnsupportedOperationException. */
    <A extends org.bukkit.Keyed, M> io.papermc.paper.registry.tag.Tag<A> getTag(io.papermc.paper.registry.tag.TagKey<A> tagKey);

    /** Paper: 그 엔티티 종류의 스폰 알 색(layer 0 배경, 그 밖 점). 스폰 알이 없는 종류면 null. */
    @org.jetbrains.annotations.Nullable org.bukkit.Color getSpawnEggLayerColor(org.bukkit.entity.EntityType entityType, int layer);

    /** Paper: 물약 종류의 내부 값(레지스트리에 없는 키면 NoSuchElementException). */
    org.bukkit.potion.PotionType.InternalPotionData getInternalPotionData(NamespacedKey key);

    /** Paper: 버전 확인기(기본은 아무 일도 못 하는 더미). */
    default com.destroystokyo.paper.util.VersionFetcher getVersionFetcher() {
        return new com.destroystokyo.paper.util.VersionFetcher.DummyVersionFetcher();
    }

    // ---- 옛(1.13 전) 재료 변환. Furnace 의 Material 에는 LEGACY_ 상수가 없어 지금 상수는 그대로 돌려준다(Paper 가 "옛 상수가 아니면 그대로"인 것과 같다).

    Material toLegacy(Material material);

    Material fromLegacy(Material material);

    Material fromLegacy(org.bukkit.material.MaterialData material);

    Material fromLegacy(org.bukkit.material.MaterialData material, boolean itemPriority);

    org.bukkit.block.data.BlockData fromLegacy(Material material, byte data);

    @Deprecated(forRemoval = true)
    static boolean isLegacyPlugin(org.bukkit.plugin.Plugin plugin) {
        return !Bukkit.getUnsafe().isSupportedApiVersion(plugin.getDescription().getAPIVersion());
    }



    byte[] serializeEntity(org.bukkit.entity.Entity entity, io.papermc.paper.entity.EntitySerializationFlag... serializationFlags);

    org.bukkit.entity.Entity deserializeEntity(byte[] data, org.bukkit.World world, boolean preserveUUID, boolean preservePassengers);

    <B extends org.bukkit.Keyed> B get(io.papermc.paper.registry.RegistryKey<B> registry, org.bukkit.NamespacedKey key);
}
