import java.util.*;

/** 두 쪽이 같이 쓰는 장면 정의: 지형 종류와 몹 목록. */
public class Scenes {
    public record Spec(String name, int terrain, int ticks, long time, String[] mobs) {}

    static final String[] ALL =
            ("allay axolotl bat bee blaze camel cat cave_spider chicken cod cow creeper dolphin"
                 + " donkey drowned elder_guardian enderman endermite evoker fox frog ghast giant"
                 + " glow_squid goat guardian hoglin horse husk illusioner iron_golem llama"
                 + " magma_cube mooshroom mule ocelot panda parrot phantom pig piglin piglin_brute"
                 + " pillager polar_bear pufferfish rabbit ravager salmon sheep shulker silverfish"
                 + " skeleton skeleton_horse slime sniffer snow_golem spider squid stray strider"
                 + " tadpole trader_llama tropical_fish turtle vex villager vindicator"
                 + " wandering_trader warden witch wither wither_skeleton wolf zoglin zombie"
                 + " zombie_horse zombie_villager zombified_piglin")
                    .split(" ");

    public static List<Spec> list(String set) {
        List<Spec> out = new ArrayList<>();
        switch (set) {
            case "solo" -> {
                for (String m : ALL)
                    for (int t = 0; t < 2; t++)
                        out.add(
                                new Spec(
                                        m + "/" + (t == 0 ? "flat" : "rough"),
                                        t,
                                        300,
                                        6000,
                                        new String[] {m}));
            }
            case "night" -> {
                for (String m : ALL)
                    out.add(new Spec(m + "/night", 1, 300, 18000, new String[] {m}));
            }
            case "water" -> {
                for (String m : ALL)
                    out.add(new Spec(m + "/water", 2, 300, 6000, new String[] {m}));
            }
            case "pair" -> {
                for (String p :
                        ("zombie:villager zombie:iron_golem skeleton:iron_golem wolf:sheep"
                             + " wolf:skeleton cat:creeper ocelot:chicken fox:chicken fox:rabbit"
                             + " spider:iron_golem pillager:villager vindicator:villager"
                             + " evoker:villager ravager:villager witch:iron_golem axolotl:cod"
                             + " drowned:villager guardian:squid cow:cow pig:pig sheep:sheep"
                             + " chicken:chicken bee:bee horse:donkey goat:goat frog:slime"
                             + " frog:magma_cube zoglin:cow zoglin:zombie hoglin:piglin"
                             + " piglin:zombified_piglin piglin_brute:wither_skeleton warden:zombie"
                             + " warden:cow snow_golem:zombie iron_golem:zombie iron_golem:creeper"
                             + " polar_bear:fox llama:wolf wither:cow vex:villager"
                             + " enderman:endermite blaze:snow_golem ghast:cow villager:villager"
                             + " villager:iron_golem skeleton:turtle allay:zombie dolphin:cod"
                             + " wandering_trader:zombie trader_llama:wandering_trader"
                             + " illusioner:iron_golem silverfish:iron_golem shulker:iron_golem"
                             + " slime:iron_golem magma_cube:iron_golem stray:snow_golem"
                             + " husk:turtle parrot:zombie rabbit:wolf panda:panda sniffer:sniffer"
                             + " camel:camel strider:strider")
                                .split(" ")) out.add(new Spec(p, 0, 400, 18000, p.split(":")));
            }
            default -> {
                for (String s : set.split(",")) {
                    String[] q = s.split("/");
                    int t = q.length > 1 ? Integer.parseInt(q[1]) : 0;
                    out.add(
                            new Spec(
                                    s,
                                    t,
                                    q.length > 2 ? Integer.parseInt(q[2]) : 300,
                                    q.length > 3 ? Long.parseLong(q[3]) : 6000,
                                    q[0].split(":")));
                }
            }
        }
        return out;
    }

    public interface Put {
        void set(int x, int y, int z, String block);
    }

    /** 바닥은 y=-61. 1: 드문 장애물, 2: 깊이 4 물웅덩이(둘레 돌). */
    public static void terrain(int kind, SplittableRandom r, Put p) {
        if (kind == 1)
            for (int i = 0; i < 160; i++) {
                int x = r.nextInt(-14, 15), z = r.nextInt(-14, 15);
                if (Math.abs(x) <= 1 && Math.abs(z) <= 1) continue;
                String b =
                        new String[] {
                                    "stone",
                                    "oak_slab",
                                    "oak_leaves",
                                    "oak_fence",
                                    "short_grass_",
                                    "dirt",
                                    "sand",
                                    "snow_block"
                                }
                                [r.nextInt(8)];
                if (b.equals("short_grass_")) b = "grass";
                int up = r.nextInt(5) == 0 ? 1 : 0;
                p.set(x, -60 + (b.equals("grass") ? 0 : up), z, b);
            }
        if (kind == 2)
            for (int x = -13; x <= 13; x++)
                for (int z = -13; z <= 13; z++)
                    for (int y = -60; y <= -56; y++)
                        p.set(x, y, z, Math.abs(x) == 13 || Math.abs(z) == 13 ? "stone" : "water");
    }
}
