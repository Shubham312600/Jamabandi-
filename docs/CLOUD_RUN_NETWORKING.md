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

## Recommended Operating Modes

- **Mode A — Official Web Portal**: Works directly from the user's device network (preferred when no server-side integration permission exists).
- **Mode B — Browser-Assisted Local Import**: Users save their downloaded `.html`, `.htm`, `.csv`, or `.txt` record from the official portal and import it locally (scripts/embeds stripped before inert parsing).
- **Mode C — Backend Integration**: Only enabled for permitted server-side access; reports structured diagnostics (`DNS_FAILURE`, `TCP_CONNECTION_FAILED`, `TLS_HANDSHAKE_FAILED`, `CONNECTION_RESET`, `REQUEST_TIMEOUT`, `HTTP_ACCESS_DENIED`, `HTTP_SERVER_ERROR`, `SESSION_EXPIRED`, `CAPTCHA_REQUIRED`, `INVALID_PORTAL_RESPONSE`, `UNSUPPORTED_PORTAL_RESPONSE`) whenever connectivity fails.
