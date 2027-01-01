// 星の門: 電気(FE)をためて、エンドの竜の島へ飛ぶ。動きは server_scripts/star_gate.js
const $GateEnergy = Java.loadClass('net.neoforged.neoforge.energy.EnergyStorage')
const $GateCaps = Java.loadClass('net.neoforged.neoforge.capabilities.Capabilities$EnergyStorage')
const $GateRegister = Java.loadClass('net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent')
const $GateRegistries = Java.loadClass('net.minecraft.core.registries.BuiltInRegistries')

// 1回開くのに使う電気
global.STAR_GATE_COST = 1000000000
// 門はどこに置いても同じ電気を分け合う。外へは取り出せない(3つ目の0)
global.starGateEnergy = new $GateEnergy(global.STAR_GATE_COST, global.STAR_GATE_COST, 0)

StartupEvents.registry('block', event => {
  event.create('star_gate').soundType('metal').mapColor('color_purple').hardness(5).resistance(1200).lightLevel(0.7)
    .requiresTool(true).tagBlock('minecraft:mineable/pickaxe').tagBlock('minecraft:needs_iron_tool')
  // 島の側の門。壊せず、手にも入らない
  event.create('star_gate_return').soundType('metal').mapColor('color_purple').unbreakable().resistance(3600000).lightLevel(1).noDrops()
})

NativeEvents.onEvent($GateRegister, event => {
  event.registerBlock($GateCaps.BLOCK, (level, pos, state, entity, side) => global.starGateEnergy, $GateRegistries.BLOCK.get('kubejs:star_gate'))
})
