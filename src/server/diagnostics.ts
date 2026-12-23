import crypto from 'node:crypto';
import dns from 'node:dns';
import https from 'node:https';
import net from 'node:net';
import tls from 'node:tls';
import type {
  DiagnosticStageName,
  DiagnosticStageResult,
  PortalDiagnosticsReport,
  PortalErrorCode,
} from '../shared/types.ts';

export function createCorrelationId(): string {
  return crypto.randomUUID().replace(/-/g, '').slice(0, 12);
}

/**
 * Logs ONLY sanitized diagnostic metadata (no cookies, auth headers, CAPTCHA answers, or record payloads).
 */
export function logPortalDiagnostic(entry: {
  correlationId: string;
  moduleId?: string | null;
  stage: DiagnosticStageName;
  host: string;
  durationMs?: number | null;
  httpStatus?: number | null;
  errorCode?: PortalErrorCode | null;
  attempt?: number | null;
  source?: 'live' | 'stale_cache' | 'diagnostics';
}): void {
  const safeHost = entry.host.replace(/[^a-zA-Z0-9.-]/g, '').slice(0, 80) || 'unknown';
  const line = {
    ts: new Date().toISOString(),
    cid: entry.correlationId,
    mod: entry.moduleId ?? 'portal',
    stage: entry.stage,
    host: safeHost,
    ms: entry.durationMs ?? null,
    status: entry.httpStatus ?? null,
    code: entry.errorCode ?? null,
    attempt: entry.attempt ?? null,
    src: entry.source ?? 'live',
  };
  console.info('[portal-diag]', JSON.stringify(line));
}

export interface ClassifiedPortalError {
  code: PortalErrorCode;
  stage: DiagnosticStageName;
  explanation: string;
  retryable: boolean;
}

/**
 * Checks whether an IPv4 or IPv6 literal belongs to loopback, private, link-local,
 * unspecified, multicast, or cloud-metadata address ranges.
 */
export function isPrivateOrReservedIp(rawIp: string): boolean {
  let ip = rawIp.trim().toLowerCase();
  if (ip.startsWith('[') && ip.endsWith(']')) {
    ip = ip.slice(1, -1);
  }
  const zoneIdx = ip.indexOf('%');
  if (zoneIdx >= 0) {
    ip = ip.slice(0, zoneIdx);
  }
  // Unwrap IPv4-mapped IPv6 addresses like ::ffff:127.0.0.1
  if (ip.startsWith('::ffff:')) {
    const mapped = ip.slice('::ffff:'.length);
    if (net.isIPv4(mapped)) {
      ip = mapped;
    }
  }

  if (net.isIPv4(ip)) {
    const parts = ip.split('.').map(Number);
    if (parts.length !== 4 || parts.some((n) => !Number.isInteger(n) || n < 0 || n > 255)) {
      return true;
    }
    const [a, b] = parts;
    if (a === 0 || a === 10 || a === 127) return true;
    if (a === 100 && b >= 64 && b <= 127) return true; // Carrier-grade NAT
    if (a === 169 && b === 254) return true; // Link-local & cloud metadata
    if (a === 172 && b >= 16 && b <= 31) return true;
    if (a === 192 && b === 168) return true;
    if (a >= 224) return true; // Multicast & reserved
    return false;
  }

  if (net.isIPv6(ip)) {
    if (ip === '::' || ip === '::1') return true;
    if (ip.startsWith('fc') || ip.startsWith('fd')) return true; // Unique local
    if (ip.startsWith('fe8') || ip.startsWith('fe9') || ip.startsWith('fea') || ip.startsWith('feb')) {
      return true; // Link-local
    }
    if (ip.startsWith('ff')) return true; // Multicast
    return false;
  }

  return true;
}

function extractNodeErrorCode(err: unknown): string {
  if (!err || typeof err !== 'object') return '';
  const direct = (err as { code?: unknown }).code;
  if (typeof direct === 'string' && direct) return direct.toUpperCase();
  const cause = (err as { cause?: unknown }).cause;
  if (cause && typeof cause === 'object') {
    const nested = (cause as { code?: unknown }).code;
    if (typeof nested === 'string' && nested) return nested.toUpperCase();
  }
  return '';
}

/**
 * Classifies network, TLS, HTTP, and ASP.NET session/CAPTCHA errors into distinct,
 * truthful diagnostic codes so failures are never collapsed into CONNECTION_RESET.
 */
