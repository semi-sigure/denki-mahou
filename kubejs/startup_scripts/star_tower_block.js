// 星の塔: 核の上にコイルを8段、いちばん上に先端を積む。動きは server_scripts/star_tower.js
const $TowerEnergy = Java.loadClass('net.neoforged.neoforge.energy.EnergyStorage')
const $TowerCaps = Java.loadClass('net.neoforged.neoforge.capabilities.Capabilities$EnergyStorage')
const $TowerRegister = Java.loadClass('net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent')
const $TowerRegistries = Java.loadClass('net.minecraft.core.registries.BuiltInRegistries')

// 100億FE。1つの入れ物には約21億までしか入らないので、受け口にためてから毎tick移す
global.STAR_TOWER_COST = 10000000000
global.starTowerInlet = new $TowerEnergy(2000000000, 2000000000, 0)

StartupEvents.registry('block', event => {
  let metal = (id, light) => event.create(id).soundType('metal').mapColor('color_purple').hardness(5).resistance(1200).lightLevel(light)
    .requiresTool(true).tagBlock('minecraft:mineable/pickaxe').tagBlock('minecraft:needs_iron_tool')
  metal('star_tower_core', 0.6)
  metal('star_coil', 0.3)
  metal('star_tower_tip', 1)
})

NativeEvents.onEvent($TowerRegister, event => {
  event.registerBlock($TowerCaps.BLOCK, (level, pos, state, entity, side) => global.starTowerInlet, $TowerRegistries.BLOCK.get('kubejs:star_tower_core'))
})
