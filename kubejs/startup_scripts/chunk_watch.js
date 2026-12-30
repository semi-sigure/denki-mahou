// 初めて生成された地上のチャンクを書きためる(隕石を置く meteor_movie.js が毎tick読み出す)
const $ChunkLoad = Java.loadClass('net.neoforged.neoforge.event.level.ChunkEvent$Load')
const $ChunkQueue = Java.loadClass('java.util.concurrent.ConcurrentLinkedQueue')
global.newChunks = new $ChunkQueue()
NativeEvents.onEvent($ChunkLoad, event => {
  if (!event.isNewChunk() || event.getLevel().isClientSide() || !event.getLevel().isOverworld()) return
  let pos = event.getChunk().getPos()
  global.newChunks.add(pos.x + ',' + pos.z)
})