export function classifyPortalError(
  err: unknown,
  stage: DiagnosticStageName = 'https',
  context?: { httpStatus?: number | null; contentType?: string | null },
): ClassifiedPortalError {
  const status = context?.httpStatus ?? null;
  if (status !== null) {
    if (status === 429) {
      return {
        code: 'HTTP_RATE_LIMITED',
        stage: 'https',
        explanation: 'Official portal rate-limited requests from this backend (HTTP 429). Wait before retrying.',
        retryable: true,
      };
    }
    if (status === 401 || status === 403 || status === 407) {
      return {
        code: 'HTTP_ACCESS_DENIED',
        stage: 'https',
        explanation: `Official portal returned HTTP ${status} (access denied or server-side restriction). Open in the official browser portal instead.`,
        retryable: false,
      };
    }
    if (status === 408 || status === 504) {
      return {
        code: 'REQUEST_TIMEOUT',
        stage: 'https',
        explanation: `Official portal timed out while responding (HTTP ${status}).`,
        retryable: true,
      };
    }
    if (status >= 500 && status <= 599) {
      return {
        code: 'HTTP_SERVER_ERROR',
        stage: 'https',
        explanation: `Official portal returned a server error (HTTP ${status}).`,
        retryable: true,
      };
    }
  }

  const rawCode = extractNodeErrorCode(err);
  const rawMsg = err instanceof Error ? err.message : String(err ?? '');
  const lower = rawMsg.toLowerCase();

  if (
    lower.includes('invalid captcha') ||
    lower.includes('wrong captcha') ||
    lower.includes('incorrect captcha') ||
    lower.includes('captcha mismatch') ||
    lower.includes('captcha does not match') ||
    lower.includes('captcha rejected')
  ) {
    return {
      code: 'CAPTCHA_REJECTED',
      stage: 'content',
      explanation: 'Official portal rejected the CAPTCHA entry. Refresh the challenge image and enter the new code manually.',
      retryable: false,
    };
  }

  if (
    lower.includes('captcha required') ||
    lower.includes('verification code')
  ) {
    return {
      code: 'CAPTCHA_REQUIRED',
      stage: 'content',
      explanation: 'Portal requires fresh manual CAPTCHA verification inside an active session.',
      retryable: false,
    };
  }

  if (
    lower.includes('under maintenance') ||
    lower.includes('scheduled maintenance') ||
    lower.includes('portal maintenance') ||
    lower.includes('temporarily down for maintenance')
  ) {
    return {
      code: 'PORTAL_MAINTENANCE',
      stage: 'content',
      explanation: 'Official portal indicates it is temporarily undergoing maintenance.',
      retryable: true,
    };
  }

  if (
    lower.includes('cannot confirm whether the request was processed') ||
    lower.includes('submission outcome is uncertain')
  ) {
    return {
      code: 'SUBMISSION_UNCERTAIN',
      stage: 'https',
      explanation:
        'The portal connection was interrupted. We cannot confirm whether the request was processed. Return to the portal page and check its current state before submitting again.',
      retryable: false,
    };
  }

  if (
    lower.includes('unsafe or external asp.net form action') ||
    lower.includes('only https portal urls are allowed') ||
    lower.includes('custom ports are not allowed') ||
    lower.includes('must not contain credentials') ||
    lower.includes('direct ip portal hosts') ||
    lower.includes('unsafe or invalid portal destination') ||
    lower.includes('cross-origin post redirect')
  ) {
    return {
      code: 'UNSAFE_DESTINATION',
      stage: 'redirect',
      explanation: 'Blocked an unsafe, non-HTTPS, or unapproved portal destination before transmitting session data.',
      retryable: false,
    };
  }

  if (
    lower.includes('redirect loop') ||
    lower.includes('too many redirects') ||
    lower.includes('invalid redirect') ||
    lower.includes('host not in haryana jamabandi allowlist') ||
    lower.includes('redirect target')
  ) {
    return {
      code: 'REDIRECT_REJECTED',
      stage: 'redirect',
      explanation: 'Portal redirect was rejected because it looped, exceeded hop limits, or pointed to an unapproved host.',
      retryable: false,
    };
  }

  if (
    lower.includes('session expired') ||
    lower.includes('error page') ||
    lower.includes('viewstate') ||
    lower.includes('expired session')
  ) {
    return {
      code: 'SESSION_EXPIRED',
      stage: 'content',
      explanation: 'The ASP.NET portal session or ViewState expired. Reset session to load a fresh form.',
      retryable: false,
    };
  }

  if (lower.includes('unsupported') && lower.includes('content-type')) {
    return {
      code: 'UNSUPPORTED_PORTAL_RESPONSE',
      stage: 'content',
      explanation: `Portal returned an unsupported content type${context?.contentType ? ` (${context.contentType})` : ''}.`,
      retryable: false,
    };
  }

  if (lower.includes('invalid portal response') || lower.includes('empty response')) {
    return {
      code: 'INVALID_PORTAL_RESPONSE',
      stage: 'content',
      explanation: 'Portal returned an incomplete or unexpected response payload.',
      retryable: true,
    };
  }

  if (
    rawCode === 'ENOTFOUND' ||
    rawCode === 'EAI_AGAIN' ||
    rawCode === 'EAI_FAIL' ||
    rawCode === 'EAI_NODATA' ||
    lower.includes('enotfound') ||
    lower.includes('eai_again') ||
    lower.includes('getaddrinfo')
  ) {
    return {
      code: 'DNS_FAILURE',
      stage: 'dns',
      explanation: 'Could not resolve the official portal domain name via DNS.',
      retryable: true,
    };
  }

  if (
    rawCode === 'ECONNRESET' ||
    rawCode === 'EPIPE' ||
    rawCode === 'UND_ERR_SOCKET' ||
    lower.includes('econnreset') ||
    lower.includes('connection reset') ||
    lower.includes('socket hang up')
  ) {
    return {
      code: 'CONNECTION_RESET',
      stage: stage === 'dns' ? 'tcp' : stage,
      explanation:
        'The remote server or an intermediary firewall closed/reset the connection before completing the response.',
      retryable: true,
    };
  }

  if (
    rawCode === 'CERT_HAS_EXPIRED' ||
    rawCode === 'UNABLE_TO_VERIFY_LEAF_SIGNATURE' ||
    rawCode === 'DEPTH_ZERO_SELF_SIGNED_CERT' ||
    rawCode === 'SELF_SIGNED_CERT_IN_CHAIN' ||
    rawCode === 'ERR_TLS_CERT_ALTNAME_INVALID' ||
    rawCode.startsWith('ERR_SSL_') ||
    rawCode.startsWith('ERR_TLS_') ||
    stage === 'tls' ||
    /tls|ssl|certificate|handshake/i.test(lower)
  ) {
    return {
      code: 'TLS_HANDSHAKE_FAILED',
      stage: 'tls',
      explanation: 'TLS/HTTPS certificate or protocol handshake with the official portal failed.',
      retryable: false,
    };
  }

  if (
    rawCode === 'ETIMEDOUT' ||
    rawCode === 'ESOCKETTIMEDOUT' ||
    rawCode === 'ABORT_ERR' ||
    rawCode === 'UND_ERR_CONNECT_TIMEOUT' ||
    rawCode === 'UND_ERR_HEADERS_TIMEOUT' ||
    lower.includes('timed out') ||
    lower.includes('timeout') ||
    (err instanceof Error && err.name === 'AbortError')
  ) {
    if (stage === 'tcp') {
      return {
        code: 'TCP_CONNECTION_FAILED',
        stage: 'tcp',
        explanation:
          'TCP connection to port 443 timed out from the backend runtime. The portal firewall may be dropping cloud egress IP traffic.',
        retryable: true,
      };
    }
    return {
      code: 'REQUEST_TIMEOUT',
      stage,
      explanation: 'The request timed out before the official portal finished responding.',
      retryable: true,
    };
  }

  if (
    rawCode === 'ECONNREFUSED' ||
    rawCode === 'EHOSTUNREACH' ||
    rawCode === 'ENETUNREACH' ||
    rawCode === 'EHOSTDOWN' ||
    stage === 'tcp' ||
    /econnrefused|ehostunreach|enetunreach|tcp connection/i.test(lower)
  ) {
    return {
      code: 'TCP_CONNECTION_FAILED',
      stage: 'tcp',
      explanation:
        'Backend could not establish a TCP connection to the official portal on port 443.',
      retryable: true,
    };
  }

  if (/http\s+(401|403|407)/i.test(lower)) {
    return {
      code: 'HTTP_ACCESS_DENIED',
      stage: 'https',
      explanation: 'Official portal denied access from this backend runtime.',
      retryable: false,
    };
  }

  if (/http\s+429/i.test(lower)) {
    return {
      code: 'HTTP_RATE_LIMITED',
      stage: 'https',
      explanation: 'Official portal rate-limited requests from this backend (HTTP 429).',
      retryable: true,
    };
  }

  if (/http\s+5\d\d/i.test(lower)) {
    return {
      code: 'HTTP_SERVER_ERROR',
      stage: 'https',
      explanation: 'Official portal returned a server-side HTTP 5xx error.',
      retryable: true,
    };
  }

  if (rawCode || /network|socket|fetch failed/i.test(lower)) {
    return {
      code: 'UNKNOWN_NETWORK_ERROR',
      stage,
      explanation: rawMsg ? rawMsg.slice(0, 220) : 'Unclassified network error while contacting the portal.',
      retryable: true,
    };
  }

  return {
    code: 'INVALID_PORTAL_RESPONSE',
    stage,
    explanation: rawMsg ? rawMsg.slice(0, 220) : 'Unexpected error communicating with the portal.',
    retryable: true,
  };
}

