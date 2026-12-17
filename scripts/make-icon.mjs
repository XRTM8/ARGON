#!/usr/bin/env node
import { existsSync, mkdirSync, rmSync, writeFileSync } from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { execFileSync } from 'node:child_process';
import sharp from 'sharp';
import { generateAndroidIcons } from './make-android-icon.mjs';

const root = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..');
const scratchDir = path.join(root, '.icon-build-tmp');
mkdirSync(scratchDir, { recursive: true });

const sharedDefs = `
  <defs>
    <linearGradient id="bg" x1="128" y1="64" x2="896" y2="960" gradientUnits="userSpaceOnUse">
      <stop offset="0%" stop-color="#0B0C10"/>
      <stop offset="100%" stop-color="#000000"/>
    </linearGradient>
    <linearGradient id="stroke" x1="64" y1="64" x2="960" y2="960" gradientUnits="userSpaceOnUse">
      <stop offset="0%" stop-color="#FFFFFF" stop-opacity="0.22"/>
      <stop offset="50%" stop-color="#FFFFFF" stop-opacity="0.09"/>
      <stop offset="100%" stop-color="#FFFFFF" stop-opacity="0.04"/>
    </linearGradient>
  </defs>`;

// Phone icon geometry (from android/app/src/main/res/drawable/ic_launcher_foreground.xml)
// Scaled cleanly from 108x108 (center 54,54) into 1024x1024 (center 512,512)
const emblemPaths = `
  <g transform="translate(512, 512) scale(10.8) translate(-54, -54)">
    <circle cx="54" cy="54" r="32" fill="none" stroke="#2E323C" stroke-width="2.4"/>
    <path d="M54,32 L73,73 L64.5,73 L54,49 L43.5,73 L35,73 Z" fill="#FFFFFF"/>
    <path d="M52,55 L56,55 L56,66 L60.5,66 L54,74 L47.5,66 L52,66 Z" fill="#E0E0E0"/>
  </g>`;

const appIconSvg = `<svg xmlns="http://www.w3.org/2000/svg" width="1024" height="1024" viewBox="0 0 1024 1024" fill="none">
  ${sharedDefs}
  <rect x="48" y="48" width="928" height="928" rx="224" fill="url(#bg)"/>
  <rect x="52" y="52" width="920" height="920" rx="220" stroke="url(#stroke)" stroke-width="10"/>
  ${emblemPaths}
</svg>`;

const fullCanvasIconSvg = `<svg xmlns="http://www.w3.org/2000/svg" width="1024" height="1024" viewBox="0 0 1024 1024" fill="none">
  ${sharedDefs}
  <rect width="1024" height="1024" fill="url(#bg)"/>
  ${emblemPaths}
</svg>`;

const appIconPng = path.join(root, 'app-icon.png');
const iosMasterPng = path.join(scratchDir, 'ios-master.png');

writeFileSync(appIconPng, await sharp(Buffer.from(appIconSvg)).png().toBuffer());
writeFileSync(iosMasterPng, await sharp(Buffer.from(fullCanvasIconSvg)).png().toBuffer());

const manifestPath = path.join(scratchDir, 'icon-manifest.json');
writeFileSync(
  manifestPath,
  JSON.stringify(
    {
      default: appIconPng,
      bg_color: '#070204'
    },
    null,
    2
  )
);

console.log('Generating Tauri platform icons via @tauri-apps/cli...');
const tauriCli = path.join(root, 'node_modules', '@tauri-apps', 'cli', 'tauri.js');
execFileSync(process.execPath, [tauriCli, 'icon', manifestPath], { stdio: 'inherit', cwd: root });

// Generate flat iOS icons cleanly without double-squircle clipping
const iosDir = path.join(root, 'src-tauri', 'icons', 'ios');
if (existsSync(iosDir)) {
  const iosSizes = [
    ['AppIcon-20x20@1x.png', 20],
    ['AppIcon-20x20@2x-1.png', 40],
    ['AppIcon-20x20@2x.png', 40],
    ['AppIcon-20x20@3x.png', 60],
    ['AppIcon-29x29@1x.png', 29],
    ['AppIcon-29x29@2x-1.png', 58],
    ['AppIcon-29x29@2x.png', 58],
    ['AppIcon-29x29@3x.png', 87],
    ['AppIcon-40x40@1x.png', 40],
    ['AppIcon-40x40@2x-1.png', 80],
    ['AppIcon-40x40@2x.png', 80],
    ['AppIcon-40x40@3x.png', 120],
    ['AppIcon-60x60@2x.png', 120],
    ['AppIcon-60x60@3x.png', 180],
    ['AppIcon-76x76@1x.png', 76],
    ['AppIcon-76x76@2x.png', 152],
    ['AppIcon-83.5x83.5@2x.png', 167],
    ['AppIcon-512@2x.png', 1024]
  ];
  for (const [name, size] of iosSizes) {
    const buf = await sharp(iosMasterPng).resize(size, size).png().toBuffer();
    writeFileSync(path.join(iosDir, name), buf);
  }
}

// Generate Browser Extension icons (16, 48, 128)
const extIconDir = path.join(root, 'browser-extension', 'icons');
mkdirSync(extIconDir, { recursive: true });
for (const size of [16, 48, 128]) {
  const buf = await sharp(appIconPng).resize(size, size, { kernel: sharp.kernel.lanczos3 }).png().toBuffer();
  writeFileSync(path.join(extIconDir, `icon${size}.png`), buf);
}

await generateAndroidIcons();

rmSync(scratchDir, { recursive: true, force: true });
console.log('All Obsidian Crimson Prism ARGON icons generated and synced cleanly.');
