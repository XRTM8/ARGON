#!/usr/bin/env node
/**
 * Atomically bumps ARGON versions.
 * Usage:
 *   node scripts/bump-version.mjs --android 3.2.5   (Android-only independent bump)
 *   node scripts/bump-version.mjs 3.2.5             (Full monorepo bump)
 */
import { readFileSync, writeFileSync } from 'node:fs';
import { execFileSync } from 'node:child_process';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const root = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..');
const rawArgs = process.argv.slice(2);
const androidOnly = rawArgs.includes('--android');
const nextVersion = rawArgs.find((a) => !a.startsWith('--'))?.trim();

if (!nextVersion || !/^\d+\.\d+\.\d+$/.test(nextVersion)) {
  console.error('Usage: node scripts/bump-version.mjs [--android] <major.minor.patch>');
  process.exit(1);
}

const [maj, min, pat] = nextVersion.split('.').map(Number);
const androidVersionCode = maj * 1000000 + min * 10000 + pat * 100;

function updateFile(relPath, replacer) {
  const fullPath = path.join(root, relPath);
  const original = readFileSync(fullPath, 'utf8');
  const updated = replacer(original);
  if (updated === original) {
    console.warn(`unchanged: ${relPath}`);
    return;
  }
  writeFileSync(fullPath, updated, 'utf8');
  console.log(`updated: ${relPath}`);
}

function updateJsonVersion(relPath) {
  updateFile(relPath, (raw) => raw.replace(/"version":\s*"[^"]+"/, `"version": "${nextVersion}"`));
}

if (!androidOnly) {
  updateJsonVersion('package.json');
  updateJsonVersion('browser-extension/manifest.json');
  updateJsonVersion('browser-extension/manifest.firefox.json');
  updateJsonVersion('src-tauri/tauri.conf.json');

  updateFile('src-tauri/Cargo.toml', (raw) =>
    raw.replace(/(^\[package\][\s\S]*?^\s*version\s*=\s*)"[^"]+"/m, `$1"${nextVersion}"`)
  );

  updateFile('src-tauri/Cargo.lock', (raw) =>
    raw.replace(/(name\s*=\s*"otium_downloader"\r?\nversion\s*=\s*)"[^"]+"/, `$1"${nextVersion}"`)
  );

  updateFile('src/components/Header.tsx', (raw) =>
    raw.replace(/CURRENT_VERSION\s*=\s*'[^']+'/, `CURRENT_VERSION = '${nextVersion}'`)
  );
}

updateFile('android/version.json', () =>
  JSON.stringify({ version: nextVersion, versionCode: androidVersionCode }, null, 2) + '\n'
);

updateFile('android/app/build.gradle.kts', (raw) =>
  raw
    .replace(/(ARGON_ANDROID_VERSION_NAME[\s\S]*?\?:\s*)"[^"]+"/, `$1"${nextVersion}"`)
    .replace(/(ARGON_ANDROID_VERSION_CODE[\s\S]*?\?:\s*)\d+/, `$1${androidVersionCode}`)
);

updateFile('android/app/src/main/java/com/argon/mobile/EngineHolder.kt', (raw) =>
  raw.replace(/(val appVersion:\s*String\s*=\s*)"[^"]+"/, `$1"${nextVersion}"`)
);

const checkArgs = androidOnly ? [`android-v${nextVersion}`] : [];
execFileSync(process.execPath, [path.join(root, 'scripts', 'check-version.mjs'), ...checkArgs], { stdio: 'inherit' });
