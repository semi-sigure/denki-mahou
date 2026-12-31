// 4章: 体の改造。Oritechの改造画面に、マナの上限が上がる改造を3つ足す
// 共鳴した敵から取れる神経→骨→器官の順に、自分の体を作り替える
const AUGMENT_MANA = 50 // 1段階で上がるマナの上限
const MANA_AUGMENTS = ['mana_1', 'mana_2', 'mana_3']

ServerEvents.recipes(event => {
  let need = (id, count) => ({ count: count, ingredient: { item: id } })
  let augment = (name, station, before, x, y, energy, seconds, research, apply) => event.custom({
    type: 'oritech:augment_data',
    requiredStation: 'oritech:' + station + '_augment_station',
    requirements: before.map(b => 'kubejs:augment/' + b),
    researchCost: research, applyCost: apply,
    effect: { entityAttributeId: 'irons_spellbooks:max_mana', amount: AUGMENT_MANA, attributeOperationType: 0 },
    rfCost: energy, time: seconds * 20, toggleable: false, uiX: x, uiY: y
  }).id('kubejs:augment/' + name)

  augment('mana_1', 'simple', [], 5, 50, 5000000, 30,
    [need('kubejs:resonant_nerve', 8), need('kubejs:bio_circuit', 1), need('kubejs:star_mana_crystal', 1)],
    [need('kubejs:resonant_nerve', 4)])
  augment('mana_2', 'advanced', ['mana_1'], 55, 70, 15000000, 60,
    [need('kubejs:resonant_bone', 16), need('kubejs:bio_circuit', 2), need('kubejs:life_mana_crystal', 1)],
    [need('kubejs:resonant_bone', 8)])
  augment('mana_3', 'arcane', ['mana_2'], 80, 30, 40000000, 120,
    [need('kubejs:charged_organ', 8), need('kubejs:bio_circuit', 3), need('kubejs:life_mana_crystal', 2)],
    [need('kubejs:charged_organ', 2)])

  // The Harbingerの起動核
  infuse(event, 'awakening_core', { item: 'minecraft:nether_star' },
    ['kubejs:bio_circuit', 'mekanism:advanced_control_circuit', 'mekanism:advanced_control_circuit', 'kubejs:star_mana_crystal'], 'kubejs:awakening_core', 1, 5000)
})

// 改造が済んだら、クエストを進める
PlayerEvents.tick(event => {
  let player = event.player
  if (player.level.isClientSide() || player.tickCount % 40 != 0) return
  let mana = player.getAttribute('irons_spellbooks:max_mana')
  if (mana == null) return
  MANA_AUGMENTS.forEach(name => {
    let key = 'kubejs_' + name
    if (player.persistentData.getBoolean(key) || mana.getModifier('kubejs:augment/' + name) == null) return
    player.persistentData.putBoolean(key, true)
    player.server.runCommandSilent('advancement grant ' + player.username + ' only kubejs:' + name)
    player.tell(Text.translate('message.kubejs.' + name, String(Math.round(player.getAttributeValue('irons_spellbooks:max_mana')))).aqua())
  })
})
