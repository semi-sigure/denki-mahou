// マナ = 持っている電池の残量。電池がなければマナ0で、魔法は使えない
const $SpellRegistry = Java.loadClass('io.redspace.ironsspellbooks.api.registry.SpellRegistry')
const $SpellUtils = Java.loadClass('io.redspace.ironsspellbooks.api.util.Utils')
const BATTERY_ID = 'kubejs:crude_battery'
let syncingMana = false

function batterySlots(player) {
  let inv = player.getInventory()
  let slots = []
  for (let i = 0; i < inv.getContainerSize(); i++) {
    let stack = inv.getItem(i)
    if (stack.id == BATTERY_ID) slots.push(stack)
  }
  return slots
}

function totalCharge(player) {
  let sum = 0
  for (let stack of batterySlots(player)) sum += stack.getMaxDamage() - stack.getDamageValue()
  return sum
}

// 減りかけの電池から順に使い、空になったら消える
function drainBatteries(player, amount) {
  let left = Math.ceil(amount)
  let slots = batterySlots(player)
  slots.sort((a, b) => b.getDamageValue() - a.getDamageValue())
  for (let stack of slots) {
    if (left <= 0) break
    let charge = stack.getMaxDamage() - stack.getDamageValue()
    if (left >= charge) {
      stack.shrink(1)
      left -= charge
    } else {
      stack.setDamageValue(stack.getDamageValue() + left)
      left = 0
    }
  }
}

function manaFromCharge(player) {
  return Math.min(totalCharge(player), player.getAttributeValue('irons_spellbooks:max_mana'))
}

ISSEvents.changeMana(event => {
  if (syncingMana) return
  let player = event.player
  // 魔法で減ったぶんを電池から引く。自然回復は電池の残量までに置き換える
  if (event.newMana < event.oldMana) drainBatteries(player, event.oldMana - event.newMana)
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
  if (player.isCreative()) return true
  if (!source.consumesMana() && !isScroll(source)) return true
  if (player.magicData.getPlayerRecasts().hasRecastForSpell(spellId)) return true
  let spell = $SpellRegistry['getSpell(java.lang.String)'](spellId)
  return totalCharge(player) >= spell.getManaCost(spellLevel)
}

// 巻物は本来マナ不要だが、このmodpackでは電池が要る
function isScroll(source) {
  return String(source) == 'SCROLL'
}

ISSEvents.spellOnCast(event => {
  if (isScroll(event.castSource) && !event.player.isCreative()) drainBatteries(event.player, event.manaCost)
})

function stopUnpaidCast(player) {
  let magic = player.magicData
  if (!magic.isCasting()) return
  if (canPay(player, magic.getCastingSpellId(), magic.getCastingSpellLevel(), magic.getCastSource())) return
  $SpellUtils['serverSideCancelCast(net.minecraft.server.level.ServerPlayer)'](player)
}

ISSEvents.spellPreCast('minecraft:player', event => {
  if (!canPay(event.entity, event.spellId, event.spellLevel, event.castSource)) event.cancel()
})

ItemEvents.dropped(BATTERY_ID, event => stopUnpaidCast(event.player))
