# UX writing and microcopy: how to write proper copy inside a mobile app

Researched 30 December 2026. Scope: in-product text only.

**How each source was read.** Every citation carries a tag.

- **[live]** Full page read from the live site: developer.android.com, developer.apple.com, kotlinlang.org.
- **[repo]** Full text read in the publisher's own public GitHub repository. The link goes to the public page that repository feeds. Repository dates: W3C WCAG 20 Dec 2026; GOV.UK Design System 23 Dec 2026; W3C i18n 28 Dec 2026; Windows developer docs 14 Dec 2026; IBM Carbon 30 Sep 2026; Shopify Polaris 10 Sep 2026; Windows UX guide 11 Nov 2026; Microsoft Style Guide 13 Nov 2024 (so it may lag the live site); Mailchimp 4 May 2022 (old, treat as background).
- **[extract]** The page could not be opened. m3.material.io, m1/m2.material.io, nngroup.com, atlassian.design, developers.google.com, support.google.com and research-paper hosts are blocked by this session's network policy. The claim comes from a search-engine summary of that page. Treat the wording as paraphrase, not quotation. Verify before quoting.

Lines marked "Suggested" under Inferences are my drafts, not sourced copy.

---

## What do the design systems say for each UI component?

### Takeaway
The systems agree on most of it: name the action on the button, state the specific situation in the title, say what to do next, and cut everything else. For destructive actions the shared order is undo first, then a specific confirmation only when the loss is serious and cannot be reversed.

### Cited Findings

