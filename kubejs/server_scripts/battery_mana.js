// マナ = 持っている電池の残量。電池がなければマナ0で、魔法は使えない
const $SpellRegistry = Java.loadClass('io.redspace.ironsspellbooks.api.registry.SpellRegistry')
const $SpellUtils = Java.loadClass('io.redspace.ironsspellbooks.api.util.Utils')
const BATTERY_ID = 'kubejs:crude_battery'
let syncingMana = false

// 6章の結末で変わること(final_choice.js)
// break: 電池の魔導書が広まり、電池の減りが半分になる / call: 器が鳴りだし、電池なしでもマナが回復する
const ENDING = 'kubejs_ending'
const SEALED = 'kubejs_mana_sealed_until' // 王の声でマナを封じられている間
const ENDING_RULES = { breakCost: 0.5, callRegen: 0.05 }
function endingOf(player) { return String(player.server.persistentData.getString(ENDING)) }
function isSealed(player) { return player.persistentData.getLong(SEALED) > player.level.getLevelData().getGameTime() }
// いま使えるマナ。星が落ちた後は電池がいらない
function spendable(player) {
  if (isSealed(player)) return 0
  return endingOf(player) == 'call' ? player.magicData.getMana() : totalCharge(player)
}

// 手持ちの電池。充電式を先に、同じ種類では残りの少ない順に使う
function batterySlots(player) {
  let inv = player.getInventory()
  let slots = []
  for (let i = 0; i < inv.getContainerSize(); i++) {
    let stack = inv.getItem(i)
    if (stack.id == BATTERY_ID) slots.push({ stack: stack, rechargeable: false, charge: stack.getMaxDamage() - stack.getDamageValue() })
    else if (global.rechargeMana(stack) > 0) slots.push({ stack: stack, rechargeable: true, charge: global.rechargeMana(stack) })
  }
  slots.sort((a, b) => a.rechargeable == b.rechargeable ? a.charge - b.charge : a.rechargeable ? -1 : 1)
  return slots
}

function totalCharge(player) {
  let sum = 0
  for (let slot of batterySlots(player)) sum += slot.charge
  return sum
}

// 使い切りの電池は空になったら消える。充電式は空のまま残る
function drainBatteries(player, amount) {
  let left = Math.ceil(amount)
  for (let slot of batterySlots(player)) {
    if (left <= 0) break
    let use = Math.min(left, slot.charge)
    if (slot.rechargeable) global.rechargeDrain(slot.stack, use)
    else if (use >= slot.charge) slot.stack.shrink(1)
    else slot.stack.setDamageValue(slot.stack.getDamageValue() + use)
    left -= use
  }
}

function manaFromCharge(player) {
  if (isSealed(player)) return 0
  if (endingOf(player) == 'call') return player.getAttributeValue('irons_spellbooks:max_mana')
  return Math.min(totalCharge(player), player.getAttributeValue('irons_spellbooks:max_mana'))
}

ISSEvents.changeMana(event => {
  if (syncingMana) return
  let player = event.player
  if (endingOf(player) == 'call') {
    if (isSealed(player)) event.setNewMana(0)
    else if (event.newMana > event.oldMana) event.setNewMana(Math.min(manaFromCharge(player), event.oldMana + manaFromCharge(player) * ENDING_RULES.callRegen))
    return
  }
  // 魔法で減ったぶんを電池から引く。自然回復は電池の残量までに置き換える
  if (event.newMana < event.oldMana) drainBatteries(player, (event.oldMana - event.newMana) * (endingOf(player) == 'break' ? ENDING_RULES.breakCost : 1))
  event.setNewMana(manaFromCharge(player))
})

// マナが満タンの間は変化イベントが起きないので、電池を捨てたときのために定期確認して減らす
// 増やすのは自然回復に任せる(ここで満タンにすると、画面のマナ表示が0のまま更新されない)
PlayerEvents.tick(event => {
  let player = event.player
  stopUnpaidCast(player)
  if (player.tickCount % 5 != 0) return
  let target = manaFromCharge(player)
  if (player.magicData.getMana() <= target) return
  syncingMana = true
  try {
    player.magicData.setMana(target)
  } finally {
    syncingMana = false
  }
})

// マナの数字が0になるまでにはわずかな遅れがある。
// その間に撃てないよう、唱える瞬間と唱えている間は電池の残量を直接確かめる
function canPay(player, spellId, spellLevel, source) {
  // 巻物は使い切りなので、電池なしで使える(本来の仕様のまま)
  if (!source.consumesMana() || player.isCreative()) return true
  if (player.magicData.getPlayerRecasts().hasRecastForSpell(spellId)) return true
  let spell = $SpellRegistry['getSpell(java.lang.String)'](spellId)
  return spendable(player) >= spell.getManaCost(spellLevel)
}

function stopUnpaidCast(player) {
  let magic = player.magicData
  if (!magic.isCasting()) return
  if (canPay(player, magic.getCastingSpellId(), magic.getCastingSpellLevel(), magic.getCastSource())) return
  $SpellUtils['serverSideCancelCast(net.minecraft.server.level.ServerPlayer)'](player)
}

ISSEvents.spellPreCast('minecraft:player', event => {
  if (!canPay(event.entity, event.spellId, event.spellLevel, event.castSource)) event.cancel()
})

ItemEvents.dropped(event => stopUnpaidCast(event.player))
