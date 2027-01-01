// 星の番竜(Draconic EvolutionのChaos Guardian)の調整
// シールド・体力・結晶の守りの数字は config/brandon3055/DraconicEvolution.cfg
const $DragonDamage = Java.loadClass('net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent')
const $DragonSpell = Java.loadClass('io.redspace.ironsspellbooks.api.events.SpellOnCastEvent')
const $DragonEntity = Java.loadClass('com.brandon3055.draconicevolution.entity.guardian.DraconicGuardianEntity')
const $DragonCrystal = Java.loadClass('com.brandon3055.draconicevolution.entity.GuardianCrystalEntity')

// 竜の一撃の上限(ハート半分=1)。元は体当たりが150で、必ず即死する
const DRAGON_HIT_CAP = 12
// 雷の魔法を、狙いがこの角度のうちで撃つと、結晶の守りがはがれる(cosの値。0.99=約8度)
const CRYSTAL_AIM = 0.99
const CRYSTAL_RANGE = 160

NativeEvents.onEvent($DragonDamage, event => {
  if (!(event.getEntity().isPlayer())) return
  if (!(event.getSource().actual instanceof $DragonEntity)) return
  if (event.getAmount() > DRAGON_HIT_CAP) event.setAmount(DRAGON_HIT_CAP)
})

// 結晶は電気で鳴る。元は、竜自身の攻撃が当たった後の10秒しか壊せない
NativeEvents.onEvent($DragonSpell, event => {
  let player = event.getEntity()
  let level = player.level
  if (level.isClientSide() || String(event.getSchoolType().getId()) != 'irons_spellbooks:lightning') return
  let look = player.getLookAngle(), eye = player.getEyePosition()
  level.getEntitiesOfClass($DragonCrystal, player.getBoundingBox().inflate(CRYSTAL_RANGE)).forEach(crystal => {
    let dx = crystal.getX() - eye.x(), dy = crystal.getY() + 1 - eye.y(), dz = crystal.getZ() - eye.z()
    let far = Math.sqrt(dx * dx + dy * dy + dz * dz)
    if (far > 6 && (dx * look.x() + dy * look.y() + dz * look.z()) / far < CRYSTAL_AIM) return
    crystal.destabilize()
  })
})
