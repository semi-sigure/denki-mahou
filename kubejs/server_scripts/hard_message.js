// 硬くなった石を手で掘ろうとしたら、画面下に理由を出す
const HARD_MESSAGE_WAIT = 60 // 同じ説明を出す間隔(tick)

BlockEvents.leftClicked(event => {
  let player = event.player
  if (player.isCreative() || player.isFake()) return
  let times = global.hardTimesAt(event.level, event.block.blockState, event.block.y)
  if (times == 1) return
  let now = event.level.getTime()
  if (now - player.persistentData.getLong('kubejs_hard_message') < HARD_MESSAGE_WAIT) return
  player.persistentData.putLong('kubejs_hard_message', now)
  // Y0より下は「魔法なら砕ける」まで伝える
  let key = times < 10 ? 'message.kubejs.hard' : 'message.kubejs.too_hard'
  player.displayClientMessage(Component.translatable(key, String(times)), true)
})
