# Private Address Book

**Your Contacts. Your Device. Your Privacy.**

An offline Android address book. Contacts stay in an encrypted database on your phone.

> **Early test build (0.5.0).** Do not keep your only copy of any contact in it.

## Features
- Add, edit and delete contacts
- Several phone numbers per contact, with an optional relationship
- Search by name or number; list sorted A–Z
- Calls open the phone’s own dialer
- VCF (vCard) import with a preview, and VCF export
- Favourites, A–Z/Z–A sorting and recently added/edited views
- Dial pad with saved-number suggestions
- PDF directory and CSV export of all or favourite contacts
- Retro directory design with letter headings
- Contact details screen and relationship picker
- CSV import with column mapping; duplicate review with skip, merge or import as new
- Settings with System, Light and Dark themes

## Privacy and security
- No internet permission, ads, analytics or accounts
- Database encrypted with SQLCipher; its key is protected by Android Keystore
- Android backup and device transfer are excluded for app data
- Screenshots are blocked

No app can promise absolute security. **Exported VCF files are not encrypted.**

## Install
Requires Android 8.0 or later.

1. Open **Actions**, select the latest successful run and download **debug-apk** (GitHub sign-in needed; artifacts expire).
2. Unzip it and open the APK on your phone.
3. Allow installation from that source when asked.

Updating may require uninstalling first, which **erases all contacts**. Export beforehand.

## Use
- **Add:** tap **Add Contact**, enter a name and number, then **Save**.
- **Edit or delete:** tap the contact. Delete needs a second tap.
- **Call:** tap **Call**; choose a number if there are several.
- **Import and export** are under **Settings**.
- **Import:** tap **Import VCF**, pick the file, check the preview, then **Import**.
- **Export:** tap **Export VCF** and choose where to save.

## Limitations
- Import reads names, numbers and this app’s relationship field only; other details (email, address, photo) are not imported.
- Possible duplicates (same number or name) are skipped unless you choose otherwise. CSV files must be UTF-8.
- Contacts without a number are skipped. Maximum file size is 20 MB.

## Not yet available
Undo, choosing individual contacts to export, encrypted backup, PIN/biometric lock and a signed release APK.

## Build
JDK 17, Android SDK 35 and Gradle 8.9:

    gradle testDebugUnitTest lintDebug assembleDebug

Built with Kotlin, Jetpack Compose, Room and SQLCipher.
