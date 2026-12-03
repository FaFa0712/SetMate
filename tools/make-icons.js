// Draws the Setmate app icons as PNG files (no extra packages needed).
// Run: node tools/make-icons.js
const fs = require('fs');
const path = require('path');
const zlib = require('zlib');

const OUT = path.join(__dirname, '..', 'public', 'icons');
fs.mkdirSync(OUT, { recursive: true });

const hex = (h) => [1, 3, 5].map((i) => parseInt(h.slice(i, i + 2), 16));
const VIOLET = hex('#8B5CF6'),
  LAVENDER = hex('#C4B5FD'),
  MINT = hex('#68D391'),
  MIDNIGHT = hex('#0B1320');
const mix = (a, b, t) => a.map((x, i) => x + (b[i] - x) * t);
const clamp = (x) => Math.max(0, Math.min(1, x));

// Colour of one point. u, v go from -1 to 1 (v points down).
// gs scales the "G" down (maskable icons must keep it inside the safe zone).
function sample(u, v, rounded, gs) {
  if (rounded) {
    const k = 0.78,
      dx = Math.max(Math.abs(u) - k, 0),
      dy = Math.max(Math.abs(v) - k, 0);
    if (Math.hypot(dx, dy) > 1 - k) return null;
  }
  // background: solid midnight
  let c = MIDNIGHT;
  // the mark: three circles around the same centre (white, lavender, mint dot)
  const r = Math.hypot(u, v) * gs;
  if (Math.abs(r - 0.6) < 0.065) c = VIOLET;
  else if (Math.abs(r - 0.37) < 0.06) c = LAVENDER;
  else if (r < 0.15) c = MINT;
  return c;
}

function draw(size, rounded, gs) {
  const px = Buffer.alloc(size * size * 4),
    S = 4; // 4x4 samples per pixel for smooth edges
  for (let y = 0; y < size; y++)
    for (let x = 0; x < size; x++) {
      let r = 0,
        g = 0,
        b = 0,
        n = 0;
      for (let sy = 0; sy < S; sy++)
        for (let sx = 0; sx < S; sx++) {
          const u = ((x + (sx + 0.5) / S) / size) * 2 - 1,
            v = ((y + (sy + 0.5) / S) / size) * 2 - 1,
            c = sample(u, v, rounded, gs);
          if (c) {
            r += c[0];
            g += c[1];
            b += c[2];
            n++;
          }
        }
      const i = (y * size + x) * 4;
      if (n) {
        px[i] = r / n;
        px[i + 1] = g / n;
        px[i + 2] = b / n;
      }
      px[i + 3] = Math.round((n / (S * S)) * 255);
    }
  return png(size, px);
}

// Minimal PNG encoder
function png(size, rgba) {
  const raw = Buffer.alloc((size * 4 + 1) * size);
  for (let y = 0; y < size; y++) rgba.copy(raw, y * (size * 4 + 1) + 1, y * size * 4, (y + 1) * size * 4);
  const crcT = Array.from({ length: 256 }, (_, n) => {
    let c = n;
    for (let k = 0; k < 8; k++) c = c & 1 ? 0xedb88320 ^ (c >>> 1) : c >>> 1;
    return c >>> 0;
  });
  const crc = (buf) => {
    let c = 0xffffffff;
    for (const b of buf) c = crcT[(c ^ b) & 0xff] ^ (c >>> 8);
    return (c ^ 0xffffffff) >>> 0;
  };
  const chunk = (type, data) => {
    const len = Buffer.alloc(4);
    len.writeUInt32BE(data.length);
    const td = Buffer.concat([Buffer.from(type), data]);
    const c = Buffer.alloc(4);
    c.writeUInt32BE(crc(td));
    return Buffer.concat([len, td, c]);
  };
  const ihdr = Buffer.alloc(13);
  ihdr.writeUInt32BE(size, 0);
  ihdr.writeUInt32BE(size, 4);
  ihdr[8] = 8;
  ihdr[9] = 6; // RGBA
  return Buffer.concat([
    Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]),
    chunk('IHDR', ihdr),
    chunk('IDAT', zlib.deflateSync(raw, { level: 9 })),
    chunk('IEND', Buffer.alloc(0)),
  ]);
}

// [file, size, rounded corners, G scale]
const files = [
  ['icon-192.png', 192, true, 1],
  ['icon-512.png', 512, true, 1],
  ['maskable-512.png', 512, false, 1.45],
  ['apple-touch-icon.png', 180, false, 1.2],
  ['favicon-32.png', 32, true, 0.9],
];
for (const [name, size, rounded, gs] of files) {
  fs.writeFileSync(path.join(OUT, name), draw(size, rounded, gs));
  console.log('wrote icons/' + name);
}
