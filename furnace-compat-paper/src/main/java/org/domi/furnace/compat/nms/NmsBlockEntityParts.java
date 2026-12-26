package org.domi.furnace.compat.nms;

import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.AbstractList;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.JukeboxSong;
import net.minecraft.world.item.JukeboxSongPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestLidController;
import net.minecraft.world.level.block.entity.ContainerOpenersCounter;
import net.minecraft.world.level.block.entity.vault.VaultClientData;
import net.minecraft.world.level.block.entity.vault.VaultConfig;
import net.minecraft.world.level.block.entity.vault.VaultServerData;
import net.minecraft.world.level.block.entity.vault.VaultSharedData;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.gameevent.vibrations.VibrationInfo;
import net.minecraft.world.level.gameevent.vibrations.VibrationSelector;
import net.minecraft.world.level.gameevent.vibrations.VibrationSystem;
import org.domi.furnace.api.nbt.NbtCompound;

/**
 * 필드 리다이렉트 대상(block-entity.spec, 2026-12-22 2차): 블록 엔티티가 품은 객체 — 여는 사람 수 세개·뚜껑, 주크박스 재생기, 금고 자료 셋과 설정, 스컬크 진동 자료·듣개·사용자,
 * 도관 표적, 종 주변 생물, 양조 재료, 창 숫자·독서대 책 칸. Paper 클래스의 객체를 그 블록 엔티티마다 하나 만들고(바닐라 final 필드처럼 늘 같은 객체) {@link NmsBoundCalls#bind} 로 묶어
 * {@code => bound} 필드가 서버 블록 엔티티의 값을 읽고 쓰게 한다. 그래서 Paper 몸통이 서버 값 위에서 돈다. 월드 밖 블록 엔티티는 {@link NmsDetachedFields} 의 칸을 쓴다.
 */
public final class NmsBlockEntityParts {

    private NmsBlockEntityParts() {}

    // ------------------------------------------------------------------ 묶기

    /** 필드 하나의 변환(서버 값 ↔ Paper 값). */
    private interface Conv {
        Object get(BlockEntity be, String key);

        void set(BlockEntity be, String key, Object v);
    }

    /** 값 그대로, 서버 열쇠만 다르다. */
    private record Same(String server) implements Conv {
        @Override
        public Object get(BlockEntity be, String key) { return NmsBlockEntityFields.named(be, server); }

        @Override
        public void set(BlockEntity be, String key, Object v) { NmsBlockEntityFields.setNamed(be, server, v); }
    }

    private static final Conv PLAIN = new Conv() {
        @Override
        public Object get(BlockEntity be, String key) { return NmsBlockEntityFields.named(be, key); }

        @Override
        public void set(BlockEntity be, String key, Object v) { NmsBlockEntityFields.setNamed(be, key, v); }
    };

    /** 서버에 칸이 없어 이 보기가 드는 값. */
    private record Own(Object first) implements Conv {
        @Override
        public Object get(BlockEntity be, String key) { return be.furnaceOwn("own:" + key, () -> first); }

        @Override
        public void set(BlockEntity be, String key, Object v) { be.furnaceSetOwn("own:" + key, v); }
    }

    private interface Read { Object get(BlockEntity be, String key); }

    private interface Write { void set(BlockEntity be, String key, Object v); }

    private static Conv conv(Read r, Write w) {
        return new Conv() {
            @Override
            public Object get(BlockEntity be, String key) { return r.get(be, key); }

            @Override
            public void set(BlockEntity be, String key, Object v) { w.set(be, key, v); }
        };
    }

    /** 늘 같은 객체를 주는 읽기 전용 칸(바닐라 final). */
    private static Conv view(Read make) {
        return conv((be, key) -> be.furnaceOwn("view:" + key, () -> make.get(be, key)), (be, key, v) -> {
            throw new UnsupportedNmsCall(key, "this field is final in Paper");
        });
    }

