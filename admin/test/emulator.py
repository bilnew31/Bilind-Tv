"""تاقیکرنا ڕاستەقینە ل سەر مۆبایلەکا emulator: Keystore، PIN، GitHubا ڕاست (تنێ ل سەر branchا تاقیکرنێ)، پلەیەر، هەلبژارتنا وێنەی."""
import subprocess as sp, json, time, os, re, urllib.request, websocket
O='reports/admin'; os.makedirs(O,exist_ok=True); A='com.bilind.admin'; log=[]
def adb(*a,**k): return sp.run(['adb',*a],capture_output=True,text=True,timeout=120,**k).stdout
def shot(n):
    d=sp.run(['adb','exec-out','screencap','-p'],capture_output=True).stdout; open('/tmp/s.png','wb').write(d)
    from PIL import Image; Image.open('/tmp/s.png').convert('RGB').resize((540,1140 if False else int(540*Image.open('/tmp/s.png').height/Image.open('/tmp/s.png').width))).save(f'{O}/{n}.jpg',quality=82)
def ck(n,c,x=''): log.append(('ok   ' if c else 'FAIL ')+n+(' '+str(x)[:300] if x else '')); print(log[-1],flush=True)
class W:
    def __init__(s):
        for _ in range(40):
            u=adb('shell','cat','/proc/net/unix'); m=re.search(r'@(webview_devtools_remote_\d+)',u)
            if m:
                adb('forward','tcp:9222','localabstract:'+m[1])
                try: j=json.load(urllib.request.urlopen('http://localhost:9222/json',timeout=5)); s.w=websocket.create_connection(j[0]['webSocketDebuggerUrl'],suppress_origin=True,timeout=60); s.n=0; return
                except Exception as e: err=e
            time.sleep(1)
        raise SystemExit('no webview '+str(err))
    def js(s,e):
        s.n+=1; s.w.send(json.dumps({'id':s.n,'method':'Runtime.evaluate','params':{'expression':e,'awaitPromise':True,'returnByValue':True,'userGesture':True}}))
        while True:
            r=json.loads(s.w.recv())
            if r.get('id')==s.n:
                if 'exceptionDetails' in r['result']: raise Exception(str(r['result']['exceptionDetails'])[:400])
                return r['result']['result'].get('value')
    def click(s,q): s.js(f'document.querySelector({json.dumps(q)}).click()'); time.sleep(.25)
    def fill(s,q,v): s.js(f'(()=>{{const e=document.querySelector({json.dumps(q)});e.value={json.dumps(v)};e.dispatchEvent(new Event("input",{{bubbles:true}}));e.dispatchEvent(new Event("change",{{bubbles:true}}))}})()')
    def wait(s,e,t=40):
        for _ in range(t*2):
            try:
                if s.js(e): return True
            except Exception: pass
            time.sleep(.5)
        return False
    def pin(s,p):
        for c in p: s.js(f'document.querySelector(\'.pad [data-n="{c}"]\').click()')
        s.click('[data-go]')
