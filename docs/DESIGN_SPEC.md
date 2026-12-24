# SpaceSaver – Design System & Screen Specification

Brand: **SpaceSaver** – "See what's filling your phone. Clear it safely."
Suggested Play title: `SpaceSaver: Storage Cleaner` (27/30 characters)
Platform: Android, Jetpack Compose, Material 3. Suggested minimum SDK: 26.
Logo: rounded square with three stacked storage bars; the top bar is short, showing freed space.
Related file: `ADS_AND_POLICY.md` (ad rules, consent, Play policy).

**Principle: honest cleaning.** Show real sizes, never invent junk, never use fear, and never delete without confirmation.

---
## 1. Features

| Feature                             | How it works                                    | Limit to explain to users                                                | Phase |
|-------------------------------------|-------------------------------------------------|--------------------------------------------------------------------------|-------|
| Storage overview                    | `StorageStatsManager`, MediaStore               | Some system space cannot be itemised                                     | 1     |
| Large media files                   | MediaStore, sorted by size (>50 / 100 / 500 MB) | Photos, videos and audio only                                            | 1     |
| Folder scan (documents, APKs, ZIPs) | User picks a folder (Storage Access Framework)  | Android blocks some folders, including the Downloads root on Android 11+ | 1     |
| Duplicate media                     | Group by size, then compare SHA-256             | Exact copies only                                                        | 1     |
| Screenshots                         | MediaStore folder filter                        | –                                                                        | 1     |
| Unused apps                         | `UsageStatsManager` (Usage access)              | User confirms every uninstall                                            | 1     |
| App cache                           | Shows size per app, opens that app's settings   | User taps "Clear cache" there                                            | 1     |
| Cleanup history                     | Saved locally                                   | Only cleanups made through SpaceSaver                                    | 1     |
| Storage reminder                    | Optional local notification                     | Off by default                                                           | 1     |
| Similar photos                      | On-device perceptual hash                       | Suggestions, not exact matches                                           | 2     |
| Video compressor                    | On-device re-encode                             | Lower quality; original kept until confirmed                             | 2     |
| Clear all app caches                | System prompt, Android 11+                      | Needs All files access and Play approval                                 | 2     |

**Not included:** RAM booster, battery saver, CPU cooler, antivirus, fake scan results.

---
## 2. Colours

### 2.1 Theme colours

| Token                | Light   | Dark    | Use                                         |
|----------------------|---------|---------|---------------------------------------------|
| `primary`            | #4F46E5 | #A5B4FC | Buttons, ring, active nav                   |
| `onPrimary`          | #FFFFFF | #1E1B4B | Text on primary                             |
| `primaryContainer`   | #E8E7FF | #2D2A5E | Highlight cards                             |
| `onPrimaryContainer` | #1E1B4B | #E8E7FF | Text on highlight cards                     |
| `background`         | #F7F7FC | #0F1020 | Screen                                      |
| `onBackground`       | #1A1B2E | #E8E8F5 | Text on screen                              |
| `surface`            | #FFFFFF | #191A2E | Cards                                       |
| `onSurface`          | #1A1B2E | #E8E8F5 | Main text                                   |
| `surfaceVariant`     | #EEEEF7 | #25273F | Chips, tracks                               |
| `onSurfaceVariant`   | #5A5F78 | #A3A7C2 | Secondary text                              |
| `outline`            | #DCDDEA | #343652 | Borders                                     |
| `error`              | #DC2626 | #F87171 | Delete actions and errors only              |
| `onError`            | #FFFFFF | #450A0A | Text on delete buttons                      |
| `accent` (extra)     | #0D9488 | #2DD4BF | Freed space, success icons (not small text) |
| `warning` (extra)    | #B45309 | #FBBF24 | Low storage                                 |

### 2.2 Storage chart colours

