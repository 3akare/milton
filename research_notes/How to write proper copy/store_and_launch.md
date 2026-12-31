# App store listing and launch page copy for an Android app

**Read this first: how good each quotation is.** All retrieval was on 2026-12-30 (UTC). This session's network settings refused `support.google.com` and `play.google.com` from both the shell and the page fetcher, so no live Play listing and no Google policy page was opened. Other product sites were not attempted directly, because the tool said to stop trying hosts. Two evidence grades are used below.

- **[FILE]** Exact text read from the project's own public repository (git, HEAD commit). Safe to quote verbatim. A repository file may be ahead of, or differ from, what the store shows that day.
- **[SEARCH]** Wording returned by a web search tool that quoted or summarised the page. The page itself was not opened. Text in quotation marks is what the tool presented as page text. It may come from an older or regional cached copy. Treat as a strong lead and **check before publishing as "verbatim"**.

None of the Google pages showed a page date in what was retrieved.

## 1. What are Google Play's current rules for listing copy?

### Takeaway
The hard limits are 30 / 80 / 4,000 / 500 characters (title / short description / full description / release notes). The title, icon and developer name carry the strictest bans: rankings, price or promotion, Play programme badges, emoji, and all caps that are not part of the brand. A plain factual listing meets nearly all of this without effort.

### Cited Findings

**Limits**

