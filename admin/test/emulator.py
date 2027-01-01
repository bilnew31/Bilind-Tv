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
try:
    adb('install','-r','admin/app/build/outputs/apk/debug/app-debug.apk'); adb('push','web/icon-512.png','/sdcard/Download/mylogo.png'); adb('shell','am','broadcast','-a','android.intent.action.MEDIA_SCANNER_SCAN_FILE','-d','file:///sdcard/Download/mylogo.png')
    print('net', any('1 received' in adb('shell','ping','-c','1','-W','3','api.github.com') or time.sleep(3) for _ in range(10)))
    adb('logcat','-c'); adb('shell','am','start','-n',A+'/.MainActivity'); time.sleep(6); w=W(); w.wait("!!document.querySelector('.pad')"); shot('01_pin')
    w.pin('2580'); w.pin('2580'); ck('token page',w.wait("!!document.querySelector('#tk')",10)); shot('02_token')
    w.fill('#tk',TK); w.click('[data-ok]'); ck('real token accepted, lists loaded',w.wait("document.querySelectorAll('.row').length>10"),w.js("(document.querySelector('.msg')||{}).textContent")); time.sleep(4); shot('03_channels')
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
    p=sp.run("adb shell run-as com.bilind.admin cat shared_prefs/vault.xml",shell=True,capture_output=True,text=True).stdout; ck('token and PIN not readable on the phone',len(p)>50 and TK not in p and '2580' not in p)
except BaseException as e: ck('crashed '+repr(e)[:400],False); shot('99_crash')
c=adb('logcat','-d'); ck('no crash in log','FATAL EXCEPTION' not in c); ck('token not in phone log',TK not in c)
open(O+'/log.txt','w').write('\n'.join(log)+'\n'+'\n'.join(l for l in c.splitlines() if 'AndroidRuntime' in l or 'chromium' in l and 'CONSOLE' in l)[-4000:].replace(TK,'***'))
