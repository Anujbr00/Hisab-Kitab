# Khatabook import — code review / bug report

Scope reviewed (whole feature, not just the parser):

| Area | File |
|---|---|
| Extractor injected into the WebView | `app/src/main/assets/khatabook-import.js` (98 lines) |
| Payload → entities | `app/src/main/java/com/example/data/KhatabookImport.kt` (252 lines) |
| Insert / dedupe | `HisabRepository.kt:95-109`, `HisabDao.kt:29-58` |
| UI + WebView host | `app/src/main/java/com/example/ui/sheets/KhatabookImportSheet.kt` (651 lines) |
| Wiring | `HisabViewModel.kt:1332-1352`, `MainActivity.kt:275,558,1091-1103` |
| Tests | `KhatabookImportTest.kt`, `GuestSyncMergeTest.kt` |

The overall design is sound (read-only GETs, token never leaves the WebView, deterministic
`kb_p_`/`kb_d_` ids, `INSERT OR IGNORE` so re-imports never clobber user edits, guest-DB merge
preserves ids). The bugs below are what is left *around* that core.

> Note on verification: this sandbox has no JDK/Android SDK, so `./gradlew test` cannot run here.
> Everything below comes from reading the code plus tracing the payload contract between the JS
> and Kotlin sides. Line numbers are from the current branch.

---

## Summary

| # | Severity | Bug | Where |
|---|---|---|---|
| 1 | **Critical (UX dead-end)** | A failed import leaves the review screen permanently disabled — every escape hatch is gated on `isSaving`; system Back exits the app | `HisabViewModel.kt:1348`, `KhatabookImportSheet.kt:169,194,588-597` |
| 2 | **Critical (money)** | Debit/credit direction is inferred only from the sign of `amount`, with no validation — and the one cheap cross-check (`balancePaise`) that the extractor already computes is thrown away | `khatabook-import.js:87-90`, `KhatabookImport.kt:142-146,185-192` |
| 3 | High | Contacts with no importable entries are created anyway ("empty contact" pollution) | `KhatabookImport.kt:114-127` |
| 4 | High | Numeric dates are interpreted by magnitude only → silent 1970 dates (and silently "today" for decimal strings) | `KhatabookImport.kt:219-230` |
| 5 | High | `fallbackDates` is computed and never shown, and dropped entries (unknown direction / blank id) are not counted at all → preview says "clean" while data silently vanished | `KhatabookImport.kt:32,131,145,157,202`, `KhatabookImportSheet.kt:484-490` |
| 6 | Medium | Whole `raw` transaction objects are shipped over the JS bridge and parsed synchronously, then 99% discarded | `khatabook-import.js:82,89-90`, `KhatabookImportSheet.kt:125-142` |
| 7 | Medium | Rotating the device destroys the login-less flow *and* the parsed preview | `MainActivity.kt:275`, `KhatabookImportSheet.kt:112` |
| 8 | Medium | Every trip back to the browser step leaks a WebView and re-loads the page (only the last WebView is ever destroyed) | `KhatabookImportSheet.kt:237-290`, `144-167` |
| 9 | Medium | Closing the sheet wipes **app-global** cookies and web storage | `KhatabookImportSheet.kt:158-165` |
| 10 | Medium | No timeout/watchdog on the "Importing" step; a hung `fetch` = infinite spinner | `KhatabookImportSheet.kt:130,333-360` |
| 11 | Medium | Non-integer/NaN amounts are silently re-labelled "zero amount"; error text is hardcoded English | `khatabook-import.js:87`, `KhatabookImport.kt:136-140,207-217`, `KhatabookImport.kt:68-91`, `js:47,96` |
| 12 | Low | Token discovery only looks at the first 5 rows of each object store; `indexedDB.databases()` has no fallback | `khatabook-import.js:29-41` |
| 13 | Low | Paging: type-sensitive `returned === Number(total)` and a `cursor stuck` hard abort | `khatabook-import.js:51-68` |
| 14 | Low | Bridge stays live after `done`, and accepts repeated/forged `done` messages | `KhatabookImportSheet.kt:126-142,256` |
| 15 | Low | `booksCount` counts books that produced nothing; imported people all share one `createdAt` | `KhatabookImport.kt:97,195`, `:123` |
| **16** | **High (reported by user, fixed)** | Review screen headlines **lifetime turnover** ("You gave / You got") where users compare **balances** ("You will get / You will give") — a correct import looks ~3× too large | `KhatabookImportSheet.kt:462-478` |

