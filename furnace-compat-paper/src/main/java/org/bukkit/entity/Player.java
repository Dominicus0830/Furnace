package org.bukkit.entity;

import java.net.InetAddress; // api-copy:import
import java.time.Instant; // api-copy:import
import java.util.Collection; // api-copy:import
import java.util.Date; // api-copy:import
import java.util.List; // api-copy:import
import java.util.Map; // api-copy:import
import java.util.concurrent.CompletableFuture; // api-copy:import
import io.papermc.paper.entity.LookAnchor; // api-copy:import
import io.papermc.paper.entity.PlayerGiveResult; // api-copy:import
import org.bukkit.BanEntry; // api-copy:import
import org.bukkit.DyeColor; // api-copy:import
import org.bukkit.Input; // api-copy:import
import org.bukkit.Instrument; // api-copy:import
import org.bukkit.Material; // api-copy:import
import org.bukkit.NamespacedKey; // api-copy:import
import org.bukkit.Note; // api-copy:import
import org.bukkit.Server; // api-copy:import
import org.bukkit.ServerLinks; // api-copy:import
import org.bukkit.WeatherType; // api-copy:import
import org.bukkit.WorldBorder; // api-copy:import
import org.bukkit.advancement.Advancement; // api-copy:import
import org.bukkit.advancement.AdvancementProgress; // api-copy:import
import org.bukkit.ban.IpBanList; // api-copy:import
import org.bukkit.ban.ProfileBanList; // api-copy:import
import org.bukkit.block.Block; // api-copy:import
import org.bukkit.block.BlockState; // api-copy:import
import org.bukkit.block.Sign; // api-copy:import
import org.bukkit.block.TileState; // api-copy:import
import org.bukkit.block.sign.Side; // api-copy:import
import org.bukkit.event.block.BlockBreakEvent; // api-copy:import
import org.bukkit.event.block.BlockDropItemEvent; // api-copy:import
import org.bukkit.event.player.PlayerExpCooldownChangeEvent; // api-copy:import
import org.bukkit.inventory.EquipmentSlot; // api-copy:import
import org.bukkit.map.MapView; // api-copy:import
import org.bukkit.potion.PotionEffect; // api-copy:import
import org.bukkit.potion.PotionEffectType; // api-copy:import
import org.jetbrains.annotations.ApiStatus; // api-copy:import
import java.time.Duration;
import java.util.UUID;
import org.bukkit.Effect;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.block.data.BlockData;
import org.bukkit.conversations.Conversable;
import org.bukkit.event.player.PlayerResourcePackStatusEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.messaging.PluginMessageRecipient;
import org.bukkit.profile.PlayerProfile;
import org.bukkit.scoreboard.Scoreboard;
import org.jetbrains.annotations.NotNull;
import java.net.InetSocketAddress;
import org.bukkit.OfflinePlayer;

