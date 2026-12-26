package furnacetools;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.PrintStream;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.advancements.critereon.BlockPredicate;
import net.minecraft.advancements.critereon.DamagePredicate;
import net.minecraft.advancements.critereon.DamageSourcePredicate;
import net.minecraft.advancements.critereon.DeserializationContext;
import net.minecraft.advancements.critereon.DistancePredicate;
import net.minecraft.advancements.critereon.EntityPredicate;
import net.minecraft.advancements.critereon.FluidPredicate;
import net.minecraft.advancements.critereon.ItemPredicate;
import net.minecraft.advancements.critereon.LightPredicate;
import net.minecraft.advancements.critereon.LocationPredicate;
import net.minecraft.advancements.critereon.MinMaxBounds;
import net.minecraft.advancements.critereon.MobEffectsPredicate;
import net.minecraft.advancements.critereon.NbtPredicate;
import net.minecraft.advancements.critereon.StatePropertiesPredicate;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.ServerPacksSource;
import net.minecraft.server.packs.resources.MultiPackResourceManager;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.dimension.BuiltinDimensionTypes;
import net.minecraft.world.level.storage.loot.LootDataManager;
import net.minecraft.world.phys.Vec3;

/**
 * 발전 과제 조건(critereon 묶음) 대조용 정답. 인자: <출력>. 입력은 시험 자료 advancement/criteria-samples.txt(견줄 틀과 값, 손으로 정한 것).
 *
 * <p>줄 종류: "P 종류 틀 비트"(값마다 읽으면 1, 던지면 0), "M 종류 조건 비트"(견줄 것마다 맞으면 1, 틀리면 0, 던지면 !, 조건을 못 읽으면 줄 전체가 reject),
 * 상태 조건은 그 블록의 상태를 등록 순서로 하나씩.
 */
public class ExportCriteriaOracle {
    private interface Reader { Object read(JsonElement e) throws Exception; }

    private static DeserializationContext context;

    public static void main(String[] a) throws Exception {
        Vanilla.boot();
        context = new DeserializationContext(new ResourceLocation("furnace", "sample"), new LootDataManager());
        var rm = new MultiPackResourceManager(PackType.SERVER_DATA, List.of(new ServerPacksSource().getVanillaPack()));
        EntityLab.bind(BuiltInRegistries.ITEM, rm);
        EntityLab.bind(BuiltInRegistries.BLOCK, rm);
        EntityLab.bind(BuiltInRegistries.FLUID, rm);
        EntityLab.bind(BuiltInRegistries.ENTITY_TYPE, rm);
        Level level = emptyLevel();
        ServerPlayer player = (ServerPlayer) unsafe().allocateInstance(ServerPlayer.class);
        EntityLab.put(unsafe(), player, Entity.class, "level", level);
        EntityLab.put(unsafe(), player, Entity.class, "position", Vec3.ZERO);

        List<String[]> lines = new ArrayList<>();
        for (String l : Files.readAllLines(Vanilla.repo().resolve("furnace-server/src/test/resources/advancement/criteria-samples.txt"))) {
            if (!l.isBlank() && !l.startsWith("#")) lines.add(l.split("\t", 3));
        }
        List<String> values = of(lines, "v");
        PrintStream out = new PrintStream(new java.io.FileOutputStream(a[0]), false, "UTF-8");
        out.println("# 자동 생성(ExportCriteriaOracle, 바닐라 " + Vanilla.mc() + "): 발전 과제 조건 읽기·견주기 정답");
        for (String[] l : lines) {
            if (!l[0].equals("k")) continue;
            StringBuilder bits = new StringBuilder();
            for (String v : values) bits.append(accepts(l[1], l[2].replace("$", v)) ? '1' : '0');
            out.println("P\t" + l[1] + "\t" + l[2] + "\t" + bits);
        }

        List<ItemStack> stacks = new ArrayList<>();
        for (String s : of(lines, "s")) {
            String[] p = s.split(" ", 3);
            ItemStack st = new ItemStack(BuiltInRegistries.ITEM.get(new ResourceLocation(p[0])), Integer.parseInt(p[1]));
            CompoundTag t = TagParser.parseTag(p[2]);
            if (!t.isEmpty()) st.setTag(t);
            stacks.add(st);
        }
        List<Map<MobEffect, MobEffectInstance>> effects = new ArrayList<>();
        for (String s : of(lines, "f")) {
            Map<MobEffect, MobEffectInstance> m = new HashMap<>();
            for (String x : s.isEmpty() ? new String[0] : s.split(";")) {
                String[] p = x.split(" ");
                MobEffect e = BuiltInRegistries.MOB_EFFECT.get(new ResourceLocation(p[0]));
                m.put(e, new MobEffectInstance(e, Integer.parseInt(p[2]), Integer.parseInt(p[1]), Boolean.parseBoolean(p[3]), Boolean.parseBoolean(p[4])));
            }
            effects.add(m);
        }
        List<Entity> entities = new ArrayList<>();
        for (String s : of(lines, "e")) {
            String[] p = s.split(" ", 2);
            Entity e = EntityLab.create(BuiltInRegistries.ENTITY_TYPE.get(new ResourceLocation(p[0])), level);
            e.load(TagParser.parseTag(p[1]));
            entities.add(e);
        }
        for (String[] l : lines) {
            if (!l[0].equals("m")) continue;
            String bits;
            try {
                JsonElement json = JsonParser.parseString(l[2]);
                bits = switch (l[1].split(":", 2)[0]) {
                    case "ints" -> { var p = MinMaxBounds.Ints.fromJson(json); yield bits(of(lines, "i"), x -> p.matches(Integer.parseInt(x))); }
                    case "doubles" -> { var p = MinMaxBounds.Doubles.fromJson(json); yield bits(of(lines, "d"), x -> p.matches(Double.parseDouble(x))); }
                    case "doubles_sqr" -> { var p = MinMaxBounds.Doubles.fromJson(json); yield bits(of(lines, "d"), x -> p.matchesSqr(Double.parseDouble(x))); }
                    case "item" -> { var p = ItemPredicate.fromJson(json); yield bits(stacks, p::matches); }
                    case "damage" -> {
                        var p = DamagePredicate.fromJson(json);
                        yield bits(of(lines, "h"), x -> {
                            String[] n = x.split(" ");
                            return p.matches(player, level.damageSources().generic(), Float.parseFloat(n[0]), Float.parseFloat(n[1]), Boolean.parseBoolean(n[2]));
                        });
                    }
                    case "distance" -> {
                        var p = DistancePredicate.fromJson(json);
                        yield bits(of(lines, "x"), x -> {
                            String[] n = x.split(" ");
                            double[] d = new double[6];
                            for (int i = 0; i < 6; i++) d[i] = Double.parseDouble(n[i]);
                            return p.matches(d[0], d[1], d[2], d[3], d[4], d[5]);
                        });
                    }
                    case "effects" -> { var p = MobEffectsPredicate.fromJson(json); yield bits(effects, p::matches); }
                    case "state" -> {
                        Block b = BuiltInRegistries.BLOCK.get(new ResourceLocation(l[1].substring(6)));
                        var p = StatePropertiesPredicate.fromJson(json);
                        p.checkState(b.getStateDefinition(), x -> { throw new IllegalArgumentException(x); });
                        yield bits(b.getStateDefinition().getPossibleStates(), (BlockState s) -> p.matches(s));
                    }
                    case "entity" -> { var p = EntityPredicate.fromJson(json); yield bits(entities, e -> p.matches((ServerLevel) level, null, e)); }
                    default -> throw new Error("모르는 종류 " + l[1]);
                };
            } catch (RuntimeException e) {
                bits = "reject";
            }
            out.println("M\t" + l[1] + "\t" + l[2] + "\t" + bits);
        }
        out.flush();
        if (out.checkError()) throw new IllegalStateException("출력 실패");
        System.exit(0);
    }

