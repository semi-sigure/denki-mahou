// 星呼びの王との戦い
const KING_TAG = 'denki_boss'
const KING = {
  health: 1000,      // 体力の上限は、ゲームの決まりで1024まで
  hitCap: 12,        // 王の一撃の上限(ハート半分=1)
  leash: 40,         // 塔からこれ以上離れたら引き戻す
  voiceFirst: 300, voiceEvery: [600, 420], // 王の声の間隔(前半, 後半)
  voiceLength: 100,  // 声を上げ終わるまで。この間に無響の剣を当てると止まる
  sealed: 200,       // 止められなかったとき、マナが0になる長さ
  stun: 80, stunDamage: 1.5,
  // 4つの系統: 雷・氷・炎・エンダー
  first: { wait: [45, 75], quality: [0.1, 0.35], attack: ['lightning_lance', 'chain_lightning', 'icicle', 'cone_of_cold', 'firebolt', 'fireball', 'magic_arrow', 'magic_missile'] },
  second: { wait: [22, 45], quality: [0.4, 0.7], attack: ['lightning_lance', 'ball_lightning', 'chain_lightning', 'ice_spikes', 'icicle', 'fireball', 'magma_bomb', 'starfall', 'magic_arrow', 'black_hole'] },
  move: ['teleport', 'frost_step'], guard: ['evasion'], help: []
}
const $KingBar = Java.loadClass('net.minecraft.server.level.ServerBossEvent')
const $KingBarColor = Java.loadClass('net.minecraft.world.BossEvent$BossBarColor')
const $KingBarOverlay = Java.loadClass('net.minecraft.world.BossEvent$BossBarOverlay')
let king = null

function spellList(names) {
  let list = new $SpellList()
  names.forEach(n => list.add($SpellRegistry['getSpell(java.lang.String)']('irons_spellbooks:' + n)))
  return list
}
function kingGoal(mob, phase) {
  mob.goalSelector.removeAllGoals(g => true)
  let goal = new $WizardGoal(mob, 1.25, phase.wait[0], phase.wait[1])
  goal.setSpells(spellList(phase.attack), spellList(KING.guard), spellList(KING.move), spellList(KING.help))
  goal.setSpellQuality(phase.quality[0], phase.quality[1])
  mob.goalSelector.addGoal(1, goal)
}

// 王の体の結晶。[右, 高さ, 前, 大きさ, 種類]
const KING_CRYSTALS = [
  [0.42, 1.42, 0.00, 0.36, 'minecraft:amethyst_block'], [0.52, 1.64, -0.06, 0.22, 'minecraft:light_blue_stained_glass'], [0.60, 1.48, 0.06, 0.18, 'minecraft:budding_amethyst'],
  [0.44, 1.10, 0.05, 0.28, 'minecraft:light_blue_stained_glass'], [0.46, 0.82, 0.08, 0.24, 'minecraft:amethyst_block'], [0.18, 1.24, 0.18, 0.26, 'minecraft:amethyst_block'],
  [0.20, 0.96, 0.17, 0.20, 'minecraft:budding_amethyst'], [0.19, 1.80, 0.18, 0.22, 'minecraft:amethyst_block'], [0.26, 2.00, 0.02, 0.20, 'minecraft:light_blue_stained_glass'], [0.18, 0.55, 0.12, 0.26, 'minecraft:amethyst_block']
]
// side=1で右半分、-1で左半分。王に乗せて、向きを毎tickそろえる
function crystallize(mob, side) {
  let level = mob.level, tall = mob.getBbHeight(), f = n => n.toFixed(3) + 'f'
  KING_CRYSTALS.forEach((c, i) => {
    let tag = 'denki_boss_new' + i
    // ブロックは角が原点なので、半分ずらして中心に合わせる。表示の世界では右が-x
    movieCommand(level, 'summon minecraft:block_display ' + mob.x.toFixed(2) + ' ' + mob.y.toFixed(2) + ' ' + mob.z.toFixed(2) +
      ' {Tags:["denki_boss_crystal","' + tag + '"],block_state:{Name:"' + c[4] + '"},view_range:4f,brightness:{sky:15,block:15},' +
      'transformation:{translation:[' + f(-c[0] * side - c[3] / 2) + ',' + f(c[1] - tall - c[3] / 2) + ',' + f(c[2] - c[3] / 2) + '],left_rotation:[0f,0f,0f,1f],scale:[' + f(c[3]) + ',' + f(c[3]) + ',' + f(c[3]) + '],right_rotation:[0f,0f,0f,1f]}}')
    movieCommand(level, 'ride @e[tag=' + tag + ',limit=1] mount ' + String(mob.uuid))
    movieCommand(level, 'tag @e[tag=' + tag + '] remove ' + tag)
  })
}
function dropCrystals(level) { movieCommand(level, 'kill @e[tag=denki_boss_crystal]') }

