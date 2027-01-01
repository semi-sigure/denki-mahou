// 小さな隕石のムービー: 死せる王を倒した直後に流れ、落ちた場所にAE2の隕石が残る
// 隕石を落とす処理はカメラと別に動くので、ムービーを飛ばしても隕石は必ず残る
const $Heightmap = Java.loadClass('net.minecraft.world.level.levelgen.Heightmap$Types')
const $WaypointPacket = Java.loadClass('dev.ftb.mods.ftbchunks.net.AddWaypointPacket')
const $NetworkManager = Java.loadClass('dev.architectury.networking.NetworkManager')
const $GlobalPos = Java.loadClass('net.minecraft.core.GlobalPos')
const $MovieLevel = Java.loadClass('net.minecraft.world.level.Level')
const $MovieBlockPos = Java.loadClass('net.minecraft.core.BlockPos')

// 調整はここ(時間はtick。20で1秒)
const MOVIE = {
  sceneKing: 90,        // 場面1: 王の体から光が抜ける
  sceneSky: 190,        // 場面2: 隕石が落ちてくる
  fall: 130,            //   そのうち、落ち始めから着弾まで
  sceneSpeech: 330,     // 場面3: 星呼びの王が話す
  distances: [80, 96, 64, 48], // 王を倒した場所から、落ちる場所までの距離
  crater: 9,            // クレーターの半径
  rock: 4,              // 隕石の半径
  showerSky: 12,        // 場面2で、まわりに降る小さな星の数
  showerSpeech: 12,     // 場面3で、王の後ろに降る小さな星の数
  night: false,         // trueにすると、上映中だけ夜にする
  lines: [
    '「……見事だ。私にはできなかったことを、お前がやった」',
    '「砕けた欠片は、この地のあちこちに降り注いだ」',
    '「これは最初の一歩だ。次は、もっと大きな星を降らせる」',
    '「また会おう。才能なき魔法使いよ」'
  ]
}
const METEOR_DONE = 'kubejs_small_meteor_done'
const METEOR_PENDING = 'kubejs_small_meteor_pending'
const MOVIE_TAG = 'denki_movie'
// 最初の隕石が落ちた後は、初めて行く場所にも隕石が見つかる
const STARFALL = 'kubejs_starfall'
const STARFALL_CELLS = 'kubejs_starfall_cells'
const WILD = {
  spacing: 28,   // この数のチャンク四方に1か所(数字を小さくすると増える)
  spread: 20,
  tries: 4,      // 1区画の候補の数
  rockMin: 3,    // 隕石の半径
  rockMax: 6
}

function surfaceY(level, x, z) {
  return level.getHeight($Heightmap.MOTION_BLOCKING_NO_LEAVES, Math.floor(x), Math.floor(z))
}

// 水の上・機械や箱や村のある場所を避けて、見える範囲から選ぶ
function findImpact(level, px, pz) {
  let view = level.server.getPlayerList().getViewDistance() * 16
  let best = null
  for (let distance of MOVIE.distances) {
    if (distance > view - 56 && distance > 48) continue // 描画距離の外に落とさない
    let turn = Math.random() * 16
    for (let i = 0; i < 16; i++) {
      let angle = (i + turn) * Math.PI / 8
      let x = Math.floor(px + Math.cos(angle) * distance)
      let z = Math.floor(pz + Math.sin(angle) * distance)
      let y = surfaceY(level, x, z)
      let wet = level.getBlock(x, y - 1, z).blockState.getFluidState().isEmpty() ? 0 : 100
      let slope = 0
      for (let d of [[8, 0], [-8, 0], [0, 8], [0, -8]]) slope += Math.abs(surfaceY(level, x + d[0], z + d[1]) - y)
      let built = 0
      for (let cx = -1; cx <= 1; cx++) for (let cz = -1; cz <= 1; cz++) {
        level.getChunk((x >> 4) + cx, (z >> 4) + cz).getBlockEntities().keySet().forEach(pos => { if (pos.getY() > y - 12) built += 1000 })
      }
      let score = wet + slope + built
      if (best == null || score < best.score) best = { x: x, y: y, z: z, score: score }
    }
    if (best.score < 30) break
  }
  return best
}

