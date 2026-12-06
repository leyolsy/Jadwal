# Jadwal Kotlin bug audit

23 November 2026 · version 2.10.8 (67)

**47 findings** across the Android app and its APK tools. 9 high, 22 medium, 16 low. The first fixes should keep the active library copy in sync, protect imported classes from being dropped, and prevent Setup from loading its own example. These faults can change what a teacher saves or shares.

## Verification

- Compiled all 112 production Kotlin files with the project’s Kotlin 2.3.21 and Compose compiler, then compiled and ran the tests against those fresh classes. All 224 existing tests passed. Fourteen temporary diagnostic tests also passed by asserting the observed faulty behavior. They exercised actual production classes, including the DataStore write/read path.
- Exercised APK scripts in disposable module trees, including flavored output, filename collisions, dependency output, and a nested module. The version-code check ran in dry-run mode.
- The Gradle wrapper could not write its cache lock. With a writable cache, Gradle could not initialize its local lock service. The compilation and JUnit runs above used the installed tools directly. The existing release lint report lists 0 errors, 40 warnings and 1 hint. It was not regenerated. Physical-device behavior, real alarm delivery, OEM settings, and installation of a remote release were not exercised.
- **JVM** identifies behavior observed in a test. **Shell** identifies behavior observed in a script fixture or dry run. **Trace** identifies a reachable path verified in source. **JVM + trace** means the underlying behavior ran in a test and its screen-level consequence was traced. Timing-dependent findings state the interleaving they require. The findings apply to the inspected source snapshot.

## Timetable data and editing

### 01. Applying a timing profile leaves the saved timetable stale

**High · JVM** — Activate a saved schedule, apply different times, then export the active entry or switch away and back. The live timetable has the new times, but the saved row still has the old ones. Update both in the same DataStore transaction.

`app/src/main/java/com/example/jadwal/data/ProfileStore.kt:104` · `app/src/main/java/com/example/jadwal/data/TimetableStore.kt:61`

### 02. Editing duplicate period numbers deletes a class

**High · JVM** — Import two Monday classes with the same period number. The grid shows the first, saving its edit removes both originals, and the alarm map also assigns both the same ID. Detect duplicate day/number pairs before accepting the import.

`app/src/main/java/com/example/jadwal/domain/TimetableValidator.kt:113` · `app/src/main/java/com/example/jadwal/ui/edit/EditSession.kt:75` · `app/src/main/java/com/example/jadwal/notifications/NotificationScheduler.kt:172`

### 03. Move to period 5 can leave the class in period 1

**High · JVM** — With just period 1 occupied, move it to empty period 5. The editor returns Moved with period 1 still occupied and no unsaved change. Renumbering every class after a move cancels the selected destination. Preserve unrelated slot numbers.

`app/src/main/java/com/example/jadwal/ui/edit/EditSession.kt:131` · `app/src/main/java/com/example/jadwal/ui/edit/ReorderSheet.kt:74`

### 04. An import can create periods the editor cannot reach

**Medium · JVM** — Periods 0 and 16 both pass validation. The grid displays only 1–15, and the reminder scheduler also skips 0. Enforce a consistent supported range or provide a way to correct existing out-of-range data.

`app/src/main/java/com/example/jadwal/domain/TimetableValidator.kt:140` · `app/src/main/java/com/example/jadwal/ui/edit/EditGrid.kt:175` · `app/src/main/java/com/example/jadwal/notifications/NotificationScheduler.kt:157`

### 05. Timings can end before they start

**High · JVM + trace** — A 10:00–09:00 import passes validation. The timings screen can also save and apply this interval directly, although the period editor rejects it. The resulting class never becomes active. Validate the complete interval at import, profile save and apply.

`app/src/main/java/com/example/jadwal/domain/TimetableValidator.kt:151` · `app/src/main/java/com/example/jadwal/ui/timings/PeriodTimingsViewModel.kt:226` · `app/src/main/java/com/example/jadwal/ui/edit/PeriodEditSheet.kt:275`

### 06. Editing an imported classroom can force an unrelated change

