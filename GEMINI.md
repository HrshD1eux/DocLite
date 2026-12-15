# DocLite (`com.HrshD1eux.DocLite`) — Engineering Constitution & Architecture Guide

> **Role of this document**: Canonical engineering specification and non-negotiable standards for human contributors and Gemini agents working on **DocLite**. Every code change, refactor, dependency change, and PR must uphold these rules. **Update this `GEMINI.md` after every meaningful edit** (engine changes, new dependencies, DB migrations, UI/architecture updates, or new invariants).

---

## 1. What DocLite Is & Core Mission

DocLite is a **100% offline-first, privacy-respecting Android document viewer, editor, PDF annotator, and local bank statement analyzer**.

- **Zero cloud uploads**: All document parsing, rendering, editing, formula evaluation, printing, PDF export, and financial parsing execute locally on-device.
- **Native speed over enterprise bloat**: Modern Office formats (`.docx`, `.xlsx`, `.pptx`) run on custom Kotlin streaming `ZipFile` + `XmlPullParser` engines with non-destructive ZIP delta saves—never heavy desktop XMLBeans/OOXML DOM loaders. PDF viewing/selection/tiling runs on native Google PDFium.

---

## 2. Features & How Each Engine Works

| Feature / Format | Core Classes | How It Works Under the Hood |
| :--- | :--- | :--- |
| **Word (`.docx`, `.doc`)** | `WordEngine`, `WordViewModel`, `WordEditorScreen`, `WordPdfExporter` | `.docx`: Streaming `XmlPullParser` parses `word/document.xml`, `styles.xml` (`w:basedOn` inheritance + `w:docDefaults`), `numbering.xml` (multi-level list labels & indentation), merged cells (`w:gridSpan`, `w:vMerge`), embedded media (`word/media/*`), and `header*.xml`/`footer*.xml`. Unmodified paragraphs/tables/drawings store `rawXml` for non-destructive ZIP delta saves. `.doc`: Read via Apache POI `HWPFDocument` + UTF-16LE/ASCII fallback. Displays **A4 Mode** & **Flow Mode** with continuous `ContinuousParagraphBlockEditor`, undo/redo, Print, and vector PDF export (`android.graphics.pdf.PdfDocument` + PDFBox fallback). |
| **PDF Viewer & Annotator (`.pdf`)** | `PdfEngine`, `PdfViewModel`, `PdfAnnotatorScreen`, `PdfModels` | Native **PDFium** (`io.legere:pdfiumandroid`) handles document opening, password decryption, aspect ratios, full-page rendering, proportional-overscan cropped viewport vector tiling (`renderPageRegion` across `115%..2000%` (`20x`) zoom, up to `40,000px` virtual width capped cleanly at `maxTileDimPx = 3072` / `7.5M` pixels with subpixel `RectF` canvas draw and `snapshotFlow` scroll/pan tracking), text search, and character-level inline text selection (`PdfTextPage.textPageGetCharIndexAtPos`, `textPageGetRect`, `mapDeviceCoordsToPage`). Annotations (`HIGHLIGHT`, `UNDERLINE`, `FREE_DRAW`, `STICKY_NOTE`, plus interactive Eraser, color swatches, Undo, and drag-to-markup over PDFium text/scanned regions) persist in Room DB (`PdfAnnotationEntity`). Export (`exportAnnotatedPdf`) loads via seekable `MemoryUsageSetting.setupMixed(...)`, flattens translucent highlights (`PDExtendedGraphicsState`), underlines, and round-cap freehand strokes via `pdfbox-android`, and prunes stale `cacheDir/pdf_exports/` files. `probeNativePdfium()` guards against `InitLock` deadlocks under host JVM/Robolectric, while `PdfiumDeviceInstrumentedTest` verifies native PDFium JNI (including `20x` zoom vector region crops) and export round-trips on Android. |
| **Excel & CSV (`.xlsx`, `.xls`, `.csv`)** | `ExcelEngine`, `FormulaEngine`, `ExcelViewModel`, `ExcelEditorScreen` | `.xlsx`: Streaming `XmlPullParser` over `xl/workbook.xml`, `sharedStrings.xml`, `styles.xml` (date number formats), and `xl/worksheets/sheet*.xml`; saves via non-destructive ZIP delta patching (splicing only `<sheetData>` while keeping charts, drawings, themes, and untouched ZIP entries). `.xls`: Binary OLE2 read via `HSSFWorkbook` (`poi` core). `.csv`: `OpenCSV`. In-memory `FormulaEngine` evaluates `SUM`, `AVERAGE`, `MIN`, `MAX`, `COUNT`, `IF`, `VLOOKUP`, `INDEX`, `MATCH`, `ROUND`, `CONCAT`/`CONCATENATE`, `TODAY`. Grid UI uses sticky column headers (`A, B, C...`), zoom-scaled cell metrics, and resizable columns/rows. |
| **PowerPoint (`.pptx`)** | `PowerPointEngine`, `PowerPointViewModel`, `PowerPointEditorScreen` | Streaming `XmlPullParser` reads `ppt/presentation.xml` + `slides/slide*.xml` shape text boxes; saves via non-destructive ZIP delta patching of `<p:txBody>` inside matching shape IDs (`cNvPr`), preserving themes, slide masters/layouts, media, and untouched shapes. Legacy `.ppt` throws `UnsupportedOperationException`. |
| **Bank Statement Analyzer** | `BankStatementParser`, `BankStatementViewModel`, `BankStatementAnalyserScreen` | Offline ingestion of CSV (`OpenCSV`), Excel (via `ExcelEngine`), and digital/password-protected PDFs (via `PDFBox` `PDFTextStripper` sorted by position). Heuristically classifies credits/debits, verifies running balance deltas, aggregates party-wise inflow/outflow summaries, and presents scrollable responsive breakdown cards. |
| **Plain Text & Image Viewer** | `TextEditorScreen`, `TextViewModel`, `ImageViewerScreen`, `ImageViewModel` | Fast local text/code inspection & editing; image viewing via Coil (`coil-compose`) with pinch/pan. |
| **Local File Management & Trash** | `FileRepository`, `DocumentRepository`, `SettingsRepository`, `FileManagerScreen`, `SettingsScreen` | Local storage scanning (ignoring `.trash`/cache/Android system dirs), recent/favorite tracking, optional app/file password hashes, 30-day soft Trash retention (`TrashedFileEntity` auto-purged on launch), system Print (`DocumentPrintHelper` via `PrintManager`), and external `ACTION_VIEW` intent handling with `UriResolver`. |

