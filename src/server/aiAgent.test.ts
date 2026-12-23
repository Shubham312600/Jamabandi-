import assert from 'node:assert/strict';
import test from 'node:test';
import {
  continueAiToolTurn,
  extractNakalDocument,
  getAiStatus,
  resetPendingTurnsForTest,
  runAiChatTurn,
  sanitizeModelId,
  verifyAiAuthHeader,
  type InteractionsClientLike,
} from './aiAgent.ts';
import { JAMABANDI_TOOL_REGISTRY, validateToolArguments } from './aiTools.ts';

test('tool registry contains allowlisted tools and rejects unknown tools', () => {
  assert.ok(JAMABANDI_TOOL_REGISTRY.length >= 30);
  const bad = validateToolArguments('exec_shell_command', { cmd: 'rm -rf /' });
  assert.equal(bad.ok, false);
  assert.match(bad.error ?? '', /allowlist/i);

  const missingReq = validateToolArguments('estimate_stamp_duty', { locality: 'urban' });
  assert.equal(missingReq.ok, false);

  const valid = validateToolArguments('estimate_stamp_duty', {
    locality: 'urban',
    category: 'female',
    propertyValue: '5000000',
    injectedExtra: 'drop_me',
  });
  assert.equal(valid.ok, true);
  assert.equal('injectedExtra' in valid.args, false);
});

test('verifyAiAuthHeader fails closed when AI_REQUIRE_AUTH=true', () => {
  const prevReq = process.env.AI_REQUIRE_AUTH;
  const prevTok = process.env.AI_AUTH_TOKEN;
  try {
    process.env.AI_REQUIRE_AUTH = 'true';
    delete process.env.AI_AUTH_TOKEN;
    assert.equal(verifyAiAuthHeader('Bearer anything'), false);

    process.env.AI_AUTH_TOKEN = 'secret-test-token';
    assert.equal(verifyAiAuthHeader(undefined), false);
    assert.equal(verifyAiAuthHeader('Bearer wrong-token'), false);
    assert.equal(verifyAiAuthHeader('Bearer secret-test-token'), true);

    process.env.AI_REQUIRE_AUTH = 'false';
    assert.equal(verifyAiAuthHeader(undefined), true);
  } finally {
    if (prevReq === undefined) delete process.env.AI_REQUIRE_AUTH;
    else process.env.AI_REQUIRE_AUTH = prevReq;
    if (prevTok === undefined) delete process.env.AI_AUTH_TOKEN;
    else process.env.AI_AUTH_TOKEN = prevTok;
  }
});

test('runAiChatTurn fails honestly when GEMINI_API_KEY is missing (no fake reply)', async () => {
  const prevKey = process.env.GEMINI_API_KEY;
  try {
    delete process.env.GEMINI_API_KEY;
    const status = getAiStatus();
    assert.equal(status.available, false);
    const res = await runAiChatTurn({ message: 'Hello' });
    assert.equal(res.ok, false);
    assert.equal(res.errorCode, 'AI_KEY_MISSING');
    assert.equal(res.reply, undefined);
  } finally {
    if (prevKey === undefined) delete process.env.GEMINI_API_KEY;
    else process.env.GEMINI_API_KEY = prevKey;
  }
});

