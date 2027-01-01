// 鍛え直していく装備: 帯電剣 → 共鳴剣(2章) → 星鉄のレイピア(3章)、放浪魔術師の服 → 系統の服(3章)
// 前の装備を真ん中に置く。エンチャントと強化オーブは引き継ぐ
function reforge(event, id, center, around, result, source) {
  event.custom({
    type: 'ars_nouveau:enchanting_apparatus',
    keepNbtOfReagent: true,
    reagent: Array.isArray(center) ? center.map(i => ({ item: i })) : { item: center }, pedestalItems: around.map(i => ({ item: i })),
    result: result, sourceCost: source
  }).id('kubejs:apparatus/' + id)
}

// 雷の服は基本の材料だけ。ほかの系統は、その系統のルーンも要る
const SCHOOL_ROBES = {
  electromancer: null, pyromancer: 'fire', cryomancer: 'ice', cultist: 'blood',
  archevoker: 'evocation', priest: 'holy', plagued: 'nature', shadowwalker: 'ender'
}

ServerEvents.recipes(event => {
  reforge(event, 'resonant_sword', 'kubejs:charged_sword', ['kubejs:resonant_plate', 'kubejs:resonant_plate', 'kubejs:resonant_mana_crystal'],
    { count: 1, id: 'kubejs:resonant_sword' }, 2000)

  // 「エコーストライク」は元のレイピアに入っている魔法
  event.remove({ id: 'irons_spellbooks:amethyst_rapier' })
  reforge(event, 'star_rapier', 'kubejs:resonant_sword', ['kubejs:star_iron_plate', 'kubejs:star_iron_plate', 'kubejs:star_mana_crystal'], {
    count: 1, id: 'irons_spellbooks:amethyst_rapier',
    components: {
      'irons_spellbooks:spell_container': {
        data: [{ id: 'irons_spellbooks:echoing_strikes', index: 0, level: 5, locked: true }],
        maxSpells: 1, mustEquip: false, spellWheel: true
      }
    }
  }, 5000)

  for (let school in SCHOOL_ROBES) {
    for (let part of ['helmet', 'chestplate', 'leggings', 'boots']) {
      let robe = school + '_' + part
      event.remove({ id: 'irons_spellbooks:' + robe + '_crafting' })
      event.remove({ id: 'irons_spellbooks:' + robe + '_smithing' })
      let around = ['kubejs:star_iron_plate', 'kubejs:star_mana_crystal', 'irons_spellbooks:magic_cloth', 'irons_spellbooks:magic_cloth']
      if (SCHOOL_ROBES[school]) around.push('irons_spellbooks:' + SCHOOL_ROBES[school] + '_rune')
      reforge(event, robe, 'irons_spellbooks:wandering_magician_' + part, around, { count: 1, id: 'irons_spellbooks:' + robe }, 3000)
    }
  }
})
