package net.minecraft.server;

import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.server.level.ServerPlayer;

/**
 * 플레이어 발전 과제 보기(Mojang 이름 shim, 2026-12-18): 진행은 서버 발전 과제(world/advancements/&lt;uuid&gt;.json 의 서버 {@code PlayerAdvancements})가
 * 가진다 — 달성·취소·보내기·탭 고르기·저장을 그 길로 보낸다. {@code ServerPlayer.advancements} 리다이렉트가 플레이어마다 하나를 준다
 * ({@code NmsAdvancements.playerAdvancements}). 트리거({@code CriteriaTriggers.*.trigger})는 이 객체를 거치지 않고 서버 트리거로 간다
 * (연결 줄 8-server-commands-stats.links).
 * 진행 객체({@code getOrStartProgress})는 서버 진행을 부를 때마다 비추는 {@code NmsAdvancementProgress}(과제마다 하나).
 * <p>Paper 와 다른 점: 리스너 표({@code criterionData})는 Paper 처럼 있지만 바닐라 과제의 리스너는 서버가 들어 비어서 시작한다 —
 * 플러그인이 붙인 리스너(자기 트리거)는 Paper 몸통 그대로 돈다.
 * 월드 밖 플레이어(플러그인이 만든 가짜 플레이어)는 서버 발전 과제가 없어 달성·취소가 늘 거짓이다(Paper 는 저장되지 않는 메모리 진행을 든다).
 */
class PlayerAdvancements {

    // 두 모드(설계 player-advancements-internals-2026-12-23.md): 서버를 비추는 객체(furnaceOwn=false) 와, 플러그인이 월드 밖 플레이어로 생성자를 불러 만든
    // 스스로 든 객체(true). 아래 필드는 Paper 와 이름·형이 같고 스스로 든 객체만 쓴다. 스스로 든 객체의 몸통은 Paper 순서 그대로다.
    private final boolean furnaceOwn;
    private net.minecraft.server.players.PlayerList playerList;
    private java.nio.file.Path playerSavePath;
    private net.minecraft.advancements.AdvancementTree tree;
    private java.util.Map<AdvancementHolder, net.minecraft.advancements.AdvancementProgress> progress;
    private java.util.Set<AdvancementHolder> visible;
    private java.util.Set<AdvancementHolder> progressChanged;
    private java.util.Set<net.minecraft.advancements.AdvancementNode> rootsToUpdate;
    private AdvancementHolder lastSelectedTab;
    private boolean isFirstPacket;
    private com.mojang.serialization.Codec<PlayerAdvancements.Data> codec;
    /** 저장 파일을 읽지 못했으면 덮어쓰지 않는다. */
    private boolean furnaceKeepFile;

    private ServerPlayer player;

    /** Paper criterionData: 트리거마다 이 플레이어의 리스너(SimpleCriterionTrigger 의 Paper 몸통이 읽고 쓴다). 바닐라 과제의 리스너는 서버가 든다. */
    public final java.util.Map<Object, java.util.Set<Object>> criterionData = new java.util.IdentityHashMap<>();

    private final java.util.Map<String, net.minecraft.advancements.AdvancementProgress> furnaceProgress = new java.util.concurrent.ConcurrentHashMap<>();

    /** 호환 모듈 전용. */
    public PlayerAdvancements(ServerPlayer player) {
        super();
        this.furnaceOwn = false;
        this.player = java.util.Objects.requireNonNull(player, "player");
    }

    /**
     * Paper 생성자. 접속한 플레이어로 부르면 서버 진행을 비추는 객체가 되고(파일의 주인은 서버 하나), 월드 밖 플레이어면 경로의 파일을 스스로 읽고 쓴다.
     * DataFixer 는 쓰지 않는다: 1.21.1 파일만 읽는다.
     */
    public PlayerAdvancements(com.mojang.datafixers.DataFixer dataFixer, net.minecraft.server.players.PlayerList playerList,
                              ServerAdvancementManager advancementLoader, java.nio.file.Path filePath, ServerPlayer owner) {
        super();
        this.player = java.util.Objects.requireNonNull(owner, "owner");
        this.furnaceOwn = owner.furnaceDetached();
        this.playerList = playerList;
        this.playerSavePath = filePath;
        this.codec = PlayerAdvancements.Data.CODEC;
        if (!furnaceOwn) return;
        this.progress = new java.util.LinkedHashMap<>();
        this.visible = new java.util.HashSet<>();
        this.progressChanged = new java.util.HashSet<>();
        this.rootsToUpdate = new java.util.HashSet<>();
        this.isFirstPacket = true;
        this.tree = advancementLoader.tree();
        org.domi.furnace.compat.nms.NmsAdvancements.detachedAdvancements(owner, this);
        load(advancementLoader);
    }

