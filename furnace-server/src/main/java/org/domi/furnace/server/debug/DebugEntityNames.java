// 바닐라 DebugEntityNameGenerator: 이름 없는 엔티티에 UUID 로 정하는 두 낱말 이름.
package org.domi.furnace.server.debug;

import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.entity.Entity;

@VanillaPort("net.minecraft.network.protocol.game.DebugEntityNameGenerator")
public final class DebugEntityNames {
    private static final String[] FIRST = {"Slim", "Far", "River", "Silly", "Fat", "Thin", "Fish", "Bat", "Dark", "Oak", "Sly", "Bush", "Zen", "Bark",
            "Cry", "Slack", "Soup", "Grim", "Hook", "Dirt", "Mud", "Sad", "Hard", "Crook", "Sneak", "Stink", "Weird", "Fire", "Soot", "Soft", "Rough",
            "Cling", "Scar"};
    private static final String[] SECOND = {"Fox", "Tail", "Jaw", "Whisper", "Twig", "Root", "Finder", "Nose", "Brow", "Blade", "Fry", "Seek", "Wart",
            "Tooth", "Foot", "Leaf", "Stone", "Fall", "Face", "Tongue", "Voice", "Lip", "Mouth", "Snail", "Toe", "Ear", "Hair", "Beard", "Shirt",
            "Fist"};

    private DebugEntityNames() {}

    public static String of(Entity e) {
        var custom = e.getCustomName();
        return custom != null ? custom.plainText() : of(e.uuid());
    }

    public static String of(java.util.UUID id) {
        java.util.Random r = new java.util.Random(id.hashCode() >> 2);   // LegacyRandomSource 와 같은 수열
        String a = FIRST[r.nextInt(FIRST.length)];
        return a + SECOND[r.nextInt(SECOND.length)];
    }
}
