// How Stillspace saves: restarts, damaged copies, a full phone, updating and clearing. Needs no phone: node --test test/saves.test.js
const test = require('node:test'), assert = require('node:assert/strict'), fs = require('node:fs'), path = require('node:path');
const html = fs.readFileSync(path.join(__dirname, '../assets/index.html'), 'utf8');
const code = html.slice(html.indexOf('// ---- saving'), html.indexOf('// ---- end of saving')), KEY = 'mindfulness-app-v1';
const START = () => ({ theme: 'auto', name: '', savedMix: null, sampleAdded: false, goal: 10, goals: new Set(), onb: false, favs: new Set(), done: new Set(), log: [], moods: [], grat: [], badges: new Set(), cycles: 0, voice: true, voiceName: '', rate: 0.85, bellF: 220, hap: true, mvol: 80, remind: false, remindAt: '08:00' });

const page = (m = {}) => ({ m, full: false, getItem: (k) => m[k] ?? null, setItem(k, v) { if (this.full) throw new Error('full'); m[k] = v; }, removeItem: (k) => { delete m[k]; } });
const phone = (m = {}) => ({ m, full: false, writes: 0, loadText: (k) => m[k] ?? null, saveText(k, v) { assert.match(k, /^[a-z][a-z-]{0,30}$/); this.writes++; if (this.full) return false; m[k] = v; return true; }, removeText: (k) => { delete m[k]; return true; } });
/** Opens the app's storage again, as after a restart. */
function open(p, d) {
  const S = START(), said = [], status = { textContent: '' };
  const app = new Function('window', 'localStorage', 'Stillspace', 'toast', '$', 'S', 'KEY', 'validClock', code + ';restore();return{save,KEEP,trouble:()=>saveTrouble}')({ Stillspace: d || undefined }, p, d, (t) => said.push(t), () => status, S, KEY, (v) => v || '08:00');
  return Object.assign(app, { S, said, status });
}
const write = (a, text) => { a.S.onb = true; a.S.name = 'Asha'; a.S.grat.unshift({ text, t: new Date(1.7e12) }); a.S.moods.push({ v: 4, t: new Date(1.7e12), feels: ['Calm'], note: 'n' }); a.S.log.push({ id: 'x', mins: 5, kind: 'timer', d: 'd', ts: 1.7e12 }); a.S.favs.add('f1'); return a.save(); };
const has = (a, ...texts) => { assert.deepEqual(a.S.grat.map((g) => g.text), texts); assert.ok(a.S.grat.every((g) => g.t instanceof Date)); assert.equal(a.S.moods.length, texts.length); assert.equal(a.S.log.length, texts.length); assert.ok(a.S.favs.has('f1')); assert.equal(a.S.name, 'Asha'); };

