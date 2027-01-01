// 星呼びの王が姿を見せる場面(嵐の核を作った後の夜)と、竜を倒した後の場面
// 道具は meteor_movie.js と同じ物を使う(movieCommand, summonRock, clearProps, surfaceY)
const CALLER = {
  each: 78,          // 1行の長さ(tick)
  lines: [
    '「嵐まで、機械に閉じ込めたか」',
    '「見ろ。一度だけ、自分で怪物を倒した。その代償だ」',
    '「弟がいた。才能はなかったが、よく笑う子だった」',
    '「あれは、拾った巻物で、凍えた子どもに火をともした」',
    '「国は、それを罪と呼んだ。怪物になると言って、処刑した」',
    '「あれは、怪物になどならなかった。最後まで、人だった」',
    '「道具は奪われる。才能は、誰にも奪えない」',
    '「だから、全員を魔法使いにする。星の残り半分を、解き放て」'
  ],
  memento: '「……その切れ端を、どこで。そうか。あれの字だ」', // Void Blossomを倒していたとき、3行目の前に入る
  endEach: 85,
  end: [
    '「300年、空で止まっていた星だ」',
    '「私には届かなかった。お前が、届かせた」',
    '「星は、もう止まらない」',
    '「選べ。私の隣に立つか、私を止めるか」'
  ]
}
const CORE_MADE = 'kubejs_storm_core_made'
const KING_VISITED = 'kubejs_king_visited'
const KING_HINT = 'kubejs_king_hint_day'
const STAR_RELEASED = 'kubejs_star_released'

// 王の体。右半分(向いている方向から見て右)は結晶
function summonCaller(level, at, face, scale) {
  let yaw = Math.atan2(-face.x, face.z) * 180 / Math.PI
  movieCommand(level, 'summon minecraft:armor_stand ' + at.x.toFixed(2) + ' ' + at.y.toFixed(2) + ' ' + at.z.toFixed(2) +
    ' {Tags:["' + MOVIE_TAG + '","denki_king"],Invisible:1b,NoGravity:1b,Invulnerable:1b,ShowArms:1b,NoBasePlate:1b,DisabledSlots:4144959,Rotation:[' + yaw.toFixed(1) + 'f,0f],' +
    'attributes:[{id:"minecraft:generic.scale",base:' + scale + 'd}],' +
    'ArmorItems:[{id:"irons_spellbooks:shadowwalker_boots",count:1},{id:"irons_spellbooks:shadowwalker_leggings",count:1},{id:"irons_spellbooks:shadowwalker_chestplate",count:1},{id:"irons_spellbooks:shadowwalker_helmet",count:1}],' +
    'Pose:{LeftArm:[-12f,0f,-8f],RightArm:[-20f,0f,18f],Head:[4f,0f,0f]}}')
  let rx = -face.z, rz = face.x
  // [右, 高さ, 前, 大きさ, 結晶, 回転の軸, 角度]
  let parts = [
    [0.40, 1.42, 0.00, 0.34, 'minecraft:amethyst_block', [1, 1, 0], 0.7],
    [0.50, 1.62, -0.06, 0.20, 'minecraft:light_blue_stained_glass', [0, 1, 1], 0.9],
    [0.58, 1.48, 0.06, 0.16, 'minecraft:budding_amethyst', [1, 0, 1], 1.2],
    [0.42, 1.12, 0.05, 0.26, 'minecraft:light_blue_stained_glass', [1, 2, 0], 0.5],
    [0.44, 0.86, 0.08, 0.24, 'minecraft:amethyst_block', [0, 1, 2], 0.8],
    [0.18, 1.24, 0.13, 0.24, 'minecraft:amethyst_block', [1, 0, 2], 0.6],
    [0.20, 0.98, 0.12, 0.18, 'minecraft:budding_amethyst', [2, 1, 0], 1.0],
    [0.17, 1.74, 0.14, 0.20, 'minecraft:amethyst_block', [1, 1, 1], 0.9],
    [0.25, 1.92, 0.02, 0.18, 'minecraft:light_blue_stained_glass', [0, 2, 1], 0.7],
    [0.16, 0.60, 0.08, 0.24, 'minecraft:amethyst_block', [1, 0, 1], 0.4],
    [0.18, 0.28, 0.08, 0.20, 'minecraft:light_blue_stained_glass', [1, 1, 0], 1.1]
  ]
  parts.forEach(p => summonRock(level, {
    x: at.x + (rx * p[0] + face.x * p[2]) * scale, y: at.y + p[1] * scale, z: at.z + (rz * p[0] + face.z * p[2]) * scale
  }, p[4], p[3] * scale, p[5], p[6], 'denki_king_crystal'))
}

