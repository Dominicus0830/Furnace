import com.mojang.authlib.GameProfile;
import java.io.*;
import java.lang.reflect.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.TagParser;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.*;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.horse.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.trading.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;

/** 바닐라 쪽 창. */
public class VMenu implements Script.Side {
    final MinecraftServer server;
    final ServerLevel level;
    ServerPlayer player;
    AbstractContainerMenu menu;
    final List<ItemStack> dropped = new ArrayList<>();

    VMenu(MinecraftServer s) { server = s; level = s.overworld(); }

    public static void main(String[] a) throws Exception {
        MinecraftServer s = Boot.start();
        var err = new Throwable[1];
        s.submit(() -> {
            try (var out = new PrintStream(new BufferedOutputStream(new FileOutputStream(a[0])), false, "UTF-8")) {
                Script.run(new VMenu(s), out, a[1], Long.parseLong(a[2]), Integer.parseInt(a[3]), Integer.parseInt(a[4]));
            } catch (Throwable t) { err[0] = t; }
        }).join();
        if (err[0] != null) err[0].printStackTrace();
        Runtime.getRuntime().halt(err[0] == null ? 0 : 1);
    }

    int mapA;

    ItemStack stack(String item, int count, String tag) throws Exception {
        ItemStack s = new ItemStack(BuiltInRegistries.ITEM.get(new ResourceLocation(item)), count);
        if (tag != null) s.setTag(TagParser.parseTag(tag.replace("map:A", "map:" + mapA).replace("map:B", "map:" + (mapA + 1))));
        return s;
    }

    static void field(Class<?> c, Object o, String n, Object v) {
        try {
            Field f = c.getDeclaredField(n);
            f.setAccessible(true);
            f.set(o, v);
        } catch (ReflectiveOperationException e) { throw new RuntimeException(e); }
    }

    <T extends BlockEntity> T at(T be) { be.setLevel(level); return be; }

    public int open(String m) throws Exception {
        dropped.clear();
        player = new ServerPlayer(server, level, new GameProfile(new UUID(1, 2), "Alex")) {
            @Override public ItemEntity drop(ItemStack s, boolean around, boolean thrower) {
                if (!s.isEmpty()) dropped.add(s);
                return null;
            }

            @Override public void onEnchantmentPerformed(ItemStack s, int cost) {
                super.onEnchantmentPerformed(s, cost);
                seed();   // 난수로 바뀌는 씨앗을 양쪽 모두 그대로 둔다
            }
        };
        player.connection = new ServerGamePacketListenerImpl(server, new Connection(PacketFlow.SERVERBOUND), player);
        player.experienceLevel = 1000;
        player.awardRecipes(server.getRecipeManager().getRecipes());
        var inv = player.getInventory();
        var pos = new BlockPos(0, 100, 0);
        var here = ContainerLevelAccess.create(level, pos);
        var air = Blocks.AIR.defaultBlockState();
        menu = switch (m) {
            case "inventory" -> player.inventoryMenu;
            case "crafting" -> new CraftingMenu(1, inv, here);
            case "chest" -> ChestMenu.threeRows(1, inv, at(new ChestBlockEntity(pos, Blocks.CHEST.defaultBlockState())));
            case "shulker" -> new ShulkerBoxMenu(1, inv, at(new ShulkerBoxBlockEntity(pos, Blocks.SHULKER_BOX.defaultBlockState())));
            case "hopper" -> new HopperMenu(1, inv, at(new HopperBlockEntity(pos, Blocks.HOPPER.defaultBlockState())));
            case "dispenser" -> new DispenserMenu(1, inv, at(new DispenserBlockEntity(pos, Blocks.DISPENSER.defaultBlockState())));
            case "furnace" -> new FurnaceMenu(1, inv, at(new FurnaceBlockEntity(pos, Blocks.FURNACE.defaultBlockState())), new SimpleContainerData(4));
            case "brewing" -> new BrewingStandMenu(1, inv, at(new BrewingStandBlockEntity(pos, Blocks.BREWING_STAND.defaultBlockState())), new SimpleContainerData(2));
            case "anvil" -> new AnvilMenu(1, inv, here);
            case "grindstone" -> new GrindstoneMenu(1, inv, here);
            case "smithing" -> new SmithingMenu(1, inv, here);
            case "cartography" -> {
                mapA = level.getFreeMapId();
                level.getFreeMapId();
                for (int i = 0; i < 2; i++) level.setMapData("map_" + (mapA + i), MapItemSavedData.createFresh(0, 0, (byte) i, true, false, level.dimension()));
                yield new CartographyTableMenu(1, inv, here);
            }
            case "stonecutter" -> new StonecutterMenu(1, inv, here);
            case "loom" -> new LoomMenu(1, inv, here);
            case "enchantment" -> {
                seed();
                yield new EnchantmentMenu(1, inv, here);
            }
            case "beacon" -> new BeaconMenu(1, inv, new SimpleContainerData(3), here);
            case "merchant" -> new MerchantMenu(1, inv, new Trader());
            case "donkey" -> {
                var d = new Donkey(EntityType.DONKEY, level);
                d.setTamed(true);
                d.getSlot(499).set(new ItemStack(Items.CHEST));
                Field f = AbstractHorse.class.getDeclaredField("inventory");
                f.setAccessible(true);
                yield new HorseInventoryMenu(1, inv, (Container) f.get(d), d);
            }
            default -> throw new IllegalArgumentException(m);
        };
        player.containerMenu = menu;
        return menu.slots.size();
    }

