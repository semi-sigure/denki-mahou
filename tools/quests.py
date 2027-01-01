import os,json
R=os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
Q=f'{R}/config/ftbquests/quests'
def h(kind,n): return f'{kind}{n:015X}'   # 1=章 2=クエスト 3=課題 4=報酬
CH='1000000000000001'
def item(i,n=1,title=None): return dict(t='item',id=i,n=n,title=title)
def check(title): return dict(t='checkmark',title=title)
def adv(a,title,icon): return dict(t='advancement',adv=a,title=title,icon=icon)
def image(n,w,h): return f'{{image:kubejs:textures/quest/{n}.png width:{w} height:{h} align:center}}'
# key: (x,y,形,大きさ,任意,前提,アイコン,題,副題,本文,課題,報酬)
def kill(e,n,title): return dict(t='kill',e=e,n=n,title=title)
D=[]
def q(key,x,y,deps,title,sub,desc,tasks,rew=(),icon=None,shape=None,size=None,opt=False,ch=1):
    D.append(dict(ch=ch,key=key,x=x,y=y,deps=deps,title=title,sub=sub,desc=desc,tasks=tasks,rew=rew,icon=icon,shape=shape,size=size,opt=opt))

q('start',0,0,[], '才能のない魔法使い','はじまり',[
 'この世界の魔法は、結晶が放つ音のない響き「&b星鳴り（ほしなり）&r」から生まれる。',
 '才能のある者は、自分の体で結晶を鳴らせる。&6あなたには、その才能がない。&r',
 '',
 'だが、結晶を鳴らす方法は1つではない。',
 '電気だ。高い電圧で放電させれば、結晶は無理やりにでも鳴る。',
 '',
 '才能がないなら、工業で魔法使いになればいい。'],
 [check('工業で魔法使いになる')],[('minecraft:bread',8)],icon='irons_spellbooks:lightning_rune',shape='hexagon',size=1.5)

q('iron',2.5,0,['start'],'手で掘れるのは、ここまで','石は深いほど硬い',[
 'まずは普通に鉄を集めよう。プレス機に鉄ブロックを使うので、多めに必要になる。',
 '',
 'この世界の石は、&6深いほど硬い&r。掘るのにかかる時間はこう変わる。',
 'Y16以上：いつもどおり',
 'Y0〜15：3倍',
 'Y-1〜-32：20倍',
 'Y-33より下：50倍',
 '',
 '鉄はY16より上で十分に見つかる。深く潜るのは、魔法を手に入れてからだ。'],
 [item('minecraft:iron_ingot',16)],[('minecraft:torch',16)])

q('metal',5,-2,['iron'],'銅と亜鉛','電気のもと',[
 '種類の違う2つの金属があれば、電気を起こせる。',
 '',
 '亜鉛鉱石はCreateの鉱石。銅と同じように、掘ってかまどで焼く。'],
 [item('minecraft:copper_ingot',8),item('create:zinc_ingot',4)],[('minecraft:paper',6)])

q('battery',7.5,-2,['metal'],'粗末な電池','電気を持ち歩く',[
 '銅・紙・亜鉛を縦に並べるだけの、使い切りの電池。',
 '',
 '持っているだけで、&6中の電気がマナに変わる&r。',
 'マナは、自分が魔法を撃つための力だ。',
 '',
 image('mana',200,73),
 '',
 '電池1個で、マナ200ぶん。',
 '電池がなければ、マナは0。魔法は使えない。',
 '使い切った電池は消える。',
 '',
 '紙は、報酬のほかにサトウキビからも作れる。'],
 [item('kubejs:crude_battery',1)],[('minecraft:paper',3)],shape='gear')

q('alloy',5,1,['iron'],'安山岩合金','Createの基本素材',[
 '安山岩と鉄塊を、たがい違いに2個ずつ並べて作る。',
 '',
 'Createの機械は、ほとんどがこの合金から始まる。'],
 [item('create:andesite_alloy',12)],[('create:andesite_alloy',4)])

q('wheel',7.5,0,['alloy'],'水の力','最初の動力',[
 '水車に水を流すと回りはじめる。回転はシャフトと歯車で機械まで運ぶ。',
 '',
 '回転が機械に届いていれば、機械は動く。遠くまで運ぶより、水車のすぐ近くに機械を置くほうが楽だ。'],
 [item('create:water_wheel',1),item('create:shaft',4)],[('create:shaft',4),('create:cogwheel',4)])

q('casing',7.5,2,['alloy'],'安山岩ケーシング','機械の体',[
 '樹皮をはいだ原木を置き、安山岩合金を持って右クリックする。',
 '作業台では作れないので注意。',
 '',
 'プレス、ソー、デポで1個ずつ使う。'],
 [item('create:andesite_casing',3)],[('create:andesite_casing',1)])

q('press',10,0,['wheel','casing'],'メカニカルプレス','押しつぶす機械',[
 'シャフト、安山岩ケーシング、鉄ブロックを縦に並べて作る。',
 '',
 '&6デポの2マス上&rに置き、間を1マス空ける。回転をつなぐと、デポに置いた物をプレスしてくれる。'],
 [item('create:mechanical_press',1)],[('minecraft:iron_ingot',4)])

q('depot',10,2,['casing'],'デポ','アイテムを置く台',[
 'アイテムを持って右クリックで置き、素手の右クリックで取る。',
 '',
 'プレスする物は、この上に置く。'],
 [item('create:depot',1)],[('minecraft:bread',4)])

q('sheet',12.5,0,['press','depot'],'銅の板','はじめてのプレス',[
 '銅インゴットをデポに置いて、プレスする。',
 '',
 '同じやり方で鉄の板も作れる。このあとメカニカルソーに3枚使うので、一緒に作っておこう。'],
 [item('create:copper_sheet',4),item('create:iron_sheet',3)],[('minecraft:redstone',4)])

q('plate',15,0,['sheet'],'ルーン基板','雷を刻む板',[
 'レッドストーンのまわりに、銅の板を十字に4枚並べる。',
 '',
 'これが雷のルーンの土台になる。'],
 [item('kubejs:rune_plate',1)],[('create:copper_sheet',4)])

q('saw',15,2,['sheet'],'メカニカルソー','切り込みを入れる機械',[
 '鉄の板3枚、鉄インゴット、安山岩ケーシングで作る。',
 '',
 '&6刃が上を向くように置き&r、回転をつないで、刃の上に物を落とすと加工できる。'],
 [item('create:mechanical_saw',1)],[('minecraft:iron_ingot',4)])

q('rune',17.5,0,['plate','saw'],'雷のルーン','才能の代わりに、工業で刻む',[
 '本来は魔法使いが作るルーンを、機械で作る。',
 '',
 'ルーン基板を、次の順番で加工する。',
 '&61. プレス　2. ソー　3. もう一度プレス&r',
 '',
 'これを&63周&r。全部で9回の加工で完成する。',
 '途中のルーンにカーソルを合わせると、次にやることが出る。JEIでも順番を確認できる。'],
 [item('irons_spellbooks:lightning_rune',1)],[('minecraft:redstone',4)],shape='hexagon',size=1.5)

q('diary',17.5,-2,['gem'],'薄っぺらい日記','中身のない魔導書',[
 '紙6枚、銅インゴット2個、糸1本で作る。',
 '',
 '名前のとおり、まだ何の魔法も書かれていない。'],
 [item('irons_spellbooks:copper_spell_book',1)],[('minecraft:string',2)])

q('grimoire',20,0,['rune','diary'],'電池式の魔導書','轟雷穿、装填',[
 '&61. 作業台&r：薄っぺらい日記、雷のルーン、マナの結晶を合わせて「眠れる魔導書」にする。',
 '&62. 注入チェンバー&r：眠れる魔導書を入れて、約50秒待つ。',
 '',
 '空だった器が、初めて満ちる。',
 '器は、誰の体にもある。才能のある者は自分で満たし、あなたは電気で満たす。',
 '',
 '最初から魔法「&6轟雷穿（ごうらいせん）&r」が入っている。',
 '手に持って右クリックすると、魔導書のスロットに装備できる。'],
 [item('kubejs:battery_grimoire',1)],[('kubejs:crude_battery',1)],shape='gear',size=1.25)

q('dig',22.5,0,['grimoire'],'最初の雷','才能なんて、いらなかった',[
 '電池を持ち、石を見て、「選択した呪文を唱える」キーを押す。',
 'キーは、設定の「操作設定」で確認できる。',
 '',
 '見ている面が&63x3&rで砕ける。',
 '1回で電池を10使う。電池1個で20回撃てる。',
 '',
 '放電の音が消えたとき、目の前の石も消えている。',
 'あなたはもう、魔法使いだ。'],
 [adv('kubejs:lightning_dig','轟雷穿で石を砕く','kubejs:battery_grimoire')],[('kubejs:crude_battery',2)],icon='minecraft:lightning_rod',shape='hexagon',size=2)

q('spare',22.5,-2,['dig'],'予備の電池','電池が切れたら、ただの人',[
 '深い場所で電池が切れると、つるはしで帰り道を掘ることになる。',
 'Y-40の深層岩は、鉄のつるはしだと1個に約40秒かかる。',
 '',
 '潜る前に、予備を用意しておこう。減りかけの電池から先に使われる。'],
 [item('kubejs:crude_battery',4)],[('minecraft:cooked_beef',8)],opt=True)

