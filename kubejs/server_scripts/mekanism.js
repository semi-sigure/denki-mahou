// MekanismとDraconic Evolutionの章ごとの区切りと、生体回路の作り方
// Mekanism: 3章は基本の装置、4章は発展、5章は精鋭以上とデジタルマイナー。入口になる回路と部品だけを押さえる
const DRAGON_LATER = /^draconicevolution:(modules\/.*|tools\/(wyvern|draconic|chaotic)_.*|machines\/reactor_.*)$/ // クリア後に回す

// Mekanism独自の形式(mek_data)には replaceInput が効かないので、作り直す
// 材料にしたタンクや電池の中身が、できた物に引き継がれるのは元のまま
function mekShaped(event, id, output, pattern, key) {
  let keys = {}
  for (let k in key) keys[k] = key[k][0] == '#' ? { tag: key[k].substring(1) } : { item: key[k] }
  event.remove({ id: id })
  event.custom({ type: 'mekanism:mek_data', category: 'misc', key: keys, pattern: pattern, result: { count: 1, id: output } })
    .id('kubejs:' + output.split(':')[1])
}

ServerEvents.recipes(event => {
  // --- 3章: 冶金吹込機がすべての入口 ---
  event.replaceInput({ id: 'mekanism:metallurgic_infuser' }, '#c:ingots/osmium', 'kubejs:star_iron_plate')
  // ネザライトはOritechのフラグメントフォージで作る(4章)。古代の残骸を直接砕く近道は外す
  event.remove({ id: 'mekanism:processing/netherite/ancient_debris_to_scrap' })
  event.remove({ id: 'mekanism:processing/netherite/ancient_debris_to_dirty_scrap' })

  // --- 4章: 発展制御回路。生体回路1個で4個できる ---
  event.remove({ output: 'mekanism:advanced_control_circuit' })
  event.shaped('4x mekanism:advanced_control_circuit', ['ACA', 'CKC', 'ACA'], {
    A: 'mekanism:alloy_infused', C: 'mekanism:basic_control_circuit', K: 'kubejs:bio_circuit'
  }).id('kubejs:advanced_control_circuit')
  mekShaped(event, 'mekanism:electric_bow', 'mekanism:electric_bow', ['#A ', '#BE', '#A '],
    { '#': '#c:strings', A: '#mekanism:alloys/infused', B: 'kubejs:bio_circuit', E: 'mekanism:energy_tablet' })
  mekShaped(event, 'mekanism:jetpack', 'mekanism:jetpack', ['SCS', 'ITI', ' I '],
    { S: '#c:ingots/steel', C: 'kubejs:bio_circuit', I: '#c:ingots/tin', T: 'mekanism:basic_chemical_tank' })

  // --- 5章: 精鋭制御回路。嵐の核1個で4個できる ---
  event.remove({ output: 'mekanism:elite_control_circuit' })
  event.shaped('4x mekanism:elite_control_circuit', ['ACA', 'CKC', 'ACA'], {
    A: 'mekanism:alloy_reinforced', C: 'mekanism:advanced_control_circuit', K: 'kubejs:storm_core'
  }).id('kubejs:elite_control_circuit')
  // 回路を使わない強い物。デジタルマイナーとテレポーターはテレポーテーションコアで止まる
  event.replaceInput({ id: 'mekanism:teleportation_core' }, '#c:gems/diamond', 'kubejs:storm_core')
  mekShaped(event, 'mekanism:laser', 'mekanism:laser', ['AE ', 'AX#', 'AE '],
    { A: '#mekanism:alloys/reinforced', E: 'mekanism:energy_tablet', X: 'mekanism:steel_casing', '#': 'kubejs:storm_core' })
  mekShaped(event, 'mekanism:laser_amplifier', 'mekanism:laser_amplifier', ['SSS', 'SE#', 'SSS'],
    { S: '#c:ingots/steel', E: 'mekanism:basic_energy_cube', '#': 'kubejs:storm_core' })
  mekShaped(event, 'mekanism:atomic_disassembler', 'mekanism:atomic_disassembler', ['AEA', 'ASA', ' I '],
    { A: '#mekanism:alloys/atomic', E: 'mekanism:energy_tablet', S: 'kubejs:storm_core', I: '#c:ingots/refined_obsidian' })

  // --- Draconic Evolution: ドラコニウムコアがほぼすべての入口。5章の嵐の核1個で4個できる ---
  event.remove({ id: DRAGON_LATER })
  event.remove({ output: 'draconicevolution:draconium_core' })
  event.shaped('4x draconicevolution:draconium_core', ['ABA', 'BKB', 'ABA'], {
    A: '#c:ingots/draconium', B: '#c:ingots/gold', K: 'kubejs:storm_core'
  }).id('kubejs:draconium_core')
  event.replaceInput({ id: 'draconicevolution:tools/dislocator' }, 'minecraft:ender_eye', 'kubejs:storm_core')

  // --- 生体回路: 冶金吹込機 → Createのライン → エンチャント装置 ---
  event.custom({
    type: 'mekanism:metallurgic_infusing',
    item_input: { count: 1, item: 'kubejs:resonant_nerve' },
    chemical_input: { amount: 40, tag: 'mekanism:redstone' },
    output: { count: 1, id: 'kubejs:nerve_alloy' },
    per_tick_usage: false
  }).id('kubejs:nerve_alloy')
  assembly(event, {
    id: 'kubejs:bio_board',
    from: 'kubejs:star_iron_plate', via: 'kubejs:incomplete_bio_board', to: 'kubejs:bio_board',
    loops: 3, steps: [deploy('kubejs:nerve_alloy'), deploy('mekanism:basic_control_circuit'), press()]
  })
  infuse(event, 'bio_circuit', { item: 'kubejs:bio_board' }, ['kubejs:life_mana_crystal'], 'kubejs:bio_circuit', 2, 5000)
})
