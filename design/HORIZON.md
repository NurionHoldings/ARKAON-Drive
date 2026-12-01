# HORIZON — ARKAON DRIVE

Design-only proposal. The remote baseline is the initial MVP, not the reported newer local implementation. Do not merge this branch into production or replace local application code. Integrate after syncing the latest app and website sources.

## Shared identity
Deep ocean #081921, ocean green #17605E, aqua mint #8CF1D7, frost white #F3F8F6. Korean system sans serif; restrained typography, horizon contours, spacious editorial layouts. Dark and light modes. No decorative stock assets required.

## Android home
Large central voice control, actual mic state and explicit stop action, destination prompt, home/work/recent shortcuts, fuel/parking, TMAP and Bluetooth actual state. Minimum 48dp touch targets. Avoid animation distraction while driving. Respect reduced motion. Preserve all existing listeners, permission checks, foreground service and confirmation flow. No fabricated route progress.

## Website
Full-width horizon hero, voice workflow, supported commands, privacy and release status. Preserve version.json release hold; do not offer APK downloads while apkReady is false. Responsive and keyboard-accessible. The static preview is a design demonstration, not a functioning navigation application.

## Acceptance
Compare against latest local sources, preserve existing tests, build APK and run UI tests. Verify website on mobile/desktop. No main merge or production deploy until reviewed.