q('deep',25,0,['dig'],'深層へ','つるはしでは届かない場所',[
 'Y0より下で、轟雷穿を使う。',
 '',
 '手なら20倍、さらに深ければ50倍の時間がかかる石も、雷なら一瞬だ。'],
 [adv('kubejs:deep_lightning_dig','Y0より下で轟雷穿を撃つ','minecraft:deepslate')],[('kubejs:crude_battery',2)],icon='minecraft:deepslate')

q('diamond',27.5,0,['deep'],'雷が照らしたもの','深層の宝',[
 'ダイヤモンドは、深いほど見つかりやすい。',
 '',
 '轟雷穿は鉱石も砕く。見つけたら、そのまま撃てばいい。'],
 [item('minecraft:diamond',3)],[('minecraft:experience_bottle',8)])

q('tnt',20,2,['rune'],'雷仕込みのTNT','深い石を壊せる唯一の爆弾',[
 '真ん中の火薬を、雷のルーンに替えて作る。',
 '',
 'クリーパーの爆発では、Y16より下の硬い石は壊れない。壊せるのはTNTだけだ。',
 '',
 '&c爆発に巻き込まれないように、離れて使うこと。&r'],
 [item('minecraft:tnt',1)],[('minecraft:gunpowder',4)],opt=True)

q('scroll',2.5,2,['start'],'拾いものの魔法','スクロールの手に入れ方',[
 '一度きりの使い捨ての魔法。その代わり、&6電池がなくても使える&r。',
 '電池が切れたときの、最後の切り札にしよう。',
 '',
 '&b近場で探すなら&r',
 'ダンジョン、廃坑、砂漠の寺院、村の聖堂、荒廃したポータルなどの宝箱：約3割',
 'ネクロマンサー（夜や洞窟に出る）：倒すと約4分の1で落とす',
 '',
 '&b魔法使いを狙うなら&r',
 '紅蓮術師、氷魔術師、アーキヴォーカー：倒すとほぼ必ず落とす',
 '森や平原の塔、雪山の塔、砦に住んでいる。建物の宝箱にも入っている。',
 '',
 '&b危険な場所&r',
 'ネザー要塞の宝箱：約6割　　古代都市の宝箱：約7割',
 '要塞の図書館：ほぼ必ず'],
 [item('irons_spellbooks:scroll',1)],[('minecraft:bread',4)],opt=True)

q('end',30,0,['diamond'],'つづく','第1章 おわり',[
 '深層で雷を放つたび、まわりの結晶が鳴る。',
 '',
 'その星鳴りに、何かが引き寄せられている気がする。',
 '',
 '第2章「共鳴する深層」へ。'],
 [check('第1章を終える')],[],icon='minecraft:writable_book',shape='hexagon',size=1.5)

# --- 遊んでいるワールドの進み具合を壊さないよう、追加分は必ず末尾に足す(番号がIDになる) ---
q('sword',7.5,-4,['battery'],'帯電剣','攻撃魔法を覚えるまでのつなぎ',[
 '銅インゴット2個、レッドストーン、棒で作る。',
 '',
 'ふだんは木の剣と同じ弱さ。だが&6電池を持っていると電気が乗り&r、威力が上がって相手の動きも鈍る。',
 '1発で電池を2使う。連打した弱い一撃には乗らない。',
 '',
 '戦うか、掘るか。電気の使い道は自分で決めよう。'],
 [item('kubejs:charged_sword',1)],[('minecraft:cooked_beef',4)],opt=True)

q('omen',0,0,['deep'],'深層の気配','星鳴りは、敵も呼ぶ',[
 'Y0より下の敵には、星鳴りに染まった「&b共鳴した敵&r」が混じる。',
 '体から火花が散っているのが目印だ。',
 '',
 'ゾンビ：感電させてくる',
 'スケルトン：離れて雷の槍を撃つ',
 'クリーパー：帯電している。近づかれる前に倒そう',
 '',
 '&6深層で轟雷穿を20回撃つ&rと、星鳴りに引かれて1体が現れる。'],
 [check('深層で戦う準備をする')],[('minecraft:cooked_beef',8),('minecraft:shield',1)],icon='minecraft:creeper_head',shape='hexagon',size=1.5,ch=2)

q('crystal',2.5,0,['omen'],'共鳴結晶','倒した敵が残すもの',[
 '共鳴した敵を倒すと、必ず1個落とす。',
 '',
 '鳴り続ける結晶。電気なしでも、わずかに魔法の素を生み出している。',
 '',
 '攻撃魔法がないうちは、帯電剣で戦おう。'],
 [item('kubejs:resonant_crystal',1)],[('kubejs:crude_battery',2)],shape='gear',ch=2)

q('rplate',5,0,['crystal'],'共鳴基板','結晶でルーンを囲む',[
 '雷のルーンを、共鳴結晶4個で十字に囲む。'],
 [item('kubejs:resonant_plate',1)],[('minecraft:redstone',4)],ch=2)

q('srune',7.5,0,['rplate'],'雷撃のルーン','2つ目のルーン',[
 '雷のルーンと同じ機械で作れる。',
 '',
 '&61. プレス　2. ソー　3. もう一度プレス&r',
 '',
 '今度は&65周&r。全部で15回の加工になる。',
 '手で運ぶのが面倒になってきたら、ベルトで流れ作業にする頃合いだ。'],
 [item('kubejs:storm_rune',1)],[('kubejs:resonant_crystal',1)],shape='hexagon',size=1.5,ch=2)

q('sbook',10,0,['srune','rcrystal'],'電池式の魔導書・改','ついに、攻撃魔法',[
 'エンチャント装置で作る。真ん中に&6電池式の魔導書&r、台座に&6雷撃のルーン&rと&6共鳴のマナ結晶&r。',
 'ソースは2,000使う。',
 '',
 '轟雷穿に加えて、雷の槍「&bライトニングランス&r」が使える。',
 '構えてから撃つまでに少し時間がかかるが、威力は高い。',
 '',
 '&61発で電池を50使う&r。電池1個で4発しか撃てない。',
 '魔法の切り替えは、設定の「操作設定」にある「スペルホイールを開く」キーで。'],
 [item('kubejs:storm_grimoire',1)],[('kubejs:crude_battery',4)],shape='gear',size=1.5,ch=2)

q('mixer',5,2.5,['crystal'],'混ぜる機械','巻物工業の入口',[
 '鉢の2マス上にメカニカルミキサーを置き、間を1マス空ける。',
 'ミキサーは&6横に置いた歯車&rで回す。ゆっくりすぎると動かない。',
 '',
 'これで、液体と材料を混ぜられる。'],
 [item('create:mechanical_mixer',1),item('create:basin',1)],[('create:andesite_alloy',8)],ch=2)

q('melt',7.5,2.5,['mixer'],'巻物を溶かす','いらない巻物は材料に',[
 '使わないスクロールを、水と一緒にミキサーで混ぜる。',
 '',
 '巻物の等級に合った&6インク&rと、&6秘術のエッセンス&rに戻る。',
 '強い巻物ほど、上等なインクになる。',
 '',
 '錬金術師の大釜でも溶かせるが、半分は失敗する。工業なら必ず成功する。'],
 [item('irons_spellbooks:arcane_essence',1)],[('minecraft:glass_bottle',4)],ch=2,opt=True)

q('ink1',7.5,4.5,['mixer'],'下位のインク','混ぜるだけで作れる',[
 '巻物は、インクの等級で強さが決まる。',
 '',
 'コモン：共鳴結晶、黒い染料、水',
 'アンコモン：共鳴結晶、銅の板、コモンインク2本ぶん',
 '',
 'できたインクは液体なので、アイテム注液口か大釜でガラス瓶に詰める。'],
 [item('irons_spellbooks:uncommon_ink',1)],[('kubejs:resonant_crystal',1)],ch=2,opt=True)

q('forge',10,6,['ink1'],'スクロールフォージ','巻物を自分で作る',[
 'インク、紙、魔法の種類を決める触媒を入れると、好きな巻物が作れる。',
 '雷の魔法なら、触媒は「雷入りの瓶」。',
 '',
 '作れる巻物の強さは、入れたインクの等級まで。'],
 [item('irons_spellbooks:scroll_forge',1)],[('minecraft:paper',8)],opt=True,ch=2)

q('ink3',10,4.5,['ink1'],'レアインク','ここからは組立ライン',[
 '上位のインクは、大釜では作れない。機械を並べた組立ラインが必要だ。',
 '',
 'アンコモンインクに、次の加工を&62周&r。',
 '&61. デプロイヤーで鉄の板　2. プレス　3. 注液口でアンコモンインク&r',
 '',
 'デプロイヤーには真鍮が要る。'],
 [item('irons_spellbooks:rare_ink',1)],[('kubejs:resonant_crystal',2)],opt=True,ch=2)

q('ink4',12.5,4.5,['ink3'],'エピックインク','全12工程',[
 'レアインクに、次の加工を&63周&r。',
 '&61. デプロイヤーで金の板　2. プレス　3. デプロイヤーで共鳴結晶　4. 注液口でレアインク&r'],
 [item('irons_spellbooks:epic_ink',1)],[('kubejs:resonant_crystal',4)],opt=True,ch=2)

q('ink5',15,4.5,['ink4'],'レジェンダリーインク','全30工程の最高峰',[
 'エピックインクに、次の加工を&65周&r。',
 '&61. 精密機構　2. プレス　3. 共鳴結晶　4. ソー　5. アメジストの欠片　6. エピックインク&r',
 '',
 '固体はデプロイヤー、液体は注液口。',
 '手作業ではまず無理だ。工場を建てよう。'],
 [item('irons_spellbooks:legendary_ink',1)],[('minecraft:experience_bottle',16)],opt=True,shape='hexagon',size=1.5,ch=2)

