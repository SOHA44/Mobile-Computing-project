
# ASU Student Companion and FindBack

This repository contains the Flutter-based ASU Student Companion and a native Android implementation of ASU FindBack, a lost-and-found app for the Ain Shams University community.

## ASU Student Companion (Flutter)

The Flutter app is in the repository root (`pubspec.yaml` and `lib/`). Its home screen presents a student dashboard, with separate schedule, tasks, and profile screens.

### Run the Flutter app

1. Install Flutter and an Android emulator or connect an Android device.
2. From the repository root, fetch dependencies:
   ```bash
   flutter pub get
   ```
3. Start the app:
   ```bash
   flutter run
   ```

## ASU FindBack (native Android)

ASU FindBack gives students, academic staff, and employees one place to report lost items, publish found items, search reports, and claim belongings instead of relying on scattered group chats and notice boards. Its Kotlin Android app is in the `app/` module.

On a busy campus, phones, wallets, keys, and ID cards get misplaced. FindBack brings the process together:

1. Someone who **lost** an item creates a lost report.
2. Someone who **found** an item publishes a found report.
3. Anyone can **browse and search** the reports.
4. The owner claims an item with a message, and the report owner accepts or rejects the claim.
5. In-app notifications keep everyone involved up to date.

### Features

- **Authentication:** sign up and sign in; the session is kept locally, and logout is available.
- **Lost and found reports:** item name, description, location, date, contact info, and an optional photo from the camera or gallery. Future dates are not allowed.
- **Browse and filter:** home screen grid with All / Found / Lost filters, plus "my lost" and "my found" views.
- **Search:** partial, case-insensitive matches in report names, descriptions, and locations. Results appear as a list and open to item details. An active search covers all reports regardless of the selected filter.
- **Item details:** full report view with a button to claim the item.
- **Claims:** claimants must write a message and cannot claim their own reports. Claims have `PENDING`, `ACCEPTED`, or `REJECTED` status.
- **Received claims:** report owners review claims on their items. Accepting one claim automatically rejects the other pending claims for that item.
- **Notifications:** created when a report is saved, a claim is submitted, and a claim is accepted or rejected. Includes an unread badge and mark-as-read.
- **Profile:** view account info and update name, phone number, and password.

### Tech stack

| Area | Technology |
|---|---|
| Language | Kotlin |
| Platform | Native Android (min SDK 24, Android 7.0+) |
| UI | Activities with XML layouts, Material components |
| Local database | Room (SQLite) |
| Async work | Kotlin coroutines |

### Data model

The `AppDatabase` class exposes one DAO per entity:

| Entity | Main attributes |
|---|---|
| `User` | id, name, email, password, phone number, faculty |
| `Items` | id, name, description, photo, date, location, contact info, owner, type (lost/found) |
| `Claim` | id, item, claimant, claimant name, message, status |
| `NotificationEntity` | id, user, title, message, type, related item, created-at, is-read |

Items reference their owner, and claims reference both the item and the claimant, with cascading deletes so dependent records are removed together.

### Main screens

| Screen | Purpose |
|---|---|
| Welcome | Entry point |
| Sign up / Sign in | Account creation and login |
| Home | Browse, filter, and search reports |
| Add item | Create a lost or found report |
| Item details | View a report and start a claim |
| Claim | Submit a claim with a message |
| Received claims | Accept or reject claims on your items |
| Notifications | View and manage notifications |
| Profile / Update profile | View and edit account info |

### Run the native Android app

Open the repository in Android Studio, let Gradle sync finish, then run the `app` module on an emulator or physical device running Android 7.0 (API 24) or higher.

### Limitations and future work

- Data is stored **locally on the device**, so reports are not shared between devices yet. A shared backend is the next major step.
- Passwords are currently stored as plain text and should be hashed before any real deployment.
- Planned: better search filters, automatic matching between lost and found reports, image-based search, and usability testing with students and staff.

## Team

- Khalid Abdelhamid Hosni Abdelhamid
- Ahmed Khalil Mohamed El-Araby Mohamed
- Soha Sayed Refaay Abdelhamid
- Hoda Samy Abdo Zaki
- Sara Abdelhamid Abdelazim Abdelazim
  - Samaa Mohamed Abdallah Mahdy

## Documentation

A two-page project abstract in ACM format is included in the repository: `ASU_FindBack_ACM_Abstract.pdf`.

