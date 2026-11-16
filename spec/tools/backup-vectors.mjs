// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Joshua Varghese Thomji
//
// Reference writer and reader for the backup format (../backup-format.md).
//   node backup-vectors.mjs generate   writes ../test-vectors/backup.json (new random salts and nonces)
//   node backup-vectors.mjs verify     checks every case in ../test-vectors/backup.json
// Needs Node 24.7+ (built-in Argon2id).
import crypto from 'node:crypto';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const here = path.dirname(fileURLToPath(import.meta.url));
const vectorsPath = path.join(here, '..', 'test-vectors', 'backup.json');

const MAGIC = Buffer.from('ANOIKOBK', 'ascii');
const HEADER_LEN = 48;
const DEFAULTS = { memory: 65536, iterations: 3, parallelism: 1 };
const LIMITS = { memory: [8192, 1048576], iterations: [1, 10], parallelism: [1, 8], maxFile: 64 * 1024 * 1024 };

const passphraseBytes = (p) => Buffer.from(p.normalize('NFC'), 'utf8');

function deriveKey(passphrase, salt, { memory, iterations, parallelism }) {
  return crypto.argon2Sync('argon2id', {
    message: passphraseBytes(passphrase), nonce: salt,
    memory, passes: iterations, parallelism, tagLength: 32,
  });
}

export function writeBackup(payload, passphrase, params = DEFAULTS, salt = crypto.randomBytes(16), nonce = crypto.randomBytes(12)) {
  const header = Buffer.alloc(HEADER_LEN);
  MAGIC.copy(header, 0);
  header.writeUInt8(1, 8);                 // format version
  header.writeUInt8(1, 9);                 // KDF: Argon2id v1.3
  header.writeUInt32BE(params.memory, 10);
  header.writeUInt32BE(params.iterations, 14);
  header.writeUInt8(params.parallelism, 18);
  salt.copy(header, 19);
  header.writeUInt8(1, 35);                // cipher: AES-256-GCM
  nonce.copy(header, 36);
  const key = deriveKey(passphrase, salt, params);
  const cipher = crypto.createCipheriv('aes-256-gcm', key, nonce);
  cipher.setAAD(header);
  const body = Buffer.concat([cipher.update(Buffer.from(JSON.stringify(payload), 'utf8')), cipher.final(), cipher.getAuthTag()]);
  return Buffer.concat([header, body]);
}

// Returns { result: 'ok', payload } or { result: <error code> }.
export function readBackup(file, passphrase) {
  if (file.length < 64 || file.length > LIMITS.maxFile || !file.subarray(0, 8).equals(MAGIC)) return { result: 'not_a_backup' };
  if (file.readUInt8(8) !== 1) return { result: 'newer_version' };
  const memory = file.readUInt32BE(10), iterations = file.readUInt32BE(14), parallelism = file.readUInt8(18);
  const within = (v, [lo, hi]) => v >= lo && v <= hi;
  if (file.readUInt8(9) !== 1 || file.readUInt8(35) !== 1 ||
      !within(memory, LIMITS.memory) || !within(iterations, LIMITS.iterations) || !within(parallelism, LIMITS.parallelism)) {
    return { result: 'unsupported' };
  }
  const header = file.subarray(0, HEADER_LEN);
  const key = deriveKey(passphrase, file.subarray(19, 35), { memory, iterations, parallelism });
  let plain;
  try {
    const decipher = crypto.createDecipheriv('aes-256-gcm', key, file.subarray(36, 48));
    decipher.setAAD(header);
    decipher.setAuthTag(file.subarray(file.length - 16));
    plain = Buffer.concat([decipher.update(file.subarray(HEADER_LEN, file.length - 16)), decipher.final()]);
  } catch {
    return { result: 'decrypt_failed' };
  }
  try {
    const payload = JSON.parse(plain.toString('utf8'));
    if (payload.format !== 'anoiko-backup') return { result: 'damaged' };
    return { result: 'ok', payload };
  } catch {
    return { result: 'damaged' };
  }
}

