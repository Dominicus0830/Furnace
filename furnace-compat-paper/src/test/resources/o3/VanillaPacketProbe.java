package furnaceo3;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.game.*;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

/**
 * 패킷 바이트 정답기의 바닐라 쪽: 진짜 바닐라 1.21.1 게임 단계 코덱. 표본은 무작위 조각을 바닐라가 읽어 낸 것만 고르고, 바닐라가 다시 쓴 바이트(정본)를 돌려준다.
 * 그래서 모든 종류의 표본이 "바닐라가 실제로 만드는 바이트"다. PacketCodecShellTest 가 바닐라 jar 로 컴파일해 격리 로더에서 부른다.
 */
public final class VanillaPacketProbe {
    static StreamCodec<ByteBuf, Object> clientbound, serverbound;
    static RegistryAccess access;
    static final Map<String, Integer> CB = new HashMap<>(), SB = new HashMap<>();

    @SuppressWarnings({"unchecked", "rawtypes"})
    public static void init() {
        access = registryAccess();
        clientbound = (StreamCodec) GameProtocols.CLIENTBOUND_TEMPLATE.bind(RegistryFriendlyByteBuf.decorator(access)).codec();
        serverbound = (StreamCodec) GameProtocols.SERVERBOUND_TEMPLATE.bind(RegistryFriendlyByteBuf.decorator(access)).codec();
        GameProtocols.CLIENTBOUND_TEMPLATE.listPackets((t, id) -> CB.put(t.id().getPath(), id));
        GameProtocols.SERVERBOUND_TEMPLATE.listPackets((t, id) -> SB.put(t.id().getPath(), id));
    }

    /** 종류 이름 → 와이어 번호. */
    public static Map<String, Integer> kinds(boolean cb) { return cb ? CB : SB; }

    private static final String[] NAMES = {"minecraft:stone", "minecraft:overworld", "a:b", "minecraft:generic.armor", "minecraft:crafting_shapeless", "minecraft:pig",
        "aligned", "rollable", "minecraft:recipe/x", "hi", "", "0123456789abcdef"};

    /** 무작위 조각 줄: 작은 수·한 바이트·이름·글 컴포넌트·빈 복합 태그. 코덱이 필요한 만큼만 읽는다. */
    private static ByteBuf noise(Random r, int id) {
        ByteBuf b = Unpooled.buffer();
        net.minecraft.network.VarInt.write(b, id);
        int mode = r.nextInt(4);   // 종류마다 잘 읽히는 섞임이 달라 네 가지로
        for (int i = 0; i < 160; i++) {
            int k = r.nextInt(mode == 0 ? 3 : mode == 1 ? 6 : 10);
            switch (k) {
                case 0 -> b.writeByte(0);
                case 1 -> b.writeByte(1);
                case 2 -> b.writeByte(r.nextInt(8));
                case 3 -> b.writeByte(r.nextInt(128));
                case 4 -> b.writeByte(r.nextInt(256));
                case 5 -> b.writeShort(r.nextInt(4) * 0x4000 + r.nextInt(300));
                case 6, 7 -> net.minecraft.network.Utf8String.write(b, NAMES[r.nextInt(NAMES.length)], 256);
                case 8 -> { b.writeByte(8); b.writeShort(2); b.writeByte('h'); b.writeByte('a' + r.nextInt(26)); }
                default -> { b.writeByte(10); b.writeByte(0); }
            }
        }
        return b;
    }

    private static final Set<String> COUNT_READERS = Set.of("readCollection", "readMap", "readCount", "readWithCount");

    /**
     * 바닐라에 줄 버퍼. 바닐라는 배열·목록 길이를 읽으면 남은 바이트를 보지 않고 그만큼 자리를 잡는다 — 무작위 조각에서는 몇 GB 가 된다(러너는 메모리 부족이
     * 한 번만 나도 시험 JVM 을 끈다). 남은 바이트보다 긴 길이는 어차피 끝까지 못 읽으므로 자리를 잡기 전에 거절한다. 길이가 아닌 큰 수는 그대로 둔다.
     */
    private static final class Frame extends io.netty.buffer.UnpooledHeapByteBuf {
        private int highBits;   // 잇달아 읽은 이어짐 비트(VarInt) 수

