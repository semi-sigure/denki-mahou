// 共鳴核: 大きなボスが、1人につき1体1個だけ残す。鎮めて使うと、マナの上限がずっと上がる
const $CoreModifier = Java.loadClass('net.minecraft.world.entity.ai.attributes.AttributeModifier')
const $CoreOperation = Java.loadClass('net.minecraft.world.entity.ai.attributes.AttributeModifier$Operation')

// 調整はここ
const CORE_MANA = 15 // 1個で上がるマナの上限
const CORE_BOSSES = [
  'irons_spellbooks:dead_king',
  'cataclysm:amethyst_crab', 'cataclysm:the_harbinger', 'cataclysm:netherite_monstrosity', 'cataclysm:ignis', 'cataclysm:ender_guardian',
  'cataclysm:the_leviathan', 'cataclysm:ancient_remnant', 'cataclysm:maledictus', 'cataclysm:scylla',
  'mowziesmobs:ferrous_wroughtnaut', 'mowziesmobs:frostmaw', 'mowziesmobs:umvuthi', 'mowziesmobs:sculptor',
  'bosses_of_mass_destruction:lich', 'bosses_of_mass_destruction:obsidilith', 'bosses_of_mass_destruction:gauntlet', 'bosses_of_mass_destruction:void_blossom'
]
const CORES_TAKEN = 'kubejs_cores_taken' // どのボスからもらったか
const CORES_USED = 'kubejs_cores_used'   // 使った数

function applyCores(player) {
  let used = player.persistentData.getInt(CORES_USED)
  let mana = player.getAttribute('irons_spellbooks:max_mana')
  if (mana == null || used <= 0) return
  mana.addOrReplacePermanentModifier(new $CoreModifier('kubejs:resonance_cores', used * CORE_MANA, $CoreOperation.ADD_VALUE))
}

CORE_BOSSES.forEach(boss => EntityEvents.death(boss, event => {
  let player = event.source.actual
  if (player == null || !player.isPlayer()) return
  let taken = player.persistentData.getCompound(CORES_TAKEN)
  if (taken.getBoolean(boss)) return
  taken.putBoolean(boss, true)
  player.persistentData.put(CORES_TAKEN, taken)
  // 落とすと溶岩や奈落でなくなるので、直接渡す
  player.give(Item.of('kubejs:resonance_core').withCustomName(Text.translate('item.kubejs.resonance_core.of', Text.translate('entity.' + boss.replace(':', '.'))).aqua().italic(false)))
  player.tell(Text.translate('message.kubejs.core').aqua())
}))

ItemEvents.rightClicked('kubejs:tuned_core', event => {
  let player = event.player
  let used = player.persistentData.getInt(CORES_USED)
  if (used >= CORE_BOSSES.length) return
  player.persistentData.putInt(CORES_USED, used + 1)
  applyCores(player)
  event.item.shrink(1)
  player.server.runCommandSilent('execute as ' + player.username + ' at @s run playsound minecraft:block.beacon.power_select player @s ~ ~ ~ 1 0.7')
  player.level.spawnParticles('minecraft:end_rod', true, player.x, player.y + 1, player.z, 0.4, 0.8, 0.4, 40, 0.08)
  player.tell(Text.translate('message.kubejs.core_used', String(Math.round(player.getAttributeValue('irons_spellbooks:max_mana')))).aqua())
  event.cancel()
})

// 復活すると体の数値は元に戻るので、付け直す
PlayerEvents.respawned(event => applyCores(event.player))
PlayerEvents.loggedIn(event => applyCores(event.player))
