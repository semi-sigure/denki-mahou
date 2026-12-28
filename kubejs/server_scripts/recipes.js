ServerEvents.recipes(event => {
  // 元のレシピを外す: 雷のルーンはCreateで作る。ドリルとローラーは深層の抜け道になるので試作1では作れない
  event.remove({ id: 'irons_spellbooks:lightning_rune' })
  event.remove({ id: 'create:crafting/kinetics/mechanical_drill' })
  event.remove({ id: 'create:crafting/kinetics/mechanical_roller' })
  event.remove({ id: 'minecraft:tnt' })

  // 粗末な電池: 銅と亜鉛で紙をはさむ
  event.shaped('kubejs:crude_battery', ['C', 'P', 'Z'], {
    C: '#c:ingots/copper',
    P: 'minecraft:paper',
    Z: '#c:ingots/zinc'
  })

  // ルーン基板
  event.shaped('kubejs:rune_plate', [' C ', 'CRC', ' C '], {
    C: 'create:copper_sheet',
    R: 'minecraft:redstone'
  })

  // 雷のルーン: プレス→のこぎり→プレスを3周
  let step = type => {
    let recipe = {
      type: type,
      ingredients: [{ item: 'kubejs:incomplete_lightning_rune' }],
      results: [{ id: 'kubejs:incomplete_lightning_rune' }]
    }
    if (type == 'create:cutting') recipe.processing_time = 50
    return recipe
  }
  event.custom({
    type: 'create:sequenced_assembly',
    ingredient: { item: 'kubejs:rune_plate' },
    transitional_item: { id: 'kubejs:incomplete_lightning_rune' },
    loops: 3,
    results: [{ id: 'irons_spellbooks:lightning_rune' }],
    sequence: [step('create:pressing'), step('create:cutting'), step('create:pressing')]
  }).id('kubejs:lightning_rune')

  // TNT: 真ん中の火薬が雷のルーンに変わる。深い石を壊せる唯一の爆弾
  event.shaped('minecraft:tnt', ['GSG', 'SRS', 'GSG'], {
    G: 'minecraft:gunpowder',
    S: ['minecraft:sand', 'minecraft:red_sand'],
    R: 'irons_spellbooks:lightning_rune'
  }).id('kubejs:tnt')

  // 電池式の魔導書
  event.shapeless('kubejs:battery_grimoire', [
    'irons_spellbooks:copper_spell_book',
    'irons_spellbooks:lightning_rune'
  ])
})