    private static final Map<String, Conv> FIELDS = Map.ofEntries(
            Map.entry("ContainerOpenersCounter#openCount", new Same("OpenersBlockEntity#openCount")),
            Map.entry("ContainerOpenersCounter#opened", new Same("OpenersBlockEntity#apiOpened")),
            // 서버는 늘 기본 상호작용 거리로 다시 센다(OpenersBlockEntity.INTERACTION_RANGE)
            Map.entry("ContainerOpenersCounter#maxInteractionRange", new Own(4.5)),
            Map.entry("ChestLidController#shouldBeOpen", new Same("OpenersBlockEntity#lidOpen")),
            Map.entry("JukeboxSongPlayer#ticksSinceSongStarted", new Same("JukeboxBlockEntity#ticksSinceSongStarted")),
            Map.entry("JukeboxSongPlayer#song", conv((be, key) -> song(be), (be, key, v) -> song(be, (Holder<?>) v))),
            Map.entry("VaultServerData#rewardedPlayers", view(NmsUuidSetView::new)),
            Map.entry("VaultServerData#itemsToEject", view((be, key) -> new Items(be, key))),
            Map.entry("VaultSharedData#connectedPlayers", conv((be, key) -> be.furnaceOwn("view:" + key, () -> new NmsUuidSetView(be, key)),
                    (be, key, v) -> NmsBlockEntityFields.setNamed(be, key, new ArrayList<>((Set<?>) v)))),
            Map.entry("VaultSharedData#displayItem", conv((be, key) -> NmsBlockEntityItems.displayItem(be), (be, key, v) -> NmsBlockEntityItems.displayItem(be, (ItemStack) v))),
            Map.entry("Data#selectionStrategy", view((be, key) -> bound(be, NmsBoundBehaviors.allocate(VibrationSelector.class)))),
            Map.entry("Data#currentVibration", conv(
                    (be, key) -> NmsBlockEntityState.same(be, key, (NbtCompound) NmsBlockEntityFields.named(be, key), NmsBlockEntityCodecs::vibration),
                    (be, key, v) -> {
                        NmsBlockEntityFields.setNamed(be, key, v == null ? null : NmsBlockEntityCodecs.vibration((VibrationInfo) v));
                        NmsBlockEntityState.remember(be, key, NmsBlockEntityFields.named(be, key), v);
                    })),
            Map.entry("VibrationSelector#currentVibrationData", conv(
                    (be, key) -> NmsBlockEntityState.same(be, key, (NbtCompound) NmsBlockEntityFields.named(be, key), NmsBlockEntityParts::candidate),
                    (be, key, v) -> {
                        NmsBlockEntityFields.setNamed(be, key, candidate((Optional<?>) v));
                        NmsBlockEntityState.remember(be, key, NmsBlockEntityFields.named(be, key), v);
                    })));

    private record Handle(BlockEntity be) implements NmsBoundView {
        @Override
        public boolean furnaceBound() { return true; }

        @Override
        public Object furnaceBoundField(String key) { return FIELDS.getOrDefault(key, PLAIN).get(be, key); }

        @Override
        public void furnaceSetBoundField(String key, Object value) { FIELDS.getOrDefault(key, PLAIN).set(be, key, value); }
    }

    private static <T> T bound(BlockEntity be, T part) {
        NmsBoundCalls.bind(part, new Handle(be));
        return part;
    }

    /** 이 블록 엔티티의 부품 하나(처음 물을 때 만들고 늘 같은 객체). */
    @SuppressWarnings("unchecked")
    private static <T> T part(BlockEntity be, String name, java.util.function.Supplier<T> make) { return (T) be.furnaceOwn("part:" + name, (java.util.function.Supplier<Object>) (Object) make); }

