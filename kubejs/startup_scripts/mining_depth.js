// 深いほど手掘りが遅くなる(地上世界のみ)。機械や爆発で掘る抜け道も塞ぐ
// 対象ブロックは kubejs/data/kubejs/tags/block/hard_at_depth.json
const $BreakSpeed = Java.loadClass('net.neoforged.neoforge.event.entity.player.PlayerEvent$BreakSpeed')
const $Detonate = Java.loadClass('net.neoforged.neoforge.event.level.ExplosionEvent$Detonate')
const $MobBreak = Java.loadClass('net.neoforged.neoforge.event.entity.living.LivingDestroyBlockEvent')
const $FakePlayer = Java.loadClass('net.neoforged.neoforge.common.util.FakePlayer')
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

// 深い場所でも硬い石を壊せる爆発。TNTは雷のルーンで作る(recipes.js)
const DEEP_BOMBS = ['minecraft:tnt', 'minecraft:tnt_minecart']

// 掘る時間の倍率。硬くならない場所やブロックなら1
function timesAt(level, state, y) {
  if (!level.isOverworld()) return 1
  if (!state[IS_TAG](HARD_AT_DEPTH)) return 1
  let times = 1
  for (let step of DEPTH_STEPS) {
    if (y < step.below) times = step.times
  }
  return times
}

// 硬い石の説明(hard_message.js)でも使う
global.hardTimesAt = timesAt

NativeEvents.onEvent($BreakSpeed, event => {
  let pos = event.getPosition()
  if (!pos.isPresent()) return
  let player = event.getEntity()
  let times = timesAt(player.level, event.getState(), pos.get().getY())
  if (times == 1) return
  // デプロイヤーなどの機械は、硬い石をまったく掘れない
  event.setNewSpeed(player instanceof $FakePlayer ? 0 : event.getNewSpeed() / times)
})

// クリーパーなど、TNT以外の爆発では硬い石は壊れない
NativeEvents.onEvent($Detonate, event => {
  let source = event.getExplosion().getDirectSourceEntity()
  if (source != null && DEEP_BOMBS.includes(String(source.type))) return
  let level = event.getLevel()
  event.getAffectedBlocks().removeIf(pos => timesAt(level, level.getBlockState(pos), pos.getY()) > 1)
})

// ウィザーなどの体当たりでも壊れない
NativeEvents.onEvent($MobBreak, event => {
  if (timesAt(event.getEntity().level, event.getState(), event.getPos().getY()) > 1) event.setCanceled(true)
})

// 物質砲や携帯レーザーのように、撃って壊す道具では硬い石は壊れない
const $BlockBreak = Java.loadClass('net.neoforged.neoforge.event.level.BlockEvent$BreakEvent')
const BLOCK_GUNS = ['ae2:matter_cannon', 'oritech:portable_laser']
NativeEvents.onEvent($BlockBreak, event => {
  let player = event.getPlayer()
  if (player == null || !BLOCK_GUNS.includes(String(player.getMainHandItem().id))) return
  if (timesAt(player.level, event.getState(), event.getPos().getY()) > 1) event.setCanceled(true)
})