// お椀形に地面をえぐり、底に隕石を半分埋める
function buildMeteorite(level, at, rock, crater) {
  let r = crater
  let floor = at.y - 5
  for (let dx = -r; dx <= r; dx++) for (let dz = -r; dz <= r; dz++) {
    let flat = dx * dx + dz * dz
    if (flat > r * r) continue
    let bottom = Math.round(floor + 5 * flat / (r * r) + (Math.random() < 0.3 ? 1 : 0))
    let top = Math.max(surfaceY(level, at.x + dx, at.z + dz), level.getHeight($Heightmap.MOTION_BLOCKING, at.x + dx, at.z + dz))
    for (let y = bottom; y <= top; y++) level.getBlock(at.x + dx, y, at.z + dz).set('minecraft:air')
    let roll = Math.random()
    let burnt = roll < 0.12 ? 'minecraft:magma_block' : roll < 0.45 ? 'minecraft:blackstone' : roll < 0.75 ? 'minecraft:tuff' : 'minecraft:coarse_dirt'
    level.getBlock(at.x + dx, bottom - 1, at.z + dz).set(burnt)
  }
  let cy = floor + 1
  let budding = ['ae2:flawless_budding_quartz', 'ae2:flawed_budding_quartz', 'ae2:flawed_budding_quartz', 'ae2:flawed_budding_quartz', 'ae2:chipped_budding_quartz', 'ae2:chipped_budding_quartz']
  let sides = [[1, 0, 0], [-1, 0, 0], [0, 1, 0], [0, -1, 0], [0, 0, 1], [0, 0, -1]]
  let q = rock
  for (let dx = -q; dx <= q; dx++) for (let dy = -q; dy <= q; dy++) for (let dz = -q; dz <= q; dz++) {
    let d = Math.sqrt(dx * dx + dy * dy + dz * dz)
    if (d > q + 0.3 || (d > q - 0.7 && Math.random() < 0.2)) continue
    level.getBlock(at.x + dx, cy + dy, at.z + dz).set('ae2:sky_stone_block')
  }
  level.getBlock(at.x, cy, at.z).set('ae2:mysterious_cube')
  sides.forEach((s, i) => level.getBlock(at.x + s[0], cy + s[1], at.z + s[2]).set(budding[i]))
}

function movieCommand(level, command) {
  level.server.runCommandSilent('execute in ' + level.dimension + ' run ' + command)
}
function clearProps(level) {
  movieCommand(level, 'kill @e[tag=' + MOVIE_TAG + ']')
}

// 立方体を回転させても中心がずれないようにして出す
function summonRock(level, p, block, size, axis, angle, tag) {
  let s = Math.sin(angle / 2), n = Math.sqrt(axis[0] * axis[0] + axis[1] * axis[1] + axis[2] * axis[2])
  let q = [axis[0] / n * s, axis[1] / n * s, axis[2] / n * s, Math.cos(angle / 2)]
  let v = [size / 2, size / 2, size / 2]
  let t = [2 * (q[1] * v[2] - q[2] * v[1]), 2 * (q[2] * v[0] - q[0] * v[2]), 2 * (q[0] * v[1] - q[1] * v[0])]
  let c = [
    v[0] + q[3] * t[0] + q[1] * t[2] - q[2] * t[1],
    v[1] + q[3] * t[1] + q[2] * t[0] - q[0] * t[2],
    v[2] + q[3] * t[2] + q[0] * t[1] - q[1] * t[0]
  ]
  let f = a => '[' + a.map(n => n.toFixed(4) + 'f').join(',') + ']'
  movieCommand(level, 'summon minecraft:block_display ' + p.x.toFixed(2) + ' ' + p.y.toFixed(2) + ' ' + p.z.toFixed(2) +
    ' {Tags:["' + MOVIE_TAG + '","' + tag + '"],block_state:{Name:"' + block + '"},view_range:8f,teleport_duration:2,brightness:{sky:15,block:15},' +
    'transformation:{translation:' + f(c.map(n => -n)) + ',left_rotation:' + f(q) + ',scale:' + f([size, size, size]) + ',right_rotation:[0f,0f,0f,1f]}}')
}

function grantMeteor(player) {
  player.server.runCommandSilent('advancement grant ' + player.username + ' only kubejs:small_meteor')
}

