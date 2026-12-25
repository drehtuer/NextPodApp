# database-backup Specification

## Purpose

Lets the user save the app's database to a file and restore it, so that the record of handled episodes survives a new phone or the move from Podsilo to NextPod.

## Requirements

### Requirement: Name of a backup
The app SHALL suggest `nextpod-backup-YYYY-MM-DD.zip` as the name of a backup, with the current date.

#### Scenario: Export
- **WHEN** the user exports the database on 24 December 2026
- **THEN** the suggested file name is `nextpod-backup-2026-12-24.zip`

### Requirement: Restore a backup of Podsilo
The app SHALL restore backups that Podsilo made, as long as their database schema is not newer than its own.

#### Scenario: Move from Podsilo
- **WHEN** the user restores a backup made by Podsilo 0.7.3
- **THEN** the podcasts, episodes, handled states, sync position, device ID and error log are those of the backup

#### Scenario: Handled episodes stay handled
- **WHEN** a backup of Podsilo with downloaded and skipped episodes is restored
- **THEN** none of these episodes is shown as new

#### Scenario: Decisions that were not sent yet
- **WHEN** the backup contains decisions that had not reached Nextcloud
- **THEN** they are still waiting to be sent after the restore

#### Scenario: Renamed file
- **WHEN** the user has given the backup file another name
- **THEN** it is restored all the same

### Requirement: Stable backup format
The names of the entries inside a backup SHALL stay `podsilo-backup.properties` and `podsilo.db`, whatever the app is called.

#### Scenario: Contents of a new backup
- **WHEN** NextPod exports the database
- **THEN** the file contains exactly the entries `podsilo-backup.properties` and `podsilo.db`

### Requirement: Refused backups
The app SHALL refuse a file that is not a backup, is damaged or comes from a newer schema. It SHALL say which of these it is and leave the existing data unchanged.

#### Scenario: Some other file
- **WHEN** the user chooses a zip file that is not a backup
- **THEN** the app says that it is not a NextPod backup
- **AND** the existing data is unchanged

#### Scenario: Newer backup
- **WHEN** the schema of the backup is newer than that of the app
- **THEN** the app says that the backup was made by a newer version and that the app has to be updated

#### Scenario: Damaged backup
- **WHEN** the database in the backup cannot be read, or does not match the counts recorded with it
- **THEN** the app says that the backup could not be read
- **AND** the existing data is unchanged

### Requirement: No credentials in a backup
A backup SHALL NOT contain the Nextcloud login.

#### Scenario: Restore on a new installation
- **WHEN** a backup is restored
- **THEN** the Nextcloud login of the app is the same as before the restore