q('end2',17.5,0,['king_story','core'],'つづく','第2章 おわり',[
 '使い切りの電池では、いつか限界が来る。',
 'もっと大きな電気が必要だ。',
 '',
 '第3章では、もっと大きな電気と、空から来た結晶を追いかける。',
 '',
 '&7（いまの試作はここまで。面白かった所、面倒だった所をメモしておこう）&r'],
 [check('第2章を終える')],[],icon='minecraft:writable_book',shape='hexagon',size=1.5,ch=2)

q('king',12.5,0,['sbook','letter'],'死せる王','鳴りやまない結晶',[
 '共鳴器に返ってきた響きの主は、300年鳴り続ける王だという。',
 '',
 '&b倒しにいく理由&r',
 'この響きがあるかぎり、共鳴した敵は増え続ける。',
 'そして、王の結晶があれば&6マナの上限を上げられる&r。',
 '',
 '&b居場所&r',
 '地下のどこかに、カタコンベと呼ばれる古い墓所がある。高さはY-40〜20のあたり。森や平原など、広い範囲の地下に埋まっている。',
 '',
 '一番奥に、玉座に座った亡骸がある。&6近づくか触れると、王が目を覚ます。&r',
 '',
 '体力は500。電池は多めに、予備の装備も持っていこう。'],
 [kill('irons_spellbooks:dead_king',1,'死せる王を倒す')],[('kubejs:resonant_crystal',8)],icon='irons_spellbooks:blood_staff',shape='hexagon',size=1.5,ch=2)

# ---- ボスの生い立ち。倒した直後につながる、押すだけのクエストになる ----
# key: (名前, 副題, 生い立ち, 分かること)。追加modが入ったら story(...) を呼ぶだけでクエストになる
STORY={
'king':('死せる王','民を守った王',['300年前、結晶でできた星が落ちてきた。','国王は民を守ろうと、星鳴りを一人で受け止めた。','','だが同調しきれず、死ねない体になった。','300年のあいだ、王はここで座り続けていた。'],['王は、良い王だった。','今の国は、家臣が王の座を奪って作ったものだ。']),
'lich':('Night Lich','届かなかった手紙',['王に仕えた宮廷魔術師。','苦しむ王を救おうと、不死の術をかけた。','','術は成功した。だから、王の苦しみは終わらなくなった。','彼は塔にこもり、術を解く方法を今も探していた。'],['夜空を飛ぶ魂の星は、王への謝罪の手紙だった。','一通も、届いていない。']),
'maledictus':('Maledictus','裏切り者と呼ばれた騎士',['王の騎士団長。','家臣が王座を奪おうとしたとき、一人だけ逆らった。','','反逆者として氷の牢に入れられ、そこで死んだ。','恨みが墓石に残り、鎧だけが今も動いていた。'],['国の歴史書には、裏切り者と書かれている。','最後まで裏切らなかったのは、彼だけだった。']),
'tyros':('タイロス','最初の魔法使い',['星鳴りに、最初に同調した人間。','暴れる星鳴りを自分の炎で焼き、多くの人を救った。','','燃え尽きたあとも、残り火が空を見張っていた。','二度と、星が落ちないように。'],['魔法は、支配するためではなく、','人を守るために始まった。']),
'ignis':('Ignis','師を待つ弟子',['タイロスの一番弟子。','師の炎を受け継いだが、認められたい気持ちが強すぎて、炎にのまれた。','','闘技場で、師に見せるための戦いを続けていた。'],['師はとっくに燃え尽きていた。','彼は、それを最後まで知らなかった。']),
'gauntlet':('Nether Gauntlet','捨てられた片腕',['300年前、才能のない技師がいた。','魔法使いに対抗する兵器を作ろうとし、最初にできたのがこの片腕だ。','','止まらなくなり、ネザーに捨てられた。','命令がないまま、300年拳を握っていた。'],['腕の内側に、巻物の設計図の下書きがある。','巻物は、国の発明ではないらしい。']),
'monstrosity':('Netherite Monstrosity','炉の主',['技師に部品を作っていた鍛冶師。','国に炉ごと襲われ、溶けた金属と混ざって怪物になった。','','それでも、炉の前を離れなかった。'],['国は、技師に関わった人を全員消していた。','何を、そこまで隠したかったのか。']),
'wroughtnaut':('Ferrous Wroughtnaut','背中の傷',['技師の護衛をしていた、才能のない兵士。','技師を逃がすため、一人で通路に立ちふさがった。','','正面からは、誰も彼を倒せなかった。','だから、背中から刺された。'],['刺したのは、信じていた味方だった。','今も、弱点は背中だけだ。']),
'harbinger':('The Harbinger','目覚めなかった兵器',['技師の最後の作品。','才能のない人を、魔法使いから守るために作られた。','','完成した日に、技師は捕まった。','守る相手を知らないまま、300年眠っていた。'],['技師の手記が残っている。','&6「巻物は、才能のない人のために作った。使っても、怪物になどならない」&r','国の教えは、嘘だった。']),
'leviathan':('Leviathan','都を沈めた守り神',['海の都を守っていた生き物。','星の欠片が海に落ちたとき、都を守ろうと飲み込んだ。','','星鳴りに正気を奪われ、自分の手で都を沈めた。'],['都の壁に、最後の言葉が残っている。','&6「どうか、あの子を責めないで」&r']),
'scylla':('Scylla','嵐の巫女',['海の都の、ただ一人の生き残り。','都が沈んだ日から、嵐で海を閉ざしている。','','Leviathanが陸へ向かわないように。','そして、誰も近づかないように。'],['嵐は人を襲うためではなく、','遠ざけるためのものだった。']),
'obsidilith':('Obsidilith','落ちなかった欠片',['隕石と同じ星から来た、もう一つの欠片。','地上に落ちず、エンドにとどまった。','','長い時間のなかで、石は考えることを覚えた。'],['空の向こうには、まだ大きな欠片がたくさんある。','呼べば、落ちてくる。']),
'guardian':('Ender Guardian','星の道の番人',['エンドの民が、星の通り道をふさぐために作った番人。','','民は滅び、命令だけが残った。','番人は、誰もいない門を守り続けていた。'],['最近、ここを訪れた人間がいる。','星呼びの王は、ここで星の呼び方を学んだ。']),
'dragon':('星の番竜','落とさなかった者',['300年前、隕石は空の途中で二つに割れた。','半分は地に落ち、残りの半分はエンドで止まった。','','一匹の竜が、その下に島を作って住みついた。','星が、もう一度動き出さないように。'],['竜は、世界を壊す怪物ではなかった。','300年、みんなの空を守っていた。','','それを倒したのは、あなただ。']),
'crab':('Amethyst Crab','星を食べたカニ',['もとは、洞窟にいたただの小さなカニ。','星の欠片を少しずつ食べ続け、殻が結晶になった。'],['少しずつ取り込んだ生き物は、怪物になっていない。','星鳴りは、量と速さ次第で体になじむらしい。']),
'frostmaw':('Frostmaw','眠る獣',['雪山の獣。体に、星の欠片が刺さっている。','','体に響く星鳴りを冷気で抑え、静かに眠っていた。','起こしたのは、あなただ。'],['冷やすと、星鳴りは静まる。','獣は、それを自分で見つけていた。']),
'remnant':('Ancient Remnant','砂の下の骨',['隕石よりずっと昔に滅びた獣の骨。','砂に混じった星の欠片が鳴り、骨だけが動き出した。','','砂漠の民は神の怒りと恐れ、ピラミッドに封じた。'],['星鳴りは、死んだものまで動かす。','深層にいる者たちは、本当に生きているのだろうか。']),
'umvuthi':('Umvuthi','力を分ける鳥',['サバンナに住む、太陽の鳥。','得た力を独り占めせず、仮面を通して仲間に分けていた。','','国は従うように命じたが、一度も頭を下げなかった。'],['力を分け合う国は、すでにあった。','遠い所の、小さな国だったけれど。']),
'tongbi':('Tongbi','石から生まれた弟子',['山の僧院の僧たちが、星鳴りの石から彫り出した。','才能がなくても、鍛錬で星鳴りを扱える。それを伝えるために作られた。','','国は僧たちを連れ去った。','Tongbiだけが残り、教えを継ぐ者を待っていた。'],['作られた者でも、鍛えれば魔法に届く。','&6「使う者が正しければ、力の出どころは問わない」&r']),
'blossom':('Void Blossom','穴の底の花',['世界の底に、国が処刑した人を捨てた穴がある。','','死者に残った星鳴りを吸って、花が咲いた。','誰にも弔われなかった人たちの、ただ一つの花だった。'],['根元に、使い終わった巻物の切れ端がある。','たどたどしい字で、名前が書いてある。','&6星呼びの王の、弟の名だ。&r']),
}
def story(key,x,y,ch,icon):
    n,sub,life,found=STORY[key]
    q(key+'_story',x,y,[key],n+'の生い立ち',sub,life+['']+found,[check('読み終えた')],icon=icon,ch=ch)
story('king',15,0,2,'irons_spellbooks:blood_staff')

