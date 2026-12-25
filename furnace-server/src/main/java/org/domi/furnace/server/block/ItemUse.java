// 아이템 사용(바닐라 ServerPlayerGameMode.useItem → ItemStack.use → Item.use)과 블록 아이템이 아닌 아이템의 블록 쓰기(Item.useOn).
// Item.use: 양동이(뜨기·붓기)·유리병·물 위에 놓는 블록 아이템(연잎·개구리알)·갑옷/겉날개 장착(Equipable).
// Item.useOn: 부싯돌·화염구·뼛가루·괭이·삽·도끼·밀랍·가위·물병(진흙)·디버그 막대·나침반(자석석)·엔더의 눈.
// 먹기·마시기·활처럼 오래 쓰는 아이템과 엔티티를 만드는 아이템은 엔티티 체계에서.
package org.domi.furnace.server.block;

import java.util.Map;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.block.types.BaseFireBlock;
import org.domi.furnace.server.block.types.BonemealableBlock;
import org.domi.furnace.server.block.types.BucketPickup;
import org.domi.furnace.server.block.types.CampfireBlock;
import org.domi.furnace.server.block.types.CandleBlock;
import org.domi.furnace.server.block.types.CandleCakeBlock;
import org.domi.furnace.server.block.types.EndPortalFrameBlock;
import org.domi.furnace.server.block.types.GrowingPlantBlock;
import org.domi.furnace.server.block.types.WeatheringCopper;
import org.domi.furnace.server.entity.EquipmentSlot;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.menu.Stacks;
import org.domi.furnace.server.item.ComponentPatch;
import org.domi.furnace.server.item.Equippable;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.item.ItemTools;

@VanillaPort({
    "net.minecraft.server.level.ServerPlayerGameMode",
    "net.minecraft.world.item.ItemStack",
    "net.minecraft.world.item.Item"
})
public final class ItemUse {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(ItemUse.class);

    private ItemUse() {}

    private static final Prop LIT = B.prop("lit"), AGE = B.prop("age");
    private static final int GRASS_BLOCK = B.id("grass_block"), DIRT = B.id("dirt"), COARSE_DIRT = B.id("coarse_dirt"),
            PODZOL = B.id("podzol"), MYCELIUM = B.id("mycelium"), ROOTED_DIRT = B.id("rooted_dirt"), DIRT_PATH = B.id("dirt_path"),
            FARMLAND = B.id("farmland"), WATER = B.id("water"), SEAGRASS = B.id("seagrass"), END_PORTAL = B.id("end_portal"),
            END_PORTAL_FRAME = B.id("end_portal_frame"), LODESTONE = B.id("lodestone"), MUD = B.id("mud");

    /** AxeItem.STRIPPABLES. */
    private static final Map<Integer, Integer> STRIPPABLES = new java.util.HashMap<>();

    static {
        for (String wood : new String[] {"oak", "spruce", "birch", "jungle", "acacia", "dark_oak", "pale_oak", "cherry", "mangrove"}) {
            STRIPPABLES.put(B.id(wood + "_wood"), B.id("stripped_" + wood + "_wood"));
            STRIPPABLES.put(B.id(wood + "_log"), B.id("stripped_" + wood + "_log"));
        }
        for (String n : new String[] {"warped_stem", "warped_hyphae", "crimson_stem", "crimson_hyphae", "bamboo_block"}) {
            STRIPPABLES.put(B.id(n), B.id("stripped_" + n));
        }
    }

    /** HoneycombItem.WAXABLES — 구리 사슬 블록 → waxed_ 붙인 블록. */
    private static final String[] WAXABLE = {"copper_block", "exposed_copper", "weathered_copper", "oxidized_copper",
            "cut_copper", "exposed_cut_copper", "weathered_cut_copper", "oxidized_cut_copper", "cut_copper_slab",
            "exposed_cut_copper_slab", "weathered_cut_copper_slab", "oxidized_cut_copper_slab", "cut_copper_stairs",
            "exposed_cut_copper_stairs", "weathered_cut_copper_stairs", "oxidized_cut_copper_stairs", "chiseled_copper",
            "exposed_chiseled_copper", "weathered_chiseled_copper", "oxidized_chiseled_copper", "copper_door", "exposed_copper_door",
            "weathered_copper_door", "oxidized_copper_door", "copper_trapdoor", "exposed_copper_trapdoor", "weathered_copper_trapdoor",
            "oxidized_copper_trapdoor", "copper_grate", "exposed_copper_grate", "weathered_copper_grate", "oxidized_copper_grate",
            "copper_bulb", "exposed_copper_bulb", "weathered_copper_bulb", "oxidized_copper_bulb"};
    private static final Map<Integer, Integer> WAX_ON = new java.util.HashMap<>(), WAX_OFF = new java.util.HashMap<>();

    static {
        for (String n : WAXABLE) {
            WAX_ON.put(B.id(n), B.id("waxed_" + n));
            WAX_OFF.put(B.id("waxed_" + n), B.id(n));
        }
    }

    private static String name(ItemStack s) { return ItemTools.itemName(s); }

    private static ItemStack stack(String item) { return new ItemStack(ItemContext.id("minecraft:item", item), 1); }

    // ------------------------------------------------------------------ ServerPlayerGameMode.useItem

    /** useItem(player, level, stack, hand): 관전자·재사용 대기면 PASS, 아니면 Item.use 후 바뀐 스택을 손에. */
    public static InteractionResult useItem(BlockLevel level, BlockActor player, int hand) {
        if (player.isSpectator()) return InteractionResult.PASS;
        ItemStack stack = player.itemInHand(hand);
        if (player.isOnCooldown(stack)) return InteractionResult.PASS;
        // ItemStack.use: 쓰는 데 시간이 걸리지 않고 성공했으면 use_remainder·use_cooldown
        boolean instant = org.domi.furnace.server.entity.MobItemUse.duration(stack) <= 0;
        InteractionResult r = use(level, player, hand, stack);
        ItemStack out = r instanceof InteractionResult.Success s ? s.heldItemTransformedTo() : null;
        if (instant && r instanceof InteractionResult.Success) out = player.afterUse(stack, out == null ? player.itemInHand(hand) : out);
        if (out != null && out != stack) {   // null 이면 손의 스택 그대로
            player.setItemInHand(hand, out.isEmpty() ? ItemStack.EMPTY : out);
        }
        return r;
    }

    /** Item.use(level, player, hand) — 아이템 종류별. 방패·망원경({@code Consuming})과 활·쇠뇌·삼지창·낚싯대({@code RangedWeapons})는 여기 없다. */
    public static InteractionResult use(BlockLevel level, BlockActor player, int hand, ItemStack stack) {
        String n = name(stack);
        switch (n) {
            case "minecraft:bucket": return bucketUse(level, player, hand, stack, Fluids.EMPTY);
            case "minecraft:water_bucket": return bucketUse(level, player, hand, stack, Fluids.WATER_SOURCE);
            case "minecraft:lava_bucket": return bucketUse(level, player, hand, stack, Fluids.LAVA_SOURCE);
            case "minecraft:cod_bucket", "minecraft:salmon_bucket", "minecraft:pufferfish_bucket", "minecraft:tropical_fish_bucket",
                    "minecraft:axolotl_bucket", "minecraft:tadpole_bucket": return bucketUse(level, player, hand, stack, Fluids.WATER_SOURCE);
            case "minecraft:ender_eye": return enderEyeUse(level, player, hand, stack);
            case "minecraft:carrot_on_a_stick": return foodOnAStickUse(player, hand, stack, false);
            case "minecraft:warped_fungus_on_a_stick": return foodOnAStickUse(player, hand, stack, true);
            case "minecraft:glass_bottle": return glassBottleUse(level, player, stack);
            case "minecraft:map": return emptyMapUse(level, player, stack);
            case "minecraft:snowball", "minecraft:egg", "minecraft:ender_pearl", "minecraft:experience_bottle", "minecraft:splash_potion",
                    "minecraft:lingering_potion", "minecraft:wind_charge": return throwItem(level, player, stack, n);
            case "minecraft:firework_rocket": return fireworkUse(level, player, hand, stack);
            case "minecraft:goat_horn": return goatHornUse(level, player, hand, stack);
            case "minecraft:bundle": return bundleUse(level, player, stack);
            case "minecraft:knowledge_book": return knowledgeBookUse(level, player, hand, stack);
            case "minecraft:writable_book", "minecraft:written_book": {   // WritableBookItem/WrittenBookItem.use: openItemGui(서버는 서명된 책만 open_book) + 사용 통계, SUCCESS
                ItemStack shown = n.equals("minecraft:written_book") ? openWrittenBook(level, player, hand, stack) : stack;
                player.awardStat("minecraft:used:" + n);
                return shown == stack ? InteractionResult.SUCCESS : InteractionResult.SUCCESS.heldItemTransformedTo(shown);
            }
            default: break;
        }
        if (n.endsWith("_boat") || n.endsWith("_raft")) return boatUse(level, player, hand, stack, n);
        if (n.endsWith("_spawn_egg")) return spawnEggUse(level, player, stack, n);
        BlockItems.Entry e = BlockItems.entry(stack.itemId());
        if (e != null && e.kind() == BlockItems.Kind.PLACE_ON_WATER) return placeOnWaterUse(level, player, hand, stack, e);
        InteractionResult consuming = player.startConsuming(hand, stack);
        if (consuming != null) return consuming;
        Equippable equippable = Equippable.of(stack);
        if (equippable != null && equippable.swappable()) return swapWithEquipmentSlot(level, player, hand, stack, equippable);
        // 활·쇠뇌·삼지창·방패·망원경은 Consuming·RangedWeapons 가, 낚싯대는 낚시 쪽이 맡는다.
        return InteractionResult.PASS;
    }


    /** 서명된 책 한 쪽(또는 거르기 전·후 둘)의 JSON 글자리. */
    private record BookText(int page, String key, Text text, java.util.concurrent.CompletableFuture<Text> done) {}

    /**
     * ServerPlayer.openItemGui(서명된 책): WrittenBookItem.resolveBookComponents 로 쪽의 선택자·점수·NBT 글을 값으로 풀어 책에 쓴 뒤(resolved=true)
     * open_book 을 보낸다. 쪽 하나가 풀린 글이 32767 자를 넘으면 쪽은 그대로 두고 resolved 만 켠다. 쪽 풀기가 예외면 그 쪽은 원래 글.
     * 이미 resolved 면 그대로 연다. 풀린 책을 돌려주면 손에 들린 스택이 그것으로 바뀐다. 다른 region 의 엔티티를 읽는 선택자 때문에 바로
     * 풀리지 않으면 지금은 열지 않고, 풀린 뒤 주인 스레드에서 손의 책이 그대로일 때만 바꿔 연다(바닐라는 동기).
     */
    @SuppressWarnings("unchecked")
    private static ItemStack openWrittenBook(BlockLevel level, BlockActor player, int hand, ItemStack stack) {
        Object comp = ItemTools.component(stack, "minecraft:written_book_content");
        if (!(level instanceof ChunkLevel cl) || !needsResolve(comp)) {
            player.openBook(hand);
            return stack;
        }
        var f = resolveBookStack(stack, t -> cl.resolveBookText(player.handle(), t));
        if (f.isDone()) {
            ItemStack out = f.join();
            player.setItemInHand(hand, out);   // 칸 갱신이 먼저 가야 하므로 open_book 은 PlayerActor 가 보류했다가 flushOpenBook 에서
            player.openBook(hand);
            return out;
        }
        if (player.handle() instanceof org.domi.furnace.server.entity.Player p) {
            f.whenComplete((out, e) -> { if (out != null) p.runOnOwner(() -> p.finishBookOpen(hand, stack, out)); });
        }
        return stack;
    }

    private static boolean needsResolve(Object comp) {
        return comp instanceof Map<?, ?> content && !Boolean.TRUE.equals(content.get("resolved")) && content.get("pages") instanceof java.util.List<?>;
    }

    /**
     * WrittenBookItem.resolveBookComponents: 쪽마다 resolver(소스가 다른 곳에서 정한다 — 플레이어 책 열기·독서대)로 글을 풀어 resolved 를 켠 책을 돌려준다.
     * 이미 풀렸거나 서명된 책 내용이 없으면 같은 스택. 다른 region 의 엔티티를 찾는 선택자가 있으면 끝나지 않은 future.
     */
    @SuppressWarnings("unchecked")
    public static java.util.concurrent.CompletableFuture<ItemStack> resolveBookStack(ItemStack stack,
            java.util.function.Function<Text, java.util.concurrent.CompletableFuture<Text>> resolver) {
        Object comp = ItemTools.component(stack, "minecraft:written_book_content");
        if (!needsResolve(comp)) return java.util.concurrent.CompletableFuture.completedFuture(stack);
        Map<?, ?> content = (Map<?, ?>) comp;
        java.util.List<?> pages = (java.util.List<?>) content.get("pages");
        java.util.List<BookText> texts = new java.util.ArrayList<>();
        for (int i = 0; i < pages.size(); i++) {
            Object pg = pages.get(i);
            if (pg instanceof String js) addBookText(resolver, texts, i, null, js);
            else if (pg instanceof Map<?, ?> pm) {
                if (pm.get("raw") instanceof String js) addBookText(resolver, texts, i, "raw", js);
                if (pm.get("filtered") instanceof String js) addBookText(resolver, texts, i, "filtered", js);
            }
        }
        var all = java.util.concurrent.CompletableFuture.allOf(texts.stream().map(BookText::done).toArray(java.util.concurrent.CompletableFuture[]::new));
        return all.thenApply(v -> resolvedBook(stack, (Map<String, Object>) content, pages, texts));
    }

