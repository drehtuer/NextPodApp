# inbox Specification

## Purpose

The start screen: one list of all episodes the user has not decided on, from every podcast, with the podcasts next to it. It is where the user downloads new episodes or marks them as played.

## Requirements

### Requirement: Start screen with two tabs
The app SHALL start with the tab "Inbox", next to the tab "Podcasts". The tab "Inbox" SHALL show the number of undecided episodes.

#### Scenario: Opening the app
- **WHEN** the user opens the app
- **THEN** the inbox is shown

#### Scenario: Coming back
- **WHEN** the user opens a podcast from the tab "Podcasts" and goes back
- **THEN** the tab "Podcasts" is shown at the same position

#### Scenario: Nothing undecided
- **WHEN** no episode is undecided
- **THEN** the tab "Inbox" shows no number

### Requirement: Undecided episodes from all podcasts
The inbox SHALL list every episode for which no decision exists, on this device or in Nextcloud, from all subscribed podcasts. Each row SHALL name the title, the podcast, the date and the length, and show the artwork.

#### Scenario: Several podcasts
- **WHEN** two podcasts have undecided episodes
- **THEN** the inbox lists the episodes of both, each with the name of its podcast

#### Scenario: Handled in another app
- **WHEN** an episode was played in another app and a sync has brought this in
- **THEN** the inbox does not list it the next time it is opened

#### Scenario: Unknown length
- **WHEN** a feed gives no length for an episode
- **THEN** its row shows the date alone

### Requirement: Order
The inbox SHALL list the newest episode first, under a heading for each month. Episodes without a date SHALL come last.

#### Scenario: Episode without a date
- **WHEN** an undecided episode has no date
- **THEN** it is listed after all episodes with a date

### Requirement: Rows stay in place
Rows of the inbox SHALL NOT move because of something the user did not do. New episodes SHALL appear after a refresh by the user or when the inbox is opened again, or at once if the inbox is empty.

#### Scenario: New episode in the background
- **WHEN** a background refresh finds an episode while the inbox is open
- **THEN** the rows stay where they are and the number on the tab goes up

#### Scenario: Handled elsewhere while the inbox is open
- **WHEN** a sync brings in that a listed episode was played in another app
- **THEN** its row stays in place and says that it was handled in another app

### Requirement: Decide on one episode
The user SHALL be able to download an episode or mark it as played by swiping its row, from the row's menu and on the episode's own screen. The swipes SHALL follow the setting for each direction.

#### Scenario: Swipe to download
- **WHEN** "Swipe right" is set to "Download" and the user swipes a row to the right
- **THEN** the row leaves the inbox and "Undo" is offered for five seconds, or longer if Android is set to give more time

#### Scenario: Undo
- **WHEN** the user taps "Undo" in time
- **THEN** the episode is back in its place, nothing is downloaded and nothing is sent to Nextcloud

#### Scenario: Leaving early
- **WHEN** the user leaves the inbox before the time for "Undo" is over
- **THEN** the decision is carried out

#### Scenario: Back gesture
- **WHEN** the user makes Android's back gesture from the edge of the screen
- **THEN** no episode is decided on

### Requirement: Select episodes
A long press on a row SHALL start selecting. Ticked episodes SHALL be downloadable or markable as played together. The inbox MUST NOT offer to select or download everything at once.

#### Scenario: Selecting
- **WHEN** the user presses a row for long and taps two more
- **THEN** the screen says "3 selected" and offers "Mark as played" and "Download"

#### Scenario: No action for everything
- **WHEN** the user looks through the inbox, its menus and the selection
- **THEN** there is neither "Select all" nor "Download all"

#### Scenario: Screen reader
- **WHEN** a screen reader is on
- **THEN** selecting can be started without a long press

#### Scenario: Going on with a screen reader
- **WHEN** a screen reader is on and the user decides on an episode or undoes a decision
- **THEN** the focus moves to the next row, or to the episode that came back, instead of the top of the screen

