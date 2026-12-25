# Tasks

This change starts after `rename-to-nextpod` is merged. Each group leaves an app that works and can be merged on its own.

## 1. Rules and decisions

- [x] 1.1 Add a decision record that amends 0014: ticked episodes can be downloaded from the inbox, across podcasts, after a confirmation, and without "Select all" or "Download all"; change `CLAUDE.adoc` §1 and the README to match; verify that both link the record and that the site builds without warnings
- [x] 1.2 Add a decision record on the shared design system and on Material Symbols instead of Lucide, and change the icon row in `CLAUDE.adoc` §3; verify that the record names the licence and the alternative that was rejected

## 2. Theme and icons

- [x] 2.1 Set every Material colour role, the type scale and the shapes to Cloudsync's values in light and dark, and provide the sync colours next to the theme; verify with a test that compares both schemes with the values from the design system and fails if a role keeps Material's default
- [x] 2.2 Add a contrast test for every pair of text and background, and of icon and background, that the app uses, including dimmed rows; verify that it passes in both schemes with 4.5:1 and 3:1
- [ ] 2.3 Replace the icons behind the shared icon object with vector drawables of Material Symbols Rounded, remove the Lucide artifact and `assets/icons`, refresh the lockfiles and update `third-party.adoc`; verify that `PodsiloIconsTest` (under its new name) passes and that `git grep -i lucide` finds only the journal and older records
- [ ] 2.4 Replace the sections on theme, icons, motion and spacing in `UI.adoc` (§§12.7, 16, 17, 18, B10, B17); verify that they name no old colour, corner or icon

## 3. Mark

- [ ] 3.1 Draw mark A as SVG sources in `assets/logos`: icon, one colour, notification and the two lockups; verify by looking at them at 24, 48 and 108 px on light and dark
- [ ] 3.2 Replace the launcher icon with its themed layer, the notification icon and the marks in `:core:ui`; verify that the foreground stays within the central 66 dp, and that the legibility and notification tests pass on the emulator
- [ ] 3.3 Rewrite part C of `UI.adoc` for the new mark and check the logo in the README; verify that `git grep -i silo` finds no description of the old mark outside the journal and older records

## 4. Shared components and existing screens

- [ ] 4.1 Build the shared components from the mock-ups: top bar, buttons, banner, chips, rows, state line, dialog, menu, snackbar, empty state and placeholder; verify with Compose tests for touch targets of 48 dp and for spoken labels
- [ ] 4.2 Apply them to the podcast's episode list, with every state from EP-1 to EP-8; verify that the existing tests for filters, "Download all", "Select all", "Mark all as played" and undo pass without a change in what they expect the app to do
- [ ] 4.3 Apply them to the episode screen (DE-1 to DE-4); verify with Compose tests for the actions in each state
- [ ] 4.4 Apply them to the settings, connecting and file naming (SE-1 to SE-3, CO-1 to CO-3, NA-1); verify that the existing tests pass and that every setting is still there
- [ ] 4.5 Apply them to the activity screen and the error log (AC-1, AC-2, LO-1), keeping the filter for account problems; verify with the existing tests, and one for the filter
- [ ] 4.6 Update the sections of these screens in `UI.adoc` (§§5–11, 12.6); verify each against its mock-up

## 5. State of sync

- [ ] 5.1 Store the outcome of each sync with the phone's time in the settings, and let it be observed; verify with tests for success, rejected login and other failures, and that a success clears a rejected login even if the phone's clock and Nextcloud's differ by a day
- [ ] 5.2 Show the time of the last sync from it in the settings and the activity screen; verify with a test that an open screen updates after a sync

## 6. Inbox

- [ ] 6.1 Move undo and selection out of `EpisodeListViewModel` into parts that both lists use; verify that `EpisodeListUndoTest` and the selection tests pass unchanged
- [ ] 6.2 Add the query for undecided episodes of all podcasts without their descriptions, ordered as the specs say; verify with a Room test that covers several podcasts, episodes without a date, and handled episodes
- [ ] 6.3 Add the inbox's view model: the list taken on opening and after a refresh, rows that stay in place, single decisions, undo and refresh; verify with one test for each scenario under "Rows stay in place", "Decide on one episode" and "Refresh"
- [ ] 6.4 Add selecting with the confirmation: number, podcasts, size, warning, and leaving out what was handled in the meantime; verify with one test for each scenario under "Confirm a selection"
- [ ] 6.5 Extend the test for the rule "nothing downloads by itself": 500 new episodes, opening and refreshing the inbox; verify that no ledger row is written, no work is queued and no action is sent
- [ ] 6.6 Build the inbox screen with all states from IN-1 to IN-12; verify with Compose tests for each state, for selecting without a long press, and that neither "Select all" nor "Download all" exists

## 7. Start screen

- [ ] 7.1 Put the inbox and the podcast list into two tabs of the start destination, with the number on the tab; verify with tests for opening the app, coming back to the same tab and position, and the system's back
- [ ] 7.2 Remove the filter of the podcast list and restyle it (PO-1); verify with tests that a podcast without new episodes is listed and that one never fetched shows "–"
- [ ] 7.3 Move the first-run screen, the setup steps, the banners and the empty states to the start screen; verify with tests for each scenario under "Say what is wrong" and "Empty inbox"
- [ ] 7.4 Update `UI.adoc` for the inbox and the start screen (§§2, 3, 4, 12.1–12.5, B2, B9); verify that the navigation map has both tabs

## 8. Integration checks

- [ ] 8.1 Run `./gradlew ktlintCheck detekt lint test`; verify that everything passes
- [ ] 8.2 Compare every screen on the emulator with its mock-up in light and dark, and at a font size of 200 %; verify that each difference is fixed or written down with its reason
- [ ] 8.3 On the emulator with the test server, decide on episodes of several podcasts in the inbox by swipe, menu and selection; verify that the server received exactly these decisions and that only the chosen files exist
- [ ] 8.4 On the Pixel 10a, reserved with the `lock-resource` skill, measure the inbox with 9,500 undecided made-up episodes in a build with a temporary application ID of its own, so that the author's app and data stay untouched, and remove it afterwards; verify that the first rows appear within one second, and amend decision 0027 with the result
- [ ] 8.5 Check with TalkBack on the phone that an episode can be decided on, selected and undone; verify that every step is announced
- [ ] 8.6 Add an entry to the journal; verify that it names what was not verified

## 9. Release

- [ ] 9.1 Set version 0.9.0 and, after the author has agreed, release it; verify that the APK is signed with the existing certificate and updates 0.8.0 without losing data
