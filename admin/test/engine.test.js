const fs = require('fs'), A = require('assert'), ui = __dirname + '/../app/src/main/assets/ui/';
const Core = require(ui + 'core.js'), Git = require(ui + 'github.js'), fake = require('./fake-github.js');
const web = __dirname + '/../../web/', R = f => fs.readFileSync(web + f, 'utf8');
const mk = (extra = {}) => { const g = fake({ 'web/channels.json': R('channels.json'), 'web/films.json': R('films.json'), ...extra }); return [g, Git.make(async (m, p, o) => g.req(m, p, o.body), 'main')]; };
const J = (g, f) => JSON.parse(g.file('web/' + f));
const t = []; const test = (n, f) => t.push([n, f]);
const ch = (id, o = {}) => ({ k: 'add', in: 'ch', item: { id, name: id, category: 'general', logo: '', url: 'https://x.y/' + id + '.m3u8', ...o }, label: id });

test('real files pass validation and round-trip byte for byte', async () => {
  const s = { channels: JSON.parse(R('channels.json')), films: JSON.parse(R('films.json')) };
  A.deepEqual(Core.validate(s), []);
  A.equal(Core.serialize(s.channels, R('channels.json')), R('channels.json')); A.equal(Core.serialize(s.films, R('films.json')), R('films.json'));
});
test('new ids never look like a film or a foreign channel by accident', () => {
  for (const n of ['F Sport', 'W Radio', 'دهۆک', 'K24', '']) { A.match(Core.newId('ch', n, true, []), /^k-/); A.match(Core.newId('ch', n, false, []), /^w-/); A.match(Core.newId('fi', n, true, []), /^f-/); }
});
test('Kurdish channel goes after the last Kurdish, foreign at the end', async () => {
  const [g, git] = mk(); const n = J(g, 'channels.json').channels.length, v = J(g, 'channels.json').version;
  await git.save([ch('k-a'), ch('w-b')], {}, 'x'); const c = J(g, 'channels.json');
  A.equal(c.channels.length, n + 2); A.equal(c.version, v + 1); A.equal(c.channels.at(-1).id, 'w-b');
  const i = c.channels.findIndex(x => x.id === 'k-a'); A(c.channels.slice(i + 1).every(x => x.id.startsWith('w-')));
  A(g.commits[g.head].msg.includes('[skip ci]')); A.equal(J(g, 'films.json').version, JSON.parse(R('films.json')).version);
});
test('someone else changes the list during save: both changes survive', async () => {
  const [g, git] = mk(); g.beforePatch = () => { const c = J(g, 'channels.json'); c.channels.push({ id: 'w-other', name: 'O', category: 'world', logo: '', url: 'https://o/o.m3u8' }); g.push('web/channels.json', JSON.stringify(c, null, 2), 'other'); };
  await git.save([ch('k-a')], {}, 'x'); const ids = J(g, 'channels.json').channels.map(x => x.id); A(ids.includes('k-a') && ids.includes('w-other'));
});
test('edit, delete, move, and edits on deleted items are reported', async () => {
  const [g, git] = mk();
  const r = await git.save([{ k: 'set', in: 'ch', id: 'rudaw', patch: { name: 'R2', referer: 'https://r' }, label: 'a' }, { k: 'del', in: 'ch', id: 'k24', label: 'b' }, { k: 'set', in: 'ch', id: 'k24', patch: { name: 'z' }, label: 'late' }, { k: 'move', in: 'ch', id: 'ava', ref: 'rudaw', after: false, label: 'm' }], {}, 'x');
  const c = J(g, 'channels.json').channels; A.equal(r.skipped.length, 1); A.equal(c[0].id, 'ava'); A.equal(c.find(x => x.id === 'rudaw').name, 'R2'); A(!c.some(x => x.id === 'k24'));
});
test('bad data is never committed', async () => {
  const [g, git] = mk(), h = g.head;
  for (const op of [ch('k-a', { url: 'ftp://x' }), ch('k-a', { category: 'zz' }), { k: 'set', in: 'fi', id: 'f-sintel', patch: { url: 'http://x/a.mp4' } }]) await A.rejects(git.save([op], {}, 'x'), e => e.code === -10);
  await A.rejects(git.save(J(g, 'films.json').films.map(f => ({ k: 'del', in: 'fi', id: f.id })), {}, 'x'), e => e.code === -10);
  A.equal(g.head, h);
});
test('images upload once and only when used', async () => {
  const [g, git] = mk(); await git.save([ch('k-a', { logo: 'logos/a-1.png' })], { 'logos/a-1.png': 'QUJD', 'logos/unused.png': 'AA' }, 'x');
  A.deepEqual(g.file('web/logos/a-1.png'), { b64: 'QUJD' }); A.equal(g.file('web/logos/unused.png'), undefined);
});
test('restore brings back an old list with its deleted pictures, and can itself be undone', async () => {
  const f = JSON.parse(R('films.json')); f.films.push({ ...f.films[0], id: 'f-old', poster: 'films/old.jpg' });
  const [g, git] = mk({ 'web/films/old.jpg': 'OLD' }); g.push('web/films.json', JSON.stringify(f), 'with old'); const withOld = g.head;
  const t = { ...g.trees[g.commits[g.head].tree] }; await git.save([{ k: 'del', in: 'fi', id: 'f-old', label: 'd' }], {}, 'del');
  delete g.trees[g.commits[g.head].tree]['web/films/old.jpg']; const after = g.head; A(!J(g, 'films.json').films.some(x => x.id === 'f-old'));
  await git.restore(withOld, 'back'); A(J(g, 'films.json').films.some(x => x.id === 'f-old')); A.equal(g.file('web/films/old.jpg'), 'OLD');
  await git.restore(after, 'undo'); A(!J(g, 'films.json').films.some(x => x.id === 'f-old'));
  A.equal((await git.restore(g.head, 'x')).nothing, true); A((await git.history()).length >= 4);
});
test('errors: offline, expired token, no write permission keep the repo untouched', async () => {
  const [g, git] = mk(), h = g.head; for (const c of [0, 401, 403, 404]) { g.fail = m => (m === 'POST' ? { code: c } : null); await A.rejects(git.save([ch('k-a')], {}, 'x'), e => e.code === c); await A.rejects(git.check(), e => e.code === c); } A.equal(g.head, h);
});
test('weak internet: lost requests are retried, a lost answer after saving still counts as saved', async () => {
  const [g, git] = mk(); let n = 0; g.fail = () => (++n % 2 ? { code: 0 } : null); await git.load(); g.fail = null;
  const real = g.req.bind(g); g.req = (m, p, b) => { const r = real(m, p, b); return m === 'PATCH' ? { code: 0, body: '' } : r; };
  await git.save([ch('k-a')], {}, 'x'); A(J(g, 'channels.json').channels.some(x => x.id === 'k-a'));
});
test('op list: add+edit merges, add+delete cancels, edits merge', () => {
  let o = Core.addOp([], ch('k-a')); o = Core.addOp(o, { k: 'set', in: 'ch', id: 'k-a', patch: { name: 'N', referer: null }, label: 'e' }); A.equal(o.length, 1); A.equal(o[0].item.name, 'N');
  o = Core.addOp(o, { k: 'move', in: 'ch', id: 'k-a', ref: 'rudaw' }); o = Core.addOp(o, { k: 'del', in: 'ch', id: 'k-a', label: 'd' }); A.equal(o.length, 0);
  o = Core.addOp([], { k: 'set', in: 'ch', id: 'rudaw', patch: { name: 'a' }, label: 'e' }); o = Core.addOp(o, { k: 'set', in: 'ch', id: 'rudaw', patch: { url: 'u' }, label: 'e' }); A.equal(o.length, 1);
});
(async () => { let bad = 0; for (const [n, f] of t) { try { await f(); console.log('ok  ', n); } catch (e) { bad++; console.log('FAIL', n, '\n', e.stack.split('\n').slice(0, 4).join('\n')); } } process.exit(bad ? 1 : 0); })();
