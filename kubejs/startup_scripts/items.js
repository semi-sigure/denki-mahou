// アイテムの登録
StartupEvents.registry('item', event => {
  // 粗末な電池: 耐久値をそのまま電気残量として使う(200 = マナ200ぶん)
  event.create('crude_battery').maxDamage(200).disableRepair()

  // 雷のルーンの材料
  event.create('rune_plate')
  event.create('incomplete_lightning_rune', 'create:sequenced_assembly')

  // 最初から「雷掘り」が入った魔導書
  event.create('battery_grimoire', 'irons_spells_js:spellbook')
    .addSpell('kubejs:lightning_dig', 1)
})
