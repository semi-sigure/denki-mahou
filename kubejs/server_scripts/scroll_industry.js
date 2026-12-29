// 巻物とインクの工業化
// 巻物の強さはインクの等級で決まるので、上位のインクほど長い組立ラインを必要にする
const $RecipeSpells = Java.loadClass('io.redspace.ironsspellbooks.api.registry.SpellRegistry')
const INK = 'irons_spellbooks:'
const water = amount => ({ type: 'neoforge:single', fluid: 'minecraft:water', amount: amount })
const ink = (rank, amount) => ({ type: 'neoforge:single', fluid: INK + rank + '_ink', amount: amount })

// 巻物の等級。レシピを作る時点では本体の設定が未読み込みで getRarity() などが使えないため、初期値から同じ計算をする
const RANKS = ['common', 'uncommon', 'rare', 'epic', 'legendary']
const RANK_SHARE = [0.3, 0.25, 0.2, 0.15, 0.1] // irons_spellbooks-server.toml の rarityConfig と同じ値

function rankOf(spell, level) {
  let max = spell.getDefaultConfig().maxLevel
  let min = RANKS.indexOf(String(spell.getDefaultConfig().minRarity.name()).toLowerCase())
  if (max == 1) return RANKS[min]
  if (level >= max) return 'legendary'
  let shares = RANK_SHARE.slice(min)
  let total = shares.reduce((a, b) => a + b, 0)
  let sum = 0
  for (let i = 0; i < shares.length; i++) {
    sum += shares[i] / total
    if (level / max <= sum + 1e-9) return RANKS[min + i]
  }
  return 'common'
}

// 指定した魔法とレベルの巻物だけに合う材料
function scrollOf(spellId, level) {
  return {
    type: 'neoforge:components',
    items: 'irons_spellbooks:scroll',
    strict: false,
    components: {
      'irons_spellbooks:spell_container': {
        maxSpells: 1, spellWheel: false, mustEquip: false,
        data: [{ id: spellId, index: 0, level: level, locked: true }]
      }
    }
  }
}

ServerEvents.recipes(event => {
  // 大釜に金属を入れるだけの近道を外す
  for (let rank of ['uncommon', 'rare', 'epic', 'legendary']) {
    event.remove({ id: 'irons_spellbooks:alchemist_cauldron/brew_' + rank + '_ink' })
  }

  // 巻物を水と混ぜると、等級に合ったインクと秘術のエッセンスに戻る
  let byRank = {}
  $RecipeSpells.REGISTRY.forEach(spell => {
    let id = String(spell.getSpellId())
    if (id == 'irons_spellbooks:none' || id.startsWith('kubejs:')) return
    for (let level = 1; level <= spell.getDefaultConfig().maxLevel; level++) {
      let rank = rankOf(spell, level)
      if (!byRank[rank]) byRank[rank] = []
      byRank[rank].push(scrollOf(id, level))
    }
  })
  Object.keys(byRank).forEach(rank => {
    event.custom({
      type: 'create:mixing',
      ingredients: [{ type: 'neoforge:compound', children: byRank[rank] }, water(250)],
      results: [{ id: INK + rank + '_ink', amount: 250 }, { id: 'irons_spellbooks:arcane_essence' }]
    }).id('kubejs:scroll_to_' + rank + '_ink')
  })

  // 下位のインクは混ぜるだけ
  event.custom({
    type: 'create:mixing',
    ingredients: [{ item: 'kubejs:resonant_crystal' }, { tag: 'c:dyes/black' }, water(250)],
    results: [{ id: INK + 'common_ink', amount: 250 }]
  }).id('kubejs:common_ink')
  event.custom({
    type: 'create:mixing',
    ingredients: [{ item: 'kubejs:resonant_crystal' }, { item: 'create:copper_sheet' }, ink('common', 500)],
    results: [{ id: INK + 'uncommon_ink', amount: 250 }]
  }).id('kubejs:uncommon_ink')

  // レア: 2周 / エピック: 3周 / レジェンダリー: 5周
  assembly(event, {
    id: 'kubejs:rare_ink', from: INK + 'uncommon_ink', via: 'kubejs:incomplete_rare_ink', to: INK + 'rare_ink', loops: 2,
    steps: [deploy('create:iron_sheet'), press(), fill(INK + 'uncommon_ink', 250)]
  })
  assembly(event, {
    id: 'kubejs:epic_ink', from: INK + 'rare_ink', via: 'kubejs:incomplete_epic_ink', to: INK + 'epic_ink', loops: 3,
    steps: [deploy('create:golden_sheet'), press(), deploy('kubejs:resonant_crystal'), fill(INK + 'rare_ink', 250)]
  })
  assembly(event, {
    id: 'kubejs:legendary_ink', from: INK + 'epic_ink', via: 'kubejs:incomplete_legendary_ink', to: INK + 'legendary_ink', loops: 5,
    steps: [deploy('create:precision_mechanism'), press(), deploy('kubejs:resonant_crystal'), cut(), deploy('minecraft:amethyst_shard'), fill(INK + 'epic_ink', 250)]
  })
})