function detectRuntimeLabel(): string {
  if (process.env.K_SERVICE) {
    return `Cloud Run (${process.env.K_SERVICE})`;
  }
  return `Node.js ${process.version}`;
}

function probeTcp(host: string, port: number, timeoutMs: number): Promise<number> {
  const start = Date.now();
  return new Promise((resolve, reject) => {
    const sock = net.createConnection({ host, port });
    let settled = false;
    const done = (err?: Error) => {
      if (settled) return;
      settled = true;
      sock.destroy();
      if (err) reject(err);
      else resolve(Math.max(1, Date.now() - start));
    };
    sock.setTimeout(timeoutMs);
    sock.once('connect', () => done());
    sock.once('timeout', () => {
      const e = Object.assign(new Error(`TCP connection timed out after ${timeoutMs}ms`), {
        code: 'ETIMEDOUT',
      });
      done(e);
    });
    sock.once('error', (err) => done(err));
  });
}

function probeTls(
  host: string,
  port: number,
  timeoutMs: number,
): Promise<{ durationMs: number; protocol: string | null; authorized: boolean; cipher: string | null }> {
  const start = Date.now();
  return new Promise((resolve, reject) => {
    const sock = tls.connect({
      host,
      port,
      servername: host,
      rejectUnauthorized: true,
    });
    let settled = false;
    const finish = (
      err?: Error,
      info?: { protocol: string | null; authorized: boolean; cipher: string | null },
    ) => {
      if (settled) return;
      settled = true;
      sock.destroy();
      if (err) reject(err);
      else {
        resolve({
          durationMs: Math.max(1, Date.now() - start),
          protocol: info?.protocol ?? null,
          authorized: Boolean(info?.authorized),
          cipher: info?.cipher ?? null,
        });
      }
    };
    sock.setTimeout(timeoutMs);
    sock.once('secureConnect', () => {
      finish(undefined, {
        protocol: sock.getProtocol() ?? null,
        authorized: sock.authorized,
        cipher: sock.getCipher()?.name ?? null,
      });
    });
    sock.once('timeout', () => {
      const e = Object.assign(new Error(`TLS handshake timed out after ${timeoutMs}ms`), {
        code: 'ETIMEDOUT',
      });
      finish(e);
    });
    sock.once('error', (err) => finish(err));
  });
}

