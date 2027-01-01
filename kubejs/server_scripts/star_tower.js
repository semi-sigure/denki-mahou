// 星の塔。電気をためるのは核だけ。積む順番は、核 → コイル8段 → 先端
const $TowerInt = Java.loadClass('net.minecraft.nbt.IntTag')
const TOWER = { coils: 8 }
const TOWER_ENERGY = 'kubejs_star_tower_energy'
const TOWER_POS = 'kubejs_star_tower_pos'

function towerEnergy(server) { return server.persistentData.getDouble(TOWER_ENERGY) }
function setInlet(server, amount) { global.starTowerInlet.deserializeNBT(server.registryAccess(), $TowerInt.valueOf(amount)) }

// 足りない所を返す。完成していれば空の文字
function towerMissing(level, x, y, z) {
  for (let i = 1; i <= TOWER.coils; i++) if (level.getBlock(x, y + i, z).id != 'kubejs:star_coil') return 'coil:' + i
  if (level.getBlock(x, y + TOWER.coils + 1, z).id != 'kubejs:star_tower_tip') return 'tip'
  if (level.getHeight($Heightmap.MOTION_BLOCKING, x, z) > y + TOWER.coils + 2) return 'sky'
  return ''
}
function towerReady(server) {
  let data = server.persistentData
  if (!data.contains(TOWER_POS) || towerEnergy(server) < global.STAR_TOWER_COST) return false
  let p = data.getIntArray(TOWER_POS)
  return server.overworld().hasChunk(p[0] >> 4, p[2] >> 4) && server.overworld().getBlock(p[0], p[1], p[2]).id == 'kubejs:star_tower_core' && towerMissing(server.overworld(), p[0], p[1], p[2]) == ''
}

ServerEvents.loaded(event => setInlet(event.server, 0))
ServerEvents.tick(event => {
  let server = event.server, got = global.starTowerInlet.getEnergyStored()
  let have = towerEnergy(server)
  // 満タンになったら受け口を空けないので、それ以上は電気を吸わない
  if (got > 0 && have < global.STAR_TOWER_COST) {
    have = Math.min(global.STAR_TOWER_COST, have + got)
    server.persistentData.putDouble(TOWER_ENERGY, have)
    setInlet(server, have >= global.STAR_TOWER_COST ? global.starTowerInlet.getMaxEnergyStored() : 0)
  }
  if (have >= global.STAR_TOWER_COST && global.starTowerInlet.getEnergyStored() == 0) setInlet(server, global.starTowerInlet.getMaxEnergyStored())
  if (server.tickCount % 20 != 0 || !towerReady(server)) return
  let p = server.persistentData.getIntArray(TOWER_POS), level = server.overworld()
  for (let h = 0; h < 5; h++) level.spawnParticles('minecraft:end_rod', true, p[0] + 0.5, p[1] + TOWER.coils + 3 + h * 6, p[2] + 0.5, 0.08, 2.5, 0.08, 10, 0.01)
  server.getPlayers().forEach(player => {
    if (!player.level.isOverworld() || player.distanceToSqr(p[0], p[1], p[2]) > 4096 || player.persistentData.getBoolean('kubejs_tower_ready')) return
    player.persistentData.putBoolean('kubejs_tower_ready', true)
    server.runCommandSilent('advancement grant ' + player.username + ' only kubejs:tower_ready')
    server.runCommandSilent('playsound minecraft:block.beacon.activate block ' + player.username + ' ~ ~ ~ 1 0.6')
    player.tell(Text.translate('message.kubejs.tower_ready').lightPurple().italic())
  })
})

function useTower(player, level, pos) {
  let server = player.server
  if (!level.isOverworld()) return player.tell(Text.translate('message.kubejs.tower_world').gray())
  let miss = towerMissing(level, pos.getX(), pos.getY(), pos.getZ())
  if (miss.startsWith('coil')) player.tell(Text.translate('message.kubejs.tower_coil', miss.split(':')[1]).gold())
  else if (miss == 'tip') player.tell(Text.translate('message.kubejs.tower_tip').gold())
  else if (miss == 'sky') player.tell(Text.translate('message.kubejs.tower_sky').gold())
  else server.persistentData.putIntArray(TOWER_POS, [pos.getX(), pos.getY(), pos.getZ()])
  player.tell(Text.translate('message.kubejs.tower_charge', (Math.floor(towerEnergy(server) / 10000000) / 10).toFixed(1), String(global.STAR_TOWER_COST / 100000000)).aqua())
  if (miss == '') askRoute(player)
}
BlockEvents.rightClicked('kubejs:star_tower_core', event => {
  if (event.hand != 'MAIN_HAND') return
  useTower(event.player, event.level, event.block.pos)
  event.cancel() // ここで処理が終わるので、必ず最後に書く
})

// 竜を倒すと鱗が手に入る(star_caller.js から呼ぶ)
function giveScales(player) { player.give(Item.of('kubejs:dragon_scale', 8)) }

ServerEvents.commandRegistry(event => {
  event.register(event.commands.literal('denki_tower').requires(source => source.hasPermission(2)).executes(context => {
    let player = context.source.getPlayerOrException()
    player.server.persistentData.putDouble(TOWER_ENERGY, global.STAR_TOWER_COST)
    player.tell('星の塔を満タンにしました')
    return 1
  }))
})
