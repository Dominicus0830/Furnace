// 게임 동기화 레지스트리 보기와 마법부여 끄기. Furnace.server().gameRegistries() 로 얻는다.
// 항목 순서는 클라이언트가 받는 번호 순서다(시작 때 고정). 항목을 더하는 것은 부트스트랩 훅(LifecycleEvents.GAME_REGISTRIES)으로만 된다.
// 마법부여 끄기(불만 표 32번): 꺼진 마법부여는 마법 부여대·전리품(낚시·상자의 무작위 마법부여)·마법 부여 제공자(몹·습격자 장비)·
// 주민 거래에서 새로 나오지 않는다.
// 이미 붙은 아이템, /enchant, 모루 합치기, 전리품의 set_enchantments(명시한 것)는 그대로이고, 레지스트리에서도 빠지지 않는다.
// 다시 켜면 곧바로 원래대로 돌아간다. 서버 설정 furnace.properties 의 enchantments.disabled 로도 끌 수 있다.
// 플러그인이 끈 것은 그 플러그인이 꺼지면 풀린다. 아무 스레드에서 불러도 된다.
package org.domi.furnace.api.registry;

import java.util.List;
import java.util.Set;
import org.domi.furnace.api.plugin.FurnacePlugin;

public interface GameRegistries {

    String ENCHANTMENT = "minecraft:enchantment";
    String WOLF_VARIANT = "minecraft:wolf_variant";
    String PAINTING_VARIANT = "minecraft:painting_variant";
    String BANNER_PATTERN = "minecraft:banner_pattern";
    String TRIM_MATERIAL = "minecraft:trim_material";
    String TRIM_PATTERN = "minecraft:trim_pattern";
    String JUKEBOX_SONG = "minecraft:jukebox_song";

    /**
     * 아이템 종류("minecraft:diamond_sword")의 기본 속성 수정자(Paper CraftItemType#getDefaultAttributeModifiers): 원형 attribute_modifiers 컴포넌트,
     * 비었으면 코드 기본값(Item.getDefaultAttributeModifiers — 1.21.1 방어구). 모르는 아이템이면 빈 목록.
     */
    default List<org.domi.furnace.api.item.AttributeModifiers.Entry> defaultItemAttributeModifiers(String item) {
        throw new UnsupportedOperationException("defaultItemAttributeModifiers");
    }

    /** 아이템 종류의 기본 rarity 컴포넌트 이름(common·uncommon·rare·epic). 컴포넌트가 없거나 모르는 아이템이면 null (Paper CraftItemType#getItemRarity). */
    default String defaultItemRarity(String item) { throw new UnsupportedOperationException("defaultItemRarity"); }

    /**
     * 상태 효과("minecraft:speed")가 거는 속성 수정자(바닐라 MobEffects 정의의 addAttributeModifier 줄, 선언 순서). 수정자가 없는 효과·모르는 효과면 빈 목록.
     * NMS 호환 MobEffect.attributeModifiers 가 이 값으로 채워진다. 아무 스레드에서 불러도 된다.
     */
    default List<EffectAttributeModifier> mobEffectAttributeModifiers(String effect) { throw new UnsupportedOperationException("mobEffectAttributeModifiers"); }

    /** 그 레지스트리의 항목 id(클라 번호 순). 모르는 레지스트리면 빈 목록. */
    List<String> entries(String registry);

    default boolean contains(String registry, String key) { return entries(registry).contains(key); }

    /**
     * 내장 레지스트리(데이터 팩이 바꾸지 않는 것: minecraft:block·minecraft:item·minecraft:entity_type 등)의 항목 id, 바닐라 1.21.1 번호 순.
     * 모르는 레지스트리·동기화 레지스트리면 빈 목록. 번호는 버전마다 바뀌므로 저장하지 않는다(NMS 호환용).
     */
    default List<String> builtIn(String registry) { throw new UnsupportedOperationException("builtIn"); }

    /**
     * 엔티티 종류("minecraft:pig")의 기본 속성(바닐라 DefaultAttributes): 속성 이름 → 기본값(속성 레지스트리 순, 읽기 전용).
     * 기본 속성이 없는 종류(살아 있지 않은 엔티티)나 모르는 종류면 null.
     */
    default java.util.Map<String, Double> defaultEntityAttributes(String entityType) { throw new UnsupportedOperationException("defaultEntityAttributes"); }

    /**
     * 지금 걸린 태그 id(데이터 팩 리로드 뒤 값, 예: minecraft:logs). 클라에 태그를 보내는 레지스트리(블록·아이템·유체·엔티티 종류·바이옴·게임 이벤트 등)만
     * 다룬다. 그 밖의 레지스트리면 빈 집합이다.
     */
    default Set<String> tags(String registry) { throw new UnsupportedOperationException("tags"); }

