# visual-design Specification

## Purpose

The look that all screens share: colours, type, shapes, icons, the signs for sync and downloads, and the app's mark. It follows Cloudsync, the design system of the Next apps.

## Requirements

### Requirement: Shared colours
The app SHALL use the colours of the Cloudsync design system, with one fixed set for light and one for dark. It MUST NOT take colours from the wallpaper.

#### Scenario: Light and dark
- **WHEN** the user switches the appearance between "Light" and "Dark"
- **THEN** every screen, dialog and menu uses the colours of that set

#### Scenario: Wallpaper colours
- **WHEN** the phone derives its colours from the wallpaper
- **THEN** the colours of the app stay the same

### Requirement: Readable contrast
Text SHALL have a contrast of at least 4.5:1 to its background. Icons and the edges of controls SHALL have at least 3:1. Both hold in light and dark, and for dimmed rows.

#### Scenario: Handled episode
- **WHEN** an episode that was downloaded or played is shown dimmed
- **THEN** its title and its state still have a contrast of at least 4.5:1

### Requirement: Type and shapes
The app SHALL use Cloudsync's type scale and corner radii: 8 dp for artwork and fields, 12 dp for banners and cards, 28 dp for dialogs, and fully rounded buttons.

#### Scenario: Dialog
- **WHEN** a dialog is open
- **THEN** its corners have a radius of 28 dp and its buttons are aligned to the right

### Requirement: Icons
Every icon SHALL come from Material Symbols Rounded, except the app's mark. An icon that is a button MUST have a spoken label.

#### Scenario: Icon button with a screen reader
- **WHEN** a screen reader focuses an icon button
- **THEN** it reads what the button does

### Requirement: Colour is never the only sign
Every state SHALL be shown by an icon and a word in addition to its colour.

#### Scenario: Failed download
- **WHEN** the download of an episode has failed
- **THEN** its row shows an error icon and the reason in words

### Requirement: Signs for downloads
An episode SHALL show the state of its download: progress in the primary colour, waiting in neutral grey, downloaded in green, and failed in the error colour.

#### Scenario: Running download
- **WHEN** an episode is downloading and its size is known
- **THEN** its row shows a progress bar, the percentage and the amount downloaded

#### Scenario: Waiting for Wi-Fi
- **WHEN** a download waits for Wi-Fi
- **THEN** its row says "Waiting for Wi-Fi" in neutral grey, not in the error colour

### Requirement: Signs for sync
The app SHALL show whether it is synced, syncing, offline, waiting to send decisions, or whether sync has failed, each with its own icon and words. Only a failure uses the error colour.

#### Scenario: Offline
- **WHEN** the phone has no network and three decisions are not sent yet
- **THEN** the app says so in neutral grey and names the number

#### Scenario: Decisions waiting
- **WHEN** the phone is online and decisions are not sent yet
- **THEN** the activity screen names their number and does not claim that everything is synced

### Requirement: Usable for everyone
Everything that can be tapped SHALL measure at least 48 by 48 dp. Every screen SHALL stay usable at a font size of 200 %, with titles cut off before actions are.

#### Scenario: Large font
- **WHEN** the font size of the phone is 200 %
- **THEN** every action on every screen can be reached and read

### Requirement: Loading placeholder
While content is loaded for the first time, the app SHALL show flat placeholders in the shape of the rows, without animation.

#### Scenario: First sync
- **WHEN** the account is connected and no subscription has arrived yet
- **THEN** the start screen shows placeholders, not the text for missing subscriptions

### Requirement: Mark
The mark of the app SHALL be white headphones with a download arrow in light orange, on blue. The launcher, the start screen, the first-run screen, the settings and notifications SHALL use it.

#### Scenario: Themed icons
- **WHEN** the launcher uses themed icons
- **THEN** it shows the mark in one colour of the phone's theme

#### Scenario: Notification
- **WHEN** a download shows a notification
- **THEN** the status bar shows the mark in one colour

#### Scenario: Old mark
- **WHEN** the user goes through every screen and notification
- **THEN** the silo does not appear

### Requirement: Nothing is lost
Every function of the screens before the redesign SHALL stay available, except the filter "With new episodes" of the podcast list.

#### Scenario: Podcast
- **WHEN** a podcast is open
- **THEN** its filters, "Download all", "Select all" and "Mark all as played" are available as before

#### Scenario: Error log
- **WHEN** the error log is open
- **THEN** every filter it had before is available, including the one for account problems