    /** 촉매의 듣는 객체(Paper CatalystListener, 늘 같은 객체). 그 안의 덩어리 목록은 서버 것({@link NmsSculk}). */
    public static net.minecraft.world.level.block.entity.SculkCatalystBlockEntity.CatalystListener catalystListener(BlockEntity be) {
        return part(be, "catalystListener", () -> (net.minecraft.world.level.block.entity.SculkCatalystBlockEntity.CatalystListener) NmsSculk.listener(be));
    }

    /** Paper 의 안쪽·익명 클래스 객체(바닐라 생성자가 만드는 그것). 전체 껍데기에만 있다. */
    static Object paper(String name, Object... args) {
        String full = "net.minecraft.world.level.block.entity." + name;
        try {
            for (Constructor<?> c : Class.forName(full, true, NmsBlockEntityParts.class.getClassLoader()).getDeclaredConstructors()) {
                if (c.getParameterCount() != args.length) continue;
                c.setAccessible(true);
                return c.newInstance(args);
            }
            throw new UnsupportedNmsCall(full, "no constructor with " + args.length + " arguments");
        } catch (InvocationTargetException e) {
            throw rethrow(e);
        } catch (ReflectiveOperationException e) {
            throw new UnsupportedNmsCall(full, "the Paper shell of this class is not on the class path");
        }
    }

    /** 껍데기에만 있는 메서드를 부른다. */
    private static Object call(Class<?> owner, Object self, String name, Class<?>[] types, Object... args) {
        for (Class<?> k = owner; k != null; k = k.getSuperclass()) {
            try {
                Method m = k.getDeclaredMethod(name, types);
                m.setAccessible(true);
                return m.invoke(self, args);
            } catch (NoSuchMethodException e) {
                continue;
            } catch (InvocationTargetException e) {
                throw rethrow(e);
            } catch (IllegalAccessException e) {
                throw new IllegalStateException(e);
            }
        }
        throw new UnsupportedNmsCall(owner.getName() + "#" + name, "the Paper shell of this method is not on the class path");
    }

    private static RuntimeException rethrow(InvocationTargetException e) {
        if (e.getCause() instanceof RuntimeException r) return r;
        if (e.getCause() instanceof Error x) throw x;
        return new IllegalStateException(e.getCause());
    }

    // ------------------------------------------------------------------ 여는 사람 수와 뚜껑

    /** 상자·통·엔더 상자의 여는 사람 수 세개(Paper 익명 클래스 — 소리·블록 상태·block_event 몸통도 Paper 그대로). */
    private static ContainerOpenersCounter openers(BlockEntity be, String cls) { return part(be, "openers", () -> bound(be, (ContainerOpenersCounter) paper(cls, be))); }

    public static ContainerOpenersCounter chestOpeners(BlockEntity be) { return openers(be, "ChestBlockEntity$1"); }

    public static ContainerOpenersCounter barrelOpeners(BlockEntity be) { return openers(be, "BarrelBlockEntity$1"); }

    public static ContainerOpenersCounter enderChestOpeners(BlockEntity be) { return openers(be, "EnderChestBlockEntity$1"); }

    /** 뚜껑: 열린 쪽인가는 서버 값, 열린 정도(클라이언트 그림)는 Paper 처럼 서버에서 늘 0 이다. */
    public static ChestLidController lid(BlockEntity be) { return part(be, "lid", () -> bound(be, new ChestLidController())); }

    // ------------------------------------------------------------------ 주크박스

    /** 재생기: 노래와 지난 틱은 서버 값이다. 재생기의 play·stop 은 Paper 몸통이 소리와 이웃 갱신을 낸다. */
    public static JukeboxSongPlayer songPlayer(BlockEntity be) {
        return part(be, "songPlayer", () -> bound(be, new JukeboxSongPlayer(() -> call(be.getClass(), be, "onSongChanged", new Class<?>[0]), be.getBlockPos())));
    }

    private static final String SONG = "JukeboxBlockEntity#song";

