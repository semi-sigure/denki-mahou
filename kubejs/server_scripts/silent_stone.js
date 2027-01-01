// 6章: 核分裂炉 → 反物質 → 無響の剣 → 星の塔
// 反物質に要るポロニウムの量と、炉が爆発しない設定は config/Mekanism/{general,generators}.toml
ServerEvents.recipes(event => {
  // 炉のポートには、星鳴りを通さない竜の鱗が要る。ほかの部品は元のまま
  event.remove({ id: 'mekanismgenerators:fission_reactor/port' })
  event.shaped('2x mekanismgenerators:fission_reactor_port', [' F ', 'FSF', ' F '], {
    F: 'mekanismgenerators:fission_reactor_casing', S: 'kubejs:dragon_scale'
  }).id('kubejs:fission_reactor_port')
  // なくしたときのために、1枚を2枚に増やせる
  infuse(event, 'dragon_scale', { item: 'kubejs:dragon_scale' }, ['kubejs:storm_core', 'mekanism:hdpe_sheet'], 'kubejs:dragon_scale', 2, 5000)
  // SPS筐体は最低60個要る。元は1回に1個で、廃棄物が何百万mBも要る
  event.remove({ id: 'mekanism:sps_casing' })
  event.shaped('32x mekanism:sps_casing', ['PAP', 'A#A', 'PAP'], {
    P: 'mekanism:hdpe_sheet', A: '#c:pellets/polonium', '#': '#c:pellets/plutonium'
  }).id('kubejs:sps_casing')

  reforge(event, 'silent_sword', 'irons_spellbooks:amethyst_rapier', ['mekanism:pellet_antimatter', 'kubejs:storm_core', 'kubejs:storm_mana_crystal'],
    { count: 1, id: 'kubejs:silent_sword' }, 10000)

  // 星の塔
  const ULTIMATE = 'mekanism:ultimate_control_circuit'
  event.recipes.create.mechanical_crafting('kubejs:star_tower_core', ['UDDU', 'SB S', 'S BS', 'UDDU'], {
    U: ULTIMATE, D: 'draconicevolution:draconium_block', S: 'kubejs:storm_core', B: 'kubejs:bio_circuit'
  }).id('kubejs:star_tower_core')
  event.shaped('4x kubejs:star_coil', ['CPC', 'CSC', 'CPC'], { C: 'minecraft:copper_block', P: 'kubejs:star_iron_plate', S: 'kubejs:storm_core' }).id('kubejs:star_coil')
  infuse(event, 'star_tower_tip', { item: 'minecraft:lightning_rod' }, ['kubejs:dragon_scale', 'kubejs:dragon_scale', 'kubejs:storm_mana_crystal', 'kubejs:storm_mana_crystal'], 'kubejs:star_tower_tip', 1, 10000)
})