    private static void addBookText(java.util.function.Function<Text, java.util.concurrent.CompletableFuture<Text>> resolver,
            java.util.List<BookText> texts, int page, String key, String json) {
        Text t;
        try {
            t = org.domi.furnace.api.text.serializer.JsonTextSerializer.json().deserialize(json);
        } catch (RuntimeException e) {
            texts.add(new BookText(page, key, null, java.util.concurrent.CompletableFuture.completedFuture(null)));
            return;
        }
        java.util.concurrent.CompletableFuture<Text> f;
        try {
            f = resolver.apply(t);
        } catch (RuntimeException e) {
            f = java.util.concurrent.CompletableFuture.failedFuture(e);
        }
        texts.add(new BookText(page, key, t, f.exceptionally(e -> t)));   // 쪽 풀기 예외 → 원래 글
    }

    /** WrittenBookContent.resolve: 풀린 쪽으로 바꾼 책. 쪽 하나가 32767 자를 넘으면 쪽은 그대로, resolved 만 켠다. */
    private static ItemStack resolvedBook(ItemStack stack, Map<String, Object> content, java.util.List<?> pages, java.util.List<BookText> texts) {
        java.util.List<Object> newPages = new java.util.ArrayList<>(pages);
        java.util.Map<Integer, Map<String, Object>> maps = new java.util.HashMap<>();
        boolean tooLong = false;
        for (BookText bt : texts) {
            Text r = bt.done().join();
            if (r == null) continue;   // 읽히지 않는 JSON 은 그대로 둔다
            String json = r.toJson();
            if (json.length() > 32767) { tooLong = true; break; }
            if (bt.key() == null) newPages.set(bt.page(), json);
            else maps.computeIfAbsent(bt.page(), k -> new java.util.LinkedHashMap<>((Map<String, Object>) pages.get(k))).put(bt.key(), json);
        }
        Map<String, Object> out = new java.util.LinkedHashMap<>(content);
        if (!tooLong) {
            for (var en : maps.entrySet()) newPages.set(en.getKey(), en.getValue());
            out.put("pages", newPages);
        }
        out.put("resolved", true);
        return ItemTools.with(stack, "minecraft:written_book_content", out);
    }

    // ------------------------------------------------------------------ 지식의 책(KnowledgeBookItem.use)

    /**
     * KnowledgeBookItem.use: 먼저 책 한 권을 쓴다(크리에이티브 제외). 적힌 제작법이 없거나 하나라도 모르는 이름이면 아무것도 열지 않고 FAIL,
     * 아니면 모두 열고(PlayerRecipeDiscoverEvent) 사용 통계 후 SUCCESS.
     */
    private static InteractionResult knowledgeBookUse(BlockLevel level, BlockActor player, int hand, ItemStack stack) {
        Object comp = ItemTools.component(stack, "minecraft:recipes");
        if (!player.isCreative()) player.setItemInHand(hand, stack.withCount(stack.count() - 1));   // FAIL 이어도 줄어든 채
        if (!(comp instanceof java.util.List<?> names) || names.isEmpty()
                || !(level.recipes() instanceof org.domi.furnace.server.recipe.RecipeManager rm)) return InteractionResult.FAIL;
        java.util.List<org.domi.furnace.server.data.ResourceId> ids = new java.util.ArrayList<>(names.size());
        for (Object name : names) {
            var id = org.domi.furnace.server.data.ResourceId.parse((String) name);
            if (rm.recipe(id) == null) {
                log.error("Invalid recipe: {}", id);
                return InteractionResult.FAIL;
            }
            ids.add(id);
        }
        if (player.handle() instanceof org.domi.furnace.server.entity.Player p) p.awardRecipes(ids, rm);
        player.awardStat("minecraft:used:minecraft:knowledge_book");
        return InteractionResult.SUCCESS;
    }

    // ------------------------------------------------------------------ 가방(BundleItem.use)

    /**
     * BundleItem.use: 가방이 비지 않았으면(1.21.1 의 가방은 기능 플래그와 상관없이 늘 켜진 아이템) 내용을 비우고(컴포넌트를 빈 내용으로) 안의 아이템을 모두 흩어 떨구며(Player.drop(stack, true))
     * 소리(item.bundle.drop_contents, 음량 0.8, 높이 0.8 + 레벨 난수 × 0.4, 본인 제외)와 사용 통계 후 SUCCESS. 아니면 FAIL.
     */
    private static InteractionResult bundleUse(BlockLevel level, BlockActor player, ItemStack stack) {
        var contents = org.domi.furnace.server.menu.BundleContents.of(stack);
        if (contents == null || contents.isEmpty()) return InteractionResult.FAIL;
        ItemStack emptied = ItemTools.with(stack, org.domi.furnace.server.menu.BundleContents.KEY, java.util.List.of());
        for (ItemStack s : contents.items()) player.dropAround(s);
        if (player.handle() instanceof org.domi.furnace.server.entity.Player p) {
            org.domi.furnace.server.entity.Shields.playSoundExceptSelf(p, level, "minecraft:item.bundle.drop_contents", 0.8F, 0.8F + level.random().nextFloat() * 0.4F);
        }
        player.awardStat("minecraft:used:minecraft:bundle");
        return InteractionResult.SUCCESS.heldItemTransformedTo(emptied);
    }

    // ------------------------------------------------------------------ 염소 뿔(GoatHornItem.use)

    /**
     * 악기가 있으면 사용을 시작하고(use_duration 틱), 소리(기록 분류, 음량 range/16, 플레이어 본인 제외)를 낸 뒤 instrument_play 게임 이벤트,
     * 재사용 대기 use_duration, 사용 통계. 결과 CONSUME(팔을 휘두르지 않는다). 악기를 모르면 FAIL.
     */
    private static InteractionResult goatHornUse(BlockLevel level, BlockActor player, int hand, ItemStack stack) {
        var inst = org.domi.furnace.server.entity.ItemEffects.instrumentOf(stack);
        if (inst == null) return InteractionResult.FAIL;
        player.startUsingItem(hand, inst.useDuration());
        // InstrumentItem.play: level.playSound(player, player, …, RECORDS) — 엔티티에 붙는 소리, 분류 이름은 "record"
        if (level instanceof ChunkLevel cl) cl.playSoundOn(player, player, inst.sound(), "record", inst.range() / 16.0F, 1.0F);
        else level.playSound(player, player.x(), player.y(), player.z(), inst.sound(), "record", inst.range() / 16.0F, 1.0F);
        if (level instanceof ChunkLevel cl) {
            cl.gameEvent(org.domi.furnace.server.world.gameevent.GameEvent.INSTRUMENT_PLAY,
                    new org.domi.furnace.server.entity.Vec3(player.x(), player.y(), player.z()),
                    org.domi.furnace.server.world.gameevent.GameEventContext.of(player.handle()));
        }
        player.addCooldown(stack, inst.useDuration());
        player.awardStat("minecraft:used:minecraft:goat_horn");
        return InteractionResult.CONSUME;
    }

    // ------------------------------------------------------------------ 던지는 아이템(SnowballItem·EggItem·EnderpearlItem·ExperienceBottleItem·ThrowablePotionItem·WindChargeItem)

    /** 던지기 소리: 소리, 소리 분류(알·투척 물약은 플레이어, 나머지는 중립). */
    private static void throwSound(ChunkLevel level, BlockActor player, String sound, String source) {
        level.playSound(null, player.x(), player.y(), player.z(), sound, source, 0.5F, 0.4F / (level.random().nextFloat() * 0.4F + 0.8F));
    }

    /**
     * 던지는 아이템 use: 소리 → 엔티티를 시선 방향으로 쏘기 → 사용 통계 → 하나 소모(크리에이티브는 안 줄어든다).
     * 순서는 아이템마다 바닐라 그대로(바람 구슬은 엔티티 뒤 소리). 재사용 대기는 use_cooldown 컴포넌트.
     */
    private static InteractionResult throwItem(BlockLevel level, BlockActor player, ItemStack stack, String n) {
        if (!(level instanceof ChunkLevel cl) || !(player.handle() instanceof org.domi.furnace.server.entity.Targetable owner)) return InteractionResult.PASS;
        org.domi.furnace.server.entity.Projectile proj;
        float zOffset = 0.0F, power = 1.5F;
        switch (n) {
            case "minecraft:snowball" -> {
                throwSound(cl, player, "entity.snowball.throw", "neutral");
                proj = new org.domi.furnace.server.entity.Snowball(cl, cl.nextEntityId());
            }
            case "minecraft:egg" -> {
                throwSound(cl, player, "entity.egg.throw", "players");
                proj = new org.domi.furnace.server.entity.ThrownEgg(cl, cl.nextEntityId());
            }
            case "minecraft:ender_pearl" -> {
                throwSound(cl, player, "entity.ender_pearl.throw", "neutral");
                proj = new org.domi.furnace.server.entity.ThrownEnderpearl(cl, cl.nextEntityId());
            }
            case "minecraft:experience_bottle" -> {
                throwSound(cl, player, "entity.experience_bottle.throw", "neutral");
                proj = new org.domi.furnace.server.entity.ThrownExperienceBottle(cl, cl.nextEntityId());
                zOffset = -20.0F;
                power = 0.7F;
            }
            case "minecraft:splash_potion", "minecraft:lingering_potion" -> {
                if (n.equals("minecraft:splash_potion")) throwSound(cl, player, "entity.splash_potion.throw", "players");
                else throwSound(cl, player, "entity.lingering_potion.throw", "neutral");
                proj = new org.domi.furnace.server.entity.ThrownPotion(cl, cl.nextEntityId());
                zOffset = -20.0F;
                power = 0.5F;
            }
            default -> {   // wind_charge
                var wind = new org.domi.furnace.server.entity.WindCharge(cl, cl.nextEntityId());
                wind.setOwner(owner);
                wind.setPos(player.x(), owner.eyeY(), player.z());
                proj = wind;
            }
        }
        if (proj instanceof org.domi.furnace.server.entity.ThrowableProjectile t) {
            t.startAt(owner);
            t.setItem(stack);
        }
        proj.shootFromRotation(player.xRot(), player.yRot(), zOffset, power, 1.0F, player.knownMovement(), player.onGround());
        boolean consume = true;
        if (player.handle() instanceof org.domi.furnace.server.entity.Player pl) {   // Paper PlayerLaunchProjectileEvent: 쏜 직후 월드에 넣기 전
            var launch = cl.gameEvents().playerLaunchProjectile(pl, stack, proj);
            if (launch.cancelled()) {
                player.resyncHands();
                return InteractionResult.FAIL;
            }
            consume = launch.consume();
        }
        if (!cl.addFreshEntity(proj)) {   // 플러그인이 던지기를 취소: 소모 없이, 클라이언트가 줄인 손 아이템을 되돌린다
            player.resyncHands();
            return InteractionResult.FAIL;
        }
        if (n.equals("minecraft:wind_charge")) {
            throwSound(cl, player, "entity.wind_charge.throw", "neutral");
        }
        player.awardStat("minecraft:used:" + n);
        if (!consume && !player.isCreative()) player.resyncHands();   // 소모하지 않으면 클라이언트가 줄인 손 아이템을 되돌린다
        return player.isCreative() || !consume ? InteractionResult.SUCCESS : InteractionResult.SUCCESS.heldItemTransformedTo(stack.withCount(stack.count() - 1));
    }

    // ------------------------------------------------------------------ 배(BoatItem)