**Medium · Trace** — Import a class in “Lab A” and open the period editor to change only its subject. The classroom becomes blank because it is outside CL 1–CL 10, and Save requires a replacement. Keep the current imported classroom as a selectable value.

`app/src/main/java/com/example/jadwal/ui/edit/PeriodEditSheet.kt:87` · `app/src/main/java/com/example/jadwal/ui/edit/PeriodEditSheet.kt:274`

### 07. Changes made while Save is running can be lost

**Medium · Trace** — On slow storage, tap Save and then Undo or add a column before it returns. Save captured the older snapshot, but completion clears history for the newer draft and closes the screen. Disable editing during commit or track the saved revision.

`app/src/main/java/com/example/jadwal/ui/edit/EditTimetableViewModel.kt:135` · `app/src/main/java/com/example/jadwal/ui/edit/EditTimetableScreen.kt:108`

### 08. Renaming a profile discards its unsaved time edits

**Medium · Trace** — Change a start time, then rename the selected profile before tapping Save Profile. Rename reloads the old stored slots and replaces the edited object with them. Rename the draft or resolve its pending edits first.

`app/src/main/java/com/example/jadwal/ui/timings/PeriodTimingsViewModel.kt:123` · `app/src/main/java/com/example/jadwal/data/LibraryRepository.kt:210`

### 09. Adding or removing a slot commits unrelated draft edits

**Medium · Trace** — Change a time, add a period, then back out without pressing Save Profile. The repository has already written the complete edited profile list, while the screen still shows Save Profile. Make the slot operation and the screen agree on when a draft is committed.

`app/src/main/java/com/example/jadwal/ui/timings/PeriodTimingsViewModel.kt:239` · `app/src/main/java/com/example/jadwal/data/LibraryRepository.kt:253` · `app/src/main/java/com/example/jadwal/data/LibraryRepository.kt:270`

### 10. Deleting the applied profile marks a different profile as applied

**Medium · Trace** — Give profiles A and B different times, apply A, then delete A. The repository sets B’s ID as active without changing the timetable to B’s times. Clear the applied status or apply the replacement in the same transaction.

`app/src/main/java/com/example/jadwal/data/LibraryRepository.kt:230` · `app/src/main/java/com/example/jadwal/ui/timings/PeriodTimingsViewModel.kt:192`

### 11. Some times displayed for an imported profile are skipped on Apply

**Medium · Trace** — Import a profile defining only period 1 while the timetable also has period 2. The profile screen shows a default time for period 2, but Apply leaves the live time unchanged. Show undefined slots explicitly or apply the same resolved times that the screen displays.

`app/src/main/java/com/example/jadwal/ui/timings/SlotsList.kt:71` · `app/src/main/java/com/example/jadwal/data/LibraryRepository.kt:284`

### 12. A failed storage write can terminate the app

**Medium · Trace** — Library import, save-current and delete, and timing-slot add/remove/apply launch writes without handling an IOException. A failed write escapes the ViewModel coroutine. Report the failure and restore the screen’s busy state. The editor already has this recovery pattern.

`app/src/main/java/com/example/jadwal/ui/library/SavedTimetablesViewModel.kt:55` · `app/src/main/java/com/example/jadwal/ui/timings/PeriodTimingsViewModel.kt:239` · `app/src/main/java/com/example/jadwal/ui/timings/PeriodTimingsViewModel.kt:289`

### 13. The last active library entry has inconsistent delete behavior

**Low · JVM + trace** — The repository permits deleting it, but the card hides Delete even when it is the only entry. Calling the supported delete operation leaves its ID pointing to a missing row. Align the UI rule and clear the saved-entry link when its row is deleted.

`app/src/main/java/com/example/jadwal/ui/library/ScheduleCard.kt:189` · `app/src/main/java/com/example/jadwal/data/LibraryRepository.kt:107` · `app/src/main/java/com/example/jadwal/data/LibraryStore.kt:70`

### 14. The saved timetable can show a backwards time span

**Low · JVM** — A 14:00–15:00 class followed in stored order by an 08:00–09:00 class displays “2:00 PM – 9:00 AM”. Calculate the earliest start and latest end across the schedule.