q('recharge',7.5,-2.5,['rplate'],'充電式電池','もう、使い捨てない',[
 '空になっても消えない電池。&6満タンでマナ400&r。粗末な電池の2個分だ。',
 '',
 '作りたては空っぽ。電気を入れないと使えない。',
 '',
 '&61. Oritechの「基本の発電機」に石炭を入れて、電気を作る。&r',
 '&62. エネルギーパイプで「装備充電器」につなぐ。&r',
 '&63. 充電器に電池を入れる。20秒ほどで満タンになる。&r',
 '',
 '粗末な電池と一緒に持っていると、充電式から先に使う。'],
 [item('kubejs:rechargeable_battery',1)],[('minecraft:coal',16)],opt=True,shape='gear',ch=2)

q('star',0,0,['king_story'],'落ちた星','野望の、最初の一歩',[
 '死せる王が倒れた直後、空から星が落ちてきた。',
 '落ちた場所は、地図に「落ちた星」として印が付いている。',
 '',
 'あの男の声には、覚えのある言葉づかいがあった。',
 '手紙を書いたのは、たぶん、あの男だ。',
 '',
 '星の欠片は、これ1つではないらしい。',
 '&6まだ誰も行っていない土地&rを歩けば、ほかのクレーターも見つかる。'],
 [adv('kubejs:small_meteor','星が落ちるのを見届ける','ae2:mysterious_cube')],[('kubejs:crude_battery',2)],icon='ae2:mysterious_cube',shape='hexagon',size=1.5,ch=3)
q('sky',2.5,-1.5,['star'],'空の石','星の殻',[
 'クレーターの底に、黒い石のかたまりが埋まっている。',
 '',
 '&6鉄より良いツルハシ&rで掘る。鉄でも掘れるが、とても時間がかかる。'],
 [item('ae2:sky_stone_block',16)],[('minecraft:torch',16)],ch=3)
q('certus',2.5,1.5,['star'],'ケルタスクォーツ','星の中で育つ結晶',[
 '隕石の芯のまわりに、芽を出す水晶のブロックがある。',
 '待っていると芽が育ち、大きくなった芽を壊すとケルタスクォーツが採れる。',
 '',
 '&6芽生えた水晶のブロックそのものは壊さないこと。&r',
 '特に「無傷の芽生えたクォーツ」は、何度育てても減らない。'],
 [item('ae2:certus_quartz_crystal',8)],[('kubejs:resonant_crystal',2)],ch=3)
q('cube',5,-1.5,['sky'],'謎の立方体','星の芯にあったもの',[
 '隕石のちょうど真ん中に、見慣れない立方体がある。',
 '壊すと、4枚の型が出てくる。',
 '',
 '自然にできた物とは思えない。誰かが、星に入れたのだろうか。'],
 [item('ae2:silicon_press',1),item('ae2:logic_processor_press',1),item('ae2:calculation_processor_press',1),item('ae2:engineering_processor_press',1)],[('minecraft:redstone',16)],icon='ae2:mysterious_cube',ch=3)
q('stariron',5,1.5,['sky','certus'],'星鉄板','星を、鉄にする',[
 '共鳴基板に、星の石と結晶を重ねて打ち固める。',
 '',
 '&61. デプロイヤーで空の石をのせる&r',
 '&62. デプロイヤーでケルタスクォーツをのせる&r',
 '&63. メカニカルプレスで押す&r',
 '',
 'これを&63周&r。1枚に、空の石とケルタスクォーツを3個ずつ使う。',
 '3章の装備は、すべてこの板から作る。'],
 [item('kubejs:star_iron_plate',1)],[('ae2:certus_quartz_crystal',4)],shape='hexagon',size=1.5,ch=3)
q('crab',7.5,0,['stariron'],'Amethyst Crab','洞窟の主',[
 '&6繁茂した洞窟&rの奥に、アメジストの巣がある。',
 'そこに、結晶の殻をまとった巨大なカニがいる。',
 '',
 '電池を多めに持っていこう。'],
 [kill('cataclysm:amethyst_crab',1,'Amethyst Crabを倒す')],[('ae2:certus_quartz_crystal',16)],icon='minecraft:amethyst_cluster',shape='hexagon',size=1.5,ch=3)
story('crab',10,0,3,'minecraft:amethyst_cluster')
q('end3',17.5,0,['crab_story','bio'],'つづく','第3章 おわり',[
 '生体回路ができた。',
 '',
 '電池も、装備も、工場も強くなった。',
 'それでも、器の大きさだけは、生まれたときのままだ。',
 '',
 '&6ならば、体のほうを作り替えればいい。&r',
 '',
 '続きは「第4章 作り替える」へ。'],
 [check('第4章へ進む')],ch=3)

q('charged',12.5,-2,['battery','sheet'],'帯電結晶','電池を、結晶に押し込む',[
 '鉢の2マス上に、メカニカルプレスを置く。',
 '鉢に&6アメジストの欠片かラピスラズリ&rを1個と、&6新品の粗末な電池&rを1個入れる。',
 '',
 'プレスが動くと、電池の電気が結晶に移る。',
 '使いかけの電池では作れない。'],
 [item('kubejs:charged_crystal',1)],[('minecraft:lapis_lazuli',4)],ch=1)
q('gem',15,-2,['charged'],'マナの結晶','電気が、魔法になる',[
 '&61.&r 木の板6枚と銅の板2枚で「注入チェンバー」を作る。',
 '&62.&r 帯電結晶を入れて、&6約100秒&r待つ。',
 '',
 '結晶に入れた電気が、時間をかけて魔法の力に変わる。',
 'これが、魔法の品を作る材料になる。',
 '',
 '急ぐなら、チェンバーを何台か並べよう。',
 '第2章では、待たずに作る機械が手に入る。',
 '',
 '&7この国では、魔法の品は魔法使いだけのものだ。&r',
 '&7工場で結晶を作った人間は、まだいない。&r'],
 [item('ars_nouveau:imbuement_chamber',1),item('ars_nouveau:source_gem',1)],[('kubejs:charged_crystal',1)],shape='gear',ch=1)

q('resparts',5,-5,['rplate'],'共鳴器の部品','雷を落とす針、眠る結晶、割れない殻',[
 '&b放電極（2個）&r：雷を結晶に落とす針。',
 '避雷針を「&6プレス → ソー → 注液口で水&r」の順に、3周。',
 '',
 '&b眠れる共鳴芯（1個）&r：鳴らされる結晶。',
 '共鳴基板を注入チェンバーに入れ、約200秒待つ。',
 '敵の中で鳴り続けていた結晶を、一度静かに眠らせる。電気なしで長く待つのは、これが最後だ。',
 '',
 '&b星鳴りの殻（2個）&r：響きを閉じ込める器。',
 '深層岩の丸石4個と亜鉛インゴット2個を、鉢に入れてプレスする。',
 '300年間、星鳴りに締め固められた石。だから、鳴らしても割れない。'],
 [item('kubejs:discharge_electrode',2),item('kubejs:sleeping_core',1),item('kubejs:resonance_shell',2)],[('create:electron_tube',1)],ch=2)
q('resonator',7.5,-5,['resparts'],'放電共鳴器','結晶は、歌う者を選ぶ',[
 '結晶は、歌う者を選ぶ。',
 '&6ならば、歌わせればいい。&r',
 '',
 '上段：放電極、雷のルーン、放電極',
 '中段：星鳴りの殻、眠れる共鳴芯、星鳴りの殻',
 '下段：真空管、磁気コイル、真空管',
 '',
 image('source',200,72),
 '',
 '&e電気&rは、そのままでは魔法の品に使えない。',
 'この機械で、&d魔法の素「ソース」&rに変える。',
 '',
 '&61.&r 発電機を、エネルギーパイプで共鳴器につなぐ。',
 '&62.&r 共鳴器の&63ブロック以内&rに、ソース瓶を置く。',
 '&63.&r 瓶の&62ブロック以内&rに、注入チェンバーを置く。',
 '',
 'これで、マナの結晶が&6約5秒&rでできる。',
 '',
 '基本の発電機3台で、共鳴器1台が全力で動く。',
 '&7マナは自分が使う力、ソースは機械が使う力だ。&r'],
 [item('enigmaticunity:dim_source_producer',1),item('ars_nouveau:source_jar',1)],[('minecraft:coal',16)],shape='hexagon',size=1.5,ch=2)
q('apparatus',10,-5,['resonator'],'エンチャント装置','工業で作り、魔法を込める',[
 '台座の材料を、真ん中の1個に込める機械。',
 '',
 image('apparatus',200,104),
 '',
 '&61.&r 儀式コアを置き、その上にエンチャント装置を置く。',
 '&62.&r まわりの台座に、材料を1個ずつ載せる。',
 '&63.&r ソースの入った瓶を近くに置く。',
 '&64.&r 真ん中の材料を持って、装置を右クリックする。',
 '',
 'チェンバーと違い、&6台座の材料は使うと消える&r。'],
 [item('ars_nouveau:enchanting_apparatus',1),item('ars_nouveau:arcane_core',1),item('ars_nouveau:arcane_pedestal',3)],[('ars_nouveau:source_gem',2)],ch=2)
q('rcrystal',10,-2.5,['apparatus'],'共鳴のマナ結晶','ランク2の結晶',[
 '真ん中：マナの結晶',
 '台座：マナの結晶1個、共鳴結晶2個',
 'ソース：2,000',
 '',
 '魔法の品は、強いものほど上のランクの結晶が要る。',
 'ランクが1つ上がるたびに、必要な電気は3〜4倍になる。',
 '',
 '&b魔法の布&rや&b放浪魔術師の服&rも、この結晶で作れる。'],
 [item('kubejs:resonant_mana_crystal',1)],[('kubejs:resonant_crystal',4)],shape='gear',ch=2)