        Frame(byte[] bytes) { super(io.netty.buffer.UnpooledByteBufAllocator.DEFAULT, bytes, bytes.length); }

        @Override public int readInt() {
            int v = super.readInt();
            if (v > readableBytes() && calledBy(f -> f.getClassName().startsWith("net.minecraft.nbt.") && f.getClassName().contains("Tag"))) throw new io.netty.handler.codec.DecoderException("length " + v);
            return v;
        }

        @Override public byte readByte() {
            byte b = super.readByte();
            highBits = b < 0 ? highBits + 1 : 0;
            if (highBits >= 3 && calledBy(f -> COUNT_READERS.contains(f.getMethodName()))) throw new io.netty.handler.codec.DecoderException("count");
            return b;
        }

        /** 부른 쪽 가까이(버퍼·스트림 감싸개를 지나)에 그 자리가 있나. */
        private static boolean calledBy(java.util.function.Predicate<StackWalker.StackFrame> at) {
            return StackWalker.getInstance().walk(st -> st.skip(2).limit(9).anyMatch(at));
        }
    }

    /** 바닐라가 읽어 다시 쓴 바이트(번호 포함). 못 읽거나 두 번째에 달라지면 null. */
    public static byte[] canon(boolean cb, byte[] frame) {
        StreamCodec<ByteBuf, Object> c = cb ? clientbound : serverbound;
        try {
            ByteBuf out = Unpooled.buffer();
            c.encode(out, c.decode(new Frame(frame)));
            return ByteBufUtil.getBytes(out);
        } catch (Throwable t) {
            return null;
        }
    }

    /** 이 조각을 읽고 남기는 바이트 수(못 읽으면 -1). 본문 뒤에 군더더기가 붙은 패킷을 가려낼 수 있나 본다. */
    public static int left(boolean cb, byte[] frame) {
        try {
            ByteBuf in = new Frame(frame);
            (cb ? clientbound : serverbound).decode(in);
            return in.readableBytes();
        } catch (Throwable t) {
            return -1;
        }
    }

    public static List<byte[]> samples(boolean cb, int id, int want, int tries, long seed) {
        Random r = new Random(seed);
        Set<String> seen = new LinkedHashSet<>();
        List<byte[]> out = new ArrayList<>();
        for (int i = 0; i < tries && out.size() < want; i++) {
            byte[] a = canon(cb, ByteBufUtil.getBytes(noise(r, id)));
            if (a == null || !seen.add(ByteBufUtil.hexDump(a))) continue;
            byte[] again = canon(cb, a);
            if (again == null || !java.util.Arrays.equals(a, again)) continue;
            out.add(a);
        }
        return out;
    }

