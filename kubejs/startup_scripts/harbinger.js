// The Harbingerは、ネザースターではなく起動核で目覚める
const $EntityInteract = Java.loadClass('net.neoforged.neoforge.event.entity.player.PlayerInteractEvent$EntityInteract')
const $InteractionResult = Java.loadClass('net.minecraft.world.InteractionResult')
const $GlobalPos = Java.loadClass('net.minecraft.core.GlobalPos')

NativeEvents.onEvent($EntityInteract, event => {
  let boss = event.getTarget()
  if (String(boss.type) != 'cataclysm:the_harbinger') return
  let stack = event.getItemStack()
  let core = stack.id == 'kubejs:awakening_core'
  if (!core && stack.id != 'minecraft:nether_star') return
  event.setCanceled(true)
  event.setCancellationResult($InteractionResult.SUCCESS)
  if (event.getLevel().isClientSide() || boss.getIsAct()) return
  let player = event.getEntity()
  if (!core) {
    player.displayClientMessage(Component.translate('message.kubejs.harbinger_asleep'), true)
    return
  }
  if (!player.isCreative()) stack.shrink(1)
  boss.setIsAct(true)
  boss.setHomePos($GlobalPos.of(boss.level.dimension, boss.blockPosition()))
  boss.setHealth(boss.getMaxHealth())
})
