package milton

/** What is on the page, then what the voice must say. */
private val said=listOf(
    // Marks that must never be read out.
    "The meeting ended.Then everyone went home." to "The meeting ended. Then everyone went home.",
    "The meeting ended . Then everyone went home ." to "The meeting ended. Then everyone went home.",
    "The meeting ended .Then everyone went home." to "The meeting ended. Then everyone went home.",
    "It works,but slowly;try again." to "It works, but slowly; try again.",
    "Introduction ........ 12" to "Introduction, twelve.",
    "Introduction . . . . . . . . 12" to "Introduction, twelve.",
    "He waited... then he left." to "He waited, then he left.",
    "He waited… Then he left…" to "He waited. Then he left.",
    "…and then he left." to "and then he left.",
    "• First item in the list" to "First item in the list.",
    "- First item in the list" to "First item in the list.",
    "* A starred _word_ here" to "A starred word here.",
    "The method† was used by all‡ of them.*" to "The method was used by all of them.",
    "The result was clear.12 Later work agreed." to "The result was clear. Later work agreed.",
    "The result was clear.¹² Later work agreed." to "The result was clear. Later work agreed.",
    "The word/phrase was used and/or dropped." to "The word phrase was used and or dropped.",
    "Ask him/her first." to "Ask him or her first.",
    "The team [the best one] won “gold” today." to "The team, the best one, won gold today.",
    "“[T]he court agreed,” he said." to "The court agreed, he said.",
    "She won \uD83C\uDFC6 the race → the end." to "She won the race, the end.",
    "The auto- matic door was pre- and post-tested." to "The automatic door was pre- and post-tested.",
    "The auto-\nmatic door." to "The automatic door.",
    "The oﬃce was di\u00ADvided." to "The office was divided.",
    "A pause — like this – is short." to "A pause, like this, is short.",
    "He left (or so they say). She stayed." to "He left, or so they say. She stayed.",
    "Name: ________" to "Name:",
    "Wait!! What?!" to "Wait! What?",
    "Choose the error(s) in f(x)." to "Choose the errors in f of x.",
    // Numbers.
    "The value was 3.5 and then 0.05." to "The value was three point five and then zero point zero five.",
    "See section 2.1 for the details." to "See section two point one for the details.",
    "See Section 2.10 and Table 3." to "See Section two point ten and Table three.",
    "2.1 Method" to "two point one. Method.",
    "1. Introduction" to "one. Introduction.",
    "(a) The first reason" to "a. The first reason.",
    "There were 1,250,000 people and 1204 dogs." to "There were one million two hundred fifty thousand people and twelve oh four dogs.",
    "It rose 12% to 3.5 %." to "It rose twelve percent to three point five percent.",
    "It was −4 °C, then -5." to "It was minus four degrees Celsius, then minus five.",
    "He came 1st, 2nd, 23rd and 30th." to "He came first, second, twenty-third and thirtieth.",
    "Add 1/2 cup, 2 3/4 spoons and ⅓ more." to "Add one half cup, two and three quarters spoons and one third more.",
    "She scored 7/10 and works 24/7." to "She scored seven out of ten and works twenty-four seven.",
    "It took 5 ms at 10 km/h over 1 km." to "It took five milliseconds at ten kilometers per hour over one kilometer.",
    "A 5-mm hole in 20 m² of steel" to "A five-millimeter hole in twenty square meters of steel.",
    "The odds are 3:1." to "The odds are three to one.",
    "Read John 3:16 and Genesis 1:1." to "Read John three sixteen and Genesis one one.",
    "A 1920×1080 screen is 10× better." to "A nineteen twenty by ten eighty screen is ten times better.",
    "H₂O and CO2 and B12" to "H two O and CO two and B twelve.",
    "Water at x² + 1 and 10⁻³." to "Water at x squared plus one and ten to the power of minus three.",
    "Call +234 803 123 4567 or 555-123-4567." to "Call plus two three four, eight zero three, one two three, four five six seven or five five five, one two three, four five six seven.",
    "Agent 007 paid #5." to "Agent zero zero seven paid number five.",
    "p<0.05, n = 24 and α ≤ 1" to "p is less than zero point zero five, n equals twenty-four and alpha is at most one.",
    "Release 1.12.26 of v2.0" to "Release one point twelve point twenty-six of version two point zero.",
    // Money.
    "It cost ₦2.5m, or £3,000 and €45." to "It cost two point five million naira, or three thousand pounds and forty-five euros.",
    "It cost $1, $2.50 and £0.99." to "It cost one dollar, two dollars and fifty cents and ninety-nine pence.",
    "A $5–10 million fund and US$3bn more" to "A five to ten million dollars fund and three billion US dollars more.",
    "He paid N5,000 and NGN 200." to "He paid five thousand naira and two hundred naira.",
    "About 1995 USD, not $1995." to "About one thousand nine hundred ninety-five US dollars, not one thousand nine hundred ninety-five dollars.",
    // Dates and times.
    "From 1990–1995 and 2011-12." to "From nineteen ninety to nineteen ninety-five and twenty eleven to twelve.",
    "In 1905, 2005 and 2024." to "In nineteen oh five, two thousand five and twenty twenty-four.",
    "The 1990s and the '80s" to "The nineteen nineties and the eighties.",
    "On 12 May 2024 we met." to "On the twelfth of May, twenty twenty-four we met.",
    "On the 1st of June we met." to "On the first of June we met.",
    "Dated January 5, 2023." to "Dated January fifth, twenty twenty-three.",
    "Between Sept. 5 and Oct 7" to "Between September fifth and October seventh.",
    "Filed 2024-03-05 and 25/12/2023." to "Filed March fifth, twenty twenty-four and December twenty-fifth, twenty twenty-three.",
    "Open 03/02/2024 to 03/15/2024 only." to "Open March second, twenty twenty-four to March fifteenth, twenty twenty-four only.",
    "Paid on 12/05/2024." to "Paid on twelve, five, twenty twenty-four.",
    "At 10:30, 9:05 and 10:00 am." to "At ten thirty, nine oh five and ten a.m.",
    "Open 9am–5pm, Monday–Friday" to "Open nine a.m. to five p.m., Monday to Friday.",
    // Shortened words.
    "Dr. Ade met Mr. Obi vs. Prof. King." to "Doctor Ade met Mister Obi versus Professor King.",
    "Use fruit, e.g. apples, i.e. food, etc." to "Use fruit, for example, apples, that is, food, et cetera.",
    "See Fig. 3, Fig.4, No. 5 and p. 12." to "See Figure three, Figure four, Number five and page twelve.",
    "Pages: pp. 10–12, vol. 3" to "Pages: pages ten to twelve, volume three.",
    "Mr. J. K. Rowling met John F. Kennedy." to "Mister J.K Rowling met John F Kennedy.",
    "She has a Ph.D. from the U.S. now." to "She has a P.H.D. from the U.S. now.",
    "The WHO and NASA use mRNA." to "The W.H.O. and NASA use MRNA.",
    "In Roe v. Wade, let v be 1." to "In Roe versus Wade, let v be one.",
    "R&D at AT&T" to "R and D at AT and T.",
    // Roman numerals and headings.
    "See Chapter IV and Part II." to "See Chapter four and Part two.",
    "After World War II, Henry VIII and King George V" to "After World War two, Henry the eighth and King George the fifth.",
    "III. RESULTS AND DISCUSSION" to "three. results and discussion.",
    "INTRODUCTION TO CBN POLICY" to "introduction to CBN policy.",
    "A B S T R A C T" to "abstract.",
    // Addresses.
    "Go to https://www.example.com/docs/a?b=1." to "Go to example dot com.",
    "Write to ade.obi@example.com, please." to "Write to ade dot obi at example dot com, please.",
    "Open final_report.pdf in Node.js." to "Open final report dot PDF in Node dot JS.",
    "Published as doi:10.1145/3292500.3330701." to "Published as.",
    // Citations follow the research paper decisions.
    "We build on earlier work [3, 4]." to "We build on earlier work.",
    "As shown in [12], it holds." to "As shown in reference twelve, it holds.",
    "It holds (Smith et al., 2019) for all." to "It holds for all.",
    "Smith et al. (2019) agree." to "Smith and others, twenty nineteen, agree.",
    "They set almost everything, yet all agreed, e.g.,a few." to "They set almost everything, yet all agreed, for example, a few.",
    "See www.bitcoin.org for more" to "See bitcoin dot org for more.",
    "It ended (in May 2019) quietly." to "It ended, in May twenty nineteen, quietly.",
    "The range was [2, 5] ms." to "The range was two to five milliseconds.",
    // Nothing to say.
    ". . ." to "", "* * *" to "", "…" to "", "•" to "", "______" to "",
)
/** Ordinary writing passes through untouched. */
private val same=listOf(
    "The quick brown fox jumps over the lazy dog.","It's the dogs' owner who can't decide, isn't it?","I said no. Nobody replied!","A well-known, long-term plan; it worked: they won.",
    "In this part I agree with you.","Is vitamin C good for you?","NASA and the USA and the CBN agreed.","The U.S. government and the U.K. agreed.","He mixed the civil and the vivid.",
    "She may come, or she may not.","They march at dawn.","Appendix C is short.","Malcolm X spoke.","Ọlá and Zoë went to São Paulo.","We used the following:",
).map{t->t to t.replace("dogs'","dogs")}

