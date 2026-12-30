# 工業で魔法使いになるmodpack(試作1)

「電池で雷を撃って深い石を掘る」が面白いかを確かめるための試作です。
Minecraft 1.21.1 / NeoForge 21.1.269以上 / 1人用

## 入れ方(CurseForge)

1. CurseForgeでMinecraftを開き、カスタムプロファイルの作成画面で「インポート」を選ぶ
2. `denki-mahou.zip` を選ぶ(modは自動でダウンロードされる)
3. できた「denki-mahou」をプレイする

zipは `./build.sh` で `dist/` に作れます。中のmodの版は `manifest.json` にあります。

## 入っているmod

追加分: AE2 19.2.20(AE2 Wireless Terminals、Advanced AE) / Oritech 1.2.15 / L_Ender's Cataclysm 3.33 / Mowzie's Mobs 1.8.2 / Bosses of Mass Destruction 1.3.3 / Director's Camera 1.0.2 / FTB Chunks 2101.1.25

Create 6.0.10 / Iron's Spells 3.16.5 / KubeJS 2101.7.2 / KubeJS Create 2101.3.1 / KubeJS Iron's Spells 7.2 / JEI 19.76.1
クエスト: FTB Quests 2101.1.42(前提: FTB Library、FTB Teams、Architectury)、FTB XMod Compat 21.1.15(クエストのアイテムをクリックするとJEIのレシピが開く)
前提: Rhino、Curios、GeckoLib、playerAnimator、Iron's Lib、MezzConfig
軽量化: Sodium 0.8.15、Lithium、FerriteCore、ModernFix、Entity Culling

Sodiumは0.8系だとクラッシュ報告があるため、0.6系に固定しています。

### スクリプトが抜けることがある

**CurseForgeのインポートでは、`.js` と `.snbt` のファイルが抜け落ちます。** このままだと電池・轟雷穿・深さの硬さ・レシピ・クエストが全部入りません。インポート後に、このリポジトリの `kubejs` と `config` を、できたプロファイルのフォルダに上書きコピーしてから起動してください。

## 動作確認(チートありのワールドで5分)

```
/give @s kubejs:battery_grimoire
/give @s kubejs:crude_battery
/tp @s ~ -40 ~
```

- 魔導書を装備し、石を見て魔法を使うと3x3で掘れる(使うキーは設定の「選択した呪文を唱える」)
- 1回で電池の残量が10減る
- 電池を捨てるとマナが0になり、魔法が使えない
- Y-40の石はつるはしだとかなり遅い
- JEIで「雷のルーン」のレシピが組立ラインになっている

## 通常の進み方

1. 銅と亜鉛と紙で「粗末な電池」を作る
2. 銅の板とレッドストーンで「ルーン基板」を作る
3. プレス→のこぎり→プレスを3周して「雷のルーン」にする
4. 銅の魔導書と合わせて「電池式の魔導書」にする

## 調整する場所

- 深さと硬さ: `kubejs/startup_scripts/mining_depth.js` の `DEPTH_STEPS`
- 魔法の消費と待ち時間: `kubejs/startup_scripts/lightning_dig.js`
- 電池の容量: `kubejs/startup_scripts/items.js` の `maxDamage`
- 硬くなる石の種類: `kubejs/data/kubejs/tags/block/hard_at_depth.json`

## クエスト

- 第1章「電気で魔法を撃つ」: 電池→Create→雷のルーン→魔導書→轟雷穿→深層
- 第2章「共鳴する深層」: 共鳴した敵→雷撃のルーン→攻撃魔法、巻物とインクの工業

- 並びと課題: `config/ftbquests/quests/chapters/`
- 文章: `config/ftbquests/quests/lang/ja_jp.snbt`。翻訳するときは、同じ形で `en_us.snbt` などを横に作る。訳がない言語では日本語が出る
- 轟雷穿の達成は隠し進捗(`kubejs/data/kubejs/advancement`)で判定し、`lightning_dig.js` が付ける

## 自動テスト

画面なしのサーバーに仮想プレイヤーを入れて、掘る・撃つ・電池を捨てる・機械で作る・クエストを最初から最後まで進める、を本物の処理で確認します。約1分半かかります(初回はサーバー本体の取得も行います)。

```
python3 tests/server/run.py --mods "<modsフォルダ>" --accept-eula
```

- 必要なもの: Linux、Java 21(JDK)、Python 3、curl
- `--accept-eula` は [MinecraftのEULA](https://aka.ms/MinecraftEULA) に同意済みの場合だけ付ける
- 結果は `dist/test-server/report.md`。modやサーバー本体はこのリポジトリには入れない
- 画面の表示、キー操作、Sodiumなど画面用のmodは確認できない


## 敵・武器・巻物

- 共鳴した敵(`kubejs/server_scripts/resonance.js`): Y0より下のゾンビ・スケルトン・クリーパーの約2割。深層で20発撃つたびに1体寄ってくる。割合・威力・間隔はファイル先頭の `RESONANCE` で変えられる
- 帯電剣(`charged_sword.js`): 威力4。電池があれば7になり、1発で電池を2使う
- 巻物とインク(`scroll_industry.js`): 巻物はミキサーで等級どおりのインクに戻る。レア以上のインクは組立ラインでしか作れない(6→12→30工程)

## 塞いである抜け道

- クリーパー、ウィザー、魔法などの爆発や体当たりでは、Y16より下の硬い石は壊れない
- Createのドリルとローラーは作れない。デプロイヤーは硬い石を掘れない
- 電池を捨てた直後や、詠唱中に捨てたときのただ撃ちはできない

TNTだけは深い石を壊せます。その代わり、真ん中の材料が火薬から雷のルーンに変わっています。

## わざと残している抜け道

- 巻物の魔法は電池なしで使え、電池も減らない(使い切りのため)
- 砂漠の寺院や廃坑で拾えるTNTは、ルーンなしで手に入り、深い石も壊せる
- Iron's Spellsの採掘魔法(Spectral Hammer)は深い石を掘れる。ただし電池は減る

## うまく動かないとき

`logs/kubejs/startup.log`、`logs/kubejs/server.log`、`logs/latest.log` を見ればだいたい分かります。
