# クエストに載せる説明図を作る。絵はすべて自作(他modの絵は使わない)
from PIL import Image,ImageDraw,ImageFont
import os
R=os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
T=R+'/kubejs/assets/kubejs/textures/'; O=T+'quest/'; os.makedirs(O,exist_ok=True)
F='/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc'
def font(s): return ImageFont.truetype(F,s,index=0)
BG='#1d2430'; BOX='#2b3545'; LINE='#55657d'; W='#f2f5f9'; SUB='#aebaca'; YE='#ffd257'; PU='#c792f5'; CY='#66d9ea'; GR='#9be28f'
P={'k':'#10151d','g':'#3d4b5e','G':'#5b6d80','l':'#8395a4','w':'#e8f0f6','c':'#a9502f','C':'#d2774a','o':'#f0a578','y':'#edc23c','Y':'#fff3a6','p':'#54297a','q':'#8a4fc0','P':'#b98ae8','L':'#e4cdfb','r':'#c0392b','R':'#ff8a3c','b':'#7a5232','B':'#a67a4a','t':'#2391b0','T':'#4bcbdc','z':'#a2f1f2'}
def px(rows):
    im=Image.new('RGBA',(16,16),(0,0,0,0))
    for y,r in enumerate(rows):
        for x,ch in enumerate(r[:16]):
            if ch!='.': im.putpixel((x,y),tuple(int(P[ch][i:i+2],16) for i in(1,3,5))+(255,))
    return im
