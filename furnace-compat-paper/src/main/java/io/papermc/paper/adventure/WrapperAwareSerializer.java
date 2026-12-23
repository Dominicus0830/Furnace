package io.papermc.paper.adventure;

import java.util.function.Supplier;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.ComponentSerializer;
import net.minecraft.resources.RegistryOps;

/** Paper WrapperAwareSerializer: 어드벤처 글 ↔ NMS 글. Paper 는 두 쪽 코덱을 자바 값 형식으로 잇고, 여기선 {@link PaperAdventure} 가 바로 옮긴다(등록표 값도 거기서 찾아 넘겨받은 형식은 쓰지 않는다). */
public final class WrapperAwareSerializer implements ComponentSerializer<Component, Component, net.minecraft.network.chat.Component> {

    public WrapperAwareSerializer(final Supplier<RegistryOps<Object>> javaOps) {}

    @Override
    public Component deserialize(final net.minecraft.network.chat.Component input) { return PaperAdventure.asAdventure(input); }

    @Override
    public net.minecraft.network.chat.Component serialize(final Component component) { return PaperAdventure.asVanilla(component); }
}
