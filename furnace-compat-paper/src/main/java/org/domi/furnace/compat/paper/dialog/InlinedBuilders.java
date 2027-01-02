package org.domi.furnace.compat.paper.dialog;

import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.registry.RegistryBuilderFactory;
import io.papermc.paper.registry.TypedKey;
import io.papermc.paper.registry.data.InlinedRegistryBuilderProvider;
import io.papermc.paper.registry.data.InstrumentRegistryEntry;
import io.papermc.paper.registry.data.PaintingVariantRegistryEntry;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.DialogRegistryEntry;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import io.papermc.paper.registry.set.RegistryValueSetBuilder;
import java.util.function.Consumer;
import org.bukkit.Art;
import org.bukkit.MusicInstrument;
import org.bukkit.craftbukkit.CraftDialog;
import org.domi.furnace.api.nbt.NbtCompound;

/** Paper {@code InlinedRegistryBuilderProvider}: 지금은 대화 창만 만든다. */
public final class InlinedBuilders implements InlinedRegistryBuilderProvider {

    private static final class DialogEntry implements DialogRegistryEntry.Builder {
        private DialogBase base;
        private DialogType type;

        @Override public DialogBase base() { return base; }
        @Override public DialogType type() { return type; }
        @Override public DialogRegistryEntry.Builder base(DialogBase v) { base = v; return this; }
        @Override public DialogRegistryEntry.Builder type(DialogType v) { type = v; return this; }

        @Override
        public RegistryValueSetBuilder<Dialog, DialogRegistryEntry.Builder> registryValueSet() {
            throw new UnsupportedOperationException("Inlined dialog sets are not supported yet");
        }

        Dialog build() {
            if (base == null) throw new IllegalStateException("base must be set");
            if (type == null) throw new IllegalStateException("type must be set");
            NbtCompound out = new NbtCompound();
            ((DialogProvider.Base) base).write(out);
            DialogProvider.write(type, out);
            return new CraftDialog(out);
        }
    }

    @Override
    public Dialog createDialog(Consumer<RegistryBuilderFactory<Dialog, ? extends DialogRegistryEntry.Builder>> value) {
        DialogEntry[] made = new DialogEntry[1];
        value.accept(new RegistryBuilderFactory<Dialog, DialogRegistryEntry.Builder>() {
            @Override
            public DialogRegistryEntry.Builder empty() {
                if (made[0] != null) throw new IllegalStateException("Already created a builder");
                return made[0] = new DialogEntry();
            }

            @Override
            public DialogRegistryEntry.Builder copyFrom(TypedKey<Dialog> key) {
                throw new UnsupportedOperationException("Copying a registered dialog is not supported yet");
            }
        });
        if (made[0] == null) throw new IllegalStateException("No builder was created");
        return made[0].build();
    }

    @Override
    public Art createPaintingVariant(Consumer<RegistryBuilderFactory<Art, ? extends PaintingVariantRegistryEntry.Builder>> value) {
        throw new UnsupportedOperationException("Inlined painting variants are not supported yet");
    }

    @Override
    public MusicInstrument createInstrument(Consumer<RegistryBuilderFactory<MusicInstrument, ? extends InstrumentRegistryEntry.Builder>> value) {
        throw new UnsupportedOperationException("Inlined instruments are not supported yet");
    }
}