interface SingleHttpsProbeResult {
  statusCode: number;
  location: string | null;
  contentType: string | null;
  sampleText: string;
  durationMs: number;
}

function performSingleHttpsGet(urlStr: string, timeoutMs: number): Promise<SingleHttpsProbeResult> {
  const parsed = new URL(urlStr);
  if (parsed.protocol !== 'https:') {
    return Promise.reject(new Error('Only HTTPS portal URLs are allowed during diagnostics'));
  }
  const start = Date.now();
  return new Promise((resolve, reject) => {
    const req = https.request(
      parsed,
      {
        method: 'GET',
        timeout: timeoutMs,
        headers: {
          'User-Agent':
            'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36',
          Accept: 'text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8',
          'Accept-Language': 'en-US,en;q=0.9',
        },
      },
      (res) => {
        const chunks: Buffer[] = [];
        let total = 0;
        const maxSample = 16 * 1024;
        res.on('data', (chunk: Buffer) => {
          if (total < maxSample) {
            chunks.push(chunk.subarray(0, maxSample - total));
            total += chunk.length;
          }
        });
        res.on('end', () => {
          const rawCt = res.headers['content-type'];
          const contentType = Array.isArray(rawCt) ? rawCt[0] : rawCt ?? null;
          const rawLoc = res.headers.location;
          const location = Array.isArray(rawLoc) ? rawLoc[0] : rawLoc ?? null;
          resolve({
            statusCode: res.statusCode ?? 0,
            location,
            contentType,
            sampleText: Buffer.concat(chunks).toString('utf8'),
            durationMs: Math.max(1, Date.now() - start),
          });
        });
        res.on('error', (err) => reject(err));
      },
    );
    req.on('timeout', () => {
      req.destroy(
        Object.assign(new Error(`HTTPS request timed out after ${timeoutMs}ms`), {
          code: 'ETIMEDOUT',
        }),
      );
    });
    req.on('error', (err) => reject(err));
    req.end();
  });
}

