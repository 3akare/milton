# Voice, editing and testing: from first draft to a finished, consistent line

**How these notes were sourced (read first).** Direct page fetches to most sites (NN/g, Mailchimp's live site, Monzo, Copyhackers, Wikipedia, vale.sh) were blocked by this session's network rules. Evidence is marked in two levels:

- **[read]**: I read the text itself, usually the publisher's own source files on GitHub.
- **[excerpt]**: I saw search-engine excerpts or summaries of the linked page, not the whole page. Check the wording before quoting it publicly.

"Inferences" are my own reasoning. Research date: December 2026.

**The user's key requirement is copy that is simple, short and around US grade 4.** See **section 1**. It takes priority where other advice pulls toward cleverness or persuasion.

## 1. How do you write and check simple, short copy at about US grade 4?

### Takeaway
Grade 4 is reached with everyday words, one idea per sentence and about 5–12 words per sentence. It stays adult by keeping facts, respect and exact consequences, and by dropping exclamation marks, baby talk and cheer. Use a score as a smoke alarm on 100+ words of copy joined together. **Never score single labels:** the formula rates the word "Library" at grade 20. The real test is a person telling you what the text means.

### Cited Findings

**What published guides aim for**

| Guide | Reading level | Sentence length | Evidence |
|---|---|---|---|
| [NHS](https://github.com/nhsuk/nhsuk-service-manual/blob/main/app/views/content/how-we-write.njk) | Reading age **9 to 11**; 11 to 14 if the medical topic makes that impossible | **Up to 20 words**; paragraphs up to 3 sentences | [read] |
| [Home Office](https://design.homeoffice.gov.uk/accessibility/written-content/readability) | Maximum reading age of **9**, even for specialists | – | [excerpt] |
| GOV.UK style guide | No number confirmed (see conflict below) | Check sentences **over 25 words** and split if possible | [excerpt, via [ScriptGrain](https://scriptgrain.com/research/what-reading-age-do-uk-brands-write-for)] |
| [NN/g](https://www.nngroup.com/articles/writing-for-lower-literacy-users/) | **6th grade** for home and landing pages; 8th for other pages | – | [excerpt] |
| [US federal writing memo guidance](https://github.com/GSA/plainlanguage.gov/blob/main/_pages/about/history/memo-guidelines.md) | – | Average **15–20 words**, never over 40 | [read] |
| [Microsoft rule for Vale](https://github.com/errata-ai/Microsoft/blob/master/Microsoft/SentenceLength.yml) | – | Flags sentences over 30 words | [read] |

- US grade 4 is roughly age 9–10, so it matches the bottom of the NHS range and is **stricter than NN/g's advice for a broad public**.
- **Conflict:** many sites say GOV.UK writes for a reading age of 9. One analysis says GOV.UK's current guide sets no number and works at sentence level. Do not cite GOV.UK as the source of a "reading age 9" rule. [excerpt] — [ScriptGrain](https://scriptgrain.com/research/what-reading-age-do-uk-brands-write-for)

**Evidence that simple is not childish**
- NHS: "most people prefer to read plain English, and… the more specialist a person's knowledge is, the greater their preference." [read] — [NHS how we write](https://github.com/nhsuk/nhsuk-service-manual/blob/main/app/views/content/how-we-write.njk)
- NN/g's study of science, technology and medical experts found that highly educated readers also want short, easy-to-scan information. [excerpt] — [NN/g, Plain language is for everyone, even experts](https://www.nngroup.com/articles/plain-language-experts/)
- Oppenheimer (2006): in experiments, needlessly complex wording made authors seem *less* intelligent. [excerpt] — [Applied Cognitive Psychology](https://onlinelibrary.wiley.com/doi/abs/10.1002/acp.1178)
- Shulman, Markowitz and Rogers (*Science Advances*, 2024): across more than 30,000 field experiments with news headlines, readers chose simpler ones more often (common words, less formal style, shorter words and sentences). Journalists showed no such preference, so **writers misjudge what readers like**. These were headlines, not app text. [excerpt] — [paper](https://www.ncbi.nlm.nih.gov/pmc/articles/PMC11152133/), [phys.org](https://phys.org/news/2024-08-readers-click-simple-headline.html)
- NN/g tested a site rewritten for lower-literacy readers. They did better on the new version than higher-literacy users did on the old one. Secondary reports say higher-literacy users gained too. Reported speed figures differ, so quote the direction, not the number. [excerpt] — [NN/g](https://www.nngroup.com/articles/writing-for-lower-literacy-users/)
- **Counter-evidence:** one study of plain research summaries found that readers who already knew the topic tended to miss details such as limitations in the plainest versions. Do not simplify away a fact that matters. [excerpt] — [arXiv 2403.04979](https://arxiv.org/html/2403.04979v1)

**Published swap lists**
- [US plain language guidelines, simple words](https://github.com/GSA/plainlanguage.gov/blob/main/_pages/guidelines/words/use-simple-words-phrases.md): about 200 swaps, including a "dirty dozen". [read]
- [CDC Everyday Words](https://www.cdc.gov/ccindex/everydaywords): original sentences with plain rewrites. It warns that swapping one word may not be enough. [excerpt]
- [AHRQ Plain Language Words](https://www.ahrq.gov/health-literacy/improve/precautions/tool4e.html): e.g. additional → more, extra; sufficient → enough. [excerpt]
- [Microsoft simple words](https://github.com/MicrosoftDocs/microsoft-style-guide/blob/main/styleguide/word-choice/use-simple-words-concise-sentences.md): utilize → use; extract, eliminate → remove; inform → tell; in order to → to; establish connectivity → connect. It also says to drop "very", "quickly", "easily". [read]

Swaps most useful for app copy, all from the US list [read] — [source](https://github.com/GSA/plainlanguage.gov/blob/main/_pages/guidelines/words/use-simple-words-phrases.md):

| Not | Use | Not | Use |
|---|---|---|---|
| additional | more, other | previously | before |
| approximate | about | prior to | before |
| assist | help | provide | give, offer |
| attempt | try | purchase | buy |
| commence, initiate | start | remain | stay |
| currently | now, or cut it | request | ask |
| discontinue | stop | require | need |
| ensure | make sure | retain | keep |
| facilitate | help | selection | choice |
| however | but | subsequently | later, then |
| in order to | to | sufficient | enough |
| in the event of | if | terminate | end, stop |
| modify | change | transmit | send |
| option | choice | utilize | use |
| permit | let | with the exception of | except for |

- **Do not follow the list blindly.** It suggests "cut, drop" for "delete", which would be unclear in an app. Some entries contain slips ("minimize | decrease, method"). [read] — [same](https://github.com/GSA/plainlanguage.gov/blob/main/_pages/guidelines/words/use-simple-words-phrases.md)

**A word list built on grade 4: Dale–Chall**
- About 3,000 familiar words. Most sources describe them as words 80% of US **fourth-graders** know (one says fifth grade). Revised in 1995. It leans American. [excerpt] — [word list](https://readabilityformulas.com/word-lists/the-dale-chall-word-list-for-readability-formulas/), [Wikipedia](https://en.wikipedia.org/wiki/Dale%E2%80%93Chall_readability_formula)
- I checked common reading-app words against the copy of the list in the open-source [textstat](https://pypi.org/project/textstat/) package. [own check]
  - **On it:** book, library, page, note, open, remove, keep, file, phone, listen, voice, search, sort, share, shelf, size, cover, dark, cloud
  - **Not on it:** delete, device, collection, storage, import, settings, continue, highlight, bookmark, chapter, font

**Real before/after examples, with scores**
Scores are my calculation using the published Flesch–Kincaid (FK) formula and the CMU pronouncing dictionary. Other tools can differ by a grade or more, and these samples are very short, so read them as "much lower", not as exact grades.

| Source | Before | After | FK |
|---|---|---|---|
| [US hidden verbs](https://github.com/GSA/plainlanguage.gov/blob/main/_pages/guidelines/words/avoid-hidden-verbs.md) | If you cannot make the payment of the $100 fee, you must make an application in writing before you file your tax return. | If you cannot pay the $100 fee, you must apply in writing before you file your tax return. | 9.3 → 6.5 |
| [US wordiness](https://github.com/GSA/plainlanguage.gov/blob/main/_pages/examples/before-and-after/wordiness.md) | When the process of freeing a vehicle that has been stuck results in ruts or holes, the operator will fill the rut or hole created by such activity before removing the vehicle from the immediate area. | If you make a hole while freeing a stuck vehicle, you must fill the hole before you drive away. | 17.8 → 6.7 |
| [US use less water](https://github.com/GSA/plainlanguage.gov/blob/main/_pages/examples/before-and-after/use-less-water.md) (training example) | This program promotes efficient water use in homes and businesses throughout the country by offering a simple way to make purchasing decisions that conserve water without sacrificing quality or product performance. | This program helps homeowners and businesses buy products that use less water without sacrificing quality or performance. | 18.6 → 13.3 |
| [Microsoft](https://github.com/MicrosoftDocs/microsoft-style-guide/blob/main/styleguide/top-10-tips-style-voice.md) | Invalid ID | You need an ID that looks like this: someone@example.com | too short to score |

**Lesson:** published "after" versions are usually clear but **not grade 4**. Reaching grade 4 needs one more pass: split the sentence and swap the long words.

NHS says/avoids pairs show simple *and* exact: "4 out of 5 people recover fully in a week", not "You have a good chance of recovery"; "have" or "get", not "experience". [read] — [NHS](https://github.com/nhsuk/nhsuk-service-manual/blob/main/app/views/content/how-we-write.njk)

**Checking tools**

| Tool | What it does | Watch out for |
|---|---|---|
| [Hemingway Editor](https://hemingwayeditor.org/) [excerpt] | Marks long sentences, hard words, adverbs, passives; gives a grade | The linked site describes the Automated Readability Index: 4.71 × letters per word + 0.5 × words per sentence − 21.43. Reviews disagree about the formula |
| [Vale](https://github.com/vale-cli/packages/blob/master/library.json) with *Readability*, *PlainLanguage*, *Microsoft* [read] | Runs offline; flags hard words, long sentences and scores | Will not see text inside Kotlin code (section 6) |
| [textstat](https://pypi.org/project/textstat/) (Python) [used] | Several formulas and the Dale–Chall list in one script | Version 0.7.13 needs a dictionary download on first use |
| Dale–Chall list check | Lists words a fourth-grader may not know | Flags normal product words such as "font" |
| A person | Finds real misunderstanding | Needs 15 minutes; it is the only real test |

**Limits of scores**
- The US SEC, quoted in plainlanguage.gov's library: "no formula can tell you if you have conveyed the information clearly… The final test… comes when humans read it." [read] — [article](https://github.com/GSA/plainlanguage.gov/blob/main/_pages/resources/articles/revisiting-plain-language.md)
- NHS does not recommend readability tools except to decide what to fix first. [read] — [NHS health literacy](https://github.com/nhsuk/nhsuk-service-manual/blob/main/app/views/content/health-literacy.njk)
- Redish: testing with even a few people tells you more than a score. [excerpt] — [Redish 2000](https://redish.net/wp-content/uploads/Redish_on_Readability_Formulas.pdf)
- A study of social media posts found formulas unreliable on short online text and suggested counting words, sentences and syllables directly. [excerpt] — [PubMed](https://pubmed.ncbi.nlm.nih.gov/41204693/)
- SMOG was designed for 30 sentences. Tool makers suggest minimums from 10 to 100 words, with no agreed standard. [excerpt] — [findutils](https://findutils.com/blog/readability-scores-explained-why-flesch-fog-and-smog-disagree/), [readabilitypro](https://readabilitypro.io/readability-formulas)
- **Own demonstration of failure on labels (FK):** "Library" = 20.2, "Continue reading" = 14.7, "Annotations" = 32.0, "Notes" = −3.4. The first two are fine for any reader.

### Inferences

**House target (my proposal)**

| Item | Target |
|---|---|
| Button or menu label | 1–3 everyday words, verb first for actions |
| Sentence | 5–12 words; look again at 15; split at 20 |
| Message or dialog | 1–3 sentences |
| Ideas per sentence | One |
| Reading level | About FK grade 4 on 100+ words of joined copy; up to 6 is acceptable for privacy or legal facts |
| Word choice | A word outside the Dale–Chall list needs a reason |

**Seven steps to get a line down to grade 4**
1. Say it to a friend in one breath. Write that down.
2. One idea per sentence. Split at "and", "which", "while", "in order to".
3. Swap long words for short ones. If none fits, keep the word and say what it does: "EPUB (a kind of book file)".
4. Use people and verbs: "We can't open this file", not "File opening was unsuccessful".
5. Put the main point first and the detail second.
6. Cut adverbs and praise: very, easily, powerful, seamless.
7. Read it aloud. If it sounds like a robot, join two sentences. If it sounds like a teacher, take out the cheer.

**How to stay adult at grade 4**

| Childish | Adult and simple |
|---|---|
| Explains the obvious | Trusts the reader, and explains only what is new |
| "Yay! All done!" | "Saved." or nothing |
| "Oops! Something went wrong" | "We can't open this file. Try an EPUB or a PDF." |
| "It's super easy!" | Say the step |
| Drops hard facts | Keeps the fact in small words: "You can't undo this." |
| Every sentence is four words | Mixes 4-word and 12-word sentences |

The *words* are simple. The *thought* is not. Be exact about money, loss, privacy and time.

**Reading-app examples** (mine; FK by the same method. Check each fact against the build before use):

| Before | After | FK |
|---|---|---|
| Your privacy is important to us. All imported documents are stored locally and are never transmitted to external servers. | Your books stay on this phone. We do not send them to anyone. | 9.9 → 0.6 |
| Are you sure you want to delete this item? This action is irreversible and will permanently remove the associated annotations. | Remove this book? Your notes and highlights will go too. You can't undo this. | 10.7 → 0.6 |
| Unable to import document. The selected file format is not currently supported. | We can't open this file. Try an EPUB or a PDF. | 10.4 → 2.6 |
| Experience a seamless, distraction-free reading environment with powerful customization options designed to enhance comprehension. | A quiet place to read. Add your own books. Pick the font and size you like. | 21.1 → −1.0 |

A score below 2 is not better than 4. It mostly shows that the text is short. Stop once it is clear.

**Swaps for reading-app words** (mine; test with readers): annotations → notes; import → add; document → book, or file when it is not a book; device → phone (or "phone or tablet"); narration → "Listen" on the button; typeface → font; preferences → settings; terminate → stop. **Keep** settings, highlight, chapter, font and bookmark. They are off the grade 4 list but are the normal names, and replacing them would confuse people.

**Check routine (about 10 minutes per release)**
1. Join all sentences of the same type (errors, settings notes, store text) into one file of 100+ words. Leave out labels.
2. Score it. Above 6: find the longest sentences and longest words first.
3. List words not on the Dale–Chall list. Keep, swap or explain each one.
4. Check labels by eye: everyday word? verb? same term everywhere?
5. Ask one person outside the team: "Tell me what this means. What would you do?"

**Where plain rules clash**
- *Shorter versus clearer:* "Access is denied" is longer than "Access denied" but clearer (section 7). Choose clear.
- *Phrasal verbs:* "set up" and "carry out" are easy for native speakers but can be hard for learners. Prefer one plain verb.
- *Scores versus meaning:* never cut "not", "only" or a condition to lower a grade.

### Gaps
- No published guide found sets *grade 4* for app copy. The nearest is NHS at reading age 9–11.
- No study found compares grade 4 with grade 6–8 text in an app.
- GOV.UK's own wording, the full CDC list and the Plain English Campaign list were not read directly.

## 2. Voice and tone: how are guides built, and what makes one usable?

### Takeaway
Voice stays constant and tone moves with the reader's situation. Usable guides turn each trait into decisions (words, sentence length, punctuation, where humour stops) and show rewrites. The voice chart is the most practical format for a tiny team because it settles arguments between two acceptable lines.

### Cited Findings

**Definitions**
- Mailchimp: "You have the same voice all the time, but your tone changes." Tone depends on the reader's emotional state. [read] — [Mailchimp style guide source](https://github.com/mailchimp/content-style-guide/blob/master/02-voice-and-tone.html.md)
- 18F: voice is the constant personality and tone is the "emotional context of a piece". It warns that writing a voice before settling your values "can be dangerous". If stuck, ask how you would talk to a friend in the same situation. [read] — [18F content guide source](https://github.com/18F/content-guide/blob/18f-pages/_pages/our-style/voice-and-tone.md)

**Mailchimp: traits with reasons and limits**
- Four traits: plainspoken, genuine, translators, dry humour. Each has a boundary, e.g. "weird but not inappropriate, smart but not snobbish". [read] — [Mailchimp](https://github.com/mailchimp/content-style-guide/blob/master/02-voice-and-tone.html.md)
- It states what wins: "it's always more important to be clear than entertaining", and "If you're unsure, keep a straight face." [read] — [same](https://github.com/mailchimp/content-style-guide/blob/master/02-voice-and-tone.html.md)
- It rejects "fluffy metaphors and cheap plays to emotion", which suits a restrained product. [read] — [same](https://github.com/mailchimp/content-style-guide/blob/master/02-voice-and-tone.html.md)

**NN/g: four tone dimensions**
- Funny–serious, formal–casual, respectful–irreverent, enthusiastic–matter-of-fact, each a 3-point scale with a neutral middle. [excerpt] — [NN/g](https://www.nngroup.com/articles/tone-of-voice-dimensions/)
- NN/g keeps one error message constant and changes only the tone. The formal version begins "We apologize, but we are experiencing a problem". Casual adds "we're" and "sorry"; enthusiastic adds "Oops!". [excerpt] — [NN/g](https://www.nngroup.com/articles/tone-of-voice-dimensions/)
- Its follow-up study (4 pairs, 8 samples) found that tone affects perceived friendliness, trust and desirability. With two samples per industry, it warns against comparing industries. [excerpt] — [NN/g](https://www.nngroup.com/articles/tone-voice-users/)
- Secondary sources say trust explained about 52% of desirability and friendliness added about 8%, and that a playful insurance sample seemed friendlier but less trustworthy. **Not confirmed in NN/g's own text.** [excerpt] — [Marketful](https://marketful.com/brand-voice), attributed to [NN/g](https://www.nngroup.com/articles/tone-voice-users/)

**Podmajersky: the voice chart**
- Each product principle is a column. Six rows say how it appears in **concepts, vocabulary, verbosity, grammar, punctuation, capitalization**. [excerpt] — [book excerpt](https://lmu.pressbooks.pub/app/uploads/sites/33/2025/06/Podmajersky-Voice.pdf); applied by [VTEX](https://uxwriting.vtex.com/docs/principles/voice-chart/)
- Its purpose is decisions: when several good options exist, it makes choosing easier and keeps several writers aligned. [excerpt] — [book excerpt](https://lmu.pressbooks.pub/app/uploads/sites/33/2025/06/Podmajersky-Voice.pdf)
- The vocabulary row holds only words that support or undermine a principle. [excerpt] — [same](https://lmu.pressbooks.pub/app/uploads/sites/33/2025/06/Podmajersky-Voice.pdf)
- A [2nd edition](https://www.oreilly.com/library/view/strategic-writing-for/9781098174323/) exists. [excerpt]

**Monzo (secondary reports only)**
- Three principles: straightforward kindness, everyday magic, warm wit. Commentators praise that each says where it applies. [excerpt] — [Growigami](https://growigami.com/blog/brand-voice-examples)
- Reported rewrite: "This bug will be fixed in the next update" → "We'll fix this bug in the next update." [excerpt] — [Slab copy of the guide](https://slab.com/library/templates/monzo-tone-of-voice/)
- Reported self-test: read it aloud and check that you would say it face to face. Humour suits a yearly recap, not a fee notice. [excerpt] — [Slab](https://slab.com/library/templates/monzo-tone-of-voice/), [Growigami](https://growigami.com/blog/brand-voice-examples)

**NHS: voice as phrasing rules (a strong model for a calm product)**
- "Neutral and factual… authoritative, but also calm and reassuring." Then it says how: use "you"; say "talk to your doctor about…", not "your doctor will tell you about…"; avoid "should" because it can sound patronising. [read] — [NHS voice and tone](https://github.com/nhsuk/nhsuk-service-manual/blob/main/app/views/content/voice-and-tone.njk)

**Why adjective lists fail**
- Practitioners argue that "friendly" describes how finished text feels, not what to do, and some writers read it as permission for exclamation marks. They recommend "this, not that" pairs and real rewrites. Vendor opinion, not evidence. [excerpt] — [Workflow Amigos](https://workflowamigos.com/blog/why-most-corporate-tone-of-voice-documents-fail-when-writing-content), [Frontify](https://www.frontify.com/en/guide/brand-voice)

### Inferences
**A voice guide is usable if:**
1. two people using it separately would reject the same line;
2. every trait has a limit and a before/after from the real product;
3. it says what wins when traits clash (clarity first);
4. it covers hard moments: errors, removal, permissions, payment;
5. it fits on one or two pages.

**Starter voice chart for a quiet reading app** (my illustration; replace the principles with the team's own):

| | Restraint | Privacy | Respect |
|---|---|---|---|
| Concepts | The book matters more than the app | What stays on the phone, what leaves, and when | The reader is capable and busy reading |
| Vocabulary | Use: book, page, open, keep. Avoid: journey, unlock, seamless | Use exact facts: "on this phone". Avoid "your privacy matters" | Avoid: simply, just, easy, oops |
| Verbosity | Fewest words that answer the question; silence is an option | Spend extra words here | Extra words only when something can be lost |
| Grammar | Short present-tense statements, about grade 4 | Active, and name who acts | "You" for the reader; verbs on buttons |
| Punctuation | No exclamation marks | Full stops on full sentences | No teasing "…" |
| Capitalization | Sentence case | Sentence case | Sentence case |

**Three tone settings are enough:** *neutral* (settings, labels), *careful* (errors, removal, permissions), *slightly warm* (first open, store page).

### Gaps
- Monzo's page, NN/g's full studies and GOV.UK's tone guidance were not read directly.
- No controlled evidence found that voice charts improve quality or consistency.

## 3. Editing: what passes do skilled writers make, and where is the advice disputed?

### Takeaway
Good editors separate concerns: meaning first, then who does what, order, cuts, proof, sound and mechanics. Classic rules work best as *questions to ask*. The passive rule is the most disputed: linguists show that critics often misidentify passives, and Williams treats the passive as right when it keeps the topic consistent.

### Cited Findings

**Orwell (1946)**
- Six rules in summary: no stale metaphors; short words; cut what can be cut; active over passive; everyday English over jargon; break any rule rather than write something barbarous. [excerpt] — [Orwell Foundation](https://www.orwellfoundation.com/the-orwell-foundation/orwell/essays-and-other-works/politics-and-the-english-language/), [Duke](https://sites.duke.edu/scientificwriting/orwells-6-rules/)
- A careful writer asks at least four questions of every sentence, starting with what he is trying to say and which words will express it. [excerpt] — [full text](https://orwell.ru/library/essays/politics/english/e_polit)
- "Verbal false limbs" pad out simple verbs: "render inoperative", "give rise to". [excerpt] — [text](https://www.panarchy.org/orwell/language.1946.html)
- His best-known before/after sets a plain verse from Ecclesiastes against an invented bureaucratic version. [excerpt; passage not read] — [Wikipedia](https://en.wikipedia.org/wiki/Politics_and_the_English_Language)

**Strunk (1918)**
- "Omit needless words": "the question as to whether" → "whether"; "he is a man who" → "he"; "owing to the fact that" → "since" or "because". [excerpt] — [Project Gutenberg](https://www.gutenberg.org/files/37134/37134-h/37134-h.htm)

**Zinsser**
- **Bracket pass:** bracket every part not doing useful work, then judge each one. [excerpt] — [Georgia Tech excerpt](http://sites.gatech.edu/higinbotham/wp-content/uploads/sites/359/2016/06/Zinsser.pdf)
- "At this point in time" → "now". He calls "experiencing" one of the worst clutterers. [excerpt] — [same](http://sites.gatech.edu/higinbotham/wp-content/uploads/sites/359/2016/06/Zinsser.pdf)
- **Read aloud last:** after several rewrites he is "always amazed at how much clutter can still be cut". [excerpt] — [Poynter](https://www.poynter.org/reporting-editing/2012/why-william-zinssers-writing-book-is-still-number-one/)
- "Most drafts can be cut 50%" appeared only in a [secondary summary](https://datadailey.com/on-writing-well-by-william-zinsser-summary/). Do not quote it as Zinsser without checking.

**Williams (and Bizup), Style**
- Make the main characters the subjects and their actions the verbs. Mark characters, actions and nouns made from verbs, then turn those nouns back into verbs. [excerpt] — [Lesson 2 excerpt](https://musicsocialexperience.voices.wooster.edu/wp-content/uploads/sites/211/2019/02/Williams-and-Bizup-Style-Lesson-2.pdf)
- "our analysis of the company's performance" → "we analyzed how the company performed". [excerpt] — [review](https://grammarteaching.wordpress.com/2012/04/13/review-of-style-lessons-in-clarity-and-grace-by-joseph-williams/)
- Put known information first and new information last. The passive is often better when it does this. [excerpt] — [Ten Principles PDF](https://www.clc.hcmus.edu.vn/wp-content/uploads/2015/11/Style_-_Joseph_M._Williams_Joseph_Bizup.pdf), [NYSBA](https://nysba.org/thoughts-on-legal-writing-from-the-greatest-of-them-all-joseph-m-williams-part-i/)

**US plain language guidelines** (more examples in section 1)
- "New regulations were proposed." → "We proposed new regulations." The guide accepts the passive when it does not matter who acts. [read] — [active voice](https://github.com/GSA/plainlanguage.gov/blob/main/_pages/guidelines/conversational/use-active-voice.md)
- Noun strings: "Draft laboratory animal rights protection regulations" → "Draft regulations to protect the rights of laboratory animals". [read] — [noun strings](https://github.com/GSA/plainlanguage.gov/blob/main/_pages/guidelines/words/avoid-noun-strings.md)

**Copyhackers' seven sweeps (Joanna Wiebe)**
- 1 clarity, 2 voice and tone, 3 so what, 4 prove it, 5 specificity, 6 heightened emotion, 7 zero risk. [excerpt] — [summary](https://kushagraoberoi.medium.com/the-7-sweeps-of-copy-editing-3f0adbe88317)
- Each sweep looks for one thing, then you re-check the earlier ones. [excerpt] — [Copyhackers](https://copyhackers.com/the-zero-risk-sweep/)
- "So what": answer it after each line, or delete the line. "Prove it": support must come from outside your own copy. [excerpt] — [summary](https://kushagraoberoi.medium.com/the-7-sweeps-of-copy-editing-3f0adbe88317)

**Microsoft's final review (easy to run alone)**
- Re-read the brief. Ask someone "completely removed from the work"; if something trips them up, remove it "no matter how much you like it". Read aloud forwards, then backwards by sentence. Read only headings, then only first sentences. Try removing things. Leave it for a day. [read] — [final publishing review](https://github.com/MicrosoftDocs/microsoft-style-guide/blob/main/styleguide/final-publishing-review.md)

**Criticism of the passive rule**
- Pullum: of Strunk and White's four "Use the active voice" examples, only one is correctly identified as passive. [excerpt] — [Chronicle, 2009](https://www.chronicle.com/article/50-years-of-stupid-grammar-advice/)
- Rebuttal: the book does not ban the passive; it calls it "frequently convenient and sometimes necessary". [excerpt] — [Maurer](https://briantmaurer.wordpress.com/2009/04/14/50-years-of-stupid-grammar-advice-a-rebuttal/)
- Pullum (2014): the usual charges are baseless, and critics often cannot tell passive from active. [excerpt] — [Fear and Loathing of the English Passive](https://www.lel.ed.ac.uk/~gpullum/passive_loathing.html)
- He counts Orwell's own essay at about 20% passive against about 13% in typical prose. Sources differ on whether 13% was the *average* or the *highest* figure in the underlying studies. [excerpt] — [paper](https://www.lel.ed.ac.uk/~gpullum/passive_loathing.pdf) vs [Language Log](http://itre.cis.upenn.edu/~myl/languagelog/archives/003414.html)

### Inferences
**A better question than "is it passive?"** Does the reader need to know who did this? Does the sentence start with the thing they are looking at?
- "Book removed" is fine. The reader did it and cares about the book.
- "Your data may be shared" is not. Who shares it, and with whom?

**A seven-pass edit for one person** (my synthesis). Do one pass at a time. Go back to pass 1 if the meaning changes.
1. **Job.** "After reading this, the person can ___." No answer? Delete the line.
2. **Truth.** Check each claim against the current build.
3. **Who does what.** Find the person and the real verb.
4. **Order.** Known before new. Main point first.
5. **Cut and simplify.** Bracket pass, then the grade 4 steps in section 1. Stop when a cut would remove a fact or condition.
6. **Specific.** Replace adjectives with a fact, number, name or limit, or delete them.
7. **Sound and system.** Read aloud, check the voice chart and term list, then view it on the real screen with large text.

**Seven sweeps for a restrained product:** keep 1–5. Change "heightened emotion" to "does this respect how the reader feels now?" Change "zero risk" to "is the real worry answered honestly?"

### Gaps
- Strunk's full table, Williams's exceptions and Copyhackers' own before/after pairs were not read.
- No experiment found shows that multi-pass editing beats one careful edit.

## 4. Common failures, and patterns readers associate with machine-written text

### Takeaway
The documented patterns (inflated importance, "-ing" phrases tacked on, "not X but Y", threes, vague sources, stock words) are worth removing because they are weak writing. They are poor proof of who wrote something: they occur in human prose, change between model generations, and do badly as automatic detectors.

### Cited Findings

**General failures**
- Hype: Mailchimp says its readers' world is already "muddled by hyperbolic language, upsells, and over-promises". [read] — [Mailchimp](https://github.com/mailchimp/content-style-guide/blob/master/02-voice-and-tone.html.md)
- Nominalizations often travel with passives and produce "an officious and longwinded style". [read] — [plainlanguage.gov](https://github.com/GSA/plainlanguage.gov/blob/main/_pages/guidelines/words/avoid-hidden-verbs.md)
- Hidden jargon: in US veterans' letter tests every reader called the letter clear, yet several understood "service-connected" differently and would have acted wrongly. [read] — [paraphrase testing](https://github.com/GSA/plainlanguage.gov/blob/main/_pages/guidelines/test/paraphrase-testing.md)
- Changing terms for variety: "Using a different term may cause the reader to wonder if you're referring to the same group." [read] — [consistent terms](https://github.com/GSA/plainlanguage.gov/blob/main/_pages/guidelines/words/use-the-same-terms-consistently.md)
- UI failures one linter package targets: "Something went wrong.", "You entered an invalid date" (blame), "Are you sure?", "No data", "File successfully uploaded", "Saved!", "OK" or "Submit" as buttons. [read] — [Microcopy for Vale](https://github.com/jdkato/microcopy)

**Wikipedia's "Signs of AI writing"** (from an undated GitHub copy; the live page changes often)
- "This list is descriptive, not prescriptive; it consists of observations, not rules." It is "not a ban on certain words, phrases, or punctuation" and is "specific to Wikipedia". [read, copy] — [GitHub copy](https://github.com/softaworks/agent-toolkit/blob/main/skills/writing-clearly-and-concisely/signs-of-ai-writing.md); [live page](https://en.wikipedia.org/wiki/Wikipedia:Signs_of_AI_writing)
- Patterns most relevant to product copy [read, copy] — [GitHub copy](https://github.com/softaworks/agent-toolkit/blob/main/skills/writing-clearly-and-concisely/signs-of-ai-writing.md):
  - **Inflated importance:** "stands as", "a testament to", "plays a vital role"
  - **Superficial analysis:** an "-ing" phrase on the end ("…ensuring", "…highlighting")
  - **Promotional tone:** "groundbreaking", "nestled", "boasts a"
  - **Negative parallelism:** "not only… but…", "it's not just…, it's…"
  - **Outlines of negatives:** "no…, no…, just…"
  - **Rule of three**, **false ranges** ("from X to Y" with no scale), **vague sources** ("industry reports")
  - **Synonym cycling**, title-case headings, excess bold, emoji, formulaic em dashes
  - **Words:** crucial, delve (pre-2025), enhance, fostering, intricate, landscape, leveraging, robust, seamless, streamline, tapestry, underscore, vibrant, vital
- Weak evidence on its own, says the page: perfect grammar, "bland" prose, fancy words, connecting words. [read, copy] — [same](https://github.com/softaworks/agent-toolkit/blob/main/skills/writing-clearly-and-concisely/signs-of-ai-writing.md)
- "Please do not merely treat these signs as the problems to be fixed." The deeper problems can remain in polished text. [read, copy] — [same](https://github.com/softaworks/agent-toolkit/blob/main/skills/writing-clearly-and-concisely/signs-of-ai-writing.md)
- Signs age. A talk-page comment says the em dash was moved to a "historical indicator" because it is no longer common enough in recent output. [excerpt] — [talk page](https://en.wikipedia.org/wiki/Wikipedia_talk:Signs_of_AI_writing)

**Peer-reviewed evidence**
- Kobak et al. (*Science Advances*, July 2025): in more than 15 million PubMed abstracts, excess style words imply **at least 13.5%** of 2024 abstracts were processed with LLMs. This describes a *population*, not any one text. [excerpt] — [paper](https://www.science.org/doi/10.1126/sciadv.adt3813). The authors publish all 900 excess words for 2013–2024. [read] — [data](https://github.com/berenslab/llm-excess-vocab)
- Reinhart et al. (*PNAS*, Feb 2025): GPT-4o used present participial clauses at about **5.3×** the human rate and nominalizations at 2.1×. [excerpt] — [arXiv](https://arxiv.org/html/2410.16107), [PNAS](https://www.pnas.org/doi/10.1073/pnas.2422455122)
- GPT-4o used the *agentless passive* at about half the human rate, so the passive is not a reliable sign. [excerpt] — [TechXplore](https://techxplore.com/news/2025-02-differences-human-ai-generated-text.html)
- Cause: Juzek and Ward found mixed evidence that human-feedback training drives word overuse. Their follow-up on a Llama model argues it could be a primary source. [excerpt] — [COLING 2025](https://aclanthology.org/2025.coling-main.426/), [follow-up](https://arxiv.org/pdf/2508.01930)

**Limits as detectors**
- Liang et al. (*Patterns*, 2023): detectors "frequently misclassify" non-native English writing, flagging more than half of 91 TOEFL essays. The likely cause is limited word variety, so **deliberately simple copy may also be flagged** (that last step is my inference). [excerpt] — [PubMed](https://pubmed.ncbi.nlm.nih.gov/37521038/), [full text](https://europepmc.org/articles/pmc10382961?pdf=render)
- Five annotators who often use LLMs scored 92.7% true positives and 3.3% false positives over 300 articles, using originality and tone as well as words. A small, pre-screened group. [excerpt] — [Russell et al., ACL 2025](https://aclanthology.org/2025.acl-long.267/)
- A public "AI writing" rule set for Vale tested itself on 378 human and 530 machine texts. At least one alert: *warning* level **8.7% human vs 8.5% machine**; *suggestion* level 17.7% vs 26.2%; *error* level 0.3% vs 1.1%. Its machine texts are from 2023 or earlier, so the project says this shows little about current models. [read] — [avoid-ai-writing](https://github.com/conorbronsdon/avoid-ai-writing/tree/main/vale)

### Inferences
- Use the list as an **editing prompt, never a verdict**. Ask "does this phrase carry a fact?", not "did a machine write this?"
- Do not ban ordinary tools. One useful list of three is fine. Three in a row is a habit.
- Riskiest formulas for a quiet app: "not just a reader, it's…" and "No ads. No tracking. Just reading." The second may be true, but it is a known formula. State it plainly: "There are no ads. We do not track you." (Only if true.)
- Quick repairs (mine): "Seamlessly pick up where you left off" → "Opens at your last page". "Enhance your reading experience with powerful customization" → "Change the font, size and spacing".

### Gaps
- The live Wikipedia page was not readable, so its current list is unverified.
- The often-quoted 61% false-positive figure for Liang et al. was not confirmed. "More than half" was.
- No study found on how *app users* react to these patterns.

## 5. Testing copy with few users

### Takeaway
Best value for one or two people: ask 5–9 people what the text means and what they would do next, and watch 3–5 people use the real screen. Highlighter tests find trouble spots. Five-second tests only check first impressions. "Which do you prefer?" should never decide on its own.

### Cited Findings

| Method | Described by | How many | What it can tell you | What it cannot |
|---|---|---|---|---|
| **Paraphrase** | [US guidelines](https://github.com/GSA/plainlanguage.gov/blob/main/_pages/guidelines/test/paraphrase-testing.md) [read] | **6–9** interviews | What people think it means and would do | Whether they can find it; how common a problem is |
| **Usability test with real text** | [US guidelines](https://github.com/GSA/plainlanguage.gov/blob/main/_pages/guidelines/test/usability-testing.md) [read]; [NN/g](https://www.nngroup.com/articles/how-many-test-users/), [GOV.UK](https://www.gov.uk/service-manual/user-research/plan-user-research-for-your-service) [excerpt] | **3**; **5**; **4–8** | Whether words work during a task | Statistics |
| **Highlighter** | [18F](https://github.com/18F/guides/blob/main/content/methods/validate/content-highlighter-testing.md) [read]; often credited to Pete Gale, 2014 ([secondary](https://medium.com/usabilitygeek/testing-content-and-user-research-45b004cfff7e)) | None given; 1–2 hours per test | Which phrases feel clear or confusing | Real understanding: people can mark a misread phrase as clear |
| **Cloze** | [NN/g](https://www.nngroup.com/articles/cloze-test-reading-comprehension/) [excerpt] | Not found | Whether a passage suits its audience | Labels and very short text |
| **Five-second** | [UXR Methods](https://uxrmethods.org/methods/five-second-test/) [excerpt] | 5–10, per secondary reports of Lyssna | What is noticed or recalled first | Why, or whether tasks succeed |
| **A/B test** | [US guidelines](https://github.com/GSA/plainlanguage.gov/blob/main/_pages/guidelines/test/controlled-comparative-studies.md) [read] | Large; its example mails 700 + 700 | Which version performs | "it won't tell you why" |

**Details worth copying**
- **Paraphrase:** stop at set points, ask for the meaning in their own words, write those words down, do not correct them. Ask "What would you do if you got this?" Avoid yes/no questions. Ask what might confuse *other* people, since some will not admit their own confusion. [read] — [paraphrase testing](https://github.com/GSA/plainlanguage.gov/blob/main/_pages/guidelines/test/paraphrase-testing.md)
- **Why "is this clear?" fails:** "You will receive the new check shortly" was understood, yet most readers said they would phone. Giving an approximate date fixed it. [read] — [same](https://github.com/GSA/plainlanguage.gov/blob/main/_pages/guidelines/test/paraphrase-testing.md)
- **Small wording matters:** "People of Color Get Skin Cancer, Too" was read as only for African-Americans. After the title became "Anyone Can Get Skin Cancer", all readers said it was for them. [read] — [usability testing](https://github.com/GSA/plainlanguage.gov/blob/main/_pages/guidelines/test/usability-testing.md)
- **Recruiting:** three friends or colleagues who roughly match the audience, not from your own team, about an hour each. Plan at least two rounds. [read] — [usability testing](https://github.com/GSA/plainlanguage.gov/blob/main/_pages/guidelines/test/usability-testing.md), [test your assumptions](https://github.com/GSA/plainlanguage.gov/blob/main/_pages/guidelines/test/index.md)
- **Cloze:** blank every 6th word. An average of 60% or more correct suggests the text is reasonably clear for that audience. [excerpt] — [NN/g](https://www.nngroup.com/articles/cloze-test-reading-comprehension/)
- **Highlighter:** two colours, then *discuss why*. "Confident / less confident" can replace "clear / confusing". [read] — [18F](https://github.com/18F/guides/blob/main/content/methods/validate/content-highlighter-testing.md)
- **Five-second limits:** results shift with page complexity and working memory. [excerpt] — [2023 study](https://www.tandfonline.com/doi/full/10.1080/0144929X.2023.2272747). Another study found five seconds too short to identify all of a site's aims. [excerpt] — [Gronier 2016](https://www.guillaumegronier.com/resources/2016_JUS_Gronier.pdf)
- **Numbers:** NN/g suggests 5 users for qualitative studies and at least 20 for quantitative. [excerpt] — [NN/g](https://www.nngroup.com/articles/how-many-test-users/)

**Preference versus behaviour**
- Nielsen (2001): watch what people do; do not trust what they say they do or will do. Memory, rationalising and social pressure distort reports. [excerpt] — [NN/g](https://www.nngroup.com/articles/first-rule-of-usability-dont-listen-to-users/)
- NHS: "How they behave will tell you more than what they say. But note what users say too." It also suggests reading questions aloud from a script. [read] — [NHS](https://github.com/nhsuk/nhsuk-service-manual/blob/main/app/views/content/how-to-write-good-questions-for-forms/test-your-questions.njk)

### Inferences
**Which method for which text**
- Button or setting: "What do you think happens if you tap this?" Then let them tap.
- Error, removal or permission: paraphrase, then "What would you do now? What would happen to your book?"
- Privacy text: paraphrase plus highlighter (confident / less confident).
- Store first line: five seconds, then "What is this? Who is it for?"

**A 20-minute script for five people:** (1) five seconds on the first screen, then "What is this?"; (2) two real tasks, thinking aloud; (3) paraphrase three risky messages; (4) last, show two versions and ask *why* one is clearer. Fix anything that misleads even one person about losing data, money or privacy. For small issues, wait for a pattern.

**What five people cannot tell you:** percentages, small differences, or behaviour over months. Do not write "80% preferred B" when it was 4 of 5.

**A private app** should not add tracking just to A/B test copy. Its traffic would probably be too small for a clear result. Use sessions, support emails and store reviews.

### Gaps
- No authoritative participant number found for highlighter, cloze or five-second tests.
- Pete Gale's original post was not retrieved.
- Nothing found tests these methods on short mobile strings.

## 6. Content-first design, variants, critique, terms and string governance

### Takeaway
Write the exchange before the screen, draft several versions before asking for feedback, critique against a stated goal, and keep one term list. Two people can enforce most of this with strings in one place, a pull-request habit and an offline linter with a few rules.

### Cited Findings

**Conversation-first**
- Podmajersky's "Conversation for Content-First Design" starts from a conversation, before diagrams or screens. [excerpt] — [O'Reilly, chapter 3](https://www.oreilly.com/library/view/strategic-writing-for/9781492049388/stwux_ch03.xhtml)
- Erika Hall treats conversation as the model for human-centred design. [excerpt] — [A List Apart](https://alistapart.com/article/conversational-design/)
- GOV.UK's early practice: start with little or no help text, see where people struggle, then add text. A good restraint principle. [excerpt] — [GDS blog, 2014](https://gds.blog.gov.uk/2014/11/14/create-a-better-user-experience-by-changing-the-way-you-write/)

**Many variants**
- Ogilvy, 1955 letter: "I try to write 20 alternative headlines for every advertisement," and he asked colleagues before choosing. A habit, not a measured result. [excerpt] — [reprint](https://jonlowder.com/2012/01/31/ogilvy-on-copywriting/)
- Upworthy's "25 headlines" rule is repeated by [blogs](https://ventureharbour.com/writing-great-headlines/); no primary source found. [excerpt]
- Closest controlled evidence: Dow et al. (2010), 33 people designing web banner ads. Those who made several versions *before* feedback produced higher-rated, more varied ads. Small sample; ads, not UI text. [excerpt] — [Stanford PDF](https://hci.stanford.edu/publications/2010/parallel-prototyping/ParallelPrototyping2010-final.pdf)

**Content critique**
- Rules one team credits to Sarah Richards's *Content Design*: discuss the content, not the person; constructive criticism only; no one has to defend a decision. [excerpt] — [Farewill](https://medium.com/farewill/design-crits-how-we-make-better-products-by-sharing-openly-6d03d35bf32)
- Say what feedback you want. Note comments but do not edit in the session. The author decides. [excerpt] — [Scottish Government](https://blogs.gov.scot/digital/2019/12/04/5-things-i-learned-from-my-first-content-crit/), [Scroll](https://www.scroll.co.uk/scroll-blog/content-design-crits)

**Terms**
- "Use one word for a concept, and use it consistently." [read] — [Microsoft](https://github.com/MicrosoftDocs/microsoft-style-guide/blob/main/styleguide/global-communications/writing-tips.md)
- Do not give ordinary words new meanings (*graveyard* for *archive*). [read] — [Microsoft](https://github.com/MicrosoftDocs/microsoft-style-guide/blob/main/styleguide/word-choice/dont-use-common-words-in-new-ways.md)
- Mailchimp keeps a short list of fixed spellings ("log in" verb, "login" noun) and "words to use carefully". [read] — [word list](https://github.com/mailchimp/content-style-guide/blob/master/16-word-list.html.md)

**Vale**
- Open-source (MIT) prose linter for the command line, editor or CI. Runs "entirely offline": "no account, no upload". It enforces *your* style and "doesn't ship opinions of its own". [read] — [README](https://github.com/vale-cli/vale)
- Rules are small YAML files with a swap list, a message and a level (suggestion, warning, error). Vocabulary files list accepted and rejected terms. [read] — [README](https://github.com/vale-cli/vale), [vocabulary docs](https://docs.vale.sh/keys/vocabularies)
- Packages listed in December 2026 include **Microcopy** (UI text), **PlainLanguage**, **Readability**, **GlobalEnglish**, **NHS**, **Microsoft**, **Google** and **alex**. [read] — [library](https://github.com/vale-cli/packages/blob/master/library.json)
- Microcopy reads **JSON or YAML** locale files. It cannot check whether a label fits its button, whether a title and its buttons agree, or whether an error appears at the right moment. [read] — [Microcopy](https://github.com/jdkato/microcopy)
- **Limits for this kind of app:** Vale's data reader handles JSON, TOML and YAML, not Android XML ([view.go](https://github.com/vale-cli/vale/blob/v3/internal/core/view.go)). For Kotlin it extracts *comments*, not text strings ([kt.go](https://github.com/vale-cli/vale/blob/v3/internal/lint/code/kt.go)). [read; custom Kotlin views not tested]

**String review in code**
- At one company a content designer edits locale files and opens pull requests; an engineer approves. One key updates every place it appears. [excerpt] — [Justworks](https://www.justworks.com/tech-blog/the-content-designer-who-opened-a-pull-request)
- Android guides advise a comment directly above any string whose meaning depends on context, and `<xliff:g>` with an explanatory `id` around placeholders. Check that the translation tool shows comments. [excerpt] — [Localazy](https://localazy.com/docs/android/how-to-provide-comments-for-strings), [Phrase](https://phrase.com/blog/posts/best-practices-for-android-localization-revisited-and-expanded/)

### Inferences
**Current state of this app (checked locally):** there are no `strings*.xml` files. UI text sits directly in Kotlin under `motion/src/commonMain/kotlin/milton/` (a rough search finds about 97 lines with multi-word text, excluding samples; an estimate, not an inventory). Off-the-shelf linters will not see it, and nobody can review the wording in one place.

**Light governance for one or two people**
1. Make a string inventory once: screen, text, trigger, tone.
2. Keep strings in one place. Resource files are the durable option; one Kotlin strings object is a cheaper first step. A small script can export either to JSON for scoring and linting.
3. Keep a term list of about 20 rows: term, meaning, do not use. Decide early: book / file / document; collection / shelf; remove / delete; narration / listening / audio.
4. In each pull request that changes text, show old → new, the reason and a screenshot.
5. Lint only mechanical things: banned words, swap list, sentences over 20 words, exclamation marks, "successfully", title case. Start at *suggestion*; move to *error* only when a rule stays quiet on good text.
6. Each release, read the whole inventory aloud. Inconsistency shows up in lists, not single screens.

**Solo critique:** wait a day, then review it as if someone else wrote it. With two people: 15 minutes, silent reading first, comments phrased as "I read this as…".

**How many variants:** 5–10 for key lines (store first line, permissions, removal), 2–3 for ordinary lines, one for standard labels such as "Cancel". Vary the *idea*, not just the words. Always include "say nothing".

### Gaps
- Crit rules were not checked against the book. Official Android guidance was not retrieved.
- No published account found of string governance in a one- or two-person team, or of measured gains from prose linting.

## 7. Inclusive language and global English

### Takeaway
Both mostly come down to plain, literal, consistent wording. The real tension: text for translation sometimes needs *more* small words, so stop cutting before the grammar becomes unclear.

### Cited Findings

**Global English**
- Microsoft: short sentences; keep "that", "who" and articles; no idioms or culture-specific references; no stacks of modifiers; place *only* carefully. [read] — [writing tips](https://github.com/MicrosoftDocs/microsoft-style-guide/blob/main/styleguide/global-communications/writing-tips.md)
- Labels may need a verb: "Access is denied", not "Access denied". "Empty the container" and "The empty container" show how an article removes doubt. [read] — [same](https://github.com/MicrosoftDocs/microsoft-style-guide/blob/main/styleguide/global-communications/writing-tips.md)
- Mailchimp: "don't sacrifice clarity for brevity". Avoid "-ing" forms where possible, double negatives, slang, and words with several meanings: "once" → "after", "since" → "because", "right" → "correct". [read] — [writing for translation](https://github.com/mailchimp/content-style-guide/blob/master/13-writing-for-translation.html.md)
- Informal tone may offend in some cultures, and some languages force a formal or informal "you". [read] — [same](https://github.com/mailchimp/content-style-guide/blob/master/13-writing-for-translation.html.md)
- UK Home Office work found people with limited English struggled with "deadline", "get in touch", "partner" and "dependant". So simple-looking words still need testing. [excerpt] — [WiredGov](https://wired-gov.net/wg/news.nsf/articles/Designing+content+for+people+with+limited+English+18092024091000?open=)

**Inclusive language**
- Write to "you". Otherwise use plurals, roles or singular "they", not "he/she". [read] — [Microsoft bias-free communication](https://github.com/MicrosoftDocs/microsoft-style-guide/blob/main/styleguide/bias-free-communication.md)
- Avoid loaded technical terms: hang → stop responding; master/slave → master/subordinate. [read; page dated 2019, and terms keep changing] — [same](https://github.com/MicrosoftDocs/microsoft-style-guide/blob/main/styleguide/bias-free-communication.md)
- Mention age, disability or health only when relevant. Avoid "lame", "crazy", "tone deaf", "blind spot". Do not use mothers or older people as shorthand for beginners. [read] — [Mailchimp](https://github.com/mailchimp/content-style-guide/blob/master/04-writing-about-people.html.md), [18F](https://github.com/18F/content-guide/blob/18f-pages/_pages/our-style/inclusive-language.md)
- **Guides disagree:** 18F says avoid describing people as "disabled"; Mailchimp says ask whether the person prefers person-first or identity-first wording. [read] — [18F](https://github.com/18F/content-guide/blob/18f-pages/_pages/our-style/inclusive-language.md) vs [Mailchimp](https://github.com/mailchimp/content-style-guide/blob/master/04-writing-about-people.html.md)
- NHS: "Check with your users how they want to be described and test your content with them." [read] — [NHS](https://github.com/nhsuk/nhsuk-service-manual/blob/main/app/views/content/inclusive-content/index.njk)

### Inferences
- A reading app rarely describes people. Most risk sits in accessibility settings, sample content, metaphors, and "simply", "just" and "easy".
- Name accessibility features by what they do ("Larger text", "Reduce motion"), not by who they are for.
- Do not build sentences from fragments in code ("Removed " + title + " from " + shelf). Use whole sentences with placeholders and proper plurals.

### Gaps
- Several Microsoft source pages carry 2018–2019 dates. Later changes on live guides were not checked.

## 8. Working process and checklist

### Takeaway
A repeatable loop: about an hour for an important line, five minutes for a routine one. The steps are my synthesis of sections 1–7.

### Cited Findings
- Main supporting sources: [NHS how we write](https://github.com/nhsuk/nhsuk-service-manual/blob/main/app/views/content/how-we-write.njk), [voice chart excerpt](https://lmu.pressbooks.pub/app/uploads/sites/33/2025/06/Podmajersky-Voice.pdf), [Microsoft final review](https://github.com/MicrosoftDocs/microsoft-style-guide/blob/main/styleguide/final-publishing-review.md), [paraphrase testing](https://github.com/GSA/plainlanguage.gov/blob/main/_pages/guidelines/test/paraphrase-testing.md), [Vale](https://github.com/vale-cli/vale).

### Inferences
**Process**
1. **Brief (2 min).** Who, where, what just happened, what they need, what is true, what they may fear.
2. **Say it (3 min).** Speak the exchange aloud as two people. Write down the app's side.
3. **Make versions (10 min).** 5–10, including no text.
4. **Edit (15 min).** The seven passes in section 3, with the grade 4 steps in section 1.
5. **Check (5 min).** Voice chart, term list, swap list, real screen, large text, screen reader.
6. **Second reader (10 min).** "What does this mean? What would you do?"
7. **Test the risky ones.** Batch removal, privacy, permissions, errors and the store opening into one round of 5 people. Re-test after changes.
8. **Record.** Old → new and why. If the choice will come up again, add it to the voice chart or term list.

**Checklist**
- [ ] Does it need to be there?
- [ ] Is it true in this build, every time?
- [ ] One idea per sentence, about 5–12 words?
- [ ] Would a 9- or 10-year-old know each word? If not, is it the normal name?
- [ ] Would an adult feel respected?
- [ ] Is it clear who does what?
- [ ] Is the main point first?
- [ ] Could a fact replace the adjective?
- [ ] Same word for the same thing everywhere?
- [ ] Does it say what will happen, and how to go back?
- [ ] Any stock formula: "not just", "seamless", extra "-ing", automatic threes?
- [ ] Has someone else told me what it means?

**When methods disagree:** what people do > what they say it means > highlights > what they prefer > the team's taste > a score.

**Skip at this size:** AI-detector scores, A/B tests, long brand books, scoring single labels, and 25 versions of a settings label.

### Gaps
- Times, targets in section 1 and the evidence ranking are my judgement, not published figures.
- Worth reading directly later (blocked here): NN/g's tone and testing articles, Monzo's tone page, Copyhackers' sweeps, the live Wikipedia page, GOV.UK's style guide and CDC Everyday Words.
