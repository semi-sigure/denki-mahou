from PIL import Image,ImageDraw
import json,os
R='/home/claude/denki-mahou/kubejs/assets/kubejs/'
T=R+'textures/item/'; M=R+'models/item/'; os.makedirs(M,exist_ok=True)
REF='/home/claude/rev/tx/assets/'
def hx(s): s=s.lstrip('#'); return tuple(int(s[i:i+2],16) for i in(0,2,4))+(int(s[6:8],16) if len(s)==8 else 255,)
P={}
def ramp(keys,cols):
    for k,c in zip(keys,cols.split()): P[k]=hx(c)
ramp('123456','0c3350 145a7c 2391b0 4bcbdc a2f1f2 ffffff')      # 結晶(暗→明)
ramp('abcdef','4a1c1c 7a3324 a9502f d2774a f0a578 ffd9b0')      # 銅
ramp('ghijkl','1e2530 3a4552 5f6e7a 8c9ca4 bccac9 eef6ee')      # 亜鉛・鉄
ramp('mnop','2b1a14 4d3020 7a5232 a67a4a')                      # 木・革
ramp('qrst','6b4a10 b07f1c edc23c fff3a6')                      # 金・火花
ramp('uvw','8d8468 cfc49b f3ecd0')                              # 紙
ramp('xyz','3a0d18 a01f2c ff6a5a')                              # 赤い石
def img(rows):
    assert len(rows)==16,len(rows)
    im=Image.new('RGBA',(16,16),(0,0,0,0))
    for y,r in enumerate(rows):
        assert len(r)==16,(y,len(r),r)
        for x,ch in enumerate(r):
            if ch!='.': im.putpixel((x,y),P[ch])
    return im
def save(name,im,layers=None,parent='minecraft:item/generated'):
    """layers: 下に敷く元modの絵(参照だけ)。imはその上に重ねる模様"""
    if im: im.save(T+name+'.png')
    tx=list(layers or [])+(['kubejs:item/'+name] if im else [])
    json.dump({'parent':parent,'textures':{f'layer{i}':t for i,t in enumerate(tx)}},open(M+name+'.json','w'),indent=2)
    out=Image.new('RGBA',(16,16),(0,0,0,0))
    for t in layers or []:
        ns,p=t.split(':'); out.alpha_composite(Image.open(REF+ns+'/textures/'+p+'.png').convert('RGBA').crop((0,0,16,16)))
    if im: out.alpha_composite(im)
    OUT.append((name,out))
OUT=[]
RUNE='irons_spellbooks:item/blank_rune'; SHEET='create:item/copper_sheet'
def glow(px,core,halo,alpha=110):
    """光る紋様: まわり1マスをうっすら光らせる"""
    im=Image.new('RGBA',(16,16),(0,0,0,0))
    for x,y in px:
        for dx in(-1,0,1):
            for dy in(-1,0,1):
                X,Y=x+dx,y+dy
                if 4<=X<=11 and 5<=Y<=13:
                    a=alpha if dx==0 or dy==0 else alpha//2
                    if im.getpixel((X,Y))[3]<a: im.putpixel((X,Y),halo[:3]+(a,))
    for x,y in px: im.putpixel((x,y),core)
    return im