---

## 3. Verified Tech Stack & Dependencies

- **Language & Build**: Kotlin `2.0.21`, AGP `9.1.1`, Java `11` bytecode target, KSP `2.0.21-1.0.28`, `minSdk = 26`, `compileSdk = 36`, `targetSdk = 36`.
- **UI**: Jetpack Compose (`compose-bom = 2024.09.00`), Material 3 (`material3`), `material-icons-extended`, `navigation-compose = 2.8.9`, `activity-compose = 1.10.1`, `coil-compose = 2.7.0`.
- **Architecture & Async**: Manual constructor DI container (`AppContainer` + `AppViewModelProvider`), MVVM with `StateFlow` / sealed `UiState`, `kotlinx-coroutines` `1.10.2`.
- **Persistence**: Room `2.7.0` (`AppDatabase`, schema v4, explicit `MIGRATION_2_3`, `MIGRATION_3_4`), Jetpack DataStore Preferences `1.1.7`.
- **Document / PDF / Data Engines**:
  - `io.legere:pdfiumandroid:1.0.32` (PDF rendering, tiling, text search, character selection)
  - `com.tom-roush:pdfbox-android:2.0.27.0` (annotated PDF export flattening, `BankStatementParser` text extraction, Robolectric PDF fallback)
  - `org.apache.poi:poi:4.1.2` + `poi-scratchpad:4.1.2` (strictly for legacy binary OLE2 `.doc` and `.xls`; **`poi-ooxml`, `xmlbeans`, `stax-api`, and `aalto-xml` are permanently banned**)
  - `com.opencsv:opencsv:5.9` (CSV spreadsheets & bank statements)
