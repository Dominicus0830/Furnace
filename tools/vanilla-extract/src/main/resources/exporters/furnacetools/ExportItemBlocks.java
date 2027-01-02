package furnacetools;

import java.io.FileOutputStream;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.util.Map;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.StandingAndWallBlockItem;
import net.minecraft.world.level.block.Block;

/**
 * 블록 아이템 표. 줄마다:
 *   I <아이템> <종류> <블록> [<벽 블록> <부착 방향>]   종류 = 아이템 클래스(BlockItem 계열) 이름
 *   B <블록> <asItem 아이템>
 * 인자: <출력>.
 */
public class ExportItemBlocks {
    /** 클래스 단순 이름 → 종류. 판마다 없는 클래스가 있어 이름으로 찾는다: ItemNameBlockItem 은 1.21.3 에서(그 뒤 씨앗류는 그냥 BlockItem),
     * SignItem·BedItem 은 26.3 에서 없어졌고, PlaceOnWaterBlockItem 은 26.4.1 에서 PlaceOnFluidBlockItem 이 됐다. */
    static final Map<String, String> KIND = Map.ofEntries(
            Map.entry("BlockItem", "block"), Map.entry("StandingAndWallBlockItem", "standing_and_wall"), Map.entry("SignItem", "sign"),
            Map.entry("HangingSignItem", "hanging_sign"), Map.entry("BannerItem", "banner"), Map.entry("PlayerHeadItem", "player_head"),
            Map.entry("DoubleHighBlockItem", "double_high"), Map.entry("BedItem", "bed"), Map.entry("ScaffoldingBlockItem", "scaffolding"),
            Map.entry("PlaceOnWaterBlockItem", "place_on_water"), Map.entry("PlaceOnFluidBlockItem", "place_on_fluid"), Map.entry("SolidBucketItem", "solid_bucket"),
            Map.entry("GameMasterBlockItem", "game_master"), Map.entry("ItemNameBlockItem", "item_name"));

    public static void main(String[] a) throws Exception {
        Vanilla.boot();
        Registry<Item> items = BuiltInRegistries.ITEM;
        Registry<Block> blocks = BuiltInRegistries.BLOCK;
        try (PrintWriter w = new PrintWriter(new OutputStreamWriter(new FileOutputStream(a[0]), "UTF-8"))) {
            w.println("# 자동 생성: " + Vanilla.generator("ExportItemBlocks") + ". I <아이템> <종류> <블록> [<벽 블록> <부착 방향>] / B <블록> <asItem>");
            for (Item it : items) {
                if (!(it instanceof BlockItem bi)) continue;
                String kind = it.getClass().getPackageName().equals("net.minecraft.world.item") ? KIND.get(it.getClass().getSimpleName()) : null;
                if (kind == null) kind = "other:" + it.getClass().getName() + "<" + it.getClass().getSuperclass().getName();
                StringBuilder sb = new StringBuilder("I ").append(items.getKey(it)).append(' ').append(kind).append(' ').append(blocks.getKey(bi.getBlock()));
                if (it instanceof StandingAndWallBlockItem sw) {
                    java.lang.reflect.Field f = StandingAndWallBlockItem.class.getDeclaredField("attachmentDirection");
                    f.setAccessible(true);
                    java.lang.reflect.Field wf = StandingAndWallBlockItem.class.getDeclaredField("wallBlock");
                    wf.setAccessible(true);
                    sb.append(' ').append(blocks.getKey((Block) wf.get(sw))).append(' ').append(((Enum<?>) f.get(sw)).name().toLowerCase());
                }
                w.println(sb);
            }
            for (Block b : blocks) w.println("B " + blocks.getKey(b) + " " + items.getKey(b.asItem()));
        }
        System.out.println("done");
    }
}