# ---- 電池 ----
save('crude_battery',img([
'................',
'......jlki......',
'......ikjh......',
'....hjkllkjh....',
'....ijkkkjih....',
'....cdfedcba....',
'....cefedcba....',
'....cefedcba....',
'....bdedcbaa....',
'....uwwvvuum....',
'....uwwvvuum....',
'....ijlkjihg....',
'....ijlkjihg....',
'....ijlkjihg....',
'....hijjihgg....',
'.....hhhggg.....']))
save('rechargeable_battery',img([
'......rts.......',
'.....qstsrq.....',
'...hjklllkih....',
'...ijlkkkjihg...',
'...cefedddcba...',
'...cdeddccbba...',
'...b211111g1a...',
'...c21111t1ga...',
'...c2112t11ga...',
'...c21tttt1ga...',
'...c211t211ga...',
'...c21t2111ga...',
'...b322221g1a...',
'...cefeddccba...',
'...bcdddccbaa...',
'....aabbbaa.....']))
# ---- 共鳴結晶 ----
save('resonant_crystal',img([
'................',
'.........34.....',
'........4654....',
'.......456432...',
'.......465432...',
'......4565432...',
'..34..4655321...',
'.4654.4655321.3.',
'.36543465432.354',
'.356534654324643',
'..35643654323542',
'..25653564325432',
'...3554554345321',
'...2345443443321',
'....123322332211',
'......112211111.']))
# ---- 帯電剣 ----
save('charged_sword',img([
'.............jlk',
'............jl5k',
'.........4.jl5kh',
'..........jl4kh.',
'.........jl5ki..',
'........jl4ki.4.',
'.......dl5kb....',
'......del4bh....',
'..ih.dfekbh.....',
'..ikhefdbh......',
'...hkjeah.......',
'...cikkh........',
'..noihkjh.......',
'.nop..hih.......',
'mpo.............',
'mn..............']),parent='minecraft:item/handheld')
# ---- 共鳴剣 ----
save('resonant_sword',img([
'.............233',
'............2463',
'...........24652',
'.......3..246531',
'......35.246531.',
'.......2246531..',
'.......24653135.',
'......24653124..',
'..ih.r46531.....',
'..ikhrs531......',
'...hkqrrh.......',
'...qikkqh.......',
'..noihkjh.......',
'.nop..hih.......',
'mpo.............',
'sm..............']),parent='minecraft:item/handheld')
# ---- 銅の基板(Createの銅板の上に模様) ----
sheet=Image.open(REF+'create/textures/item/copper_sheet.png').convert('RGBA')
def over(px): 
    im=Image.new('RGBA',(16,16),(0,0,0,0))
    for (x,y),k in px.items(): im.putpixel((x,y),P[k])
    return im
save('rune_plate',over({(6,6):'x',(7,6):'y',(8,6):'x',(5,7):'x',(6,7):'y',(7,7):'z',(8,7):'y',(9,7):'x',(6,8):'x',(7,8):'y',(8,8):'x',(4,7):'s',(10,7):'r',(7,5):'s',(7,9):'r'}),[SHEET])
cr={}
def shard(x,y):
    for (dx,dy),k in {(0,-2):'5',(0,-1):'6',(1,-1):'4',(-1,0):'4',(0,0):'5',(1,0):'2',(0,1):'3',(1,1):'1'}.items(): cr[(x+dx,y+dy)]=k
shard(8,5); shard(4,8); shard(10,9)
for p,k in {(7,7):'t',(6,7):'s',(8,8):'s',(7,8):'r'}.items(): cr[p]=k
save('resonant_plate',over(cr),[SHEET])
# ---- ルーン(Iron's Spellsの無地のルーンの上に紋様) ----
one=[(8,6),(7,7),(6,8),(7,8),(8,8),(9,8),(8,9),(7,10),(6,11)]
two=[(9,5),(8,6),(7,7),(6,8),(7,8),(8,8),(9,8),(10,8),(9,9),(8,10),(7,11),(6,12)]
save('incomplete_lightning_rune',glow([p for p in one if p[1]<9],hx('ffb98a'),hx('d2774a'),120),[RUNE])
save('incomplete_storm_rune',glow([p for p in two if p[1]<9],hx('8fd8e4'),hx('2391b0'),110),[RUNE])
st=glow(two,hx('f4ffff'),hx('28b4dc'),170)
for x,y in [(5,6),(10,11)]: st.putpixel((x,y),hx('a2f1f2'))
save('storm_rune',st,[RUNE])
# ---- 魔導書(Iron's Spellsの本の上に、電池と稲妻) ----
def book(core,edge,shade):
    im=Image.new('RGBA',(16,16),(0,0,0,0)); c=[(10,2),(9,3),(8,3),(8,4),(7,4),(7,5),(8,5),(9,5),(8,6),(7,6),(7,7),(6,8)]
    for x,y in c:
        if (x+1,y) not in c: im.putpixel((x+1,y),shade)
        if (x,y+1) not in c and im.getpixel((x,y+1))[3]==0: im.putpixel((x,y+1),shade)
    for i,(x,y) in enumerate(c): im.putpixel((x,y),core if (x+1,y) in c or i in(0,11) else edge)
    return im