#### Buttons and action labels
- Material 3: the label describes the action that will happen on tap, ideally 1–3 words, in sentence case, on one line and never truncated or wrapped — [Material 3 Buttons](https://m3.material.io/components/buttons/guidelines) [extract]
- Apple: start with a verb. Avoid clever labels: "just saying 'Send' often works better than 'Let's do it!'" — [Apple HIG Writing, updated 16 Dec 2025](https://developer.apple.com/design/human-interface-guidelines/writing) [live]
- Microsoft (Windows apps): "a couple short words" at most; every button represents an action. Good: "Install now", "Share" — [Windows writing style](https://learn.microsoft.com/en-us/windows/apps/design/style/writing-style) [repo]
- GOV.UK: sentence case, describe the action. "You may need to include more or different words to better describe the action", such as "Add another address" — [GOV.UK Button](https://design-system.service.gov.uk/components/button/) [repo]
- Polaris menus: verb + noun, or the verb alone when context is enough. Good: "Rename", "Duplicate". Bad: "editing options", "File name changes" — [Polaris Grammar](https://polaris-react.shopify.com/content/grammar-and-mechanics) [repo]
- Apple: drop articles from menu labels. "View Settings", not "View the Settings" — [Apple HIG Menus](https://developer.apple.com/design/human-interface-guidelines/menus) [live]
- GOV.UK: disabled buttons "can confuse some users, so avoid them if possible" — [GOV.UK Button](https://design-system.service.gov.uk/components/button/) [repo]. Microsoft: if the reason a control is disabled is not obvious, leave it enabled and give a helpful message — [Windows UX guide, Error messages](https://learn.microsoft.com/en-us/windows/win32/uxguide/mess-error) [repo]
- **Delete versus Remove is a real distinction, and two systems agree on it.** Carbon: Delete destroys an object so it no longer exists; Remove takes it out of the current context without destroying it — [Carbon Action labels](https://carbondesignsystem.com/guidelines/content/action-labels/) [repo]. Microsoft: "Don't use *remove* to mean *delete*", and do not use "erase" as a synonym for delete — [Microsoft: remove](https://learn.microsoft.com/en-us/style-guide/a-z-word-list-term-collections/r/remove), [Microsoft: delete](https://learn.microsoft.com/en-us/style-guide/a-z-word-list-term-collections/d/delete) [repo]
- Carbon's other fixed pairs: Cancel stops the action and closes the dialog; Close shuts a page or window; Import brings in data from outside; Export saves it outside; Clear empties fields or selections; Undo reverts the latest change; Restore brings a file back after deletion — [Carbon Action labels](https://carbondesignsystem.com/guidelines/content/action-labels/) [repo]

#### Titles and headings
- Android: use the same term for the setting that opens a screen and for that screen's title — [Android Settings](https://developer.android.com/design/ui/mobile/guides/patterns/settings) [live]
- Polaris headings: one sentence at most, no periods, commas or semicolons. Good: "Custom reports". Bad: "This is your online store dashboard" — [Polaris Grammar](https://polaris-react.shopify.com/content/grammar-and-mechanics) [repo]
- Apple: put the most important information first on each screen. Give each screen a unique title, because it is the first thing a screen reader announces — [Apple HIG Writing](https://developer.apple.com/design/human-interface-guidelines/writing), [Apple HIG VoiceOver](https://developer.apple.com/design/human-interface-guidelines/voiceover) [live]
- Windows: present the core idea before adding to it. Do: "Select filters to add effects to your image." Don't: "If you want to add visual effects or alterations to your image, select filters." — [Windows writing style](https://learn.microsoft.com/en-us/windows/apps/design/style/writing-style) [repo]

#### Dialogs
- Material 3: the headline is a brief, clear statement or question. Avoid apology, alarm and ambiguity; "Are you sure?" alone is its example of ambiguity. Two actions at most. A single action only when it is an acknowledgement. No "Learn more" as a third action — [Material 3 Dialogs](https://m3.material.io/components/dialogs/guidelines) [extract]
- Material 3: use a dialog only for prompts that block normal operation or need a decision. Lower-priority information goes in a snackbar — [Material 3 Dialogs](https://m3.material.io/components/dialogs/guidelines) [extract]
- Apple: the title says what happened, in what context and why. Never "Error" or "Error 329347 occurred". Two lines at most. Add body text only if it adds value. Do not explain what the buttons do — [Apple HIG Alerts](https://developer.apple.com/design/human-interface-guidelines/alerts) [live]
- Windows: title and buttons are "call and response"; the buttons should answer the title — [Windows writing style](https://learn.microsoft.com/en-us/windows/apps/design/style/writing-style) [repo]
- Microsoft: do not repeat the title in different words. If there is nothing to add, leave the body out — [Windows UX guide, Confirmations](https://learn.microsoft.com/en-us/windows/win32/uxguide/mess-confirm) [repo]
- Android's own Compose sample labels its buttons "Confirm" and "Dismiss" — [Android Dialog](https://developer.android.com/develop/ui/compose/components/dialog) [live]. This is placeholder code, not a copy pattern. It breaks the guidance above.

#### Destructive actions and confirmations
- **Undo beats confirmation.** Apple: do not alert for common, undoable actions even when they are destructive; do alert for an uncommon destructive action that cannot be undone — [Apple HIG Alerts](https://developer.apple.com/design/human-interface-guidelines/alerts) [live]. NN/g prefers undo where feasible and says not to confirm routine actions, because repeated prompts stop being read — [NN/g Confirmation dialogs](https://www.nngroup.com/articles/confirmation-dialog/), [NN/g Conscious mistakes](https://www.nngroup.com/articles/user-mistakes/) [extract]
- Carbon scales the response to the loss: delete at once if undo is trivial; confirm, with what will happen, if it cannot be undone or if several things go at once; for very costly deletions also make the user type the resource name — [Carbon Common actions](https://carbondesignsystem.com/patterns/common-actions/) [repo]
- Good confirmations "never state the obvious; they should communicate something users need to be aware of — a good reason not to continue" (dash added; the source text has lost its punctuation) — [Windows UX guide, Confirmations](https://learn.microsoft.com/en-us/windows/win32/uxguide/mess-confirm) [repo]
- Name the objects involved in full. Use "permanently" to signal that an action cannot be undone. Leave out the words "warning" and "caution" — [Windows UX guide, Confirmations](https://learn.microsoft.com/en-us/windows/win32/uxguide/mess-confirm) [repo]
- Label the buttons with outcomes. NN/g's example is "Delete file" / "Keep file" instead of Yes/No — [NN/g Conscious mistakes](https://www.nngroup.com/articles/user-mistakes/) [extract]. Apple: always title the escape button "Cancel"; avoid "OK" unless the alert is purely informational — [Apple HIG Alerts](https://developer.apple.com/design/human-interface-guidelines/alerts) [live]
- Do not rely on red alone. "Make sure the context and button text make clear what will happen" — [GOV.UK Button](https://design-system.service.gov.uk/components/button/) [repo]
- After deletion, confirm it. If deletion fails, say so and put the item back — [Carbon Common actions](https://carbondesignsystem.com/patterns/common-actions/) [repo]

#### Error messages
See the dedicated section below.

#### Empty states
- Apple: say what the person can do next and offer a button or link. Do not put crucial information in an empty state, because it disappears once there is content — [Apple HIG Writing](https://developer.apple.com/design/human-interface-guidelines/writing) [live]
- Carbon anatomy: title, body, optional action. Prefer a positive title: "Start by adding data assets" over "You don't have any data assets". The body explains the next step, and may say why the space is empty — [Carbon Empty states](https://carbondesignsystem.com/patterns/empty-states-pattern/) [repo]
- Carbon separates three kinds that need different copy: nothing yet; result of a user action (no search results, task finished); something went wrong. If no action is needed, supplementary text is unnecessary — [Carbon Empty states](https://carbondesignsystem.com/patterns/empty-states-pattern/) [repo]
- NN/g (19 Sep 2021): a blank container leaves people unsure whether the app is working. Do not show "No records" while content is still loading, because it erodes trust. Its good example is DataDog's "Star your favorites to list them here" — [NN/g Empty states](https://www.nngroup.com/articles/empty-state-interface-design/) [extract]
- Atlassian: one or two sentences, with an imperative call to action such as "Try", "Remove" or "Create" — [Atlassian Empty state](https://atlassian.design/foundations/content/designing-messages/empty-state) [extract]

#### Snackbars and toasts
- Android's three uses: confirm an action (with Undo), report network status, confirm a save. It "disappears after a few seconds" — [Android Snackbar, updated 24 Dec 2026](https://developer.android.com/develop/ui/compose/components/snackbar) [live]
- Material 3: the text relates directly to the process just performed; two lines at most on compact screens; one action at most, "Undo" being the example — [Material 3 Snackbar](https://m3.material.io/components/snackbar/guidelines) [extract]
- Polaris toast. Do: "Connection timed out". Don't: "Sorry, the connection time out. Try again later." — [Polaris Error messages](https://polaris-react.shopify.com/content/error-messages) [repo]
- Never put a critical error or warning in something that dismisses itself — [Atlassian Flag](https://atlassian.design/components/flag/usage) [extract]. Carbon: a toast with an action stays until the user dismisses it — [Carbon Notifications](https://carbondesignsystem.com/patterns/notification-pattern/) [repo]
- Apple: confirm only significant actions. "Because people typically expect their action or task to succeed, they only need to know when it doesn't" — [Apple HIG Feedback](https://developer.apple.com/design/human-interface-guidelines/feedback) [live]

#### Permission and folder-access requests
- Android: ask in context, when the user starts the feature. The system dialog says *what* you want, not *why*, so explain why first when it is not clear — [Android Request permissions, updated 24 Dec 2026](https://developer.android.com/training/permissions/requesting) [live]
- The rationale should say what data is accessed, what the user gets, and which features are off if they decline — [Android Request permissions](https://developer.android.com/training/permissions/requesting) [live]
- Apple's wording test. Good: "The app records during the night to detect snoring sounds." Bad (vague): "Microphone access is needed for a better experience." Bad (no reason): "Turn on microphone access." One complete, active, specific sentence with a period — [Apple HIG Privacy](https://developer.apple.com/design/human-interface-guidelines/privacy) [live]
- Do not title your own pre-prompt button "Allow". Use "Continue" or "Next" — [Apple HIG Privacy](https://developer.apple.com/design/human-interface-guidelines/privacy) [live]
- **Evidence:** in a survey of 772 smartphone users, requests with an explanation were significantly more likely to be approved; approval rose by 12% — [Tan et al., CHI 2014](https://blues.cs.berkeley.edu/wp-content/uploads/2014/07/p91-tan.pdf) [extract; whether this is relative or percentage points was not confirmed]
- Folder access: the system picker on Android 11+ cannot grant the root of internal storage, the root of a reliable SD card, or the Download directory. A saved grant is lost if the *document* is moved or deleted, and the app must then ask again — [Android Documents and files](https://developer.android.com/training/data-storage/shared/documents-files) [live]

#### Onboarding
- Apple: ideally no onboarding. If needed, make it "fast, fun, and optional". Prefer contextual tips near the feature. Teach your app, not the device. Postpone setup and use good defaults — [Apple HIG Onboarding](https://developer.apple.com/design/human-interface-guidelines/onboarding) [live]
- Name the steps consistently: "Get Started" opens a flow, then "Continue" or "Next" but not both, then "Done" — [Apple HIG Writing](https://developer.apple.com/design/human-interface-guidelines/writing) [live]

#### Settings
All from [Android Settings, updated 10 Dec 2025](https://developer.android.com/design/ui/mobile/guides/patterns/settings) [live] unless noted. This is the most detailed first-party Android writing guidance found.
- Put the most important words first. Labels may wrap.
- Use neutral terms ("Block") rather than "Don't" or "Never".
- Use impersonal labels: "Notifications", not "Notify me". If you must refer to the user, use "you", never "I".
- Do not start labels with Set, Change, Edit, Modify, Manage, Use, Select or Choose. Do not repeat the section title.
- Supporting text shows the current state or says what happens when the setting is on. If the label is enough, add nothing. "Show the setting status instead of describing the setting."
- Explain briefly why a dependent setting is unavailable. If it depends on a system setting, say so and link there.
- Call the screen "Settings", not "Options" or "Preferences".
- Apple agrees: describe what the setting does when on and "people can infer the opposite". Link to a setting rather than describing where it is — [Apple HIG Writing](https://developer.apple.com/design/human-interface-guidelines/writing) [live]

#### Progress and loading
- Avoid vague words like "loading" because they "seldom add value". Say what is happening. Do not label a plain spinner. Offer Cancel when stopping is harmless, and say so when stopping loses progress — [Apple HIG Progress indicators](https://developer.apple.com/design/human-interface-guidelines/progress-indicators) [live]
- NN/g: a looped indicator for roughly 2–10 seconds; a percent-done indicator plus a way to interrupt beyond 10 seconds. Pair it with a text explanation such as "Updating address 3 of 50" — [NN/g Progress indicators](https://www.nngroup.com/articles/progress-indicators/), [NN/g Application mistakes](https://www.nngroup.com/articles/top-10-application-design-mistakes/) [extract]

#### Search
- Apple: use placeholder text to say what can be searched — [Apple HIG Search fields](https://developer.apple.com/design/human-interface-guidelines/search-fields) [live]
- Polaris. Do: "Search files". Don't: "Start typing to search for files…" — [Polaris Grammar](https://polaris-react.shopify.com/content/grammar-and-mechanics) [repo]
- Carbon: always show the number of results, including zero. For no results, suggest changing the search or filters — [Carbon Search](https://carbondesignsystem.com/patterns/search-pattern/), [Carbon Empty states](https://carbondesignsystem.com/patterns/empty-states-pattern/) [repo]

#### Form labels
- Material 3: the label is always visible, short, and never truncated. Supporting text stays visible, ideally on one line. Error text replaces the supporting text and says how to fix the problem — [Material 3 Text fields](https://m3.material.io/components/text-fields/guidelines) [extract]
- GOV.UK: short, direct, sentence case, no colon. Hint text is one short sentence with no full stop — [GOV.UK Text input](https://design-system.service.gov.uk/components/text-input/) [repo]
- Apple: phrase the rule positively. "Use only letters for your name" beats "Don't use numbers or symbols" — [Apple HIG Writing](https://developer.apple.com/design/human-interface-guidelines/writing) [live]

#### Notifications
- Android: title 30 characters or fewer, most important information, no app name. Body 40 characters or fewer, and it must not repeat the title. Titles are cut to one line even when expanded — [Android Notifications, updated 2 Mar 2026](https://developer.android.com/design/ui/mobile/guides/home-screen/notifications) [live]
- Material 3 gives nearly the same limits (title under 29, collapsed body under 40). It prefers a weekday to "today" or "tomorrow", because about 20% of users do not see a notification on the day it is sent — [Material 3 Notifications](https://m3.material.io/foundations/content-design/notifications) [extract]
- Ask for notification permission after a user action that makes the benefit clear, not at first launch — [Android Notification permission](https://developer.android.com/develop/ui/compose/notifications/notification-permission) [live]

### Inferences
Suggested patterns for a quiet, offline reader. Check each against actual app behaviour before use.

| Surface | Avoid | Suggested |
|---|---|---|
| Empty library | "No books found" | "Add a book to start reading" / button "Add books" |
| Empty collection | "This collection is empty!" | "No books here yet" / "Add books" |
| Empty highlights | "No data" | "Highlights you make appear here" |
| Search field | "Start typing to search…" | "Search titles and authors" |
| No results | "No results" | "No books match "milton"" / "Clear search" |
| Import progress | "Loading…" | "Adding 3 of 12 books" / "Cancel" |
| Import done | "Success! All books imported!" | "12 books added" |
| Part failure | "Some files failed" | "Added 11 of 12 books" / "See details" |
| Folder prompt | "Allow storage access for a better experience" | "Choose the folder where you keep your books. The app can read files only in that folder." / "Choose folder" |
| Lost folder | "Permission error" | "Can't open the Books folder. It may have been moved or deleted." / "Choose folder" |
| Remove from collection | "Delete" | "Remove from collection" (the book stays); snackbar "Removed from Poetry" / "Undo" |
| Delete a book and its notes | "Are you sure?" Yes / No | "Delete "Paradise Lost"?" / "This also permanently deletes its 14 highlights." / "Cancel", "Delete" |
| Text-to-speech setting | "Enable automatic page turning feature" | "Turn pages while listening" |

- The delete-or-remove choice matters most here. Collections, library entries, annotations and source files are different things, so the label should say which one goes and which one stays.
- "The app can read files only in that folder" is true only if the app uses the system folder picker and holds no wider storage permission.
- Because local annotations may be the only copy, deleting them is the clearest case for either real undo or a specific confirmation.
- **"No backup" needs careful wording.** The app's manifest sets `android:allowBackup="false"` (observed in the local repository). Android says that for apps targeting Android 12 or higher this can stop cloud backup on some devices without stopping device-to-device transfer — [Android Auto Backup](https://developer.android.com/identity/data/autobackup) [live]. So do not write "Nothing ever leaves this phone". Suggested: "Your books, highlights and notes are stored only on this device. They aren't backed up. If you uninstall the app or lose the device, you lose them." Show it in Settings and near export, not in an empty state.

### Gaps
- Material 3 pages could not be opened, so exact current wording and any destructive-dialog example were not verified.
- No first-party writing guidance was found for text-to-speech controls, highlights or folder pickers. Suggestions there are extrapolated from general rules.
- NN/g's advice on when a permission needs an extra screen may predate recent Android releases. The search extract showed no date.

---

## Which style rules agree, which conflict, and what should an Android app follow?

### Takeaway
Follow Android and Material where they speak: sentence case, "you" when needed, short labels. The real conflicts are capitalization (Apple against the rest), "please" and "sorry", first-person "we", punctuation of single sentences, and ellipses. Each can be settled with one written rule.

### Cited Findings

#### Capitalization
- Sentence case for everything, titles and buttons included — [Material 3 Style guide](https://m3.material.io/foundations/content-design/style-guide/ux-writing-best-practices) [extract]; [Microsoft Capitalization](https://learn.microsoft.com/en-us/style-guide/capitalization), [Carbon Writing style](https://carbondesignsystem.com/guidelines/content/writing-style/), [Polaris Grammar](https://polaris-react.shopify.com/content/grammar-and-mechanics), [GOV.UK Button](https://design-system.service.gov.uk/components/button/) [repo]
- **Conflict:** Apple uses title case for buttons, menu items and notification titles, and lets each app choose for other elements as long as it is consistent — [Apple HIG Buttons](https://developer.apple.com/design/human-interface-guidelines/buttons), [Menus](https://developer.apple.com/design/human-interface-guidelines/menus), [Writing](https://developer.apple.com/design/human-interface-guidelines/writing) [live]
- **Partial conflict:** Mailchimp uses sentence case for buttons, title case for page titles, form titles and main navigation — [Mailchimp Web elements](https://styleguide.mailchimp.com/web-elements/) [repo, 2022]
- Carbon's reasons: title case is hard to apply consistently, relies on a subjective idea of "important" words, and blurs proper nouns. All caps is slower to read and takes more room — [Carbon Writing style](https://carbondesignsystem.com/guidelines/content/writing-style/) [repo]. Carbon cites no study.
- Do not capitalize feature names: "blogs", not "Blogs" — [Polaris Grammar](https://polaris-react.shopify.com/content/grammar-and-mechanics) [repo]

#### Periods and other punctuation
- No end punctuation on buttons, labels, titles or headings — [Microsoft Periods](https://learn.microsoft.com/en-us/style-guide/punctuation/periods), [Windows writing style](https://learn.microsoft.com/en-us/windows/apps/design/style/writing-style) [repo]; [Apple HIG Alerts](https://developer.apple.com/design/human-interface-guidelines/alerts) [live]
- **Conflict on a single full sentence.** Polaris: no period in interface copy unless there are two or more sentences — [Polaris Grammar](https://polaris-react.shopify.com/content/grammar-and-mechanics) [repo]. Older Material guidance is similar: skip it on solitary sentences in labels, hover text and dialog bodies — [Material 1 Writing](https://m1.material.io/style/writing.html) [extract]. Windows: use periods for full sentences in tooltips, error messages and dialogs — [Windows writing style](https://learn.microsoft.com/en-us/windows/apps/design/style/writing-style) [repo]. Apple: use proper punctuation in alert text and permission strings — [Apple HIG Alerts](https://developer.apple.com/design/human-interface-guidelines/alerts) [live]
- Exclamation marks: never in failure messages or alerts — [Mailchimp Grammar](https://styleguide.mailchimp.com/grammar-and-mechanics/) [repo, 2022]. Polaris: "You've launched your first online store!" is fine; "You've updated your product title!" is not — [Polaris Grammar](https://polaris-react.shopify.com/content/grammar-and-mechanics) [repo]
- Polaris also bans ampersands, asks for curly quotes and apostrophes, and puts quotation marks around user-supplied names in running text: "Nike Air Max 90.png" failed to upload — [Polaris Grammar](https://polaris-react.shopify.com/content/grammar-and-mechanics) [repo]. Mailchimp allows ampersands on buttons — [Mailchimp Web elements](https://styleguide.mailchimp.com/web-elements/) [repo, 2022]

#### Ellipses
- **Conflict.** Apple: add "…" to a button or menu item that opens another view for more input, and it uses "Checking out…" for work in progress — [Apple HIG Menus](https://developer.apple.com/design/human-interface-guidelines/menus), [Buttons](https://developer.apple.com/design/human-interface-guidelines/buttons) [live]. Microsoft: do not use one, except for a pause in conversational messages — [Microsoft Ellipses](https://learn.microsoft.com/en-us/style-guide/punctuation/ellipses) [repo]. Polaris: not in placeholders and not to trail off — [Polaris Grammar](https://polaris-react.shopify.com/content/grammar-and-mechanics) [repo]
- When you do use one, use the single character "…", not three periods — [Polaris Grammar](https://polaris-react.shopify.com/content/grammar-and-mechanics) [repo]

#### Contractions
- Use them — [Microsoft Contractions](https://learn.microsoft.com/en-us/style-guide/word-choice/use-contractions), [Polaris Grammar](https://polaris-react.shopify.com/content/grammar-and-mechanics), [Carbon Writing style](https://carbondesignsystem.com/guidelines/content/writing-style/) [repo]
- Limits: do not mix "can't" and "cannot" in the same UI; never contract noun + verb; avoid "there'd", "it'll" and "they'd" — [Microsoft Contractions](https://learn.microsoft.com/en-us/style-guide/word-choice/use-contractions) [repo]. Older Material guidance keeps "do not" where emphasis is needed — [Material 1 Writing](https://m1.material.io/style/writing.html) [extract]

#### "Please" and "sorry"
- **Never:** GOV.UK error messages, because "please" "implies a choice" and "sorry" "does not help fix the problem" — [GOV.UK Error message](https://design-system.service.gov.uk/components/error-message/) [repo]. Google and Atlassian also advise against both in error messages — [Google Technical Writing: tone](https://developers.google.com/tech-writing/error-messages/set-tone), [Atlassian Error messages](https://atlassian.design/foundations/content/designing-messages/error-messages) [extract]
- **Sometimes:** Microsoft allows "please" when you ask for something inconvenient or the software is to blame, and "sorry" for serious problems such as data loss — [Microsoft: please](https://learn.microsoft.com/en-us/style-guide/a-z-word-list-term-collections/p/please), [Microsoft: sorry](https://learn.microsoft.com/en-us/style-guide/a-z-word-list-term-collections/s/sorry) [repo]. Carbon allows "please" only when the user is inconvenienced, and notes politeness terms are not read the same way in all cultures — [Carbon Writing style](https://carbondesignsystem.com/guidelines/content/writing-style/) [repo]
- **GOV.UK is not absolute either.** Its page for an unexpected service failure is titled "Sorry, there is a problem with the service" — [GOV.UK Problem with the service](https://design-system.service.gov.uk/patterns/problem-with-the-service-pages/) [repo]. The rule: no apology for user input, one apology when the system itself failed.
- **Conflict on "Oops":** Microsoft suggests "Oops" or "Hmm" for problems outside the product — [Microsoft: sorry](https://learn.microsoft.com/en-us/style-guide/a-z-word-list-term-collections/s/sorry) [repo]. Apple and GOV.UK reject it; Apple says it "can sound insincere" — [Apple HIG Writing](https://developer.apple.com/design/human-interface-guidelines/writing) [live], [GOV.UK Error message](https://design-system.service.gov.uk/components/error-message/) [repo]

#### Pronouns
- Prefer none. "Favorites" says the same as "Your Favorites" — [Apple HIG Writing](https://developer.apple.com/design/human-interface-guidelines/writing) [live]. Android wants impersonal settings labels, then "you", never "I" — [Android Settings](https://developer.android.com/design/ui/mobile/guides/patterns/settings) [live]
- Polaris: "you" always, except consent text, which uses "I" ("I agree to the terms") — [Polaris Grammar](https://polaris-react.shopify.com/content/grammar-and-mechanics) [repo]
- **Conflict on "my":** Carbon allows "My account" as a heading, with "your" in the explanation below it — [Carbon Writing style](https://carbondesignsystem.com/guidelines/content/writing-style/) [repo]. Material guidance (page version unclear) allows "my" to stress ownership, but not "my" and "your" in the same phrase — [Material 2 Writing](https://m2.material.io/design/communication/writing.html) [extract]
- **Conflict on "we":** Apple says avoid it altogether. Not "We're having trouble loading this content" but "Unable to load content" — [Apple HIG Writing](https://developer.apple.com/design/human-interface-guidelines/writing) [live]. Windows recommends it: "We couldn't save your file to that location" — [Windows writing style](https://learn.microsoft.com/en-us/windows/apps/design/style/writing-style) [repo]. Polaris uses "we" only when the company caused the problem or a human acts — [Polaris Error messages](https://polaris-react.shopify.com/content/error-messages) [repo]

#### Numbers, dates and units
- Use numerals in UI: "You have 5 orders" — [Polaris Grammar](https://polaris-react.shopify.com/content/grammar-and-mechanics) [repo]. Material agrees, except where two numbers meet ("Enter two 3s") — [Google Material writing codelab](https://codelabs.developers.google.com/codelabs/material-communication-guidance) [extract]. Microsoft spells out zero to nine in body text but allows numerals in UI — [Microsoft Numbers](https://learn.microsoft.com/en-us/style-guide/numbers) [repo]
- Write the month in words. "Dec 11, 2024", not "12/11/24". Put a space before units: "3.4 lb" — [Polaris Grammar](https://polaris-react.shopify.com/content/grammar-and-mechanics) [repo]

#### Terminology
- One word per concept, and one concept per word — [Microsoft Global writing tips](https://learn.microsoft.com/en-us/style-guide/global-communications/writing-tips) [repo]. Apple: "Create a list of common terms, and reference that list" — [Apple HIG Writing](https://developer.apple.com/design/human-interface-guidelines/writing) [live]
- Say "tap", not "click", on touch devices — [Apple HIG Writing](https://developer.apple.com/design/human-interface-guidelines/writing) [live]
- Avoid Latin abbreviations such as "e.g." and "etc." — [Material 3 Style guide](https://m3.material.io/foundations/content-design/style-guide/ux-writing-best-practices) [extract]
- Reading level: Polaris aims for US 7th grade — [Polaris Fundamentals](https://polaris-react.shopify.com/content/fundamentals) [repo]; NN/g sets 7th–8th grade or lower for error text — [NN/g Error rubric](https://www.nngroup.com/articles/error-messages-scoring-rubric/) [extract]

### Inferences
Recommended house rules for an Android reader:

| Issue | Rule | Why |
|---|---|---|
| Case | Sentence case everywhere. Keep book titles as published. | Material and four other systems; Apple's rule is platform-specific |
| Period | None on labels, titles, buttons, or a one-line snackbar or setting description. Use them in dialog bodies, errors with an instruction, and any text of two or more sentences. | Settles the Polaris/Windows split and reads naturally in TalkBack |
| Ellipsis | Only for work in progress ("Adding books…") and system truncation. Never in placeholders. | Material's rule is unknown; "opens a dialog" is an Apple convention |
| Contractions | Use can't, don't, isn't, couldn't. Prefer "Can't open" to "Unable to open", and keep to one form. | Plainer and shorter |
| Please / sorry / oops | None. Allow one "Sorry" only if the app itself lost the user's data. | Strictest common ground |
| Pronouns | None on labels. "You/your" in sentences. No "my". | Android and Apple agree |
| "We" | Avoid. Make the thing the subject: "This PDF is password-protected." | Offline app; a "we" would imply a service watching. Follows Apple |
| Numbers | Numerals always. Locale-formatted dates and sizes. | |
| Exclamation marks | None. | Suits a quiet voice |

- A glossary is the cheapest fix with the largest effect. For this app, settle: book or document; library; collection or shelf; highlight, note or annotation; add or import; listen, read aloud or narration; folder.
- One conflict to watch: Microsoft lists "failed to" as a phrase to replace with "unable to" — [Windows UX guide, Error messages](https://learn.microsoft.com/en-us/windows/win32/uxguide/mess-error) [repo]. "Couldn't" does the same job in fewer letters. Polaris itself uses "Couldn't deposit payout" as a good example.

### Gaps
- Material 3's current rules on ellipses, contractions and periods could not be found. The statements above on those come from older Material pages.
- No NN/g position on "my" versus "your" was confirmed. Only secondary blog posts turned up, so none is cited as a rule.
- No controlled study was found showing that sentence case beats title case for UI comprehension. The case for it rests on convention and maintainability.

---

## What does accessibility require of in-app text?

### Takeaway
Give every control a short, unique name that starts with its visible words and leaves out its type. Keep labels visible, describe errors in text with a fix, and check every string at 200% font size.

### Cited Findings

#### Labels for TalkBack
- Describe purpose and result, not looks. "Submit", not "Submit button" — [Android Make apps more accessible, updated 9 Dec 2026](https://developer.android.com/guide/topics/ui/accessibility/apps) [live]. TalkBack already announces the type, so the extra word is read twice: "Save button button" — [Android Accessibility Help](https://support.google.com/accessibility/android/answer/6378990) [extract]
- Keep state out of the label too. Use `stateDescription` and `Role` instead — [Android Accessibility Help](https://support.google.com/accessibility/android/answer/6378990) [extract]; [Android Accessibility principles](https://developer.android.com/guide/topics/ui/accessibility/principles) [live]
- Each label must be unique, and each list item should carry what is unique to it. `Text` needs no contentDescription — [Android Make apps more accessible](https://developer.android.com/guide/topics/ui/accessibility/apps) [live]
- Decorative images and icons take `contentDescription = null` — [Android Accessibility principles](https://developer.android.com/guide/topics/ui/accessibility/principles) [live]
- Keep descriptions short inside grouped items, because they are read as one utterance. Avoid hand-writing a group description that copies its children; it goes stale — [Android Accessibility principles](https://developer.android.com/guide/topics/ui/accessibility/principles) [live]
- Name actions, not only things: use `onClickLabel` and `onLongClickLabel`, and give swipe gestures a labelled custom action such as "Remove article from list" — [Android Accessibility principles](https://developer.android.com/guide/topics/ui/accessibility/principles) [live]
- Give panes and sheets unique titles. Reusing "List" or "Details" can confuse TalkBack — [Android Accessibility principles](https://developer.android.com/guide/topics/ui/accessibility/principles) [live]
- Alternative text: up to 125 characters, with no "image of" — [Material 3 Accessibility writing](https://m3.material.io/foundations/writing/best-practices) [extract]
- Use polite live regions for status changes, assertive ones sparingly, and none on frequently changing content — [Compose semantics](https://developer.android.com/develop/ui/compose/accessibility/semantics) [live]

#### WCAG 2.2 criteria that touch copy
Full text read in the [W3C WCAG repository](https://github.com/w3c/wcag). Links go to each Understanding page. [repo]

| Criterion | Level | What it means for copy |
|---|---|---|
| [1.3.3 Sensory Characteristics](https://www.w3.org/WAI/WCAG22/Understanding/sensory-characteristics.html) | A | Do not write "tap the round button" or "the button on the right" as the only cue |
| [1.4.4 Resize Text](https://www.w3.org/WAI/WCAG22/Understanding/resize-text.html) | AA | Text must survive 200% without losing content |
| [2.2.1 Timing Adjustable](https://www.w3.org/WAI/WCAG22/Understanding/timing-adjustable.html) | A | Vanishing messages with actions need care |
| [2.4.4 Link Purpose (In Context)](https://www.w3.org/WAI/WCAG22/Understanding/link-purpose-in-context.html) | A | Link text makes sense alone or with its sentence |
| [2.4.6 Headings and Labels](https://www.w3.org/WAI/WCAG22/Understanding/headings-and-labels.html) | AA | Headings and labels describe the topic or purpose |
| [2.5.3 Label in Name](https://www.w3.org/WAI/WCAG22/Understanding/label-in-name.html) | A | The spoken name contains the visible words, ideally at the start |
| [3.1.5 Reading Level](https://www.w3.org/WAI/WCAG22/Understanding/reading-level.html) | AAA | Lower secondary level (about nine years of school), or offer help |
| [3.2.4 Consistent Identification](https://www.w3.org/WAI/WCAG22/Understanding/consistent-identification.html) | AA | Same function, same name everywhere |
| [3.3.1 Error Identification](https://www.w3.org/WAI/WCAG22/Understanding/error-identification.html) | A | Say in text which item is wrong and what is wrong |
| [3.3.2 Labels or Instructions](https://www.w3.org/WAI/WCAG22/Understanding/labels-or-instructions.html) | A | Inputs have labels that stay available |
| [3.3.3 Error Suggestion](https://www.w3.org/WAI/WCAG22/Understanding/error-suggestion.html) | AA | If a fix is known, say it |
| [3.3.4 Error Prevention](https://www.w3.org/WAI/WCAG22/Understanding/error-prevention-legal-financial-data.html) | AA | Deleting user data must be reversible, checked or confirmed |
| [4.1.3 Status Messages](https://www.w3.org/WAI/WCAG22/Understanding/status-messages.html) | AA | "12 books added" is announced without moving focus |

- W3C's example of one message meeting both 3.3.1 and 3.3.3: "Email is not valid" passes only the first; naming the expected format passes both — [Understanding 3.3.1](https://www.w3.org/WAI/WCAG22/Understanding/error-identification.html) [repo]
- Why 2.5.3 matters: voice-control users speak the word they see. If the button shows "Listen" but is named "Play audio", the command fails (example mine; reasoning from [Understanding 2.5.3](https://www.w3.org/WAI/WCAG22/Understanding/label-in-name.html)) [repo]

#### Placeholder used as a label
- GOV.UK bans placeholders for labels, hints and examples. They vanish on typing, are not read by all screen readers, and often fail contrast — [GOV.UK Text input](https://design-system.service.gov.uk/components/text-input/) [repo]
- NN/g (May 2014): placeholders strain memory, stop people checking their work, and can be mistaken for filled-in data. Keeping a label as well reduces the harm but does not remove it — [NN/g Placeholders](https://www.nngroup.com/articles/form-design-placeholders/) [extract]
- **Conflict:** Android and Apple both endorse placeholder hints, Apple with a separate label to remind people — [Android Accessibility principles](https://developer.android.com/guide/topics/ui/accessibility/principles), [Apple HIG Text fields](https://developer.apple.com/design/human-interface-guidelines/text-fields) [live]
- **Conflict on search:** Carbon says do not add a visible label to a search field; an icon and a useful placeholder are enough — [Carbon Search](https://carbondesignsystem.com/patterns/search-pattern/) [repo]. W3C accepts a magnifying-glass icon with the text alternative "Search" as a descriptive label — [Understanding 2.4.6](https://www.w3.org/WAI/WCAG22/Understanding/headings-and-labels.html) [repo]

#### Large text
- Android 14 and later scale fonts up to 200%, with larger text scaled less. Test at the maximum — [Android 14 features](https://developer.android.com/about/versions/14/features) [live]
- Apple: keep alert titles short so the alert does not scroll at large text sizes — [Apple HIG Alerts](https://developer.apple.com/design/human-interface-guidelines/alerts) [live]

#### Messages that disappear
- Auto-dismissing snackbars are hard for people with low vision or who need more time. Material's web guidance: 4–10 seconds without an action, and no timeout when there is an action — [Material 3 Snackbar](https://m3.material.io/components/snackbar/guidelines) [extract]. That is stated for web. Android's own page only says they "disappear after a few seconds" and offers an indefinite duration — [Android Snackbar](https://developer.android.com/develop/ui/compose/components/snackbar) [live]

### Inferences
- Suggested TalkBack labels: icon button "Highlight", not "Highlighter icon"; cover "Paradise Lost, John Milton, 42% read"; play control "Listen", with state "Playing"; long press "Select book".
- A visible label on a form field plus an optional example below it satisfies every source. A placeholder-only search field is defensible if it has the accessible name "Search".
- An "Undo" that vanishes after a few seconds should not be the only way to recover deleted annotations. Give it a longer or indefinite duration, or keep a recently deleted list.
- Short copy is also the layout fix for 200% text. Test the longest title, dialog and button at that size.

### Gaps
- WCAG is written for web content. W3C's note on applying it to non-web software (WCAG2ICT) is hosted on a blocked site and was not read, so how strictly each criterion maps to a native app is not established here.
- The official TalkBack help pages were seen only as extracts.

---

## How do you write strings that survive translation on Android and Compose Multiplatform?

### Takeaway
Keep whole sentences as single resources, put the number inside plural strings, number the placeholders, and leave room: short English labels can double or triple in length.

### Cited Findings

#### Text expansion
Average expansion from English into European languages (IBM figures, republished by W3C) — [W3C Text size in translation](https://www.w3.org/International/articles/article-text-size) [repo]

| English length | Expected length of translation |
|---|---|
| Up to 10 characters | 200–300% |
| 11–20 | 180–200% |
| 21–30 | 160–180% |
| 31–50 | 140–160% |
| 51–70 | 131–140% |
| Over 70 | 130% |

- W3C's real example: Flickr's "views" became "visualizzazioni" in Italian, three times as long — [W3C Text size in translation](https://www.w3.org/International/articles/article-text-size) [repo]
- Expect long single words that cannot wrap in German, Finnish and Dutch, and taller scripts such as Thai. Do not abbreviate to make text fit; many languages rarely abbreviate — [W3C Text size in translation](https://www.w3.org/International/articles/article-text-size) [repo]

#### Plurals
- Android supports zero, one, two, few, many and other. The choice follows grammar, not value: English ignores a `zero` string even when the count is 0 — [Android String resources, updated 23 Dec 2026](https://developer.android.com/guide/topics/resources/string-resource) [live]
- So "No books yet" cannot be a plural case in English. It needs its own string and an `if` — follows from the same page. Android explicitly calls using plurals in place of an `if` a mistake.
- A message without the number is probably not a good plural. "A book / many books" breaks in Lithuanian, where 101 takes the singular form — [Android String resources](https://developer.android.com/guide/topics/resources/string-resource) [live]
- A neutral form such as "Books: 1" can avoid plurals — [Android String resources](https://developer.android.com/guide/topics/resources/string-resource) [live]
- Compose Multiplatform uses the same `<plurals>` format in `composeResources/values`, read with `pluralStringResource(Res.plurals.name, quantity, args)`. The quantity is passed twice: once to choose the form, once to fill the placeholder — [Kotlin Compose Multiplatform resources](https://kotlinlang.org/docs/multiplatform/compose-multiplatform-resources-usage.html) [live]

#### Placeholders and sentence assembly
- Compose Multiplatform supports only `%1$s` and `%1$d` style placeholders, with no difference between them, and no other suffixes. So precision formats like `%.1f` do not work: format the value first — [Kotlin Compose Multiplatform resources](https://kotlinlang.org/docs/multiplatform/compose-multiplatform-resources-usage.html) [live; the `%.1f` example is mine]
- A sentence split into parts is a listed localization fault. Android's English (XA) pseudolocale shows it as several bracketed pieces, and expands text to expose clipping — [Android Pseudolocales](https://developer.android.com/guide/topics/resources/pseudolocales) [live]
- Do not hard-code strings. Tell translators what each string is for, where it appears and any length limit. Mark untranslatable parts with `<xliff:g id="…" example="…">` — [Android Localization](https://developer.android.com/guide/topics/resources/localization) [live]

#### Wording that translates
- Avoid idioms, colloquialisms and cultural references. Keep articles and "that". Use short sentences — [Microsoft Global writing tips](https://learn.microsoft.com/en-us/style-guide/global-communications/writing-tips) [repo]
- Be careful with words ending in -ing and -ed, whose grammatical role is unclear. Limit sentence fragments (both given as machine-translation tips) — [Microsoft Global writing tips](https://learn.microsoft.com/en-us/style-guide/global-communications/writing-tips) [repo]
- Watch words with two meanings: "once" (use "after"), "since" (use "because"), "right" (use "correct") — [Mailchimp Writing for translation](https://styleguide.mailchimp.com/writing-for-translation/) [repo, 2022]
- **Tension with brevity:** Mailchimp and Microsoft keep articles for translators; Apple drops them from menu labels — sources above and [Apple HIG Menus](https://developer.apple.com/design/human-interface-guidelines/menus) [live]

### Inferences
- Local observation: the app's `motion/` source has no `strings.xml` and no `stringResource` calls, so UI text is written directly in Kotlin. Moving it to `composeResources` would give one place to review all copy, even if the app stays English-only.
- Good pattern: `<item quantity="one">%1$d book added to "%2$s"</item>` and `<item quantity="other">%1$d books added to "%2$s"</item>`. Bad pattern: `count + " book" + (if (count != 1) "s" else "") + " added to " + name`.
- Two counts in one sentence ("3 books and 14 highlights") cannot be handled by one plural. Use two lines or a neutral list.
- Resolve the articles question this way: drop them in buttons and menus, keep them in sentences.
- Give translators a note on "Highlight" and "Note", which can be a noun or a verb in English.

### Gaps
- Not verified: whether Compose Multiplatform handles `<xliff:g>` tags. Its documentation does not mention them in the pages read. XML comments are the safe way to give context.
- The W3C table dates from older IBM guidance and covers European languages only. It is a planning figure, not a measurement of current apps.

---

## What is the anatomy of a good error message, and what is the evidence?

### Takeaway
State the problem, the cause if known, and the fix, in the user's terms, next to where it happened, keeping their work. The structure is a strong expert consensus. The experimental evidence is thinner and comes mostly from programming tools, not consumer apps.

### Cited Findings

#### Anatomy
- Microsoft's three parts: a problem, a cause and a solution. Good messages are also relevant, actionable, user-centred, brief, clear, specific, courteous and rare — [Windows UX guide, Error messages](https://learn.microsoft.com/en-us/windows/win32/uxguide/mess-error) [repo; written for Windows 7, but nothing here depends on Windows]
- Polaris: the heading gives the effect on the user; the body gives the fix; the button does it in one step — [Polaris Error messages](https://polaris-react.shopify.com/content/error-messages) [repo]
- Atlassian: the reason, the action needed, and what happens if they do nothing. The title does not explain the fix. If the cause is unknown, say something went wrong and give a next step rather than invent one — [Atlassian Error messages](https://atlassian.design/foundations/content/designing-messages/error-messages) [extract]
- NN/g (Neusesser and Sunwall, 14 May 2023) groups 12 guidelines under visibility, communication and efficiency: show it near the source, use plain language, do not blame, avoid humour, offer a remedy, keep the user's input — [NN/g Error-message guidelines](https://www.nngroup.com/articles/error-message-guidelines/), [NN/g Error rubric](https://www.nngroup.com/articles/error-messages-scoring-rubric/) [extract]
- **Decide first whether to show it at all.** If users will dismiss it without doing or changing anything, leave it out. Do not report a cancelled task as an error — [Windows UX guide, Error messages](https://learn.microsoft.com/en-us/windows/win32/uxguide/mess-error) [repo]
- **Good copy needs good error handling.** Several causes behind one message force the user to troubleshoot. "If the program can easily determine the cause, why put the burden on the user" — [Windows UX guide, Error messages](https://learn.microsoft.com/en-us/windows/win32/uxguide/mess-error) [repo]

#### Wording
- GOV.UK bans: codes, "forbidden", "illegal", "you forgot", "please", "sorry", "valid", "invalid", "oops" — [GOV.UK Error message](https://design-system.service.gov.uk/components/error-message/) [repo]
- Microsoft replaces: "error/failure" with "problem"; "failed to" with "unable to"; "illegal/invalid/bad" with "incorrect"; "abort/kill/terminate" with "stop"; "fatal" with "serious" — [Windows UX guide, Error messages](https://learn.microsoft.com/en-us/windows/win32/uxguide/mess-error) [repo]
- **Conflict:** NN/g counts "incorrect" as blaming, along with "invalid" — [NN/g Error-message guidelines](https://www.nngroup.com/articles/error-message-guidelines/) [extract]. Safest: describe the thing. "This file isn't a PDF" beats both.
- **Conflict on voice:** most guides want active voice, but Microsoft allows the passive when the active would blame the user — [Windows UX guide, Error messages](https://learn.microsoft.com/en-us/windows/win32/uxguide/mess-error) [repo]
- Name the file, value or location. "File not found." and "Disk is full." are listed as too vague — [Windows UX guide, Error messages](https://learn.microsoft.com/en-us/windows/win32/uxguide/mess-error) [repo]. Google: identify the offending value — [Google Technical Writing: invalid inputs](https://developers.google.com/tech-writing/error-messages/invalid-inputs) [extract]
- Use an instruction for something missing ("Enter your first name") and a description for a broken rule ("First name must be 35 characters or less") — [GOV.UK Error message](https://design-system.service.gov.uk/components/error-message/) [repo]
- Codes: put them behind "Show details" and never in place of the explanation. Useful only when the message cannot be made specific — [Windows UX guide, Error messages](https://learn.microsoft.com/en-us/windows/win32/uxguide/mess-error) [repo]
- Length: two lines for form errors, three for full pages and large modals — [Carbon Common actions](https://carbondesignsystem.com/patterns/common-actions/) [repo]
- Before and after, from Polaris: "Invalid bank account / Your payout was not deposited because…" becomes "Couldn't deposit payout / The bank account we have on file was closed. Update your details, and we'll retry automatically. / Update bank account" — [Polaris Error messages](https://polaris-react.shopify.com/content/error-messages) [repo]

#### Evidence
- **Field testing (weak detail):** GOV.UK says messages written to its guidance were tested "with all types of users in live services, including tax credits", and that users understood the problem, knew the fix and recovered. It gives no numbers — [GOV.UK Error message](https://design-system.service.gov.uk/components/error-message/) [repo]
- **Experiment, layout:** Dong and Khandwala (Google, CHI 2019 late-breaking work) tested three visual variants of one Flutter error message. All improved comprehension and resolution. Adding spacing raised performance by about 38 percentage points when people had 45 seconds — [Google Research](https://research.google/pubs/the-impact-of-cosmetic-changes-on-the-usability-of-error-messages/), [Flutter blog](https://flutter.dev/blog/improving-flutters-error-messages) [extract]. Participants were reading programming errors.
- **Experiment, wording:** Denny et al. (CHI 2021) ran three experiments with programming messages and found four factors that affect readability: message length, jargon, sentence structure and vocabulary. They describe this as empirical support for previously untested guidelines — [dblp record](https://dblp.uni-trier.de/rec/conf/chi/DennyPBMHAP21.html), [UCD repository](https://researchrepository.ucd.ie/entities/publication/32fac1d2-8aee-4f98-89cb-cf0eb4e72645) [extract; no effect sizes seen]
- **Industry usability testing:** Baymard reports people taking up to five minutes to fix simple errors because of vague wording, and says specific, adaptive messages speed recovery — [Baymard](https://baymard.com/blog/adaptive-validation-error-messages) [extract; a commercial research firm, e-commerce checkout]
- **A caution:** Rimmer et al. (OzCHI 2000) found web users often fall back on generic recovery strategies whatever the error says — [UCL](https://discovery-pp.ucl.ac.uk/id/eprint/20323/2/rimmer-ozchi2000.pdf) [extract; 26 years old]. This supports putting the fix on a button, not only in the text.

### Inferences
Suggested template: **What didn't happen + to which item. Why, if known. What to do. [Button that does it]**

| Situation | Weak | Suggested |
|---|---|---|
| Unsupported file | "Invalid file format." | "Can't add "notes.docx". Add an EPUB or PDF instead." (list only formats the app supports) |
| Password-protected PDF | "Error opening document" | "This PDF is locked with a password." / "Enter password", or say it cannot be opened if the app has no password entry |
| Damaged file | "Parse error: xref" | "Can't open "Areopagitica". The file may be damaged. Try adding it again." |
| Storage full | "Disk is full." | "Not enough space to add "Paradise Lost". Free up 40 MB and try again." |
| Scanned PDF, text-to-speech | "TTS failed" | "Can't read this PDF aloud. Its pages are images, not text." |
| Voice missing | "Voice engine initialization failed" | "This voice isn't on your device." / "Choose another voice" |
| Unknown cause | "Something went wrong" | "Couldn't add "Paradise Lost". Try again." with details behind "Show details" |

- For each error, first check whether the code knows the cause. If it catches every exception in one place, better wording cannot help.
- Say whether the user's work is safe when that is in doubt: "Your highlights are saved." Say it only if the code guarantees it.
- Use "may" only when the cause is truly unknown.
- Placement: a problem with one book goes on that book; a failed action goes in a snackbar with "Try again"; a blocked screen gets a full-screen message with a button. Reserve dialogs for decisions.

### Gaps
- No controlled experiment was found on error wording in consumer mobile apps. The best experiments use programming messages, so applying them here is an extrapolation.
- NN/g's 12 guidelines were read only through extracts. The full list and any underlying study data were not verified.
- No source gave a measured benefit for removing "please" or "sorry". That advice is expert judgement.
