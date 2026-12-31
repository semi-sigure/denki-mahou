// 差出人のない手紙: 放電共鳴器に初めて電気が通ると、深層から響きが返り、その夜に手紙が届く
const LETTER_STAGE = 'kubejs_letter_stage' // 0=まだ 1=共鳴器を置いた 2=響きが返った 3=届いた
const LETTER_AT = 'kubejs_letter_at'
const LETTER_DAY = 'kubejs_letter_day'
const LETTER_TIME = 'kubejs_letter_time'
const LETTER_PAGES = [
  '才能のない、工房の主へ。\\\\n\\\\n昨日の響きを、聞いただろう。\\\\n\\\\nあれは、深層の墓所から返ってきたものだ。',
  '300年前に死に損ねた王が、今も結晶とともに鳴り続けている。\\\\n\\\\n深層で怪物が増えるのは、その響きのせいだ。',
  '私は、あれに近づけない。\\\\n才能のある者は、誰もだ。\\\\n\\\\nだが、お前なら止められる。\\\\n\\\\n鳴りやまない結晶を、持ち帰れ。\\\\nお前の器は、広がる。'
]

// 本を渡す(engineer_note.jsでも使う)
function giveBook(player, title, author, pages) {
  let text = pages.map(page => "'{\"text\":\"" + page + "\"}'").join(',')
  player.server.runCommandSilent('give ' + player.username + ' minecraft:written_book[written_book_content={title:"' + title + '",author:"' + author + '",pages:[' + text + ']}]')
}

BlockEvents.placed('enigmaticunity:dim_source_producer', event => {
  let data = event.server.persistentData
  if (data.getInt(LETTER_STAGE) > 1 || !event.level.isOverworld()) return
  data.putInt(LETTER_STAGE, 1)
  data.putIntArray(LETTER_AT, [event.block.x, event.block.y, event.block.z])
})

ServerEvents.tick(event => {
  let server = event.server
  if (server.tickCount % 40 != 0) return
  let data = server.persistentData
  let stage = data.getInt(LETTER_STAGE)
  if (stage != 1 && stage != 2) return
  let level = server.overworld()
  let now = Number(level.getDayTime())

  if (stage == 1) {
    let at = data.getIntArray(LETTER_AT)
    let block = level.getBlock(at[0], at[1], at[2])
    if (block.id != 'enigmaticunity:dim_source_producer' || block.entity == null || block.entity.power.getEnergyStored() <= 0) return
    data.putInt(LETTER_STAGE, 2)
    data.putInt(LETTER_DAY, Math.floor(now / 24000))
    data.putInt(LETTER_TIME, server.tickCount)
    server.runCommandSilent('playsound minecraft:block.bell.resonate block @a ' + at[0] + ' ' + (at[1] - 6) + ' ' + at[2] + ' 3 0.5')
    server.runCommandSilent('playsound minecraft:entity.warden.heartbeat block @a ' + at[0] + ' ' + (at[1] - 6) + ' ' + at[2] + ' 3 0.6')
    server.players.forEach(player => player.tell(Text.translate('message.kubejs.answer').aqua().italic()))
    return
  }

  // 夜になるか、寝て日付が変わったら届く
  let night = now % 24000 >= 13000 && now % 24000 < 23000
  let nextDay = Math.floor(now / 24000) > data.getInt(LETTER_DAY)
  if (!night && !nextDay) return
  let waited = server.tickCount - data.getInt(LETTER_TIME)
  if (waited >= 0 && waited < 200) return
  let players = server.players
  if (players.length == 0) return
  data.putInt(LETTER_STAGE, 3)
  players.forEach(player => {
    giveBook(player, '差出人のない手紙', '？', LETTER_PAGES)
    server.runCommandSilent('advancement grant ' + player.username + ' only kubejs:unsigned_letter')
    player.tell(Text.translate('message.kubejs.letter').aqua().italic())
  })
})
