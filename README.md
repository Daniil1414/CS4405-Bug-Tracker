# Bug Tracker — CS 4405 Unit 3

A reference Android project (Kotlin, Room 2, Retrofit, WorkManager) with a local Python SQLite HTTP API. This is a classroom prototype, not a production service. Android compilation and emulator execution have not been verified in the preparation environment. The backend tests and Git workflow can be reproduced locally.

## Run
1. Install Android Studio, JDK 17, Android SDK 35 and Gradle 8.9. Open this directory as a Gradle project. If needed, run `gradle wrapper --gradle-version 8.9` using installed Gradle; wrapper binaries are not included. Sync Gradle and select an Android emulator (API 26 or higher).
2. In a separate terminal run `python backend/server.py` (Python 3). The emulator accesses the host via `http://10.0.2.2:8080/`. Keep the server running. Cleartext and unauthenticated access are for this loopback demo only; do not deploy it publicly.
3. Run the app. Enter an issue title, description, priority (LOW/MEDIUM/HIGH), status (OPEN/IN_PROGRESS/CLOSED), and tap Save issue locally. Edit and Delete are available on every ticket. Retry / refresh sync clears blocked errors and schedules work. A separate durable draft is saved as text changes. A UUID is retained until save succeeds, allowing a repeated save after interruption.
4. From another terminal, `curl http://127.0.0.1:8080/issues` shows the server snapshot including deletion markers. Use a second emulator or API requests to demonstrate incoming server changes.
5. Run `python backend/test_api.py` with the server stopped first. Tests cover create, read, update, delete, replay and invalid input.

## Android verification checklist (not yet executed)
- Disable emulator network; create, edit, and delete tickets. Confirm visible local changes and pending status. Force-stop and reopen: local changes should remain.
- While typing a new ticket, rotate the screen, background/resume, then force-stop and reopen. Check draft restoration. Save; check that a retry of the same draft does not duplicate the issue.
- Restore connectivity; trigger sync, inspect the server, and confirm pending status clears. Stop the server to exercise retries; restart and verify eventual recovery.
- Modify a server issue from a second client and refresh. Confirm remote changes appear in the app and remote tombstones hide deleted issues. Check that unsent local revisions are not overwritten.
- Capture emulator screenshots and logcat/Database Inspector evidence for your submission. Do not claim tests passed until you have run them.

## Git evidence and publishing
The accompanying bundle contains real local commits, feature/hotfix branches and tags. They were pushed to a separate local bare Git repository, not GitHub. Clone the bundle and restore all branches using:

```sh
git clone ../bugtracker.bundle bugtracker-git
cd bugtracker-git
git fetch origin 'refs/heads/*:refs/remotes/origin/*'
git branch feature/room origin/feature/room
git branch feature/sync origin/feature/sync
git branch hotfix/sync-scheduling origin/hotfix/sync-scheduling
git log --all --graph --oneline --decorate
```
To publish, create an empty GitHub repository under your own account, then use:
```sh
git remote set-url origin https://github.com/YOUR-USERNAME/bug-tracker.git
git push -u origin main
git push origin feature/room feature/sync hotfix/sync-scheduling
git push origin --tags
git ls-remote --heads --tags origin
```
Replace YOUR-USERNAME. The tags v1.0 and v1.1 identify demonstration snapshots, not Android-tested production releases. Review the code, perform the emulator tests, and disclose assistance as required by the course before submission.
