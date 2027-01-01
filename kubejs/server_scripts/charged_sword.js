// 帯電剣と共鳴剣: 電池を持っていれば、1発ごとに電気を使って威力が上がり、相手を少し痺れさせる
const SHOCK_SWORDS = ['kubejs:charged_sword', 'kubejs:resonant_sword']
const SHOCK_DAMAGE = 3
const SHOCK_COST = 2

EntityEvents.beforeHurt(event => {
  let player = event.source.actual
  if (player == null || !player.isPlayer() || event.source.immediate != player) return
  if (!SHOCK_SWORDS.includes(String(player.mainHandItem.id))) return
  // 振り切っていない弱い一撃や、なぎ払いの巻き添えには乗らない
  if (event.damage < 2) return
  let now = player.level.getTime()
  if (player.persistentData.getLong('kubejs_shock') == now) return
  if (totalCharge(player) < SHOCK_COST) return
  player.persistentData.putLong('kubejs_shock', now)
  drainBatteries(player, SHOCK_COST)
  event.damage = event.damage + SHOCK_DAMAGE
  let target = event.entity
  target.potionEffects.add('minecraft:slowness', 20, 1)
  target.level.spawnParticles('minecraft:electric_spark', true, target.x, target.y + 1, target.z, 0.3, 0.5, 0.3, 15, 0.2)
})
