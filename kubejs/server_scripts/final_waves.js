// 星を呼ぶ道: 止めに来た国の魔術師の3つの波と、タイロスの残響
const WAVES = {
  hitCap: 10,
  health: 1.5,   // 魔術師の体力の倍率
  list: [
    ['pyromancer', 'cryomancer', 'archevoker', 'apothecarist'],
    ['pyromancer', 'pyromancer', 'cryomancer', 'cryomancer', 'priest', 'archevoker'],
    ['archevoker', 'pyromancer', 'cryomancer', 'apothecarist', 'archevoker', 'pyromancer', 'cryomancer', 'priest'],
    ['fire_boss']
  ]
}
let waves = null

function startWaves(player) {
  let server = player.server
  endFight(server)
  finalBusy = true
  waves = { step: -1, rest: 120, age: 0, away: 0 }
  // 王は塔のそばに立って見ている
  let level = server.overworld(), top = towerTop(server), a = Math.atan2(player.z - top.z, player.x - top.x) + 0.7
  let at = { x: top.x + Math.cos(a) * 3, z: top.z + Math.sin(a) * 3 }
  at.y = surfaceY(level, at.x, at.z)
  summonCaller(level, at, { x: Math.cos(a), z: Math.sin(a) }, 1.1)
  kingSays(server, '「来てくれたか。星が落ちるまで、塔を守れ」')
  kingSays(server, '「国が、止めに来る。300年前と、同じように」')
}

function sendWave(server) {
  let level = server.overworld(), top = towerTop(server), list = WAVES.list[waves.step]
  list.forEach((name, i) => {
    let a = i * 2 * Math.PI / list.length + waves.step * 0.5, r = 15
    let x = top.x + Math.cos(a) * r, z = top.z + Math.sin(a) * r, y = surfaceY(level, x, z)
    let where = x.toFixed(1) + ' ' + y + ' ' + z.toFixed(1)
    // 国の魔術師は転送で来る。summonにデータを付けると装備が付かないので、後から印を付ける
    movieCommand(level, 'summon irons_spellbooks:' + name + ' ' + where)
    movieCommand(level, 'execute positioned ' + where + ' run tag @e[type=irons_spellbooks:' + name + ',distance=..2] add denki_wave')
    level.spawnParticles('minecraft:reverse_portal', true, x, y + 1, z, 0.4, 0.9, 0.4, 80, 0.1)
    movieCommand(level, 'playsound minecraft:entity.enderman.teleport hostile @a ' + where + ' 1.5 0.8')
  })
  if (waves.step < 3) waveMobs(level).forEach(mob => {
    let health = mob.getAttribute('minecraft:generic.max_health')
    health.setBaseValue(health.getBaseValue() * WAVES.health)
    mob.setHealth(mob.getMaxHealth())
    mob.setPersistenceRequired()
  })
  server.getPlayers().forEach(p => p.tell(Text.translate(waves.step < 3 ? 'message.kubejs.wave' : 'message.kubejs.wave_last', String(waves.step + 1)).gold()))
}
function waveMobs(level) {
  let found = []
  level.getAllEntities().forEach(e => { if (e.tags.contains('denki_wave') && e.isAlive()) found.push(e) })
  return found
}

ServerEvents.tick(event => {
  if (waves == null) return
  let server = event.server, level = server.overworld(), top = towerTop(server)
  waves.age++
  let near = []
  server.getPlayers().forEach(p => { if (p.isAlive() && p.level.isOverworld() && p.distanceToSqr(top.x, top.base, top.z) < 6400) near.push(p) })
  if (near.length == 0) {
    if (++waves.away > 200) {
      endFight(server)
      clearProps(level)
      finalBusy = false
      server.getPlayers().forEach(p => p.tell(Text.translate('message.kubejs.wave_left').gray().italic()))
    }
    return
  }
  waves.away = 0
  if (waves.rest > 0) {
    if (--waves.rest > 0) return
    waves.step++
    if (waves.step < WAVES.list.length) return sendWave(server)
    // すべて退けた
    endFight(server)
    clearProps(level)
    finalBusy = true
    return playStarFall(near[0])
  }
  if (waves.age % 20 != 0) return
  let left = waveMobs(level)
  if (left.length == 0) { waves.rest = 100; return }
  left.forEach(mob => {
    if (mob.getTarget() == null || !mob.getTarget().isPlayer()) mob.setTarget(near[0])
    if (mob.distanceToSqr(top.x, mob.y, top.z) > 2500) { let y = surfaceY(level, top.x + 10, top.z); mob.teleportTo(top.x + 10, y, top.z) }
  })
  near.forEach(p => p.setStatusMessage(Text.translate('message.kubejs.wave_count', String(left.length)).gold()))
})

EntityEvents.beforeHurt(event => {
  let attacker = event.source.actual
  if (attacker == null || !attacker.tags.contains('denki_wave')) return
  if (event.entity.tags.contains('denki_wave')) event.damage = 0 // 同士討ちはしない
  else if (event.damage > WAVES.hitCap) event.damage = WAVES.hitCap
})