    /** 읽힌 청크가 하나도 없는 오버월드. 위치 조건은 청크가 읽혔는지부터 묻는다. */
    private static Level emptyLevel() throws Exception {
        var access = EntityLab.registryAccess();
        Level level = EntityLab.fakeLevel(access);
        var u = unsafe();
        EntityLab.put(u, level, Level.class, "dimensionTypeRegistration",
                access.registryOrThrow(Registries.DIMENSION_TYPE).getHolderOrThrow(BuiltinDimensionTypes.OVERWORLD));
        EntityLab.put(u, level, Level.class, "dimension", Level.OVERWORLD);
        EntityLab.put(u, level, ServerLevel.class, "chunkSource", u.allocateInstance(NoChunks.class));
        return level;
    }

    private static sun.misc.Unsafe unsafe() throws Exception {
        var f = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
        f.setAccessible(true);
        return (sun.misc.Unsafe) f.get(null);
    }

    private static final class NoChunks extends ServerChunkCache {
        private NoChunks() {
            super(null, null, null, null, null, null, 0, 0, false, null, null, null);
        }

        @Override
        public boolean hasChunk(int x, int z) {
            return false;
        }
    }

    private static List<String> of(List<String[]> lines, String kind) {
        List<String> r = new ArrayList<>();
        for (String[] l : lines) if (l[0].equals(kind)) r.add(l[1]);
        return r;
    }

    private static <T> String bits(List<T> of, Predicate<T> test) {
        StringBuilder b = new StringBuilder();
        for (T t : of) {
            try {
                b.append(test.test(t) ? '1' : '0');
            } catch (RuntimeException e) {
                b.append('!');
            }
        }
        return b.toString();
    }

    private static boolean accepts(String kind, String json) {
        JsonElement e = JsonParser.parseString(json);
        Reader r = switch (kind) {
            case "ints" -> MinMaxBounds.Ints::fromJson;
            case "doubles" -> MinMaxBounds.Doubles::fromJson;
            case "nbt" -> NbtPredicate::fromJson;
            case "light" -> LightPredicate::fromJson;
            case "block" -> BlockPredicate::fromJson;
            case "fluid" -> FluidPredicate::fromJson;
            case "location" -> LocationPredicate::fromJson;
            case "distance" -> DistancePredicate::fromJson;
            case "damage" -> DamagePredicate::fromJson;
            case "damage_source" -> DamageSourcePredicate::fromJson;
            case "item" -> ItemPredicate::fromJson;
            case "items" -> ItemPredicate::fromJsonArray;
            case "effects" -> MobEffectsPredicate::fromJson;
            case "state" -> StatePropertiesPredicate::fromJson;
            case "entity" -> EntityPredicate::fromJson;
            default -> {
                var t = CriteriaTriggers.getCriterion(new ResourceLocation(kind));
                if (t == null) throw new Error("모르는 조건 종류 " + kind);
                yield x -> t.createInstance((JsonObject) x, context);
            }
        };
        try {
            r.read(e);
            return true;
        } catch (Exception x) {
            return false;
        }
    }
}