    /**
     * BoatItem.use: 유체까지 맞추는 시선이 빗나가면 넘긴다. 시선 5 블록 앞까지 넓힌 상자 안 맞출 수 있는 엔티티의 몸이 눈을 품으면 넘긴다.
     * 블록에 맞았으면 그 지점에 배(종류·상자 여부는 아이템 이름)를 플레이어 방향으로 놓아, 블록과 겹치면 실패, 아니면 넣고 하나 쓴다.
     * 아이템의 이름·entity_data 는 위치를 둔 뒤 입힌다(getBoat 의 createDefaultStackConfig) — 종류·방향은 그 뒤에 정해진다.
     * 겹침 판정은 noCollision(배, 배 상자) — 블록, 배가 부딪히는 엔티티(다른 배·셜커·밀 수 있는 몹·플레이어), 월드 보더.
     */
    private static InteractionResult boatUse(BlockLevel level, BlockActor player, int hand, ItemStack stack, String n) {
        if (!(level instanceof ChunkLevel cl)) return InteractionResult.PASS;
        Clip.Result hit = Clip.playerPOV(level, player, Clip.FluidMode.ANY);
        if (hit.miss()) return InteractionResult.PASS;
        double[] v = Clip.viewVector(player.xRot(), player.yRot());
        var body = player.handle() instanceof org.domi.furnace.server.entity.Player owner ? owner.boundingBox()
                : new org.domi.furnace.server.entity.AABB(player.x() - 0.3, player.y(), player.z() - 0.3, player.x() + 0.3, player.y() + 1.8, player.z() + 0.3);
        var box = body.expandTowards(v[0] * 5.0, v[1] * 5.0, v[2] * 5.0).inflate(1.0);
        double ex = player.x(), ey = player.y() + player.eyeHeight(), ez = player.z();
        for (var e : cl.getEntities(null, box, x -> !x.isSpectator() && x.isPickable())) {
            if (e.boundingBox().contains(ex, ey, ez)) return InteractionResult.PASS;   // getPickRadius 0
        }
        String m = n.substring("minecraft:".length());
        boolean chest = m.endsWith("_chest_boat") || m.endsWith("_chest_raft");
        String type = m.endsWith("_raft") ? "bamboo" : m.substring(0, m.length() - (chest ? "_chest_boat".length() : "_boat".length()));
        var wood = org.domi.furnace.server.entity.Boat.Type.byName(type);
        org.domi.furnace.server.entity.Boat boat = chest ? new org.domi.furnace.server.entity.ChestBoat(wood, cl, cl.nextEntityId())
                : new org.domi.furnace.server.entity.Boat(wood, cl, cl.nextEntityId());
        boat.setPos(hit.x(), hit.y(), hit.z());
        boat.xo = hit.x();
        boat.yo = hit.y();
        boat.zo = hit.z();
        org.domi.furnace.server.entity.EntityStackConfig.apply(cl, stack, player, boat);
        boat.setYRot(player.yRot());
        if (!cl.noCollision(boat, boat.boundingBox())) return InteractionResult.FAIL;
        if (!cl.gameEvents().entityPlace(player.handle(), boat, hit.pos(), hit.face(), hand) || !cl.addFreshEntity(boat)) {
            player.resyncHands();
            return InteractionResult.FAIL;
        }
        level.gameEvent("minecraft:entity_place", new Pos((int) Math.floor(hit.x()), (int) Math.floor(hit.y()), (int) Math.floor(hit.z())), player, -1);
        ItemStack out = player.isCreative() ? stack : stack.withCount(stack.count() - 1);
        player.awardStat("minecraft:used:" + n);
        return InteractionResult.SUCCESS.heldItemTransformedTo(out);
    }

    // ------------------------------------------------------------------ 양동이(BucketItem)

    /** BucketItem.use: 빈 양동이는 원천 유체까지 시선을 맞춰 뜨고, 찬 양동이는 블록에 맞춰 붓는다. */
    private static InteractionResult bucketUse(BlockLevel level, BlockActor player, int hand, ItemStack stack, int content) {
        boolean empty = Fluids.isEmpty(content);
        Clip.Result hit = Clip.playerPOV(level, player, empty ? Clip.FluidMode.SOURCE_ONLY : Clip.FluidMode.NONE);
        if (hit.miss()) return InteractionResult.PASS;
        Pos pos = hit.pos();
        int dir = hit.face();
        Pos rel = pos.relative(dir);
        if (!player.mayInteract(level, pos) || !mayUseItemAt(level, player, rel, dir, stack)) return InteractionResult.FAIL;
        if (empty) {
            int state = level.getBlockState(pos);
            if (BucketPickup.is(state)) {
                String preview = BucketPickup.pickupItem(player, state);
                if (preview == null) return InteractionResult.FAIL;
                // Paper PlayerBucketFillEvent: 뜬 결과를 미리 알아낸 뒤, 월드를 바꾸기 전에
                ItemStack given = null;
                if (player.handle() instanceof org.domi.furnace.server.entity.Player pl) {
                    given = level.gameEvents().bucketFill(pl, level.dimension(), pos, dir, hand, stack, stack(preview));
                    if (given == null) {
                        player.resyncHands();
                        return InteractionResult.FAIL;
                    }
                }
                String filled = BucketPickup.pickupBlock(player, level, pos, state);
                if (filled != null) {
                    player.awardStat("minecraft:used:minecraft:bucket");
                    level.playSound(player, player.x(), player.y(), player.z(), BucketPickup.pickupSound(state), "players", 1.0F, 1.0F);
                    level.gameEvent("minecraft:fluid_pickup", pos, player, -1);
                    ItemStack filledStack = stack(filled);
                    ItemStack result = player.createFilledResult(stack, given != null ? given : filledStack);
                    player.trigger("minecraft:filled_bucket", pos, filledStack);
                    return InteractionResult.SUCCESS.heldItemTransformedTo(result);
                }
            }
            return InteractionResult.FAIL;
        }
        int state = level.getBlockState(pos);
        Pos target = B.behavior(state).isLiquidContainer(state) && Fluids.isWater(content) ? pos : rel;
        String mob = mobBucketType(name(stack));
        var ctx = new EmptyCtx(pos, dir, hand, stack);
        if (emptyContents(level, player, content, target, hit, mobBucketSound(mob), ctx)) {
            if (mob != null) checkExtraContent(level, player, stack, target, mob);
            player.trigger("minecraft:placed_block", target, stack);
            player.awardStat("minecraft:used:" + name(stack));
            // getEmptySuccessItem: PlayerBucketEmptyEvent 가 손에 남길 것을 바꿨으면 그대로
            ItemStack emptyBucket = ctx.replaced ? ctx.left : player.instabuild() ? stack : stack("minecraft:bucket");
            return InteractionResult.SUCCESS.heldItemTransformedTo(player.createFilledResult(stack, emptyBucket));
        }
        return InteractionResult.FAIL;
    }

    /** 붓는 쪽 문맥(PlayerBucketEmptyEvent 용): 시선이 맞은 블록·면·손·양동이, 그리고 플러그인이 정한 "손에 남길 것". 발사기는 null. */
    private static final class EmptyCtx {
        final Pos clicked;
        final int face, hand;
        final ItemStack bucket;
        boolean replaced;
        ItemStack left = ItemStack.EMPTY;
        EmptyCtx(Pos clicked, int face, int hand, ItemStack bucket) { this.clicked = clicked; this.face = face; this.hand = hand; this.bucket = bucket; }
    }

    /** BucketItem.emptyContents: 비었거나 유체로 바뀔 수 있거나 담을 수 있으면 붓고, 아니면 맞은 면 앞 칸으로 한 번 더. */
    private static boolean emptyContents(BlockLevel level, BlockActor player, int content, Pos pos, Clip.Result hit, String mobSound, EmptyCtx ctx) {
        int state = level.getBlockState(pos);
        BlockBehavior b = B.behavior(state);
        boolean replaceable = b.canBeReplaced(state, Fluids.type(content));
        boolean ok = B.isAir(state) || replaceable || b.isLiquidContainer(state) && b.canPlaceLiquid(player, level, pos, state, Fluids.type(content));
        if (ok && ctx != null && player != null && player.handle() instanceof org.domi.furnace.server.entity.Player pl) {
            // Paper PlayerBucketEmptyEvent: 놓을 수 있는 칸을 정한 뒤 월드를 바꾸기 전
            var r = level.gameEvents().bucketEmpty(pl, level.dimension(), pos, ctx.clicked, ctx.face, ctx.hand, ctx.bucket);
            if (r.cancelled()) {
                player.resyncHands();
                return false;
            }
            ctx.replaced = r.replaced();
            ctx.left = r.left();
        }
        if (!ok) return hit != null && emptyContents(level, player, content, hit.pos().relative(hit.face()), null, mobSound, ctx);
        if (level.ultraWarm() && Fluids.isWater(content)) {
            RandomSource r = level.random();
            level.playSound(player, pos, "minecraft:block.fire.extinguish", "blocks", 0.5F, 2.6F + (r.nextFloat() - r.nextFloat()) * 0.8F);
            return true;   // 연기 파티클은 클라이언트 쪽
        }
        if (b.isLiquidContainer(state) && Fluids.isWater(content)) {
            b.placeLiquid(level, pos, state, content);
            playEmptySound(level, player, content, pos, mobSound);
            return true;
        }
        if (replaceable && !B.isLiquid(state)) level.destroyBlock(pos, true);
        if (!level.setBlock(pos, Fluids.createLegacyBlock(content), 11) && !Fluids.isSource(level.getFluidState(pos))) return false;
        playEmptySound(level, player, content, pos, mobSound);
        return true;
    }

    /** MobBucketItem.type: 몹 양동이 아이템이 쏟아 내는 몹 종류(아니면 null). */
    private static String mobBucketType(String item) {
        return switch (item) {
            case "minecraft:cod_bucket" -> "minecraft:cod";
            case "minecraft:salmon_bucket" -> "minecraft:salmon";
            case "minecraft:pufferfish_bucket" -> "minecraft:pufferfish";
            case "minecraft:tropical_fish_bucket" -> "minecraft:tropical_fish";
            case "minecraft:axolotl_bucket" -> "minecraft:axolotl";
            case "minecraft:tadpole_bucket" -> "minecraft:tadpole";
            default -> null;
        };
    }

    /** MobBucketItem.emptySound: 물고기 4종은 empty_fish, 아홀로틀·올챙이는 각자. */
    private static String mobBucketSound(String mobType) {
        if (mobType == null) return null;
        return switch (mobType) {
            case "minecraft:axolotl" -> "minecraft:item.bucket.empty_axolotl";
            case "minecraft:tadpole" -> "minecraft:item.bucket.empty_tadpole";
            default -> "minecraft:item.bucket.empty_fish";
        };
    }

    /** MobBucketItem.checkExtraContent: 서버 레벨이면 그 칸에 몹을 되살리고, 늘 entity_place 게임 이벤트. */
    private static void checkExtraContent(BlockLevel level, BlockActor player, ItemStack stack, Pos pos, String mobType) {
        if (level instanceof ChunkLevel cl) cl.spawnMobFromBucket(mobType, stack, pos);
        level.gameEvent("minecraft:entity_place", pos, player, -1);
    }

    /** 발사기용 몹 양동이: 물을 붓고(소리만 몹 양동이 것) 몹을 되살린다. 붓지 못하면 false. */
    public static boolean emptyMobBucketContents(BlockLevel level, ItemStack stack, Pos pos) {
        String mob = mobBucketType(name(stack));
        if (mob == null || !emptyContents(level, null, Fluids.WATER_SOURCE, pos, null, mobBucketSound(mob), null)) return false;
        checkExtraContent(level, null, stack, pos, mob);
        return true;
    }

    /** MobBucketItem.playEmptySound 는 소리만 neutral 로 내고 fluid_place 이벤트는 내지 않는다(BucketItem 의 것을 통째로 바꾼다). */
    private static void playEmptySound(BlockLevel level, BlockActor player, int content, Pos pos, String mobSound) {
        if (mobSound != null) {
            level.playSound(player, pos, mobSound, "neutral", 1.0F, 1.0F);
            return;
        }
        level.playSound(player, pos, Fluids.isLava(content) ? "minecraft:item.bucket.empty_lava" : "minecraft:item.bucket.empty", "blocks", 1.0F, 1.0F);
        level.gameEvent("minecraft:fluid_place", pos, player, -1);
    }

    /** Player.mayUseItemAt(pos, face, stack): 지을 수 있거나, 모험 모드면 can_place_on 이 붙일 칸에 맞아야. */
    static boolean mayUseItemAt(BlockLevel level, BlockActor player, Pos pos, int face, ItemStack stack) {
        return player.mayBuild() || BlockPlacement.canPlaceOnInAdventure(stack, level, pos.relative(Dir.opposite(face)));
    }

    // ------------------------------------------------------------------ 유리병·물 위에 놓기·장착

