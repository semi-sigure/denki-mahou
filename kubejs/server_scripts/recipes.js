// 組立ラインの工程
let press = () => ({ type: 'create:pressing' })
let cut = () => ({ type: 'create:cutting', processing_time: 50 })
let deploy = item => ({ type: 'create:deploying', with: { item: item } })
let fill = (fluid, amount) => ({ type: 'create:filling', with: { type: 'neoforge:single', fluid: fluid, amount: amount } })

function assembly(event, line) {
  event.custom({
    type: 'create:sequenced_assembly',
    ingredient: { item: line.from },
    transitional_item: { id: line.via },
    loops: line.loops,
    results: [{ id: line.to }],
    sequence: line.steps.map(step => {
      let recipe = { type: step.type, ingredients: [{ item: line.via }], results: [{ id: line.via }] }
      if (step.with) recipe.ingredients.push(step.with)
      if (step.processing_time) recipe.processing_time = step.processing_time
      return recipe
    })
  }).id(line.id)
}

ServerEvents.recipes(event => {
  // 元のレシピを外す: 雷のルーンはCreateで作る。ローラーは深層の抜け道になるので作れない
  event.remove({ id: 'irons_spellbooks:lightning_rune' })
  event.remove({ id: 'create:crafting/kinetics/mechanical_drill' })
  event.remove({ id: 'create:crafting/kinetics/mechanical_roller' })
  event.remove({ id: 'minecraft:tnt' })
  // 小さなTNTは硬い石を守る仕組みが効かないので作れない
  event.remove({ output: 'ae2:tiny_tnt' })
  // 原子炉・粒子加速器・核爆弾はクリア後に回す
  event.remove({ output: 'oritech:reactor_controller' })
  event.remove({ output: 'oritech:accelerator_controller' })
  event.remove({ output: 'oritech:nuke' })
  event.remove({ output: 'oritech:low_yield_nuke' })
  // ネザライトはかまどで焼けない。Oritechの機械で砕いて作る(4章)
  event.remove({ type: 'minecraft:smelting', output: 'minecraft:netherite_scrap' })
  event.remove({ type: 'minecraft:blasting', output: 'minecraft:netherite_scrap' })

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
  assembly(event, {
    id: 'kubejs:lightning_rune',
    from: 'kubejs:rune_plate',
    via: 'kubejs:incomplete_lightning_rune',
    to: 'irons_spellbooks:lightning_rune',
    loops: 3,
    steps: [press(), cut(), press()]
  })

  // 雷撃のルーン: 同じ加工を5周
  assembly(event, {
    id: 'kubejs:storm_rune',
    from: 'kubejs:resonant_plate',
    via: 'kubejs:incomplete_storm_rune',
    to: 'kubejs:storm_rune',
    loops: 5,
    steps: [press(), cut(), press()]
  })

  // 星鉄板: 空の石とケルタスクォーツを重ねてプレス、を3周
  assembly(event, {
    id: 'kubejs:star_iron_plate',
    from: 'kubejs:resonant_plate',
    via: 'kubejs:incomplete_star_iron_plate',
    to: 'kubejs:star_iron_plate',
    loops: 3,
    steps: [deploy('ae2:sky_stone_block'), deploy('ae2:certus_quartz_crystal'), press()]
  })

  // メカニカルドリル: 硬い石を掘れる機械なので、5章の嵐の核が要る
  event.shaped('create:mechanical_drill', [' A ', 'ASA', ' C '], {
    A: 'create:andesite_alloy',
    S: 'kubejs:storm_core',
    C: 'create:andesite_casing'
  }).id('kubejs:mechanical_drill')

  // 帯電剣
  event.shaped('kubejs:charged_sword', ['CR', 'C ', 'S '], {
    C: '#c:ingots/copper',
    R: 'minecraft:redstone',
    S: 'minecraft:stick'
  })

  // 共鳴基板: 雷のルーンを共鳴結晶4個で囲む
  event.shaped('kubejs:resonant_plate', [' K ', 'KRK', ' K '], {
    K: 'kubejs:resonant_crystal',
    R: 'irons_spellbooks:lightning_rune'
  })

  // 充電式電池: 粗末な電池と同じ銅と亜鉛に、共鳴基板と真空管を足す
  event.shaped('kubejs:rechargeable_battery', ['CTC', 'ZBZ', 'CKC'], {
    C: 'create:copper_sheet',
    T: 'create:electron_tube',
    Z: 'create:zinc_ingot',
    B: 'kubejs:crude_battery',
    K: 'kubejs:resonant_plate'
  })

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

  // 攻撃魔法も入った魔導書
  event.shapeless('kubejs:storm_grimoire', ['kubejs:battery_grimoire', 'kubejs:storm_rune'])
})