save('battery_grimoire',book(hx('fff3a6'),hx('edc23c'),hx('3a2008')),['irons_spellbooks:item/copper_spell_book'])
save('storm_grimoire',book(hx('f4ffff'),hx('4bcbdc'),hx('1e1440')),['irons_spellbooks:item/gold_spell_book'])
# ---- 精製中のインク(本物のインク瓶に、歯車の印) ----
P['0']=hx('2b1a14')
gear=img(['................']*8+[
'...........00...',
'.........00st00.',
'.........0sttr0.',
'........0st00sr0',
'........0ss00rr0',
'.........0srrq0.',
'.........00rq00.',
'...........00...'])
for k in('rare','epic','legendary'): save(f'incomplete_{k}_ink',gear,[f'irons_spellbooks:item/{k}_ink'])
# ---- 共鳴した敵の素材 ----
ramp('ABCDE','3d1626 6e2a3c a64a55 d6837f f2bdae')
ramp('FGHIJ','4f4636 85785c b8aa86 ddd3b3 f7f2df')
ramp('KLMNO','1c2a1e 31492f 52713f 7f9c50 b5c87a')
save('resonant_nerve',img([
'................','.45.........54..','..34.......43...','...C4.....4C....','...BC4...4DB....','....BDC.CDB..45.','.....CEDEC.44C..','.....BDEDCCDB...',
'..44CCDEDBB.....','.4BBBCDEDB......','.....BDEDC......','....BDC.CDC.....','...B4C...CD4....','...4B.....C34...','..45.......45...','................']))
save('resonant_bone',img([
'................','...........HIJ..','..........HJIIH.','..........IJ5IHG','.........HI4IHHG','........HJ54HGG.','.......HJ54IG...','......HJ45IG....',
'.....HJ54IG.....','...HHJ45IG......','..HJJ54IGF......','.HJI4IIGF.......','.HII5HGF........','..GHHHF.........','...GGF..........','................']))
save('charged_organ',img([
'................','......CDC.......','.....CB.DC...t..','.....CB..CD.s...','....LMMMLBC.....','...MNONMMLC.t...','..MNOONMLsLK....','.LNOONMMsLMLK...',
'.LNONMLst sLK...'.replace(' ','t'),'.LMNMMLLsMMLK...','.LMMsLMsLMLLK...','..LMMssMMLLK....','..KLMMMMLLKK.t..','...KLLLLKK..s...','.t...KKKK.......','................']))
# ---- 星鉄板(Createの鉄板の上に、星の模様) ----
ISHEET='create:item/sturdy_sheet'
save('incomplete_star_iron_plate',over({(7,7):'3',(6,8):'3',(7,8):'5',(8,8):'3',(7,9):'2'}),[ISHEET])
save('star_iron_plate',over({(7,5):'3',(7,6):'4',(7,7):'5',(4,8):'3',(5,8):'4',(6,8):'5',(7,8):'6',(8,8):'5',(9,8):'4',(10,8):'3',(7,9):'5',(7,10):'4',(6,7):'3',(8,7):'3',(6,9):'3',(8,9):'3',(10,6):'t',(4,10):'5',(11,9):'4'}),[ISHEET])
# ---- 4章・5章の鍵の素材 ----
ramp('PQRST','10241c 1f4a35 2f7550 57a872 a4dba6')
save('bio_circuit',img([
'................','....r.r.r.r.....','...PPPPPPPPPP...','...PRSRRRRRQPr..','.rPRSqqRRCqqQP..','..PSqRRCCDCRqP..','.rPRqRCDEDCRqPr.','..PRRCDE5EDCQP..',
'.rPRRCDEDDCRQPr.','..PRqRCDCCRqQP..','.rPRqRRCCRRqQPr.','..PRSqqRRqqQP...','...PQRRRRRQQP...','...PPPPPPPPP....','....r.r.r.r.....','................']))
save('storm_core',img([
'................','.....122221.....','...12333333 1....'.replace(' ','2')[:16],'..1234444333 1..'.replace(' ','2'),'..23455443t321..','.123454433tt321.','.12344433tt3321.','.1234333ttttt21.',
'.12333ttttt3321.','.1233333tt33321.','..12333tt333211.','..1233tt3333211.','...1233333321...','....112222111...','......1111......','................']))
# ---- マナの結晶(ランク2〜5)。同じ形で、色と中の紋がランクごとに変わる ----
GEM=['................','......1111......','....11555311....','...1556544321...','..155665443321..','..155654443321..','.15565444433221.','.15554444433221.',
'.15544444433221.','.14544444433221.','.14444444332221.','..144444333221..','..134443332221..','...1333322221...','....11222211....','......1111......']
MARK={2:['..6666..','.6....6.','6..66..6','6.6666.6','6.6666.6','6..66..6','.6....6.','..6666..'],
3:['...6....','...6....','..565...','6656566.','..565...','...6....','...6....','........'],
4:['..6..6..','.6.66.6.','...66...','.665566.','...66...','.6.66.6.','..6..6..','........'],
5:['....66..','...66...','..66....','.66666..','...66...','..66....','.66.....','........']}
GCOL={2:'0c3350 145a7c 2391b0 4bcbdc a2f1f2 ffffff',3:'1b1f3a 39406b 6a76a8 9fb0d4 d6e2f4 fff3a6',
4:'0f2a1c 1c5a3a 2f8a55 64bd78 b4ecab ff8f86',5:'160b33 2f1a6b 4b35a8 7a64dc b9adff fff3a6'}
def gem(rank):
    col=[hx(c) for c in GCOL[rank].split()]
    im=Image.new('RGBA',(16,16),(0,0,0,0))
    for y,r in enumerate(GEM):
        for x,ch in enumerate(r):
            if ch!='.': im.putpixel((x,y),col[int(ch)-1] if ch!='6' else (255,255,255,255))
    for y,r in enumerate(MARK[rank]):
        for x,ch in enumerate(r):
            if ch!='.':
                X,Y=x+4,y+5
                for dx,dy in((1,1),):
                    if im.getpixel((X+dx,Y+dy))[3] and MARK[rank][min(7,y+1)][min(7,x+1)]=='.': im.putpixel((X+dx,Y+dy),col[1])
    for y,r in enumerate(MARK[rank]):
        for x,ch in enumerate(r):
            if ch!='.': im.putpixel((x+4,y+5),col[int(ch)-1])
    return im
