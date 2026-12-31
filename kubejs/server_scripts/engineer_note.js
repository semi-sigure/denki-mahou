// The Harbingerを倒すと、技師の手記が残る。そのあと、星呼びの王の声が聞こえる
const NOTE_PAGES = [
  '巻物は、才能のない人のために考えた。\\\\n\\\\n使っても、怪物になどならない。\\\\n\\\\n国は、逆のことを教えている。',
  '器は、誰の体にもある。\\\\n\\\\n才能とは、自分で器を満たせることにすぎない。\\\\n\\\\n器のない人間など、私は一人も見たことがない。',
  '怪物になった人たちを調べた。\\\\n\\\\n星鳴りが、器の大きさを超えて流れ込んだのだ。\\\\n\\\\n今も深層にいるのは、あの日の人たちだ。',
  '雷で、結晶を鳴らす装置を描いた。\\\\n\\\\n二本の針。\\\\n眠らせた結晶。\\\\n深い石の殻。\\\\n\\\\nこれがあれば、誰でも器を満たせる。',
  '国の使いが来た。設計図を渡せと言う。\\\\n断った。\\\\n\\\\nこの子が目覚める日に、守る相手がいるように。\\\\n\\\\nどうか、間に合ってくれ。'
]

EntityEvents.death('cataclysm:the_harbinger', event => {
  let player = event.source.actual
  if (player == null || !player.isPlayer() || player.persistentData.getBoolean('kubejs_engineer_note')) return
  player.persistentData.putBoolean('kubejs_engineer_note', true)
  let server = player.server
  server.scheduleInTicks(60, () => {
    giveBook(player, '技師の手記', '名もなき技師', NOTE_PAGES)
    server.runCommandSilent('advancement grant ' + player.username + ' only kubejs:engineer_note')
    player.tell(Text.translate('message.kubejs.note').aqua().italic())
  })
  for (let i = 1; i <= 3; i++) harbingerVoice(server, player, i)
})

function harbingerVoice(server, player, line) {
  server.scheduleInTicks(160 + line * 80, () => player.tell(Text.translate('message.kubejs.harbinger_voice_' + line).gold()))
}
