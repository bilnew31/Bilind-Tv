"""ڕوویێ ئەپی د Chromium دا، دگەل Nativeەکێ ساختە ۆ GitHubەکێ ساختە."""
import json, sys, os, http.server, threading, functools
from playwright.sync_api import sync_playwright
H=os.path.dirname(os.path.abspath(__file__)); UI=H+'/../app/src/main/assets/ui'; WEB=H+'/../../web'; OUT=sys.argv[1] if len(sys.argv)>1 else '/tmp/ui'
os.makedirs(OUT,exist_ok=True)
srv=http.server.ThreadingHTTPServer(('127.0.0.1',8899),functools.partial(type('Q',(http.server.SimpleHTTPRequestHandler,),{'log_message':lambda *a:None}),directory=UI)); threading.Thread(target=srv.serve_forever,daemon=True).start()
rd=lambda f:open(WEB+'/'+f,encoding='utf-8').read()
MOCK=open(H+'/fake-github.js').read()+"\nconst GH=fakeGithub("+json.dumps({'web/channels.json':rd('channels.json'),'web/films.json':rd('films.json')})+""");window.GH=GH;
const V={pin:null,tok:null,un:false,draft:'',fails:0,clip:'github_pat_'+'a'.repeat(40),opened:[],tested:[]};window.V=V;
window.Native={state:()=>JSON.stringify({hasPin:!!V.pin,hasToken:!!V.tok,unlocked:V.un,wait:V.fails>=5?60:0,repo:'bilnew31/Bilind-Tv',branch:'main',version:'1.0'}),
setPin:p=>{V.pin=p;V.un=true;return true},unlock:p=>{if(p===V.pin){V.un=true;V.fails=0;return true}V.fails++;return false},lock:()=>{V.un=false},saveToken:t=>{V.tok=t;return true},wipe:()=>{V.pin=V.tok=null;V.un=false;V.draft=''},
saveDraft:s=>{V.draft=s},loadDraft:()=>V.draft,paste:()=>V.clip,clearClip:()=>{V.clip=''},openGithub:u=>V.opened.push(u),
test:(url,name,film)=>{V.tested.push(url);setTimeout(()=>App.onTest({ok:!url.includes('dead'),err:'سێرڤەر بەرسڤێ نادەت',minutes:film?12:0,url}),50)},
keepOn(){},stopCheck(){},fetch(id,u){setTimeout(()=>App.onHttp({id,code:200,body:u.includes('geocoding')?JSON.stringify({results:[{name:'Shekhan',latitude:30.3,longitude:69.3,country_code:'PK',country:'Pakistan'},{name:'Shekhan',admin1:'Nineveh',country:'Iraq',country_code:'IQ',latitude:36.69333,longitude:43.35}]}):u.includes('good')?GH.file('web/channels.json'):'nope'}),30)},startCheck(s){const l=JSON.parse(s);let i=0;const t=setInterval(()=>{for(let k=0;k<40&&i<l.length;k++,i++)App.onCheck({id:l[i].id,err:i%100===7?'سێرڤەر بەرسڤێ نادەت':''});if(i>=l.length){clearInterval(t);App.onCheck({done:true})}},60)},bt:'',startBatch(s){const a=JSON.parse(s);V.batches=(V.batches||0)+1;this.bt=JSON.stringify(a.map(x=>'ok' in x?x:{...x,ok:!x.url.includes('dead'),err:x.url.includes('dead')?'سێرڤەر بەرسڤێ نادەت':'',minutes:90,poster:x.url.includes('dead')?undefined:V.jpg}));setTimeout(()=>App.onBatch({}),50)},loadBatch(){return this.bt},clearBatch(){this.bt=''},
http:(id,m,p,a,b)=>setTimeout(()=>App.onHttp({id,...GH.req(m,p,b)}),30)};"""
bad=[]
def ck(n,c):
    print('ok  ' if c else 'FAIL',n); 
    if not c: bad.append(n)