- **Testing**: JUnit `4.13.2`, Robolectric `4.16.1`, Roborazzi `1.59.0`, `kotlinx-coroutines-test`, AndroidX Test (`core`, `junit`, `espresso-core`).

---

## 4. Architecture & Package Layout

Single-module Clean MVVM + manual DI (`com.HrshD1eux.DocLite`):

- `DocLiteApplication.kt`, `MainActivity.kt` — App initialization, `AppContainer`, deep-link / `ACTION_VIEW` intent routing (`opened_external_files`), 30-day trash cleanup.
- `core/di/` — `AppContainer`, `AppViewModelProvider` (`ViewModelProvider.Factory`).
- `core/utils/` — `UriResolver`, `DocumentPrintHelper`.
- `core/update/` — `UpdateManager`.
- `database/` — `AppDatabase`, `dao/*`, `entity/*` (`recent_files`, `favorite_files`, `pdf_annotations`, `document_metadata`, `password_protection`, `trashed_files`).
- `models/` — Immutable domain models (`WordModels`, `PdfModels`, `ExcelModels`, `PowerPointModels`, `DocumentFile`, `DocumentFormat`, `AppSettings`).
- `office/` — Pure/Android engine layer (`word/`, `pdf/`, `excel/`, `powerpoint/`). **No Compose imports inside `office/`** (except `PdfModels` / color helpers where pure Kotlin models expose convenience Compose `Color` getters).
- `bankstatement/` — Financial statement `model/`, `parser/`, and `ui/`.
- `repository/` — `DocumentRepository`, `FileRepository`, `SettingsRepository`.
- `ui/` — `navigation/DocLiteNavigation`, `theme/`, shared `components/`, and feature `screens/*` (paired `Screen.kt` + `ViewModel.kt`).

---

## 5. Rules to NEVER Break ("No Bloat / No Vibecode" Invariants)

1. **Zero OOXML XMLBeans / POI-OOXML Bloat**: Never re-add `poi-ooxml`, `poi-ooxml-schemas`, `xmlbeans`, `stax-api`, or `aalto-xml`. Modern `.docx`, `.xlsx`, and `.pptx` MUST use streaming `ZipFile` + `XmlPullParser` + non-destructive delta saves.
2. **Never Corrupt Files Silently on Save**: Never strip charts/drawings/media/styles/formulas silently, and never overwrite legacy binary formats (`.doc`, `.xls`, `.ppt`) with OOXML ZIP bytes under a legacy filename/URI—either preserve, prompt **Save As (`.docx`/`.xlsx`)**, or block safely.
3. **Zero Cloud Telemetry / Closed SDKs**: No Firebase, GMS Analytics, Crashlytics, ads, or outbound tracking. Keep F-Droid / offline-first compliance intact.
4. **Never Touch Protected Branding Assets Unasked**: Never overwrite or modify `logo.png` or `logo.svg`.
5. **No Half-Baked "Vibecoded" UI**:
   - No fake placeholder buttons (e.g., hardcoded coordinates or stub "Save" buttons that no-op). Every visible control must work end-to-end.
   - No `Log.d`/`println` debug spam or commented-out code blocks committed to `main`.
   - No multi-hundred-line monolithic Composables with nested duplicated styling/gesture blocks—extract cohesive, named, single-purpose Composables and shared helpers.
   - Preserve comments and docstrings unrelated to your change; comment non-obvious *why*, never obvious *what*.