for r,nm in((2,'resonant_mana_crystal'),(3,'star_mana_crystal'),(4,'life_mana_crystal'),(5,'storm_mana_crystal')): save(nm,gem(r))
# ---- 帯電結晶: 紫の欠片に火花 ----
ramp('ABCDEF','2a1440 54297a 8a4fc0 b98ae8 e4cdfb ffffff')
save('charged_crystal',img([
'............s...','.......A...sr...','......AEA.sr....','......AFDsssr...','.....AEFDCsr....','.....AEFDsrBA...','.s...AEFsDCBA...','.rs..AEFDDCBA...',
'..rsAAEFDDCBA...','.sssAEEFDDCBA...','..srAFEFDCCBA.s.','.srADFDEDCCBAsr.','.rAEFDCEDCBCDsss','..ADDCBEDCBBC.sr','..ACCBADCBAAAsr.','...AAAAAAAA..r..']))
# ---- 眠れる魔導書 ----
save('blank_grimoire',img(['................']*5+['.......ss.......','......srrs......','......r..r......','.......rr.......']+['................']*7),['irons_spellbooks:item/copper_spell_book'])
# ---- 放電共鳴器の部品 ----
EL=img(['.............rs.','..........s.rst.','...........rsts.','..........bcts..','.........bdesr..','........bdeca...','.......bdeca.s..','......bdeca.....',
'.....bdeca......','....hkeca.......','...hjlka........','..hjljh.........','.hjljh..........','.gijh...........','.ggh............','................'])
save('discharge_electrode',EL)
E2=EL.copy()
for x in range(16):
    for y in range(16):
        if E2.getpixel((x,y)) in (P['r'],P['s'],P['t']): E2.putpixel((x,y),(0,0,0,0))