test('runAiChatTurn + continueAiToolTurn enforce single-use turn token and allowlist', async () => {
  resetPendingTurnsForTest();
  let callCount = 0;
  const mockClient: InteractionsClientLike = {
    interactions: {
      create: async () => {
        callCount += 1;
        if (callCount === 1) {
          return {
            output_text: '',
            steps: [
              {
                type: 'function_call',
                id: 'call_abc123',
                name: 'estimate_stamp_duty',
                arguments: { locality: 'urban', category: 'female', propertyValue: '5000000' },
              },
              {
                type: 'function_call',
                id: 'call_evil',
                name: 'execute_sql',
                arguments: { query: 'SELECT * FROM secrets' },
              },
            ],
          };
        }
        return {
          output_text: 'Estimated reference duty is ready above.',
          steps: [],
        };
      },
    },
  };

  const turn1 = await runAiChatTurn({ message: 'Stamp duty for 50L urban female' }, mockClient);
  assert.equal(turn1.ok, true);
  assert.equal(turn1.pendingToolCalls?.length, 1); // evil tool blocked
  assert.equal(turn1.pendingToolCalls?.[0].name, 'estimate_stamp_duty');
  assert.ok(turn1.turnStateToken);

  const turn2 = await continueAiToolTurn(
    {
      turnStateToken: turn1.turnStateToken,
      toolResults: [
        {
          callId: 'call_abc123',
          ok: true,
          tool: 'estimate_stamp_duty',
          summary: 'Duty ₹2,50,000',
          requiresUserAction: false,
          errorCode: null,
        },
      ],
    },
    mockClient,
  );
  assert.equal(turn2.ok, true);
  assert.equal(turn2.reply, 'Estimated reference duty is ready above.');

  // Replay with the same turn token must fail cleanly
  const replay = await continueAiToolTurn(
    {
      turnStateToken: turn1.turnStateToken,
      toolResults: [
        {
          callId: 'call_abc123',
          ok: true,
          tool: 'estimate_stamp_duty',
          summary: 'Duty ₹2,50,000',
          requiresUserAction: false,
          errorCode: null,
        },
      ],
    },
    mockClient,
  );
  assert.equal(replay.ok, false);
  assert.equal(replay.errorCode, 'TURN_STATE_EXPIRED');
});

test('extractNakalDocument marks output as needs_user_review with warning', async () => {
  const mockClient: InteractionsClientLike = {
    interactions: {
      create: async () => ({
        output_text: JSON.stringify({
          district: 'Palwal',
          tehsil: 'Palwal',
          village: 'TestVillage',
          jamabandiYear: '2021-2022',
          khewat: '101',
          khatauni: '102',
          owners: [{ rawOwnerText: 'Owner X', shareFraction: '1/2', confidence: 'high' }],
          khasraRows: [{ khasraNumber: '12//4', areaValue: '8', areaUnit: 'kanal', confidence: 'medium' }],
          mutationEntries: [],
          girdawariEntries: [],
          warnings: [],
          unclearRegions: ['Bottom right stamp blurry'],
        }),
      }),
    },
  };

  const res = await extractNakalDocument(
    {
      attachment: {
        id: 'doc1',
        name: 'nakal.pdf',
        mimeType: 'application/pdf',
        sizeBytes: 10,
        base64Data: Buffer.from('%PDF-1.4').toString('base64'),
      },
    },
    mockClient,
  );
  assert.equal(res.ok, true);
  assert.equal(res.document?.extraction.reviewStatus, 'needs_user_review');
  assert.equal(res.document?.owners.length, 1);
  assert.equal(res.document?.unclearRegions[0], 'Bottom right stamp blurry');
  assert.ok(res.document?.warnings.some((w) => w.includes('AI-extracted draft')));
});

test('sanitizeModelId allowlists gemini-helium and gemini-3.5-flash-lite and configures minimal thinking for flash lite', async () => {
  assert.equal(sanitizeModelId('gemini-3.5-flash-lite'), 'gemini-3.5-flash-lite');
  assert.equal(sanitizeModelId('gemini-helium'), 'gemini-helium');
  assert.equal(sanitizeModelId('gemini-1.5-flash'), 'gemini-helium');
  assert.equal(sanitizeModelId('unknown-model'), 'gemini-helium');

  const status = getAiStatus();
  assert.ok(status.availableModels?.some((m) => m.id === 'gemini-3.5-flash-lite'));

  let seenParams: Record<string, unknown> | null = null;
  const mockClient: InteractionsClientLike = {
    interactions: {
      create: async (params) => {
        seenParams = params;
        return { output_text: 'Fast flash-lite response.', steps: [] };
      },
    },
  };

  const turn = await runAiChatTurn(
    { message: 'What is Khewat?', model: 'gemini-3.5-flash-lite', persona: 'simple_citizen' },
    mockClient,
  );
  assert.equal(turn.ok, true);
  assert.equal(turn.model, 'gemini-3.5-flash-lite');
  assert.equal(seenParams?.['model'], 'gemini-3.5-flash-lite');
  const genCfg = seenParams?.['generation_config'] as { thinking_level?: string } | undefined;
  assert.equal(genCfg?.thinking_level, 'minimal');
});
