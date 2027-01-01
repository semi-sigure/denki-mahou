// 装備の強さをそろえる。マナの上限は 共鳴核・Oritechの改造・装備 の3つで上げるので、装備だけで上がりすぎないようにする
const $ItemAttrEvent = Java.loadClass('net.neoforged.neoforge.event.ItemAttributeModifierEvent')
const $CurioAttrEvent = Java.loadClass('top.theillusivec4.curios.api.event.CurioAttributeModifierEvent')
const $AttrModifier = Java.loadClass('net.minecraft.world.entity.ai.attributes.AttributeModifier')
const $ItemReg = Java.loadClass('net.minecraft.core.registries.BuiltInRegistries').ITEM

const MAX_MANA = 'irons_spellbooks:max_mana'
const ATTACK = 'minecraft:generic.attack_damage'

// 調整はここ: 服1か所あたりのマナ(上から順に、名前に含む言葉で決まる)
const ARMOR_MANA = [
  { has: 'wandering_magician', mana: 5 },
  { has: 'pumpkin', mana: 5 },
  { has: 'netherite_mage', mana: 20 },
  { has: 'paladin', mana: 20 },
  { has: 'infernal_sorcerer', mana: 20 },
  { has: 'irons_spellbooks:wizard', mana: 5 },
  { has: '', mana: 10 }
]
// 指輪・魔導書などのマナは、もとの数字をこの数で割る
const CURIO_MANA_DIVIDE = 10
// 攻撃力の上限を決める武器(表示される攻撃力)
const WEAPON_DAMAGE = { 'oritech:promethium_axe': 10, 'irons_spellbooks:amethyst_rapier': 8 }
// これより小さいマナは強化オーブの分なので、そのままにする
const ORB_MANA = 20

NativeEvents.onEvent($ItemAttrEvent, event => {
  let id = String($ItemReg.getKey(event.getItemStack().getItem()))
  let changes = []
  event.getModifiers().forEach(entry => {
    let name = String(entry.attribute().getRegisteredName())
    let mod = entry.modifier()
    if (name == MAX_MANA && mod.amount() > ORB_MANA) changes.push([entry, ARMOR_MANA.find(row => id.includes(row.has)).mana])
    if (name == ATTACK && WEAPON_DAMAGE[id]) changes.push([entry, WEAPON_DAMAGE[id] - 1])
  })
  changes.forEach(c => {
    let mod = c[0].modifier()
    event.replaceModifier(c[0].attribute(), new $AttrModifier(mod.id(), c[1], mod.operation()), c[0].slot())
  })
})

NativeEvents.onEvent($CurioAttrEvent, event => {
  let changes = []
  event.getModifiers().entries().forEach(entry => {
    if (String(entry.getKey().getRegisteredName()) == MAX_MANA && entry.getValue().amount() > ORB_MANA) changes.push([entry.getKey(), entry.getValue()])
  })
  changes.forEach(c => {
    event.removeModifier(c[0], c[1])
    event.addModifier(c[0], new $AttrModifier(c[1].id(), Math.round(c[1].amount() / CURIO_MANA_DIVIDE), c[1].operation()))
  })
})