6. **Always Inspect Third-Party Library Internals Before Coding Against Them**: Verify exact signatures/threading/ABI/Kotlin-metadata behavior (e.g., `PdfiumCore`'s `InitLock` deadlock on host JVM).

---

## 6. Coding, Architecture & Quality Standards

### Kotlin & God-Grade Engineering Discipline
- **Explicit Sealed `UiState`**: Screens consume `StateFlow<*UiState>` via `collectAsStateWithLifecycle()`. Never expose `MutableStateFlow` publicly.
- **Strict Layer Boundaries**:
  - `ui/` observes ViewModel state and dispatches user intents; **zero** file I/O, XML parsing, or `ZipFile`/`PDDocument`/`PdfiumCore` calls inside `@Composable` functions.
  - `ViewModel` coordinates repositories & coroutines (`viewModelScope`) and maintains immutable state snapshots; **never** hold an `Activity`/`Context` reference inside a `ViewModel`.
  - `office/` engines own streaming I/O, locking (`renderLock`), temp file cleanup in `finally`, and OOM guards on `Dispatchers.IO`.
- **Single-Purpose Helpers & Uniform Handling**: Do not copy-paste XML parsers, gesture handlers, or color math across screens/engines—extract clean shared functions. Avoid magic numbers without named constants.

### Jetpack Compose & Material 3 UI/UX Guidelines
- **Edge-to-Edge & Keyboard Safety**: Every editable screen must handle `WindowInsets` (`statusBars`, `navigationBars`, `.imePadding()`), keeping active text fields and cursor lines scrolled cleanly into view (`BringIntoViewRequester`) above the soft keyboard and floating toolbars.
- **Gesture & Scroll Harmony**:
  - Two-finger pinch zoom (`touchCount > 1`) must anchor around `calculateCentroid(useCurrent = false)` (`focalShift + panOffset * zoomRatio`) rather than drifting around screen center.
  - Single-finger zoomed pan (`scale > 1.05f`) must allow smooth 2D X+Y panning up to content edges before handing vertical overflow cleanly back to `LazyColumn`/`LazyVerticalGrid`, without stealing drawing/text-selection drags.
  - Never use unbounded `transformable` translation offsets over scrollable grids.
- **Stable Keys & Allocation Discipline**: Always supply stable `key`s to `LazyColumn`/`LazyRow` `items(...)`; wrap `asImageBitmap()`, `Path`, `VisualTransformation`, and heavy lists in `remember(...)`; never allocate bitmaps inside `Canvas { ... }` or composition pass.
- **Consistent Material 3 Tokens**: Use `MaterialTheme.colorScheme` / `typography` tokens for chrome and dialogs; reserve explicit light paper colors (`Color.White`, `#1F497D`, `#1E293B`) strictly for WYSIWYG document pages/cards where print contrast demands it. Support dark/light system chrome cleanly.

### Lifecycle & State Management
- Cancel in-flight search, tile-render, selection, and loading `Job`s on re-load and in `ViewModel.onCleared()`.
- Close native handles (`PdfiumCore` / `PdfDocument` / `PdfPage` / `PdfTextPage`, `ZipFile`, `PDDocument`) deterministically using `.use { }` or synchronized `close()` in `onCleared()` / `finally`.
- Preserve dirty-state guards (`isModified` + `BackHandler` unsaved prompt) and SAF **Save As** fallback whenever an external `content://` URI (`opened_external_files` or read-only provider) cannot be overwritten in-place.

### Database & Local Storage (Room & DataStore)
- Every schema edit to `AppDatabase` **must** increment `version` and provide an explicit non-destructive `Migration` (`MIGRATION_X_Y`) + unit test verifying migration integrity. **Never** enable `fallbackToDestructiveMigration()` in production.
- Add `@Index` on frequently queried foreign keys (`fileUri`). Keep heavy binary data (images, cached PDFs) on disk inside `context.cacheDir`/`filesDir`, storing only lightweight metadata/URIs/JSON points in Room.
- Use `UriResolver` for all `content://` and `file://` opens, displays names, and SAF `"wt"`/`"w"` writes.
- Auto-clean temporary cache files (`createTempFile`) inside `finally` or `close()`.

### Security & Privacy Guidelines
- Never log document text, file contents, passwords, or bank transaction rows in `Log.*`.
- Hash stored lock passwords with a salt/digest before saving in `PasswordProtectionEntity`—never persist plaintext user passwords.
- Never load untrusted XML with XXE enabled (keep `XmlPullParser` clean without external entity expansion).
- Respect Scoped Storage & `FileProvider` URI grants (`FLAG_GRANT_READ_URI_PERMISSION`, no `file://` URI exposure in outbound `Intent`s).

### Performance & Resource Management
- **Strict Bitmap Budget**: Bound full-page renders (`maxPixels`), crop viewport tiles cleanly (`renderPageRegion`, `maxTileDimPx <= 1600`), keep `LruCache` sized as a safe fraction of `Runtime.getRuntime().maxMemory()`, and avoid retaining stale large bitmaps across page/document switches.
- **PDFium / PDFBox Memory Rule**: Always open `PDDocument` with `MemoryUsageSetting.setupMixed(...)` or `setupTempFileOnly()` when mutating/exporting PDFs so large files do not exhaust Java heap.
- **Streaming I/O**: Parse `.docx`, `.xlsx`, and `.pptx` entries via streams—never load an entire multi-megabyte worksheet DOM or `sharedStrings` tree into redundant intermediate copies.

### Testing Guidelines
- **Unit & Integration Tests** (`app/src/test/`): Every bug fix or engine feature requires deterministic tests covering both normal paths and edge/corrupt inputs. Keep host JVM Robolectric guards (`probeNativePdfium()`) honest—never silently fake coverage of native rendering in JVM tests.
- **On-Device / Emulator Verification** (`adb` / `androidTest`): Whenever native JNI (`PdfiumCore`), multi-touch gestures, `PrintManager`, or IME changes are made, build and verify directly on a connected Android device/emulator (`adb`) or instrumentation tests.
- Never mark tests as passing unless executed *after the final edit* with zero failures and zero skipped assertions.

### Git & Code Change Standards
- Work incrementally in focused, verified steps. Keep line endings clean and diffs minimal/scoped to the task.
- Never commit generated build artifacts, keystores, local secrets (`local.properties`), or debug scratch files.
- Commit messages must clearly summarize the architectural/user-facing change.

---

## 7. Gemini Agent Instructions & Auditing Protocol

When acting on this repository, assume the role of a **Senior Android Engineer & Security/Reliability Auditor**:
1. **No Sugarcoating**: State real limits, unverified paths, and failure modes plainly. Never report code as "production ready" unless file corruption risks, OOM paths, UI dead controls, and real-device tests are closed.
2. **Locate Before Reading, Verify Before Claiming**: Read the exact files and run `gradlew.bat` / `adb` checks after final edits. Only report file paths, symbol names, build timings, and test counts directly observed in files/tool output.
3. **Plan Complex Engine Changes First**: For multi-file engine or UI overhauls, present a clear implementation plan with exact file changes and risk areas, wait for user approval when requested, then implement cleanly.
4. **Update `GEMINI.md` After Every Significant Edit**: Before finishing any feature, refactor, dependency update, or engine fix, update the relevant sections of `GEMINI.md` (engines, dependencies, invariants, known constraints) so `GEMINI.md` never goes stale.

---

## 8. Definition of Done (DoD)

A task is **NOT done** until every applicable gate passes:
- [ ] All code adheres to layer boundaries, Jetpack/M3 UI/UX guidelines, resource cleanup, and zero-bloat invariants.
- [ ] Zero compiler errors and zero new Kotlin deprecation/unchecked warnings (`compileDebugKotlin` clean).
- [ ] Unit/integration tests updated for the change; full `gradlew.bat testDebugUnitTest --no-daemon` passes with **0 failed, 0 skipped**.
- [ ] `gradlew.bat assembleDebug --no-daemon` succeeds cleanly.
- [ ] Real-device / emulator verification completed via `adb` whenever native JNI (PDFium), gestures, printing, SAF URIs, or IME behavior changed (or explicitly flagged as unverified if no device is available).
- [ ] `GEMINI.md` updated to reflect any changed architecture, libraries, behaviors, or rules.
- [ ] Changes staged/committed cleanly (without untracked junk) and verified via `git status`.
