package org.domi.furnace.compat.command;

import com.mojang.brigadier.Message;
import io.papermc.paper.command.brigadier.MessageComponentSerializer;
import net.kyori.adventure.text.Component;
import org.domi.furnace.compat.paper.AdventureBridge;

/**
 * Paper MessageComponentSerializerImpl: 글 → 바닐라 글(Brigadier 메시지), 메시지 → 바닐라 글(ComponentUtils.fromMessage: 바닐라 글이면 그대로,
 * 아니면 getString() 글자 그대로) → Adventure. 이 shim 의 바닐라 글은 Message 를 잇지 않아 NmsBrigadier 메시지로 감싼다.
 */
public final class MessageComponentSerializerImpl implements MessageComponentSerializer {

    @Override
    public Component deserialize(Message input) {
        return AdventureBridge.component(BrigadierCommands.text(input));
    }

    @Override
    public Message serialize(Component component) {
        return org.domi.furnace.compat.nms.NmsBrigadier.message(net.minecraft.network.chat.Component.fromFurnace(AdventureBridge.text(component)));
    }
}
