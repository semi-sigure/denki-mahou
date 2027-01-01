// 無響の剣: 当てた相手の魔法を止める。右クリックで、まわりの星鳴りをまとめて消す(マナ100)
const SILENT = {
  hit: 60,        // 当てたときに黙らせる長さ(tick)
  burst: 100,     // 右クリックで黙らせる長さ
  radius: 8,
  mana: 100,
  cooldown: 200
}
const $SilentMob = Java.loadClass('net.minecraft.world.entity.LivingEntity')
const $SilentCaster = Java.loadClass('io.redspace.ironsspellbooks.entity.mobs.abstract_spell_casting_mob.AbstractSpellCastingMob')
const $SilentShot = Java.loadClass('net.minecraft.world.entity.projectile.Projectile')
let silenced = []

function silence(entity, ticks) {
  // 星呼びの王はこの剣でもふつうは黙らない。「王の声」だけを止められる
  if (entity.tags.contains(KING_TAG)) return breakKingVoice(entity)
  entity.persistentData.putLong('kubejs_silent_until', entity.level.getTime() + ticks)
  if (!silenced.some(e => e.uuid.equals(entity.uuid))) silenced.push(entity)
  stopCasting(entity)
  entity.level.spawnParticles('minecraft:sculk_soul', true, entity.x, entity.y + 1.4, entity.z, 0.3, 0.4, 0.3, 8, 0.02)
}
function isSilent(entity) { return entity.persistentData.getLong('kubejs_silent_until') > entity.level.getTime() }
function stopCasting(entity) { if (entity instanceof $SilentCaster && entity.isCasting()) entity.cancelCast() }

// 黙っている間は、唱え始めてもすぐに止める
ServerEvents.tick(event => {
  if (silenced.length == 0) return
  silenced = silenced.filter(entity => {
    if (!entity.isAlive() || !isSilent(entity)) return false
    stopCasting(entity)
    return true
  })
})

EntityEvents.beforeHurt(event => {
  let player = event.source.actual
  if (player == null || !player.isPlayer() || event.source.immediate != player) return
  if (player.mainHandItem.id != 'kubejs:silent_sword' || event.damage < 2) return
  silence(event.entity, SILENT.hit)
})

ItemEvents.rightClicked('kubejs:silent_sword', event => {
  let player = event.player, level = event.level
  if (event.hand != 'MAIN_HAND' || player.cooldowns.isOnCooldown(event.item.item)) return
  if (!player.isCreative()) {
    if (player.magicData.getMana() < SILENT.mana || spendable(player) < SILENT.mana) {
      player.setStatusMessage(Text.translate('message.kubejs.silent_no_mana', String(SILENT.mana)).red())
      return
    }
    // マナの減りは battery_mana.js が電池から引く
    player.magicData.setMana(player.magicData.getMana() - SILENT.mana)
  }
  player.cooldowns.addCooldown(event.item.item, SILENT.cooldown)
  let area = player.getBoundingBox().inflate(SILENT.radius)
  level.getEntitiesOfClass($SilentMob, area).forEach(entity => { if (!entity.isPlayer()) silence(entity, SILENT.burst) })
  level.getEntitiesOfClass($SilentShot, area).forEach(shot => { if (shot.getOwner() == null || !shot.getOwner().isPlayer()) shot.discard() })
  for (let i = 0; i < 32; i++) {
    let a = i * Math.PI / 16
    level.spawnParticles('minecraft:sculk_soul', true, player.x + Math.cos(a) * 4, player.y + 0.4, player.z + Math.sin(a) * 4, 0, Math.cos(a), 0, Math.sin(a), 0.25)
  }
  level.spawnParticles('minecraft:sonic_boom', true, player.x, player.y + 1, player.z, 0, 0, 0, 1, 0)
  player.server.runCommandSilent('execute at ' + player.username + ' run playsound minecraft:block.sculk_shrieker.shriek player @a ~ ~ ~ 0.8 0.5')
  player.swing(event.hand, true)
})
