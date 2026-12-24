# Proposal

## Why

NextPod still looks like Podsilo: red on warm paper, square corners and a silo as its mark. It should look like the other Next apps, which share the Cloudsync design system. The redesign also closes a gap in the app's main job: deciding on new episodes means opening every podcast in turn, because there is no list across podcasts.

## What Changes

- **Look:** colours, type, shapes, spacing and icons come from Cloudsync, with fixed colours in light and dark. Material Symbols Rounded replace the Lucide icons.
- **Inbox:** the app starts with one list of all undecided episodes from every podcast, newest first. The podcast list is one tap away. It always shows every podcast, so its filter "With new episodes" goes.
- **Selecting in the inbox:** ticked episodes can be marked as played or downloaded, after a confirmation that names their number. The inbox has no "Select all" and no "Download all".
- **Sync state:** synced, syncing, offline and failed get their own icon, words and colour.
- **Mark:** headphones with a download arrow replace the silo: as app icon with a themed layer, as notification icon and in the app.

Not part of this change:

- The rename, which is `rename-to-nextpod` and comes first.
- Any change to what counts as undecided, to sync, downloads, file naming or the database schema.
- Automatic downloads, feed management or a player.
- A choice of accent colour, layouts for tablets, or a widget.

## Capabilities

### New Capabilities

- `visual-design`: colours, type, shapes, icons and components of every screen, and the app icon.
- `inbox`: the list of undecided episodes across podcasts, what can be done there, and how it leads to the podcasts.

### Modified Capabilities

None.

## Impact

- **Code:** the theme, `:core:ui`, every screen in `:feature:episodes` and `:feature:settings`, navigation, and the notification icon.
- **Data:** the database does not change, and the queries behind the episode list already work without a podcast. The settings gain the outcome of the last sync.
- **Existing rules:** `.claude/CLAUDE.adoc` §1 limits downloading a selection to one podcast. This change extends it to episodes ticked in the inbox, as an amendment of decision 0014. Decision 0027 (no paging library) assumed that no screen shows the whole library, so it has to be measured again on the phone. `CLAUDE.adoc` §3 names Lucide for the icons and changes too.
- **Documentation:** `UI.adoc` describes the old look and the podcast list as home, and is updated with the change.
- **Dependencies:** the Lucide artifact can go. The icons are added as vector drawables under the Apache License 2.0.
