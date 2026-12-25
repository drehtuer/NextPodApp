# Design

This document holds the design brief, the approved mock-ups and the technical decisions. The author approved the mock-ups on 2026-12-24, with app icon A. Where words here and a mock-up differ, this document and the specs count.

- **Mock-ups:** https://claude.ai/artifact/F5bjdvoRdHfu9NpgZdDr5m (private to the project owner)
- **Design system:** Cloudsync, https://claude.ai/artifact/X3aFsDXLL1qTFopup2nsA4

## Context

NextPod follows the podcast subscriptions of the user's Nextcloud. It lists new episodes, and the user decides on each: download it, or mark it as played. Downloads go to a folder of the user's choice, and another app plays them. It is used by one person, on a Google Pixel 10a (6.3 inches, 1080 × 2424).

What matters, in this order:

1. Deciding on what is new, quickly and without mistakes, because decisions are sent to Nextcloud and other apps act on them.
2. Seeing whether downloads arrive, and what is stuck.
3. Knowing whether decisions have reached Nextcloud, without being bothered by it.
4. Setting up once: Nextcloud, folder and file names.

## Goals / Non-Goals

**Goals:** every screen in Cloudsync's look, light and dark, the new inbox, and a new mark.

**Non-Goals:** new features beyond the inbox, tablet layouts, a player, feed management.

## Decisions

### Fixed for the design

- Cloudsync's tokens, light and dark, no dynamic colour. The mock-ups needed no new token.
- Material 3 components on Jetpack Compose. English only. Material Symbols Rounded, weight 400, 24 dp.
- Text has a contrast of 4.5:1, icons and edges of controls 3:1. Touch targets are at least 48 dp. Every screen works at a font size of 200 %. Colour is never the only sign.
- Swipes stay an accelerator: every swipe is also in the row's menu and on the episode screen. Swipeable rows stay 16 dp away from the edges of the screen, so that Android's back gesture does not decide on an episode.
- Rows never move because something changed in the background.
- No "add podcast" anywhere. Nothing suggests that a download starts by itself.

### The inbox is home

- It shows undecided episodes from all podcasts, newest first, under month headings, with the podcast's name on every row. Episodes without a date come last.
- "Inbox" and "Podcasts" are two tabs of one start screen, so neither is hidden behind the other. Alternatives were a drawer, which hides the podcasts, and a bottom bar, which takes space from the list for two entries.
- It has no other filters. "Downloaded", "Played" and "All" stay in the podcasts.
- Tapping a row opens the episode; long-pressing starts selecting.

### Selecting in the inbox

- Ticked episodes can be marked as played or downloaded. Both ask first and name the number of episodes and podcasts.
- There is no "Select all" and no "Download all" in the inbox, because together with "Download" it would be the global download that the project rules out. Inside a podcast, both stay.
- The confirmation warns if the estimated size exceeds the free space, as today, but never blocks.

### Download states use existing colours

Downloading uses `primary`, like syncing. Waiting uses the neutral `sync-offline`, because it is normal. Failed uses `error`. "Downloaded" uses `sync-ok`. No hue is added, and each state has an icon and a word.

### The mark is candidate A

White headphones with an arrow in `#FFB870` between the ear cups, on `#00639B`. It is the same in light and dark. The foreground stays within the central 66 dp of the 108 dp canvas. The themed layer and the notification icon use one colour. The microphone (B) and the sound bars in a tray (C) were rejected, because A is still readable at 24 dp.

### The podcast list has no filter

It always lists every podcast. "With new episodes" made the start screen a worklist, which is now the inbox. The count on each row stays. The default follows from this change and was named when the mock-ups were presented; it is easy to bring back.

### One theme, two schemes

- The theme sets every Material colour role, so that none falls back to Material's default. Today `secondaryContainer` does, on selected rows and on the swipe.
- Material has no role for the sync colours (`sync-ok`, `sync-offline` and their containers). They come from a small composition local next to the theme. `sync-error` is Material's `error`.
- Icons are vector drawables in `:core:ui`, behind the existing icon object, so that screens keep naming a meaning and not a glyph. `material-icons-extended` was rejected, because Google no longer recommends it and it lacks the Symbols set. No dependency is added; Lucide goes.

### The inbox reuses the episode list

- The queries already work without a podcast, and `EpisodeUi` has the podcast's title. The inbox gets its own view model and state, because it has no filter, no feed error and no bulk action. Rows, swipes, undo, month headings, triage and the confirmation are shared; the logic for undo and selection moves out of `EpisodeListViewModel` for that, instead of being copied.
- "Inbox" and "Podcasts" are tabs inside one destination, so that both keep their scroll position. The app starts with the inbox, and coming back from another screen shows the tab that was open. The system's back closes the app from either tab.
- Tapping a row, the menu, and downloading use the existing routes and `TriageWriter`. Nothing writes to the ledger in a new way.

