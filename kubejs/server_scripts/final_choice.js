// 6章の最後: 塔の前で道を選ぶ → 戦い → エンディング
//   break: 星を砕く → 星呼びの王と戦う(final_king.js)
//   call : 星を呼ぶ → 国の魔術師と戦う(final_waves.js)
const ROUTE = 'kubejs_route'      // 選んだ道。倒されても残るので、塔に触れれば戦いからやり直せる
const FINAL_LINES = {
  breakEnd: [
    '星は砕け、もう誰も、星鳴りに選ばれることはない。',
    '国の巻物庫が開いた。中にあったのは、ただの道具だった。',
    '数年後、電池で動く魔導書が、村の市に並んだ。',
    '才能のない子が、はじめて火をともした。',
    '凍えた誰かの、そばで。',
    '―― 電気で魔法 完 ――'
  ],
  callEnd: [
    '星は落ち、世界じゅうの器が鳴りはじめた。',
    '誰もが魔法を使えた。もう、誰にも奪えない。',
    '器を超えた者は、夜ごとに怪物になった。',
    'それでも人は、星の下で火をともしている。',
    '王の弟の名は、今も、誰も知らない。',
    '―― 電気で魔法 完 ――'
  ]
}
let finalBusy = false // ムービーか戦いの最中

function finalRoute(server) { return String(server.persistentData.getString(ROUTE)) }
function finalEnding(server) { return String(server.persistentData.getString(ENDING)) }
function isNight(level) { let hour = Number(level.getDayTime()) % 24000; return hour >= 13000 && hour <= 22500 }
function towerTop(server) {
  let p = server.persistentData.getIntArray(TOWER_POS)
  return { x: p[0] + 0.5, y: p[1] + TOWER.coils + 2, z: p[2] + 0.5, base: p[1] }
}
function choiceText(key, command, color) {
  return Text.translate(key).color(color).bold().clickRunCommand(command).hover(Text.translate('message.kubejs.choose_hover'))
}

// 塔の核に触れたとき(star_tower.js から呼ぶ)
function askRoute(player) {
  let server = player.server
  if (finalBusy) return
  if (finalEnding(server) != '') return player.tell(Text.translate('message.kubejs.tower_rest').gray().italic())
  if (finalRoute(server) != '') return startFight(player)
  if (!towerReady(server)) return
  if (!isNight(player.level)) return player.tell(Text.translate('message.kubejs.choose_night').lightPurple().italic())
  player.tell(Text.translate('message.kubejs.choose_ask').lightPurple())
  player.tell(choiceText('message.kubejs.choose_break', '/denki_break', '#8FD8FF'))
  player.tell(choiceText('message.kubejs.choose_call', '/denki_call', '#FF9FD8'))
}
function confirmRoute(player, route) {
  let server = player.server
  if (finalBusy || finalRoute(server) != '' || finalEnding(server) != '' || !towerReady(server) || !isNight(player.level)) return
  let p = towerTop(server)
  if (player.distanceToSqr(p.x, p.base, p.z) > 400) return player.tell(Text.translate('message.kubejs.choose_near').gray())
  player.tell(Text.translate('message.kubejs.sure_' + route).lightPurple())
  player.tell(choiceText('message.kubejs.sure_yes', '/denki_' + route + '_yes', '#FFD36B'))
}
function takeRoute(player, route) {
  let server = player.server
  if (finalBusy || finalRoute(server) != '' || finalEnding(server) != '' || !towerReady(server) || !isNight(player.level)) return
  server.persistentData.putString(ROUTE, route)
  grantGate(player, 'route_chosen')
  finalBusy = true
  if (route == 'break') playStarBreak(player)
  else playStarCall(player)
}
// 倒された後のやり直し。電気はもう要らない
function startFight(player) {
  finalBusy = true
  if (finalRoute(player.server) == 'break') startKing(player)
  else startWaves(player)
}

// 塔から空へ伸びる光の柱
function summonBeam(level, top, height, width, block) {
  let f = n => n.toFixed(2) + 'f'
  movieCommand(level, 'summon minecraft:block_display ' + top.x.toFixed(2) + ' ' + top.y.toFixed(2) + ' ' + top.z.toFixed(2) +
    ' {Tags:["' + MOVIE_TAG + '","denki_beam"],block_state:{Name:"' + block + '"},view_range:16f,brightness:{sky:15,block:15},' +
    'transformation:{translation:[' + f(-width / 2) + ',0f,' + f(-width / 2) + '],left_rotation:[0f,0f,0f,1f],scale:[' + f(width) + ',' + f(height) + ',' + f(width) + '],right_rotation:[0f,0f,0f,1f]}}')
}
const SKY_STAR = [['ae2:sky_stone_block', 13, [1, 1, 0], 0.8], ['minecraft:amethyst_block', 12, [1, 0, 1], 0.6], ['minecraft:crying_obsidian', 12.4, [0, 1, 1], 1.1], ['minecraft:glowstone', 10, [1, 2, 3], 1.9]]
function protect(player, ticks) {
  player.potionEffects.add('minecraft:resistance', ticks, 4, false, false)
}