    /**
     * BottleItem.use: 몸 상자를 2칸 넓힌 안에 엔더 드래곤이 만든 효과 구름이 살아 있으면 그 구름의 반지름을 0.5 줄이고 드래곤의 숨결 병
     * (소리·fluid_pickup 은 플레이어 자리, player_interacted_with_entity). 아니면 원천 물에 시선을 맞추면 물병.
     */
    private static InteractionResult glassBottleUse(BlockLevel level, BlockActor player, ItemStack stack) {
        if (level instanceof ChunkLevel cl) {
            var body = player.handle() instanceof org.domi.furnace.server.entity.Player owner ? owner.boundingBox()
                    : new org.domi.furnace.server.entity.AABB(player.x() - 0.3, player.y(), player.z() - 0.3, player.x() + 0.3, player.y() + 1.8, player.z() + 0.3);
            for (var e : cl.getEntities(null, body.inflate(2.0), x -> x instanceof org.domi.furnace.server.entity.AreaEffectCloud c && c.isAlive()
                    && c.getOwner() instanceof org.domi.furnace.server.entity.EnderDragon)) {
                var cloud = (org.domi.furnace.server.entity.AreaEffectCloud) e;
                cloud.setRadius(cloud.getRadius() - 0.5F);
                cl.playSound(null, player.x(), player.y(), player.z(), "minecraft:item.bottle.fill_dragonbreath", "neutral", 1.0F, 1.0F);
                cl.gameEvent(org.domi.furnace.server.world.gameevent.GameEvent.FLUID_PICKUP, new org.domi.furnace.server.entity.Vec3(player.x(), player.y(), player.z()),
                        org.domi.furnace.server.world.gameevent.GameEventContext.of(player.handle()));
                if (player.handle() instanceof org.domi.furnace.server.entity.Player p) {
                    var item = org.domi.furnace.server.ServerCore.lootStackOf(stack);
                    var ent = org.domi.furnace.server.entity.KillCredit.lootOf(cloud);
                    p.triggerAdvancement(a -> a.triggerItemEntity("minecraft:player_interacted_with_entity", item, ent));
                }
                player.awardStat("minecraft:used:minecraft:glass_bottle");
                return InteractionResult.SUCCESS.heldItemTransformedTo(player.createFilledResult(stack, stack("minecraft:dragon_breath")));
            }
        }
        Clip.Result hit = Clip.playerPOV(level, player, Clip.FluidMode.SOURCE_ONLY);
        if (hit.miss()) return InteractionResult.PASS;
        Pos pos = hit.pos();
        if (!player.mayInteract(level, pos)) return InteractionResult.PASS;
        if (Fluids.isWater(level.getFluidState(pos))) {
            level.playSound(player, player.x(), player.y(), player.z(), "minecraft:item.bottle.fill", "neutral", 1.0F, 1.0F);
            level.gameEvent("minecraft:fluid_pickup", pos, player, -1);
            player.awardStat("minecraft:used:minecraft:glass_bottle");
            return InteractionResult.SUCCESS.heldItemTransformedTo(player.createFilledResult(stack, waterPotion()));
        }
        return InteractionResult.PASS;
    }

    /**
     * MapItem.useOn: 깃발 블록(#banners) 위에서만 — 지도에 그 깃발 표식을 넣거나 뺀다. 지도 데이터가 있는데 바뀌지 않으면 FAIL, 아니면 SUCCESS.
     * 깃발이 아니면 PASS(아이템 사용 use 로 넘어간다).
     */
    private static InteractionResult filledMapOn(BlockLevel level, BlockActor player, int hand, Hit hit, ItemStack stack) {
        String block = org.domi.furnace.server.block.B.BLOCKS.nameOfState(level.getBlockState(hit.pos()));
        if (!block.endsWith("_banner")) return InteractionResult.PASS;   // BlockTags.BANNERS: <색>_banner, <색>_wall_banner
        org.domi.furnace.server.map.MapData data = org.domi.furnace.server.map.MapStore.of(stack);
        if (data != null) {
            var pos = hit.pos();
            var be = level.getBlockEntity(pos) instanceof org.domi.furnace.server.block.entity.BannerBlockEntity b ? b : null;
            var banner = be == null ? null : new org.domi.furnace.server.map.MapData.Banner(pos.x(), pos.y(), pos.z(), be.baseColor(), be.customName);
            if (!data.toggleBanner(pos.x(), pos.z(), banner, level.dayTime())) return InteractionResult.FAIL;
        }
        return InteractionResult.SUCCESS;
    }

    /**
     * EmptyMapItem.use: 하나 줄이고(크리에이티브는 그대로) 사용 통계·소리 → 서 있는 곳 중심(배율 0, 위치 추적)의 새 지도를 만든다.
     * 다 썼으면 손에 지도, 아니면 인벤토리(안 들어가면 바닥)로.
     */
    private static InteractionResult emptyMapUse(BlockLevel level, BlockActor player, ItemStack stack) {
        if (!(level instanceof ChunkLevel cl)) return InteractionResult.PASS;
        ItemStack rest = player.instabuild() ? stack : stack.withCount(stack.count() - 1);
        player.awardStat("minecraft:used:minecraft:map");
        cl.playSoundOn(null, player, "minecraft:ui.cartography_table.take_result", "players", 1.0F, 1.0F);
        ItemStack map = org.domi.furnace.server.map.MapItems.create(cl.dimension(), (int) Math.floor(player.x()), (int) Math.floor(player.z()),
                (byte) 0, true, false);
        if (rest.isEmpty()) return InteractionResult.SUCCESS.heldItemTransformedTo(map);
        if (!player.addToInventory(map)) player.drop(map);
        return InteractionResult.SUCCESS.heldItemTransformedTo(rest);
    }

    /** 발사기용: BucketItem.emptyContents(null, level, pos, null) — 붓는 생물·맞은 면 없이. */
    public static boolean emptyBucketContents(BlockLevel level, int content, Pos pos) { return emptyContents(level, null, content, pos, null, null, null); }

    /** HoneycombItem.getWaxed(state): 밀랍 칠한 블록(속성 그대로), 없으면 -1. */
    public static int waxed(int state) {
        Integer w = WAX_ON.get(B.block(state));
        return w == null ? -1 : B.withPropertiesOf(w, state);
    }

    /** PotionContents.createItemStack(Items.POTION, Potions.WATER). */
    public static ItemStack waterPotion() {
        return new ItemStack(ItemContext.id("minecraft:item", "minecraft:potion"), 1,
                ComponentPatch.of(Map.of("minecraft:potion_contents", Map.of("potion", "minecraft:water"))));
    }

    /** PlaceOnWaterBlockItem.use: 원천 유체에 시선을 맞춘 칸 바로 위에 BlockItem.useOn. */
    private static InteractionResult placeOnWaterUse(BlockLevel level, BlockActor player, int hand, ItemStack stack, BlockItems.Entry e) {
        Clip.Result hit = Clip.playerPOV(level, player, Clip.FluidMode.SOURCE_ONLY);
        Clip.Result above = hit.withPos(hit.pos().above());
        return BlockPlacement.place(e, new PlaceContext(level, player, hand, stack, above.hit()));
    }

    /** Equipable.getEquipSound — 갑옷 재질별. */
    public static String equipSound(String n) {
        if (n.equals("minecraft:elytra")) return "minecraft:item.armor.equip_elytra";
        if (n.endsWith("_carpet")) return "minecraft:entity.llama.swag";   // WoolCarpetBlock(장착 아이템인 양털 양탄자만 여기 온다)
        String m = n.substring("minecraft:".length());
        if (m.startsWith("leather_")) return "minecraft:item.armor.equip_leather";
        if (m.startsWith("chainmail_")) return "minecraft:item.armor.equip_chain";
        if (m.startsWith("iron_")) return "minecraft:item.armor.equip_iron";
        if (m.startsWith("golden_")) return "minecraft:item.armor.equip_gold";
        if (m.startsWith("diamond_")) return "minecraft:item.armor.equip_diamond";
        if (m.startsWith("turtle_")) return "minecraft:item.armor.equip_turtle";
        if (m.startsWith("netherite_")) return "minecraft:item.armor.equip_netherite";
        if (m.startsWith("wolf_")) return "minecraft:item.armor.equip_wolf";
        return "minecraft:item.armor.equip_generic";
    }

    /**
     * Equippable.swapWithEquipmentSlot: 플레이어가 못 쓰는 칸(몸통)이면 PASS. 입은 것이 귀속 저주이거나(크리에이티브 제외) 같은 아이템이면 FAIL.
     * 하나 들었으면 입은 것과 맞바꾸고, 여럿이면 하나만 입고 입었던 것은 인벤토리(안 되면 바닥)로.
     */
    private static InteractionResult swapWithEquipmentSlot(BlockLevel level, BlockActor player, int hand, ItemStack stack, Equippable equippable) {
        EquipmentSlot slot = equippable.slot();
        if (slot == EquipmentSlot.BODY) return InteractionResult.PASS;
        ItemStack worn = wornIn(player, slot);
        boolean bound = ItemTools.enchantmentLevel(worn, "minecraft:binding_curse") > 0;
        if (bound && !player.isCreative() || Stacks.isSameItemSameComponents(stack, worn)) return InteractionResult.FAIL;
        player.awardStat("minecraft:used:" + name(stack));
        ItemStack rest = player.isCreative() ? stack : stack.count() <= 1 ? ItemStack.EMPTY : stack.withCount(stack.count() - 1);
        if (stack.count() <= 1) {
            setWorn(level, player, slot, worn, stack);
            return InteractionResult.SUCCESS.heldItemTransformedTo(worn.isEmpty() ? rest : worn);
        }
        player.setItemInHand(hand, rest);
        setWorn(level, player, slot, worn, stack.withCount(1));
        if (!worn.isEmpty() && !player.addToInventory(worn)) player.drop(worn);
        return InteractionResult.SUCCESS.heldItemTransformedTo(rest);
    }

    /** 방어구 칸의 창 번호(5 머리 .. 8 발), 손이면 -1. */
    private static int armorWindowSlot(EquipmentSlot slot) {
        return switch (slot) {
            case HEAD -> 5;
            case CHEST -> 6;
            case LEGS -> 7;
            case FEET -> 8;
            default -> -1;
        };
    }

    private static ItemStack wornIn(BlockActor player, EquipmentSlot slot) {
        int ws = armorWindowSlot(slot);
        return ws >= 0 ? player.equipment(ws) : player.itemInHand(slot == EquipmentSlot.OFFHAND ? BlockActor.OFF_HAND : BlockActor.MAIN_HAND);
    }

    /** Player.setItemSlot + onEquipItem: 장착 소리(모두에게, 씨앗은 엔티티 난수)와 방어구 칸의 equip 게임 이벤트. 입을 것은 이 칸에 입는 아이템이다. */
    private static void setWorn(BlockLevel level, BlockActor player, EquipmentSlot slot, ItemStack old, ItemStack now) {
        int ws = armorWindowSlot(slot);
        if (ws >= 0) player.setEquipment(ws, now);
        else player.setItemInHand(slot == EquipmentSlot.OFFHAND ? BlockActor.OFF_HAND : BlockActor.MAIN_HAND, now);
        if (Stacks.isSameItemSameComponents(old, now)) return;
        level.playSound(null, player.x(), player.y(), player.z(), Equippable.of(now).equipSound(), "players", 1.0F, 1.0F);
        player.nextEntityLong();
        if (ws >= 0) playerGameEvent(level, player, org.domi.furnace.server.world.gameevent.GameEvent.EQUIP);
    }

    // ------------------------------------------------------------------ Item.useOn(블록 아이템이 아닌 것)

    /** UseOnContext 를 받아 아이템 종류별 useOn. 해당 없으면 PASS. */
    public static InteractionResult useOn(BlockLevel level, BlockActor player, int hand, Hit hit) {
        ItemStack stack = player.itemInHand(hand);
        String n = name(stack);
        switch (n) {
            case "minecraft:flint_and_steel": return flintAndSteel(level, player, hand, hit, stack);
            case "minecraft:fire_charge": return fireCharge(level, player, hand, hit, stack);
            case "minecraft:bone_meal": return boneMeal(level, player, hand, hit, stack);
            case "minecraft:honeycomb": return honeycomb(level, player, hand, hit, stack);
            case "minecraft:shears": return shears(level, player, hand, hit, stack);
            case "minecraft:potion": return potionOn(level, player, hand, hit, stack);
            case "minecraft:debug_stick": return debugStickOn(level, player, hand, hit, stack);
            case "minecraft:filled_map": return filledMapOn(level, player, hand, hit, stack);
            case "minecraft:compass": return compassOn(level, player, hand, hit, stack);
            case "minecraft:ender_eye": return enderEyeOn(level, player, hand, hit, stack);
            case "minecraft:armor_stand": return armorStandOn(level, player, hand, hit, stack);
            case "minecraft:end_crystal": return endCrystalOn(level, player, hand, hit, stack);
            case "minecraft:firework_rocket": return fireworkOn(level, player, hand, hit, stack);
            case "minecraft:item_frame", "minecraft:glow_item_frame", "minecraft:painting": return hangingOn(level, player, hand, hit, stack, n);
            case "minecraft:lead": return leadOn(level, player, hand, hit);
            case "minecraft:brush": return level instanceof ChunkLevel cl ? org.domi.furnace.server.entity.Brushing.useOn(cl, player, hand) : InteractionResult.PASS;
            default: break;
        }
        if (n.endsWith("_hoe")) return hoe(level, player, hand, hit, stack);
        if (n.endsWith("_shovel")) return shovel(level, player, hand, hit, stack);
        if (n.endsWith("_axe")) return axe(level, player, hand, hit, stack);
        if (n.endsWith("_spawn_egg")) return spawnEgg(level, player, hand, hit, stack, n);
        switch (n) {
            case "minecraft:minecart": return minecartOn(level, player, hand, hit, stack, org.domi.furnace.server.entity.AbstractMinecart.Type.RIDEABLE);
            case "minecraft:chest_minecart": return minecartOn(level, player, hand, hit, stack, org.domi.furnace.server.entity.AbstractMinecart.Type.CHEST);
            case "minecraft:furnace_minecart": return minecartOn(level, player, hand, hit, stack, org.domi.furnace.server.entity.AbstractMinecart.Type.FURNACE);
            case "minecraft:tnt_minecart": return minecartOn(level, player, hand, hit, stack, org.domi.furnace.server.entity.AbstractMinecart.Type.TNT);
            case "minecraft:hopper_minecart": return minecartOn(level, player, hand, hit, stack, org.domi.furnace.server.entity.AbstractMinecart.Type.HOPPER);
            case "minecraft:command_block_minecart": return minecartOn(level, player, hand, hit, stack, org.domi.furnace.server.entity.AbstractMinecart.Type.COMMAND_BLOCK);
            default: break;
        }
        return InteractionResult.PASS;
    }

