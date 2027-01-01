// 共鳴した敵: 深層(Y0より下)の敵の一部が魔法を使う。轟雷穿を撃ち続けると、星鳴りに引き寄せられて現れる
const $WizardGoal = Java.loadClass('io.redspace.ironsspellbooks.entity.mobs.goals.WizardAttackGoal')
const $SpellList = Java.loadClass('java.util.ArrayList')

// 調整はここ
const RESONANCE = {
  baseChance: 0.2,      // 深層に湧いた敵が共鳴している割合
  chancePerShot: 0.015, // 1発撃つごとに増える割合
  shotsPerCall: 20,     // この回数を撃つと敵が寄ってくる(電池1個分)
  spellDamage: 0.4,     // 共鳴した敵の魔法の威力(1で本来の強さ)
  blastDamage: 0.18,    // 帯電クリーパーの爆発の威力(体力20なら至近距離でもぎりぎり耐える)
  waitMin: 80,          // 魔法を撃つ間隔(tick)
  waitMax: 140
}
const RESONANT = 'kubejs_resonant'
const CHECKED = 'kubejs_resonance_checked'
const SHOTS = 'kubejs_resonance_shots'
const RESONANT_TYPES = ['minecraft:zombie', 'minecraft:skeleton', 'minecraft:creeper']

function isDeep(entity) {
  return entity.level.isOverworld() && (entity.y < 0 || starFallen(entity))
}

// 星を呼び寄せた世界では、地上にも共鳴した敵が出る
function starFallen(entity) { return String(entity.level.server.persistentData.getString('kubejs_ending')) == 'call' }

// WarlockAttackGoal(近接もする行動)は、ゾンビにない能力値を読んでゲームが落ちるので使わない
function giveSpell(entity, spellId) {
  let goal = new $WizardGoal(entity, 1.0, RESONANCE.waitMin, RESONANCE.waitMax)
  let attack = new $SpellList()
  attack.add($SpellRegistry['getSpell(java.lang.String)'](spellId))
  let none = new $SpellList()
  goal.setSpells(attack, none, none, none)
  goal.setSpellQuality(0, 0) // いつも一番低いレベルで撃つ
  entity.goalSelector.addGoal(0, goal)
}

// 行動は保存されないので、読み込み直すたびに付け直す
function makeResonant(entity) {
  let type = String(entity.type)
  entity.addTag(RESONANT)
  entity.setCustomName(Component.translatable('entity.kubejs.resonant', Component.translatable('entity.' + type.replace(':', '.'))))
  if (type == 'minecraft:zombie') {
    giveSpell(entity, 'irons_spellbooks:electrocute')
  } else if (type == 'minecraft:skeleton') {
    giveSpell(entity, 'irons_spellbooks:lightning_lance')
  } else if (type == 'minecraft:creeper') {
    entity.mergeNbt({ powered: true })
  }
}

EntityEvents.spawned(event => {
  let entity = event.entity
  if (!RESONANT_TYPES.includes(String(entity.type))) return
  if (entity.tags.contains(RESONANT)) return makeResonant(entity)
  if (entity.tags.contains(CHECKED) || !isDeep(entity)) return
  entity.addTag(CHECKED)
  let player = entity.level.getNearestPlayer(entity, 128)
  let shots = player == null ? 0 : player.persistentData.getInt(SHOTS)
  if (Math.random() < RESONANCE.baseChance + shots * RESONANCE.chancePerShot) makeResonant(entity)
})

// 足場があって2マス空いている場所を、近すぎない範囲から探す
function findSpot(player) {
  let level = player.level
  for (let i = 0; i < 80; i++) {
    let x = Math.floor(player.x) + Math.floor(Math.random() * 21) - 10
    let z = Math.floor(player.z) + Math.floor(Math.random() * 21) - 10
    let y = Math.floor(player.y) + Math.floor(Math.random() * 7) - 3
    if (Math.abs(x - player.x) + Math.abs(z - player.z) < 4) continue
    let feet = level.getBlock(x, y, z)
    if (feet.blockState.isAir() && feet.up.blockState.isAir() && feet.down.blockState.isSolid()) return feet
  }
  return null
}

ISSEvents.spellOnCast(event => {
  let player = event.player
  if (String(event.spellId) != 'kubejs:lightning_dig' || !isDeep(player) || player.y >= 0) return
  let shots = player.persistentData.getInt(SHOTS) + 1
  if (shots >= RESONANCE.shotsPerCall && String(player.level.getDifficulty()) != 'PEACEFUL') {
    // 立てる場所がなければ、次の1発でもう一度探す
    let spot = findSpot(player)
    if (spot != null) {
      let type = RESONANT_TYPES[Math.floor(Math.random() * RESONANT_TYPES.length)]
      let entity = player.level.createEntity(type)
      entity.setPosition(spot.x + 0.5, spot.y, spot.z + 0.5)
      entity.addTag(RESONANT)
      entity.spawn()
      entity.setTarget(player)
      player.displayClientMessage(Component.translatable('message.kubejs.resonance'), true)
      shots = 0
    }
  }
  player.persistentData.putInt(SHOTS, Math.min(shots, RESONANCE.shotsPerCall))
})

EntityEvents.beforeHurt(event => {
  let attacker = event.source.actual
  if (attacker == null || !attacker.tags.contains(RESONANT)) return
  // 素手の攻撃は普通の敵と同じ。魔法と爆発だけ弱める
  let type = String(event.source.getType())
  if (type == 'mob' || type == 'arrow') return
  event.damage = event.damage * (type.startsWith('explosion') ? RESONANCE.blastDamage : RESONANCE.spellDamage)
})

// 改造の素材は、プレイヤーが倒したときだけ落とす(放置で集まらないように)
const RESONANT_PARTS = {
  'minecraft:zombie': { item: 'kubejs:resonant_nerve', chance: 0.5 },
  'minecraft:skeleton': { item: 'kubejs:resonant_bone', chance: 0.5 },
  'minecraft:creeper': { item: 'kubejs:charged_organ', chance: 1 }
}

EntityEvents.drops(event => {
  if (!event.entity.tags.contains(RESONANT)) return
  event.addDrop('kubejs:resonant_crystal')
  let killer = event.source.actual
  let part = RESONANT_PARTS[String(event.entity.type)]
  if (killer != null && killer.isPlayer() && part && Math.random() < part.chance) event.addDrop(part.item)
})

// 見分けられるように火花を出す
ServerEvents.tick(event => {
  if (event.server.tickCount % 10 != 0) return
  event.server.players.forEach(player => {
    player.level.getEntitiesWithin(player.boundingBox.inflate(32)).forEach(entity => {
      if (!entity.tags.contains(RESONANT)) return
      player.level.spawnParticles('minecraft:electric_spark', true, entity.x, entity.y + 1, entity.z, 0.3, 0.6, 0.3, 4, 0.05)
    })
  })
})