`app/src/main/java/com/example/jadwal/domain/SavedTimetable.kt:30`

### 15. Some migrated period counts can crash Remove Last Period

**High · Trace** — A legacy count of 17 with an existing timing profile survives migration. Open Period Timings and remove the last slot. The repository tries to save 16, the store requires 1–15, and the coroutine has no exception handler. Normalize the migrated setting and reconcile existing slots before allowing edits.

`app/src/main/java/com/example/jadwal/data/legacy/LegacyMigration.kt:100` · `app/src/main/java/com/example/jadwal/data/LibraryRepository.kt:266` · `app/src/main/java/com/example/jadwal/data/ProfileStore.kt:90` · `app/src/main/java/com/example/jadwal/ui/timings/PeriodTimingsViewModel.kt:262`

## Setup, import and sharing

### 16. Setup mistakes its own assistant prompt for an imported timetable

**High · JVM + trace** — Copy the prompt, switch to the assistant, and return without copying a response. The clipboard handler parses the example inside the prompt and loads “TEACHER NAME” with one Saturday class. Ignore the app’s own prompt before parsing clipboard text.

`app/src/main/java/com/example/jadwal/ui/setup/SetupScreen.kt:226` · `app/src/main/java/com/example/jadwal/ui/setup/SetupScreen.kt:280` · `app/src/main/java/com/example/jadwal/ui/setup/SetupUiState.kt:34`

### 17. A shared timetable cannot complete first-run setup

**High · Trace** — Open a .jadwal file from a file manager before configuring the app. The activity queues it, boot selects Setup, and only Home consumes the queue. The offer stays pending until the user sets up a different timetable, and process death drops it. Handle pending imports from Setup or at the navigation root.

`app/src/main/java/com/example/jadwal/boot/AppContainer.kt:95` · `app/src/main/java/com/example/jadwal/ui/nav/JadwalNavHost.kt:52` · `app/src/main/java/com/example/jadwal/ui/home/HomeViewModel.kt:86`

### 18. Unknown day names can silently import an empty week

**High · JVM + trace** — A file using “mon” for its only day is accepted with zero classes. Validation records the dropped day, but Setup and the shared-file parser discard the warning. Show the dropped names and require correction when all supplied days were unrecognized.

`app/src/main/java/com/example/jadwal/domain/TimetableValidator.kt:87` · `app/src/main/java/com/example/jadwal/domain/TimetableValidator.kt:119` · `app/src/main/java/com/example/jadwal/ui/setup/SetupScreen.kt:193`

### 19. Receiving another shared file replaces the unanswered import offer

**Medium · Trace** — Open two different timetables before acting on the first. Home consumes both queue entries immediately and each replaces the same offer field. Keep the second queued until the first offer has been accepted or dismissed.

`app/src/main/java/com/example/jadwal/deeplink/DeeplinkBus.kt:21` · `app/src/main/java/com/example/jadwal/ui/home/HomeViewModel.kt:86`

### 20. Activating a named shared schedule loses its name

**Low · Trace** — Open a file named internally “Winter Term”. Save to Library preserves that title, while Activate uses the teacher’s name instead. Pass the offered name to the activation helper.

`app/src/main/java/com/example/jadwal/ui/home/HomeViewModel.kt:324` · `app/src/main/java/com/example/jadwal/ui/home/HomeViewModel.kt:341` · `app/src/main/java/com/example/jadwal/ui/home/HomeViewModel.kt:354`

### 21. A large camera image is decoded at full resolution on the UI thread

**Medium · Trace** — Setup reads the whole image into memory, then decodes the full bitmap during composition. A 12,000 × 9,000 image alone can require roughly 412 MiB at four bytes per pixel. Decode a sampled bitmap off the main thread and cap the shared image size. The previous workflow documented a 2048-pixel limit.

`app/src/main/java/com/example/jadwal/ui/setup/SetupScreen.kt:170` · `app/src/main/java/com/example/jadwal/ui/setup/PhotoAlignmentSheet.kt:90`

### 22. A photo-sharing failure gives no feedback

**Low · Trace** — If a selected image cannot be decoded or the target app declines the share intent, the loading indicator stops and nothing explains what happened. Each tile acts only on success. Show the error with a retry or image-reselection action.