function dress(mob, robe) {
  let slots = { boots: 'feet', leggings: 'legs', chestplate: 'chest', helmet: 'head' }
  for (let part in slots) movieCommand(mob.level, 'item replace entity ' + String(mob.uuid) + ' armor.' + slots[part] + ' with irons_spellbooks:' + robe + '_' + part)
}

function startKing(player) {
  let server = player.server, level = server.overworld()
  endFight(server)
  finalBusy = true
  let at = kingSpot(level, player)
  let mob = level.createEntity('irons_spellbooks:archevoker')
  mob.setPosition(at.x, at.y, at.z)
  mob.addTag(KING_TAG)
  mob.setCustomName(Text.translate('entity.kubejs.star_caller'))
  mob.setPersistenceRequired()
  let set = (id, value) => mob.getAttribute(id).setBaseValue(value)
  set('minecraft:generic.max_health', KING.health)
  set('minecraft:generic.follow_range', 64)
  set('minecraft:generic.knockback_resistance', 1)
  set('minecraft:generic.movement_speed', 0.28)
  // 先に戦いの印を作る(下のspawnedが、残りものと間違えて消さないように)
  king = { mob: mob, bar: null, phase: 1, age: 0, nextVoice: KING.voiceFirst, voice: 0, stun: 0, away: 0, over: true }
  mob.spawn()
  mob.setHealth(KING.health)
  mob.targetSelector.removeAllGoals(g => true)
  dress(mob, 'shadowwalker')
  kingGoal(mob, KING.first)
  crystallize(mob, 1)
  king.bar = new $KingBar(Text.translate('entity.kubejs.star_caller'), $KingBarColor.PURPLE, $KingBarOverlay.NOTCHED_10)
  king.over = false
  level.spawnParticles('minecraft:reverse_portal', true, at.x, at.y + 1, at.z, 0.5, 1, 0.5, 150, 0.1)
  kingSays(server, '「なぜだ。あと少しで、みんなが魔法使いになれた」')
}
function kingSays(server, line) {
  server.getPlayers().forEach(p => p.tell(Text.of(line).color('#CFEFFF')))
}

function setKingStill(still) {
  king.mob.setNoAi(still)
  if (still && king.mob.isCasting()) king.mob.cancelCast()
}
// 無響の剣が当たった(silent_sword.js から呼ぶ)
function breakKingVoice(mob) {
  if (king == null || king.mob != mob && !king.mob.uuid.equals(mob.uuid) || king.voice <= 0) return
  king.voice = 0
  king.stun = KING.stun
  let level = mob.level
  level.spawnParticles('minecraft:sonic_boom', true, mob.x, mob.y + 1.2, mob.z, 0, 0, 0, 1, 0)
  level.spawnParticles('minecraft:sculk_soul', true, mob.x, mob.y + 1.2, mob.z, 0.5, 0.8, 0.5, 40, 0.05)
  movieCommand(level, 'playsound minecraft:block.amethyst_cluster.break hostile @a ' + mob.x.toFixed(1) + ' ' + mob.y.toFixed(1) + ' ' + mob.z.toFixed(1) + ' 2 0.5')
  level.server.getPlayers().forEach(p => p.setStatusMessage(Text.translate('message.kubejs.voice_broken').aqua()))
}

function tickVoice(server, near) {
  let mob = king.mob, level = mob.level
  if (king.stun > 0) {
    if (--king.stun == 0) setKingStill(false)
    return
  }
  if (king.voice > 0) {
    king.voice--
    let done = 1 - king.voice / KING.voiceLength
    if (king.age % 2 == 0) for (let i = 0; i < 12; i++) {
      let a = i * Math.PI / 6 + king.age * 0.08, r = 7 * (1 - done) + 1
      level.spawnParticles('minecraft:end_rod', true, mob.x + Math.cos(a) * r, mob.y + 1 + done, mob.z + Math.sin(a) * r, 0, 0, 0, 1, 0)
    }
    if (king.voice % 20 == 0) near.forEach(p => p.setStatusMessage(Text.translate('message.kubejs.voice_coming', String(king.voice / 20)).lightPurple()))
    if (king.voice > 0) return
    // 止められなかった: マナが空になる。電池の中身は減らない
    near.forEach(p => {
      p.persistentData.putLong(SEALED, level.getLevelData().getGameTime() + KING.sealed)
      p.tell(Text.translate('message.kubejs.voice_done', String(KING.sealed / 20)).red())
    })
    movieCommand(level, 'playsound minecraft:entity.warden.sonic_boom hostile @a ' + mob.x.toFixed(1) + ' ' + mob.y.toFixed(1) + ' ' + mob.z.toFixed(1) + ' 2 0.6')
    level.spawnParticles('minecraft:sonic_boom', true, mob.x, mob.y + 1.4, mob.z, 0.5, 0.5, 0.5, 6, 0)
    setKingStill(false)
    return
  }
  if (king.age < king.nextVoice) return
  king.nextVoice = king.age + KING.voiceEvery[king.phase - 1]
  king.voice = KING.voiceLength
  setKingStill(true)
  movieCommand(level, 'playsound minecraft:block.beacon.power_select hostile @a ' + mob.x.toFixed(1) + ' ' + mob.y.toFixed(1) + ' ' + mob.z.toFixed(1) + ' 2 0.5')
}