| Token         | Category       | Light   | Dark    |
|---------------|----------------|---------|---------|
| `chartApps`   | Apps           | #4F46E5 | #A5B4FC |
| `chartVideos` | Videos         | #EC4899 | #EC4899 |
| `chartPhotos` | Photos         | #F59E0B | #F59E0B |
| `chartAudio`  | Audio          | #0D9488 | #0D9488 |
| `chartOther`  | Other / system | #94A3B8 | #94A3B8 |

### 2.3 Usage rules
- Never use red to scare users about storage.
- Always pair colour with a label or icon.
- Text contrast must be at least 4.5:1.

### 2.4 Changing colours later
- All in-app hex values live only in `ui/theme/AppColors.kt`.
- Screens use `MaterialTheme.colorScheme` or `AppTheme.extra`, never `Color(0x...)`.
- Name colours by purpose (`primary`, `accent`), not by appearance (`indigo`, `teal`).
- Icons and illustrations are tinted from the theme, with no fixed colours inside.
- Native ad cards use the same theme colours.
- Keep Android dynamic colour (Material You) off so the brand colours stay consistent.
- After any change, recheck contrast in light and dark mode and update the tables above.
- Update separately: launcher icon, splash (`res/values/colors.xml` and `res/values-night/colors.xml`), Play Store graphics.

---
## 3. Typography, spacing and shape

| Style    | Size / line height | Weight   | Use                 |
|----------|--------------------|----------|---------------------|
| Display  | 40/48              | Bold     | Freed-space total   |
| Headline | 28/34              | Bold     | Onboarding, results |
| Title    | 20/26              | SemiBold | Top bar, sections   |
| Body     | 15/22              | Regular  | Main content        |
| Small    | 13/18              | Regular  | File details        |
| Label    | 12/16              | Medium   | Tags, captions      |

- Font: Roboto / system sans
- 4dp grid; spacing scale 4 · 8 · 12 · 16 · 20 · 24 · 32
- Screen gutter 20dp
- Card radius 20dp, 1dp outline, no shadow
- Button radius 16dp, height 54dp
- Touch targets at least 48dp
- Icons: Material Symbols Rounded, 24dp
- Reference width 360–411dp; content max width 600dp, centred on larger screens
- Support 200% font scale and TalkBack

---
## 4. Components

| Component                           | Spec                                                       |
|-------------------------------------|------------------------------------------------------------|
| `StorageRing`                       | 200dp ring; used / total in the centre                     |
| `CategoryBar`                       | Segmented bar with legend                                  |
| `CleanupCard`                       | Icon, title, real reclaimable size, chevron                |
| `FileRow`                           | Thumbnail, name, folder, date, size, checkbox              |
| `MediaGrid`                         | 3 columns with size badge and checkbox                     |
| `AppRow`                            | Icon, name, last used, app size, cache size                |
| `SelectionBar`                      | Sticky: "12 selected · 1.4 GB" and action                  |
| `PrimaryButton` / `SecondaryButton` | Filled / outlined                                          |
| `DangerButton`                      | `error` colour; final delete action only                   |
| `PermissionCard`                    | What, why, Allow, Not now                                  |
| `StateView`                         | Loading, empty, error, permission denied                   |
| `AdSlot`                            | "Ad" label, separated from controls; no space until loaded |

---
## 5. Navigation

```text
Splash → Onboarding (first run) → Home

Bottom nav: Home · Clean · Apps · Settings

Home  → Category detail · Cleanup tools · History
Clean → Large files · Duplicates · Screenshots · Folder scan
        → Review → System confirmation (where available) → Result → Done → Home
Apps  → Unused apps → System uninstall
      → App cache → Android app settings → Return and re-measure
```

- Ask for each permission only when its feature is first opened.
- If the user taps "Not now", the rest of the app keeps working.
- Bottom-nav tabs keep their state.
- Back on Home exits the app, with no dialog or ad.

---
## 6. Screens

