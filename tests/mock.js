// ゲーム本体の代わりになる最小の偽物(テスト用)
var OUT = []
var FAIL = 0
function check(name, got, want) {
  var ok = String(got) == String(want)
  if (!ok) FAIL++
  OUT.push((ok ? 'OK  ' : 'NG  ') + name + (ok ? '' : ' 結果=' + got + ' 期待=' + want))
}
var H = {}, ITEMS = {}, SPELLS = {}, RECIPES = [], REMOVED = []
function builder(id) {
  var b = { id: id, p: {} }
  var names = ['maxDamage', 'disableRepair', 'addSpell', 'setCastType', 'setSchool', 'setMinRarity', 'setMaxLevel', 'setCooldownSeconds', 'setBaseManaCost', 'setManaCostPerLevel', 'setFinishSound', 'checkPreCastConditions', 'onCast']
  names.forEach(function (n) { b[n] = function (v) { b.p[n] = v === undefined ? true : v; return b } })
  return b
}
var StartupEvents = { registry: function (type, f) {
  f({ create: function (id, t) { var b = builder(id); b.type = t; (type == 'item' ? ITEMS : SPELLS)[id] = b; return b } })
} }
var Java = { loadClass: function (n) {
  if (n.indexOf('TagKey') >= 0) return { create: function (r, id) { return id } }
  if (n.indexOf('BlockPos') >= 0) return function (x, y, z) { this.x = x; this.y = y; this.z = z }
  if (n.indexOf('FakePlayer') >= 0) return function () {}
  return { BLOCK: 'block' }
} }
var NativeEvents = { onEvent: function (c, f) { if (!H.speed) H.speed = f } }
var ISSEvents = { changeMana: function (f) { H.mana = f }, spellPreCast: function (t, f) { H.pre = f }, spellOnCast: function (f) { H.cast = f } }
var ItemEvents = { dropped: function (id, f) { H.drop = f } }
var PlayerEvents = { tick: function (f) { H.tick = f } }
var ServerEvents = { recipes: function (f) { H.recipes = f } }
