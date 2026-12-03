// Writes public/exercises/list.json with the animation files in that folder.
// Firebase Hosting can't list a folder, so the app reads this file instead.
// Runs automatically before every deploy (see "predeploy" in firebase.json).
const fs = require('fs');
const path = require('path');

const dir = path.join(__dirname, '..', 'public', 'exercises');
const ok = /^[a-z0-9-]+\.(gif|png|jpe?g|webp|svg|mp4|webm)$/i;
const files = fs.readdirSync(dir).filter((f) => ok.test(f)).sort();
fs.writeFileSync(path.join(dir, 'list.json'), JSON.stringify(files, null, 2) + '\n');
console.log(`exercises/list.json: ${files.length} files`);