    void seed() { field(Player.class, player, "enchantmentSeed", 12345); }

    class Trader extends Villager {
        final MerchantOffers list = new MerchantOffers();
        Player who = player;
        int xp;

        Trader() {
            super(EntityType.VILLAGER, level);
            list.add(new MerchantOffer(new ItemStack(Items.EMERALD, 3), new ItemStack(Items.BREAD, 2), 8, 1, 0));
            list.add(new MerchantOffer(new ItemStack(Items.EMERALD, 5), new ItemStack(Items.PAPER, 1), new ItemStack(Items.BOOK), 3, 1, 0));
            list.add(new MerchantOffer(new ItemStack(Items.WHEAT, 20), new ItemStack(Items.EMERALD), 16, 1, 0));
            list.add(new MerchantOffer(new ItemStack(Items.PAPER, 10), new ItemStack(Items.ENDER_PEARL, 5), 100, 1, 0));
            list.add(new MerchantOffer(new ItemStack(Items.EMERALD, 1), new ItemStack(Items.DIAMOND_SWORD, 1), new ItemStack(Items.SHIELD), 100, 1, 0));
        }

        public void setTradingPlayer(Player p) { who = p; }
        public Player getTradingPlayer() { return who; }
        public MerchantOffers getOffers() { return list; }
        public void notifyTrade(MerchantOffer o) { o.increaseUses(); }
        public void notifyTradeUpdated(ItemStack s) {}
        public int getVillagerXp() { return xp; }
        public void overrideXp(int x) { xp = x; }
    }

    public void give(int i, String item, int n, String tag) throws Exception { player.getInventory().setItem(i, stack(item, n, tag)); }
    public void put(int slot, String item, int n, String tag) throws Exception { menu.getSlot(slot).set(stack(item, n, tag)); }

    public void click(int slot, int button, String type) {
        menu.clicked(slot, button, ClickType.valueOf(type), player);
        menu.broadcastChanges();
    }

    public void button(int id) {
        if (menu.clickMenuButton(player, id)) menu.broadcastChanges();
    }

    public void rename(String n) { ((AnvilMenu) menu).setItemName(n); }

    public void trade(int i) {
        ((MerchantMenu) menu).setSelectionHint(i);
        ((MerchantMenu) menu).tryMoveItems(i);
    }

    static Optional<MobEffect> effect(String n) { return n == null ? Optional.empty() : BuiltInRegistries.MOB_EFFECT.getOptional(new ResourceLocation(n)); }

    public void beacon(String a, String b) { ((BeaconMenu) menu).updateEffects(effect(a), effect(b)); }

    @SuppressWarnings({"unchecked", "rawtypes"})
    public void recipe(String id, boolean all) {
        server.getRecipeManager().byKey(new ResourceLocation(id)).ifPresent(r -> ((RecipeBookMenu) menu).handlePlacement(all, r, player));
    }

    public void close() { menu.removed(player); }

    static String text(ItemStack s) {
        if (s.isEmpty()) return "-";
        return BuiltInRegistries.ITEM.getKey(s.getItem()).getPath() + "*" + s.getCount() + (s.getTag() != null ? s.getTag().toString() : "");
    }

    public String dump() {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < menu.slots.size(); i++) if (menu.slots.get(i).hasItem()) b.append(i).append('=').append(text(menu.slots.get(i).getItem())).append(' ');
        if (player.inventoryMenu != menu) for (int i = 36; i < 41; i++) if (!player.getInventory().getItem(i).isEmpty()) b.append('i').append(i).append('=').append(text(player.getInventory().getItem(i))).append(' ');
        b.append("cur=").append(text(menu.getCarried()));
        for (ItemStack s : dropped) b.append(" drop=").append(text(s));
        dropped.clear();
        return b.append(" lvl=").append(player.experienceLevel).toString();
    }
}
