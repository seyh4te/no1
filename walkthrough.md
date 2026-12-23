# Security Summary

**Reviewed Files**: 22
**Issues Resolved**: 5

### Issues Resolved
| Area | File | Line | What Was Happening | Impact | Status | How It Was Fixed |
|---|---|---|---|---|---|---|
| CSV Spreadsheet Injection | `app/src/main/java/com/example/data/repository/BackupRepository.kt` | 533-544 | Unsanitized transaction titles, notes, and category names starting with `=`, `+`, `-`, `@`, `\t`, or `\r` were exported verbatim into CSV cells, allowing spreadsheet apps to execute formulas on open. | High | Fixed | Neutralized `csvCell` by prefixing a leading single quote (`'`) whenever the leading-space-trimmed value begins with a spreadsheet formula trigger character. |
| Unencrypted Auto-Backup & Device Transfer | `app/src/main/AndroidManifest.xml`, `app/src/main/res/xml/backup_rules.xml`, `app/src/main/res/xml/data_extraction_rules.xml` | 15 | Android Auto Backup was enabled (`android:allowBackup="true"`) without excluding the Room database or DataStore preferences, exposing local financial history and settings to unencrypted backups and device transfers. | High | Fixed | Set `android:allowBackup="false"` in `AndroidManifest.xml` and excluded `my_money.db`, `my_money.db-wal`, `my_money.db-shm`, and `datastore` across `backup_rules.xml` and `data_extraction_rules.xml`. |
| Biometric Lock Bypass & Recents Snapshot Leak | `app/src/main/java/com/example/ui/screens/BiometricLockScreen.kt`, `app/src/main/java/com/example/MainActivity.kt` | 53-64, 224-236 | System Back could interact beneath or leave the lock screen state vulnerable, background touches were not explicitly consumed by the overlay, and the window lacked `FLAG_SECURE`, allowing financial data snapshots in Android Recents. | Medium | Fixed | Added `BackHandler(enabled = true)` and non-indicating full-screen pointer consumption on `BiometricLockScreen`, and enabled `WindowManager.LayoutParams.FLAG_SECURE` whenever `biometricLockEnabled` is active. |
| Unbounded Backup Read & Unvalidated Restore Ingestion | `app/src/main/java/com/example/data/repository/BackupRepository.kt` | 207-256, 284-520 | Backup URI ingestion called `.readText()` without a size cap and restored fields without strict enum, format, header, or positive-amount validation, risking out-of-memory crashes and malformed Room state. | Medium | Fixed | Enforced a 10 MB `MAX_BACKUP_BYTES` streaming cap in `parseBackupFromUri` and `parseBackupJson`, required `appName == "MY MONEY"` and `formatVersion >= 1`, and validated/sanitized enums, `monthKey`, positive monetary limits, and bounds during `restoreBackup`. |
| Integer Wraparound in Monetary Totals & Savings Contributions | `app/src/main/java/com/example/utils/CurrencyUtils.kt`, `app/src/main/java/com/example/data/repository/MoneyRepository.kt`, `app/src/main/java/com/example/utils/ReceiptParser.kt` | 21-25, 47, 162-165, 205 | Large parsed amounts or cumulative totals/contributions could silently overflow 64-bit `Long` arithmetic and wrap around to negative balances or corrupted minor-unit totals. | Medium | Fixed | Added pre-multiplication overflow checks in `parseAmountToMinor` and `ReceiptParser`, added saturating `safeAdd` across `computeTotals`, and clamped `contributeToSavingsGoal` within `0L..Long.MAX_VALUE`. |

### Safeguards Verified
| Area | File | How It's Protected |
|---|---|---|
| SQLite / Room Queries | `app/src/main/java/com/example/data/dao/` | All queries use Room compile-time checked SQL with bound `:param` arguments and no dynamic string concatenation. |
| File Export & Import Permissions | `app/src/main/java/com/example/MainActivity.kt` | Uses Android Storage Access Framework (`CreateDocument` / `OpenDocument`) rather than broad external storage permissions. |
| Camera & Biometric Access | `app/src/main/java/com/example/ui/components/ReceiptScannerDialog.kt`, `app/src/main/java/com/example/MainActivity.kt` | Camera is gated behind runtime `CAMERA` permission checks, and authentication uses `BiometricPrompt.CryptoObject` / `androidx.biometric` system APIs rather than custom lock bypasses. |
| Navigation Arguments & Locale Updates | `app/src/main/java/com/example/navigation/AppNavGraph.kt`, `app/src/main/java/com/example/MainActivity.kt` | Uses typed `@Serializable` `AppRoute` destinations with safe ID defaults (`-1L` / `0L`) and re-keys root UI composition on locale state without exposing external deep links. |