function finishMeteor(player, at) {
  let text = 'X ' + at.x + ' / Z ' + at.z
  player.tell(Text.translate('message.kubejs.meteor', text).aqua())
  grantMeteor(player)
  try {
    let pos = $GlobalPos.of($MovieLevel.OVERWORLD, new $MovieBlockPos(at.x, at.y, at.z))
    $NetworkManager.sendToPlayer(player, new $WaypointPacket('落ちた星', pos, 0x4FD8FF, false))
    console.info('隕石の目印を送りました: ' + pos)
  } catch (e) {
    console.warn('隕石の目印を地図に付けられませんでした: ' + e)
  }
}

// at: 落ちる場所  king: 王が倒れた場所
function playMeteorMovie(player, king) {
  let level = player.level, server = player.server
  let at = findImpact(level, player.x, player.z)
  if (at == null) at = { x: Math.floor(player.x) + 40, y: surfaceY(level, player.x + 40, player.z), z: Math.floor(player.z) }
  server.persistentData.putIntArray(METEOR_PENDING, [at.x, at.y, at.z])

  // 向き: d=落ちる場所からプレイヤーへ、s=その横
  let dx = player.x - at.x, dz = player.z - at.z, len = Math.sqrt(dx * dx + dz * dz)
  dx /= len; dz /= len
  let sx = -dz, sz = dx
  let goal = { x: at.x + 0.5, y: at.y, z: at.z + 0.5 }
  let from = { x: goal.x - dx * 10 + sx * 50, y: at.y + 130, z: goal.z - dz * 10 + sz * 50 }
  let rockAt = t => {
    let p = Math.pow(Math.min(1, Math.max(0, t / MOVIE.fall)), 1.4)
    return { x: from.x + (goal.x - from.x) * p, y: from.y + (goal.y - from.y) * p, z: from.z + (goal.z - from.z) * p }
  }
  let ridge = at.y + 8
  for (let i = 0; i <= 56; i += 4) ridge = Math.max(ridge, level.getHeight($Heightmap.MOTION_BLOCKING, Math.floor(goal.x + dx * i), Math.floor(goal.z + dz * i)) + (i > 40 ? 8 : 2))

  let state = { skipped: false }
  let scene = (id, ticks) => DirectorsCamera.cutscene().id(id).setDuration(ticks).setTimeEasing('linear').onSkip(() => { state.skipped = true })
  let show = def => { if (!state.skipped && player.isAlive()) DirectorsCamera.play(player, def) }
  let after = (ticks, run) => server.scheduleInTicks(ticks, () => { if (server.getPlayerList().getPlayer(player.uuid) != null) run() })

  let day = level.getDayTime()
  player.potionEffects.add('minecraft:resistance', MOVIE.sceneKing + MOVIE.sceneSky + MOVIE.sceneSpeech + 20, 4, false, false)

  // ---- 場面1: 王の体から光が抜けていく ----
  let first = scene('kubejs:meteor_king', MOVIE.sceneKing).startFromPlayer()
  for (let i = 0; i <= 4; i++) {
    let a = Math.atan2(player.z - king.z, player.x - king.x) + i * 0.22
    first.getPath().addLookingAt(king.x + Math.cos(a) * 4.5, king.y + 1.6 + i * 0.25, king.z + Math.sin(a) * 4.5, king.x, king.y + 0.8 + i * 0.7, king.z)
  }
  first.sound(1, 'minecraft:block.beacon.power_select', { volume: 1.0, pitch: 0.6 }).fadeToBlack(MOVIE.sceneKing - 14, 12, 6, 0)
  show(first)
  for (let t = 0; t < MOVIE.sceneKing; t += 2) after(t, () => {
    level.spawnParticles('minecraft:end_rod', true, king.x, king.y + 0.5, king.z, 0.35, 0.2, 0.35, 4, 0.02)
    for (let k = 0; k < 3; k++) level.spawnParticles('minecraft:soul_fire_flame', true, king.x + (Math.random() - 0.5) * 0.6, king.y + 0.3, king.z + (Math.random() - 0.5) * 0.6, 0, 1, 0, 0, 0.35)
  })

  // ---- 場面2: 星が落ちてくる ----
  let sky = MOVIE.sceneKing
  after(sky, () => {
    clearProps(level)
    if (MOVIE.night) level.setDayTime(day - (day % 24000) + 18000)
    server.runCommandSilent('weather clear')
    let p = rockAt(0)
    summonRock(level, p, 'ae2:sky_stone_block', 6, [1, 1, 0], 0.8, 'denki_meteor')
    summonRock(level, p, 'minecraft:magma_block', 5.6, [0, 1, 1], 1.1, 'denki_meteor')
    summonRock(level, p, 'minecraft:amethyst_block', 5.4, [1, 0, 1], 0.6, 'denki_meteor')
    summonRock(level, p, 'minecraft:glowstone', 4.6, [1, 2, 3], 1.9, 'denki_meteor')
    let second = scene('kubejs:meteor_fall', MOVIE.sceneSky)
    let cam = { x: goal.x + dx * 48, y: ridge, z: goal.z + dz * 48 }
    let steps = 19
    for (let i = 0; i <= steps; i++) {
      let look = rockAt(MOVIE.sceneSky * i / steps)
      second.getPath().addLookingAt(cam.x - dx * i * 0.25, cam.y, cam.z - dz * i * 0.25, look.x, look.y + (i > 13 ? 2 : 0), look.z)
    }
    second.fadeToBlack(0, 0, 4, 14).fadeToWhite(MOVIE.fall - 1, 1, 5, 24).fadeToBlack(MOVIE.sceneSky - 14, 12, 6, 0)
      .sound(5, 'minecraft:entity.ender_dragon.growl', { volume: 0.5, pitch: 0.5 })
      .sound(40, 'minecraft:item.elytra.flying', { volume: 0.7, pitch: 0.7 })
      .sound(MOVIE.fall, 'minecraft:entity.generic.explode', { volume: 1.0, pitch: 0.5 })
      .sound(MOVIE.fall + 2, 'minecraft:entity.lightning_bolt.thunder', { volume: 1.0, pitch: 0.6 })
    show(second)
  })
  // KubeJSでは繰り返しの変数を後から読むと最後の値になるので、関数に渡して固定する
  let fallStep = t => after(sky + t, () => {
    let p = rockAt(t), before = rockAt(t - 1)
    movieCommand(level, 'execute as @e[tag=denki_meteor] run tp @s ' + p.x.toFixed(3) + ' ' + p.y.toFixed(3) + ' ' + p.z.toFixed(3))
    level.spawnParticles('minecraft:flame', true, before.x, before.y, before.z, 1.4, 1.4, 1.4, 26, 0.04)
    level.spawnParticles('minecraft:large_smoke', true, before.x, before.y + 1, before.z, 1.2, 1.2, 1.2, 10, 0.02)
    level.spawnParticles('minecraft:end_rod', true, before.x, before.y, before.z, 0.9, 0.9, 0.9, 5, 0.05)
  })
  for (let t = 1; t < MOVIE.fall; t++) fallStep(t)

  // ---- まわりに降る小さな星(見た目だけ。地面は壊さない) ----
  let starStep = (tag, a, b, t, ticks) => {
    let p = t / ticks
    let x = a.x + (b.x - a.x) * p, y = a.y + (b.y - a.y) * p, z = a.z + (b.z - a.z) * p
    movieCommand(level, 'execute as @e[tag=' + tag + '] run tp @s ' + x.toFixed(2) + ' ' + y.toFixed(2) + ' ' + z.toFixed(2))
    level.spawnParticles('minecraft:flame', true, x, y, z, 0.35, 0.35, 0.35, 6, 0.02)
    level.spawnParticles('minecraft:end_rod', true, x, y, z, 0.25, 0.25, 0.25, 2, 0.02)
  }
  let starEnd = (tag, b) => {
    movieCommand(level, 'kill @e[tag=' + tag + ']')
    level.spawnParticles('minecraft:explosion', true, b.x, b.y + 1, b.z, 1.2, 0.8, 1.2, 6, 0)
    level.spawnParticles('minecraft:flame', true, b.x, b.y + 1, b.z, 0.8, 0.5, 0.8, 50, 0.18)
  }
  // back=本命の隕石より奥への距離  side=横のずれ
  let star = (tag, start, ticks, back, side, size) => {
    let tx = goal.x - dx * back + sx * side, tz = goal.z - dz * back + sz * side
    let b = { x: tx, y: 0, z: tz }, a = { x: tx + sx * 38, y: 0, z: tz + sz * 38 }
    after(start, () => {
      if (state.skipped || !level.hasChunk(Math.floor(tx) >> 4, Math.floor(tz) >> 4)) return
      b.y = surfaceY(level, tx, tz)
      a.y = b.y + 95
      summonRock(level, a, 'ae2:sky_stone_block', size, [1, 1, 0], 0.8, tag)
      summonRock(level, a, 'minecraft:magma_block', size * 0.95, [0, 1, 1], 1.1, tag)
      for (let t = 1; t < ticks; t++) starLater(tag, a, b, t, ticks)
      after(ticks, () => starEnd(tag, b))
    })
  }
  let starLater = (tag, a, b, t, ticks) => after(t, () => starStep(tag, a, b, t, ticks))
  let shower = (name, count, start, length, backMin, backMax, width) => {
    for (let i = 0; i < count; i++) {
      // 左右に散らし、同じ場所に固まらないようにする
      let side = ((i * 5 % count) / (count - 1) - 0.5) * 2 * width + (Math.random() - 0.5) * 10
      if (Math.abs(side) < 12) side = side < 0 ? side - 12 : side + 12
      star('denki_star_' + name + i, start + Math.floor(length * i / count + Math.random() * 6), 42 + Math.floor(Math.random() * 20),
        backMin + Math.random() * (backMax - backMin), side, 1.2 + Math.random() * 1.2)
    }
  }
  shower('sky', MOVIE.showerSky, sky + 15, 140, 5, 45, 60)

  // ---- 着弾: ここで本物の隕石を置く ----
  after(sky + MOVIE.fall, () => {
    movieCommand(level, 'kill @e[tag=denki_meteor]')
    buildMeteorite(level, at, MOVIE.rock, MOVIE.crater)
    server.persistentData.remove(METEOR_PENDING)
    server.persistentData.putBoolean(STARFALL, true)
    level.spawnParticles('minecraft:explosion_emitter', true, goal.x, goal.y + 2, goal.z, 5, 2, 5, 14, 0)
    level.spawnParticles('minecraft:flame', true, goal.x, goal.y, goal.z, 4, 2, 4, 300, 0.35)
    // のろしの煙は15秒も残って字幕を隠すので、すぐ消える煙にする
    level.spawnParticles('minecraft:large_smoke', true, goal.x, goal.y + 1, goal.z, 4, 2, 4, 260, 0.12)
    if (!state.skipped) DirectorsCamera.positionedShake(level, goal.x, goal.y, goal.z, 200, DirectorsCamera.shakeData(2, 18, 40, 1.2, 0.8))
  })

  // ---- 場面3: 星呼びの王の幻 ----
  let speech = sky + MOVIE.sceneSky
  let stand = { x: goal.x, y: at.y + 3.2, z: goal.z }
  let speechY = Math.max(stand.y + 1.5, level.getHeight($Heightmap.MOTION_BLOCKING, Math.floor(goal.x + dx * 15), Math.floor(goal.z + dz * 15)) + 2)
  // 字幕は王とカメラの間、画面の下のほう
  let subtitle = { x: stand.x + dx * 6, y: stand.y + 0.9 + (speechY - stand.y - 0.9) * 6 / 13 - 1.9, z: stand.z + dz * 6 }
  let yaw = Math.atan2(-dx, dz) * 180 / Math.PI
  after(speech, () => {
    if (state.skipped) return
    movieCommand(level, 'summon minecraft:armor_stand ' + stand.x.toFixed(2) + ' ' + stand.y.toFixed(2) + ' ' + stand.z.toFixed(2) +
      ' {Tags:["' + MOVIE_TAG + '"],Invisible:1b,NoGravity:1b,Invulnerable:1b,ShowArms:1b,NoBasePlate:1b,DisabledSlots:4144959,Rotation:[' + yaw.toFixed(1) + 'f,0f],' +
      'attributes:[{id:"minecraft:generic.scale",base:1.6d}],' +
      'ArmorItems:[{id:"irons_spellbooks:shadowwalker_boots",count:1},{id:"irons_spellbooks:shadowwalker_leggings",count:1},{id:"irons_spellbooks:shadowwalker_chestplate",count:1},{id:"irons_spellbooks:shadowwalker_helmet",count:1}],' +
      'Pose:{LeftArm:[-25f,0f,-55f],RightArm:[-110f,20f,30f],Head:[8f,0f,0f]}}')
    let third = scene('kubejs:meteor_speech', MOVIE.sceneSpeech)
    for (let i = 0; i <= 4; i++) {
      let far = 15 - i * 0.9
      third.getPath().addLookingAt(goal.x + dx * far + sx * (i - 2) * 0.5, speechY, goal.z + dz * far + sz * (i - 2) * 0.5, stand.x, stand.y + 0.9, stand.z)
    }
    third.fadeToBlack(0, 0, 4, 16).fadeToBlack(MOVIE.sceneSpeech - 16, 14, 6, 10)
      .sound(4, 'minecraft:entity.illusioner.mirror_move', { volume: 1.0, pitch: 0.6 })
      .sound(60, 'minecraft:entity.generic.explode', { volume: 0.25, pitch: 0.5 })
      .sound(135, 'minecraft:entity.generic.explode', { volume: 0.25, pitch: 0.45 })
      .sound(215, 'minecraft:entity.generic.explode', { volume: 0.25, pitch: 0.55 })
      .sound(6, 'minecraft:block.beacon.ambient', { volume: 1.0, pitch: 0.5 })
      .sound(MOVIE.sceneSpeech - 24, 'minecraft:entity.illusioner.cast_spell', { volume: 1.0, pitch: 0.6 })
    show(third)
  })
  for (let t = 0; t < MOVIE.sceneSpeech - 16; t += 2) after(speech + t, () => {
    // 煙は王の後ろだけ。カメラと字幕の側には出さない
    level.spawnParticles('minecraft:large_smoke', true, goal.x - dx * 7, goal.y, goal.z - dz * 7, 2, 0.3, 2, 3, 0.02)
    if (state.skipped) return
    level.spawnParticles('minecraft:end_rod', true, stand.x, stand.y + 1.5, stand.z, 1.2, 1.4, 1.2, 2, 0.01)
    level.spawnParticles('minecraft:reverse_portal', true, stand.x, stand.y + 0.4, stand.z, 0.5, 0.3, 0.5, 6, 0.03)
  })
  let each = Math.floor((MOVIE.sceneSpeech - 40) / MOVIE.lines.length)
  MOVIE.lines.forEach((line, i) => after(speech + 20 + each * i, () => {
    if (state.skipped) return
    movieCommand(level, 'kill @e[tag=denki_line]')
    movieCommand(level, 'summon minecraft:text_display ' + subtitle.x.toFixed(2) + ' ' + subtitle.y.toFixed(2) + ' ' + subtitle.z.toFixed(2) +
      ' {Tags:["' + MOVIE_TAG + '","denki_line"],billboard:"center",alignment:"center",line_width:400,background:-872415232,see_through:0b,brightness:{sky:15,block:15},view_range:4f,' +
      'text:\'{"text":"' + line + '","color":"#CFEFFF"}\',transformation:{translation:[0f,0f,0f],left_rotation:[0f,0f,0f,1f],scale:[1.0f,1.0f,1.0f],right_rotation:[0f,0f,0f,1f]}}')
  }))

  shower('speech', MOVIE.showerSpeech, speech + 10, MOVIE.sceneSpeech - 90, 30, 55, 45)

  // ---- 終わり ----
  after(speech + MOVIE.sceneSpeech, () => {
    clearProps(level)
    if (MOVIE.night) level.setDayTime(day + sky + MOVIE.sceneSky + MOVIE.sceneSpeech)
    finishMeteor(player, at)
  })
  return at
}

