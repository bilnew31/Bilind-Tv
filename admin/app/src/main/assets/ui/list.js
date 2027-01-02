/* خواندنا لیستێن فیلمان: M3U، یان «ناڤ | لینک»، یان تنێ لینک */
const FilmList = (() => {
  const JUNK = /\b(2160p|1080p|720p|480p|4k|uhd|hdr|hd|fhd|sd|x26[45]|h\.?26[45]|hevc|web-?dl|web-?rip|blu-?ray|brrip|dvdrip|hdrip|aac|ac3|mp4|mkv|multi|vostfr)\b/gi;

  function cleanName(raw) {
    let s = raw.trim(), year = 0;
    const m = s.match(/[\(\[]((?:19|20)\d\d)[\)\]]/) || s.match(/[\s._-]((?:19|20)\d\d)(?=[\s._-]|$)/);
    if (m && m.index > 0) year = +m[1];
    s = s.replace(/\.(mp4|mkv|m3u8|webm|mov)$/i, '');
    if (!/\s/.test(s)) s = s.replace(/[._]+/g, ' ');
    if (year) s = s.replace(new RegExp('[\\(\\[]?\\s*' + year + '\\s*[\\)\\]]?'), ' ');
    s = s.replace(JUNK, ' ').replace(/[\(\[]\s*[\)\]]/g, ' ').replace(/\s{2,}/g, ' ').replace(/^[\s\-–|:.]+|[\s\-–|:.]+$/g, '');
    return { name: s || raw.trim(), year };
  }
  const fromUrl = u => { try { return decodeURIComponent(new URL(u).pathname.split('/').pop()); } catch (e) { return u; } };
  /* لینکێن هەژمارێن IPTV ناڤ ۆ پاسوۆرد تێدا نە؛ لیستا مە ل GitHub بۆ هەمیان ڤەکریە */
  const isAccount = u => /\/(movie|live|series)\/[^/]+\/[^/]+\/\d+(\.\w+)?([?#]|$)/i.test(u) || /[?&](username|password)=/i.test(u) || /^https?:\/\/[^/]*@/i.test(u);

  function parse(text) {
    const out = [], seen = new Set(); let info = null, grp = '';
    for (let line of text.replace(/^\uFEFF/, '').split(/\r\n|\n|\r/)) {
      line = line.trim(); if (!line) continue;
      if (/^#EXTINF/i.test(line)) {
        const a = {}; const rest = line.replace(/([\w-]+)="([^"]*)"/g, (_, k, v) => { a[k.toLowerCase()] = v.trim(); return ''; });
        const c = rest.indexOf(','); info = { name: c >= 0 ? rest.slice(c + 1).trim() : a['tvg-name'] || '', group: a['group-title'] || '', logo: a['tvg-logo'] || '' }; continue;
      }
      if (/^#EXTGRP:/i.test(line)) { grp = line.slice(8).trim(); continue; }
      if (line[0] === '#') continue;
      let name = '', url = line;
      const m = line.match(/^(.*?)\s*[|,;\t]\s*(https?:\/\/\S+)$/i) || line.match(/^(.+?)\s+(https?:\/\/\S+)$/i);
      if (m && !/^https?:/i.test(line)) { name = m[1]; url = m[2]; }
      if (!/^https?:\/\//i.test(url) || /\.m3u(\?\S*)?$/i.test(url)) { info = null; continue; }
      url = url.split('|')[0].trim();
      const i = info || {}; info = null;
      const n = cleanName(i.name || name || fromUrl(url)), g = i.group || grp; if (i.group) grp = '';
      const safe = url.replace(/^http:/i, 'https:');            // ئەپێ Bilind TV تنێ https بۆ فیلمان قەبویل دکەت
      if (seen.has(safe)) continue; seen.add(safe);
      out.push({ name: n.name, year: n.year, group: g, logo: /^https:\/\//i.test(i.logo || '') ? i.logo : '', url: safe, account: isAccount(url) });
    }
    return out;
  }
  /* هەکە UTF-8 نەبیت (لیستێن عەرەبی یێن کەڤن) windows-1256 */
  function decode(buf) { try { return new TextDecoder('utf-8', { fatal: true }).decode(buf); } catch (e) { return new TextDecoder('windows-1256').decode(buf); } }
  return { parse, decode, cleanName, isAccount };
})();
if (typeof module !== 'undefined') module.exports = FilmList;