def tap(rx,n=0):
    for _ in range(12):
        adb('shell','uiautomator','dump','/sdcard/u.xml'); x=adb('shell','cat','/sdcard/u.xml')
        m=[m for m in re.finditer(r'<node [^>]*>',x) if re.search(rx,m[0])]
        if len(m)>n:
            b=list(map(int,re.findall(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',m[n][0])[0])); adb('shell','input','tap',str((b[0]+b[2])//2),str((b[1]+b[3])//2)); return True
        time.sleep(1)
    return False
BR=os.environ['GITHUB_REF_NAME']; REPO=os.environ['GITHUB_REPOSITORY']; TK=os.environ['GH_TOKEN']
def remote(f):
    r=urllib.request.Request(f'https://api.github.com/repos/{REPO}/contents/{f}?ref={BR}',headers={'Authorization':'Bearer '+TK,'Accept':'application/vnd.github.raw+json'}); b=urllib.request.urlopen(r).read(); return json.loads(b) if f.endswith('json') else b
import signal
def late(*_): raise SystemExit('too long')
signal.signal(signal.SIGALRM,late); signal.alarm(1300)
try:
    adb('shell','settings','put','global','hide_error_dialogs','1'); time.sleep(20); adb('shell','am','force-stop','com.google.android.apps.nexuslauncher')
    adb('install','-r','admin/app/build/outputs/apk/debug/app-debug.apk'); adb('push','web/icon-512.png','/sdcard/Download/mylogo.png'); adb('shell','am','broadcast','-a','android.intent.action.MEDIA_SCANNER_SCAN_FILE','-d','file:///sdcard/Download/mylogo.png')
    print('net', any('1 received' in adb('shell','ping','-c','1','-W','3','api.github.com') or time.sleep(3) for _ in range(10)))
    adb('logcat','-c'); adb('shell','am','start','-n',A+'/.MainActivity'); time.sleep(6); w=W(); w.wait("!!document.querySelector('.pad')"); shot('01_pin')
    w.pin('2580'); w.pin('2580'); ck('token page',w.wait("!!document.querySelector('#tk')",10)); shot('02_token')
    
    for _ in range(8):
        w.fill('#tk',TK); w.click('[data-ok]')
        if w.wait("!document.querySelector('#tk') || (document.querySelector('.msg.bad')||{}).textContent",25) and w.js("!document.querySelector('#tk')"): break
        time.sleep(10)
    ck('real token accepted, lists loaded',w.wait("document.querySelectorAll('.row').length>10"),w.js("(document.querySelector('.msg')||{}).textContent")); time.sleep(4); shot('03_channels')
    before=remote('web/channels.json'); n0=len(before['channels'])
    w.click('[data-add]'); w.fill('#n','Taqikirin TV'); url=next(c['url'] for c in before['channels'] if c['id']=='rudaw'); w.fill('#u',url)
    w.click('#ts'); time.sleep(20); shot('04_player'); adb('shell','input','keyevent','4'); ck('good link',w.wait("document.querySelector('#rs').textContent.includes('✅')",10),w.js("document.querySelector('#rs').textContent"))
    w.fill('#u','https://example.com/nothing.m3u8'); w.click('#ts'); time.sleep(12); shot('05_player_bad'); adb('shell','input','keyevent','4'); ck('bad link',w.wait("document.querySelector('#rs').textContent.includes('❌')",10),w.js("document.querySelector('#rs').textContent"))
    w.fill('#u',url+'?t=1'); w.click('#pk'); time.sleep(5); shot('06_picker'); adb('shell','input','tap','177','1560'); ck('logo from phone',w.wait("document.querySelector('#im').src.startsWith('data:image/png')",15)); w.js("document.querySelector('#im').scrollIntoView({block:'center'})"); shot('07_form')
    w.js("document.querySelector('#n').scrollIntoView()"); 
    w.click('[data-b="0"]'); w.js("document.querySelector('[data-b]')&&document.querySelector('[data-b]').click()"); ck('pending',w.wait("!!document.querySelector('.pend')",5))
    w.click('[data-chip="ku"]'); w.click('.row'); w.fill('#n','Rudaw TAQI'); w.click('[data-b="0"]'); shot('08_pending')
    # کوشتن ۆ ژ نوی ڤەکرن: PIN دڤێت، توکن ۆ گوهرین دمینن
    adb('shell','am','force-stop',A); time.sleep(1); adb('shell','am','start','-n',A+'/.MainActivity'); time.sleep(5); w=W(); w.wait("!!document.querySelector('.pad')")
    ck('locked after restart',w.js("JSON.parse(Native.state()).unlocked")==False and w.js("Native.loadDraft()")=='' ); w.js("window.__r=null;const o=App.onHttp;App.onHttp=r=>{window.__r=r.code;o(r)};Native.http(9999,'GET','/git/ref/heads/main','','')"); ck('no GitHub access while locked',w.wait('window.__r===-1',5))
    w.pin('1111'); ck('wrong pin',w.js("document.querySelector('.msg').textContent")=='PIN خەلەتە'); w.pin('2580'); ck('draft survives restart',w.wait("(document.querySelector('.pend')||{}).textContent?.includes('2')")); 
    w.click('[data-save]'); time.sleep(.5); shot('09_changes'); w.click('[data-b="1"]'); ck('save finished',w.wait("document.querySelector('#sheet h1')?.textContent.includes('✅')",60),w.js("document.querySelector('#sheet').innerText")); shot('10_saved')
    a=remote('web/channels.json'); new=[c for c in a['channels'] if c['name']=='Taqikirin TV']
    ck('really on GitHub',len(a['channels'])==n0+1 and len(new)==1 and a['channels'][0]['name']=='Rudaw TAQI' and a['version']==before['version']+1); ck('picture on GitHub',remote('web/'+new[0]['logo'])[:4]==b'\x89PNG',new[0])
    w.click('[data-b="0"]'); w.click('[data-tab="hi"]'); w.wait("document.querySelectorAll('[data-h]').length>1"); shot('11_history'); w.click('[data-h="1"]'); w.wait("!!document.querySelector('#sheet [data-b]')"); shot('12_restore'); w.click('[data-b="0"]'); w.wait("document.querySelector('#sheet').hidden",60)
    r=remote('web/channels.json'); ck('restore on GitHub',r['channels']==before['channels'] and r['version']==before['version']+2)
    for t in('fi','pr','se'): w.click(f'[data-tab="{t}"]'); time.sleep(3); shot('13_'+t)
    w.click('[data-tab="ch"]'); w.click('[data-sort]'); shot('14_sort'); w.click('[data-sort]'); w.click('[data-add]'); adb('shell','input','tap','540','420'); time.sleep(3); shot('15_keyboard')
    # لیستەکا فیلمان: فایل ژ مۆبایلێ، تاقیکرن، وێنە ژ فیلمی، پاشەکەفتکرن
    adb('shell','input','keyevent','4'); time.sleep(1); w.js("App.back()"); F=json.load(open('admin/test/sample-films.json'))
    m='#EXTM3U\n#EXTINF:-1 group-title="فیلمێن ئینگلیزی",Gran Dillama (2013)\n'+F['f-caminandes-2']+'\n#EXTINF:-1 group-title="فیلمێن ئینگلیزی",Coffee Run 2020\n'+F['f-coffee-run']+'\n#EXTINF:-1 group-title="Animation",Monkaa\n'+F['f-monkaa']+'\n#EXTINF:-1 group-title="Animation",Broken\nhttps://archive.org/download/nope-nope-xx/a.mp4\n#EXTINF:-1 group-title="Animation",Live\n'+url+'\n#EXTINF:-1 group-title="Animation",Bennu\n'+F['f-bennu']+'\n'
    open('/tmp/filmlist.m3u','w',encoding='utf-8').write(m); adb('push','/tmp/filmlist.m3u','/sdcard/Download/filmlist.m3u'); adb('shell','content','call','--uri','content://media/external/file','--method','scan_volume','--arg','external_primary')
    w.click('[data-tab="fi"]'); w.click('[data-list]'); time.sleep(.5); shot('20_list'); w.click('#lf'); time.sleep(4); tap(r'content-desc="Show roots"'); time.sleep(2); shot('21_file_picker'); tap(r'text="(sdk_gphone|Android SDK|Pixel)[^"]*"') ; time.sleep(2); tap(r'text="Download"'); time.sleep(2); shot('21b_download'); tap(r'text="filmlist.m3u"')
    got=w.wait("document.querySelectorAll('[data-g]').length==2",10); ck('M3U file opened from the phone',got)
    if not got:
        adb('shell','input','keyevent','4'); time.sleep(1); adb('shell','am','start','-n',A+'/.MainActivity'); time.sleep(1)
        w.js("(()=>{const n=Native;window.Native=new Proxy({},{get:(_,k)=>k==='paste'?()=>"+json.dumps(m)+":(...a)=>n[k](...a)})})()"); w.click('#lp'); w.wait("document.querySelectorAll('[data-g]').length==2",5)
    shot('22_groups'); fb=remote('web/films.json'); w.click('[data-b="0"]'); time.sleep(5); shot('23_testing'); ck('batch finished',w.wait("document.querySelectorAll('.imp').length>0",200)); time.sleep(1); shot('24_review')
    t=w.js("document.querySelector('#sheet').innerText"); ck('4 work, 2 explained',w.js("document.querySelectorAll('.imp').length")==4 and 'Broken' in t and 'ڕاستەوخۆ' in t,t[-400:]); w.js("document.querySelector('#rb').scrollIntoView()"); time.sleep(.5); shot('25_review_bad')
    w.click('[data-b="0"]'); w.click('[data-save]'); w.click('[data-b="1"]'); ck('list saved',w.wait("document.querySelector('#sheet h1')?.textContent.includes('✅')",90)); fa=remote('web/films.json'); nf=fa['films'][:4]; ck('films on GitHub',len(fa['films'])==len(fb['films'])+4 and len(fa['categories'])==len(fb['categories'])+2 and nf[0]['year']==2013,[(x['name'],x['year'],x['minutes'],x['category']) for x in nf])
    from PIL import Image
    import io
    S=Image.new('RGB',(960,540))
    for i,x in enumerate(nf): S.paste(Image.open(io.BytesIO(remote('web/'+x['poster']))),(i%2*480,i//2*270))
    S.save(O+'/26_posters.jpg',quality=85); w.click('[data-b="0"]'); time.sleep(1); shot('27_films')
    # ڕێکخستن: هەمی کەنال، پەیام، پۆل، باژێر، داگرتن
    w.click('[data-tab="se"]'); time.sleep(.5); shot('30_settings'); row=lambda n:w.js("[...document.querySelectorAll('#app .row')].find(r=>r.querySelector('b')?.textContent==="+json.dumps(n)+").click()")
    row('ژمارا داگرتنێن ئەپی'); ck('downloads',w.wait("+(document.querySelector('#sheet .big')||{}).textContent>0",20),w.js("document.querySelector('#sheet').innerText")[:160]); shot('31_stats'); w.js('App.back()')
    row('پەیام بۆ بینەران'); w.fill('#n','سلاڤ ژ تاقیکرنێ'); w.click('[data-b="0"]'); row('ڕەنگ ۆ لۆگۆ'); w.click('[data-th="green"]'); w.click('[data-b="0"]')
    row('باژێرێن کەش ۆ هەوایێ'); w.click('[data-b="0"]'); w.fill('#cq','Erbil'); w.click('#cg'); ck('city search',w.wait("!!document.querySelector('[data-ci]')",20),w.js("document.querySelector('#cr').innerText")); shot('32_city'); w.js("[...document.querySelectorAll('[data-mo]')].find(b=>b.textContent==='شێخان').click()"); w.js('App.back()')
    row('پۆلێن کەنالان'); w.click('[data-b="0"]'); w.fill('#n','سریال'); w.click('[data-b="0"]'); time.sleep(.3); shot('33_groups'); w.js('App.back()')
    row('تاقیکرنا هەمی کەنالان'); w.click('[data-b="0"]'); t0=time.time(); time.sleep(12); shot('34_checking'); ck('all channels checked',w.wait("!!document.querySelector('[data-kh]')",420),f'{time.time()-t0:.0f}s '+w.js("document.querySelector('#sheet h1').textContent")); shot('35_dead')
    dead=w.js("JSON.stringify([...document.querySelectorAll('#sheet [data-ko]')].map(b=>[b.dataset.ko,b.querySelector('span').textContent]))"); open(O+'/dead.json','w').write(dead); dead=json.loads(dead); ck('rudaw alive',not any(x[0]=='rudaw' for x in dead),len(dead))
    # یەکسانی: ئەوا ل لیستێ دا یە، د پلەیەری ژی دا کار ناکەت؟
    bad=0
    for i,_ in dead[:6]:
        w.click(f'[data-kt="{i}"]'); time.sleep(9); adb('shell','input','keyevent','4'); time.sleep(1.5)
    left=w.js("document.querySelectorAll('#sheet [data-ko]').length"); ck('dead ones are really dead in the player',len(dead)-left==0,len(dead)-left)
    w.click('[data-kh]'); w.js('App.back()'); w.click('[data-save]'); w.click('[data-b="1"]'); ck('settings saved',w.wait("document.querySelector('#sheet h1')?.textContent.includes('✅')",60)); c=remote('web/channels.json'); k=c['config']; ck('settings on GitHub',k['theme']=='green' and k['message']['text'].startswith('سلاڤ') and k['groups'][-1]['name']=='سریال' and k['cities'][-1]=={'name':'شێخان','lat':36.69,'lon':43.35} and [x['id'] for x in c['channels'] if x.get('hidden')]==[dead[0][0]],k['cities'][-1]); w.click('[data-b="0"]')
    p=sp.run("adb shell run-as com.bilind.admin cat shared_prefs/vault.xml",shell=True,capture_output=True,text=True).stdout; ck('token and PIN not readable on the phone',len(p)>50 and TK not in p and '2580' not in p)
except BaseException as e: ck('crashed '+repr(e)[:400],False); shot('99_crash')
c=adb('logcat','-d'); ck('no crash in log','FATAL EXCEPTION' not in c); ck('token not in phone log',TK not in c)
open(O+'/log.txt','w').write('\n'.join(log)+'\n'+'\n'.join(l for l in c.splitlines() if 'AndroidRuntime' in l or 'chromium' in l and 'CONSOLE' in l)[-4000:].replace(TK,'***'))