## PoC Verification

### 1. CSV Spreadsheet Formula Injection

#### Summary
| Field | Value |
|---|---|
| Issue Type | CSV Formula Injection |
| Impact | High |
| Affected File | `app/src/main/java/com/example/data/repository/BackupRepository.kt:533-544` |
| Test Scenario | A transaction titled `=cmd|' /C calc'!A0` or `  +SUM(1,2)` is saved and exported via `exportCsvReportToString()` |

#### How It Was Fixed
`csvCell(raw: String)` trims leading spaces to inspect the first meaningful character and prefixes a single quote (`'`) whenever that character is `=`, `+`, `-`, `@`, `\t`, or `\r` before doubling internal double quotes and wrapping the value in quotes.

#### Step-by-Step Trace
| Step | What Happens in the Code | Outcome |
|---|---|---|
| 1 | Malicious transaction title enters CSV serialization at `BackupRepository.kt:153-163` and calls `csvCell(tx.title)` | Input enters CSV cell formatter |
| 2 | `csvCell` at `BackupRepository.kt:534-538` computes `trimmedLeading = raw.trimStart { it == ' ' }` and detects `trimmedLeading[0]` in `=`, `+`, `-`, `@`, `\t`, `\r` | Prefixed with `'` (`"'=cmd..."` / `"'  +SUM(1,2)"`) |
| 3 | `csvCell` at `BackupRepository.kt:542-543` escapes quotes and wraps in `"..."`; verified by `ExampleRobolectricTest.exportCsvReportToString neutralizes spreadsheet formula injection characters` | **Handled Safely** |

#### Conclusion
**Fix Verified** - Leading-formula payloads (including leading-space variants) are escaped as inert literal text before writing CSV output.

---

### 2. Unencrypted Auto-Backup & Sensitive Data Extraction

#### Summary
| Field | Value |
|---|---|
| Issue Type | Sensitive Data Exposure via Device Backups |
| Impact | High |
| Affected File | `app/src/main/AndroidManifest.xml:15`, `app/src/main/res/xml/backup_rules.xml:8-13`, `app/src/main/res/xml/data_extraction_rules.xml:6-19` |
| Test Scenario | System backup manager or ADB backup attempts to archive app private files (`my_money.db`, WAL/SHM journals, and `datastore`) |

#### How It Was Fixed
Disabled full app auto-backup in the manifest and explicitly excluded all Room SQLite database files and the Preferences DataStore directory from both legacy cloud backup and Android 12+ cloud-backup/device-transfer rules.

#### Step-by-Step Trace
| Step | What Happens in the Code | Outcome |
|---|---|---|
| 1 | System backup or transfer service inspects `<application>` attributes in `AndroidManifest.xml:15` | Reads `android:allowBackup="false"` |
| 2 | System rules resolver evaluates `backup_rules.xml:9-12` and `data_extraction_rules.xml:8-17` | Matches `<exclude>` rules for `my_money.db`, `-wal`, `-shm`, and `datastore` |
| 3 | Database and preference stores are skipped from cloud/device archives | **Handled Safely** |

#### Conclusion
**Fix Verified** - Private financial databases and user settings are excluded from system backup and unencrypted device transfer pipelines.

---

### 3. Biometric Lock Screen Bypass & Recents Snapshot Exposure

#### Summary
| Field | Value |
|---|---|
| Issue Type | Authentication Screen Protection & Screen Capture Exposure |
| Impact | Medium |
| Affected File | `app/src/main/java/com/example/ui/screens/BiometricLockScreen.kt:53-64`, `app/src/main/java/com/example/MainActivity.kt:224-236` |
| Test Scenario | User locks the app, presses system Back or taps beneath the overlay, or switches to Android Recents to inspect the task thumbnail |

#### How It Was Fixed
Added an enabled `BackHandler` and silent clickable scrim to `BiometricLockScreen` so navigation/touches cannot leak beneath the overlay, and applied `WindowManager.LayoutParams.FLAG_SECURE` to the activity window whenever biometric lock is enabled.

