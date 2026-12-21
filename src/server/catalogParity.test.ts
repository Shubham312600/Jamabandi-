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

test('supportsNativeFetcher never implies verified_live and unknown Android status never maps to VERIFIED_LIVE', () => {
  for (const mod of PORTAL_MODULES) {
    if (mod.supportsNativeFetcher) {
      assert.notEqual(
        mod.capabilityStatus,
        'verified_live',
        `Native fetcher module ${mod.id} must not be marked verified_live without live E2E proof`,
      );
    }
  }

  const ktPath = path.resolve(process.cwd(), 'app/src/main/java/com/example/data/portal/PortalCatalog.kt');
  const ktSource = fs.readFileSync(ktPath, 'utf8');
  assert.match(
    ktSource,
    /else\s*->\s*ModuleCapabilityStatus\.NOT_TESTED/,
    'PortalCatalog.parseCapabilityStatus must fall back to NOT_TESTED for unknown values',
  );
});
