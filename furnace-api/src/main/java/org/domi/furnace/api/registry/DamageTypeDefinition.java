// 피해 종류(minecraft:damage_type) 정의. scaling·effects·deathMessageType 은 데이터 팩에 적는 이름이다
// (scaling: never·when_caused_by_living_non_player·always, effects: hurt·thorns·drowning·burning·poking·freezing,
// deathMessageType: default·fall_variants·intentional_game_design).
package org.domi.furnace.api.registry;

public record DamageTypeDefinition(String messageId, float exhaustion, String scaling, String effects, String deathMessageType) {

    public DamageTypeDefinition {
        java.util.Objects.requireNonNull(messageId, "messageId");
        java.util.Objects.requireNonNull(scaling, "scaling");
        java.util.Objects.requireNonNull(effects, "effects");
        java.util.Objects.requireNonNull(deathMessageType, "deathMessageType");
    }
}