save('incomplete_discharge_electrode',E2)
ramp('GHIJK','141a24 263140 3d4b5e 5b6d80 8395a4')
save('sleeping_core',img([
'................','.....gggggg.....','...ggjkkkjigg...','..gjkhhhhhhjig..','..gkhGGGGGGhig..','.gjhGG1221GGhig.','.gkhG123321GhIg.','.gkhG134431GhIg.',
'.gkhG134431GhIg.','.gkhG123321GhIg.','.gjhGG1221GGhIg.','..gjhGGGGGGhIg..','..gijhhhhhhIIg..','...ggiiiIIIgg...','.....gggggg.....','................']))
save('resonance_shell',img([
'................','...GGGGGGGGG....','..GJKKJJKJJIG...','.GJKJIIHIIJIHG..','.GKJIGGGGGGIHHG.','.GKIG......GHHG.','.GJIGG....GGIHG.','.GJHG......GIHG.',
'.GJIGG....GGIHG.','.GJIG......GHHG.','.GIJIGGGGGGIHHG.','.GIIJIIHIIIHHG..','..GHlkjkljkhG...','..GHjihjihihG...','...GGGGGGGGG....','................']))
# ---- 共鳴核(荒れているもの・鎮めたもの) ----
CORE=['................','.......z....s...','..s...KK.KK.....','....KKtTTTtKK.s.','...KtTzzTTTtK...','...KTzwzTsTtTK..','.z.KTzzTsTTttK..','..KtTTTssTTtTK..',
'..KtTTTTsTttTK..','..KTtTTsTTttK.z.','...KtTsTTtttK...','...KTtTTtttKK...','.s..KKtttKKK..s.','......KKK.......','....z......s....','................']
def crop_core(rows,m):
    im=Image.new('RGBA',(16,16),(0,0,0,0))
    for y,r in enumerate(rows):
        for x,ch in enumerate(r[:16]):
            if ch!='.': im.putpixel((x,y),hx(m[ch]))
    return im
CM={'K':'0c3350','t':'2391b0','T':'4bcbdc','z':'a2f1f2','w':'ffffff','s':'fff3a6'}
save('resonance_core',crop_core(CORE,CM))
CALM=['................','.....gggggg.....','...ggjllllkgg...','..gjgKKKKKKgkg..','..gjKtTTTTtKkg..','.gjKtTzzTTTtKig.','.glKTzwzTTTtKig.','.glKTzzTTTttKig.',
'.gkKTTTTTTttKig.','.gkKTTTTTtttKig.','.gjKtTTTttttKig.','..gjKtttttttKg..','..gigKKKKKKgig..','...ggijjjjigg...','.....gggggg.....','................']
save('tuned_core',crop_core(CALM,{**CM,'g':'1e2530','j':'8c9ca4','k':'bccac9','l':'eef6ee','i':'5f6e7a'}))
# ---- 生体回路の途中の部品 ----
AL=['................','................','................','........KKKK....','.....KKKllllK...','...KKllllPPmK...','..KlllPPmmPmmK..','.KllPPmPmmmPmK..',
'.KmPmmmPPmPPnK..','.KmmPPmmPPmnnK..','.KnmmmPPmmnnK...','..KnnmmmnnnK....','...KKnnnnKK.....','.....KKKK.......','................','................']
save('nerve_alloy',crop_core(AL,{'K':'3a0d18','l':'f0b0a4','m':'c95f58','n':'7d2f35','P':'ffe2a0'}))
BO=['................','..KKKKKKKKKKKK..','.KGGGGGGGGGGGgK.','.KGcGGGGGGGcGgK.','.KGGPPPGGPPPGgK.','.KGPGGGPPGGGPgK.','.KGPGrrrrrrGPgK.','.KGGPrRRRRrPGgK.',
'.KGGPrRRRRrPGgK.','.KGPGrrrrrrGPgK.','.KGPGGGPPGGGPgK.','.KGGPPPGGPPPGgK.','.KGcGGGGGGGcGgK.','.KggggggggggggK.','..KKKKKKKKKKKK..','................']
BM={'K':'10251c','G':'3f7f63','g':'2a5a45','c':'edc23c','P':'e08a80','r':'1f2f3a','R':'5f6e7a'}
save('incomplete_bio_board',crop_core([r.replace('P','G') for r in BO],BM))
save('bio_board',crop_core(BO,BM))
# ---- 4章: 体の改造の絵(24x24)と起動核 ----
# ---- 5章: 嵐のしずく・基板・電池 ----
def recolor(name,ramp_,keep=()):
    im=Image.open(T+name+'.png').convert('RGBA'); c=[hx(x) for x in ramp_.split()]; out=im.copy()
    for y in range(16):
        for x in range(16):
            p=im.getpixel((x,y))
            if not p[3] or keep and keep(p): continue
            v=(p[0]*3+p[1]*6+p[2])/2550; out.putpixel((x,y),c[min(len(c)-1,int(v*len(c)))][:3]+(p[3],))
    return out