---

## 1. Critical — a failed import locks the user inside the review screen

`HisabViewModel.kt:1336-1351`:

```kotlin
viewModelScope.launch {
    runCatching { repo.importKhatabook(preview) }
        .onSuccess { ...; onComplete(result) }
        .onFailure { showToast("Could not import Khatabook data") }   // ← onComplete never called
}
```

The sheet passes the completion callback in order to clear its own busy flag
(`KhatabookImportSheet.kt:588-597`):

```kotlin
isSaving = true
onConfirmImport(data) {
    isSaving = false
    onDismiss()
}
```

On failure `isSaving` stays `true` forever, and *everything* is gated on it:

* `Button(enabled = !isSaving)` — confirm is dead (line 597)
* `OutlinedButton("Back", enabled = !isSaving)` — line 576
* close X: `onClick = { if (!isSaving) onDismiss() }` — line 194
* `BackHandler(enabled = !isSaving)` — line 169, so system Back is **not** consumed and bubbles
  to the activity → the app closes.

Net effect: one `SQLiteFullException` / `SQLiteDatabaseLockedException` / null-DB throw on a big
import and the user is trapped on a screen whose only working control is "kill the app".

**Fix:** always call the completion callback (`onFailure { showToast(...); onComplete(...) }`), or
pass a `(success: Boolean) -> Unit` and reset `isSaving` on both paths. Also give the sheet a
"fail" state so the user can retry, rather than dismissing into a toast.

---

## 2. Critical — direction is inferred from a sign that is never validated

`khatabook-import.js:84-91`:

```js
const signed = Math.round(Number(t.amount) * 100);
p.balancePaise += signed;
p.entries.push({ id: t.transaction_id, date: t.date, amountPaise: Math.abs(signed),
  direction: signed < 0 ? 'gave' : 'got', raw: t });
```

`KhatabookImport.kt:142-146` then maps `gave → they_owe`, `got → i_owe`.

So **every rupee direction in the entire import depends on one assumption**: that Khatabook stores
"you gave" as a negative `amount`. Everywhere else in the code path that assumption is invisible:

* Khatabook's transaction records have a `type`/category-ish field (and payments/settlements are
  separate row kinds in their API); none of it is inspected. `t.amount` is the only signal.
* The JS is the only place the convention is even hinted at, and only in the browser-console
  fallback (`js:15-17`: `'You will give' sum(balancePaise > 0)`).
* The payload already carries the authoritative per-person balance (`balancePaise`, built at
  `js:82,88`), and `KhatabookImport.kt` **never reads it** — `KhatabookPersonSummary.netPaise`
  (lines 185-192) is recomputed from entries instead.

Consequence if the assumption is wrong (or if Khatabook flips it, or a row carries an unsigned
"payment" amount): the import succeeds, the preview shows plausible totals, and **every customer
who owes you is recorded as someone you owe** — with no signal anywhere. For a debt app this is the
single worst failure mode, and it is completely silent.

**Fix (cheap, no new API knowledge required):** use `balancePaise` as a self-check.

```kotlin
// per person, after collecting entries
val summed = netPaiseByPerson[personId] ?: 0L        // + = they owe you
val reported = person.reportedBalancePaise           // from JS, + = you owe (per current convention)
if (summed != -reported) directionMismatches++
```

Expose `directionMismatches` in the preview and refuse (or loudly warn) when it is non-zero — a
whole-import sign flip then shows up as "N of N people disagree" instead of silent corruption.
Until that check exists I'd verify the sign convention against a real account (one gave, one got)
before shipping this to users.

---

## 3. High — empty contacts get imported

`KhatabookImport.kt:112-127` creates the `PersonEntity` **before** any entry is accepted:

```kotlin
val name = pObj.optString("name").trim().ifBlank { "Customer" }
if (!peopleById.containsKey(personId)) { peopleById[personId] = PersonEntity(...) }
val entries = pObj.optJSONArray("entries") ?: continue
```

Any customer whose transactions are all deleted (very common in Khatabook — deleted entries,
settled-and-cleaned contacts), zero-amount, or that has no transactions at all becomes a
permanent empty contact. It also inflates the preview's headline number
(`kb_stat_people` = `data.people.size`, `KhatabookImportSheet.kt:448-454`) and matches the
untested `summaries` entries with `entryCount = 0`.

