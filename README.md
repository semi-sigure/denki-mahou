# 工業で魔法使いになるmodpack(試作1)

「電池で雷を撃って深い石を掘る」が面白いかを確かめるための試作です。
Minecraft 1.21.1 / NeoForge 21.1.221以上 / 1人用

## 入れるmod(すべて1.21.1のNeoForge版)

| mod | 必要な版 |
|---|---|
| Create | 6.0以上 |
| Iron's Spells 'n Spellbooks | 3.16.3以上 |
| KubeJS | 2101.7.2以上 |
| KubeJS Create | 最新 |
| KubeJS Iron's Spells | 7.2以上(古い版では動きません) |
| JEI | 最新 |

Rhino、Curios、GeckoLib、Player Animator、Iron's Libなどの前提modは、ランチャーの表示に従って一緒に入れてください。

## 入れ方

1. ランチャーで1.21.1 / NeoForgeの新しい環境を作る
2. 上のmodを入れて一度起動し、終了する
3. その環境のフォルダ(modsフォルダがある場所)に、この `kubejs` フォルダを上書きで入れる
4. 起動して新しいワールドを作る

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

## 分かっている抜け道

TNTやクリーパーの爆発では深い石も壊せます。試作1ではそのままにしています。

## うまく動かないとき

`logs/kubejs/startup.log`、`logs/kubejs/server.log`、`logs/latest.log` を見ればだいたい分かります。