STORM='160b33 2f1a6b 4b35a8 7a64dc b9adff f1eeff'
save('storm_droplet',crop_core(['................','.......1........','......131.......','......142.......','.....13421......','.....14532......','....1356421.....','....1455t321....','...1465tt4321...','...145tttt321...','...14554t4321...','...1345t43321...','....13t43321....','....1133321.....','......111.......','................'],
 {'1':'160b33','2':'2f1a6b','3':'4b35a8','4':'7a64dc','5':'b9adff','6':'f1eeff','t':'fff3a6'}))
SM={'K':'160b33','G':'4b35a8','g':'2f1a6b','c':'edc23c','P':'b9adff','r':'160b33','R':'fff3a6'}
save('incomplete_storm_board',crop_core([r.replace('P','G') for r in BO],{**SM,'R':'2f1a6b'}))
save('storm_board',crop_core(BO,SM))
save('storm_battery',recolor('rechargeable_battery',STORM,lambda p:p in [P[k] for k in 'qrst']))
from PIL import ImageDraw
AO=os.path.join(R,'../oritech/textures/gui/augment'); os.makedirs(AO,exist_ok=True)
def aug(name,rows,m):
    assert len(rows)==24 and all(len(r)==24 for r in rows),[(i,len(r)) for i,r in enumerate(rows) if len(r)!=24]
    im=Image.new('RGBA',(24,24),(0,0,0,0))
    for y,r in enumerate(rows):
        for x,ch in enumerate(r):
            if ch!='.': im.putpixel((x,y),hx(m[ch]))
    im.save(os.path.join(AO,name+'.png'))
def mirror(rows): return [r+r[::-1] for r in rows]
aug('mana_1',mirror([
'............','.........KKK','.......KKabb','......Kabbcc','.....Kabcbdc','.....Kbcbddb','.....Kbbdcbc','.....KdbbcKb','......KKdKKs','........KKsS',
'....t....KsS','...tTt..KKsS','....tKKKbKsS','....KbbKKbbS','...KbKK..KKs','..KbK..KKKbS','.tKK..Kbb.Kb','tTt..KbKK.Kb','.t..KbK...Ks','....KbK..Kbs','...tKK..KbKK','..tTt..tKK.t','...t..tTt.tT','.......t...t']),
 {'K':'3a0d18','a':'f7c9b8','b':'e08a80','c':'c95f58','d':'8c3a42','s':'edc23c','S':'fff3a6','t':'2391b0','T':'a2f1f2'})
