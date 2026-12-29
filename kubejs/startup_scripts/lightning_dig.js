// 魔法「轟雷穿」: 見ている面を3x3で掘る。レベル1ごとに奥行き+1
const $DigTagKey = Java.loadClass('net.minecraft.tags.TagKey')
const $DigRegistries = Java.loadClass('net.minecraft.core.registries.Registries')
const $DigBlockPos = Java.loadClass('net.minecraft.core.BlockPos')

// is()は候補が複数あって落ちるため、TagKey版を名指しで呼ぶ
const IS_DIG_TAG = 'is(net.minecraft.tags.TagKey)'
const DIGGABLE = $DigTagKey.create($DigRegistries.BLOCK, 'kubejs:lightning_diggable')
const DIG_RANGE = 8

function digTarget(entity) {
  let hit = entity.rayTrace(DIG_RANGE, false)
  if (hit.block == null) return null
  if (!hit.block.blockState[IS_DIG_TAG](DIGGABLE)) return null
  return hit
}

StartupEvents.registry('irons_spellbooks:spells', event => {
  event.create('lightning_dig')
    .setCastType('instant')
    .setSchool('irons_spellbooks:lightning')
    .setMinRarity('common')
    .setMaxLevel(3)
    .setCooldownSeconds(1)
    .setBaseManaCost(10)
    .setManaCostPerLevel(5)
    .setFinishSound('irons_spellbooks:cast.generic.lightning')
    // 掘れる石を見ていなければ発動しない(電気も減らない)
    .checkPreCastConditions(ctx => digTarget(ctx.entity) != null)
    .onCast(ctx => {
      let hit = digTarget(ctx.entity)
      if (hit == null) return
      let level = ctx.level
      // KubeJSではgetStepX/Y/ZがgetX/Y/Zに改名されている
      let fx = hit.facing.getX()
      let fy = hit.facing.getY()
      let fz = hit.facing.getZ()

      let broken = 0
      for (let depth = 0; depth < ctx.spellLevel; depth++) {
        for (let a = -1; a <= 1; a++) {
          for (let b = -1; b <= 1; b++) {
            // 当たった面に平行な3x3
            let dx = fx != 0 ? -fx * depth : a
            let dy = fy != 0 ? -fy * depth : (fx != 0 ? a : b)
            let dz = fz != 0 ? -fz * depth : b
            let pos = new $DigBlockPos(hit.block.x + dx, hit.block.y + dy, hit.block.z + dz)
            if (level.getBlockState(pos)[IS_DIG_TAG](DIGGABLE)) {
              if (level.destroyBlock(pos, true, ctx.entity)) broken++
            }
          }
        }
      }
      // クエストの達成判定に使う隠し進捗(kubejs/data/kubejs/advancement)
      if (broken > 0 && ctx.entity.isPlayer()) {
        ctx.entity.unlockAdvancement('kubejs:lightning_dig')
        if (hit.block.y < 0 && level.isOverworld()) ctx.entity.unlockAdvancement('kubejs:deep_lightning_dig')
      }
      level.spawnParticles('minecraft:electric_spark', true, hit.hitX, hit.hitY, hit.hitZ, 0.8, 0.8, 0.8, 40, 0.3)
    })
})