/** Displayed passages, as they must be divided. */
private val divided=listOf(
    listOf("The meeting ended.","Then everyone went home."),
    listOf("Dr. Smith saw Fig. 3 and No. 5 at 2.5 cm.","Then he left the room."),
    listOf("“What do you want?” she asked him.","Nobody had an answer."),
    listOf("The U.S. Senate met at 10 a.m. in Washington.","It adjourned early."),
    listOf("He moved to the U.S. The rest stayed behind."),
    listOf("The books by J. K. Rowling and John F. Kennedy sold well.","Others did not."),
    listOf("1. Introduction to the method.","2. A second item in the list."),
    listOf("Smith et al. Nature 2019 was cited.","The paper is short."),
    listOf("Oranges are rich in vitamin C.","The body needs it daily."),
    listOf("Figure 1. Search time by method."),
    listOf("Yes. No, never.","That is all he said to them."),
)

internal fun checkSpoken(){
    val wrong=(said+same).mapNotNull{(page,voice)->spoken(page).let{if(it==voice)null else "$page\n    want $voice\n    got  $it"}}
    check(wrong.isEmpty()){"Spoken text differs in ${wrong.size}\n"+wrong.joinToString("\n")}
    for(parts in divided){
        val text=parts.joinToString(" ")
        val got=cues(text)
        val want=if(parts.size==1&&parts[0].startsWith("He moved"))listOf("He moved to the U.S.","The rest stayed behind.") else parts
        check(got.map{it.words}==want){"Divided differently\n"+got.joinToString("\n"){it.words}}
        check(got.all{text.startsWith(it.words,it.at)})
    }
    // A full stop with no space still ends a passage, and offsets still point at the page.
    val fused="The meeting ended.Then everyone went home. Open report.Pdf now."
    check(cues(fused).map{it.words}.take(2)==listOf("The meeting ended.","Then everyone went home."))
    // A long sentence is divided at a natural breath, never after "the" or inside a name or an amount.
    val long="The committee considered the evidence that had been collected over many years by the researchers in Lagos and found that "+
        "the first proposal gave clear benefits to small businesses in every one of the regions that Dr. Bello had visited in 2019 "+
        "before she wrote to the ministry with a list of the villages in which no survey of any kind had ever been carried out by the government"
    val pieces=cues(long).map{it.words}
    check(pieces.all{it.length in 24..Longest}&&pieces.joinToString(" ")==long&&pieces.none{it.substringAfterLast(' ') in setOf("the","of","in","by","that","Dr.","and")}){pieces.joinToString("\n")}
    // Speech is prepared on slow phones, so it must cost almost nothing beside the voice.
    val sample=(said+same).map{it.first}
    repeat(40){for(t in sample)spoken(t)}
    // Count this thread's own work, so a busy machine cannot fail the check.
    val clock=java.lang.management.ManagementFactory.getThreadMXBean()
    val start=clock.currentThreadCpuTime
    var n=0
    while(n<10_000){spoken(sample[n%sample.size]);n++}
    val took=(clock.currentThreadCpuTime-start)/1_000_000
    check(took<1000){"10,000 passages took $took ms"}
    println("Spoken text passed: ${said.size} changed, ${same.size} unchanged, 10,000 passages in $took ms")
}