q('laser',12.5,-5,['rcrystal'],'レーザーで自動化','離れた所へ、光で運ぶ',[
 '台座に毎回材料を載せるのは、面倒だ。',
 'レーザーに運ばせれば、箱に材料を入れるだけになる。',
 '',
 image('laser',200,104),
 '',
 '&b置く&r',
 '箱、台座、装置のとなりに「レーザーノード」を置く。',
 'レーザーレンチでノードを順に右クリックして、つなぐ。',
 '届くのは8ブロックまで。',
 '',
 '&bカードを入れる&r',
 'ノードを右クリックし、相手の方向の面にアイテムカードを入れる。',
 '材料の箱：&6取り出す（Extract）&r',
 '台座と装置：&6入れる（Insert）&r',
 'カードに「基本フィルター」を入れ、運ぶ物を1つに決める。',
 '',
 '&b完成品を取り出す&r',
 '装置の面にもう1枚、取り出すカードを入れる。',
 '完成品の箱とこのカードだけ、&6チャンネルを1&rにする。',
 '',
 '装置は、台座がそろうまで真ん中の材料を受け取らない。',
 'だから、運ぶ順番は気にしなくていい。'],
 [item('laserio:laser_node',6),item('laserio:laser_wrench',1),item('laserio:card_item',7),item('laserio:filter_basic',4)],[('kubejs:resonant_mana_crystal',1)],icon='laserio:laser_node',opt=True,ch=2)

q('letter',12.5,-2.5,['resonator'],'差出人のない手紙','深層からの返事',[
 '放電共鳴器に初めて電気が通ると、',
 '深層から、同じ響きが返ってくる。',
 '',
 '&6その夜&r、工房に手紙が届く。',
 '寝てしまっても、次の朝には置いてある。',
 '',
 '誰が書いたのかは、分からない。',
 'だが、こちらの工房のことを、よく知っている。'],
 [adv('kubejs:unsigned_letter','届いた手紙を受け取る','minecraft:written_book')],[('kubejs:crude_battery',4)],icon='minecraft:written_book',shape='hexagon',size=1.25,ch=2)
q('core',15,-2.5,['king'],'共鳴核','器を広げる',[
 '王は、鳴りやまない結晶「&b共鳴核&r」を残した。',
 'このままでは響きが強すぎて、体に入れられない。',
 '',
 '&b鎮める（エンチャント装置）&r',
 '真ん中：共鳴核',
 '台座：星鳴りの殻、共鳴のマナ結晶',
 'ソース：3,000',
 '',
 '「鎮めた共鳴核」を持って右クリックすると、',
 '&6マナの上限が15上がる&r。死んでも元には戻らない。',
 '',
 '共鳴核を持つ大きな敵は、全部で&618体&r。',
 '1体につき1個だけで、同じ敵を何度倒しても増えない。'],
 [item('kubejs:tuned_core',1)],[('minecraft:experience_bottle',8)],icon='kubejs:tuned_core',shape='gear',size=1.25,ch=2)

q('infuser',7.5,3,['stariron'],'冶金吹込機','工場が、もう一段上がる',[
 'Mekanismの機械は、すべてここから始まる。',
 '鉄インゴット4、かまど2、レッドストーン2と、真ん中に星鉄板。',
 '',
 '金属に、別の素材を吹き込んで合金にする機械だ。',
 '&61.&r 電気をつなぐ。',
 '&62.&r 左の欄に吹き込む素材、真ん中の欄に金属を入れる。',
 '',
 '&b最初に作る物&r',
 '吹込合金：銅＋レッドストーン',
 '鋼鉄：鉄＋石炭 → もう一度石炭 → 焼く',
 '基本制御回路：オスミウム＋レッドストーン'],
 [item('mekanism:metallurgic_infuser',1),item('mekanism:basic_control_circuit',2)],[('mekanism:ingot_osmium',8)],shape='gear',ch=3)
q('mekbasic',10,3,['infuser'],'自動の加工場','鉱石を、増やして焼く',[
 '&b濃縮室&r：原石3個が、粉4個になる。',
 'シルクタッチで掘った鉱石なら、1個が粉2個になる。',
 '&b電動精錬機&r：電気で焼くかまど。',
 '&b粉砕機&r：インゴットを粉にする。',
 '',
 '機械を横に並べ、出口と入口の面を合わせれば流れ作業になる。',
 'レーザーや物流トランスポーターで運んでもいい。',
 '',
 '同じ機械を何台も置くより、基本ファクトリーに',
 '改造すれば、1台で3個ずつ加工できる。'],
 [item('mekanism:enrichment_chamber',1),item('mekanism:energized_smelter',1)],[('mekanism:alloy_infused',8)],opt=True,ch=3)
q('smana',5,4.5,['stariron'],'星のマナ結晶','ランク3の結晶',[
 '真ん中：共鳴のマナ結晶',
 '台座：共鳴のマナ結晶1個、星鉄板1枚',
 'ソース：5,000',
 '',
 '1個作るのに、全部で約130万FEかかる。',
 '発電機と共鳴器を増やす頃合いだ。'],
 [item('kubejs:star_mana_crystal',1)],[('kubejs:resonant_crystal',4)],ch=3)
q('lmana',7.5,5.5,['smana'],'命のマナ結晶','ランク4の結晶',[
 '真ん中：星のマナ結晶',
 '台座：星のマナ結晶1個、共鳴神経2個、帯電器官1個',
 'ソース：10,000',
 '',
 '共鳴神経は&6共鳴したゾンビ&r、帯電器官は&6共鳴したクリーパー&rが落とす。',
 '自分で倒したときしか落とさない。'],
 [item('kubejs:life_mana_crystal',1)],[('kubejs:resonant_nerve',2)],shape='gear',ch=3)
q('nerve',12.5,3,['infuser'],'神経合金と生体基板','生き物の響きを、回路に',[
 '&b神経合金&r',
 '冶金吹込機で、共鳴神経にレッドストーンを4個ぶん吹き込む。',
 '',
 '&b生体基板&r',
 '星鉄板に、次の加工を&63周&r。',
 '&61. デプロイヤーで神経合金&r',
 '&62. デプロイヤーで基本制御回路&r',
 '&63. メカニカルプレス&r',
 '',
 '1枚に、神経合金と基本制御回路を3個ずつ使う。'],
 [item('kubejs:bio_board',1)],[('kubejs:resonant_nerve',2)],ch=3)
q('bio',15,3,['nerve','lmana'],'生体回路','工業と魔法が、1枚になる',[
 'エンチャント装置で仕上げる。',
 '',
 '真ん中：生体基板',
 '台座：命のマナ結晶1個',
 'ソース：5,000',
 '',
 '1回で&62枚&rできる。',
 '',
 'Mekanismで合金を作り、Createで重ね、魔法を込めた。',
 '国の魔法使いには、作り方の見当もつかないだろう。',
 '',
 '&6第4章の機械は、すべてこの回路から作る。&r'],
 [item('kubejs:bio_circuit',1)],[('mekanism:basic_control_circuit',4)],shape='hexagon',size=1.5,ch=3)

# ==== 第4章 ====
q('c4',0,0,['end3'],'作り替える','工業で、器を広げる',[
 '共鳴した敵は、響きに体を作り替えられた人たちだ。',
 'その神経も、骨も、器官も、響きをよく通す。',
 '',
 '自分の体に移せば、器は広がる。',
 '&6ただし、量を間違えれば、彼らと同じになる。&r',
 '',
 '足りないなら、足せばいい。',
 '電池を作ったときと、同じことだ。'],
 [check('覚悟を決める')],[('kubejs:resonant_nerve',4)],icon='kubejs:resonant_nerve',shape='hexagon',size=1.5,ch=4)
q('center',2.5,0,['c4'],'改造装置を建てる','最初の手術台',[
 '体の改造は、Oritechの「サイバネティックオーグメントセンター」でする。',
 'となりに「サイバネティック研究ステーション」を置く。',
 '',
 '&61.&r センターを置いて右クリックすると、足りない場所が光る。',
 '&62.&r 光った場所に、マシンコアを入れる。センターに10個、ステーションに3個。',
 '&63.&r センターを右クリックすると、改造の一覧が開く。',
 '',
 'ステーションを置く場所は、センターのまわりに3か所ある。'],
 [item('oritech:augment_application_block',1),item('oritech:simple_augment_station',1),item('oritech:machine_core_2',13)],[('kubejs:resonant_nerve',4)],ch=4)
q('mana1',5,0,['center'],'共鳴神経の移植','改造 1段階目',[
 '共鳴した者の神経を、自分の神経に継ぎ足す。',
 '&6マナの上限が50上がる。&r',
 '',
 '&b研究（1回だけ）&r',
 '共鳴神経8、生体回路1、星のマナ結晶1',
 '電気500万FE、30秒',
 '',
 '&b取り付け&r',
 '共鳴神経4',
 '',
 '電気は、始める前にセンターへためておく。',
 '素材は、持ち物に入れておけばいい。'],
 [adv('kubejs:mana_1','共鳴神経を移植する','kubejs:resonant_nerve')],[('kubejs:resonant_bone',8)],icon='kubejs:resonant_nerve',shape='gear',size=1.25,ch=4)
