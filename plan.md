Below is a full project spec for **V1**: “Scan → auto-crop/flatten/enhance → PDF saved locally → listed in app → one-tap email compose (user hits Send)”. It’s written so a dev can implement without guessing.

---

# 1. Product definition

## 1.1 Goal

A minimal Android scanner app that:

1. Captures a document with automatic border detection
2. Applies perspective correction + enhancement (contrast/cleanup)
3. Generates a PDF
4. Stores the PDF privately on-device
5. Shows a list of captured scans as the default screen
6. On creation (and optionally from list), opens an email compose with PDF attached and recipient prefilled from Settings

## 1.2 Non-goals (explicitly out of scope for V1)

* Fully automatic background email sending (no backend in V1)
* User accounts / login
* Cloud sync / multi-device sync
* OCR / searchable PDFs
* Batch scanning with multi-document inbox management beyond “single scan result”
* Sharing to anything other than email (we can still implement “Share” later, but not required)
* Importing existing PDFs/images into the list

## 1.3 Target platform / SDK

* **minSdk: 29 (Android 10)**
* **targetSdk: 34 (Android 14)** (or latest installed)
* **compileSdk: 34**

Rationale: modern storage model, no legacy external storage permissions, minimal API branching.

---

# 2. Core user experience

## 2.1 Navigation structure

Two top-level destinations:

* **Home (default)**: list of scans + FAB
* **Settings**: recipient email + subject template (+ optional toggles)

Navigation model:

* Home has an app bar with:

  * Title: app name
  * Action: Settings (gear icon)
* Settings has back navigation to Home

## 2.2 Home screen (Scan list)

### UI elements

* App bar:

  * Title: “Scans” (or app name)
  * Action icon: Settings
* Body:

  * If empty:

    * Empty state text: “No scans yet”
    * Subtext: “Tap + to scan a document”
  * Else:

    * List of scan items sorted by **createdAt DESC**
* FAB:

  * “+” icon
  * On press: start scan capture flow

### Scan list item (minimum)

* Primary text: `displayName` (e.g. “Scan Feb 25, 13:42”)
* Secondary text: `createdAt` formatted (or “Sent” status)
* Status chip/icon:

  * “Not sent” if `sentAt == null`
  * “Sent” if `sentAt != null`
* Overflow menu (⋮):

  * “Email” (compose email with attachment)
  * “Open” (open PDF viewer)
  * “Rename” (optional V1; can be V1.1)
  * “Delete”

### Item tap behavior

* Tap item: open PDF (in external viewer) using content URI via FileProvider.

---

## 2.3 Settings screen

### Fields (V1 required)

1. **Recipient email address** (single line input)

   * Validation: must match basic email pattern (not perfect, but reasonable)
   * Error state if invalid: disable “Send” actions until valid OR show warning and still allow manual compose

### Optional fields (recommended for V1)

2. Default email subject (template)

   * Default: “Scan”
   * Supports placeholders:

     * `{date}` (local date)
     * `{time}` (local time)
     * `{name}` (scan displayName)
   * Example default: “Scan {date} {time}”

3. Toggle: “Open email composer automatically after scan”

   * Default: ON
   * If OFF: just saves scan; user can email from list later

### Persistence

* Use **DataStore Preferences**:

  * `recipient_email: String`
  * `subject_template: String`
  * `auto_email_after_scan: Boolean`

---

# 3. Functional requirements

## 3.1 Scan capture pipeline (V1)

### Requirements

* Border detection (document edges)
* Perspective correction (flatten)
* Enhancement (at least “auto” mode; ML Kit provides)
* Export to PDF
* Output stored locally in app-private storage

### Implementation choice

Use **ML Kit Document Scanner** (preferred for “super easy”).

* Input: camera capture flow (provided by ML Kit)
* Output: PDF and/or pages

### Behavior details

* User taps FAB:

  * If camera permission not granted: request
  * Launch ML Kit document scanner UI
* On successful scan:

  * Receive result containing a PDF URI OR pages
  * Copy/export result into app storage (see Storage spec)
  * Create DB row in Room
  * If settings `auto_email_after_scan == true`:

    * Launch email compose with attachment
  * Return to Home, list refreshed

### Cancellation

* If user cancels scanning: return to Home, no changes

### Failure modes