| Field | Limit | Source |
| --- | --- | --- |
| App name | 30 characters, one localized name per language | [Create and set up your app](https://support.google.com/googleplay/android-developer/answer/9859152?hl=en) [SEARCH]; also in [Metadata policy](https://support.google.com/googleplay/android-developer/answer/9898842?hl=en) [SEARCH] |
| Short description | 80 characters. First text users see on the detail page; users can expand it to the full description | [same](https://support.google.com/googleplay/android-developer/answer/9859152?hl=en) [SEARCH] |
| Full description | 4,000 characters | [same](https://support.google.com/googleplay/android-developer/answer/9859152?hl=en) [SEARCH] |
| Release notes | 500 Unicode characters per language | [Prepare and roll out a release](https://support.google.com/googleplay/android-developer/answer/9859348?hl=en) [SEARCH] |
| Phone screenshots | 2 to 8, JPEG or PNG, each side 320 to 3,840 px, up to 8 MB each | [Add preview assets](https://support.google.com/googleplay/android-developer/answer/9866151?hl=en) [SEARCH] |
| Feature graphic | 1024 × 500 px, JPEG or 24-bit PNG without alpha | [same](https://support.google.com/googleplay/android-developer/answer/9866151?hl=en) [SEARCH] |

**Banned or restricted wording** (all [SEARCH])

- Title, icon and developer name may not signal store performance or ranking: "'App of the year,' '#1,' 'Best of Play 20XX,' 'Popular,' award icons, etc." — [Metadata policy](https://support.google.com/googleplay/android-developer/answer/9898842?hl=en)
- Nor price or promotion: "'10% off,' '$50 cash back,' 'free for limited time only,' etc." — [Metadata policy](https://support.google.com/googleplay/android-developer/answer/9898842?hl=en)
- Nor a tie to Google Play programmes ("Editor's choice" style badges) — [Metadata policy](https://support.google.com/googleplay/android-developer/answer/9898842?hl=en)
- Google's guidance says words such as "Free" and "No Ads" promote deals and do not belong in app titles or developer names. The search tool attributed this to Google's pages without naming the page — likely [Best practices for your store listing](https://support.google.com/googleplay/android-developer/answer/13393723?hl=en). **Check which page.**
- No emoji, emoticons or repeated special characters in title, icon or developer name. No ALL CAPS unless it is the brand — [Metadata policy](https://support.google.com/googleplay/android-developer/answer/9898842?hl=en)
- "Unattributed or anonymous user testimonials" are not allowed in the description. The description must be a clear, well-written account of the app — [Metadata policy](https://support.google.com/googleplay/android-developer/answer/9898842?hl=en)
- Keyword lists: Google's example of a bad description is a run of near-synonyms ("car racing, car driving, race cars…"). Unnecessary keywords will not improve ranking and give a bad experience — [Best practices for your store listing](https://support.google.com/googleplay/android-developer/answer/13393723?hl=en). Repetitive or irrelevant keywords in the name or descriptions can lead to suspension — [Get discovered on Google Play search](https://support.google.com/googleplay/android-developer/answer/4448378) (page attribution inferred from the result list; the tool said "a separate page").
- Rules apply to every translation of the listing — [Best practices](https://support.google.com/googleplay/android-developer/answer/13393723?hl=en)
- Do not imply affiliation with another brand in title, icon or developer name — [Impersonation policy](https://support.google.com/googleplay/android-developer/answer/9888374?hl=en)
- Google announced the 30-character title and the bans on ranking, promotion and emoji in April 2021, and set out questions for preview assets, including whether they avoid buzzwords like "free" or "best" — [Android Developers Blog, April 2021](https://android-developers.googleblog.com/2021/04/updated-guidance-to-improve-your-app.html)

**Positive guidance** (all [SEARCH])

- Short description: sum up the biggest benefits in 80 characters. Avoid slang and jargon. Avoid repeating the same message across short description, screenshots, feature graphic and video. Use full stops only when there is more than one sentence — [Best practices](https://support.google.com/googleplay/android-developer/answer/13393723?hl=en)
- Full description: do not repeat the short description. Keep it brief, since users may read only the first few sentences — [Best practices](https://support.google.com/googleplay/android-developer/answer/13393723?hl=en)
- Do not advertise unreleased features — [Best practices](https://support.google.com/googleplay/android-developer/answer/13393723?hl=en)
- Screenshots: show the real in-app experience. "Use taglines in your screenshots if absolutely necessary to convey the key characteristics of the app or game or to tell a story. But keep text to a minimum." If they carry text, make a set per language — [Add preview assets](https://support.google.com/googleplay/android-developer/answer/9866151?hl=en)
- Taglines should fill no more than 20% of the image. This figure was seen only in the [French](https://support.google.com/googleplay/android-developer/answer/9866151?hl=fr-CG) and [Spanish](https://support.google.com/googleplay/android-developer/answer/9866151?hl=es-419) versions ("Les slogans ne doivent pas occuper plus de 20 % de l'image."). English wording unconfirmed.
- Overlaid text in video should avoid calls to action such as "Télécharger", "Installer", "Jouer", "Essayer" — [French page](https://support.google.com/googleplay/android-developer/answer/9866151?hl=fr-CG). Whether the same ban covers screenshots is unconfirmed.
- Provide alt text with each screenshot — [Best practices](https://support.google.com/googleplay/android-developer/answer/13393723?hl=en)

**Experiments** (all [SEARCH], from [Run A/B tests on your store listing](https://support.google.com/googleplay/android-developer/answer/12053285?hl=en) unless noted)

- One default-graphics experiment **or** up to five localized experiments at once. Default tests cover icon, feature graphic and screenshots. Descriptions can be tested only in localized experiments.
- The tool quoted "you can choose up to 2 variants" plus the current listing. Older and third-party guides often say three. **Check the console.**
- Test one asset at a time. Run for at least a week to cover weekday and weekend traffic. Tests stop after six months. A gap smaller than the chosen minimum detectable effect is reported as a draw.
- Target metric is unique install, open or pre-registration clicks. The console also shows 1-day retention — [Android Developers](https://developer.android.com/distribute/best-practices/grow/store-listing-experiments.html)

**Custom store listings** (all [SEARCH])

- Up to 50. Target by country, user or buyer state, search keyword, or a unique URL. Name, icon, descriptions and graphics can change. Contact details, privacy policy and category are shared — [Create custom store listings](https://support.google.com/googleplay/android-developer/answer/9867158?hl=en)

**Before production** [SEARCH]

- Personal developer accounts created after 13 November 2023 need a closed test with at least 12 testers opted in for 14 continuous days before applying for production — [App testing requirements](https://support.google.com/googleplay/android-developer/answer/14151465?hl=en)

### Inferences
- "No ads" and "no account" look acceptable in a short description, because the "Free"/"No Ads" advice is about titles and developer names. Voice does exactly this (section 4). Not confirmed against the policy page.
- With low traffic, a new niche app will rarely reach a clear experiment result. Ask five readers "what does this app do, and what does it not do?" first.
- A URL-targeted custom listing could serve one audience (for example, people arriving from a "listen to books offline" page) without rewriting the main listing.

### Gaps
- Exact current English policy text, page dates, alt text length and the "recommended" screenshot criteria. Needs `support.google.com`.

## 2. How do F-Droid and similar stores treat descriptions?

### Takeaway
The same fastlane text files can feed both stores, and F-Droid's limits match Play's except for a 50-character name. F-Droid cuts long text without rejecting it. It accepts only free software and publicly labels "anti-features", so a listing there is judged on what the code does.

### Cited Findings
- Limits in F-Droid's own server code: name 50, summary 80, description 4,000, what's new 500 — [fdroidserver `common.py`](https://gitlab.com/fdroid/fdroidserver), read from the [GitHub copy](https://github.com/f-droid/fdroidserver) at commit 08c94c9, 2026-12-16 [FILE]
- Text over the limit is truncated (`text[:limit]` in `update.py`) — [same](https://github.com/f-droid/fdroidserver) [FILE]
- The lint tool warns when the summary is just the app's name, when the description is just the summary, or when a description line is duplicated (`lint.py`) — [same](https://github.com/f-droid/fdroidserver) [FILE]
- Files live in `fastlane/metadata/android/en-US/`: `title.txt`, `short_description.txt`, `full_description.txt`, and `changelogs/<versionCode>.txt`. Basic HTML is allowed in the description — [F-Droid docs](https://f-droid.org/docs/All_About_Descriptions_Graphics_and_Screenshots/), [IzzyOnDroid](https://izzyondroid.org/docs/general/Fastlane/) [SEARCH]
- Text is taken from the same tag or commit the app is built from, so the changelog must exist **before** tagging — [IzzyOnDroid](https://izzyondroid.org/docs/general/Fastlane/) [SEARCH]
- "All applications in the repository must be Free, Libre and Open Source Software (FLOSS)." Proprietary tracking, analytics and ad libraries are "strictly forbidden", and the build toolchain must be FLOSS — [Inclusion Policy](https://f-droid.org/docs/Inclusion_Policy/) [SEARCH]
- Anti-feature labels include Tracking (reports activity without permission or by default), Non-Free Assets (for example, NC or ND artwork), Non-Free Dependencies, Non-Free Network Services and Tethered Network Services — [Anti-Features](https://f-droid.org/en/docs/Anti-Features/) [SEARCH]
- Readest keeps separate Play and F-Droid titles in one repository. Play: "Readest: EPUB & PDF Reader". F-Droid: "Readest". The Play folder links to the shared short and full descriptions — [readest/readest](https://github.com/readest/readest) `fastlane/metadata-play` and `fastlane/metadata`, commit 9747f1d, 2026-12-30 [FILE]

### Inferences
- Follow Readest's pattern: brand plus format words on Play, where search matters, and the bare name on F-Droid.
- Before planning an F-Droid listing, settle the app's own licence and the licences of bundled fonts, voices, artwork and sample books. The app's source notes already flag a GPL review for its speech stack.

### Gaps
- Whether F-Droid would accept bundled speech model weights as free assets. Not researched.

## 3. What makes "private", "no tracking" and "offline" true and checkable?

### Takeaway
Regulators treat a privacy promise like any other factual claim: it must be true as an ordinary reader would understand it, and you must hold evidence before you publish. "Private" alone is vague. "The app has no Internet permission" can be checked by anyone with the APK.

### Cited Findings

**Google Play Data safety** (all [SEARCH])

- "'Collect' means transmitting data from your app off a user's device." This includes libraries and SDKs — [Data safety help](https://support.google.com/googleplay/android-developer/answer/10787469?hl=en)
- Data "only processed locally on the user's device and not sent off-device does not need to be disclosed" — [same](https://support.google.com/googleplay/android-developer/answer/10787469?hl=en)
- Passing data to another app on the same phone can count as **sharing**: "you must disclose data sharing … even if your app does not transmit the data off the user's device." — [same](https://support.google.com/googleplay/android-developer/answer/10787469?hl=en). Exemptions for transfers the user starts were not confirmed in this research.
- Every published app must complete the form, including on closed, open and production tracks. An app that collects nothing still needs the form **and a privacy policy link** — [same](https://support.google.com/googleplay/android-developer/answer/10787469?hl=en)
- It is a self-declaration. "Only you possess all the information required to complete the Data safety form." Google may take enforcement action over a mismatch — [same](https://support.google.com/googleplay/android-developer/answer/10787469?hl=en)
- The store's app permissions list is separate from the Data safety section, which rests on what developers declare — [Google Play Help](https://support.google.com/googleplay/answer/11416267?hl=en&co=GENIE.Platform%3DAndroid)

**Android's Internet permission** [SEARCH]

- `INTERNET` "allows applications to open network sockets" and is a normal permission, granted at install with no prompt — [Manifest.permission](https://developer.android.com/reference/android/Manifest.permission), [Connect to the network](https://developer.android.com/develop/connectivity/network-ops/connecting)
- So most users never see the difference unless told where to look.

**United States: FTC** (all [SEARCH])

- Objective claims, express or implied, need a reasonable basis **before** they are made — [Policy Statement Regarding Advertising Substantiation](https://www.ftc.gov/sites/default/files/attachments/training-materials/policy_substantiation.pdf)
- Privacy promises are expected to be truthful and backed by appropriate substantiation, "like any other objective representation" (as rendered by the tool) — [FTC report to the Senate](https://search.ftc.gov/system/files/documents/reports/reports-response-senate-appropriations-committee-report-116-111-ftcs-use-its-authorities-resources/p065404reportprivacydatasecurity.pdf) (attribution to this document inferred)
- App developers may not mislead in banner ads, on a mobile site, in the app, "or in app store descriptions" — FTC public statement, one of the [2016 speech](https://www.ftc.gov/system/files/documents/public_statements/944423/160407digitalrevolutionadvertising.pdf) group (exact document unconfirmed)
- The FTC's app guide says to tell the truth about what the app can do, have proof before selling, and keep privacy promises — [2012 press release](https://www.ftc.gov/news-events/news/press-releases/2012/09/ftc-publishes-guide-help-mobile-app-developers-observe-truth-advertising-privacy-principles), [guide PDF](https://www.bulkorder.ftc.gov/system/files/publications/829a_marketing_your_mobile_app.pdf)
- Do not make a claim so broad that you cannot support it. Narrow it to what you can — FTC guidance [SEARCH, page unconfirmed]
- **Brightest Flashlight (2013).** The privacy policy failed to say the app sent precise location and a device identifier to third parties, including ad networks. The order bars misrepresentation and required deletion of the data — [FTC](https://www.ftc.gov/news-events/news/press-releases/2013/12/android-flashlight-app-developer-settles-ftc-charges-it-deceived-consumers)
- **Zoom (2020).** The FTC alleged Zoom touted "end-to-end, 256-bit encryption" when it gave a lower level of security and held the keys. These were allegations settled by consent order — [FTC](https://www.ftc.gov/news-events/news/press-releases/2020/11/ftc-requires-zoom-enhance-its-security-practices-part-settlement)

**European Union and United Kingdom** (all [SEARCH])

- EU: a statement can mislead even when factually correct, if its overall presentation deceives (Article 6). Authorities can require evidence for factual claims and treat a claim as inaccurate if it is missing (Article 12) — [Directive 2005/29/EC, consolidated 2026-09-27](https://eur-lex.europa.eu/legal-content/EN/TXT/HTML/?uri=CELEX%3A02005L0029-20260927)
- UK: the Digital Markets, Competition and Consumers Act 2024 has banned misleading actions since 6 April 2025, with CMA fines up to 10% of global turnover — [CMA200 guidance](https://assets.publishing.service.gov.uk/media/6808ca0d8c1316be7978e74b/CMA_200_Direct_consumer_enforcement_guidance.pdf) and secondary legal summaries
- UK ad code: marketers must hold documentary evidence before publishing objective claims (CAP rule 3.7). The test is how consumers will read the claim, whatever the marketer meant. Calling it an opinion does not help — [ASA on substantiation](https://www.asa.org.uk/advice-online/substantiation.html). Testimonials do not replace evidence.
- The ASA has separate advice on ["No. 1"](https://www.asa.org.uk/advice-online/types-of-claims-no-1.html) and ["Best"](https://www.asa.org.uk/advice-online/types-of-claims-best.html) claims.

### Inferences

This claim table is for the planned app. Project facts come from its repository on 2026-12-30: `motion/src/androidMain/AndroidManifest.xml`, `motion/README.md`, `HANDOFF.md`, `motion/checks/verify_package.py`. No legal advice was taken.

| Claim | Verdict | Why, and how to check |
| --- | --- | --- |
| "No Internet permission" | Strongest claim | The source manifest requests no permissions, and `verify_package.py` fails a build that contains `INTERNET`. Check the **merged** APK for every release, because a library can add a permission. |
| "No account" | True | There is nothing to sign in to. |
| "No ads, no analytics" | True if the dependency list stays clean | Back it with a dependency list. |
| "Your books and notes are stored on your phone" | True | Imported books are private copies. |
| "Works offline" | True for reading and the bundled voices | Prove it in airplane mode. Do not extend it to the dictionary or a cloud file provider. |
| "Nothing ever leaves your phone" | **Too broad** | The Define action hands selected text to another Android app, which may go online. A cloud document provider may also use the network. |
| "Private" / "100% private" / "secure" | Avoid alone | No clear test. Other people using an unlocked phone can open the library. State the fact behind it. |
| "Never lose your place" or "your library is safe" | **Do not use** | There is no backup, export or sync. `allowBackup` is false. Uninstalling can lose everything. |

- Suggested sentence: "Milton has no Internet permission, so it cannot upload your books. If you look up a word, the dictionary app you choose may use its own connection."
- Put the no-backup limit in the listing and on the landing page as well as the privacy page. Someone deciding whether to move a library would count that omission as material: "There is no backup yet. If you uninstall Milton, you lose your notes and highlights. Keep your original files."
- Publish a short privacy page anyway. Play requires a link even for an app that collects nothing.

### Gaps
- Exact FTC sentences and two of the FTC page attributions. `ftc.gov` was not opened.
- Whether handing selected text to another app counts as "sharing" when the user starts it.
- Whether a Play listing shows "no permissions required", and where.
- Whether `allowBackup="false"` blocks phone-to-phone transfer on newer Android versions.

## 4. How do real reading apps describe themselves?

### Takeaway
Most listings open with a format list or a boast. The freshest rewrites (Readest, on the day of this research, and Voice) open with whose books these are and what the reader gets, and leave formats for later. "Calm", "your own files" and "no account" are proven, clear words. Almost nobody says what the app cannot do.

### Cited Findings

**A. Exact text from the projects' own files [FILE], retrieved 2026-12-30**

1. **Readest** — [readest/readest](https://github.com/readest/readest), `fastlane/metadata*/android/en-US/`, commit 9747f1d
   - Title (Play): "Readest: EPUB & PDF Reader" (26)
   - Short: "Your books on every device. Read EPUB & PDF, listen, translate and take notes." (78)
   - Opening: "A home for the books you own, on every device you use. Readest isn't tied to a store: open your own files, read on your phone, carry on from the same page on a bigger screen, and find your highlights and notes already there."
   - Second paragraph: "EPUB opens as it is, with nothing to convert first. So do MOBI, AZW3, PDF, FB2, CBZ comics, TXT, Markdown, HTML and Word files."
   - It has a limits section headed "Good to know": "Readest is a reader, not a bookstore. Books bought elsewhere open only if they have no copy protection (DRM)" and "Readest is free and open source. Some features need a Readest account or a paid plan".
2. **Readest, the version it replaced** (same repository, parent of commit 636749c)
   - Short: "Read EPUB, PDF & more. Sync, annotate, translate and listen on every device." (76)
   - Opening: "Readest is a modern, open-source ebook reader for people who read a lot, and want their books, notes and progress to follow them everywhere."
   - The commit explains the change: the old text "opened with file formats, left sync for the end". The new text opens "with what readers switch for: their own books on every device, at the page where they stopped." It also says no native speaker had read the translations. — [commit 636749c, 2026-12-30](https://github.com/readest/readest/commit/636749ca073f764ee2f6a291cb51b811687b8db6)
3. **Voice Audiobook Player** (closest in tone to the planned app) — [VoiceAudiobook/Voice](https://github.com/VoiceAudiobook/Voice), commit a6b15e9
   - Title: "Voice Audiobook Player" (22)
   - Short: "A calm audiobook player for your own files. No account, no ads." (63)
   - Opening: "Voice is a calm audiobook player for people who love stories and bring their own books."
   - Next: "Pick the folder with your audiobooks. Voice shows you the books it finds, adds them to your library, and remembers your place in every one. Then it gets out of the way, so you can just listen."
   - Close, under "Just you and your stories": "No account / No ads / Nothing behind a paywall / Your books stay on your device or your own server". Then: "If you enjoy Voice, you can support it from the settings. It's a thank-you and unlocks nothing."
4. **KOReader** — [koreader/koreader](https://github.com/koreader/koreader), `metadata/en-US/`, commit 96f4d39
   - Title: "KOReader". Short: "Ebook reader" (12)
   - Opening: "KOReader is an ebook reader optimized for e-ink screens. It can open many formats and provides advanced text adjustments." Then: "See below for a selection of its many features:"
5. **Librera (F-Droid)** — [foobnix/LibreraReader](https://github.com/foobnix/LibreraReader), commit 38ac016
   - Title: "Librera Reader". Short: "All-format Book Reader" (22)
   - Opening: "Librera Reader is a highly customizable and feature-rich application for reading e-books in PDF, EPUB, MOBI, DjVu, FB2, TXT, RTF, AZW, AZW3, HTML, CBZ, CBR, DOC, DOCX, formats."
   - Next: "With its intuitive, yet powerful, interface, Librera makes ebook reading a veritable pleasure." The list ends "And a whole bunch of other features for you to check out."
6. **Book's Story** — [Acclorite/book-story](https://github.com/Acclorite/book-story), commit 6ffefb9, 2026-11-06
   - Short: "Dive into the world of adventure as you discover your favorite book's story!" (76)
   - Opening: "Book's Story — Material You eBook reader built with Jetpack Compose. Free & Open source & Ad-free, with extensive customization options and support for multiple file formats." First feature listed: "Storage Access Framework".
7. **wallabag** (read later) — [wallabag/android-app](https://github.com/wallabag/android-app), commit 76c8e84
   - Short: "Save and classify articles, read them later, freely"
   - Opening: "A self hosted read-it-later app which is made for you to comfortably read and archive your articles."
8. **Organic Maps** (not a reader; an "offline, private" comparison) — [organicmaps/organicmaps](https://github.com/organicmaps/organicmaps), F-Droid flavour, commit 31a9159
   - Title: "Organic Maps・Offline Map & GPS" (30). Short: "Get reliable offline maps with GPS navigation for hiking, cycling, and travel." (78)
   - Privacy line: "We don't collect any data or identifiers. This means there's no risk of data leaks and no distractions like ads or noisy notifications — just a clean, private map experience."
9. **SimpleX Chat** (not a reader; an extreme privacy pitch) — [simplex-chat](https://github.com/simplex-chat/simplex-chat), commit e0fbc20
   - Short, exactly 80: "SimpleX Chat - e2e encrypted messenger without any user IDs - private by design!" The body cites a third-party audit straight after the headline: "Security assessment was done by Trail of Bits in November 2022."

**B. Store text seen only through search [SEARCH], retrieved 2026-12-30. Verify before quoting.**

| App | Title | Opening or short line as returned | URL |
| --- | --- | --- | --- |
| Moon+ Reader | Moon+ Reader | "EBook reader with rich features" (headline; older copies open with an innovative book reader with powerful controls and full functions). Lists 20+ formats. Claims "24 customizable operations" for "15 events" | [Play](https://play.google.com/store/apps/details?id=com.flyersoft.moonreader&hl=en_US) |
| Moon+ Reader Pro | Moon+ Reader Pro | Reported to call itself the #1 paid ebook reader on Google Play | [Play](https://play.google.com/store/apps/details?id=com.flyersoft.moonreaderp&hl=en_US) |
| ReadEra | ReadEra | Reported: reads books "for free, offline in PDF, EPUB, Microsoft Word (DOC, DOCX, RTF), Kindle (MOBI, AZW3), DJVU, FB2, TXT, ODT and CHM formats"; no ads, no registration | [Play](https://play.google.com/store/apps/details?id=org.readera&hl=en) |
| Lithium | Lithium: EPUB Reader | Short feature list; "100% ad-free*". The words "simple" and "clean" came from reviewers | [Play](https://play.google.com/store/apps/details?id=com.faultexception.reader) |
| Amazon Kindle | Amazon Kindle: Reading App | Two versions seen. "Kindle is the reading app for ebooks, comics, manga, magazines, and audiobooks, all in one library." Other copies: "GO BEYOND PAPER Turn your phone or tablet into a book with the Kindle app—so you can read anytime, anywhere." | [Play](https://play.google.com/store/apps/details?id=com.amazon.kindle&hl=en_US) |
| Google Play Books | Google Play Books & Audiobooks (App Store) | "Explore millions of ebooks, audiobooks, comics, and manga — all in one app." The Play version reportedly opens "Dive into a world of stories" | [App Store](https://apps.apple.com/us/app/google-play-books-audiobooks/id400989007) |
| Apple Books | Apple Books | Listing reportedly calls it the best place to discover, read and listen to books and audiobooks. Site: "the single destination" to find, buy and dive into books | [App Store](https://apps.apple.com/us/app/apple-books/id364709193), [site](https://www.apple.com/apple-books/) |
| Speechify | Speechify | "Speechify lets you listen to docs, articles, PDFs, emails, websites - anything you read – and talk to your own Voice AI Assistant" | [Play](https://play.google.com/store/apps/details?id=com.cliffweitzman.speechify2&hl=en_IN) |
| ElevenReader | ElevenReader: Read Books Aloud (other copies differ) | One version: "the most natural text to speech (TTS) reader app powered by advanced AI audio" | [Play](https://play.google.com/store/apps/details?id=io.elevenlabs.readerapp&hl=en_US) |
| Readwise Reader | Readwise Reader | Reported: the first read-it-later app built specifically for power readers. iOS subtitle: "All your reading in one place" | [App Store](https://apps.apple.com/us/app/readwise-reader/id1567599761) |
| Matter | Matter: Reading App | "Finally, a better reading app." Subtitle: "Save Articles, Text to Speech" | [App Store](https://apps.apple.com/us/app/matter-reading-app/id1501592184) |

### Inferences

**Four opening patterns**
1. *Format inventory* (Librera, ReadEra, Moon+). Useful for search. Tells the reader nothing about how it feels to use.
2. *Superlative or category claim* (Moon+ Pro, ElevenReader, Apple Books, Readwise Reader). Unproven, and risky on Play.
3. *Mood line* (Book's Story, Play Books). Could belong to any book app.
4. *Whose books, what happens* (Readest's new text, Voice). Names the reader, the situation and the result. This is the model to follow.

**Clichés to avoid:** "feature-rich", "highly customizable", "intuitive, yet powerful", "all in one", "anytime, anywhere", "dive into", "modern", "sleek", "ultimate", "and many more". Also avoid build details that mean nothing to a reader: "Jetpack Compose", "Storage Access Framework", "Material You".

**Gaps the planned app can fill honestly**
- No listing seen here says "no Internet permission". Most say "offline", "ad-free" or "no registration", which are weaker and harder to check. (The sample is small and the Play text was partial, so do not claim to be the only one.)
- Very few state limits. Readest's "Good to know" block is the best example.
- Reading and offline listening on the same phone, with no account, is a clear pair of benefits. AI listening apps lead with voices and assistants.

**Candidate lines for the planned app** (drafts, counted; adjust to the shipped build)
- Title: "Milton: EPUB & PDF Reader" (25)
- Short A: "A quiet reader for your own books. No account, no Internet permission." (70)
- Short B: "Read and listen to your own EPUBs and PDFs. Works offline. No account." (70)
- Opening: "Milton is a quiet reader for the books already on your phone. Open an EPUB, PDF, comic or text file, and Milton keeps your place, your highlights and your notes. When your eyes are tired, it can read to you in English, without a connection."
- "Good to know" block: no backup yet; two English voices; listening stops when you leave the app; scanned PDFs cannot be read aloud; no DRM-protected books (the project guide says "No DRM support"); some EPUB styling is simplified.

**Suggested order for the full description:** what it is and for whom → what using it is like → reading → listening → your library → privacy facts → Good to know → contact and privacy policy. Put formats in the second paragraph. Several of these listings run 1,000 to 3,000 characters; there is no need to fill 4,000.

### Gaps
- Live verbatim short and full descriptions for Moon+, ReadEra, Lithium, Kindle, Play Books, Apple Books, Speechify, ElevenReader, Matter and Readwise Reader. To finish this, allow `play.google.com` and `apps.apple.com` in the session's network settings.
- No conversion data for any of these listings. Which wording sells better is unknown.

## 5. How should a landing page for small software be built?

### Takeaway
The admired examples open with a few plain words about the result, then one sentence naming the product and its platforms. They show the real product, let other people do the praising, and explain privacy as a fact about where data lives.

### Cited Findings (all [SEARCH] unless marked; retrieved 2026-12-30)

- **iA Writer** — [ia.net/writer](https://ia.net/writer). Page title: "iA Writer: The Focused Markdown Editor and Writing App". Tagline: "Plain text. Total focus. No distractions." Section headings: "Minimal Design Maximum Focus", "See how your sentences work", "Ready when you are", "One thing at a time", "It works and it wins". The last is a block of press quotes.
- **Things** — [culturedcode.com/things](https://culturedcode.com/things/). "Things is the award-winning personal task manager that helps you plan your day, manage your projects, and make real progress toward your goals." Proof: "Honored twice with the prestigious Apple Design Award." Press quotes sit under "Read All About It". An older version closed with "Get Things, Get Done".
- **Bear** — [bear.app](https://bear.app/). Page title "Bear - Markdown Notes". Hero: "Write naturally." Privacy: "Your notes are between you and iCloud— we can't see anything". Blog: "We have no servers holding your notes, and we never see what you write" — [Bear blog, November 2026](https://blog.bear.app/2026/11/bear-turns-10-and-it-still-feels-like-day-one/) (post attribution inferred). It also states limits: "A few features, like export and encrypted notes, aren't available on the web yet" — [Hello, Bear Web!](https://blog.bear.app/2026/11/hello-bear-web/)
- **Obsidian** — [obsidian.md](https://obsidian.md/). Hero: "Sharpen your thinking". Privacy: "Your thoughts are yours. Obsidian stores notes privately on your device, so you can access them quickly, even offline." It adds that no one else can read them, "not even us".
- **Obsidian help** [FILE] explains the same promise in plain mechanics: "Obsidian stores your notes as Markdown-formatted plain text files in a *vault*. A vault is a folder on your local file system" and "you can use other text editors and file managers to edit and manage notes." — [obsidian-help, `How Obsidian stores data.md`](https://github.com/obsidianmd/obsidian-help), commit 4708060, 2026-12-27

### Inferences

**A structure that fits a quiet reading app**

| Block | Job | Draft or rule |
| --- | --- | --- |
| Hero line | The result, in about six words | "A quiet place for your books." |
| Hero sentence | What it is, for whom, on what | "Milton is an Android reader for the EPUBs, PDFs and comics you already have." |
| Main button | Say what happens next | While unreleased: "Download the test build (Android 9 or newer)". Do not write "Get it on Google Play" before it is there. |
| Small print by the button | Remove the first doubt | File size, version, date, and "Test build: keep your original files." |
| Picture | Real reading page, real text | Screenshot, with alt text. No mock-up of an unbuilt screen. |
| Three benefits | One heading, one or two sentences each | Reading. Listening offline. Your books stay on your phone. |
| Proof | Something a doubter can check | The permission list, airplane-mode steps, source link, checksum. No user quotes until there are real, named ones. |
| Limits | Build trust, prevent bad installs | "What Milton does not do yet". |
| FAQ | Real objections only | See below. |
| Last button | Repeat the main button | Same words as the hero. |

**FAQ questions worth answering:** Can Milton see what I read? What if I uninstall it? Which files open? Can it read scanned PDFs aloud? Can it open books I bought on Kindle? Does listening need a connection? Will updates keep my notes? How do I report a problem?

- With no awards or press, use **checkable facts as proof**. "Install it, turn on airplane mode and press play" beats an adjective.
- Every admired hero above is about the person's activity (write, think, focus). None opens with a feature count.
- Copy the plainness, and leave out what does not apply: "award-winning", platform lists, press walls.
- Bear's and Obsidian's best lines say **where the data is** and **who cannot see it**. The equivalent here: "Your books and notes are kept on your phone. Milton has no Internet permission, so we never receive them."

### Gaps
- None of the four sites was opened. Section order, current buttons and FAQ text are not confirmed.
- No reliable evidence was found on which landing page structure converts best for small apps. The table is reasoned from examples.

## 6. How should release notes and changelogs be written?

### Takeaway
Keep one complete changelog, then write a short store note from it for each release. Say what the reader can now do or what no longer goes wrong, and put anything they must act on first.

### Cited Findings

- Keep a Changelog 2.0.0 [FILE] — [site](https://keepachangelog.com/en/2.0.0/), read from [olivierlacan/keep-a-changelog](https://github.com/olivierlacan/keep-a-changelog) at commit 9f38440, 2026-12-27:
  - "Changelogs are *for humans*, not machines."
  - "Write plainly. Many of your readers are not native speakers, so favor clear, concise wording."
  - Six types, listed by urgency: Security, Removed, Changed, Deprecated, Fixed, Added. "Starting with new features might make it harder to notice security fixes or important removals."
  - "Do not use a list of commits as a changelog."
  - "The changelog is the source; release notes are drawn from it and shaped for the announcement."
  - "machines can draft, but humans curate". It suggests recording the writing brief in `AGENTS.md` or `CLAUDE.md` when coding agents help.
- Limit: 500 characters per language on Play, and 500 on F-Droid, which cuts the rest (sections 1 and 2).
- "Bug fixes and performance improvements": a study by Scout7 of 32,425 release notes reports that 56% of notes in a group of short, reused notes said only a general bug fix. Readers in it wanted more about new features — [Scout7](https://scout7.ai/content/how-to-write-release-notes) [SEARCH]. This is vendor content; the method was not checked.
- The same source's before and after: "Fixed race condition in sync worker." becomes "Your files now save properly when two people edit at once." — [Scout7](https://scout7.ai/content/how-to-write-release-notes) [SEARCH]
- ReleasePad calls the stock phrase "a placeholder, not a release note", and notes that Apple's guideline 2.3.12 allows generic wording for simple fixes — [ReleasePad](https://www.releasepad.io/blog/changelog-copywriting-15-before-after-examples-that-will-change-how-you-write-release-notes/) [SEARCH]

**Real examples [FILE], retrieved 2026-12-30**

- *Good: reader's action first.* Readest 0.12.36: "Text-to-Speech: You can now hear a book's characters in their own voices, and download natural voices that work without an internet connection" — [release-notes.json](https://github.com/readest/readest/blob/main/apps/readest-app/release-notes.json) (the entry is dated 2026-12-31, one day after retrieval)
- *Good: names the situation.* Organic Maps (iOS notes): "If a download can't restart, the app explains why and offers to enable mobile data when needed" and "Fixed a crash when switching to CarPlay with the map fully zoomed in" — [organicmaps](https://github.com/organicmaps/organicmaps), `iphone/metadata/en-US/release_notes.txt`
- *Weak: written for developers.* Librera 10.0.22: "JS build - without MuPDF (HTML + PDFium)" and "UI fixes" — [LibreraReader](https://github.com/foobnix/LibreraReader), `changelogs/7535.txt`
- *Weak: says nothing.* Book's Story: "Code refactor" and "Various bug fixes and small improvements" — [book-story](https://github.com/Acclorite/book-story), `changelogs/14.txt`
- *A data-loss warning that a user needs.* Voice's commit notes say someone updating from a 2022 or older version "now starts with an empty library… Positions, bookmarks and edited names are lost." That was found in the commit message. Whether users were told in the store was not checked — [commit 3c4020d, 2026-11-07](https://github.com/VoiceAudiobook/Voice)

### Inferences

**A pattern for each line:** *what you can now do* or *what used to go wrong, and where*. One change per line. No ticket numbers, class names or library names.

**Order for a 500-character store note:** anything that affects the reader's books or notes → the one change most people will notice → fixes named by symptom → where to report problems.

**Draft for a test build** (style example only; use the real changes)

> Before you update: keep your original book files. Milton has no backup yet.
>
> New: tap any passage while listening to start from there.
> Fixed: sheets now close when you pull them down.
> Fixed: pages no longer jump when you turn back mid-swipe.
>
> Something wrong? Tell us which phone and which kind of file.

- If a release has only internal work, say so in one honest line: "This update prepares the library for backups. Nothing looks different yet."
- State what was tested when it matters to trust: "Tested on two phones, with libraries carried over from 0.4 and 0.5." Only if it is true.

### Gaps
- No strong independent evidence that better release notes change ratings or retention.
- Slack's and Monzo's often-praised notes were mentioned by one 2017 opinion piece only. Their text was not found.