aug('mana_2',mirror([
'..........KK','.........Kww','..KKKKKKKKwl','.KwwwwwwllwT','.KlKKKKKKKwT','..K.......Kl','...KKKKKKKKw','..KwwwwwllwT','.KwlKKKKKKwT','.KlK......Kl',
'.KgK.KKKKKKw','..K.KwwwllwT','...KwlKKKKwT','...KlK....Kl','...KgK.KKKKw','....K.KwwlwT','.....KwlKKwT','.....KlK..Kl','.....KgK.KKw','......K.KwlT','.......KwlKT','.......KgK.K','........K...','............']),
 {'K':'1d2a35','w':'eef6ee','l':'a9b9bd','g':'5f6e7a','T':'4bcbdc'})
aug('mana_3',[
'.........KKK............','........KabbK.KKK.......','........KbccKKabbK......','.....KKKKbcdKKbccK......','....KabbKbcdKabcdKKK....','...KabbbbKKKKbbKKabbK...','...KabbbbbbccbbbbbccdK..','..KabbbbbbbYYcbbbbccdK..','..KabbbbbbYYcbbbbbccdK..','..KabbbbbYYcbbbbbcccdK..',
'..KabbbbYYYYYYcbbbccdK..','..KbbbbbbccYYcbbbcccdK..','..KbbbbbbbYYcbbbbccddK..','...KbbbbbYYcbbbbcccdK...','...KbbbbYYcbbbbccccdK...','....KbbbYcbbbbccccdK....','....KKbbbbbbbccccdKK....','.....KKcbbbbccccdKK.....','......KKccccccddKK......','.......KKcccdddKK.......','........KKcddKK.........','.........KKKK...........','..........K.............','........................'],
 {'K':'3a0d18','a':'f7b0a4','b':'d84f52','c':'a92f3c','d':'6d1b2b','Y':'fff08a'})