const samplePayload = {
  format: 'anoiko-backup',
  formatVersion: 1,
  exportedAt: '2026-11-16T10:15:00.000Z',
  app: 'reference 1',
  events: [
    { id: '0192a1b0-0000-7000-8000-000000000001', v: 1, type: 'HabitCreated', habitId: '6f1c2a9e-3b4d-4e8f-9a1b-2c3d4e5f6a7b', occurredAt: '2026-09-29T21:40:00.000Z', recordedAt: '2026-09-29T21:40:00.000Z', tz: 'Europe/Amsterdam', deviceId: 'a7d3e1f0-5c2b-4a9e-8d7f-1b2c3d4e5f60', payload: { kind: 'other', label: 'Late-night gaming' } },
    { id: '0192a1b0-0000-7000-8000-000000000002', v: 1, type: 'StreakStarted', habitId: '6f1c2a9e-3b4d-4e8f-9a1b-2c3d4e5f6a7b', occurredAt: '2026-09-29T21:40:00.000Z', recordedAt: '2026-09-29T21:40:00.000Z', tz: 'Europe/Amsterdam', deviceId: 'a7d3e1f0-5c2b-4a9e-8d7f-1b2c3d4e5f60', payload: {} },
    { id: '0192a1b0-0000-7000-8000-000000000003', v: 1, type: 'ReasonsSet', habitId: '6f1c2a9e-3b4d-4e8f-9a1b-2c3d4e5f6a7b', occurredAt: '2026-09-29T21:41:00.000Z', recordedAt: '2026-09-29T21:41:00.000Z', tz: 'Europe/Amsterdam', deviceId: 'a7d3e1f0-5c2b-4a9e-8d7f-1b2c3d4e5f60', payload: { reasons: [{ preset: 'present_for_loved_ones' }, { text: 'Ανοικοδομώ' }] } },
    { id: '0192a1b0-0000-7000-8000-000000000004', v: 1, type: 'UrgeLogged', habitId: '6f1c2a9e-3b4d-4e8f-9a1b-2c3d4e5f6a7b', occurredAt: '2026-11-14T22:40:00.000Z', recordedAt: '2026-11-14T22:41:30.000Z', tz: 'Europe/Amsterdam', deviceId: 'a7d3e1f0-5c2b-4a9e-8d7f-1b2c3d4e5f60', payload: { strength: 4, triggers: ['late_night', 'phone_in_bed'], customTrigger: null, outcome: 'held', note: null } },
  ],
};

function generate() {
  const ascii = 'correct horse battery staple';
  const greekNfc = 'Ανοικοδομώ μια πόλη';
  const greekNfd = greekNfc.normalize('NFD');
  const valid = writeBackup(samplePayload, ascii);
  const unicode = writeBackup(samplePayload, greekNfc);

  const tampered = Buffer.from(valid);
  tampered.writeUInt32BE(2, 14); // lower the Argon2id iterations in the header

  const newer = Buffer.from(valid);
  newer.writeUInt8(2, 8);

  const notBackup = Buffer.from(valid);
  notBackup.write('NOTANOIK', 0, 'ascii');

  const hostile = Buffer.from(valid);
  hostile.writeUInt32BE(4 * 1024 * 1024, 10); // 4 GiB of Argon2id memory

  const cases = [
    { name: 'valid file, ASCII passphrase', passphrase: ascii, file: valid, expected: { result: 'ok', payload: samplePayload } },
    { name: 'valid file, Greek passphrase typed in decomposed form (must normalize to NFC)', passphrase: greekNfd, file: unicode, expected: { result: 'ok', payload: samplePayload } },
    { name: 'wrong passphrase', passphrase: 'correct horse battery stapler', file: valid, expected: { result: 'decrypt_failed' } },
    { name: 'header tampered (Argon2id iterations lowered)', passphrase: ascii, file: tampered, expected: { result: 'decrypt_failed' } },
    { name: 'made by a newer format version', passphrase: ascii, file: newer, expected: { result: 'newer_version' } },
    { name: 'not an Anoiko backup', passphrase: ascii, file: notBackup, expected: { result: 'not_a_backup' } },
    { name: 'hostile Argon2id memory setting', passphrase: ascii, file: hostile, expected: { result: 'unsupported' } },
  ].map((c) => ({ name: c.name, passphrase: c.passphrase, fileBase64: c.file.toString('base64'), expected: c.expected }));

  const doc = {
    version: 1,
    note: 'Backup format cases (see ../backup-format.md). Decode fileBase64, open it with the passphrase exactly as given (normalizing to NFC is part of the test), and check the result. Result codes: ok, not_a_backup, newer_version, unsupported, decrypt_failed, damaged. For ok, the decrypted payload must equal expected.payload. Generated by ../tools/backup-vectors.mjs.',
    cases,
  };
  fs.writeFileSync(vectorsPath, JSON.stringify(doc, null, 2) + '\n');
  console.log(`wrote ${cases.length} cases to ${path.relative(process.cwd(), vectorsPath)}`);
}

function verify() {
  const doc = JSON.parse(fs.readFileSync(vectorsPath, 'utf8'));
  let failures = 0;
  for (const c of doc.cases) {
    const got = readBackup(Buffer.from(c.fileBase64, 'base64'), c.passphrase);
    const pass = JSON.stringify(got) === JSON.stringify(c.expected);
    if (!pass) failures++;
    console.log(`${pass ? 'PASS' : 'FAIL'}  ${c.name}${pass ? '' : `  got ${got.result}`}`);
  }
  process.exit(failures ? 1 : 0);
}

const mode = process.argv[2];
if (mode === 'generate') generate();
else if (mode === 'verify') verify();
else { console.error('usage: node backup-vectors.mjs generate|verify'); process.exit(2); }
