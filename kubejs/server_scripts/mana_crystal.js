// マナの結晶・放電共鳴器・チャンバーで作るもの
// 工業で部品を作り、チャンバーで魔法を込める。ソースは電気からしか作れない(100FE = 1ソース。config/enigmaticunity-server.toml)
const GEM = 'ars_nouveau:source_gem' // ランク1「マナの結晶」

// Ars Nouveauで使うのは、チャンバーとソースの設備と飾りだけ。呪文・魔法生物・電気以外でソースを作る装置は作れない
const ARS_KEEP = /^ars_nouveau:(?!(arcane_core|arcane_pedestal|arcane_platform|platform_to_pedestal|enchanting_apparatus|source_gem_block(_2)?|(smooth_|gilded_|smooth_gilded_)?sourcestone.*|archwood_.*|.*_archwood_wood|relay(_splitter|_collector|_deposit)?|dominion_wand)$).*$/

// 注入チェンバー: 真ん中の1個にソースを注ぐ。そばにソースがなければ、1秒に10ずつゆっくりたまる
function imbue(event, id, input, output, source) {
  event.custom({
    type: 'ars_nouveau:imbuement',
    input: input, output: { count: 1, id: output }, pedestalItems: [], source: source
  }).id('kubejs:imbuement/' + id)
}

// エンチャント装置: 台座の材料を真ん中に込める
function infuse(event, id, center, around, output, count, source) {
  event.custom({
    type: 'ars_nouveau:enchanting_apparatus',
    keepNbtOfReagent: false,
    reagent: center, pedestalItems: around.map(i => ({ item: i })),
    result: { count: count, id: output }, sourceCost: source
  }).id('kubejs:apparatus/' + id)
}

