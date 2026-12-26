package net.minecraft.core.particles;

import net.minecraft.world.item.ItemStack;

/** 아이템 입자(Mojang 이름 shim). 바닐라처럼 스택을 복사하지 않는다. */
public class ItemParticleOption implements ParticleOptions {

    public static final ParticleOptions.Deserializer<ItemParticleOption> DESERIALIZER = new ParticleOptions.Deserializer<>() {
        @Override
        public ItemParticleOption fromCommand(ParticleType<ItemParticleOption> type, com.mojang.brigadier.StringReader reader) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
            reader.expect(' ');
            var parsed = net.minecraft.commands.arguments.item.ItemParser.parseForItem(net.minecraft.core.registries.BuiltInRegistries.ITEM.asLookup(), reader);
            return new ItemParticleOption(type, new net.minecraft.commands.arguments.item.ItemInput(parsed.item(), parsed.nbt()).createItemStack(1, false));
        }

        @Override
        public ItemParticleOption fromNetwork(ParticleType<ItemParticleOption> type, net.minecraft.network.FriendlyByteBuf buf) {
            return new ItemParticleOption(type, buf.readItem());
        }
    };

    private final ParticleType<ItemParticleOption> kind;
    private final ItemStack stack;

    public ItemParticleOption(ParticleType<ItemParticleOption> type, ItemStack itemStack) {
        if (itemStack.isEmpty()) throw new IllegalArgumentException("Empty stacks are not allowed");
        this.kind = type;
        this.stack = itemStack;
    }

    @Override
    public ParticleType<ItemParticleOption> getType() { return kind; }

    public ItemStack getItem() { return stack; }

    @Override
    public void writeToNetwork(net.minecraft.network.FriendlyByteBuf buf) { buf.writeItem(stack); }

    @Override
    public String writeToString() { return net.minecraft.core.registries.BuiltInRegistries.PARTICLE_TYPE.getKey(getType()) + " " + new net.minecraft.commands.arguments.item.ItemInput(stack.getItemHolder(), stack.getTag()).serialize(); }
}