    /** 바닐라 setPlayer: 되살아난 플레이어 객체로 바꿔 단다(같은 진행). */
    public void setPlayer(ServerPlayer player) { this.player = java.util.Objects.requireNonNull(player, "player"); }

    private org.domi.furnace.api.entity.Player api() {
        ServerPlayer p = player;
        return p.furnaceDetached() ? null : (org.domi.furnace.api.entity.Player) p.getBukkitEntity().furnaceHandle();
    }

    private org.domi.furnace.api.advancement.Advancements.Progress progress(AdvancementHolder advancement) {
        return progress(advancement.id().toString());
    }

    private org.domi.furnace.api.advancement.Advancements.Progress progress(String id) {
        var api = api();
        return api == null ? null : org.domi.furnace.api.Furnace.server().advancements().progress(api, id);
    }

    /** 바닐라 getOrStartProgress: 그 과제의 진행(같은 과제면 같은 객체, 서버 진행을 비춘다 — 모르는 과제·월드 밖 플레이어는 빈 진행). */
    public net.minecraft.advancements.AdvancementProgress getOrStartProgress(AdvancementHolder advancement) {
        if (furnaceOwn) {
            var own = progress.get(advancement);
            if (own == null) startProgress(advancement, own = new net.minecraft.advancements.AdvancementProgress());
            return own;
        }
        return furnaceProgress.computeIfAbsent(advancement.id().toString(),
                id -> new org.domi.furnace.compat.nms.NmsAdvancementProgress(() -> progress(id)));
    }

    /** 바닐라 stopListening: 모든 트리거에서 이 플레이어의 리스너를 떼고(Paper 몸통), 서버 리스너도 뗀다 — 다시 붙이는 것은 reload. */
    public void stopListening() {
        if (furnaceOwn) {
            org.domi.furnace.compat.nms.NmsAdvancements.removeTriggerListeners(this);
            return;
        }
        org.domi.furnace.compat.nms.NmsAdvancements.removeTriggerListeners(this);
        var api = api();
        if (api != null) org.domi.furnace.compat.nms.NmsChunks.bridge().advancementsStopListening(api);
    }

    /** 바닐라 reload: 리스너를 떼고 저장 파일을 지금 과제 표로 다시 읽는다(저장하지 않은 진행은 버린다). 과제 표는 서버 것이라 인자는 쓰지 않는다. */
    public void reload(ServerAdvancementManager manager) {
        if (furnaceOwn) {
            stopListening();
            progress.clear();
            visible.clear();
            rootsToUpdate.clear();
            progressChanged.clear();
            isFirstPacket = true;
            lastSelectedTab = null;
            furnaceKeepFile = false;
            tree = manager.tree();
            load(manager);
            return;
        }
        stopListening();
        var api = api();
        if (api != null) org.domi.furnace.compat.nms.NmsChunks.bridge().advancementsReload(api);
    }

    /** 바닐라 award: 그 기준을 달성(이미 했거나 없는 기준이면 거짓). 과제를 다 이루면 서버가 보상·알림·이벤트를 바닐라 순서대로 낸다. */
    public boolean award(AdvancementHolder advancement, String criterionName) {
        if (furnaceOwn) return furnaceAward(advancement, criterionName);
        var p = progress(advancement);
        return p != null && p.award(criterionName);
    }

    /** 바닐라 revoke: 그 기준을 취소(안 했거나 없는 기준이면 거짓). */
    public boolean revoke(AdvancementHolder advancement, String criterionName) {
        if (furnaceOwn) return furnaceRevoke(advancement, criterionName);
        var p = progress(advancement);
        return p != null && p.revoke(criterionName);
    }

    /** 바닐라 비공개 asData: 하나라도 이룬 진행. */
    private PlayerAdvancements.Data asData() {
        if (furnaceOwn) {
            java.util.Map<net.minecraft.resources.ResourceLocation, net.minecraft.advancements.AdvancementProgress> map = new java.util.LinkedHashMap<>();
            progress.forEach((holder, one) -> {
                if (one.hasProgress()) map.put(holder.id(), one);
            });
            return new PlayerAdvancements.Data(map);
        }
        return org.domi.furnace.compat.nms.NmsAdvancementData.read(PlayerAdvancements.Data.CODEC, api());
    }