    /** LeadItem.useOn: 울타리면 끌던 몹을 묶는다. 아니면 넘긴다(몹에게 쓰는 것은 엔티티 상호작용). */
    private static InteractionResult leadOn(BlockLevel level, BlockActor player, int hand, Hit hit) {
        Pos pos = hit.pos();
        if (!B.isTag(level.getBlockState(pos), "minecraft:fences")) return InteractionResult.PASS;
        if (level instanceof ChunkLevel cl && player.handle() instanceof org.domi.furnace.server.entity.Player p) {
            if (org.domi.furnace.server.entity.LeashFenceKnotEntity.bindPlayerMobs(p, cl, pos, hand)) {
                cl.gameEvent("minecraft:block_attach", pos, player, -1);
                return InteractionResult.SUCCESS_SERVER;
            }
            return InteractionResult.PASS;
        }
        return InteractionResult.PASS;
    }

    /**
     * MinecartItem.useOn: 레일(#rails)이 아니면 실패. 레일 칸 가운데, 바닥 + 0.0625(경사면 + 0.5)에 그 종류 수레를 놓고 하나 쓴다.
     * 아이템의 이름·entity_data 를 입힌다(createMinecart 의 createDefaultStackConfig). 발사기로 놓기는 DispenseBehaviors.MinecartDispense.
     */
    private static InteractionResult minecartOn(BlockLevel level, BlockActor player, int hand, Hit hit, ItemStack stack,
            org.domi.furnace.server.entity.AbstractMinecart.Type type) {
        Pos pos = hit.pos();
        int state = level.getBlockState(pos);
        if (!B.isTag(state, "minecraft:rails")) return InteractionResult.FAIL;
        if (level instanceof ChunkLevel cl) {
            Prop shape = B.prop("shape");
            double d = shape.has(state) && shape.valueName(state).startsWith("ascending_") ? 0.5 : 0.0;
            var cart = org.domi.furnace.server.entity.AbstractMinecart.create(cl, pos.x() + 0.5, pos.y() + 0.0625 + d, pos.z() + 0.5, type, stack, player);
            if (!cl.gameEvents().entityPlace(player.handle(), cart, pos, hit.face(), hand) || !cl.addFreshEntity(cart)) {
                player.resyncHands();
                return InteractionResult.FAIL;
            }
            cl.gameEvent("minecraft:entity_place", pos, player, -1);
        }
        player.setItemInHand(hand, stack.withCount(stack.count() - 1));
        return InteractionResult.SUCCESS;
    }

    /**
     * SpawnEggItem.useOn: 맞은 칸의 충돌 모양이 비었으면 그 칸, 아니면 맞은 면 앞 칸에 몹을 만든다(바닥에 맞춰 내림).
     * 생성기면 종류만 바꾼다. 알의 entity_data 가 종류(id)와 태그를 덮어쓰고(SpawnEggItem.getType, createDefaultStackConfig), 이름도 입힌다.
     */
    private static InteractionResult spawnEgg(BlockLevel level, BlockActor player, int hand, Hit hit, ItemStack stack, String itemName) {
        Pos pos = hit.pos();
        int state = level.getBlockState(pos);
        String type = org.domi.furnace.server.entity.EntityStackConfig.eggType(stack,
                "minecraft:" + itemName.substring("minecraft:".length(), itemName.length() - "_spawn_egg".length()));
        if (B.is(state, "minecraft:spawner")) {
            // 생성기면 다음 스폰 데이터의 종류만 바꾼다(shrink 는 크리에이티브에서도).
            if (level.getBlockEntity(pos) instanceof org.domi.furnace.server.block.entity.SpawnerBlockEntity sp) {
                sp.setEntityId(type, level);
                level.sendBlockUpdated(pos);
                level.gameEvent("minecraft:block_change", pos, player, -1);
                player.setItemInHand(hand, stack.withCount(stack.count() - 1));
                return InteractionResult.SUCCESS;
            }
            return InteractionResult.PASS;
        }
        if (B.is(state, "minecraft:trial_spawner")) {
            // 시련 생성기도 Spawner 라 알을 쓰면 다음 스폰 데이터의 종류만 바꾼다
            if (level.getBlockEntity(pos) instanceof org.domi.furnace.server.block.entity.TrialSpawnerBlockEntity ts) {
                ts.setEntityId(type, level.random(), level);
                level.sendBlockUpdated(pos);
                level.gameEvent("minecraft:block_change", pos, player, -1);
                player.setItemInHand(hand, stack.withCount(stack.count() - 1));
                return InteractionResult.SUCCESS;
            }
            return InteractionResult.PASS;
        }
        Pos target = B.INFO.collisionShape(state).isEmpty() ? pos : pos.relative(hit.face());
        if (level.spawnMobFromEgg(type, target, true, !pos.equals(target) && hit.face() == Dir.UP,
                org.domi.furnace.server.entity.spawn.SpawnReason.SPAWN_EGG, stack, player)) {
            player.setItemInHand(hand, stack.withCount(stack.count() - 1));
            level.gameEvent("minecraft:entity_place", pos, player, -1);
        }
        return InteractionResult.SUCCESS;
    }

    /**
     * SpawnEggItem.use: 물·용암 원천(fluid SOURCE_ONLY 시선)을 맞췄을 때만 — 블록이 LiquidBlock 이어야 하고(아니면 PASS), 상호작용 가능한 자리가 아니면 FAIL,
     * 몹이 안 만들어지면 PASS. 만들면 하나 줄이고(크리에이티브 제외) 사용 통계, 마지막에 entity_place 진동(출처 플레이어, 자리는 만든 몹 위치).
     * 몹은 그 칸 바닥 가운데에 바닥 맞춤 없이 놓인다(spawn(…, SPAWN_EGG, false, false)).
     */
    private static InteractionResult spawnEggUse(BlockLevel level, BlockActor player, ItemStack stack, String itemName) {
        Clip.Result hit = Clip.playerPOV(level, player, Clip.FluidMode.SOURCE_ONLY);
        if (hit.miss()) return InteractionResult.PASS;
        if (!(level instanceof ChunkLevel cl)) return InteractionResult.PASS;
        Pos pos = hit.pos();
        int state = level.getBlockState(pos);
        if (!B.is(state, "minecraft:water") && !B.is(state, "minecraft:lava")) return InteractionResult.PASS;
        if (!player.mayInteract(level, pos) || !mayUseItemAt(level, player, pos, hit.face(), stack)) return InteractionResult.FAIL;
        String type = org.domi.furnace.server.entity.EntityStackConfig.eggType(stack,
                "minecraft:" + itemName.substring("minecraft:".length(), itemName.length() - "_spawn_egg".length()));
        var mob = cl.spawnEntityFromStack(type, pos, false, false, org.domi.furnace.server.entity.spawn.SpawnReason.SPAWN_EGG, "SPAWNER_EGG", stack, player);
        if (mob == null) return InteractionResult.PASS;
        ItemStack rest = player.instabuild() ? stack : stack.withCount(stack.count() - 1);
        player.awardStat("minecraft:used:" + itemName);
        cl.gameEvent(org.domi.furnace.server.world.gameevent.GameEvent.ENTITY_PLACE, new org.domi.furnace.server.entity.Vec3(mob.x(), mob.y(), mob.z()),
                org.domi.furnace.server.world.gameevent.GameEventContext.of(player.handle()));
        return InteractionResult.SUCCESS.heldItemTransformedTo(rest);
    }

    private static float wrapDegrees(float d) {
        float f = d % 360.0F;
        if (f >= 180.0F) f -= 360.0F;
        if (f < -180.0F) f += 360.0F;
        return f;
    }

    /** 상자와 겹치는 엔티티(플레이어 포함)가 있는가: level.getEntities(null, box).isEmpty() 의 반대. */
    private static boolean anyEntityIn(ChunkLevel level, org.domi.furnace.server.entity.AABB box) {
        if (!level.getEntities(null, box, e -> true).isEmpty()) return true;
        boolean[] found = {false};
        level.forEachPlayerIn(box, p -> found[0] = true);
        return found[0];
    }

    /** ArmorStandItem.useOn: 아랫면이 아니면, 놓을 칸에 충돌·엔티티가 없을 때 45° 단위로 돌려 거치대를 놓고 머리·몸 자세를 조금 흩는다. */
    private static InteractionResult armorStandOn(BlockLevel level, BlockActor player, int hand, Hit hit, ItemStack stack) {
        if (hit.face() == Dir.DOWN) return InteractionResult.FAIL;
        if (!(level instanceof ChunkLevel cl)) return InteractionResult.PASS;
        Pos pos = new PlaceContext(level, player, hand, stack, hit).clickedPos();
        double bx = pos.x() + 0.5, by = pos.y(), bz = pos.z() + 0.5;
        org.domi.furnace.server.entity.AABB box = new org.domi.furnace.server.entity.AABB(bx - 0.25, by, bz - 0.25, bx + 0.25, by + 1.975, bz + 0.25);
        if (!cl.noCollision(box) || anyEntityIn(cl, box)) return InteractionResult.FAIL;
        var stand = new org.domi.furnace.server.entity.ArmorStand(cl, cl.nextEntityId());
        float yaw = (float) Math.floor((wrapDegrees(player.yRot() - 180.0F) + 22.5F) / 45.0F) * 45.0F;
        // EntityType.create(…, extendDown): 바닥에 맞춰 내리고 무작위 방향(난수 1회) → 이름·entity_data → 45° 단위 방향 (1.21.1 에는 무작위 자세가 없다)
        double yOff = cl.snapOffset(stand, pos, true);
        stand.moveTo(bx, by + yOff, bz, wrapDegrees(cl.random().nextFloat() * 360.0F), 0.0F);
        org.domi.furnace.server.entity.EntityStackConfig.apply(cl, stack, player, stand);
        stand.moveTo(stand.x(), stand.y(), stand.z(), yaw, 0.0F);
        if (!cl.gameEvents().entityPlace(player.handle(), stand, hit.pos(), hit.face(), hand) || !cl.addFreshEntity(stand)) {
            player.resyncHands();
            return InteractionResult.FAIL;
        }
        cl.playSound(null, stand.x(), stand.y(), stand.z(), "minecraft:entity.armor_stand.place", "blocks", 0.75F, 0.8F);
        cl.gameEvent("minecraft:entity_place", pos, player, -1);
        player.setItemInHand(hand, stack.withCount(stack.count() - 1));
        return InteractionResult.SUCCESS;
    }