// 星を砕く: 塔が光をためる → 空の星を撃ち抜く
function playStarBreak(player) {
  let level = player.level, kit = movieKit(player), top = towerTop(player.server)
  let look = player.getLookAngle(), a = Math.atan2(player.z - top.z, player.x - top.x)
  let star = { x: top.x, y: Math.min(top.y + 90, 300), z: top.z }
  let charge = 110, fire = 150
  protect(player, charge + fire + 200)
  clearProps(level)
  for (let t = 0; t < charge; t += 3) kit.after(t, () => {
    level.spawnParticles('minecraft:electric_spark', true, top.x, top.y - 5, top.z, 1.2, 4, 1.2, 14, 0.15)
    level.spawnParticles('minecraft:end_rod', true, top.x, top.y + 0.5, top.z, 0.4, 0.4, 0.4, 5, 0.03)
  })
  let first = kit.scene('kubejs:star_break_1', charge)
  for (let i = 0; i <= 5; i++) first.getPath().addLookingAt(top.x + Math.cos(a + i * 0.12) * 17, top.y - 4 + i * 0.8, top.z + Math.sin(a + i * 0.12) * 17, top.x, top.y - 2, top.z)
  first.fadeToBlack(0, 0, 6, 14).sound(4, 'minecraft:block.beacon.activate', { volume: 1.0, pitch: 0.5 }).sound(60, 'minecraft:block.beacon.power_select', { volume: 1.0, pitch: 0.6 })
  kit.show(first)
  kit.after(charge, () => {
    SKY_STAR.forEach(r => summonRock(level, star, r[0], r[1], r[2], r[3], 'denki_star_half'))
    let second = kit.scene('kubejs:star_break_2', fire)
    for (let i = 0; i <= 5; i++) second.getPath().addLookingAt(top.x + Math.cos(a) * 38, top.y - 2, top.z + Math.sin(a) * 38, star.x, top.y + (star.y - top.y) * Math.min(1, i / 2), star.z)
    second.sound(28, 'minecraft:entity.lightning_bolt.thunder', { volume: 1.0, pitch: 0.6 }).fadeToWhite(70, 4, 4, 18).sound(72, 'minecraft:entity.generic.explode', { volume: 1.0, pitch: 0.5 })
      .sound(74, 'minecraft:block.amethyst_cluster.break', { volume: 1.0, pitch: 0.5 }).fadeToBlack(fire - 16, 12, 6, 10)
    kit.show(second)
  })
  kit.after(charge + 26, () => { summonBeam(level, top, star.y - top.y, 1.6, 'minecraft:light_blue_stained_glass'); summonBeam(level, top, star.y - top.y, 0.7, 'minecraft:sea_lantern') })
  // 砕けて、八方へ散る
  kit.after(charge + 74, () => {
    movieCommand(level, 'kill @e[tag=denki_star_half]')
    movieCommand(level, 'kill @e[tag=denki_beam]')
    for (let i = 0; i < 10; i++) summonRock(level, star, SKY_STAR[i % 4][0], 3 + i % 3, [1, i, 2], i, 'denki_shard_' + i)
  })
  let shard = (i, t) => kit.after(charge + 75 + t, () => {
    let b = i * Math.PI / 5, far = t * 0.45
    movieCommand(level, 'tp @e[tag=denki_shard_' + i + '] ' + (star.x + Math.cos(b) * far).toFixed(2) + ' ' + (star.y + Math.sin(i * 2.3) * far * 0.5 - t * t * 0.004).toFixed(2) + ' ' + (star.z + Math.sin(b) * far).toFixed(2))
  })
  for (let i = 0; i < 10; i++) for (let t = 0; t < 74; t += 2) shard(i, t)
  kit.after(charge + fire, () => { clearProps(level); startKing(player) })
  player.server.scheduleInTicks(charge + fire + 20, () => { if (!fightRunning()) finalBusy = false })
}

