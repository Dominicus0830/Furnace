package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Map;
import org.bukkit.Instrument;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Note;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.domi.furnace.api.packet.PacketTypes.Clientbound;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.Test;

/** Paper Player 의 패킷만 보내는 연출(피해 표시·블록 금·장비·효과·권한 수준·음표·블록 바꿈·행동 줄·전송 여부). */
class BukkitPlayerPacketSendersTest {

    @Test
    void sendersEmitTheVanillaPackets() throws Exception {
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).start()) {
            TestPlayer tp = server.join("Rhea");
            server.tick(2);
            Player p = Compat.player(tp.player());
            int id = p.getEntityId();
            Location at = new Location(p.getWorld(), 3, -60, 4);

            p.sendHurtAnimation(90F);
            server.tick(1);
            var hurt = tp.awaitPacket(Clientbound.HURT_ANIMATION, x -> true);
            assertEquals(id, hurt.get("id"));
            assertEquals(90F, hurt.get("yaw"));

            p.sendBlockDamage(at, 0.5F);
            server.tick(1);
            var dmg = tp.awaitPacket(Clientbound.BLOCK_DESTRUCTION, x -> true);
            assertEquals(id, dmg.get("id"));
            assertEquals(4, dmg.get("progress"));
            p.sendBlockDamage(at, 0F, 77);
            server.tick(1);
            assertEquals(255, tp.awaitPacket(Clientbound.BLOCK_DESTRUCTION, x -> x.get("id").equals(77)).get("progress"));
            assertThrows(IllegalArgumentException.class, () -> p.sendBlockDamage(at, 1.5F));

            p.sendEquipmentChange(p, Map.of(EquipmentSlot.HAND, new ItemStack(Material.DIAMOND, 2)));
            server.tick(1);
            var eq = tp.awaitPacket(Clientbound.SET_EQUIPMENT, x -> x.get("entity").equals(id));
            assertEquals(1, ((java.util.List<?>) eq.get("slots")).size());

            p.sendPotionEffectChange(p, new PotionEffect(PotionEffectType.SPEED, 200, 1));
            p.sendPotionEffectChangeRemove(p, PotionEffectType.SPEED);
            p.sendOpLevel((byte) 3);
            server.tick(1);
            var eff = tp.awaitPacket(Clientbound.UPDATE_MOB_EFFECT, x -> true);
            assertEquals("minecraft:speed", eff.get("effect"));
            assertEquals(1, eff.get("effect_amplifier"));
            assertEquals(200, eff.get("effect_duration_ticks"));
            tp.awaitPacket(Clientbound.REMOVE_MOB_EFFECT, x -> true);
            tp.awaitPacket(Clientbound.ENTITY_EVENT, x -> x.get("event_id").equals((byte) 27));
            assertThrows(IllegalArgumentException.class, () -> p.sendOpLevel((byte) 5));

            p.playNote(at, Instrument.PLING, new Note(12));
            p.sendBlockChange(at, Material.STONE, (byte) 0);
            p.sendActionBar(net.md_5.bungee.api.chat.TextComponent.fromLegacy("bar"));
            server.tick(1);
            tp.awaitPacket(Clientbound.SOUND, x -> true);
            tp.awaitPacket(Clientbound.BLOCK_UPDATE, x -> true);
            assertEquals("bar", tp.awaitPacket(Clientbound.SET_ACTION_BAR_TEXT, x -> true).text().plainText());
            p.addCustomChatCompletions(java.util.List.of("alpha", "beta"));
            p.setCustomChatCompletions(java.util.List.of("gamma"));
            server.tick(1);
            var cc = tp.awaitPacket(Clientbound.CUSTOM_CHAT_COMPLETIONS, x -> x.get("action").equals("SET"));
            assertEquals(java.util.List.of("gamma"), cc.get("entries"));
            assertFalse(p.isTransferred());
        }
    }
}