AW=['.....KKKKKK.....','...KKjjkkjjKK...','..KjkKKKKKKkjK..','.KjKKooooooKKiK.','.KkKooRRRRooKiK.','KjKooRrYYrRooKiK','KjKoRrYwwYrRoKiK','KkKoRYwwwwYRoKiK','KkKoRYwwwwYRoKiK','KjKoRrYwwYrRoKhK','KiKooRrYYrRooKhK','.KiKooRRRRooKhK.','.KiKKooooooKKhK.','..KiiKKKKKKihK..','...KKhhiihhKK...','.....KKKKKK.....']
save('awakening_core',crop_core(AW,{'K':'141a24','j':'8c9ca4','k':'bccac9','i':'5f6e7a','h':'3d4b5e','o':'5a1016','R':'a3202a','r':'d8433a','Y':'ff9a5c','w':'fff0c8'}))
# 確認用: 元のmodの絵と並べる
cmp=['create:item/sturdy_sheet','irons_spellbooks:item/lightning_rune','irons_spellbooks:item/rare_ink','oritech:item/basic_battery','create:item/electron_tube','oritech:item/fluxite','create:item/copper_sheet','irons_spellbooks:item/copper_spell_book']
k=9;c=16*k+10;n=7
al=OUT+[('* '+t.split('/')[-1],Image.open(REF+t.split(':')[0]+'/textures/'+t.split(':')[1]+'.png').convert('RGBA').crop((0,0,16,16))) for t in cmp]
S=Image.new('RGBA',(n*c,((len(al)+n-1)//n)*(c+14)),(139,139,139,255));d=ImageDraw.Draw(S)
for i,(nm,im) in enumerate(al):
    b=im.resize((16*k,16*k),0);S.paste(b,(i%n*c+5,i//n*(c+14)+3),b);d.text((i%n*c+5,i//n*(c+14)+16*k+3),nm,fill='black')
S.save('/tmp/new.png')

# ---- 星の門(ブロック) ----
GB=R+'textures/block'; os.makedirs(GB,exist_ok=True)
GP={'0':'0d0820','1':'1d1440','2':'33246e','3':'5a45b0','4':'8f7ae6','5':'cfc2ff','6':'ffffff','c':'edc23c','d':'a8801f','s':'4fd8ff','t':'bff4ff'}
def gate(name,rows):
    im=Image.new('RGBA',(16,16))
    for y,r in enumerate(rows):
        assert len(r)==16,(name,y,len(r))
        for x,ch in enumerate(r): im.putpixel((x,y),hx(GP[ch])[:3]+(255,))
    im.save(f'{GB}/{name}.png')
half=lambda rows:[r+r[::-1] for r in rows]
gate('star_gate_side',half(['dccccccc','d1111111','d1222222','d1233332','d12300sm'.replace('m','s'),'d1230s0s','d12300ss','d123ss5t','d12300ss','d1230s0s','d12300ss','d1233332','d1222222','d1111111','d1100000','dddddddd']))
q=half(['dccccccc','c1111111','c12222s2','c1230000','c1203000','c1200s0s','c12000ss','c1s0ss5t'])
gate('star_gate_top',q+q[::-1])
b=half(['dddddddd','d1111111','d1222222','d1200000','d1201111','d1201222','d1201233','d1201234']); gate('star_gate_bottom',b+b[::-1])

# ---- 6章: 竜の鱗・無響の剣・星の塔 ----
save('dragon_scale',crop_core(['................','.......11.......','......1341......','.....135421.....','.....1354321....','....135543221...','....135443221...','...13554c43221..','...1355cc43221..','...135544c3221..','....1354432221..','....135443221...','.....13432211...','......133221....','.......1211.....','........1.......'],
 {'1':'120a1f','2':'2c1b47','3':'4a2f73','4':'7a55ad','5':'b79be0','c':'ff6fd0'}))
SB=['.............566','............5476','...........54765','..........54765.','.........54765..','........54765...','.......54765....','......54765.....','..gh.r5765......','..gdhrr65.......','...hdqrrh.......','...qgddqh.......','..ngghdgh.......','.nop..hgh.......','mpo.............','sm..............']
save('silent_sword',crop_core([r.replace('.','.') for r in SB],{'4':'e8ecf2','5':'0a0c12','6':'1b1f2b','7':'3a4152','g':'5b6478','d':'aab3c6','h':'171a24','r':'c6ccd9','q':'ffffff','n':'2a2d38','o':'4b5061','p':'717890','m':'e8ecf2','s':'0a0c12'}),parent='minecraft:item/handheld')
GP.update({'k':'5a2a14','e':'b5623a','f':'e59068','F':'ffc9a4'})
gate('star_tower_core_side',half(['dccccccc','d1111111','d1222222','d12kkkkk','d12eeeee','d12fffss','d123FFst','d12fffst','d12fffst','d123FFst','d12fffss','d12eeeee','d12kkkkk','d1222222','d1111111','dddddddd']))
q=half(['dccccccc','c1111111','c12kkkkk','c1keeeee','c1kefFFF','c1keF0ss','c1keF0st','c1keFsts']); gate('star_tower_core_top',q+q[::-1])
gate('star_coil_side',half(['01111111','keefFfee','keefFfee','kkeeeeek','01222ss2','keefFfee','keefFfee','kkeeeeek','01222ss2','keefFfee','keefFfee','kkeeeeek','01222ss2','keefFfee','kkeeeeek','00111111']))
q=half(['01111111','1kkkkkkk','1keeeeee','1kefffff','1kef0000','1kef0222','1kef02ss','1kef02st']); gate('star_coil_top',q+q[::-1])
gate('star_tower_tip_side',half(['0000000s','000000s5','00000s55','0000s455','0000s455','000s3455','000s3455','00s33455','00s33445','0s233445','0s233344','0s223334','dd222333','dcddddcc','dccccccc','dddddddd']))
q=half(['dddddddd','dccccccc','dc000000','dc0222ss','dc02334s','dc02345s','dc0s4556','dc0ss566']); gate('star_tower_tip_top',q+q[::-1])

# ---- クリアのごほうび: 星の心臓 ----
save('star_heart',crop_core(['.......3........','.......4........','......353.......','...2..454..2....','....3256523.....','....256t652.....','..1345tttt5431..','344556tWWt655443','..1345tttt5431..','....256t652.....','....3256523.....','...2..454..2....','......353.......','.......4........','.......3........','................'],
 {'1':'2a1030','2':'5a2358','3':'93407f','4':'d1689c','5':'ff9fc0','6':'ffd0c8','t':'fff3a6','W':'ffffff'}))