// カメラの前に字幕を出す。near=カメラからの距離
function showLine(level, line, cam, look, near) {
  let dx = look.x - cam.x, dy = look.y - cam.y, dz = look.z - cam.z, far = Math.sqrt(dx * dx + dy * dy + dz * dz)
  let size = (near / 7.5).toFixed(3)
  movieCommand(level, 'kill @e[tag=denki_line]')
  movieCommand(level, 'summon minecraft:text_display ' + (cam.x + dx / far * near).toFixed(2) + ' ' + (cam.y + dy / far * near - near * 0.34).toFixed(2) + ' ' + (cam.z + dz / far * near).toFixed(2) +
    ' {Tags:["' + MOVIE_TAG + '","denki_line"],billboard:"center",alignment:"center",line_width:400,background:-872415232,see_through:1b,brightness:{sky:15,block:15},view_range:4f,' +
    'text:\'{"text":"' + line + '","color":"#CFEFFF"}\',transformation:{translation:[0f,0f,0f],left_rotation:[0f,0f,0f,1f],scale:[' + size + 'f,' + size + 'f,' + size + 'f],right_rotation:[0f,0f,0f,1f]}}')
}

function movieKit(player) {
  let server = player.server, uuid = player.uuid, state = { skipped: false }
  return {
    state: state,
    after: (ticks, run) => server.scheduleInTicks(ticks, () => { if (server.getPlayerList().getPlayer(uuid) != null) run() }),
    scene: (id, ticks) => DirectorsCamera.cutscene().id(id).setDuration(ticks).setTimeEasing('linear').onSkip(() => { state.skipped = true }),
    show: def => { if (!state.skipped && player.isAlive()) DirectorsCamera.play(player, def) }
  }
}

// プレイヤーのまわりで、王が立てる平らな場所を探す
function kingSpot(level, player) {
  let best = null, turn = Math.atan2(player.getLookAngle().z(), player.getLookAngle().x())
  for (let i = 0; i < 16; i++) {
    let angle = turn + (i % 2 == 0 ? 1 : -1) * Math.ceil(i / 2) * Math.PI / 8
    let x = player.x + Math.cos(angle) * 7, z = player.z + Math.sin(angle) * 7
    let y = surfaceY(level, x, z)
    let wet = level.getBlock(Math.floor(x), y - 1, Math.floor(z)).blockState.getFluidState().isEmpty() ? 0 : 20
    let score = Math.abs(y - player.y) * 3 + wet + i * 0.3
    for (let d of [2, 4]) score += Math.max(0, surfaceY(level, player.x + Math.cos(angle) * d, player.z + Math.sin(angle) * d) - player.y) * 4
    if (best == null || score < best.score) best = { x: x, y: y, z: z, score: score }
  }
  return best
}