    /** 무작위 조각으로는 거의 안 나오는 종류: 바닐라 객체나 바닐라 버퍼로 하나씩 만든 것. 이름 → 프레임들(모두 {@link #canon} 을 거친다). */
    public static Map<String, List<byte[]>> made() {
        Map<String, List<byte[]>> out = new java.util.TreeMap<>();
        Component hi = Component.literal("hi").withStyle(net.minecraft.ChatFormatting.RED), tr = Component.translatable("item.minecraft.stone", Component.literal("x"));
        for (Component c : List.of(hi, tr, Component.literal("a").append(tr).append(hi), Component.empty())) {
            send(out, true, "tab_list", new ClientboundTabListPacket(c, tr));
            send(out, true, "player_combat_kill", new ClientboundPlayerCombatKillPacket(7, c));
            send(out, true, "open_screen", new ClientboundOpenScreenPacket(3, net.minecraft.world.inventory.MenuType.GENERIC_9x3, c));
            send(out, true, "system_chat", new ClientboundSystemChatPacket(c, true));
            raw(out, true, "disguised_chat", b -> { text(b, c); b.writeVarInt(1); text(b, hi); b.writeBoolean(false); });
            raw(out, true, "disguised_chat", b -> { text(b, c); b.writeVarInt(2); text(b, hi); b.writeBoolean(true); text(b, tr); });
            data(out, EntityDataSerializers.COMPONENT, c);
            data(out, EntityDataSerializers.OPTIONAL_COMPONENT, java.util.Optional.of(c));
        }
        UUID id = new UUID(1, 2);
        for (boolean signed : new boolean[] {false, true}) {
            for (boolean unsigned : new boolean[] {false, true}) {
                raw(out, true, "player_chat", b -> {
                    b.writeUUID(id); b.writeVarInt(4); b.writeBoolean(signed); if (signed) b.writeBytes(new byte[256]);
                    b.writeUtf("hello", 256); b.writeLong(1000); b.writeLong(-5);
                    b.writeVarInt(signed ? 2 : 0); if (signed) { b.writeVarInt(0); b.writeBytes(new byte[256]); b.writeVarInt(6); }
                    b.writeBoolean(unsigned); if (unsigned) text(b, tr);
                    b.writeVarInt(signed ? 1 : 0); b.writeVarInt(1); text(b, hi); b.writeBoolean(false);
                });
            }
        }
        CompoundTag tag = new CompoundTag();
        tag.putString("id", "minecraft:chest");
        tag.putIntArray("v", new int[] {1, 2, 3});
        raw(out, true, "block_entity_data", b -> { b.writeBlockPos(new BlockPos(1, -60, 3)); b.writeVarInt(1); b.writeNbt(tag); });
        raw(out, true, "level_chunk_with_light", b -> {
            b.writeInt(3); b.writeInt(-4); b.writeNbt(new CompoundTag()); b.writeByteArray(new byte[24 * 8]);
            b.writeVarInt(1); b.writeByte(0x12); b.writeShort(-60); b.writeVarInt(1); b.writeNbt(tag);
            java.util.BitSet one = new java.util.BitSet(); one.set(2);
            b.writeBitSet(one); b.writeBitSet(new java.util.BitSet()); b.writeBitSet(new java.util.BitSet()); b.writeBitSet(one);
            b.writeVarInt(1); b.writeByteArray(new byte[2048]); b.writeVarInt(0);
        });
        raw(out, true, "light_update", b -> {
            java.util.BitSet one = new java.util.BitSet(); one.set(2);
            b.writeVarInt(3); b.writeVarInt(-4); b.writeBitSet(one); b.writeBitSet(new java.util.BitSet()); b.writeBitSet(new java.util.BitSet()); b.writeBitSet(one);
            b.writeVarInt(1); b.writeByteArray(new byte[2048]); b.writeVarInt(0);
        });
        try {
            var key = net.minecraft.util.Crypt.generateKeyPair().getPublic().getEncoded();
            raw(out, false, "chat_session_update", b -> { b.writeUUID(id); b.writeLong(1_700_000_000_000L); b.writeByteArray(key); b.writeByteArray(new byte[512]); });
        } catch (net.minecraft.util.CryptException e) {
            throw new IllegalStateException(e);
        }
        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        sword.setDamageValue(5);
        sword.set(DataComponents.CUSTOM_NAME, tr);
        sword.set(DataComponents.LORE, new net.minecraft.world.item.component.ItemLore(List.of(hi)));
        ItemStack stones = new ItemStack(Items.STONE, 64);
        for (ItemStack s : List.of(sword, stones, ItemStack.EMPTY)) {
            send(out, true, "container_set_slot", new ClientboundContainerSetSlotPacket(1, 2, 3, s));
            send(out, true, "set_equipment", new ClientboundSetEquipmentPacket(9, List.of(com.mojang.datafixers.util.Pair.of(EquipmentSlot.HEAD, s), com.mojang.datafixers.util.Pair.of(EquipmentSlot.MAINHAND, stones))));
            data(out, EntityDataSerializers.ITEM_STACK, s);
        }
        data(out, EntityDataSerializers.BYTE, (byte) 0x20);
        data(out, EntityDataSerializers.INT, 300);
        data(out, EntityDataSerializers.LONG, 1L << 40);
        data(out, EntityDataSerializers.FLOAT, 1.5F);
        data(out, EntityDataSerializers.STRING, "abc");
        data(out, EntityDataSerializers.OPTIONAL_COMPONENT, java.util.Optional.<Component>empty());
        data(out, EntityDataSerializers.BLOCK_STATE, Blocks.OAK_STAIRS.defaultBlockState());
        data(out, EntityDataSerializers.OPTIONAL_BLOCK_STATE, java.util.Optional.of(Blocks.STONE.defaultBlockState()));
        data(out, EntityDataSerializers.BOOLEAN, true);
        data(out, EntityDataSerializers.ROTATIONS, new net.minecraft.core.Rotations(1, 2, 3));
        data(out, EntityDataSerializers.BLOCK_POS, new BlockPos(1, 2, 3));
        data(out, EntityDataSerializers.OPTIONAL_BLOCK_POS, java.util.Optional.of(new BlockPos(1, 2, 3)));
        data(out, EntityDataSerializers.DIRECTION, net.minecraft.core.Direction.EAST);
        data(out, EntityDataSerializers.OPTIONAL_UUID, java.util.Optional.of(id));
        data(out, EntityDataSerializers.COMPOUND_TAG, tag);
        data(out, EntityDataSerializers.OPTIONAL_UNSIGNED_INT, java.util.OptionalInt.of(4));
        data(out, EntityDataSerializers.POSE, net.minecraft.world.entity.Pose.CROUCHING);
        data(out, EntityDataSerializers.VECTOR3, new org.joml.Vector3f(1, 2, 3));
        data(out, EntityDataSerializers.QUATERNION, new org.joml.Quaternionf(0, 0, 0, 1));
        data(out, EntityDataSerializers.VILLAGER_DATA, new net.minecraft.world.entity.npc.VillagerData(net.minecraft.world.entity.npc.VillagerType.PLAINS, net.minecraft.world.entity.npc.VillagerProfession.FARMER, 2));
        for (ParticleOptions p : particles(stones)) {
            data(out, EntityDataSerializers.PARTICLE, p);
            data(out, EntityDataSerializers.PARTICLES, List.of(p, ParticleTypes.FLAME));
            send(out, true, "level_particles", new ClientboundLevelParticlesPacket(p, true, 1, 2, 3, 0.1F, 0.2F, 0.3F, 0.5F, 7));
            send(out, true, "explode", new ClientboundExplodePacket(1, 2, 3, 4, List.of(new BlockPos(1, 2, 3)), null, net.minecraft.world.level.Explosion.BlockInteraction.DESTROY, p, ParticleTypes.EXPLOSION, net.minecraft.sounds.SoundEvents.GENERIC_EXPLODE));
        }
        var bar = new net.minecraft.server.level.ServerBossEvent(tr, net.minecraft.world.BossEvent.BossBarColor.GREEN, net.minecraft.world.BossEvent.BossBarOverlay.NOTCHED_10);
        bar.setDarkenScreen(true);
        bar.setProgress(0.25F);
        for (var p : List.of(ClientboundBossEventPacket.createAddPacket(bar), ClientboundBossEventPacket.createRemovePacket(id), ClientboundBossEventPacket.createUpdateNamePacket(bar),
                ClientboundBossEventPacket.createUpdateProgressPacket(bar), ClientboundBossEventPacket.createUpdatePropertiesPacket(bar), ClientboundBossEventPacket.createUpdateStylePacket(bar))) send(out, true, "boss_event", p);
        var tree = new com.mojang.brigadier.CommandDispatcher<net.minecraft.commands.SharedSuggestionProvider>();
        com.mojang.brigadier.builder.LiteralArgumentBuilder<net.minecraft.commands.SharedSuggestionProvider> give = com.mojang.brigadier.builder.LiteralArgumentBuilder.literal("give");
        tree.register(give.then(com.mojang.brigadier.builder.RequiredArgumentBuilder.<net.minecraft.commands.SharedSuggestionProvider, net.minecraft.commands.arguments.selector.EntitySelector>argument("who", net.minecraft.commands.arguments.EntityArgument.players())
                .then(com.mojang.brigadier.builder.RequiredArgumentBuilder.<net.minecraft.commands.SharedSuggestionProvider, Integer>argument("n", com.mojang.brigadier.arguments.IntegerArgumentType.integer(1, 99)).executes(x -> 1))));
        send(out, true, "commands", new ClientboundCommandsPacket(tree.getRoot()));
        return out;
    }