/**
 * Executes real network diagnostics from the active backend runtime without logging
 * cookies, CAPTCHA values, personal records, or secrets.
 */
export async function runPortalDiagnostics(
  rawTargetUrl: string,
  validateUrlFn: (u: string) => string,
  options?: { tcpTimeoutMs?: number; tlsTimeoutMs?: number; httpsTimeoutMs?: number },
): Promise<PortalDiagnosticsReport> {
  const startedAt = Date.now();
  const safeUrl = validateUrlFn(rawTargetUrl);
  const parsed = new URL(safeUrl);
  const host = parsed.hostname.toLowerCase();
  const port = parsed.protocol === 'https:' ? 443 : 80;
  const tcpTimeoutMs = Math.min(8000, Math.max(1000, options?.tcpTimeoutMs ?? 4500));
  const tlsTimeoutMs = Math.min(8000, Math.max(1000, options?.tlsTimeoutMs ?? 4500));
  const httpsTimeoutMs = Math.min(10000, Math.max(1500, options?.httpsTimeoutMs ?? 6000));

  const correlationId = createCorrelationId();
  const stages: DiagnosticStageResult[] = [];
  const dnsAddresses: string[] = [];
  const redirectChain: string[] = [safeUrl];
  let httpStatus: number | null = null;
  let contentType: string | null = null;
  let tlsProtocol: string | null = null;
  let tlsAuthorized: boolean | null = null;

  const finalize = (
    overallOk: boolean,
    primaryErrorCode: PortalErrorCode | null,
    failingStage: DiagnosticStageName | null,
    explanation: string,
  ): PortalDiagnosticsReport => {
    const totalDurationMs = Math.max(1, Date.now() - startedAt);
    logPortalDiagnostic({
      correlationId,
      stage: failingStage ?? 'content',
      host,
      durationMs: totalDurationMs,
      httpStatus,
      errorCode: primaryErrorCode,
      source: 'diagnostics',
    });
    return {
      correlationId,
      targetUrl: safeUrl,
      host,
      checkedAtMillis: Date.now(),
      runtime: detectRuntimeLabel(),
      overallOk,
      primaryErrorCode,
      failingStage,
      explanation,
      dnsAddresses,
      redirectChain,
      httpStatus,
      contentType,
      tlsProtocol,
      tlsAuthorized,
      totalDurationMs,
      stages,
    };
  };

  // 1. DNS resolution + SSRF private/reserved IP defense-in-depth check
  const dnsStart = Date.now();
  try {
    const records = await dns.promises.lookup(host, { all: true });
    if (!records || records.length === 0) {
      throw Object.assign(new Error('DNS lookup returned no addresses'), { code: 'ENOTFOUND' });
    }
    for (const rec of records) {
      if (isPrivateOrReservedIp(rec.address)) {
        const msg = 'Resolved host points to a restricted private or reserved IP address.';
        stages.push({
          stage: 'dns',
          ok: false,
          durationMs: Math.max(1, Date.now() - dnsStart),
          detail: msg,
          errorCode: 'HTTP_ACCESS_DENIED',
        });
        return finalize(false, 'HTTP_ACCESS_DENIED', 'dns', msg);
      }
      dnsAddresses.push(rec.address);
    }
    stages.push({
      stage: 'dns',
      ok: true,
      durationMs: Math.max(1, Date.now() - dnsStart),
      detail: `Resolved to ${dnsAddresses.slice(0, 4).join(', ')}`,
    });
  } catch (err) {
    const classified = classifyPortalError(err, 'dns');
    stages.push({
      stage: 'dns',
      ok: false,
      durationMs: Math.max(1, Date.now() - dnsStart),
      detail: classified.explanation,
      errorCode: classified.code,
    });
    return finalize(false, classified.code, 'dns', classified.explanation);
  }

  // 2. TCP connectivity
  const tcpStart = Date.now();
  try {
    const tcpMs = await probeTcp(host, port, tcpTimeoutMs);
    stages.push({
      stage: 'tcp',
      ok: true,
      durationMs: tcpMs,
      detail: `Connected on port ${port} in ${tcpMs} ms`,
    });
  } catch (err) {
    const classified = classifyPortalError(err, 'tcp');
    stages.push({
      stage: 'tcp',
      ok: false,
      durationMs: Math.max(1, Date.now() - tcpStart),
      detail: classified.explanation,
      errorCode: classified.code,
    });
    return finalize(false, classified.code, 'tcp', classified.explanation);
  }

  // 3. TLS handshake (strict certificate verification enabled)
  if (parsed.protocol === 'https:') {
    const tlsStart = Date.now();
    try {
      const tlsInfo = await probeTls(host, port, tlsTimeoutMs);
      tlsProtocol = tlsInfo.protocol;
      tlsAuthorized = tlsInfo.authorized;
      stages.push({
        stage: 'tls',
        ok: true,
        durationMs: tlsInfo.durationMs,
        detail: `${tlsInfo.protocol ?? 'TLS'} verified (${tlsInfo.cipher ?? 'cipher unknown'})`,
      });
    } catch (err) {
      const classified = classifyPortalError(err, 'tls');
      stages.push({
        stage: 'tls',
        ok: false,
        durationMs: Math.max(1, Date.now() - tlsStart),
        detail: classified.explanation,
        errorCode: classified.code,
      });
      return finalize(false, classified.code, 'tls', classified.explanation);
    }
  }

  // 4. HTTPS GET with safe allowlisted redirect inspection
  let currentUrl = safeUrl;
  let finalProbe: SingleHttpsProbeResult | null = null;
  const maxRedirects = 5;
  const httpsStart = Date.now();
  try {
    for (let hop = 0; hop <= maxRedirects; hop += 1) {
      const probe = await performSingleHttpsGet(currentUrl, httpsTimeoutMs);
      httpStatus = probe.statusCode;
      contentType = probe.contentType;

      if (probe.statusCode >= 300 && probe.statusCode < 400 && probe.location) {
        if (hop === maxRedirects) {
          const msg = `Exceeded ${maxRedirects} redirects while contacting portal.`;
          stages.push({
            stage: 'redirect',
            ok: false,
            durationMs: Math.max(1, Date.now() - httpsStart),
            detail: msg,
            errorCode: 'REDIRECT_REJECTED',
          });
          return finalize(false, 'REDIRECT_REJECTED', 'redirect', msg);
        }
        const nextUrlRaw = new URL(probe.location, currentUrl).toString();
        let nextSafeUrl: string;
        try {
          nextSafeUrl = validateUrlFn(nextUrlRaw);
        } catch (redirectErr) {
          const msg = redirectErr instanceof Error ? redirectErr.message : 'Redirect target rejected';
          stages.push({
            stage: 'redirect',
            ok: false,
            durationMs: Math.max(1, Date.now() - httpsStart),
            detail: msg,
            errorCode: 'REDIRECT_REJECTED',
          });
          return finalize(false, 'REDIRECT_REJECTED', 'redirect', msg);
        }
        if (redirectChain.includes(nextSafeUrl)) {
          const msg = 'Detected a redirect loop from the official portal.';
          stages.push({
            stage: 'redirect',
            ok: false,
            durationMs: Math.max(1, Date.now() - httpsStart),
            detail: msg,
            errorCode: 'REDIRECT_REJECTED',
          });
          return finalize(false, 'REDIRECT_REJECTED', 'redirect', msg);
        }
        redirectChain.push(nextSafeUrl);
        currentUrl = nextSafeUrl;
        continue;
      }

      finalProbe = probe;
      break;
    }

    if (!finalProbe) {
      throw new Error('Invalid portal response: no final HTTP response received');
    }

    if (redirectChain.length > 1) {
      stages.push({
        stage: 'redirect',
        ok: true,
        durationMs: Math.max(1, Date.now() - httpsStart),
        detail: `Followed ${redirectChain.length - 1} allowlisted redirect(s)`,
      });
    }

    if (finalProbe.statusCode >= 400) {
      const classified = classifyPortalError(new Error(`HTTP ${finalProbe.statusCode}`), 'https', {
        httpStatus: finalProbe.statusCode,
        contentType: finalProbe.contentType,
      });
      stages.push({
        stage: 'https',
        ok: false,
        durationMs: finalProbe.durationMs,
        detail: classified.explanation,
        errorCode: classified.code,
      });
      return finalize(false, classified.code, 'https', classified.explanation);
    }

    stages.push({
      stage: 'https',
      ok: true,
      durationMs: finalProbe.durationMs,
      detail: `HTTP ${finalProbe.statusCode} · ${finalProbe.contentType ?? 'unknown content-type'}`,
    });

    // 5. Response content classification
    const lowerCt = (finalProbe.contentType ?? '').toLowerCase();
    const lowerBody = finalProbe.sampleText.toLowerCase();
    const isHtmlLike =
      lowerCt.includes('text/html') || lowerCt.includes('application/xhtml+xml') || lowerBody.includes('<html');
    if (!isHtmlLike && lowerCt && !lowerCt.includes('application/pdf')) {
      const msg = `Portal returned an unsupported content-type (${finalProbe.contentType}).`;
      stages.push({
        stage: 'content',
        ok: false,
        durationMs: 1,
        detail: msg,
        errorCode: 'UNSUPPORTED_PORTAL_RESPONSE',
      });
      return finalize(false, 'UNSUPPORTED_PORTAL_RESPONSE', 'content', msg);
    }

    if (
      lowerBody.includes('under maintenance') ||
      lowerBody.includes('scheduled maintenance') ||
      lowerBody.includes('temporarily unavailable due to maintenance')
    ) {
      const msg = 'Portal appears to be undergoing scheduled maintenance.';
      stages.push({
        stage: 'content',
        ok: false,
        durationMs: 1,
        detail: msg,
        errorCode: 'PORTAL_MAINTENANCE',
      });
      return finalize(false, 'PORTAL_MAINTENANCE', 'content', msg);
    }

    if (
      lowerBody.includes('errorpage') ||
      lowerBody.includes('session has expired') ||
      lowerBody.includes('runtime error')
    ) {
      const msg = 'Portal responded with an ASP.NET error or expired-session page.';
      stages.push({
        stage: 'content',
        ok: false,
        durationMs: 1,
        detail: msg,
        errorCode: 'SESSION_EXPIRED',
      });
      return finalize(false, 'SESSION_EXPIRED', 'content', msg);
    }

    if (lowerBody.includes('captcha') && lowerBody.includes('<input')) {
      stages.push({
        stage: 'content',
        ok: true,
        durationMs: 1,
        detail: 'Portal reachable — manual CAPTCHA verification is required on form submission.',
        errorCode: 'CAPTCHA_REQUIRED',
      });
      return finalize(
        true,
        null,
        null,
        'Backend reached the official portal successfully. Manual CAPTCHA verification is required when submitting forms.',
      );
    }

    stages.push({
      stage: 'content',
      ok: true,
      durationMs: 1,
      detail: 'Valid HTML portal response received.',
    });
    return finalize(
      true,
      null,
      null,
      'Backend reached the official portal across DNS, TCP, TLS, and HTTPS.',
    );
  } catch (err) {
    const classified = classifyPortalError(err, 'https', {
      httpStatus,
      contentType,
    });
    stages.push({
      stage: 'https',
      ok: false,
      durationMs: Math.max(1, Date.now() - httpsStart),
      detail: classified.explanation,
      errorCode: classified.code,
    });
    return finalize(false, classified.code, 'https', classified.explanation);
  }
}
