# Cloud Run Outbound Networking & Portal Diagnostics

## Observed Failure (Measured from Deployed Runtime)

Live runtime diagnostics executed against `https://jamabandi.nic.in/` and `https://www.jamabandi.nic.in/` from the backend container showed:

| Stage | Result | Evidence |
| --- | --- | --- |
| Backend health (`/api/health`) | PASS | `{"ok":true}` |
| DNS resolution | PASS | Both `jamabandi.nic.in` and `www.jamabandi.nic.in` resolved to `164.100.137.138` (132 ms / 231 ms) |
| TCP connectivity (`164.100.137.138:443`) | FAIL (`REQUEST_TIMEOUT` / `TCP_CONNECTION_FAILED`) | Timed out after ~5,005 ms |
| TLS / HTTPS / Redirect / Content | Not reached | Blocked at TCP port 443 |

Because both hostnames resolve to the same IP address (`164.100.137.138`), alternating between `jamabandi.nic.in` and `www.jamabandi.nic.in` cannot bypass an upstream firewall or egress drop on shared dynamic cloud IP ranges.

By contrast, Chrome on the user's Android device connects directly over the user's mobile or broadband IP, so it reaches the official portal without passing through the cloud backend egress.

## Approved Cloud Run Configuration (Only If Portal Owner Permits Server-Side Access)

Do **not** deploy proxies, rotating IP pools, or workarounds to bypass government IP restrictions. Only use server-side egress if the portal owner (NIC Haryana / Revenue Department) explicitly permits automated or server-side access and requests a predictable source IP for allowlisting.

1. **Create a VPC network & subnet** in the same Google Cloud region as the Cloud Run service (e.g., `asia-south1` for Mumbai):
   - Subnet range example: `10.8.0.0/28` (or larger depending on expected concurrency).
2. **Reserve a static external IP address**:
   - Compute Engine → IP addresses → Reserve external static IPv4 address (Regional, Standard or Premium tier matching your Cloud NAT).
3. **Create a Cloud Router and Cloud NAT** on that VPC/region:
   - Assign the reserved static IP address manually to Cloud NAT.
   - Set NAT mapping to the Cloud Run egress subnet.
4. **Enable Direct VPC Egress on the Cloud Run service**:
   - Network: your VPC.
   - Subnet: your egress subnet.
   - Traffic routing: route **all outbound traffic** (or specifically traffic for approved destinations) through the VPC so outbound packets exit from the reserved static IP.
5. **Request allowlisting**:
   - Provide the single reserved static egress IP to the portal owner through official channels.
   - Never spoof headers, copy browser cookies across users, or disable TLS certificate validation.

## Multi-Instance Session Architecture & Environment Variables

The backend defines a `SessionStore` interface and AES-256-GCM cookie encryption helpers in `src/server/sessionStore.ts`, plus a per-session async mutex (`SessionOperationLock`) to serialize stateful ASP.NET WebForms postbacks per session while allowing independent users to proceed concurrently.

- **Single-instance / Preview default**: `InMemorySessionStore` (bounded LRU, TTL eviction). No paid external service is added automatically.
- **Multi-instance Cloud Run requirement**: Set `max-instances=1` if using in-memory sessions, **or** attach a managed Redis-compatible / encrypted database adapter implementing `SessionStore` with distributed locks.

Environment variables (documented in `.env.example`, no secrets committed):

| Variable | Purpose |
| --- | --- |
| `PORT` | HTTP listening port (default `3000`) |
| `SESSION_SECRET` | Persistent HMAC key for opaque session ownership tokens |
| `SESSION_ENCRYPTION_KEY` | Persistent key for AES-256-GCM encryption of stored cookies at rest |
| `SESSION_TTL_MINUTES` | Session expiration TTL in minutes (default `120`) |
| `PORTAL_REQUEST_TIMEOUT_MS` | Outbound portal request timeout in ms (default `6500`) |

## Recommended Operating Modes

- **Mode A — Official Web Portal**: Works directly from the user's device network (preferred when no server-side integration permission exists).
- **Mode B — Browser-Assisted Local Import**: Users save their downloaded `.html`, `.htm`, `.csv`, or `.txt` record from the official portal and import it locally (scripts/embeds stripped before inert parsing).
- **Mode C — Backend Integration**: Only enabled for permitted server-side access; reports structured diagnostics across 16 standard error codes (`DNS_FAILURE`, `TCP_CONNECTION_FAILED`, `TLS_HANDSHAKE_FAILED`, `CONNECTION_RESET`, `REQUEST_TIMEOUT`, `HTTP_ACCESS_DENIED`, `HTTP_RATE_LIMITED`, `HTTP_SERVER_ERROR`, `REDIRECT_REJECTED`, `SESSION_EXPIRED`, `CAPTCHA_REQUIRED`, `CAPTCHA_REJECTED`, `INVALID_PORTAL_RESPONSE`, `UNSUPPORTED_PORTAL_RESPONSE`, `PORTAL_MAINTENANCE`, `UNKNOWN_NETWORK_ERROR`) with a correlation ID whenever connectivity or portal validation fails.
