# Design

## Context

See proposal.md for the motivation. What shapes the approach:

- Android binds app storage, the Keystore key, the folder permission and scheduled work to the application ID. Nothing in app storage can be carried over in place. `DatabaseArchiveStore` already exports and restores all five tables: feeds, episodes, the ledger, the sync state and the log.
- The ledger is the record that prevents repeated downloads (CLAUDE.adoc §5). Losing it is the one serious failure this change could cause.
- `DatabaseArchiveStore` recognises a backup by the entry names `podsilo-backup.properties` and `podsilo.db`. A blind search and replace would change these names and make every existing backup unreadable. The current tests use the same names and would be replaced along with them, so they would still pass.
- Room stores exported schemas under the full name of the database class. `MigrationTestHelper` looks them up there.

## Goals / Non-Goals

**Goals:**

- A rename that can be reviewed: mechanical changes are separate from the few that need thought.
- Proof, from a real old backup, that the ledger survives the move.

**Non-Goals:**

- Moving data automatically between the two apps.
- Moving the settings. They are few, and set up once.
- Tidying code that the rename happens to touch.

## Decisions

### Application ID `net.drehtuer.nextpod`

Chosen by the author. It keeps the `net.drehtuer` prefix, as NextGallery does. `de.drehtuer.nextpod` would match the four other siblings. Keeping `net.drehtuer.podsilo` would have avoided the move, but would have kept the old name in the ID for good. Kotlin packages and Gradle namespaces follow the ID.

### Move the data with the existing backup

It covers every table and has been in use since August. The alternative, a content provider in a last Podsilo release that NextPod reads, would need new security-relevant code for a single use.

### Freeze the entry names inside a backup

The names are part of a file format, not of the app's branding. Writing new names and reading both would need two code paths for no benefit. The constants get a comment that says why they keep the old name. The live database file can be called `nextpod.db`, because the entry name does not depend on it.

### Test with a backup from the old build

Before anything is renamed, the current code writes a backup with made-up data, which is committed as a test resource. The test for restoring it cannot be changed by accident through search and replace, as names in source code can. The data covers every ledger state and an entry that has not been sent.

### All other internal names change

Work names, notification channel, settings file, Keystore alias and log tags are new in a new app, so nothing old depends on them. `SyncWorker.PERIODIC_WORK_NAME` exists only to cancel a schedule of older builds. No NextPod build ever had one, but the constant is renamed and kept, because removing it is a separate clean-up.

### What keeps the old name

- `docs/modules/ROOT/pages/journal.adoc` and existing records in `decisions/`, because they describe the past. The new record 0033 explains the rename.
- The entry names inside a backup, and the test backup.
- The alias inside the keystore files, because the signing keys do not change.
- Places that explain where the app comes from, such as the README's section on moving from Podsilo.

A check at the end lists every remaining mention, so that each is on this list. It searches binary-looking files as text too (`git grep -a`), because `LogRepositoryImpl.kt` contains a character that makes `grep` treat it as binary.

### Mark and icon stay until the redesign

The silo figure no longer fits the name, but designing a new one belongs to the redesign. Only the files and the word next to the mark are renamed.

### Version 0.8.0

A new minor version marks the break. The version code is the number of commits and keeps rising. The version of the backup format and the schema stay the same.

### Order of the external steps

New CI secrets are added before the pull request is merged, and the old ones are deleted only after a signed release build. The repository is renamed on GitHub after the merge. `ansible-github` is changed only after that, so that it does not create a second repository.

## Risks / Trade-offs

- [Old backups cannot be restored] → The entry names are frozen, and a backup from the old build is a permanent test.
- [Decisions are missing because Podsilo had not synced] → They are in the backup as unsent and are sent later. The guide still asks for a sync first.
- [Both apps are used in parallel after the move] → They share a device ID and would drift apart. The guide says to remove Podsilo once the episode list has been checked.
- [Podsilo is removed too early] → The guide puts checking NextPod before removing Podsilo, and advises keeping the backup file.
- [Files are downloaded again] → The ledger decides this, not the folder. The restore test checks that handled episodes stay handled.
- [Migration tests cannot find the schemas] → The schema folder moves together with the class.
- [A release is unsigned because a secret is missing] → CI only warns in this case, so the signature of the release build is checked explicitly.
- [Links break] → GitHub redirects the old repository address, but not the one of the documentation site. All own links are updated; links elsewhere to the old site stop working.
- [Other open branches conflict with the rename] → Merge or close them first.

## Migration Plan

Development:

1. Add the test backup from the old build.
2. Rename in one pull request, with file moves and content changes in separate commits.
3. Do the external steps in the order given above.
4. Release 0.8.0.

On the phone:

1. In Podsilo, sync, then export a backup.
2. Install NextPod and connect Nextcloud. Restoring is only offered once connected.
3. Restore the backup, choose the download folder and redo the settings.
4. Compare the episode list with Podsilo, then remove Podsilo and revoke its access in Nextcloud.

Rollback: until Podsilo is removed, it still has all its data and can be used again.