| #  | Screen                 | Content and states                                             | Ads                                    |
|----|------------------------|----------------------------------------------------------------|----------------------------------------|
| 1  | Splash                 | Logo; no artificial delay                                      | None                                   |
| 2  | Onboarding             | 2 pages: what it does; you approve every deletion              | None                                   |
| 3  | Permission explanation | Reason, Allow, Not now; link to settings if permanently denied | None                                   |
| 4  | Home                   | Ring, category bar, cleanup cards; loading and error states    | Native, below cards                    |
| 5  | Category detail        | Largest items, sort and filter; empty state                    | Banner                                 |
| 6  | Clean                  | List of cleanup tools                                          | Native, after list                     |
| 7  | Scanning               | Real progress, Cancel                                          | None                                   |
| 8  | Large files            | Size filters, multi-select; empty and partial-access states    | None                                   |
| 9  | Duplicates             | Groups; one copy always kept; empty state                      | None                                   |
| 10 | Screenshots            | Grid grouped by month; empty state                             | None                                   |
| 11 | Folder scan            | Folder picker, results; blocked-folder message                 | None                                   |
| 12 | Review                 | Items, total size, Trash or Delete                             | None                                   |
| 13 | Result                 | Space freed or moved to trash, failed items, Done              | Native; capped interstitial after Done |
| 14 | Apps                   | Unused / Largest / Cache tabs; usage-access-denied state       | Banner                                 |
| 15 | App detail             | Size, cache, last used, actions                                | None                                   |
| 16 | History                | Date, type, space freed; empty state                           | Banner                                 |
| 17 | Settings               | Theme, language, reminders, ad privacy choices                 | Rewarded card                          |
| 18 | Privacy, Terms, About  | Text and links                                                 | None                                   |

- No ads on empty, loading, error or permission-denied states.
- Themes: Light, Dark, System default.
- Languages: English, हिन्दी, ગુજરાતી, System default.

---
## 7. Safety and honesty rules
1. Nothing is preselected, except extra copies in exact-duplicate groups.
2. At least one file in every duplicate group must remain.
3. Always show item count and total size before deletion.
4. Use system confirmation for media: `createTrashRequest` / `createDeleteRequest` on Android 11+. Older versions and folder-scan files need an in-app confirmation.
5. Offer Trash only where Android supports it. Otherwise, say clearly that deletion is permanent.
6. Trash does not free space until it is emptied. Say "Moved to trash", not "Freed".
7. Report only confirmed deletions, and list any that failed.
8. Re-measure cache after the user returns from Android settings.
9. Explain that cache can grow back.
10. If usage data is missing, say "No usage recorded", not "Never used".
11. Hide system apps from uninstall suggestions.

**Wording**

| Use                      | Avoid                      |
|--------------------------|----------------------------|
| "2.1 GB of large videos" | "2.1 GB of junk found!"    |
| "Storage is 92% full"    | "Your phone is in danger!" |
| "Review 14 files"        | "Fix now"                  |

---
## 8. Permissions

| Permission                              | Purpose                        | Notes                                           |
|-----------------------------------------|--------------------------------|-------------------------------------------------|
| `READ_MEDIA_IMAGES`, `READ_MEDIA_VIDEO` | Find photos and videos         | Android 13+; Play declaration                   |
| `READ_MEDIA_VISUAL_USER_SELECTED`       | Partial photo access           | Android 14+; show "Only selected items scanned" |
| `READ_MEDIA_AUDIO`                      | Find audio                     | Android 13+                                     |
| `READ_EXTERNAL_STORAGE`                 | Media on Android 12 and below  | Set `maxSdkVersion=32`                          |
| `WRITE_EXTERNAL_STORAGE`                | Delete on older Android        | Set `maxSdkVersion=29`                          |
| `PACKAGE_USAGE_STATS`                   | Last used, app and cache sizes | Special access screen                           |
| `REQUEST_DELETE_PACKAGES`               | Open uninstall prompt          | User confirms                                   |
| `POST_NOTIFICATIONS`                    | Reminders                      | Android 13+, optional                           |

**Do not use in v1:** `MANAGE_EXTERNAL_STORAGE`, `QUERY_ALL_PACKAGES`, or Accessibility Service to automate taps. List apps with a launcher-intent `<queries>` entry.