    /** 바닐라 비공개 applyFrom: 보상·알림 없이 진행만 덮어 넣는다. */
    private void applyFrom(ServerAdvancementManager manager, PlayerAdvancements.Data data) {
        if (furnaceOwn) {
            data.map().forEach((id, one) -> {
                AdvancementHolder holder = manager.get(id);
                if (holder == null) {
                    if (id.getNamespace().equals("minecraft")) LOG.warn("Ignored advancement '{}' in progress file {} - it doesn't exist anymore?", id, playerSavePath);
                    return;
                }
                startProgress(holder, one);
                progressChanged.add(holder);
                markForVisibilityUpdate(holder);
            });
            return;
        }
        org.domi.furnace.compat.nms.NmsAdvancementData.apply(PlayerAdvancements.Data.CODEC, api(), data);
    }

    /** 바닐라 비공개 startProgress: 그 진행을 과제의 조건에 맞춰 서버에 넣는다. */
    private void startProgress(AdvancementHolder advancement, net.minecraft.advancements.AdvancementProgress progress) {
        if (furnaceOwn) {
            progress.update(advancement.value().requirements());
            this.progress.put(advancement, progress);
            return;
        }
        progress.update(advancement.value().requirements());
        org.domi.furnace.compat.nms.NmsAdvancementData.apply(api(), advancement, progress);
    }

    /** 바닐라 비공개 load: 저장 파일을 지금 과제 표로 다시 읽는다. */
    private void load(ServerAdvancementManager manager) {
        if (furnaceOwn) {
            furnaceLoad(manager);
            return;
        }
        var api = api();
        if (api != null) org.domi.furnace.compat.nms.NmsChunks.bridge().advancementsReload(api);
    }

    private void markForVisibilityUpdate(AdvancementHolder advancement) {
        if (furnaceOwn) {
            var node = tree.get(advancement.id());
            if (node != null) rootsToUpdate.add(node.root());
            return;
        }
        var api = api();
        if (api != null) org.domi.furnace.compat.nms.NmsChunks.bridge().advancementsMarkVisibility(api, advancement.id().toString());
    }

    /** 처음 쓸 때 서버가 보이는 집합을 베낀다. 여기서 바꾼 것은 서버로 보내지 않는다(서버는 같은 식으로 스스로 센다). */
    private java.util.Set<String> furnaceVisible;

    private void updateTreeVisibility(net.minecraft.advancements.AdvancementNode root, java.util.Set<AdvancementHolder> added,
                                      java.util.Set<net.minecraft.resources.ResourceLocation> removed) {
        if (furnaceOwn) {
            net.minecraft.server.advancements.AdvancementVisibilityEvaluator.evaluateVisibility(root, node -> getOrStartProgress(node.holder()).isDone(),
                    (node, shown) -> {
                        AdvancementHolder holder = node.holder();
                        if (shown) {
                            if (visible.add(holder)) {
                                added.add(holder);
                                if (progress.containsKey(holder)) progressChanged.add(holder);
                            }
                        } else if (visible.remove(holder)) removed.add(holder.id());
                    });
            return;
        }
        if (furnaceVisible == null) {
            var api = api();
            furnaceVisible = new java.util.HashSet<>(api == null ? java.util.Set.<String>of() : org.domi.furnace.compat.nms.NmsChunks.bridge().advancementsVisible(api));
        }
        net.minecraft.server.advancements.AdvancementVisibilityEvaluator.evaluateVisibility(root, node -> getOrStartProgress(node.holder()).isDone(),
                (node, visible) -> {
                    AdvancementHolder holder = node.holder();
                    if (visible) {
                        if (furnaceVisible.add(holder.id().toString())) added.add(holder);
                    } else if (furnaceVisible.remove(holder.id().toString())) removed.add(holder.id());
                });
    }

    /** 바닐라 flushDirty: 바뀐 진행을 그 플레이어에게 바로 보낸다(서버가 틱마다도 보낸다). 인자 플레이어는 바닐라처럼 받는 쪽이다. */
    public void flushDirty(ServerPlayer player) {
        if (furnaceOwn) {
            furnaceFlush(player);
            return;
        }
        if (player.furnaceDetached()) return;
        org.domi.furnace.compat.nms.NmsChunks.bridge().advancementsFlush((org.domi.furnace.api.entity.Player) player.getBukkitEntity().furnaceHandle());
    }