#### Step-by-Step Trace
| Step | What Happens in the Code | Outcome |
|---|---|---|
| 1 | `shouldShowBiometricLock` becomes `true` at `MainActivity.kt:219-220` | `BiometricLockScreen` renders over navigation host |
| 2 | `DisposableEffect` at `MainActivity.kt:224-228` invokes `window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)` | OS blocks Recents thumbnails and screenshots |
| 3 | `BackHandler(enabled = true)` at `BiometricLockScreen.kt:53-55` and `.clickable` at lines `60-64` intercept Back and background pointer events | **Handled Safely** |

#### Conclusion
**Fix Verified** - Neither Recents previews nor Back/background interactions can expose protected financial UI while biometric lock is enabled.

---

### 4. Unbounded Backup File Read & Unvalidated Restore Ingestion

#### Summary
| Field | Value |
|---|---|
| Issue Type | Resource Exhaustion & Untrusted Input Deserialization |
| Impact | Medium |
| Affected File | `app/src/main/java/com/example/data/repository/BackupRepository.kt:207-256, 284-520` |
| Test Scenario | User selects an oversized (>10 MB) document URI, a foreign JSON object (`appName != "MY MONEY"`), or records containing negative amounts, invalid `monthKey`, or unknown enum strings |

#### How It Was Fixed
Replaced unbounded `.readText()` with an 8 KB chunked stream enforcing a 10 MB limit, enforced backup metadata checks (`appName == "MY MONEY"` and `formatVersion >= 1`), and validated/clamped every entity field in `restoreBackup` inside a single Room transaction.

#### Step-by-Step Trace
| Step | What Happens in the Code | Outcome |
|---|---|---|
| 1 | Oversized or malformed backup stream reaches `parseBackupFromUri` at `BackupRepository.kt:240-252` | Byte counter aborts with `require(totalRead <= MAX_BACKUP_BYTES)` before loading entire stream |
| 2 | Valid-sized JSON enters `parseBackupJson` at `BackupRepository.kt:220-224` | Rejects objects whose `appName != "MY MONEY"` or `formatVersion < 1` |
| 3 | Individual records enter `restoreBackup` (`BackupRepository.kt:284-520`); invalid enums, non-positive amounts/targets, and bad `monthKey`s are skipped while bounds are clamped; verified by `ExampleRobolectricTest` | **Handled Safely** |

#### Conclusion
**Fix Verified** - Oversized streams and corrupted or untrusted backup payloads fail cleanly without out-of-memory errors or corrupt database records.

---

### 5. Integer Wraparound in Monetary Totals & Savings Contributions

#### Summary
| Field | Value |
|---|---|
| Issue Type | Numeric Overflow |
| Impact | Medium |
| Affected File | `app/src/main/java/com/example/utils/CurrencyUtils.kt:21-25, 47`, `app/src/main/java/com/example/data/repository/MoneyRepository.kt:158-170`, `app/src/main/java/com/example/utils/ReceiptParser.kt:205` |
| Test Scenario | Parsing a near-`Long.MAX_VALUE` currency input or adding a large contribution to a savings goal near `Long.MAX_VALUE` |

#### How It Was Fixed
Added pre-multiplication overflow bounds in `parseAmountToMinor` and `ReceiptParser`, replaced raw addition in `computeTotals` with `safeAdd`, and used saturating arithmetic in `contributeToSavingsGoal`.

#### Step-by-Step Trace
| Step | What Happens in the Code | Outcome |
|---|---|---|
| 1 | Extreme input enters `CurrencyUtils.parseAmountToMinor` (`CurrencyUtils.kt:47`) or `ReceiptParser` (`ReceiptParser.kt:205`) | Guard `whole > (Long.MAX_VALUE - cents) / 100L` rejects overflowing amounts |
| 2 | Large transaction sums enter `computeTotals` (`CurrencyUtils.kt:220-245`) or `contributeToSavingsGoal` (`MoneyRepository.kt:162-165`) | Saturated addition clamps at `Long.MAX_VALUE` instead of wrapping negative; verified by unit & Robolectric tests |

#### Conclusion
**Fix Verified** - Monetary parsing, aggregation, and goal contributions remain strictly within non-wrapping `Long` bounds.