### The inbox only changes when the user does something

The list is taken when the start screen opens and after a refresh by the user, like the order of the podcasts today. In between, a row leaves only by a decision made in this app. A row handled elsewhere keeps its place and gets its word. New episodes are held back until the next refresh or opening; the count on the tab is always current. Alternative: show changes at once and rely on the list keeping its scroll position. This was rejected, because an episode that appears between visible rows still moves the row under the finger.

### A selection is checked when it is confirmed

A sync can handle a ticked episode while the dialog is open. On confirming, episodes that already have an entry in the ledger are left out, so that nothing handled elsewhere is downloaded. The message afterwards names the number that was really queued.

### The outcome of the last sync is stored in the settings

The start screen needs the time of the last sync and whether Nextcloud rejected the login. What exists does not fit: the stored time is Nextcloud's clock and is read only once per screen, and the entries of the error log use the phone's clock. Comparing the two would show the banner wrongly if the clocks differ.

Each sync therefore stores its outcome in the settings (DataStore): succeeded, login rejected or failed, with the phone's time. The start screen, the settings and the activity screen observe it. Nextcloud's time stays what it is, the position for the next request. The number of unsent decisions comes from the existing query. The database schema does not change.

### Performance is measured, not assumed

The inbox is the first screen that shows the whole library, which is a reason to reopen decision 0027. The limit: on the Pixel 10a, with 9,500 undecided episodes, the first rows are visible within one second of opening the app, and scrolling drops no visible frames. The full descriptions are not loaded for the inbox, because its rows don't show them. If that is not enough, a paging library is a question to the author, because it would be a new dependency.

## States in the mock-ups

| ID | Screen | State |
| --- | --- | --- |
| IN-1 | Inbox | Episodes from several podcasts |
| IN-2 | Inbox | Swiping right to download |
| IN-3 | Inbox | After a swipe, with "Undo" |
| IN-4 | Inbox | Selecting |
| IN-5 | Inbox | Confirming the download of a selection |
| IN-6 | Inbox | Nothing left to decide |
| IN-7 | Inbox | Offline, with decisions waiting |
| IN-8 | Inbox | Nextcloud login rejected |
| IN-9 | Inbox | Downloads paused, folder not available |
| IN-10 | Inbox | Not connected yet |
| IN-11 | Inbox | Setup not finished |
| IN-12 | Inbox | No subscriptions |
| PO-1 | Podcasts | List, with downloads and a podcast never fetched |
| EP-1 | Podcast | To decide |
| EP-2 | Podcast | All, with every state of an episode |
| EP-3 | Podcast | Menu of the screen |
| EP-4 | Podcast | Confirming "Download all", larger than the free space |
| EP-5 | Podcast | Feed could not be fetched |
| EP-6 | Podcast | Selecting, with "Select all" |
| EP-7 | Podcast | Downloaded, with "Mark all as played" |
| EP-8 | Podcast | Menu of an episode |
| DE-1 | Episode | Undecided |
| DE-2 | Episode | Downloading |
| DE-3 | Episode | Downloaded |
| DE-4 | Episode | Failed |
| SE-1 | Settings | Connected |
| SE-2 | Settings | Preview before marking old episodes |
| SE-3 | Settings | Warning before a restore |
| CO-1 | Connect | Address, with an error |
| CO-2 | Connect | Waiting for the browser |
| CO-3 | Connect | Confirming the account |
| NA-1 | File naming | Templates and preview |
| AC-1 | Activity | Downloads in every state, sync and recent decisions |
| AC-2 | Activity | Nothing to show |
| LO-1 | Error log | Entries, one with details |

## Risks / Trade-offs

- [The inbox is very long before old episodes are marked as played] → It is loaded lazily and measured on the phone. The setting for old episodes stays the way to clear it.
- [A selection across podcasts downloads more than intended] → No "Select all", a confirmation with the number, and each download can be cancelled.
- [Swiping in a mixed list hits the wrong podcast] → The podcast's name and artwork are on every row, and a swipe can be undone for five seconds.

- [The approved mock-ups lack a state] → Loading uses flat placeholders in the size of the rows, without shimmer, as Cloudsync asks. Pulling to refresh uses Material's indicator.
- [The mock-up of the error log lacks the filter for account problems] → The filter stays, as the specs say, and the row of filters scrolls.
- [Everything looks different at once, and regressions hide in that] → The theme and icons land first, without changing behaviour, then screen by screen, then the inbox.

## Migration Plan

This change starts after `rename-to-nextpod` is merged, and paths in the tasks use the new package. It is released as 0.9.0. There is no data to migrate. Going back means installing the previous version, which reads the same database.

## Open Questions

None.