// 星を呼ぶ: 塔の光が星をつかまえる
function playStarCall(player) {
  let level = player.level, kit = movieKit(player), top = towerTop(player.server)
  let a = Math.atan2(player.z - top.z, player.x - top.x), length = 170
  let star = { x: top.x, y: Math.min(top.y + 100, 305), z: top.z }
  protect(player, length + 200)
  clearProps(level)
  SKY_STAR.forEach(r => summonRock(level, star, r[0], r[1] * 0.8, r[2], r[3], 'denki_star_half'))
  summonBeam(level, top, star.y - top.y, 0.8, 'minecraft:pink_stained_glass')
  let scene = kit.scene('kubejs:star_call', length)
  for (let i = 0; i <= 6; i++) scene.getPath().addLookingAt(top.x + Math.cos(a + i * 0.06) * 36, top.y - 3, top.z + Math.sin(a + i * 0.06) * 36, star.x, top.y + (star.y - top.y) * Math.min(1, i / 3), star.z)
  scene.fadeToBlack(0, 0, 6, 14).sound(4, 'minecraft:block.beacon.activate', { volume: 1.0, pitch: 0.7 }).sound(70, 'minecraft:block.end_portal.spawn', { volume: 0.8, pitch: 0.6 }).fadeToBlack(length - 16, 12, 6, 10)
  kit.show(scene)
  for (let t = 60; t < length; t += 2) kit.after(t, () => movieCommand(level, 'execute as @e[tag=denki_star_half] at @s run tp @s ~ ~-0.25 ~'))
  kit.after(length, () => { clearProps(level); startWaves(player) })
  player.server.scheduleInTicks(length + 20, () => { if (!fightRunning()) finalBusy = false })
}

function fightRunning() { return king != null || waves != null }

// 王の最期 → エンディング
function playKingEnd(player, at) {
  let level = player.level, kit = movieKit(player)
  let fx = player.x - at.x, fz = player.z - at.z, len = Math.max(0.5, Math.sqrt(fx * fx + fz * fz)), face = { x: fx / len, z: fz / len }
  let lines = ['「……静かだ。300年ぶりに、何も鳴っていない」', '「あの子にも、聞かせてやりたかった」'], each = 95, length = lines.length * each + 50
  protect(player, length + 800)
  clearProps(level)
  summonCaller(level, at, face, 1.1)
  movieCommand(level, 'kill @e[tag=denki_king_crystal]') // 結晶は割れて、人の姿に戻っている
  level.spawnParticles('minecraft:block{block_state:"minecraft:amethyst_block"}', true, at.x, at.y + 1.1, at.z, 0.4, 0.7, 0.4, 120, 0.1)
  let cam = { x: at.x + face.x * 3.4 + face.z * 0.8, y: at.y + 1.3, z: at.z + face.z * 3.4 - face.x * 0.8 }, eye = { x: at.x, y: at.y + 1.5, z: at.z }
  let scene = kit.scene('kubejs:king_end', length)
  for (let i = 0; i <= 4; i++) scene.getPath().addLookingAt(cam.x + face.x * i * 0.15, cam.y, cam.z + face.z * i * 0.15, eye.x, eye.y, eye.z)
  scene.fadeToWhite(0, 0, 4, 20).sound(2, 'minecraft:block.amethyst_cluster.break', { volume: 1.0, pitch: 0.6 }).fadeToBlack(length - 18, 14, 6, 10)
  kit.show(scene)
  lines.forEach((line, i) => visitLine(kit, level, line, 28 + i * each, cam, eye))
  player.server.scheduleInTicks(length, () => playEnding(player.server, player.username, 'break'))
}

// 星が落ちる → エンディング
function playStarFall(player) {
  let level = player.level, kit = movieKit(player), top = towerTop(player.server), length = 130
  let a = Math.atan2(player.z - top.z, player.x - top.x)
  // カメラの向こう側の空から、地平線へ落ちていく
  let cam = { x: top.x + Math.cos(a) * 26, y: top.y + 6, z: top.z + Math.sin(a) * 26 }
  let point = t => ({ x: top.x - Math.cos(a) * (20 + 50 * t), y: Math.min(top.y + 100, 305) - (Math.min(top.y + 100, 305) - top.y + 6) * t * t, z: top.z - Math.sin(a) * (20 + 50 * t) })
  protect(player, length + 800)
  clearProps(level)
  SKY_STAR.forEach(r => summonRock(level, point(0), r[0], r[1], r[2], r[3], 'denki_star_half'))
  let scene = kit.scene('kubejs:star_fall', length)
  for (let i = 0; i <= 8; i++) { let p = point(Math.min(1, i / 7)); scene.getPath().addLookingAt(cam.x, cam.y, cam.z, p.x, p.y, p.z) }
  scene.fadeToBlack(0, 0, 4, 12).sound(6, 'minecraft:item.elytra.flying', { volume: 0.8, pitch: 0.5 }).fadeToWhite(108, 4, 10, 8).sound(108, 'minecraft:entity.generic.explode', { volume: 1.0, pitch: 0.4 }).sound(110, 'minecraft:entity.lightning_bolt.thunder', { volume: 1.0, pitch: 0.4 })
  kit.show(scene)
  for (let t = 1; t < 112; t++) fallStep(kit, level, point, t / 112, t)
  player.server.scheduleInTicks(length, () => playEnding(player.server, player.username, 'call'))
}
function fallStep(kit, level, point, part, t) {
  kit.after(t, () => {
    let p = point(part)
    movieCommand(level, 'execute as @e[tag=denki_star_half] run tp @s ' + p.x.toFixed(2) + ' ' + p.y.toFixed(2) + ' ' + p.z.toFixed(2))
    level.spawnParticles('minecraft:flame', true, p.x, p.y + 5, p.z, 2, 2, 2, 16, 0.05)
  })
}

