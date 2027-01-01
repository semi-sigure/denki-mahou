// アイテムの登録
StartupEvents.registry('item', event => {
  // 粗末な電池: 耐久値をそのまま電気残量として使う(200 = マナ200ぶん)
  event.create('crude_battery').maxDamage(200).disableRepair()

  // 雷のルーンの材料
  event.create('rune_plate')
  event.create('incomplete_lightning_rune', 'create:sequenced_assembly')

  // 最初から「轟雷穿」が入った魔導書
  event.create('battery_grimoire', 'irons_spells_js:spellbook')
    .addSpell('kubejs:lightning_dig', 1)

  // 攻撃魔法を覚えるまでのつなぎの剣。電池を持っていると電気が乗る(charged_sword.js)
  event.create('charged_sword', 'sword').tier('iron').attackDamageBaseline(1)

  // 2章の剣。帯電剣を鍛え直す
  event.create('resonant_sword', 'sword').tier('diamond').attackDamageBaseline(2)

  // 共鳴した敵が落とす結晶と、2つ目のルーン
  event.create('resonant_crystal')
  event.create('resonant_plate')
  event.create('incomplete_storm_rune', 'create:sequenced_assembly')
  event.create('storm_rune')

  // 共鳴した敵が落とす、体の改造の素材(使うのは4章)
  event.create('resonant_nerve')
  event.create('resonant_bone')
  event.create('charged_organ')

  // 3章の鍵の素材
  event.create('incomplete_star_iron_plate', 'create:sequenced_assembly')
  event.create('star_iron_plate')

  // 生体回路の途中の部品(mekanism.js)
  event.create('nerve_alloy')
  event.create('incomplete_bio_board', 'create:sequenced_assembly')
  event.create('bio_board')

  // The Harbingerを起こす核(harbinger.js)
  event.create('awakening_core').unstackable().fireResistant()

  // 4章と5章の鍵の素材(嵐の核の作り方は storm_core.js)
  event.create('bio_circuit')
  event.create('storm_core')
  event.create('storm_droplet')
  event.create('incomplete_storm_board', 'create:sequenced_assembly')
  event.create('storm_board')

  // 6章: 竜が落とす鱗(核分裂炉と塔に使う)と、魔法を黙らせる剣(silent_sword.js)
  event.create('dragon_scale').fireResistant()
  event.create('star_heart').fireResistant().rarity('epic').glow(true) // クリアのごほうび
  event.create('silent_sword', 'sword').tier('netherite').attackDamageBaseline(7).speedBaseline(-1.7).fireResistant()

  // マナの結晶。ランク1はArs Nouveauのソースジェムをそのまま使う
  event.create('charged_crystal')
  event.create('resonant_mana_crystal')
  event.create('star_mana_crystal')
  event.create('life_mana_crystal')
  event.create('storm_mana_crystal')
  event.create('blank_grimoire').unstackable()

  // 共鳴核: 大きなボスが1個だけ残す。鎮めてから使うと、マナの上限が上がる(resonance_core.js)
  event.create('resonance_core').unstackable().fireResistant().glow(true)
  event.create('tuned_core').unstackable().fireResistant()

  // 放電共鳴器の部品
  event.create('incomplete_discharge_electrode', 'create:sequenced_assembly')
  event.create('discharge_electrode')
  event.create('sleeping_core')
  event.create('resonance_shell')

  // 攻撃魔法も入った魔導書
  event.create('storm_grimoire', 'irons_spells_js:spellbook')
    .setMaxSpellSlots(5)
    .addSpell('kubejs:lightning_dig', 1)
    .addSpell('irons_spellbooks:lightning_lance', 1)

  // 上位インクの作りかけ
  event.create('incomplete_rare_ink', 'create:sequenced_assembly')
  event.create('incomplete_epic_ink', 'create:sequenced_assembly')
  event.create('incomplete_legendary_ink', 'create:sequenced_assembly')
})