**Fix:** create the person lazily inside the entry loop (on first accepted entry), and drop people
whose accepted-entry count is 0. If you deliberately want zero-entry contacts, at least keep them
out of `people`/the People stat and report the count as a separate "empty contacts skipped" line.

---

## 4. High — numeric dates are guessed by magnitude, so bad units become 1970 dates

`KhatabookImport.kt:222-230`:

```kotlin
val epoch = value.toLong()
if (epoch > 0L) {
    val millis = if (epoch < 10_000_000_000L) epoch * 1000L else epoch   // seconds vs millis?
    return ...format(Date(millis)) to false                              // usedFallback = false
}
```

There is no plausibility window, so:

| API value | Result | Flagged to the user? |
|---|---|---|
| `20250210` (an `YYYYMMDD` int — a very common API format) | **1970-08-23** | no (`usedFallback = false`) |
| `1699999999123456` (microseconds) | year ~55 000 | no |
| `1` / `60` | 1970 | no |
| `"1699999999.123"` (decimal string) | silently **today** | only in the invisible `fallbackDates` |
| `"10-02-2025"`, `"10 Feb 2025"` | silently **today** | only in the invisible `fallbackDates` |

The 1970 case is the bad one: it is not counted as a fallback, so `fallbackDates` stays 0 and the
preview claims the dates were all fine. Those rows then sort to the top of
`ORDER BY date ASC, createdAt ASC` and skew every monthly report/period chart
(`HomeScreen.kt:145-160`, `SpendingScreen.kt:101`).

**Fix:** after computing the date, validate it against a plausible range (e.g. `2000-01-01`
… `today+1d`); on failure treat it as a fallback (or drop the entry and count it), and never emit a
`date` outside that window. Also reject the `YYYYMMDD` shape explicitly rather than dividing by
1000.

---

## 5. High — silent drops, and the one counter you do have is never displayed

`KhatabookImportPreview` carries `skippedZero`, `orphans`, `fallbackDates`
(`KhatabookImport.kt:26-33`), but:

* `fallbackDates` is **never read by any UI code** (grep: only set at line 157, passed at 202).
* Entries dropped for an unrecognised `direction` (`line 145: else -> continue`) or a blank id
  (`line 131`) are **not counted at all**. So if the extractor's vocabulary ever changes
  (`"debit"`, `"OUT"`, …) the import yields zero debts and the user sees the generic
  "No live customers or entries were found" error (line 133 of the sheet) — no way to tell
  "you have no data" from "we failed to understand your data".
* The preview's skip line is `kb_skipped_fmt` = `"Skipped: %1$d zero-amount, %2$d orphan entries"`,
  two placeholders — nothing can show fallback dates.

**Fix:** add `skippedUnknown` (and, ideally, `skippedInvalidDate`) to the preview, surface all of
them in the preview card (new string with the extra args), and treat "entries seen but none
importable" as a distinct, actionable error rather than "no data".

---

## 6. Medium — the bridge payload carries every raw transaction and is parsed synchronously

`khatabook-import.js:82,89-90` attaches `raw: p` / `raw: t` (the entire Khatabook record) to every
person and every entry, `JSON.stringify`s the lot at line 6, and hands it to a
`@JavascriptInterface`. Kotlin then parses the full JSON (`KhatabookImportSheet.kt:127`,
`KhatabookImport.kt:71`) on the WebView's JavaBridge thread and uses exactly **one** field from
`raw` (`description`, line 148-151).

Costs, all of them avoidable:

* Payload is ~5-10× larger than needed; for a shop with tens of thousands of transactions that is
  a multi-megabyte `String` built in the WebView, copied across the bridge, then re-parsed —
  several copies live at once, on devices where that is a real OOM/`OutOfMemoryError` risk.
* `postMessage` is synchronous from JS's perspective, so the page freezes for the whole parse.
* Unrelated PII (customer phone numbers, extra API fields) is pulled into app memory and then
  dropped.
* The parsed `KhatabookImportPreview` (all entities) is also held in Compose state
  (`KhatabookImportSheet.kt:135`) for the lifetime of the review screen.

**Fix:** send only what is consumed —
`{id, date, amountPaise, direction, description}` per entry, `{id, name, balancePaise, entries}`
per person — and run `parseMessage` off the bridge thread (`withContext(Dispatchers.Default)`),
posting only the resulting preview to the main thread.