function playKingVisit(player) {
  let level = player.level, kit = movieKit(player)
  let at = kingSpot(level, player)
  let fx = player.x - at.x, fz = player.z - at.z, len = Math.sqrt(fx * fx + fz * fz)
  let face = { x: fx / len, z: fz / len }, right = { x: -face.z, z: face.x }
  let lines = CALLER.lines.slice()
  if (player.stats.getKilled('bosses_of_mass_destruction:void_blossom') > 0) lines.splice(2, 0, CALLER.memento)
  let total = lines.length * CALLER.each + 60
  let eye = { x: at.x, y: at.y + 1.55, z: at.z }
  let point = (front, side, up) => ({ x: at.x + face.x * front + right.x * side, y: at.y + up, z: at.z + face.z * front + right.z * side })
  // 3つの構え: 正面 → 結晶の側から寄る → 低い所から見上げる
  let views = [point(5.2, -0.8, 1.9), point(3.0, 1.7, 1.75), point(3.6, -1.0, 0.7)]
  let cut = [3, lines.length - 2, lines.length]
  player.potionEffects.add('minecraft:resistance', total + 40, 4, false, false)
  clearProps(level)
  summonCaller(level, at, face, 1.1)
  level.spawnParticles('minecraft:reverse_portal', true, at.x, at.y + 1, at.z, 0.4, 0.9, 0.4, 120, 0.1)

  let begin = 0
  views.forEach((cam, v) => {
    let from = v == 0 ? 0 : cut[v - 1], count = cut[v] - from
    let ticks = count * CALLER.each + (v == 0 ? 30 : 0) + (v == 2 ? 30 : 0), start = begin
    begin += ticks
    kit.after(start + 1, () => {
      let def = kit.scene('kubejs:king_visit_' + v, ticks)
      for (let i = 0; i <= 4; i++) def.getPath().addLookingAt(cam.x - face.x * i * 0.1, cam.y, cam.z - face.z * i * 0.1, eye.x, eye.y, eye.z)
      if (v == 0) def.fadeToBlack(0, 0, 6, 20).sound(4, 'minecraft:entity.illusioner.mirror_move', { volume: 1.0, pitch: 0.6 }).sound(8, 'minecraft:block.beacon.ambient', { volume: 1.0, pitch: 0.5 })
      if (v == 1) def.sound(2, 'minecraft:block.amethyst_block.resonate', { volume: 1.0, pitch: 0.5 })
      if (v == 2) def.fadeToBlack(ticks - 18, 14, 6, 12).sound(ticks - 26, 'minecraft:entity.illusioner.cast_spell', { volume: 1.0, pitch: 0.6 })
      kit.show(def)
    })
    for (let i = 0; i < count; i++) visitLine(kit, level, lines[from + i], start + (v == 0 ? 30 : 2) + i * CALLER.each, cam, eye)
  })
  for (let t = 0; t < total - 30; t += 4) kit.after(t, () => {
    if (kit.state.skipped) return
    level.spawnParticles('minecraft:end_rod', true, at.x + right.x * 0.5, at.y + 1.3, at.z + right.z * 0.5, 0.25, 0.5, 0.25, 1, 0.01)
    level.spawnParticles('minecraft:reverse_portal', true, at.x, at.y + 0.2, at.z, 0.4, 0.1, 0.4, 4, 0.02)
  })
  kit.after(total + 5, () => {
    clearProps(level)
    grantGate(player, 'king_visit')
    player.tell(Text.translate('message.kubejs.king_gone').aqua().italic())
  })
}
function visitLine(kit, level, line, when, cam, look) {
  kit.after(when, () => { if (!kit.state.skipped) showLine(level, line, cam, look, 2.0) })
}