* If ML Kit fails:

  * Show error: “Scan failed. Please try again.”
  * Log error (local logging); no crash
* If file writing fails:

  * Show error: “Couldn’t save the PDF.”
  * Do not insert DB row

---

## 3.2 PDF storage and retrieval

### Requirements

* Stored privately without storage permissions
* Accessible for:

  * Open in viewer
  * Attach to email intent
* Deleting a scan removes both DB record and file

---

## 3.3 Email compose flow (V1)

### Requirements

* Must use the user’s installed email app/account
* Must prefill:

  * To: recipient from settings (if set)
  * Subject: derived from subject template
  * Attachment: PDF
* Must not send automatically (user taps Send)

### Behavior

* On scan completion (if auto-email enabled) OR from list “Email”:

  * Build email Intent:

    * `ACTION_SEND`
    * `type = "application/pdf"`
    * `EXTRA_EMAIL = arrayOf(recipientEmail)` (if non-empty)
    * `EXTRA_SUBJECT = computedSubject`
    * `EXTRA_STREAM = pdfContentUri` (FileProvider)
    * `FLAG_GRANT_READ_URI_PERMISSION`
  * Start chooser:

    * Title: “Send scan”
  * After returning to app:

    * Do **not** assume it was sent successfully
    * Optional: user can manually mark as sent? (Skip in V1)
    * V1 “Sent” status handling: only update `sentAt` when user explicitly taps a “Mark as sent” action OR never set it in V1.

      * Recommended: keep V1 simple: **don’t track Sent** (or track “email opened” which is misleading).
      * If you want status: add explicit “Mark as sent” in overflow (user-controlled).

**Recommendation:** In V1, avoid fake “Sent” detection. Either:

* Remove status entirely, or
* Add “Marked sent” manual toggle.

---

# 4. Data & storage spec

## 4.1 Local database (Room)

### Entity: `ScanEntity`

Fields:

* `id: Long` (PK, auto)
* `createdAt: Long` (epoch millis)
* `displayName: String`
* `fileName: String` (e.g. `scan_20260225_134233.pdf`)
* `pageCount: Int?` (nullable; ML Kit may provide)
* `markedSentAt: Long?` (nullable; manual mark)
* `lastRecipientEmail: String?` (nullable; store settings value used at time of compose)

Indexes:

* index on `createdAt` (for sorting)

### DAO

* `getAll(): Flow<List<ScanEntity>>` ordered by createdAt desc
* `insert(scan): Long`
* `deleteById(id)`
* `updateDisplayName(id, name)` (optional)
* `markSent(id, timestamp)` (optional)

## 4.2 File storage layout

Root: `context.filesDir/scans/`

Naming:

* `scan_YYYYMMDD_HHMMSS.pdf`
* Also store a displayName for UI separate from filename.

Optional (for thumbnails):

* `context.filesDir/scans/thumbs/scan_...jpg`

## 4.3 FileProvider

Expose only:

* `filesDir/scans/`

So attachments can be shared with email apps.

---

# 5. Permissions & privacy

## 5.1 Permissions required

* `android.permission.CAMERA`

No storage permissions.

## 5.2 Privacy disclosures

* App stores scans locally in app-private storage.
* App shares a scan only when user triggers email compose.
* No data leaves device in V1 except through user’s email app.

---

# 6. Technical architecture

## 6.1 Language & UI

* Kotlin
* UI: choose one (recommended):

  * Jetpack Compose + Material 3
  * (Views acceptable, but Compose is faster)

## 6.2 Modules (single-module is fine)

* `app` module only for V1.

Package structure (example):

* `ui/` (screens, components)
* `data/` (Room db, entities, dao)
* `settings/` (DataStore)
* `scanning/` (ML Kit integration)
* `sharing/` (email intent + file provider helpers)
* `util/` (formatting, time, validation)

## 6.3 Background work (optional)

Not required. Email compose is foreground.
If you later add thumbnail generation, can use coroutines/Dispatchers.IO.

## 6.4 State management

* ViewModels for Home and Settings
* Home VM collects scans Flow from Room
* Settings VM reads/writes DataStore

---

# 7. Detailed flows

## 7.1 App launch

1. Home screen loads
2. Home VM subscribes to `dao.getAll()`
3. Display list or empty state

## 7.2 New scan flow (happy path)

