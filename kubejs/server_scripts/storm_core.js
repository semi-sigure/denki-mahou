// 5章: 嵐の核と、それで広がる工場
// 嵐のエッセンス(Scylla) → 加圧反応室で「嵐のしずく」6粒 → Createのライン → エンチャント装置
// 核1個にしずく6粒(基板に4、マナ結晶に2)。核を溶かすと12粒になるので、2個目からは工場で増やせる
function dissolve(event, id, input, mb, drops, ticks) {
  event.custom({
    type: 'mekanism:reaction',
    item_input: { count: 1, item: input },
    fluid_input: { amount: mb, tag: 'minecraft:water' },
    chemical_input: { amount: mb, chemical: 'mekanism:oxygen' },
    duration: ticks, energy_required: 200,
    item_output: { count: drops, id: 'kubejs:storm_droplet' }
  }).id('kubejs:' + id)
}

// 系統の服は、どれからでもネザライトの服に鍛え直せる
const SCHOOLS = ['electromancer', 'pyromancer', 'cryomancer', 'cultist', 'archevoker', 'priest', 'plagued', 'shadowwalker']

ServerEvents.recipes(event => {
  dissolve(event, 'storm_droplet', 'cataclysm:essence_of_the_storm', 1000, 6, 400)
  dissolve(event, 'storm_droplet_from_core', 'kubejs:storm_core', 4000, 12, 800)
  assembly(event, {
    id: 'kubejs:storm_board',
    from: 'kubejs:bio_circuit', via: 'kubejs:incomplete_storm_board', to: 'kubejs:storm_board',
    loops: 4, steps: [deploy('kubejs:storm_droplet'), deploy('mekanism:advanced_control_circuit'), press()]
  })
  infuse(event, 'storm_core', { item: 'kubejs:storm_board' }, ['kubejs:storm_mana_crystal'], 'kubejs:storm_core', 1, 10000)

  // --- Mekanismの発電機は5章から。中盤はOritech、終盤はMekanism ---
  const ELITE = 'mekanism:elite_control_circuit'
  event.replaceInput({ id: 'mekanismgenerators:generator/heat' }, 'minecraft:furnace', ELITE)
  mekShaped(event, 'mekanismgenerators:generator/wind', 'mekanismgenerators:wind_generator', [' O ', 'OAO', 'ECE'],
    { O: '#c:ingots/osmium', A: '#mekanism:alloys/infused', E: 'mekanism:energy_tablet', C: ELITE })
  event.replaceInput({ id: 'mekanismgenerators:generator/bio' }, '#c:circuits/basic', ELITE)
  event.replaceInput({ id: 'mekanismgenerators:generator/solar' }, 'mekanism:energy_tablet', ELITE)
  event.replaceInput({ id: 'mekanismgenerators:rotational_complex' }, '#c:circuits/advanced', ELITE)
  // ガス燃焼発電機は、Oritechの燃料発電機を鍛え直す
  event.remove({ id: 'mekanismgenerators:generator/gas_burning' })
  event.shaped('mekanismgenerators:gas_burning_generator', ['OAO', 'XSX', 'OFO'], {
    O: '#c:ingots/osmium', A: 'mekanism:electrolytic_core', X: 'mekanism:steel_casing',
    S: 'kubejs:storm_core', F: 'oritech:fuel_generator_block'
  }).id('kubejs:gas_burning_generator')
  // 核分裂炉は6章(silent_stone.js)。核融合炉はクリア後
  event.remove({ id: /^mekanismgenerators:reactor\/(frame|controller|port|logic_adapter)$/ })

  // 星の門: Createのメカニカルクラフターで組む
  event.recipes.create.mechanical_crafting('kubejs:star_gate', ['EDDE', 'SM S', 'S MS', 'EDDE'], {
    E: ELITE, D: 'draconicevolution:draconium_core', S: 'kubejs:storm_core', M: 'kubejs:storm_mana_crystal'
  }).id('kubejs:star_gate')

  // --- 装備 ---
  reforge(event, 'storm_battery', 'kubejs:rechargeable_battery', ['kubejs:storm_core', 'kubejs:storm_mana_crystal', ELITE],
    { count: 1, id: 'kubejs:storm_battery' }, 5000)
  let cloth = 'irons_spellbooks:magic_cloth'
  for (let part of ['helmet', 'chestplate', 'leggings', 'boots']) {
    event.remove({ id: 'irons_spellbooks:netherite_mage_' + part })
    reforge(event, 'netherite_mage_' + part, SCHOOLS.map(s => 'irons_spellbooks:' + s + '_' + part),
      ['minecraft:netherite_ingot', 'kubejs:storm_core', 'kubejs:storm_mana_crystal', cloth, cloth],
      { count: 1, id: 'irons_spellbooks:netherite_mage_' + part }, 10000)
  }
  // 特別な上着も、同じ強さなので5章にそろえる
  for (let pair of [['paladin', 'priest'], ['infernal_sorcerer', 'pyromancer']]) {
    event.remove({ id: 'irons_spellbooks:' + pair[0] + '_chestplate' })
    reforge(event, pair[0] + '_chestplate', 'irons_spellbooks:' + pair[1] + '_chestplate',
      ['irons_spellbooks:divine_soulshard', 'kubejs:storm_core', 'kubejs:storm_mana_crystal', cloth, cloth],
      { count: 1, id: 'irons_spellbooks:' + pair[0] + '_chestplate' }, 10000)
  }
  // ボスの金属は、最初の1個だけボスから。2個目からは嵐の核で増やす
  for (let metal of ['ignitium_ingot', 'cursium_ingot']) {
    infuse(event, metal, { item: 'cataclysm:' + metal }, ['kubejs:storm_core', 'minecraft:netherite_ingot'], 'cataclysm:' + metal, 2, 5000)
  }
})