    /** HangingEntityItem.useOn: 맞은 면 앞 칸에 액자·그림을 만들어, 붙을 수 있으면 놓는다(안 되면 CONSUME). */
    private static InteractionResult hangingOn(BlockLevel level, BlockActor player, int hand, Hit hit, ItemStack stack, String itemName) {
        int face = hit.face();
        Pos pos = hit.pos().relative(face);
        if (level.isOutsideBuildHeight(pos.y()) || !mayUseItemAt(level, player, pos, face, stack)) return InteractionResult.FAIL;
        if (!(level instanceof ChunkLevel cl)) return InteractionResult.PASS;
        org.domi.furnace.server.entity.HangingEntity entity;
        if (itemName.equals("minecraft:painting")) {
            entity = org.domi.furnace.server.entity.Painting.create(cl, pos, face);
            if (entity == null) return InteractionResult.FAIL;
        } else {
            entity = new org.domi.furnace.server.entity.ItemFrame(cl, cl.nextEntityId(), pos, face, itemName.equals("minecraft:glow_item_frame"));
        }
        if (ItemTools.component(stack, org.domi.furnace.server.entity.EntityStackConfig.ENTITY_DATA) instanceof org.domi.furnace.server.net.io.nbt.NbtCompound data
                && !data.tags().isEmpty()) {
            org.domi.furnace.server.entity.EntityStackConfig.updateCustomEntityTag(player, entity, data);   // HangingEntityItem: entity_data 만(이름은 안 입힌다)
        }
        if (!entity.survives()) return InteractionResult.CONSUME;
        // Paper HangingPlaceEvent: 붙을 수 있는지 확인한 뒤 소리·월드 넣기 앞. 취소하면 FAIL
        if (!cl.gameEvents().hangingPlace(entity, player.handle() instanceof org.domi.furnace.server.entity.Player pl ? pl : null, cl.dimension(), hit.pos(), face, hand, stack)) {
            return InteractionResult.FAIL;
        }
        if (!cl.addFreshEntity(entity)) {
            player.resyncHands();
            return InteractionResult.FAIL;
        }
        entity.playPlacementSound();
        cl.gameEvent("minecraft:entity_place", pos, player, -1);
        player.setItemInHand(hand, stack.withCount(stack.count() - 1));
        return InteractionResult.SUCCESS;
    }

