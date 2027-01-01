// クリア後: エンディングでもらう「星の心臓」がないと作れない物
// 竜の装備と反応炉の心臓は data/draconicevolution/recipe/ で材料を1つ置きかえている
ServerEvents.recipes(event => {
  const HEART = 'kubejs:star_heart'
  infuse(event, 'star_heart', { item: HEART }, ['kubejs:storm_core', 'kubejs:storm_core', 'minecraft:netherite_ingot'], HEART, 2, 10000)

  for (let part of ['helmet', 'chest', 'leggings', 'boots']) event.replaceInput({ id: 'advanced_ae:quantum_' + part }, 'ae2:wireless_access_point', HEART)

  event.remove({ id: 'draconicevolution:modules/module_core' })
  event.shaped('8x draconicevolution:module_core', ['IRI', 'GDG', 'IRI'], {
    I: '#c:ingots/iron', R: '#c:dusts/redstone', G: '#c:ingots/gold', D: HEART
  }).id('kubejs:module_core')

  event.replaceInput({ id: 'mekanismgenerators:reactor/controller' }, '#c:glass_panes', HEART)

  event.remove({ output: 'oritech:reactor_controller' })
  event.shaped('oritech:reactor_controller', [' H ', 'RCR'], { H: HEART, R: 'oritech:processing_unit', C: 'oritech:reactor_wall' }).id('kubejs:reactor_controller')
  event.remove({ output: 'oritech:accelerator_controller' })
  event.shaped('oritech:accelerator_controller', ['FFF', 'FHF', 'SBS'], {
    F: 'oritech:duratium_ingot', H: HEART, S: 'oritech:flux_gate', B: 'oritech:accelerator_motor'
  }).id('kubejs:accelerator_controller')
  event.remove({ output: 'oritech:low_yield_nuke' })
  event.shaped('oritech:low_yield_nuke', ['EAE', 'AHA', 'EAE'], { E: 'oritech:uranium_pellet', A: 'oritech:dubios_container', H: HEART }).id('kubejs:low_yield_nuke')
  event.remove({ output: 'oritech:nuke' })
  event.shaped('oritech:nuke', ['EAE', 'AHA', 'EAE'], { E: 'oritech:plutonium_pellet', A: 'oritech:heisenberg_compensator', H: HEART }).id('kubejs:nuke')
})
