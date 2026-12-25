# Medicine Timer

Medicine Timer is a native Android APK for tracking daily medicines, reminder times, tablet expiry dates, and confirmed taken doses.

The app is built with Kotlin, Jetpack Compose, Android Gradle Plugin, and the checked-in Gradle wrapper.

## Download

Get the latest APK from the [Releases page](https://github.com/yitzyire/medicine_timer/releases/latest). It installs over an earlier version and keeps your saved data.

## Screenshots

### Medicines

Example: daily medicines with individual reminder times, taken counts, expiry dates, and edit/delete actions.

<img src="images/medicine_timer_1.jpg" alt="Medicine Timer medicines screen" width="300">

### Completed

Example: completed doses grouped by medicine, including the taken time and undo action.

<img src="images/medicine_timer_2.jpg" alt="Medicine Timer completed screen" width="300">

### Calendar

Example: a selected calendar date showing the completed dose history for that day.

<img src="images/medicine_timer_3.jpg" alt="Medicine Timer calendar screen" width="300">

## Features

- Three main tabs: `Medicines`, `Completed`, and `Calendar`.
- Per-medicine color identity across the medicine list, completed history, and calendar.
- Multiple reminder times per medicine.
- A separate `Taken` action for each scheduled time.
- Undo support for mistaken taken confirmations.
- Completed medicines move below active medicines under `Completed for the day`.
- Completed tab groups taken doses by medicine.
- Calendar view shows confirmed taken history as read-only records.
- Add, edit, and delete medicine flows.
- Delete confirmation for destructive medicine removal.
- Expiry date selection with a calendar picker.
- Branded launcher icon and startup screen.

## APK

Build the debug APK with:

```powershell
.\gradlew.bat :app:assembleDebug
```

The generated APK name is versioned, for example:

```text
MedicineTimer-v0.1.2-debug.apk
```

Run the unit tests, or the on-device tests with an emulator or phone connected:

```powershell
.\gradlew.bat :app:testDebugUnitTest
.\gradlew.bat :app:connectedDebugAndroidTest
```

The on-device tests uninstall the app when they finish, which erases its saved data. Use an emulator rather than a phone you rely on.

APK and AAB files are ignored by git. Published APKs are on the Releases page.

## Releases

Push a tag to build a signed APK and publish it as a GitHub release:

```powershell
git tag v0.1.3
git push origin v0.1.3
```

Or open `Actions > Release APK > Run workflow` and type the tag. The app version comes from the tag. The workflow is [release-apk.yml](.github/workflows/release-apk.yml), and it runs the unit tests first.

It needs one repository secret, `KEYSTORE_BASE64`: the signing keystore file, base64 encoded. Keep a private backup of the keystore. Android only installs an update that is signed with the same key as the installed app.

## Open In Android Studio

1. Open Android Studio.
2. Select `File > Open`.
3. Choose this repository folder.
4. Let Gradle sync complete.

`local.properties` is intentionally ignored because it contains the local Android SDK path.

## Repository Hygiene

This repository is prepared for public GitHub use. Do not commit:

- Android Studio local metadata
- `local.properties`
- signing keys or keystore files
- API keys, service account files, or private config
- generated APK/AAB outputs
- private exported medicine, reminder, expiry, or adherence data

## License

Medicine Timer is open source under the [MIT License](LICENSE).

## Roadmap

Local persistence is in place. Real notification scheduling and permission handling are planned as the next engineering layer.
