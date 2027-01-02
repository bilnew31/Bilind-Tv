/* گرێدانا GitHub. api(method, path, {accept, body}) → {code, body, expires} */
const Git = (Core => {
  const C = { channels: 'web/channels.json', films: 'web/films.json' };
  const AUTHOR = { name: 'Bilind Admin', email: 'bilind@users.noreply.github.com' };
  class GitError extends Error { constructor(code, msg) { super(msg); this.code = code; } }

  function make(api, branch) {
    const info = { expires: '' };
    async function call(method, path, body, accept) {
      let r;
      // ئینتەرنێتا لاواز: هەتا 3 جاران (PATCH نە، چونکی دبیت هاتبیتە کرن)
      for (let n = 0; n < 3; n++) {
        r = await api(method, path, { accept: accept || '', body: body ? JSON.stringify(body) : '' });
        if (r.code !== 0 || method === 'PATCH') break;
        if (n < 2) await new Promise(ok => setTimeout(ok, 1200 * (n + 1)));
      }
      if (r.expires) info.expires = r.expires;
      if (r.code >= 200 && r.code < 300) return accept ? r.body : (r.body ? JSON.parse(r.body) : {});
      let m = ''; try { m = JSON.parse(r.body).message || ''; } catch (e) {}
      throw new GitError(r.code, m);
    }
    const head = async () => (await call('GET', '/git/ref/heads/' + branch)).object.sha;
    const raw = (f, ref) => call('GET', `/contents/${f}?ref=${ref}`, null, 'application/vnd.github.raw+json');

    async function load(ref) {
      const sha = ref || await head();
      const [c, f] = await Promise.all([raw(C.channels, sha), raw(C.films, sha).catch(e => { if (e.code === 404 && ref) return null; throw e; })]);
      return { sha, text: { channels: c, films: f }, state: { channels: JSON.parse(c), films: f ? JSON.parse(f) : null } };
    }

    /* blobەک ڤالا: تاقی دکەت کا توکن مافێ نڤیسینێ هەیە، بێی کو چ د repoیێ دا بهێتە گوهۆڕین */
    async function check() { await head(); await call('POST', '/git/blobs', { content: 'ok', encoding: 'utf-8' }); return info.expires; }

    async function commit(parent, entries, message) {
      const base = (await call('GET', '/git/commits/' + parent)).tree.sha;
      const tree = await call('POST', '/git/trees', { base_tree: base, tree: entries });
      const c = await call('POST', '/git/commits', { message: message + ' [skip ci]', tree: tree.sha, parents: [parent], author: AUTHOR, committer: AUTHOR });
      try { await call('PATCH', '/git/refs/heads/' + branch, { sha: c.sha, force: false }); }
      catch (e) { if (e.code !== 0 || await head() !== c.sha) throw e; }   // بەرسڤ بەرزە بوو، بەلێ هاتە پاشەکەفتکرن
      return c.sha;
    }
    const entry = (path, x) => Object.assign({ path, mode: '100644', type: 'blob' }, x);

    async function retry(fn) {
      for (let n = 0; ; n++) {
        try { return await fn(); }
        catch (e) {
          // کەسەکی د ڤێ دەمێ دا گوهرین کریە: ل سەر لیستا نوی جارەکا دی
          if (!(e.code === 422 || e.code === 409) || n >= 3) throw e;
          await new Promise(r => setTimeout(r, 700 * (n + 1)));
        }
      }
    }

    /** ops + images{path: base64} → ئێک commit */
    async function save(ops, images, message, progress) {
      const blobs = {};
      return retry(async () => {
        const cur = await load();
        const { state, skipped } = Core.apply(cur.state, ops);
        const bad = Core.validate(state);
        if (bad.length) throw new GitError(-10, bad.slice(0, 5).join('\n'));
        const entries = [];
        for (const k of ['channels', 'films']) {
          if (Core.same(state[k], cur.state[k])) continue;
          state[k].version = (state[k].version || 0) + 1;
          entries.push(entry(C[k], { content: Core.serialize(state[k], cur.text[k]) }));
        }
        if (!entries.length) return { sha: cur.sha, state: cur.state, skipped, nothing: true };
        const used = new Set(Core.images(state));
        const need = Object.entries(images).filter(([p]) => used.has(p)); let n = 0;
        for (const [p, b64] of need) {
          if (!blobs[p]) {
            const t = Date.now();
            blobs[p] = (await call('POST', '/git/blobs', { content: b64, encoding: 'base64' })).sha;
            if (progress) progress(++n, need.length);
            // GitHub پتر ژ 80 نڤیسینان د خولەکەکێ دا قەبویل ناکەت
            if (need.length > 40) await new Promise(r => setTimeout(r, Math.max(0, 850 - (Date.now() - t))));
          }
          entries.push(entry('web/' + p, { sha: blobs[p] }));
        }
        const sha = await commit(cur.sha, entries, message);
        return { sha, state, skipped };
      });
    }

    async function history() {
      const [a, b] = await Promise.all(Object.values(C).map(f => call('GET', `/commits?sha=${branch}&path=${f}&per_page=30`)));
      const m = new Map();
      [...a, ...b].forEach(c => m.set(c.sha, { sha: c.sha, date: c.commit.committer.date, msg: c.commit.message.replace(/\s*\[skip ci\]/, '').split('\n')[0], admin: c.commit.author.name === AUTHOR.name }));
      return [...m.values()].sort((x, y) => y.date.localeCompare(x.date)).slice(0, 30);
    }

    async function restore(oldSha, message) {
      return retry(async () => {
        const [cur, old] = [await load(), await load(oldSha)];
        const state = { channels: Core.clone(old.state.channels), films: Core.clone(old.state.films || cur.state.films) };
        const entries = [];
        for (const k of ['channels', 'films']) {
          const o = Object.assign({}, state[k], { version: cur.state[k].version });
          if (Core.same(o, Object.assign({}, cur.state[k]))) { state[k] = cur.state[k]; continue; }
          state[k].version = (cur.state[k].version || 0) + 1;
          entries.push(entry(C[k], { content: Core.serialize(state[k], cur.text[k]) }));
        }
        if (!entries.length) return { sha: cur.sha, state: cur.state, nothing: true };
        const bad = Core.validate(state);
        if (bad.length) throw new GitError(-10, bad.slice(0, 5).join('\n'));
        // وێنەیێن لیستا کەڤن ئەگەر پاشی هاتبنە ژێبرن، بزڤڕینە
        const tree = async s => new Map((await call('GET', `/git/trees/${s}?recursive=1`)).tree.filter(t => t.type === 'blob').map(t => [t.path, t.sha]));
        const [now, then] = [await tree(cur.sha), await tree(oldSha)];
        for (const p of new Set(Core.images(state).map(i => 'web/' + i))) if (!now.has(p) && then.has(p)) entries.push(entry(p, { sha: then.get(p) }));
        return { sha: await commit(cur.sha, entries, message), state };
      });
    }
    const releases = () => call('GET', '/releases?per_page=100');
    return { info, load, check, save, history, restore, releases };
  }
  return { make, GitError };
})(typeof Core !== 'undefined' ? Core : require('./core.js'));
if (typeof module !== 'undefined') module.exports = Git;
