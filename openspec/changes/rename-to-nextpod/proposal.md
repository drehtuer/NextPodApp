# Proposal

## Why

Podsilo belongs to the same family as NextAlarm, NextAuth, NextGallery, NextRss and NextTimeTracker, but neither its name nor its look shows it. This change gives it the family name, NextPod. The redesign follows as a separate change, so that a large mechanical rename does not hide design work in review.

## What Changes

- The app is called "NextPod" in the launcher and in every text, notification and file name it shows or writes.
- **BREAKING**: the application ID changes from `net.drehtuer.podsilo` to `net.drehtuer.nextpod`. Android treats this as a new app: it does not update Podsilo, and it starts without data.
- The data moves once, by exporting a backup in Podsilo and restoring it in NextPod. NextPod restores Podsilo's backups. The Nextcloud login, the download folder and the settings are not in a backup and are set up again.
- New backups are suggested as `nextpod-backup-YYYY-MM-DD.zip`. Their contents keep the existing format.
- Kotlin packages, classes, resources, build files, scripts, CI and current documentation use the new name.
- The GitHub repository becomes `NextPodApp`, with the documentation site, the SonarQube project, the CI secrets and the author's other repositories that name it updated to match.

Not part of this change:

- Colours, shapes, type, layout, the brand mark and the launcher icon. The mark stays as it is until the redesign; only the name written next to it changes.
- Any change to sync, triage, downloads, file naming or the database schema.
- Rewriting history: the journal, existing decision records, old releases and tags keep the name Podsilo.

## Capabilities

### New Capabilities

- `app-identity`: the name and application ID the app has towards the user, Android and Nextcloud.
- `database-backup`: exporting the database and restoring it, including backups made by Podsilo.

### Modified Capabilities

None. This repository has no specs yet.

## Impact

- **Code:** about 350 files mention the name, among them nearly 300 Kotlin files in `app`, `core` and `feature`. Most changes are mechanical.
- **Database:** the tables and the schema version stay the same. Room's exported schemas are in a folder named after the database class, so the folder moves with it.
- **CI and signing:** the signing keys stay. The secrets get new names and have to be entered again, because GitHub does not show stored values.
- **Outside this repository:** GitHub, GitHub Pages, SonarQube Cloud, `ansible-github` (and its two worktrees, if they are still in use), `BuildContainers`, `drehtuer` and a comment in `NextRssApp`.
- **User:** one manual move of the data on the phone.
- **Dependencies:** none added or changed.