EntityEvents.death('irons_spellbooks:dead_king', event => {
  let killer = event.source.actual
  let server = event.server
  if (killer == null || !killer.isPlayer() || !event.level.isOverworld()) return
  if (server.persistentData.getBoolean(METEOR_DONE)) return
  server.persistentData.putBoolean(METEOR_DONE, true)
  let king = { x: event.entity.x, y: event.entity.y, z: event.entity.z }
  server.scheduleInTicks(40, () => playMeteorMovie(killer, king))
})

// ---- 初めて生成された場所の隕石 ----
// 生成の途中で地面を変えると固まるので、印だけ付けておき、周りがそろってから置く
let wildQueue = []

// 区画ごとに決まる乱数(同じワールドなら同じ場所になる)
function cellRandom(seed, cx, cz, salt) {
  let n = Math.sin(cx * 127.1 + cz * 311.7 + salt * 74.7 + seed) * 43758.5453
  return n - Math.floor(n)
}

// 1区画に候補は4か所。海などで置けなければ、次の候補に任せる。置けるのは1区画に1つだけ
function checkNewChunk(level, cx, cz) {
  let gx = Math.floor(cx / WILD.spacing), gz = Math.floor(cz / WILD.spacing)
  let seed = Number(level.getSeed() % 100000)
  for (let k = 0; k < WILD.tries; k++) {
    if (cx - gx * WILD.spacing != Math.floor(cellRandom(seed, gx, gz, k * 2 + 1) * WILD.spread)) continue
    if (cz - gz * WILD.spacing != Math.floor(cellRandom(seed, gx, gz, k * 2 + 2) * WILD.spread)) continue
    wildQueue.push({ cx: cx, cz: cz, cell: gx + '_' + gz })
    return
  }
}

