# Operational release gates
Status: HOLD. Debug CI success is not release acceptance.
1. Domestic: distinguish search/handoff request from verified guidance start. Never infer guidance from launch.
2. Pre-travel: country, transport mode, official offline instructions with source and region/mode limitations. External downloads are user-confirmed, not automatically verified.
3. Device storage: hotel, airport and original local address; offline reopen after process restart; edit/delete; avoid logs and review backup policy.
4. Field help: readable offline; no live speech without authorized current guidance and verified original completion. Domestic simulation explicitly labeled.
5. Release: offline device test, return settings restoration, versionCode increment, signer certificate and SHA-256, explicit operator approval. No main merge or publication before approval.

Debug to release migration: Android updates require compatible signing identity and version. A debug-signed installation cannot ordinarily be replaced by a differently signed release APK. Before migration verify certificate and plan consent-based data export/import or separate application ID; never silently uninstall or reuse debug keys for production.

Evidence: record source commit, APK hash, signer fingerprint, device/OS, test steps, observed results and limitations. Do not log API secrets or personal addresses. Signed artifact generation is separate from publication. Verify website manifest and hosted bytes before enabling distribution.
