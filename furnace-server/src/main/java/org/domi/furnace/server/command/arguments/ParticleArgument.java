// 바닐라 1.20.1 ParticleArgument(minecraft:particle): "<입자 id>[ 공백으로 나눈 옵션]" → ParticleOptions(입자 종류의 fromCommand).
//   dust r g b scale / dust_color_transition r g b scale r g b (scale 은 0.01~4 로 죔)
//   block·block_marker·falling_dust <블록 상태> / item <아이템{nbt}> / sculk_charge roll / shriek delay / vibration x y z ticks
// AreaEffectCloud 의 "Particle" 저장 칸도 이 문법의 글자다(writeToString 으로 쓴다).
package org.domi.furnace.server.command.arguments;

import java.util.List;
import java.util.Locale;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.server.block.Blocks;
import org.domi.furnace.server.command.CommandSource;
import org.domi.furnace.server.command.brigadier.ArgumentType;
import org.domi.furnace.server.command.brigadier.CommandContext;
import org.domi.furnace.server.command.brigadier.CommandSyntaxException;
import org.domi.furnace.server.command.brigadier.DynamicCommandExceptionType;
import org.domi.furnace.server.command.brigadier.StringReader;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.net.protocol.play.ParticleOptions;
import org.domi.furnace.server.VanillaPort;

@VanillaPort("net.minecraft.commands.arguments.ParticleArgument")
public final class ParticleArgument implements ArgumentType<ParticleOptions> {

    private static final List<String> EXAMPLES = List.of("foo", "foo:bar", "particle with options");
    public static final DynamicCommandExceptionType ERROR_UNKNOWN_PARTICLE = new DynamicCommandExceptionType(id -> Text.translatable("particle.notFound", id));

    public static ParticleArgument particle() { return new ParticleArgument(); }

    public static ParticleOptions getParticle(CommandContext<CommandSource> ctx, String name) { return ctx.getArgument(name, ParticleOptions.class); }

    @Override
    public ParticleOptions parse(StringReader reader) throws CommandSyntaxException { return read(reader); }

    /** 바닐라 readParticle: id 를 읽고 종류별 옵션을 잇는다. */
    public static ParticleOptions read(StringReader reader) throws CommandSyntaxException {
        String id = ResourceLocationArgument.id().parse(reader).toString();
        if (!ParticleOptions.Registry.has(id)) throw ERROR_UNKNOWN_PARTICLE.create(id);
        switch (id) {
            case "minecraft:block", "minecraft:block_marker", "minecraft:falling_dust" -> {
                reader.expect(' ');
                return new ParticleOptions.Block(id, BlockStateArgument.parse(reader, false, false).state());
            }
            case "minecraft:dust" -> {
                float[] c = vector(reader);
                reader.expect(' ');
                return new ParticleOptions.Dust(c[0], c[1], c[2], reader.readFloat());
            }
            case "minecraft:dust_color_transition" -> {
                float[] a = vector(reader);
                reader.expect(' ');
                float scale = reader.readFloat();
                float[] b = vector(reader);
                return new ParticleOptions.DustTransition(a[0], a[1], a[2], b[0], b[1], b[2], scale);
            }
            case "minecraft:item" -> {
                reader.expect(' ');
                return new ParticleOptions.Item(ItemArgument.item().parse(reader).createItemStack(1, false));
            }
            case "minecraft:sculk_charge" -> {
                reader.expect(' ');
                return new ParticleOptions.SculkCharge(reader.readFloat());
            }
            case "minecraft:shriek" -> {
                reader.expect(' ');
                return new ParticleOptions.Shriek(reader.readInt());
            }
            case "minecraft:vibration" -> {
                reader.expect(' ');
                float x = (float) reader.readDouble();
                reader.expect(' ');
                float y = (float) reader.readDouble();
                reader.expect(' ');
                float z = (float) reader.readDouble();
                reader.expect(' ');
                int ticks = reader.readInt();
                return ParticleOptions.Vibration.toBlock(floor(x), floor(y), floor(z), ticks);
            }
            default -> { return new ParticleOptions.Simple(id); }
        }
    }

    /** 바닐라 writeToString: 옵션이 있는 종류는 "id 옵션…", 나머지는 id. */
    public static String writeToString(ParticleOptions particle) {
        String id = particle.type();
        return switch (particle) {
            case ParticleOptions.Block b -> id + " " + Blocks.get().describe(b.blockState());
            case ParticleOptions.Dust d -> String.format(Locale.ROOT, "%s %.2f %.2f %.2f %.2f", id, d.r(), d.g(), d.b(), d.scale());
            case ParticleOptions.DustTransition d -> String.format(Locale.ROOT, "%s %.2f %.2f %.2f %.2f %.2f %.2f %.2f",
                    id, d.fr(), d.fg(), d.fb(), d.scale(), d.tr(), d.tg(), d.tb());
            case ParticleOptions.Item i -> id + " " + ItemContext.name("minecraft:item", i.stack().itemId())
                    + (i.stack().tag().present() ? org.domi.furnace.server.item.Snbt.write(i.stack().tag().nbt()) : "");   // ItemInput.serialize
            case ParticleOptions.SculkCharge c -> String.format(Locale.ROOT, "%s %.2f", id, c.roll());
            case ParticleOptions.Shriek h -> String.format(Locale.ROOT, "%s %d", id, h.delay());
            case ParticleOptions.Vibration v -> String.format(Locale.ROOT, "%s %.2f %.2f %.2f %d",
                    id, v.x() + 0.5, v.y() + 0.5, v.z() + 0.5, v.arrivalTicks());
            default -> id;
        };
    }

    private static float[] vector(StringReader reader) throws CommandSyntaxException {
        reader.expect(' ');
        float x = reader.readFloat();
        reader.expect(' ');
        float y = reader.readFloat();
        reader.expect(' ');
        float z = reader.readFloat();
        return new float[] {x, y, z};
    }

    private static int floor(float v) {
        int i = (int) v;
        return v < i ? i - 1 : i;
    }

    @Override
    public <S> java.util.concurrent.CompletableFuture<org.domi.furnace.server.command.brigadier.Suggestions> listSuggestions(
            CommandContext<S> context, org.domi.furnace.server.command.brigadier.SuggestionsBuilder builder) {
        return org.domi.furnace.server.command.SharedSuggestions.suggest(ParticleOptions.Registry.names(), builder);
    }

    @Override public List<String> getExamples() { return EXAMPLES; }

    @Override public String networkId() { return "minecraft:particle"; }
}