function placeWildMeteorite(level, cx, cz, cell) {
  let done = level.server.persistentData.getCompound(STARFALL_CELLS)
  if (done.contains(cell)) return true
  for (let dx = -1; dx <= 1; dx++) for (let dz = -1; dz <= 1; dz++) if (!level.hasChunk(cx + dx, cz + dz)) return false
  let x = cx * 16 + 8, z = cz * 16 + 8
  let at = { x: x, y: surfaceY(level, x, z), z: z }
  // 海や川には落とさない。村などの建物も壊さない
  if (!level.getBlock(x, at.y - 1, z).blockState.getFluidState().isEmpty()) return true
  let built = false
  for (let dx = -1; dx <= 1; dx++) for (let dz = -1; dz <= 1; dz++) {
    level.getChunk(cx + dx, cz + dz).getBlockEntities().keySet().forEach(pos => { if (pos.getY() > at.y - 14) built = true })
  }
  if (built) return true
  let rock = WILD.rockMin + Math.floor(Math.random() * (WILD.rockMax - WILD.rockMin + 1))
  buildMeteorite(level, at, rock, rock * 2 + 1)
  done.putBoolean(cell, true)
  level.server.persistentData.put(STARFALL_CELLS, done)
  console.info('隕石を置きました: X ' + x + ' / Y ' + at.y + ' / Z ' + z)
  return true
}