`app/src/main/java/com/example/jadwal/ui/setup/PhotoAlignmentSheet.kt:309` · `app/src/main/java/com/example/jadwal/ui/setup/PhotoAlignmentSheet.kt:389` · `app/src/main/java/com/example/jadwal/data/ShareService.kt:70`

### 23. Save to Downloads can report the wrong destination or success

**Low · Trace** — On Android 7–9 the file is saved in app-specific storage, but the success message directs the user to Downloads. On newer Android, a null output stream leaves a pending entry, and publishing zero rows still returns success. Report the actual destination and check publication before confirming.

`app/src/main/java/com/example/jadwal/data/ShareService.kt:97` · `app/src/main/java/com/example/jadwal/data/ShareService.kt:109` · `app/src/main/java/com/example/jadwal/ui/library/SavedTimetablesViewModel.kt:222`

### 24. Profile sharing can change an imported period number

**Low · JVM** — A JSON profile with slot 257 is accepted. Sharing and reopening it produces slot 1 because the compact encoder writes only the low byte. Validate slot keys when importing and use the lossless encoding for keys the compact format cannot represent.

`app/src/main/java/com/example/jadwal/domain/TimingProfile.kt:42` · `app/src/main/java/com/example/jadwal/domain/TimingProfileCodec.kt:44`

### 25. Clipboard and file imports have inconsistent memory limits

**Medium · Trace** — The external file-intake path caps its read, while Setup’s picker reads an entire text document and the profile decoder reads an entire inflated payload before validation. Large inputs can exhaust app memory. Apply limits at the read and decode stages and return a visible import error.

`app/src/main/java/com/example/jadwal/data/FileIntake.kt:67` · `app/src/main/java/com/example/jadwal/ui/setup/SetupScreen.kt:1802` · `app/src/main/java/com/example/jadwal/domain/TimingProfileCodec.kt:221`

## Home, reminders and the widget

### 26. The widget can miss an entire class

**High · Trace** — For a single 09:00–10:00 class, the reminder refreshes the widget at 08:55. There is no scheduled refresh at 09:00 or 10:00, and the displayed countdown is a snapshot. Without another event it can say “Next” throughout the class. Schedule actual start/end transitions and use a time-aware countdown or absolute start time.

`app/src/main/java/com/example/jadwal/notifications/WeeklyOccurrence.kt:16` · `app/src/main/java/com/example/jadwal/notifications/PeriodAlarmReceiver.kt:34` · `app/src/main/java/com/example/jadwal/widget/WidgetRefreshScheduler.kt:24` · `app/src/main/java/com/example/jadwal/widget/WidgetState.kt:59`

### 27. Back-to-back classes disagree at the handover

**Medium · JVM** — At 10:00 sharp, Home can still name the 09:00–10:00 class. At 10:00:30, the widget can still name it even though the next class started at 10:00. Use start-inclusive, end-exclusive intervals consistently.

`app/src/main/java/com/example/jadwal/ui/home/HomeUiState.kt:103` · `app/src/main/java/com/example/jadwal/widget/WidgetState.kt:49`

### 28. The widget can skip the nearest upcoming class

**Medium · JVM** — At 08:00, an imported day listing an 11:00 class before a 09:00 class selects the 11:00 one as next. Select the earliest start after now. Home has the same assumption if period numbering and time order differ.

`app/src/main/java/com/example/jadwal/widget/WidgetState.kt:52` · `app/src/main/java/com/example/jadwal/ui/home/HomeViewModel.kt:369` · `app/src/main/java/com/example/jadwal/ui/home/HomeUiState.kt:175`

### 29. Marking a class finished carries over to future weeks and other timetables

**Medium · Trace** — Mark Monday period 1 done, then activate a different Monday timetable or return the following Monday. The override key contains only weekday and period, so an unrelated class is marked finished. Scope completion to the timetable and date and migrate or expire old overrides.

`app/src/main/java/com/example/jadwal/data/StoreKeys.kt:31` · `app/src/main/java/com/example/jadwal/data/LibraryStore.kt:101` · `app/src/main/java/com/example/jadwal/ui/home/HomeViewModel.kt:138`

