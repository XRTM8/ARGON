#!/usr/bin/env node
import { mkdir, writeFile } from 'node:fs/promises';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import sharp from 'sharp';

const root = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..');
const densities = [
  ['mdpi', 1], ['hdpi', 1.5], ['xhdpi', 2], ['xxhdpi', 3], ['xxxhdpi', 4]
];

// 1. Android Adaptive Background Layer (108dp x 108dp) — neutral obsidian
const background = `
  <rect width="108" height="108" fill="#0B0B0B"/>
  <circle cx="54" cy="54" r="36" fill="#131313" stroke="#242424" stroke-width="1"/>`;

// 2. Android Adaptive Foreground Layer (108dp x 108dp)
const foreground = `
  <g transform="translate(54, 54) scale(0.86) translate(-54, -54)">
    <circle cx="54" cy="54" r="32" fill="none" stroke="#242424" stroke-width="2.4"/>
    <path d="M54,32 L73,73 L64.5,73 L54,49 L43.5,73 L35,73 Z" fill="#F2F2F0"/>
    <path d="M52,55 L56,55 L56,66 L60.5,66 L54,74 L47.5,66 L52,66 Z" fill="#9A9A9A"/>
  </g>`;

// 3. Android 13+ Material You Monochrome Layer
const monochrome = `
  <g transform="translate(54, 54) scale(0.86) translate(-54, -54)">
    <path d="M54,32 L73,73 L64.5,73 L54,49 L43.5,73 L35,73 Z" fill="#FFFFFF"/>
    <path d="M52,55 L56,55 L56,66 L60.5,66 L54,74 L47.5,66 L52,66 Z" fill="#FFFFFF" opacity="0.72"/>
  </g>`;

// 4. Legacy Launcher Icons (Square/Squircle & Round)
const legacySquare = `
  <defs>
    <clipPath id="squircle">
      <rect x="18" y="18" width="72" height="72" rx="17"/>
    </clipPath>
  </defs>
  <g clip-path="url(#squircle)">
    ${background}
    ${foreground}
    <rect x="18.5" y="18.5" width="71" height="71" rx="16.5" stroke="#242424" stroke-width="1.2" fill="none"/>
  </g>`;

const legacyRound = `
  <defs>
    <clipPath id="circle">
      <circle cx="54" cy="54" r="36"/>
    </clipPath>
  </defs>
  <g clip-path="url(#circle)">
    ${background}
    ${foreground}
    <circle cx="54" cy="54" r="35.5" stroke="#242424" stroke-width="1.2" fill="none"/>
  </g>`;

const adaptive = `<?xml version="1.0" encoding="utf-8"?>
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
  <foreground android:drawable="@mipmap/ic_launcher_foreground"/>
  <background android:drawable="@mipmap/ic_launcher_background"/>
  <monochrome android:drawable="@mipmap/ic_launcher_monochrome"/>
</adaptive-icon>
`;

const destinations = [
  path.join(root, 'src-tauri', 'icons', 'android'),
  path.join(root, 'src-tauri', 'gen', 'android', 'app', 'src', 'main', 'res')
];

function render(size, viewBox, contents) {
  return sharp(Buffer.from(`<svg xmlns="http://www.w3.org/2000/svg" width="${size}" height="${size}" viewBox="${viewBox}">${contents}</svg>`)).png().toBuffer();
}

async function writeResource(folder, filename, bytes) {
  await Promise.all(destinations.map(async (res) => {
    const destination = path.join(res, folder);
    await mkdir(destination, { recursive: true });
    await writeFile(path.join(destination, filename), bytes);
  }));
}

export async function generateAndroidIcons() {
  for (const [density, scale] of densities) {
    const folder = `mipmap-${density}`;
    const resources = [
      ['ic_launcher_background.png', 108 * scale, '0 0 108 108', background],
      ['ic_launcher_foreground.png', 108 * scale, '0 0 108 108', foreground],
      ['ic_launcher_monochrome.png', 108 * scale, '0 0 108 108', monochrome],
      ['ic_launcher.png', 48 * scale, '18 18 72 72', legacySquare],
      ['ic_launcher_round.png', 48 * scale, '18 18 72 72', legacyRound]
    ];
    for (const [name, size, viewport, contents] of resources) {
      await writeResource(folder, name, await render(size, viewport, contents));
    }
  }
  await writeResource('mipmap-anydpi-v26', 'ic_launcher.xml', adaptive);
  await writeResource('mipmap-anydpi-v26', 'ic_launcher_round.xml', adaptive);
}

if (process.argv[1] && path.resolve(process.argv[1]) === fileURLToPath(import.meta.url)) {
  await generateAndroidIcons();
  console.log('Android adaptive, legacy, and monochrome icons regenerated successfully.');
}