ServerEvents.recipes(event => {
  event.remove({ id: ARS_KEEP })
  event.remove({ mod: 'enigmaticunity' })

  // --- 設備。1章で作れるように、特別な木材を使わない ---
  event.shaped('ars_nouveau:imbuement_chamber', ['PCP', 'P P', 'PCP'], {
    P: '#minecraft:planks', C: 'create:copper_sheet'
  }).id('kubejs:imbuement_chamber')
  event.shaped('ars_nouveau:source_jar', ['SSS', 'G G', 'SSS'], {
    S: '#minecraft:wooden_slabs', G: '#c:glass_blocks'
  }).id('kubejs:source_jar')

  // --- 1章: 新品の電池を結晶に押し込む → チャンバーで待つ ---
  event.custom({
    type: 'create:compacting',
    ingredients: [
      [{ item: 'minecraft:amethyst_shard' }, { tag: 'c:gems/lapis' }],
      { type: 'neoforge:components', items: 'kubejs:crude_battery', strict: false, components: { 'minecraft:damage': 0 } }
    ],
    results: [{ id: 'kubejs:charged_crystal' }]
  }).id('kubejs:charged_crystal')
  imbue(event, 'mana_crystal', { item: 'kubejs:charged_crystal' }, GEM, 1000)

  // 最初の魔導書
  event.shapeless('kubejs:blank_grimoire', ['irons_spellbooks:copper_spell_book', 'irons_spellbooks:lightning_rune', GEM]).id('kubejs:blank_grimoire')
  imbue(event, 'battery_grimoire', { item: 'kubejs:blank_grimoire' }, 'kubejs:battery_grimoire', 500)

  // --- 2章: 放電共鳴器 ---
  // 放電極: 避雷針を、プレス→のこぎり→水で急冷、を3周
  assembly(event, {
    id: 'kubejs:discharge_electrode',
    from: 'minecraft:lightning_rod', via: 'kubejs:incomplete_discharge_electrode', to: 'kubejs:discharge_electrode',
    loops: 3, steps: [press(), cut(), fill('minecraft:water', 250)]
  })
  // 眠れる共鳴芯: 鳴り続ける結晶を、チャンバーで静かに眠らせる
  imbue(event, 'sleeping_core', { item: 'kubejs:resonant_plate' }, 'kubejs:sleeping_core', 2000)
  // 星鳴りの殻: 300年締め固められた深層の石で、響きを閉じ込める
  event.custom({
    type: 'create:compacting',
    ingredients: [
      { item: 'minecraft:cobbled_deepslate' }, { item: 'minecraft:cobbled_deepslate' },
      { item: 'minecraft:cobbled_deepslate' }, { item: 'minecraft:cobbled_deepslate' },
      { tag: 'c:ingots/zinc' }, { tag: 'c:ingots/zinc' }
    ],
    results: [{ id: 'kubejs:resonance_shell' }]
  }).id('kubejs:resonance_shell')
  event.shaped('enigmaticunity:dim_source_producer', ['ERE', 'SCS', 'TMT'], {
    E: 'kubejs:discharge_electrode',
    R: 'irons_spellbooks:lightning_rune',
    S: 'kubejs:resonance_shell',
    C: 'kubejs:sleeping_core',
    T: 'create:electron_tube',
    M: 'oritech:magnetic_coil'
  }).id('kubejs:discharge_resonator')
  infuse(event, 'discharge_resonator_2', { item: 'enigmaticunity:dim_source_producer' }, ['kubejs:bio_circuit', 'kubejs:life_mana_crystal'], 'enigmaticunity:bright_source_producer', 1, 0)
  infuse(event, 'discharge_resonator_3', { item: 'enigmaticunity:bright_source_producer' }, ['kubejs:storm_core', 'kubejs:storm_mana_crystal'], 'enigmaticunity:iridescent_source_producer', 1, 0)

  // --- ランク2〜5の結晶。1つ下のランクを2個使う ---
  infuse(event, 'resonant_mana_crystal', { item: GEM }, [GEM, 'kubejs:resonant_crystal', 'kubejs:resonant_crystal'], 'kubejs:resonant_mana_crystal', 1, 2000)
  infuse(event, 'star_mana_crystal', { item: 'kubejs:resonant_mana_crystal' }, ['kubejs:resonant_mana_crystal', 'kubejs:star_iron_plate'], 'kubejs:star_mana_crystal', 1, 5000)
  infuse(event, 'life_mana_crystal', { item: 'kubejs:star_mana_crystal' }, ['kubejs:star_mana_crystal', 'kubejs:resonant_nerve', 'kubejs:resonant_nerve', 'kubejs:charged_organ'], 'kubejs:life_mana_crystal', 1, 10000)
  infuse(event, 'storm_mana_crystal', { item: 'kubejs:life_mana_crystal' }, ['kubejs:life_mana_crystal', 'kubejs:storm_droplet', 'kubejs:storm_droplet'], 'kubejs:storm_mana_crystal', 1, 10000)

  // --- LaserIO: 部品の芯に共鳴のマナ結晶が要る(2章)。速くする部品と、別世界へ届く接続器は4章 ---
  event.replaceInput({ id: 'laserio:logic_chip_raw' }, 'minecraft:quartz_block', 'kubejs:resonant_mana_crystal')
  for (let id of ['overclocker_card', 'overclocker_node']) event.replaceInput({ id: 'laserio:' + id }, 'laserio:logic_chip', 'kubejs:bio_circuit')
  event.replaceInput({ id: 'laserio:laser_connector_advanced' }, '#c:gems/diamond', 'kubejs:bio_circuit')

  // 共鳴核を星鳴りの殻に入れて鎮める
  infuse(event, 'tuned_core', { item: 'kubejs:resonance_core' }, ['kubejs:resonance_shell', 'kubejs:resonant_mana_crystal'], 'kubejs:tuned_core', 1, 3000)

  // --- 2章の魔法の品 ---
  infuse(event, 'storm_grimoire', { item: 'kubejs:battery_grimoire' }, ['kubejs:storm_rune', 'kubejs:resonant_mana_crystal'], 'kubejs:storm_grimoire', 1, 2000)

  event.remove({ id: 'irons_spellbooks:magic_cloth' })
  let essence = 'irons_spellbooks:arcane_essence'
  infuse(event, 'magic_cloth', { tag: 'minecraft:wool' }, ['kubejs:resonant_mana_crystal', essence, essence, essence, essence], 'irons_spellbooks:magic_cloth', 4, 1000)
  for (let part of ['helmet', 'chestplate', 'leggings', 'boots']) {
    event.remove({ id: 'irons_spellbooks:wandering_magician_' + part })
    infuse(event, 'wandering_magician_' + part, { item: 'minecraft:leather_' + part }, ['kubejs:resonant_mana_crystal', essence, essence], 'irons_spellbooks:wandering_magician_' + part, 1, 1000)
  }
})
