// 充電式の電池: 電気(FE)をためて、マナとして使う。空になっても消えない
const $EnergyCaps = Java.loadClass('net.neoforged.neoforge.capabilities.Capabilities$EnergyStorage')
const $RegisterCaps = Java.loadClass('net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent')
const $ComponentEnergy = Java.loadClass('net.neoforged.neoforge.energy.ComponentEnergyStorage')
const $ComponentType = Java.loadClass('net.minecraft.core.component.DataComponentType')
const $Codec = Java.loadClass('com.mojang.serialization.Codec')
const $ByteCodecs = Java.loadClass('net.minecraft.network.codec.ByteBufCodecs')
const $AllRegistries = Java.loadClass('net.minecraft.core.registries.BuiltInRegistries')
const $TooltipEvent = Java.loadClass('net.neoforged.neoforge.event.entity.player.ItemTooltipEvent')

// 調整はここ: mana=ためられるマナ、input=1tickに受け取れるFE(1000で、満タンまで20秒)
const FE_PER_MANA = 1000
// 残量の棒の色。数字のまま渡すとゲームが落ちるので、色に変換しておく
const $SimpleColor = Java.loadClass('dev.latvian.mods.kubejs.color.SimpleColor')
const BAR_COLOR = new $SimpleColor(0x4FD8FF)
const RECHARGEABLE = {
  'kubejs:rechargeable_battery': { mana: 400, input: 1000 },
  'kubejs:storm_battery': { mana: 2000, input: 10000 }
}

StartupEvents.registry('data_component_type', event => {
  event.createCustom('energy', () => $ComponentType.builder().persistent($Codec.INT).networkSynchronized($ByteCodecs.VAR_INT).build())
})

// 残量の読み書き。外の機械へは電気を戻せない(output=0)。魔法で使うときだけ取り出せる
function energyOf(stack, output) {
  let spec = RECHARGEABLE[String(stack.id)]
  if (!spec) return null
  let type = $AllRegistries.DATA_COMPONENT_TYPE.get('kubejs:energy')
  return new $ComponentEnergy(stack, type, spec.mana * FE_PER_MANA, spec.input, output)
}
function manaLeft(stack) {
  let energy = energyOf(stack, 0)
  return energy == null ? 0 : Math.floor(energy.getEnergyStored() / FE_PER_MANA)
}
// 電池とマナ(battery_mana.js)から使う
global.rechargeMana = manaLeft
global.rechargeDrain = (stack, mana) => energyOf(stack, 100000000).extractEnergy(mana * FE_PER_MANA, false)

StartupEvents.registry('item', event => {
  Object.keys(RECHARGEABLE).forEach(id => {
    event.create(id).unstackable()
      .barWidth(stack => Math.round(13 * manaLeft(stack) / RECHARGEABLE[id].mana))
      .barColor(stack => BAR_COLOR)
  })
})

NativeEvents.onEvent($RegisterCaps, event => {
  Object.keys(RECHARGEABLE).forEach(id => {
    event.registerItem($EnergyCaps.ITEM, (stack, context) => energyOf(stack, 0), $AllRegistries.ITEM.get(id))
  })
})

NativeEvents.onEvent($TooltipEvent, event => {
  let spec = RECHARGEABLE[String(event.getItemStack().id)]
  if (!spec) return
  event.getToolTip().add(Text.translate('tooltip.kubejs.rechargeable', String(manaLeft(event.getItemStack())), String(spec.mana)).aqua())
  event.getToolTip().add(Text.translate('tooltip.kubejs.rechargeable.how').gray())
})