GEN=px(['................','.kkkkkkkkkkkkkk.','.kGGGGGGGGGGGgk.','.kGllllllllllgk.','.kGlggggggggggk.','.kGlgCCCCCCCggk.','.kGlgooooooCggk.','.kGlggggggggggk.','.kGkkkkkkkkkkgk.','.kGkRRkRRRkRkgk.','.kGkRyRRyRRRkgk.','.kGkyYyyYyyRkgk.','.kGkYYYYYYyykgk.','.kGgggggggggggk.','.kkkkkkkkkkkkkk.','................'])
RES=px(['.y....y..y....y.','.Yy..yYyyYy..yY.','..CC..yYYy..CC..','..CoC..yy..CoC..','...CoC.kk.CoC...','....CoktTkoC....','...kkktzTkkkk...','..kGktTzTtkGgk..','..klktTzTtkGgk..','..klktTTTtkGgk..','..klgktTtkgGgk..','..klGgkkkkgGgk..','..klGGGGGGGGgk..','..kgggggggggggk.','..kkkkkkkkkkkkk.','................'])
JAR=px(['................','..BBBBBBBBBBBB..','..bbbbbbbbbbbb..','...w........w...','...w........w...','...wPPPLPPPPw...','...wPqPPPqPPw...','...wqPPLPPPqw...','...wPPqPPqPPw...','...wqPPPLPPqw...','...wPqPPPPqPw...','...wqqqPqqqqw...','...wwwwwwwwww...','..BBBBBBBBBBBB..','..bbbbbbbbbbbb..','................'])
CHA=px(['................','.BBBBBBBBBBBBBB.','.bCbbbbbbbbbbCb.','.bC..........Cb.','.b.....pp.....b.','.b....pLPp....b.','.b...pLPPqp...b.','.b...pLPqqp...b.','.b...pPPqqp...b.','.b...pPqqqp...b.','.b....pqqp....b.','.b.....pp.....b.','.bC..........Cb.','.BBBBBBBBBBBBBB.','.bbbbbbbbbbbbbb.','................'])
GEM=px(['................','......pppp......','....ppPLqqpp....','...pLLPPqqqqp...','..pLLPPPqqqqqp..','..pLwPPPPqqqqp..','.pLLPPPPPPqqqqp.','.pLPPPPPPPPqqqp.','.pPPPPqPPPPqqqp.','.pPPPPPqPPqqqqp.','.pPPPPPPPqqqqqp.','..pqPPPPqqqqqp..','..pqqqqqqqqqqp..','...pqqqqqqqqp...','....ppqqqqpp....','......pppp......'])
APP=px(['................','.......yy.......','......yYYy......','..yy...yy...yy..','...yy......yy...','....yy....yy....','.....yyyyyy.....','....kggggggk....','...kgllllllgk...','...kglPPPPlgk...','...kglPLLPlgk...','...kglPPPPlgk...','...kgllllllgk...','..kkggggggggkk..','..kGGGGGGGGGGk..','..kkkkkkkkkkkk..'])
PED=px(['................']*2+['..kkkkkkkkkkkk..','..klllllllllgk..','..kGGGGGGGGGgk..','...kkkkkkkkkk...','.....kGGGgk.....','.....klGGgk.....','.....klGGgk.....','.....klGGgk.....','.....klGGgk.....','....kkkkkkkk....','...klGGGGGGgk...','...kGGGGGGGgk...','...kkkkkkkkkk...','................'])
CHE=px(['................','.bbbbbbbbbbbbbb.','.bBBBBBBBBBBBBb.','.bBBBBBBBBBBBBb.','.bBBBBBBBBBBBBb.','.bbbbbbllbbbbbb.','.bBBBBBllBBBBBb.','.bBBBBBggBBBBBb.','.bBBBBBBBBBBBBb.','.bBBBBBBBBBBBBb.','.bBBBBBBBBBBBBb.','.bBBBBBBBBBBBBb.','.bBBBBBBBBBBBBb.','.bbbbbbbbbbbbbb.','................','................'])
NOD=px(['................']*3+['....kkkkkkkk....','...krrrrrrrrk...','...krRRRRRRrk...','...krRwwwwRrk...','...krRwYYwRrk...','...krRwYYwRrk...','...krRwwwwRrk...','...krRRRRRRrk...','...krrrrrrrrk...','....kkkkkkkk....']+['................']*3)
BAT=Image.open(T+'item/crude_battery.png').convert('RGBA')
BOLT=Image.open(T+'item/storm_mana_crystal.png').convert('RGBA')
class C:
    def __init__(s,w,h): s.im=Image.new('RGBA',(w,h),BG); s.d=ImageDraw.Draw(s.im)
    def text(s,x,y,t,size=26,col=W): s.d.text((x,y),t,font=font(size),fill=col,anchor='mm')
    def icon(s,im,x,y,k=6): b=im.resize((16*k,16*k),0); s.im.alpha_composite(b,(int(x-8*k),int(y-8*k)))
    def box(s,x,y,w,h,col=BOX,line=LINE): s.d.rounded_rectangle((x,y,x+w,y+h),12,fill=col,outline=line,width=3)
    def arrow(s,x1,y,x2,col,label=None,size=24):
        s.d.line((x1,y,x2-14,y),fill=col,width=8); s.d.polygon([(x2,y),(x2-22,y-15),(x2-22,y+15)],fill=col)
        if label: s.text((x1+x2)/2,y-30,label,size,col)
    def save(s,n): s.im.convert('RGB').save(O+n+'.png'); print(n,s.im.size)
# 1. 自分が使う: 電池→マナ→魔法
c=C(900,330)
c.text(450,32,'自分が魔法を撃つとき',30,YE)
for x,im,t,u in((130,BAT,'電池を持つ','中の電気 200'),(450,None,'マナになる','一度に 100まで'),(770,BOLT,'魔法を撃つ','轟雷穿は 10')):
    c.box(x-110,65,220,235)
    if im: c.icon(im,x,140,7)
    c.text(x,225,t,30); c.text(x,268,u,24,SUB)