with sync_playwright() as p:
    b=p.chromium.launch(); g=b.new_page(viewport={'width':393,'height':800},device_scale_factor=2); errs=[]
    g.on('pageerror',lambda e:errs.append(str(e))); g.on('console',lambda m:errs.append(m.text) if m.type=='error' and 'ERR_' not in m.text and 'Failed to load' not in m.text else None)
    def img(r):
        f=WEB+'/'+r.request.url.split('/web/')[-1].split('?')[0]
        r.fulfill(path=f) if os.path.exists(f) else r.abort()
    g.route('https://raw.githubusercontent.com/**',img); g.route('**/*.png',lambda r:img(r) if 'raw.' in r.request.url else r.abort())
    g.add_init_script(MOCK); g.goto('http://127.0.0.1:8899/index.html')
    S=lambda n:g.screenshot(path=f'{OUT}/{n}.png'); P=lambda s:[g.click(f'.pad [data-n="{c}"]') for c in s]
    txt=lambda:g.inner_text('body'); J=lambda f:g.evaluate(f"JSON.parse(GH.file('web/{f}'))")
    P('1234'); S('01_pin'); g.click('[data-go]'); P('9999'); g.click('[data-go]'); ck('pin mismatch asks again','نە وەک' in txt())
    P('1234'); g.click('[data-go]'); P('1234'); g.click('[data-go]'); g.wait_for_selector('#tk'); S('02_token')
    g.click('[data-open]'); ck('token url',all(x in g.evaluate('V.opened[0]') for x in('contents=write','expires_in=365','target_name=bilnew31')))
    g.fill('#tk','ghp_'+'a'*36); g.click('[data-ok]'); ck('classic token refused','classic' in txt())
    g.evaluate("GH.fail=m=>m==='POST'?{code:403,msg:'Resource not accessible'}:null"); g.click('[data-paste]'); g.click('[data-ok]'); g.wait_for_timeout(300); ck('read-only token refused','Read and write' in g.inner_text('.msg')); S('02b_token_bad')
    g.evaluate('GH.fail=null'); g.click('[data-ok]'); g.wait_for_selector('.row'); g.wait_for_timeout(700); S('03_channels'); ck('clipboard cleared',g.evaluate('V.clip')=='')
    ck('rudaw first','Rudaw' in g.inner_text('.row >> nth=0'))
    n=g.locator('.row').count(); [ (g.evaluate("document.querySelector('.page').scrollTop=1e6"),g.wait_for_timeout(60)) for _ in range(12)]; ck(f'scroll loads all ({g.locator(".row").count()})',g.locator('.row').count()==len(J('channels.json')['channels']))
    g.fill('#q','rudaw'); ck('search',g.locator('.row').count()>=1); g.fill('#q','')
    # کەنالەکێ نوی + لۆگۆ
    g.click('[data-add]'); g.fill('#n','Duhok <b>TV'); g.fill('#u','https://a.b/dead.m3u8'); g.click('#ts'); g.wait_for_selector('#rs:not([hidden])'); ck('dead link shown','❌' in g.inner_text('#rs'))
    g.fill('#u','https://a.b/live.m3u8'); g.click('#ts'); g.wait_for_timeout(200); ck('ok link shown','✅' in g.inner_text('#rs'))
    with g.expect_file_chooser() as fc: g.click('#pk')
    fc.value.set_files(WEB+'/icon-512.png'); g.wait_for_timeout(400); g.select_option('#c','badinan'); S('04_new_channel'); g.click('[data-b="0"]'); g.wait_for_selector('.pend'); S('05_pending')
    # دەستکاری، ژێبرن، ڕێز
    g.click('[data-chip="badinan"]'); ck('name escaped',g.locator('.row b b').count()==0 and 'Duhok <b>TV' in txt())
    g.click('[data-sort]'); S('06_sort'); first=g.locator('.row').nth(2).get_attribute('data-id'); g.locator('.row').nth(2).locator('[data-up]').click(); ck('moved up',g.locator('.row').nth(1).get_attribute('data-id')==first); g.click('[data-sort]')
    g.click('[data-chip="all"]'); g.click('.row >> nth=1'); g.click('#dl'); S('07_delete'); g.click('[data-b="0"]'); ck('k24 gone from view','K24' not in g.inner_text('.row >> nth=1'))
    # فیلم
    g.click('[data-tab="fi"]'); g.wait_for_timeout(300); S('08_films'); g.click('[data-add]'); g.fill('#n','فیلما نوی'); g.fill('#o','New Film'); g.fill('#u','http://a.b/x.mp4'); g.click('[data-b="0"]'); ck('film must be https','https' in g.inner_text('#toast'))
    g.fill('#u','https://a.b/x.mp4'); g.click('#ts'); g.wait_for_timeout(200); ck('minutes filled',g.input_value('#m')=='12')
    with g.expect_file_chooser() as fc: g.click('#pk')
    fc.value.set_files(WEB+'/promos/gali-electronics.png'); g.wait_for_timeout(400); S('09_new_film'); g.click('[data-b="0"]')
    # ڕیکلام
    g.click('[data-tab="pr"]'); g.wait_for_timeout(300); S('10_promos'); g.click('[data-add]')
    with g.expect_file_chooser() as fc: g.click('#pk')
    fc.value.set_files(WEB+'/promos/gali-electronics.png'); g.wait_for_timeout(400); g.fill('#n','Shop'); g.fill('#d','2027-02-01'); S('11_new_promo'); g.click('[data-b="0"]')
    d=g.evaluate('V.draft.length'); ck(f'draft kept ({d})',d>1000)
    # ژ نوی ڤەکرن: گوهرین دمینن
    g.evaluate("sessionStorage.x=JSON.stringify(V)"); g.evaluate("Native.lock();App.onLock()"); P('1111'); g.click('[data-go]'); ck('wrong pin','خەلەتە' in txt()); P('1234'); g.click('[data-go]'); g.wait_for_selector('.pend'); ck('pending survives lock','5' in g.inner_text('.pend'))
    before=J('channels.json'); g.click('[data-save]'); g.wait_for_timeout(250); S('12_changes'); g.evaluate("GH.fail=()=>({code:0})"); g.click('[data-b="1"]'); g.wait_for_timeout(4500); ck('offline message','ئینتەرنێت' in txt()); S('13_offline'); ck('still pending',g.evaluate('JSON.parse(V.draft).ops.length')==5)
    g.evaluate('GH.fail=null'); g.click('[data-b="0"]'); g.wait_for_timeout(1500); S('14_saved'); c=J('channels.json'); f=J('films.json'); nw=[x for x in c['channels'] if x['id'].startswith('k-duhok')]
    ck('saved to github',len(nw)==1 and nw[0]['category']=='badinan' and not any(x['id']=='k24' for x in c['channels']) and f['films'][0]['original']=='New Film' and f['films'][0]['minutes']==12 and c['promos'][0]['until']=='2027-02-01')
    ck('only one commit, pictures stored',g.evaluate("!!GH.file('web/"+nw[0]['logo']+"') && !!GH.file('web/"+f['films'][0]['poster']+"') && GH.commits[GH.head].parent===Object.keys(GH.commits)[0]")); ck('draft empty',g.evaluate('JSON.parse(V.draft).ops.length')==0)
    g.click('[data-b="0"]'); ck('no pending bar',g.locator('.pend').count()==0)
    g.click('[data-tab="hi"]'); g.wait_for_selector('[data-h]'); g.wait_for_timeout(200); S('15_history'); g.click('[data-h="1"]'); g.wait_for_selector('[data-b="0"]'); g.wait_for_timeout(250); S('16_restore'); g.click('[data-b="0"]'); g.wait_for_timeout(1500)
    a=J('channels.json'); ck('restored',[x['id'] for x in a['channels']]==[x['id'] for x in before['channels']] and a['version']==before['version']+2)
    g.click('[data-tab="se"]'); S('17_settings'); pg=lambda n:(g.click(f'.row:has(b:text-is("{n}"))'),g.wait_for_timeout(230))
    X=lambda:g.click('[data-close]'); CF=lambda:g.evaluate("JSON.parse(V.draft).ops.filter(o=>o.k==='cfg').reduce((a,o)=>(a[o.key]=o.value,a),{})")
    pg('پۆلێن فیلمان'); g.click('[data-b="0"]'); g.fill('#n','دۆکیومێنتاری'); g.click('[data-b="0"]'); ck('film category added','دۆکیومێنتاری' in g.inner_text('#sheet')); X()
    pg('پۆلێن کەنالان'); S('30_groups'); g.click('[data-mu="4"]'); ck('group moved',[x['id'] for x in CF()['groups']][3:5]==['sport','ar']); g.click('[data-b="0"]'); g.fill('#n','سریال'); g.click('[data-ic="🎭"]'); g.click('[data-co="#8B5CF6"]'); S('31_group_form'); g.click('[data-b="0"]'); ck('new group',CF()['groups'][-1]['name']=='سریال' and CF()['groups'][-1]['color']=='#8B5CF6' and CF()['groups'][-1]['id'].startswith('g-'))
    g.click('button.tx:has(b:text-is("عەرەبی"))'); g.wait_for_timeout(200); S('32_arabic'); g.check('[data-sb="ar_jo"]'); g.click('[data-b="0"]'); ck('jordan button',any(z['id']=='ar_jo' for x in CF()['groups'] if x['id']=='ar' for z in x['subs'])); g.click('button.tx:has(b:text-is("فارسی"))'); g.click('#hd'); ck('group hidden',[x['id'] for x in CF()['groups'] if x.get('hidden')]==['fa']); X()
    pg('کەنالێن پێشیێ'); g.click('[data-px="1"]'); g.fill('#pq','waar'); g.click('[data-pa="waar"]'); g.click('[data-mu="2"]'); ck('pinned',CF()['pinned']==['rudaw','waar','ava']); S('33_pinned'); X()
    pg('پەیام بۆ بینەران'); g.fill('#n','جەژنا وە پیرۆز بیت 🎉'); g.fill('#un','2027-03-25'); S('34_message'); g.click('[data-b="0"]'); ck('message',CF()['message']['until']=='2027-03-25')
    pg('ڕەنگ ۆ لۆگۆ'); g.click('[data-th="blue"]')
    with g.expect_file_chooser() as fc: g.click('#pk')
    fc.value.set_files(WEB+'/icon-512.png'); g.wait_for_timeout(400); S('35_theme'); g.click('[data-b="0"]'); ck('theme and logo',CF()['theme']=='blue' and CF()['logo'].startswith('logos/a-') and CF()['logo'] in g.evaluate('Object.keys(JSON.parse(V.draft).images)'))
    pg('نڤیسینێن ئەپی'); g.fill('[data-tx="welcome"]','سلاڤ! {n} کەنال'); S('36_texts'); g.click('[data-b="0"]'); ck('texts',CF()['texts']=={'welcome':'سلاڤ! {n} کەنال'})
    pg('باژێرێن کەش ۆ هەوایێ'); g.click('[data-cx="11"]'); g.click('[data-b="0"]'); g.fill('#cq','shekhan'); g.click('#cg'); g.click('[data-ci="0"]'); g.fill('#n','شێخا'); S('37_city'); g.click('[data-b="0"]'); ck('city',len(CF()['cities'])==12 and CF()['cities'][-1]=={'name':'شێخا','lat':36.693,'lon':43.35}); g.click('[data-b="0"]'); g.click('[data-mo]:has-text("شێخان")'); ck('ready city',CF()['cities'][-1]=={'name':'شێخان','lat':36.69,'lon':43.35}); S('38_cities'); X()
    pg('سێرڤەرێ یەدەگ'); g.fill('#u','https://bad.example.com'); g.click('[data-b="0"]'); g.wait_for_timeout(150); ck('bad server refused','نەهاتە دیتن' in g.inner_text('#sheet')); g.fill('#u','https://good.pages.dev/'); g.click('[data-b="0"]'); g.wait_for_timeout(150); ck('server',CF()['servers']==['https://good.pages.dev'])
    pg('ژمارا داگرتنێن ئەپی'); g.wait_for_timeout(200); S('39_stats'); ck('downloads',g.inner_text('#sheet .big')=='42'); X()
    pg('تاقیکرنا هەمی کەنالان'); g.click('[data-b="0"]'); g.wait_for_timeout(250); S('40_check'); g.wait_for_selector('[data-kh]'); S('41_check_done'); nb=g.locator('[data-kh]').count(); ck(f'{nb} dead listed',nb==5); g.click('[data-kh] >> nth=0'); ck('hidden from the list','ڤەشارتی' in g.inner_text('#sheet')); g.click('#ka'); g.click('[data-b="0"]'); ck('all hidden',g.evaluate("JSON.parse(V.draft).ops.filter(o=>o.k==='set'&&o.patch.hidden===true).length")==5); S('42_check_hidden'); X()
    S('43_settings'); g.click('[data-tab="ch"]'); g.click('[data-chip="hid"]'); ck('hidden chip',g.locator('.row').count()==5); S('44_hidden'); g.click('.row >> nth=0'); g.click('#hd'); ck('shown again',g.locator('.row').count()==4)
    g.click('[data-chip="all"]'); g.click('[data-add]'); g.fill('#n','Serial TV'); g.fill('#u','https://a.b/serial.m3u8'); g.select_option('#c',label='سریال'); g.click('[data-b="0"]')
    g.click('[data-save]'); S('45_changes'); g.click('[data-b="1"]'); g.wait_for_selector('#sheet h1:has-text("✅")'); g.click('[data-b="0"]'); c=J('channels.json'); k=c['config']
    ck('all settings saved',k['theme']=='blue' and k['pinned']==['rudaw','waar','ava'] and sum(1 for x in c['channels'] if x.get('hidden'))==4 and next(x for x in c['channels'] if x['name']=='Serial TV')['category']==k['groups'][-1]['id'] and g.evaluate("!!GH.file('web/"+k['logo']+"')")); g.click('[data-tab="se"]'); ck('back leaves tab',g.evaluate('App.back()') and 'کەنال' in g.inner_text('h1')); ck('back at root exits',not g.evaluate('App.back()'))
    # لیستەکا فیلمان
    import base64; g.evaluate("j=>{V.jpg=j}",base64.b64encode(open(WEB+'/'+J('films.json')['films'][1]['poster'],'rb').read()).decode())
    g.click('[data-tab="fi"]'); g.wait_for_timeout(200); S('21_films_list_button'); had=J('films.json'); g.click('[data-list]'); g.wait_for_timeout(250); S('22_list_start')
    g.evaluate("V.clip='hello'"); g.click('#lp'); ck('empty list explained','نەهاتنە' in g.inner_text('#lm')); g.evaluate("V.clip='https://a.b/x.m3u'"); g.click('#lp'); ck('list link explained','داگرە' in g.inner_text('#lm'))
    m='#EXTM3U\n'+''.join(f'#EXTINF:-1 group-title="{c}",{c} Film {i} (20{10+i})\nhttps://x.y/{c}{i}.mp4\n' for c in('Kurdi','Arabic','English') for i in range(4))+'#EXTINF:-1 group-title="English",Broken\nhttps://x.y/dead.mp4\n#EXTINF:-1,Acc\nhttp://h/movie/u/p/1.mp4\n#EXTINF:-1,Have\n'+had['films'][0]['url']+'\n'
    open('/tmp/l.m3u','w').write(m)
    with g.expect_file_chooser() as fc: g.click('#lf')
    fc.value.set_files('/tmp/l.m3u'); g.wait_for_selector('[data-g]'); g.wait_for_timeout(250); S('23_list_groups'); ck('duplicate and account told','بەری نوکە' in g.inner_text('#sheet') and 'IPTV' in g.inner_text('#sheet')); ck('13 found','13' in g.inner_text('#sheet h1'))
    g.select_option('[data-g="0"]','?'); g.fill('.gr input','فیلمێن کوردی'); g.press('.gr input','Enter'); g.click('[data-b="0"]'); g.wait_for_selector('.imp'); g.wait_for_timeout(300); S('24_list_review')
    ck('12 work, 1 not',g.locator('.imp').count()==12 and 'Broken' in g.inner_text('#sheet')); g.evaluate("Native.lock();App.onLock()"); P('1234'); g.click('[data-go]'); g.wait_for_selector('.imp'); ck('list survives lock',g.locator('.imp').count()==12)
    g.locator('.imp input[type=checkbox]').nth(3).uncheck(); g.locator('.imp .b > input').nth(0).fill('فیلمەک'); g.evaluate("document.querySelector('#rb').scrollIntoView()"); S('25_list_bad'); ck('button count','(11)' in g.inner_text('[data-b="0"]')); g.click('[data-b="0"]'); g.wait_for_timeout(300); S('26_list_added')
    g.click('[data-save]'); g.click('[data-b="1"]'); g.wait_for_selector('#sheet h1:has-text("✅")'); f=J('films.json'); nf=f['films'][:11]; cn={c['id']:c['name'] for c in f['categories']}
    ck('11 saved in list order',len(f['films'])==len(had['films'])+11 and nf[0]['name']=='فیلمەک' and nf[1]['name']=='Kurdi Film 1' and nf[1]['year']==2011 and nf[1]['minutes']==90 and nf[-1]['name']=='English Film 3')
    ck('categories',[cn[x['category']] for x in (nf[0],nf[4],nf[-1])]==['فیلمێن کوردی','Arabic','English']); ck('posters stored',all(g.evaluate("p=>!!GH.file('web/'+p)",x['poster']) for x in nf) and len({x['poster'] for x in nf})==11); ck('list cleared',g.evaluate('Native.loadBatch()')==''); g.click('[data-b="0"]')
    g.evaluate("Native.lock();App.onLock()")
    for _ in range(5): P('0000'); g.click('[data-go]')
    ck('locked out after 5',g.locator('.pad [data-n="1"]').is_disabled()); S('18_lockout')
    # پیڤانێن بچووک: چ تشت ژ شاشەیێ دەرنەکەڤیت
    g.set_viewport_size({'width':320,'height':600}); g.evaluate('V.fails=0'); g.evaluate('App.onLock()'); P('1234'); g.click('[data-go]'); g.wait_for_selector('.row'); S('19_small'); g.click('[data-tab="fi"]'); S('19b_small_films'); g.click('[data-tab="se"]'); pg('پۆلێن کەنالان'); S('19c_small_groups'); ck('no sideways (groups)',g.evaluate('document.documentElement.scrollWidth')<=320); X(); g.click('[data-tab="ch"]'); ck('no sideways scroll',g.evaluate('document.documentElement.scrollWidth')<=320)
    g.click('[data-sort]'); S('20_small_sort'); ck('no js errors '+str(errs[:3]),not errs); b.close()
sys.exit(1 if bad else 0)