    /**
     * 클라에 보내는 태그 표 그대로(바닐라 {@code ClientboundUpdateTagsPacket} 내용): 레지스트리 → 태그 → 항목 번호(클라 번호). 순서는 보내는 순서,
     * 읽기 전용 사본. 데이터 팩 리로드 뒤엔 새 표.
     */
    default java.util.Map<String, java.util.Map<String, int[]>> networkTags() { throw new UnsupportedOperationException("networkTags"); }

    /** 태그의 항목 id(태그 안의 태그는 풀어서, 태그 파일 순). 없는 태그면 empty. */
    default java.util.Optional<List<String>> tag(String registry, String tag) { throw new UnsupportedOperationException("tag"); }

    /** entry 가 태그에 들어 있는가. 없는 태그·모르는 항목이면 거짓. 블록마다 불러도 되게 가볍다. */
    default boolean isTagged(String registry, String tag, String entry) { throw new UnsupportedOperationException("isTagged"); }

    /**
     * 그 블록이 만드는 블록 엔티티 종류 id(바닐라 1.21.1 BlockEntityType 의 유효 블록 표. 예를 들어 minecraft:oak_sign 은 minecraft:sign,
     * minecraft:moving_piston 은 minecraft:piston 이다). 블록 엔티티가 없는 블록·모르는 블록이면 null. 아무 스레드에서 불러도 된다.
     */
    default String blockEntityType(String block) { throw new UnsupportedOperationException("blockEntityType"); }

    /** 바이옴의 그 칸 온도(바닐라 Biome.getTemperature(pos) — 높이 보정·frozen 잡음 포함). 모르는 바이옴은 평원 같은 기본값. 아무 스레드. */
    default float biomeTemperature(String biome, int x, int y, int z) { throw new UnsupportedOperationException("biomeTemperature"); }

    /** 바이옴의 강수량(바닐라 Biome.ClimateSettings.downfall). 모르는 바이옴은 평원 같은 기본값. 아무 스레드. */
    default float biomeDownfall(String biome) { throw new UnsupportedOperationException("biomeDownfall"); }

    /** 그 아이템("minecraft:coal")을 화로 연료로 넣었을 때 타는 틱(연료가 아니면 0). 바닐라 AbstractFurnaceBlockEntity 연료 표와 같다. */
    default int fuelBurnTime(String item) { throw new UnsupportedOperationException("fuelBurnTime"); }

    /** 그 아이템을 퇴비통에 넣었을 때 단계가 오를 확률(0~1). 퇴비가 안 되는 아이템·모르는 아이템이면 -1. 바닐라 ComposterBlock 표와 같다. */
    default float compostChance(String item) { throw new UnsupportedOperationException("compostChance"); }

    /** 아이템 tool 을 재료 repair 로 모루에서 고칠 수 있는가(바닐라 Item.isValidRepairItem — 도구 티어·갑옷 재질·겉날개·철퇴·방패·늑대 갑옷). 모르는 아이템이면 false. */
    default boolean isValidRepairItem(String tool, String repair) { throw new UnsupportedOperationException("isValidRepairItem"); }

    /** 그 엔티티 종류("minecraft:pig")의 스폰 알 색 RGB(바닐라 SpawnEggItem.getColor — layer 0 은 배경, 그 밖은 점). 스폰 알이 없는 종류면 -1. */
    default int spawnEggColor(String entityType, int layer) { throw new UnsupportedOperationException("spawnEggColor"); }

    /** 그 상태 효과("minecraft:speed")의 색 RGB(바닐라 MobEffect.getColor, 0xRRGGBB). 모르는 효과면 -1. */
    default int mobEffectColor(String effect) { throw new UnsupportedOperationException("mobEffectColor"); }

    /** 그 스택을 쓰는(먹기·당기기·막기 …) 최대 틱(바닐라 ItemStack.getUseDuration — 음식 eat_seconds×20, 활 72000, 쇠뇌 장전+3 등). 못 쓰는 아이템은 0. */
    default int itemUseDuration(org.domi.furnace.api.item.ItemStack stack) { throw new UnsupportedOperationException("itemUseDuration"); }

    /**
     * 스택의 표시 이름(바닐라 ItemStack.getDisplayName): 대괄호로 감싼 이름(붙인 이름이면 기울임), 빈 스택이 아니면 희귀도 색과 show_item 호버.
     * 이름은 custom_name → item_name → 아이템 이름(이름 있는 플레이어 머리·제목 있는 다 쓴 책·스택에 따라 다른 번역 키).
     */
    default org.domi.furnace.api.text.Text itemDisplayName(org.domi.furnace.api.item.ItemStack stack) { throw new UnsupportedOperationException("itemDisplayName"); }