c.d.rounded_rectangle((360,118,540,162),10,fill='#10151d',outline=CY,width=4); c.d.rectangle((368,126,532,154),fill='#2391b0'); c.text(450,139,'100/100',24)
c.arrow(246,150,336,YE); c.arrow(566,150,656,CY)
c.save('mana')
# 2. 機械が使う: 電気→ソース→結晶
c=C(1000,360)
c.text(500,32,'機械で魔法の品を作るとき',30,PU)
for x,im,t,u in((105,GEN,'発電機','電気を作る'),(368,RES,'放電共鳴器','ソースに変える'),(632,JAR,'ソース瓶','ためておく'),(895,CHA,'チェンバー','結晶に込める')):
    c.box(x-95,95,190,215); c.icon(im,x,160,6); c.text(x,237,t,27); c.text(x,278,u,22,SUB)
c.arrow(204,160,270,YE); c.arrow(467,160,534,PU); c.arrow(731,160,797,PU)
c.text(237,76,'電気',26,YE); c.text(500,76,'ソース',26,PU); c.text(764,76,'ソース',26,PU)
c.text(500,336,'電気 10万FE  →  ソース 1,000  →  マナの結晶 1個',27,GR)
c.save('source')
# 3. エンチャント装置の置き方(上から見た図)
c=C(900,470); k=66
c.text(300,30,'上から見た置き方',28,YE)
ox,oy=300,255
for i in range(-2,3):
    for j in range(-2,3): c.d.rectangle((ox+i*k-k/2+2,oy+j*k-k/2+2,ox+i*k+k/2-2,oy+j*k+k/2-2),fill='#232c3a')
c.icon(APP,ox,oy,4)
for i,j in((0,-2),(-2,0),(2,0)): c.icon(PED,ox+i*k,oy+j*k,4)
c.icon(JAR,ox+2*k,oy+2*k,4)
for y,im,t,u in((95,APP,'エンチャント装置','下に儀式コアを置く'),(205,PED,'儀式の台座','材料を1個ずつ載せる'),(315,JAR,'ソース瓶','10ブロック以内')):
    c.icon(im,600,y,5); c.d.text((655,y-32),t,font=font(27),fill=W); c.d.text((655,y+4),u,font=font(21),fill=SUB)
c.d.text((560,385),'最後に真ん中の材料を持って',font=font(23),fill=GR); c.d.text((560,418),'装置を右クリック',font=font(23),fill=GR)
c.save('apparatus')
# 4. レーザーで自動化
c=C(1000,520)
c.text(500,30,'レーザーで自動化',30,'#ff8a6a')
def beam(a,b,col): c.d.line((*a,*b),fill=col,width=6)
hub=(330,275)
A=dict(chest=(110,275),p1=(560,95),p2=(560,205),p3=(560,360),app=(800,235),out=(800,430))
for n in('p1','p2','p3'): beam(hub,(A[n][0]-75,A[n][1]),'#ff5a4a')
beam(hub,(800-75,275),'#ff5a4a'); beam((800,315),(800,375),CY); beam((185,275),hub,'#ff5a4a')
c.icon(CHE,*A['chest'],6); c.text(110,345,'材料の箱',24); c.text(110,378,'カード：取り出す',24,YE)
c.icon(NOD,*hub,6); c.text(330,345,'レーザーノード',24)
for n,t in(('p1','マナの結晶だけ'),('p2','共鳴結晶だけ'),('p3','共鳴結晶だけ')):
    x,y=A[n]; c.icon(NOD,x-60,y,3); c.icon(PED,x,y,5); c.text(x+112,y,t,22,SUB)
c.icon(NOD,725,275,3); c.icon(APP,*A['app'],7); c.text(800,155,'マナの結晶だけ',23,SUB)
c.icon(NOD,800,315,3); c.icon(CHE,*A['out'],5); c.text(905,430,'できた結晶',22)
c.text(370,445,'赤：材料（チャンネル0）',25,'#ff8a7a'); c.text(370,485,'水色：完成品（チャンネル1）',25,CY)
c.save('laser')
