import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { test } from 'node:test';
import { PORTAL_MODULES } from '../data/catalog.ts';

interface ParsedKotlinModule {
  enumName: string;
  id: string;
  defaultUrl: string;
  supportsNativeFetcher: boolean;
  capabilityStatus: string;
  requiresCaptcha: boolean;
  requiresAuth: boolean;
  lastVerifiedAt: string | null;
  statusNote: string;
}

function parseKotlinCatalog(ktSource: string): {
  modules: ParsedKotlinModule[];
  catalogOrder: string[];
} {
  const enumPattern =
    /^\s+([A-Z_]+)\(\s*([\s\S]*?)^\s+\)[,;]/gm;
  const modules: ParsedKotlinModule[] = [];

  for (const match of ktSource.matchAll(enumPattern)) {
    const enumName = match[1];
    const body = match[2];
    const strField = (name: string) => {
      const m = body.match(new RegExp(`\\b${name}\\s*=\\s*"([^"]*)"`));
      return m ? m[1] : null;
    };
    const boolField = (name: string) => {
      const m = body.match(new RegExp(`\\b${name}\\s*=\\s*(true|false)`));
      return m ? m[1] === 'true' : null;
    };
    const capMatch = body.match(/\bcapabilityStatus\s*=\s*ModuleCapabilityStatus\.([A-Z_]+)/);
    const id = strField('id');
    const defaultUrl = strField('defaultUrl');
    const supportsNativeFetcher = boolField('supportsNativeFetcher');
    const requiresCaptcha = boolField('requiresCaptcha');
    const requiresAuth = boolField('requiresAuth');
    const lastVerifiedRaw = body.match(/\blastVerifiedAt\s*=\s*(null|"[^"]*")/);
    const statusNote = strField('statusNote');

    if (
      !id ||
      !defaultUrl ||
      supportsNativeFetcher === null ||
      !capMatch ||
      requiresCaptcha === null ||
      requiresAuth === null ||
      !lastVerifiedRaw ||
      !statusNote
    ) {
      throw new Error(`Incomplete Kotlin catalog entry for ${enumName}`);
    }

    const lastVerifiedAt =
      lastVerifiedRaw[1] === 'null' ? null : lastVerifiedRaw[1].slice(1, -1);

    modules.push({
      enumName,
      id,
      defaultUrl,
      supportsNativeFetcher,
      capabilityStatus: capMatch[1].toLowerCase(),
      requiresCaptcha,
      requiresAuth,
      lastVerifiedAt,
      statusNote,
    });
  }

  const orderBlock = ktSource.match(/val catalogModules:\s*List<PortalSection>\s*=\s*listOf\(([\s\S]*?)\)/);
  if (!orderBlock) {
    throw new Error('Could not locate catalogModules listOf(...) in PortalCatalog.kt');
  }
  const catalogOrder = orderBlock[1]
    .split(',')
    .map((item) => item.trim())
    .filter(Boolean);

  return { modules, catalogOrder };
}

test('Android PortalCatalog.kt stays in strict parity with TypeScript src/data/catalog.ts', () => {
  const ktPath = path.resolve(process.cwd(), 'app/src/main/java/com/example/data/portal/PortalCatalog.kt');
  const ktSource = fs.readFileSync(ktPath, 'utf8');
  const { modules: ktModules, catalogOrder } = parseKotlinCatalog(ktSource);

  const byEnum = new Map(ktModules.map((m) => [m.enumName, m]));
  const orderedKt = catalogOrder.map((name) => {
    const entry = byEnum.get(name);
    assert.ok(entry, `catalogModules references unknown enum entry ${name}`);
    return entry;
  });

  assert.equal(orderedKt.length, PORTAL_MODULES.length, 'Module count mismatch between TS and Android');

  for (let i = 0; i < PORTAL_MODULES.length; i += 1) {
    const ts = PORTAL_MODULES[i];
    const kt = orderedKt[i];
    assert.equal(kt.id, ts.id, `Order/ID mismatch at index ${i}`);
    assert.equal(kt.defaultUrl, ts.defaultUrl, `URL mismatch for ${ts.id}`);
    assert.equal(
      kt.supportsNativeFetcher,
      ts.supportsNativeFetcher,
      `supportsNativeFetcher mismatch for ${ts.id}`,
    );
    assert.equal(
      kt.capabilityStatus,
      ts.capabilityStatus,
      `capabilityStatus mismatch for ${ts.id}`,
    );
    assert.equal(
      kt.requiresCaptcha,
      ts.requiresCaptcha,
      `requiresCaptcha mismatch for ${ts.id}`,
    );
    assert.equal(
      kt.requiresAuth,
      ts.requiresAuth,
      `requiresAuth mismatch for ${ts.id}`,
    );
    assert.equal(
      kt.lastVerifiedAt,
      ts.lastVerifiedAt,
      `lastVerifiedAt mismatch for ${ts.id}`,
    );
    assert.equal(
      kt.statusNote,
      ts.statusNote ?? '',
      `statusNote mismatch for ${ts.id}`,
    );
  }
});

test('stamp_duty is offline_calculator, no module claims verified_live without E2E proof, and unknown Android status falls back to NOT_TESTED', () => {
  const stampDuty = PORTAL_MODULES.find((m) => m.id === 'stamp_duty');
  assert.ok(stampDuty, 'stamp_duty module must exist');
  assert.equal(stampDuty.capabilityStatus, 'offline_calculator');
  assert.equal(stampDuty.lastVerifiedAt, null);

  for (const mod of PORTAL_MODULES) {
    assert.notEqual(
      mod.capabilityStatus,
      'verified_live',
      `Module ${mod.id} must not be marked verified_live without documented live E2E proof`,
    );
  }

  const ktPath = path.resolve(process.cwd(), 'app/src/main/java/com/example/data/portal/PortalCatalog.kt');
  const ktSource = fs.readFileSync(ktPath, 'utf8');
  assert.match(
    ktSource,
    /else\s*->\s*ModuleCapabilityStatus\.NOT_TESTED/,
    'PortalCatalog.parseCapabilityStatus must fall back to NOT_TESTED for unknown values',
  );
  assert.match(
    ktSource,
    /"offline_calculator"\s*->\s*ModuleCapabilityStatus\.OFFLINE_CALCULATOR/,
    'PortalCatalog.parseCapabilityStatus must map offline_calculator accurately',
  );
});

test('every Kotlin strings.<prop> reference is defined in AppStrings, EnglishStrings, and HindiStrings', () => {
  const appStringsPath = path.resolve(process.cwd(), 'app/src/main/java/com/example/i18n/AppStrings.kt');
  const src = fs.readFileSync(appStringsPath, 'utf8');

  const clsMatch = src.match(/(?:data )?class AppStrings\([\s\S]*?\{([\s\S]*?)\n\}/);
  assert.ok(clsMatch, 'Could not locate class AppStrings');
  const declared = [...clsMatch[1].matchAll(/\bval\s+(\w+)\s*:/g)].map((m) => m[1]);
  const declaredSet = new Set(declared);

  const enMatch = src.match(/private val EnglishStrings = AppStrings\([\s\S]*?buildMap<String,\s*Any>\s*\{([\s\S]*?)\n\s*\}\n\)/);
  const hiMatch = src.match(/private val HindiStrings = AppStrings\([\s\S]*?buildMap<String,\s*Any>\s*\{([\s\S]*?)\n\s*\}\n\)/);
  assert.ok(enMatch && hiMatch, 'EnglishStrings and HindiStrings must both exist');
  const enKeys = new Set([...enMatch[1].matchAll(/\bput\(\s*"(\w+)"/g)].map((m) => m[1]));
  const hiKeys = new Set([...hiMatch[1].matchAll(/\bput\(\s*"(\w+)"/g)].map((m) => m[1]));

  for (const prop of declared) {
    assert.ok(enKeys.has(prop), `EnglishStrings missing property ${prop}`);
    assert.ok(hiKeys.has(prop), `HindiStrings missing property ${prop}`);
  }
  assert.ok(declaredSet.has('sessionCookieActiveLabel'));
  assert.ok(declaredSet.has('sessionCookieNoneLabel'));
  assert.ok(declaredSet.has('capabilityOfflineCalculatorLabel'));

  const walkKt = (dir: string): string[] =>
    fs.readdirSync(dir, { withFileTypes: true }).flatMap((entry) => {
      const full = path.join(dir, entry.name);
      if (entry.isDirectory()) return walkKt(full);
      return entry.name.endsWith('.kt') ? [full] : [];
    });

  const ktFiles = walkKt(path.resolve(process.cwd(), 'app/src'));
  const missing: string[] = [];
  for (const file of ktFiles) {
    const content = fs.readFileSync(file, 'utf8');
    const lines = content.split('\n');
    for (let i = 0; i < lines.length; i += 1) {
      for (const m of lines[i].matchAll(/\b(?:strings|en|hi)\.([a-zA-Z_]\w*)/g)) {
        if (!declaredSet.has(m[1])) {
          missing.push(`${path.relative(process.cwd(), file)}:${i + 1} -> ${m[0]}`);
        }
      }
    }
  }
  assert.deepEqual(missing, [], `Unresolved AppStrings references found:\n${missing.join('\n')}`);
});