    private static net.minecraft.core.RegistryAccess registries() { return net.minecraft.server.MinecraftServer.getServer().registryAccess(); }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static Holder<JukeboxSong> song(BlockEntity be) {
        String name = (String) NmsBlockEntityFields.named(be, SONG);
        if (name == null) return null;
        if (name.isEmpty()) throw new UnsupportedNmsCall("JukeboxSongPlayer#song", "the playing song is defined inside the disc and has no registry entry");
        return NmsBlockEntityState.same(be, SONG, name, n -> (Holder<JukeboxSong>) (Holder) registries().registryOrThrow(Registries.JUKEBOX_SONG).furnaceHolder(new ResourceLocation(n))
                .orElseThrow(() -> new IllegalStateException("unknown jukebox song " + n)));
    }

    private static void song(BlockEntity be, Holder<?> v) {
        NmsBlockEntityFields.setNamed(be, SONG, v == null ? null : v.unwrapKey()
                .orElseThrow(() -> new UnsupportedNmsCall("JukeboxSongPlayer#song", "only songs of the registry can be assigned")).location().toString());
        NmsBlockEntityState.remember(be, SONG, NmsBlockEntityFields.named(be, SONG), v);
    }

    // ------------------------------------------------------------------ 금고

    public static VaultServerData vaultServer(BlockEntity be) { return part(be, "vaultServer", () -> bound(be, (VaultServerData) NmsBoundBehaviors.allocate(VaultServerData.class))); }

    public static VaultSharedData vaultShared(BlockEntity be) { return part(be, "vaultShared", () -> bound(be, (VaultSharedData) NmsBoundBehaviors.allocate(VaultSharedData.class))); }

    /** 표시 아이템 회전(클라이언트만 쓴다 — 서버에서는 Paper 처럼 처음 값 0). */
    public static VaultClientData vaultClient(BlockEntity be) { return part(be, "vaultClient", () -> (VaultClientData) NmsBoundBehaviors.allocate(VaultClientData.class)); }

    private static final String CONFIG = "VaultBlockEntity#config";

    /** 금고 설정(불변 레코드): 서버 저장 꼴을 Paper 코덱으로 바꾼 값, 서버 값이 그대로면 같은 객체. */
    public static VaultConfig vaultConfig(BlockEntity be) {
        return NmsBlockEntityState.same(be, CONFIG, (NbtCompound) NmsBlockEntityFields.named(be, CONFIG), NmsBlockEntityCodecs::vaultConfig);
    }

    public static void vaultConfig(BlockEntity be, VaultConfig v) {
        NmsBlockEntityFields.setNamed(be, CONFIG, NmsBlockEntityCodecs.vaultConfig(java.util.Objects.requireNonNull(v, CONFIG)));
        NmsBlockEntityState.remember(be, CONFIG, NmsBlockEntityFields.named(be, CONFIG), v);
    }

    /** 서버 아이템 목록의 살아 있는 보기: 바꾸기는 새 내용을 서버에 넣고, 꺼낸 스택은 그 칸에 묶인다. */
    private static final class Items extends AbstractList<ItemStack> {
        private final BlockEntity be;
        private final String key;

        Items(BlockEntity be, String key) {
            this.be = be;
            this.key = key;
        }

        @SuppressWarnings("unchecked")
        private List<org.domi.furnace.api.item.ItemStack> now() { return new ArrayList<>((List<org.domi.furnace.api.item.ItemStack>) NmsBlockEntityFields.named(be, key)); }

        private void put(List<org.domi.furnace.api.item.ItemStack> l) { NmsBlockEntityFields.setNamed(be, key, l); }

        private boolean swap(int i, org.domi.furnace.api.item.ItemStack expect, org.domi.furnace.api.item.ItemStack next) {
            List<org.domi.furnace.api.item.ItemStack> l = now();
            if (i >= l.size() || !l.get(i).equals(expect)) return false;
            l.set(i, next);
            put(l);
            return true;
        }