// 塔から空へ昇りながら、その後を語る。結末はここで必ず決まる(ムービーを飛ばしても同じ)
function playEnding(server, name, ending) {
  let player = server.getPlayerList().getPlayerByName(name)
  server.persistentData.putString(ENDING, ending)
  server.persistentData.putDouble(TOWER_ENERGY, 0)
  setInlet(server, 0)
  if (player == null) { finalBusy = false; return } // 抜けていても、次に入ったときに渡す
  let level = server.overworld(), kit = movieKit(player), top = towerTop(server)
  let lines = ending == 'break' ? FINAL_LINES.breakEnd : FINAL_LINES.callEnd, each = 92, length = lines.length * each + 60
  let a = Math.atan2(player.z - top.z, player.x - top.x)
  protect(player, length + 60)
  clearProps(level)
  let scene = kit.scene('kubejs:ending_' + ending, length)
  // 字幕がずれないよう、カメラは動かさず、向きだけ空へ上げていく
  let cam = { x: top.x + Math.cos(a) * 24, y: top.y + 5, z: top.z + Math.sin(a) * 24 }
  let look = t => ({ x: top.x, y: top.y - 4 + 26 * t, z: top.z })
  for (let i = 0; i <= 8; i++) { let l = look(i / 8); scene.getPath().addLookingAt(cam.x, cam.y, cam.z, l.x, l.y, l.z) }
  scene.fadeToBlack(0, 0, 10, 30).sound(10, 'minecraft:music_disc.otherside', { volume: 0.5, pitch: 0.8 }).fadeToBlack(length - 24, 18, 8, 16)
  kit.show(scene)
  lines.forEach((line, i) => visitLine(kit, level, line, 36 + i * each, cam, look((36 + i * each + each / 2) / length)))
  server.scheduleInTicks(length + 5, () => {
    clearProps(level)
    server.runCommandSilent('stopsound ' + name + ' * minecraft:music_disc.otherside')
    finalBusy = false
    let now = server.getPlayerList().getPlayerByName(name)
    if (now != null) finishStory(now)
  })
}
function finishStory(player) {
  let ending = finalEnding(player.server)
  if (ending == '' || player.persistentData.getBoolean('kubejs_ending_given')) return
  player.persistentData.putBoolean('kubejs_ending_given', true)
  grantGate(player, 'route_chosen')
  grantGate(player, 'ending_' + ending)
  grantGate(player, 'ending')
  player.give(Item.of('kubejs:star_heart', 4))
  player.tell(Text.translate('message.kubejs.after_' + ending).gold())
}
PlayerEvents.loggedIn(event => { if (!finalBusy) finishStory(event.player) })
ServerEvents.loaded(event => { finalBusy = false })

ServerEvents.commandRegistry(event => {
  let add = (name, level, run) => event.register(event.commands.literal(name).requires(source => source.hasPermission(level)).executes(context => {
    run(context.source.getPlayerOrException())
    return 1
  }))
  // 選択肢を押したときに使う。条件を満たさなければ何も起きない
  add('denki_break', 0, player => confirmRoute(player, 'break'))
  add('denki_call', 0, player => confirmRoute(player, 'call'))
  add('denki_break_yes', 0, player => takeRoute(player, 'break'))
  add('denki_call_yes', 0, player => takeRoute(player, 'call'))
  // 試すための命令(チートありのときだけ): 選ぶ前に戻す
  add('denki_reset_final', 2, player => {
    let data = player.server.persistentData
    data.remove(ROUTE); data.remove(ENDING)
    player.persistentData.remove('kubejs_ending_given')
    data.putDouble(TOWER_ENERGY, global.STAR_TOWER_COST)
    endFight(player.server)
    finalBusy = false
    player.tell('選ぶ前に戻し、塔を満タンにしました')
  })
})
