# ARKAON Travel Assist — field fallback specification

Status: design only. Do not claim overseas verification.
The reported phone build includes session cancellation and installation inspection not yet evidenced in the remote branch. Reconcile device source and APK provenance before editing runtime files.

## Entry
Home help action and exact Korean voice commands (해외 여행 도움, 지도 설치 도움, 인터넷이 안 돼, 위치가 안 잡혀, 통역이 안 돼). Do not intercept arbitrary destination names. Manual country selection is not current location. Country suggestions from permitted location must be confirmed. Never silently change country based on SIM or locale.

## Offline guidance
Bundle Korean help text; no network dependency for displaying it.
- Arrival: confirm country and transport mode; show curated candidates, not unverified rankings.
- Map: distinguish launchable, not detected, unknown; use verified official installation destinations only; user confirms installation.
- Network: check airplane mode, Wi-Fi, roaming and carrier charges; do not toggle settings automatically. Offline map availability varies by provider; prepare before travel.
- Location: check permission and location service; retry outdoors while stationary; no invented coordinates.
- Language: show provider-specific settings only when verified; otherwise explain that settings differ by app.
- Live unavailable: explicitly say official feed unavailable, retain original navigation; no invented maneuvers or audio capture.
- Destination: ask for verified local address from booking or map; display unchanged for taxi driver; no fabricated translations.
- Return: offer domestic map preference restoration with confirmation.
- Driving: defer screen interaction until safely parked.

## Acceptance
Domestic simulation with explicit TEST label: country selection, no network, permission denied, unknown installation, unsupported country, missing feed, recovery and return. Never treat simulated foreign location as real field verification. No paid API or release approval implied.
Test existing app upgrade, preference preservation, offline help and no automatic installation. Real overseas behavior remains unverified.