        @Override
        public int size() { return now().size(); }

        @Override
        public ItemStack get(int i) { return ItemStack.liveContainerSlot((e, n) -> swap(i, e, n), now().get(i)); }

        @Override
        public ItemStack set(int i, ItemStack v) {
            List<org.domi.furnace.api.item.ItemStack> l = now();
            var old = l.set(i, v.furnaceValue());
            put(l);
            v.furnaceBindLive((e, n) -> swap(i, e, n));
            return ItemStack.fromFurnace(old, old.amount());
        }

        @Override
        public void add(int i, ItemStack v) {
            List<org.domi.furnace.api.item.ItemStack> l = now();
            l.add(i, v.furnaceValue());
            put(l);
            modCount++;
        }

        @Override
        public ItemStack remove(int i) {
            List<org.domi.furnace.api.item.ItemStack> l = now();
            var old = l.remove(i);
            put(l);
            modCount++;
            return ItemStack.fromFurnace(old, old.amount());
        }

        @Override
        public void clear() {
            put(List.of());
            modCount++;
        }
    }

    // ------------------------------------------------------------------ 스컬크 진동

    /** 진동 자료(감지체·비명체): 지금 오는 진동·남은 틱·후보·입자 다시 보내기가 서버 값이다. */
    public static VibrationSystem.Data vibrationData(BlockEntity be) { return part(be, "vibrationData", () -> bound(be, (VibrationSystem.Data) NmsBoundBehaviors.allocate(VibrationSystem.Data.class))); }

    /** 자료 통째 대입(Paper loadAdditional): 넣은 자료의 값을 서버에 옮긴다 — 필드가 주는 객체는 늘 서버에 묶인 보기다. */
    public static void vibrationData(BlockEntity be, VibrationSystem.Data v) {
        VibrationSystem.Data to = vibrationData(be);
        if (v == to) return;
        VibrationInfo current = v.getCurrentVibration();
        int travel = v.getTravelTimeInTicks();
        boolean reload = v.shouldReloadVibrationParticle();
        NmsBlockEntityFields.setNamed(be, "VibrationSelector#currentVibrationData", NmsBlockEntityCodecs.selector(v.getSelectionStrategy()));
        to.setCurrentVibration(current);
        to.setTravelTimeInTicks(travel);
        to.setReloadVibrationParticle(reload);
    }

    public static VibrationSystem.Listener vibrationListener(BlockEntity be) { return part(be, "vibrationListener", () -> new VibrationSystem.Listener((VibrationSystem) (Object) be)); }

    /** 감지체의 진동 사용자(Paper createVibrationUser — 보정된 감지체는 제 것을 만든다). */
    public static VibrationSystem.User sensorUser(BlockEntity be) {
        return part(be, "vibrationUser", () -> (VibrationSystem.User) call(be.getClass(), be, "createVibrationUser", new Class<?>[0]));
    }

    public static VibrationSystem.User shriekerUser(BlockEntity be) { return part(be, "vibrationUser", () -> (VibrationSystem.User) paper("SculkShriekerBlockEntity$VibrationUser", be)); }

    /** 선택기 저장 꼴 {event?, tick} → Optional&lt;Pair&lt;진동, 틱&gt;&gt;. */
    static Object candidate(NbtCompound saved) {
        if (!(saved.get("event") instanceof NbtCompound e)) return Optional.empty();
        try {
            return Optional.of(Class.forName("org.apache.commons.lang3.tuple.Pair").getMethod("of", Object.class, Object.class)
                    .invoke(null, NmsBlockEntityCodecs.vibration(e), saved.getLong("tick")));
        } catch (ReflectiveOperationException x) {
            throw new IllegalStateException(x);
        }
    }