#### Scenario: Starting a selection with a screen reader
- **WHEN** a screen reader is on and the user starts selecting with an episode
- **THEN** the focus stays on that episode

#### Scenario: Time for undo with a screen reader
- **WHEN** a screen reader is on and the user swipes a row or uses the action of the same name
- **THEN** "Undo" is offered for at least 20 seconds, also as an action of every row

### Requirement: Confirm a selection
Before ticked episodes are downloaded or marked as played, the app SHALL ask, naming the number of episodes and their podcasts. Nothing is changed before the user confirms.

#### Scenario: Download a selection
- **WHEN** the user has ticked three episodes from three podcasts and taps "Download"
- **THEN** a dialog names three episodes, the three podcasts and the estimated size
- **AND** the downloads start only after "Download" is tapped there

#### Scenario: Mark a selection as played
- **WHEN** the user has ticked episodes and taps "Mark as played"
- **THEN** a dialog names their number and says that Nextcloud is told

#### Scenario: Not enough space
- **WHEN** the estimated size is larger than the free space
- **THEN** the dialog warns about it, and downloading is still possible

#### Scenario: Unknown size
- **WHEN** the length of a ticked episode is unknown
- **THEN** the dialog names no size

#### Scenario: Handled in the meantime
- **WHEN** a sync marks one of three ticked episodes as handled before the user confirms
- **THEN** only the other two are downloaded, and the message afterwards says two

### Requirement: No download without a decision
Showing, opening, refreshing or syncing the inbox SHALL NOT download an episode or send a decision to Nextcloud.

#### Scenario: Many new episodes
- **WHEN** a refresh brings 500 new episodes into the inbox
- **THEN** no download starts and no decision is sent

### Requirement: Refresh
Pulling down on either tab SHALL sync with Nextcloud and then fetch all feeds.

#### Scenario: Refresh the inbox
- **WHEN** the user pulls the inbox down while online
- **THEN** new episodes are listed when the refresh is done

#### Scenario: Refresh while offline
- **WHEN** the user pulls the inbox down without a network
- **THEN** the app says at once that there is no network, and the list stays

### Requirement: Say what is wrong
The inbox SHALL say above the list when the phone is offline, when Nextcloud rejects the login, and when downloads are paused, with a button where the user can fix it. The list SHALL stay usable.

#### Scenario: Login rejected
- **WHEN** Nextcloud has rejected the login since the last successful sync
- **THEN** the inbox says so, names the number of decisions not sent, and offers "Connect again"

#### Scenario: Folder not available
- **WHEN** the download folder is not available
- **THEN** the inbox says that downloads are paused and offers "Choose folder"

### Requirement: Empty inbox
An inbox without episodes SHALL say why, and MUST NOT offer to add a podcast.

#### Scenario: Not connected
- **WHEN** no Nextcloud is connected
- **THEN** the start screen explains the app and offers "Connect Nextcloud", without tabs

#### Scenario: Setup not finished
- **WHEN** Nextcloud is connected and no download folder is chosen
- **THEN** the inbox shows the remaining steps above the list

#### Scenario: No subscriptions
- **WHEN** Nextcloud has no podcast subscriptions
- **THEN** the inbox says that feeds are added in Nextcloud, and offers "Refresh"

#### Scenario: All decided
- **WHEN** there are subscriptions and no undecided episodes
- **THEN** the inbox says "All caught up" and leads to the podcasts

### Requirement: All podcasts are listed
The tab "Podcasts" SHALL list every subscribed podcast, with the number of its undecided episodes, and has no filter. A podcast that was never fetched SHALL show "–" as its number.

#### Scenario: Podcast without new episodes
- **WHEN** every episode of a podcast is decided
- **THEN** the podcast is still listed

### Requirement: Fast with a full library
With 9,500 undecided episodes on a Pixel 10a, the inbox SHALL show its first rows within one second of opening the app.

#### Scenario: Before old episodes are marked as played
- **WHEN** 9,500 episodes are undecided and the user opens the app
- **THEN** the first rows are visible within one second
