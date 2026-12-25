# app-identity Specification

## Purpose

The name and application ID under which the app appears to the user, to Android and to the user's Nextcloud server.

## Requirements

### Requirement: App name
The app SHALL be called "NextPod" wherever it names itself: in the launcher, on its screens, in dialogs, messages and notifications.

#### Scenario: Launcher
- **WHEN** the app is installed
- **THEN** the launcher shows it as "NextPod"

#### Scenario: Podcast list
- **WHEN** the podcast list is shown
- **THEN** its top bar has the name "NextPod"

#### Scenario: No old name
- **WHEN** the user goes through every screen, dialog and notification
- **THEN** the name "Podsilo" does not appear

### Requirement: Application ID
The app SHALL have the application ID `net.drehtuer.nextpod` in debug and release builds.

#### Scenario: Podsilo is installed
- **WHEN** NextPod is installed on a phone that has Podsilo
- **THEN** both apps are installed
- **AND** the data of Podsilo is unchanged

### Requirement: Name towards Nextcloud
The app SHALL identify itself as "NextPod" when it asks Nextcloud for a login, so that the user recognises its access on the server.

#### Scenario: Login
- **WHEN** the user connects the app to Nextcloud
- **THEN** the login request has the user agent "NextPod"

### Requirement: Link to the source code
The settings SHALL link to the repository of the app under its current name.

#### Scenario: Open the source code
- **WHEN** the user opens the link to the source code in the settings
- **THEN** the browser is asked to open `https://github.com/drehtuer/NextPodApp`
