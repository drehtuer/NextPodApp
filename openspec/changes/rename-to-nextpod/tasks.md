# Tasks

## 1. Protect existing backups

- [x] 1.1 Merge or close open pull requests and branches that would conflict; verify that `gh pr list` shows none that touches Kotlin sources
- [x] 1.2 With the code before the rename, export a backup with made-up data as a resource in `core/database/src/test/resources/`: podcasts, episodes, every ledger state, an unsent entry, a sync state and a log entry; verify that it holds no real data and lists exactly `podsilo-backup.properties` and `podsilo.db`
- [x] 1.3 Add a test that restores this backup and checks the podcasts, episodes, ledger, sync state and log; verify that it passes, and that it fails when the entry names in `DatabaseArchiveStore` are changed
- [x] 1.4 Add a comment to both entry names that they are a file format and never follow the name of the app; verify that it is there before the rename starts

## 2. Rename the code

- [x] 2.1 Move the Kotlin packages of all modules to `net.drehtuer.nextpod` with `git mv`, and set the namespaces and the application ID, including R8 rules, the device test script and the `mainClass` of `:core:gpodder`; verify that `./gradlew assembleDebug` succeeds
- [x] 2.2 Rename classes, constants, resources and files with "Podsilo" in their name to "NextPod", and move the Room schema folder along with the database class; verify that the migration tests pass and that no file in `schemas` has changed content
- [x] 2.3 Rename the internal names: database file, settings file, Keystore alias, work names, notification channel and log tags; verify that `./gradlew test` passes, including the test from 1.3
- [x] 2.4 Set `rootProject.name`, the APK file names and version 0.8.0; verify that the build writes `nextpod-0.8.0-debug.apk`

## 3. Rename what the user sees

- [x] 3.1 Change the app name, all texts, the name next to the mark and the link to the source code; verify with Compose tests for the podcast list, the empty state and the settings
- [x] 3.2 Change the user agent of the login to "NextPod"; verify with a `MockWebServer` test that checks the header
- [x] 3.3 Change the suggested name of a backup and the messages for refused backups; verify with tests in `SettingsViewModelTest`
- [x] 3.4 Rename the logo files in `assets/logos` and the name in the two lockups, without changing the mark; verify by looking at the rendered files

## 4. Development environment and CI

- [x] 4.1 Rename the dev container, its Gradle volume, the test server's container and user, `.env.example`, the emulator name and the variable `PODSILO_OPODSYNC_URL`; verify that the container builds and `./gradlew test` passes in it
- [x] 4.2 Rename the signing variables and secrets in `app/build.gradle.kts` and `ci.yml`, and the local keystore files with their entries in `keystore.properties`, keeping the keys and aliases; verify that `./gradlew assembleRelease` gives an APK with the same certificate as Podsilo 0.7.3 (`apksigner verify --print-certs`)
- [ ] 4.3 Rename the `run-podsilo` skill to `run-nextpod`, with its driver; verify that it starts the app on the emulator and takes a screenshot
- [ ] 4.4 Author: add the signing secrets to GitHub under their new names, before the merge; verify that `gh secret list` shows them all

## 5. Documentation

- [x] 5.1 Update the README, `SECURITY.md`, `CLAUDE.md`, `CLAUDE.adoc` (including the explanation of the name), the Antora files and the current pages, but not the journal or existing decision records; verify that the site builds without warnings
- [x] 5.2 Describe the move from Podsilo in the README, following the migration plan in design.md; verify by following it literally in 6.3
- [x] 5.3 Add decision record 0033 on the rename, the application ID and the frozen backup format, and link it in the navigation; verify that it appears on the site
- [ ] 5.4 Add an entry to the journal; verify that it names what was not verified

## 6. Integration checks

- [x] 6.1 Run `./gradlew ktlintCheck detekt lint test`; verify that everything passes
- [x] 6.2 List the remaining mentions with `git grep -ain podsilo` and `git ls-files | grep -i podsilo`; verify that each one is on the list "What keeps the old name" in design.md, or belongs to this change
- [ ] 6.3 On an emulator, install Podsilo 0.7.3 and NextPod side by side and move test data with the guide; verify that handled episodes are not new, that a sync downloads nothing, and that Podsilo still has its data
- [ ] 6.4 Go through every screen, dialog and notification; verify that "Podsilo" does not appear

## 7. External names and release

Each of these changes something outside the repository, and is done only after the author has agreed to it.

- [ ] 7.1 After the merge, rename the GitHub repository to `NextPodApp` and update the local remote; verify that `git fetch` works and that the old address redirects
- [ ] 7.2 Change the key of the SonarQube Cloud project to `drehtuer_NextPodApp`; verify that the next CI run uploads its analysis and that automatic analysis is still off
- [ ] 7.3 Publish the documentation; verify that https://drehtuer.github.io/NextPodApp opens and the badges in the README work
- [ ] 7.4 After 7.1, update `ansible-github`: rename the key `podsiloApp` in `group_vars/all/repos.yml` to `NextPodApp`, correct the address of the site (it says `/podsilo/`) and update the mention in the README; verify that a dry run of Ansible plans no new repository
- [ ] 7.5 After 7.1, update the table in the README of `drehtuer`: name, link, badges and description; verify that every link and badge of the row works
- [ ] 7.6 Update the mentions in `BuildContainers` and the comment in `NextRssApp`; verify that `git grep -i podsilo` finds nothing in either
- [ ] 7.7 Release 0.8.0 with a note on the move; verify that the APK in the release is signed with the existing certificate
- [ ] 7.8 Delete the old CI secrets; verify that the next CI run on `main` still signs both APKs
- [ ] 7.9 Author: move the data on the phone with the guide; verify that the episode list matches before removing Podsilo
