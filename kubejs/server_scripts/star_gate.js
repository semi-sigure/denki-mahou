// 星の門: 満タンにして右クリックすると、エンドの竜の島へ飛ぶ。30分の間は、何度でも行き来できる
const $IntTag = Java.loadClass('net.minecraft.nbt.IntTag')
const $DragonConfig = Java.loadClass('com.brandon3055.draconicevolution.DEConfig')
const GATE = {
  open: 36000,       // 開いている時間(tick)
  charge: 100,       // 右クリックしてから飛ぶまで
  far: 120, near: 40 // 島の中心から、着く場所までの距離(遠いほうから足場を探す)
}
const GATE_ENERGY = 'kubejs_star_gate_energy'
const GATE_UNTIL = 'kubejs_star_gate_until'
const GATE_HOME = 'kubejs_star_gate_home'
const GATE_LANDING = 'kubejs_star_gate_landing'
let gateBusy = false

function setGateEnergy(server, amount) {
  global.starGateEnergy.deserializeNBT(server.registryAccess(), $IntTag.valueOf(amount))
}
ServerEvents.loaded(event => setGateEnergy(event.server, event.server.persistentData.getInt(GATE_ENERGY)))
ServerEvents.tick(event => {
  if (event.server.tickCount % 20 != 0) return
  let now = global.starGateEnergy.getEnergyStored()
  if (event.server.persistentData.getInt(GATE_ENERGY) != now) event.server.persistentData.putInt(GATE_ENERGY, now)
})

// 竜の島の中心。原点にいちばん近い島を使う
function starIsland() { return { x: Number($DragonConfig.chaosIslandSeparation), y: Number($DragonConfig.chaosIslandYPosition), z: 0 } }

// 島の端に足場と帰りの門を用意する。2回目からは同じ場所
function prepareLanding(server) {
  let end = server.getLevel('minecraft:the_end'), data = server.persistentData
  let c = starIsland(), x, y, z = c.z
  if (data.contains(GATE_LANDING)) {
    let p = data.getIntArray(GATE_LANDING)
    x = p[0]; y = p[1]; z = p[2]
  } else {
    for (let d = GATE.far; d >= GATE.near; d -= 8) {
      x = c.x - d
      end.getChunk(x >> 4, z >> 4)
      y = surfaceY(end, x, z)
      if (y > c.y - 30 && y < c.y + 40) break
    }
    if (y < c.y - 30 || y > c.y + 40) y = c.y
    data.putIntArray(GATE_LANDING, [x, y, z])
  }
  for (let dx = -3; dx <= 3; dx++) for (let dz = -3; dz <= 3; dz++) {
    end.getBlock(x + dx, y - 1, z + dz).set(Math.abs(dx) == 3 || Math.abs(dz) == 3 ? 'minecraft:purpur_block' : 'minecraft:end_stone_bricks')
    for (let h = 0; h < 4; h++) end.getBlock(x + dx, y + h, z + dz).set('minecraft:air')
  }
  end.getBlock(x - 2, y, z).set('kubejs:star_gate_return')
  return { x: x + 0.5, y: y, z: z + 0.5 }
}

function gateSparkle(level, pos, ticks) {
  for (let t = 0; t < ticks; t += 5) level.server.scheduleInTicks(t, () => {
    level.spawnParticles('minecraft:reverse_portal', true, pos.x + 0.5, pos.y + 1.5, pos.z + 0.5, 0.8, 1.2, 0.8, 40, 0.05)
    level.spawnParticles('minecraft:end_rod', true, pos.x + 0.5, pos.y + 1, pos.z + 0.5, 0.5, 1, 0.5, 6, 0.06)
  })
}

function grantGate(player, name) { player.server.runCommandSilent('advancement grant ' + player.username + ' only kubejs:' + name) }

function goToIsland(player, pos) {
  let server = player.server, name = player.username
  server.persistentData.putIntArray(GATE_HOME, [Math.floor(player.x), Math.floor(player.y), Math.floor(player.z)])
  server.persistentData.putString(GATE_HOME + '_level', String(player.level.dimension))
  let to = prepareLanding(server)
  gateBusy = true
  gateSparkle(player.level, pos, GATE.charge)
  server.runCommandSilent('playsound minecraft:block.end_portal.spawn block ' + name + ' ~ ~ ~ 0.7 0.7')
  server.scheduleInTicks(GATE.charge, () => {
    gateBusy = false
    let now = server.getPlayerList().getPlayerByName(name)
    if (now == null || !now.isAlive()) return
    server.runCommandSilent('execute in minecraft:the_end run tp ' + name + ' ' + to.x + ' ' + to.y + ' ' + to.z + ' -90 0')
    server.runCommandSilent('execute at ' + name + ' run playsound minecraft:entity.enderman.teleport player ' + name + ' ~ ~ ~ 1 0.6')
    now.tell(Text.translate('message.kubejs.gate_arrive').lightPurple().italic())
    grantGate(now, 'star_voyage')
  })
}

BlockEvents.rightClicked('kubejs:star_gate', event => {
  if (event.hand != 'MAIN_HAND') return
  let player = event.player, server = event.server, data = server.persistentData
  if (gateBusy) return event.cancel()
  if (String(event.level.dimension) == 'minecraft:the_end') {
    player.tell(Text.translate('message.kubejs.gate_wrong').gray())
    return event.cancel()
  }
  let now = Number(server.overworld().getLevelData().getGameTime())
  if (now >= data.getLong(GATE_UNTIL)) {
    let have = global.starGateEnergy.getEnergyStored()
    if (have < global.STAR_GATE_COST) {
      player.tell(Text.translate('message.kubejs.gate_charge', String(Math.floor(have / 1000000)), String(global.STAR_GATE_COST / 1000000)).aqua())
      return event.cancel()
    }
    setGateEnergy(server, 0)
    data.putInt(GATE_ENERGY, 0)
    data.putLong(GATE_UNTIL, now + GATE.open)
    player.tell(Text.translate('message.kubejs.gate_open', String(GATE.open / 1200)).lightPurple())
  }
  goToIsland(player, event.block.pos)
  event.cancel()
})

BlockEvents.rightClicked('kubejs:star_gate_return', event => {
  if (event.hand != 'MAIN_HAND') return
  let data = event.server.persistentData, name = event.player.username
  if (data.contains(GATE_HOME)) {
    let p = data.getIntArray(GATE_HOME)
    event.server.runCommandSilent('execute in ' + data.getString(GATE_HOME + '_level') + ' run tp ' + name + ' ' + (p[0] + 0.5) + ' ' + p[1] + ' ' + (p[2] + 0.5))
    event.server.runCommandSilent('execute at ' + name + ' run playsound minecraft:entity.enderman.teleport player ' + name + ' ~ ~ ~ 1 0.9')
  }
  event.cancel()
})
