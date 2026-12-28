package denkitest;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

import com.google.gson.GsonBuilder;
import com.mojang.authlib.GameProfile;
import dev.ftb.mods.ftbquests.quest.Quest;
import dev.ftb.mods.ftbquests.quest.ServerQuestFile;
import dev.ftb.mods.ftbquests.quest.reward.ItemReward;
import dev.ftb.mods.ftbquests.quest.task.AdvancementTask;
import dev.ftb.mods.ftbquests.quest.task.CheckmarkTask;
import dev.ftb.mods.ftbquests.quest.task.ItemTask;
import dev.ftb.mods.ftbquests.quest.translation.TranslationKey;
import io.netty.channel.embedded.EmbeddedChannel;
import io.redspace.ironsspellbooks.api.events.SpellOnCastEvent;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import io.redspace.ironsspellbooks.api.spells.CastSource;
import io.redspace.ironsspellbooks.api.util.Utils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.tags.TagKey;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.network.registration.NetworkRegistry;

/**
 * サーバー起動直後に、仮想プレイヤーを1人入れて本物のゲーム処理で確認し、結果を書いて終了する。
 * 時間は tick() で1つずつ進める(1tick = 0.05秒)。
 */
@Mod("denkitest")
public class DenkiTest {
    static final int AX = 1000, AZ = 1000; // 試験場の中心

    MinecraftServer server;
    ServerLevel level;
    ServerPlayer player;
    EmbeddedChannel channel;
    Float shownMana; // 画面側へ最後に送られたマナ
    final List<Map<String, Object>> results = new ArrayList<>();
    final List<String> info = new ArrayList<>();
    String group = "";
    int casts; // 魔法が実際に発動した回数

    public DenkiTest() {
        NeoForge.EVENT_BUS.addListener(SpellOnCastEvent.class, e -> casts++);
        NeoForge.EVENT_BUS.addListener(ServerStartedEvent.class, e -> {
            server = e.getServer();
            level = server.overworld();
            try {
                setup();
                section("深さと掘る速さ", this::depth);
                section("レシピ", this::recipes);
                section("組立ライン", this::assembly);
                section("電池とマナ", this::battery);
                section("雷掘り", this::lightning);
                section("機械と爆発の抜け道", this::loopholes);
                section("クエスト", this::quests);
                section("死亡と復活", this::respawn);
                section("放置", () -> { tick(1200); ok("60秒ぶん動かしても止まらない", true); });
            } catch (Throwable t) {
                fail("テストの準備", t);
            }
            write();
            server.halt(false);
        });
    }

    // ---------- 共通 ----------

    interface Body { void run() throws Throwable; }

    void section(String name, Body body) {
        group = name;
        try { body.run(); } catch (Throwable t) { fail("途中でエラー", t); }
    }

    void add(String name, boolean ok, String detail) {
        var m = new LinkedHashMap<String, Object>();
        m.put("group", group); m.put("name", name); m.put("ok", ok); m.put("detail", detail);
        results.add(m);
        System.out.println("[denkitest] " + (ok ? "OK " : "NG ") + group + " / " + name + (ok ? "" : " : " + detail));
    }
    void ok(String name, boolean cond) { add(name, cond, cond ? "" : "条件を満たさない"); }
    void eq(String name, Object got, Object want) {
        add(name, Objects.equals(String.valueOf(got), String.valueOf(want)), "結果=" + got + " 期待=" + want);
    }
    void fail(String name, Throwable t) { t.printStackTrace(); add(name, false, t.toString().split("\n")[0]); }
    void note(String s) { info.add(s); System.out.println("[denkitest] -- " + s); }

    void write() {
        var out = new LinkedHashMap<String, Object>();
        out.put("results", results); out.put("info", info);
        try {
            Files.writeString(Path.of("denkitest.json"), new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(out));
        } catch (Exception e) { e.printStackTrace(); }
    }

    static ResourceLocation id(String s) { return ResourceLocation.parse(s); }
    static ItemStack item(String s) {
        var i = BuiltInRegistries.ITEM.get(id(s));
        if (i == Items.AIR) throw new IllegalStateException("アイテムがない: " + s);
        return new ItemStack(i);
    }
    static Block block(String s) {
        var b = BuiltInRegistries.BLOCK.get(id(s));
        if (b == Blocks.AIR) throw new IllegalStateException("ブロックがない: " + s);
        return b;
    }
    static String idOf(ItemStack s) { return BuiltInRegistries.ITEM.getKey(s.getItem()).toString(); }

    void tick(int n) {
        for (int i = 0; i < n; i++) {
            server.tickServer(() -> true);
            while (server.pollTask()) { }
            for (var l : server.getAllLevels()) while (l.getChunkSource().pollTask()) { }
            if (player != null && !player.isRemoved()) { player.setOnGround(true); player.doTick(); player.setOnGround(true); }
            readPackets();
        }
    }

    void readPackets() {
        if (channel == null) return;
        channel.runPendingTasks();
        for (Object o; (o = channel.readOutbound()) != null; ) {
            if (o instanceof ClientboundCustomPayloadPacket p && p.payload().getClass().getSimpleName().equals("SyncManaPacket")) {
                try {
                    // このパケットは送信の瞬間に MagicData のマナを読む
                    var f = p.payload().getClass().getDeclaredField("playerMagicData");
                    f.setAccessible(true);
                    shownMana = (float) (int) ((MagicData) f.get(p.payload())).getMana();
                } catch (Exception e) { throw new RuntimeException(e); }
            }
        }
    }