    static NbtCompound candidate(Optional<?> v) {
        NbtCompound n = new NbtCompound().putLong("tick", -1L);
        if (v.isPresent()) {
            Map.Entry<?, ?> p = (Map.Entry<?, ?>) v.get();   // Pair 는 Map.Entry 다
            n.put("event", NmsBlockEntityCodecs.vibration((VibrationInfo) p.getKey()));
            n.putLong("tick", (Long) p.getValue());
        }
        return n;
    }

    // ------------------------------------------------------------------ 엔티티를 가리키는 칸

    private static LivingEntity living(BlockEntity be, UUID id) {
        return id != null && be.getLevel() instanceof ServerLevel l && l.getEntity(id) instanceof LivingEntity e ? e : null;
    }

    private static org.domi.furnace.api.entity.Entity handle(LivingEntity e, String key) {
        if (e == null) return null;
        org.domi.furnace.api.entity.Entity h = e.furnaceHandleOrNull();
        if (h == null) throw new UnsupportedNmsCall(key, "the entity is not in a world");
        return h;
    }

    private static final String TARGET = "ConduitBlockEntity#destroyTarget";

    /** 도관이 공격하는 생물. 사라졌거나 다른 월드로 갔으면 null(Paper 는 지워진 객체를 쥐고 있다가 다음 검사 때 비운다). */
    public static LivingEntity conduitTarget(BlockEntity be) {
        if (!NmsBlockEntityState.inWorld(be)) return (LivingEntity) be.furnaceOwn(TARGET, () -> null);
        return living(be, (UUID) NmsBlockEntityFields.named(be, TARGET));
    }

    public static void conduitTarget(BlockEntity be, LivingEntity v) {
        if (NmsBlockEntityState.inWorld(be)) NmsBlockEntityFields.setNamed(be, TARGET, handle(v, TARGET));
        else be.furnaceSetOwn(TARGET, v);
    }

    private static final String NEARBY = "BellBlockEntity#nearbyEntities";

    /** 종을 칠 때 모은 주변 생물(아직 안 모았으면 null). 살아 있는 보기라 넣고 빼면 서버 목록이 바뀐다(Paper updateEntities 가 죽은 생물을 여기서 뺀다). */
    @SuppressWarnings("unchecked")
    public static List<LivingEntity> bellNearby(BlockEntity be) {
        if (!NmsBlockEntityState.inWorld(be)) return (List<LivingEntity>) be.furnaceOwn(NEARBY, () -> null);
        return NmsBlockEntityFields.named(be, NEARBY) == null ? null : part(be, "nearbyEntities", () -> new Nearby(be));
    }

    /** 종 둘레 생물 목록: 서버 목록을 그때그때 읽고, 바꾸면 통째로 넣는다. 사라진 생물은 안 보인다. */
    private static final class Nearby extends java.util.AbstractList<LivingEntity> {
        private final BlockEntity be;

        Nearby(BlockEntity be) { this.be = be; }

        @SuppressWarnings("unchecked")
        private List<LivingEntity> now() {
            List<UUID> ids = (List<UUID>) NmsBlockEntityFields.named(be, NEARBY);
            List<LivingEntity> out = new ArrayList<>();
            if (ids != null) for (UUID id : ids) {
                LivingEntity e = living(be, id);
                if (e != null) out.add(e);
            }
            return out;
        }

        @Override
        public LivingEntity get(int i) { return now().get(i); }

        @Override
        public int size() { return now().size(); }

        @Override
        public LivingEntity set(int i, LivingEntity v) {
            List<LivingEntity> l = now();
            LivingEntity old = l.set(i, v);
            bellNearby(be, l);
            return old;
        }

        @Override
        public void add(int i, LivingEntity v) {
            List<LivingEntity> l = now();
            l.add(i, v);
            bellNearby(be, l);
            modCount++;
        }

        @Override
        public LivingEntity remove(int i) {
            List<LivingEntity> l = now();
            LivingEntity old = l.remove(i);
            bellNearby(be, l);
            modCount++;
            return old;
        }