/** 접속 중인 플레이어. 소리·입자는 H4 묶음 C. */
public interface Player extends HumanEntity, org.bukkit.conversations.Conversable, OfflinePlayer, org.bukkit.plugin.messaging.PluginMessageRecipient,
        net.kyori.adventure.identity.Identified, net.kyori.adventure.bossbar.BossBarViewer {

    /** 옛 이름 — {@link #setRespawnLocation(org.bukkit.Location)} 와 같다. */
    @Deprecated
    void setBedSpawnLocation(org.bukkit.Location location);

    /** 옛 이름 — {@link #setRespawnLocation(org.bukkit.Location, boolean)} 와 같다. */
    @Deprecated
    void setBedSpawnLocation(org.bukkit.Location location, boolean force);

    void setRespawnLocation(org.bukkit.Location location);

    /** 리스폰 지점을 바꾼다(PlayerSpawnChangeEvent·PlayerSetSpawnEvent 까닭 PLUGIN). null 이면 지운다. force 면 침대·정박기가 없어도 그 칸에서 되살아난다. */
    void setRespawnLocation(org.bukkit.Location location, boolean force);

    /** Paper: 이 플레이어 UUID 의 Adventure 신원. */
    @Override
    default net.kyori.adventure.identity.Identity identity() { return net.kyori.adventure.identity.Identity.identity(getUniqueId()); }

    /** Paper: 이 플레이어에게 {@code showBossBar} 로 보인 Adventure 보스바(바꿀 수 없는 보기). */
    @Override
    Iterable<? extends net.kyori.adventure.bossbar.BossBar> activeBossBars();

    /** Paper: 서명된 책(WRITTEN_BOOK) 화면을 연다. 인벤토리는 바뀌지 않는다. */
    void openBook(org.bukkit.inventory.ItemStack book);

    // ---- 리소스 팩(Paper 1.21.1 과 같은 모양 — 기본 메서드 몸통도 Paper 그대로)

    void setResourcePack(String url);

    void setResourcePack(String url, byte[] hash);

    void setResourcePack(String url, byte[] hash, String prompt);

    default void setResourcePack(String url, byte[] hash, net.kyori.adventure.text.Component prompt) { setResourcePack(url, hash, prompt, false); }

    void setResourcePack(String url, byte[] hash, boolean force);

    void setResourcePack(String url, byte[] hash, String prompt, boolean force);

    default void setResourcePack(String url, byte[] hash, net.kyori.adventure.text.Component prompt, boolean force) {
        setResourcePack(java.util.UUID.nameUUIDFromBytes(url.getBytes(java.nio.charset.StandardCharsets.UTF_8)), url, hash, prompt, force);
    }

    void setResourcePack(java.util.UUID id, String url, byte[] hash, String prompt, boolean force);

    void setResourcePack(java.util.UUID uuid, String url, byte[] hash, net.kyori.adventure.text.Component prompt, boolean force);

    default void setResourcePack(String url, String hash) { setResourcePack(url, hash, false); }

    default void setResourcePack(String url, String hash, boolean required) { setResourcePack(url, hash, required, null); }

    default void setResourcePack(String url, String hash, boolean required, net.kyori.adventure.text.Component resourcePackPrompt) {
        setResourcePack(java.util.UUID.nameUUIDFromBytes(url.getBytes(java.nio.charset.StandardCharsets.UTF_8)), url, hash, resourcePackPrompt, required);
    }

    default void setResourcePack(java.util.UUID uuid, String url, String hash, net.kyori.adventure.text.Component resourcePackPrompt, boolean required) {
        sendResourcePacks(net.kyori.adventure.resource.ResourcePackRequest.resourcePackRequest()
                .required(required)
                .replace(true)
                .prompt(resourcePackPrompt)
                .packs(net.kyori.adventure.resource.ResourcePackInfo.resourcePackInfo(uuid, java.net.URI.create(url), hash)));
    }

    org.bukkit.event.player.PlayerResourcePackStatusEvent.Status getResourcePackStatus();

    /** Paper: 늘 null(옛 API). */
    @Deprecated
    default String getResourcePackHash() { return null; }

    default boolean hasResourcePack() { return getResourcePackStatus() == org.bukkit.event.player.PlayerResourcePackStatusEvent.Status.SUCCESSFULLY_LOADED; }

    void addResourcePack(java.util.UUID id, String url, byte[] hash, String prompt, boolean force);

    void removeResourcePack(java.util.UUID id);

    void removeResourcePacks();


    /** 이 플레이어의 프로필(Paper 형). 접속 때 받은 속성(스킨)을 복사해 담은 값 복사본이다 — 고쳐도 접속한 플레이어의 프로필은 바뀌지 않는다. */
    @Override
    com.destroystokyo.paper.profile.PlayerProfile getPlayerProfile();

    /**
     * 프로필을 바꾼다(Paper setPlayerProfile): getUniqueId(엔티티 UUID)는 그대로, getName·탭 이름·스킨이 새 값이 된다. 다른 플레이어에게는
     * 탭·엔티티를 지웠다 다시 올리고 본인은 같은 차원으로 리스폰해 갱신한다. PlayerJoinEvent 안에서 부르면 프로필만 바뀐다.
     */
    void setPlayerProfile(com.destroystokyo.paper.profile.PlayerProfile profile);

    /** 채팅 서식 %1$s 에 쓰는 이름 — 정하지 않았으면 플레이어 이름 그대로(Paper·Spigot 과 같다, 바닐라 팀 서식은 붙지 않는다). */
    String getDisplayName();

    /** 표시 이름을 정한다(§ 서식 가능). null 이면 이름 그대로로 되돌린다. 접속을 끊으면 사라진다. */
    void setDisplayName(String name);

    /** 탭 목록에 보이는 이름 — 정하지 않았으면 플레이어 이름(Bukkit getPlayerListName). */
    String getPlayerListName();

    /** 탭 목록 이름을 정한다(§ 서식 가능). null 이거나 플레이어 이름과 같으면 기본으로 되돌린다. 보고 있는 모두의 탭이 갱신된다. */
    void setPlayerListName(String name);

    /** Paper 1.21.2+: 탭 목록 순서(클수록 위). */
    int getPlayerListOrder();

    void setPlayerListOrder(int order);

    /** 던져서 아직 날고 있는 엔더 진주. */
    java.util.Collection<org.bukkit.entity.EnderPearl> getEnderPearls();

    /** Paper playerListName(): 탭 목록 이름을 Adventure 글로. 정하지 않았으면 플레이어 이름 글. */
    net.kyori.adventure.text.Component playerListName();

    /** Paper playerListName(Component): null 이면 기본 이름으로 되돌린다. */
    void playerListName(net.kyori.adventure.text.Component name);

    /** 접속 상태 안에서만 쓸 수 있다. */
    InetSocketAddress getAddress();

    /** 이 플레이어가 보는 점수판(따로 단 것이 없으면 주 점수판). */
    org.bukkit.scoreboard.Scoreboard getScoreboard();

    /** 이 플레이어에게만 보일 점수판을 단다(화면 전용 — Paper 와 같다). 퇴장하면 주 점수판으로 돌아간다. */
    void setScoreboard(org.bukkit.scoreboard.Scoreboard scoreboard);

    /** 이유와 함께 내보낸다(Bukkit 의 kickPlayer). */
    void kickPlayer(String message);

    // ---- 패킷만 보내는 연출(Paper Player)

    /** 엔티티 연출(EntityEffect)을 이 플레이어에게만 보낸다. 그 엔티티에 맞지 않는 연출이면 아무 일도 없다. */
    void sendEntityEffect(@org.jetbrains.annotations.NotNull org.bukkit.EntityEffect effect, @org.jetbrains.annotations.NotNull Entity target);

    /** @deprecated {@link #fireworkBoost} 를 쓴다. 겉날개로 날고 있지 않으면 IllegalStateException. */
    @Deprecated
    @org.jetbrains.annotations.Nullable
    default Firework boostElytra(@org.jetbrains.annotations.NotNull org.bukkit.inventory.ItemStack firework) {
        com.google.common.base.Preconditions.checkState(this.isGliding(), "Player must be gliding");
        return this.fireworkBoost(firework);
    }

    /** 자기 몸이 맞는 모습(yaw 방향으로 기울어짐)을 이 플레이어에게만 보낸다. */
    void sendHurtAnimation(float yaw);

    /** 블록 금 단계를 보낸다(progress 0~1, 0 이면 지운다). 출처는 자기 자신. */
    void sendBlockDamage(org.bukkit.Location loc, float progress);

    void sendBlockDamage(org.bukkit.Location loc, float progress, org.bukkit.entity.Entity source);

    void sendBlockDamage(org.bukkit.Location loc, float progress, int sourceId);

    /** 그 엔티티의 장비 칸이 바뀐 것처럼 이 플레이어에게만 보인다. null 아이템은 빈 칸. */
    void sendEquipmentChange(org.bukkit.entity.LivingEntity entity, org.bukkit.inventory.EquipmentSlot slot, org.bukkit.inventory.ItemStack item);

    void sendEquipmentChange(org.bukkit.entity.LivingEntity entity, java.util.Map<org.bukkit.inventory.EquipmentSlot, org.bukkit.inventory.ItemStack> items);

    void sendPotionEffectChange(org.bukkit.entity.LivingEntity entity, org.bukkit.potion.PotionEffect effect);

    void sendPotionEffectChangeRemove(org.bukkit.entity.LivingEntity entity, org.bukkit.potion.PotionEffectType type);

    /** 서버 권한은 그대로 두고 클라이언트가 아는 권한 수준(0~4)만 바꾼다. */
    void sendOpLevel(byte level);

    @Deprecated
    void playNote(org.bukkit.Location loc, byte instrument, byte note);

    void playNote(org.bukkit.Location loc, org.bukkit.Instrument instrument, org.bukkit.Note note);

    @Deprecated
    void sendBlockChange(org.bukkit.Location loc, org.bukkit.Material material, byte data);

    void sendActionBar(net.md_5.bungee.api.chat.BaseComponent... message);

    /** 채팅 입력 자동완성에 문구를 더한다/뺀다/통째로 바꾼다(서버는 목록을 기억하지 않는다). */
    void addCustomChatCompletions(java.util.Collection<String> completions);

    void removeCustomChatCompletions(java.util.Collection<String> completions);

    void setCustomChatCompletions(java.util.Collection<String> completions);

    @Deprecated
    void addAdditionalChatCompletions(java.util.Collection<String> completions);

    @Deprecated
    void removeAdditionalChatCompletions(java.util.Collection<String> completions);

    /** 다른 서버에서 전송(transfer)으로 들어왔는가. */
    boolean isTransferred();

    /** 플레이 단계의 연결 객체. */
    default io.papermc.paper.connection.PlayerGameConnection getConnection() { return org.domi.furnace.compat.paper.CraftConnections.game(this); }

    /** Paper: 이 플레이어가 손으로 부순 것처럼 그 블록을 부순다(이벤트·드롭·도구 닳기). 같은 월드의 블록만. */
    boolean breakBlock(org.bukkit.block.Block block);

    /** Paper: 관전 시점인 엔티티(자기 시점이면 null). */
    org.bukkit.entity.Entity getSpectatorTarget();

    /** Paper: 관전 시점을 옮긴다(null 이면 자기 시점). 관전 모드가 아니면 IllegalArgumentException("Player must be in spectator mode"). */
    void setSpectatorTarget(org.bukkit.entity.Entity entity);

    /** Paper: 경험치 구슬 줍기 쿨다운 틱. */
    int applyMending(int amount);

    void giveExp(int amount, boolean applyMending);

    java.util.Set<Long> getSentChunkKeys();

    java.util.Set<org.bukkit.Chunk> getSentChunks();

    boolean isChunkSent(long chunkKey);

    /** Paper 1.21.1: 그 청크의 키로 {@link #isChunkSent(long)}. */
    default boolean isChunkSent(org.bukkit.Chunk chunk) { return isChunkSent(chunk.getChunkKey()); }

    int getExpCooldown();

    /** Paper: 쿨다운을 바꾼다(PlayerExpCooldownChangeEvent PLUGIN 이 불려 값을 바꿀 수 있다). */
    void setExpCooldown(int ticks);

    /** Paper: 클라이언트에 저장된 쿠키를 읽는다(구성·플레이 단계). 없으면 null 로 완료. */
    java.util.concurrent.CompletableFuture<byte[]> retrieveCookie(org.bukkit.NamespacedKey key);

    /** Paper: 클라이언트에 쿠키를 저장한다(구성·플레이 단계만, 값 5120바이트 이하). */
    void storeCookie(org.bukkit.NamespacedKey key, byte[] value);

    /** 이 클라이언트를 다른 서버로 옮긴다(받는 서버가 전송을 받아야 한다). */
    void transfer(String host, int port);

    // ---- 밴(Paper Player: 프로필·IP 밴 목록에 올리고 kickPlayer 면 내보낸다)

    <E extends org.bukkit.BanEntry<? super com.destroystokyo.paper.profile.PlayerProfile>> E ban(String reason, java.util.Date expires, String source, boolean kickPlayer);

    <E extends org.bukkit.BanEntry<? super com.destroystokyo.paper.profile.PlayerProfile>> E ban(String reason, java.time.Instant expires, String source, boolean kickPlayer);

    <E extends org.bukkit.BanEntry<? super com.destroystokyo.paper.profile.PlayerProfile>> E ban(String reason, java.time.Duration duration, String source, boolean kickPlayer);

    /** 이 플레이어의 접속 주소(IP)를 IP 밴 목록에 올린다. 주소가 null 이면 IllegalArgumentException. */
    org.bukkit.BanEntry<java.net.InetAddress> banIp(String reason, java.util.Date expires, String source, boolean kickPlayer);

    org.bukkit.BanEntry<java.net.InetAddress> banIp(String reason, java.time.Instant expires, String source, boolean kickPlayer);

    org.bukkit.BanEntry<java.net.InetAddress> banIp(String reason, java.time.Duration duration, String source, boolean kickPlayer);

    @Deprecated(since = "1.20.4")
    default org.bukkit.BanEntry banPlayerFull(String reason) { return banPlayerFull(reason, null, null); }

    @Deprecated(since = "1.20.4")
    default org.bukkit.BanEntry banPlayerFull(String reason, String source) { return banPlayerFull(reason, null, source); }

    @Deprecated(since = "1.20.4")
    default org.bukkit.BanEntry banPlayerFull(String reason, java.util.Date expires) { return banPlayerFull(reason, expires, null); }

    @Deprecated(since = "1.20.4")
    default org.bukkit.BanEntry banPlayerFull(String reason, java.util.Date expires, String source) {
        banPlayer(reason, expires, source);
        return banPlayerIP(reason, expires, source, true);
    }

    @Deprecated(since = "1.20.4")
    default org.bukkit.BanEntry banPlayerIP(String reason, boolean kickPlayer) { return banPlayerIP(reason, null, null, kickPlayer); }

    @Deprecated(since = "1.20.4")
    default org.bukkit.BanEntry banPlayerIP(String reason, String source, boolean kickPlayer) { return banPlayerIP(reason, null, source, kickPlayer); }

    @Deprecated(since = "1.20.4")
    default org.bukkit.BanEntry banPlayerIP(String reason, java.util.Date expires, boolean kickPlayer) { return banPlayerIP(reason, expires, null, kickPlayer); }

    @Deprecated(since = "1.20.4")
    default org.bukkit.BanEntry banPlayerIP(String reason) { return banPlayerIP(reason, null, null); }

    @Deprecated(since = "1.20.4")
    default org.bukkit.BanEntry banPlayerIP(String reason, String source) { return banPlayerIP(reason, null, source); }

    @Deprecated(since = "1.20.4")
    default org.bukkit.BanEntry banPlayerIP(String reason, java.util.Date expires) { return banPlayerIP(reason, expires, null); }

    @Deprecated(since = "1.20.4")
    default org.bukkit.BanEntry banPlayerIP(String reason, java.util.Date expires, String source) { return banPlayerIP(reason, expires, source, true); }

    @Deprecated(since = "1.20.4")
    default org.bukkit.BanEntry banPlayerIP(String reason, java.util.Date expires, String source, boolean kickPlayer) {
        org.bukkit.BanEntry banEntry = org.bukkit.Bukkit.getServer().getBanList(org.bukkit.BanList.Type.IP).addBan(getAddress().getAddress().getHostAddress(), reason, expires, source);
        if (kickPlayer && isOnline()) {
            getPlayer().kickPlayer(reason);
        }
        return banEntry;
    }

    /** Paper kick(Component): Adventure 글을 이유로 내보낸다. null 이면 빈 글. */
    void kick(net.kyori.adventure.text.Component message);

    // ---- 플레이어별 시간·날씨(Paper)

    /** 그 플레이어가 보는 하루 시간. */
    long getPlayerTime();

    /** setPlayerTime 으로 정한 값(기본 0). */
    long getPlayerTimeOffset();

    /** true 면 월드 하루 시간에 더한 값, false 면 그날 0시에 더한 값이다. */
    boolean isPlayerTimeRelative();

    /** 그 플레이어만의 시간을 정한다. 서버가 1초마다 보내는 시간 패킷부터 반영된다. */
    void setPlayerTime(long time, boolean relative);

    /** 어긋남 0·상대(true)로 되돌린다. */
    void resetPlayerTime();

    /** 정한 날씨(없으면 null — 월드 날씨를 따른다). */
    org.bukkit.WeatherType getPlayerWeather();

    void setPlayerWeather(org.bukkit.WeatherType type);

    /** 정한 날씨를 지우고 월드 날씨로 돌린다. */
    void resetPlayerWeather();

    /** Paper displayName(): 채팅·이름표에 보이는 이름(Adventure 글). */
    net.kyori.adventure.text.Component displayName();

    /** Paper displayName(Component): null 이면 지금 이름 글로 되돌린다. */
    void displayName(net.kyori.adventure.text.Component displayName);

    /** Paper kick(Component, Cause): 원인을 정해 내보낸다. null 이유는 빈 글. */
    void kick(net.kyori.adventure.text.Component message, org.bukkit.event.player.PlayerKickEvent.Cause cause);

    /** @deprecated Paper 처럼 {@link #setResourcePack(String)} 와 같다. */
    @Deprecated
    void setTexturePack(String url);

    /** Paper kick(): "multiplayer.disconnect.kicked" 번역 글로 내보낸다. */
    void kick();

    org.bukkit.Location getBedSpawnLocation();

    org.bukkit.Location getRespawnLocation();

    void sendRawMessage(String message);

    int getLevel();

    /** 음수면 IllegalArgumentException(Paper 문구). */
    void setLevel(int level);

    void giveExp(int amount);

    /** 다음 레벨까지 진행도(0~1). */
    float getExp();

    /** 0~1 밖이면 IllegalArgumentException. 레벨·총 경험치는 그대로. */
    void setExp(float exp);

    /** 바닐라 totalExperience(점수판 xp 기준 — 레벨과 따로 논다). */
    int getTotalExperience();

    void setTotalExperience(int exp);

    void giveExpLevels(int amount);

    /** 총 점수를 바닐라 레벨 공식으로 레벨과 진행도로 나눠 넣는다(Paper). totalExperience 필드는 그대로. */
    void setExperienceLevelAndProgress(int totalExperience);

    /** 지금 레벨·진행도를 총 점수로(Paper — 레벨 공식 합 + 다음 레벨 필요 점수 × 진행도 반올림). */
    int calculateTotalExperiencePoints();

    int getExperiencePointsNeededForNextLevel();

    /** 걷기 속도(Paper 값 = 능력 값 × 2, 기본 0.2). */
    float getWalkSpeed();

    /** -1~1 밖이면 IllegalArgumentException. 능력 패킷을 보내고 이동 속도 속성 기본값도 바꾼다. */
    void setWalkSpeed(float value);

    /** 날기 속도(Paper 값 = 능력 값 × 2, 기본 0.1). */
    float getFlySpeed();

    void setFlySpeed(float value);

    void setSprinting(boolean sprinting);

    /** 옛 색 부호 글을 액션 바에. 비었거나 null 이면 보내지 않는다. */
    void sendActionBar(String message);

    void sendActionBar(char alternateChar, String message);

    /** 완전 충전까지 틱(바닐라 getCurrentItemAttackStrengthDelay). */
    float getCooldownPeriod();

    /** 공격 충전(바닐라 getAttackStrengthScale(adjustTicks)). */
    float getCooledAttackStrength(float adjustTicks);

    /** 공격 충전을 0 으로(바닐라 resetAttackStrengthTicker). */
    void resetCooldown();

    /** 바로 전 게임 모드(없으면 null). */
    org.bukkit.GameMode getPreviousGameMode();

    /** 클라이언트 브랜드(minecraft:brand — 아직 안 보냈으면 null). */
    String getClientBrandName();

    /** 접속한 클라이언트의 프로토콜 번호(Furnace 는 서버와 같은 번호만 받는다). */
    default int getProtocolVersion() { return org.domi.furnace.api.GameVersion.PROTOCOL; }

    boolean hasSeenWinScreen();

    void setHasSeenWinScreen(boolean hasSeenWinScreen);

    int getWardenWarningCooldown();

    /** 음수는 0. */
    void setWardenWarningCooldown(int cooldown);

    int getWardenTimeSinceLastWarning();

    void setWardenTimeSinceLastWarning(int time);

    int getWardenWarningLevel();

    void setWardenWarningLevel(int warningLevel);

    void increaseWardenWarningLevel();

    /** 엔드 크레딧 화면을 띄운다. */
    void showWinScreen();

    /** 체험판 안내 화면을 띄운다. */
    void showDemoScreen();

    /** 엘더 가디언 저주 효과(소리 포함). */
    default void showElderGuardian() { showElderGuardian(false); }

    void showElderGuardian(boolean silent);

    /** 마지막 행동 뒤 지난 시간(바닐라 lastActionTime). */
    java.time.Duration getIdleDuration();

    void resetIdleDuration();

    boolean isAllowingServerListings();

    /** 마지막으로 보낸 기본 스폰 위치(나침반이 가리키는 곳). */
    org.bukkit.Location getCompassTarget();

    /** 기본 스폰 위치 패킷만 보낸다(서버 스폰은 그대로). null 이면 IllegalArgumentException. */
    void setCompassTarget(org.bukkit.Location loc);

    /** Paper: 비행 가능일 때 낙하 피해(NOT_SET 이면 없음). */
    net.kyori.adventure.util.TriState hasFlyingFallDamage();

    void setFlyingFallDamage(net.kyori.adventure.util.TriState flyingFallDamage);

    /** 체력·허기·포화 패킷을 지금 값으로 다시 보낸다. */
    void sendHealthUpdate();

    /** 체력 패킷만 보낸다(서버 값은 그대로). */
    void sendHealthUpdate(double health, int foodLevel, float saturation);

    /** 경험치 패킷만 보낸다(레벨은 지금 값). */
    default void sendExperienceChange(float progress) { sendExperienceChange(progress, getLevel()); }

    void sendExperienceChange(float progress, int level);

    /** 이 플레이어가 명령을 친 것처럼 실행한다. Furnace 는 결과를 알려 주지 않아 실행을 맡기면 true. */
    boolean performCommand(String command);

    int getPing();

    String getLocale();

    // ---- 플레이어별 거리(Paper 1.21.1, T-141 E4c). 서버 시야 거리보다 크게는 아직 잘린다 — docs/api/view-distance.md

    /** 클라이언트 렌더 거리. */
    int getClientViewDistance();

    /** Paper 와 같은 값(불러오는 거리 − 2, 기본은 서버 시야 거리 − 1). */
    int getViewDistance();

    void setViewDistance(int viewDistance);

    int getSimulationDistance();

    void setSimulationDistance(int simulationDistance);

    @Deprecated
    default int getNoTickViewDistance() { return getViewDistance(); }

    @Deprecated
    default void setNoTickViewDistance(int viewDistance) { setViewDistance(viewDistance); }

    int getSendViewDistance();

    void setSendViewDistance(int viewDistance);

    /** 클라이언트 언어(Paper). 클라이언트가 아직 알리지 않았으면 en_US. */
    java.util.Locale locale();

    /** 이 플레이어의 명령 트리를 다시 보낸다(권한이 바뀐 뒤). */
    void updateCommands();

    /**
     * 클라이언트가 인벤토리를 서버 값에 맞추게 한다. Furnace 는 서버 쪽 변경을 다음 틱 창 갱신에서 자동으로 보내므로 따로 할 일이 없다
     * (그래서 아무 일도 하지 않는다).
     */
    void updateInventory();

    void saveData();

    void loadData();

    /** 웅크리기 키를 누르고 있는가(Paper CraftPlayer: getHandle().isShiftKeyDown()). */
    @Override
    boolean isSneaking();

    /** 달리는 중인가(Paper CraftPlayer: getHandle().isSprinting()). */
    boolean isSprinting();

    /** 비행 허가. */
    boolean getAllowFlight();

    /** 비행 허가를 바꾼다. false 면 날고 있던 것도 멈춘다. */
    void setAllowFlight(boolean flight);

    boolean isFlying();

    /** 허가 없이 true 면 IllegalArgumentException. */
    void setFlying(boolean value);

    /** 이 플레이어에게만 보이는 블록 변경(서버 세상은 그대로). */
    void sendBlockChange(org.bukkit.Location loc, org.bukkit.block.data.BlockData block);

    /** Paper sendBlockChanges: 구역(section)마다 한 패킷으로 블록 상태 목록을 보낸다(블록 엔티티가 있는 상태는 그 데이터도). */
    void sendBlockChanges(java.util.Collection<org.bukkit.block.BlockState> blocks);

    /** @deprecated 1.20+ 에는 빛 갱신 억제가 없다(Paper). */
    @Deprecated
    default void sendBlockChanges(java.util.Collection<org.bukkit.block.BlockState> blocks, boolean suppressLightUpdates) {
        this.sendBlockChanges(blocks);
    }

    /** Paper sendMultiBlockChange: 구역마다 한 패킷으로 블록 데이터 묶음을 보낸다. */
    void sendMultiBlockChange(java.util.Map<? extends io.papermc.paper.math.Position, org.bukkit.block.data.BlockData> blockChanges);

    /** @deprecated 1.20+ 에는 빛 갱신 억제가 없다(Paper). */
    @Deprecated
    default void sendMultiBlockChange(java.util.Map<? extends io.papermc.paper.math.Position, org.bukkit.block.data.BlockData> blockChanges, boolean suppressLightUpdates) {
        this.sendMultiBlockChange(blockChanges);
    }

    /** Paper sendBlockUpdate: 가짜 블록 엔티티 상태(표지판 글 등)를 그 자리의 클라이언트에만 보낸다. */
    void sendBlockUpdate(org.bukkit.Location loc, org.bukkit.block.TileState tileState) throws IllegalArgumentException;

    /** @deprecated Paper: sendBlockUpdate 를 쓴다. */
    @Deprecated
    default void sendSignChange(org.bukkit.Location loc, java.util.List<? extends net.kyori.adventure.text.Component> lines) throws IllegalArgumentException {
        this.sendSignChange(loc, lines, org.bukkit.DyeColor.BLACK);
    }

    /** @deprecated Paper: sendBlockUpdate 를 쓴다. */
    @Deprecated
    default void sendSignChange(org.bukkit.Location loc, java.util.List<? extends net.kyori.adventure.text.Component> lines, org.bukkit.DyeColor dyeColor) throws IllegalArgumentException {
        this.sendSignChange(loc, lines, dyeColor, false);
    }

    /** @deprecated Paper: sendBlockUpdate 를 쓴다. */
    @Deprecated
    default void sendSignChange(org.bukkit.Location loc, java.util.List<? extends net.kyori.adventure.text.Component> lines, boolean hasGlowingText) throws IllegalArgumentException {
        this.sendSignChange(loc, lines, org.bukkit.DyeColor.BLACK, hasGlowingText);
    }

    /** @deprecated Paper: sendBlockUpdate 를 쓴다. */
    @Deprecated
    void sendSignChange(org.bukkit.Location loc, java.util.List<? extends net.kyori.adventure.text.Component> lines, org.bukkit.DyeColor dyeColor, boolean hasGlowingText) throws IllegalArgumentException;

    /** @deprecated Paper: sendBlockUpdate 를 쓴다. */
    @Deprecated
    void sendSignChange(org.bukkit.Location loc, String[] lines) throws IllegalArgumentException;

    /** @deprecated Paper: sendBlockUpdate 를 쓴다. */
    @Deprecated
    void sendSignChange(org.bukkit.Location loc, String[] lines, org.bukkit.DyeColor dyeColor) throws IllegalArgumentException;

    /** @deprecated Paper: sendBlockUpdate 를 쓴다. */
    @Deprecated
    void sendSignChange(org.bukkit.Location loc, String[] lines, org.bukkit.DyeColor dyeColor, boolean hasGlowingText) throws IllegalArgumentException;

    /** Paper getAffectsSpawning: 스폰·사라짐 등에 이 플레이어를 세는가(기본 true). */
    boolean getAffectsSpawning();

    void setAffectsSpawning(boolean affects);

    /** Paper: 이 플레이어에게만 보이는 가상 보더(없으면 null — 월드 보더를 본다). */
    org.bukkit.WorldBorder getWorldBorder();

    /** Paper: 이 플레이어 화면에만 보이는 보더를 건다(null 이거나 월드에 묶인 보더면 월드 보더로 되돌림). 다른 월드의 보더는 UnsupportedOperationException. */
    void setWorldBorder(org.bukkit.WorldBorder border);

    /** Paper lookAt: 클라이언트 시선을 그 자리로 돌린다(playerAnchor 기준). */
    void lookAt(double x, double y, double z, io.papermc.paper.entity.LookAnchor playerAnchor);

    default void lookAt(io.papermc.paper.math.Position position, io.papermc.paper.entity.LookAnchor playerAnchor) {
        this.lookAt(position.x(), position.y(), position.z(), playerAnchor);
    }

    /** Paper lookAt: 엔티티(entityAnchor 자리)를 바라본다. 클라이언트는 그 엔티티를 따라 본다. */
    void lookAt(org.bukkit.entity.Entity entity, io.papermc.paper.entity.LookAnchor playerAnchor, io.papermc.paper.entity.LookAnchor entityAnchor);

    /** Paper isSleepingIgnored: 밤 건너뛰기에서 자는 사람으로 세는가. */
    boolean isSleepingIgnored();

    /** Paper setSleepingIgnored: 켜면 모두가 자거나 이 설정인 때 밤이 넘어간다. */
    void setSleepingIgnored(boolean isSleeping);

    /** Paper getHealthScale: 하트 표시 비율 값(기본 20). */
    double getHealthScale();

    /** Paper setHealthScale: 하트 표시를 이 값에 비례하게 하고 켠다. 0 이하면 IllegalArgumentException. */
    void setHealthScale(double scale) throws IllegalArgumentException;

    /** Paper isHealthScaled. */
    boolean isHealthScaled();

    /** Paper setHealthScaled. */
    void setHealthScaled(boolean scale);

    /** Paper listPlayer: 숨긴 플레이어를 이 플레이어의 탭 목록에 다시 올린다. 올렸으면 true. 볼 수 없는 플레이어면 IllegalStateException. */
    boolean listPlayer(Player other);

    /** Paper unlistPlayer: 이 플레이어의 탭 목록에서 그 플레이어를 뺀다(엔티티는 그대로 보인다). 뺐으면 true. */
    boolean unlistPlayer(Player other);

    /** Paper isListed: 그 플레이어가 이 플레이어의 탭 목록에 올라 있는가. */
    boolean isListed(Player other);

    /** Paper getClientOption: 클라이언트가 보낸 설정 값. */
    <T> T getClientOption(com.destroystokyo.paper.ClientOption<T> type);

    /** Paper getHAProxyAddress: PROXY 프로토콜로 접속했으면 프록시(소켓 상대) 주소, 아니면 null. */
    java.net.InetSocketAddress getHAProxyAddress();

    /** Paper chat: 이 플레이어가 그 글을 친 것처럼 처리한다('/' 로 시작하면 명령). */
    void chat(String msg);

    /** Paper sendLinks: 그 서버 링크 목록을 이 플레이어에게 보낸다(일시정지 메뉴의 서버 링크). */
    void sendLinks(org.bukkit.ServerLinks links);

    /** 기본 시간(나타남 10, 머묾 70, 사라짐 20 틱)으로 제목을 띄운다. */
    @Deprecated
    void sendTitle(String title, String subtitle);

    /** 시간 패킷을 먼저, 그다음 null 이 아닌 제목·부제목을 보낸다. */
    void sendTitle(String title, String subtitle, int fadeIn, int stay, int fadeOut);

    /** 제목을 지우고 시간을 기본값으로 되돌린다. */
    void resetTitle();

    // ---- 낡은 BungeeCord·Paper Title 제목(Paper CraftPlayer 와 같은 패킷)

    /** 제목 시간 패킷만 보낸다. */
    @Deprecated
    void setTitleTimes(int fadeInTicks, int stayTicks, int fadeOutTicks);

    @Deprecated
    void setSubtitle(net.md_5.bungee.api.chat.BaseComponent[] subtitle);

    @Deprecated
    void setSubtitle(net.md_5.bungee.api.chat.BaseComponent subtitle);

    @Deprecated
    void showTitle(net.md_5.bungee.api.chat.BaseComponent[] title);

    @Deprecated
    void showTitle(net.md_5.bungee.api.chat.BaseComponent title);

    @Deprecated
    void showTitle(net.md_5.bungee.api.chat.BaseComponent[] title, net.md_5.bungee.api.chat.BaseComponent[] subtitle, int fadeInTicks, int stayTicks, int fadeOutTicks);

    @Deprecated
    void showTitle(net.md_5.bungee.api.chat.BaseComponent title, net.md_5.bungee.api.chat.BaseComponent subtitle, int fadeInTicks, int stayTicks, int fadeOutTicks);

    /** 시간 → 부제(없으면 빈 글) → 제목. */
    @Deprecated
    void sendTitle(com.destroystokyo.paper.Title title);

    /** 시간 → 부제(있을 때만) → 제목. */
    @Deprecated
    void updateTitle(com.destroystokyo.paper.Title title);

    /** 제목을 지운다(시간은 그대로). */
    @Deprecated
    void hideTitle();

    // ---- 탭 목록 머리말·꼬리말(Paper — 한쪽만 바꾸면 다른 쪽은 그대로 다시 보낸다)

    net.kyori.adventure.text.Component playerListHeader();

    net.kyori.adventure.text.Component playerListFooter();

    @Deprecated
    String getPlayerListHeader();

    @Deprecated
    String getPlayerListFooter();

    @Deprecated
    void setPlayerListHeader(String header);

    @Deprecated
    void setPlayerListFooter(String footer);

    @Deprecated
    void setPlayerListHeaderFooter(String header, String footer);

    @Deprecated
    void setPlayerListHeaderFooter(net.md_5.bungee.api.chat.BaseComponent[] header, net.md_5.bungee.api.chat.BaseComponent[] footer);

    @Deprecated
    void setPlayerListHeaderFooter(net.md_5.bungee.api.chat.BaseComponent header, net.md_5.bungee.api.chat.BaseComponent footer);

    // ---- 보이기·숨기기(Paper: 접속이 없거나 자기 자신이면 아무 일도 없다, 실제로 바뀌면 PlayerHideEntityEvent·PlayerShowEntityEvent)

    /** 플러그인 없는 숨김 — 같은 꼴의 {@link #showPlayer(Player)} 로만 풀린다. */
    @Deprecated
    void hidePlayer(Player player);

    void hidePlayer(org.bukkit.plugin.Plugin plugin, Player player);

    @Deprecated
    void showPlayer(Player player);

    void showPlayer(org.bukkit.plugin.Plugin plugin, Player player);

    boolean canSee(Player player);

    /** 켜진 플러그인만 숨길 수 있다(Paper 와 같은 IllegalArgumentException). */
    void hideEntity(org.bukkit.plugin.Plugin plugin, Entity entity);

    void showEntity(org.bukkit.plugin.Plugin plugin, Entity entity);

    boolean canSee(Entity entity);

    /** 이 플레이어에게만 레벨 이벤트(Paper Player#playEffect(Location, Effect, int)). */
    void playEffect(org.bukkit.Location loc, org.bukkit.Effect effect, int data);

    /** 이 플레이어에게만 레벨 이벤트, 데이터는 효과마다 정해진 종류(Paper Player#playEffect(Location, Effect, T)). */
    <T> void playEffect(org.bukkit.Location loc, org.bukkit.Effect effect, T data);

    // ---- 소리(H4 묶음 C) — 이 플레이어에게만. 분류를 적지 않으면 MASTER, 씨앗을 적지 않으면 서버 난수.

    default void playSound(org.bukkit.Location location, org.bukkit.Sound sound, float volume, float pitch) { playSound(location, sound, org.bukkit.SoundCategory.MASTER, volume, pitch); }

    default void playSound(org.bukkit.Location location, String sound, float volume, float pitch) { playSound(location, sound, org.bukkit.SoundCategory.MASTER, volume, pitch); }

    default void playSound(org.bukkit.Location location, org.bukkit.Sound sound, org.bukkit.SoundCategory category, float volume, float pitch) {
        playSound(location, sound, category, volume, pitch, java.util.concurrent.ThreadLocalRandom.current().nextLong());
    }

    default void playSound(org.bukkit.Location location, String sound, org.bukkit.SoundCategory category, float volume, float pitch) {
        playSound(location, sound, category, volume, pitch, java.util.concurrent.ThreadLocalRandom.current().nextLong());
    }

    /** 그 지점에서 나는 소리(거리는 클라이언트가 크기로 줄인다). 인자 중 null 이 있으면 아무 일도 없다. */
    void playSound(org.bukkit.Location location, org.bukkit.Sound sound, org.bukkit.SoundCategory category, float volume, float pitch, long seed);

    /** 이름(리소스 id)으로. 리소스 id 가 아니면 IllegalArgumentException. */
    void playSound(org.bukkit.Location location, String sound, org.bukkit.SoundCategory category, float volume, float pitch, long seed);

    default void playSound(Entity entity, org.bukkit.Sound sound, float volume, float pitch) { playSound(entity, sound, org.bukkit.SoundCategory.MASTER, volume, pitch); }

    default void playSound(Entity entity, String sound, float volume, float pitch) { playSound(entity, sound, org.bukkit.SoundCategory.MASTER, volume, pitch); }

    default void playSound(Entity entity, org.bukkit.Sound sound, org.bukkit.SoundCategory category, float volume, float pitch) {
        playSound(entity, sound, category, volume, pitch, java.util.concurrent.ThreadLocalRandom.current().nextLong());
    }

    default void playSound(Entity entity, String sound, org.bukkit.SoundCategory category, float volume, float pitch) {
        playSound(entity, sound, category, volume, pitch, java.util.concurrent.ThreadLocalRandom.current().nextLong());
    }

    /** 그 엔티티에 붙어 따라가는 소리(이 플레이어에게만). */
    void playSound(Entity entity, org.bukkit.Sound sound, org.bukkit.SoundCategory category, float volume, float pitch, long seed);

    void playSound(Entity entity, String sound, org.bukkit.SoundCategory category, float volume, float pitch, long seed);

    default void stopSound(org.bukkit.Sound sound) { stopSound(sound, null); }

    default void stopSound(String sound) { stopSound(sound, null); }

    default void stopSound(org.bukkit.Sound sound, org.bukkit.SoundCategory category) { stopSound(sound.getKey().getKey(), category); }

    /** 그 소리를 멈춘다. 분류가 null 이면 MASTER 분류만(CraftBukkit 과 같다). 리소스 id 가 아니면 IllegalArgumentException. */
    void stopSound(String sound, org.bukkit.SoundCategory category);

    /** 그 분류의 소리를 모두 멈춘다. */
    void stopSound(org.bukkit.SoundCategory category);

    void stopAllSounds();

    // ---- 입자(H4 묶음 C) — 이 플레이어에게만, 거리와 관계없이. 퍼짐 0·extra 1·force false 가 기본(Bukkit Player 와 같다).

    default void spawnParticle(org.bukkit.Particle particle, org.bukkit.Location location, int count) { spawnParticle(particle, location.getX(), location.getY(), location.getZ(), count); }

    default void spawnParticle(org.bukkit.Particle particle, double x, double y, double z, int count) { spawnParticle(particle, x, y, z, count, null); }

    default <T> void spawnParticle(org.bukkit.Particle particle, org.bukkit.Location location, int count, T data) { spawnParticle(particle, location.getX(), location.getY(), location.getZ(), count, data); }

    default <T> void spawnParticle(org.bukkit.Particle particle, double x, double y, double z, int count, T data) { spawnParticle(particle, x, y, z, count, 0, 0, 0, data); }

    default void spawnParticle(org.bukkit.Particle particle, org.bukkit.Location location, int count, double offsetX, double offsetY, double offsetZ) {
        spawnParticle(particle, location.getX(), location.getY(), location.getZ(), count, offsetX, offsetY, offsetZ);
    }

    default void spawnParticle(org.bukkit.Particle particle, double x, double y, double z, int count, double offsetX, double offsetY, double offsetZ) {
        spawnParticle(particle, x, y, z, count, offsetX, offsetY, offsetZ, null);
    }

    default <T> void spawnParticle(org.bukkit.Particle particle, org.bukkit.Location location, int count, double offsetX, double offsetY, double offsetZ, T data) {
        spawnParticle(particle, location.getX(), location.getY(), location.getZ(), count, offsetX, offsetY, offsetZ, data);
    }

    default <T> void spawnParticle(org.bukkit.Particle particle, double x, double y, double z, int count, double offsetX, double offsetY, double offsetZ, T data) {
        spawnParticle(particle, x, y, z, count, offsetX, offsetY, offsetZ, 1, data);
    }

    default void spawnParticle(org.bukkit.Particle particle, org.bukkit.Location location, int count, double offsetX, double offsetY, double offsetZ, double extra) {
        spawnParticle(particle, location.getX(), location.getY(), location.getZ(), count, offsetX, offsetY, offsetZ, extra);
    }

    default void spawnParticle(org.bukkit.Particle particle, double x, double y, double z, int count, double offsetX, double offsetY, double offsetZ, double extra) {
        spawnParticle(particle, x, y, z, count, offsetX, offsetY, offsetZ, extra, null);
    }

    default <T> void spawnParticle(org.bukkit.Particle particle, org.bukkit.Location location, int count, double offsetX, double offsetY, double offsetZ, double extra, T data) {
        spawnParticle(particle, location.getX(), location.getY(), location.getZ(), count, offsetX, offsetY, offsetZ, extra, data);
    }

    default <T> void spawnParticle(org.bukkit.Particle particle, double x, double y, double z, int count, double offsetX, double offsetY, double offsetZ, double extra, T data) {
        spawnParticle(particle, x, y, z, count, offsetX, offsetY, offsetZ, extra, data, false);
    }

    default <T> void spawnParticle(org.bukkit.Particle particle, org.bukkit.Location location, int count, double offsetX, double offsetY, double offsetZ, double extra, T data, boolean force) {
        spawnParticle(particle, location.getX(), location.getY(), location.getZ(), count, offsetX, offsetY, offsetZ, extra, data, force);
    }

    /** data 형이 {@link org.bukkit.Particle#getDataType()} 과 맞지 않거나 필요한데 null 이면 IllegalArgumentException. */
    <T> void spawnParticle(org.bukkit.Particle particle, double x, double y, double z, int count, double offsetX, double offsetY, double offsetZ, double extra, T data, boolean force);

    /** Paper 1.21.1 Player.Spigot. 기본 몸은 Paper 처럼 UnsupportedOperationException — CraftPlayer 가 채운다. */
    class Spigot extends Entity.Spigot {

        public java.net.InetSocketAddress getRawAddress() { throw new UnsupportedOperationException("Not supported yet."); }

        public void respawn() { throw new UnsupportedOperationException("Not supported yet."); }

        public java.util.Set<Player> getHiddenPlayers() { throw new UnsupportedOperationException("Not supported yet."); }

        @Deprecated
        @Override
        public void sendMessage(net.md_5.bungee.api.chat.BaseComponent component) { throw new UnsupportedOperationException("Not supported yet."); }

        @Deprecated
        @Override
        public void sendMessage(net.md_5.bungee.api.chat.BaseComponent... components) { throw new UnsupportedOperationException("Not supported yet."); }

        @Deprecated
        public void sendMessage(net.md_5.bungee.api.ChatMessageType position, net.md_5.bungee.api.chat.BaseComponent component) { throw new UnsupportedOperationException("Not supported yet."); }

        @Deprecated
        public void sendMessage(net.md_5.bungee.api.ChatMessageType position, net.md_5.bungee.api.chat.BaseComponent... components) { throw new UnsupportedOperationException("Not supported yet."); }

        @Deprecated
        public void sendMessage(net.md_5.bungee.api.ChatMessageType position, java.util.UUID sender, net.md_5.bungee.api.chat.BaseComponent component) { throw new UnsupportedOperationException("Not supported yet."); }

        @Deprecated
        public void sendMessage(net.md_5.bungee.api.ChatMessageType position, java.util.UUID sender, net.md_5.bungee.api.chat.BaseComponent... components) { throw new UnsupportedOperationException("Not supported yet."); }

        @Deprecated
        public int getPing() { throw new UnsupportedOperationException("Not supported yet."); }
    }

    @Override
    Spigot spigot();














    /**
     * Sends the component to the player
     *
     * @param component the components to send
     * @deprecated use {@code sendMessage} methods that accept {@link net.kyori.adventure.text.Component}
     */
    @Override
    @Deprecated
    public default void sendMessage(@NotNull net.md_5.bungee.api.chat.BaseComponent component) {
        spigot().sendMessage(component);
    }

    /**
     * Sends an array of components as a single message to the player
     *
     * @param components the components to send
     * @deprecated use {@code sendMessage} methods that accept {@link net.kyori.adventure.text.Component}
     */
    @Override
    @Deprecated
    public default void sendMessage(@NotNull net.md_5.bungee.api.chat.BaseComponent... components) {
        spigot().sendMessage(components);
    }

    /**
     * Sends an array of components as a single message to the specified screen position of this player
     *
     * @deprecated This is unlikely the API you want to use. See {@link #sendActionBar(String)} for a more proper Action Bar API. This deprecated API may send unsafe items to the client.
     * @param position the screen position
     * @param components the components to send
     */
    @Deprecated
    public default void sendMessage(net.md_5.bungee.api.ChatMessageType position, net.md_5.bungee.api.chat.BaseComponent... components) {
        spigot().sendMessage(position, components);
    }

    /**
     * Gets the player's progress towards an advancement.
     *
     * @param advancement the advancement
     * @return the progress
     */
    @org.jetbrains.annotations.NotNull
    org.bukkit.advancement.AdvancementProgress getAdvancementProgress(@org.jetbrains.annotations.NotNull org.bukkit.advancement.Advancement advancement);

    /**
     * Render a map and send it to the player in its entirety. This may be
     * used when streaming the map in the normal manner is not desirable.
     *
     * @param map The map to be sent
     */
    void sendMap(@org.jetbrains.annotations.NotNull org.bukkit.map.MapView map);

    /** 지금 누르고 있는 키. */
    org.bukkit.Input getCurrentInput();

    // Paper end - entity effect API

    /**
     * Gives the player the items following full vanilla logic,
     * making the player drop the items that did not fit into
     * the inventory.
     *
     * @param items the items to give.
     * @return the result of this method, holding leftovers and spawned items.
     */
    default PlayerGiveResult give(final ItemStack ... items) {
        return this.give(List.of(items));
    }

    /**
     * Gives the player those items following full vanilla logic,
     * making the player drop the items that did not fit into
     * the inventory.
     *
     * @param items the items to give
     * @return the result of this method, holding leftovers and spawned items.
     */
    default PlayerGiveResult give(final Collection<ItemStack> items) {
        return this.give(items, true);
    }

    int getDeathScreenScore();

    void setDeathScreenScore(int score);

    io.papermc.paper.entity.PlayerGiveResult give(java.util.Collection<org.bukkit.inventory.ItemStack> items, boolean dropIfFull);
}
