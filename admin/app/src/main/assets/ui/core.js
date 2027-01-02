/* گوهرین وەک «فەرمان» دهێنە پاراستن ۆ ل سەر لیستا نویترین دهێنە دانان.
   لەو ئەگەر کەسەکێ دی (یان Claude) د ناڤبەرێ دا لیست گوهۆڕیبیت، چ تشت بەرزە نابن. */
const Core = (() => {
  const clone = o => JSON.parse(JSON.stringify(o));
  const KEY = { ch: 'channels', fi: 'films', pr: 'promos' };
  const fileOf = k => (k === 'fi' ? 'films' : 'channels');
  const listOf = (s, k) => { const f = s[fileOf(k)]; return f[KEY[k]] || (f[KEY[k]] = []); };
  const catsOf = (s, k) => { const f = s[fileOf(k)]; return f.categories || (f.categories = []); };
  const isKurdish = c => !c.id.startsWith('w-');
  const PINNED = ['rudaw', 'k24', 'ava'];
  const pinnedOf = s => ((s.channels.config || {}).pinned || PINNED);

  /* هەمان پۆلێن ئەسلی یێن Groups.kt */
  const GROUPS = [['ku', '☀', 'کوردی', '#FF3D5A'], ['badinan', '🏔', 'بادینی', '#12A36B'], ['news', '📰', 'دەنگوباس', '#2F6BFF'], ['ar', '🌙', 'عەرەبی', '#0EA5B7'],
    ['sport', '⚽', 'وەرزش', '#FF8A00'], ['doc', '🎬', 'دۆکیومێنتاری', '#0D9488'], ['rel', '📖', 'ئایینی و قورئان', '#8B5CF6'], ['kids', '🧒', 'زارۆک', '#E11D74'],
    ['music', '🎵', 'مۆسیقا و هونەر', '#F59E0B'], ['tr', '🌷', 'تورکی', '#DC2626'], ['fa', '🌹', 'فارسی', '#059669'], ['world', '🌍', 'نووچەیێت جیهانی', '#64748B']]
    .map(([id, icon, name, color]) => ({ id, icon, name, color }));
  const AR_SUBS = [['ar_iq', 'عیراقی'], ['ar_gulf', 'خەلیجی'], ['ar_eg', 'میسری'], ['ar_lb', 'لوبنانی']].map(([id, name]) => ({ id, name }));
  const isCustom = id => id.startsWith('g-');
  function groupsOf(s) {
    const c = (s.channels.config || {}).groups || [], out = c.map(g => ({ ...(GROUPS.find(d => d.id === g.id) || {}), ...g }));
    return clone([...out, ...GROUPS.filter(d => !out.some(g => g.id === d.id))]);
  }

  /* هەمان ڕێزا ئەپێ Bilind TV: Rudaw، K24، AVA، پاشی کوردی، پاشی یێن دی */
  function display(list, PINNED) {
    const ku = list.filter(isKurdish);
    return [...PINNED.map(i => ku.find(c => c.id === i)).filter(Boolean), ...ku.filter(c => !PINNED.includes(c.id)), ...list.filter(c => !isKurdish(c))];
  }

  function newId(kind, name, kurdish, list) {
    const slug = (name.normalize('NFKD').toLowerCase().replace(/[^a-z0-9]+/g, '-').replace(/^-+|-+$/g, '').slice(0, 24)) || 'n';
    const pre = kind === 'fi' ? 'f-' : kind === 'pr' ? 'p-' : kurdish ? 'k-' : 'w-';
    for (;;) {
      const id = pre + slug + '-' + Math.random().toString(36).slice(2, 6).padEnd(4, '0');
      if (!list.some(x => x.id === id)) return id;
    }
  }

  function applyOp(s, op) {
    if (op.k === 'cfg') {
      const c = s.channels, v = op.value;
      const cfg = c.config || (c.config = {});
      if (v === null || v === undefined || (Array.isArray(v) && !v.length)) delete cfg[op.key]; else cfg[op.key] = clone(v);
      if (!Object.keys(cfg).length) delete c.config;
      if (op.key === 'groups') {
        const cats = catsOf(s, 'ch'), gs = v || [];
        gs.forEach(g => {
          const cat = cats.find(x => x.id === g.id);
          if (isCustom(g.id)) { if (cat) cat.name = g.name; else cats.push({ id: g.id, name: g.name }); }
          else if (cat && g.name !== (GROUPS.find(d => d.id === g.id) || {}).name) cat.name = g.name;
        });
        for (let i = cats.length - 1; i >= 0; i--) if (isCustom(cats[i].id) && !gs.some(g => g.id === cats[i].id) && !c.channels.some(x => x.category === cats[i].id)) cats.splice(i, 1);
      }
      return true;
    }
    if (op.k === 'cat+') { const c = catsOf(s, op.in); if (c.some(x => x.id === op.id)) return false; c.push({ id: op.id, name: op.name }); return true; }
    if (op.k === 'cat~') { const c = catsOf(s, op.in).find(x => x.id === op.id); if (!c) return false; c.name = op.name; return true; }
    if (op.k === 'cat-') {
      const c = catsOf(s, op.in), i = c.findIndex(x => x.id === op.id);
      if (i < 0 || listOf(s, op.in).some(x => x.category === op.id)) return false;
      c.splice(i, 1); return true;
    }
    const l = listOf(s, op.in), i = l.findIndex(x => x.id === op.id);
    if (op.k === 'add') {
      if (l.some(x => x.id === op.item.id)) return false;
      const it = clone(op.item);
      if (op.in !== 'ch') l.unshift(it);                         // فیلم ۆ ڕیکلامێن نوی ل پێشیێ
      else if (isKurdish(it)) { let p = -1; l.forEach((c, n) => { if (isKurdish(c)) p = n; }); l.splice(p + 1, 0, it); }
      else l.push(it);
      return true;
    }
    if (i < 0) return false;
    if (op.k === 'del') { l.splice(i, 1); return true; }
    if (op.k === 'set') {
      for (const [k, v] of Object.entries(op.patch)) { if (v === null) delete l[i][k]; else l[i][k] = v; }
      return true;
    }
    if (op.k === 'move') {
      const [it] = l.splice(i, 1);
      const ref = l.findIndex(x => x.id === op.ref);
      if (ref < 0) { l.splice(i, 0, it); return false; }
      l.splice(op.after ? ref + 1 : ref, 0, it); return true;
    }
    return false;
  }

  /** ops ل سەر کۆپیەکێ دادنیت؛ یێن نەهاتینە دانان ژی ڤەدگێڕیت */
  function apply(state, ops) {
    const s = clone(state), skipped = [];
    for (const op of ops) if (!applyOp(s, op)) skipped.push(op);
    return { state: s, skipped };
  }

  function addOp(ops, op) {
    // پتر ژ ئێک دەستکاری ل سەر هەمان تشتی دبنە ئێک
    const last = ops[ops.length - 1];
    if (op.k === 'cfg') return [...ops.filter(o => !(o.k === 'cfg' && o.key === op.key)), op];
    if (op.k === 'set') {
      const a = ops.findLast ? ops.findLast(o => o.in === op.in && (o.id === op.id || (o.item && o.item.id === op.id)) && (o.k === 'set' || o.k === 'add')) : null;
      if (a && a.k === 'add') { for (const [k, v] of Object.entries(op.patch)) { if (v === null) delete a.item[k]; else a.item[k] = v; } a.label = op.label; return ops; }
      if (a && a.k === 'set') { Object.assign(a.patch, op.patch); a.label = op.label; return ops; }
    }
    if (op.k === 'del') {
      const was = ops.some(o => o.k === 'add' && o.in === op.in && o.item.id === op.id);
      const rest = ops.filter(o => !(o.in === op.in && (o.id === op.id || (o.item && o.item.id === op.id)) && ['add', 'set', 'move'].includes(o.k)));
      return was ? rest : [...rest, op];
    }
    if (op.k === 'move' && last && last.k === 'move' && last.in === op.in && last.id === op.id) { ops[ops.length - 1] = op; return ops; }
    return [...ops, op];
  }

  function validate(s) {
    const e = [], c = s.channels, f = s.films;
    const uniq = (l, w) => { const m = new Set(); l.forEach(x => { if (!x.id || m.has(x.id)) e.push(w + ': ' + x.id); m.add(x.id); }); };
    if (!Array.isArray(c.channels) || !c.channels.length) e.push('لیستا کەنالان ڤالایە');
    else {
      uniq(c.channels, 'ناسنامەیا دووبارە');
      const cats = new Set(catsOf(s, 'ch').map(x => x.id));
      c.channels.forEach(x => {
        if (!x.name || !x.name.trim()) e.push('کەنالەک بێ ناڤ');
        if (!/^https?:\/\/\S+$/.test(x.url || '')) e.push('لینکێ خەلەت: ' + x.name);
        if (!cats.has(x.category)) e.push('پۆلا نەنیاس: ' + x.name);
      });
    }
    if (!Array.isArray(f.films) || !f.films.length) e.push('پێدڤیە کێمتر ژ ئێک فیلم نەمینیت');
    else {
      uniq(f.films, 'ناسنامەیا دووبارە');
      const cats = new Set(catsOf(s, 'fi').map(x => x.id));
      f.films.forEach(x => {
        if (!x.name || !/^f-/.test(x.id)) e.push('فیلم: ' + x.name);
        if (!/^https:\/\/\S+$/.test(x.url || '')) e.push('لینکێ فیلمی دڤێت ب https:// بیت: ' + x.name);
        if (!cats.has(x.category)) e.push('پۆلا نەنیاس: ' + x.name);
      });
    }
    const g = c.config || {}, day = d => !d || /^\d{4}-\d\d-\d\d$/.test(d);
    (g.groups || []).forEach(x => { if (!x.id || (!x.name && !GROUPS.some(d => d.id === x.id)) || (x.color && !/^#[0-9a-f]{6}$/i.test(x.color))) e.push('پۆل: ' + (x.name || x.id)); });
    (g.cities || []).forEach(x => { if (!x.name || !(Math.abs(x.lat) <= 90) || !(Math.abs(x.lon) <= 180)) e.push('باژێر: ' + x.name); });
    (g.servers || []).forEach(x => { if (!/^https:\/\/\S+$/.test(x)) e.push('سێرڤەر: ' + x); });
    if (g.message && (!day(g.message.from) || !day(g.message.until))) e.push('ڕێکەفتا پەیامێ');
    (c.promos || []).forEach(x => { if (!x.image) e.push('ڕیکلامەک بێ وێنە'); if (x.until && !/^\d{4}-\d\d-\d\d$/.test(x.until)) e.push('ڕێکەفت: ' + x.title); });
    return e;
  }

  /* هەمان شێوازێ فایلێ بپارێزە، دا کو جوداهی د GitHub دا بچووک بن */
  function serialize(obj, old) {
    const m = (old || '').match(/\n( +)"/);
    return JSON.stringify(obj, null, m ? m[1].length : 2) + (/\n$/.test(old || '') ? '\n' : '');
  }

  const same = (a, b) => JSON.stringify(a) === JSON.stringify(b);
  const images = s => [(s.channels.config || {}).logo, ...s.channels.channels.map(c => c.logo), ...(s.channels.promos || []).map(p => p.image), ...s.films.films.map(f => f.poster)]
    .filter(p => p && !/^https?:/.test(p)).map(p => p.replace(/^\/+/, ''));
  return { clone, apply, addOp, validate, serialize, display, isKurdish, newId, listOf, catsOf, fileOf, same, images, PINNED, pinnedOf, GROUPS, AR_SUBS, groupsOf, isCustom };
})();
if (typeof module !== 'undefined') module.exports = Core;