q('station2',7.5,0,['mana1'],'量子研究ステーション','もっと深いところまで',[
 '2段階目の改造に要る研究ステーション。',
 '',
 '材料のデュラティウムには、プラチナとネザライトを使う。',
 'ネザライトは、Oritechで古代の残骸を砕いて作る。',
 '',
 '置いたら、マシンコアを3個入れる。'],
 [item('oritech:advanced_augment_station',1)],[('kubejs:resonant_bone',8)],ch=4)
q('mana2',10,0,['station2'],'共鳴骨格','改造 2段階目',[
 '骨を、響きをためる共鳴骨に置き換える。',
 '&6マナの上限が、さらに50上がる。&r',
 '',
 '&b研究（1回だけ）&r',
 '共鳴骨16、生体回路2、命のマナ結晶1',
 '電気1,500万FE、60秒',
 '',
 '&b取り付け&r',
 '共鳴骨8',
 '',
 '共鳴骨は、共鳴したスケルトンが落とす。'],
 [adv('kubejs:mana_2','骨を共鳴骨に置き換える','kubejs:resonant_bone')],[('kubejs:charged_organ',2)],icon='kubejs:resonant_bone',shape='gear',size=1.25,ch=4)
q('station3',12.5,0,['mana2'],'秘術研究ステーション','魔法使いも知らない技術',[
 '3段階目の改造に要る研究ステーション。',
 '',
 '材料の過充電クリスタルとエンダリックレンズは、',
 'Oritechの部品を何段も組み合わせて作る。',
 'JEIで材料をたどりながら、ラインを広げていこう。',
 '',
 '置いたら、マシンコアを3個入れる。'],
 [item('oritech:arcane_augment_station',1)],[('kubejs:charged_organ',2)],ch=4)
q('mana3',15,0,['station3'],'帯電心臓','改造 3段階目',[
 '胸に、電気で打つ二つ目の心臓を入れる。',
 '&6マナの上限が、さらに50上がる。&r',
 '',
 '&b研究（1回だけ）&r',
 '帯電器官8、生体回路3、命のマナ結晶2',
 '電気4,000万FE、120秒',
 '',
 '&b取り付け&r',
 '帯電器官2',
 '',
 '心臓が二つになっても、人は人のままだ。',
 'たぶん。'],
 [adv('kubejs:mana_3','帯電心臓を入れる','kubejs:charged_organ')],[('minecraft:experience_bottle',16)],icon='kubejs:charged_organ',shape='hexagon',size=1.5,ch=4)

q('power4',5,-2.5,['center'],'発電を大きくする','電気が、足りない',[
 '改造には、何百万ものFEが要る。',
 '生体回路で、新しい発電機が作れるようになった。',
 '',
 '&b溶岩発電機&r：毎tick 64FE',
 '&b燃料発電機&r：毎tick 256FE',
 '',
 '基本の発電機は毎tick 32FE。燃料発電機なら、1台で8台ぶんだ。'],
 [item('oritech:fuel_generator_block',1)],[('kubejs:bio_circuit',1)],opt=True,ch=4)
q('resonator2',7.5,-2.5,['power4'],'放電共鳴器・改','10倍の声で、歌わせる',[
 'エンチャント装置で作る。',
 '',
 '真ん中：放電共鳴器',
 '台座：生体回路、命のマナ結晶',
 'ソースは使わない。',
 '',
 '毎tick 1,000FEまで変換できる。前の10倍だ。',
 '瓶には5ブロック先まで届く。'],
 [item('enigmaticunity:bright_source_producer',1)],[('ars_nouveau:source_jar',2)],opt=True,shape='gear',ch=4)

q('awaken',7.5,2.5,['mana1'],'起動核','眠っている兵器',[
 '深層の「古代工場」に、300年眠ったままの兵器がある。',
 '名は&bThe Harbinger&r。',
 '',
 '&b起こす理由&r',
 '胸には、共鳴核が入っている。',
 'そして、作ったのは&6国に消された技師&rだという。',
 '国が何を隠したのか、手がかりが残っているはずだ。',
 '',
 '&b起動核（エンチャント装置）&r',
 '真ん中：ネザースター',
 '台座：生体回路1、発展制御回路2、星のマナ結晶1',
 'ソース：5,000'],
 [item('kubejs:awakening_core',1)],[('kubejs:rechargeable_battery',1)],shape='gear',ch=4)
q('harbinger',10,2.5,['awaken'],'The Harbinger','守る相手のいない兵器',[
 '&b居場所&r',
 '洞窟の広がる地下、&6Y-30あたり&rの「古代工場」。',
 '「メカアイ」を持って右クリックすると、工場のほうへ飛んでいく。',
 'メカアイ：エンダーアイ1、鉄インゴット4、レッドストーンブロック4',
 '',
 '&b起こす&r',
 '起動核を持って、右クリックすると目覚める。',
 '',
 '&6魔法を吸って動く&r、と伝えられている。',
 '才能のある魔法使いは、誰も勝てなかった。',
 '',
 '電池を満タンにして、予備も持っていこう。'],
 [kill('cataclysm:the_harbinger',1,'The Harbingerを倒す')],[('minecraft:experience_bottle',16)],icon='cataclysm:witherite_ingot',shape='hexagon',size=1.5,ch=4)
q('note',12.5,2.5,['harbinger'],'技師の手記','国が隠したもの',[
 '兵器の胸の奥から、手記が見つかった。',
 '',
 '二本の針。眠らせた結晶。深い石の殻。',
 '&6描かれていたのは、工房の放電共鳴器だった。&r',
 '',
 '300年前に、同じ答えにたどり着いた人がいた。',
 '国は、その人を消した。'],
 [adv('kubejs:engineer_note','技師の手記を手に入れる','minecraft:written_book')],[('kubejs:life_mana_crystal',1)],icon='minecraft:written_book',ch=4)
story('harbinger',15,2.5,4,'cataclysm:witherite_block')
D[-1]['deps']=['note']
q('end4',17.5,0,['mana3','harbinger_story'],'つづく','第4章 おわり',[
 '器は広がった。技師の兵器も、ようやく眠れた。',
 '',
 '手記の最後に、走り書きがあった。',
 '&6「もっと大きな力が要る。嵐を、つかまえられれば」&r',
 '',
 '続きは「第5章 嵐を鋳る」へ。'],
 [check('第5章へ進む')],ch=4)

# ---- 鍛え直していく装備 ----
q('ressword',10,-7.5,['apparatus','sword'],'共鳴剣','帯電剣を、鍛え直す',[
 '真ん中：帯電剣',
 '台座：共鳴基板2枚、共鳴のマナ結晶1個',
 'ソース：2,000',
 '',
 '電池を持っていれば&6攻撃力9&r。電池がないと6。',
 '当てた相手を、少し痺れさせる。',
 '',
 '剣に付けたエンチャントは、そのまま引き継ぐ。',
 '&6この剣は、次の章でもう一度鍛え直せる。&r'],
 [item('kubejs:resonant_sword',1)],[('kubejs:resonant_crystal',4)],opt=True,ch=2)
q('rapier',2.5,6.5,['smana','ressword'],'星鉄のレイピア','雷より速く',[
 '真ん中：共鳴剣',
 '台座：星鉄板2枚、星のマナ結晶1個',
 'ソース：5,000',
 '',
 '&6攻撃力8で、とても速い&r。電池がなくても弱くならない。',
 '',
 '刃には「エコーストライク」の魔法が眠っている。',
 '使うとマナを消費し、しばらく攻撃に魔法の追い打ちが付く。'],
 [item('irons_spellbooks:amethyst_rapier',1)],[('ae2:certus_quartz_crystal',8)],opt=True,ch=3)
q('robe3',5,7,['smana'],'雷鳴術師の服','才能のある者だけが着る服',[
 '真ん中：放浪魔術師の服（作りたい場所の物）',
 '台座：星鉄板1枚、星のマナ結晶1個、魔法の布2枚',
 'ソース：3,000',
 '',
 '&6一式でマナの上限が40上がり&r、雷の魔法が強くなる。',
 '強化オーブとエンチャントは、そのまま引き継ぐ。',
 '',
 '台座に炎や氷のルーンを足すと、その系統の服になる。',
 '',
 '国は、この服を才能のない者に着せない。',
 'だから、自分で作る。'],
 [item('irons_spellbooks:electromancer_'+p,1) for p in ['helmet','chestplate','leggings','boots']],[('irons_spellbooks:arcane_essence',16)],icon='irons_spellbooks:electromancer_helmet',shape='gear',opt=True,ch=3)

# ==== 第5章 ====
q('c5',0,0,['end4'],'嵐を鋳る','工場に、嵐を閉じ込める',[
 '暖かい海に、いつまでも晴れない嵐がある。',
 '',
 '300年前に沈んだ都の、生き残りが起こしているという。',
 '星鳴りをまとった、本物の嵐だ。',
 '',
 'あれを工場に持ち帰れば、機械は次の段階へ進む。'],
 [check('嵐を追う')],[('minecraft:ender_eye',2)],icon='cataclysm:storm_eye',shape='hexagon',size=1.5,ch=5)
q('eye',2.5,0,['c5'],'ストームアイ','嵐のほうへ飛ぶ目',[
 '右クリックすると、海の都のほうへ飛んでいく。',
 '都は&6暖かい海&rにある。',
 '',
 '遠い海の上での戦いになる。',
 'ジェットパックか船、満タンの電池を用意しておこう。'],
 [item('cataclysm:storm_eye',1)],[('minecraft:golden_carrot',16)],ch=5)
