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
# 確認用: 元のmodの絵と並べる
cmp=['create:item/sturdy_sheet','irons_spellbooks:item/lightning_rune','irons_spellbooks:item/rare_ink','oritech:item/basic_battery','create:item/electron_tube','oritech:item/fluxite','create:item/copper_sheet','irons_spellbooks:item/copper_spell_book']
k=9;c=16*k+10;n=7
al=OUT+[('* '+t.split('/')[-1],Image.open(REF+t.split(':')[0]+'/textures/'+t.split(':')[1]+'.png').convert('RGBA').crop((0,0,16,16))) for t in cmp]
S=Image.new('RGBA',(n*c,((len(al)+n-1)//n)*(c+14)),(139,139,139,255));d=ImageDraw.Draw(S)
for i,(nm,im) in enumerate(al):
    b=im.resize((16*k,16*k),0);S.paste(b,(i%n*c+5,i//n*(c+14)+3),b);d.text((i%n*c+5,i//n*(c+14)+16*k+3),nm,fill='black')
S.save('/tmp/new.png')