for (const [where, disk] of [['browser', () => null], ['phone', () => phone()]]) {
  test(`${where}: the journal is there after a restart`, () => { const p = page(), d = disk(); const a = open(p, d); assert.equal(a.trouble(), null); assert.equal(write(a, 'one'), true); const b = open(p, d); has(b, 'one'); assert.equal(b.trouble(), null); });
  test(`${where}: a damaged save falls back to the copy from the last start`, () => {
    for (const bad of ['{', '{"log":[', 'null', '[]', '{"log":7}', '\0\0']) {
      const p = page(), d = disk(); write(open(p, d), 'one'); open(p, d); p.m[KEY] = bad; if (d) d.m.entries = bad;
      const a = open(p, d); has(a, 'one'); assert.equal(a.trouble(), 'recovered', bad); write(a, 'two'); const b = open(p, d); has(b, 'two', 'one'); assert.equal(b.trouble(), null);
    }
  });
  test(`${where}: when nothing can be read, the damaged copy is kept and said so`, () => { const p = page({ [KEY]: '{"lo' }), d = disk(); if (d) d.m.entries = '{"lo'; const a = open(p, d); assert.equal(a.trouble(), 'lost'); assert.equal(d ? d.m['entries-damaged'] : p.m[KEY + '.damaged'], '{"lo'); write(a, 'one'); has(open(p, d), 'one'); });
  test(`${where}: a full phone is reported once, keeps the old save, and works again later`, () => {
    const p = page(), d = disk(), a = open(p, d); write(a, 'one'); p.full = true; if (d) d.full = true;
    assert.equal(write(a, 'two'), false); assert.equal(a.save(), false); assert.equal(a.said.length, 1); assert.match(a.status.textContent, /not saving/); has(open(page({ ...p.m }), d && phone({ ...d.m })), 'one');
    p.full = false; if (d) d.full = false; assert.equal(a.save(), true); assert.equal(a.status.textContent, ''); has(open(p, d), 'two', 'one');
  });
  test(`${where}: clearing leaves nothing behind`, () => {
    const p = page(), d = disk(); write(open(p, d), 'secret'); const a = open(p, d); Object.assign(a.S, START()); a.save(); for (const n of ['.last', '.damaged']) a.KEEP.put(n, null);
    for (const v of [...Object.values(p.m), ...Object.values(d ? d.m : {})]) assert.doesNotMatch(v, /secret|Asha/); assert.equal(open(p, d).S.grat.length, 0);
  });
}
test('the clear button also removes the spare copies', () => assert.match(html, /KEEP\.put\('\.last',null\);KEEP\.put\('\.damaged',null\);toast\('All local data cleared'\)/));
test('phone: updating from 1.3.0 keeps the journal and moves it into a file', () => { const p = page(); write(open(p), 'one'); p.m[KEY] = p.m[KEY].replace(/"rev":\d+,/, ''); delete p.m[KEY + '.last']; const d = phone(), a = open(p, d); has(a, 'one'); write(a, 'two'); has(open(page(), d), 'two', 'one'); });
test('phone: the newer copy wins, whichever it is', () => { const p = page(), d = phone(), a = open(p, d); write(a, 'one'); const oldPage = page({ ...p.m }), oldDisk = phone({ ...d.m }); write(a, 'two'); has(open(oldPage, d), 'two', 'one'); has(open(p, oldDisk), 'two', 'one'); });
test('phone: nothing is written when nothing has changed', () => { const d = phone(), a = open(page(), d); write(a, 'one'); const n = d.writes; a.save(); a.save(); assert.equal(d.writes, n); });
test('a "saved" message never shows while saving fails', () => { const line = html.match(/function toast\(m\)\{(.*?)tq\.push\(m\)/)[1]; const say = new Function('saveFailed', 'm', `const tq=[],NOT_SAVED='Not saved.';${line};return m`); assert.equal(say(true, 'Gratitude saved'), 'Not saved.'); assert.equal(say(false, 'Gratitude saved'), 'Gratitude saved'); assert.equal(say(true, 'Reminder off'), 'Reminder off'); });
test('one bad entry does not take the others with it', () => { const a = open(page({ [KEY]: JSON.stringify({ log: [null, { mins: 5, ts: 1 }, { mins: 'x' }], moods: [{ v: 3, t: 'x' }, { v: 3, t: 9 }], grat: [{ t: 9 }, { text: 'ok', t: 9 }], goal: 'x', rate: null, mvol: 0 }) })); assert.equal(a.S.log.length, 1); assert.equal(a.S.moods.length, 1); assert.equal(a.S.grat.length, 1); assert.equal(a.S.goal, 10); assert.equal(a.S.rate, 0.85); assert.equal(a.S.mvol, 0); });
test('nothing leaves the phone', () => {
  assert.doesNotMatch(html.replaceAll('http://www.w3.org/2000/svg', ''), /https?:\/\/|sendBeacon|XMLHttpRequest|WebSocket|EventSource|\bfetch\(|@import/);
  const m = fs.readFileSync(path.join(__dirname, '../AndroidManifest.xml'), 'utf8'); assert.doesNotMatch(m, /permission\.INTERNET/); assert.match(m, /allowBackup="false"/);
});
