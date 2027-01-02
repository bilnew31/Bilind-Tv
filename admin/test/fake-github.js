// GitHubەکا بچووک د بیرێ دا، تنێ بۆ تاقیکرنێ
(function (root) {
  function fake(files) {
    let n = 0; const sha = p => (p + (++n)).padEnd(40, '0');
    const blobs = {}, trees = {}, commits = {}; const put = c => { const s = sha('b'); blobs[s] = c; return s; };
    const t0 = sha('t'); trees[t0] = Object.fromEntries(Object.entries(files).map(([k, v]) => [k, put(v)]));
    const c0 = sha('c'); commits[c0] = { tree: t0, parent: null, msg: 'start', date: '2026-12-31T10:00:00Z', author: 'x' };
    const g = { head: c0, blobs, trees, commits, log: [], beforePatch: null, fail: null,
      file(p, c) { return blobs[trees[commits[c || g.head].tree][p]]; },
      push(p, content, msg) { const t = sha('t'); trees[t] = { ...trees[commits[g.head].tree], [p]: put(content) }; const c = sha('c'); commits[c] = { tree: t, parent: g.head, msg, date: new Date().toISOString(), author: 'Claude' }; g.head = c; },
      req(method, path, body) {
        g.log.push(method + ' ' + path.split('?')[0]); const ok = (b, code = 200) => ({ code, body: typeof b === 'string' ? b : JSON.stringify(b), expires: '2027-12-31 10:00:00 UTC' }), er = (c, m) => ({ code: c, body: JSON.stringify({ message: m }), expires: '' });
        if (g.fail) { const f = g.fail(method, path); if (f) return f.code === 0 ? { code: 0, body: 'UnknownHost' } : er(f.code, f.msg || ''); }
        const b = body ? JSON.parse(body) : null, u = new URL('http://x' + path), pa = u.pathname; let m;
        if (method === 'GET' && /^\/git\/ref\/heads\//.test(pa)) return ok({ object: { sha: g.head } });
        if ((m = pa.match(/^\/contents\/(.+)/))) { const c = blobs[trees[(commits[u.searchParams.get('ref')] || {}).tree]?.[m[1]]]; return c == null ? er(404, 'Not Found') : ok(c); }
        if (method === 'POST' && pa === '/git/blobs') return ok({ sha: put(b.encoding === 'base64' ? { b64: b.content } : b.content) }, 201);
        if ((m = pa.match(/^\/git\/commits\/(\w+)/)) && method === 'GET') return ok({ tree: { sha: commits[m[1]].tree } });
        if (pa === '/git/trees') { const t = sha('t'), x = { ...trees[b.base_tree] }; for (const e of b.tree) { if (e.sha && !blobs[e.sha]) return er(422, 'bad sha'); x[e.path] = e.sha || put(e.content); } trees[t] = x; return ok({ sha: t }, 201); }
        if (pa === '/git/commits') { const c = sha('c'); commits[c] = { tree: b.tree, parent: b.parents[0], msg: b.message, date: new Date().toISOString(), author: b.author.name }; return ok({ sha: c }, 201); }
        if (method === 'PATCH') { if (g.beforePatch) { const f = g.beforePatch; g.beforePatch = null; f(); } if (commits[b.sha].parent !== g.head) return er(422, 'Update is not a fast forward'); g.head = b.sha; return ok({}); }
        if ((m = pa.match(/^\/git\/trees\/(\w+)/))) return ok({ tree: Object.entries(trees[commits[m[1]].tree]).map(([p, s]) => ({ path: p, sha: s, type: 'blob' })) });
        if (pa === '/releases') return ok([{ name: 'v6.5', tag_name: 'build-44', published_at: '2027-01-02T10:00:00Z', assets: [{ name: 'Bilind-TV.apk', download_count: 12 }] }, { name: 'v6.4', tag_name: 'build-43', published_at: '2026-12-31T10:00:00Z', assets: [{ name: 'Bilind-TV.apk', download_count: 30 }, { name: 'x', download_count: 99 }] }]);
        if (pa === '/commits') { const r = []; for (let c = g.head; c; c = commits[c].parent) { const f = u.searchParams.get('path'), par = commits[c].parent; if (trees[commits[c].tree][f] !== (par ? trees[commits[par].tree][f] : undefined)) r.push({ sha: c, commit: { message: commits[c].msg, committer: { date: commits[c].date }, author: { name: commits[c].author } } }); } return ok(r); }
        return er(500, 'no route ' + method + pa);
      } };
    return g;
  }
  if (typeof module !== 'undefined') module.exports = fake; else root.fakeGithub = fake;
})(this);
