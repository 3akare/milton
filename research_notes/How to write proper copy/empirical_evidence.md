# Empirical evidence on what makes written copy work

## Which findings are well supported, and which are weak, contested or debunked?

### Takeaway
Clarity has the best support: common words, untangled sentences, fewer words and scannable layout help people understand and finish tasks. Persuasion tricks mostly show small, context-bound or publication-bias-inflated effects. Even real wording effects are usually too small for a low-traffic app to detect with an A/B test.

### Cited Findings

**How the numbers were checked (read first).** The session's network settings blocked the original paper sites I tried (PMC, nature.com, science.org, arxiv.org, nngroup.com, gwern.net, academic.oup.com and others). I could not open any full paper. Numbers came from searches restricted, where possible, to the originals' own domains; these return text extracted from those pages. Tags:
- **[X]** = number or wording quoted from the original's own page or PDF (abstract, body or table) in the search extract.
- **[P]** = the search tool's paraphrase of the original's page. Re-check before quoting precisely.
- **[2]** = secondary source only; original not reached.

No entry means "I read the full paper". Methods, supplements and limitations were mostly not visible.

**Master table**

| Claim | Verdict | Size, sample, conditions | Source |
|---|---|---|---|
| Simpler text helps weak *and* strong readers finish tasks | **Supported, one sponsored study** | 50 users: low-literacy success 46%→82%, high-literacy 68%→93% | [NN/g 2005](https://www.nngroup.com/articles/writing-for-lower-literacy-users/) [X/P] |
| Convoluted structure hurts comprehension and recall | **Well supported** (preregistered; two populations, same materials) | 105 lawyers and 108 laypeople both did better with simplified contracts. Percentages not retrieved | [Martinez et al. 2023, PNAS](https://pmc.ncbi.nlm.nih.gov/articles/PMC10266064/) [X] |
| Experts want complex prose | **Contradicted** in this case | Lawyers rated simplified contracts equally enforceable and better in overall quality | [same](https://www.pnas.org/doi/10.1073/pnas.2302672120) [X] |
| Lowering a grade score raises comprehension | **Not supported by itself** | Five experiments with Navy recruits: score changes did not predict comprehension changes | [Duffy & Kabance 1982](https://eric.ed.gov/?id=ED215330) [X] |
| Concise, scannable, neutral text is more usable than promotional text | **Supported, but old and small** | N=51, five versions of a tourism site: concise +58%, scannable +47%, objective +27%, all three +124% usability | [NN/g 1997](https://www.nngroup.com/articles/concise-scannable-and-objective-how-to-write-for-the-web/) [P for the individual figures] |
| Simpler headlines get more clicks | **Supported but tiny; contested for readability** | r=0.055 (Washington Post, 7,371 tests); r=0.022 (Upworthy, 22,664 tests) | [Shulman et al. 2024](https://pmc.ncbi.nlm.nih.gov/articles/PMC11152133/) [X/P]; readability not supported in [Gligorić et al. 2023](https://pmc.ncbi.nlm.nih.gov/articles/PMC10038272/) [P] |
| Needlessly long words make the author seem less intelligent | **Plausible; no replication found either way** | Experiments 1-3 negative relation; 71 raters in one experiment | [Oppenheimer 2006](https://onlinelibrary.wiley.com/doi/abs/10.1002/acp.1178) [X] |
| Negative words raise headline clicks | **Well supported within one publisher** | +2.3% relative CTR per negative word; −1.0% per positive word | [Robertson et al. 2023](https://pmc.ncbi.nlm.nih.gov/articles/PMC10202797/) [X] |
| Curiosity gaps work | **Contested** | Nine earlier experiments: 3 negative, 2 positive, 4 null | [Aubin Le Quéré & Matias 2025](https://pmc.ncbi.nlm.nih.gov/articles/PMC11704130/) [X] |
| Concrete language helps | **Supported in service talk; conditional in headlines** | +1 SD concreteness: +9% satisfaction, at least +13% spending | [Packard & Berger 2021](https://academic.oup.com/jcr/article-pdf/47/5/787/36105690/ucaa038.pdf) [X] |
| Always say "you" | **Not supported for headlines** | β=0.05, not significant at the study's threshold; negative in a second analysis | [Gligorić 2023](https://pmc.ncbi.nlm.nih.gov/articles/PMC10038272/) [X]; [Banerjee & Urminsky](https://home.uchicago.edu/ourminsky/Banerjee_Urminsky_Headlines.pdf) [P] |
| Risky-choice framing shifts decisions | **Replicates, about half the original size** | d=0.60 vs original 1.13; N=6,271; 36 samples | [Klein et al. 2014](https://econtent.hogrefe.com/doi/10.1027/1864-9335/a000178) [X] |
| Loss-framed messages persuade better than gain-framed | **Debunked as a general rule** | 165 studies: no overall difference. Disease prevention, 93 studies: r=.03 favouring *gain* | [O'Keefe & Jensen](https://jakobdjensen.com/loss-and-gain-framing/) [X, author page] |
| Loss aversion exists | **Supported**, but not a copy finding | mean λ=1.955 [1.820, 2.102]; 607 estimates, 150 articles | [Brown et al. 2024](https://www.aeaweb.org/articles?id=10.1257%2Fjel.20221698) [X] |
| Social norm messages change behaviour | **Weak after bias correction** | 89 randomized trials: small positive effect, gone after correction | [Nature Human Behaviour 2025](https://www.nature.com/articles/s41562-025-02275-6) [X] |
| Scarcity raises purchase intention | **Supported for intention; small in sales tests; null in one realistic test** | d=0.28-0.39 on intention; +2.9% revenue per visitor (vendor data); no effect in Luguri study 2 | [Barton et al. 2022](https://pure.bond.edu.au/ws/files/182976505/Scarcity_tactics_in_marketing.pdf) [X]; [Browne & Jones 2017](https://gwern.net/doc/economics/advertising/2017-browne.pdf) [X]; [Luguri & Strahilevitz 2021](https://academic.oup.com/jla/article/13/1/43/6180579) [X] |
| "Because" plus any reason works | **Weak and routinely overstated** | Small favour .60→.93; large favour .24→.24. Cells of about 15-25 people; failed partial replication | [Langer et al. 1978](https://jamesclear.com/wp-content/uploads/2015/03/copy-machine-study-ellen-langer.pdf) [X]; [Folkes 1985](http://www.communicationcache.com/uploads/1/0/8/8/10887248/mindlessness_or_mindfulness-_a_partial_replication_and_extension_of_langer_blank_and_chanowitz.pdf) [X] |
| Precise numbers persuade more | **Mixed** | Strongest in anchoring and negotiation; see below | [Zhang & Schwarz](https://dornsife.usc.edu/norbert-schwarz/wp-content/uploads/sites/231/2023/11/13_jesp_zhang___schwarz_precise_numbers.pdf) [P] |
| Button wording, colour or shape brings big wins | **Debunked as a typical result** | Colour 0.0%, buttons −0.2%, calls to action −0.3%. A 55% rounded-button lift shrank about 100-fold on retest | [Browne & Jones 2017](https://gwern.net/doc/economics/advertising/2017-browne.pdf) [P]; [Kohavi et al. 2026](https://arxiv.org/abs/2512.24521) [X] |
| Dark patterns raise sign-ups | **Well supported short term** | 11.3% → 25.8% (mild) → 41.9% (aggressive) | [Luguri & Strahilevitz 2021](https://academic.oup.com/jla/article/13/1/43/6180579) [X] |
| Aggressive dark patterns cause backlash | **Supported short term**; long-term cost largely unmeasured | Upset score 3.94 vs 2.96 | [author slides](https://cppa.ca.gov/meetings/materials/20220329_30_day_1_item_2c_strahilevitz.pdf) [P] |
| AI-written text persuades about as well as human text | **Supported on average, very heterogeneous** | g=0.02 [−0.048, 0.093]; 7 studies, N=17,422 | [Meta-analysis 2025](https://www.nature.com/articles/s41598-025-30783-y) [X] |
| Disclosing AI use lowers trust | **Contested** | 13 experiments say yes; other work finds small or no effect | [Schilke & Reimann 2025](https://par.nsf.gov/servlets/purl/10597787) [X]; [NN/g review](https://www.nngroup.com/articles/disclose-ai-paced/) [X] |

### Inferences
- Rank rules for this app by evidence: (1) untangle sentence structure, (2) use common words, (3) cut filler and promotional tone, (4) make text scannable, (5) be specific. Treat persuasion levers as optional and expect little.
- Most high-powered copy evidence measures *headline clicks in 2013-2015 US viral news*. That is a poor stand-in for understanding a settings label, or for deciding to install a reading app.

### Gaps
- No full text was readable. To close this, the environment would need access to at least pmc.ncbi.nlm.nih.gov, arxiv.org, nngroup.com, science.org, nature.com, academic.oup.com and gwern.net.
- I found no experiments on copy inside reading apps, or on copy for small indie Android apps.

## Is "simple, short, around US grade 4" a sound goal?

### Takeaway
Yes, as a writing direction. It matches the UK government target (reading age 9, about US grade 3-4) and is stricter than most US and accessibility advice (grade 6-9). No study found shows grade 4 beats grade 6, a grade score cannot judge a button, and cutting words hurts when it removes the reason, the object or the next step.

### Cited Findings

**What bodies recommend**

| Body | Level | Reason given | Source |
|---|---|---|---|
| UK government practice | Reading age 9, even for specialists | By about 9, people recognise the roughly 5,000 commonest words quickly | [Home Office manual](https://design.homeoffice.gov.uk/accessibility/written-content/readability) [X]; [Oxfordshire summary of GOV.UK guidance](https://schools.oxfordshire.gov.uk/web-design-and-content-guidelines/how-people-read) [2] |
| UK DWP | "Aim for Grade 4 or lower" | Maps a 9-year-old to US grade 3-4 | [DWP manual](https://accessibility-manual.dwp.gov.uk/best-practice/document-structure) [X] |
| WCAG 2.2, criterion 3.1.5 (AAA, the strictest tier) | No harder than lower secondary: 7-9 years of school, names and titles excluded | Otherwise offer a simpler version or extra help | [W3C](https://www.w3.org/WAI/WCAG22/Understanding/reading-level.html) [X] |
| American Medical Association, for patients | About grade 6 | Many patients read below the level of typical materials | [reported in JAMA Netw Open review](https://pmc.ncbi.nlm.nih.gov/articles/PMC8205335/) [2] |
| US NIH | Sources disagree: grade 6, 6-8 or 8 | same | [one version](https://pmc.ncbi.nlm.nih.gov/articles/PMC4139691/) [2]. Do not quote a single NIH figure |
| NN/g | Grade 8 for broad consumers (2005); grade 6-8 in newer advice | Low-literacy study below | [NN/g 2005](https://www.nngroup.com/articles/writing-for-lower-literacy-users/), [NN/g FAQ](https://www.nngroup.com/articles/ux-writing-faqs/) [P] |

- Real materials miss these targets: 2.1% of 2,585 patient handouts from major journals met grade 6, and 8.2% met grade 8 — [20-year analysis](https://pmc.ncbi.nlm.nih.gov/articles/PMC8205335/) [X]

**How well adults read**
- PIAAC 2023, US adults 16-65: **28% at Level 1 or below in literacy**, up from 19% in 2017. Mean score 258, down 12 or 13 points from 271; the international average was 260 — [NCES](https://nces.ed.gov/surveys/piaac/2023/national_results.asp) [X/P]
- Across the OECD, 26% were at Level 1 or below — [OECD US note](https://www.oecd.org/en/publications/survey-of-adults-skills-2023-country-notes_ab4f6b8c-en/united-states_427d6aac-en.html) [X]
- NAAL 2003, US prose literacy: 14% Below Basic, 29% Basic, 44% Intermediate, 13% Proficient — [NCES](https://nces.ed.gov/naal/kf_demographics.asp) [P]. Old; PIAAC is the better current source.
- **Popular claims to avoid:** "The average American reads at 8th grade" and "the average UK reading age is nine". NAAL reports levels, not grades, and I found no primary source for the US claim. The UK one appears on a [government page](https://analysisfunction.civilservice.gov.uk/policy-store/inclusivity-and-accessibility-in-survey-development/) [2] without a source I could verify.

**Do expert and strong readers mind?**
- Rewriting a health site in plainer text raised task success from 46% to 82% for lower-literacy users **and from 68% to 93% for higher-literacy users**. Satisfaction and time improved for both (50 users, double-blind, sponsored by Pfizer) — [NN/g 2005](https://www.nngroup.com/articles/writing-for-lower-literacy-users/) [P]. The rewrite changed layout and structure too, so reading level alone did not cause this.
- Lawyers understood, recalled and preferred simplified contracts (n=105) — [PNAS 2023](https://pmc.ncbi.nlm.nih.gov/articles/PMC10266064/) [X]
- Highly educated professionals also wanted concise, scannable text; what differed was the depth and credibility they needed — [NN/g 2017](https://www.nngroup.com/articles/writing-domain-experts/) [X]
- **Limit:** over-explaining basic terms can tell experts the content is not for them — [NN/g](https://www.nngroup.com/articles/specialized-words-specialized-audience/) [P]
- **Limit:** readers who know a subject well can learn more from text that leaves some gaps, while low-knowledge readers gain from fully connected text — [McNamara et al. 1996](https://www.semanticscholar.org/paper/Are-Good-Texts-Always-Better-Interactions-of-Text-McNamara-Kintsch/370fb17ab2d7a5c5d83903f50975165d06ea2d22) [X]. This concerns study texts, not app messages.

**Do grade formulas work on short strings?**
- Formulas need passages of at least about 100 words for a reliable estimate, and may be less accurate on short questionnaire items — [youth questionnaire study](https://pmc.ncbi.nlm.nih.gov/articles/PMC9367855/) [X]. W3C's advice also samples about 100 words — [W3C](https://www.w3.org/WAI/WCAG22/Understanding/reading-level.html) [X]
- A study of public-health tweets called formulas unreliable for short online content — [PMC12919665](https://pmc.ncbi.nlm.nih.gov/articles/PMC12919665/) [P]
- **My demonstration** with the standard Flesch-Kincaid grade formula (0.39 × words per sentence + 11.8 × syllables per word − 15.59; syllables counted by hand):

| String | Score | What it shows |
|---|---|---|
| Save | −3.4 | Below any real grade |
| Open | 8.4 | Same difficulty as "Save", 12 grades apart |
| Continue reading | 14.7 | "College level", yet perfectly clear |
| Annotations | 32.0 | Impossible grade, though "Notes" is indeed better |
| Sync the hash to the log. | −1.4 | Scores as easy; means nothing to most readers |
| Your books stay on this phone. | −1.4 | Same score, and actually clear |
| We can't open this file. Try a new copy. | 0.6 | Clear, with a next step |

**When simplifying or cutting backfires**
- Editing to the formula does not reliably help. In five experiments with Navy recruits, revisions using word lists and restricted sentences helped only in very particular circumstances, and score changes did not predict comprehension — [Duffy & Kabance 1982](https://eric.ed.gov/?id=ED215330) [X]. The link is the ERIC record of a 1982 report titled "The Role of Word Difficulty and Sentence Length in Text Comprehension"; I matched it to their journal article (*J. Educational Psychology* 74(5), 733-748) from the search extract, so confirm the citation before publishing
- Davison & Kantor (1982) argued against writing to formulas; adaptations worked best when the editor wrote as a careful writer — [ERIC](https://eric.ed.gov/?id=EJ257811) [X/P]
- **Closest interface test.** Google rewrote Chrome's security warning to be brief, simple and non-technical. The authors say they failed at their goal of a well-understood warning: comprehension stayed low for every text tested. Safe behaviour still rose, 31%→58% in the experiment and 37%→62% after release, which they credit to *visual design*, not wording. They note the best text for understanding might be longer — [Felt et al. 2015](https://adrifelt.github.io/sslinterstitial-chi.pdf) [X/P]
- "Get Started" made people stop looking for information, or click without knowing what followed; six of eight did so in one small study — [NN/g](https://www.nngroup.com/articles/get-started/) [P]
- Second-language readers: simplified and *elaborated* text (extra explanation) were understood equally well by 483 learners — [ERIC EJ493136](https://eric.ed.gov/?id=EJ493136) [P]. Elaborated text did better for drawing inferences.

### Inferences
- **Suggested target:** grade 4-6 words and sentence shapes for everything. Accept a necessary word that scores higher ("annotations", "PDF") when no common word is as exact, and explain it once if needed.
- **Do not put a grade score on a single string.** Join all the messages of one kind into 100 or more words to spot trends. For each string use the checks below.
- **Checks for one string:** Is every word common? One idea? Does it name the thing acted on? For an error: what happened and what to do next? Can a reader say in their own words what will happen?
- **Cut** filler, politeness padding, hype and repetition. **Keep** the object ("Delete book", not "Delete"), the consequence ("Your notes will be deleted too"), the reason when it is a permission, linking words such as "because" and "but", and the next step.
- "Can't open file." is shorter than "We can't open this file. Try a new copy." The longer one is better because it tells the reader what to do.
- Simple is not childish. The evidence supports common words and direct structure for adults; none of it supports a babyish tone.
- About a quarter of adults having low literacy is a stronger argument for grade 4-6 than any conversion claim. Readers of a book app may read better than average, but they are also busy, may be using a second language, and may be on a small screen.

### Gaps
- No experiment comparing grade 4 with grade 6 or 8 for interface text was found.
- Original AMA, NIH and CDC guidance and the live GOV.UK page were not reached; the levels come from later papers and other UK public bodies.
- PIAAC and NAAL levels do not convert to US school grades.

## How do people read on screens and phones, and how old are the data?

### Takeaway
People scan most pages and read a minority of the words, but the famous "20-28%" comes from 25 users' browsing in 2005. The best phone study found comprehension equal to desktop, with slower reading of hard text. So difficulty matters more on phones; phones do not halve comprehension.

### Cited Findings

| Finding | Data and age | Caveat | Source |
|---|---|---|---|
| On an average visit users have time for at most 28% of words; about 20% is more likely | 25 users' instrumented browsers, 45,237 page views, average 593 words. Collected 2005, published 2008 | An upper bound *inferred from dwell time*, not measured reading. Several users were university employees | [NN/g 2008](https://www.nngroup.com/articles/how-little-do-users-read/) [X/P] |
| Each extra 100 words adds only about 4.4 seconds to a visit | same | Fitted model | [same](https://www.nngroup.com/articles/how-little-do-users-read/) [X] |
| F-shaped scanning | 232 users, thousands of pages, 2006 | Described as a dominant pattern, not a target layout | [NN/g 2006](https://www.nngroup.com/articles/f-shaped-pattern-reading-web-content-discovered/) [X] |
| F-pattern persists on desktop and mobile, typically where text lacks formatting | 2017 update | NN/g's remedy is headings, front-loaded paragraphs and bolding; the F is a symptom of poor formatting | [NN/g 2017](https://www.nngroup.com/articles/f-shaped-pattern-reading-web-content/) [X/P] |
| Scanning still dominates; new layouts create new gaze patterns | 2020 report; over 500 participants across 13 years | Company report; pooled methods not visible | [NN/g 2020](https://www.nngroup.com/articles/how-people-read-online/) [X] |
| 79% scanned a new page, 16% read word by word | 15 and 3 of **19** participants, 1997 | Very small and nearly 30 years old | [NN/g 1997](https://www.nngroup.com/articles/how-users-read-on-the-web/) [X] |
| Phone comprehension about 3 points *higher* than computer; judged not practically meaningful | 276 participants, 2016 | Hard articles took about 30 ms more per word on phones; easy ones were equal | [NN/g 2016](https://www.nngroup.com/articles/mobile-content/) [P] |
| Phone comprehension was only 48% of desktop | University of Alberta cloze test, reported 2011 | Very difficult text on an iPhone-sized screen; not confirmed by the 2016 study | [NN/g 2011](https://www.nngroup.com/articles/mobile-content-is-twice-as-difficult-2011/) [X] |

### Inferences
- Put the key word first in headings, buttons and lines. This follows from scanning and does not depend on the exact percentages.
- Do not cite "users read 20% of words" as a current mobile fact. Safe wording: "a 2008 analysis of 25 people's browsing estimated…".
- Do not cite "mobile comprehension is half of desktop" as current.
- These studies cover *web pages*. In-app labels and dialogs are shorter and tied to a task; applying the findings there is an extrapolation.
- Hard text costing extra time on phones supports the simple-language goal.

### Gaps
- No recent, independent, peer-reviewed estimate of the share of words read in mobile apps was found.
- Authorship of the 2016 NN/g article (Moran or Meyer) conflicted between sources.

## Do plain language and readability improve comprehension, trust or conversion, and what are the limits of formulas?

### Takeaway
Simpler structure and words improve comprehension and recall, and experts like it too. Effects on clicks are real but tiny, and trust evidence is thinner. Readability scores are a rough alarm, not proof that readers understand. (Grade 4 is covered in its own section above.)

### Cited Findings

**Comprehension**
- In two preregistered experiments, lawyers (n=105) understood and recalled legalese contracts less well than simplified versions with the same meaning. A reanalysis of 108 laypeople on identical materials showed the same pattern — [Martinez et al. 2023](https://pmc.ncbi.nlm.nih.gov/articles/PMC10266064/) [X]
- Clauses embedded mid-sentence reduced recall more than uncommon words did — [same](https://pmc.ncbi.nlm.nih.gov/articles/PMC10266064/) [X]. The authors' university reported that passive voice did not affect comprehension — [MIT News](https://news.mit.edu/2022/mit-cognitive-scientists-win-ig-nobel-shedding-light-legalese-0916) [2]

**Clicks**
- Shulman, Markowitz & Rogers (2024) used nearly 30,000 field experiments — [Science Advances](https://www.science.org/doi/10.1126/sciadv.adn2555) [X]
  - Washington Post: 7,371 experiments, over 19,000 headlines, March 2021 to December 2022. Simplicity vs CTR r=0.055; mixed model B=0.008 (SE 0.001). [X/P]
  - Upworthy: 22,664 experiments, 105,551 headlines, 2013-2015. r=0.022; B=0.002 (SE 0.001, P=0.014); marginal R²=0.00003. [X/P]
  - Follow-up experiment: simple rewrites were chosen 69.4% of the time vs 30.6%. Professional writers showed no simplicity effect on choice, attention or memory — [PMC](https://pmc.ncbi.nlm.nih.gov/articles/PMC11152133/) [X/P]
  - The authors' case rests on scale: 2.1% vs 2.0% CTR would be over 200,000 readers on about 70 million monthly visitors. [X]
- **Conflict:** a registered report on the same Upworthy archive did *not* find support for its readability hypothesis, and found *longer* headlines did better (β=0.07) — [Gligorić et al. 2023](https://pmc.ncbi.nlm.nih.gov/articles/PMC10038272/) [X for length, P for readability]. Robertson et al. also found longer headlines raise CTR — [PMC](https://pmc.ncbi.nlm.nih.gov/articles/PMC10202797/) [X]

**Judgments of the author**
- Oppenheimer (2006): experiments 1-3 found more complex text led to lower judged intelligence; experiment 4 found the same for hard-to-read fonts — [Applied Cognitive Psychology](https://onlinelibrary.wiley.com/doi/abs/10.1002/acp.1178) [X]. One experiment used 71 student raters of altered admission essays [P].
- Experiment 5 qualifies this: when readers could blame the difficulty on a low-toner printer, they overcorrected and rated the author higher — [Semantic Scholar record](https://www.semanticscholar.org/paper/Consequences-of-erudite-vernacular-utilized-of-with-Oppenheimer/d183930f6d482b24a6640c760a4f6fedfca54aca) [P]

**Government guidance**
- GOV.UK advises splitting sentences over 25 words and says research shows people with higher literacy also prefer plain English — [GOV.UK guidance](https://guidance.publishing.service.gov.uk/writing-to-gov-uk-standards/writing-guidelines/clear-language/) [X]
- **Weak link:** the 25-word blog post cites Ann Wylie for "14 words = over 90% understood; 43 words = under 10%" — [GDS 2014](https://insidegovuk.blog.gov.uk/2014/08/04/sentence-length-why-25-words-is-our-limit/) [X]. That is a secondhand claim from a writing trainer. I did not find the study behind it. Use 25 words as a sensible convention, not a measured threshold.

**Limits of formulas**
- Flesch-Kincaid was developed from 18 passages in Navy training manuals, with a stated ceiling of grade 12 — [PMC1693909](https://pmc.ncbi.nlm.nih.gov/articles/PMC1693909/) [X]
- The US health agency AHRQ says formulas do not measure comprehension or ease of reading, and ignore the reader's role — [AHRQ](https://www.ahrq.gov/talkingquality/resources/writing/tip6.html) [P]
- An eye-tracking evaluation found formulas, commercial systems and LLM scorers to be poor predictors of reading ease. They were mostly beaten by basic predictors such as word surprisal — [arXiv 2502.11150](https://arxiv.org/html/2502.11150v4) [X title, P detail]

### Inferences
- r=0.022 to 0.055 means simplicity explains about 0.05% to 0.3% of variation (r²). Justify plain language by comprehension, not by promised conversion.
- "Shorter is always better" is not supported. Extra words that add information can help; tangled syntax hurts.
- The professional-writer null suggests writers misjudge what readers find easy. That supports testing with real readers.

### Gaps
- No direct, high-quality test of plain language on *app installs* or *trust in an app* was found.
- I found neither a replication nor a failed replication of Oppenheimer 2006.
- The often-quoted "80% prefer plain legal language" (Trudeau) could not be verified. Do not use it.

## What does the Upworthy archive show about headlines, and where does it fail to generalize?

### Takeaway
Negative words, more words and moderate specificity earned slightly more clicks on Upworthy; curiosity gaps are inconsistent. The archive is one US viral-news publisher in 2013-2015 measuring clicks, so it should not set tone for a calm utility app.

### Cited Findings
- The archive holds 32,487 experiments — [Cornell on Matias et al. 2021](https://news.cornell.edu/node/322110) [P]
- Robertson et al. 2023: about 105,000 headlines, 22,743 trials, about 5.7 million clicks and over 370 million impressions. In a headline of average length (about 15 words), each negative word raised CTR 2.3% and each positive word lowered it 1.0% — [Nature Human Behaviour](https://www.nature.com/articles/s41562-023-01538-4) [X]
- Gligorić et al. 2023 (registered report): 7 of 11 hypotheses supported. Negative emotion β=0.18; first-person singular β=0.24; first-person plural β=−0.15; third-person singular β=0.22; second-person β=0.05 (not significant at their threshold); positive emotion not supported — [PLOS ONE](https://journals.plos.org/plosone/article?id=10.1371%2Fjournal.pone.0281682) [X]
- That study's language model picked the winning headline only slightly better than chance, reported as about 53% accuracy — [PMC10038272](https://pmc.ncbi.nlm.nih.gov/articles/PMC10038272/) [P, uncertain]
- Aubin Le Quéré & Matias 2025: more concreteness helps when headlines are vague and hurts when they are already concrete. The interaction term was −0.058 [−0.091, −0.025]. They estimate 8.7% of headlines would benefit from more concreteness and 50.9% would be hurt — [Scientific Reports](https://www.nature.com/articles/s41598-024-81575-9) [X]. The abstract cites 8,977 experiments; the text also mentions 17,867 tests. I could not reconcile these.
- **Partial conflict:** Banerjee & Urminsky (Marketing Science; 3,346 tests in the working paper) found more concrete headlines improved clicks *on average*. Headlines addressed to the reader, positive emotion and "this will answer or teach you" cues did worse — [working paper](https://home.uchicago.edu/ourminsky/Banerjee_Urminsky_Headlines.pdf) [P]
- They conclude that some predictions from earlier research were validated, many were unsupported, and some were directly contradicted — [same](https://home.uchicago.edu/ourminsky/Banerjee_Urminsky_Headlines.pdf) [X]

### Inferences
- **Limits to generalizing:** one publisher, an audience used to its style, one era of social feeds, and an outcome (clicks) that ignores satisfaction, trust or retention.
- A 2.3% *relative* lift is small. At an illustrative 1.5% CTR it moves 1.50% to about 1.53%.
- Negativity that wins clicks may cost trust in a product interface. The archive does not measure this.
- If a model trained on thousands of tests picks winners barely above chance, headline checklists deserve little confidence.

### Gaps
- No test of whether these effects hold for app store titles, buttons or onboarding was found.

## Do concreteness, pronouns, framing, social proof, scarcity, loss aversion, "because" and number precision hold up?

### Takeaway
Concreteness is the most useful of these, and risky-choice framing replicates at a reduced size. Social proof, "because" and generic loss framing do not support the confident claims made for them. Scarcity works modestly in shopping and is irrelevant to an app with nothing scarce.

### Cited Findings

**Concreteness**
- Packard & Berger 2021: five studies, over 1,000 real service interactions. One SD more concreteness went with +9% satisfaction and at least +13% spending — [Journal of Consumer Research](https://academic.oup.com/jcr/article-pdf/47/5/787/36105690/ucaa038.pdf) [X]
- In the retailer study (941 email interactions), the association was larger: $32.73 to $42.80 over 90 days, about 30% — [same](https://academic.oup.com/jcr/article-pdf/47/5/787/36105690/ucaa038.pdf) [X]. This field part is correlational; experiments in the paper support causality for satisfaction and purchase intent. The proposed mechanism is that customers feel *listened to*, which may not transfer to static copy.

**Pronouns**
- Packard, Moore & McFerran 2018 (five studies): service agents saying "I" rather than "we" raised satisfaction, purchase intention and purchases — [author page](https://www.grantpackard.com/papers) [P]. Follow-up work finds timing matters: "I" helps early and may cost mid-conversation — [JCR](https://academic.oup.com/jcr/article-abstract/51/3/634/7491599) [P]
- This concerns a *human agent*. Applying "I" to app copy would be an extrapolation.

**Framing and loss aversion**
- Many Labs 1: "lives saved vs lost" framing gave d=0.60 [0.53, 0.67] across 36 samples (N=6,271), against an original d=1.13 — [Klein et al. 2014](https://econtent.hogrefe.com/doi/10.1027/1864-9335/a000178) [X]
- Loss vs gain *messages*: no significant overall difference in 165 studies. For disease prevention, 93 studies gave r=.03 favouring gain, driven by dental hygiene (r=.15) — [O'Keefe & Jensen summary](https://jakobdjensen.com/loss-and-gain-framing/) [X]
- Loss aversion in choices is real on average: λ=1.955 — [Brown et al. 2024](https://www.aeaweb.org/articles?id=10.1257%2Fjel.20221698) [X]. It does not follow that "Don't miss out" outperforms "Get".

**Social proof**
- A preregistered meta-analysis of 89 randomized trials of social-norm messages found a small effect that vanished after bias correction, with moderate evidence for *no* effect — [Nature Human Behaviour 2025](https://www.nature.com/articles/s41562-025-02275-6) [X]. Scope: health behaviours, not shopping.
- Hotel towels, German replication (N=724 and N=204): norm messages did no better than a standard appeal, though both beat no message — [Bohner & Schlüter 2014](http://journals.plos.org/plosone/article/file?type=supplementary&id=info%3Adoi%2F10.1371%2Fjournal.pone.0106606.s001) [P]
- Shopping, vendor data: +2.3% revenue per visitor [1.7, 2.9] — [Browne & Jones 2017](https://gwern.net/doc/economics/advertising/2017-browne.pdf) [X]
- A dubious subscription offer: 22.1% accepted with social proof vs 14.8% control — [Luguri & Strahilevitz](https://academic.oup.com/jla/article/13/1/43/6180579) [X]

**Scarcity and urgency**
- 416 effects from 131 studies: supply-based d=0.39, time-based 0.34, demand-based 0.28, not significantly different. Outcome is *stated intention* — [Barton et al. 2022](https://pure.bond.edu.au/ws/files/182976505/Scarcity_tactics_in_marketing.pdf) [X]. Its bias check used file-drawer N, a weak method.
- Live shopping tests (vendor): scarcity +2.9% [2.3, 3.6], urgency +1.5% revenue per visitor — [Browne & Jones 2017](https://gwern.net/doc/economics/advertising/2017-browne.pdf) [X]
- Luguri study 2: scarcity 14.3% vs control 14.8%, no effect — [JLA](https://academic.oup.com/jla/article/13/1/43/6180579) [X]

**"Because"**
- Small favour (5 copies): no reason .60, empty reason .93, real reason .94. Large favour (20 copies): .24, .24, .42. About 120 people in six groups — [Langer et al. 1978](https://jamesclear.com/wp-content/uploads/2015/03/copy-machine-study-ellen-langer.pdf) [X]
- Folkes 1985: the empty-reason advantage did not appear; no-reason vs any-reason was 93% vs 94% for small favours — [JPSP](http://www.communicationcache.com/uploads/1/0/8/8/10887248/mindlessness_or_mindfulness-_a_partial_replication_and_extension_of_langer_blank_and_chanowitz.pdf) [X]. A 2008 queue-cutting study did replicate it — [ScienceDirect](https://www.sciencedirect.com/science/article/abs/pii/S0191886908003711) [X]

**Number precision**
- Results are mixed. Precision matters mainly when readers assume the speaker follows normal conversational rules — [Zhang & Schwarz](https://dornsife.usc.edu/norbert-schwarz/wp-content/uploads/sites/231/2023/11/13_jesp_zhang___schwarz_precise_numbers.pdf) [P]
- A precise-goal advantage (N=121) did not repeat in a second experiment (N=150) — [Frontiers](https://www.frontiersin.org/journals/psychology/articles/10.3389/fpsyg.2022.793962/full) [X]

**Why published persuasion effects look too big**
- Academic nudge papers averaged 8.7 percentage points (+33.4%). 126 trials by two US nudge units, covering 23 million people, averaged 1.4 points (+8.0%), about one sixth — [DellaVigna & Linos 2022](https://onlinelibrary.wiley.com/doi/full/10.3982/ECTA18709) [X]
- The broad nudge meta-analysis gave d=0.43 [0.38, 0.48]; a bias-corrected reanalysis found no remaining evidence of an effect — [Mertens correction](https://www.pnas.org/doi/10.1073/pnas.2204059119) and [Maier et al. 2022](https://www.pnas.org/doi/10.1073/pnas.2200300119) [X]. The original authors replied that the size depends on how severe the assumed bias is — [Reply](https://www.pnas.org/doi/full/10.1073/pnas.2202928119) [P]

### Inferences
- Rule of thumb: discount published persuasion effects heavily before expecting them in production. The nudge-unit gap is about six-fold.
- For permissions or warnings, give a *true, useful* reason. In Langer's own data the empty reason failed when the request was costly.
- Use exact numbers when they are true and help (file size, supported formats), not as a persuasion trick.

### Gaps
- No verified meta-analysis of number precision in copy was found.
- Whether ratings, reviews or download counts affect small-app installs was not established here.

## What do A/B tests of copy usually deliver, and can a low-traffic product use them?

### Takeaway
At mature companies about 8-33% of ideas win, and typical e-commerce changes move conversion by around a tenth of a percentage point. Detecting a 5% relative lift from a 25% baseline takes about 38,400 visitors. A small app should fix comprehension problems with a few readers instead.

### Cited Findings

**Win rates and false positives**

| Organization | Share of ideas that won | Chance a "significant" win is false (80% power) | (20% power) |
|---|---|---|---|
| Microsoft | 33% | 5.9% | 20.0% |
| Bing | 15% | 15.0% | 41.5% |
| Booking.com, Google Ads, Netflix | 10% | 22.0% | 52.9% |
| Airbnb Search | 8% | 26.4% | 59.0% |

— [Kohavi, Deng & Vermeer 2022](https://airbnb.tech/wp-content/uploads/sites/19/2025/10/ABTestingIntuitionBusters.pdf) [P; I recomputed the Microsoft and 10% rows from the formula and they agree within rounding]. The authors call the win rates ballpark figures from differing accounting schemes.

**Effect sizes**
- 2,732 tests at 252 e-commerce firms: median absolute effect 0.1%, mean 0.7%. Half moved conversion by no more than a tenth of one percent either way. Price promotions and tests on category or product listing pages had the largest effects — [Miller & Hosanagar 2020](https://mackinstitute.wharton.upenn.edu/wp-content/uploads/2020/11/FP0398a_WP_2020Mar.pdf) [X/P]. Working paper.
- Over 6,700 e-commerce tests: 90% changed revenue per visitor by less than 1.2% either way. Calls to action averaged −0.3%, buttons −0.2%, colour 0.0% — [Browne & Jones 2017](https://gwern.net/doc/economics/advertising/2017-browne.pdf) [P]. **Cautions:** the company sells personalization, clients are retail and travel, it covers about six months, and part of the analysis apparently kept only tests with a clear direction.
- 2,766 experiments (4,964 effects): about 18-25% of results significant at 5% were truly null — [Berman & Van den Bulte 2022](https://pubsonline.informs.org/doi/abs/10.1287/mnsc.2021.4207) [X/P]
- Counterpoint: gains at Bing were very fat-tailed, meaning a few rare ideas deliver most of the value, which can favour many smaller tests — [Azevedo et al. 2020](https://www.journals.uchicago.edu/doi/abs/10.1086/710607) [X]. This assumes many ideas and large total traffic.

**A cautionary replication**
- A 2023 journal article reported a 55% click lift from rounded buttons (919 visits, p=0.037). Three retests, each with over 2,000 times more users, found effects about 100 times smaller with intervals including zero — [Kohavi et al. 2026](https://arxiv.org/abs/2512.24521) [X]

**Worked sample-size calculation (my arithmetic)**

*Question:* how many store-page visitors are needed to detect a new short description lifting installs by 5%?

*Assumptions:*
- Baseline install rate 25%. **Illustrative, not a benchmark for this app.**
- Smallest lift worth detecting: 5% relative, so 25.0% → 26.25%; δ = 0.0125.
- Two versions, 50/50 split, one yes/no outcome per visitor, visitors independent.
- Two-sided α = 0.05, power 80%, one planned look at the end.

*Rule of thumb:* n per version ≈ 16 × p(1−p) / δ² (formula: [arXiv 2305.16459](https://arxiv.org/pdf/2305.16459) [P])

n ≈ 16 × 0.25 × 0.75 / 0.0125² = 3.0 / 0.00015625 = **19,200 per version, 38,400 in total**. The exact two-proportion formula gives 19,146 per version.

At 500 visitors a month that is **about 77 months, or 6.4 years**.

Visitors needed *per version* (exact formula, same α and power):

| Baseline | +2% relative | +5% | +10% | +20% | +50% |
|---|---|---|---|---|---|
| 2% | 1,941,808 | 315,206 | 80,681 | 21,108 | 3,825 |
| 5% | 752,702 | 122,123 | 31,233 | 8,158 | 1,470 |
| 25% | 118,513 | 19,146 | 4,861 | 1,251 | 215 |

Smallest detectable lift at a 25% baseline:

| Visitors per version | Detectable lift |
|---|---|
| 100 | +75% relative (+18.7 points) |
| 250 | +46% (+11.5 points) |
| 500 | +32% (+8.0 points) |
| 1,000 | +22% (+5.6 points) |

*What happens if you run it anyway:* with 500 per version and a true 5% lift, power is about **7%**. When such a test does reach significance, it overstates the effect about **5-fold** on average, and about **1 time in 9** it points the wrong way (simulation, 400,000 draws).

**Qualitative alternatives**
- Nielsen's model: if each user hits a given problem with 31% probability, five users find about 85% of problems. The 31% averages early-1990s projects and applies to qualitative work only — [NN/g](https://www.nngroup.com/articles/why-you-only-need-to-test-with-5-users/); [NN/g on limits](https://www.nngroup.com/articles/5-test-users-qual-quant/) [X/P]
- A/B tests often need thousands of users and do not say *why* something won — [NN/g](https://www.nngroup.com/articles/ab-testing/), [NN/g](https://www.nngroup.com/articles/putting-ab-testing-in-its-place/) [X]
- Cloze test: remove every Nth word; 60% or more filled correctly suggests reasonable comprehension — [NN/g](https://www.nngroup.com/articles/cloze-test-reading-comprehension/) [X]. Only suits longer text.
- Asking people to restate content in their own words is a recommended content test — [NN/g](https://www.nngroup.com/articles/testing-content-websites/) [X]

### Inferences
- Comprehension failures are large effects, so small samples reveal them. A problem hitting 31% of people shows up among 5 testers 84% of the time. One hitting 10% shows up only 41% of the time with 5, and 79% with 15 (my arithmetic).
- Zero failures in 5 testers does **not** prove the copy is safe: the true failure rate could still be up to about 45% (95% upper bound). With 15 clean tests, up to about 18%.
- Suggested low-traffic method: five people per round, ask "What will happen if you tap this?" and "Say this in your own words", fix, repeat.
- Reserve A/B tests for big contrasts (a different promise, not a different verb), and treat small-sample results as anecdotal.
- A private, offline app without analytics cannot run in-app copy tests without adding tracking, which would undercut its own promise.

### Gaps
- No credible dataset isolating *copy-only* changes was found; the closest is Browne & Jones's "calls to action" category.
- The baseline install rate and traffic above are assumptions. Replace them with the real figures.

## What do dark patterns and manipulative copy cost?

### Takeaway
Manipulative copy works in the short run, which is why it persists, and aggressive versions make people measurably angry. Mild versions caused no visible backlash, so the case against them rests on ethics, law and consent quality, not on a proven revenue loss.

### Cited Findings
- Study 1 (N=1,762, a dubious identity-protection plan): control 73/644 accepted (11.3%), mild 155/600 (25.8%), aggressive 217/518 (41.9%) — [Luguri & Strahilevitz](https://academic.oup.com/jla/article/13/1/43/6180579) [X]. Counting dropouts as refusals: 11%, 25%, 37% — [author slides](https://cppa.ca.gov/meetings/materials/20220329_30_day_1_item_2c_strahilevitz.pdf) [X]
- Backlash: upset averaged 2.96 (control), 3.05 (mild) and 3.94 (aggressive). Anger was expressed by 12.8% in the aggressive group vs about 6% elsewhere. 65 people dropped out in the aggressive group vs 9 in the mild group — [paper versions](https://chicagounbound.uchicago.edu/cgi/viewcontent.cgi?article=2628&context=law_and_economics) [X/P; mood scale range uncertain]
- The aggravation came from people who *resisted*; those who accepted were no angrier — [same](https://chicagounbound.uchicago.edu/cgi/viewcontent.cgi?article=2628&context=law_and_economics) [X]
- Less educated participants were significantly more susceptible to mild patterns — [abstract](https://chicagounbound.uchicago.edu/law_and_economics/941/) [X]
- Study 2 (N=3,777), acceptance by *wording* — [JLA](https://academic.oup.com/jla/article/13/1/43/6180579) [X/P]:

| Condition | Accepted |
|---|---|
| Control | 14.8% |
| Scarcity | 14.3% |
| Confirmshaming | 19.6% |
| Social proof | 22.1% |
| Hidden information | 30.1% |

- Trick question: acceptance was 33.4% vs 19.2%, yet only 16.7% later said they had accepted — [same](https://academic.oup.com/jla/article/13/1/43/6180579) [P]
- Brand trust: a 204-person experiment reported more annoyance and lower brand trust after dark patterns — [study copy](https://www.scribd.com/document/1002402866/Dark-Patterns-in-Online-Shopping-of-Sneaky-Tricks-Perceived-Annoyance-and-Respective-Brand-Trust) [P; publication status unclear]
- Cancellation flows: dark patterns lowered trust and intention to stay, in only 34 snowball-sampled people — [ACM 2025](https://dl.acm.org/doi/10.1145/3746175.3746211) [X]

### Inferences
- Do not write "dark patterns don't work". The honest claim is that they get agreement people did not mean to give.
- The trick-question result shows why conversion alone is a bad measure of copy: many people who "converted" did not know it.
- Plain language and fair choices are linked: hidden information and trick questions worked by blocking understanding.
- For this app the relevant rules are: state costs and data use before the action, make decline options neutral ("Not now"), and avoid double negatives.

### Gaps
- No long-term field experiment measuring churn or trust after dark-pattern exposure was found.

## Is there solid evidence on AI-written copy and reader trust?

### Takeaway
AI text is on average about as persuasive as human text, with wide variation by context. Labels cause small drops in belief in some studies and none in others. Evidence is recent, dependent on model versions, and mostly about policy or ads, not product copy.

### Cited Findings
- **Persuasion overall:** g=0.02 [−0.048, 0.093], p=.530; 7 studies, 17,422 participants, 12 effects; high heterogeneity (I²=76%) — [Scientific Reports 2025](https://www.nature.com/articles/s41598-025-30783-y) [X]
- **Ads in the field:** human-AI teams wrote better-rated text but weaker images than human-only teams; their ads performed about the same overall (about 4.9 million impressions, 7,546 clicks). One point more text quality went with about 3.5% higher CTR on a 0.14% base — [Ju & Aral, arXiv v3](https://arxiv.org/html/2503.18238v3) [P]. Preprint; the CTR estimate and even its sign differ between versions, so treat as unstable.
- **AI-tuned ads at Meta:** a click-trained model gave 6.7% higher advertiser-level CTR — [arXiv 2507.21983](https://arxiv.org/html/2507.21983v1) [P]. The comparison was a simpler *AI model*, not human writers, on Facebook's own ad platform.
- **Preference tests:** 51.1% vs 48.9% (n=400, parity); 59.1% vs 40.9% favouring AI when it used persuasion principles (n=800) — [arXiv 2512.03373](https://www.arxiv.org/pdf/2512.03373) [X]. Preference, not behaviour; preprint.
- **Labels lower belief slightly:** two preregistered experiments, N=4,976. "AI-generated" labels cut ratings by 0.17 and 0.11 on a 6-point scale, even for true or human-written headlines. The preprint put it at 2.66 points vs 9.33 for a "false" label — [Altay & Gilardi 2024](https://academic.oup.com/pnasnexus/article/3/10/pgae403/7795946) [X]
- **Labels do not reduce persuasion:** N=1,601, policy messages, no significant label effect — [Gallegos et al. 2026](https://academic.oup.com/pnasnexus/article/5/2/pgag008/8465366) [X]
- **Disclosure lowers trust in people and firms:** 13 experiments, pooled θ=0.81 [0.66, 0.96] over 4,093 observations — [Schilke & Reimann 2025](https://par.nsf.gov/servlets/purl/10597787) [X]. I could not confirm the unit of θ, and it is an internal meta-analysis of the authors' own studies. Being exposed by someone else hurt trust more than disclosing — [abstract](https://ideas.repec.org/a/eee/jobhdp/v188y2025ics0749597825000172.html) [X]
- **Conflicting review:** NN/g reports that the 10 studies in its review that isolated disclosure found no consistent trust penalty — [NN/g](https://www.nngroup.com/articles/disclose-ai-paced/) [X]

### Inferences
- AI drafting is reasonable for options and simplification, with human checking for truth, specificity and voice. No study here shows AI copy is better for a small app.
- Studies using different outcomes (belief in a claim, persuasion, trust in a person) should not be merged into "AI labels hurt" or "don't hurt".

### Gaps
- No solid evidence was found on AI-written *interface* copy, onboarding or app store text.
- No evidence was found on whether readers penalize copy that merely *sounds* AI-written.