1. User taps FAB
2. If camera permission missing:

   * request permission
   * if denied: show message and stop
3. Launch ML Kit scanner UI
4. User captures document, edges detected, enhanced
5. Result returns with PDF URI
6. App copies PDF into `filesDir/scans/scan_...pdf`
7. Insert ScanEntity
8. If `auto_email_after_scan` true:

   * Compose email with attachment
9. Return to Home; new scan appears at top

## 7.3 Email from existing scan

1. User taps overflow → Email
2. Read settings recipient + subject template
3. Compose email intent with attachment
4. Start chooser

## 7.4 Delete scan

1. User taps overflow → Delete
2. Confirm dialog:

   * “Delete this scan?”
3. On confirm:

   * delete file
   * delete db row
4. UI updates

## 7.5 Open scan

1. User taps item or overflow → Open
2. Build `ACTION_VIEW` intent with `application/pdf` and FileProvider content URI
3. Start chooser if multiple viewers

---

# 8. Error handling requirements

## 8.1 Permission denied

* Show snackbar/dialog:

  * “Camera permission is required to scan.”
  * Action: “Grant” opens app settings (optional)

## 8.2 No email app available

* If intent resolution fails:

  * Show dialog: “No email app found.”

## 8.3 File provider / URI errors

* Catch exceptions when creating URI or starting activity
* Show: “Couldn’t share the file.”

## 8.4 Corrupt/missing file

If DB points to missing file:

* Show item with warning “File missing”
* Provide “Remove from list” action (deletes DB row)

---

# 9. Validation rules

## 9.1 Email validation

* Accept blank (means user will choose in email app)
* If non-blank:

  * Must match basic regex
  * Trim whitespace
  * Lowercase optional

## 9.2 Subject template

* If blank → fallback “Scan”
* Replace placeholders safely:

  * Unknown placeholders left as-is or removed (choose one; recommended leave as-is)

---

# 10. Dependencies (high level)

* CameraX (only if ML Kit scanner doesn’t provide full capture UI you like; ML Kit doc scanner usually does)
* ML Kit Document Scanner
* Room
* DataStore Preferences
* Kotlin coroutines

---

# 11. Testing plan

## 11.1 Unit tests

* Subject template rendering
* Email validation
* File naming function uniqueness

## 11.2 Instrumentation tests

* DB insert/delete
* FileProvider URI generation
* Settings persistence

## 11.3 Manual test checklist (release gate)

* Fresh install → FAB → permission → scan → saved → appears in list
* Auto-email ON → after scan, chooser opens with PDF attached
* Auto-email OFF → scan saved only
* Email from list works
* Delete removes file + row
* Rotate screen / process death (list persists)
* Missing email app scenario (emulator without Gmail) handled
* Large scan (multi-page if supported) still generates and attaches PDF

---

# 12. Release & Play Store notes

## 12.1 Store listing

* Describe as “simple scanner to PDF with email export”
* Mention: “Scans stored locally; you control sharing”

## 12.2 Privacy policy

Even if you collect nothing, publish a simple policy:

* No analytics (if true)
* No data collection
* Files stored on device only

---

# 13. Implementation milestones

## Milestone A — Skeleton

* Project setup, minSdk 29
* Home + Settings navigation
* DataStore settings working

## Milestone B — Storage + DB

* Room db + list UI
* Save dummy PDF to scans folder
* Open PDF + delete

## Milestone C — Scanning

* Integrate ML Kit scanner
* Save actual PDF to local storage
* Create scan row on success

## Milestone D — Email compose

* FileProvider
* Email intent with attachment and prefilled recipient/subject
* Auto-email setting

## Milestone E — Polish

* Empty state
* Error messages
* Basic iconography
* Optional thumbnail

---

# 14. Open decisions (pick now to avoid rewrites)

1. **Compose or Views?** (affects UI spec implementation)
2. **Sent status**:

   * Option 1 (recommended): no “Sent” label in V1
   * Option 2: manual “Mark as sent” action
3. **Multi-page scanning**:

   * If ML Kit returns multi-page PDF, keep it; no extra UI needed.

If you answer those 3 decisions (one line), I’ll convert this into:

* a concrete folder structure,
* exact gradle dependency block,
* and a task-by-task implementation checklist you can paste into an issue tracker.