    private static List<ParticleOptions> particles(ItemStack item) {
        return List.of(ParticleTypes.FLAME, new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, Blocks.STONE.defaultBlockState()),
                new net.minecraft.core.particles.DustParticleOptions(new org.joml.Vector3f(1, 0.5F, 0), 2), new net.minecraft.core.particles.ItemParticleOption(ParticleTypes.ITEM, item),
                new net.minecraft.core.particles.DustColorTransitionOptions(new org.joml.Vector3f(1, 0, 0), new org.joml.Vector3f(0, 0, 1), 1),
                net.minecraft.core.particles.ColorParticleOption.create(ParticleTypes.ENTITY_EFFECT, 0x80FF0000), new net.minecraft.core.particles.SculkChargeParticleOptions(0.5F),
                new net.minecraft.core.particles.ShriekParticleOption(4),
                new net.minecraft.core.particles.VibrationParticleOption(new net.minecraft.world.level.gameevent.BlockPositionSource(new BlockPos(1, 2, 3)), 20));
    }

    private static <T> void data(Map<String, List<byte[]>> out, net.minecraft.network.syncher.EntityDataSerializer<T> kind, T value) {
        send(out, true, "set_entity_data", new ClientboundSetEntityDataPacket(5, List.of(new net.minecraft.network.syncher.SynchedEntityData.DataValue<>(4, kind, value))));
    }

    private static void text(RegistryFriendlyByteBuf b, Component c) { net.minecraft.network.chat.ComponentSerialization.TRUSTED_STREAM_CODEC.encode(b, c); }

    private static void send(Map<String, List<byte[]>> out, boolean cb, String name, Object packet) {
        ByteBuf b = Unpooled.buffer();
        (cb ? clientbound : serverbound).encode(b, packet);
        add(out, cb, name, ByteBufUtil.getBytes(b));
    }

    private static void raw(Map<String, List<byte[]>> out, boolean cb, String name, java.util.function.Consumer<RegistryFriendlyByteBuf> body) {
        RegistryFriendlyByteBuf b = new RegistryFriendlyByteBuf(Unpooled.buffer(), access);
        b.writeVarInt((cb ? CB : SB).get(name));
        body.accept(b);
        add(out, cb, name, ByteBufUtil.getBytes(b));
    }

    private static void add(Map<String, List<byte[]>> out, boolean cb, String name, byte[] frame) {
        byte[] c = canon(cb, frame);
        if (c == null || !java.util.Arrays.equals(c, frame)) throw new IllegalStateException("vanilla does not write this " + name + " frame back: " + ByteBufUtil.hexDump(frame));
        out.computeIfAbsent(name, k -> new ArrayList<>()).add(frame);
    }

    /** VanillaEntityProbe 와 같다: 코드에 박힌 레지스트리 + 데이터 팩 레지스트리(바닐라 데이터 생성 값). */
    @SuppressWarnings({"unchecked", "rawtypes"})
    static RegistryAccess registryAccess() {
        var lookup = VanillaRegistries.createLookup();
        Map<ResourceKey<?>, Registry<?>> data = new HashMap<>();
        lookup.listRegistries().forEach(k -> {
            ResourceKey key = k;
            if (BuiltInRegistries.REGISTRY.containsKey(key.location())) return;
            net.minecraft.core.HolderLookup.RegistryLookup rl = lookup.lookupOrThrow(key);
            MappedRegistry r = new MappedRegistry(key, com.mojang.serialization.Lifecycle.stable());
            // 실제 서버는 데이터 팩에서 이름 순으로 올린다 — 번호가 그 순서다
            rl.listElements().sorted(java.util.Comparator.comparing((Object ref) -> ((Holder.Reference<?>) ref).key().location()))
                    .forEach(ref -> Registry.register(r, ((Holder.Reference) ref).key(), ((Holder.Reference) ref).value()));
            data.put(key, r.freeze());
        });
        List<Registry<?>> all = new ArrayList<>(data.values());
        for (Registry<?> r : BuiltInRegistries.REGISTRY) if (!data.containsKey(r.key())) all.add(r);
        return new RegistryAccess.ImmutableRegistryAccess(all).freeze();
    }
}
