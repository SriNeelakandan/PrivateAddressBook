# Status (progress, implementation, build and test)

## Written, NOT compiled or tested
SQLCipher + Keystore database; add, edit, delete (two taps); multiple numbers; relationship (free text);
name/number search; A-Z list; ACTION_DIAL with number picker; screenshot blocking; 2 unit tests; CI workflow.

## Not built yet (in order)
Favourites, Z-A and recent filters, undo; VCF/CSV import; duplicate merge; VCF/CSV/PDF export;
dial pad; encrypted backup; PIN/biometric/auto-lock; retro styling and settings; more tests;
signed release APK; docs/ set, README.

## Build
No APK yet. Push this folder's contents to the root of a GitHub repo, open Actions, download "debug-apk".
Local: Android SDK 35, JDK 17, Gradle 8.9: `gradle testDebugUnitTest lintDebug assembleDebug`.
No Gradle wrapper is included; create one with `gradle wrapper`.

## Cautions
Debug build for trial only: do not store your only copy of contacts in it. There is no export yet, and
uninstalling deletes the data. Each CI run may use a different debug key, so updating can require uninstall.
