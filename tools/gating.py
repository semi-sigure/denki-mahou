"""機械を章ごとに区切る。元のレシピのうち、一番多く使う材料の真ん中の1個を、章の鍵の素材に置き換える
使い方: python3 gating.py  (REVにmodのdataを展開しておく)"""
import json,glob,os,collections
REV='/home/claude/rev/'; OUT='/home/claude/denki-mahou/kubejs/data/'
SRC={'oritech':REV+'oritech-ne/data/oritech/recipe/','advanced_ae':REV+'AdvancedAE/data/advanced_ae/recipe/'}
KEYS={3:'kubejs:star_iron_plate',4:'kubejs:bio_circuit',5:'kubejs:storm_core'}
GATE={
 3:'oritech:assembler_block oritech:centrifuge_block oritech:refinery_block oritech:powered_furnace_block oritech:bio_generator_block',
 4:'oritech:augment_application_block oritech:simple_augment_station oritech:advanced_augment_station oritech:arcane_augment_station '
   'oritech:lava_generator_block oritech:fuel_generator_block oritech:steam_engine_block oritech:big_solar_panel_block '
   'oritech:exo_helmet oritech:exo_chestplate oritech:exo_leggings oritech:exo_boots oritech:jetpack oritech:chainsaw '
   'oritech:fragment_forge_block oritech:atomic_forge_block oritech:laser_arm_block oritech:spawner_controller_block',
 5:'oritech:deep_drill_block oritech:destroyer_block oritech:hand_drill oritech:promethium_axe oritech:promethium_pickaxe '
   'oritech:drone_port_block oritech:portable_laser oritech:electric_mace advanced_ae:reaction_chamber',
}
want={i:c for c,v in GATE.items() for i in v.split()}
done=collections.Counter()
for ns,src in SRC.items():
    for f in sorted(glob.glob(src+'**/*.json',recursive=True)):
        d=json.load(open(f)); r=d.get('result')
        if d.get('type')!='minecraft:crafting_shaped' or not isinstance(r,dict) or r.get('id') not in want: continue
        cells=[(y,x,c) for y,row in enumerate(d['pattern']) for x,c in enumerate(row) if c!=' ']
        top=collections.Counter(c for *_,c in cells).most_common(1)[0][0]
        spots=[(y,x) for y,x,c in cells if c==top]; y,x=spots[(len(spots)-1)//2]
        rows=[list(r) for r in d['pattern']]; rows[y][x]='@'; d['pattern']=[''.join(r) for r in rows]
        d['key']['@']={'item':KEYS[want[r['id']]]}
        d['key']={k:v for k,v in d['key'].items() if any(k in r for r in d['pattern'])}
        o=OUT+ns+'/recipe/'+f[len(src):]; os.makedirs(os.path.dirname(o),exist_ok=True)
        json.dump(d,open(o,'w'),indent=2,ensure_ascii=False); done[r['id']]+=1
print(sum(done.values()),'レシピ'); print('見つからない:',[i for i in want if not done[i]])
