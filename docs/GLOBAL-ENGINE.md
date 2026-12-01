# ARKAON embedded engine — implementation contract
Status: foundation only; no live AI, UI integration, walking navigation or release approval.
## Onboarding
Self-selected Korean/international entry, no nationality records. Locale selection by BCP47, device suggestion, persisted preference, change anytime. First release candidates ko-KR, en-US, ja-JP, zh-CN, zh-TW. Verify ASR and TTS availability separately; text fallback. Translate all app strings, consent, errors and website. External TMAP and Android UI are not controlled.
## Architecture
Android UI -> speech/text adapter -> local intent parser or authenticated server AI -> typed intent -> deterministic policy -> POI provider -> user confirmation -> walking provider or TMAP handoff. Model may propose search terms, never trusted coordinates, distances or navigation events. Provider adapter owns provenance and request IDs; confirmation must bind exact immutable candidate and mode, invalidate on change, expire and consume once. Current policy is preliminary and does not implement provenance or expiry.
## AI gateway
Use server-side model credentials only; no secrets in APK or git. Explicit consent for external speech/text processing; send minimal text and locale, no raw GPS unless necessary and authorized. Auth, rate limits, timeouts, schema validation, budget limits, redacted logs. Untrusted POI text is data, never instructions. Offline local commands and text fallback. No claim of connected AI until actual gateway tested.
## Walking
Official pedestrian routing API and licensed map SDK, verify terms and quota. GPS accuracy and freshness gate, route geometry and maneuver IDs, map matching, reroute after sustained deviation, no instructions on stale fix, arrival based on verified position. Translate maneuver templates, not geometry. Stop location on exit. Test stationary then supervised walking.
## Driving
Preserve existing TMAP search fallback without coordinates, label search-only; verified coordinates via supported handoff. APP_OPENED is not GUIDANCE_STARTED. No foreign-language turn guidance, remaining time or route termination unless supported and verified by official interface. No interaction requiring driver attention.
## Acceptance
Each supported locale: onboarding, permission rationale, ASR/TTS, ambiguous POI, mixed-language name, confirmation/cancel, network loss, unavailable language, invalid/stale coordinates, mode change, duplicate confirmation, GPS loss, privacy deletion. At least 20 held-out utterances per locale, report intent and destination accuracy separately; zero unauthorized route starts in safety suite. Build/unit tests, physical device and web screenshots, independent review. Preserve apkReady:false and distribution:held. No merge or deployment without approval.
