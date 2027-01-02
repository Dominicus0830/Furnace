package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.input.DialogInput;
import io.papermc.paper.registry.data.dialog.input.SingleOptionDialogInput;
import io.papermc.paper.registry.data.dialog.input.TextDialogInput;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import io.papermc.paper.registry.set.RegistrySet;
import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickCallback;
import net.kyori.adventure.text.event.ClickEvent;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.domi.furnace.api.nbt.NbtCompound;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.compat.paper.dialog.CustomClicks;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.Test;

/** Paper Dialog API: 만든 대화 창이 서버의 코덱 검사를 지나 보이고, 누름 콜백이 돌아온다. */
class DialogApiTest {

    @Test
    void builtDialogsPassTheServerCodecAndCallbacksRun() throws Exception {
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start()) {
            Bukkit.setServer(CraftServer.INSTANCE);
            server.join("Talk");
            server.tick(3);
            Player p = Bukkit.getPlayer("Talk");
            List<String> seen = new ArrayList<>();
            DialogAction callback = DialogAction.customClick((view, audience) -> seen.add(view.getText("name") + " " + view.getBoolean("yes")),
                    ClickCallback.Options.builder().uses(1).build());
            ActionButton ok = ActionButton.create(Component.text("ok"), Component.text("tip"), 100, callback);
            ActionButton link = ActionButton.builder(Component.text("site")).action(DialogAction.staticAction(ClickEvent.openUrl("https://example.org"))).build();
            DialogBase base = DialogBase.builder(Component.text("title"))
                    .body(List.of(DialogBody.plainMessage(Component.text("hello"), 150),
                            DialogBody.item(new ItemStack(Material.STONE, 3)).description(DialogBody.plainMessage(Component.text("d"))).build()))
                    .inputs(List.of(DialogInput.bool("yes", Component.text("yes"), true, "y", "n"),
                            DialogInput.numberRange("n", Component.text("n"), 0, 10).initial(3F).step(1F).build(),
                            DialogInput.singleOption("o", Component.text("o"),
                                    List.of(SingleOptionDialogInput.OptionEntry.create("a", Component.text("A"), true))).build(),
                            DialogInput.text("name", Component.text("name")).multiline(TextDialogInput.MultilineOptions.create(3, 40)).build()))
                    .build();
            List<DialogType> types = List.of(DialogType.notice(), DialogType.notice(ok), DialogType.confirmation(ok, link),
                    DialogType.multiAction(List.of(ok, link)).columns(1).build(), DialogType.serverLinks(link, 2, 200),
                    DialogType.dialogList(RegistrySet.keySet(io.papermc.paper.registry.RegistryKey.DIALOG,
                            io.papermc.paper.registry.TypedKey.create(io.papermc.paper.registry.RegistryKey.DIALOG, Key.key("server_links")))).build());
            for (DialogType type : types) {
                Dialog dialog = Dialog.create(b -> b.empty().base(base).type(type));
                p.showDialog(dialog);
            }
            p.showDialog(Dialog.SERVER_LINKS);
            p.closeDialog();

            String payload = new NbtCompound().putString("name", "kim").putByte("yes", (byte) 1).toString();
            assertThrows(IllegalArgumentException.class, () -> DialogInput.bool("bad key", Component.text("x")));
            // 누름 알림은 버튼에 실린 additions(id)와 입력 값이 합쳐 온다
            var additions = ((org.domi.furnace.compat.paper.dialog.DialogProvider.Custom) callback).additions().string();
            NbtCompound click = NbtCompound.parse(payload);
            click.putString("id", NbtCompound.parse(additions).getString("id"));
            CustomClicks.event(p, "paper:click_callback", click.toString());
            CustomClicks.event(p, "paper:click_callback", click.toString());   // 한 번만 쓸 수 있다
            assertEquals(List.of("kim true"), seen);
        }
    }
}