### 30. Tapping Done on a clock-finished class can mark it done for the future

**Medium · Trace** — The button offers to mark an elapsed class unfinished. With no manual override present, tapping it adds one, and the card remains finished because the clock still says so. Offer undo only for a manual completion, or represent a real manual status override.

`app/src/main/java/com/example/jadwal/ui/home/PeriodCard.kt:422` · `app/src/main/java/com/example/jadwal/ui/home/HomeViewModel.kt:140` · `app/src/main/java/com/example/jadwal/ui/home/PeriodCard.kt:78`

### 31. Opening the completed-day list can disable live status on later days

**Medium · Trace** — Tap the all-done summary, keep Home alive, then return on a later day. The override is set true and never reset. Period cards are forced into their upcoming presentation even for a class in progress. Reset or scope the override by date.

`app/src/main/java/com/example/jadwal/ui/home/HomeViewModel.kt:148` · `app/src/main/java/com/example/jadwal/ui/home/HomeScreen.kt:427` · `app/src/main/java/com/example/jadwal/ui/home/PeriodCard.kt:79`

### 32. Home can say “Period 7 of 1”

**Low · JVM** — On a day containing only period 7, its slot number is shown against the number of occupied slots. Show “Period 7” or use a denominator that represents the grid’s capacity.

`app/src/main/java/com/example/jadwal/ui/home/HomeUiState.kt:169`

### 33. Reminder health can say Healthy while Android blocks reminders

**Medium · Trace** — On Android 7–12, disable notifications for Jadwal. The permission helper always returns true on those versions. On channel-capable devices a muted reminder channel is also missed by the health check. Read app notification status and channel importance before reporting health.

`app/src/main/java/com/example/jadwal/notifications/AppPermissions.kt:20` · `app/src/main/java/com/example/jadwal/ui/misc/MiscScreen.kt:197` · `app/src/main/java/com/example/jadwal/notifications/PeriodAlarmReceiver.kt:52`

### 34. A daylight-saving gap can move the following week’s reminder an hour late

**Low · JVM** — In New York, reconcile after 04:00 on 8 March 2026 for a Sunday 02:35 class. The next reminder becomes 03:30 on 15 March instead of 02:30. The code adds a week to a timestamp already adjusted for the missing hour. Resolve the next date with the original wall-clock time.

`app/src/main/java/com/example/jadwal/notifications/WeeklyOccurrence.kt:38`

### 35. A time-zone change leaves the widget on the old clock

**Low · Trace** — The time-change receiver reconciles period alarms only. The widget’s existing midnight alarm and displayed day still use the old zone until another refresh. Reschedule midnight and refresh placed widgets in that receiver.

`app/src/main/java/com/example/jadwal/notifications/TimeChangeReceiver.kt:21` · `app/src/main/java/com/example/jadwal/widget/WidgetRefreshScheduler.kt:26`

### 36. An already delivered reminder can restore a deleted alarm

**Medium · Trace** — If reconciliation removes or reschedules a class before an in-flight receiver reaches rearm, the receiver arms next week using the old intent extras. The mutex serializes these operations but the later rearm never checks the current timetable. Verify the current slot and schedule before rearming.

`app/src/main/java/com/example/jadwal/notifications/PeriodAlarmReceiver.kt:33` · `app/src/main/java/com/example/jadwal/notifications/NotificationScheduler.kt:96` · `app/src/main/java/com/example/jadwal/notifications/NotificationScheduler.kt:120`

### 37. Home stays on yesterday when the date rolls over

**Low · Trace** — Leave Home on today and resume the same screen the following day. Recompute refreshes the subtitle and week but reuses yesterday’s selected index. Preserve an explicitly browsed day and advance the selection when the user was following today.

`app/src/main/java/com/example/jadwal/ui/home/HomeViewModel.kt:65` · `app/src/main/java/com/example/jadwal/ui/home/HomeViewModel.kt:359`

## In-app updates

### 38. Download Update can download a web page or the wrong APK