    /** 바닐라 setSelectedTab: 보이는 뿌리 과제면 그 탭, 아니면 없음 — 바뀌면 알린다. */
    public void setSelectedTab(AdvancementHolder advancement) {
        if (furnaceOwn) {
            var old = lastSelectedTab;
            lastSelectedTab = advancement != null && advancement.value().parent().isEmpty() && advancement.value().display().isPresent() ? advancement : null;
            if (old != lastSelectedTab && this.player.connection != null) {
                this.player.connection.send(new net.minecraft.network.protocol.game.ClientboundSelectAdvancementsTabPacket(lastSelectedTab == null ? null : lastSelectedTab.id()));
            }
            return;
        }
        var api = api();
        if (api != null) org.domi.furnace.compat.nms.NmsChunks.bridge().advancementsSelectTab(api, advancement == null ? null : advancement.id().toString());
    }

    /** 바닐라 save: 진행을 지금 파일에 쓴다. */
    public void save() {
        if (furnaceOwn) {
            furnaceSave();
            return;
        }
        var api = api();
        if (api != null) org.domi.furnace.compat.nms.NmsChunks.bridge().advancementsSave(api);
    }

    // ------------------------------------------------------------------ 스스로 든 객체(Paper 몸통 순서)

    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger("net.minecraft.server.PlayerAdvancements");
    /** 1.21.1 세계 데이터 판. 이보다 낮은 파일은 올리지 않고 그대로 둔다. */
    private static final int DATA_VERSION = org.domi.furnace.api.GameVersion.DATA_VERSION;

    private static org.bukkit.advancement.Advancement furnaceBukkit(AdvancementHolder advancement) {
        var id = advancement.id();
        return org.bukkit.Bukkit.getAdvancement(new org.bukkit.NamespacedKey(id.getNamespace(), id.getPath()));
    }

    /** 기준 표(이름 → Criterion). Criterion 형식은 전체 껍데기에만 있다. */
    @SuppressWarnings("unchecked")
    private static java.util.Set<java.util.Map.Entry<Object, Object>> furnaceCriteria(AdvancementHolder advancement) {
        return ((java.util.Map<Object, Object>) (java.util.Map<?, ?>) advancement.value().criteria()).entrySet();
    }

