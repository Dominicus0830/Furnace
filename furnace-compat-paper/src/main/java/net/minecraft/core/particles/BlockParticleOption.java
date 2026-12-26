package net.minecraft.core.particles;

import net.minecraft.world.level.block.state.BlockState;

/** 블록 상태를 갖는 입자(Mojang 이름 shim): block·block_marker·falling_dust·dust_pillar. */
public class BlockParticleOption implements ParticleOptions {

    public static final ParticleOptions.Deserializer<BlockParticleOption> DESERIALIZER = new ParticleOptions.Deserializer<>() {
        @Override
        public BlockParticleOption fromCommand(ParticleType<BlockParticleOption> type, com.mojang.brigadier.StringReader reader) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
            reader.expect(' ');
            return new BlockParticleOption(type, net.minecraft.commands.arguments.blocks.BlockStateParser.parseForBlock(
                    net.minecraft.core.registries.BuiltInRegistries.BLOCK.asLookup(), reader, false).blockState());
        }

        @Override
        public BlockParticleOption fromNetwork(ParticleType<BlockParticleOption> type, net.minecraft.network.FriendlyByteBuf buf) {
            return new BlockParticleOption(type, (BlockState) net.minecraft.world.level.block.Block.BLOCK_STATE_REGISTRY.byId(buf.readVarInt()));
        }
    };

    private final ParticleType<BlockParticleOption> kind;
    private final BlockState block;

    public BlockParticleOption(ParticleType<BlockParticleOption> type, BlockState state) {
        this.kind = type;
        this.block = state;
    }

    @Override
    public ParticleType<BlockParticleOption> getType() { return kind; }

    public BlockState getState() { return block; }

    @Override
    public void writeToNetwork(net.minecraft.network.FriendlyByteBuf buf) { buf.writeVarInt(block.furnaceStateId()); }

    @Override
    public String writeToString() { return net.minecraft.core.registries.BuiltInRegistries.PARTICLE_TYPE.getKey(getType()) + " " + net.minecraft.commands.arguments.blocks.BlockStateParser.serialize(block); }
}
