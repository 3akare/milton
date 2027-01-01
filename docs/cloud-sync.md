# Books in the cloud

[Delivery tracker](implementation-plan.md#delivery-tracker) · [Data today](architecture.md#where-data-lives) · [Handoff](../HANDOFF.md)

**Not built, and parked.** The owner will come back to this and the computer app by about 3 January 2027. Until then the only focus is the Android app. Do not ask about Google Cloud or their computer before then.

## What the owner asked for

“Save the book on the cloud, and then when I open the app I should be able to download it.” Apple Books is the model. No server for the owner to run. Do not over-engineer it.

**Books only.** Reading place, notes, highlights, bookmarks and collections stay on the device, in the local database as now. The reader remembers their page.

## How it would work

1. A book is imported and kept on the device, as today.
2. The reader chooses **Upload to Cloud** on a book, or wording as calm as Apple Books would use. The first time, they sign in with Google.
3. The file goes into a `Milton` folder in their own Google Drive, under its normal name.
4. On another signed-in device, opening Milton shows the book. The reader downloads it and it joins the local library like any import.

Milton goes online only to sign in, upload, list and download. Importing identical bytes already reuses the local copy, so a download does not make a duplicate.

## Technical notes for whoever builds it

- The app calls the Google Drive API itself with the `drive.file` scope, which covers only files Milton creates or the reader picks.
- On Android, `AuthorizationClient` (Google Play services) returns an access token with no server. A token lasts one hour, and asking again returns a new one without a prompt once access is granted.
- The `INTERNET` permission is a line in the app's manifest. Users are never asked about it, and the owner has no objection to adding it. The package check, privacy statement and notices change with it.
- A file the reader drops into the folder by hand is not visible under `drive.file`.
- Drive storage counts against the reader's quota.
- One free Google Cloud project with the Drive API, a consent screen and a client ID per platform. In **Testing** status there are at most 100 listed users and authorization expires after 7 days, so it must be set to **In production**.

## Computer app

It would list and download the same books. The desktop target runs the shared UI for development: it opens only small TXT files into a temporary library, and cannot import or render real documents. That is most of the work.

**Test this before building it.** The computer uses a different client ID from the phone. Reports from other projects conflict on whether `drive.file` lets one client see files another created in the same project. Create a file from one and list it from the other. Two Android devices share one client, so phone to phone does not depend on this.

## To settle when this is picked up

Whether removing a book from a device also removes it from the cloud.

The [privacy statement](../README.md#privacy) says Milton has no internet permission. It must change in the same release as cloud upload.

## What has been checked

| Claim | Basis |
| --- | --- |
| Token without a server, one-hour lifetime, Android client needs package name and signing certificate SHA-1 | Google's [Android authorization guide](https://developer.android.com/identity/authorization), read 30 December 2026. It also describes a Web client ID for apps with a backend; whether Milton needs one is untested. |
| `drive.file` is classed as non-sensitive | [Drive scope guide](https://developers.google.com/workspace/drive/api/guides/api-specific-auth). Cited, but the page could not be opened from the build session. |
| Testing limits and production status | [Manage app audience](https://support.google.com/cloud/answer/15549945). The page could not be opened; a web search summary agreed on 100 users and 7 days. |
| Desktop sign-in through a loopback address | General knowledge and other projects' pull requests. Check Google's installed-app documentation, including how it wants a client secret handled in a public repository. |
| Cross-client visibility | **Unresolved.** See above. |