---

## 7. Medium — rotation wipes the flow and the preview

`MainActivity.kt:275` uses `remember` (not `rememberSaveable`) for `showKhatabookImport`, the sheet
keeps its whole state machine in `remember`
(`KhatabookImportSheet.kt:112: var step by remember { ... }`), and the manifest declares no
`android:configChanges` — so any configuration change recreates the activity, silently closes the
sheet and throws away the preview the user was reviewing (also losing scroll position and, on
process death, everything). The WebView's cookies survive, but the parse doesn't.

**Fix:** `rememberSaveable` for `showKhatabookImport`, and keep the pending preview in the
ViewModel (or `rememberSaveable` with a Serializable/Saver) instead of ephemeral composable state.

---

## 8. Medium — WebView leak and full page reload on "Back"

The `AndroidView` is declared inside the `Browser` branch of the `when (step)` (sheet lines
237-256), so it leaves composition as soon as `step` becomes `Importing`/`Preview`. Pressing
"Back" (line 575) re-enters the branch, `factory` runs again and:

* a **second** WebView is created, reloads `desktop.khatabook.com` from scratch,
* another `addJavascriptInterface(..., "LenaDena")` is registered,
* `webViewRef.value` is overwritten, so the previous WebView is never `destroy()`ed — only the
  *last* one is, in `DisposableEffect` (line 147). Each round trip leaks a WebView plus its JS
  heap and its live bridge.

**Fix:** keep the WebView in the composition tree for the whole sheet (e.g. a single `Box` with
the browser step rendered behind an overlay), or destroy on release:
`AndroidView(onRelease = { it.removeJavascriptInterface("LenaDena"); it.destroy() })`, and only
reload when the URL is actually gone.

---

## 9. Medium — closing the sheet destroys app-global web state

`KhatabookImportSheet.kt:158-165`:

```kotlin
CookieManager.getInstance().removeAllCookies(null); cm.flush()
WebStorage.getInstance().deleteAllData()
```

Both are process-wide, not per-WebView. Today this feature is the only WebView user, so it is
"only" a privacy-cleanup (also logging the user out of Khatabook, which makes a retry after a
failed import require a fresh login). The moment any other feature uses a WebView (account
verification, payment, help centre), closing this sheet will silently destroy *its* cookies and
`localStorage`. Consider scoping: keep the Khatabook cookie jar in a dedicated
`CookieManager`-free flow, or at minimum document the coupling with a comment.

---

## 10. Medium — no timeout on the Importing step

After `wv.evaluateJavascript(importScript, null)` (sheet line 312) the app waits for
`progress`/`done`/`error` with no deadline. A hung `fetch`, a page that never resolves
`indexedDB.databases()`, or a blocked request leaves the user on `kb_preparing` forever with only
"Back" (which closes the sheet) as an escape. Also, if the sheet is dismissed mid-import, the JS
keeps running against a destroyed WebView.

**Fix:** start a watchdog (e.g. 60 s) in `Importing`; on expiry show the error step. Re-injecting
the script should also be idempotent (a second "Import now" while one is running is only prevented
by the UI state change).

---

## 11. Medium — small correctness/locale issues in the payload and errors

* `js:87` — `Math.round(Number(t.amount) * 100)`: if `amount` is `null`, `""`, `"1,000"` or
  `"₹500"`, `Number()` is `NaN`, `JSON.stringify` turns it into `null`, and
  `readAmountPaise` (`Kotlin:207-208`) returns `0L` → the entry is counted as
  "zero amount" and dropped. `Number.isFinite(signed)` should be checked and reported as a
  distinct failure, not as "zero".
* `Kotlin:207-217` — the same 0L path is used for "field missing entirely", so a renamed API field
  would look like "you have no non-zero transactions".