q('scylla',5,0,['eye'],'Scylla','嵐の巫女',[
 '都の奥で、嵐の巫女が待っている。',
 '',
 '離れすぎると、こちらの攻撃は効きにくくなる。',
 '1秒に受けるダメージにも上限がある。長い戦いになる。',
 '',
 '倒すと&b嵐のエッセンス&rを3〜4個落とす。',
 '共鳴核も、忘れずに拾うこと。'],
 [kill('cataclysm:scylla',1,'Scyllaを倒す')],[('minecraft:golden_apple',4)],icon='cataclysm:essence_of_the_storm',shape='hexagon',size=1.5,ch=5)
story('scylla',7.5,0,5,'cataclysm:lacrima')
q('droplet',10,0,['scylla_story'],'嵐のしずく','嵐を、水に溶かす',[
 'Mekanismの&b加圧反応室&rで、エッセンスを溶かす。',
 '',
 '&61.&r 水を1,000mB入れる。',
 '&62.&r 酸素を1,000mB入れる。',
 '&63.&r 嵐のエッセンスを1個入れる。',
 '',
 '酸素は、&b電解分離機&rで水を分けると作れる。',
 'エッセンス1個から、しずくが&66粒&rできる。',
 '',
 '嵐の核1個に、ちょうど6粒使う。'],
 [item('kubejs:storm_droplet',6)],[('mekanism:advanced_control_circuit',4)],ch=5)
q('sboard',12.5,0,['droplet'],'嵐の基板','しずくを、回路に打ち込む',[
 '生体回路に、次の加工を&64周&r。',
 '',
 '&61. デプロイヤーで嵐のしずくをのせる&r',
 '&62. デプロイヤーで発展制御回路をのせる&r',
 '&63. メカニカルプレスで押す&r',
 '',
 '1枚に、しずく4粒と発展制御回路4個を使う。',
 '発展制御回路は、生体回路1個から4個できる。'],
 [item('kubejs:storm_board',1)],[('kubejs:bio_circuit',1)],ch=5)
q('stmana',12.5,-2.5,['droplet'],'嵐のマナ結晶','ランク5の結晶',[
 'エンチャント装置で作る、最高の結晶。',
 '',
 '真ん中：命のマナ結晶',
 '台座：命のマナ結晶1個、嵐のしずく2粒',
 'ソース：10,000'],
 [item('kubejs:storm_mana_crystal',1)],[('kubejs:resonant_nerve',4)],shape='gear',ch=5)
q('score',15,0,['sboard','stmana'],'嵐の核','手のひらの、嵐',[
 'エンチャント装置で仕上げる。',
 '',
 '真ん中：嵐の基板',
 '台座：嵐のマナ結晶1個',
 'ソース：10,000',
 '',
 '化学で溶かし、ラインで重ね、魔法を込めた。',
 'これまでに建てたすべての工場が、この1個につながっている。',
 '',
 '&6第5章の機械は、すべてこの核から作る。&r'],
 [item('kubejs:storm_core',1)],[('minecraft:netherite_ingot',1)],shape='hexagon',size=1.5,ch=5)
q('double',15,2.5,['score'],'嵐を増やす','もう、嵐を待たなくていい',[
 'Scyllaを何度も倒す必要はない。',
 '',
 '加圧反応室で&b嵐の核&rを溶かすと、しずくが&612粒&rできる。',
 '水と酸素は、4,000mBずつ。',
 '',
 '12粒は、核2個ぶん。1個が2個に、2個が4個になる。',
 '生体回路と命のマナ結晶も、そのぶん要る。',
 '',
 '&6最初の数個は、使わずに増やすのがおすすめ。&r'],
 [item('kubejs:storm_core',4)],[('kubejs:bio_circuit',4)],shape='gear',ch=5)
q('elite',17.5,0,['score'],'精鋭制御回路','核1個から、4個',[
 '作業台で、嵐の核を発展制御回路4個と、強化合金4個で囲む。',
 '',
 'Mekanismの上の段階の機械が、ここから作れるようになる。',
 '鉱石4倍の化学注入室や、レーザーもその1つ。'],
 [item('mekanism:elite_control_circuit',4)],[('mekanism:alloy_reinforced',4)],ch=5)
q('gasgen',20,0,['elite'],'ガスで発電する','燃料発電機の、次',[
 'Oritechの燃料発電機を、嵐の核で鍛え直す。',
 '',
 '燃やすのは&bエテン&r。作り方はこの順番。',
 '&61.&r 作物を粉砕機にかけて、バイオ燃料にする。',
 '&62.&r 加圧反応室で、バイオ燃料と水と水素を反応させる。',
 '&63.&r 出てきたエテンを、発電機に送る。',
 '',
 '水素は、電解分離機で酸素と一緒に出てくる。',
 '',
 '満タンに保てば、&6毎tick 約7万FE&r。',
 '燃料発電機なら、270台以上ぶんだ。'],
 [item('mekanismgenerators:gas_burning_generator',1)],[('mekanism:bio_fuel',64)],shape='hexagon',size=1.5,ch=5)
q('ecore',22.5,0,['gasgen'],'エネルギーコア','工場の、心臓',[
 'Draconic Evolutionの巨大な蓄電器。',
 '',
 'コアと安定化装置を4つ置き、まわりを指定の金属で囲む。',
 '置く場所は、コアを右クリックした画面から表示できる。',
 '',
 '大きくするほど、ためられる電気が増える。',
 '次の旅では、途方もない量の電気を一度に使う。',
 '&6今のうちに、ためておこう。&r'],
 [item('draconicevolution:energy_core',1),item('draconicevolution:energy_core_stabilizer',4),item('draconicevolution:energy_pylon',1)],[('draconicevolution:draconium_ingot',8)],shape='hexagon',size=1.5,ch=5)
q('mdrill',17.5,2.5,['score'],'メカニカルドリル','深い石を、機械で掘る',[
 'ようやく、硬い石を掘れる機械ができた。',
 '',
 'Createの動く機械に付ければ、深層をまっすぐ掘り進める。',
 '',
 'もう、1ブロックずつ雷を撃たなくていい。'],
 [item('create:mechanical_drill',1)],[('create:andesite_alloy',16)],opt=True,ch=5)
q('destroyer',17.5,5,['mdrill'],'デストロイヤー','深層を、更地にする',[
 'Oritechの採掘機。電気で、範囲をまとめて掘る。',
 '',
 '硬い石も掘れる。'],
 [item('oritech:destroyer_block',1)],[('minecraft:hopper',2)],opt=True,ch=5)
q('dminer',20,2.5,['elite'],'デジタルマイナー','欲しい鉱石だけを、呼び寄せる',[
 '欲しい鉱石を指定すると、遠くからでも抜き取ってくる。',
 '',
 '材料のテレポーテーションコアに、嵐の核が要る。'],
 [item('mekanism:digital_miner',1)],[('mekanism:energy_tablet',4)],opt=True,ch=5)
q('resonator3',15,-2.5,['stmana','score'],'放電共鳴器・極','50倍の声',[
 'エンチャント装置で作る。',
 '',
 '真ん中：放電共鳴器・改',
 '台座：嵐の核、嵐のマナ結晶',
 'ソースは使わない。',
 '',
 '毎tick 5,000FEまで変換できる。最初の50倍だ。'],
 [item('enigmaticunity:iridescent_source_producer',1)],[('ars_nouveau:source_jar',2)],opt=True,shape='gear',ch=5)
q('sbattery',17.5,-2.5,['score'],'嵐の電池','ポケットに、発電所',[
 'エンチャント装置で、充電式電池を鍛え直す。',
 '',
 '真ん中：充電式電池',
 '台座：嵐の核、嵐のマナ結晶、精鋭制御回路',
 'ソース：5,000',
 '',
 '&6満タンでマナ2,000&r。充電式電池の5個分だ。',
 '中に残っていた電気は、そのまま引き継ぐ。'],
 [item('kubejs:storm_battery',1)],[('minecraft:golden_carrot',16)],shape='gear',ch=5)
q('robe5',20,-2.5,['sbattery'],'戦魔導師の服','鎧より強い、布',[
 'エンチャント装置で、系統の服を鍛え直す。',
 '',
 '真ん中：雷鳴術師など、3章で作った服',
 '台座：ネザライトインゴット、嵐の核、嵐のマナ結晶、魔法の布2枚',
 'ソース：10,000',
 '',
 '&6一式でマナの上限が80上がる&r。3章の服の2倍だ。',
 '強化オーブとエンチャントは、そのまま引き継ぐ。'],
 [item('irons_spellbooks:netherite_mage_'+p,1) for p in ['helmet','chestplate','leggings','boots']],[('irons_spellbooks:arcane_essence',32)],icon='irons_spellbooks:netherite_mage_helmet',shape='gear',opt=True,ch=5)
q('visit',22.5,-2.5,['score'],'夜の来訪者','工場の外に、誰かがいる',[
 '嵐の核を作ってから、夜になると気配がする。',
 '',
 '&6夜に、空の見える場所へ出てみよう。&r'],
 [adv('kubejs:king_visit','星呼びの王と話す','minecraft:amethyst_cluster')],[('minecraft:amethyst_shard',16)],shape='hexagon',size=1.5,ch=5)