    private boolean furnaceAward(AdvancementHolder advancement, String criterionName) {
        boolean granted = false;
        var one = getOrStartProgress(advancement);
        boolean wasDone = one.isDone();
        if (one.grantProgress(criterionName)) {
            if (!new com.destroystokyo.paper.event.player.PlayerAdvancementCriterionGrantEvent(player.getBukkitEntity(), furnaceBukkit(advancement), criterionName).callEvent()) {
                one.revokeProgress(criterionName);
                return false;
            }
            unregisterListeners(advancement);
            progressChanged.add(advancement);
            granted = true;
            if (!wasDone && one.isDone()) {
                net.kyori.adventure.text.Component message = advancement.value().display()
                        .flatMap(display -> java.util.Optional.ofNullable(display.shouldAnnounceChat()
                                ? io.papermc.paper.adventure.PaperAdventure.asAdventure(display.getType().createAnnouncement(advancement, player)) : null))
                        .orElse(null);
                var done = new org.bukkit.event.player.PlayerAdvancementDoneEvent(player.getBukkitEntity(), furnaceBukkit(advancement), message);
                org.bukkit.Bukkit.getPluginManager().callEvent(done);
                org.domi.furnace.compat.nms.NmsAdvancements.grant(advancement.value().rewards(), player);
                advancement.value().display().ifPresent(display -> {
                    if (done.message() != null && player.serverLevel().getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_ANNOUNCE_ADVANCEMENTS)) {
                        playerList.broadcastSystemMessage(io.papermc.paper.adventure.PaperAdventure.asVanilla(done.message()), false);
                    }
                });
            }
        }
        if (!wasDone && one.isDone()) markForVisibilityUpdate(advancement);
        return granted;
    }

    private boolean furnaceRevoke(AdvancementHolder advancement, String criterionName) {
        boolean revoked = false;
        var one = getOrStartProgress(advancement);
        boolean wasDone = one.isDone();
        if (one.revokeProgress(criterionName)) {
            registerListeners(advancement);
            progressChanged.add(advancement);
            revoked = true;
        }
        if (wasDone && !one.isDone()) markForVisibilityUpdate(advancement);
        return revoked;
    }

    private void furnaceLoad(ServerAdvancementManager manager) {
        if (java.nio.file.Files.isRegularFile(playerSavePath)) {
            try (var reader = new com.google.gson.stream.JsonReader(java.nio.file.Files.newBufferedReader(playerSavePath, java.nio.charset.StandardCharsets.UTF_8))) {
                reader.setLenient(false);
                var json = com.google.gson.JsonParser.parseReader(reader).getAsJsonObject();
                var version = json.remove("DataVersion");
                if (version == null || version.getAsInt() < DATA_VERSION) throw new com.google.gson.JsonParseException("Unsupported data version: " + version);
                applyFrom(manager, org.domi.furnace.compat.nms.NmsAdvancementData.parse(codec, json));
            } catch (java.io.IOException e) {
                furnaceKeepFile = true;
                LOG.error("Couldn't access player advancements in {}", playerSavePath, e);
            } catch (RuntimeException e) {
                furnaceKeepFile = true;
                LOG.error("Couldn't parse player advancements in {}", playerSavePath, e);
            }
        }
        // checkForAutomaticTriggers: 기준이 없는 과제는 바로 보상
        for (AdvancementHolder holder : manager.getAllAdvancements()) {
            var advancement = holder.value();
            if (advancement.criteria().isEmpty()) {
                furnaceAward(holder, "");
                org.domi.furnace.compat.nms.NmsAdvancements.grant(advancement.rewards(), player);
            }
        }
        for (AdvancementHolder holder : manager.getAllAdvancements()) registerListeners(holder);
    }

    private void furnaceSave() {
        if (furnaceKeepFile) return;
        var encoded = org.domi.furnace.compat.nms.NmsAdvancementData.encode(codec, asData()).getAsJsonObject();
        encoded.addProperty("DataVersion", DATA_VERSION);
        try {
            if (playerSavePath.getParent() != null) java.nio.file.Files.createDirectories(playerSavePath.getParent());
            try (var writer = java.nio.file.Files.newBufferedWriter(playerSavePath, java.nio.charset.StandardCharsets.UTF_8)) {
                new com.google.gson.GsonBuilder().setPrettyPrinting().create().toJson(encoded, writer);
            }
        } catch (com.google.gson.JsonIOException | java.io.IOException e) {
            LOG.error("Couldn't save player advancements to {}", playerSavePath, e);
        }
    }

    private void registerListeners(AdvancementHolder advancement) {
        var one = getOrStartProgress(advancement);
        if (one.isDone()) return;
        for (var entry : furnaceCriteria(advancement)) {
            var criterion = one.getCriterion((String) entry.getKey());
            if (criterion != null && !criterion.isDone()) {
                org.domi.furnace.compat.nms.NmsAdvancements.triggerListener(this, advancement, (String) entry.getKey(), entry.getValue(), true);
            }
        }
    }

    private void unregisterListeners(AdvancementHolder advancement) {
        var one = getOrStartProgress(advancement);
        for (var entry : furnaceCriteria(advancement)) {
            var criterion = one.getCriterion((String) entry.getKey());
            if (criterion != null && (criterion.isDone() || one.isDone())) {
                org.domi.furnace.compat.nms.NmsAdvancements.triggerListener(this, advancement, (String) entry.getKey(), entry.getValue(), false);
            }
        }
    }

    private void furnaceFlush(ServerPlayer target) {
        if (!isFirstPacket && rootsToUpdate.isEmpty() && progressChanged.isEmpty()) return;
        java.util.Map<net.minecraft.resources.ResourceLocation, net.minecraft.advancements.AdvancementProgress> changed = new java.util.HashMap<>();
        java.util.Set<AdvancementHolder> added = new java.util.HashSet<>();
        java.util.Set<net.minecraft.resources.ResourceLocation> removed = new java.util.HashSet<>();
        for (var root : rootsToUpdate) updateTreeVisibility(root, added, removed);
        rootsToUpdate.clear();
        for (AdvancementHolder holder : progressChanged) {
            if (visible.contains(holder)) changed.put(holder.id(), progress.get(holder));
        }
        progressChanged.clear();
        if ((!changed.isEmpty() || !added.isEmpty() || !removed.isEmpty()) && target.connection != null) {
            target.connection.send(new net.minecraft.network.protocol.game.ClientboundUpdateAdvancementsPacket(isFirstPacket, added, removed, changed, true));
        }
        isFirstPacket = false;
    }
}
