package net.minecraft.network.chat;

import java.util.Optional;
import org.domi.furnace.api.nbt.NbtCompound;
import org.domi.furnace.api.nbt.Snbt;
import org.domi.furnace.compat.nms.UnsupportedNmsCall;

/** 글의 클릭·마우스 올림 이벤트를 바닐라 레코드와 Furnace 값 사이에서 옮긴다(호환 모듈 전용 — Mojang 이름이 아니다). */
final class NmsTextEvents {

    private NmsTextEvents() {}

    static org.domi.furnace.api.text.ClickEvent furnace(ClickEvent e) {
        return switch (e) {
            case null -> null;
            case ClickEvent.OpenUrl v -> org.domi.furnace.api.text.ClickEvent.openUrl(v.uri().toString());
            case ClickEvent.OpenFile v -> org.domi.furnace.api.text.ClickEvent.openFile(v.path());
            case ClickEvent.RunCommand v -> org.domi.furnace.api.text.ClickEvent.runCommand(v.command());
            case ClickEvent.SuggestCommand v -> org.domi.furnace.api.text.ClickEvent.suggestCommand(v.command());
            case ClickEvent.ChangePage v -> org.domi.furnace.api.text.ClickEvent.changePage(v.page());
            case ClickEvent.CopyToClipboard v -> org.domi.furnace.api.text.ClickEvent.copyToClipboard(v.value());
            case ClickEvent.Custom v -> org.domi.furnace.api.text.ClickEvent.custom(v.id().toString(), v.payload().map(t -> Snbt.write(net.minecraft.nbt.NbtBridge.toFurnace(t))).orElse(null));
            case ClickEvent.ShowDialog v -> org.domi.furnace.api.text.ClickEvent.showDialog(v.dialog().unwrapKey()
                    .orElseThrow(() -> new UnsupportedNmsCall("ClickEvent$ShowDialog", "a dialog without a registry name is not supported yet")).location().toString());
            default -> throw new UnsupportedNmsCall("ClickEvent", "unknown click event " + e.getClass().getName());
        };
    }

    static ClickEvent click(org.domi.furnace.api.text.ClickEvent e) {
        if (e == null) return null;
        String v = e.value();
        return switch (e.action()) {
            case OPEN_URL -> new ClickEvent.OpenUrl(java.net.URI.create(v));
            case OPEN_FILE -> new ClickEvent.OpenFile(v);
            case RUN_COMMAND -> new ClickEvent.RunCommand(v);
            case SUGGEST_COMMAND -> new ClickEvent.SuggestCommand(v);
            case CHANGE_PAGE -> new ClickEvent.ChangePage(Integer.parseInt(v));
            case COPY_TO_CLIPBOARD -> new ClickEvent.CopyToClipboard(v);
            case CUSTOM -> new ClickEvent.Custom(net.minecraft.resources.ResourceLocation.parse(v),
                    Optional.ofNullable(e.payload()).map(p -> net.minecraft.nbt.NbtBridge.fromFurnace(Snbt.parse(p))));
            case SHOW_DIALOG -> throw new UnsupportedNmsCall("Style#getClickEvent", "dialogs are not readable through the Mojang types yet");
        };
    }

    static org.domi.furnace.api.text.HoverEvent furnace(HoverEvent e) {
        return switch (e) {
            case null -> null;
            case HoverEvent.ShowText t -> org.domi.furnace.api.text.HoverEvent.showText(Component.furnace(t.value()));
            case HoverEvent.ShowItem i -> {
                var v = i.item().furnaceValue();
                var components = v.toNbt().get("components");
                yield new org.domi.furnace.api.text.HoverEvent.ShowItem(v.type(), i.item().getCount(), components == null ? null : Snbt.write(components));
            }
            case HoverEvent.ShowEntity s -> new org.domi.furnace.api.text.HoverEvent.ShowEntity(s.entity().type.furnaceKey().toString(), s.entity().uuid,
                    s.entity().name.map(Component::furnace).orElse(null));
            default -> throw new UnsupportedNmsCall("HoverEvent", "unknown hover event " + e.getClass().getName());
        };
    }

    static HoverEvent hover(org.domi.furnace.api.text.HoverEvent e) {
        return switch (e) {
            case null -> null;
            case org.domi.furnace.api.text.HoverEvent.ShowText t -> new HoverEvent.ShowText(Component.fromFurnace(t.text()));
            case org.domi.furnace.api.text.HoverEvent.ShowItem i -> new HoverEvent.ShowItem(stack(i));
            case org.domi.furnace.api.text.HoverEvent.ShowEntity en -> new HoverEvent.ShowEntity(new HoverEvent.EntityTooltipInfo(
                    net.minecraft.world.entity.EntityType.of(net.minecraft.resources.ResourceLocation.parse(en.type())), en.id(),
                    Optional.ofNullable(en.name() == null ? null : Component.fromFurnace(en.name()))));
        };
    }

    /** Furnace 글에 든 아이템: 저장 꼴(id·count·components)을 서버가 읽은 스택으로. */
    private static net.minecraft.world.item.ItemStack stack(org.domi.furnace.api.text.HoverEvent.ShowItem i) {
        var value = org.domi.furnace.api.item.ItemStack.of(i.item());
        if (i.components() != null) {
            value = org.domi.furnace.api.item.ItemStack.fromNbt(new NbtCompound().putString("id", i.item()).putInt("count", 1).put("components", Snbt.parse(i.components())));
        }
        return net.minecraft.world.item.ItemStack.fromFurnace(value, i.count());
    }
}