    void setup() {
        server.setDifficulty(Difficulty.PEACEFUL, true);
        for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) {
            level.setChunkForced((AX >> 4) + x, (AZ >> 4) + z, true);
            level.getChunk((AX >> 4) + x, (AZ >> 4) + z);
        }
        var cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), "tester"), false);
        player = new ServerPlayer(server, level, cookie.gameProfile(), cookie.clientInformation());
        var conn = new Connection(PacketFlow.SERVERBOUND);
        channel = new EmbeddedChannel(conn);
        NetworkRegistry.configureMockConnection(conn);
        server.getPlayerList().placeNewPlayer(conn, player, cookie);
        player.setGameMode(GameType.SURVIVAL);
        player.setNoGravity(true); // 床を掘っても落ちないように
        stand(level, AX, 100, AZ);
        // 裏で進む読み込みが終わり、試験場が動き出すまで待つ
        for (int i = 0; i < 600 && !level.isPositionEntityTicking(new BlockPos(AX, 100, AZ)); i++) {
            tick(1);
            try { Thread.sleep(50); } catch (InterruptedException e) { throw new RuntimeException(e); }
        }
        if (!level.isPositionEntityTicking(new BlockPos(AX, 100, AZ))) throw new IllegalStateException("試験場が読み込まれない");
        tick(40);
    }

    void stand(ServerLevel l, double x, double y, double z) {
        player.teleportTo(l, x + 0.5, y, z + 0.5, 0, 0);
        if (player.isChangingDimension()) player.hasChangedDimension();
        player.setOnGround(true);
    }

    /** 中心のまわりを空け、厚さ3の殻で囲む */
    void room(ServerLevel l, BlockPos c, BlockState wall) {
        for (var p : BlockPos.betweenClosed(c.offset(-6, -6, -6), c.offset(6, 7, 6))) {
            int d = Math.max(Math.max(Math.abs(p.getX() - c.getX()), Math.abs(p.getZ() - c.getZ())), Math.max(c.getY() - p.getY(), p.getY() - c.getY() - 1));
            l.setBlock(p, d <= 2 ? Blocks.AIR.defaultBlockState() : wall, 2);
        }
        clearDrops(l, c);
    }
    void clearDrops(ServerLevel l, BlockPos c) { l.getEntitiesOfClass(ItemEntity.class, new AABB(c).inflate(12)).forEach(Entity::discard); }

    // ---------- 深さ ----------

    /** 本物のゲームと同じ手順(掘り始め→毎tick進む→掘り終わり)で掘り、かかったtick数を返す。 */
    int dig(ServerLevel l, BlockPos p, BlockState s, ItemStack tool) {
        l.setBlock(p, s, 2);
        player.getInventory().clearContent();
        player.getInventory().selected = 0;
        player.setItemInHand(InteractionHand.MAIN_HAND, tool);
        stand(l, p.getX() - 2, p.getY(), p.getZ());
        tick(2);
        var act = ServerboundPlayerActionPacket.Action.START_DESTROY_BLOCK;
        player.gameMode.handleBlockBreakAction(p, act, Direction.WEST, l.getMaxBuildHeight(), 1);
        float done = 0;
        int n = 0;
        while (done < 1 && !l.getBlockState(p).isAir()) {
            tick(1);
            n++;
            done += s.getDestroyProgress(player, l, p);
            if (n > 20000) return -1;
        }
        player.gameMode.handleBlockBreakAction(p, ServerboundPlayerActionPacket.Action.STOP_DESTROY_BLOCK, Direction.WEST, l.getMaxBuildHeight(), 2);
        tick(1);
        return l.getBlockState(p).isAir() ? n : -2;
    }

    float speed(ServerLevel l, int y, BlockState s, ItemStack tool) {
        player.setItemInHand(InteractionHand.MAIN_HAND, tool);
        var p = new BlockPos(AX + 2, y, AZ);
        stand(l, AX, y, AZ);
        tick(1);
        return s.getDestroyProgress(player, l, p);
    }

    void depth() {
        var stone = Blocks.STONE.defaultBlockState();
        var tool = new ItemStack(Items.IRON_PICKAXE);
        int[][] cases = { { 64, 1 }, { 16, 1 }, { 15, 3 }, { 0, 3 }, { -1, 20 }, { -32, 20 }, { -33, 50 }, { -50, 50 } };
        for (int[] c : cases) {
            var pos = new BlockPos(AX + 2, c[0], AZ);
            for (var q : BlockPos.betweenClosed(new BlockPos(AX - 1, c[0], AZ - 1), new BlockPos(AX + 2, c[0] + 2, AZ + 1))) level.setBlock(q, Blocks.AIR.defaultBlockState(), 2);
            int n = dig(level, pos, stone, tool.copy());
            // 石(硬さ1.5)を鉄のつるはし(速さ6)で掘る通常時間は 1.5*30/6 = 7.5tick
            int want = (int) Math.ceil(7.5 * c[1] - 0.001);
            add("Y" + c[0] + "の石は通常の" + c[1] + "倍の時間", Math.abs(n - want) <= 1, "結果=" + n + "tick 期待=" + want + "tick");
            boolean drop = !level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(4)).isEmpty() || player.getInventory().contains(new ItemStack(Items.COBBLESTONE));
            if (c[0] == -50) ok("深い石も掘り切れば丸石が落ちる", drop);
            clearDrops(level, pos);
        }

        // 種類ごとの倍率
        String[] hard = { "deepslate", "tuff", "granite", "andesite", "diorite", "cobblestone", "cobbled_deepslate", "iron_ore", "deepslate_iron_ore", "deepslate_diamond_ore", "deepslate_redstone_ore" };
        var bad = new ArrayList<String>();
        for (String h : hard) {
            var s = block(h).defaultBlockState();
            double r = speed(level, 64, s, tool.copy()) / speed(level, -40, s, tool.copy());
            if (Math.abs(r - 50) > 0.1) bad.add(h + "=" + r);
        }
        eq("石・鉱石の種類はどれもY-40で50倍", bad, "[]");
        for (String e : new String[] { "oak_planks", "chest", "furnace", "create:andesite_casing" }) {
            var s = block(e).defaultBlockState();
            eq("対象外(" + e + ")はY-40でも通常", speed(level, 64, s, tool.copy()) / speed(level, -40, s, tool.copy()), 1.0f);
        }

        // 地上世界以外
        var nether = server.getLevel(Level.NETHER);
        nether.setChunkForced(AX >> 4, AZ >> 4, true);
        nether.getChunk(AX >> 4, AZ >> 4);
        eq("ネザーのY10は通常", speed(nether, 10, stone, tool.copy()), speed(level, 64, stone, tool.copy()));
        stand(level, AX, 100, AZ);

        // 参考: 1個掘る秒数
        var ench = server.registryAccess().registryOrThrow(Registries.ENCHANTMENT);
        var nete = new ItemStack(Items.NETHERITE_PICKAXE);
        nete.enchant(ench.getHolderOrThrow(Enchantments.EFFICIENCY), 5);
        var tools = new LinkedHashMap<String, ItemStack>();
        tools.put("石つるはし", new ItemStack(Items.STONE_PICKAXE)); tools.put("鉄つるはし", tool);
        tools.put("ダイヤつるはし", new ItemStack(Items.DIAMOND_PICKAXE)); tools.put("ネザライト効率5", nete);
        tools.forEach((name, t) -> {
            var sb = new StringBuilder("1個掘る秒数 " + name + ":");
            for (int y : new int[] { 64, 8, -16, -40 }) {
                var s = (y < 0 ? Blocks.DEEPSLATE : Blocks.STONE).defaultBlockState();
                sb.append(String.format(" Y%d=%.1f", y, Math.ceil(1 / speed(level, y, s, t.copy())) / 20));
            }
            note(sb.toString());
        });

        // 自然の地形で、深い場所なのに硬くならないブロック
        var tag = TagKey.create(Registries.BLOCK, id("kubejs:hard_at_depth"));
        var ores = TagKey.create(Registries.BLOCK, id("c:ores"));
        var soft = new TreeMap<String, Integer>();
        var softOre = new TreeSet<String>();
        int total = 0;
        for (int cx = 0; cx < 6; cx++) for (int cz = 0; cz < 6; cz++) {
            var chunk = level.getChunk(cx * 7 - 20, cz * 7 - 20);
            for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) for (int y = -58; y < 0; y++) {
                var s = chunk.getBlockState(new BlockPos(x, y, z));
                if (s.isAir() || !s.getFluidState().isEmpty() || s.is(Blocks.BEDROCK)) continue;
                total++;
                if (s.is(tag)) continue;
                soft.merge(BuiltInRegistries.BLOCK.getKey(s.getBlock()).toString(), 1, Integer::sum);
                if (s.is(ores)) softOre.add(s.toString());
            }
        }
        eq("自然の鉱石で硬くならない物はない", softOre, "[]");
        int sum = soft.values().stream().mapToInt(i -> i).sum();
        var top = soft.entrySet().stream().sorted((a, b) -> b.getValue() - a.getValue()).limit(8).map(e -> e.getKey() + "=" + e.getValue()).toList();
        note(String.format("Y0より下の自然ブロック%d個のうち硬くならない物は%.1f%% 多い順: %s", total, 100.0 * sum / total, top));
    }

    // ---------- レシピ ----------

    ItemStack craft(int w, int h, String... items) {
        var list = new ArrayList<ItemStack>();
        for (String s : items) list.add(s.isEmpty() ? ItemStack.EMPTY : item(s));
        var in = CraftingInput.of(w, h, list);
        return server.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, in, level).map(r -> r.value().assemble(in, level.registryAccess())).orElse(ItemStack.EMPTY);
    }

    ItemStack grimoire() { return craft(2, 1, "irons_spellbooks:copper_spell_book", "irons_spellbooks:lightning_rune"); }

    void recipes() {
        eq("銅・紙・亜鉛で粗末な電池", idOf(craft(1, 3, "minecraft:copper_ingot", "minecraft:paper", "create:zinc_ingot")), "kubejs:crude_battery");
        eq("銅の板とレッドストーンでルーン基板", idOf(craft(3, 3, "", "create:copper_sheet", "", "create:copper_sheet", "minecraft:redstone", "create:copper_sheet", "", "create:copper_sheet", "")), "kubejs:rune_plate");
        eq("銅の魔導書と雷のルーンで電池式の魔導書", idOf(grimoire()), "kubejs:battery_grimoire");
        eq("電池は重ならない", item("kubejs:crude_battery").getMaxStackSize(), 1);
        eq("電池の容量は200", item("kubejs:crude_battery").getMaxDamage(), 200);
        eq("電池2個を合わせて直せない", idOf(craft(2, 1, "kubejs:crude_battery", "kubejs:crude_battery")), "minecraft:air");

        var byResult = new HashMap<String, List<String>>();
        for (RecipeHolder<?> r : server.getRecipeManager().getRecipes()) {
            try {
                byResult.computeIfAbsent(idOf(r.value().getResultItem(level.registryAccess())), k -> new ArrayList<>()).add(r.id().toString());
            } catch (Exception ignored) { }
        }
        eq("雷のルーンの作り方は組立ラインだけ", byResult.get("irons_spellbooks:lightning_rune"), "[kubejs:lightning_rune]");
        eq("ドリルは作れない", byResult.get("create:mechanical_drill"), "null");
        eq("ローラーは作れない", byResult.get("create:mechanical_roller"), "null");
        eq("TNTの作り方は雷のルーン入りだけ", byResult.get("minecraft:tnt"), "[kubejs:tnt]");
        String g = "minecraft:gunpowder", d = "minecraft:sand";
        eq("雷のルーンでTNTが作れる", idOf(craft(3, 3, g, d, g, d, "irons_spellbooks:lightning_rune", d, g, d, g)), "minecraft:tnt");
        eq("元の材料ではTNTが作れない", idOf(craft(3, 3, g, d, g, d, g, d, g, d, g)), "minecraft:air");
        for (String need : new String[] { "irons_spellbooks:copper_spell_book", "create:copper_sheet", "create:zinc_ingot", "create:mechanical_press", "create:mechanical_saw", "create:depot" })
            ok("材料を作るレシピがある: " + need, byResult.containsKey(need));
    }

    /** 本物のプレス機とのこぎりを置き、手で運ぶ役だけテストがやる */
    void assembly() {
        var c = new BlockPos(AX, 120, AZ);
        for (var p : BlockPos.betweenClosed(c.offset(-8, -1, -8), c.offset(8, 6, 8))) level.setBlock(p, p.getY() == 119 ? Blocks.STONE.defaultBlockState() : Blocks.AIR.defaultBlockState(), 2);
        stand(level, AX, 125, AZ);
        var depot = c.offset(-4, 0, 0);
        var press = depot.above(2);
        var saw = c.offset(4, 0, 0);
        var motor = block("create:creative_motor").defaultBlockState();
        level.setBlock(depot, block("create:depot").defaultBlockState(), 3);
        level.setBlock(press, block("create:mechanical_press").defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH), 3);
        level.setBlock(press.south(), motor.setValue(BlockStateProperties.FACING, Direction.NORTH), 3);
        level.setBlock(saw, block("create:mechanical_saw").defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP), 3);
        for (Direction d : Direction.Plane.HORIZONTAL) level.setBlock(saw.relative(d), motor.setValue(BlockStateProperties.FACING, d.getOpposite()), 3);
        tick(20);

        ItemStack now = item("kubejs:rune_plate");
        int steps = 0, ticks = 0;
        while (!idOf(now).equals("irons_spellbooks:lightning_rune") && steps < 12) {
            boolean cut = steps % 3 == 1;
            var before = now.copy();
            var h = level.getCapability(Capabilities.ItemHandler.BLOCK, cut ? saw : depot, Direction.UP);
            if (h == null) throw new IllegalStateException("機械にアイテムを入れられない");
            if (!h.insertItem(0, now.copy(), false).isEmpty()) throw new IllegalStateException("機械が受け取らない: " + now);
            var around = new AABB(saw).inflate(3);
            ItemStack got = ItemStack.EMPTY;
            for (int i = 0; i < 1200 && got.isEmpty(); i++) {
                tick(1);
                ticks++;
                for (int s = 0; s < h.getSlots(); s++) {
                    var v = h.getStackInSlot(s);
                    if (!v.isEmpty() && !ItemStack.isSameItemSameComponents(v, before)) { got = v.copy(); h.extractItem(s, 64, false); break; }
                }
                for (var e : level.getEntitiesOfClass(ItemEntity.class, around)) { if (cut) got = e.getItem().copy(); e.discard(); }
            }
            if (got.isEmpty()) { add("工程" + (steps + 1) + "(" + (cut ? "のこぎり" : "プレス") + ")", false, "60秒待っても進まない"); return; }
            if (cut) for (int s = 0; s < h.getSlots(); s++) h.extractItem(s, 64, false);
            now = got;
            steps++;
        }
        eq("プレス→のこぎり→プレスを3周で雷のルーン", idOf(now) + " " + steps + "工程", "irons_spellbooks:lightning_rune 9工程");
        note("雷のルーン1個の加工時間(最低速の16RPM、運ぶ時間を除く): " + ticks / 20 + "秒");
    }

    // ---------- 電池とマナ ----------

    float mana() { return MagicData.getPlayerMagicData(player).getMana(); }
    ItemStack slot(int i) { return player.getInventory().getItem(i); }
    /** 魔導書を装備し、石の部屋の中に立つ */
    BlockPos ready(int y) {
        var c = new BlockPos(AX, y, AZ);
        player.getInventory().clearContent();
        room(level, c, Blocks.DEEPSLATE.defaultBlockState());
        stand(level, AX, y, AZ);
        look(Direction.EAST);
        tick(30);
        return c;
    }
    void look(Direction d) {
        float yaw = d.getAxis().isHorizontal() ? d.toYRot() : 0, pitch = d == Direction.UP ? -90 : d == Direction.DOWN ? 90 : 0;
        player.setYRot(yaw); player.setXRot(pitch); player.setYHeadRot(yaw);
    }
    /** 「選択した呪文を唱える」キーを押したときの処理 */
    boolean press() { boolean b = Utils.serverSideInitiateCast(player); tick(2); return b; }
    int holes(BlockPos c) {
        int n = 0;
        for (var p : BlockPos.betweenClosed(c.offset(-6, -6, -6), c.offset(6, 7, 6))) if (level.getBlockState(p).isAir()) n++;
        return n - 5 * 5 * 6;
    }
    ItemStack battery(int left) { var b = item("kubejs:crude_battery"); b.setDamageValue(200 - left); return b; }

    void battery() {
        ready(-40);
        player.getInventory().selected = 0;
        player.setItemInHand(InteractionHand.MAIN_HAND, grimoire());
        player.gameMode.useItem(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND);
        tick(2);
        var worn = Utils.getPlayerSpellbookStack(player);
        eq("魔導書は右クリックで装備できる", worn == null ? "なし" : idOf(worn), "kubejs:battery_grimoire");
        if (worn == null || worn.isEmpty()) Utils.setPlayerSpellbookStack(player, grimoire());

        var c = ready(-40);
        eq("電池なしはマナ0", mana(), 0.0f);
        press();
        eq("電池なしでは撃てない", holes(c), 0);

        player.getInventory().setItem(3, battery(200));
        tick(20);
        eq("満タンの電池でマナ100", mana(), 100.0f);
        tick(200);
        eq("持っているだけでは減らない", slot(3).getDamageValue(), 0);

        press();
        eq("1回撃つと9個掘れる", holes(c), 9);
        eq("1回で電池が10減る", slot(3).getDamageValue(), 10);
        press();
        eq("待ち時間1秒の間は撃てない", holes(c) + "個 電池" + slot(3).getDamageValue(), "9個 電池10");
        tick(30);

        int shots = 1;
        for (int i = 0; i < 30 && !slot(3).isEmpty(); i++) { room(level, c, Blocks.DEEPSLATE.defaultBlockState()); press(); tick(28); shots++; }
        eq("電池1個で20回撃てて、空になると消える", shots + " " + slot(3).isEmpty(), "20 true");
        tick(20);
        eq("使い切るとマナ0", mana(), 0.0f);
        eq("使い切ると画面のマナも0", shownMana, 0.0f);

        ready(-40);
        player.getInventory().setItem(3, battery(5));
        tick(20);
        eq("残り5の電池はマナ5", mana(), 5.0f);
        press();
        eq("足りないときは撃てず電池も減らない", holes(c) + "個 残り" + (200 - slot(3).getDamageValue()), "0個 残り5");

        ready(-40);
        player.getInventory().setItem(3, battery(200));
        player.getInventory().setItem(4, battery(5));
        tick(20);
        press();
        eq("減りかけの電池から先に使う", slot(4).isEmpty() + " 残り" + (200 - slot(3).getDamageValue()), "true 残り195");

        ready(-40);
        player.getInventory().selected = 0;
        player.getInventory().setItem(0, battery(200));
        tick(20);
        player.drop(true);
        tick(10);
        eq("電池を捨てるとマナ0", mana(), 0.0f);
        tick(20);
        eq("電池を捨てると画面のマナも0", shownMana, 0.0f);
        clearDrops(level, c);

        // 画面へ伝わるかは持つタイミングで変わりうるので、10通り試す
        var shown = new ArrayList<Integer>();
        for (int i = 0; i < 10; i++) {
            player.getInventory().clearContent();
            tick(31); // 10tick周期に対して1ずつずれる
            player.getInventory().setItem(3, battery(200));
            tick(20);
            shown.add(shownMana.intValue());
            tick(10);
        }
        eq("いつ電池を持っても画面のマナが100になる", shown, Collections.nCopies(10, 100));

        // 電池を手放してからのただ撃ち
        var free = new ArrayList<Integer>();
        for (int wait = 0; wait <= 10; wait++) {
            ready(-40);
            player.getInventory().setItem(0, battery(200));
            tick(20);
            player.drop(true);
            tick(wait);
            press();
            if (holes(c) > 0) free.add(wait);
            clearDrops(level, c);
        }
        eq("電池を捨てた直後(0〜10tick後)でもただ撃ちできない", free, "[]");

        ready(-40);
        player.getInventory().setItem(0, battery(200));
        tick(20);
        Utils.serverSideInitiateCast(player);
        player.drop(true);
        tick(5);
        eq("唱えると同時に捨ててもただ撃ちできない", holes(c), 0);
        clearDrops(level, c);

        // 詠唱に時間がかかる魔法を、唱えている途中で電池を捨てる
        var slow = SpellRegistry.getSpell("irons_spellbooks:fireball");
        for (boolean drop : new boolean[] { false, true }) {
            ready(100);
            player.getInventory().setItem(0, battery(200));
            tick(40);
            casts = 0;
            MagicData.getPlayerMagicData(player).getPlayerCooldowns().clearCooldowns();
            boolean began = slow.attemptInitiateCast(ItemStack.EMPTY, 1, level, player, CastSource.SPELLBOOK, true, "mainhand");
            tick(5);
            if (drop) player.drop(true);
            tick(100);
            eq("詠唱中に電池を" + (drop ? "捨てると魔法が止まる" : "持っていれば最後まで撃てる"), began + " " + casts + "回", drop ? "true 0回" : "true 1回");
            clearDrops(level, new BlockPos(AX, 100, AZ));
        }

        // 巻物は電池なしで使えて、電池も減らない
        for (int charge : new int[] { 0, 200 }) {
            ready(-40);
            if (charge > 0) player.getInventory().setItem(3, battery(charge));
            tick(20);
            casts = 0;
            MagicData.getPlayerMagicData(player).getPlayerCooldowns().clearCooldowns();
            SpellRegistry.getSpell("kubejs:lightning_dig").attemptInitiateCast(ItemStack.EMPTY, 1, level, player, CastSource.SCROLL, false, "mainhand");
            tick(10);
            if (charge == 0) eq("巻物は電池なしでも使える", casts + "回 " + holes(c) + "個", "1回 9個");
            else eq("巻物を使っても電池は減らない", casts + "回 電池" + slot(3).getDamageValue(), "1回 電池0");
        }

        ready(-40);
        player.setItemInHand(InteractionHand.OFF_HAND, battery(200));
        tick(20);
        eq("左手に持った電池も使える", mana(), 100.0f);
        player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
    }

    // ---------- 雷掘り ----------

    void lightning() {
        var c = ready(-40);
        for (Direction d : Direction.values()) {
            room(level, c, Blocks.DEEPSLATE.defaultBlockState());
            player.getInventory().setItem(3, battery(200));
            look(d);
            tick(25);
            var hit = (BlockHitResult) player.pick(8, 1, false);
            press();
            int good = 0;
            for (var p : BlockPos.betweenClosed(hit.getBlockPos().offset(-1, -1, -1), hit.getBlockPos().offset(1, 1, 1)))
                if (p.get(d.getAxis()) == hit.getBlockPos().get(d.getAxis()) && level.getBlockState(p).isAir()) good++;
            eq("向き " + d.getName() + " は正面の3x3だけ掘る", good + "/" + holes(c), "9/9");
        }

        look(Direction.EAST);
        room(level, c, Blocks.DEEPSLATE.defaultBlockState());
        player.getInventory().clearContent();
        player.getInventory().setItem(3, battery(200));
        tick(25);
        press();
        int drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(c).inflate(10)).stream().mapToInt(e -> e.getItem().getCount()).sum() + player.getInventory().countItem(Items.COBBLED_DEEPSLATE);
        eq("掘った石が9個落ちる", drops, 9);

        var spell = SpellRegistry.getSpell("kubejs:lightning_dig");
        for (int lv = 2; lv <= 3; lv++) {
            room(level, c, Blocks.DEEPSLATE.defaultBlockState());
            player.getInventory().setItem(3, battery(200));
            tick(25);
            spell.attemptInitiateCast(ItemStack.EMPTY, lv, level, player, CastSource.SPELLBOOK, true, "mainhand");
            tick(3);
            eq("レベル" + lv + "は奥行き" + lv + "で" + 9 * lv + "個、電池" + (5 + 5 * lv), holes(c) + "個 電池" + slot(3).getDamageValue(), 9 * lv + "個 電池" + (5 + 5 * lv));
        }

        for (String s : new String[] { "obsidian", "bedrock", "oak_planks", "chest", "create:andesite_casing" }) {
            room(level, c, block(s).defaultBlockState());
            player.getInventory().setItem(3, battery(200));
            tick(25);
            press();
            eq(s + " には発動せず電池も減らない", holes(c) + "個 電池" + slot(3).getDamageValue(), "0個 電池0");
        }

        // 混ざった壁: 掘れる物だけ掘り、チェストは残る
        room(level, c, Blocks.DEEPSLATE.defaultBlockState());
        var hit = ((BlockHitResult) player.pick(8, 1, false)).getBlockPos();
        level.setBlock(hit.above(), Blocks.CHEST.defaultBlockState(), 2);
        level.setBlock(hit.below(), Blocks.DEEPSLATE_DIAMOND_ORE.defaultBlockState(), 2);
        player.getInventory().clearContent();
        player.getInventory().setItem(3, battery(200));
        tick(25);
        press();
        eq("となりのチェストは壊れない", level.getBlockState(hit.above()).is(Blocks.CHEST) + " " + holes(c), "true 8");
        boolean dia = player.getInventory().countItem(Items.DIAMOND) > 0 || level.getEntitiesOfClass(ItemEntity.class, new AABB(c).inflate(10)).stream().anyMatch(e -> e.getItem().is(Items.DIAMOND));
        ok("ダイヤ鉱石からダイヤが出る", dia);

        // 届く距離
        for (int dist : new int[] { 7, 9 }) {
            var a = new BlockPos(AX, 150, AZ);
            for (var p : BlockPos.betweenClosed(a.offset(-3, -3, -3), a.offset(14, 6, 3))) level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
            stand(level, AX, 150, AZ);
            look(Direction.EAST);
            for (var p : BlockPos.betweenClosed(a.offset(dist, 0, -1), a.offset(dist, 2, 1))) level.setBlock(p, Blocks.STONE.defaultBlockState(), 2);
            player.getInventory().setItem(3, battery(200));
            tick(25);
            press();
            eq(dist + "マス先の石は" + (dist < 8 ? "掘れる" : "届かない"), level.getBlockState(a.offset(dist, 1, 0)).isAir(), dist < 8);
        }

        // 参考: つるはしとの比較(深層岩を27個)
        c = ready(-40);
        float one = speed(level, -40, Blocks.DEEPSLATE.defaultBlockState(), new ItemStack(Items.IRON_PICKAXE));
        note(String.format("Y-40の深層岩9個: 鉄つるはし%.0f秒、雷掘り1回(待ち時間1秒)。電池1個で最大180個", Math.ceil(1 / one) * 9 / 20));
    }

    // ---------- 機械と爆発 ----------

    /** 高さ2の隙間だけある石のかたまりの中で爆発させ、壊れた数を返す */
    int blast(int y, BlockState wall, java.util.function.Consumer<BlockPos> bomb, int wait) {
        var c = new BlockPos(AX, y, AZ);
        stand(level, AX, 180, AZ);
        for (var p : BlockPos.betweenClosed(c.offset(-6, -6, -6), c.offset(6, 7, 6))) level.setBlock(p, wall, 2);
        level.setBlock(c, Blocks.AIR.defaultBlockState(), 2);
        level.setBlock(c.above(), Blocks.AIR.defaultBlockState(), 2);
        bomb.accept(c);
        tick(wait);
        clearDrops(level, c);
        int n = 0;
        for (var p : BlockPos.betweenClosed(c.offset(-6, -6, -6), c.offset(6, 7, 6))) if (level.getBlockState(p).isAir()) n++;
        return n - 2;
    }

    void creeper(BlockPos c) {
        var e = net.minecraft.world.entity.EntityType.CREEPER.create(level);
        e.moveTo(c.getX() + 0.5, c.getY(), c.getZ() + 0.5);
        e.setPersistenceRequired(); // プレイヤーから遠くても消えないように
        level.addFreshEntity(e);
        e.ignite();
    }

    void loopholes() {
        server.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DOMOBSPAWNING).set(false, server);
        server.setDifficulty(Difficulty.NORMAL, true); // ピースフルだとクリーパーが消える
        var deep = Blocks.DEEPSLATE.defaultBlockState();
        ok("クリーパーは地上の高さなら石を壊せる", blast(64, Blocks.STONE.defaultBlockState(), this::creeper, 60) > 0);
        eq("クリーパーは深い石を壊せない", blast(-40, deep, this::creeper, 60), 0);
        ok("深くても土は壊せる", blast(-40, Blocks.DIRT.defaultBlockState(), this::creeper, 60) > 0);
        eq("火をつけた人のいない爆発でも深い石は壊れない", blast(-40, deep, c -> level.explode(null, c.getX() + 0.5, c.getY() + 0.5, c.getZ() + 0.5, 6, Level.ExplosionInteraction.BLOCK), 5), 0);
        int tnt = blast(-40, deep, c -> {
            level.setBlock(c, Blocks.TNT.defaultBlockState(), 3);
            net.minecraft.world.level.block.TntBlock.explode(level, c);
            level.removeBlock(c, false);
        }, 100);
        ok("TNTは深い石を壊せる", tnt > 0);
        note("TNT1個でY-40の深層岩が壊れる数: " + tnt + "個");
        var wither = net.minecraft.world.entity.EntityType.WITHER.create(level);
        ok("ウィザーは深い石を壊せない", !net.neoforged.neoforge.event.EventHooks.onEntityDestroyBlock(wither, new BlockPos(AX, -40, AZ), deep));
        ok("ウィザーは地上の高さなら壊せる", net.neoforged.neoforge.event.EventHooks.onEntityDestroyBlock(wither, new BlockPos(AX, 64, AZ), deep));
        server.setDifficulty(Difficulty.PEACEFUL, true);

        int top = deployer(100), low = deployer(-40);
        ok("デプロイヤーは地上の高さなら石を掘れる", top > 0);
        eq("デプロイヤーは深い石を掘れない(5分待っても)", low < 0 ? "掘れない" : low / 20.0 + "秒で掘れた", "掘れない");
    }

    /** つるはしを持たせたデプロイヤーが石を1個掘るまでのtick数。掘れなければ-1 */
    int deployer(int y) {
        var c = new BlockPos(AX, y, AZ);
        stand(level, AX, 180, AZ);
        for (var p : BlockPos.betweenClosed(c.offset(-3, -3, -3), c.offset(4, 3, 3))) level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "setblock " + c.getX() + " " + y + " " + c.getZ() + " create:deployer[facing=east]{Mode:\"PUNCH\"}");
        for (Direction d : new Direction[] { Direction.UP, Direction.NORTH }) { // 最高速の256RPMで回す
            var m = c.relative(d);
            server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "setblock " + m.getX() + " " + m.getY() + " " + m.getZ() + " create:creative_motor[facing=" + d.getOpposite().getName() + "]{ScrollValue:256}");
        }
        tick(5);
        var h = level.getCapability(Capabilities.ItemHandler.BLOCK, c, Direction.WEST);
        if (h == null) throw new IllegalStateException("デプロイヤーに持たせられない");
        ItemStack rest = new ItemStack(Items.IRON_PICKAXE);
        for (int s = 0; s < h.getSlots() && !rest.isEmpty(); s++) rest = h.insertItem(s, rest, false);
        if (!rest.isEmpty()) throw new IllegalStateException("デプロイヤーがつるはしを受け取らない");
        var target = c.east(2);
        level.setBlock(target, Blocks.DEEPSLATE.defaultBlockState(), 3);
        int n = 0;
        while (n < 6000 && !level.getBlockState(target).isAir()) { tick(1); n++; }
        for (var p : BlockPos.betweenClosed(c.offset(-3, -3, -3), c.offset(4, 3, 3))) level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
        clearDrops(level, c);
        return n >= 6000 ? -1 : n;
    }

    // ---------- クエスト ----------

    /** 前提の順に、必要な物を持つ・押す・実際に撃つ、で全部のクエストを進める */
    void quests() throws InterruptedException {
        var file = ServerQuestFile.INSTANCE;
        var data = file.getOrCreateTeamData(player);
        var all = file.collect(Quest.class);
        ok("クエストが読み込まれている(" + all.size() + "個)", all.size() > 0);
        eq("既定の言語が日本語", file.getFallbackLocale(), "ja_jp");

        var tr = file.getTranslationManager();
        var noText = new ArrayList<String>();
        var noItem = new ArrayList<String>();
        for (var q : all) {
            for (var k : new TranslationKey[] { TranslationKey.TITLE, TranslationKey.QUEST_SUBTITLE })
                if (tr.getStringTranslation(q, "en_us", k).orElse("").isEmpty()) noText.add(q.getCodeString() + " " + k);
            if (tr.getStringListTranslation(q, "en_us", TranslationKey.QUEST_DESC).orElse(List.of()).isEmpty()) noText.add(q.getCodeString() + " 本文");
            for (var t : q.getTasks()) if (t instanceof ItemTask i && (i.getItemStack().isEmpty() || idOf(i.getItemStack()).startsWith("ftb"))) noItem.add(t.getCodeString());
            for (var w : q.getRewards()) if (w instanceof ItemReward i && (i.getItem().isEmpty() || idOf(i.getItem()).startsWith("ftb"))) noItem.add(w.getCodeString());
        }
        eq("全クエストに題・副題・本文がある(英語設定でも日本語が出る)", noText, "[]");
        eq("課題と報酬のアイテムがすべて実在する", noItem, "[]");

        // 作れない・手に入らない物を要求していないか
        var made = new HashSet<String>();
        for (RecipeHolder<?> r : server.getRecipeManager().getRecipes()) {
            try { made.add(idOf(r.value().getResultItem(level.registryAccess()))); } catch (Exception ignored) { }
        }
        for (RecipeHolder<?> r : server.getRecipeManager().getRecipes())
            if (r.id().getPath().contains("andesite_casing")) made.add("create:andesite_casing"); // 右クリックで作る物は完成品を返さない
        made.add("irons_spellbooks:scroll"); // 宝箱から出る
        var hard = new TreeSet<String>();
        for (var q : all) for (var t : q.getTasks()) if (t instanceof ItemTask i && !made.contains(idOf(i.getItemStack()))) hard.add(idOf(i.getItemStack()));
        eq("要求する物はすべて作れる(巻物は宝箱)", hard, "[]");

        // 前の試験で付いた分を消してから、最初から遊ぶ
        for (String a : new String[] { "lightning_dig", "deep_lightning_dig" }) {
            var h = server.getAdvancements().get(id("kubejs:" + a));
            if (h == null) throw new IllegalStateException("進捗がない: " + a);
            player.getAdvancements().revoke(h, "done");
        }
        player.getInventory().clearContent();
        tick(40);
        for (var q : all) for (var t : q.getTasks()) data.resetProgress(t);
        eq("最初はどれも終わっていない", all.stream().filter(data::isCompleted).count(), 0);

        var left = new ArrayList<>(all);
        var stuck = new ArrayList<String>();
        var claim = new ArrayList<String>();
        int digs = 0;

        // 先に作ってしまった物: 前提が終わるまで保留され、終わった時点で持っていなくても完了になる
        var early = all.stream().filter(q -> q.getTasksAsList().get(0) instanceof ItemTask i && idOf(i.getItemStack()).equals("kubejs:battery_grimoire")).findFirst().orElseThrow();
        player.getInventory().setItem(0, item("kubejs:battery_grimoire"));
        waitUntil(() -> early.allTasksCompleted(data));
        ok("前提より先に作っても、完了は前提が終わるまで待つ", !data.isCompleted(early));

        while (!left.isEmpty()) {
            var next = left.stream().filter(q -> q.areDependenciesComplete(data)).findFirst().orElse(null);
            if (next == null) { left.forEach(q -> stuck.add(title(q) + ":始められない")); break; }
            left.remove(next);
            player.getInventory().clearContent();
            if (next == early) { waitUntil(() -> data.isCompleted(early)); ok("先に作った物は、前提が終わると自動で完了になる", data.isCompleted(early)); }
            else for (var t : next.getTasks()) {
                if (t instanceof ItemTask i) {
                    var one = i.getItemStack().copy();
                    for (long n = i.getMaxProgress(); n > 0; n -= one.getMaxStackSize()) { var s = one.copy(); s.setCount((int) Math.min(n, one.getMaxStackSize())); player.getInventory().add(s); }
                } else if (t instanceof CheckmarkTask) t.submitTask(data, player);
                else if (t instanceof AdvancementTask) {
                    int y = digs++ == 0 ? 64 : -40; // 1回目は浅い所、2回目は深い所で撃つ
                    if (y < 0) ok("浅い所の雷掘りでは「深層へ」は終わらない", !data.isCompleted(next));
                    ready(y);
                    player.getInventory().setItem(3, battery(200));
                    MagicData.getPlayerMagicData(player).getPlayerCooldowns().clearCooldowns();
                    tick(20);
                    press();
                }
            }
            player.inventoryMenu.broadcastChanges();
            waitUntil(() -> data.isCompleted(next));
            if (!data.isCompleted(next)) { stuck.add(title(next)); break; }
            player.getInventory().clearContent();
            clearDrops(level, player.blockPosition());
            for (var w : next.getRewards()) data.claimReward(player, w, false);
            for (var w : next.getRewards()) if (w instanceof ItemReward i) {
                int got = player.getInventory().countItem(i.getItem().getItem());
                if (got < i.getCount()) claim.add(title(next) + " " + idOf(i.getItem()) + " " + got + "/" + i.getCount());
            }
        }
        eq("最初から最後まで順番に進められる", stuck, "[]");
        eq("報酬が書いたとおりの数もらえる", claim, "[]");
        ok("章が完了になる", file.getAllChapters().stream().allMatch(data::isCompleted));
        player.getInventory().clearContent();
    }
    /** 持ち物の判定はゲーム内ではなく現実の1秒を待つので、こちらも実時間で待つ(最大5秒) */
    void waitUntil(java.util.function.BooleanSupplier done) throws InterruptedException {
        for (int i = 0; i < 100 && !done.getAsBoolean(); i++) { tick(1); Thread.sleep(50); }
    }
    String title(Quest q) { return q.getQuestFile().getTranslationManager().getStringTranslation(q, "ja_jp", TranslationKey.TITLE).orElse("?"); }

    void respawn() {
        ready(-40);
        player.getInventory().setItem(3, battery(200));
        tick(20);
        player.kill();
        tick(2);
        ok("死亡できる", player.isDeadOrDying());
        var old = player;
        player = server.getPlayerList().respawn(old, false, Entity.RemovalReason.KILLED);
        player.connection.player = player;
        player.setNoGravity(true);
        tick(20);
        eq("電池を落として復活するとマナ0", mana(), 0.0f);
        player.getInventory().setItem(3, battery(200));
        tick(20);
        eq("復活後も電池でマナが戻る", mana(), 100.0f);
    }
}