ServerEvents.tick(event => {
  let level = event.server.getLevel('minecraft:overworld')
  if (!event.server.persistentData.getBoolean(STARFALL)) return global.newChunks.clear()
  for (let next = global.newChunks.poll(); next != null; next = global.newChunks.poll()) {
    let at = String(next).split(',')
    checkNewChunk(level, Number(at[0]), Number(at[1]))
  }
  if (wildQueue.length == 0 || event.server.tickCount % 20 != 0) return
  // 重くならないよう、1秒に1個まで
  for (let i = 0; i < wildQueue.length; i++) {
    if (!placeWildMeteorite(level, wildQueue[i].cx, wildQueue[i].cz, wildQueue[i].cell)) continue
    wildQueue.splice(i, 1)
    return
  }
  if (wildQueue.length > 200) wildQueue.shift()
})

// 途中でゲームを閉じても、次に入ったときに隕石は残る
PlayerEvents.loggedIn(event => {
  let data = event.server.persistentData
  if (!data.contains(METEOR_PENDING)) return
  let p = data.getIntArray(METEOR_PENDING)
  data.remove(METEOR_PENDING)
  let level = event.server.getLevel('minecraft:overworld')
  let at = { x: p[0], y: p[1], z: p[2] }
  clearProps(level)
  buildMeteorite(level, at, MOVIE.rock, MOVIE.crater)
  data.putBoolean(STARFALL, true)
  finishMeteor(event.player, at)
})

// 試すための命令: /denki_movie (チートありのときだけ)
ServerEvents.commandRegistry(event => {
  event.register(event.commands.literal('denki_movie').requires(source => source.hasPermission(2)).executes(context => {
    let player = context.source.getPlayerOrException()
    if (!player.level.isOverworld()) return 0
    let look = player.getLookAngle()
    playMeteorMovie(player, { x: player.x + look.x() * 4, y: player.y, z: player.z + look.z() * 4 })
    return 1
  }))
})