// 竜を倒した後: 星の残り半分が空へ昇り、王が選択を迫る
function playStarRelease(player, core) {
  let level = player.level, kit = movieKit(player)
  let dx = player.x - core.x, dz = player.z - core.z, len = Math.max(1, Math.sqrt(dx * dx + dz * dz))
  dx /= len; dz /= len
  let rise = 150, fly = 110, talk = CALLER.end.length * CALLER.endEach + 50, total = rise + fly + talk
  // 空や奈落の上で止まらないよう、島の上に立たせる
  let safe = { x: core.x + dx * 30, z: core.z + dz * 30 }
  safe.y = surfaceY(level, safe.x, safe.z)
  if (safe.y < core.y - 40) { let p = prepareLanding(player.server); safe = p }
  movieCommand(level, 'tp ' + player.username + ' ' + safe.x.toFixed(1) + ' ' + safe.y + ' ' + safe.z.toFixed(1))
  player.potionEffects.add('minecraft:resistance', total + 40, 4, false, false)
  player.potionEffects.add('minecraft:slow_falling', total + 40, 0, false, false)
  clearProps(level)

  let base = { x: core.x, y: core.y + 8, z: core.z }
  let rocks = [
    ['ae2:sky_stone_block', 7, [1, 1, 0], 0.8], ['minecraft:amethyst_block', 6.4, [1, 0, 1], 0.6],
    ['minecraft:crying_obsidian', 6.6, [0, 1, 1], 1.1], ['minecraft:glowstone', 5.4, [1, 2, 3], 1.9]
  ]
  rocks.forEach(r => summonRock(level, base, r[0], r[1], r[2], r[3], 'denki_star_half'))
  let height = t => t < 40 ? 0 : 130 * Math.pow((t - 40) / (rise + fly - 40), 2)
  let move = t => kit.after(t, () => {
    let y = base.y + height(t)
    movieCommand(level, 'execute as @e[tag=denki_star_half] run tp @s ' + base.x.toFixed(2) + ' ' + y.toFixed(2) + ' ' + base.z.toFixed(2))
    level.spawnParticles('minecraft:end_rod', true, base.x, y - 3, base.z, 1.6, 1.2, 1.6, 14, 0.05)
    level.spawnParticles('minecraft:soul_fire_flame', true, base.x, y - 4, base.z, 1.2, 0.8, 1.2, 10, 0.05)
  })
  for (let t = 1; t < rise + fly; t += 2) move(t)

  // 場面1: まわりを回りながら見る
  let first = kit.scene('kubejs:star_rise', rise), a = Math.atan2(dz, dx)
  for (let i = 0; i <= 5; i++) first.getPath().addLookingAt(core.x + Math.cos(a + i * 0.16) * 42, core.y + 22, core.z + Math.sin(a + i * 0.16) * 42, base.x, base.y + height(rise * i / 5), base.z)
  first.fadeToBlack(0, 0, 6, 16).sound(4, 'minecraft:block.beacon.power_select', { volume: 1.0, pitch: 0.5 }).sound(40, 'minecraft:block.end_portal.spawn', { volume: 0.8, pitch: 0.6 })
  kit.show(first)
  // 場面2: 空へ消えていく
  kit.after(rise, () => {
    let second = kit.scene('kubejs:star_leave', fly)
    for (let i = 0; i <= 6; i++) second.getPath().addLookingAt(core.x + dx * 46, core.y + 14, core.z + dz * 46, base.x, base.y + height(rise + fly * i / 6), base.z)
    second.fadeToWhite(fly - 12, 10, 4, 0).sound(fly - 14, 'minecraft:entity.lightning_bolt.thunder', { volume: 1.0, pitch: 0.5 })
    kit.show(second)
  })
  // 場面3: 王
  let speech = rise + fly
  let king = { x: core.x + dx * 24, z: core.z + dz * 24 }
  king.y = surfaceY(level, king.x, king.z)
  if (king.y < core.y - 40) king.y = core.y + 2
  let cam = { x: king.x + dx * 4.6 - dz * 0.9, y: king.y + 1.2, z: king.z + dz * 4.6 + dx * 0.9 }, eye = { x: king.x, y: king.y + 1.7, z: king.z }
  kit.after(speech, () => {
    movieCommand(level, 'kill @e[tag=denki_star_half]')
    if (kit.state.skipped) return
    summonCaller(level, king, { x: dx, z: dz }, 1.1)
    let third = kit.scene('kubejs:star_choice', talk)
    for (let i = 0; i <= 4; i++) third.getPath().addLookingAt(cam.x - dx * i * 0.2, cam.y, cam.z - dz * i * 0.2, eye.x, eye.y, eye.z)
    third.fadeToWhite(0, 0, 4, 24).fadeToBlack(talk - 18, 14, 6, 12).sound(6, 'minecraft:block.beacon.ambient', { volume: 1.0, pitch: 0.5 })
      .sound(talk - 26, 'minecraft:entity.illusioner.cast_spell', { volume: 1.0, pitch: 0.6 })
    kit.show(third)
  })
  CALLER.end.forEach((line, i) => visitLine(kit, level, line, speech + 26 + i * CALLER.endEach, cam, eye))
  kit.after(total + 5, () => {
    clearProps(level)
    grantGate(player, 'star_released')
    player.tell(Text.translate('message.kubejs.star_released').lightPurple().italic())
  })
}