* All error text is hardcoded English (`Kotlin:68-91`: "Received an empty response from
  Khatabook.", "Unexpected message from Khatabook.", …) and raw JS/HTTP strings are shown verbatim
  in the sheet (`Sheet:138`, e.g. `/v1/transactions/sync/ failed: 401`,
  `indexedDB.databases is not a function`), while every other string in this feature has a
  `values-hi` translation. Move them to `strings.xml` and map technical errors to friendly text.

---

## 12–15. Lower-severity items

12. **Token discovery is fragile** (`js:29-41`): `getAll(null, 5)` only inspects the first 5 rows
    of each object store, and `indexedDB.databases()` (Chrome 71+) has no fallback — on an old
    Android WebView the import dies with a `TypeError` message surfaced to the user, and on a
    store where the auth blob is row 6 it reports the misleading "Not logged in yet".
13. **Paging** (`js:51-68`): `body.returned === Number(body.total)` is type-sensitive (a string
    `returned` never matches) so the loop can only stop on an empty page, and
    `throw new Error("${path}: cursor stuck")` aborts the *entire* import when two pages end on the
    same `server_seq` (bulk-created rows). A partial failure is better than nothing here:
    return what was collected plus a warning.
14. **Bridge is not one-shot**: `addJavascriptInterface` stays registered for the whole session and
    `handleMessage` accepts any number of `done` messages (`Sheet:126-142`), so any page under
    `*.khatabook.com` (or an XSS on it) can push a forged "preview" at the user. Cheap hardening:
    remove the interface after Done/Error and ignore messages from a page whose URL isn't
    `desktop.khatabook.com`.
15. **Statistics nits**: `booksCount = books.length()` (line 195) counts books that were skipped as
    non-objects/without people; every imported person gets `createdAt = now` (line 123), so
    `observePeople ORDER BY createdAt ASC` has no stable order among freshly imported contacts
    (and `HomeScreen:809-811` uses `createdAt` as the tie-breaker). Also `note` is copied verbatim
    with no length cap.

---

## Test coverage gaps

`KhatabookImportTest` and `GuestSyncMergeTest` only cover happy paths (well-formed payload,
`yyyy-MM-dd` dates, `gave`/`got` directions, idempotent re-import). None of the bugs above would
be caught. Worth adding, in `KhatabookImportTest`:

* person with zero accepted entries → not inserted;
* entry with `direction: "debit"` → counted, not silently dropped;
* `date: 20250210` (int) and `date: "10-02-2025"` → not 1970, flagged as fallback;
* `amountPaise: null` / missing → counted as invalid, not "zero";
* `balancePaise` disagreeing with the entries' sum → mismatch surfaced;
* ViewModel failure path → sheet leaves the saving state (this one needs a small UI test).

---

## If you only fix five things

1. (#1) always complete the import callback on failure — 1-line change, removes an app-killing
   dead-end.
2. (#2) cross-check `balancePaise` against the parsed sum and refuse on mismatch — protects the
   money direction, which is unrecoverable if wrong.
3. (#5/#4) surface `fallbackDates` + unknown-direction drops, and range-check date conversion.
4. (#3) create people lazily so empty contacts stop appearing.
5. (#7/#8) `rememberSaveable` for the sheet + destroy WebViews on release.

---

## 16. High (reported from a real import) — the review screen shows turnover where users read balances

Reported: "Khatabook has ₹21k but the import says ₹64k".

Reported data: People 20, Entries 105, **You gave ₹64,913 / You got ₹45,289**, person rows
`Dilip 3 · ₹7,000`, `Manoj Dadi 8 · ₹5,433`, `Sanju 17 · ₹5,210`, `Nitesh Kumar 1 · ₹1,300`.

**There was no 3× data inflation in the import.** The two headline numbers were gross sums over
all 105 entries (`KhatabookImport.kt:174-180`: `totalGivePaise` / `totalGetPaise`), i.e. every
rupee ever given plus every rupee ever received. The per-person rows below them show *balances*
(signed net per person, lines 185-192). Mixing the two semantics on one screen is the bug:

```
64,913 − 45,289 = 19,624          ← true net, = sum of the 20 person rows
Khatabook dashboard (approx.)     ₹21,000   ← same figure, so the data was right
64,913 / 21,000 ≈ 3.09            ← the illusion: gave/got vs balance
```

Khatabook's own home screen only ever shows "You will get ₹X" / "You will give ₹Y" — the sum of
positive and negative customer balances. Nothing in Khatabook displays lifetime gave/got, so there
was nothing for the user to compare those two numbers against. On a book with real turnover the
gap grows with age, which is why 1 year of entries looked like a 3× error.

**Fixed:**
* `KhatabookImportPreview.netGetPaise` / `netGivePaise` — sum of positive / |negative| person
  balances, computed in `parseBooks` from `netPaiseByPerson` (so empty contacts can never inflate
  them).
* Headline stat boxes are now **"You'll get ₹X" / "You'll give ₹Y"** with a one-line hint that
  these are the same totals Khatabook shows; the old numbers moved to a muted caption
  *"All-time activity: you gave ₹64,913, you got ₹45,289"* so they can no longer be mistaken for a
  balance.
* Pluralisation fixed while there: `1 entries` → `1 entry`, `1 book(s)` → `1 book`
  (`plurals/kb_entries_count`, `plurals/kb_books_count`, en + hi).
* `KhatabookImportTest` now asserts `netGetPaise`/`netGivePaise` and the invariant
  `totalGive − totalGet == netGet − netGive`.

**If the new numbers still disagree with Khatabook** then it becomes a *data* problem, and the
distinguishing signal is the person rows: if they do not sum to Khatabook's balance either, the
`live()` filter (`khatabook-import.js:70`) is letting soft-deleted/revision transaction rows
through — see finding 2 and 13. That case needs one captured payload to confirm the delete-flag
field name.

---

## 17. Backend contract check (`docs.md`, hisabkitaab v0.3.4 / commit `11e84db`)

The import does not call the backend directly — it writes Room rows, and `LedgerSync.synchronize()`
pushes them as the generic escape hatch entity type. Checked row by row against the documented
contract:

| Contract rule (docs.md) | Import behaviour | Verdict |
|---|---|---|
| §11.2 `android_ledger_entry`: `table` lowercase snake_case ≤ 64, envelope `id` = `"<table>/<row.id>"` | only `people` / `debts` written; `LedgerSync.kt:215-219` builds `"$table/$id"` | ✅ |
| §11.2 `payload.id == envelope id` | `put("id", key)` — same `key` | ✅ |
| §11.2 a new entity must send `base_revision: 0` | `base()` returns `Base(0, null)` for rows with no `mobile_sync` entry, so freshly imported rows push with 0 | ✅ |
| §11.2 batch 1–200 changes | `changes.chunked(16)` (`LedgerSync.kt:220`) | ✅ |
| §11.2 single change payload ≤ 64 KB (`PAYLOAD_TOO_LARGE`) | unbounded note **was** possible → now clamped (§22 limit) | ✅ after fix |
| §9.5/§8.5 `direction` ∈ `gave`/`got`, `amount_minor > 0` | `they_owe`/`i_owe` + `amountPaise > 0`, `minorUnits()` rounds HALF_UP | ✅ |
| §8.5 dates `YYYY-MM-DD`, currencies `INR`/`USD`/`EUR`/`GBP` | `normalizeDate` returns ISO or today; `currencyCode = "INR"` | ✅ |
| §11.2 `person` payload: `display_name` ≤ 80 | **was** verbatim Khatabook name → now clamped | ✅ after fix |
| §22 cloud note ≤ 1000 (`NOTE_TOO_LONG` / `INVALID_DEBT`) | **was** verbatim Khatabook description → now clamped | ✅ after fix |

Two consequences worth stating explicitly:

1. **`android_ledger_entry` rows are stored and returned verbatim** — the backend applies no field
   validation to them. So every finding in this document (sign flip, 1970 dates, empty contacts,
   duplicate rows) becomes *permanent replicated state*: it is pushed to the cloud, pulled by every
   other device (`LedgerSync.write` with `CONFLICT_REPLACE`), and re-import cannot repair it because
   imports use `INSERT OR IGNORE`. The client is the only line of defence here — which is why #2,
   #4 and #5 matter more than their severity labels suggest.

2. **The typed entities are stricter than the path the app uses.** `person` / `local_debt` have
   documented required fields and limits (§11.2), and `cloud/debts` rejects `note > 1000`
   (`INVALID_DEBT`). Nothing enforces those today because the Android client pushes
   `android_ledger_entry`, but any future migration to the typed entities (or sharing an imported
   entry with a connection via `cloud/debts`) would surface them instantly. Hence the clamps added
   in `KhatabookImportParser.MAX_NAME_CHARS` / `MAX_NOTE_CHARS` and the new
   `clampsNameAndNoteToBackendDocumentedLimits` test.

Related gap outside the import (not fixed here): `CloudSocial.createDebt` / `createSettlement`
push `note.trim()` with no `take(1000)` (`CloudSocial.kt:193,211,264,278`), so a long note from any
source is rejected by the server at share time. Same one-line clamp belongs there.
