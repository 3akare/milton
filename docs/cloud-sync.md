# Cloud sync through the reader's Google Drive

[Delivery tracker](implementation-plan.md#delivery-tracker) · [Data today](architecture.md#where-data-lives) · [Handoff](../HANDOFF.md)

**A design. Nothing here is built.** The owner asked for sync on 30 December 2026. Its place in 0.9, and the computer app in 1.0, are proposed and await the owner's go-ahead.

## What the owner wants

A book is imported and kept locally. The reader can choose to upload it to a folder in their own Google Drive that is only for Milton. Every signed-in device then sees it, can read or download it, and continues where another stopped, from phone to computer. The owner runs no server, database or infrastructure. The simplest approach that works.

## Design

- **Direct to Drive.** The app calls the Google Drive API itself. Scope `drive.file`, which covers only files Milton creates or the reader picks, and which Google classes as non-sensitive.
- **Sign-in.** On Android, `AuthorizationClient` (Google Play services) returns an access token with no server. A token lasts one hour, and asking again returns a new one without a prompt once access is granted. Each platform needs its own OAuth client ID, all in one Google Cloud project.
- **Folder.** A visible `Milton` folder holds the book files under their normal names, plus a small data folder.
- **Identity.** Books are matched across devices by the SHA-256 Milton already stores. Drive file IDs and local book IDs are not used for matching, so saved keys are translated, as [restore](architecture.md#backup-format) does today. A changed edition is a different book.
- **State.** Each device writes only its own small state file: places, highlights, notes, bookmarks, collections and deletions, with timestamps. Every device reads all files and merges them, so two devices never overwrite each other. Notes and highlights combine. For the place in a book the newest wins, and the reader can go back.
- **When.** Without a server nothing can push. Devices check on open, on return and periodically. A change does not appear instantly.

## Prove this first

**Can the computer see files the phone created?** Phone and computer use different client IDs. Reports from other projects conflict on whether `drive.file` access is shared across client IDs of one Google Cloud project or belongs to each client. No Google statement has been found. Before building anything else, create a file with one client and list it with the other. If it is not visible, the options to weigh are Google's file picker, one client type for every platform, or a broader scope that needs heavier verification. The last two affect privacy and effort, so take the choice to the owner.

## Limits

- A file the reader drops into the folder by hand is not visible under `drive.file`.
- Android sign-in needs Google Play services.
- The app needs the `INTERNET` permission. This reverses the earlier rule of no network access, and the package check, privacy statement and notices must change with it. Without sign-in, Milton should behave as it does now.
- Drive storage counts against the reader's quota.
- The preference store records no times today, so merging needs them added. Data saved before that has none.

## Needed from the owner

One free Google Cloud project with the Drive API enabled, a consent screen and the client IDs. In **Testing** status there are at most 100 listed users and authorization expires after 7 days, so it must be set to **In production**. Google applies a basic verification for this scope.

Still to decide: whether removing a book on one device removes it from Drive and from other devices.

## What has been checked

| Claim | Basis |
| --- | --- |
| Token without a server, one-hour lifetime, Android client needs package name and signing certificate SHA-1 | Google's [Android authorization guide](https://developer.android.com/identity/authorization), read 30 December 2026. It also describes a Web client ID for apps with a backend; whether Milton needs one is untested. |
| `drive.file` is non-sensitive | [Drive scope guide](https://developers.google.com/workspace/drive/api/guides/api-specific-auth). Cited, but the page could not be opened from the build session. |
| Testing limits and production status | [Manage app audience](https://support.google.com/cloud/answer/15549945). The page could not be opened; a web search summary agreed on 100 users and 7 days. |
| Desktop sign-in through a loopback address on the computer | General knowledge and other projects' pull requests. Check Google's installed-app documentation, including how it wants a client secret handled in a public repository. |
| Cross-client visibility | **Unresolved.** See above. |

## Computer app

The desktop target runs the shared UI for development. It opens only small TXT files into a temporary library, and cannot import or render the reader's real documents. That is the main cost of DESK-1: storage, import, PDF rendering and the other formats on the computer, then sign-in and continuing from the phone.
