// --- 深度 ---
function speedAt(y, tag, over) {
  var s = 60
  H.speed({
    getPosition: function () { return { isPresent: function () { return true }, get: function () { return { getY: function () { return y } } } } },
    getEntity: function () { return { level: { isOverworld: function () { return over !== false } } } },
    getState: function () { return { 'is(net.minecraft.tags.TagKey)': function (t) { return tag && t == 'kubejs:hard_at_depth' } } },
    getNewSpeed: function () { return s }, setNewSpeed: function (v) { s = v }
  })
  return 60 / s
}
check('Y16は通常', speedAt(16, true), 1)
check('Y15は3倍', speedAt(15, true), 3)
check('Y0は3倍', speedAt(0, true), 3)
check('Y-1は20倍', speedAt(-1, true), 20)
check('Y-32は20倍', speedAt(-32, true), 20)
check('Y-33は50倍', speedAt(-33, true), 50)
check('機械など対象外は通常', speedAt(-50, false), 1)
check('地上世界以外は通常', speedAt(-50, true, false), 1)

// --- 電池とマナ ---
function stack(used) {
  return { id: 'kubejs:crude_battery', d: used, n: 1, getMaxDamage: function () { return 200 }, getDamageValue: function () { return this.d }, setDamageValue: function (v) { this.d = v }, shrink: function () { this.n = 0; this.id = 'minecraft:air' } }
}
function player(items) {
  var p = { tickCount: 5, mana: 0, items: items }
  p.getInventory = function () { return { getContainerSize: function () { return items.length }, getItem: function (i) { return items[i] } } }
  p.getAttributeValue = function () { return 100 }
  p.magicData = { isCasting: function () { return false }, getMana: function () { return p.mana }, setMana: function (v) {
    var e = { player: p, oldMana: p.mana, newMana: v, setNewMana: function (x) { this.newMana = x } }
    H.mana(e); p.mana = Math.min(e.newMana, 100)
  } }
  // 本物と同じく、満タンでなければ自然回復が起きる
  p.tick = function () { H.tick({ player: p }); if (p.mana != 100) p.magicData.setMana(p.mana + 1) }
  return p
}
var p = player([stack(0)])
p.tick(); check('電池ありでマナ100', p.mana, 100)
check('同期だけでは電池が減らない', p.items[0].d, 0)
p.magicData.setMana(90); check('10使うと電池も10減る', p.items[0].d, 10)
check('残量が多ければマナは100のまま', p.mana, 100)
for (var i = 0; i < 18; i++) p.magicData.setMana(p.mana - 10)
check('残り10ならマナ10', p.mana, 10)
p.magicData.setMana(p.mana + 1); check('自然回復で増えない', p.mana, 10)
p.magicData.setMana(0); check('使い切ると電池が消える', p.items[0].id, 'minecraft:air')
check('使い切るとマナ0', p.mana, 0)
p.magicData.setMana(5); check('電池なしは回復しない', p.mana, 0)
p = player([stack(0), stack(195)]); p.tick(); p.magicData.setMana(90)
check('減りかけの電池から使う', p.items[1].id + '/' + p.items[0].d, 'minecraft:air/5')
p = player([stack(0)]); p.tick(); p.items[0].id = 'minecraft:air'; p.tick()
check('満タン中に電池を捨てるとマナ0', p.mana, 0)

// --- 雷掘り ---
function dig(face, lv, tagged) {
  var broken = {}
  var level = { getBlockState: function () { return { 'is(net.minecraft.tags.TagKey)': function () { return tagged } } }, isOverworld: function () { return true }, destroyBlock: function (q) { broken[q.x + ',' + q.y + ',' + q.z] = 1; return true }, spawnParticles: function () {} }
  var hit = { block: { x: 0, y: 0, z: 0, blockState: { 'is(net.minecraft.tags.TagKey)': function () { return tagged } } }, facing: { getX: function () { return face[0] }, getY: function () { return face[1] }, getZ: function () { return face[2] } }, hitX: 0, hitY: 0, hitZ: 0 }
  var ctx = { entity: { rayTrace: function () { return hit }, isPlayer: function () { return true }, unlockAdvancement: function () {} }, level: level, spellLevel: lv }
  var s = SPELLS['lightning_dig'].p
  if (!s.checkPreCastConditions(ctx)) return '不発'
  s.onCast(ctx)
  return Object.keys(broken)
}
var faces = [[1, 0, 0], [-1, 0, 0], [0, 1, 0], [0, -1, 0], [0, 0, 1], [0, 0, -1]]
faces.forEach(function (f) {
  var r = dig(f, 1, true)
  var axis = f[0] != 0 ? 0 : f[1] != 0 ? 1 : 2
  check('面' + f + 'は平らな9個', r.length + '/' + r.every(function (k) { return k.split(',')[axis] == '0' }), '9/true')
  var deep = dig(f, 3, true)
  check('面' + f + 'レベル3は奥へ27個', deep.length + '/' + deep.every(function (k) { return Number(k.split(',')[axis]) * f[axis] <= 0 }), '27/true')
})
check('掘れない物には不発', dig([1, 0, 0], 1, false), '不発')

// --- レシピ ---
function rec(x) { RECIPES.push(x); return { id: function (i) { x.rid = i } } }
H.recipes({ remove: function (f) { REMOVED.push(f.id) }, custom: rec, shaped: function (o) { return rec({ out: o }) }, shapeless: function (o) { return rec({ out: o }) } })
check('外したレシピ', REMOVED.length, 4)
check('追加したレシピ', RECIPES.length, 5)
var asm = RECIPES.filter(function (r) { return r.type })[0]
check('ルーンは3工程', asm.sequence.map(function (q) { return q.type }).join(), 'create:pressing,create:cutting,create:pressing')
OUT.push(FAIL == 0 ? '全部OK' : FAIL + '件NG')
