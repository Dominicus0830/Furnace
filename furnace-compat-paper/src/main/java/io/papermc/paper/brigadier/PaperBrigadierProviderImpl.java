package io.papermc.paper.brigadier;

import com.mojang.brigadier.Message;
import io.papermc.paper.adventure.PaperAdventure;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.ComponentLike;

/** Paper PaperBrigadierProviderImpl: Brigadier Message ↔ Adventure 글. 서버가 뜰 때 한 번 {@link #install()} 한다. */
public enum PaperBrigadierProviderImpl implements PaperBrigadierProvider {
    INSTANCE;

    public static void install() { PaperBrigadierProvider.initialize(INSTANCE); }

    @Override
    public Message message(final ComponentLike componentLike) {
        return PaperAdventure.asVanilla(componentLike.asComponent());
    }

    @Override
    public Component componentFromMessage(final Message message) {
        return message instanceof net.minecraft.network.chat.Component vanilla ? PaperAdventure.asAdventure(vanilla) : Component.text(message.getString());
    }
}
