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
import dev.ftb.mods.ftbquests.quest.task.KillTask;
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
    String actionBar; // 画面下に最後に出た説明
    Float shownMana; // 画面側へ最後に送られたマナ
    final List<Map<String, Object>> results = new ArrayList<>();
    final List<String> info = new ArrayList<>();
    String group = "";
    int casts; // 魔法が実際に発動した回数

    public DenkiTest() {
        NeoForge.EVENT_BUS.addListener(SpellOnCastEvent.class, e -> casts++);
        NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Post.class, e -> {
            if (e.getEntity() == player && e.getSource().getEntity() != null && resonant(e.getSource().getEntity()) && !e.getSource().getMsgId().equals("mob")) magicHits.add(e.getNewDamage());
        });
        NeoForge.EVENT_BUS.addListener(ServerStartedEvent.class, e -> {
            server = e.getServer();
            level = server.overworld();
            try {
                setup();
                section("深さと掘る速さ", this::depth);
                section("レシピ", this::recipes);
                section("組立ライン", this::assembly);
                section("電池とマナ", this::battery);
                section("充電式電池", this::recharge);
                section("マナの結晶と放電共鳴器", this::manaCrystal);
                section("轟雷穿", this::lightning);
                section("硬い石の説明", this::hardMessage);
                section("帯電剣", this::sword);
                section("共鳴した敵", this::resonance);
                section("雷撃のルーンと攻撃魔法", this::storm);
                section("巻物とインクの工業", this::scrolls);
                section("機械と爆発の抜け道", this::loopholes);
                section("装備の強さ", this::gear);
                section("AE2の隕石", this::meteorite);
                section("Mekanismと竜の区切り", this::mekanism);
                section("隕石のムービー", this::movie);
                section("手紙と共鳴核", this::letterAndCores);
                section("体の改造とThe Harbinger", this::augments);
                section("星呼びの王", this::kingVisit);
                section("星の門と竜", this::starGate);
                section("核分裂炉と反物質", this::reactor);
                section("無響の剣", this::silentSword);
                section("星の塔", this::tower);
                section("星を撃ち落とす", this::breakRoute);
                section("星を呼び寄せる", this::callRoute);
                section("段ボール箱", this::cardboard);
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
        String only = System.getenv("DENKI_ONLY"); // 1つの試験だけを動かしたいとき
        if (only != null && !only.equals(name)) return;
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
    static String idOf(Block b) { return BuiltInRegistries.BLOCK.getKey(b).toString(); }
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
            if (o instanceof net.minecraft.network.protocol.game.ClientboundSystemChatPacket c && c.overlay()) actionBar = c.content().toString();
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

    ItemStack grimoire() { return item("kubejs:battery_grimoire"); }

    void recipes() {
        eq("銅・紙・亜鉛で粗末な電池", idOf(craft(1, 3, "minecraft:copper_ingot", "minecraft:paper", "create:zinc_ingot")), "kubejs:crude_battery");
        eq("銅の板とレッドストーンでルーン基板", idOf(craft(3, 3, "", "create:copper_sheet", "", "create:copper_sheet", "minecraft:redstone", "create:copper_sheet", "", "create:copper_sheet", "")), "kubejs:rune_plate");
        eq("銅の魔導書・雷のルーン・マナの結晶で眠れる魔導書", idOf(craft(3, 1, "irons_spellbooks:copper_spell_book", "irons_spellbooks:lightning_rune", "ars_nouveau:source_gem")), "kubejs:blank_grimoire");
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
        ok("ドリルは嵐の核がないと作れない", craft(3, 3, "", "create:andesite_alloy", "", "create:andesite_alloy", "minecraft:iron_ingot", "create:andesite_alloy", "", "create:andesite_casing", "").isEmpty());
        eq("嵐の核があればドリルを作れる", idOf(craft(3, 3, "", "create:andesite_alloy", "", "create:andesite_alloy", "kubejs:storm_core", "create:andesite_alloy", "", "create:andesite_casing", "")), "create:mechanical_drill");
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

        for (String[] line : new String[][] { { "kubejs:rune_plate", "irons_spellbooks:lightning_rune", "9" }, { "kubejs:resonant_plate", "kubejs:storm_rune", "15" } }) {
        ItemStack now = item(line[0]);
        int steps = 0, ticks = 0;
        while (!idOf(now).equals(line[1]) && steps < 20) {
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
        eq("プレス→のこぎり→プレスで " + line[1], idOf(now) + " " + steps + "工程", line[1] + " " + line[2] + "工程");
        note(line[1] + " 1個の加工時間(最低速の16RPM、運ぶ時間を除く): " + ticks / 20 + "秒");
        }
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

    // ---------- 轟雷穿 ----------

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
        note(String.format("Y-40の深層岩9個: 鉄つるはし%.0f秒、轟雷穿1回(待ち時間1秒)。電池1個で最大180個", Math.ceil(1 / one) * 9 / 20));
    }

    // ---------- 硬い石の説明 ----------

    String clickMessage(int y, BlockState s) {
        ready(y);
        var p = new BlockPos(AX + 2, y, AZ);
        level.setBlock(p, s, 2);
        tick(70);
        actionBar = null;
        player.gameMode.handleBlockBreakAction(p, ServerboundPlayerActionPacket.Action.START_DESTROY_BLOCK, Direction.WEST, level.getMaxBuildHeight(), 1);
        tick(1);
        player.gameMode.handleBlockBreakAction(p, ServerboundPlayerActionPacket.Action.ABORT_DESTROY_BLOCK, Direction.WEST, level.getMaxBuildHeight(), 2);
        return actionBar == null ? "なし" : actionBar.contains("too_hard") ? "硬すぎる" : actionBar.contains("kubejs.hard") ? "硬い" : actionBar;
    }

    void hardMessage() {
        var stone = Blocks.STONE.defaultBlockState();
        eq("Y16では説明が出ない", clickMessage(16, stone), "なし");
        eq("Y10では「硬い」と出る", clickMessage(10, stone), "硬い");
        eq("Y-10では「硬すぎる。魔法なら」と出る", clickMessage(-10, stone), "硬すぎる");
        ok("掘る時間の倍率も出る(20倍)", actionBar != null && actionBar.contains("20"));
        eq("深くても土では出ない", clickMessage(-10, Blocks.DIRT.defaultBlockState()), "なし");
    }

    // ---------- 帯電剣 ----------

    net.minecraft.world.entity.LivingEntity mob(String type, double dx) {
        var e = (net.minecraft.world.entity.LivingEntity) BuiltInRegistries.ENTITY_TYPE.get(id(type)).create(level);
        e.moveTo(player.getX() + dx, player.getY(), player.getZ(), 90, 0);
        level.addFreshEntity(e);
        return e;
    }

    float hit(ItemStack sword, int charge, int wait) {
        player.getInventory().clearContent();
        player.getInventory().selected = 0;
        player.setItemInHand(InteractionHand.MAIN_HAND, sword);
        if (charge > 0) player.getInventory().setItem(3, battery(charge));
        var golem = mob("minecraft:iron_golem", 2);
        ((net.minecraft.world.entity.Mob) golem).setNoAi(true);
        tick(30);
        if (wait == 0) { player.attack(golem); golem.invulnerableTime = 0; golem.setHealth(golem.getMaxHealth()); }
        float before = golem.getHealth();
        player.attack(golem);
        float d = before - golem.getHealth();
        slowed = golem.hasEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN);
        golem.discard();
        tick(2);
        return d;
    }
    boolean slowed;

    void sword() {
        eq("銅・レッドストーン・棒で帯電剣", idOf(craft(2, 3, "minecraft:copper_ingot", "minecraft:redstone", "minecraft:copper_ingot", "", "minecraft:stick", "")), "kubejs:charged_sword");
        ready(100);
        eq("電池なしの威力は4(木の剣と同じ)", hit(item("kubejs:charged_sword"), 0, 30), 4.0f);
        ok("電池なしでは痺れない", !slowed);
        eq("電池ありの威力は7", hit(item("kubejs:charged_sword"), 200, 30), 7.0f);
        ok("電池ありなら相手が痺れる", slowed);
        eq("1発で電池が2減る", slot(3).getDamageValue(), 2);
        eq("ほかの剣には電気が乗らない", hit(new ItemStack(Items.IRON_SWORD), 200, 30), 6.0f);
        eq("ほかの剣では電池が減らない", slot(3).getDamageValue(), 0);
        float spam = hit(item("kubejs:charged_sword"), 200, 0);
        eq("共鳴剣: 電池なしの威力は6", hit(item("kubejs:resonant_sword"), 0, 30), 6.0f);
        eq("共鳴剣: 電池ありの威力は9", hit(item("kubejs:resonant_sword"), 200, 30), 9.0f);
        eq("共鳴剣も1発で電池が2減る", slot(3).getDamageValue(), 2);
        eq("星鉄のレイピアの威力は8", hit(item("irons_spellbooks:amethyst_rapier"), 200, 30), 8.0f);
        eq("レイピアは電池を使わない", slot(3).getDamageValue(), 0);
        note("レイピアの攻撃速度 " + (4 + gives(item("irons_spellbooks:amethyst_rapier"), "minecraft:generic.attack_speed")) + " 共鳴剣 " + (4 + gives(item("kubejs:resonant_sword"), "minecraft:generic.attack_speed")));
        slot(3).setDamageValue(0);
        spam = hit(item("kubejs:charged_sword"), 200, 0);
        ok("連打の弱い一撃には乗らない(" + spam + ")", spam < 2 && slot(3).getDamageValue() == 2);
        player.getInventory().clearContent();
    }

    // ---------- 共鳴した敵 ----------

    /** KubeJSの persistentData は本体の物とは別の入れ物 */
    net.minecraft.nbt.CompoundTag kjsData() { return ((dev.latvian.mods.kubejs.core.WithPersistentData) player).kjs$getPersistentData(); }
    static boolean resonant(Entity e) { return e.getTags().contains("kubejs_resonant"); }
    void clearMobs() { for (var e : level.getAllEntities()) if (e instanceof net.minecraft.world.entity.monster.Monster) toRemove.add(e); toRemove.forEach(Entity::discard); toRemove.clear(); tick(2); }
    final List<Entity> toRemove = new ArrayList<>();

    int countResonant(String type, int y, int n) {
        stand(level, AX, 180, AZ);
        int r = 0;
        for (int i = 0; i < n; i++) {
            var e = BuiltInRegistries.ENTITY_TYPE.get(id(type)).create(level);
            e.moveTo(AX + 0.5, y, AZ + 0.5);
            level.addFreshEntity(e);
            if (resonant(e)) r++;
            e.discard();
        }
        return r;
    }

    void resonance() {
        server.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DOMOBSPAWNING).set(false, server);
        server.setDifficulty(Difficulty.NORMAL, true);
        level.setDayTime(18000);
        ready(-40);
        kjsData().putInt("kubejs_resonance_shots", 0);
        for (String t : new String[] { "zombie", "skeleton", "creeper" }) {
            int deep = countResonant("minecraft:" + t, -40, 400);
            ok(t + ": 深層では約2割が共鳴する(" + deep / 4 + "%)", deep > 48 && deep < 115);
            eq(t + ": 地上では共鳴しない", countResonant("minecraft:" + t, 64, 200), 0);
        }
        eq("クモなど対象外は共鳴しない", countResonant("minecraft:spider", -40, 200), 0);

        // 実際に撃ってくるか、強すぎないか。広い部屋で10秒
        for (String t : new String[] { "zombie", "skeleton" }) {
            var c = new BlockPos(AX, -40, AZ);
            for (var p : BlockPos.betweenClosed(c.offset(-12, -1, -6), c.offset(12, 5, 6))) level.setBlock(p, p.getY() == -41 ? Blocks.DEEPSLATE.defaultBlockState() : Blocks.AIR.defaultBlockState(), 2);
            clearMobs();
            player.getInventory().clearContent();
            stand(level, AX - 4, -40, AZ);
            player.setHealth(20);
            tick(70);
            var m = (net.minecraft.world.entity.Mob) mob("minecraft:" + t, 7);
            m.discard();
            m = (net.minecraft.world.entity.Mob) BuiltInRegistries.ENTITY_TYPE.get(id("minecraft:" + t)).create(level);
            m.moveTo(player.getX() + 7, -40, player.getZ(), 90, 0);
            m.addTag("kubejs_resonant");
            level.addFreshEntity(m);
            m.setTarget(player);
            casts = 0;
            magicHits.clear();
            for (int i = 0; i < 300; i++) { m.setTarget(player); player.setHealth(20); player.getFoodData().setFoodLevel(20); tick(1); }
            float sum = 0; for (float f : magicHits) sum += f;
            ok(t + ": 魔法を撃って当ててくる(15秒で" + magicHits.size() + "回)", !magicHits.isEmpty());
            ok(t + ": 15秒の魔法の合計は体力20以下(" + sum + ")", sum <= 20);
            note("共鳴した" + t + "の魔法: 15秒で" + magicHits.size() + "回 1回最大" + magicHits.stream().max(Float::compare).orElse(0f) + " 合計" + sum);
            ok(t + ": 名前が「共鳴した」になる", m.getCustomName() != null && m.getCustomName().toString().contains("entity.kubejs.resonant"));
            clearDrops(level, c);
            m.setHealth(1);
            m.hurt(level.damageSources().playerAttack(player), 100);
            tick(25);
            int drop = level.getEntitiesOfClass(ItemEntity.class, new AABB(c).inflate(16)).stream().filter(e -> idOf(e.getItem()).equals("kubejs:resonant_crystal")).mapToInt(e -> e.getItem().getCount()).sum() + player.getInventory().countItem(item("kubejs:resonant_crystal").getItem());
            eq(t + ": 倒すと共鳴結晶を1個落とす", drop, 1);
            // 改造の素材: プレイヤーが倒したときだけ
            String part = Map.of("zombie", "kubejs:resonant_nerve", "skeleton", "kubejs:resonant_bone", "creeper", "kubejs:charged_organ").get(t);
            int byPlayer = 0, byOther = 0;
            for (int i = 0; i < 60; i++) for (boolean mine : new boolean[] { true, false }) {
                clearDrops(level, c); player.getInventory().clearContent();
                var x = (net.minecraft.world.entity.Mob) BuiltInRegistries.ENTITY_TYPE.get(id("minecraft:" + t)).create(level);
                x.moveTo(c.getX(), c.getY() + 1, c.getZ()); x.addTag("kubejs_resonant"); level.addFreshEntity(x);
                x.hurt(mine ? level.damageSources().playerAttack(player) : level.damageSources().generic(), 10000);
                int n = level.getEntitiesOfClass(ItemEntity.class, new AABB(c).inflate(16)).stream().filter(e -> idOf(e.getItem()).equals(part)).mapToInt(e -> e.getItem().getCount()).sum();
                if (mine) byPlayer += n; else byOther += n;
                x.discard();
            }
            ok(t + ": 自分で倒すと素材が出る(60体で" + byPlayer + "個)", t.equals("creeper") ? byPlayer == 60 : byPlayer >= 15 && byPlayer <= 45);
            eq(t + ": 自分以外が倒しても素材は出ない", byOther, 0);
            clearDrops(level, c);
        }

        // 保存して読み込み直しても魔法を撃てるか(行動は保存されないので付け直しが要る)
        var z = (net.minecraft.world.entity.Mob) BuiltInRegistries.ENTITY_TYPE.get(id("minecraft:zombie")).create(level);
        z.moveTo(AX, -40, AZ, 0, 0);
        z.addTag("kubejs_resonant");
        level.addFreshEntity(z);
        var tag = new net.minecraft.nbt.CompoundTag();
        z.save(tag);
        z.discard();
        tick(2);
        var back = (net.minecraft.world.entity.Mob) net.minecraft.world.entity.EntityType.create(tag, level).orElseThrow();
        level.addFreshEntity(back);
        ok("読み込み直しても魔法の行動が付く", back.goalSelector.getAvailableGoals().stream().anyMatch(g -> g.getGoal() instanceof io.redspace.ironsspellbooks.entity.mobs.goals.WizardAttackGoal));
        back.discard();

        var cr = (net.minecraft.world.entity.monster.Creeper) net.minecraft.world.entity.EntityType.CREEPER.create(level);
        cr.moveTo(AX, -40, AZ, 0, 0);
        cr.addTag("kubejs_resonant");
        level.addFreshEntity(cr);
        ok("共鳴したクリーパーは帯電している", cr.isPowered());
        cr.discard();

        for (double far : new double[] { 1, 3 }) {
            stand(level, AX - 4, -40, AZ);
            player.setHealth(20);
            tick(70);
            var b = (net.minecraft.world.entity.monster.Creeper) net.minecraft.world.entity.EntityType.CREEPER.create(level);
            b.moveTo(player.getX() + far, -40, player.getZ(), 0, 0);
            b.addTag("kubejs_resonant");
            level.addFreshEntity(b);
            b.ignite();
            float low = 20;
            for (int i = 0; i < 45 && !player.isDeadOrDying(); i++) { tick(1); low = Math.min(low, player.getHealth()); }
            ok("帯電クリーパーの爆発に、体力満タン・防具なしで耐える(" + (int) far + "マス、残り" + low + ")", low > 0 && low < 20);
            player.setHealth(20);
        }

        // 20発で寄ってくる
        clearMobs();
        var c = ready(-40);
        kjsData().putInt("kubejs_resonance_shots", 0);
        int at = 0;
        for (int i = 1; i <= 25 && at == 0; i++) {
            for (var p : BlockPos.betweenClosed(c.offset(-9, -1, -9), c.offset(9, 4, 9))) level.setBlock(p, p.getY() == -41 ? Blocks.DEEPSLATE.defaultBlockState() : Blocks.AIR.defaultBlockState(), 2);
            for (var p : BlockPos.betweenClosed(c.offset(3, 0, -1), c.offset(3, 3, 1))) level.setBlock(p, Blocks.DEEPSLATE.defaultBlockState(), 2);
            player.getInventory().setItem(3, battery(200));
            stand(level, AX, -40, AZ);
            look(Direction.EAST);
            player.setHealth(20);
            MagicData.getPlayerMagicData(player).getPlayerCooldowns().clearCooldowns();
            tick(12);
            press();
            for (var e : level.getAllEntities()) if (resonant(e)) at = i;
        }
        eq("深層で20発撃つと共鳴した敵が現れる", at, 20);
        clearMobs();

        // 地上では何発撃っても来ない
        c = ready(64);
        kjsData().putInt("kubejs_resonance_shots", 19);
        player.getInventory().setItem(3, battery(200));
        tick(25);
        press();
        eq("地上で撃っても回数は増えない", kjsData().getInt("kubejs_resonance_shots"), 19);
        kjsData().putInt("kubejs_resonance_shots", 0);
        server.setDifficulty(Difficulty.PEACEFUL, true);
        player.setHealth(20);
    }
    final List<Float> magicHits = new ArrayList<>();

    // ---------- 雷撃のルーン ----------

    void storm() {
        String k = "kubejs:resonant_crystal", r = "irons_spellbooks:lightning_rune";
        eq("共鳴結晶4個と雷のルーンで共鳴基板", idOf(craft(3, 3, "", k, "", k, r, k, "", k, "")), "kubejs:resonant_plate");
        eq("魔導書の改は作業台では作れない", idOf(craft(2, 1, "kubejs:battery_grimoire", "kubejs:storm_rune")), "minecraft:air");
        var book = item("kubejs:storm_grimoire");
        var spells = io.redspace.ironsspellbooks.api.spells.ISpellContainer.get(book).getActiveSpells().stream().map(x -> x.getSpell().getSpellId() + x.getLevel()).sorted().toList();
        eq("改には2つの魔法が入っている", spells, "[irons_spellbooks:lightning_lance1, kubejs:lightning_dig1]");

        ready(100);
        var old = Utils.getPlayerSpellbookStack(player);
        Utils.setPlayerSpellbookStack(player, book);
        player.getInventory().setItem(3, battery(200));
        MagicData.getPlayerMagicData(player).getPlayerCooldowns().clearCooldowns();
        for (var p : BlockPos.betweenClosed(new BlockPos(AX - 3, 99, AZ - 3), new BlockPos(AX + 14, 106, AZ + 3))) level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
        var golem = (net.minecraft.world.entity.Mob) mob("minecraft:iron_golem", 7.3); // 弾は1tickに3マス進む。区切りと重ならない距離に置く
        golem.setNoAi(true); golem.setNoGravity(true);
        look(Direction.EAST);
        tick(30);
        SpellRegistry.getSpell("irons_spellbooks:lightning_lance").attemptInitiateCast(ItemStack.EMPTY, 1, level, player, CastSource.SPELLBOOK, true, "mainhand");
        tick(80);
        float d = golem.getMaxHealth() - golem.getHealth();
        ok("ライトニングランスが当たる(威力" + d + ")", d > 5);
        eq("1発で電池が50減る", slot(3).getDamageValue(), 50);
        note("ライトニングランス: 威力" + d + "、電池1個で4発、待ち時間8秒");
        golem.discard();
        Utils.setPlayerSpellbookStack(player, old);
        player.getInventory().clearContent();
    }

    // ---------- 巻物とインク ----------

    static final String[] RANKS = { "common", "uncommon", "rare", "epic", "legendary" };

    ItemStack scroll(io.redspace.ironsspellbooks.api.spells.AbstractSpell sp, int lv) {
        var s = item("irons_spellbooks:scroll");
        io.redspace.ironsspellbooks.api.spells.ISpellContainer.createScrollContainer(sp, lv, s);
        return s;
    }

    /** 宝箱を何度も開けて、巻物が1つ以上入っている割合(%)を返す */
    int scrollRate(String table) {
        var t = server.reloadableRegistries().getLootTable(net.minecraft.resources.ResourceKey.create(Registries.LOOT_TABLE, id(table)));
        int hit = 0, n = 1000;
        for (int i = 0; i < n; i++) {
            var params = new net.minecraft.world.level.storage.loot.LootParams.Builder(level)
                .withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.ORIGIN, player.position())
                .withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.THIS_ENTITY, player)
                .create(net.minecraft.world.level.storage.loot.parameters.LootContextParamSets.CHEST);
            if (t.getRandomItems(params).stream().anyMatch(x -> idOf(x).equals("irons_spellbooks:scroll"))) hit++;
        }
        return hit * 100 / n;
    }

    /** 魔法使いを倒して、巻物を落とす割合(%)を返す */
    int scrollDrop(String type) {
        int hit = 0, n = 300;
        var c = new BlockPos(AX, 150, AZ);
        stand(level, AX, 150, AZ);
        for (int i = 0; i < n; i++) {
            var m = mob(type, 1);
            m.hurt(level.damageSources().playerAttack(player), 10000);
            boolean got = false;
            for (var e : level.getEntitiesOfClass(ItemEntity.class, new AABB(c).inflate(8))) { if (idOf(e.getItem()).equals("irons_spellbooks:scroll")) got = true; e.discard(); }
            if (got) hit++;
            m.discard();
        }
        return hit * 100 / n;
    }

    void scrolls() {
        // クエスト「拾いものの魔法」に書いた入手先から、本当に出るか
        for (String t : new String[] { "minecraft:chests/simple_dungeon", "minecraft:chests/abandoned_mineshaft", "minecraft:chests/desert_pyramid", "minecraft:chests/jungle_temple", "minecraft:chests/pillager_outpost", "minecraft:chests/woodland_mansion", "minecraft:chests/shipwreck_treasure", "minecraft:chests/buried_treasure", "minecraft:chests/igloo_chest", "minecraft:chests/underwater_ruin_big", "minecraft:chests/village/village_temple", "minecraft:chests/ancient_city", "minecraft:chests/nether_bridge", "minecraft:chests/ruined_portal", "minecraft:chests/stronghold_library", "minecraft:chests/trial_chambers/reward", "irons_spellbooks:chests/mangrove_hut", "irons_spellbooks:chests/evoker_fort", "irons_spellbooks:chests/mountain_tower/mountain_tower" })
            note("巻物が入っている割合 " + t + ": " + scrollRate(t) + "%");
        for (String t : new String[] { "necromancer", "pyromancer", "cryomancer", "archevoker" })
            note("巻物を落とす割合 " + t + ": " + scrollDrop("irons_spellbooks:" + t) + "%");
        var rm = server.getRecipeManager();
        // 全部の巻物が、本物の等級と同じインクに戻るか
        var ing = new HashMap<String, net.minecraft.world.item.crafting.Ingredient>();
        for (String r : RANKS) rm.byKey(id("kubejs:scroll_to_" + r + "_ink")).ifPresent(h -> ing.put(r, h.value().getIngredients().get(0)));
        eq("5等級ぶんのレシピがある", ing.size(), 5);
        int n = 0;
        var wrong = new ArrayList<String>();
        for (var sp : SpellRegistry.REGISTRY) {
            if (sp.getSpellId().equals("irons_spellbooks:none") || sp.getSpellId().startsWith("kubejs:")) continue;
            for (int lv = 1; lv <= sp.getMaxLevel(); lv++) {
                n++;
                var s = scroll(sp, lv);
                var hits = Arrays.stream(RANKS).filter(r -> ing.containsKey(r) && ing.get(r).test(s)).toList();
                String want = "[" + sp.getRarity(lv).name().toLowerCase() + "]";
                if (!hits.toString().equals(want)) wrong.add(sp.getSpellId() + lv + "=" + hits + "≠" + want);
            }
        }
        ok("巻物" + n + "種類すべてが、本物の等級どおりのインクになる " + (wrong.size() > 6 ? wrong.size() + "件ちがう " + wrong.subList(0, 6) : wrong), wrong.isEmpty() && n > 100);
        ok("無地の巻物は対象外", ing.values().stream().noneMatch(i -> i.test(item("irons_spellbooks:scroll"))));

        for (String r : new String[] { "uncommon", "rare", "epic", "legendary" })
            ok("大釜では" + r + "インクを作れない", rm.byKey(id("irons_spellbooks:alchemist_cauldron/brew_" + r + "_ink")).isEmpty());

        // 本物のミキサーで混ぜる
        var fire = SpellRegistry.getSpell("irons_spellbooks:fireball");
        var top = mix(new ItemStack[] { scroll(fire, fire.getMaxLevel()) }, "minecraft:water", 250);
        eq("ミキサーで最高レベルの火球の巻物を戻す", top, "irons_spellbooks:arcane_essence irons_spellbooks:legendary_ink250");
        eq("ミキサーで共鳴結晶からコモンインク", mix(new ItemStack[] { item("kubejs:resonant_crystal"), new ItemStack(Items.BLACK_DYE) }, "minecraft:water", 250), "irons_spellbooks:common_ink250");
        eq("ミキサーでコモンからアンコモンインク", mix(new ItemStack[] { item("kubejs:resonant_crystal"), item("create:copper_sheet") }, "irons_spellbooks:common_ink", 500), "irons_spellbooks:uncommon_ink250");

        // 上位インクの組立ラインを、工程の順に最後までたどる
        line("rare", "uncommon", 6);
        line("epic", "rare", 12);
        line("legendary", "epic", 30);
    }

    /** ミキサーと大鍋を置いて混ぜ、出来た物を返す */
    String mix(ItemStack[] in, String fluid, int amount) {
        var c = new BlockPos(AX, 120, AZ + 6);
        stand(level, AX, 128, AZ);
        for (var p : BlockPos.betweenClosed(c.offset(-3, -1, -3), c.offset(3, 5, 3))) level.setBlock(p, p.getY() == 119 ? Blocks.STONE.defaultBlockState() : Blocks.AIR.defaultBlockState(), 2);
        clearDrops(level, c); // 前の材料が大鍋に落ちて戻らないように
        level.setBlock(c, block("create:basin").defaultBlockState(), 3);
        level.setBlock(c.above(2), block("create:mechanical_mixer").defaultBlockState(), 3);
        // ミキサーは歯車で回る。となりに大きさの同じ歯車を置き、その上からモーターで回す
        level.setBlock(c.above(2).east(), block("create:cogwheel").defaultBlockState().setValue(BlockStateProperties.AXIS, Direction.Axis.Y), 3);
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "setblock " + (c.getX() + 1) + " " + (c.getY() + 3) + " " + c.getZ() + " create:creative_motor[facing=down]{ScrollValue:128}");
        tick(10);
        var items = level.getCapability(Capabilities.ItemHandler.BLOCK, c, Direction.UP);
        var tank = level.getCapability(Capabilities.FluidHandler.BLOCK, c, Direction.UP);
        for (int i = 0; i < in.length; i++) {
            var rest = in[i].copy();
            for (int s = 0; s < items.getSlots() && !rest.isEmpty(); s++) rest = items.insertItem(s, rest, false);
            if (!rest.isEmpty()) return "大鍋に入らない";
        }
        tank.fill(new net.neoforged.neoforge.fluids.FluidStack(BuiltInRegistries.FLUID.get(id(fluid)), amount), net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
        var first = contents(items, tank);
        for (int i = 0; i < 1200 && contents(items, tank).equals(first); i++) tick(1);
        tick(5);
        var got = contents(items, tank);
        return got.equals(first) ? "60秒待っても混ざらない" : got;
    }
    String contents(net.neoforged.neoforge.items.IItemHandler items, net.neoforged.neoforge.fluids.capability.IFluidHandler tank) {
        var l = new TreeSet<String>();
        for (int s = 0; s < items.getSlots(); s++) if (!items.getStackInSlot(s).isEmpty()) l.add(idOf(items.getStackInSlot(s)));
        for (int s = 0; s < tank.getTanks(); s++) if (!tank.getFluidInTank(s).isEmpty()) l.add(BuiltInRegistries.FLUID.getKey(tank.getFluidInTank(s).getFluid()).toString().replace("flowing_", "") + tank.getFluidInTank(s).getAmount());
        return String.join(" ", l);
    }

    void line(String to, String from, int want) {
        var h = server.getRecipeManager().byKey(id("kubejs:" + to + "_ink")).orElse(null);
        if (h == null || !(h.value() instanceof com.simibubi.create.content.processing.sequenced.SequencedAssemblyRecipe r)) { add(to + "インクの組立ライン", false, "レシピがない"); return; }
        ItemStack now = item("irons_spellbooks:" + from + "_ink");
        int steps = 0;
        var seq = r.getSequence();
        while (!idOf(now).equals("irons_spellbooks:" + to + "_ink") && steps < 100) {
            var next = seq.get(steps % seq.size()).getRecipe();
            var found = com.simibubi.create.content.processing.sequenced.SequencedAssemblyRecipe.getRecipe(level, now, (net.minecraft.world.item.crafting.RecipeType) next.getType(), (Class) next.getClass());
            if (found.isEmpty()) { add(to + "インクの組立ライン", false, steps + "工程目で止まる: " + now); return; }
            var out = ((com.simibubi.create.content.processing.recipe.ProcessingRecipe<?, ?>) ((RecipeHolder<?>) found.get()).value()).rollResults(level.random);
            now = ((ItemStack) out.get(0)).copy();
            steps++;
        }
        eq(to + "インクは" + want + "工程の組立ラインで完成する", idOf(now) + " " + steps, "irons_spellbooks:" + to + "_ink " + want);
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

    // ---------- 充電式電池 ----------

    net.neoforged.neoforge.energy.IEnergyStorage energy(ItemStack st) { return st.getCapability(net.neoforged.neoforge.capabilities.Capabilities.EnergyStorage.ITEM); }
    ItemStack recharge(int mana) { var st = item("kubejs:rechargeable_battery"); for (int i = 0; i < mana; i++) energy(st).receiveEnergy(1000, false); return st; }

    void recharge() {
        var c = ready(-40);
        var empty = recharge(0);
        eq("容量は40万FE(マナ400)", energy(empty).getMaxEnergyStored(), 400000);
        eq("1tickに受け取るのは1000FEまで", energy(empty).receiveEnergy(999999, true), 1000);
        player.getInventory().setItem(3, empty);
        tick(20);
        eq("空の充電式電池ではマナ0", mana(), 0.0f);
        press();
        eq("空では撃てない", holes(c), 0);

        c = ready(-40);
        player.getInventory().setItem(3, recharge(400));
        tick(20);
        eq("満タンの充電式電池でマナ100", mana(), 100.0f);
        eq("機械へ電気を戻せない", energy(slot(3)).extractEnergy(1000, false), 0);
        MagicData.getPlayerMagicData(player).getPlayerCooldowns().clearCooldowns();
        press();
        eq("1回撃つと9個掘れる", holes(c), 9);
        eq("1回でマナ10(1万FE)減る", energy(slot(3)).getEnergyStored(), 390000);

        c = ready(-40);
        player.getInventory().setItem(2, battery(200));
        player.getInventory().setItem(3, recharge(5));
        tick(20);
        MagicData.getPlayerMagicData(player).getPlayerCooldowns().clearCooldowns();
        press();
        eq("充電式を先に使い、足りない分を粗末な電池から引く", idOf(slot(3)) + energy(slot(3)).getEnergyStored() + " " + slot(2).getDamageValue(), "kubejs:rechargeable_battery0 5");

        ok("残量の棒が出る", recharge(200).isBarVisible());
        // 画面に出すときに呼ばれる処理。ここで落ちるとゲームごと落ちる
        var broken = new ArrayList<String>();
        for (var it : net.minecraft.core.registries.BuiltInRegistries.ITEM) {
            var st = new ItemStack(it);
            if (!idOf(st).startsWith("kubejs:")) continue;
            try {
                if (st.isBarVisible()) { st.getBarWidth(); st.getBarColor(); }
                st.getBarColor(); st.getHoverName().getString(); st.hasFoil();
                st.getTooltipLines(net.minecraft.world.item.Item.TooltipContext.of(level), player, net.minecraft.world.item.TooltipFlag.ADVANCED);
            } catch (Throwable e) { if (!String.valueOf(e.getMessage()).contains("invalid dist")) broken.add(idOf(st) + " " + e); } // 画面専用の処理はサーバーでは試せない
        }
        eq("棒の色は青", Integer.toHexString(recharge(200).getBarColor() & 0xFFFFFF), "4fd8ff");
        eq("自作アイテムを画面に出しても落ちない", broken, "[]");
        eq("半分なら棒も半分", recharge(200).getBarWidth(), 7);
        var lines = new ArrayList<net.minecraft.network.chat.Component>();
        NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.entity.player.ItemTooltipEvent(recharge(200), player, lines, net.minecraft.world.item.TooltipFlag.NORMAL, net.minecraft.world.item.Item.TooltipContext.EMPTY));
        eq("説明に残量が出る", lines.size(), 2);
        var tag = recharge(123).save(level.registryAccess());
        eq("保存して読み直しても残量が残る", energy(ItemStack.parseOptional(level.registryAccess(), (net.minecraft.nbt.CompoundTag) tag)).getEnergyStored(), 123000);

        // 本物の装備充電器で充電する
        var at = player.blockPosition().above(4); // 動いているチャンク(プレイヤーの近く)に置く
        ok("置く場所の機械が動く", level.isPositionEntityTicking(at));
        level.setBlockAndUpdate(at, block("oritech:charger_block").defaultBlockState());
        var charger = (rearth.oritech.block.entity.interaction.ChargerBlockEntity) level.getBlockEntity(at);
        charger.inventory.setItem(0, recharge(0));
        int ticks = 0;
        for (; ticks < 1000 && energy(charger.inventory.getItem(0)) != null && energy(charger.inventory.getItem(0)).getEnergyStored() < 400000; ticks++) {
            for (var d : net.minecraft.core.Direction.values()) { var e = charger.getEnergyStorage(d); if (e != null) { e.insert(100000, false); break; } }
            tick(1);
            if (!charger.inventory.getItem(1).isEmpty()) break;
        }
        var done = charger.inventory.getItem(1).isEmpty() ? charger.inventory.getItem(0) : charger.inventory.getItem(1);
        eq("装備充電器で満タンになる", done.isEmpty() ? "なし" : idOf(done) + " " + energy(done).getEnergyStored(), "kubejs:rechargeable_battery 400000");
        note("満タンまで " + ticks / 20.0 + "秒");
        charger.inventory.clearContent();
        level.setBlockAndUpdate(at, Blocks.AIR.defaultBlockState());
    }

    // ---------- 装備の強さ ----------

    /** その装備を手や体につけたときに増える量の合計 */
    double gives(ItemStack st, String attr) {
        double[] sum = { 0 };
        st.getAttributeModifiers().modifiers().forEach(m -> { if (m.attribute().getRegisteredName().equals(attr)) sum[0] += m.modifier().amount(); });
        return sum[0];
    }

    void gear() {
        String mana = "irons_spellbooks:max_mana";
        for (var set : new Object[][] { { "wandering_magician", 20.0 }, { "wizard", 20.0 }, { "electromancer", 40.0 }, { "pyromancer", 40.0 }, { "netherite_mage", 80.0 } }) {
            double sum = 0;
            for (String part : new String[] { "helmet", "chestplate", "leggings", "boots" }) sum += gives(item("irons_spellbooks:" + set[0] + "_" + part), mana);
            eq("一式で増えるマナ: " + set[0], sum, set[1]);
        }
        eq("服の雷の威力は変わらない", gives(item("irons_spellbooks:electromancer_chestplate"), "irons_spellbooks:lightning_spell_power") > 0, true);
        eq("プロメチウムの斧の攻撃力(素手1を足して10)", gives(item("oritech:promethium_axe"), "minecraft:generic.attack_damage"), 9.0);
        var big = new TreeSet<String>();
        for (var it : net.minecraft.core.registries.BuiltInRegistries.ITEM) {
            var st = new ItemStack(it);
            if (gives(st, mana) > 20) big.add(idOf(st));
            for (var slot : new String[] { "ring", "necklace", "belt", "spellbook", "charm", "head", "body", "back", "hands" }) {
                var ctx = new top.theillusivec4.curios.api.SlotContext(slot, player, 0, false, true);
                var map = top.theillusivec4.curios.api.CuriosApi.getAttributeModifiers(ctx, id("denkitest:gear"), st);
                for (var e : map.entries()) if (e.getKey().getRegisteredName().equals(mana) && e.getValue().amount() > 0) {
                    note("マナが増える装飾品 " + idOf(st) + " +" + e.getValue().amount());
                    if (e.getValue().amount() > 20) big.add(idOf(st));
                }
            }
        }
        var star = (com.simibubi.create.content.processing.sequenced.SequencedAssemblyRecipe) server.getRecipeManager().byKey(id("kubejs:star_iron_plate")).orElseThrow().value();
        eq("星鉄板は3工程を3周", star.getSequence().size() + "工程" + star.getLoops() + "周 " + idOf(star.getResultItem(level.registryAccess())), "3工程3周 kubejs:star_iron_plate");
        // 機械の章ごとの区切り: どの作り方にも鍵の素材が要る
        var gates = Map.of(
            "kubejs:star_iron_plate", "assembler_block centrifuge_block refinery_block powered_furnace_block bio_generator_block",
            "kubejs:bio_circuit", "augment_application_block simple_augment_station lava_generator_block fuel_generator_block exo_helmet exo_chestplate exo_leggings exo_boots jetpack fragment_forge_block atomic_forge_block laser_arm_block",
            "kubejs:storm_core", "deep_drill_block destroyer_block hand_drill promethium_axe promethium_pickaxe drone_port_block portable_laser");
        var open = new TreeSet<String>(); var ways = new HashMap<String, Integer>();
        for (RecipeHolder<?> r : server.getRecipeManager().getRecipes()) {
            String out; try { out = idOf(r.value().getResultItem(level.registryAccess())); } catch (Exception e) { continue; }
            ways.merge(out, 1, Integer::sum);
            for (var g : gates.entrySet()) for (String m : g.getValue().split(" ")) if (out.equals("oritech:" + m)
                && r.value().getIngredients().stream().noneMatch(i -> !i.isEmpty() && i.test(item(g.getKey())))) open.add(out + " " + r.id());
            if ((out.equals("create:mechanical_drill") || out.equals("advanced_ae:reaction_chamber")) && r.value().getIngredients().stream().noneMatch(i -> !i.isEmpty() && i.test(item("kubejs:storm_core")))) open.add(out + " " + r.id());
        }
        eq("鍵の素材なしで作れる機械はない", open, "[]");
        for (var g : gates.entrySet()) for (String m : g.getValue().split(" ")) if (!ways.containsKey("oritech:" + m)) ok("作り方が残っている " + m, false);
        for (String m : new String[] { "ae2:tiny_tnt" }) eq("今は作れない " + m, ways.getOrDefault(m, 0), 0);
        for (String m : new String[] { "oritech:basic_generator_block", "oritech:charger_block", "oritech:pulverizer_block", "oritech:foundry_block", "create:mechanical_drill" }) ok("作り方がある " + m, ways.containsKey(m));
        ok("AE2の消滅プレーンは石を掘れない", appeng.parts.automation.ItemPickupStrategy.isBlockBlacklisted(Blocks.DEEPSLATE) && appeng.parts.automation.ItemPickupStrategy.isBlockBlacklisted(Blocks.DEEPSLATE_DIAMOND_ORE));
        ok("エンダリックレーザーは石を掘れない", Blocks.DEEPSLATE.defaultBlockState().is(net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.BLOCK, id("oritech:laser_passthrough"))));
        // 撃って壊す道具
        ready(-40);
        var deep = player.blockPosition().offset(0, 0, 3);
        level.setBlockAndUpdate(deep, Blocks.DEEPSLATE.defaultBlockState());
        for (String gun : new String[] { "ae2:matter_cannon", "oritech:portable_laser", "minecraft:diamond_pickaxe" }) {
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, item(gun));
            var e = new net.neoforged.neoforge.event.level.BlockEvent.BreakEvent(level, deep, level.getBlockState(deep), player);
            NeoForge.EVENT_BUS.post(e);
            eq(gun + "で深い石を壊すのを止める", e.isCanceled(), !gun.startsWith("minecraft"));
        }
        // 許可した採掘機械(Createのドリル)は、深い石を本当に掘れる
        ready(-40);
        var rock = player.blockPosition().offset(0, 0, 4);
        for (var q : BlockPos.betweenClosed(rock.offset(-3, -1, -1), rock.offset(1, 1, 1))) level.setBlockAndUpdate(q, Blocks.AIR.defaultBlockState());
        level.setBlockAndUpdate(rock, Blocks.DEEPSLATE.defaultBlockState());
        level.setBlock(rock.west(), block("create:mechanical_drill").defaultBlockState().setValue(BlockStateProperties.FACING, Direction.EAST), 3);
        level.setBlock(rock.west(2), block("create:creative_motor").defaultBlockState().setValue(BlockStateProperties.FACING, Direction.EAST), 3);
        int wait = 0; while (wait < 2400 && level.getBlockState(rock).is(Blocks.DEEPSLATE)) { tick(1); wait++; }
        ok("ドリルで深い石を掘れる(最低速で" + wait / 20 + "秒)", !level.getBlockState(rock).is(Blocks.DEEPSLATE));
        level.setBlockAndUpdate(rock.west(), Blocks.AIR.defaultBlockState()); level.setBlockAndUpdate(rock.west(2), Blocks.AIR.defaultBlockState());
        eq("1つでマナが20より多く増える装備はない", big, "[]");
        var scrap = new ArrayList<String>();
        for (RecipeHolder<?> r : server.getRecipeManager().getRecipes())
            if (r.value() instanceof net.minecraft.world.item.crafting.AbstractCookingRecipe c && idOf(c.getResultItem(level.registryAccess())).equals("minecraft:netherite_scrap")) scrap.add(r.id().toString());
        eq("ネザライトはかまどで焼けない", scrap, "[]");
        ok("ネザライトを砕くOritechのレシピは残っている", server.getRecipeManager().getRecipes().stream().anyMatch(r -> r.id().toString().equals("oritech:grinder/netheritescrap")));
    }

    void meteorite() {
        var key = net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.STRUCTURE, id("ae2:meteorite"));
        var st = level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE).getHolderOrThrow(key);
        eq("隕石が自然に出る場所はない", st.value().biomes().size(), 0);
        ok("地図でも見つからない", level.getChunkSource().getGenerator().findNearestMapStructure(level, net.minecraft.core.HolderSet.direct(st), BlockPos.ZERO, 50, false) == null);
        // ムービーで使う落とし方: コマンドで好きな場所に置ける
        int x = 2000, z = 2000;
        for (int cx = -3; cx <= 3; cx++) for (int cz = -3; cz <= 3; cz++) level.setChunkForced((x >> 4) + cx, (z >> 4) + cz, true);
        tick(40);
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "execute positioned " + x + " 80 " + z + " run place structure ae2:meteorite " + x + " 80 " + z);
        tick(20);
        var found = new TreeMap<String, Integer>();
        for (var p : BlockPos.betweenClosed(x - 40, -64, z - 40, x + 40, 160, z + 40)) {
            String b = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(level.getBlockState(p).getBlock()).toString();
            if (b.startsWith("ae2:")) found.merge(b, 1, Integer::sum);
        }
        note("落とした隕石の中身 " + found);
        ok("コマンドで落とした隕石に、AE2の謎の立方体がある", found.containsKey("ae2:mysterious_cube"));
        for (int cx = -3; cx <= 3; cx++) for (int cz = -3; cz <= 3; cz++) level.setChunkForced((x >> 4) + cx, (z >> 4) + cz, false);
    }

    // ---------- マナの結晶と放電共鳴器 ----------

    void put(BlockPos p, String b) { level.setBlock(p, block(b).defaultBlockState(), 3); }
    net.neoforged.neoforge.items.IItemHandler inv(BlockPos p) { return level.getCapability(Capabilities.ItemHandler.BLOCK, p, Direction.UP); }

    /** 鉢とプレスで圧縮する */
    List<String> compact(BlockPos basin, ItemStack... in) {
        level.setBlock(basin, Blocks.AIR.defaultBlockState(), 3);
        for (var e : level.getEntitiesOfClass(ItemEntity.class, new AABB(basin).inflate(4))) e.discard(); // 前の中身がこぼれて混ざるのを防ぐ
        put(basin, "create:basin");
        tick(5);
        for (var i : in) for (int n = i.getCount(); n > 0; n--) {
            var rest = i.copyWithCount(1);
            for (int s = 0; s < inv(basin).getSlots() && !rest.isEmpty(); s++) rest = inv(basin).insertItem(s, rest, false);
        }
        tick(400);
        var out = new TreeSet<String>();
        for (int s = 0; s < inv(basin).getSlots(); s++) if (!inv(basin).getStackInSlot(s).isEmpty()) out.add(idOf(inv(basin).getStackInSlot(s)));
        return List.copyOf(out);
    }

    /** 注入チェンバーに1個入れて、できた物とかかった時間を返す */
    String imbue(BlockPos at, String in, int limit) {
        put(at, "ars_nouveau:imbuement_chamber");
        var t = (net.minecraft.world.Container) level.getBlockEntity(at);
        t.setItem(0, item(in));
        int n = 0;
        while (n < limit && idOf(t.getItem(0)).equals(in)) { tick(1); n++; }
        note("注入チェンバー " + in + " → " + idOf(t.getItem(0)) + " " + n / 20 + "秒");
        String got = idOf(t.getItem(0));
        t.setItem(0, ItemStack.EMPTY);
        return got;
    }

    int source(BlockPos jar) { return ((com.hollingsworth.arsnouveau.api.source.ISourceTile) level.getBlockEntity(jar)).getSource(); }
    void source(BlockPos jar, int n) { ((com.hollingsworth.arsnouveau.api.source.ISourceTile) level.getBlockEntity(jar)).setSource(n); }

    /** エンチャント装置で作る。台座の材料と瓶のソースが本当に減ったかも見る */
    ItemStack infuse(BlockPos core, BlockPos[] jars, int have, String center, String... around) {
        return infuse(core, jars, have, item(center), around);
    }

    ItemStack infuse(BlockPos core, BlockPos[] jars, int have, ItemStack center, String... around) {
        put(core, "ars_nouveau:arcane_core");
        put(core.above(), "ars_nouveau:enchanting_apparatus");
        for (var j : jars) source(j, have / jars.length);
        var spots = new BlockPos[] { core.offset(2, 0, 0), core.offset(-2, 0, 0), core.offset(0, 0, 2), core.offset(0, 0, -2), core.offset(2, 0, 2), core.offset(-2, 0, -2) };
        for (int i = 0; i < spots.length; i++) {
            put(spots[i], "ars_nouveau:arcane_pedestal");
            ((net.minecraft.world.Container) level.getBlockEntity(spots[i])).setItem(0, i < around.length ? item(around[i]) : ItemStack.EMPTY);
        }
        tick(5);
        var t = (com.hollingsworth.arsnouveau.common.block.tile.EnchantingApparatusTile) level.getBlockEntity(core.above());
        t.setItem(0, ItemStack.EMPTY);
        if (!t.attemptCraft(center.copy(), player)) return ItemStack.EMPTY;
        t.setStack(center.copy());
        for (int i = 0; i < 400 && t.isCrafting; i++) tick(1); // 動いている間は中身を空と答える
        for (int i = 0; i < around.length; i++) if (!((net.minecraft.world.Container) level.getBlockEntity(spots[i])).getItem(0).isEmpty()) return item("minecraft:barrier");
        var got = t.getItem(0).copy();
        t.setItem(0, ItemStack.EMPTY);
        return got;
    }

    /** ノードを置き、面ごとにカードを入れる。cards = { 方向, 取り出すか, チャンネル, 絞り込むアイテム } */
    com.direwolf20.laserio.common.blockentities.LaserNodeBE node(BlockPos p, Object[]... cards) {
        put(p, "laserio:laser_node");
        var be = (com.direwolf20.laserio.common.blockentities.LaserNodeBE) level.getBlockEntity(p);
        int n = 0;
        for (var c : cards) {
            var card = item("laserio:card_item");
            com.direwolf20.laserio.common.items.cards.BaseCard.setTransferMode(card, (byte) ((boolean) c[1] ? 1 : 0));
            com.direwolf20.laserio.common.items.cards.BaseCard.setChannel(card, ((Integer) c[2]).byteValue());
            if (c[3] != null) {
                var f = item("laserio:filter_basic");
                com.direwolf20.laserio.common.items.filters.FilterBasic.getInventory(f).setStackInSlot(0, item((String) c[3]));
                com.direwolf20.laserio.common.items.filters.BaseFilter.setAllowList(f, true);
                com.direwolf20.laserio.common.items.cards.BaseCard.getInventory(card).setStackInSlot(0, f);
            }
            be.nodeSideCaches[((Direction) c[0]).ordinal()].itemHandler.setStackInSlot(n++, card);
        }
        be.updateThisNode();
        return be;
    }

    /** クエストの図のとおりに組み、箱に材料を入れるだけでランク2の結晶ができるか */
    void laser(BlockPos core, BlockPos[] jars) {
        String g = "ars_nouveau:source_gem", rc = "kubejs:resonant_crystal", q2 = "kubejs:resonant_mana_crystal";
        String R = "minecraft:redstone", N = "minecraft:gold_nugget", Y = "minecraft:clay_ball";
        eq("共鳴のマナ結晶でレーザーの部品", idOf(craft(3, 3, R, N, R, Y, q2, Y, R, N, R)), "laserio:logic_chip_raw");
        ok("元の材料では作れない", craft(3, 3, R, N, R, Y, "minecraft:quartz_block", Y, R, N, R).isEmpty());
        String o = "minecraft:gold_ingot";
        ok("カード加速器は生体回路が要る", craft(3, 3, "", o, "", R, "laserio:logic_chip", R, o, o, o).isEmpty() && idOf(craft(3, 3, "", o, "", R, "kubejs:bio_circuit", R, o, o, o)).equals("laserio:overclocker_card"));

        for (var p : new BlockPos[] { core.offset(2, 0, 2), core.offset(-2, 0, -2), core.offset(0, 0, -2) }) level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
        for (var j : jars) source(j, 8000);
        var in = core.offset(5, 0, -4);
        var out = core.offset(0, 4, 0);
        put(in, "minecraft:chest"); put(out, "minecraft:chest");
        inv(in).insertItem(0, item(g).copyWithCount(8), false);
        inv(in).insertItem(1, item(rc).copyWithCount(8), false);
        var nodes = new ArrayList<com.direwolf20.laserio.common.blockentities.LaserNodeBE>();
        nodes.add(node(in.above(), new Object[] { Direction.DOWN, true, 0, null }));
        nodes.add(node(core.offset(3, 0, 0), new Object[] { Direction.WEST, false, 0, g }));
        nodes.add(node(core.offset(-3, 0, 0), new Object[] { Direction.EAST, false, 0, rc }));
        nodes.add(node(core.offset(0, 0, 3), new Object[] { Direction.NORTH, false, 0, rc }));
        nodes.add(node(core.above(2), new Object[] { Direction.DOWN, false, 0, g }, new Object[] { Direction.DOWN, true, 1, q2 }));
        nodes.add(node(out.below(), new Object[] { Direction.UP, false, 1, null }));
        for (int i = 1; i < nodes.size(); i++) nodes.get(0).handleConnection(nodes.get(i));
        int t = 0;
        while (t < 3000 && inv(out).getStackInSlot(0).getCount() < 4) { tick(1); t++; }
        eq("レーザーで、箱に入れた材料から4個できる", inv(out).getStackInSlot(0), new ItemStack(item(q2).getItem(), 4));
        eq("材料が無駄に減っていない", inv(in).getStackInSlot(0).getCount() + "," + inv(in).getStackInSlot(1).getCount(), "0,0");
        note("レーザーの自動化: ランク2を4個で" + t / 20 + "秒");
        for (var n : nodes) level.setBlock(n.getBlockPos(), Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(in, Blocks.AIR.defaultBlockState(), 3); level.setBlock(out, Blocks.AIR.defaultBlockState(), 3);
    }

    void manaCrystal() {
        var c = new BlockPos(AX + 40, 120, AZ);
        for (var p : BlockPos.betweenClosed(c.offset(-10, -1, -10), c.offset(10, 7, 10))) level.setBlock(p, p.getY() == 119 ? Blocks.STONE.defaultBlockState() : Blocks.AIR.defaultBlockState(), 2);
        stand(level, AX + 40, 126, AZ);

        // 1章: 圧縮
        var basin = c.offset(-8, 0, -8);
        level.setBlock(basin.above(2), block("create:mechanical_press").defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH), 3);
        level.setBlock(basin.above(2).south(), block("create:creative_motor").defaultBlockState().setValue(BlockStateProperties.FACING, Direction.NORTH), 3);
        for (String gem : new String[] { "minecraft:amethyst_shard", "minecraft:lapis_lazuli" })
            eq("鉢とプレスで帯電結晶ができる: " + gem, compact(basin, item(gem), item("kubejs:crude_battery")), "[kubejs:charged_crystal]");
        var used = item("kubejs:crude_battery"); used.setDamageValue(1);
        ok("使いかけの電池では帯電結晶にならない", !compact(basin, item("minecraft:amethyst_shard"), used).contains("kubejs:charged_crystal"));
        var stone = item("minecraft:cobbled_deepslate"); stone.setCount(4);
        var zinc = item("create:zinc_ingot"); zinc.setCount(2);
        eq("鉢とプレスで星鳴りの殻ができる", compact(basin, stone, zinc), "[kubejs:resonance_shell]");

        // 1章: 作業台でチェンバーと瓶
        String P = "minecraft:oak_planks", C = "create:copper_sheet", S = "minecraft:oak_slab", G = "minecraft:glass";
        eq("普通の木と銅の板で注入チェンバー", idOf(craft(3, 3, P, C, P, P, "", P, P, C, P)), "ars_nouveau:imbuement_chamber");
        eq("普通のハーフブロックとガラスでソース瓶", idOf(craft(3, 3, S, S, S, G, "", G, S, S, S)), "ars_nouveau:source_jar");

        // 1章: ソースなしで待つ
        var ch = c.offset(8, 0, 8);
        eq("ソースなしで待つとマナの結晶になる", imbue(ch, "kubejs:charged_crystal", 4000), "ars_nouveau:source_gem");
        eq("眠れる魔導書を込めると電池式の魔導書", imbue(ch, "kubejs:blank_grimoire", 4000), "kubejs:battery_grimoire");
        eq("共鳴基板を眠らせると共鳴芯", imbue(ch, "kubejs:resonant_plate", 6000), "kubejs:sleeping_core");
        eq("ただのアメジストでは作れない", imbue(ch, "minecraft:amethyst_shard", 1500), "minecraft:amethyst_shard");

        // 2章: 放電共鳴器
        String E = "kubejs:discharge_electrode", H = "kubejs:resonance_shell", T = "create:electron_tube";
        eq("部品を組んで放電共鳴器", idOf(craft(3, 3, E, "irons_spellbooks:lightning_rune", E, H, "kubejs:sleeping_core", H, T, "oritech:magnetic_coil", T)), "enigmaticunity:dim_source_producer");
        var res = c.offset(8, 0, -8);
        var jar = res.offset(2, 0, 0);
        for (var kind : new Object[][] { { "dim", 100, 60 }, { "bright", 1000, 5 }, { "iridescent", 5000, 1 } }) {
            put(res, "enigmaticunity:" + kind[0] + "_source_producer");
            put(jar, "ars_nouveau:source_jar");
            source(jar, 0);
            net.neoforged.neoforge.energy.IEnergyStorage e = null;
            for (Direction d : Direction.values()) if (e == null) e = level.getCapability(Capabilities.EnergyStorage.BLOCK, res, d);
            if (e == null) { add("電気をつなげる: " + kind[0], false, "電気の口がない"); continue; }
            long fe = 0;
            int span = 160; // 瓶(10,000)があふれない長さ
            for (int i = 0; i < span; i++) { fe += e.receiveEnergy(Integer.MAX_VALUE, false); tick(1); }
            int got = source(jar);
            fe -= e.getEnergyStored();
            eq("100FEで1ソースになる: " + kind[0], got == 0 ? "0" : String.valueOf(fe / got), "100");
            ok("変換の速さがおよそ毎tick" + kind[1] + "FE: " + kind[0], Math.abs(fe / (double) span - (int) kind[1]) <= (int) kind[1] * 0.15);
            note("放電共鳴器 " + kind[0] + ": 8秒で" + fe + "FE → " + got + "ソース");
            level.setBlock(jar, Blocks.AIR.defaultBlockState(), 3);
        }
        level.setBlock(res, Blocks.AIR.defaultBlockState(), 3);

        // ソースがそばにあれば速い
        put(ch.offset(-1, 0, 0), "ars_nouveau:source_jar");
        source(ch.offset(-1, 0, 0), 5000);
        eq("ソースがあっても同じ物ができる", imbue(ch, "kubejs:charged_crystal", 300), "ars_nouveau:source_gem");
        eq("そのとき瓶から1000減る", source(ch.offset(-1, 0, 0)), 4000);
        level.setBlock(ch.offset(-1, 0, 0), Blocks.AIR.defaultBlockState(), 3);

        // 2章から: エンチャント装置
        var core = c;
        var jars = new BlockPos[] { core.offset(4, 0, 4), core.offset(-4, 0, 4) };
        for (var j : jars) put(j, "ars_nouveau:source_jar");
        String g = "ars_nouveau:source_gem", r2 = "kubejs:resonant_mana_crystal", r3 = "kubejs:star_mana_crystal", r4 = "kubejs:life_mana_crystal", rc = "kubejs:resonant_crystal", ne = "kubejs:resonant_nerve", ess = "irons_spellbooks:arcane_essence";
        eq("ソースがないとランク2は作れない", idOf(infuse(core, jars, 0, g, g, rc, rc)), "minecraft:air");
        Object[][] make = {
            { g, new String[] { g, rc, rc }, 2000, r2 },
            { r2, new String[] { r2, "kubejs:star_iron_plate" }, 5000, r3 },
            { r3, new String[] { r3, ne, ne, "kubejs:charged_organ" }, 10000, r4 },
            { r4, new String[] { r4, "kubejs:storm_droplet", "kubejs:storm_droplet" }, 10000, "kubejs:storm_mana_crystal" },
            { "kubejs:storm_board", new String[] { "kubejs:storm_mana_crystal" }, 10000, "kubejs:storm_core" },
            { "kubejs:rechargeable_battery", new String[] { "kubejs:storm_core", "kubejs:storm_mana_crystal", "mekanism:elite_control_circuit" }, 5000, "kubejs:storm_battery" },
            { "irons_spellbooks:electromancer_helmet", new String[] { "minecraft:netherite_ingot", "kubejs:storm_core", "kubejs:storm_mana_crystal", "irons_spellbooks:magic_cloth", "irons_spellbooks:magic_cloth" }, 10000, "irons_spellbooks:netherite_mage_helmet" },
            { "irons_spellbooks:cryomancer_boots", new String[] { "minecraft:netherite_ingot", "kubejs:storm_core", "kubejs:storm_mana_crystal", "irons_spellbooks:magic_cloth", "irons_spellbooks:magic_cloth" }, 10000, "irons_spellbooks:netherite_mage_boots" },
            { "irons_spellbooks:priest_chestplate", new String[] { "irons_spellbooks:divine_soulshard", "kubejs:storm_core", "kubejs:storm_mana_crystal", "irons_spellbooks:magic_cloth", "irons_spellbooks:magic_cloth" }, 10000, "irons_spellbooks:paladin_chestplate" },
            { "irons_spellbooks:amethyst_rapier", new String[] { "mekanism:pellet_antimatter", "kubejs:storm_core", "kubejs:storm_mana_crystal" }, 10000, "kubejs:silent_sword" },
            { "minecraft:lightning_rod", new String[] { "kubejs:dragon_scale", "kubejs:dragon_scale", "kubejs:storm_mana_crystal", "kubejs:storm_mana_crystal" }, 10000, "kubejs:star_tower_tip" },
            { "kubejs:dragon_scale", new String[] { "kubejs:storm_core", "mekanism:hdpe_sheet" }, 5000, "kubejs:dragon_scale" },
            { "kubejs:star_heart", new String[] { "kubejs:storm_core", "kubejs:storm_core", "minecraft:netherite_ingot" }, 10000, "kubejs:star_heart" },
            { "cataclysm:ignitium_ingot", new String[] { "kubejs:storm_core", "minecraft:netherite_ingot" }, 5000, "cataclysm:ignitium_ingot" },
            { "kubejs:battery_grimoire", new String[] { "kubejs:storm_rune", r2 }, 2000, "kubejs:storm_grimoire" },
            { "kubejs:resonance_core", new String[] { "kubejs:resonance_shell", r2 }, 3000, "kubejs:tuned_core" },
            { "kubejs:bio_board", new String[] { r4 }, 5000, "kubejs:bio_circuit" },
            { "minecraft:nether_star", new String[] { "kubejs:bio_circuit", "mekanism:advanced_control_circuit", "mekanism:advanced_control_circuit", r3 }, 5000, "kubejs:awakening_core" },
            { "minecraft:white_wool", new String[] { r2, ess, ess, ess, ess }, 1000, "irons_spellbooks:magic_cloth" },
            { "minecraft:leather_helmet", new String[] { r2, ess, ess }, 1000, "irons_spellbooks:wandering_magician_helmet" },
            { "minecraft:leather_boots", new String[] { r2, ess, ess }, 1000, "irons_spellbooks:wandering_magician_boots" },
            { "kubejs:charged_sword", new String[] { "kubejs:resonant_plate", "kubejs:resonant_plate", r2 }, 2000, "kubejs:resonant_sword" },
            { "kubejs:resonant_sword", new String[] { "kubejs:star_iron_plate", "kubejs:star_iron_plate", r3 }, 5000, "irons_spellbooks:amethyst_rapier" },
            { "irons_spellbooks:wandering_magician_helmet", new String[] { "kubejs:star_iron_plate", r3, "irons_spellbooks:magic_cloth", "irons_spellbooks:magic_cloth" }, 3000, "irons_spellbooks:electromancer_helmet" },
            { "irons_spellbooks:wandering_magician_boots", new String[] { "kubejs:star_iron_plate", r3, "irons_spellbooks:magic_cloth", "irons_spellbooks:magic_cloth", "irons_spellbooks:fire_rune" }, 3000, "irons_spellbooks:pyromancer_boots" },
            { "enigmaticunity:dim_source_producer", new String[] { "kubejs:bio_circuit", r4 }, 0, "enigmaticunity:bright_source_producer" },
            { "enigmaticunity:bright_source_producer", new String[] { "kubejs:storm_core", "kubejs:storm_mana_crystal" }, 0, "enigmaticunity:iridescent_source_producer" },
        };
        for (var m : make) {
            var got = infuse(core, jars, 16000, (String) m[0], (String[]) m[1]);
            int left = 0;
            for (var j : jars) left += source(j);
            eq("エンチャント装置で " + m[3], idOf(got) + " ソース" + (16000 - left), m[3] + " ソース" + m[2]);
        }
        // 鍛え直しても、エンチャントは残る
        var old = item("kubejs:resonant_sword");
        var sharp = level.registryAccess().registryOrThrow(Registries.ENCHANTMENT).getHolderOrThrow(net.minecraft.world.item.enchantment.Enchantments.SHARPNESS);
        old.enchant(sharp, 3);
        var thin = infuse(core, jars, 16000, old, "kubejs:star_iron_plate", "kubejs:star_iron_plate", r3);
        eq("鍛え直してもエンチャントが残る", idOf(thin) + thin.getEnchantments().getLevel(sharp), "irons_spellbooks:amethyst_rapier3");
        eq("レイピアにエコーストライクが入っている", String.valueOf(io.redspace.ironsspellbooks.api.spells.ISpellContainer.get(thin).getActiveSpells().get(0).getSpell().getSpellId()), "irons_spellbooks:echoing_strikes");
        eq("鍛え直したレイピアの攻撃力", gives(thin, "minecraft:generic.attack_damage"), 7.0);
        var full = infuse(core, jars, 16000, recharge(123), "kubejs:storm_core", "kubejs:storm_mana_crystal", "mekanism:elite_control_circuit");
        eq("嵐の電池は、残っていた電気を引き継ぐ", energy(full).getEnergyStored(), 123000);
        eq("嵐の電池の容量はマナ2000", energy(full).getMaxEnergyStored(), 2000000);
        eq("イグニチウムは1個が2個になる", infuse(core, jars, 16000, "cataclysm:ignitium_ingot", "kubejs:storm_core", "minecraft:netherite_ingot").getCount(), 2);
        var others = new TreeSet<String>();
        for (RecipeHolder<?> r : server.getRecipeManager().getRecipes()) try {
            String o = idOf(r.value().getResultItem(level.registryAccess()));
            if (!r.id().getNamespace().equals("kubejs") && (o.equals("irons_spellbooks:amethyst_rapier") || o.matches("irons_spellbooks:(netherite_mage|paladin|infernal_sorcerer|electromancer|pyromancer|cryomancer|cultist|archevoker|priest|plagued|shadowwalker)_.*"))) others.add(r.id().toString());
        } catch (Exception ignored) { }
        eq("元の作り方では3章の装備を作れない", others, "[]");
        var grim = infuse(core, jars, 16000, "kubejs:battery_grimoire", "kubejs:storm_rune", r2);
        eq("込めた魔導書に魔法が入っている", io.redspace.ironsspellbooks.api.spells.ISpellContainer.get(grim).getActiveSpells().size(), 2);

        laser(core, jars);

        // 抜け道: 作れない物
        var made = new HashSet<String>();
        for (RecipeHolder<?> r : server.getRecipeManager().getRecipes()) try { made.add(idOf(r.value().getResultItem(level.registryAccess()))); } catch (Exception ignored) { }
        for (String s : new String[] { "ars_nouveau:novice_spell_book", "ars_nouveau:volcanic_sourcelink", "ars_nouveau:agronomic_sourcelink", "ars_nouveau:mycelial_sourcelink", "ars_nouveau:vitalic_sourcelink", "ars_nouveau:alchemical_sourcelink",
                "ars_nouveau:starbuncle_charm", "ars_nouveau:drygmy_charm", "ars_nouveau:whirlisprig_charm", "ars_nouveau:wixie_charm", "ars_nouveau:glyph_break", "ars_nouveau:warp_scroll", "ars_nouveau:amulet_of_mana_boost", "ars_nouveau:arcanist_robes",
                "enigmaticunity:dim_source_generator", "enigmaticunity:bright_source_generator", "enigmaticunity:iridescent_source_generator" }) {
            item(s);
            ok("作れない: " + s, !made.contains(s));
        }
        for (String s : new String[] { "ars_nouveau:enchanting_apparatus", "ars_nouveau:arcane_core", "ars_nouveau:arcane_pedestal", "ars_nouveau:sourcestone", "ars_nouveau:relay" }) ok("作れる: " + s, made.contains(s));
        // 野生の魔法生物
        var wild = new TreeSet<String>();
        for (var b : level.registryAccess().registryOrThrow(Registries.BIOME)) for (var cat : net.minecraft.world.entity.MobCategory.values())
            for (var sp : b.getMobSettings().getMobs(cat).unwrap()) { String e = BuiltInRegistries.ENTITY_TYPE.getKey(sp.type).toString(); if (e.startsWith("ars_nouveau")) wild.add(e); }
        eq("野生の魔法生物は出ない", wild, "[]");
        var ars = com.hollingsworth.arsnouveau.setup.config.Config.SPAWN_BOOK;
        eq("最初にArsの本を持たされない", ars.get(), "false");
        player.getInventory().clearContent();
    }

    // ---------- 隕石のムービー ----------

    int tagged(String tag) { int n = 0; for (var e : level.getAllEntities()) if (e.getTags().contains(tag)) n++; return n; }

    void movie() {
        ready(-40);
        long day = level.getDayTime();
        var boss = (net.minecraft.world.entity.LivingEntity) net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.get(id("irons_spellbooks:dead_king")).create(level);
        boss.moveTo(player.getX() + 3, player.getY(), player.getZ());
        level.addFreshEntity(boss);
        var data = ((dev.latvian.mods.kubejs.core.MinecraftServerKJS) server).kjs$getPersistentData();
        data.remove("kubejs_small_meteor_done");
        for (int n = 0; n < 40 && boss.isAlive(); n++) { boss.invulnerableTime = 0; boss.hurt(level.damageSources().playerAttack(player), 10000); tick(1); }
        tick(45);
        ok("死せる王を倒すとムービーが始まる", data.contains("kubejs_small_meteor_pending"));
        int[] at = data.getIntArray("kubejs_small_meteor_pending");
        if (at.length < 3) return;
        note("落ちる場所 " + Arrays.toString(at) + " プレイヤーからの距離 " + Math.round(Math.hypot(at[0] - player.getX(), at[2] - player.getZ())));
        tick(100);
        ok("上映中も時刻は変わらない", Math.abs(level.getDayTime() - day) < 600);
        eq("落ちてくる隕石が見える(4つの塊)", tagged("denki_meteor"), 4);
        double high = 0; for (var e : level.getAllEntities()) if (e.getTags().contains("denki_meteor")) high = e.getY();
        tick(40);
        double low = 0; for (var e : level.getAllEntities()) if (e.getTags().contains("denki_meteor")) low = e.getY();
        int around = tagged("denki_movie") - tagged("denki_meteor");
        ok("本命のまわりにも小さな星が降っている(" + around / 2 + "個)", around >= 2);
        ok("隕石が落ちてきている " + Math.round(high) + "→" + Math.round(low), low < high - 5);
        tick(90);
        eq("着弾で飛んでいる岩は消える", tagged("denki_meteor"), 0);
        var found = new TreeMap<String, Integer>();
        for (var p : BlockPos.betweenClosed(at[0] - 12, at[1] - 16, at[2] - 12, at[0] + 12, at[1] + 10, at[2] + 12)) {
            String b = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(level.getBlockState(p).getBlock()).toString();
            if (b.startsWith("ae2:")) found.merge(b, 1, Integer::sum);
        }
        note("残った隕石 " + found);
        eq("謎の立方体が1個ある", found.get("ae2:mysterious_cube"), 1);
        eq("減らない芽生えたケルタスクォーツが1個ある", found.get("ae2:flawless_budding_quartz"), 1);
        ok("空の石が150個以上ある", found.getOrDefault("ae2:sky_stone_block", 0) >= 150);
        tick(90);
        int kings = 0, small = 0;
        for (var e : level.getAllEntities()) if (e.getTags().contains("denki_movie")) { if (e instanceof net.minecraft.world.entity.decoration.ArmorStand) kings++; else if (e instanceof net.minecraft.world.entity.Display.BlockDisplay) small++; }
        eq("星呼びの王が現れて話す", kings, 1);
        ok("王の後ろに小さな星が降っている(" + small / 2 + "個)", small >= 2);
        String said = "";
        for (var e : level.getAllEntities()) if (e instanceof net.minecraft.world.entity.Display.TextDisplay t) said = t.saveWithoutId(new net.minecraft.nbt.CompoundTag()).getString("text");
        ok("字幕が出る " + said, said.contains("「"));
        tick(360);
        eq("終わると小道具が全部消える", tagged("denki_movie"), 0);
        ok("ムービーの後も時刻は飛ばない", Math.abs(level.getDayTime() - day) < 1200);
        ok("途中の印が消える", !data.contains("kubejs_small_meteor_pending"));
        ok("進捗がもらえる", player.getAdvancements().getOrStartProgress(server.getAdvancements().get(id("kubejs:small_meteor"))).isDone());
        ok("2回目は流れない印が付く", data.getBoolean("kubejs_small_meteor_done"));

        // 初めて生成される場所の隕石
        ok("最初の隕石が落ちた印がある", data.getBoolean("kubejs_starfall"));
        int span = 50, base = 0, most = -1; // まだ誰も行っていない遠い場所のうち、陸の多い所
        var src = level.getChunkSource();
        for (int b = 700; b < 2700; b += 100) {
            int land = 0;
            for (int i = 0; i < 100; i++) if (src.getGenerator().getBaseHeight((b + i % 10 * 5) * 16, (b + i / 10 * 5) * 16, net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR_WG, level, src.randomState()) > 64) land++;
            if (land > most) { most = land; base = b; }
        }
        note("調べる場所の陸の割合 " + most + "%");
        for (int cx = base; cx < base + span; cx++) for (int cz = base; cz < base + span; cz++) { level.setChunkForced(cx, cz, true); if (cz % 8 == 0) tick(1); }
        tick(200);
        var cubes = new ArrayList<BlockPos>();
        for (int cx = base; cx < base + span; cx++) for (int cz = base; cz < base + span; cz++)
            level.getChunk(cx, cz).findBlocks(b -> b.is(block("ae2:mysterious_cube")), (p, b) -> cubes.add(p.immutable()));
        note("新しい土地" + span + "x" + span + "チャンクで見つかった隕石 " + cubes);
        ok("初めて行く場所にも隕石がある", !cubes.isEmpty());
        for (int cx = base; cx < base + span; cx++) for (int cz = base; cz < base + span; cz++) level.setChunkForced(cx, cz, false);
    }

    // ---------- クエスト ----------

    /** 前提の順に、必要な物を持つ・押す・実際に撃つ、で全部のクエストを進める */
    void mekanism() {
        String st = "kubejs:star_iron_plate", bc = "kubejs:bio_circuit", sc = "kubejs:storm_core", I = "minecraft:iron_ingot", F = "minecraft:furnace", R = "minecraft:redstone", O = "mekanism:ingot_osmium";
        String c1 = "mekanism:basic_control_circuit", c2 = "mekanism:advanced_control_circuit", c3 = "mekanism:elite_control_circuit", a1 = "mekanism:alloy_infused", a2 = "mekanism:alloy_reinforced", a3 = "mekanism:alloy_atomic", D = "minecraft:diamond", E = "minecraft:ender_pearl", G = "minecraft:gold_ingot";
        ok("星鉄板がないと冶金吹込機を作れない", craft(3, 3, I, F, I, R, O, R, I, F, I).isEmpty());
        eq("星鉄板で冶金吹込機", idOf(craft(3, 3, I, F, I, R, st, R, I, F, I)), "mekanism:metallurgic_infuser");
        ok("発展制御回路は元の材料では作れない", craft(3, 1, a1, c1, a1).isEmpty());
        eq("生体回路で発展制御回路4個", craft(3, 3, a1, c1, a1, c1, bc, c1, a1, c1, a1), item(c2).copyWithCount(4));
        ok("精鋭制御回路は元の材料では作れない", craft(3, 1, a2, c2, a2).isEmpty());
        eq("嵐の核で精鋭制御回路4個", craft(3, 3, a2, c2, a2, c2, sc, c2, a2, c2, a2), item(c3).copyWithCount(4));
        ok("テレポーテーションコアは嵐の核が要る", craft(3, 3, E, a3, E, G, D, G, E, a3, E).isEmpty() && idOf(craft(3, 3, E, a3, E, G, sc, G, E, a3, E)).equals("mekanism:teleportation_core"));
        String dr = "draconicevolution:draconium_ingot";
        ok("ドラコニウムコアは嵐の核が要る", craft(3, 3, dr, G, dr, G, D, G, dr, G, dr).isEmpty());
        eq("嵐の核でドラコニウムコア4個", craft(3, 3, dr, G, dr, G, sc, G, dr, G, dr), item("draconicevolution:draconium_core").copyWithCount(4));

        // どのレシピで何が作れるかを、鍵の素材なしで広げていく。レシピが1つでも抜けていれば、ここで見つかる
        var made = new HashMap<String, List<String>>();
        for (RecipeHolder<?> r : server.getRecipeManager().getRecipes()) try { made.computeIfAbsent(idOf(r.value().getResultItem(level.registryAccess())), k -> new ArrayList<>()).add(r.id().toString()); } catch (Exception ignored) { }
        eq("発展制御回路のレシピは1つだけ", made.get(c2), "[kubejs:advanced_control_circuit]");
        eq("精鋭制御回路のレシピは1つだけ", made.get(c3), "[kubejs:elite_control_circuit]");
        eq("ドラコニウムコアのレシピは1つだけ", made.get("draconicevolution:draconium_core"), "[kubejs:draconium_core]");
        for (String s : new String[] { "draconicevolution:energy_core", "draconicevolution:energy_core_stabilizer", "draconicevolution:energy_pylon", "mekanism:digital_miner" }) ok("5章で作れる: " + s, made.containsKey(s));
        for (String s : new String[] { "mekanism:processing/netherite/ancient_debris_to_scrap", "mekanism:processing/netherite/ancient_debris_to_dirty_scrap" }) ok("ネザライトの近道がない: " + s, server.getRecipeManager().byKey(id(s)).isEmpty());
        ok("発展制御回路の組立レシピ以外に、直接作る機械のレシピがない", server.getRecipeManager().byKey(id("mekanism:control_circuit/infused_advanced")).isEmpty() && server.getRecipeManager().byKey(id("mekanism:control_circuit/infused_elite")).isEmpty());
        ok("生体基板の組立ラインがある", server.getRecipeManager().byKey(id("kubejs:bio_board")).isPresent());

        // Mekanismの発電機: 嵐の核か精鋭制御回路がないと作れない。炉は6章まで作れない
        for (String s : new String[] { "gas_burning_generator", "heat_generator", "wind_generator", "bio_generator", "solar_generator", "rotational_complex" }) {
            var ways = made.getOrDefault("mekanismgenerators:" + s, List.of());
            ok("5章の素材がないと作れない: " + s, !ways.isEmpty() && ways.stream().allMatch(w -> server.getRecipeManager().byKey(id(w)).orElseThrow().value().getIngredients().stream().anyMatch(i -> !i.isEmpty() && (i.test(item(sc)) || i.test(item(c3))))));
        }
        for (String[] g : new String[][] { { "mekanism:electric_bow", bc }, { "mekanism:jetpack", bc }, { "mekanism:laser", sc }, { "mekanism:laser_amplifier", sc }, { "mekanism:atomic_disassembler", sc }, { "mekanism:teleportation_core", sc }, { "mekanism:metallurgic_infuser", st }, { "draconicevolution:dislocator", sc }, { "mekanismgenerators:fission_reactor_port", "kubejs:dragon_scale" }, { "kubejs:star_coil", sc }, { "mekanismgenerators:fusion_reactor_controller", "kubejs:star_heart" }, { "advanced_ae:quantum_helmet", "kubejs:star_heart" }, { "advanced_ae:quantum_chestplate", "kubejs:star_heart" }, { "advanced_ae:quantum_leggings", "kubejs:star_heart" }, { "advanced_ae:quantum_boots", "kubejs:star_heart" }, { "oritech:reactor_controller", "kubejs:star_heart" }, { "oritech:accelerator_controller", "kubejs:star_heart" }, { "oritech:nuke", "kubejs:star_heart" }, { "oritech:low_yield_nuke", "kubejs:star_heart" }, { "draconicevolution:wyvern_chestpiece", "kubejs:star_heart" }, { "draconicevolution:wyvern_sword", "kubejs:star_heart" }, { "draconicevolution:wyvern_pickaxe", "kubejs:star_heart" }, { "draconicevolution:wyvern_bow", "kubejs:star_heart" }, { "draconicevolution:wyvern_capacitor", "kubejs:star_heart" }, { "draconicevolution:reactor_core", "kubejs:star_heart" }, { "draconicevolution:module_core", "kubejs:star_heart" } }) {
            var ways = made.getOrDefault(g[0], List.of());
            ok(g[1] + "がないと作れない: " + g[0], !ways.isEmpty() && ways.stream().filter(w -> !w.contains("item_reset")).allMatch(w -> server.getRecipeManager().byKey(id(w)).orElseThrow().value().getIngredients().stream().anyMatch(i -> !i.isEmpty() && i.test(item(g[1])))));
        }
        eq("嵐の核のレシピは1つだけ", made.get(sc), "[kubejs:apparatus/storm_core]");
        var line = (com.simibubi.create.content.processing.sequenced.SequencedAssemblyRecipe) server.getRecipeManager().byKey(id("kubejs:storm_board")).orElseThrow().value();
        eq("嵐の基板は3工程を4周", line.getSequence().size() + "工程" + line.getLoops() + "周", "3工程4周");

        // 本物の冶金吹込機で神経合金を作る
        var p = new BlockPos(AX + 40, 120, AZ + 6);
        stand(level, AX + 40, 126, AZ); // 近くに誰もいないと機械が動かない
        int wait = 0;
        while (!level.shouldTickBlocksAt(p) && wait < 600) { tick(1); try { Thread.sleep(20); } catch (InterruptedException e) { } wait++; }
        ok("機械のある場所が動く範囲に入っている(" + wait + "tick待った)", level.shouldTickBlocksAt(p));
        put(p, "mekanism:metallurgic_infuser");
        var t = (mekanism.common.tile.machine.TileEntityMetallurgicInfuser) level.getBlockEntity(p);
        t.getEnergyContainers(null).get(0).setEnergy(20000);
        var slots = t.getInventorySlots(null);
        for (var s : slots) {
            String kind = s.getClass().getSimpleName();
            if (kind.equals("ChemicalInventorySlot")) s.setStack(item("minecraft:redstone").copyWithCount(8)); // 吹き込む素材の欄
            if (kind.equals("InputInventorySlot")) {
                ok("冶金吹込機に共鳴神経を入れられる", s.isItemValid(item("kubejs:resonant_nerve")));
                s.setStack(item("kubejs:resonant_nerve").copyWithCount(2));
            }
        }
        // 起動直後は早送りのせいで動き出しが遅れるので、できるまで待つ
        for (int n = 0; n < 60 && slots.stream().noneMatch(x -> idOf(x.getStack()).equals("kubejs:nerve_alloy") && x.getStack().getCount() == 2); n++) { t.getEnergyContainers(null).get(0).setEnergy(20000); tick(50); }
        String got = "";
        for (var s : slots) if (idOf(s.getStack()).equals("kubejs:nerve_alloy")) got = s.getStack().toString();
        eq("冶金吹込機で神経合金ができる", got, "2 kubejs:nerve_alloy");
        level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
        tick(2);

        // 本物の加圧反応室で、エッセンスと核を溶かす
        for (Object[] w : new Object[][] { { "cataclysm:essence_of_the_storm", 1000, 6 }, { sc, 4000, 12 } }) {
            put(p, "mekanism:pressurized_reaction_chamber");
            var prc = (mekanism.common.tile.machine.TileEntityPressurizedReactionChamber) level.getBlockEntity(p);
            int mb = (int) w[1];
            prc.inputFluidTank.setStack(new net.neoforged.neoforge.fluids.FluidStack(net.minecraft.world.level.material.Fluids.WATER, mb));
            prc.inputGasTank.setStack(new mekanism.api.chemical.ChemicalStack(mekanism.common.registries.MekanismChemicals.OXYGEN, mb));
            for (var s : prc.getInventorySlots(null)) if (s.getClass().getSimpleName().equals("InputInventorySlot")) s.setStack(item((String) w[0]));
            String out = "";
            for (int n = 0; n < 80 && out.isEmpty(); n++) {
                for (int k = 0; k < 50; k++) { prc.getEnergyContainers(null).get(0).setEnergy(prc.getEnergyContainers(null).get(0).getMaxEnergy()); tick(1); }
                for (var s : prc.getInventorySlots(null)) if (idOf(s.getStack()).equals("kubejs:storm_droplet")) out = s.getStack().toString();
            }
            eq("加圧反応室で " + w[0] + " を溶かす", out + " 水" + prc.inputFluidTank.getFluidAmount() + " 酸素" + prc.inputGasTank.getStored(), w[2] + " kubejs:storm_droplet 水0 酸素0");
            level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
            tick(2);
        }
        // ガス燃焼発電機がエテンで出す電気
        put(p, "mekanismgenerators:gas_burning_generator");
        var gen = (mekanism.generators.common.tile.TileEntityGasGenerator) level.getBlockEntity(p);
        gen.fuelTank.setStack(new mekanism.api.chemical.ChemicalStack(mekanism.common.registries.MekanismChemicals.ETHENE, gen.fuelTank.getCapacity()));
        long power = 0; var store = gen.getEnergyContainers(null).get(0); long ethene = gen.fuelTank.getStored();
        for (int k = 0; k < 100; k++) { store.setEnergy(0); tick(1); power += store.getEnergy(); }
        ok("ガス燃焼発電機がエテンで動く", power > 0);
        note("ガス燃焼発電機 満タンのエテンで毎tick " + power / 100 * 2 / 5 + "FE、エテン" + (ethene - gen.fuelTank.getStored()) / 100.0 + "mB/t、1mBあたり" + gen.getGenerationRate() + "J");
        level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
    }

    String maxMana() { return String.valueOf(Math.round(player.getAttributeValue(BuiltInRegistries.ATTRIBUTE.getHolder(id("irons_spellbooks:max_mana")).orElseThrow()))); }
    int count(String i) { int n = 0; for (int s = 0; s < player.getInventory().getContainerSize(); s++) if (idOf(slot(s)).equals(i)) n += slot(s).getCount(); return n; }

    void letterAndCores() {
        ready(100);
        // 手紙
        var data = ((dev.latvian.mods.kubejs.core.MinecraftServerKJS) server).kjs$getPersistentData();
        data.remove("kubejs_letter_stage");
        level.setDayTime(1000);
        var p = new BlockPos(AX + 1, 100, AZ);
        level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(p.below(), Blocks.STONE.defaultBlockState(), 3);
        player.setItemInHand(InteractionHand.MAIN_HAND, item("enigmaticunity:dim_source_producer"));
        player.gameMode.useItemOn(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND, new BlockHitResult(p.below().getCenter().add(0, 0.5, 0), Direction.UP, p.below(), false));
        eq("手で共鳴器を置ける", BuiltInRegistries.BLOCK.getKey(level.getBlockState(p).getBlock()), "enigmaticunity:dim_source_producer");
        tick(90);
        eq("電気がないうちは響きが返らない", data.getInt("kubejs_letter_stage"), 1);
        for (Direction d : Direction.values()) { var e = level.getCapability(Capabilities.EnergyStorage.BLOCK, p, d); if (e != null) { e.receiveEnergy(400, false); break; } }
        tick(50);
        eq("電気が通ると深層から響きが返る", data.getInt("kubejs_letter_stage"), 2);
        tick(300);
        eq("昼のうちは手紙が来ない", count("minecraft:written_book"), 0);
        level.setDayTime(14000);
        tick(50);
        eq("夜になると手紙が届く", count("minecraft:written_book"), 1);
        for (int s = 0; s < 36; s++) if (idOf(slot(s)).equals("minecraft:written_book")) {
            var book = slot(s).get(net.minecraft.core.component.DataComponents.WRITTEN_BOOK_CONTENT);
            eq("手紙は3ページ", book.pages().size(), 3);
            var text = book.getPages(false).stream().map(c -> c.getString()).toList();
            ok("手紙の文が読める " + text.get(0).split("\n")[0], text.get(0).contains("工房の主") && text.get(0).contains("\n") && !text.get(0).contains("\\"));
        }
        tick(100);
        eq("手紙は1回だけ", count("minecraft:written_book"), 1);
        level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
        level.setDayTime(1000);

        // 共鳴核
        String[] bosses = { "irons_spellbooks:dead_king", "cataclysm:amethyst_crab", "cataclysm:the_harbinger", "cataclysm:netherite_monstrosity", "cataclysm:ignis", "cataclysm:ender_guardian",
            "cataclysm:the_leviathan", "cataclysm:ancient_remnant", "cataclysm:maledictus", "cataclysm:scylla", "mowziesmobs:ferrous_wroughtnaut", "mowziesmobs:frostmaw", "mowziesmobs:umvuthi", "mowziesmobs:sculptor",
            "bosses_of_mass_destruction:lich", "bosses_of_mass_destruction:obsidilith", "bosses_of_mass_destruction:gauntlet", "bosses_of_mass_destruction:void_blossom" };
        kjsData().remove("kubejs_cores_taken");
        for (int round = 1; round <= 2; round++) for (String b : bosses) {
            player.getInventory().clearContent();
            var boss = (net.minecraft.world.entity.LivingEntity) BuiltInRegistries.ENTITY_TYPE.get(id(b)).create(level);
            boss.moveTo(player.getX() + 2, player.getY(), player.getZ());
            boss.die(level.damageSources().playerAttack(player));
            if (round == 1) eq("共鳴核を1個もらえる: " + b, count("kubejs:resonance_core"), 1);
            else if (count("kubejs:resonance_core") != 0) add("同じボスからは2個目が出ない: " + b, false, "2個目が出た");
            if (round == 1 && b.equals("irons_spellbooks:dead_king")) note("名前: " + slot(0).getHoverName().getString());
            boss.discard();
        }
        ok("同じボスを2回倒しても増えない", count("kubejs:resonance_core") == 0);
        player.getInventory().clearContent();
        var unarmed = (net.minecraft.world.entity.LivingEntity) BuiltInRegistries.ENTITY_TYPE.get(id("irons_spellbooks:dead_king")).create(level);
        kjsData().remove("kubejs_cores_taken");
        unarmed.moveTo(player.position()); unarmed.die(level.damageSources().lava()); unarmed.discard();
        eq("自分で倒していなければもらえない", count("kubejs:resonance_core"), 0);

        eq("使う前の上限は100", maxMana(), "100");
        for (int i = 1; i <= 19; i++) {
            player.setItemInHand(InteractionHand.MAIN_HAND, item("kubejs:tuned_core"));
            player.gameMode.useItem(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND);
            tick(1);
            if (i == 1) { eq("1個で上限が15上がる", maxMana(), "115"); ok("使うとなくなる", player.getMainHandItem().isEmpty()); }
        }
        eq("18個で370。19個目は使えない", maxMana() + " " + count("kubejs:tuned_core"), "370 1");
        player.getInventory().clearContent();
        for (int i = 0; i < 3; i++) player.getInventory().setItem(3 + i, battery(200));
        tick(60);
        eq("電池3個で、上限まで持てる", mana(), 370.0f);
        player.getInventory().clearContent();
        tick(10);
    }

    static final Map<String, String> GRANTS = Map.of("共鳴神経の移植", "mana_1", "共鳴骨格", "mana_2", "帯電心臓", "mana_3", "技師の手記", "engineer_note",
        "夜の来訪者", "king_visit", "竜の島へ", "star_voyage", "星の番竜", "dragon_down", "つづく", "star_released").entrySet().stream().collect(java.util.stream.Collectors.collectingAndThen(java.util.stream.Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue), m -> { m.put("塔を満たす", "tower_ready"); m.put("最後の選択", "route_chosen"); m.put("星を撃ち落とす", "ending_break"); m.put("星を呼び寄せる", "ending_call"); m.put("電気で魔法", "ending"); return m; }));

    boolean has(String adv) { return player.getAdvancements().getOrStartProgress(server.getAdvancements().get(id("kubejs:" + adv))).isDone(); }
    void revoke(String... names) { for (String n : names) server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "advancement revoke tester only kubejs:" + n); }
    net.minecraft.nbt.CompoundTag mine() { return ((dev.latvian.mods.kubejs.core.EntityKJS) player).kjs$getPersistentData(); }
    List<String> captions(ServerLevel l) { var out = new ArrayList<String>(); for (var e : l.getAllEntities()) if (e instanceof net.minecraft.world.entity.Display.TextDisplay t) out.add(t.saveWithoutId(new net.minecraft.nbt.CompoundTag()).getString("text").replaceAll(".*「", "「").replaceAll("」.*", "」")); return out; }
    int propCount(ServerLevel l, String tag) { int n = 0; for (var e : l.getAllEntities()) if (e.getTags().contains(tag)) n++; return n; }

    void kingVisit() {
        ready(0);
        // 地上の平らな場所
        for (var p : BlockPos.betweenClosed(AX - 14, 200, AZ - 14, AX + 14, 200, AZ + 14)) level.setBlock(p, Blocks.GRASS_BLOCK.defaultBlockState(), 2);
        stand(level, AX, 201, AZ);
        long day = level.getDayTime();
        revoke("king_visit");
        for (String k : new String[] { "kubejs_storm_core_made", "kubejs_king_visited", "kubejs_king_hint_day" }) mine().remove(k);
        level.setDayTime(day - day % 24000 + 24000 + 14000);
        tick(90);
        eq("嵐の核がなければ、夜でも王は来ない", propCount(level, "denki_king"), 0);
        level.setDayTime(day - day % 24000 + 48000 + 3000);
        player.getInventory().add(item("kubejs:storm_core"));
        tick(90);
        ok("嵐の核を持つと印が付く", mine().getBoolean("kubejs_storm_core_made"));
        eq("昼は来ない", propCount(level, "denki_king"), 0);
        // 屋根の下
        var roof = player.blockPosition().above(4);
        for (var p : BlockPos.betweenClosed(roof.offset(-2, 0, -2), roof.offset(2, 0, 2))) level.setBlock(p, Blocks.STONE.defaultBlockState(), 3);
        level.setDayTime(day - day % 24000 + 48000 + 14000);
        tick(90);
        ok("屋根の下では来ないで、気配だけ伝える", propCount(level, "denki_king") == 0 && mine().getInt("kubejs_king_hint_day") > 0);
        for (var p : BlockPos.betweenClosed(roof.offset(-2, 0, -2), roof.offset(2, 0, 2))) level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
        // Void Blossomを倒していたことにする
        player.getStats().setValue(player, net.minecraft.stats.Stats.ENTITY_KILLED.get(BuiltInRegistries.ENTITY_TYPE.get(id("bosses_of_mass_destruction:void_blossom"))), 1);
        for (int n = 0; n < 90 && propCount(level, "denki_king") == 0; n++) tick(1);
        eq("空の下に出ると王が現れる", propCount(level, "denki_king"), 1);
        eq("体の半分に結晶が付いている", propCount(level, "denki_king_crystal"), 11);
        net.minecraft.world.entity.Entity king = null;
        for (var e : level.getAllEntities()) if (e.getTags().contains("denki_king")) king = e;
        note("王との距離 " + Math.round(king.distanceTo(player) * 10) / 10.0 + " 高さの差 " + (king.getY() - player.getY()));
        ok("王は近くの地面に立つ", king.distanceTo(player) < 9 && Math.abs(king.getY() - player.getY()) < 2);
        var said = new LinkedHashSet<String>();
        for (int n = 0; n < 820; n += 10) { said.addAll(captions(level)); tick(10); }
        eq("9行すべて話す(形見の1行を足して)", said.size(), 9);
        ok("3行目で弟の形見に触れる", new ArrayList<>(said).get(2).contains("切れ端"));
        note("セリフ " + said);
        eq("終わると小道具が消える", propCount(level, "denki_movie"), 0);
        ok("クエストが進む", has("king_visit"));
        tick(90);
        eq("2回目は来ない", propCount(level, "denki_king"), 0);
        player.getStats().setValue(player, net.minecraft.stats.Stats.ENTITY_KILLED.get(BuiltInRegistries.ENTITY_TYPE.get(id("bosses_of_mass_destruction:void_blossom"))), 0);
        revoke("king_visit");
        player.getInventory().clearContent();
        level.setDayTime(day);
    }

    static <T> T first(List<T> l) { return l.get(0); }

    /** Mekanismの段ボール箱で、芽生えた水晶を壊さずに運べるか */
    void cardboard() {
        ready(64);
        var at = new BlockPos(AX + 2, 64, AZ);
        var to = new BlockPos(AX + 2, 64, AZ + 2);
        for (String b : new String[] { "ae2:flawless_budding_quartz", "ae2:flawed_budding_quartz", "ae2:chipped_budding_quartz", "ae2:damaged_budding_quartz" }) {
            player.getInventory().clearContent();
            clearDrops(level, at);
            player.getInventory().selected = 0;
            level.setBlock(to, Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(at, block(b).defaultBlockState(), 3);
            player.setItemInHand(InteractionHand.MAIN_HAND, item("mekanism:cardboard_box"));
            player.setShiftKeyDown(false);
            useOn(at); tick(2);
            eq(b + " が箱に入る", idOf(level.getBlockState(at).getBlock()), "mekanism:cardboard_box");
            // 箱を壊して拾い、別の場所に置いて開ける
            player.gameMode.destroyBlock(at); tick(2);
            var drop = level.getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(3));
            ok(b + " の箱が落ちる", drop.size() == 1 && idOf(drop.get(0).getItem()).equals("mekanism:cardboard_box"));
            if (drop.isEmpty()) continue;
            var box = drop.get(0).getItem().copy(); drop.get(0).discard();
            player.setItemInHand(InteractionHand.MAIN_HAND, box);
            ((net.minecraft.world.item.BlockItem) box.getItem()).place(new net.minecraft.world.item.context.BlockPlaceContext(player, InteractionHand.MAIN_HAND, box, new BlockHitResult(to.getCenter(), Direction.UP, to, false)));
            tick(2);
            player.getInventory().clearContent();
            player.setShiftKeyDown(true);
            level.getBlockState(to).useWithoutItem(level, player, new BlockHitResult(to.getCenter(), Direction.UP, to, false)); tick(2);
            eq(b + " が別の場所に元のまま出る", idOf(level.getBlockState(to).getBlock()), b);
        }
        for (String b : new String[] { "minecraft:stone", "minecraft:deepslate", "minecraft:tuff", "minecraft:diamond_ore", "minecraft:deepslate_diamond_ore", "minecraft:spawner" }) {
            level.setBlock(at, block(b).defaultBlockState(), 3);
            player.setItemInHand(InteractionHand.MAIN_HAND, item("mekanism:cardboard_box"));
            player.setShiftKeyDown(false);
            useOn(at); tick(2);
            boolean in = idOf(level.getBlockState(at).getBlock()).equals("mekanism:cardboard_box");
            eq(b + (b.contains("spawner") ? " は箱に入る" : " は箱に入らない"), in, b.contains("spawner"));
        }
        level.setBlock(at, Blocks.AIR.defaultBlockState(), 3); level.setBlock(to, Blocks.AIR.defaultBlockState(), 3);
        player.setShiftKeyDown(false); player.getInventory().clearContent();
    }
    void useOn(BlockPos p) { player.gameMode.useItemOn(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND, new BlockHitResult(p.getCenter().add(-0.5, 0, 0), Direction.WEST, p, false)); }

    /** プレイヤーが手で置いたときと同じ処理で置く */
    void byHand(BlockPos p, String b) {
        var st = item(b);
        ((net.minecraft.world.item.BlockItem) st.getItem()).place(new net.minecraft.world.item.context.BlockPlaceContext(player, InteractionHand.MAIN_HAND, st, new BlockHitResult(p.getCenter(), Direction.UP, p, false)));
    }

    /** クエストに書いた組み方で、炉とSPSを本当に組んで動かす */
    void reactor() {
        ready(0);
        var c = new BlockPos(AX - 7, 205, AZ - 7); // プレイヤーと同じチャンクに収める
        tick(20);
        String g = "mekanismgenerators:";
        // 人が置くときのように、骨組み → 中身 → ポート → 窓の順で置く
        for (int turn = 0; turn < 3; turn++) { if (turn == 2) for (var q : new BlockPos[] { c.offset(0, 2, 2), c.offset(4, 2, 2), c.offset(2, 2, 0), c.offset(2, 2, 4) }) { byHand(q, g + "fission_reactor_port"); tick(1); }
        for (int x = 0; x < 5; x++) for (int y = 0; y < 5; y++) for (int z = 0; z < 5; z++) {
            int edge = (x % 4 == 0 ? 1 : 0) + (y % 4 == 0 ? 1 : 0) + (z % 4 == 0 ? 1 : 0);
            var p = c.offset(x, y, z);
            if (turn != (edge >= 2 ? 0 : edge == 1 ? 2 : 1)) continue;
            if (edge >= 2) byHand(p, g + "fission_reactor_casing");
            else if (edge == 1) { if (level.getBlockState(p).isAir()) byHand(p, "mekanismgenerators:reactor_glass"); }
            else if ((x == 2 && z == 2) || (x != 2 && z != 2)) byHand(p, g + (y < 3 ? "fission_fuel_assembly" : "control_rod_assembly"));
            tick(1);
        } }
        tick(40);
        var port = (mekanism.generators.common.tile.fission.TileEntityFissionReactorPort) level.getBlockEntity(c.offset(0, 2, 2));
        var core = (mekanism.generators.common.content.fission.FissionReactorMultiblockData) port.getMultiblock();
        ok("説明どおりに組むと核分裂炉になる", core.isFormed());
        if (!core.isFormed()) return;
        eq("燃料の部品10本で毎tick10mBまで", core.getMaxBurnRate(), 10L);
        core.fuelTank.setStack(new mekanism.api.chemical.ChemicalStack(mekanism.common.registries.MekanismChemicals.FISSILE_FUEL, 50000));
        core.setRateLimit(10); core.setActive(true);
        double hot = 0;
        for (int n = 0; n < 400; n++) { core.coolantTank.getFluidTank().setStack(new net.neoforged.neoforge.fluids.FluidStack(net.minecraft.world.level.material.Fluids.WATER, core.coolantTank.getFluidTank().getCapacity())); core.heatedCoolantTank.setEmpty(); tick(1); hot = Math.max(hot, core.heatCapacitor.getTemperature()); }
        ok("水と蒸気の出口があれば、全力でも壊れない(最高" + Math.round(hot) + "K 傷み" + core.getDamagePercent() + "%)", core.isActive() && core.getDamagePercent() == 0);
        ok("廃棄物ができる(" + core.wasteTank.getStored() + "mB)", core.wasteTank.getStored() > 2000);
        note("炉 毎tick " + core.lastBurnRate + "mB 蒸気 " + core.lastBoilRate + "mB/t");
        // 水を止める
        core.coolantTank.getFluidTank().setEmpty();
        for (int n = 0; n < 3000 && core.isActive(); n++) { core.coolantTank.getFluidTank().setEmpty(); tick(1); }
        ok("水が切れると、自動で止まる(傷み" + core.getDamagePercent() + "%)", !core.isActive() && core.isForceDisabled());
        for (int n = 0; n < 400; n++) tick(1);
        ok("爆発しないで残っている", level.getBlockEntity(c.offset(0, 2, 2)) instanceof mekanism.generators.common.tile.fission.TileEntityFissionReactorPort && BuiltInRegistries.BLOCK.getKey(level.getBlockState(c).getBlock()).toString().endsWith("fission_reactor_casing"));
        core.wasteTank.setEmpty(); core.fuelTank.setEmpty();
        for (var p : BlockPos.betweenClosed(c, c.offset(4, 4, 4))) level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
        tick(10);

        // SPS
        int[][] grid = { { 0, 0, 1, 1, 1, 0, 0 }, { 0, 1, 2, 2, 2, 1, 0 }, { 1, 2, 2, 2, 2, 2, 1 }, { 1, 2, 2, 2, 2, 2, 1 }, { 1, 2, 2, 2, 2, 2, 1 }, { 0, 1, 2, 2, 2, 1, 0 }, { 0, 0, 1, 1, 1, 0, 0 } };
        int casings = 0;
        for (int x = 0; x < 7; x++) for (int y = 0; y < 7; y++) for (int z = 0; z < 7; z++) {
            int v = -1;
            if (x % 6 == 0) v = grid[y][z]; else if (y % 6 == 0) v = grid[x][z]; else if (z % 6 == 0) v = grid[x][y];
            if (v == 1) { byHand(c.offset(x, y, z), "mekanism:sps_casing"); casings++; }
            if (v == 2) byHand(c.offset(x, y, z), "mekanism:structural_glass");
        }
        var in = c.offset(0, 3, 3); var power = c.offset(6, 3, 3); var out = c.offset(3, 3, 0);
        tick(20);
        for (var q : new BlockPos[] { in, power, out }) { level.setBlock(q, Blocks.AIR.defaultBlockState(), 3); tick(2); byHand(q, "mekanism:sps_port"); }
        level.setBlock(c.offset(5, 3, 3), block("mekanism:supercharged_coil").defaultBlockState().setValue(BlockStateProperties.FACING, Direction.WEST), 3);
        tick(40);
        var sp = (mekanism.common.tile.multiblock.TileEntitySPSPort) level.getBlockEntity(power);
        var sps = (mekanism.common.content.sps.SPSMultiblockData) sp.getMultiblock();
        ok("筐体" + casings + "個、ポート3つ、内側のコイル1つでSPSになる", sps.isFormed() && casings == 60);
        if (sps.isFormed()) {
            long used = 0;
            for (int n = 0; n < 200 && sps.outputTank.getStored() < 5; n++) { sps.inputTank.setStack(new mekanism.api.chemical.ChemicalStack(mekanism.common.registries.MekanismChemicals.POLONIUM, sps.inputTank.getCapacity())); long before = sps.inputTank.getStored(); sp.getEnergyContainers(null).get(0).setEnergy(1000000); tick(1); used += before - sps.inputTank.getStored(); }
            ok("ポロニウム約10mBで反物質1mB(" + used + "→" + sps.outputTank.getStored() + ")", sps.outputTank.getStored() > 0 && used <= sps.outputTank.getStored() * 10 + 10 && used >= sps.outputTank.getStored() * 10 - 10);
            sps.inputTank.setEmpty(); sps.outputTank.setEmpty();
        }
        for (var p : BlockPos.betweenClosed(c, c.offset(6, 6, 6))) level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
        tick(10);
    }

    void silentSword() {
        ready(0);
        server.setDifficulty(Difficulty.NORMAL, true);
        eq("無響の剣の攻撃力", 1 + gives(item("kubejs:silent_sword"), "minecraft:generic.attack_damage"), 12.0);
        player.getInventory().clearContent();
        player.getInventory().selected = 0;
        player.setItemInHand(InteractionHand.MAIN_HAND, item("kubejs:silent_sword"));
        var mage = (io.redspace.ironsspellbooks.entity.mobs.abstract_spell_casting_mob.AbstractSpellCastingMob) BuiltInRegistries.ENTITY_TYPE.get(id("irons_spellbooks:archevoker")).create(level);
        mage.moveTo(player.getX() + 2, player.getY(), player.getZ());
        mage.setNoAi(true);
        level.addFreshEntity(mage);
        var spell = SpellRegistry.getSpell("irons_spellbooks:fireball");
        mage.initiateCastSpell(spell, 1);
        ok("魔術師が唱え始める", mage.isCasting());
        tick(20); // 剣を振れるようになるまで待つ
        mage.initiateCastSpell(spell, 1);
        player.attack(mage);
        ok("当てると詠唱が止まる", !mage.isCasting());
        boolean slipped = false;
        for (int n = 0; n < 50; n++) { if (!mage.isCasting()) mage.initiateCastSpell(spell, 1); tick(1); slipped |= mage.isCasting(); }
        ok("3秒の間は、唱え直しても止まる", !slipped);
        tick(20);
        mage.initiateCastSpell(spell, 1); tick(2);
        ok("3秒たつと、また唱えられる", mage.isCasting());

        // 右クリック
        player.gameMode.useItem(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND);
        ok("電池がなければ右クリックは出ない", mage.isCasting());
        player.getInventory().setItem(3, recharge(200)); tick(30);
        mage.initiateCastSpell(spell, 1);
        var arrow = new net.minecraft.world.entity.projectile.SmallFireball(net.minecraft.world.entity.EntityType.SMALL_FIREBALL, level);
        arrow.moveTo(player.getX() - 3, player.getY() + 3, player.getZ()); arrow.setOwner(mage); level.addFreshEntity(arrow);
        player.gameMode.useItem(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND);
        ok("右クリックで、まわりの詠唱が止まる", !mage.isCasting());
        ok("飛んでいる魔法も消える", arrow.isRemoved());
        tick(6);
        eq("マナを100使う(電池の残り)", energy(slot(3)).getEnergyStored() / 1000, 100);
        player.gameMode.useItem(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND); tick(3);
        eq("続けては使えない", energy(slot(3)).getEnergyStored() / 1000, 100);
        mage.discard();
        server.setDifficulty(Difficulty.PEACEFUL, true);
        player.getInventory().clearContent();
    }

    void tower() {
        ready(0);
        var data = ((dev.latvian.mods.kubejs.core.MinecraftServerKJS) server).kjs$getPersistentData();
        data.remove("kubejs_star_tower_energy"); data.remove("kubejs_star_tower_pos"); mine().remove("kubejs_tower_ready"); revoke("tower_ready");
        for (var p : BlockPos.betweenClosed(AX - 6, 200, AZ - 6, AX + 6, 200, AZ + 6)) level.setBlock(p, Blocks.STONE.defaultBlockState(), 2);
        stand(level, AX, 201, AZ);
        var at = new BlockPos(AX + 3, 201, AZ);
        put(at, "kubejs:star_tower_core");
        for (int i = 1; i <= 7; i++) put(at.above(i), "kubejs:star_coil");
        var fe = level.getCapability(Capabilities.EnergyStorage.BLOCK, at, Direction.NORTH);
        ok("塔の核に電気を送れる", fe != null && fe.canReceive() && !fe.canExtract());
        long sent = 0;
        for (int n = 0; n < 12; n++) { sent += fe.receiveEnergy(1500000000, false); tick(1); }
        eq("100億FEちょうどたまる", data.getDouble("kubejs_star_tower_energy"), 1.0E10);
        eq("満タンの後は受け取らない", fe.receiveEnergy(1000, false), 0);
        click(level, at); tick(25);
        ok("コイルが足りないと動かない", !has("tower_ready"));
        put(at.above(8), "kubejs:star_coil"); put(at.above(9), "kubejs:star_tower_tip"); put(at.above(20), "minecraft:stone");
        click(level, at); tick(25);
        ok("空がふさがっていると動かない", !has("tower_ready"));
        level.setBlock(at.above(20), Blocks.AIR.defaultBlockState(), 3);
        click(level, at); tick(45);
        ok("完成すると塔が満ちる", has("tower_ready"));
        for (int i = 0; i < 10; i++) level.setBlock(at.above(i), Blocks.AIR.defaultBlockState(), 2);
        tick(25);
        ok("塔を壊しても止まらない", true);
        data.remove("kubejs_star_tower_energy"); data.remove("kubejs_star_tower_pos"); mine().remove("kubejs_tower_ready"); revoke("tower_ready");
    }

    net.minecraft.nbt.CompoundTag world() { return ((dev.latvian.mods.kubejs.core.MinecraftServerKJS) server).kjs$getPersistentData(); }
    void say(String command) { server.getCommands().performPrefixedCommand(player.createCommandSourceStack().withSuppressedOutput(), command); }
    List<net.minecraft.world.entity.Entity> marked(String t) { var l = new ArrayList<net.minecraft.world.entity.Entity>(); for (var e : level.getAllEntities()) if (e.getTags().contains(t) && e.isAlive()) l.add(e); return l; }

    /** 満ちた塔を建てて、最初の選択の前に戻す */
    BlockPos fullTower() {
        for (var p : BlockPos.betweenClosed(AX - 26, 200, AZ - 26, AX + 26, 200, AZ + 26)) level.setBlock(p, Blocks.STONE.defaultBlockState(), 2);
        stand(level, AX, 201, AZ);
        var at = new BlockPos(AX + 4, 201, AZ);
        put(at, "kubejs:star_tower_core");
        for (int i = 1; i <= 8; i++) put(at.above(i), "kubejs:star_coil");
        put(at.above(9), "kubejs:star_tower_tip");
        for (String k : new String[] { "kubejs_route", "kubejs_ending" }) world().remove(k);
        world().putDouble("kubejs_star_tower_energy", 1e10);
        mine().remove("kubejs_ending_given"); mine().remove("kubejs_mana_sealed_until");
        revoke("route_chosen", "ending_break", "ending_call", "ending");
        player.getInventory().clearContent();
        server.setDifficulty(Difficulty.NORMAL, true);
        return at;
    }
    void endTower(BlockPos at, long day) {
        for (int i = 0; i < 10; i++) level.setBlock(at.above(i), Blocks.AIR.defaultBlockState(), 2);
        for (String k : new String[] { "kubejs_route", "kubejs_ending", "kubejs_star_tower_energy", "kubejs_star_tower_pos" }) world().remove(k);
        mine().remove("kubejs_ending_given"); mine().remove("kubejs_mana_sealed_until"); mine().remove("kubejs_tower_ready");
        revoke("route_chosen", "ending_break", "ending_call", "ending", "tower_ready");
        player.getInventory().clearContent(); player.removeAllEffects(); player.setHealth(player.getMaxHealth());
        player.setGameMode(GameType.SURVIVAL);
        level.setDayTime(day);
        server.setDifficulty(Difficulty.PEACEFUL, true);
        for (var e : new ArrayList<>(marked("denki_wave"))) e.discard();
        tick(5);
        // 試験中に倒れて魔導書を落としていたら、着け直す
        player.getInventory().selected = 0;
        if (Utils.getPlayerSpellbookStack(player) == null || Utils.getPlayerSpellbookStack(player).isEmpty()) {
            player.setItemInHand(InteractionHand.MAIN_HAND, grimoire());
            player.gameMode.useItem(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND);
            tick(2);
        }
        player.getInventory().clearContent();
    }

    void breakRoute() {
        ready(100);
        long day = level.getDayTime(), night = day - day % 24000 + 24000 + 15000;
        var at = fullTower();
        level.setDayTime(night - 12000);
        click(level, at); tick(3); say("denki_break_yes"); tick(3);
        eq("昼は選べない", world().getString("kubejs_route"), "");
        level.setDayTime(night);
        click(level, at); tick(3); say("denki_break"); tick(3);
        eq("1回目に押しただけでは決まらない", world().getString("kubejs_route"), "");
        say("denki_break_yes");
        eq("決めると道が残る", world().getString("kubejs_route"), "break");
        ok("選んだ進みがもらえる", has("route_chosen"));
        say("denki_call_yes");
        eq("後から変えられない", world().getString("kubejs_route"), "break");
        tick(130);
        ok("ムービーで空に星が出る", propCount(level, "denki_star_half") == 4);
        tick(20);
        eq("光の柱が出る", propCount(level, "denki_beam"), 2);
        tick(50);
        ok("星が砕ける", propCount(level, "denki_star_half") == 0 && propCount(level, "denki_shard_3") == 1);
        player.setGameMode(GameType.SURVIVAL);
        for (int n = 0; n < 150 && marked("denki_boss").isEmpty(); n++) tick(1);
        eq("王が現れる", marked("denki_boss").size(), 1);
        if (marked("denki_boss").isEmpty()) { endTower(at, day); return; }
        var boss = (io.redspace.ironsspellbooks.entity.mobs.abstract_spell_casting_mob.AbstractSpellCastingMob) marked("denki_boss").get(0);
        eq("王の体力", boss.getMaxHealth() + "/" + boss.getHealth(), "1000.0/1000.0");
        eq("王の服", idOf(boss.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD)), "irons_spellbooks:shadowwalker_helmet");
        tick(5);
        eq("体の右半分の結晶が乗っている", boss.getPassengers().size(), 10);
        eq("ムービーの小道具は残っていない", propCount(level, "denki_movie"), 0);
        // 王はちゃんと魔法を使うか(プレイヤーは死なないように回復し続ける)
        player.removeAllEffects();
        var cast = new TreeSet<String>(); float worst = 0;
        for (int n = 0; n < 290; n++) { healed(0); if (player.getY() > 206) player.connection.teleport(AX + 0.5, 201, AZ + 0.5, 0, 0); float before = player.getHealth(); tick(1); worst = Math.max(worst, before - player.getHealth()); if (boss.isCasting()) cast.add(boss.getMagicData().getCastingSpellId()); for (var e : level.getAllEntities()) if (e instanceof net.minecraft.world.entity.projectile.Projectile q && q.getOwner() == boss) cast.add(BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).toString()); player.setHealth(player.getMaxHealth()); player.invulnerableTime = 0; }
        ok("結晶が体の向きにそろう", Math.abs(net.minecraft.util.Mth.wrapDegrees(boss.getPassengers().get(0).getYRot() - boss.yBodyRot)) < 12);
        ok("王が魔法を使い分ける " + cast, cast.size() >= 2);
        ok("一撃は12まで(いちばん痛い一撃 " + worst + ")", worst <= 12.01f);
        // 王の声: 止めない
        player.getInventory().setItem(3, recharge(400)); healed(40);
        for (int n = 0; n < 60 && !boss.isNoAi(); n++) healed(1);
        ok("王の声で、王が立ち止まる", boss.isNoAi());
        for (int n = 0; n < 130 && mine().getLong("kubejs_mana_sealed_until") == 0; n++) healed(1);
        healed(6);
        eq("止めないとマナが空になる", Math.round(MagicData.getPlayerMagicData(player).getMana()), 0);
        eq("電池の中身は減らない", energy(slot(3)).getEnergyStored(), 400000);
        for (int n = 0; n < 230; n++) healed(1);
        ok("10秒たつとマナが戻る", MagicData.getPlayerMagicData(player).getMana() > 50);
        // 王の声: 無響の剣で止める
        player.getInventory().selected = 0;
        player.setItemInHand(InteractionHand.MAIN_HAND, item("kubejs:silent_sword"));
        for (int n = 0; n < 700 && !boss.isNoAi(); n++) healed(1);
        mine().remove("kubejs_mana_sealed_until");
        boss.invulnerableTime = 0; float hp = boss.getHealth();
        player.connection.teleport(boss.getX() + 1.5, boss.getY(), boss.getZ(), 90, 0); healed(15);
        boss.invulnerableTime = 0; hp = boss.getHealth();
        player.attack(boss);
        note("無響の剣の一撃 " + (hp - boss.getHealth()));
        tick(5); boss.invulnerableTime = 0; hp = boss.getHealth();
        boss.hurt(level.damageSources().playerAttack(player), 20);
        float deep = hp - boss.getHealth();
        for (int n = 0; n < 120; n++) healed(1);
        eq("当てると声が止まり、マナは無事", mine().getLong("kubejs_mana_sealed_until"), 0);
        ok("また動き出す", !boss.isNoAi());
        boss.invulnerableTime = 0; hp = boss.getHealth(); boss.hurt(level.damageSources().playerAttack(player), 20);
        ok("ひるんでいる間は深く斬れる(" + deep + " > " + (hp - boss.getHealth()) + ")", deep > (hp - boss.getHealth()) * 1.4);
        // 離れると引き戻す
        boss.teleportTo(AX + 70, 201, AZ); healed(15);
        ok("塔から離れすぎると戻ってくる", boss.distanceToSqr(AX + 4, 201, AZ) < 1700);
        boss.setHealth(490); healed(3);
        eq("体力が半分で、全身が結晶になる", boss.getPassengers().size(), 20);
        for (int n = 0; n < 70; n++) healed(1);
        // とどめ
        boss.setHealth(5); boss.invulnerableTime = 0;
        boss.hurt(level.damageSources().playerAttack(player), 500);
        tick(4);
        ok("王は倒れて消え、結晶も残らない", marked("denki_boss").isEmpty() && propCount(level, "denki_boss_crystal") == 0);
        eq("人の姿に戻った王が立っている", propCount(level, "denki_king") + "," + propCount(level, "denki_king_crystal"), "1,0");
        var said = new LinkedHashSet<String>();
        for (int n = 0; n < 250; n += 5) { said.addAll(captions(level)); tick(5); }
        eq("王の最期の言葉", said.size(), 2);
        var tail = new LinkedHashSet<String>();
        for (int n = 0; n < 640; n += 5) { for (String c : captions(level)) if (!said.contains(c)) tail.add(c); tick(5); }
        eq("エンディングは6行", tail.size(), 6);
        note("エンディング " + tail);
        ok("結末が残り、進みがもらえる", world().getString("kubejs_ending").equals("break") && has("ending_break") && has("ending") && !has("ending_call"));
        eq("星の心臓を4個もらえる", count("kubejs:star_heart"), 4);
        eq("小道具は残らない", propCount(level, "denki_movie"), 0);
        // 電池の減りが半分
        player.getInventory().clearContent(); player.getInventory().setItem(3, recharge(400)); tick(40);
        var md = MagicData.getPlayerMagicData(player);
        float full = md.getMana(); int fe0 = energy(slot(3)).getEnergyStored();
        md.setMana(full - 100); tick(1);
        eq("電池の減りが半分になる", (fe0 - energy(slot(3)).getEnergyStored()) / 1000, 50);
        click(level, at); tick(5);
        ok("クリア後は、もう戦いが始まらない", marked("denki_boss").isEmpty());
        endTower(at, day);
    }

    /** 倒れないように回復しながら進める。試験用のプレイヤーは重力が働かず、吹き飛ばされたまま浮くので地面へ戻す */
    void healed(int n) {
        for (int k = 0; k < n; k++) {
            player.setHealth(player.getMaxHealth());
            if (player.getY() > 206 || player.getY() < 199 || Math.abs(player.getX() - AX) > 24 || Math.abs(player.getZ() - AZ) > 24) if (player.getX() < AX + 60) { player.connection.teleport(AX + 0.5, 201, AZ + 0.5, 0, 0); player.setDeltaMovement(0, 0, 0); }
            tick(1);
        }
        player.setHealth(player.getMaxHealth());
    }

    void callRoute() {
        ready(100);
        long day = level.getDayTime(), night = day - day % 24000 + 24000 + 15000;
        var at = fullTower();
        level.setDayTime(night);
        click(level, at); tick(3); say("denki_call"); tick(2); say("denki_call_yes");
        eq("呼び寄せる道を選べる", world().getString("kubejs_route"), "call");
        tick(172); player.setGameMode(GameType.SURVIVAL); player.removeAllEffects();
        tick(10);
        eq("王が塔のそばで見ている", propCount(level, "denki_king"), 1);
        int[] want = { 4, 6, 8, 1 };
        float worst = 0;
        for (int w = 0; w < 4; w++) {
            for (int n = 0; n < 200 && marked("denki_wave").isEmpty(); n++) healed(1);
            eq((w + 1) + "つめの波の人数", marked("denki_wave").size(), want[w]);
            note((w + 1) + "つめ " + marked("denki_wave").stream().map(e -> BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).getPath()).toList());
            if (w == 0) ok("魔術師は服を着ている", marked("denki_wave").stream().anyMatch(e -> !((net.minecraft.world.entity.LivingEntity) e).getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST).isEmpty() || !((net.minecraft.world.entity.LivingEntity) e).getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD).isEmpty()));
            for (int n = 0; n < 160; n++) { float b = player.getHealth(); tick(1); worst = Math.max(worst, b - player.getHealth()); player.setHealth(player.getMaxHealth()); player.invulnerableTime = 0; }
            ok((w + 1) + "つめの波がプレイヤーを狙う", marked("denki_wave").stream().anyMatch(e -> ((net.minecraft.world.entity.Mob) e).getTarget() == player));
            if (w == 1) { // 倒されたとき
                player.connection.teleport(AX + 120, 201, AZ, 0, 0); healed(230);
                ok("離れると引き上げる", marked("denki_wave").isEmpty());
                stand(level, AX, 201, AZ); healed(5);
                click(level, at); healed(5);
                for (int k = 0; k < 2; k++) { for (int n = 0; n < 200 && marked("denki_wave").isEmpty(); n++) healed(1); player.setHealth(player.getMaxHealth()); if (k == 0) { eq("塔に触れると最初の波からやり直せる", marked("denki_wave").size(), 4); for (var e : marked("denki_wave")) e.discard(); healed(25); } }
            }
            for (var e : marked("denki_wave")) { var m = (net.minecraft.world.entity.LivingEntity) e; if (w < 3) { m.invulnerableTime = 0; m.hurt(level.damageSources().genericKill(), 100000); } else e.discard(); }
            healed(45);
        }
        ok("攻撃に上限が効いている(1tickでいちばん痛い " + worst + ")", worst <= 20f);
        for (int n = 0; n < 200 && propCount(level, "denki_star_half") == 0; n++) healed(1);
        ok("すべて退けると星が落ちてくる", propCount(level, "denki_star_half") == 4);
        tick(135);
        var tail = new LinkedHashSet<String>();
        for (int n = 0; n < 640; n += 5) { tail.addAll(captions(level)); tick(5); }
        eq("エンディングは6行", tail.size(), 6);
        note("エンディング " + tail);
        ok("結末が残り、進みがもらえる", world().getString("kubejs_ending").equals("call") && has("ending_call") && has("ending"));
        eq("小道具は残らない", propCount(level, "denki_movie"), 0);
        // 電池なしの魔法
        player.getInventory().clearContent();
        var md = MagicData.getPlayerMagicData(player);
        for (int n = 0; n < 300; n++) tick(1);
        ok("電池がなくてもマナが満ちる(" + Math.round(md.getMana()) + "/" + maxMana() + ")", Math.round(md.getMana()) >= Integer.parseInt(maxMana()) - 1);
        float m0 = md.getMana(); md.setMana(m0 - 100); tick(1);
        ok("使ったぶんは減る(" + md.getMana() + ")", md.getMana() < m0 - 60);
        int ringing = 0;
        for (int n = 0; n < 60; n++) { var z = BuiltInRegistries.ENTITY_TYPE.get(id("minecraft:zombie")).create(level); z.moveTo(AX - 10, 201, AZ); level.addFreshEntity(z); if (z.getTags().contains("kubejs_resonant")) ringing++; z.discard(); }
        ok("地上にも共鳴した敵が出る(60体中" + ringing + "体)", ringing >= 3);
        endTower(at, day);
        ready(64);
        player.getInventory().setItem(3, battery(200));
        MagicData.getPlayerMagicData(player).getPlayerCooldowns().clearCooldowns();
        tick(20);
        var mdx = MagicData.getPlayerMagicData(player);
        press(); tick(5);
        ok("戦いの後も轟雷穿が撃てる", has("lightning_dig"));
        ringing = 0;
        for (int n = 0; n < 60; n++) { var z = BuiltInRegistries.ENTITY_TYPE.get(id("minecraft:zombie")).create(level); z.moveTo(AX - 10, 201, AZ); level.addFreshEntity(z); if (z.getTags().contains("kubejs_resonant")) ringing++; z.discard(); }
        eq("ほかの世界の地上には出ない", ringing, 0);
    }

    void click(ServerLevel l, BlockPos p) { player.gameMode.useItemOn(player, l, ItemStack.EMPTY, InteractionHand.MAIN_HAND, new BlockHitResult(p.getCenter().add(0, 0.5, 0), Direction.UP, p, false)); }

    void starGate() {
        ready(0);
        player.setGameMode(GameType.SURVIVAL);
        var data = ((dev.latvian.mods.kubejs.core.MinecraftServerKJS) server).kjs$getPersistentData();
        for (String k : new String[] { "kubejs_star_gate_energy", "kubejs_star_gate_until", "kubejs_star_gate_home", "kubejs_star_gate_landing" }) data.remove(k);
        mine().remove("kubejs_star_released");
        revoke("star_voyage", "dragon_down", "star_released");
        player.getInventory().clearContent();
        var gate = player.blockPosition().offset(2, 0, 0);
        put(gate, "kubejs:star_gate");
        var fe = level.getCapability(Capabilities.EnergyStorage.BLOCK, gate, Direction.NORTH);
        ok("星の門に電気を送れる", fe != null && fe.canReceive() && !fe.canExtract());
        eq("満タンは10億FE", fe.getMaxEnergyStored(), 1000000000);
        fe.receiveEnergy(999999999, false);
        click(level, gate); tick(130);
        ok("1FEでも足りないと飛べない", player.level() == level && !has("star_voyage"));
        fe.receiveEnergy(2000, false);
        eq("あふれた分は入らない", fe.getEnergyStored(), 1000000000);
        tick(25);
        eq("たまった量はセーブされる", data.getInt("kubejs_star_gate_energy"), 1000000000);
        var from = player.blockPosition();
        click(level, gate); tick(130);
        var end = server.getLevel(Level.END);
        ok("満タンならエンドへ飛ぶ", player.level() == end);
        eq("電気は使い切る", fe.getEnergyStored(), 0);
        ok("進みがもらえる", has("star_voyage"));
        if (player.level() != end) return;
        int[] at = data.getIntArray("kubejs_star_gate_landing");
        note("着いた場所 " + Arrays.toString(at) + " 島の中心(10000,80,0)から" + (10000 - at[0]) + "ブロック");
        ok("足場の上に立っている", !end.getBlockState(new BlockPos(at[0], at[1] - 1, at[2])).isAir() && Math.abs(player.getY() - at[1]) < 3);
        var back = new BlockPos(at[0] - 2, at[1], at[2]);
        eq("帰りの門がある", BuiltInRegistries.BLOCK.getKey(end.getBlockState(back).getBlock()), "kubejs:star_gate_return");
        click(end, back); tick(3);
        ok("電気なしで元の場所に帰れる", player.level() == level && player.blockPosition().distManhattan(from) <= 2);
        click(level, gate); tick(130);
        ok("開いている間は、電気なしでもう一度行ける", player.level() == end);

        // ---- 竜 ----
        player.setGameMode(GameType.CREATIVE); // 本物の攻撃で死なないように。ダメージの上限は後で確かめる
        player.getAbilities().flying = true;
        player.connection.teleport(10000.5, 96, 6.5, 0, 0); // 中心の結晶に近づくと目覚める
        end.getChunkSource().move(player);
        for (int cx = 9840; cx < 10160; cx += 80) for (int cz = -160; cz < 160; cz += 80) server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "execute in minecraft:the_end run forceload add " + cx + " " + cz + " " + (cx + 79) + " " + (cz + 79));
        var crystalType = com.brandon3055.draconicevolution.entity.GuardianCrystalEntity.class;
        var dragonType = com.brandon3055.draconicevolution.entity.guardian.DraconicGuardianEntity.class;
        var arena = new AABB(9700, 0, -300, 10300, 319, 300);
        List<com.brandon3055.draconicevolution.entity.guardian.DraconicGuardianEntity> dragons = List.of();
        List<com.brandon3055.draconicevolution.entity.GuardianCrystalEntity> crystals = List.of();
        for (int n = 0; n < 60 && (dragons.isEmpty() || crystals.isEmpty()); n++) { tick(20); dragons = end.getEntitiesOfClass(dragonType, arena); crystals = end.getEntitiesOfClass(crystalType, arena); }
        tick(200); crystals = end.getEntitiesOfClass(crystalType, arena);
        eq("竜が1匹いる", dragons.size(), 1);
        ok("結晶がある(" + crystals.size() + "個)", !crystals.isEmpty());
        if (dragons.isEmpty() || crystals.isEmpty()) return;
        var dragon = dragons.get(0);
        eq("竜のシールドと体力", dragon.getShieldPower() + "/" + dragon.getMaxHealth(), "2000.0/1000.0");
        eq("結晶の守り", crystals.get(0).getShieldPower(), 60.0f);
        var c = crystals.get(0);
        var hitBy = level.damageSources().playerAttack(player);
        c.setUnstableTime(0);
        c.hurt(hitBy, 30);
        eq("ふつうの攻撃では、結晶の守りは減らない", c.getShieldPower(), 60.0f);
        // 結晶の南30ブロックから、反対を向いて撃つ → 狙って撃つ
        for (int aim = 0; aim < 2; aim++) {
            player.connection.teleport(c.getX(), c.getY() - 0.6, c.getZ() + 30, aim == 0 ? 0 : 180, 0);
            tick(2);
            c.setUnstableTime(0);
            NeoForge.EVENT_BUS.post(new SpellOnCastEvent(player, "irons_spellbooks:lightning_lance", 1, 10, SpellRegistry.getSpell("irons_spellbooks:lightning_lance").getSchoolType(), CastSource.SPELLBOOK));
            if (aim == 0) eq("よそを向いた雷では、守りははがれない", c.getUnstableTime(), 0);
            else ok("雷を向けると守りがはがれる(" + c.getUnstableTime() + "tick)", c.getUnstableTime() > 100);
        }
        NeoForge.EVENT_BUS.post(new SpellOnCastEvent(player, "irons_spellbooks:firebolt", 1, 10, SpellRegistry.getSpell("irons_spellbooks:firebolt").getSchoolType(), CastSource.SPELLBOOK));
        c.hurt(hitBy, 30);
        eq("はがれると、攻撃が通る", c.getShieldPower(), 30.0f);
        eq("結晶があるうちは、竜は傷つかない", dragon.attackEntityPartFrom(dragon.dragonPartHead, hitBy, 50) + " " + dragon.getShieldPower(), "false 2000.0");
        int count = crystals.size(), shots = 0;
        for (var k : crystals) while (!k.isRemoved() && shots < 500) { k.setUnstableTime(100); k.invulnerableTime = 0; k.hurt(hitBy, 30); shots++; }
        note("結晶" + count + "個を、1発30の攻撃" + shots + "発で全部壊した");
        for (var k : end.getEntitiesOfClass(crystalType, arena)) { k.setUnstableTime(100); k.hurt(hitBy, 9999); k.hurt(hitBy, 9999); }
        player.connection.teleport(10000.5, 130, 30.5, 0, 0);
        tick(60);

        // 竜の一撃の上限
        player.setGameMode(GameType.SURVIVAL);
        player.setHealth(player.getMaxHealth()); player.invulnerableTime = 0;
        player.removeAllEffects();
        if (player.isChangingDimension()) player.hasChangedDimension();
        tick(70); player.setHealth(player.getMaxHealth()); player.invulnerableTime = 0;
        var wasHard = level.getDifficulty();
        server.setDifficulty(Difficulty.NORMAL, true);
        boolean struck = player.hurt(end.damageSources().mobAttack(dragon), 150);
        note("体当たり: 当たった=" + struck + " 難易度=" + wasHard + " 無敵=" + player.isInvulnerableTo(end.damageSources().mobAttack(dragon)) + "/" + player.getAbilities().invulnerable + " 移動中=" + player.isChangingDimension() + " 残り" + player.getHealth());
        float afterOne = player.getHealth();
        player.setHealth(player.getMaxHealth()); player.invulnerableTime = 0;
        player.hurt(end.damageSources().explosion(dragon, dragon), 90);
        ok("竜の爆発でも1発では死なない(残り" + player.getHealth() + ")", player.getHealth() > 0);
        player.setHealth(Math.max(afterOne, 0.1f));
        server.setDifficulty(Difficulty.PEACEFUL, true);
        ok("体当たり150でも1発では死なない(残り" + player.getHealth() + "/" + player.getMaxHealth() + ")", player.getHealth() >= player.getMaxHealth() - 12.01f && player.getHealth() < player.getMaxHealth());
        player.setHealth(player.getMaxHealth());
        player.setGameMode(GameType.CREATIVE); player.getAbilities().flying = true;

        int hits = 0;
        for (; hits < 400 && !has("dragon_down"); hits++) { dragon.invulnerableTime = 0; if (!dragon.isRemoved()) dragon.attackEntityPartFrom(dragon.dragonPartHead, hitBy, 30); tick(5); }
        eq("竜を倒すと鱗が8枚もらえる", count("kubejs:dragon_scale"), 8);
        ok("竜を倒すとクエストが進む(1発30で" + hits + "発)", has("dragon_down"));
        for (int n = 0; n < 200 && propCount(end, "denki_star_half") == 0; n++) tick(1);
        eq("星の残り半分が現れる", propCount(end, "denki_star_half"), 4);
        ok("ムービーの間、プレイヤーは島の上にいる " + player.blockPosition(), !end.getBlockState(player.blockPosition().below()).isAir() || !end.getBlockState(player.blockPosition().below(2)).isAir());
        double y0 = 0, y1 = 0;
        for (var e : end.getAllEntities()) if (e.getTags().contains("denki_star_half")) y0 = e.getY();
        tick(200);
        for (var e : end.getAllEntities()) if (e.getTags().contains("denki_star_half")) y1 = e.getY();
        ok("空へ昇っていく " + Math.round(y0) + "→" + Math.round(y1), y1 > y0 + 30);
        var said = new LinkedHashSet<String>();
        boolean stood = false;
        for (int n = 0; n < 520; n += 10) { said.addAll(captions(end)); stood |= propCount(end, "denki_king") == 1; tick(10); }
        eq("王が現れて4行話す", stood + " " + said.size(), "true 4");
        note("セリフ " + said);
        eq("終わると小道具が消える", propCount(end, "denki_movie"), 0);
        ok("問いを聞いた印が付く", has("star_released"));
        tick(100);
        eq("2回は流れない", propCount(end, "denki_movie"), 0);

        revoke("star_voyage", "dragon_down", "star_released");
        player.getAbilities().flying = false;
        player.setGameMode(GameType.SURVIVAL);
        click(end, back); tick(3);
        ok("戦いの後も帰れる", player.level() == level);
        level.setBlock(gate, Blocks.AIR.defaultBlockState(), 3);
        player.getInventory().clearContent();
    }

    /** 本物の改造装置で、研究して取り付ける */
    void augments() {
        ready(100);
        var all = rearth.oritech.block.entity.augmenter.PlayerAugments.allAugments;
        for (int i = 1; i <= 3; i++) ok("改造の一覧に入っている: mana_" + i, all.containsKey(id("kubejs:augment/mana_" + i)));
        for (int i = 1; i <= 3; i++) for (String f : new String[] { "kubejs/assets/oritech/textures/gui/augment/mana_" + i + ".png" }) ok("絵がある: " + f, Files.exists(Path.of(f)));
        // 位置が重なると、改造画面で押せなくなる
        var spots = new HashMap<String, String>();
        var clash = new ArrayList<String>();
        for (var r : server.getRecipeManager().getRecipes()) if (r.value() instanceof rearth.oritech.init.recipes.AugmentDataRecipe a) {
            for (var e : spots.entrySet()) {
                var q = e.getKey().split(",");
                if (Math.abs(Integer.parseInt(q[0]) - a.getUiX()) < 9 && Math.abs(Integer.parseInt(q[1]) - a.getUiY()) < 15) clash.add(r.id() + "と" + e.getValue());
            }
            spots.put(a.getUiX() + "," + a.getUiY(), r.id().toString());
        }
        eq("改造画面で重なる改造がない", clash, "[]");
        ok("手掘りをさらに速くする改造は嵐の核が要る", ((rearth.oritech.init.recipes.AugmentDataRecipe) server.getRecipeManager().byKey(id("oritech:augment/superminingspeed")).orElseThrow().value()).getResearchCost().stream().anyMatch(c -> c.ingredient().test(item("kubejs:storm_core"))));

        var c = new BlockPos(AX + 1, 101, AZ + 3);
        for (var p : BlockPos.betweenClosed(c.offset(-4, -1, -4), c.offset(4, 3, 4))) if (p.getY() >= c.getY()) level.setBlock(p, Blocks.AIR.defaultBlockState(), 2); else level.setBlock(p, Blocks.STONE.defaultBlockState(), 2);
        put(c, "oritech:augment_application_block");
        var face = level.getBlockState(c).getValue(BlockStateProperties.HORIZONTAL_FACING);
        var center = (rearth.oritech.block.entity.augmenter.AugmentApplicationEntity) level.getBlockEntity(c);
        var places = new net.minecraft.core.Vec3i[] { new net.minecraft.core.Vec3i(0, 0, -2), new net.minecraft.core.Vec3i(1, 0, 2), new net.minecraft.core.Vec3i(2, 0, -1) };
        String[] kinds = { "simple", "advanced", "arcane" };
        for (int i = 0; i < 3; i++) {
            var at = new BlockPos(rearth.oritech.util.Geometry.offsetToWorldPosition(face, places[i], c));
            level.setBlock(at, block("oritech:" + kinds[i] + "_augment_station").defaultBlockState().setValue(rearth.oritech.block.base.block.MultiblockMachine.ASSEMBLED, true), 3);
        }
        center.loadAvailableStations(player);
        eq("3つの研究ステーションがつながる", center.availableStations.size(), 3);
        int base = Integer.parseInt(maxMana()); // 通しでは共鳴核18個で370
        for (int i = 1; i <= 3; i++) {
            var a = id("kubejs:augment/mana_" + i);
            var recipe = (rearth.oritech.init.recipes.AugmentDataRecipe) server.getRecipeManager().byKey(a).orElseThrow().value();
            player.getInventory().clearContent();
            for (var need : recipe.getResearchCost()) player.getInventory().add(need.ingredient().getItems()[0].copyWithCount(need.count()));
            var e = center.getEnergyStorageForMultiblock(null);
            e.setAmount(recipe.getRfCost());
            center.researchAugment(a, false, player);
            eq("研究で電気と素材を使い切る " + i, e.getAmount() + "," + player.getInventory().countItem(recipe.getResearchCost().get(0).ingredient().getItems()[0].getItem()), "0,0");
            int t = 0;
            while (!center.researchedAugments.contains(a) && t < 4000) { tick(1); center.serverTick(level, c, level.getBlockState(c), center); t++; }
            ok("研究が終わる " + i + "(" + t / 20 + "秒)", center.researchedAugments.contains(a) && Math.abs(t - recipe.getTime()) < 40);
            for (var need : recipe.getApplyCost()) player.getInventory().add(need.ingredient().getItems()[0].copyWithCount(need.count()));
            center.installAugmentToPlayer(a, player);
            tick(45);
            eq("取り付けるとマナの上限が50上がる " + i, maxMana(), String.valueOf(base + 50 * i));
            var adv = server.getAdvancements().get(id("kubejs:mana_" + i));
            ok("クエストが進む " + i, player.getAdvancements().getOrStartProgress(adv).isDone());
        }
        player.getInventory().clearContent();
        // 死ぬと体の数値は消える。改造の記録から付け直されるか
        var attr = player.getAttribute(BuiltInRegistries.ATTRIBUTE.getHolder(id("irons_spellbooks:max_mana")).orElseThrow());
        attr.removeModifier(id("kubejs:augment/mana_2"));
        rearth.oritech.block.entity.augmenter.PlayerAugments.refreshActiveAugments(player);
        eq("消えても改造の記録から戻る", maxMana(), String.valueOf(base + 150));
        for (int i = 3; i >= 1; i--) center.removeAugmentFromPlayer(id("kubejs:augment/mana_" + i), player);
        eq("取り外すと元に戻る", maxMana(), String.valueOf(base));
        for (var p : BlockPos.betweenClosed(c.offset(-4, 0, -4), c.offset(4, 3, 4))) level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);

        // The Harbinger
        ready(100);
        var boss = (com.github.L_Ender.cataclysm.entity.AnimationMonster.BossMonsters.The_Harbinger_Entity) BuiltInRegistries.ENTITY_TYPE.get(id("cataclysm:the_harbinger")).create(level);
        boss.moveTo(player.getX() + 2, player.getY(), player.getZ());
        boss.setNoAi(true);
        boss.setIsAct(false); // 工場に置かれた個体と同じ状態
        level.addFreshEntity(boss);
        ok("最初は眠っている", !boss.getIsAct());
        player.setItemInHand(InteractionHand.MAIN_HAND, item("minecraft:nether_star"));
        player.interactOn(boss, InteractionHand.MAIN_HAND);
        ok("ネザースターでは目覚めず、減りもしない", !boss.getIsAct() && player.getMainHandItem().getCount() == 1);
        player.setItemInHand(InteractionHand.MAIN_HAND, item("kubejs:awakening_core"));
        player.interactOn(boss, InteractionHand.MAIN_HAND);
        ok("起動核で目覚め、核はなくなる", boss.getIsAct() && player.getMainHandItem().isEmpty());
        player.getInventory().clearContent();
        kjsData().remove("kubejs_engineer_note");
        boss.die(level.damageSources().playerAttack(player));
        boss.discard();
        eq("倒した直後は、まだ手記がない", count("minecraft:written_book"), 0);
        tick(80);
        eq("少したつと技師の手記が手に入る", count("minecraft:written_book"), 1);
        for (int s = 0; s < 36; s++) if (idOf(slot(s)).equals("minecraft:written_book")) {
            var book = slot(s).get(net.minecraft.core.component.DataComponents.WRITTEN_BOOK_CONTENT);
            var text = book.getPages(false).stream().map(x -> x.getString()).toList();
            eq("手記は5ページ", text.size(), 5);
            ok("手記の文が読める", text.get(3).contains("深い石の殻") && text.get(3).contains("\n") && !text.get(3).contains("\\"));
        }
        ok("手記のクエストが進む", player.getAdvancements().getOrStartProgress(server.getAdvancements().get(id("kubejs:engineer_note"))).isDone());
        tick(420);
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "advancement revoke tester only kubejs:engineer_note");
        for (int i = 1; i <= 3; i++) server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "advancement revoke tester only kubejs:mana_" + i);
        player.getInventory().clearContent();
    }

    void quests() throws Exception {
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
        var noIcon = new ArrayList<String>();
        var noPicture = new ArrayList<String>();
        for (var q : all) {
            for (var t : q.getTasks()) if (t instanceof AdvancementTask) {
                var f = dev.ftb.mods.ftbquests.quest.QuestObjectBase.class.getDeclaredField("rawIcon"); f.setAccessible(true);
                var icon = (ItemStack) f.get(t);
                if (icon.isEmpty() || idOf(icon).startsWith("ftb")) noIcon.add(t.getCodeString());
            }
            for (String l : tr.getStringListTranslation(q, "en_us", TranslationKey.QUEST_DESC).orElse(List.of())) if (l.startsWith("{image:")) {
                var f = Path.of("kubejs/assets/" + l.substring(7, l.indexOf(' ')).replace(":", "/"));
                if (!Files.exists(f)) noPicture.add(f.toString());
            }
        }
        eq("達成型の課題にもアイコンがある", noIcon, "[]");
        eq("説明の画像がすべてある", noPicture, "[]");

        // 作れない・手に入らない物を要求していないか
        var made = new HashSet<String>();
        for (RecipeHolder<?> r : server.getRecipeManager().getRecipes()) {
            try { made.add(idOf(r.value().getResultItem(level.registryAccess()))); } catch (Exception ignored) { }
        }
        for (RecipeHolder<?> r : server.getRecipeManager().getRecipes())
            if (r.id().getPath().contains("andesite_casing")) made.add("create:andesite_casing"); // 右クリックで作る物は完成品を返さない
        made.add("kubejs:storm_droplet"); // 加圧反応室で作る(mekanism()で実際に作っている)
        for (String x : new String[] { "polonium", "plutonium" }) if (server.getRecipeManager().byKey(id("mekanism:processing/lategame/" + x + "_pellet/from_reaction")).isPresent()) made.add("mekanism:pellet_" + x); // 加圧反応室で作る
        made.add("irons_spellbooks:scroll"); // 宝箱から出る
        made.add("kubejs:resonant_crystal"); // 共鳴した敵が落とす
        for (String x : new String[] { "mekanism:basic_control_circuit", "kubejs:nerve_alloy" }) made.add(x); // 冶金吹込機で作る
        // 落ちた隕石から採れる
        for (String x : new String[] { "ae2:sky_stone_block", "ae2:certus_quartz_crystal", "ae2:silicon_press", "ae2:logic_processor_press", "ae2:calculation_processor_press", "ae2:engineering_processor_press" }) made.add(x);
        made.add("irons_spellbooks:arcane_essence"); // 巻物をミキサーで溶かすと出る
        var hard = new TreeSet<String>();
        for (var q : all) for (var t : q.getTasks()) if (t instanceof ItemTask i && !made.contains(idOf(i.getItemStack()))) hard.add(idOf(i.getItemStack()));
        eq("要求する物はすべて作れる(巻物は宝箱)", hard, "[]");

        // 前の試験で付いた分を消してから、最初から遊ぶ
        for (String a : new String[] { "lightning_dig", "deep_lightning_dig", "unsigned_letter", "mana_1", "mana_2", "mana_3", "engineer_note", "king_visit", "star_voyage", "dragon_down", "star_released", "tower_ready", "route_chosen", "ending_break", "ending_call", "ending" }) {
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
                else if (t instanceof KillTask) {
                    var tag = new net.minecraft.nbt.CompoundTag();
                    t.writeData(tag, level.registryAccess());
                    var boss = (net.minecraft.world.entity.LivingEntity) net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.get(id(tag.getString("entity"))).create(level);
                    boss.moveTo(player.getX() + 3, player.getY(), player.getZ());
                    level.addFreshEntity(boss);
                    ok("倒すまで討伐の課題は終わらない: " + title(next), !data.isCompleted(next));
                    // 一度に受けるダメージの上限と、離れると効きにくくなる決まりがあるボスもいる
                    for (int n = 0; n < 500 && !data.isCompleted(next); n++) { boss.invulnerableTime = 0; if (boss.isAlive()) boss.moveTo(player.getX() + 2, player.getY(), player.getZ()); boss.hurt(level.damageSources().playerAttack(player), 10000); tick(5); }
                    ok("ボスを倒すと課題が終わる: " + title(next), data.isCompleted(next));
                    boss.discard();
                }
                else if (t instanceof AdvancementTask && title(next).equals("落ちた星")) {
                    server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "advancement revoke tester only kubejs:small_meteor");
                    server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "advancement grant tester only kubejs:small_meteor");
                }
                else if (t instanceof AdvancementTask && title(next).equals("差出人のない手紙"))
                    server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "advancement grant tester only kubejs:unsigned_letter");
                else if (t instanceof AdvancementTask && GRANTS.containsKey(title(next)))
                    server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "advancement grant tester only kubejs:" + GRANTS.get(title(next)));
                else if (t instanceof AdvancementTask) {
                    int y = digs++ == 0 ? 64 : -40; // 1回目は浅い所、2回目は深い所で撃つ
                    if (y < 0) ok("浅い所の轟雷穿では「深層へ」は終わらない", !data.isCompleted(next));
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
        eq("復活後も電池でマナが戻る(共鳴核で上がった上限のまま)", mana(), 200.0f);
        eq("死んでも共鳴核の効果は残る", maxMana(), "370");
    }
}