    /** 대괄호·희귀도 색 없는 이름(바닐라 ItemStack.getHoverName): custom_name → 책 제목 → item_name → 아이템 이름. */
    default org.domi.furnace.api.text.Text itemHoverName(org.domi.furnace.api.item.ItemStack stack) { throw new UnsupportedOperationException("itemHoverName"); }

    /**
     * 월드젠 레지스트리(minecraft:worldgen/configured_feature · placed_feature · structure)의 항목 id 별 연결 정보(id 순). NMS 호환용.
     * configured_feature·structure 는 그 항목의 "type"(예: minecraft:tree), placed_feature 는 가리키는 configured_feature id(안에 직접 적었으면 빈 문자열).
     * 모르는 레지스트리면 빈 맵.
     */
    default java.util.Map<String, String> worldgen(String registry) { throw new UnsupportedOperationException("worldgen"); }

    /**
     * 월드젠 항목 하나의 JSON 글 — 서버 생성기가 장식·카버에 쓰는 내장 데이터 그대로(레지스트리 minecraft:worldgen/biome · configured_feature ·
     * placed_feature · configured_carver · structure · structure_set · processor_list · template_pool). 없는 항목·모르는 레지스트리면 empty. NMS 호환용(바이옴 생성 설정·배치 조건).
     */
    default java.util.Optional<String> worldgenJson(String registry, String id) { throw new UnsupportedOperationException("worldgenJson"); }

    /**
     * 늑대 변종(minecraft:wolf_variant) 항목의 정의. 데이터 팩·플러그인이 낸 정의, 바닐라 항목은 바닐라 값. 레지스트리에 없는 키면 empty.
     * biomes 는 정의에 적힌 꼴 그대로다(태그면 "#…" 하나). NMS 호환용.
     */
    default java.util.Optional<WolfVariant> wolfVariant(String key) { throw new UnsupportedOperationException("wolfVariant"); }

    /** 그림 변종(minecraft:painting_variant) 항목의 정의. 레지스트리에 없는 키면 empty. NMS 호환용. */
    default java.util.Optional<PaintingVariant> paintingVariant(String key) { throw new UnsupportedOperationException("paintingVariant"); }

    /** 피해 형식(minecraft:damage_type) 항목의 정의. 레지스트리에 없는 키면 empty. NMS 호환용. */
    default java.util.Optional<DamageType> damageType(String key) { throw new UnsupportedOperationException("damageType"); }

    /**
     * 마법부여(minecraft:enchantment) 항목의 정의(효과 빼고). 데이터 팩·플러그인이 낸 정의, 바닐라 항목은 바닐라 내장 팩 값. 레지스트리에 없는 키면 empty.
     * 항목 묶음은 정의에 적힌 꼴 그대로다(태그면 "#…" 하나). 앞 항목이 없으면 primaryItems 는 null. NMS·Bukkit 호환용.
     */
    default java.util.Optional<EnchantmentDefinition> enchantment(String key) { throw new UnsupportedOperationException("enchantment"); }

    /**
     * 데이터 팩 레지스트리 항목의 정의 JSON 그대로(바닐라 내장 팩·데이터 팩·플러그인이 낸 것, 예: 마법부여의 "effects" 까지). 레지스트리에 없는 키·정의 없는
     * 레지스트리면 empty. 바닐라 코덱으로 다시 읽는 NMS 호환용이다 — 플러그인은 형식이 정해진 메서드(enchantment 등)를 쓴다.
     */
    default java.util.Optional<String> definitionJson(String registry, String key) { throw new UnsupportedOperationException("definitionJson"); }

    /** 항목을 낸 곳: "vanilla", 데이터 팩 id(예: "file/mypack"), "plugin:<이름>". 없거나 내장 목록이면 empty. */
    java.util.Optional<String> source(String registry, String key);

    /** 마법부여를 끈다(owner 몫으로). 레지스트리에 없는 키면 IllegalArgumentException. */
    void disableEnchantment(FurnacePlugin owner, String key);

    /** owner 가 끈 것을 푼다(설정이나 다른 플러그인이 끈 것은 그대로). 풀린 게 있으면 true. */
    boolean enableEnchantment(FurnacePlugin owner, String key);

    boolean isEnchantmentDisabled(String key);

    /** 지금 꺼진 마법부여(이름 순). */
    Set<String> disabledEnchantments();
}
