const fs = require('node:fs');
const path = require('node:path');
const assert = require('node:assert/strict');

const read = (p) => fs.readFileSync(path.join(process.cwd(), p), 'utf8');
const manifest = JSON.parse(read('manifest.json'));
const packageJson = JSON.parse(read('package.json'));
const reciters = JSON.parse(read('quran/reciters.json'));
const translations = JSON.parse(read('quran/translations.json'));
const surahData = JSON.parse(read('quran/surahs.json'));

assert.equal(manifest.lang, 'fa');
assert.equal(manifest.dir, 'rtl');
assert.ok(manifest.icons.some((icon) => icon.src === './icon.svg'));
assert.ok(packageJson.scripts.build);
assert.ok(Array.isArray(reciters.reciters) && reciters.reciters.length > 0);
assert.ok(Array.isArray(translations.translations));

const surahs = Array.isArray(surahData) ? surahData :
  Array.isArray(surahData.surahs) ? surahData.surahs :
  Array.isArray(surahData.data?.surahs) ? surahData.data.surahs :
  Array.isArray(surahData.chapters) ? surahData.chapters : [];
assert.equal(surahs.length, 114, 'Quran data should contain 114 surahs');

const html = read('index.html');
const inlineScripts = [...html.matchAll(/<script(?![^>]*\\bsrc=)[^>]*>([\\s\\S]*?)<\\/script>/gi)];
assert.ok(inlineScripts.length > 0, 'Expected inline application scripts');
for (const [, source] of inlineScripts) new Function(source);

assert.match(html, /async function resolvePrayerCountry/,
  'Prayer setup should resolve country from city');
assert.match(html, /async function completePrayerSetup/,
  'City-only prayer setup should be available');
assert.ok(!html.includes('id="prayerSetupCountry"'),
  'Prayer setup must not ask for country');

const sw = read('service-worker.js');
assert.match(sw, /addEventListener\\(['"]install['"]/);
assert.match(sw, /addEventListener\\(['"]fetch['"]/);

console.log('Validation passed: manifest, app scripts, Quran corpus (114 surahs), reciters, translations, city-only prayer setup, and service worker.');
