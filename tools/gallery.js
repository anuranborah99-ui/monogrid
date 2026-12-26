// Frames the screenshots of GalleryTest for the project page.
// Run GalleryTest and PlayTest first, then: node tools/gallery.js   (needs Playwright)
const { chromium } = require('playwright');
const fs = require('fs'), path = require('path');
const root = path.join(__dirname, '..'), shots = path.join(root, 'out/shots'), out = path.join(root, 'docs/images');

const file = n => [path.join(shots, 'g_' + n + '.png'), path.join(shots, n + '.png')].find(fs.existsSync);
const picture = n => 'data:image/png;base64,' + fs.readFileSync(file(n)).toString('base64');
const phone = (n, w, style = '') => `<div class="phone" style="width:${w}px;padding:${w * .022}px;border-radius:${w * .115}px;${style}"><img src="${picture(n)}" style="border-radius:${w * .095}px"></div>`;

// The launcher icon, drawn from the same paths as the app.
const xml = fs.readFileSync(path.join(root, 'res/drawable/icon.xml'), 'utf8');
const paths = [...xml.matchAll(/fillColor="([^"]+)" android:pathData="([^"]+)"/g)].map(m => `<path fill="${m[1]}" d="${m[2]}"/>`).join('');
const icon = s => `<svg width="${s}" height="${s}" viewBox="18 18 72 72"><rect x="18" y="18" width="72" height="72" rx="17" fill="#13151C"/>${paths}</svg>`;

const css = `*{box-sizing:border-box;margin:0}body{font-family:'Inter Display',Inter,sans-serif;color:#ECEDF2;background:transparent}
.panel{position:relative;overflow:hidden;border-radius:36px;background:linear-gradient(160deg,var(--a),#0E0F14 78%)}
.row{display:flex;justify-content:center;gap:34px;padding:48px 0}
.phone{background:#23252E;flex:none;box-shadow:0 0 0 1.5px #4A4D5A,0 30px 60px rgba(0,0,0,.5)}.phone img{display:block;width:100%}
h1{font-size:132px;font-weight:700;letter-spacing:-4px;line-height:1}h2{font-size:46px;font-weight:500;line-height:1.28;color:#B9BCC9;margin-top:26px}`;
const panel = (names, tint, w = 476) => `<div class="panel" style="width:1600px;--a:${tint}"><div class="row">${names.map(n => phone(n, w)).join('')}</div></div>`;

const step = (head, text, tint) => `<div style="background:${tint};border-radius:26px;padding:34px 44px;display:flex;align-items:center;gap:40px"><b style="font-size:50px;font-weight:600;width:440px;flex:none;letter-spacing:-1px">${head}</b><span style="font-size:40px;line-height:1.3;color:#D5D7E2">${text}</span></div>`;
const arrow = '<svg width="44" height="44" viewBox="0 0 24 24" fill="none" stroke="#8A8EA0" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" style="display:block;margin:7px auto"><path d="M12 4v16M6 14l6 6 6-6"/></svg>';
const flow = [['Writers', 'Styles, Maker, Arranger and Hum turn a tap or a tune into notes', '#3A2C5E'], ['Project', 'Tracks, clips, scenes, chords and the timeline', '#2B3560'],
  ['Engine', 'Clock, clip launching and automation, in blocks of 64 frames', '#1F4660'], ['Tracks', 'Synth, drum kit or your own recording, each followed by eight effects', '#1D4F4A'],
  ['Master', 'Shared echo and reverb, live effects, pump, glue and limiter', '#4C4524'], ['Output', '48 kHz stereo to the phone, MIDI gear, WAV, M4A and MIDI files', '#553030']];

const pages = {
  architecture: `<div class="panel" style="width:1600px;padding:56px;--a:#1B1D28">${flow.map(f => step(...f)).join(arrow)}</div>`,
  hero: `<div class="panel" style="width:1600px;height:1000px;--a:#2B2648">
    <div style="position:absolute;left:84px;top:250px;width:640px">${icon(150)}<h1 style="margin-top:40px">Monogrid</h1><h2>A groovebox, wavetable synth and song studio for Android.</h2></div>
    ${phone('wave_sound', 350, 'position:absolute;left:1190px;top:190px')}${phone('wave_song', 400, 'position:absolute;left:800px;top:76px')}</div>`,
  song: panel(['tech_song', 'tech_timeline', 'styles'], '#1F3047'),
  track: panel(['wave_drums', 'wave_bass', 'wave_notes'], '#33264A'),
  sound: panel(['wave_sound', 'wave_osc', 'wave_fx'], '#3A2440'),
  play: panel(['wave_play', 'play_2_dark', 'hum_tune'], '#40331F'),
  mix: panel(['wave_mix', 'wave_balance', 'wave_master'], '#1D3B38'),
  record: panel(['record', 'trim', 'connect'], '#472A33'),
  screens: `<div class="panel" style="width:1600px;--a:#233A4A"><div class="row" style="align-items:center">${phone('tablet_track', 990, 'padding:20px;border-radius:44px').replace(/border-radius:94(\.\d+)?px/, 'border-radius:26px')}${phone('fold_track', 480, 'padding:14px;border-radius:36px').replace(/border-radius:45(\.\d+)?px/, 'border-radius:24px')}</div></div>`,
  learn: panel(['tour2', 'lesson', 'help'], '#26324C'),
  visuals: panel(['stage0', 'stage1', 'stage3'], '#43282A'),
  themes: panel(['theme2d_song', 'theme3d_track', 'theme4d_mix'], '#2C3350'),
  light: panel(['light_song', 'light_bass', 'light_mix'], '#5A4630'),
  wide: `<div class="panel" style="width:1600px;--a:#2B2648"><div class="row">${phone('wide_track', 1400, 'padding:24px;border-radius:78px').replace(/border-radius:133px/, 'border-radius:56px')}</div></div>`,
  social: `<div class="panel" style="width:1280px;height:640px;border-radius:0;--a:#2B2648">
    <div style="position:absolute;left:72px;top:150px;width:500px">${icon(120)}<h1 style="margin-top:32px;font-size:104px">Monogrid</h1><h2 style="font-size:36px">A groovebox, wavetable synth and song studio for Android.</h2></div>
    ${phone('wave_song', 330, 'position:absolute;left:640px;top:60px')}${phone('wave_sound', 290, 'position:absolute;left:944px;top:120px')}</div>`,
  icon: `<div class="panel" style="width:256px;height:256px;border-radius:0;background:none">${icon(256)}</div>`,
};
(async () => {
  const b = await chromium.launch(), p = await b.newPage({ viewport: { width: 1700, height: 1200 } });
  const only = process.argv.slice(2);
  for (const n of Object.keys(pages)) {
    if (only.length && !only.includes(n)) continue;
    await p.setContent(`<style>${css}</style>${pages[n]}`);
    await p.evaluate(() => Promise.all([...document.images].map(i => i.decode())));
    await p.locator('.panel').first().screenshot({ path: path.join(out, n + '.png'), omitBackground: true });
  }
  await b.close();
})();