ServerEvents.tick(event => {
  if (king == null || king.over) return
  let server = event.server, mob = king.mob, level = server.overworld()
  king.age++
  if (mob.isRemoved()) { endFight(server); finalBusy = false; return }
  let near = [], top = towerTop(server)
  server.getPlayers().forEach(p => { if (p.isAlive() && p.level.isOverworld() && p.distanceToSqr(top.x, top.base, top.z) < 6400) near.push(p) })
  if (near.length == 0) {
    if (++king.away > 200) {
      endFight(server)
      finalBusy = false
      server.getPlayers().forEach(p => p.tell(Text.translate('message.kubejs.king_left').gray().italic()))
    }
    return
  }
  king.away = 0
  // 飾りの結晶の向きを体に合わせる
  mob.getPassengers().forEach(d => { d.setYaw(mob.yBodyRot) })
  if (king.age % 10 == 0) {
    king.bar.setProgress(Math.max(0, mob.getHealth() / mob.getMaxHealth()))
    near.forEach(p => king.bar.addPlayer(p))
    let target = near[0]
    near.forEach(p => { if (!p.isCreative() && p.distanceToSqr(mob) < target.distanceToSqr(mob)) target = p })
    mob.setTarget(target)
    let dx = mob.x - top.x, dz = mob.z - top.z
    if (dx * dx + dz * dz > KING.leash * KING.leash || mob.y < top.base - 20) {
      let back = kingSpot(level, target)
      mob.teleportTo(back.x, back.y, back.z)
      level.spawnParticles('minecraft:reverse_portal', true, back.x, back.y + 1, back.z, 0.5, 1, 0.5, 80, 0.1)
    }
  }
  if (king.phase == 1 && mob.getHealth() <= mob.getMaxHealth() / 2) {
    king.phase = 2
    king.voice = 0; king.stun = 0
    setKingStill(false)
    king.nextVoice = king.age + 200
    crystallize(mob, -1)
    kingGoal(mob, KING.second)
    king.bar.setColor($KingBarColor.PINK)
    mob.potionEffects.add('minecraft:resistance', 60, 4, false, false)
    level.spawnParticles('minecraft:end_rod', true, mob.x, mob.y + 1, mob.z, 0.6, 1, 0.6, 200, 0.3)
    movieCommand(level, 'summon minecraft:lightning_bolt ' + mob.x.toFixed(1) + ' ' + (mob.y + 12).toFixed(1) + ' ' + mob.z.toFixed(1))
    kingSays(server, '「砕けた星の響きを、全部、私が引き受ける」')
  }
  tickVoice(server, near)
})

EntityEvents.beforeHurt(event => {
  let attacker = event.source.actual
  if (attacker != null && attacker.tags.contains(KING_TAG) && event.damage > KING.hitCap) event.damage = KING.hitCap
  if (king != null && king.stun > 0 && event.entity.tags.contains(KING_TAG)) event.damage = event.damage * KING.stunDamage
})

// 王は死なずに、膝をつく
EntityEvents.death(event => {
  if (king == null || !event.entity.tags.contains(KING_TAG)) return
  let server = event.server, mob = king.mob, at = { x: mob.x, y: mob.y, z: mob.z }
  let player = event.source.actual
  if (player == null || !player.isPlayer()) player = server.overworld().getNearestPlayer(mob, 128)
  king.over = true
  mob.setHealth(1)
  let name = player == null ? null : player.username
  server.scheduleInTicks(1, () => {
    endFight(server)
    let now = name == null ? null : server.getPlayerList().getPlayerByName(name)
    if (now == null) { finalBusy = false; return }
    finalBusy = true
    at.y = Math.max(at.y, surfaceY(server.overworld(), at.x, at.z))
    playKingEnd(now, at)
  })
  event.cancel()
})

// 王の戦いも魔術師の戦いも、ここで片づける
function endFight(server) {
  let level = server.overworld()
  if (king != null) { if (king.bar != null) king.bar.removeAllPlayers(); if (!king.mob.isRemoved()) king.mob.discard(); king = null }
  dropCrystals(level)
  movieCommand(level, 'kill @e[tag=denki_wave]')
  waves = null
}
// ゲームを閉じて途中で終わった戦いの残りを消す
EntityEvents.spawned(event => {
  let tags = event.entity.tags
  if (king == null && (tags.contains('denki_boss_crystal') || tags.contains(KING_TAG)) || waves == null && tags.contains('denki_wave')) event.entity.discard()
})
ServerEvents.loaded(event => { king = null; waves = null })