        @Override
        public boolean removeIf(java.util.function.Predicate<? super LivingEntity> test) {
            List<LivingEntity> l = now();
            if (!l.removeIf(test)) return false;
            bellNearby(be, l);
            modCount++;
            return true;
        }

        @Override
        public void clear() {
            bellNearby(be, List.of());
            modCount++;
        }
    }

    /** 통째로 넣기: 월드에 있는 생물만 받는다. */
    public static void bellNearby(BlockEntity be, List<LivingEntity> v) {
        if (!NmsBlockEntityState.inWorld(be)) {
            be.furnaceSetOwn(NEARBY, v);
            return;
        }
        List<Object> l = v == null ? null : new ArrayList<>(v.size());
        if (v != null) for (LivingEntity e : v) l.add(handle(e, NEARBY));
        NmsBlockEntityFields.setNamed(be, NEARBY, l);
    }

    // ------------------------------------------------------------------ 양조대·창 숫자·독서대·깔때기·셜커 상자

    private static final String INGREDIENT = "BrewingStandBlockEntity#ingredient", BOTTLES = "BrewingStandBlockEntity#lastPotionCount";

    /** 양조를 시작할 때의 재료(아직 없으면 null). */
    public static Item ingredient(BlockEntity be) {
        String id = (String) NmsBlockEntityState.unsaved(be, INGREDIENT, null);
        return id == null ? null : NmsItems.get(id);
    }

    public static void ingredient(BlockEntity be, Item v) { NmsBlockEntityState.setUnsaved(be, INGREDIENT, v == null ? null : NmsBlockEntityState.itemId(v)); }

    /** 마지막으로 알린 병 세 자리(Paper 는 통째로만 바꾼다 — 읽은 배열은 사본). */
    public static boolean[] lastPotionCount(BlockEntity be) { return (boolean[]) NmsBlockEntityState.unsaved(be, BOTTLES, null); }

    public static void lastPotionCount(BlockEntity be, boolean[] v) { NmsBlockEntityState.setUnsaved(be, BOTTLES, v); }

    private static ContainerData data(BlockEntity be, String cls) { return part(be, "dataAccess", () -> (ContainerData) paper(cls, be)); }

    public static ContainerData beaconData(BlockEntity be) { return data(be, "BeaconBlockEntity$1"); }

    public static ContainerData brewingData(BlockEntity be) { return data(be, "BrewingStandBlockEntity$1"); }

    public static ContainerData lecternData(BlockEntity be) { return data(be, "LecternBlockEntity$1"); }

    /** 독서대 창이 보는 책 한 칸. */
    public static Container lecternAccess(BlockEntity be) { return part(be, "bookAccess", () -> (Container) paper("LecternBlockEntity$LecternInventory", be)); }

    /** 깔때기가 바라보는 쪽(Paper 는 블록 상태를 따로 적어 둔다 — 여기서는 늘 지금 블록 상태). */
    public static Direction hopperFacing(BlockEntity be) { return be.getBlockState().getValue(BlockStateProperties.FACING_HOPPER); }

    /** Paper setBlockState 가 새 상태의 방향을 적는 대입만 받는다. 블록과 다른 방향은 서버에 둘 곳이 없다. */
    public static void hopperFacing(BlockEntity be, Direction v) {
        if (v != hopperFacing(be)) throw new UnsupportedNmsCall("HopperBlockEntity#facing", "the facing follows the block state - change the block instead");
    }

    /** 셜커 상자 색(물들이지 않은 것은 null). 색을 받는 생성자로 만든 것은 받은 값, 그 밖은 블록의 색. */
    public static DyeColor shulkerColor(BlockEntity be) {
        return (DyeColor) be.furnaceOwn("color", () -> {
            String id = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(be.getBlockState().getBlock()).getPath();
            return id.endsWith("_shulker_box") ? DyeColor.byName(id.substring(0, id.length() - "_shulker_box".length()), null) : null;
        });
    }
}