PlayerEvents.inventoryChanged('kubejs:storm_core', event => event.player.persistentData.putBoolean(CORE_MADE, true))

// 夜、地上の空が見える所にいると、王が現れる
PlayerEvents.tick(event => {
  let player = event.player, level = player.level
  if (player.tickCount % 40 != 0 || level.isClientSide()) return
  let data = player.persistentData
  if (level.isOverworld()) {
    if (!data.getBoolean(CORE_MADE) || data.getBoolean(KING_VISITED)) return
    let time = Number(level.getDayTime()), hour = time % 24000
    if (hour < 13000 || hour > 22500) return
    if (Math.abs(surfaceY(level, player.x, player.z) - player.y) < 1.6) {
      data.putBoolean(KING_VISITED, true)
      return playKingVisit(player)
    }
    let day = Math.floor(time / 24000) + 1
    if (data.getInt(KING_HINT) == day) return
    data.putInt(KING_HINT, day)
    player.tell(Text.translate('message.kubejs.king_near').aqua().italic())
    return
  }
  // 竜が倒れたかは、島の中心の結晶が覚えている
  if (String(level.dimension) != 'minecraft:the_end' || data.getBoolean(STAR_RELEASED)) return
  let c = starIsland()
  if (Math.abs(player.x - c.x) > 300 || Math.abs(player.z - c.z) > 300) return
  let core = null
  level.getChunk(c.x >> 4, c.z >> 4).getBlockEntities().forEach((pos, entity) => {
    if (entity.guardianDefeated && entity.guardianDefeated.get()) core = { x: pos.getX() + 0.5, y: pos.getY(), z: pos.getZ() + 0.5 }
  })
  if (core == null) return
  data.putBoolean(STAR_RELEASED, true)
  grantGate(player, 'dragon_down')
  player.server.scheduleInTicks(60, () => { if (player.isAlive()) playStarRelease(player, core) })
})

// 途中でゲームを閉じたときは、進みだけ渡す
PlayerEvents.loggedIn(event => {
  let data = event.player.persistentData
  if (data.getBoolean(KING_VISITED)) grantGate(event.player, 'king_visit')
  if (data.getBoolean(STAR_RELEASED)) { grantGate(event.player, 'dragon_down'); grantGate(event.player, 'star_released') }
})

// 試すための命令(チートありのときだけ): /denki_king  /denki_star  /denki_gate
ServerEvents.commandRegistry(event => {
  let add = (name, run) => event.register(event.commands.literal(name).requires(source => source.hasPermission(2)).executes(context => {
    run(context.source.getPlayerOrException())
    return 1
  }))
  add('denki_king', player => playKingVisit(player))
  add('denki_star', player => playStarRelease(player, { x: player.x + 30, y: player.y, z: player.z }))
  add('denki_gate', player => { setGateEnergy(player.server, global.STAR_GATE_COST); player.tell('星の門を満タンにしました') })
})
