# Backup format and restore guarantees

Current archive format is version 3 and explicitly lists categories: training, preferences, book, «Опора» progress, «Опора» notes and reminders. Format 2 adds the legacy companion and custom-program fields while remaining readable; format 1 remains readable. Categories absent from an older archive preserve the corresponding current stores (notes, «Опора» progress, reminders, custom programs, newer preference fields) instead of being overwritten. Format 3 restoring an explicitly included category replaces its contents, including an explicitly empty collection.

Protected archives use the stable `VELARISENC1` container: PBKDF2-HMAC-SHA256 (210 000 iterations, random 16-byte salt) derives an AES-256-GCM key, the JSON header is authenticated as AAD, and the stream is encrypted without a temporary plaintext ZIP. A standards-based PBKDF2-HMAC-SHA256 fallback is used on Android 24–25 where JCE lacks that key factory; RFC 8018 vectors and container round-trips are covered by `BackupCryptoCompatibilityTest` on SDK 28/33/36. The password is never stored.

Before writes, restore checks the manifest/file list, required checksums, duplicate entries, supported format, JSON decoding, category consistency and structural limits. Extraction enforces Zip Slip, duplicate-entry and 60 MB size limits. Checksums detect accidental corruption and are not authentication.

Every restore first writes a durable recovery journal with SHA-256 digests of all snapshot components and a verified copy of the previous book when it existed. The three journal states are explicit: the book was absent, the book existed and is recoverable, or the journal is incomplete/damaged. Recovery validates every component and digest before changing data; an incomplete journal preserves current data, the existing book file and the journal for a safe retry, and never deletes the book just because the rollback copy is missing. New restores refuse to overwrite an unfinished journal. File and directory deletion results are checked.

Completion is marked atomically before journal cleanup. A cleanup failure therefore leaves a completed marker for cleanup on the next launch and never rolls back an already successful restore. Rollback is idempotent and survives repeated process death while running.

`BenchSessionCoordinator` exposes explicit startup recovery states (`CHECKING`, `IN_PROGRESS`, `COMPLETED`, `REQUIRES_ATTENTION`). Until recovery or deferred full cleanup is resolved, writes to affected stores, backups, data deletion, imports, settings, workouts, `ReminderReceiver`/`OporaReminderReceiver` and background timer service work are blocked. The UI shows a neutral message and a single safe retry action; there are no infinite automatic retries. A pending full-delete marker is resumed at process startup before initial data loading, and full deletion also clears stale restore journals and temporary backup files.

Regular gameplay writes are not locked by the archive operation mutex; use backup/data screens with no workout running. System permission dialogs and physical-device behaviors still require device verification.

## Automated validation

- `BackupRestoreTest`, `BackupStage43Test`: round-trip, failure rollback, active workout guard, protected backup, journal recovery.
- `BackupJournalSafetyTest`: missing/corrupted journal components, book preservation, cleanup failure without repeat rollback, repeated process death during rollback, no overwrite of unfinished journal.
- `BackupCompatibilityTest`: synthetic format 1, 2 and 3 archives, category preservation, notes and custom programs.
- `BackupCryptoCompatibilityTest`: RFC 8018 PBKDF2 vectors, Android 24–25 fallback parity, protected container round-trip on SDK 28/33/36.
- `DataManagementTest`: full deletion, partial failure marker/resume, stale journal/cache cleanup, imported-book failure, security settings preserved.
- `RestoreRecoveryCoordinatorTest`: startup gating, safe retry, receiver gate and deferred cleanup resume; `SystemAuthLifecycleTest` covers system-auth cancellation on Activity destruction.
