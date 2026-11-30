# NEXBAR — Mobile Security Toolkit

**Developed by Motadev**

NEXBAR is an Android web-security diagnostics, request analysis, encoding, and developer research toolkit built with Kotlin, Jetpack Compose, Material 3, OkHttp, Room, DataStore, and Android Keystore.

## Application Identity
- **App Name**: NEXBAR
- **Subtitle**: Mobile Security Toolkit
- **Developer**: Motadev
- **Package Name (`applicationId`)**: `com.motadev.nexbar`
- **Minimum SDK**: Android 8.0 (API 26)
- **Target SDK**: 36

## Implemented Modules
1. **Dashboard & Tool Search**: Quick access, favorites, recently used tools, recent HTTP history, workspace switcher, and real-time search across all 7 categories (`HTTP`, `Web`, `Encoding`, `Crypto`, `Network`, `Developer`, `Utilities`).
2. **HTTP Request Lab**: Full OkHttp request builder (`GET`, `POST`, `PUT`, `PATCH`, `DELETE`, `HEAD`, `OPTIONS`), editable query params & headers, Raw/JSON/Form URL-encoded bodies, custom User-Agent, timeout & redirect controls, request cancellation, response inspector (`Body | Headers | Info`), JSON pretty-printing, response search, cURL export, and workspace saving.
3. **URL Toolkit**: Parser, scheme/host/port/path/fragment extraction, editable query parameters, URL encoder/decoder, URL rebuilder, and one-tap transfer to HTTP Lab.
4. **Encoding & Decoding Lab**: Offline Base64, URL, HTML Entity, Unicode Escape, Hex, Binary, and ASCII conversions with swap, clear, copy, and malformed input handling.
5. **Hashing Lab**: Local MD5, SHA-1, SHA-256, SHA-384, and SHA-512 calculation for UTF-8 text and local files via Storage Access Framework (`OpenDocument`).
6. **JWT Inspector**: Local Base64URL header/payload decoder with readable local timestamps and explicit `"Decoded only. Signature not verified."` notice.
7. **JSON / HTML / XML Viewer**: JSON formatter/minifier/validator, XXE-hardened XML formatter/validator with line/column error reporting, HTML formatter, and sandboxed `WebView` preview (JavaScript disabled).
8. **Regex Lab**: Live pattern matching, `i`/`m`/`s` flags, capture groups, match highlighting, replace preview, and syntax error handling.
9. **DNS Lookup**: Real DNS-over-HTTPS (`A`, `AAAA`, `CNAME`, `MX`, `NS`, `TXT`) via Cloudflare or Google DoH with TTL and duration metrics.
10. **TLS / SSL Certificate Inspector**: Strict verified `SSLSocket` handshake inspecting X.509 certificate chains, Subject/Issuer, validity dates, remaining days, SANs, SHA-256 fingerprints, protocol, and cipher suite.
11. **HTTP Security Header Analyzer**: Passive analysis of `Content-Security-Policy`, `Strict-Transport-Security`, `X-Content-Type-Options`, `X-Frame-Options`, `Referrer-Policy`, `Permissions-Policy`, and `Cross-Origin-Opener-Policy`.
12. **Redirect Inspector**: Hop-by-hop HTTP redirect chain tracer with loop detection, excessive hop guard, HTTPS-to-HTTP downgrade alerts, and redirect toggle.
13. **Cookie Inspector**: `Set-Cookie` and `Cookie` parser checking `Secure`, `HttpOnly`, `SameSite`, `__Host-`, and `__Secure-` attributes.
14. **IP & Domain Info**: Local IPv4/IPv6 classification (Public, RFC 1918, Loopback, Link-Local, CGNAT, Multicast, Reserved), DNS resolution, and optional attributed external ASN/region lookup (`ipwho.is`).
15. **cURL Importer**: Safe pure-Kotlin tokenizer & parser importing flags into HTTP Lab with unsupported flag warnings (never executes shell commands).
16. **Payload & Snippet Library**: Local CRUD snippet manager with search, categories, favorites, notes, and clearly labeled training lab sample templates.
17. **Workspaces & History**: Room-backed persistence with search, filters, replay, and default redaction of sensitive headers/credentials (opt-in encrypted storage via Android Keystore AES-256-GCM).

## Building & Testing
Use Gradle (or Android Studio):
```bash
# Run unit and Robolectric tests
gradle :app:testDebugUnitTest

# Build debug APK
gradle :app:assembleDebug
```

---
NEXBAR · Developed by Motadev
