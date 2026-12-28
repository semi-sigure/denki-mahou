// 深いほど手掘りが遅くなる(地上世界のみ)
// 対象ブロックは kubejs/data/kubejs/tags/block/hard_at_depth.json
const $BreakSpeed = Java.loadClass('net.neoforged.neoforge.event.entity.player.PlayerEvent$BreakSpeed')
const $TagKey = Java.loadClass('net.minecraft.tags.TagKey')
const $Registries = Java.loadClass('net.minecraft.core.registries.Registries')

// is()は候補が複数あって落ちるため、TagKey版を名指しで呼ぶ
const IS_TAG = 'is(net.minecraft.tags.TagKey)'
const HARD_AT_DEPTH = $TagKey.create($Registries.BLOCK, 'kubejs:hard_at_depth')

// 調整はここ: 高さ below より下なら、掘る時間が times 倍(下の行ほど深い)
const DEPTH_STEPS = [
  { below: 16, times: 3 },
  { below: 0, times: 20 },
  { below: -32, times: 50 }
]

NativeEvents.onEvent($BreakSpeed, event => {
  let pos = event.getPosition()
  if (!pos.isPresent()) return
  if (!event.getEntity().level.isOverworld()) return
  if (!event.getState()[IS_TAG](HARD_AT_DEPTH)) return

  let y = pos.get().getY()
  let times = 1
  for (let step of DEPTH_STEPS) {
    if (y < step.below) times = step.times
  }
  if (times > 1) event.setNewSpeed(event.getNewSpeed() / times)
})
