/* Bilind Admin – ڕوو. Native: (Kotlin) توکن، PIN، http، تاقیکرن. */
const App = (() => {
  const $ = (s, r = document) => r.querySelector(s), $$ = (s, r = document) => [...r.querySelectorAll(s)];
  const esc = s => String(s ?? '').replace(/[&<>"']/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
  const app = $('#app'), sheet = $('#sheet');
  let env = JSON.parse(Native.state());
  const RAW = `https://raw.githubusercontent.com/${env.repo}/${env.branch}/web/`;

  // ---------- http ----------
  let hid = 0; const waiting = new Map();
  const api = (method, path, o) => new Promise(ok => { const id = ++hid; waiting.set(id, ok); Native.http(id, method, path, o.accept, o.body); });
  const web = url => new Promise(ok => { const id = ++hid; waiting.set(id, ok); Native.fetch(id, url); });
  const git = Git.make(api, env.branch);
  const say = e => ({
    '0': 'ئینتەرنێت نینە. گرێدانێ سەحکە ۆ جارەکا دی تاقی بکە.', '-1': 'پێدڤیە PIN بهێتە نڤیسین.',
    '401': 'توکن خەلەتە یان دەمێ وی ب دوماهی هاتیە. ل «ڕێکخستن» توکنەکێ نوی دانە.',
    '403': /rate limit/i.test(e.message) ? 'GitHub دبێژیت گەلەک داخواز هاتنە هنارتن. پشتی چەند خولەکان جارەکا دی تاقی بکە.' : 'توکن مافێ نڤیسینێ نینە. دڤێت Contents ل سەر «Read and write» بیت.',
    '404': 'توکن ناگەهیتە Bilind-Tv. دەمێ چێکرنا توکنی دڤێت Bilind-Tv بهێتە هەلبژارتن.',
    '-10': 'نەهاتە پاشەکەفتکرن:\n' + e.message,
  }[String(e.code)] || (e.code >= 500 ? 'GitHub نوکە بەرسڤێ نادەت. پشتی چەند خولەکان جارەکا دی تاقی بکە.' : 'خەلەتیەک چێبوو: ' + (e.message || e)));

  // ---------- دۆخ ----------
  let base = null, ops = [], images = {}, fresh = {}, view = null, tab = 'ch', chip = 'all', q = '', sort = false, picked = null, shownN = 60, skipped = [];
  const recompute = () => { const r = Core.apply(base.state, ops); view = r.state; skipped = r.skipped; };
  const persist = () => Native.saveDraft(JSON.stringify({ ops, images }));
  function push(op, msg) { ops = Core.addOp(ops, op); recompute(); gcImages(); persist(); toast(msg || 'هاتە زێدەکرن بۆ گوهرینان'); render(); }
  function gcImages() { const used = new Set([...Core.images(view), ...ops.flatMap(o => [o.item, o.patch, o.k === 'cfg' ? { logo: o.key === 'logo' ? o.value : '' } : null].filter(Boolean).flatMap(x => [x.logo, x.poster, x.image]))]); for (const p of Object.keys(images)) if (!used.has(p)) delete images[p]; }
  const changed = id => ops.some(o => o.id === id || (o.item && o.item.id === id));
  const src = p => !p ? '' : /^https?:/.test(p) ? p : (images[p] || fresh[p]) ? `data:image/${p.endsWith('png') ? 'png' : 'jpeg'};base64,${images[p] || fresh[p]}` : RAW + p.replace(/^\/+/, '').split('/').map(encodeURIComponent).join('/');

  let tt; function toast(m) { const t = $('#toast'); t.textContent = m; t.hidden = false; clearTimeout(tt); tt = setTimeout(() => t.hidden = true, 2600); }
  const logo = '<svg class="logo" viewBox="0 0 512 512" aria-hidden="true"><path d="M256 178 186 96M256 178l70-82" stroke="#ffb020" stroke-width="26" stroke-linecap="round"/><circle cx="186" cy="96" r="22" fill="#ffb020"/><circle cx="326" cy="96" r="22" fill="#ffb020"/><rect x="92" y="172" width="328" height="236" rx="52" fill="#2f6bff" stroke="#fff" stroke-width="18"/><path d="m220 236 98 54-98 54z" fill="#fff" stroke="#fff" stroke-width="22" stroke-linejoin="round"/></svg>';

  // ---------- PIN ----------
  function pinPad(title, sub, onDone, opt = {}) {
    let v = '', timer;
    app.innerHTML = `<div class="pin">${logo}<h1>${title}</h1><p class="mut">${sub}</p><div class="dots"></div><p class="msg bad" role="alert"></p>
      <div class="pad">${[1, 2, 3, 4, 5, 6, 7, 8, 9].map(n => `<button data-n="${n}">${n}</button>`).join('')}<button class="t" data-x aria-label="ژێبرن">⌫</button><button data-n="0">0</button><button class="go" data-go>باشە</button></div>
      ${opt.forgot ? '<button class="ib" data-forgot style="background:none;color:var(--mut)">من PIN ژ بیر کر</button>' : ''}${opt.cancel ? '<button class="ib" data-cancel style="background:none;color:var(--mut)">زڤڕین</button>' : ''}</div>`;
    const msg = m => $('.msg', app).textContent = m;
    const draw = () => { $('.dots', app).innerHTML = Array.from({ length: Math.max(4, v.length) }, (_, i) => `<i class="${i < v.length ? 'on' : ''}"></i>`).join(''); $('[data-go]', app).disabled = v.length < 4; };
    const block = () => { const w = JSON.parse(Native.state()).wait; clearInterval(timer); if (!w) { $$('.pad button', app).forEach(b => b.disabled = false); msg(''); draw(); return; }
      $$('.pad button', app).forEach(b => b.disabled = true); let n = w; const t = () => { if (!$('.pad', app)) return clearInterval(timer); msg(`چەند جار خەلەت. ${n > 90 ? Math.ceil(n / 60) + ' خولەکان' : n + ' چرکەیان'} چاڤەڕێ بە`); if (--n < 0) block(); }; t(); timer = setInterval(t, 1000); };
    $('.pin', app).onclick = e => {
      const b = e.target.closest('button'); if (!b) return;
      if ('n' in b.dataset) { if (v.length < 6) v += b.dataset.n; msg(''); draw(); }
      else if ('x' in b.dataset) { v = v.slice(0, -1); draw(); }
      else if ('go' in b.dataset) { const p = v; v = ''; draw(); const m = onDone(p); if (m) { msg(m); if (opt.forgot) { if (JSON.parse(Native.state()).wait) block(); } } }
      else if ('forgot' in b.dataset) confirmSheet('PIN هاتیە ژ بیرکرن؟', 'دێ توکن ۆ گوهرینێن پاشەکەفتنەکری ژ ڤی مۆبایلی بهێنە ژێبرن. لیستا کەنالان ۆ فیلمان چ لێ ناهێت. پاشی دێ PINەکا نوی ۆ توکنەکێ نوی دانی.', 'ژێبە ۆ ژ نوی دەست پێ بکە', () => { Native.wipe(); closeSheet(); start(); });
      else if ('cancel' in b.dataset) opt.cancel();
    };
    draw(); if (opt.forgot) block();
  }
  function newPin(done, cancel) {
    const ask = m => { pinPad('PINەکا نوی', m || 'ژ 4 هەتا 6 ژماران هەلبژێرە', p => { setTimeout(() => pinPad('PINێ دووبارە بکە', 'هەمان ژماران بنڤیسە', p2 => { if (p2 !== p) { ask('هەردو نە وەک ئێک بوون. ژ نوی بنڤیسە'); return; } if (!Native.setPin(p)) return 'نەهاتە دانان'; done(); }, { cancel }), 0); }, { cancel }); };
    ask();
  }

  // ---------- دەستپێک ----------
  function start() {
    env = JSON.parse(Native.state()); closeSheet();
    if (!env.hasPin) return newPin(start);
    if (!env.unlocked) return pinPad('Bilind Admin', 'PINێ بنڤیسە', p => { if (!Native.unlock(p)) return 'PIN خەلەتە'; start(); }, { forgot: true });
    if (!env.hasToken) return tokenPage();
    boot();
  }
  async function boot() {
    try { const d = JSON.parse(Native.loadDraft() || '{}'); ops = d.ops || []; images = d.images || {}; } catch (e) { ops = []; images = {}; }
    if (base) { recompute(); render(); resumeImport(); return; }
    await refresh(); if (base) resumeImport();
  }
  async function refresh() {
    app.innerHTML = '<div class="load"><div class="spin"></div><p>لیست دهێنە خواندن…</p></div>';
    try { base = await git.load(); recompute(); render(); if (skipped.length) toast(`${skipped.length} گوهرین چدی جهێ وان نینە`); }
    catch (e) {
      app.innerHTML = `<div class="load"><p style="white-space:pre-line">${esc(say(e))}</p><button class="btn p" data-r style="flex:none">دووبارە تاقی بکە</button><button class="btn" data-t style="flex:none">توکنەکێ نوی دانە</button></div>`;
      $('[data-r]', app).onclick = refresh; $('[data-t]', app).onclick = () => tokenPage(true);
    }
  }

  // ---------- توکن ----------
  function tokenPage(again) {
    const u = '/settings/personal-access-tokens/new?name=' + encodeURIComponent('Bilind Admin') + '&description=' + encodeURIComponent('Bilind Admin app on my phone') + '&target_name=' + env.repo.split('/')[0] + '&expires_in=365&contents=write';
    app.innerHTML = `<div class="top"><h1>گرێدانا GitHub</h1>${again ? '<button class="ib" data-back>زڤڕین</button>' : ''}</div><div class="page">
      <p class="mut" style="margin-bottom:12px">توکن کلیلەکە: ڕێ ددەتە ڤی ئەپی گوهرینان د Bilind-Tv دا پاشەکەفت بکەت. تنێ سالێ جارەکێ پێدڤیە.</p>
      <div class="card"><ol>
        <li>دوگمەیا خوارێ بکوتە. فۆرم ل GitHub تژیکری ڤەدبیت.</li>
        <li>ل <b class="ltr">Repository access</b> هەلبژێرە <b class="ltr">Only select repositories</b>، پاشی <b class="ltr">Bilind-Tv</b>.</li>
        <li>سەحکێ کو <b class="ltr">Contents</b> ل سەر <b class="ltr">Read and write</b> بیت.</li>
        <li><b class="ltr">Generate token</b> بکوتە ۆ توکنی کۆپی بکە.</li>
        <li>بزڤڕە ڤێرێ ۆ «پێڤەکرن» بکوتە.</li></ol>
        <button class="btn p" data-open style="width:100%;margin-top:6px">ڤەکرنا GitHub</button></div>
      <label class="f"><span>توکن</span><input id="tk" type="password" class="ltr" autocomplete="off" placeholder="github_pat_…"></label>
      <div style="display:flex;gap:10px"><button class="btn" data-paste>پێڤەکرن</button><button class="btn p" data-ok>پشکنین ۆ پاراستن</button></div>
      <p class="msg" role="alert" style="white-space:pre-line;margin-top:12px"></p>
      <div class="warn">توکنی نەدە چ کەسان ۆ د چ چاتان دا نەنڤیسە. ئەگەر مۆبایل بەرزە بوو، ل GitHub ژێبە: <span class="ltr">Settings › Developer settings › Fine-grained tokens</span></div></div>`;
    const inp = $('#tk'), msg = (t, c) => { const m = $('.msg', app); m.className = 'msg ' + c; m.textContent = t; };
    if (again) $('[data-back]', app).onclick = () => base ? render() : start();
    $('[data-open]', app).onclick = () => Native.openGithub(u);
    $('[data-paste]', app).onclick = () => { const t = Native.paste(); if (/^(github_pat_|ghs_)/.test(t)) { inp.value = t; msg('توکن هات. نوکە «پشکنین ۆ پاراستن» بکوتە', 'good'); } else msg('توکن د کۆپیێ دا نینە. دڤێت ب github_pat_ دەست پێ بکەت', 'bad'); };
    $('[data-ok]', app).onclick = async e => {
      const t = inp.value.trim(), b = e.currentTarget;
      if (/^ghp_/.test(t)) return msg('ئەڤە توکنێ جۆرێ کەڤنە (classic) ۆ دەستهەلاتا وی گەلەکە. ب دوگمەیا سەری توکنەکێ نوی چێکە', 'bad');
      if (!/^(github_pat_|ghs_)\S{20,}$/.test(t)) return msg('ئەڤە نە توکنەکێ درستە. دڤێت ب github_pat_ دەست پێ بکەت', 'bad');
      b.disabled = true; msg('دهێتە پشکنین…', 'mut');
      if (!Native.saveToken(t)) { b.disabled = false; return msg('نەهاتە پاراستن', 'bad'); }
      try { await git.check(); inp.value = ''; Native.clearClip(); toast('گرێدان چێبوو'); start(); }
      catch (x) { b.disabled = false; msg(say(x), 'bad'); }
    };
  }

  // ---------- لاپەڕێ سەرەکی ----------
  const I = { ch: '<path d="M4 7h16v11H4zM9 3l3 4 3-4"/>', fi: '<path d="M4 5h16v14H4zM8 5v14M16 5v14M4 10h4M4 14h4M16 10h4M16 14h4"/>', pr: '<path d="M4 10v4h3l8 4V6l-8 4zM18 9a4 4 0 0 1 0 6"/>', hi: '<path d="M4 12a8 8 0 1 0 3-6.2M4 4v4h4M12 8v4l3 2"/>', se: '<path d="M5 7h14M5 12h14M5 17h14"/><circle cx="9" cy="7" r="2"/><circle cx="15" cy="12" r="2"/><circle cx="8" cy="17" r="2"/>' };
  const T = { ch: 'کەنال', fi: 'فیلم', pr: 'ڕیکلام', hi: 'زڤڕین', se: 'ڕێکخستن' };
  const nav = () => `${ops.length ? `<div class="pend"><b>${ops.length} گوهرینێن پاشەکەفتنەکری</b><button data-save>پاشەکەفتکرن</button></div>` : ''}<nav>${Object.keys(T).map(k => `<button data-tab="${k}" class="${k === tab ? 'on' : ''}"><svg viewBox="0 0 24 24" aria-hidden="true">${I[k]}</svg>${T[k]}</button>`).join('')}</nav>`;
  const title = c => c.name || c.title || '';
  const catName = (k, id) => (Core.catsOf(view, k).find(c => c.id === id) || {}).name || id;

  function items() {
    const l = Core.listOf(view, tab), full = tab === 'ch' ? Core.display(l, Core.pinnedOf(view)) : l, n = q.trim().toLowerCase();
    return full.map((c, i) => [c, i + 1]).filter(([c]) => (chip === 'all' || (chip === 'hid' ? c.hidden : chip === 'ku' ? Core.isKurdish(c) : c.category === chip)) && (!n || [c.name, c.title, c.original, c.url].some(x => (x || '').toLowerCase().includes(n))));
  }
  function rowHtml([c, n], k) {
    const pic = k === 'ch' ? c.logo : k === 'fi' ? c.poster : c.image, sub = k === 'ch' ? catName('ch', c.category) : k === 'fi' ? `${c.year ? c.year + ' · ' : ''}${c.minutes || '؟'} خولەک · ${catName('fi', c.category)}` : '';
    const im = pic ? `<img class="lg ${k === 'fi' ? 'w' : ''}" loading="lazy" alt="" src="${esc(src(pic))}">` : `<div class="lg none">${esc((c.name || '?')[0])}</div>`;
    return `<${sort ? 'div' : 'button'} class="row ${changed(c.id) ? 'new' : ''} ${c.hidden ? 'hid' : ''} ${picked === c.id ? 'pick' : ''}" data-id="${esc(c.id)}"><div class="no">${n}</div>${im}<div class="tx"><b>${esc(title(c))}</b><span>${c.hidden ? '🙈 ڤەشارتی · ' : ''}${esc(sub)}</span></div>${sort ? `<div class="mv"><button data-up aria-label="بۆ سەری">▲</button><button data-dn aria-label="بۆ خوارێ">▼</button><button data-to aria-label="بۆ ژمارە">#</button></div>` : ''}</${sort ? 'div' : 'button'}>`;
  }
  function listInto() {
    const l = items(), box = $('.page', app);
    box.innerHTML = l.length ? l.slice(0, shownN).map(x => rowHtml(x, tab)).join('') : `<p class="mut" style="padding:40px 0;text-align:center">چ نەهاتە دیتن.</p>`;
    box.onscroll = () => { if (shownN < l.length && box.scrollTop + box.clientHeight > box.scrollHeight - 800) { const from = shownN; shownN += 60; box.insertAdjacentHTML('beforeend', l.slice(from, shownN).map(x => rowHtml(x, tab)).join('')); } };
  }
  function render(keep) {
    if (!view) return;
    const top = keep ? ($('.page', app) || {}).scrollTop : 0;
    if (tab === 'ch' || tab === 'fi') {
      const l = Core.listOf(view, tab), cats = Core.catsOf(view, tab);
      const chips = [['all', 'هەمی', l.length], ...(tab === 'ch' ? [['ku', 'کوردی', l.filter(Core.isKurdish).length]] : []), ...cats.map(c => [c.id, c.name, l.filter(x => x.category === c.id).length]), ['hid', '🙈 ڤەشارتی', l.filter(x => x.hidden).length]].filter(c => c[2] || c[0] === chip);
      app.innerHTML = `<div class="top"><h1>${T[tab]}</h1>${tab === 'fi' && !sort ? '<button class="ib" data-list>لیستە</button>' : ''}<button class="ib ${sort ? 'on' : ''}" data-sort>${sort ? 'تمام' : 'ڕێزکرن'}</button>${sort ? '' : `<button class="ib add" data-add>+ زێدەکرن</button>`}</div>
        <div class="find"><input id="q" type="search" placeholder="ل ناڤی بگەڕە" value="${esc(q)}" aria-label="لێگەڕیان"></div><div class="chips">${chips.map(c => `<button class="chip ${c[0] === chip ? 'on' : ''}" data-chip="${esc(c[0])}">${esc(c[1])}<i>${c[2]}</i></button>`).join('')}</div><div class="page ${sort ? 'sorting' : ''}"></div>${nav()}`;
      listInto();
      $('#q').oninput = e => { q = e.target.value; shownN = 60; listInto(); };
      const on = $('.chip.on', app); if (on) on.scrollIntoView({ inline: 'center', block: 'nearest' });
    } else if (tab === 'pr') {
      const today = new Date().toISOString().slice(0, 10);
      app.innerHTML = `<div class="top"><h1>ڕیکلام</h1><button class="ib add" data-add>+ زێدەکرن</button></div><div class="page">${(view.channels.promos || []).map(p => `<div class="card" data-id="${esc(p.id)}"><img class="promo" alt="" src="${esc(src(p.image))}"><div style="display:flex;gap:8px;align-items:center;margin-top:10px"><div style="flex:1"><b>${esc(p.title || 'بێ ناڤ')}</b><p class="mut">${p.from && p.from > today ? 'ژ ' + esc(p.from.split('-').reverse().join('/')) + ' دەست پێ دکەت · ' : ''}${!p.until ? 'هەردەم' : p.until < today ? '<span class="bad">ب دوماهی هات</span>' : 'هەتا ' + esc(p.until.split('-').reverse().join('/'))} · ${p.seconds || (view.channels.config || {}).promoSeconds || 8} چرکە</p></div><button class="ib" data-up aria-label="بۆ سەری">▲</button><button class="ib" data-edit>دەستکاری</button></div></div>`).join('') || '<p class="mut" style="padding:40px 0;text-align:center">چ ڕیکلام نینن. جهێ ڕیکلامێ د ئەپی دا ناهێتە نیشادان.</p>'}</div>${nav()}`;
    } else if (tab === 'hi') historyPage();
    else settings();
    if (keep && $('.page', app)) $('.page', app).scrollTop = top;
  }

  app.addEventListener('click', e => {
    const b = e.target.closest('button,[data-id]'); if (!b || !view || $('.pad', app)) return;
    const d = b.dataset, row = b.closest('[data-id]'), id = row && row.dataset.id;
    if (d.tab) { tab = d.tab; chip = 'all'; q = ''; sort = false; picked = null; shownN = 60; return render(); }
    if ('save' in d) return saveSheet();
    if (d.chip) { chip = d.chip; shownN = 60; return render(); }
    if ('sort' in d) { sort = !sort; picked = null; return render(); }
    if ('list' in d) return importStart();
    if ('add' in d) return tab === 'pr' ? promoForm() : form(tab);
    if ('up' in d || 'dn' in d) return step(id, 'up' in d ? -1 : 1);
    if ('to' in d) return moveSheet(id);
    if (id && tab === 'pr') { if ('edit' in d) promoForm(id); return; }
    if (id && !sort && (tab === 'ch' || tab === 'fi')) return form(tab, id);
  });
  // وێنەیێن نەڤەبووی
  document.addEventListener('error', e => { if (e.target.tagName === 'IMG') e.target.style.visibility = 'hidden'; }, true);

  // ---------- ڕێزکرن ----------
  function step(id, dir) {
    const l = tab === 'pr' ? view.channels.promos.map((c, i) => [c, i]) : items(), i = l.findIndex(([c]) => c.id === id), t = l[i + dir];
    if (!t) return;
    move(id, t[0].id, dir > 0);
  }
  function move(id, ref, after) {
    const l = Core.listOf(view, tab), a = l.find(c => c.id === id), b = l.find(c => c.id === ref);
    if (tab === 'ch') {
      if (Core.pinnedOf(view).includes(id) || Core.pinnedOf(view).includes(ref)) return toast('ئەڤ کەنالە ژ یێن پێشیێ یە. ل «ڕێکخستن ← کەنالێن پێشیێ» بگوهۆڕە');
      if (Core.isKurdish(a) !== Core.isKurdish(b)) return toast('د ئەپی دا کەنالێن کوردی هەردەم بەری یێن بیانی نە');
    }
    picked = id;
    ops = Core.addOp(ops, { k: 'move', in: tab, id, ref, after, label: 'جهێ «' + title(a) + '»' });
    recompute(); persist(); render(true);
  }
  function moveSheet(id) {
    const full = tab === 'ch' ? Core.display(Core.listOf(view, 'ch'), Core.pinnedOf(view)) : Core.listOf(view, tab), cur = full.findIndex(c => c.id === id);
    open(`گوهاستن: ${esc(title(full[cur]))}`, `<label class="f"><span>ژمارا نوی (نوکە ${cur + 1} ژ ${full.length})</span><input id="no" type="number" inputmode="numeric" min="1" max="${full.length}"></label>`, [['بگوهێزە', 'p', () => {
      const n = Math.round(+$('#no').value); if (!(n >= 1 && n <= full.length)) return toast('ژمارەکێ د ناڤبەرا 1 ۆ ' + full.length + ' دا بنڤیسە');
      closeSheet(); if (n - 1 !== cur) move(id, full[n - 1].id, n - 1 > cur);
    }]]); setTimeout(() => $('#no').focus(), 60);
  }

  // ---------- پەڕ (sheet) ----------
  let onBack = null;
  function open(t, html, btns = [], back) {
    sheet.innerHTML = `<div class="top"><h1 style="overflow:hidden;text-overflow:ellipsis;white-space:nowrap">${t}</h1><button class="ib" data-close>داخستن</button></div><div class="page" style="padding-top:6px">${html}</div>${btns.length ? `<div class="foot">${btns.map((b, i) => `<button class="btn ${b[1]}" data-b="${i}">${b[0]}</button>`).join('')}</div>` : ''}`;
    sheet.hidden = false; onBack = back || closeSheet;
    $('[data-close]', sheet).onclick = () => onBack();
    $$('[data-b]', sheet).forEach(b => b.onclick = () => btns[+b.dataset.b][2](b));
  }
  function closeSheet() { sheet.hidden = true; sheet.innerHTML = ''; onBack = null; onTestCb = null; }
  function confirmSheet(t, text, yes, fn, back) { open(t, `<p style="white-space:pre-line">${esc(text)}</p>`, [[yes, 'dd', fn]], back); }

  // ---------- وێنە ----------
  const SIZE = { brand: [512, 512, false], logo: [256, 160, false], poster: [480, 270, true], image: [1280, 400, true] };
  function pickImage(kind) {
    return new Promise((ok, no) => {
      const i = document.createElement('input'); i.type = 'file'; i.accept = 'image/*';
      i.onchange = async () => {
        try {
          const f = i.files[0]; if (!f) return;
          const im = new Image(); im.src = URL.createObjectURL(f); await im.decode();
          const [W, H, cover] = SIZE[kind], c = document.createElement('canvas');
          const s = cover ? Math.max(W / im.naturalWidth, H / im.naturalHeight) : Math.min(1, W / im.naturalWidth, H / im.naturalHeight);
          const w = im.naturalWidth * s, h = im.naturalHeight * s;
          c.width = cover ? W : Math.max(1, Math.round(w)); c.height = cover ? H : Math.max(1, Math.round(h));
          const g = c.getContext('2d'); g.imageSmoothingQuality = 'high';
          if (cover) { g.fillStyle = '#0b1026'; g.fillRect(0, 0, W, H); }
          g.drawImage(im, (c.width - w) / 2, (c.height - h) / 2, w, h); URL.revokeObjectURL(im.src);
          ok({ ext: cover ? 'jpg' : 'png', b64: c.toDataURL(cover ? 'image/jpeg' : 'image/png', .88).split(',')[1] });
        } catch (e) { no(e); }
      };
      i.click();
    });
  }
  function imageField(kind, cls, cur, label, allowUrl) {
    return `<div class="f"><span>${label}</span><div class="imgp ${cls}"><img id="im" alt="" src="${esc(src(cur))}" ${cur ? '' : 'hidden'}><div class="ph" id="ph" ${cur ? 'hidden' : ''}></div><button class="btn" type="button" id="pk">ژ مۆبایلێ هەلبژێرە</button></div>${allowUrl ? `<input id="il" class="ltr" style="margin-top:10px" inputmode="url" placeholder="یان لینکێ وێنەی: https://…" value="${esc(/^https?:/.test(cur || '') ? cur : '')}">` : ''}</div>`;
  }
  /* ناڤەکێ نوی بۆ هەر وێنەیەکی: ئەپێ Bilind TV وێنەیێن ب هەمان ناڤ ژ ناڤ خۆ دا دخوینیت */
  function wireImage(kind, dir, cur) {
    const st = { path: cur || '' };
    const show = () => { const im = $('#im'); im.style.visibility = ''; im.hidden = !st.path; $('#ph').hidden = !!st.path; if (st.path) im.src = src(st.path); };
    $('#pk').onclick = () => pickImage(kind).then(r => { st.path = `${dir}/a-${Date.now().toString(36)}.${r.ext}`; images[st.path] = r.b64; if ($('#il')) $('#il').value = ''; show(); }).catch(() => toast('ئەڤ وێنە نەڤەبوو. ئێکێ دی تاقی بکە'));
    if ($('#il')) $('#il').onchange = e => { const v = e.target.value.trim(); if (!v) { st.path = /^https?:/.test(cur || '') ? '' : cur || ''; } else if (/^https:\/\/\S+$/.test(v)) st.path = v; else return toast('لینکێ وێنەی دڤێت ب https:// دەست پێ بکەت'); show(); };
    return st;
  }

  // ---------- فۆرما کەنالی / فیلمی ----------
  let onTestCb = null;
  function form(k, id) {
    const list = Core.listOf(view, k), old = id ? list.find(c => c.id === id) : null, c = old || {}, film = k === 'fi', cats = Core.catsOf(view, k);
    let ku = true;
    const html = `<label class="f"><span>ناڤ</span><input id="n" value="${esc(c.name)}" placeholder="${film ? 'ناڤێ فیلمی ب کوردی' : 'بۆ نموونە: Duhok TV'}"></label>
      ${film ? `<label class="f"><span>ناڤێ ئەسلی (ب ئینگلیزی)</span><input id="o" dir="auto" value="${esc(c.original)}"></label>` : ''}
      <label class="f"><span>لینک ${film ? '(mp4 یان m3u8، ب https)' : '(m3u8)'}</span><input id="u" class="ltr" inputmode="url" autocomplete="off" autocapitalize="off" value="${esc(c.url)}" placeholder="https://…${film ? '.mp4' : '.m3u8'}"></label>
      <div class="res" id="rs" hidden></div><button class="btn" id="ts" style="width:100%;margin-bottom:16px">▶ تاقیکرنا لینکی</button>
      <label class="f"><span>پۆل</span><select id="c">${cats.map(x => `<option value="${esc(x.id)}" ${x.id === (c.category || (chip !== 'all' && chip !== 'ku' ? chip : '')) ? 'selected' : ''}>${esc(x.name)}</option>`).join('')}</select></label>
      ${film ? `<div style="display:flex;gap:12px"><label class="f" style="flex:1"><span>سال</span><input id="y" type="number" inputmode="numeric" placeholder="${new Date().getFullYear()}" value="${esc(c.year)}"></label><label class="f" style="flex:1"><span>درێژی (خولەک)</span><input id="m" type="number" inputmode="numeric" value="${esc(c.minutes)}"></label></div>
        <label class="f"><span>خودانێ فیلمی ۆ مۆلەت</span><input id="cr" dir="auto" value="${esc(c.credit)}" placeholder="بۆ نموونە: Blender Foundation · CC BY"></label>` : ''}
      ${!film && !old ? `<div class="f"><span>ل کیرێ بیت؟</span><div class="seg"><button type="button" data-ku="1" class="on">کوردی (ل پێشیێ)</button><button type="button" data-ku="0">بیانی</button></div></div>` : ''}
      ${imageField(film ? 'poster' : 'logo', film ? 'w' : '', film ? c.poster : c.logo, film ? 'وێنە (16:9)' : 'لۆگۆ', true)}
      ${film ? '' : `<details ${c.referer || c.userAgent ? 'open' : ''}><summary class="mut" style="min-height:44px">پتر (پترا جاران پێدڤی نینە)</summary><label class="f"><span>Referer</span><input id="rf" class="ltr" value="${esc(c.referer)}"></label><label class="f"><span>User-Agent</span><input id="ua" class="ltr" value="${esc(c.userAgent)}"></label></details>`}
      ${old ? `<button class="btn" id="hd" style="width:100%;margin-top:8px">${c.hidden ? '👁 دیسا دیار بکە' : '🙈 بڤەشێرە (بێی ژێبرن)'}</button><button class="btn d" id="dl" style="width:100%;margin-top:10px">ژێبرنا ${film ? 'فیلمی' : 'کەنالی'}</button>` : ''}`;
    const val = i => ($('#' + i) ? $('#' + i).value.trim() : '');
    open(old ? esc(c.name) : film ? 'فیلمەکێ نوی' : 'کەنالەکێ نوی', html, [[old ? 'گوهرینێ زێدە بکە' : 'زێدە بکە', 'p', () => {
      const url = val('u'), name = val('n');
      if (!name) return toast('ناڤی بنڤیسە');
      if (film ? !/^https:\/\/\S+$/.test(url) : !/^https?:\/\/\S+$/.test(url)) return toast(film ? 'لینکێ فیلمی دڤێت ب https:// دەست پێ بکەت' : 'لینک دڤێت ب http دەست پێ بکەت');
      const dup = list.find(x => x.url === url && x.id !== id);
      const go = () => {
        const f = film ? { name, original: val('o') || name, category: val('c'), year: parseInt(val('y')) || new Date().getFullYear(), minutes: parseInt(val('m')) || 0, poster: img.path, url, credit: val('cr') }
          : { name, category: val('c'), logo: img.path, url, referer: val('rf') || null, userAgent: val('ua') || null };
        if (old) {
          const patch = Object.fromEntries(Object.entries(f).filter(([a, v]) => (v ?? '') !== (old[a] ?? '')));
          closeSheet(); if (!Object.keys(patch).length) return toast('چ نەهاتە گوهۆڕین');
          push({ k: 'set', in: k, id, patch, label: 'دەستکاریا «' + name + '»' });
        } else {
          const item = { id: Core.newId(k, film ? f.original : name, ku, list), ...Object.fromEntries(Object.entries(f).filter(([, v]) => v !== null)) };
          if (film) item.silent = false;
          closeSheet(); push({ k: 'add', in: k, item, label: (film ? 'فیلمێ نوی «' : 'کەنالێ نوی «') + name + '»' });
        }
      };
      if (film && !img.path) return toast('وێنەیەکی بۆ فیلمی هەلبژێرە');
      if (dup && !go.ok) { go.ok = 1; return toast(`ئەڤ لینکە یێ هەی: «${dup.name}»`), $('[data-b]', sheet).textContent = 'هەر زێدە بکە', $('[data-b]', sheet).onclick = go, 0; }
      go();
    }]]);
    const img = wireImage(film ? 'poster' : 'logo', film ? 'films' : 'logos', film ? c.poster : c.logo);
    $$('[data-ku]', sheet).forEach(b => b.onclick = () => { ku = b.dataset.ku === '1'; $$('[data-ku]', sheet).forEach(x => x.classList.toggle('on', x === b)); });
    $('#ts').onclick = () => {
      const url = val('u'); if (!/^https?:\/\/\S+$/.test(url)) return toast('بەری هینگێ لینکی بنڤیسە');
      onTestCb = r => { const e = $('#rs'); if (!e || r.url !== url) return; e.hidden = false; e.className = 'res ' + (r.ok ? 'good' : 'bad'); e.textContent = r.ok ? '✅ لینک کار دکەت' : r.err ? '❌ ' + r.err : 'تاقیکرن ب دوماهی نەهات'; if (r.ok && film && r.minutes && !val('m')) $('#m').value = r.minutes; };
      Native.test(url, val('n'), film, val('rf'), val('ua'));
    };
    $('#u').oninput = () => $('#rs').hidden = true;
    if (old) $('#hd').onclick = () => { closeSheet(); push({ k: 'set', in: k, id, patch: { hidden: c.hidden ? null : true }, label: (c.hidden ? 'دیارکرنا «' : 'ڤەشارتنا «') + c.name + '»' }); };
    if (old) $('#dl').onclick = () => confirmSheet(film ? 'ژێبرنا فیلمی' : 'ژێبرنا کەنالی', `«${c.name}»\n\nدەمێ پاشەکەفت بکەی، ژ ئەپێ هەمی کەسان دچیت. پاشی ژ «زڤڕین» دشێی بزڤڕینی.`, 'بەلێ، ژێبە', () => { closeSheet(); push({ k: 'del', in: k, id, label: 'ژێبرنا «' + c.name + '»' }, 'هاتە زێدەکرن بۆ گوهرینان'); }, () => form(k, id));
  }

  function promoForm(id) {
    const old = id ? view.channels.promos.find(p => p.id === id) : null, p = old || {};
    open(old ? 'دەستکاریا ڕیکلامێ' : 'ڕیکلامەکا نوی', `${imageField('image', 'x', p.image, 'وێنە (1280×400 باشترە)', false)}<p class="mut" style="margin:-8px 0 16px">ئەگەر پیڤان جودا بیت، ڕەخێن وێنەی دهێنە بڕین. نڤیسینێ د ناڤەڕاستێ دا بهێلە.</p>
      <label class="f"><span>ناڤێ ڕیکلامدەری</span><input id="n" value="${esc(p.title)}"></label><div style="display:flex;gap:12px"><label class="f" style="flex:1"><span>ژ ڕۆژا (ڤالا = نوکە)</span><input id="fr" type="date" value="${esc(p.from)}"></label><label class="f" style="flex:1"><span>هەتا ڕۆژا (ڤالا = هەردەم)</span><input id="d" type="date" value="${esc(p.until)}"></label></div><label class="f"><span>چەند چرکەیان بمینیت؟ (ڤالا = 8)</span><input id="sc" type="number" inputmode="numeric" min="3" max="120" value="${esc(p.seconds)}"></label>
      ${old ? '<button class="btn d" id="dl" style="width:100%">ژێبرنا ڕیکلامێ</button>' : ''}`, [[old ? 'گوهرینێ زێدە بکە' : 'زێدە بکە', 'p', () => {
      const t = $('#n').value.trim(), f = { image: img.path, title: t, until: $('#d').value, from: $('#fr').value || null, seconds: $('#sc').value ? Math.min(120, Math.max(3, parseInt($('#sc').value) || 8)) : null };
      if (f.from && f.until && f.from > f.until) return toast('ڕۆژا دەستپێکێ دڤێت بەری یا دوماهیێ بیت');
      if (!f.image) return toast('وێنەیەکی هەلبژێرە');
      if (old) { const patch = Object.fromEntries(Object.entries(f).filter(([a, v]) => (v ?? '') !== (old[a] ?? ''))); closeSheet(); if (Object.keys(patch).length) push({ k: 'set', in: 'pr', id, patch, label: 'دەستکاریا ڕیکلاما «' + t + '»' }); return; }
      closeSheet(); push({ k: 'add', in: 'pr', item: { id: Core.newId('pr', t, 0, view.channels.promos || []), ...Object.fromEntries(Object.entries(f).filter(([, v]) => v !== null)) }, label: 'ڕیکلاما نوی «' + t + '»' });
    }]]);
    const img = wireImage('image', 'promos', p.image);
    if (old) $('#dl').onclick = () => confirmSheet('ڤێ ڕیکلامێ ژێببەم؟', 'دەمێ پاشەکەفت بکەی، ژ ئەپێ هەمی کەسان دچیت.', 'بەلێ، ژێبە', () => { closeSheet(); push({ k: 'del', in: 'pr', id, label: 'ژێبرنا ڕیکلاما «' + (p.title || '') + '»' }); }, () => promoForm(id));
  }

  // ---------- پاشەکەفتکرن ----------
  function saveSheet() {
    if (!ops.length) return closeSheet();
    const n0 = base.state.channels.channels.length, n1 = view.channels.channels.length;
    open('گوهرین', `${n1 < n0 - 20 ? `<div class="warn">ئاگەهدار بە: ${n0 - n1} کەنال دێ ژ ئەپی بچن.</div>` : ''}${ops.map((o, i) => `<div class="ch"><div>${esc(o.label)}</div><button data-rm="${i}" aria-label="ڤێ گوهرینێ نەکە">✕</button></div>`).join('')}<p class="mut" style="margin-top:14px">پشتی پاشەکەفتکرنێ، ل دەف بینەران دەمێ ئەپی بگرن ۆ ڤەکەن دیار دبیت (هەتا 5 خولەکان).</p>`, [['هەمیێ نەکە', '', () => confirmSheet('هەمی گوهرینان نەکەم؟', `${ops.length} گوهرینێن پاشەکەفتنەکری دێ چن.`, 'بەلێ', () => { ops = []; images = {}; recompute(); persist(); closeSheet(); render(); }, saveSheet)], ['پاشەکەفت بکە', 'p', doSave]]);
    $$('[data-rm]', sheet).forEach(b => b.onclick = () => { ops.splice(+b.dataset.rm, 1); recompute(); gcImages(); persist(); render(true); ops.length ? saveSheet() : closeSheet(); });
  }
  let busy = false;
  async function doSave() {
    if (busy) return; busy = true;
    const n = ops.length, msg = 'Admin: ' + (n === 1 ? ops[0].label : `${n} گوهرین – ${ops.slice(0, 3).map(o => o.label).join('، ')}${n > 3 ? '…' : ''}`);
    wait('دهێتە پاشەکەفتکرن…'); Native.keepOn(true);
    try {
      const r = await git.save(ops, images, msg.slice(0, 200), (i, t) => { const e = $('.load p', sheet); if (e && t > 1) e.textContent = `وێنە ${i} ژ ${t}…`; });
      // وێنە هێشتا د کاشێ دا بهێلە: GitHub چەند خولەکان پێ دچیت
      base = { sha: r.sha, state: r.state }; Object.assign(fresh, images); ops = []; images = {}; recompute(); persist();
      render();
      open('هاتە پاشەکەفتکرن ✅', `<p>${n} گوهرین هاتنە پاشەکەفتکرن. پشتی هەتا 5 خولەکان ئەپێ Bilind TV بگرە ۆ ڤەکە دا ببینی.</p>${r.skipped.length ? `<div class="warn" style="margin-top:14px">${r.skipped.length} گوهرین نەهاتنە کرن، چونکی ئەو تشت چدی د لیستێ دا نینە:\n${r.skipped.map(o => esc(o.label)).join('، ')}</div>` : ''}<p class="mut" style="margin-top:12px">ئەگەر خەلەتیەک تێدا بوو، ژ «زڤڕین» دشێی لیستا بەری بزڤڕینی.</p>`, [['باشە', 'p', closeSheet]]);
    } catch (e) { open('نەهاتە پاشەکەفتکرن', `<p style="white-space:pre-line">${esc(say(e))}</p><p class="mut" style="margin-top:12px">گوهرینێن تە پاراستینە. چ نەچوویە.</p>`, [['دووبارە تاقی بکە', 'p', doSave]]); }
    busy = false; Native.keepOn(false);
  }
  const wait = t => { open('', `<div class="load" style="height:60vh"><div class="spin"></div><p>${t}</p></div>`, [], () => {}); $('[data-close]', sheet).hidden = true; };

  // ---------- زڤڕین ----------
  const when = d => { const t = new Date(d), p = n => String(n).padStart(2, '0'); return `${p(t.getDate())}/${p(t.getMonth() + 1)}/${t.getFullYear()}  ${p(t.getHours())}:${p(t.getMinutes())}`; };
  async function historyPage() {
    app.innerHTML = `<div class="top"><h1>زڤڕین بۆ لیستا بەری</h1></div><div class="page"><p class="mut" style="margin-bottom:8px">هەر پاشەکەفتکرنەک ل ڤێرە دمینیت. ئێکێ هەلبژێرە دا لیست وەک وی دەمی لێ بهێت.</p><div id="hs"><div class="load"><div class="spin"></div></div></div></div>${nav()}`;
    try {
      const h = await git.history(); if (tab !== 'hi' || !$('#hs')) return;
      $('#hs').innerHTML = h.map((c, i) => `<button class="row" data-h="${i}"><div class="tx"><b style="white-space:normal">${esc(c.msg.replace(/^Admin: /, ''))}</b><span>${when(c.date)}${c.admin ? '' : ' · نە ژ ڤی ئەپی'}${i ? '' : ' · <span class="good" style="display:inline">نوکە</span>'}</span></div></button>`).join('');
      $$('[data-h]', app).forEach(b => b.onclick = () => +b.dataset.h ? restoreSheet(h[+b.dataset.h]) : toast('ئەڤە لیستا نوکە یە'));
    } catch (e) { if ($('#hs')) $('#hs').innerHTML = `<p class="bad" style="white-space:pre-line">${esc(say(e))}</p>`; }
  }
  async function restoreSheet(c) {
    if (ops.length) return toast('بەری هینگێ گوهرینێن خۆ پاشەکەفت بکە یان نەکە');
    wait('دهێتە خواندن…');
    try {
      const [o, now] = await Promise.all([git.load(c.sha), git.load()]), n = s => [s.channels.channels.length, s.films ? s.films.films.length : now.state.films.films.length, (s.channels.promos || []).length], a = n(now.state), b = n(o.state);
      open('زڤڕین', `<p>دێ لیست وەک ڤی دەمی لێ هێت:</p><h2 style="margin:6px 0 14px">${when(c.date)}</h2><div class="card">${['کەنال', 'فیلم', 'ڕیکلام'].map((t, i) => `<div class="ch" style="${i == 2 ? 'border:0' : ''}"><div>${t}</div><b>${a[i] === b[i] ? b[i] : `${a[i]} ← ${b[i]}`}</b></div>`).join('')}</div><p class="mut">هەر گوهرینەکا پشتی ڤی دەمی هاتیە کرن دچیت، بەلێ ئەو ژی د ڤێ لیستێ دا دمینیت ۆ دشێی بزڤڕیێ.</p>`, [['بزڤڕینە', 'p', async () => {
        wait('دهێتە زڤڕاندن…');
        try { const r = await git.restore(c.sha, 'Admin: زڤڕین بۆ ' + when(c.date)); base = { sha: r.sha, state: r.state }; recompute(); closeSheet(); toast(r.nothing ? 'لیست بەری نوکە ژی وەک ئێکە' : 'لیست هاتە زڤڕاندن'); render(); }
        catch (e) { open('نەهاتە زڤڕاندن', `<p style="white-space:pre-line">${esc(say(e))}</p>`); }
      }]]);
    } catch (e) { open('نەهاتە خواندن', `<p style="white-space:pre-line">${esc(say(e))}</p>`); }
  }

  // ---------- لیستەکا فیلمان ----------
  const MAX = 100; let imp = null;      // [{name,url,year,group,category,logo,ok,err,minutes,poster,on}]
  const lineOf = u => u.replace(/^http:/i, 'https:');

  function importStart() {
    open('زێدەکرنا لیستەکا فیلمان', `<div class="card"><ol>
        <li>فایلەکێ <b class="ltr">M3U</b> هەلبژێرە، یان لینکان کۆپی بکە ۆ ل ڤێرە پێڤە بکە.</li>
        <li>بۆ هەر کۆمەکێ پۆلەکێ هەلبژێرە: کوردی، عەرەبی، ئینگلیزی…</li>
        <li>ئەپ هەر لینکەکی تاقی دکەت ۆ وێنەیەکی ژ فیلمی دگریت.</li></ol>
        <button class="btn p" id="lf" style="width:100%;margin-top:4px">هەلبژارتنا فایلی</button><button class="btn" id="lp" style="width:100%;margin-top:10px">پێڤەکرنا لینکێن کۆپیکری</button></div>
      <p class="mut" style="margin-bottom:12px">ئەگەر فایل دیار نەبیت: ل سەری <b>☰</b> بکوتە، پاشی <b class="ltr">Downloads</b>.</p><p class="mut" style="margin-bottom:14px">هەر ڕێزەک ب ڤی شێوەی ژی دبیت:<br><span class="ltr" style="display:block">ناڤێ فیلمی | https://…/film.mp4</span></p>
      <div class="warn">تنێ فیلمێن تە مافێ نیشادانا وان هەی زێدە بکە.</div><p class="msg bad" role="alert" id="lm" style="white-space:pre-line"></p>`);
    const go = t => { const l = FilmList.parse(t); if (!l.length) { $('#lm').textContent = /^\s*https?:\/\/\S+\.m3u(\?\S*)?\s*$/i.test(t) ? 'ئەڤە لینکێ لیستەکێ یە. بەری هینگێ فایلی داگرە، پاشی ل ڤێرە هەلبژێرە.' : 'چ لینکێن فیلمان د ڤێ لیستێ دا نەهاتنە دیتن.'; return; } importMap(l); };
    $('#lp').onclick = () => go(Native.paste());
    $('#lf').onclick = () => { const i = document.createElement('input'); i.type = 'file'; i.onchange = async () => { const f = i.files[0]; if (!f) return; if (f.size > 5e6) return toast('ئەڤ فایلە گەلەک مەزنە'); go(FilmList.decode(await f.arrayBuffer())); }; i.click(); };
  }

  function importMap(all) {
    const have = new Set(view.films.films.map(f => lineOf(f.url))), acc = all.filter(x => x.account).length, dup = all.filter(x => !x.account && have.has(x.url)).length;
    const good = all.filter(x => !x.account && !have.has(x.url)), cats = Core.catsOf(view, 'fi'), groups = [...new Set(good.map(x => x.group))];
    const count = g => good.filter(x => x.group === g).length;
    const notes = [dup && `${dup} فیلم بەری نوکە د ئەپی دا نە.`, acc && `${acc} لینک یێن هەژمارەکا IPTV نە ۆ ناهێنە وەرگرتن: ناڤ ۆ پاسوۆردا هەژمارێ تێدا یە، ۆ لیستا ئەپی ل GitHub بۆ هەمیان ڤەکریە.`].filter(Boolean);
    const opt = g => { const same = cats.find(c => c.name === g); return `${g && !same ? `<option value="+" selected>+ نوی: ${esc(g)}</option>` : ''}${cats.map(c => `<option value="${esc(c.id)}" ${same === c ? 'selected' : ''}>${esc(c.name)}</option>`).join('')}<option value="?">+ پۆلەکا نوی…</option><option value="-">نەئینە</option>`; };
    open(`${good.length} فیلم هاتنە دیتن`, `${notes.length ? `<div class="warn">${notes.map(esc).join('<br>')}</div>` : ''}${good.length ? `<p class="mut" style="margin-bottom:6px">هەر کۆمەک بچیتە کیژ پۆلێ؟</p>${groups.map((g, i) => `<div class="gr"><div>${esc(g || 'بێ کۆم')} <span class="mut">${count(g)}</span></div><select data-g="${i}" aria-label="پۆل">${opt(g)}</select></div>`).join('')}<p class="mut" id="mx" style="margin-top:14px"></p>` : ''}`,
      good.length ? [['دەست ب تاقیکرنێ بکە', 'p', () => {
        const pick = groups.map((g, i) => { const s = $(`[data-g="${i}"]`), o = s.selectedOptions[0]; return o.dataset.new ? { add: o.dataset.new } : s.value === '+' ? { add: g } : s.value === '-' || s.value === '?' ? null : { id: s.value }; });
        const l = good.map(x => [x, pick[groups.indexOf(x.group)]]).filter(x => x[1]).slice(0, MAX);
        if (!l.length) return toast('پۆلەکێ هەلبژێرە');
        imp = null; closeSheet();
        Native.startBatch(JSON.stringify(l.map(([x, c]) => ({ name: x.name, url: x.url, year: x.year, logo: x.logo, category: c.id || '+' + c.add }))));
      }]] : [], importStart);
    if (good.length > MAX) $('#mx').textContent = `هەر جار ${MAX} فیلم دهێنە وەرگرتن. پشتی پاشەکەفتکرنێ، هەمان لیستێ دووبارە هەلبژێرە دا یێن دی بهێن.`;
    $$('[data-g]', sheet).forEach(s => s.onchange = () => {
      if (s.value !== '?') return;
      const i = document.createElement('input'); i.placeholder = 'ناڤێ پۆلا نوی'; s.hidden = true; s.after(i); i.focus();
      i.onblur = () => { const v = i.value.trim(); i.remove(); s.hidden = false; if (!v) { s.selectedIndex = 0; return; }
        const same = cats.find(c => c.name === v); if (same) { s.value = same.id; return; }
        const o = new Option('+ نوی: ' + v, 'n:' + v, true, true); o.dataset.new = v; s.prepend(o); s.value = o.value; };
      i.onkeydown = e => { if (e.key === 'Enter') i.blur(); };
    });
  }

  function resumeImport() {
    if (!imp) { try { imp = JSON.parse(Native.loadBatch() || 'null'); } catch (e) { imp = null; } }
    if (!imp || !imp.length) { imp = null; return; }
    imp.forEach(x => { if (x.on === undefined) x.on = !!x.ok; });
    importReview();
  }

  function importReview() {
    const cats = Core.catsOf(view, 'fi'), ok = imp.filter(x => x.ok), bad = imp.filter(x => x.ok === false), rest = imp.filter(x => x.ok === undefined);
    const news = [...new Set(imp.map(x => x.category).filter(c => c[0] === '+'))];
    const n = () => imp.filter(x => x.ok && x.on).length, label = () => `زێدە بکە (${n()})`;
    const row = x => { const i = imp.indexOf(x); return `<div class="imp ${x.on ? '' : 'off'}" data-i="${i}"><input type="checkbox" ${x.on ? 'checked' : ''} aria-label="زێدە بکە">${x.poster || x.logo ? `<img class="pic" alt="" loading="lazy" src="${x.poster ? 'data:image/jpeg;base64,' + x.poster : esc(x.logo)}">` : '<div class="pic"></div>'}<div class="b"><input value="${esc(x.name)}" aria-label="ناڤ" dir="auto"><select aria-label="پۆل">${[...cats.map(c => [c.id, c.name]), ...news.map(c => [c, '+ ' + c.slice(1)])].map(([v, t]) => `<option value="${esc(v)}" ${v === x.category ? 'selected' : ''}>${esc(t)}</option>`).join('')}</select><div style="display:flex;gap:10px;align-items:center"><input data-y type="number" inputmode="numeric" placeholder="سال" aria-label="سال" value="${x.year || ''}" style="width:92px;flex:none"><span class="mut">${x.minutes} خولەک${x.poster ? '' : ' · بێ وێنە'}</span></div></div></div>`; };
    const drop = () => confirmSheet('ڤێ لیستێ نەکەم؟', 'ئەنجامێن تاقیکرنێ دێ چن. فیلمێن د ئەپی دا چ لێ ناهێت.', 'بەلێ', () => { imp = null; Native.clearBatch(); closeSheet(); }, importReview);
    open(`${ok.length} فیلم کار دکەن`, `${rest.length ? `<div class="warn">${rest.length} فیلم هێشتا نەهاتینە تاقیکرن. <button class="ib" id="rt" style="margin-top:8px;width:100%">تاقیکرنێ بەردەوام بکە</button></div>` : ''}${ok.map(row).join('')}${bad.length ? `<h2 style="margin:22px 0 4px">${bad.length} کار ناکەن</h2>${bad.map(x => `<div class="ch"><div>${esc(x.name)}<br><span class="bad" style="font-size:14px">${esc(x.err)}</span></div></div>`).join('')}<button class="btn" id="rb" style="width:100%;margin-top:14px">ڤان جارەکا دی تاقی بکە</button>` : ''}<button class="btn d" id="dr" style="width:100%;margin-top:14px">ڤێ لیستێ نەکە</button>`,
      ok.length ? [[label(), 'p', importAdd]] : [], drop);
    const again = f => { imp.forEach(f); const s = JSON.stringify(imp); imp = null; closeSheet(); Native.startBatch(s); };
    if ($('#rt')) $('#rt').onclick = () => again(() => {});
    if ($('#rb')) $('#rb').onclick = () => again(x => { if (x.ok === false) { delete x.ok; delete x.on; } });
    $('#dr').onclick = drop;
    const upd = () => { const b = $('[data-b="0"]', sheet); if (b) { b.textContent = label(); b.disabled = !n(); } };
    $$('.imp', sheet).forEach(r => { const x = imp[+r.dataset.i], [c, t] = $$('input', r);
      c.onchange = () => { x.on = c.checked; r.classList.toggle('off', !x.on); upd(); }; t.oninput = () => x.name = t.value; $('[data-y]', r).oninput = e => x.year = parseInt(e.target.value) || 0; $('select', r).onchange = e => x.category = e.target.value; });
    upd();
  }

  function importAdd() {
    const l = imp.filter(x => x.ok && x.on); if (!l.length) return;
    if (l.some(x => !x.name.trim())) return toast('ناڤێ فیلمەکی ڤالایە');
    const ids = {}, s = Date.now().toString(36);
    l.forEach(x => { if (x.category[0] !== '+' || ids[x.category]) return; const name = x.category.slice(1), c = Core.catsOf(view, 'fi').find(c => c.name === name); ids[x.category] = c ? c.id : 'c' + s + Object.keys(ids).length; if (!c) ops = Core.addOp(ops, { k: 'cat+', in: 'fi', id: ids[x.category], name, label: 'پۆلا نوی «' + name + '»' }); });
    // فیلمێ نوی دچیتە پێشیێ، لەو بەروڤاژی: ڕێزا لیستێ وەک خۆ دمینیت
    [...l].reverse().forEach((x, i) => {
      const name = x.name.trim(); let poster = x.logo || '';
      if (x.poster) { poster = `films/a-${s}-${i}.jpg`; images[poster] = x.poster; }
      const item = { id: Core.newId('fi', name, true, [...view.films.films, ...ops.map(o => o.item).filter(Boolean)]), name, original: name, category: ids[x.category] || x.category, year: x.year || new Date().getFullYear(), minutes: x.minutes || 0, silent: false, poster, url: x.url, credit: '' };
      ops = Core.addOp(ops, { k: 'add', in: 'fi', item, label: 'فیلمێ نوی «' + name + '»' });
    });
    imp = null; recompute(); persist(); Native.clearBatch(); closeSheet(); tab = 'fi'; chip = 'all'; render(); toast(`${l.length} فیلم هاتنە زێدەکرن بۆ گوهرینان`);
  }

  // ---------- ڕێکخستن ----------
  const cfg = () => view.channels.config || {};
  const setCfg = (key, value, label) => { ops = Core.addOp(ops, { k: 'cfg', key, value, label }); recompute(); gcImages(); persist(); render(true); };
  const PAGES = () => [
    ['ئەپێ Bilind TV', [['🗂', 'پۆلێن کەنالان', 'ناڤ، ڕەنگ، ئایکۆن، ڕێز، ڤەشارتن', groupsPage], ['🍿', 'پۆلێن فیلمان', 'زێدەکرن ۆ گوهۆڕینا ناڤی', () => catsPage()], ['📌', 'کەنالێن پێشیێ', Core.pinnedOf(view).length + ' کەنال', pinnedPage],
      ['📣', 'پەیام بۆ بینەران', cfg().message ? cfg().message.text : 'چ پەیام نینن', messagePage], ['🎨', 'ڕەنگ ۆ لۆگۆ', (THEMES.find(t => t[0] === (cfg().theme || '')) || THEMES[0])[1], themePage], ['✏️', 'نڤیسینێن ئەپی', 'بخێرهاتن ۆ ناڤێن دوگمەیان', textsPage],
      ['🌤', 'باژێرێن کەش ۆ هەوایێ', citiesOf().length + ' باژێر', citiesPage], ['🛟', 'سێرڤەرێ یەدەگ', (cfg().servers || [])[0] || 'هێشتا نینە', serverPage]]],
    ['ئامراز', [['🔎', 'تاقیکرنا هەمی کەنالان', check && check.end ? `${check.bad.size} کار ناکەن` : 'دا بزانی کیژ کار ناکەن', checkPage], ['📊', 'ژمارا داگرتنێن ئەپی', 'ژ GitHub', statsPage]]],
  ];
  function settings() {
    const ex = git.info.expires ? new Date(git.info.expires.replace(' UTC', 'Z').replace(' ', 'T')) : null, days = ex && !isNaN(ex) ? Math.ceil((ex - Date.now()) / 864e5) : null;
    const P = PAGES();
    app.innerHTML = `<div class="top"><h1>ڕێکخستن</h1><button class="ib" data-lock>قفلکرن</button></div><div class="page">
      ${days !== null && days < 21 ? `<div class="warn">توکن پشتی ${Math.max(0, days)} ڕۆژان ب دوماهی دهێت. توکنەکێ نوی دانە.</div>` : ''}
      ${P.map(([t, l], a) => `<h2 class="sec">${t}</h2><div class="card lst">${l.map(([i, n, d], b) => `<button class="row" data-pg="${a}.${b}"><div class="em">${i}</div><div class="tx"><b>${n}</b><span>${esc(d)}</span></div><div class="no">‹</div></button>`).join('')}</div>`).join('')}
      <h2 class="sec">ئەپێ ئەدمین</h2><div class="card"><p class="mut ltr" style="text-align:right">${esc(env.repo)}${env.branch !== 'main' ? ' · ' + esc(env.branch) : ''}</p>${days !== null ? `<p class="mut">توکن هەتا ${when(ex).split('  ')[0]} کار دکەت</p>` : ''}<div style="display:flex;gap:10px;margin-top:12px"><button class="btn" data-tok>توکنەکێ نوی</button><button class="btn" data-pin>گوهۆڕینا PIN</button></div><button class="btn" data-ref style="width:100%;margin-top:10px">لیستان ژ نوی بخوینە</button></div>
      <p class="mut" style="text-align:center">Bilind Admin ${esc(env.version)} · ڕێکخستنێن Bilind TV ژ v6.5 ۆ پێڤە کار دکەن</p></div>${nav()}`;
    $$('[data-pg]', app).forEach(b => b.onclick = () => { const [x, y] = b.dataset.pg.split('.'); P[x][1][y][3](); });
    $('[data-lock]', app).onclick = () => { Native.lock(); start(); };
    $('[data-tok]', app).onclick = () => tokenPage(true);
    $('[data-ref]', app).onclick = refresh;
    $('[data-pin]', app).onclick = () => pinPad('PINا نوکە', 'بەری هینگێ PINا کەڤن بنڤیسە', p => { if (!Native.unlock(p)) return 'PIN خەلەتە'; newPin(() => { toast('PIN هاتە گوهۆڕین'); render(); }, () => render()); }, { cancel: () => render() });
  }
  const note = '<p class="mut" style="margin:14px 0">ژ بیر نەکە: پشتی گوهۆڕینێ «پاشەکەفتکرن» بکوتە.</p>';
  /* ▲▼ بۆ لیستێن بچووک */
  function wireMoves(list, save) {
    $$('[data-mu],[data-md]', sheet).forEach(b => b.onclick = () => { const i = +(b.dataset.mu ?? b.dataset.md), j = i + ('mu' in b.dataset ? -1 : 1); if (j < 0 || j >= list.length) return; [list[i], list[j]] = [list[j], list[i]]; save(list); });
  }
  const mv = i => `<div class="mv"><button data-mu="${i}" aria-label="بۆ سەری">▲</button><button data-md="${i}" aria-label="بۆ خوارێ">▼</button></div>`;
  const keepTop = fn => { const t = $('.page', sheet) ? $('.page', sheet).scrollTop : 0; fn(); if ($('.page', sheet)) $('.page', sheet).scrollTop = t; };

  // پۆلێن کەنالان
  const saveGroups = (g, label) => setCfg('groups', g.map(x => { const o = { id: x.id, name: x.name, icon: x.icon, color: x.color }; if (x.hidden) o.hidden = true; if (x.subs) o.subs = x.subs; return o; }), label);
  function groupsPage() {
    const g = Core.groupsOf(view);
    open('پۆلێن کەنالان', `${g.map((x, i) => `<div class="row ${x.hidden ? 'hid' : ''}"><button class="gi" data-ge="${i}" style="background:${esc(x.color)}">${esc(x.icon)}</button><button class="tx" data-ge="${i}"><b>${esc(x.name)}</b><span>${x.hidden ? '🙈 ڤەشارتی' : Core.isCustom(x.id) ? Core.listOf(view, 'ch').filter(c => c.category === x.id).length + ' کەنال · یا تە' : ''}</span></button>${mv(i)}</div>`).join('')}${note}`, [['+ پۆلەکا نوی', 'p', () => groupForm()]]);
    $$('[data-ge]', sheet).forEach(b => b.onclick = () => groupForm(g[+b.dataset.ge].id));
    wireMoves(g, l => keepTop(() => { saveGroups(l, 'ڕێزا پۆلێن کەنالان'); groupsPage(); }));
  }
  const COLORS = ['#FF3D5A', '#E11D74', '#DC2626', '#FF8A00', '#F59E0B', '#12A36B', '#059669', '#0D9488', '#0EA5B7', '#2F6BFF', '#8B5CF6', '#64748B'];
  const ICONS = ['📺', '🎬', '🎭', '🎮', '🏆', '🎤', '📚', '🍳', '🏥', '🌾', '🐾', '💼', '👨‍👩‍👧', '🕌', '⭐', '🔥'];
  function groupForm(id) {
    const all = Core.groupsOf(view), old = id && all.find(x => x.id === id), x = old || { icon: '📺', color: COLORS[9], name: '' }, own = !old || Core.isCustom(id);
    let color = x.color; const used = own && old ? Core.listOf(view, 'ch').filter(c => c.category === id).length : 0;
    const arc = id === 'ar' ? Core.catsOf(view, 'ch').filter(c => c.id.startsWith('ar_')) : [], subs = x.subs || Core.AR_SUBS;
    open(old ? esc(x.name) : 'پۆلەکا نوی', `<label class="f"><span>ناڤ</span><input id="n" value="${esc(x.name)}"></label>
      <div class="f"><span>ئایکۆن</span><div class="pal">${ICONS.map(i => `<button type="button" data-ic="${i}">${i}</button>`).join('')}</div><input id="ic" style="margin-top:10px" value="${esc(x.icon)}" aria-label="ئایکۆن"></div>
      <div class="f"><span>ڕەنگ</span><div class="pal">${[...new Set([...COLORS, x.color])].map(c => `<button type="button" data-co="${c}" class="${c === color ? 'on' : ''}" style="background:${c}" aria-label="${c}"></button>`).join('')}</div></div>
      ${arc.length ? `<div class="f"><span>دوگمەیێن بچووک د پۆلێ دا</span>${arc.map(c => { const s = subs.find(z => z.id === c.id); return `<div class="ch"><input type="checkbox" class="cb" data-sb="${esc(c.id)}" ${s ? 'checked' : ''} aria-label="${esc(c.name)}"><input data-sn="${esc(c.id)}" value="${esc(s ? s.name : c.name)}" aria-label="ناڤ"></div>`; }).join('')}</div>` : ''}
      ${old && id !== 'ku' ? `<button class="btn" id="hd" style="width:100%">${x.hidden ? '👁 دیسا دیار بکە' : '🙈 پۆلێ بڤەشێرە'}</button><p class="mut" style="margin-top:6px">کەنالێن وێ د «گەڕیان» ۆ پۆلێن دی دا دمینن.</p>` : ''}
      ${own ? (old ? (used ? `<p class="mut">${used} کەنال د ڤێ پۆلێ دا نە، لەو ناهێتە ژێبرن.</p>` : '<button class="btn d" id="dl" style="width:100%;margin-top:10px">ژێبرنا پۆلێ</button>') : '<p class="mut">پشتی چێکرنێ، د فۆرما کەنالی دا ڤێ پۆلێ هەلبژێرە. پۆلا ڤالا د ئەپی دا دیار نابیت.</p>') : ''}`, [[old ? 'گوهرینێ زێدە بکە' : 'زێدە بکە', 'p', () => {
      const name = $('#n').value.trim(), icon = $('#ic').value.trim() || '📺'; if (!name) return toast('ناڤی بنڤیسە');
      if (all.some(z => z.name === name && z.id !== id)) return toast('ئەڤ ناڤە یێ هەی');
      if (arc.length) x.subs = arc.filter(c => $(`[data-sb="${c.id}"]`).checked).map(c => ({ id: c.id, name: $(`[data-sn="${c.id}"]`).value.trim() || c.name }));
      if (old) Object.assign(x, { name, icon, color }); else all.push({ id: 'g-' + Date.now().toString(36), name, icon, color });
      saveGroups(all, (old ? 'دەستکاریا پۆلا «' : 'پۆلا نوی «') + name + '»'); groupsPage();
    }]], groupsPage);
    $$('[data-ic]', sheet).forEach(b => b.onclick = () => $('#ic').value = b.dataset.ic);
    $$('[data-co]', sheet).forEach(b => b.onclick = () => { color = b.dataset.co; $$('[data-co]', sheet).forEach(z => z.classList.toggle('on', z === b)); });
    if ($('#hd')) $('#hd').onclick = () => { if (x.hidden) delete x.hidden; else x.hidden = true; saveGroups(all, (x.hidden ? 'ڤەشارتنا پۆلا «' : 'دیارکرنا پۆلا «') + x.name + '»'); groupsPage(); };
    if ($('#dl')) $('#dl').onclick = () => { saveGroups(all.filter(z => z.id !== id), 'ژێبرنا پۆلا «' + x.name + '»'); groupsPage(); };
  }

  // پۆلێن فیلمان
  function catsPage() {
    const c = Core.catsOf(view, 'fi');
    open('پۆلێن فیلمان', `${c.map(x => `<button class="row" data-ced="${esc(x.id)}"><div class="tx"><b>${esc(x.name)}</b><span>${Core.listOf(view, 'fi').filter(f => f.category === x.id).length} فیلم</span></div><div class="no">‹</div></button>`).join('')}${note}`, [['+ پۆلەکا نوی', 'p', () => catForm('fi')]]);
    $$('[data-ced]', sheet).forEach(b => b.onclick = () => catForm('fi', b.dataset.ced));
  }

  // کەنالێن پێشیێ
  function pinnedPage() {
    const ch = Core.listOf(view, 'ch'), ids = Core.pinnedOf(view).filter(i => ch.some(c => c.id === i)), save = l => { setCfg('pinned', l, 'کەنالێن پێشیێ'); pinnedPage(); };
    open('کەنالێن پێشیێ', `<p class="mut" style="margin-bottom:8px">ئەڤ کەنالێن کوردی د هەر ڕێزەکێ دا بەری هەمیان دهێنە نیشادان.</p>${ids.map((id, i) => { const c = ch.find(z => z.id === id); return `<div class="row"><div class="no">${i + 1}</div><div class="tx"><b>${esc(c.name)}</b></div>${mv(i)}<button class="xb" data-px="${i}" aria-label="ژ پێشیێ ڕاکە">✕</button></div>`; }).join('')}
      <label class="f" style="margin-top:16px"><span>زێدەکرن</span><input id="pq" placeholder="ناڤێ کەنالەکێ کوردی"></label><div id="pr"></div>${note}`);
    wireMoves(ids, save);
    $$('[data-px]', sheet).forEach(b => b.onclick = () => { if (ids.length < 2) return toast('کێمتر ژ ئێکێ نابیت'); ids.splice(+b.dataset.px, 1); save(ids); });
    $('#pq').oninput = e => { const q = e.target.value.trim().toLowerCase(), l = q ? ch.filter(c => Core.isKurdish(c) && !c.hidden && !ids.includes(c.id) && c.name.toLowerCase().includes(q)).slice(0, 6) : [];
      $('#pr').innerHTML = l.map(c => `<button class="row" data-pa="${esc(c.id)}"><div class="tx"><b>${esc(c.name)}</b></div><div class="no">+</div></button>`).join('') || (q ? '<p class="mut">چ نەهاتە دیتن.</p>' : '');
      $$('[data-pa]', sheet).forEach(b => b.onclick = () => ids.length >= 10 ? toast('هەتا 10 کەنالان') : save([...ids, b.dataset.pa])); };
  }

  // پەیام
  function messagePage() {
    const m = cfg().message || {};
    open('پەیام بۆ بینەران', `<label class="f"><span>پەیام</span><textarea id="n" rows="3" maxlength="160" placeholder="بۆ نموونە: جەژنا وە پیرۆز بیت 🎉">${esc(m.text)}</textarea></label>
      <div style="display:flex;gap:12px"><label class="f" style="flex:1"><span>ژ ڕۆژا (ڤالا = نوکە)</span><input id="fr" type="date" value="${esc(m.from)}"></label><label class="f" style="flex:1"><span>هەتا ڕۆژا (ڤالا = هەردەم)</span><input id="un" type="date" value="${esc(m.until)}"></label></div>
      <p class="mut">ل سەرێ ئەپی ب ڕەنگێ سەرەکی دیار دبیت، دەمێ بینەر ئەپی ڤەدکەت.</p>${cfg().message ? '<button class="btn d" id="dl" style="width:100%;margin-top:14px">ژێبرنا پەیامێ</button>' : ''}`, [['دانانا پەیامێ', 'p', () => {
      const text = $('#n').value.trim().replace(/\s+/g, ' '), from = $('#fr').value, until = $('#un').value; if (!text) return toast('پەیامێ بنڤیسە'); if (from && until && from > until) return toast('ڕۆژا دەستپێکێ دڤێت بەری یا دوماهیێ بیت');
      closeSheet(); setCfg('message', { text, from, until }, 'پەیام «' + text.slice(0, 30) + '»'); toast('هاتە زێدەکرن بۆ گوهرینان');
    }]]);
    if ($('#dl')) $('#dl').onclick = () => { closeSheet(); setCfg('message', null, 'ژێبرنا پەیامێ'); toast('هاتە زێدەکرن بۆ گوهرینان'); };
  }

  // ڕەنگ ۆ لۆگۆ
  const THEMES = [['', 'سۆر (یێ ئەسلی)', '#FF3D5A'], ['blue', 'شین', '#2F6BFF'], ['green', 'کەسک', '#0F9D63'], ['purple', 'مۆر', '#8B5CF6'], ['orange', 'پرتەقالی', '#E86A00'], ['cyan', 'فیرۆزەیی', '#0A8FA3'], ['pink', 'پەمبەیی', '#E11D74']];
  function themePage() {
    let t = cfg().theme || '';
    open('ڕەنگ ۆ لۆگۆ', `<div class="f"><span>ڕەنگێ سەرەکی (مێنیو، دوگمە، پەیام)</span><div class="thm">${THEMES.map(x => `<button type="button" data-th="${x[0]}" class="${x[0] === t ? 'on' : ''}"><i style="background:${x[2]}"></i>${x[1]}</button>`).join('')}</div></div>
      ${imageField('brand', 'sq', cfg().logo, 'لۆگۆیێ ناڤ ئەپی (چارگۆشە، PNG)', false)}${cfg().logo ? '<button class="btn" id="lr" style="width:100%;margin:-4px 0 14px">زڤڕین بۆ لۆگۆیێ ئەسلی</button>' : ''}
      <p class="mut">ڕەنگ جارا دووێ یا ڤەکرنا ئەپی دیار دبیت. ئایکۆنا ل سەر شاشەیا تەلەفزیۆنێ ناهێتە گوهۆڕین.</p>`, [['گوهرینێ زێدە بکە', 'p', () => {
      const old = cfg().theme || '', logo = cfg().logo || ''; closeSheet();
      if (img.path !== logo) setCfg('logo', img.path || null, 'لۆگۆیێ ناڤ ئەپی');      // بەری ڕەنگی: دا وێنە نەهێتە پاقژکرن
      if (t !== old) setCfg('theme', t || null, 'ڕەنگێ سەرەکی: ' + THEMES.find(x => x[0] === t)[1]);
      toast(t !== old || img.path !== logo ? 'هاتە زێدەکرن بۆ گوهرینان' : 'چ نەهاتە گوهۆڕین');
    }]]);
    const img = wireImage('brand', 'logos', cfg().logo);
    $$('[data-th]', sheet).forEach(b => b.onclick = () => { t = b.dataset.th; $$('[data-th]', sheet).forEach(z => z.classList.toggle('on', z === b)); });
    if ($('#lr')) $('#lr').onclick = () => { img.path = ''; $('#im').hidden = true; $('#ph').hidden = false; $('#lr').hidden = true; };
  }

  // نڤیسین
  const TEXTS = [['welcome', 'پەیاما بخێرهاتنێ', 'بخێر بێی بۆ Bilind TV · {n} کەنال · {k} کەنالێت کوردی'], ['tab_home', 'دوگمە: سەرەکی', 'سەرەکی'], ['tab_cats', 'دوگمە: پۆلێن', 'پۆلێن'], ['tab_films', 'دوگمە: فیلم', 'فیلم'], ['tab_quran', 'دوگمە: قورئان', 'ئایینی و قورئان'], ['tab_kids', 'دوگمە: زارۆک', 'زارۆک'],
    ['tab_search', 'دوگمە: گەڕیان', 'گەڕیان'], ['tab_fav', 'دوگمە: دلخواز', 'دلخواز'], ['tab_settings', 'دوگمە: ڕێکخستن', 'ڕێکخستن'], ['row_recent', 'ڕێزا دوماهیک کەنالان', '▶ دوماهیک کەنالێت تە دیتین'], ['row_kurdish', 'ڕێزا کوردی', 'کەنالێت کوردی']];
  function textsPage() {
    const t = cfg().texts || {};
    open('نڤیسینێن ئەپی', `<p class="mut" style="margin-bottom:12px">خانەیا ڤالا = نڤیسینا ئەسلی. <span class="ltr">{n}</span> ژمارا کەنالانە ۆ <span class="ltr">{k}</span> یا کەنالێن کوردی. ناڤێن دوگمەیان کورت بهێلە.</p>${TEXTS.map(([k, l, d]) => `<label class="f"><span>${l}</span><input data-tx="${k}" value="${esc(t[k])}" placeholder="${esc(d)}" maxlength="${k === 'welcome' ? 90 : k[0] === 'r' ? 40 : 18}"></label>`).join('')}`, [['گوهرینێ زێدە بکە', 'p', () => {
      const v = {}; $$('[data-tx]', sheet).forEach(i => { if (i.value.trim()) v[i.dataset.tx] = i.value.trim(); }); closeSheet();
      if (JSON.stringify(v) === JSON.stringify(t)) return toast('چ نەهاتە گوهۆڕین');
      setCfg('texts', Object.keys(v).length ? v : null, 'نڤیسینێن ئەپی'); toast('هاتە زێدەکرن بۆ گوهرینان');
    }]]);
  }

  // باژێر
  const CITIES = [['دهۆک', 36.867, 42.988], ['زاخۆ', 37.144, 42.687], ['ئامێدی', 37.092, 43.487], ['ئاکرێ', 36.741, 43.893], ['سێمێل', 36.858, 42.851], ['هەولێر', 36.191, 44.009], ['سلێمانی', 35.557, 45.435], ['کەرکووک', 35.468, 44.392], ['هەڵەبجە', 35.178, 45.986], ['سۆران', 36.653, 44.544], ['ڕانیە', 36.255, 44.883], ['دەربەندیخان', 35.113, 45.693]].map(([name, lat, lon]) => ({ name, lat, lon }));
  /* باژێرێن ئامادە: گەڕیان ب ئینگلیزی گەلەک جاران باژێرێن کوردی نابینیت */
  const MORE = [['شێخان', 36.69, 43.35], ['بەردەڕەش', 36.5, 43.58], ['شەنگال', 36.32, 41.87], ['کۆیە', 36.08, 44.63], ['ڕواندز', 36.61, 44.52], ['شەقڵاوە', 36.41, 44.32], ['کەلار', 34.63, 45.32], ['چەمچەماڵ', 35.53, 44.83], ['قەڵادزێ', 36.18, 45.12], ['خانەقین', 34.35, 45.39], ['مووسڵ', 36.34, 43.13], ['بەغدا', 33.31, 44.37],
    ['ئامەد', 37.91, 40.24], ['وان', 38.5, 43.38], ['قامیشلۆ', 37.05, 41.23], ['کۆبانی', 36.89, 38.35], ['مەهاباد', 36.76, 45.72], ['ورمێ', 37.55, 45.07], ['سنە', 35.31, 47], ['کرماشان', 34.31, 47.06]];
  const citiesOf = () => Core.clone(cfg().cities || CITIES);
  function citiesPage() {
    const c = citiesOf(), save = (l, t) => { setCfg('cities', l, t || 'باژێرێن کەش ۆ هەوایێ'); citiesPage(); };
    open('باژێرێن کەش ۆ هەوایێ', `<p class="mut" style="margin-bottom:6px">یێ ئێکێ بۆ بینەرێن نوی دهێتە نیشادان.</p>${c.map((x, i) => `<div class="row"><div class="no">${i + 1}</div><div class="tx"><b>${esc(x.name)}</b></div>${mv(i)}<button class="xb" data-cx="${i}" aria-label="ژێبە">✕</button></div>`).join('')}${note}`, [['+ باژێرەکێ نوی', 'p', () => cityForm(c, save)]]);
    wireMoves(c, l => keepTop(() => save(l)));
    $$('[data-cx]', sheet).forEach(b => b.onclick = () => { if (c.length < 2) return toast('کێمتر ژ ئێکێ نابیت'); const [x] = c.splice(+b.dataset.cx, 1); keepTop(() => save(c, 'ژێبرنا باژێرێ «' + x.name + '»')); });
  }
  function cityForm(list, save) {
    let pick = null;
    const more = [...CITIES.map(c => [c.name, c.lat, c.lon]), ...MORE].filter(x => !list.some(c => c.name === x[0]));
    open('باژێرەکێ نوی', `<div class="f"><span>ئێکێ ئامادە هەلبژێرە</span><div class="wrap">${more.map((x, i) => `<button type="button" class="chip" data-mo="${i}">${esc(x[0])}</button>`).join('')}</div></div><label class="f"><span>یان لێ بگەڕە (ب ئینگلیزی یان عەرەبی)</span><input id="cq" dir="auto" placeholder="Shekhan / شيخان"></label><p class="mut" style="margin:-10px 0 12px">وەلاتی سەحکە. ئەگەر نەهاتە دیتن، ژمارێن جهی ژ Google Maps پێڤە بکە: <span class="ltr">36.69, 43.35</span></p><button class="btn" id="cg" style="width:100%">گەڕیان</button><div id="cr" style="margin:10px 0 16px"></div><label class="f"><span>ناڤ د ئەپی دا (ب کوردی)</span><input id="n"></label>`, [['زێدە بکە', 'p', () => {
      const name = $('#n').value.trim(); if (!pick) return toast('بەری هینگێ جهەکی هەلبژێرە'); if (!name) return toast('ناڤی بنڤیسە'); if (list.some(x => x.name === name)) return toast('ئەڤ باژێرە یێ هەی');
      save([...list, { name, lat: pick[0], lon: pick[1] }], 'باژێرێ نوی «' + name + '»');
    }]], citiesPage);
    $$('[data-mo]', sheet).forEach(b => b.onclick = () => { const x = more[+b.dataset.mo]; save([...list, { name: x[0], lat: x[1], lon: x[2] }], 'باژێرێ نوی «' + x[0] + '»'); });
    $('#cg').onclick = async () => {
      const q = $('#cq').value.trim(); if (q.length < 2) return;
      const g = q.match(/^(-?\d+(?:\.\d+)?)\s*[,،]\s*(-?\d+(?:\.\d+)?)$/); if (g && Math.abs(g[1]) <= 90 && Math.abs(g[2]) <= 180) { pick = [+g[1], +g[2]]; $('#cr').innerHTML = '<p class="good">جهـ هاتە وەرگرتن. نوکە ناڤی بنڤیسە.</p>'; return; }
      $('#cr').innerHTML = '<p class="mut">لێ دگەڕیێت…</p>';
      const r = await web('https://geocoding-api.open-meteo.com/v1/search?count=40&language=' + (/[\u0600-\u06ff]/.test(q) ? 'ar' : 'en') + '&name=' + encodeURIComponent(q)); if (!$('#cr')) return;
      let l = []; try { l = JSON.parse(r.body).results || []; } catch (e) {}
      // عیراق ۆ جیران ل پێشیێ: هەمان ناڤ ل گەلەک وەلاتان هەیە
      const near = ['IQ', 'TR', 'SY', 'IR']; l = l.map((x, i) => [x, near.includes(x.country_code) ? near.indexOf(x.country_code) : 9, i]).sort((a, b) => a[1] - b[1] || a[2] - b[2]).map(x => x[0]).slice(0, 8);
      $('#cr').innerHTML = l.map((x, i) => `<button class="row" data-ci="${i}"><div class="tx"><b>${esc(x.name)}</b><span>${esc([x.admin1, x.country].filter(Boolean).join(' · '))}</span></div></button>`).join('') || `<p class="mut">${r.code ? 'چ نەهاتە دیتن. ب نڤیسینەکا دی تاقی بکە.' : 'ئینتەرنێت نینە.'}</p>`;
      $$('[data-ci]', sheet).forEach(b => b.onclick = () => { const x = l[+b.dataset.ci]; pick = [+x.latitude.toFixed(3), +x.longitude.toFixed(3)]; $$('[data-ci]', sheet).forEach(z => z.classList.toggle('pick', z === b)); if (!$('#n').value) $('#n').value = x.name; });
    };
  }

  // سێرڤەرێ یەدەگ
  function serverPage() {
    const s = (cfg().servers || [])[0] || '';
    open('سێرڤەرێ یەدەگ', `<p class="mut" style="margin-bottom:12px">ئەگەر GitHub کار نەکەت، ئەپ لیست ۆ وێنەیان ژ ڤێرێ دخوینیت. بۆ نموونە ناڤونیشانێ Cloudflare Pages.</p><label class="f"><span>ناڤونیشان</span><input id="u" class="ltr" inputmode="url" autocapitalize="off" value="${esc(s)}" placeholder="https://bilind-tv.pages.dev"></label><p class="msg" role="status"></p>${s ? '<button class="btn d" id="dl" style="width:100%;margin-top:10px">ژێبرنا سێرڤەری</button>' : ''}`, [['پشکنین ۆ زێدەکرن', 'p', async b => {
      const u = $('#u').value.trim().replace(/\/+$/, ''), m = $('.msg', sheet); if (!/^https:\/\/\S+\.\S+$/.test(u)) return toast('ناڤونیشان دڤێت ب https:// دەست پێ بکەت');
      b.disabled = true; m.className = 'msg mut'; m.textContent = 'دهێتە پشکنین…'; const r = await web(u + '/channels.json'); if (!$('#u')) return; b.disabled = false;
      let n = 0; try { n = JSON.parse(r.body).channels.length; } catch (e) {}
      if (!n) { m.className = 'msg bad'; m.textContent = 'لیستا کەنالان ل ڤی ناڤونیشانی نەهاتە دیتن.'; return; }
      closeSheet(); setCfg('servers', [u], 'سێرڤەرێ یەدەگ'); toast(`باشە: ${n} کەنال ل وێرێ هەنە`);
    }]]);
    if ($('#dl')) $('#dl').onclick = () => { closeSheet(); setCfg('servers', null, 'ژێبرنا سێرڤەرێ یەدەگ'); toast('هاتە زێدەکرن بۆ گوهرینان'); };
  }

  // ژمارا داگرتنێن
  async function statsPage() {
    open('ژمارا داگرتنێن ئەپی', '<div class="load"><div class="spin"></div></div>');
    try {
      const r = await git.releases(); if (sheet.hidden || !$('.load', sheet)) return;
      const l = r.map(x => ({ n: x.name || x.tag_name, d: x.published_at, c: (x.assets || []).filter(a => a.name === 'Bilind-TV.apk').reduce((a, b) => a + b.download_count, 0) }));
      $('.page', sheet).innerHTML = `<div class="card" style="text-align:center"><div class="big">${l.reduce((a, b) => a + b.c, 0)}</div><p class="mut">هەمی داگرتن</p></div>${l.slice(0, 12).map(x => `<div class="ch"><div>${esc(x.n)}<br><span class="mut">${when(x.d).split('  ')[0]}</span></div><b>${x.c}</b></div>`).join('')}<p class="mut" style="margin-top:14px">ئەڤە ژمارا داگرتنێ یە، نە یا کەسان: هەر ئاپدەیتەک ژی دهێتە هژمارتن، ۆ ئێک کەس دشێت پتر ژ جارەکێ داگریت.</p>`;
    } catch (e) { if (!sheet.hidden) $('.page', sheet).innerHTML = `<p class="bad" style="white-space:pre-line">${esc(say(e))}</p>`; }
  }

  // ---------- تاقیکرنا هەمی کەنالان ----------
  let check = null, onCheckCb = null;       // {total, done, bad: Map(id → خەلەتی), end}
  function runCheck(list) {
    list = list || Core.listOf(view, 'ch').filter(c => !c.hidden);
    check = { total: list.length, done: 0, bad: new Map(), end: false }; Native.keepOn(true);
    onCheckCb = r => { if (r.done) { check.end = true; Native.keepOn(false); onCheckCb = null; if (onCheckPage()) checkPage(); return; } check.done++; if (r.err) check.bad.set(r.id, r.err); if (onCheckPage()) { $('#ck').textContent = `${check.done} ژ ${check.total}`; $('#cb').style.width = check.done / check.total * 100 + '%'; $('#cn').textContent = check.bad.size ? `${check.bad.size} کار ناکەن` : ''; } };
    Native.startCheck(JSON.stringify(list.map(c => ({ id: c.id, url: c.url, referer: c.referer || '', agent: c.userAgent || '' })))); checkPage();
  }
  const onCheckPage = () => !sheet.hidden && !!$('#ck');
  function checkPage() {
    const ch = Core.listOf(view, 'ch');
    if (!check) return open('تاقیکرنا هەمی کەنالان', `<p>ئەپ لینکێ هەر ${ch.filter(c => !c.hidden).length} کەنالان تاقی دکەت ۆ لیستەکا یێن کار ناکەن نیشا تە ددەت. چەند خولەکەک پێ دچیت.</p><p class="mut" style="margin-top:10px">چ کەنال ب خۆ ناهێنە ژێبرن یان ڤەشارتن: بڕیار یا تە یە.</p>`, [['دەست پێ بکە', 'p', () => runCheck()]]);
    if (!check.end) return open('تاقیکرن…', `<div class="load" style="height:50vh"><div class="big" id="ck">${check.done} ژ ${check.total}</div><div class="bar"><i id="cb" style="width:${check.done / check.total * 100}%"></i></div><p class="bad" id="cn"></p><p class="mut">ژ ئەپی دەرنەکەڤە هەتا ب دوماهی بهێت.</p></div>`, [['ڕاوەستە', '', () => { Native.stopCheck(); Native.keepOn(false); onCheckCb = null; check.end = true; check.part = check.done < check.total; checkPage(); }]]);
    const l = [...check.bad].map(([id, err]) => [ch.find(c => c.id === id), err]).filter(x => x[0]), vis = l.filter(x => !x[0].hidden), net = check.done > 20 && l.length > check.done * .6;
    open(`${l.length} کەنال کار ناکەن`, `${check.part ? `<div class="warn">تنێ ${check.done} ژ ${check.total} هاتنە تاقیکرن.</div>` : ''}${net ? '<div class="warn">گەلەک کەنال بەرسڤێ نادەن. دبیت ئینتەرنێتا تە لاواز بیت: پشتی دەمەکی جارەکا دی تاقی بکە.</div>' : ''}${l.length ? `<p class="mut" style="margin-bottom:6px">دبیت هندەک تنێ نوکە گرتی بن. بەری بڕیارێ ب ▶ سەحکێ.</p>${l.map(([c, e]) => `<div class="row ${c.hidden ? 'hid' : ''}"><button class="tx" data-ko="${esc(c.id)}"><b>${esc(c.name)}</b><span class="${c.hidden ? '' : 'bad'}">${c.hidden ? '🙈 ڤەشارتی' : esc(e)}</span></button><div class="mv"><button data-kt="${esc(c.id)}" aria-label="تاقیکرن">▶</button><button data-kh="${esc(c.id)}" aria-label="${c.hidden ? 'دیار بکە' : 'بڤەشێرە'}">${c.hidden ? '👁' : '🙈'}</button></div></div>`).join('')}${vis.length > 1 && !net ? `<button class="btn" id="ka" style="width:100%;margin-top:16px">هەر ${vis.length} هەمیان بڤەشێرە</button>` : ''}${note}` : '<p class="good">هەمی کەنال بەرسڤێ ددەن ✅</p>'}`,
      [['هەمیان ژ نوی تاقی بکە', '', () => runCheck()], ...(l.length ? [['تنێ ڤان', 'p', () => runCheck(l.map(x => x[0]))]] : [])]);
    const hide = (c, on) => { ops = Core.addOp(ops, { k: 'set', in: 'ch', id: c.id, patch: { hidden: on ? true : null }, label: (on ? 'ڤەشارتنا «' : 'دیارکرنا «') + c.name + '»' }); };
    const redo = () => { recompute(); persist(); render(true); keepTop(checkPage); };
    $$('[data-kt]', sheet).forEach(b => b.onclick = () => { const c = ch.find(x => x.id === b.dataset.kt); onTestCb = r => { if (r.ok && r.url === c.url && check) { check.bad.delete(c.id); toast('«' + c.name + '» کار دکەت'); if (!sheet.hidden) keepTop(checkPage); } }; Native.test(c.url, c.name, false, c.referer || '', c.userAgent || ''); });
    $$('[data-kh]', sheet).forEach(b => b.onclick = () => { const c = ch.find(x => x.id === b.dataset.kh); hide(c, !c.hidden); redo(); });
    $$('[data-ko]', sheet).forEach(b => b.onclick = () => { form('ch', b.dataset.ko); onBack = checkPage; });
    if ($('#ka')) $('#ka').onclick = () => confirmSheet(`${vis.length} کەنالان بڤەشێرم؟`, 'ژ ئەپی دیار نابن، بەلێ ژێ ناچن. هەر دەمێ بڤێی ژ «🙈 ڤەشارتی» دشێی دیار بکەی.', 'بەلێ، بڤەشێرە', () => { vis.forEach(([c]) => hide(c, true)); redo(); }, checkPage);
  }

  function catForm(k, id) {
    const cats = Core.catsOf(view, k), c = id && cats.find(x => x.id === id), used = id ? Core.listOf(view, k).filter(x => x.category === id).length : 0;
    open(c ? 'دەستکاریا پۆلێ' : 'پۆلەکا نوی', `<label class="f"><span>ناڤ</span><input id="n" value="${esc(c ? c.name : '')}"></label>${c ? (used ? `<p class="mut">${used} تشت د ڤێ پۆلێ دا نە، لەو ناهێتە ژێبرن.</p>` : '<button class="btn d" id="dl" style="width:100%">ژێبرنا پۆلێ</button>') : '<p class="mut">پۆل د ئەپی دا دیار نابیت هەتا تشتەک تێدا نەبیت.</p>'}`, [[c ? 'گوهرینێ زێدە بکە' : 'زێدە بکە', 'p', () => {
      const name = $('#n').value.trim(); if (!name) return toast('ناڤی بنڤیسە'); if (cats.some(x => x.name === name && x.id !== id)) return toast('ئەڤ ناڤە یێ هەی');
      closeSheet(); if (!c) push({ k: 'cat+', in: k, id: 'c' + Date.now().toString(36), name, label: 'پۆلا نوی «' + name + '»' }); else if (name !== c.name) push({ k: 'cat~', in: k, id, name, label: 'ناڤێ پۆلێ «' + name + '»' }); catsPage();
    }]], catsPage);
    if ($('#dl')) $('#dl').onclick = () => { closeSheet(); push({ k: 'cat-', in: k, id, label: 'ژێبرنا پۆلا «' + c.name + '»' }); };
  }

  setTimeout(start, 0);
  return {
    onHttp(r) { const f = waiting.get(r.id); waiting.delete(r.id); if (f) { if (r.code === -1) { start(); } f(r); } },
    onCheck(r) { if (onCheckCb) onCheckCb(r); },
    onTest(r) { if (onTestCb) onTestCb(r); },
    onBatch() { imp = null; resumeImport(); },
    onLock() { start(); },
    back() {
      if (!sheet.hidden) { if (onBack) onBack(); return true; }
      if ($('.pad', app) || !view) return false;
      if (sort) { sort = false; picked = null; render(); return true; }
      if (tab !== 'ch') { tab = 'ch'; chip = 'all'; q = ''; render(); return true; }
      if (chip !== 'all' || q) { chip = 'all'; q = ''; render(); return true; }
      return false;
    }
  };
})();
window.App = App;