q('king_words',25,-2.5,['visit'],'弟の話','国が隠した、罪の形',[
 '王の弟は、才能がないのに巻物を使った。',
 '怪物になる前に処刑したと、国の教えには書かれている。',
 '',
 'けれど、怪物になどならなかった。',
 '',
 '王は一度だけ、自分の手で怪物を倒した。',
 '跳ね返った星鳴りで、体の半分が結晶になった。',
 'だから、才能のないあなたを待っていた。',
 '',
 '王の望みは、星の残り半分を落とすこと。',
 'それは、エンドで竜が守っている。'],
 [check('読み終えた')],icon='irons_spellbooks:shadowwalker_helmet',ch=5)
q('stargate',25,0,['ecore','king_words'],'星の門','1万ブロック先の空へ',[
 'Createの&bメカニカルクラフター&rを、縦4横4に並べて組む。',
 '',
 '嵐の核4個、ドラコニウムコア4個',
 '嵐のマナ結晶2個、精鋭制御回路4個',
 '',
 '置いたら、ケーブルで電気を送る。',
 '&61回開くのに、10億FE&rが要る。',
 '右クリックすると、今の量が分かる。'],
 [item('kubejs:star_gate',1)],[('minecraft:golden_apple',4)],shape='hexagon',size=1.5,ch=5)
q('voyage',27.5,0,['stargate'],'竜の島へ','開くのは、30分だけ',[
 '満タンの門を右クリックすると、島へ飛ぶ。',
 '',
 '&6開いてから30分は、何度でもただで行き来できる。&r',
 '倒されても、その間なら荷物を拾いに戻れる。',
 '',
 '&b持ち物&r',
 'ジェットパック（落ちたら助からない）',
 '満タンの嵐の電池、予備の電池',
 '雷の魔法が入った魔導書、食べ物',
 '',
 '設定の「描画距離」は、12以上だと遠くの結晶まで見える。'],
 [adv('kubejs:star_voyage','竜の島に着く','kubejs:star_gate')],[('minecraft:golden_carrot',16)],ch=5)
q('dragon',30,0,['voyage'],'星の番竜','300年の、見張り番',[
 '島の中心にある大きな結晶に近づくと、竜が目覚める。',
 'まわりに柱がせり上がり、戦いが始まる。',
 '',
 '&61. 柱の上の結晶を壊す&r',
 'この結晶が、竜を守っている。',
 'ふつうの攻撃は効かない。',
 '&b雷の魔法を結晶に向けて撃つ&rと、10秒だけ守りがはがれる。',
 '',
 '&62. 竜のシールドを削る&r',
 '結晶が残っている間、竜は傷つかない。',
 'すべて壊したら、竜そのものを狙う。',
 '',
 '&63. 近づかれたら、横へ逃げる&r',
 '体当たりがいちばん痛い。'],
 [adv('kubejs:dragon_down','星の番竜を倒す','minecraft:dragon_head')],[('minecraft:netherite_ingot',2)],icon='minecraft:dragon_head',shape='hexagon',size=2,ch=5)
story('dragon',30,2.5,5,'minecraft:dragon_breath')
q('end5',32.5,0,['dragon_story'],'つづく','第5章 おわり',[
 '星の残り半分は、空の向こうへ昇っていった。',
 '落ちてくるまでに、まだ時間はある。',
 '',
 '星呼びの王は、選べと言った。',
 '&6隣に立つか、止めるか。&r',
 '',
 '第6章は、まだ作っている途中。'],
 [adv('kubejs:star_released','王の問いを聞く','minecraft:nether_star'),check('続きを待つ')],shape='hexagon',size=1.5,ch=5)

# 1行(全角22字)をわずかに超えて「。」だけが次の行に落ちるのを防ぐ
def wrap(line,limit=22):
    if line.startswith('{image'): return [line]
    x=0; k=0; cut=0; code=''; at=''; bad=False
    while k<len(line):
        ch=line[k]
        if ch=='&': code='' if line[k+1]=='r' else line[k:k+2]; k+=2; continue
        x+=.5 if ord(ch)<256 else 1
        if x>limit:
            bad=ch in '。、」）'; break
        if ch in '。、' : cut=k+1; at=code
        k+=1
    if not bad: return [line]
    if not cut or cut<len(line)*.25: cut=k-4; at=code
    return [line[:cut]+('&r' if at else ''),at+line[cut:].lstrip()]
for d in D: d['desc']=[y for l in d['desc'] for y in wrap(l)]

ids={d['key']:h(2,i+1) for i,d in enumerate(D)}
def s(v): return json.dumps(v,ensure_ascii=False)
CHAPTERS={1:(CH,'denki_de_mahou','第1章 電気で魔法を撃つ','irons_spellbooks:lightning_rune'),2:('1000000000000002','kyoumei_suru_shinsou','第2章 共鳴する深層','kubejs:resonant_crystal'),3:('1000000000000003','ochita_hoshi','第3章 落ちた星','kubejs:star_iron_plate'),4:('1000000000000004','tsukurikaeru','第4章 作り替える','kubejs:bio_circuit'),5:('1000000000000005','arashi_wo_iru','第5章 嵐を鋳る','kubejs:storm_core')}
lang={'file.0000000000000001.title':'工業で魔法使いになる'}
files={}
for n,(cid,fn,title,icon) in CHAPTERS.items():
    lang[f'chapter.{cid}.title']=title
    files[n]=['{','\tdefault_hide_dependency_lines: false','\tdefault_quest_shape: ""',f'\tfilename: "{fn}"','\tgroup: ""',
     f'\ticon: {{ id: "{icon}" }}',f'\tid: "{cid}"',f'\torder_index: {n-1}','\tquest_links: [ ]','\tquests: [']
tn=rn=0
for d in D:
    out=files[d['ch']]
    i=ids[d['key']]; out.append('\t\t{')
    if d['deps']: out.append('\t\t\tdependencies: ['+' '.join(s(ids[k]) for k in d['deps'])+']')
    if d['icon']: out.append(f'\t\t\ticon: {{ id: {s(d["icon"])} }}')
    out.append(f'\t\t\tid: "{i}"')
    if d['opt']: out.append('\t\t\toptional: true')
    out.append('\t\t\trewards: [')
    for (ri,n) in d['rew']:
        rn+=1; out.append(f'\t\t\t\t{{ count: {n}, id: "{h(4,rn)}", item: {{ count: 1, id: {s(ri)} }}, type: "item" }}')
    rn+=1; out.append(f'\t\t\t\t{{ id: "{h(4,rn)}", type: "xp", xp: 20 }}'); out.append('\t\t\t]')
    if d['shape']: out.append(f'\t\t\tshape: "{d["shape"]}"')
    if d['size']: out.append(f'\t\t\tsize: {d["size"]}d')
    out.append('\t\t\ttasks: [')
    for t in d['tasks']:
        tn+=1; ti=h(3,tn)
        if t['t']=='item': out.append(f'\t\t\t\t{{ count: {t["n"]}L, id: "{ti}", item: {{ count: 1, id: {s(t["id"])} }}, type: "item" }}')
        elif t['t']=='kill': out.append(f'\t\t\t\t{{ entity: {s(t["e"])}, id: "{ti}", type: "kill", value: {t["n"]}L }}')
        elif t['t']=='advancement': out.append(f'\t\t\t\t{{ advancement: {s(t["adv"])}, criterion: "", icon: {{ id: {s(t["icon"])} }}, id: "{ti}", type: "advancement" }}')
        else: out.append(f'\t\t\t\t{{ id: "{ti}", type: "checkmark" }}')
        if t.get('title'): lang[f'task.{ti}.title']=t['title']
    out+=['\t\t\t]',f'\t\t\tx: {float(d["x"])}d',f'\t\t\ty: {float(d["y"])}d','\t\t}']
    lang[f'quest.{i}.title']=d['title']; lang[f'quest.{i}.quest_subtitle']=d['sub']; lang[f'quest.{i}.quest_desc']=d['desc']
for f in files.values(): f+=['\t]','}']
os.makedirs(Q+'/chapters',exist_ok=True); os.makedirs(Q+'/lang',exist_ok=True)
for n,(cid,fn,title,icon) in CHAPTERS.items(): open(f'{Q}/chapters/{fn}.snbt','w').write('\n'.join(files[n])+'\n')
open(Q+'/chapter_groups.snbt','w').write('{\n\tchapter_groups: [ ]\n}\n')
open(Q+'/data.snbt','w').write('''{
	default_autoclaim_rewards: "disabled"
	default_consume_items: false
	default_quest_shape: "circle"
	default_reward_team: false
	detection_delay: 20
	disable_gui: false
	drop_loot_crates: false
	fallback_locale: "ja_jp"
	grid_scale: 0.5d
	pause_game: false
	progression_mode: "flexible"
	show_lock_icons: true
	version: 13
}
''')
L=['{']
for k in sorted(lang):
    v=lang[k]
    if isinstance(v,list): L.append(f'\t{k}: ['); L+= ['\t\t'+s(x) for x in v]; L.append('\t]')
    else: L.append(f'\t{k}: {s(v)}')
L.append('}')
open(Q+'/lang/ja_jp.snbt','w').write('\n'.join(L)+'\n')
A=f'{R}/kubejs/data/kubejs/advancement'; os.makedirs(A,exist_ok=True)
for a in ('lightning_dig','deep_lightning_dig','unsigned_letter','mana_1','mana_2','mana_3','engineer_note','king_visit','star_voyage','dragon_down','star_released'):
    open(f'{A}/{a}.json','w').write('{\n  "criteria": {\n    "done": { "trigger": "minecraft:impossible" }\n  }\n}\n')
print(len(D),'quests')