**Medium · JVM + trace** — With no APK assets the resolver returns the release page, and the downloader accepts any nonempty HTTP 200 body as an APK. With an ARM64 asset plus a universal APK, an ARM32 device without a dedicated asset gets the ARM64 one. Resolve a compatible APK first and open release pages in a browser.

`app/src/main/java/com/example/jadwal/update/ReleaseParser.kt:39` · `app/src/main/java/com/example/jadwal/update/ApkDownloader.kt:83` · `app/src/main/java/com/example/jadwal/ui/update/UpdateDialog.kt:454`

### 39. Granting install permission loses a completed background update

**Medium · Trace** — The stored download ID is cleared before installation is offered. Confirm while install permission is off and the dialog clears its URI before opening Settings. Returning has no pending file to retry. Keep the download reference until handoff or explicit dismissal.

`app/src/main/java/com/example/jadwal/update/ApkDownloader.kt:145` · `app/src/main/java/com/example/jadwal/ui/home/HomeScreen.kt:208` · `app/src/main/java/com/example/jadwal/ui/home/HomeViewModel.kt:214`

### 40. Cancel and retry can interfere with each other’s downloads

**Medium · Trace** — The direct downloader has a connection timeout but no read timeout. Cancellation is checked before blocking reads. A retry can reuse the same filename while cleanup from the old job is pending, allowing it to delete the retry’s file. Bound reads, isolate partial files and await cancellation before reusing a path.

`app/src/main/java/com/example/jadwal/update/ApkDownloader.kt:48` · `app/src/main/java/com/example/jadwal/update/ApkDownloader.kt:69` · `app/src/main/java/com/example/jadwal/update/ApkDownloader.kt:87` · `app/src/main/java/com/example/jadwal/ui/update/UpdateViewModel.kt:65`

### 41. An update with a build-metadata tag can be missed

**Low · JVM** — The checker reports v2.10.9+70 as no newer than 2.10.8. The comparison parser turns “9+70” into patch zero, while the standard parse function already strips metadata. Use one parser for both versions.

`app/src/main/java/com/example/jadwal/update/SemVer.kt:26`

### 42. A bad release response prevents automatic retries for 24 hours

**Low · Trace** — A successful HTTP response containing invalid JSON records the cooldown before parsing fails. A subsequent automatic check exits early even if the service has recovered. Record the timestamp after a valid release is parsed.

`app/src/main/java/com/example/jadwal/update/UpdateChecker.kt:30` · `app/src/main/java/com/example/jadwal/update/UpdateChecker.kt:44` · `app/src/main/java/com/example/jadwal/update/UpdateChecker.kt:52`

## APK and build scripts

### 43. The APK collector misses flavored builds and nested modules

**Medium · Shell** — A valid free/debug/output-metadata.json was skipped even with all variants selected. The module filter also missed features/school when called as --module :features:school. Discover metadata recursively below outputs/apk and normalize Gradle module paths.

`scripts/collect-apk.sh:55` · `scripts/collect-apk.sh:88`

### 44. APK eligibility rules skip real apps and accept dependency builds

**Low · Shell** — A legitimate contest-debug.apk was skipped because its name contains “test”. A vendor demo under node_modules with normal APK metadata was eligible. Use project module membership and actual variant information to identify app artifacts.

`scripts/collect-apk.sh:90` · `scripts/collect-apk.sh:123`

### 45. The APK dry run shows incorrect destination names on collisions

**Low · Shell** — Two modules produced different app-debug.apk files. The dry run predicted the same destination twice. A real fixture run correctly qualified the second filename. Reserve planned destinations in memory during dry runs.

`scripts/collect-apk.sh:154` · `scripts/collect-apk.sh:177`

### 46. SDK discovery ignores a working fallback path

**Low · Shell** — With a stale sdk.dir and a valid ANDROID_HOME, find_sdk returned failure. Test each candidate directory for existence before choosing one.

`scripts/lib.sh:26`

### 47. The version helper accepts zero as a positive version code

**Low · Shell** — The command bump-version.sh patch --code 0 --dry-run accepted a change from 67 to 0. Validate the numeric range before reporting or writing the version.

`scripts/bump-version.sh:86`