    /** FireworkRocketItem.use: 겉날개 비행 중이면 몸에 붙은 로켓을 넣고 하나 쓴다(크리에이티브는 그대로), 아니면 넘긴다. */
    private static InteractionResult fireworkUse(BlockLevel level, BlockActor player, int hand, ItemStack stack) {
        if (!(player.handle() instanceof org.domi.furnace.server.entity.Player p) || !p.isFallFlying()) return InteractionResult.PASS;
        if (!(level instanceof ChunkLevel cl)) return InteractionResult.PASS;
        var rocket = new org.domi.furnace.server.entity.FireworkRocketEntity(cl, cl.nextEntityId(), stack, p);
        // Paper PlayerElytraBoostEvent: 폭죽을 만든 직후 월드에 넣기 전. 취소·넣기 실패여도 결과는 SUCCESS(손 아이템 그대로)이고 손만 다시 보낸다
        var boost = cl.gameEvents().playerElytraBoost(p, stack, rocket, hand);
        if (boost.cancelled() || !cl.addFreshEntity(rocket)) {
            player.resyncHands();
            return InteractionResult.SUCCESS;
        }
        player.awardStat("minecraft:used:minecraft:firework_rocket");
        if (!boost.consume() || player.isCreative()) {
            if (!boost.consume() && !player.isCreative()) player.resyncHands();
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.SUCCESS.heldItemTransformedTo(stack.withCount(stack.count() - 1));
    }

    /** FireworkRocketItem.useOn: 맞은 지점에서 면 쪽으로 0.15 띄워 로켓을 쏘아 올린다. */
    private static InteractionResult fireworkOn(BlockLevel level, BlockActor player, int hand, Hit hit, ItemStack stack) {
        if (!(level instanceof ChunkLevel cl)) return InteractionResult.PASS;
        int f = hit.face();
        var rocket = new org.domi.furnace.server.entity.FireworkRocketEntity(cl, cl.nextEntityId(),
                hit.x() + Dir.DX[f] * 0.15, hit.y() + Dir.DY[f] * 0.15, hit.z() + Dir.DZ[f] * 0.15, stack);
        if (player.handle() instanceof org.domi.furnace.server.entity.Targetable t) {
            rocket.setOwner(t);
            if (t instanceof org.domi.furnace.server.entity.Player pl) rocket.spawnedBy(pl.uuid());
        }
        boolean consume = true;
        if (player.handle() instanceof org.domi.furnace.server.entity.Player pl) {   // Paper PlayerLaunchProjectileEvent: 월드에 넣기 전
            var launch = cl.gameEvents().playerLaunchProjectile(pl, stack, rocket);
            if (launch.cancelled()) {
                player.resyncHands();
                return InteractionResult.FAIL;
            }
            consume = launch.consume();
        }
        if (!cl.addFreshEntity(rocket)) {
            player.resyncHands();
            return InteractionResult.FAIL;
        }
        if (consume) {
            if (!player.isCreative()) player.setItemInHand(hand, stack.withCount(stack.count() - 1));
        } else if (!player.isCreative()) player.resyncHands();
        return InteractionResult.SUCCESS;
    }

    /** EndCrystalItem.useOn: 흑요석·기반암 위의 빈 칸(위 2칸에 엔티티 없음)에 받침 없는 수정을 놓는다. */
    private static InteractionResult endCrystalOn(BlockLevel level, BlockActor player, int hand, Hit hit, ItemStack stack) {
        int state = level.getBlockState(hit.pos());
        if (!B.is(state, "minecraft:obsidian") && !B.is(state, "minecraft:bedrock")) return InteractionResult.FAIL;
        Pos above = hit.pos().above();
        if (!level.isEmptyBlock(above)) return InteractionResult.FAIL;
        if (!(level instanceof ChunkLevel cl)) return InteractionResult.PASS;
        double x = above.x(), y = above.y(), z = above.z();
        if (anyEntityIn(cl, new org.domi.furnace.server.entity.AABB(x, y, z, x + 1.0, y + 2.0, z + 1.0))) return InteractionResult.FAIL;
        var crystal = new org.domi.furnace.server.entity.EndCrystal(cl, cl.nextEntityId());
        crystal.moveTo(x + 0.5, y, z + 0.5, 0.0F, 0.0F);
        crystal.setShowBottom(false);
        if (!cl.gameEvents().entityPlace(player.handle(), crystal, hit.pos(), hit.face(), hand) || !cl.addFreshEntity(crystal)) {
            player.resyncHands();
            return InteractionResult.FAIL;
        }
        cl.gameEvent("minecraft:entity_place", above, player, -1);
        if (cl.dragonFight() != null) cl.dragonFight().tryRespawn();
        player.setItemInHand(hand, stack.withCount(stack.count() - 1));
        return InteractionResult.SUCCESS;
    }

    /** FlintAndSteelItem.useOn: 켤 수 있는 모닥불·양초면 켜고, 아니면 맞은 면 앞에 불. 내구도 1. */
    private static InteractionResult flintAndSteel(BlockLevel level, BlockActor player, int hand, Hit hit, ItemStack stack) {
        Pos pos = hit.pos();
        int state = level.getBlockState(pos);
        if (!CampfireBlock.canLight(state) && !CandleBlock.canLight(state) && !CandleCakeBlock.canLight(state)) {
            Pos fire = pos.relative(hit.face());
            if (!BaseFireBlock.canBePlacedAt(level, fire, player.direction())) return InteractionResult.FAIL;
            if (!level.gameEvents().blockIgnite(level.dimension(), fire, org.domi.furnace.server.plugin.GameEvents.IGNITE_FLINT_AND_STEEL, null,
                    player instanceof PlayerActor pa ? pa.player() : null)) {   // 플러그인 BlockIgniteEvent 취소: 그래도 닳는다(CraftBukkit)
                BlockBreaking.hurtAndBreak(level, player, hand, stack, 1);
                return InteractionResult.PASS;
            }
            level.playSound(player, fire, "minecraft:item.flintandsteel.use", "blocks", 1.0F, level.random().nextFloat() * 0.4F + 0.8F);
            placeFire(player, () -> level.setBlock(fire, BaseFireBlock.getState(level, fire), 11));
            level.gameEvent("minecraft:block_place", pos, player, -1);
            player.trigger("minecraft:placed_block", fire, stack);
            BlockBreaking.hurtAndBreak(level, player, hand, stack, 1);
            return InteractionResult.SUCCESS;
        }
        level.playSound(player, pos, "minecraft:item.flintandsteel.use", "blocks", 1.0F, level.random().nextFloat() * 0.4F + 0.8F);
        level.setBlock(pos, LIT.with(state, true), 11);
        level.gameEvent("minecraft:block_change", pos, player, -1);
        BlockBreaking.hurtAndBreak(level, player, hand, stack, 1);
        return InteractionResult.SUCCESS;
    }

    /** 불을 놓는 동안 놓는 플레이어를 PortalShape.PLACER 에 둔다(불 놓기로 지옥문이 생길 때 PortalCreateEvent 의 entity). */
    private static void placeFire(BlockActor player, Runnable place) {
        Object who = player instanceof PlayerActor pa ? pa.player() : null;
        Object before = org.domi.furnace.server.block.types.PortalShape.PLACER.get();
        org.domi.furnace.server.block.types.PortalShape.PLACER.set(who);
        try {
            place.run();
        } finally {
            if (before == null) org.domi.furnace.server.block.types.PortalShape.PLACER.remove();
            else org.domi.furnace.server.block.types.PortalShape.PLACER.set(before);
        }
    }

    /** FireChargeItem.useOn: 부싯돌과 같지만 소리는 모두에게, 하나 쓴다(크리에이티브는 useItemOn 이 되돌린다). */
    private static InteractionResult fireCharge(BlockLevel level, BlockActor player, int hand, Hit hit, ItemStack stack) {
        Pos pos = hit.pos();
        int state = level.getBlockState(pos);
        boolean done = false;
        if (!CampfireBlock.canLight(state) && !CandleBlock.canLight(state) && !CandleCakeBlock.canLight(state)) {
            pos = pos.relative(hit.face());
            if (BaseFireBlock.canBePlacedAt(level, pos, player.direction())
                    && !level.gameEvents().blockIgnite(level.dimension(), pos, org.domi.furnace.server.plugin.GameEvents.IGNITE_FIREBALL, null,
                    player instanceof PlayerActor pa ? pa.player() : null)) {   // 플러그인 BlockIgniteEvent 취소: 그래도 하나 쓴다(CraftBukkit)
                if (!player.instabuild()) player.setItemInHand(hand, stack.withCount(stack.count() - 1));
                return InteractionResult.PASS;
            }
            if (BaseFireBlock.canBePlacedAt(level, pos, player.direction())) {
                fireChargeSound(level, pos);
                final Pos firePos = pos;
                placeFire(player, () -> level.setBlockAndUpdate(firePos, BaseFireBlock.getState(level, firePos)));
                level.gameEvent("minecraft:block_place", pos, player, -1);
                done = true;
            }
        } else {
            fireChargeSound(level, pos);
            level.setBlockAndUpdate(pos, LIT.with(state, true));
            level.gameEvent("minecraft:block_change", pos, player, -1);
            done = true;
        }
        if (!done) return InteractionResult.FAIL;
        player.setItemInHand(hand, stack.withCount(stack.count() - 1));
        return InteractionResult.SUCCESS;
    }

    private static void fireChargeSound(BlockLevel level, Pos pos) {
        RandomSource r = level.random();
        level.playSound(null, pos, "minecraft:item.firecharge.use", "blocks", 1.0F, (r.nextFloat() - r.nextFloat()) * 0.2F + 1.0F);
    }

    /** player.gameEvent(event): 플레이어 자리, 플레이어 출처(서버 레벨에서만). */
    static void playerGameEvent(BlockLevel level, BlockActor player, org.domi.furnace.server.world.gameevent.GameEvent event) {
        if (player != null && level instanceof ChunkLevel cl) {
            cl.gameEvent(event, new org.domi.furnace.server.entity.Vec3(player.x(), player.y(), player.z()),
                    org.domi.furnace.server.world.gameevent.GameEventContext.of(player));
        }
    }

    /**
     * Paper 1.21.1 CraftBlock#applyBoneMeal: 플레이어 없이 뼛가루 하나를 쓴다(이벤트 포함). 자랐거나 물 식물을 놓았고 이벤트가 취소되지 않았으면 true.
     *
     * @param face 방향 이름(down·up·north·south·west·east). 다른 값이면 물 식물은 놓지 않는다.
     */
    public static boolean applyBoneMeal(BlockLevel level, Pos pos, String face) {
        int side = java.util.Arrays.asList(Dir.NAME).indexOf(face);
        ItemStack stack = B.stack("minecraft:bone_meal", 1);
        boolean[] cancelled = new boolean[1];
        return BoneMealCapture.run(level, pos, null, false, () -> {
            if (growCrop(level, null, 0, stack, pos)) {
                level.levelEvent(null, 1505, pos, 15);
                return true;
            }
            if (side >= 0 && B.isFaceSturdy(level.getBlockState(pos), level, pos, side) && growWaterPlant(level, null, 0, stack, pos.relative(side), side)) {
                level.levelEvent(null, 1505, pos.relative(side), 15);
                return true;
            }
            return false;
        }, grown -> grown, () -> cancelled[0] = true) && !cancelled[0];
    }

    /** BoneMealItem.useOn: 자라는 블록이면 키우고, 아니면 단단한 면 앞의 물에 해초·산호. */
    private static InteractionResult boneMeal(BlockLevel level, BlockActor player, int hand, Hit hit, ItemStack stack) {
        Pos pos = hit.pos();
        return BoneMealCapture.run(level, pos, player instanceof PlayerActor pa ? pa.player() : null, true,
                () -> boneMealUse(level, player, hand, hit, stack), r -> r != InteractionResult.PASS);
    }

    private static InteractionResult boneMealUse(BlockLevel level, BlockActor player, int hand, Hit hit, ItemStack stack) {
        Pos pos = hit.pos();
        Pos rel = pos.relative(hit.face());
        if (growCrop(level, player, hand, stack, pos)) {
            playerGameEvent(level, player, org.domi.furnace.server.world.gameevent.GameEvent.ITEM_INTERACT_FINISH);   // csq: context.getPlayer().gameEvent
            level.levelEvent(null, 1505, pos, 15);
            return InteractionResult.SUCCESS;
        }
        int state = level.getBlockState(pos);
        if (B.isFaceSturdy(state, level, pos, hit.face()) && growWaterPlant(level, player, hand, stack, rel, hit.face())) {
            playerGameEvent(level, player, org.domi.furnace.server.world.gameevent.GameEvent.ITEM_INTERACT_FINISH);
            level.levelEvent(null, 1505, rel, 15);
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.PASS;
    }

    /** BoneMealItem.growCrop: BonemealableBlock 이 받으면 성공 판정 후 자라게, 하나 쓴다. */
    public static boolean growCrop(BlockLevel level, BlockActor player, int hand, ItemStack stack, Pos pos) {
        int state = level.getBlockState(pos);
        if (B.behavior(state) instanceof BonemealableBlock bm && bm.isValidBonemealTarget(level, pos, state)) {
            if (bm.isBonemealSuccess(level, level.random(), pos, state)) bm.performBonemeal(level, level.random(), pos, state);
            if (player != null) player.setItemInHand(hand, stack.withCount(stack.count() - 1));
            return true;
        }
        return false;
    }

    /** BoneMealItem.growWaterPlant: 물(양 8)에 128 번 무작위로 걸어가 해초·산호(산호 바이옴)를 놓는다. */
    public static boolean growWaterPlant(BlockLevel level, BlockActor player, int hand, ItemStack stack, Pos pos, int face) {
        if (!B.is(level.getBlockState(pos), WATER) || Fluids.amount(level.getFluidState(pos)) != 8) return false;
        RandomSource r = level.random();
        Prop facing = B.prop("facing");
        outer:
        for (int attempt = 0; attempt < 128; attempt++) {
            Pos p = pos;
            int s = B.defaultState(SEAGRASS);
            for (int k = 0; k < attempt / 16; k++) {
                p = p.offset(r.nextInt(3) - 1, (r.nextInt(3) - 1) * r.nextInt(3) / 2, r.nextInt(3) - 1);
                if (B.isCollisionShapeFullBlock(level.getBlockState(p))) continue outer;
            }
            if (level.biomeIs(p, "minecraft:produces_corals_from_bonemeal")) {
                if (attempt == 0 && face >= 0 && Dir.horizontal(face)) {
                    s = randomOf("minecraft:wall_corals", r, s);
                    if (facing.has(s)) s = facing.with(s, Dir.NAME[face]);
                } else if (r.nextInt(4) == 0) {
                    s = randomOf("minecraft:underwater_bonemeals", r, s);
                }
            }
            if (B.isTag(s, "minecraft:wall_corals") && facing.has(s)) {
                for (int k = 0; !B.canSurvive(s, level, p) && k < 4; k++) s = facing.with(s, Dir.NAME[Dir.HORIZONTAL[r.nextInt(4)]]);
            }
            if (B.canSurvive(s, level, p)) {
                int cur = level.getBlockState(p);
                if (B.is(cur, WATER) && Fluids.amount(level.getFluidState(p)) == 8) {
                    level.setBlock(p, s, 3);
                } else if (B.is(cur, SEAGRASS) && r.nextInt(10) == 0) {
                    ((BonemealableBlock) B.behavior(cur)).performBonemeal(level, r, p, cur);
                }
            }
        }
        if (player != null) player.setItemInHand(hand, stack.withCount(stack.count() - 1));
        return true;
    }

    /** BuiltInRegistries.BLOCK.getRandomElementOf(tag, random): 태그 목록에서 nextInt(크기), 없으면 기본. */
    private static int randomOf(String tag, RandomSource r, int fallback) {
        java.util.List<String> list = org.domi.furnace.server.world.gen.feature.BlockTags.get().blocksOf(tag);
        if (list.isEmpty()) return fallback;
        return B.defaultState(list.get(r.nextInt(list.size())));
    }

    /** HoeItem.useOn: 잔디·흙·흙길 → 경작지(위가 공기이고 아래 면이 아니면), 거친 흙 → 흙, 뿌리 흙 → 흙 + 매달린 뿌리. */
    private static InteractionResult hoe(BlockLevel level, BlockActor player, int hand, Hit hit, ItemStack stack) {
        Pos pos = hit.pos();
        int b = B.block(level.getBlockState(pos));
        boolean airAbove = hit.face() != Dir.DOWN && B.isAir(level.getBlockState(pos.above()));
        int to;
        boolean roots = false;
        if (b == GRASS_BLOCK || b == DIRT_PATH || b == DIRT) {
            if (!airAbove) return InteractionResult.PASS;
            to = B.defaultState(FARMLAND);
        } else if (b == COARSE_DIRT) {
            if (!airAbove) return InteractionResult.PASS;
            to = B.defaultState(DIRT);
        } else if (b == ROOTED_DIRT) {
            to = B.defaultState(DIRT);
            roots = true;
        } else {
            return InteractionResult.PASS;
        }
        level.playSound(player, pos, "minecraft:item.hoe.till", "blocks", 1.0F, 1.0F);
        level.setBlock(pos, to, 11);
        level.gameEvent("minecraft:block_change", pos, player, to);
        if (roots) level.popResourceFromFace(pos, hit.face(), stack("minecraft:hanging_roots"));
        BlockBreaking.hurtAndBreak(level, player, hand, stack, 1);
        return InteractionResult.SUCCESS;
    }

    /** ShovelItem.useOn: 위가 공기인 흙 종류 → 흙길, 켜진 모닥불은 끈다. 아래 면은 PASS. */
    private static InteractionResult shovel(BlockLevel level, BlockActor player, int hand, Hit hit, ItemStack stack) {
        if (hit.face() == Dir.DOWN) return InteractionResult.PASS;
        Pos pos = hit.pos();
        int state = level.getBlockState(pos);
        int b = B.block(state);
        boolean flattenable = b == GRASS_BLOCK || b == DIRT || b == PODZOL || b == COARSE_DIRT || b == MYCELIUM || b == ROOTED_DIRT;
        int to = -1;
        boolean flatten = false;
        if (flattenable && B.isAir(level.getBlockState(pos.above()))) {
            to = B.defaultState(DIRT_PATH);
            flatten = true;
        } else if (B.behavior(state) instanceof CampfireBlock && LIT.is(state)) {
            to = LIT.with(state, false);
        }
        if (to < 0) return InteractionResult.PASS;
        // Paper(EntityChangeBlockEvent 더 많은 자리): 막으면 PASS — 소리·모닥불 끄기도 이벤트 뒤로 미룬다(setBlock 앞 순서는 바닐라와 같다)
        if (!B.entityChange(level, player, pos, to)) return InteractionResult.PASS;
        if (flatten) {
            level.playSound(player, pos, "minecraft:item.shovel.flatten", "blocks", 1.0F, 1.0F);
        } else {
            level.levelEvent(null, 1009, pos, 0);
            CampfireBlock.dowse(player, level, pos, state);
        }
        level.setBlock(pos, to, 11);
        level.gameEvent("minecraft:block_change", pos, player, to);
        BlockBreaking.hurtAndBreak(level, player, hand, stack, 1);
        return InteractionResult.SUCCESS;
    }

    /** AxeItem.useOn: 껍질 벗기기 → 녹 긁기(3005) → 밀랍 벗기기(3004). 왼손에 방패를 들고 주 손이면(웅크리지 않으면) PASS. */
    private static InteractionResult axe(BlockLevel level, BlockActor player, int hand, Hit hit, ItemStack stack) {
        if (hand == BlockActor.MAIN_HAND && name(player.itemInHand(BlockActor.OFF_HAND)).equals("minecraft:shield") && !player.isSecondaryUseActive()) {
            return InteractionResult.PASS;
        }
        Pos pos = hit.pos();
        int state = level.getBlockState(pos);
        int to;
        Integer stripped = STRIPPABLES.get(B.block(state));
        if (stripped != null) {
            level.playSound(player, pos, "minecraft:item.axe.strip", "blocks", 1.0F, 1.0F);
            to = B.withPropertiesOf(stripped, state);
        } else if ((to = WeatheringCopper.previous(state)) >= 0) {
            level.playSound(player, pos, "minecraft:item.axe.scrape", "blocks", 1.0F, 1.0F);
            level.levelEvent(player, 3005, pos, 0);
        } else if (WAX_OFF.containsKey(B.block(state))) {
            to = B.withPropertiesOf(WAX_OFF.get(B.block(state)), state);
            level.playSound(player, pos, "minecraft:item.axe.wax_off", "blocks", 1.0F, 1.0F);
            level.levelEvent(player, 3004, pos, 0);
        } else {
            return InteractionResult.PASS;
        }
        // Paper(EntityChangeBlockEvent 더 많은 자리): 소리 뒤, 발전 과제 앞에서 묻고 막으면 PASS
        if (!B.entityChange(level, player, pos, to)) return InteractionResult.PASS;
        player.trigger("minecraft:item_used_on_block", pos, stack);
        level.setBlock(pos, to, 11);
        level.gameEvent("minecraft:block_change", pos, player, to);
        BlockBreaking.hurtAndBreak(level, player, hand, stack, 1);
        return InteractionResult.SUCCESS;
    }

    /** HoneycombItem.useOn: 구리 블록에 밀랍(3003). 표지판 밀랍은 SignBlock 이 맡는다. */
    private static InteractionResult honeycomb(BlockLevel level, BlockActor player, int hand, Hit hit, ItemStack stack) {
        Pos pos = hit.pos();
        int state = level.getBlockState(pos);
        Integer waxed = WAX_ON.get(B.block(state));
        if (waxed == null) return InteractionResult.PASS;
        int to = B.withPropertiesOf(waxed, state);
        if (!B.entityChange(level, player, pos, to)) {   // Paper: EntityChangeBlockEvent 를 막으면 PASS(꿀벌집 조각은 그대로) — 창작이 아니면 클라이언트가 미리 줄인 손을 다시 보낸다
            if (!player.isCreative()) player.resyncHands();
            return InteractionResult.PASS;
        }
        player.trigger("minecraft:item_used_on_block", pos, stack);
        player.setItemInHand(hand, stack.withCount(stack.count() - 1));
        level.setBlock(pos, to, 11);
        level.gameEvent("minecraft:block_change", pos, player, to);
        level.levelEvent(player, 3003, pos, 0);
        return InteractionResult.SUCCESS;
    }

    /** ShearsItem.useOn: 덜 자란 덩굴 끝(켈프·눈물 덩굴 등)을 최대 나이로 — 더 자라지 않는다. */
    private static InteractionResult shears(BlockLevel level, BlockActor player, int hand, Hit hit, ItemStack stack) {
        Pos pos = hit.pos();
        int state = level.getBlockState(pos);
        if (B.behavior(state) instanceof GrowingPlantBlock.GrowingPlantHead head && !head.isMaxAge(state)) {
            player.trigger("minecraft:item_used_on_block", pos, stack);
            level.playSound(player, pos, "minecraft:block.growing_plant.crop", "blocks", 1.0F, 1.0F);
            int to = AGE.withInt(state, 25);
            level.setBlockAndUpdate(pos, to);
            level.gameEvent("minecraft:block_change", pos, player, to);
            BlockBreaking.hurtAndBreak(level, player, hand, stack, 1);
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.PASS;
    }

    /** PotionItem.useOn: 물병을 #convertable_to_mud 에 쓰면(아래 면 제외) 진흙, 손엔 유리병. */
    private static InteractionResult potionOn(BlockLevel level, BlockActor player, int hand, Hit hit, ItemStack stack) {
        Pos pos = hit.pos();
        int state = level.getBlockState(pos);
        Object contents = stack.patch().entries().get("minecraft:potion_contents");
        boolean water = contents instanceof Map<?, ?> m && "minecraft:water".equals(m.get("potion")) && m.size() == 1;
        if (hit.face() == Dir.DOWN || !B.isTag(state, "minecraft:convertable_to_mud") || !water) return InteractionResult.PASS;
        if (!B.entityChange(level, player, pos, B.defaultState(MUD))) {   // Paper: EntityChangeBlockEvent 를 막으면 PASS — 클라이언트가 미리 바꾼 손을 다시 보낸다
            player.resyncHands();
            return InteractionResult.PASS;
        }
        level.playSound(null, pos, "minecraft:entity.generic.splash", "blocks", 1.0F, 1.0F);
        player.setItemInHand(hand, player.createFilledResult(stack, stack("minecraft:glass_bottle")));
        player.awardStat("minecraft:used:minecraft:potion");
        // 물 튀김 파티클(sendParticles 5번 — x·z 에 레벨 난수를 쓴다, x 먼저)
        for (int i = 0; i < 5; i++) {
            double px = pos.x() + level.random().nextDouble();
            double pz = pos.z() + level.random().nextDouble();
            level.sendParticles(org.domi.furnace.server.net.protocol.play.ParticleOptions.simple("splash"), px, pos.y() + 1, pz, 1, 0.0, 0.0, 0.0, 1.0);
        }
        level.playSound(null, pos, "minecraft:item.bottle.empty", "blocks", 1.0F, 1.0F);
        level.gameEvent("minecraft:fluid_place", pos, null, -1);
        level.setBlockAndUpdate(pos, B.defaultState(MUD));
        return InteractionResult.SUCCESS;
    }

    /** DebugStickItem.useOn: 고른 속성 값을 다음(웅크리면 앞) 값으로. */
    private static InteractionResult debugStickOn(BlockLevel level, BlockActor player, int hand, Hit hit, ItemStack stack) {
        if (player != null && !debugStickInteraction(level, player, hand, level.getBlockState(hit.pos()), hit.pos(), true, stack)) {
            return InteractionResult.FAIL;
        }
        return InteractionResult.SUCCESS;
    }

    /**
     * DebugStickItem.handleInteraction(player, state, level, pos, update, stack): 관리자 블록을 쓸 수 있어야 한다.
     * update 면 고른 속성(없으면 첫 속성)의 값을 돌려 플래그 18 로 놓고, 아니면 다음 속성을 골라 debug_stick_state 에 적는다.
     */
    public static boolean debugStickInteraction(BlockLevel level, BlockActor player, int hand, int state, Pos pos, boolean update, ItemStack stack) {
        if (!player.canUseGameMasterBlocks()) return false;
        Blocks blocks = Blocks.get();
        int block = blocks.blockOf(state);
        String blockName = blocks.name(block);
        Prop[] props = blocks.propsOf(block);
        if (props.length == 0) {
            level.sendActionBar(player, Text.translatable("item.minecraft.debug_stick.empty", blockName));
            return false;
        }
        Object raw = stack.patch().entries().get("minecraft:debug_stick_state");
        if (raw == null && !hasDefaultDebugState(stack)) return false;
        Map<?, ?> map = raw instanceof Map<?, ?> m ? m : Map.of();
        Prop chosen = null;
        if (map.get(blockName) instanceof String pn) for (Prop p : props) if (p.name().equals(pn)) chosen = p;
        boolean back = player.isSecondaryUseActive();
        if (update) {
            if (chosen == null) chosen = props[0];
            String[] values = chosen.values(state);
            int idx = chosen.get(state);
            int next = back ? (idx - 1 + values.length) % values.length : (idx + 1) % values.length;
            int s = chosen.with(state, values[next]);
            level.setBlock(pos, s, 18);
            level.sendActionBar(player, Text.translatable("item.minecraft.debug_stick.update", chosen.name(), values[next]));
        } else {
            int idx = -1;
            for (int i = 0; i < props.length; i++) if (props[i] == chosen) idx = i;
            Prop p = idx < 0 ? props[0] : props[back ? (idx - 1 + props.length) % props.length : (idx + 1) % props.length];
            java.util.Map<String, Object> newMap = new java.util.LinkedHashMap<>();
            for (var e : map.entrySet()) newMap.put(String.valueOf(e.getKey()), e.getValue());
            newMap.put(blockName, p.name());
            java.util.Map<String, Object> entries = new java.util.LinkedHashMap<>(stack.patch().entries());
            entries.put("minecraft:debug_stick_state", newMap);
            player.setItemInHand(hand, new ItemStack(stack.itemId(), stack.count(), ComponentPatch.of(entries)));
            level.sendActionBar(player, Text.translatable("item.minecraft.debug_stick.select", p.name(), p.valueName(state)));
        }
        return true;
    }

    /** 디버그 막대는 기본 컴포넌트로 빈 debug_stick_state 를 가진다(패치에 없으면 기본값). */
    private static boolean hasDefaultDebugState(ItemStack stack) { return name(stack).equals("minecraft:debug_stick"); }

    /** CompassItem.useOn: 자석석이면 추적 나침반 — 하나뿐이고 무한 재료가 아니면 그 스택을, 아니면 새 나침반을 인벤토리로. */
    private static InteractionResult compassOn(BlockLevel level, BlockActor player, int hand, Hit hit, ItemStack stack) {
        Pos pos = hit.pos();
        if (!B.is(level.getBlockState(pos), LODESTONE)) return InteractionResult.PASS;
        level.playSound(null, pos, "minecraft:item.lodestone_compass.lock", "players", 1.0F, 1.0F);
        Map<String, Object> tracker = Map.of("target", Map.of("dimension", "minecraft:overworld", "pos", new int[] {pos.x(), pos.y(), pos.z()}));
        boolean single = !player.instabuild() && stack.count() == 1;
        if (single) {
            player.setItemInHand(hand, withComponent(stack, "minecraft:lodestone_tracker", tracker));
        } else {
            ItemStack compass = withComponent(new ItemStack(stack.itemId(), 1, stack.patch()), "minecraft:lodestone_tracker", tracker);
            if (!player.instabuild()) player.setItemInHand(hand, stack.withCount(stack.count() - 1));
            if (!player.addToInventory(compass)) player.drop(compass);
        }
        return InteractionResult.SUCCESS;
    }

    private static ItemStack withComponent(ItemStack s, String key, Object raw) {
        java.util.Map<String, Object> entries = new java.util.LinkedHashMap<>(s.patch().entries());
        entries.put(key, raw);
        return new ItemStack(s.itemId(), s.count(), ComponentPatch.of(entries));
    }

    /**
     * EnderEyeItem.use: 시선이 끝없는 틀을 맞히면 넘기고(useOn 이 채운다). 아니면 반경 100(청크 단위)의 #eye_of_ender_located(스트롱홀드)를
     * 찾아 있으면 눈 엔티티를 몸 가운데 높이에서 띄워 그 위치로 보내고(projectile_shoot, used_ender_eye, 소리 피치는 레벨 난수), 하나 쓰고 팔을 휘두른다.
     * 없으면 소모 없이 CONSUME. 틀을 안 맞췄으면 먼저 player.startUsingItem(hand) — 사용 중 표시(생물 플래그·item_interact_start)가 남는다.
     */
    /**
     * FoodOnAStickItem.use(ctz): 탄 탈것이 그 막대의 종류(당근 낚싯대 → 돼지, 뒤틀린 균류 막대 → 스트라이더)이고 가속할 수 있으면(boost)
     * 내구도를 깎는다(당근 7, 뒤틀린 균류 1) — 다 닳으면 낚싯대로 바뀐다. 아니면 사용 통계만 올리고 PASS.
     * 차이: 낚싯대로 바뀔 때 부러진 막대의 다른 컴포넌트는 옮기지 않는다(transmuteCopy 는 옮김).
     */
    private static InteractionResult foodOnAStickUse(BlockActor player, int hand, ItemStack stack, boolean warped) {
        if (player.handle() instanceof org.domi.furnace.server.entity.Player pl) {
            var v = pl.vehicleEntity();
            boolean boosted = warped ? v instanceof org.domi.furnace.server.entity.Strider s && s.boost()
                    : v instanceof org.domi.furnace.server.entity.Pig pig && pig.boost();
            if (boosted) {
                BlockBreaking.hurtAndBreak(v.level(), player, hand, stack, warped ? 1 : 7);
                ItemStack now = player.itemInHand(hand);
                if (now.isEmpty()) now = new ItemStack(org.domi.furnace.server.item.ItemContext.id("minecraft:item", "fishing_rod"), 1);
                return InteractionResult.SUCCESS_SERVER.heldItemTransformedTo(now);
            }
        }
        player.awardStat(warped ? "minecraft:used:minecraft:warped_fungus_on_a_stick" : "minecraft:used:minecraft:carrot_on_a_stick");
        return InteractionResult.PASS;
    }

    private static InteractionResult enderEyeUse(BlockLevel level, BlockActor player, int hand, ItemStack stack) {
        Clip.Result hit = Clip.playerPOV(level, player, Clip.FluidMode.NONE);
        if (!hit.miss() && B.is(level.getBlockState(hit.pos()), END_PORTAL_FRAME)) return InteractionResult.PASS;
        player.startUsingItem(hand, 0);   // EnderEyeItem.use: player.startUsingItem(hand)
        if (!(level instanceof ChunkLevel cl)) return InteractionResult.CONSUME;
        int[] found = locateEyeTarget(cl, player);
        if (found == null) return InteractionResult.CONSUME;
        double midY = player.handle() instanceof org.domi.furnace.server.entity.Player pl ? pl.y() + (pl.boundingBox().maxY() - pl.boundingBox().minY()) * 0.5 : player.y() + 0.9;
        var eye = new org.domi.furnace.server.entity.EyeOfEnder(cl, cl.nextEntityId(), player.x(), midY, player.z());
        eye.setItem(stack);
        Pos target = new Pos(found[0], found[1], found[2]);
        eye.signalTo(target);
        if (!cl.addFreshEntity(eye)) {
            player.resyncHands();
            return InteractionResult.FAIL;
        }
        cl.gameEvent(org.domi.furnace.server.world.gameevent.GameEvent.PROJECTILE_SHOOT, new org.domi.furnace.server.entity.Vec3(eye.x(), eye.y(), eye.z()),
                org.domi.furnace.server.world.gameevent.GameEventContext.of(player));
        player.usedEnderEye(target);
        float pitch = 0.33F + cl.random().nextFloat() * (0.5F - 0.33F);   // Mth.lerp(random.nextFloat(), 0.33F, 0.5F)
        cl.playSound(null, player.x(), player.y(), player.z(), "minecraft:entity.ender_eye.launch", "neutral", 1.0F, pitch);
        ItemStack rest = player.instabuild() ? stack : stack.withCount(stack.count() - 1);
        player.awardStat("minecraft:used:" + name(stack));
        player.swing(hand);
        return InteractionResult.SUCCESS_SERVER.heldItemTransformedTo(rest);
    }

    /** findNearestMapStructure(EYE_OF_ENDER_LOCATED, player.blockPosition(), 100, false) — 오버월드의 지도 지원이 있을 때만(가정: 다른 차원엔 스트롱홀드 없음). */
    private static int[] locateEyeTarget(ChunkLevel cl, BlockActor player) {
        var maps = cl.explorerMaps();
        if (maps == null || !"minecraft:overworld".equals(cl.dimension())) return null;
        return maps.findNearestStructurePos("minecraft:eye_of_ender_located", (int) Math.floor(player.x()), (int) Math.floor(player.y()),
                (int) Math.floor(player.z()), 100);
    }

    /** EnderEyeItem.useOn: 눈이 없는 엔드 차원문 틀에 끼우고, 무늬가 다 차면 가운데 3×3 을 엔드 차원문으로(1038 은 전역). */
    private static InteractionResult enderEyeOn(BlockLevel level, BlockActor player, int hand, Hit hit, ItemStack stack) {
        Pos pos = hit.pos();
        int state = level.getBlockState(pos);
        if (!B.is(state, END_PORTAL_FRAME) || EndPortalFrameBlock.hasEye(state)) return InteractionResult.PASS;
        int s = EndPortalFrameBlock.eyeProp().with(state, true);
        if (!B.entityChange(level, player, pos, s)) return InteractionResult.PASS;   // Paper: EntityChangeBlockEvent 를 막으면 PASS
        level.pushEntitiesUp(state, s, pos);
        level.setBlock(pos, s, 2);
        level.updateNeighbourForOutputSignal(pos, END_PORTAL_FRAME);
        player.setItemInHand(hand, stack.withCount(stack.count() - 1));
        level.levelEvent(null, 1503, pos, 0);
        Pos found = EndPortalFrameBlock.findPortalShape(level, pos);
        if (found != null) {
            Pos corner = found.offset(-3, 0, -3);
            for (int i = 0; i < 3; i++) for (int j = 0; j < 3; j++) level.setBlock(corner.offset(i, 0, j), B.defaultState(END_PORTAL), 2);
            level.globalLevelEvent(1038, corner.offset(1, 0, 1), 0);
        }
        return InteractionResult.SUCCESS;
    }
}
