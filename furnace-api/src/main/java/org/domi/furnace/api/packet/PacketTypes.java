// 마인크래프트 play 단계 패킷 종류 전체(서버가 아는 모든 패킷). 이름은 바닐라 패킷 이름이며 버전이 바뀌어도 그대로 쓴다.
//
// 타입 레코드가 있는 종류는 레코드로, 나머지는 GenericPacket(이름 붙은 필드)으로 읽고 바꾼다.
// 서버가 그 버전에서 풀지 못하는 종류는 관찰과 취소만 된다(PacketService.isReadable).
// 이 목록에 있어도 실행 중인 서버 버전에 없는 패킷이면 PacketService.isSupported 가 false 다.
//
// 바닐라의 이동 패킷 넷(move_player_pos·_pos_rot·_rot·_status_only)은 MOVE_PLAYER 하나로 묶었다. 보낼 때 알맞은 것을 골라 보낸다.
package org.domi.furnace.api.packet;

import org.domi.furnace.api.packet.clientbound.ClientboundAddEntityPacket;
import org.domi.furnace.api.packet.clientbound.ClientboundCommandSuggestionsPacket;
import org.domi.furnace.api.packet.clientbound.ClientboundCommandsPacket;
import org.domi.furnace.api.packet.clientbound.ClientboundLightUpdatePacket;
import org.domi.furnace.api.packet.clientbound.ClientboundLevelChunkWithLightPacket;
import org.domi.furnace.api.packet.clientbound.ClientboundChunksBiomesPacket;
import org.domi.furnace.api.packet.clientbound.ClientboundMapItemDataPacket;
import org.domi.furnace.api.packet.clientbound.ClientboundMerchantOffersPacket;
import org.domi.furnace.api.packet.clientbound.ClientboundRecipePacket;
import org.domi.furnace.api.packet.clientbound.ClientboundUpdateRecipesPacket;
import org.domi.furnace.api.packet.clientbound.ClientboundUpdateTagsPacket;
import org.domi.furnace.api.packet.clientbound.ClientboundUpdateAdvancementsPacket;
import org.domi.furnace.api.packet.clientbound.ClientboundPlayerInfoRemovePacket;
import org.domi.furnace.api.packet.clientbound.ClientboundPlayerInfoUpdatePacket;
import org.domi.furnace.api.packet.clientbound.ClientboundSetEntityDataPacket;
import org.domi.furnace.api.packet.clientbound.ClientboundAnimatePacket;
import org.domi.furnace.api.packet.clientbound.ClientboundDamageEventPacket;
import org.domi.furnace.api.packet.clientbound.ClientboundContainerSetContentPacket;
import org.domi.furnace.api.packet.clientbound.ClientboundCustomReportDetailsPacket;
import org.domi.furnace.api.packet.clientbound.ClientboundServerLinksPacket;
import org.domi.furnace.api.packet.clientbound.ClientboundResourcePackPushPacket;
import org.domi.furnace.api.packet.clientbound.ClientboundPlaceGhostRecipePacket;
import org.domi.furnace.api.packet.clientbound.ClientboundLoginPacket;
import org.domi.furnace.api.packet.clientbound.ClientboundRespawnPacket;
import org.domi.furnace.api.packet.clientbound.ClientboundPlayerAbilitiesPacket;
import org.domi.furnace.api.packet.clientbound.ClientboundStopSoundPacket;
import org.domi.furnace.api.packet.clientbound.ClientboundPongResponsePacket;
import org.domi.furnace.api.packet.clientbound.ClientboundDebugSamplePacket;
import org.domi.furnace.api.packet.clientbound.ClientboundResourcePackPopPacket;
import org.domi.furnace.api.packet.clientbound.ClientboundSelectAdvancementsTabPacket;
import org.domi.furnace.api.packet.clientbound.ClientboundTransferPacket;
import org.domi.furnace.api.packet.clientbound.ClientboundStartConfigurationPacket;
import org.domi.furnace.api.packet.clientbound.ClientboundCookieRequestPacket;
import org.domi.furnace.api.packet.clientbound.ClientboundStoreCookiePacket;
import org.domi.furnace.api.packet.clientbound.ClientboundTagQueryPacket;
import org.domi.furnace.api.packet.clientbound.ClientboundBlockEntityDataPacket;
import org.domi.furnace.api.packet.clientbound.ClientboundPlayerLookAtPacket;
import org.domi.furnace.api.packet.clientbound.ClientboundServerDataPacket;
import org.domi.furnace.api.packet.clientbound.ClientboundExplodePacket;
import org.domi.furnace.api.packet.clientbound.ClientboundSectionBlocksUpdatePacket;
import org.domi.furnace.api.packet.clientbound.ClientboundPlayerPositionPacket;
import org.domi.furnace.api.packet.clientbound.ClientboundSoundEntityPacket;
import org.domi.furnace.api.packet.clientbound.ClientboundBlockUpdatePacket;
import org.domi.furnace.api.packet.clientbound.ClientboundClearTitlesPacket;
import org.domi.furnace.api.packet.clientbound.ClientboundCustomPayloadPacket;
import org.domi.furnace.api.packet.clientbound.ClientboundDisconnectPacket;
import org.domi.furnace.api.packet.clientbound.ClientboundRemoveEntitiesPacket;
import org.domi.furnace.api.packet.clientbound.ClientboundRotateHeadPacket;
import org.domi.furnace.api.packet.clientbound.ClientboundSetActionBarTextPacket;
import org.domi.furnace.api.packet.clientbound.ClientboundSetEntityMotionPacket;
import org.domi.furnace.api.packet.clientbound.ClientboundSetSubtitleTextPacket;
import org.domi.furnace.api.packet.clientbound.ClientboundSetTimePacket;
import org.domi.furnace.api.packet.clientbound.ClientboundSetTitleTextPacket;
import org.domi.furnace.api.packet.clientbound.ClientboundSetTitlesAnimationPacket;
import org.domi.furnace.api.packet.clientbound.ClientboundSoundPacket;
import org.domi.furnace.api.packet.clientbound.ClientboundSystemChatPacket;
import org.domi.furnace.api.packet.clientbound.ClientboundTeleportEntityPacket;
import org.domi.furnace.api.packet.serverbound.ServerboundChatCommandPacket;
import org.domi.furnace.api.packet.serverbound.ServerboundChatPacket;
import org.domi.furnace.api.packet.serverbound.ServerboundClientCommandPacket;
import org.domi.furnace.api.packet.serverbound.ServerboundClientInformationPacket;
import org.domi.furnace.api.packet.serverbound.ServerboundCustomPayloadPacket;
import org.domi.furnace.api.packet.serverbound.ServerboundInteractPacket;
import org.domi.furnace.api.packet.serverbound.ServerboundMovePlayerPacket;
import org.domi.furnace.api.packet.serverbound.ServerboundPlayerActionPacket;
import org.domi.furnace.api.packet.serverbound.ServerboundPlayerCommandPacket;
import org.domi.furnace.api.packet.serverbound.ServerboundSetCarriedItemPacket;
import org.domi.furnace.api.packet.serverbound.ServerboundSignUpdatePacket;
import org.domi.furnace.api.packet.serverbound.ServerboundSwingPacket;
import org.domi.furnace.api.packet.serverbound.ServerboundUseItemOnPacket;
import org.domi.furnace.api.packet.serverbound.ServerboundUseItemPacket;
import org.domi.furnace.api.packet.clientbound.ClientboundSetScorePacket;
import org.domi.furnace.api.packet.clientbound.ClientboundResetScorePacket;
import org.domi.furnace.api.packet.clientbound.ClientboundSetDisplayObjectivePacket;
import org.domi.furnace.api.packet.clientbound.ClientboundSetObjectivePacket;
import org.domi.furnace.api.packet.clientbound.ClientboundSetPlayerTeamPacket;
import org.domi.furnace.api.packet.clientbound.ClientboundBossEventPacket;
import org.domi.furnace.api.packet.clientbound.ClientboundLevelParticlesPacket;
import org.domi.furnace.api.packet.clientbound.ClientboundMoveEntityPosPacket;
import org.domi.furnace.api.packet.clientbound.ClientboundMoveEntityPosRotPacket;
import org.domi.furnace.api.packet.clientbound.ClientboundMoveEntityRotPacket;
import org.domi.furnace.api.packet.clientbound.ClientboundSetEntityLinkPacket;
import org.domi.furnace.api.packet.clientbound.ClientboundProjectilePowerPacket;
import org.domi.furnace.api.packet.clientbound.ClientboundSetHeldSlotPacket;
import org.domi.furnace.api.packet.clientbound.ClientboundSetChunkCacheCenterPacket;
import org.domi.furnace.api.packet.clientbound.ClientboundSetChunkCacheRadiusPacket;
import org.domi.furnace.api.packet.clientbound.ClientboundSetSimulationDistancePacket;
import org.domi.furnace.api.packet.clientbound.ClientboundCooldownPacket;
import org.domi.furnace.api.packet.clientbound.ClientboundTickingStatePacket;
import org.domi.furnace.api.packet.clientbound.ClientboundTickingStepPacket;
import org.domi.furnace.api.packet.clientbound.ClientboundHorseScreenOpenPacket;
import org.domi.furnace.api.packet.clientbound.ClientboundContainerSetDataPacket;
import org.domi.furnace.api.packet.clientbound.ClientboundChunkBatchStartPacket;
import org.domi.furnace.api.packet.clientbound.ClientboundChunkBatchFinishedPacket;
import org.domi.furnace.api.packet.clientbound.ClientboundPlayerCombatEnterPacket;
import org.domi.furnace.api.packet.clientbound.ClientboundPlayerCombatEndPacket;
import org.domi.furnace.api.packet.clientbound.ClientboundPlayerCombatKillPacket;
import org.domi.furnace.api.packet.clientbound.ClientboundMoveVehiclePacket;
import org.domi.furnace.api.packet.clientbound.ClientboundAwardStatsPacket;
import org.domi.furnace.api.packet.clientbound.ClientboundDeleteChatPacket;
import org.domi.furnace.api.packet.clientbound.ClientboundDisguisedChatPacket;
import org.domi.furnace.api.packet.clientbound.ClientboundCustomChatCompletionsPacket;
import org.domi.furnace.api.packet.clientbound.ClientboundPlayerChatPacket;
import org.domi.furnace.api.packet.clientbound.ClientboundBlockChangedAckPacket;
import org.domi.furnace.api.packet.clientbound.ClientboundKeepAlivePacket;
import org.domi.furnace.api.packet.clientbound.ClientboundPingPacket;
import org.domi.furnace.api.packet.clientbound.ClientboundForgetLevelChunkPacket;
import org.domi.furnace.api.packet.clientbound.ClientboundOpenBookPacket;
import org.domi.furnace.api.packet.clientbound.ClientboundChangeDifficultyPacket;
import org.domi.furnace.api.packet.clientbound.ClientboundBlockDestructionPacket;
import org.domi.furnace.api.packet.clientbound.ClientboundEntityEventPacket;
import org.domi.furnace.api.packet.clientbound.ClientboundGameEventPacket;
import org.domi.furnace.api.packet.clientbound.ClientboundHurtAnimationPacket;
import org.domi.furnace.api.packet.clientbound.ClientboundSetHealthPacket;
import org.domi.furnace.api.packet.clientbound.ClientboundTabListPacket;
import org.domi.furnace.api.packet.clientbound.ClientboundUpdateMobEffectPacket;
import org.domi.furnace.api.packet.clientbound.ClientboundRemoveMobEffectPacket;
import org.domi.furnace.api.packet.clientbound.ClientboundTakeItemEntityPacket;
import org.domi.furnace.api.packet.clientbound.ClientboundOpenSignEditorPacket;
import org.domi.furnace.api.packet.clientbound.ClientboundBlockEventPacket;
import org.domi.furnace.api.packet.clientbound.ClientboundLevelEventPacket;
import org.domi.furnace.api.packet.clientbound.ClientboundSetPassengersPacket;
import org.domi.furnace.api.packet.clientbound.ClientboundSetDefaultSpawnPositionPacket;
import org.domi.furnace.api.packet.clientbound.ClientboundContainerSetSlotPacket;
import org.domi.furnace.api.packet.clientbound.ClientboundOpenScreenPacket;
import org.domi.furnace.api.packet.clientbound.ClientboundSetExperiencePacket;
import org.domi.furnace.api.packet.clientbound.ClientboundSetEquipmentPacket;
import org.domi.furnace.api.packet.clientbound.ClientboundUpdateAttributesPacket;
import org.domi.furnace.api.packet.clientbound.ClientboundSetBorderSizePacket;
import org.domi.furnace.api.packet.clientbound.ClientboundSetBorderCenterPacket;
import org.domi.furnace.api.packet.clientbound.ClientboundSetBorderLerpSizePacket;
import org.domi.furnace.api.packet.clientbound.ClientboundSetBorderWarningDistancePacket;
import org.domi.furnace.api.packet.clientbound.ClientboundSetBorderWarningDelayPacket;
import org.domi.furnace.api.packet.clientbound.ClientboundInitializeBorderPacket;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class PacketTypes {

    private PacketTypes() {}

    private static final Map<String, PacketType<?>> CLIENTBOUND_BY_NAME = new LinkedHashMap<>();
    private static final Map<String, PacketType<?>> SERVERBOUND_BY_NAME = new LinkedHashMap<>();

    /** 서버에서 클라이언트로 가는 패킷. */
    public static final class Clientbound {

        private Clientbound() {}

        private static <P extends Packet> PacketType<P> typed(String name, Class<P> c) { return register(PacketDirection.CLIENTBOUND, name, c); }

        private static PacketType<GenericPacket> generic(String name) { return register(PacketDirection.CLIENTBOUND, name, GenericPacket.class); }

        private static <P extends FieldBacked> PacketType<P> fields(String name, Class<P> c, java.util.function.Function<PacketStruct, P> of) {
            return register(PacketDirection.CLIENTBOUND, name, c, of);
        }

        public static final PacketType<GenericPacket> BUNDLE_DELIMITER = generic("bundle_delimiter");
        public static final PacketType<ClientboundAddEntityPacket> ADD_ENTITY = typed("add_entity", ClientboundAddEntityPacket.class);
        public static final PacketType<ClientboundAnimatePacket> ANIMATE = typed("animate", ClientboundAnimatePacket.class);
        public static final PacketType<ClientboundAwardStatsPacket> AWARD_STATS = fields("award_stats", ClientboundAwardStatsPacket.class, ClientboundAwardStatsPacket::of);
        public static final PacketType<ClientboundBlockChangedAckPacket> BLOCK_CHANGED_ACK = fields("block_changed_ack", ClientboundBlockChangedAckPacket.class, ClientboundBlockChangedAckPacket::of);
        public static final PacketType<ClientboundBlockDestructionPacket> BLOCK_DESTRUCTION = fields("block_destruction", ClientboundBlockDestructionPacket.class, ClientboundBlockDestructionPacket::of);
        public static final PacketType<ClientboundBlockEntityDataPacket> BLOCK_ENTITY_DATA = fields("block_entity_data", ClientboundBlockEntityDataPacket.class, ClientboundBlockEntityDataPacket::of);
        public static final PacketType<ClientboundBlockEventPacket> BLOCK_EVENT = fields("block_event", ClientboundBlockEventPacket.class, ClientboundBlockEventPacket::of);
        public static final PacketType<ClientboundBlockUpdatePacket> BLOCK_UPDATE = typed("block_update", ClientboundBlockUpdatePacket.class);
        public static final PacketType<ClientboundBossEventPacket> BOSS_EVENT = fields("boss_event", ClientboundBossEventPacket.class, ClientboundBossEventPacket::of);
        public static final PacketType<ClientboundChangeDifficultyPacket> CHANGE_DIFFICULTY = fields("change_difficulty", ClientboundChangeDifficultyPacket.class, ClientboundChangeDifficultyPacket::of);
        public static final PacketType<ClientboundChunkBatchFinishedPacket> CHUNK_BATCH_FINISHED = fields("chunk_batch_finished", ClientboundChunkBatchFinishedPacket.class, ClientboundChunkBatchFinishedPacket::of);
        public static final PacketType<ClientboundChunkBatchStartPacket> CHUNK_BATCH_START = fields("chunk_batch_start", ClientboundChunkBatchStartPacket.class, ClientboundChunkBatchStartPacket::of);
        public static final PacketType<ClientboundChunksBiomesPacket> CHUNKS_BIOMES = fields("chunks_biomes", ClientboundChunksBiomesPacket.class, ClientboundChunksBiomesPacket::of);
        public static final PacketType<ClientboundClearTitlesPacket> CLEAR_TITLES = typed("clear_titles", ClientboundClearTitlesPacket.class);
        public static final PacketType<ClientboundCommandSuggestionsPacket> COMMAND_SUGGESTIONS = fields("command_suggestions", ClientboundCommandSuggestionsPacket.class, ClientboundCommandSuggestionsPacket::of);
        public static final PacketType<ClientboundCommandsPacket> COMMANDS = fields("commands", ClientboundCommandsPacket.class, ClientboundCommandsPacket::of);
        public static final PacketType<GenericPacket> CONTAINER_CLOSE = generic("container_close");
        public static final PacketType<ClientboundContainerSetContentPacket> CONTAINER_SET_CONTENT = fields("container_set_content", ClientboundContainerSetContentPacket.class, ClientboundContainerSetContentPacket::of);
        public static final PacketType<ClientboundContainerSetDataPacket> CONTAINER_SET_DATA = fields("container_set_data", ClientboundContainerSetDataPacket.class, ClientboundContainerSetDataPacket::of);
        public static final PacketType<ClientboundContainerSetSlotPacket> CONTAINER_SET_SLOT = fields("container_set_slot", ClientboundContainerSetSlotPacket.class, ClientboundContainerSetSlotPacket::of);
        public static final PacketType<ClientboundCookieRequestPacket> COOKIE_REQUEST = fields("cookie_request", ClientboundCookieRequestPacket.class, ClientboundCookieRequestPacket::of);
        public static final PacketType<ClientboundCooldownPacket> COOLDOWN = fields("cooldown", ClientboundCooldownPacket.class, ClientboundCooldownPacket::of);
        public static final PacketType<ClientboundCustomChatCompletionsPacket> CUSTOM_CHAT_COMPLETIONS = fields("custom_chat_completions", ClientboundCustomChatCompletionsPacket.class, ClientboundCustomChatCompletionsPacket::of);
        public static final PacketType<ClientboundCustomPayloadPacket> CUSTOM_PAYLOAD = typed("custom_payload", ClientboundCustomPayloadPacket.class);
        public static final PacketType<ClientboundDamageEventPacket> DAMAGE_EVENT = fields("damage_event", ClientboundDamageEventPacket.class, ClientboundDamageEventPacket::of);
        public static final PacketType<GenericPacket> DEBUG_BLOCK_VALUE = generic("debug/block_value");
        public static final PacketType<GenericPacket> DEBUG_CHUNK_VALUE = generic("debug/chunk_value");
        public static final PacketType<GenericPacket> DEBUG_ENTITY_VALUE = generic("debug/entity_value");
        public static final PacketType<GenericPacket> DEBUG_EVENT = generic("debug/event");
        public static final PacketType<ClientboundDebugSamplePacket> DEBUG_SAMPLE = fields("debug_sample", ClientboundDebugSamplePacket.class, ClientboundDebugSamplePacket::of);
        public static final PacketType<ClientboundDeleteChatPacket> DELETE_CHAT = fields("delete_chat", ClientboundDeleteChatPacket.class, ClientboundDeleteChatPacket::of);
        public static final PacketType<ClientboundDisconnectPacket> DISCONNECT = typed("disconnect", ClientboundDisconnectPacket.class);
        public static final PacketType<ClientboundDisguisedChatPacket> DISGUISED_CHAT = fields("disguised_chat", ClientboundDisguisedChatPacket.class, ClientboundDisguisedChatPacket::of);
        public static final PacketType<ClientboundEntityEventPacket> ENTITY_EVENT = fields("entity_event", ClientboundEntityEventPacket.class, ClientboundEntityEventPacket::of);
        public static final PacketType<GenericPacket> ENTITY_POSITION_SYNC = generic("entity_position_sync");
        public static final PacketType<ClientboundExplodePacket> EXPLODE = fields("explode", ClientboundExplodePacket.class, ClientboundExplodePacket::of);
        public static final PacketType<ClientboundForgetLevelChunkPacket> FORGET_LEVEL_CHUNK = fields("forget_level_chunk", ClientboundForgetLevelChunkPacket.class, ClientboundForgetLevelChunkPacket::of);
        public static final PacketType<ClientboundGameEventPacket> GAME_EVENT = fields("game_event", ClientboundGameEventPacket.class, ClientboundGameEventPacket::of);
        public static final PacketType<GenericPacket> GAME_TEST_HIGHLIGHT_POS = generic("game_test_highlight_pos");
        public static final PacketType<ClientboundHorseScreenOpenPacket> HORSE_SCREEN_OPEN = fields("horse_screen_open", ClientboundHorseScreenOpenPacket.class, ClientboundHorseScreenOpenPacket::of);
        public static final PacketType<ClientboundHurtAnimationPacket> HURT_ANIMATION = fields("hurt_animation", ClientboundHurtAnimationPacket.class, ClientboundHurtAnimationPacket::of);
        public static final PacketType<ClientboundInitializeBorderPacket> INITIALIZE_BORDER = fields("initialize_border", ClientboundInitializeBorderPacket.class, ClientboundInitializeBorderPacket::of);
        public static final PacketType<ClientboundKeepAlivePacket> KEEP_ALIVE = fields("keep_alive", ClientboundKeepAlivePacket.class, ClientboundKeepAlivePacket::of);
        public static final PacketType<ClientboundLevelChunkWithLightPacket> LEVEL_CHUNK_WITH_LIGHT = fields("level_chunk_with_light", ClientboundLevelChunkWithLightPacket.class, ClientboundLevelChunkWithLightPacket::of);
        public static final PacketType<ClientboundLevelEventPacket> LEVEL_EVENT = fields("level_event", ClientboundLevelEventPacket.class, ClientboundLevelEventPacket::of);
        public static final PacketType<ClientboundLevelParticlesPacket> LEVEL_PARTICLES = fields("level_particles", ClientboundLevelParticlesPacket.class, ClientboundLevelParticlesPacket::of);
        public static final PacketType<ClientboundLightUpdatePacket> LIGHT_UPDATE = fields("light_update", ClientboundLightUpdatePacket.class, ClientboundLightUpdatePacket::of);
        public static final PacketType<ClientboundLoginPacket> LOGIN = fields("login", ClientboundLoginPacket.class, ClientboundLoginPacket::of);
        public static final PacketType<ClientboundMapItemDataPacket> MAP_ITEM_DATA = fields("map_item_data", ClientboundMapItemDataPacket.class, ClientboundMapItemDataPacket::of);
        public static final PacketType<ClientboundMerchantOffersPacket> MERCHANT_OFFERS = fields("merchant_offers", ClientboundMerchantOffersPacket.class, ClientboundMerchantOffersPacket::of);
        public static final PacketType<ClientboundMoveEntityPosPacket> MOVE_ENTITY_POS = fields("move_entity_pos", ClientboundMoveEntityPosPacket.class, ClientboundMoveEntityPosPacket::of);
        public static final PacketType<ClientboundMoveEntityPosRotPacket> MOVE_ENTITY_POS_ROT = fields("move_entity_pos_rot", ClientboundMoveEntityPosRotPacket.class, ClientboundMoveEntityPosRotPacket::of);
        public static final PacketType<ClientboundMoveEntityRotPacket> MOVE_ENTITY_ROT = fields("move_entity_rot", ClientboundMoveEntityRotPacket.class, ClientboundMoveEntityRotPacket::of);
        public static final PacketType<GenericPacket> MOVE_MINECART_ALONG_TRACK = generic("move_minecart_along_track");
        public static final PacketType<ClientboundMoveVehiclePacket> MOVE_VEHICLE = fields("move_vehicle", ClientboundMoveVehiclePacket.class, ClientboundMoveVehiclePacket::of);
        public static final PacketType<ClientboundOpenBookPacket> OPEN_BOOK = fields("open_book", ClientboundOpenBookPacket.class, ClientboundOpenBookPacket::of);
        public static final PacketType<ClientboundOpenScreenPacket> OPEN_SCREEN = fields("open_screen", ClientboundOpenScreenPacket.class, ClientboundOpenScreenPacket::of);
        public static final PacketType<ClientboundOpenSignEditorPacket> OPEN_SIGN_EDITOR = fields("open_sign_editor", ClientboundOpenSignEditorPacket.class, ClientboundOpenSignEditorPacket::of);
        public static final PacketType<ClientboundPingPacket> PING = fields("ping", ClientboundPingPacket.class, ClientboundPingPacket::of);
        public static final PacketType<ClientboundPongResponsePacket> PONG_RESPONSE = fields("pong_response", ClientboundPongResponsePacket.class, ClientboundPongResponsePacket::of);
        public static final PacketType<ClientboundPlaceGhostRecipePacket> PLACE_GHOST_RECIPE = fields("place_ghost_recipe", ClientboundPlaceGhostRecipePacket.class, ClientboundPlaceGhostRecipePacket::of);
        public static final PacketType<ClientboundPlayerAbilitiesPacket> PLAYER_ABILITIES = fields("player_abilities", ClientboundPlayerAbilitiesPacket.class, ClientboundPlayerAbilitiesPacket::of);
        public static final PacketType<ClientboundPlayerChatPacket> PLAYER_CHAT = fields("player_chat", ClientboundPlayerChatPacket.class, ClientboundPlayerChatPacket::of);
        public static final PacketType<ClientboundPlayerCombatEndPacket> PLAYER_COMBAT_END = fields("player_combat_end", ClientboundPlayerCombatEndPacket.class, ClientboundPlayerCombatEndPacket::of);
        public static final PacketType<ClientboundPlayerCombatEnterPacket> PLAYER_COMBAT_ENTER = fields("player_combat_enter", ClientboundPlayerCombatEnterPacket.class, ClientboundPlayerCombatEnterPacket::of);
        public static final PacketType<ClientboundPlayerCombatKillPacket> PLAYER_COMBAT_KILL = fields("player_combat_kill", ClientboundPlayerCombatKillPacket.class, ClientboundPlayerCombatKillPacket::of);
        public static final PacketType<ClientboundPlayerInfoRemovePacket> PLAYER_INFO_REMOVE = typed("player_info_remove", ClientboundPlayerInfoRemovePacket.class);
        public static final PacketType<ClientboundPlayerInfoUpdatePacket> PLAYER_INFO_UPDATE = typed("player_info_update", ClientboundPlayerInfoUpdatePacket.class);
        public static final PacketType<ClientboundPlayerLookAtPacket> PLAYER_LOOK_AT = fields("player_look_at", ClientboundPlayerLookAtPacket.class, ClientboundPlayerLookAtPacket::of);
        public static final PacketType<ClientboundPlayerPositionPacket> PLAYER_POSITION = fields("player_position", ClientboundPlayerPositionPacket.class, ClientboundPlayerPositionPacket::of);
        public static final PacketType<GenericPacket> PLAYER_ROTATION = generic("player_rotation");
        public static final PacketType<ClientboundRecipePacket> RECIPE = fields("recipe", ClientboundRecipePacket.class, ClientboundRecipePacket::of);
        public static final PacketType<GenericPacket> RECIPE_BOOK_ADD = generic("recipe_book_add");
        public static final PacketType<GenericPacket> RECIPE_BOOK_REMOVE = generic("recipe_book_remove");
        public static final PacketType<GenericPacket> RECIPE_BOOK_SETTINGS = generic("recipe_book_settings");
        public static final PacketType<ClientboundRemoveEntitiesPacket> REMOVE_ENTITIES = typed("remove_entities", ClientboundRemoveEntitiesPacket.class);
        public static final PacketType<ClientboundRemoveMobEffectPacket> REMOVE_MOB_EFFECT = fields("remove_mob_effect", ClientboundRemoveMobEffectPacket.class, ClientboundRemoveMobEffectPacket::of);
        public static final PacketType<ClientboundResetScorePacket> RESET_SCORE = fields("reset_score", ClientboundResetScorePacket.class, ClientboundResetScorePacket::of);
        public static final PacketType<ClientboundResourcePackPopPacket> RESOURCE_PACK_POP = fields("resource_pack_pop", ClientboundResourcePackPopPacket.class, ClientboundResourcePackPopPacket::of);
        public static final PacketType<ClientboundResourcePackPushPacket> RESOURCE_PACK_PUSH = fields("resource_pack_push", ClientboundResourcePackPushPacket.class, ClientboundResourcePackPushPacket::of);
        public static final PacketType<ClientboundRespawnPacket> RESPAWN = fields("respawn", ClientboundRespawnPacket.class, ClientboundRespawnPacket::of);
        public static final PacketType<ClientboundRotateHeadPacket> ROTATE_HEAD = typed("rotate_head", ClientboundRotateHeadPacket.class);
        public static final PacketType<ClientboundSectionBlocksUpdatePacket> SECTION_BLOCKS_UPDATE = fields("section_blocks_update", ClientboundSectionBlocksUpdatePacket.class, ClientboundSectionBlocksUpdatePacket::of);
        public static final PacketType<ClientboundSelectAdvancementsTabPacket> SELECT_ADVANCEMENTS_TAB = fields("select_advancements_tab", ClientboundSelectAdvancementsTabPacket.class, ClientboundSelectAdvancementsTabPacket::of);
        public static final PacketType<ClientboundServerDataPacket> SERVER_DATA = fields("server_data", ClientboundServerDataPacket.class, ClientboundServerDataPacket::of);
        public static final PacketType<ClientboundSetActionBarTextPacket> SET_ACTION_BAR_TEXT = typed("set_action_bar_text", ClientboundSetActionBarTextPacket.class);
        public static final PacketType<ClientboundSetBorderCenterPacket> SET_BORDER_CENTER = fields("set_border_center", ClientboundSetBorderCenterPacket.class, ClientboundSetBorderCenterPacket::of);
        public static final PacketType<ClientboundSetBorderLerpSizePacket> SET_BORDER_LERP_SIZE = fields("set_border_lerp_size", ClientboundSetBorderLerpSizePacket.class, ClientboundSetBorderLerpSizePacket::of);
        public static final PacketType<ClientboundSetBorderSizePacket> SET_BORDER_SIZE = fields("set_border_size", ClientboundSetBorderSizePacket.class, ClientboundSetBorderSizePacket::of);
        public static final PacketType<ClientboundSetBorderWarningDelayPacket> SET_BORDER_WARNING_DELAY = fields("set_border_warning_delay", ClientboundSetBorderWarningDelayPacket.class, ClientboundSetBorderWarningDelayPacket::of);
        public static final PacketType<ClientboundSetBorderWarningDistancePacket> SET_BORDER_WARNING_DISTANCE = fields("set_border_warning_distance", ClientboundSetBorderWarningDistancePacket.class, ClientboundSetBorderWarningDistancePacket::of);
        public static final PacketType<GenericPacket> SET_CAMERA = generic("set_camera");
        public static final PacketType<ClientboundSetHeldSlotPacket> SET_HELD_SLOT = fields("set_held_slot", ClientboundSetHeldSlotPacket.class, ClientboundSetHeldSlotPacket::of);
        public static final PacketType<ClientboundSetChunkCacheCenterPacket> SET_CHUNK_CACHE_CENTER = fields("set_chunk_cache_center", ClientboundSetChunkCacheCenterPacket.class, ClientboundSetChunkCacheCenterPacket::of);
        public static final PacketType<ClientboundSetChunkCacheRadiusPacket> SET_CHUNK_CACHE_RADIUS = fields("set_chunk_cache_radius", ClientboundSetChunkCacheRadiusPacket.class, ClientboundSetChunkCacheRadiusPacket::of);
        public static final PacketType<GenericPacket> SET_CURSOR_ITEM = generic("set_cursor_item");
        public static final PacketType<ClientboundSetDefaultSpawnPositionPacket> SET_DEFAULT_SPAWN_POSITION = fields("set_default_spawn_position", ClientboundSetDefaultSpawnPositionPacket.class, ClientboundSetDefaultSpawnPositionPacket::of);
        public static final PacketType<ClientboundSetDisplayObjectivePacket> SET_DISPLAY_OBJECTIVE = fields("set_display_objective", ClientboundSetDisplayObjectivePacket.class, ClientboundSetDisplayObjectivePacket::of);
        public static final PacketType<ClientboundSetEntityDataPacket> SET_ENTITY_DATA = typed("set_entity_data", ClientboundSetEntityDataPacket.class);
        public static final PacketType<ClientboundSetEntityLinkPacket> SET_ENTITY_LINK = fields("set_entity_link", ClientboundSetEntityLinkPacket.class, ClientboundSetEntityLinkPacket::of);
        public static final PacketType<ClientboundSetEntityMotionPacket> SET_ENTITY_MOTION = typed("set_entity_motion", ClientboundSetEntityMotionPacket.class);
        public static final PacketType<ClientboundSetEquipmentPacket> SET_EQUIPMENT = fields("set_equipment", ClientboundSetEquipmentPacket.class, ClientboundSetEquipmentPacket::of);
        public static final PacketType<ClientboundSetExperiencePacket> SET_EXPERIENCE = fields("set_experience", ClientboundSetExperiencePacket.class, ClientboundSetExperiencePacket::of);
        public static final PacketType<ClientboundSetHealthPacket> SET_HEALTH = fields("set_health", ClientboundSetHealthPacket.class, ClientboundSetHealthPacket::of);
        public static final PacketType<ClientboundSetObjectivePacket> SET_OBJECTIVE = fields("set_objective", ClientboundSetObjectivePacket.class, ClientboundSetObjectivePacket::of);
        public static final PacketType<ClientboundSetPassengersPacket> SET_PASSENGERS = fields("set_passengers", ClientboundSetPassengersPacket.class, ClientboundSetPassengersPacket::of);
        public static final PacketType<GenericPacket> SET_PLAYER_INVENTORY = generic("set_player_inventory");
        public static final PacketType<ClientboundSetPlayerTeamPacket> SET_PLAYER_TEAM = fields("set_player_team", ClientboundSetPlayerTeamPacket.class, ClientboundSetPlayerTeamPacket::of);
        public static final PacketType<ClientboundSetScorePacket> SET_SCORE = fields("set_score", ClientboundSetScorePacket.class, ClientboundSetScorePacket::of);
        public static final PacketType<ClientboundSetSimulationDistancePacket> SET_SIMULATION_DISTANCE = fields("set_simulation_distance", ClientboundSetSimulationDistancePacket.class, ClientboundSetSimulationDistancePacket::of);
        public static final PacketType<ClientboundSetSubtitleTextPacket> SET_SUBTITLE_TEXT = typed("set_subtitle_text", ClientboundSetSubtitleTextPacket.class);
        public static final PacketType<ClientboundSetTimePacket> SET_TIME = typed("set_time", ClientboundSetTimePacket.class);
        public static final PacketType<ClientboundSetTitleTextPacket> SET_TITLE_TEXT = typed("set_title_text", ClientboundSetTitleTextPacket.class);
        public static final PacketType<ClientboundSetTitlesAnimationPacket> SET_TITLES_ANIMATION = typed("set_titles_animation", ClientboundSetTitlesAnimationPacket.class);
        public static final PacketType<ClientboundSoundEntityPacket> SOUND_ENTITY = fields("sound_entity", ClientboundSoundEntityPacket.class, ClientboundSoundEntityPacket::of);
        public static final PacketType<ClientboundSoundPacket> SOUND = typed("sound", ClientboundSoundPacket.class);
        public static final PacketType<ClientboundStartConfigurationPacket> START_CONFIGURATION = fields("start_configuration", ClientboundStartConfigurationPacket.class, ClientboundStartConfigurationPacket::of);
        public static final PacketType<ClientboundStopSoundPacket> STOP_SOUND = fields("stop_sound", ClientboundStopSoundPacket.class, ClientboundStopSoundPacket::of);
        public static final PacketType<ClientboundStoreCookiePacket> STORE_COOKIE = fields("store_cookie", ClientboundStoreCookiePacket.class, ClientboundStoreCookiePacket::of);
        public static final PacketType<ClientboundSystemChatPacket> SYSTEM_CHAT = typed("system_chat", ClientboundSystemChatPacket.class);
        public static final PacketType<ClientboundTabListPacket> TAB_LIST = fields("tab_list", ClientboundTabListPacket.class, ClientboundTabListPacket::of);
        public static final PacketType<ClientboundTagQueryPacket> TAG_QUERY = fields("tag_query", ClientboundTagQueryPacket.class, ClientboundTagQueryPacket::of);
        public static final PacketType<ClientboundTakeItemEntityPacket> TAKE_ITEM_ENTITY = fields("take_item_entity", ClientboundTakeItemEntityPacket.class, ClientboundTakeItemEntityPacket::of);
        public static final PacketType<ClientboundTeleportEntityPacket> TELEPORT_ENTITY = typed("teleport_entity", ClientboundTeleportEntityPacket.class);
        public static final PacketType<ClientboundTickingStatePacket> TICKING_STATE = fields("ticking_state", ClientboundTickingStatePacket.class, ClientboundTickingStatePacket::of);
        public static final PacketType<ClientboundTickingStepPacket> TICKING_STEP = fields("ticking_step", ClientboundTickingStepPacket.class, ClientboundTickingStepPacket::of);
        public static final PacketType<ClientboundTransferPacket> TRANSFER = fields("transfer", ClientboundTransferPacket.class, ClientboundTransferPacket::of);
        public static final PacketType<ClientboundUpdateAdvancementsPacket> UPDATE_ADVANCEMENTS = fields("update_advancements", ClientboundUpdateAdvancementsPacket.class, ClientboundUpdateAdvancementsPacket::of);
        public static final PacketType<ClientboundUpdateAttributesPacket> UPDATE_ATTRIBUTES = fields("update_attributes", ClientboundUpdateAttributesPacket.class, ClientboundUpdateAttributesPacket::of);
        public static final PacketType<ClientboundUpdateMobEffectPacket> UPDATE_MOB_EFFECT = fields("update_mob_effect", ClientboundUpdateMobEffectPacket.class, ClientboundUpdateMobEffectPacket::of);
        public static final PacketType<ClientboundUpdateRecipesPacket> UPDATE_RECIPES = fields("update_recipes", ClientboundUpdateRecipesPacket.class, ClientboundUpdateRecipesPacket::of);
        public static final PacketType<ClientboundUpdateTagsPacket> UPDATE_TAGS = fields("update_tags", ClientboundUpdateTagsPacket.class, ClientboundUpdateTagsPacket::of);
        public static final PacketType<ClientboundProjectilePowerPacket> PROJECTILE_POWER = fields("projectile_power", ClientboundProjectilePowerPacket.class, ClientboundProjectilePowerPacket::of);
        public static final PacketType<ClientboundCustomReportDetailsPacket> CUSTOM_REPORT_DETAILS = fields("custom_report_details", ClientboundCustomReportDetailsPacket.class, ClientboundCustomReportDetailsPacket::of);
        public static final PacketType<ClientboundServerLinksPacket> SERVER_LINKS = fields("server_links", ClientboundServerLinksPacket.class, ClientboundServerLinksPacket::of);
        public static final PacketType<GenericPacket> TEST_INSTANCE_BLOCK_STATUS = generic("test_instance_block_status");
        public static final PacketType<GenericPacket> WAYPOINT = generic("waypoint");
        public static final PacketType<GenericPacket> CLEAR_DIALOG = generic("clear_dialog");
        public static final PacketType<GenericPacket> SHOW_DIALOG = generic("show_dialog");
    }

    /** 클라이언트에서 서버로 가는 패킷. */
    public static final class Serverbound {

        private Serverbound() {}

        private static <P extends Packet> PacketType<P> typed(String name, Class<P> c) { return register(PacketDirection.SERVERBOUND, name, c); }

        private static PacketType<GenericPacket> generic(String name) { return register(PacketDirection.SERVERBOUND, name, GenericPacket.class); }

        public static final PacketType<GenericPacket> ACCEPT_TELEPORTATION = generic("accept_teleportation");
        public static final PacketType<GenericPacket> BLOCK_ENTITY_TAG_QUERY = generic("block_entity_tag_query");
        public static final PacketType<GenericPacket> BUNDLE_ITEM_SELECTED = generic("bundle_item_selected");
        public static final PacketType<GenericPacket> CHANGE_DIFFICULTY = generic("change_difficulty");
        public static final PacketType<GenericPacket> CHANGE_GAME_MODE = generic("change_game_mode");
        public static final PacketType<GenericPacket> CHAT_ACK = generic("chat_ack");
        public static final PacketType<ServerboundChatCommandPacket> CHAT_COMMAND = typed("chat_command", ServerboundChatCommandPacket.class);
        public static final PacketType<GenericPacket> CHAT_COMMAND_SIGNED = generic("chat_command_signed");
        public static final PacketType<ServerboundChatPacket> CHAT = typed("chat", ServerboundChatPacket.class);
        public static final PacketType<GenericPacket> CHAT_SESSION_UPDATE = generic("chat_session_update");
        public static final PacketType<GenericPacket> CHUNK_BATCH_RECEIVED = generic("chunk_batch_received");
        public static final PacketType<ServerboundClientCommandPacket> CLIENT_COMMAND = typed("client_command", ServerboundClientCommandPacket.class);
        public static final PacketType<ServerboundClientInformationPacket> CLIENT_INFORMATION = typed("client_information", ServerboundClientInformationPacket.class);
        public static final PacketType<GenericPacket> CLIENT_TICK_END = generic("client_tick_end");
        public static final PacketType<GenericPacket> COMMAND_SUGGESTION = generic("command_suggestion");
        public static final PacketType<GenericPacket> CONFIGURATION_ACKNOWLEDGED = generic("configuration_acknowledged");
        public static final PacketType<GenericPacket> CONTAINER_BUTTON_CLICK = generic("container_button_click");
        public static final PacketType<GenericPacket> CONTAINER_CLICK = generic("container_click");
        public static final PacketType<GenericPacket> CONTAINER_CLOSE = generic("container_close");
        public static final PacketType<GenericPacket> CONTAINER_SLOT_STATE_CHANGED = generic("container_slot_state_changed");
        public static final PacketType<GenericPacket> COOKIE_RESPONSE = generic("cookie_response");
        public static final PacketType<ServerboundCustomPayloadPacket> CUSTOM_PAYLOAD = typed("custom_payload", ServerboundCustomPayloadPacket.class);
        public static final PacketType<GenericPacket> DEBUG_SUBSCRIPTION_REQUEST = generic("debug_subscription_request");
        public static final PacketType<GenericPacket> EDIT_BOOK = generic("edit_book");
        public static final PacketType<GenericPacket> ENTITY_TAG_QUERY = generic("entity_tag_query");
        public static final PacketType<ServerboundInteractPacket> INTERACT = typed("interact", ServerboundInteractPacket.class);
        public static final PacketType<GenericPacket> JIGSAW_GENERATE = generic("jigsaw_generate");
        public static final PacketType<GenericPacket> KEEP_ALIVE = generic("keep_alive");
        public static final PacketType<GenericPacket> LOCK_DIFFICULTY = generic("lock_difficulty");
        public static final PacketType<ServerboundMovePlayerPacket> MOVE_PLAYER = typed("move_player", ServerboundMovePlayerPacket.class);
        public static final PacketType<GenericPacket> MOVE_VEHICLE = generic("move_vehicle");
        public static final PacketType<GenericPacket> PADDLE_BOAT = generic("paddle_boat");
        public static final PacketType<GenericPacket> PICK_ITEM_FROM_BLOCK = generic("pick_item_from_block");
        public static final PacketType<GenericPacket> PICK_ITEM_FROM_ENTITY = generic("pick_item_from_entity");
        public static final PacketType<GenericPacket> PING_REQUEST = generic("ping_request");
        public static final PacketType<GenericPacket> PLACE_RECIPE = generic("place_recipe");
        public static final PacketType<GenericPacket> PLAYER_ABILITIES = generic("player_abilities");
        public static final PacketType<ServerboundPlayerActionPacket> PLAYER_ACTION = typed("player_action", ServerboundPlayerActionPacket.class);
        public static final PacketType<ServerboundPlayerCommandPacket> PLAYER_COMMAND = typed("player_command", ServerboundPlayerCommandPacket.class);
        public static final PacketType<GenericPacket> PLAYER_INPUT = generic("player_input");
        public static final PacketType<GenericPacket> PLAYER_LOADED = generic("player_loaded");
        public static final PacketType<GenericPacket> SET_TEST_BLOCK = generic("set_test_block");
        public static final PacketType<GenericPacket> TEST_INSTANCE_BLOCK_ACTION = generic("test_instance_block_action");
        public static final PacketType<GenericPacket> CUSTOM_CLICK_ACTION = generic("custom_click_action");
        public static final PacketType<GenericPacket> PONG = generic("pong");
        public static final PacketType<GenericPacket> RECIPE_BOOK_CHANGE_SETTINGS = generic("recipe_book_change_settings");
        public static final PacketType<GenericPacket> RECIPE_BOOK_SEEN_RECIPE = generic("recipe_book_seen_recipe");
        public static final PacketType<GenericPacket> RENAME_ITEM = generic("rename_item");
        public static final PacketType<GenericPacket> RESOURCE_PACK = generic("resource_pack");
        public static final PacketType<GenericPacket> SEEN_ADVANCEMENTS = generic("seen_advancements");
        public static final PacketType<GenericPacket> SELECT_TRADE = generic("select_trade");
        public static final PacketType<GenericPacket> SET_BEACON = generic("set_beacon");
        public static final PacketType<ServerboundSetCarriedItemPacket> SET_CARRIED_ITEM = typed("set_carried_item", ServerboundSetCarriedItemPacket.class);
        public static final PacketType<GenericPacket> SET_COMMAND_BLOCK = generic("set_command_block");
        public static final PacketType<GenericPacket> SET_COMMAND_MINECART = generic("set_command_minecart");
        public static final PacketType<GenericPacket> SET_CREATIVE_MODE_SLOT = generic("set_creative_mode_slot");
        public static final PacketType<GenericPacket> SET_JIGSAW_BLOCK = generic("set_jigsaw_block");
        public static final PacketType<GenericPacket> SET_STRUCTURE_BLOCK = generic("set_structure_block");
        public static final PacketType<ServerboundSignUpdatePacket> SIGN_UPDATE = typed("sign_update", ServerboundSignUpdatePacket.class);
        public static final PacketType<ServerboundSwingPacket> SWING = typed("swing", ServerboundSwingPacket.class);
        public static final PacketType<GenericPacket> TELEPORT_TO_ENTITY = generic("teleport_to_entity");
        public static final PacketType<ServerboundUseItemOnPacket> USE_ITEM_ON = typed("use_item_on", ServerboundUseItemOnPacket.class);
        public static final PacketType<ServerboundUseItemPacket> USE_ITEM = typed("use_item", ServerboundUseItemPacket.class);
    }

    private static <P extends Packet> PacketType<P> register(PacketDirection d, String name, Class<P> c) { return register(d, name, c, null); }

    private static <P extends Packet> PacketType<P> register(PacketDirection d, String name, Class<P> c, java.util.function.Function<PacketStruct, P> of) {
        PacketType<P> t = new PacketType<>(d, "minecraft:" + name, c, of);
        Map<String, PacketType<?>> m = d == PacketDirection.CLIENTBOUND ? CLIENTBOUND_BY_NAME : SERVERBOUND_BY_NAME;
        if (m.putIfAbsent(t.name(), t) != null) throw new IllegalStateException("duplicate packet name: " + t);
        return t;
    }

    private static void init() {
        // 중첩 클래스 초기화 — 이름 조회 전에 상수가 모두 등록되게
        Object a = Clientbound.ADD_ENTITY, b = Serverbound.CHAT;
    }

    /**
     * 이름으로 찾는다(없으면 null). "system_chat" 처럼 네임스페이스를 빼도 된다.
     */
    public static PacketType<?> byName(PacketDirection direction, String name) {
        init();
        String key = name.indexOf(':') < 0 ? "minecraft:" + name : name;
        return (direction == PacketDirection.CLIENTBOUND ? CLIENTBOUND_BY_NAME : SERVERBOUND_BY_NAME).get(key);
    }

    /** 그 방향의 모든 종류. 바닐라 순서다. */
    public static List<PacketType<?>> all(PacketDirection direction) {
        init();
        return Collections.unmodifiableList(new ArrayList<>((direction == PacketDirection.CLIENTBOUND ? CLIENTBOUND_BY_NAME : SERVERBOUND_BY_NAME).values()));
    }
}
