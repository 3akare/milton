package milton

import kotlin.math.abs

/*
 * What the voice says. A person reading aloud never says "dot", "asterisk" or "slash", and says
 * ₦2.5m as "two point five million naira". The page keeps the author's text and its offsets.
 * Only wording with a single reading is changed. Anything uncertain keeps its own words.
 * The result uses plain words and . , ; : ? ! ' - so that any voice can read it.
 */

// Numbers in words

private val ones=("zero one two three four five six seven eight nine ten eleven twelve thirteen fourteen fifteen sixteen "+
    "seventeen eighteen nineteen").split(' ')
private val tens="- - twenty thirty forty fifty sixty seventy eighty ninety".split(' ')
private val scales=listOf(1_000_000_000_000L to "trillion",1_000_000_000L to "billion",1_000_000L to "million",1000L to "thousand",100L to "hundred")
private val ordinals=mapOf("one" to "first","two" to "second","three" to "third","five" to "fifth","eight" to "eighth","nine" to "ninth","twelve" to "twelfth")

private fun count(n:Long):String {
    if(n<20)return ones[n.toInt()]
    if(n<100)return tens[(n/10).toInt()]+if(n%10==0L)"" else "-"+ones[(n%10).toInt()]
    val (size,name)=scales.first{n>=it.first}
    return count(n/size)+" "+name+if(n%size==0L)"" else " "+count(n%size)
}
private fun digits(s:String)=s.filter{it.isDigit()}.map{ones[it.digitToInt()]}.joinToString(" ")
/** Two digits as they sound after an hour or a century. */
private fun pair(n:Int)=if(n<10)"oh "+ones[n] else count(n.toLong())
private fun year(n:Int)=when {
    n in 2000..2009||n !in 1010..2099->count(n.toLong())
    n%100==0->count(n/100L)+" hundred"
    else->count(n/100L)+" "+pair(n%100)
}
private fun ordinal(n:Long):String {
    val said=count(n)
    val at=said.lastIndexOfAny(charArrayOf(' ','-'))+1
    val last=said.substring(at)
    return said.take(at)+(ordinals[last]?:if(last.endsWith('y'))last.dropLast(1)+"ieth" else last+"th")
}
private fun many(word:String)=if(word.endsWith('y'))word.dropLast(1)+"ies" else word+if(word.endsWith('x'))"es" else "s"
private fun whole(s:String)=s.replace(",","").toLongOrNull()?.takeIf{it<1_000_000_000_000_000}
/** Any number as written. A plain four-digit number sounds like a year, which also suits a page or a count. */
private fun numeral(raw:String,dated:Boolean=true):String {
    val parts=raw.split('.')
    if(parts.size>2)return parts.joinToString(" point "){whole(it)?.let(::count)?:digits(it)}
    val head=parts[0]
    val n=whole(head)
    val said=when {
        head.isEmpty()->""
        n==null||head.length>1&&head[0]=='0'->digits(head)
        parts.size==1&&dated&&head.length==4&&n in 1010..2099->year(n.toInt())
        // Long unbroken numbers are references and account numbers.
        parts.size==1&&dated&&',' !in head&&head.length>7&&!head.endsWith("00")->digits(head)
        else->count(n)
    }
    return if(parts.size==1)said else (said+" point "+digits(parts[1])).trim()
}

// Quantities, money, dates and times

private const val Num="(?:\\d{1,3}(?:,\\d{3})+(?!\\d)(?:\\.\\d+)?|\\d+(?:\\.\\d+)?)"
private val units=mapOf("ms" to "millisecond","s" to "second","sec" to "second","secs" to "second","min" to "minute","mins" to "minute",
    "h" to "hour","hr" to "hour","hrs" to "hour","yr" to "year","yrs" to "year","μs" to "microsecond","ns" to "nanosecond",
    "kg" to "kilogram","mg" to "milligram","g" to "gram","μg" to "microgram","lb" to "pound","lbs" to "pound","oz" to "ounce",
    "km" to "kilometer","cm" to "centimeter","mm" to "millimeter","μm" to "micrometer","nm" to "nanometer","m" to "meter","ft" to "foot",
    "km²" to "square kilometer","m²" to "square meter","cm²" to "square centimeter","mm²" to "square millimeter","ft²" to "square foot",
    "m³" to "cubic meter","cm³" to "cubic centimeter","sq ft" to "square foot","sq km" to "square kilometer","sq m" to "square meter","ha" to "hectare",
    "km/h" to "kilometer/ per hour","kph" to "kilometer/ per hour","m/s" to "meter/ per second","m/s²" to "meter/ per second squared","mph" to "mile/ per hour",
    "mg/kg" to "milligram/ per kilogram","mg/L" to "milligram/ per liter","mg/l" to "milligram/ per liter","mg/dL" to "milligram/ per deciliter","g/L" to "gram/ per liter",
    "kg/m²" to "kilogram/ per square meter","kg/m³" to "kilogram/ per cubic meter","L" to "liter","l" to "liter","ml" to "milliliter","mL" to "milliliter",
    "Hz" to "hertz=","kHz" to "kilohertz=","MHz" to "megahertz=","GHz" to "gigahertz=","KB" to "kilobyte","kB" to "kilobyte","MB" to "megabyte","GB" to "gigabyte",
    "TB" to "terabyte","Mbps" to "megabit/ per second","Gbps" to "gigabit/ per second","fps" to "frame/ per second","rpm" to "revolution/ per minute",
    "bpm" to "beat/ per minute","dB" to "decibel","W" to "watt","kW" to "kilowatt","MW" to "megawatt","GW" to "gigawatt","kWh" to "kilowatt hour",
    "MWh" to "megawatt hour","V" to "volt","kV" to "kilovolt","mV" to "millivolt","mA" to "milliamp","kcal" to "kilocalorie","ppm" to "part/ per million",
    "°C" to "degree/ Celsius","°F" to "degree/ Fahrenheit","°" to "degree")
private fun unit(name:String,one:Boolean):String {
    val said=units.getValue(name)
    return when {
        said.endsWith('=')->said.dropLast(1)
        one->said.replace("/","")
        '/' in said->said.replaceFirst("/","s")
        said.endsWith("foot")->said.dropLast(4)+"feet"
        else->said+"s"
    }
}
private val unitNames=units.keys.sortedByDescending{it.length}.joinToString("|")
private class Money(val name:String,val part:String="",val one:String=name.removeSuffix("s"))
private val money=mapOf("$" to Money("dollars","cents"),"US$" to Money("US dollars","cents"),"C$" to Money("Canadian dollars","cents"),"A$" to Money("Australian dollars","cents"),
    "£" to Money("pounds","pence"),"€" to Money("euros","cents"),"₦" to Money("naira","kobo"),"N" to Money("naira","kobo"),"¥" to Money("yen"),
    "₹" to Money("rupees","paise"),"₵" to Money("cedis","pesewas"),"GH₵" to Money("cedis","pesewas"),
    "NGN" to Money("naira","kobo"),"USD" to Money("US dollars","cents"),"GBP" to Money("pounds","pence"),"EUR" to Money("euros","cents"),
    "KES" to Money("Kenyan shillings"),"GHS" to Money("cedis","pesewas"),"ZAR" to Money("rand","cents"),"JPY" to Money("yen"))
private const val Codes="NGN|USD|GBP|EUR|KES|GHS|ZAR|JPY"
private val codes=Codes.split('|')
private val scale=mapOf("k" to "thousand","m" to "million","mn" to "million","b" to "billion","bn" to "billion","t" to "trillion","tn" to "trillion","trn" to "trillion")
private const val Scale="(?:[\\s-]?(million|billion|trillion|thousand|bn|mn|trn|tn)|(?:\\s(?=[mb]\\b))?([kKmMbBtT]))(?![\\p{L}\\d])"
private const val Large="(?:million|billion|trillion|thousand|bn|mn|trn|tn|[kmbKMB])"
private val currency=Regex("(?:(US\\$|C\\$|A\\$|GH₵|[\\$£€₦¥₹₵])|(?<![\\p{L}\\d])($Codes|"+
    "N(?=\\d{1,3}(?:,\\d{3})+|\\d+(?:\\.\\d+)?\\s?$Large(?![\\p{L}\\d]))))\\s?($Num)(?:$Scale)?(?:( to )(?:US\\$|C\\$|A\\$|[\\$£€₦¥₹₵N])?($Num)(?:$Scale)?)?")
private val currencyAfter=Regex("(?<![\\p{L}\\d.])($Num)(?:$Scale)?\\s?(?:(€|₦)|($Codes)(?![\\p{L}\\d]))")
private fun amount(kind:Money,n:String,by:String):String {
    if(by.isNotEmpty())return numeral(n,false)+" "+(scale[by.lowercase()]?:by)+" "+kind.name
    val big=n.substringBefore('.')
    val small=n.substringAfter('.',"")
    if(small.length!=2||kind.part.isEmpty())return numeral(n,false)+" "+if(n=="1")kind.one else kind.name
    val coins=small.toInt()
    val bank=if(big=="0")"" else numeral(big,false)+" "+if(big=="1")kind.one else kind.name
    val rest=if(coins==0)"" else count(coins.toLong())+" "+if(coins!=1)kind.part else if(kind.part=="pence")"penny" else kind.part.removeSuffix("s")
    return listOf(bank,rest).filter{it.isNotEmpty()}.joinToString(" and ").ifEmpty{"zero "+kind.name}
}

private val months="January February March April May June July August September October November December".split(' ')
private val shortMonths=months.associateBy{it.take(3)}+("Sept" to "September")
private const val Month="(January|February|March|April|May|June|July|August|September|October|November|December)"
private const val Short="(Jan|Feb|Mar|Apr|Jun|Jul|Aug|Sept|Sep|Oct|Nov|Dec)"
private const val Day="(\\d{1,2})(?:st|nd|rd|th)?"
private val shortMonth=Regex("(?<!\\p{L})$Short(?:\\.|\\b)(?=,?\\s*\\d)|(?<=\\d\\s)$Short(?:\\.(?=\\s*[\\d,])|(?![\\p{L}.]))")
private val isoDate=Regex("(?<![\\d-])(\\d{4})-(\\d{2})-(\\d{2})(?![\\d-])")
private val numberDate=Regex("(?<![\\d./])(\\d{1,2})([/.])(\\d{1,2})\\2(\\d{4}|\\d{2})(?![\\d/]|\\.\\d)")
private val dayMonth=Regex("(the )?(?<![\\d.,:/])(?:$Day to )?$Day(?: of)? $Month(?!\\p{L})(?:,? (\\d{4})(?!\\d))?",RegexOption.IGNORE_CASE)
private val monthDay=Regex("(?<!\\p{L})$Month $Day(?: to $Day)?(?![\\d:/%]|[.,]\\d)(?:(,? )(\\d{4})(?![\\d,]))?"+
    "(?=\\s*(?:[^\\p{L}\\d\\s]|$|(?:and|or|to|at|in|for|the|by|was|is|as|with|when|on|from|until|through|a|an|he|she|it|they|we|I)\\b))")
private fun day(s:String)=s.toLongOrNull()?.takeIf{it in 1..31}?.let(::ordinal)
private fun date(y:String,m:Int,d:Int)="${months[m-1]} ${ordinal(d.toLong())}, "+if(y.length==4)year(y.toInt()) else count(y.toLong())

private val clock=Regex("(?<![\\d:.])(\\d{1,2}):(\\d{2})(?::(\\d{2}))?(?![\\d:])(?:\\s?([aApP])\\.?[mM](?!\\p{L})\\.?)?")
private val hours=Regex("(?<![\\d:.])(\\d{1,2})(?:\\.([0-5]\\d))?\\s?([aApP])(?:\\.\\s?[mM]\\.|[mM](?!\\p{L}))")
private fun half(letter:String)=if(letter.isEmpty())"" else " "+letter.lowercase()+".m."
private fun time(h:Int,m:Int,half:String)=count(h.toLong())+when {
    m>0->" "+pair(m)
    half.isNotEmpty()->""
    h in 1..12->" o'clock"
    else->" hundred"
}+half

private val phone=Regex("(?<![\\p{L}\\d.,\\$£€₦/-])(?:\\+\\d{1,3}[\\s-]?)?(?:\\(\\d{1,5}\\)[\\s-]?)?\\d{2,5}(?:[\\s–-]\\d{2,5}){1,4}(?![\\p{L}\\d/]|[.,:]\\d|-\\d)|\\+\\d{8,15}(?!\\d)")
private val isbn=Regex("(ISBN|ISSN)(?:-1[03])?:?\\s*(\\d[\\d-]{7,16}[\\dX])(?!\\d)")
private val range=Regex("(?<=\\d)\\s?[–−]\\s?(?=[\\$£€₦]?\\d)|(?<=\\d\\s?(?:%|°C|°F|°|am|pm|a\\.m\\.|p\\.m\\.|km|kg|cm|mm|ms|m|k|K|bn))\\s?[–-]\\s?(?=[\\$£€₦]?\\d)")
private val hyphened=Regex("(?<![\\d.,-])($Num)(\\s?-\\s?)([\\$£€₦]?)($Num)(?![\\d-])")
private val negative=Regex("(?<![\\p{L}\\d)'.])[−–-](?=[\\$£€₦]?\\.?\\d)")
private val decade=Regex("(?<![\\d.,])'?(\\d{4}|\\d{2})'?s(?!\\p{L})")
private val nth=Regex("(?<![\\d.,\\p{L}])(\\d{1,3}(?:,\\d{3})+|\\d+)(?:st|nd|rd|th|ST|ND|RD|TH)(?!\\p{L})")
private val fraction=Regex("(?<![\\d./,])(?:(\\d+)\\s+)?(\\d{1,4})/(\\d{1,4})(?![\\d/]|[.,]\\d)")
private val measured=Regex("(?<![\\p{L}\\d.])($Num)(\\s?|-)($unitNames)(?![\\p{L}\\d²³/'])")
private val people=Regex("(?<![\\p{L}\\d.])($Num)m(?= (?:people|users|customers|subscribers|jobs|tonnes|tons|barrels|workers|children|voters|homes|households|copies|members|shares|Nigerians|Americans)\\b)")
private val ratio=Regex("(?<![\\d:.])(\\d+):(\\d+)(?![\\d:])")
private val levels=Regex("((?:Sections?|Chapters?|Figures?|Tables?|Equations?|Version|Clause|Rule|Article|Paragraph|Appendix|sections?|chapters?|figures?|tables?|equations?|version|clause|rule|article|paragraph) |(?<!\\p{L})v)(\\d+(?:\\.\\d+)*)(?!\\d)")
private val percent=Regex("(?<=\\d)\\s*%")
private val hash=Regex("#\\s?(?=\\d)")
private val by=Regex("(?<=\\d)\\s?[×x]\\s?(?=\\d)")
private val times=Regex("(?<=\\d)\\s?[×x](?![\\p{L}\\d])")
private val star=Regex("(?<=\\d)\\s?\\*\\s?(?=\\d)")
private val raised=Regex("(?<=[\\p{L}\\d)])\\^\\{?(-?\\d+)\\}?")
private val roughly=Regex("[~∼]\\s?(?=\\d)")
private val anyNumber=Regex("\\d{1,3}(?:,\\d{3})+(?!\\d)(?:\\.\\d+)?|(?:(?<![\\p{L}\\d])\\.)?\\d+(?:\\.\\d+)*")

private fun numbers(text:String):String {
    var t=text
    val dashed=t.any{it=='-'||it=='–'||it=='−'}
    val colon=':' in t
    val slash='/' in t
    val dot='.' in t
    if("ISBN" in t||"ISSN" in t)t=isbn.replace(t){m->m.groupValues[1]+" "+m.groupValues[2].split('-').joinToString(", "){p->digits(p)+if(p.endsWith('X'))" X" else ""}}
    if(dashed)t=isoDate.replace(t){m->val (y,mo,d)=m.destructured;if(mo.toInt() in 1..12&&d.toInt() in 1..31)date(y,mo.toInt(),d.toInt()) else m.value}
    if(t.count{it.isDigit()}>6)t=phone.replace(t){m->
        val v=m.value
        val groups=v.split(' ','-','–','(',')','+').filter{it.isNotEmpty()}
        val known=v[0]=='+'||v[0]=='('||groups[0].length>2&&v[0]=='0'||groups.map{it.length}==listOf(3,3,4)||groups.map{it.length}.let{it==listOf(3,4)||it==listOf(5,4)}&&' ' !in v
        if(known&&v.count{it.isDigit()} in 7..15)(if(v[0]=='+')"plus " else "")+groups.joinToString(", "){digits(it)} else v
    }
    if(dashed){
        t=range.replace(t," to ")
        t=hyphened.replace(t){m->
            val (a,gap,sign,b)=m.destructured
            val first=a.replace(",","").toDouble()
            val last=b.replace(",","").toDouble()
            val up=last>first||'.' !in a&&'.' !in b&&b.length<a.length&&a.length>2
            when{up->"$a to $sign$b";gap.length==3->"$a minus $sign$b";else->"$a $sign$b"}
        }
    }
    // One clear date, such as 25/12/2023, settles the order for its neighbors.
    val dates=if(slash)numberDate.findAll(t).filter{it.groupValues[2]=="/"}.toList() else emptyList()
    val dayFirst=dates.any{it.groupValues[1].toInt()>12}
    val monthFirst=dates.any{it.groupValues[3].toInt()>12}
    if(slash||dot)t=numberDate.replace(t){m->
        val (a,mark,b,y)=m.destructured
        val x=a.toInt()
        val z=b.toInt()
        when {
            mark=="."&&y.length==2->m.value
            z in 1..12&&x in 1..31&&(x>12||mark=="."||dayFirst&&!monthFirst)->date(y,z,x)
            x in 1..12&&z in 1..31&&(z>12||monthFirst&&!dayFirst)->date(y,x,z)
            // The order of day and month is unknown, so say the figures.
            else->"${count(x.toLong())}, ${count(z.toLong())}, "+if(y.length==4)year(y.toInt()) else count(y.toLong())
        }
    }
    if(dashed)t=negative.replace(t,"minus ")
    t=shortMonth.replace(t){m->shortMonths.getValue(m.groupValues[1]+m.groupValues[2])}
    if(months.any{it in t}){
        t=dayMonth.replace(t){m->
            val (_,from,d,mo,y)=m.destructured
            val last=day(d)
            if(last==null||mo[0].isLowerCase())m.value
            else "the "+(if(from.isEmpty())"" else (day(from)?:from)+" to the ")+last+" of "+mo+if(y.isEmpty())"" else ", "+year(y.toInt())
        }
        t=monthDay.replace(t){m->
            val (mo,from,to,gap,y)=m.destructured
            val first=day(from)
            if(first==null)m.value
            else "$mo $first"+(if(to.isEmpty())"" else " to "+(day(to)?:to))+(if(y.isEmpty())gap.trimEnd() else ", "+year(y.toInt()))
        }
    }
    if(colon)t=clock.replace(t){m->
        val (h,min,sec,half)=m.destructured
        if(h.toInt()>24||min.toInt()>59)m.value
        else if(sec.isNotEmpty())"${count(h.toLong())} ${pair(min.toInt())} ${pair(sec.toInt())}"+half(half)
        else time(h.toInt(),min.toInt(),half(half))
    }
    t=hours.replace(t){m->val (h,min,half)=m.destructured;if(h.toInt() in 1..12)time(h.toInt(),min.ifEmpty{"0"}.toInt(),half(half)) else m.value}
    if(colon)t=ratio.replace(t){m->
        // "Genesis 1:1" is a verse. "3:1" is a ratio.
        val name=t.take(m.range.first).trimEnd().takeLastWhile{it.isLetter()}
        numeral(m.groupValues[1])+(if(name.length>2&&name[0].isUpperCase())" " else " to ")+numeral(m.groupValues[2])
    }
    val paid=t.any{it in "$£€₦¥₹₵N"}||codes.any{it in t}
    if(paid)t=currency.replace(t){m->
        val g=m.groupValues
        val kind=money.getValue(g[1]+g[2])
        val by=g[4]+g[5]
        if(g[7].isEmpty())amount(kind,g[3],by)
        else {
            val last=g[8]+g[9]
            // "$5–10 million" shares its scale.
            numeral(g[3],false)+(if(by.isEmpty()||by==last)"" else " "+(scale[by.lowercase()]?:by))+" to "+amount(kind,g[7],last)
        }
    }
    if(paid)t=currencyAfter.replace(t){m->val g=m.groupValues;amount(money.getValue(g[4]+g[5]),g[1],g[2]+g[3])}
    t=decade.replace(t){m->
        val d=m.groupValues[1]
        val n=d.toInt()
        val before=t.take(m.range.first)
        // Only a round year is a decade. "5s" is five seconds.
        if(n%10!=0||n<20)m.value
        else if(d.length==4&&n in 1100..2099)if(n==2000)"two thousands" else many(year(n))
        else if(d.length==2&&(m.value[0]=='\''||before.endsWith("the ")||before.endsWith("mid-")||before.endsWith("early ")||before.endsWith("late ")))many(count(n.toLong())) else m.value
    }
    t=nth.replace(t){m->whole(m.groupValues[1])?.let(::ordinal)?:m.value}
    if('/' in t)t=fraction.replace(t){m->
        val (full,a,b)=m.destructured
        val top=a.toLong()
        val under=b.toLong()
        val lead=if(full.isEmpty())"" else numeral(full)+" "
        val name=when(under){2L->"half";4L->"quarter";else->if(under in 3..1000)ordinal(under) else ""}
        when {
            top in 1..<under&&under<10||top==1L&&(under==10L||under%100==0L&&under<=1000)->
                (if(full.isEmpty())"" else lead+"and ")+(if(top==1L)(if(full.isEmpty())"one " else "a ")+name else count(top)+" "+name+"s")
            top<=under&&(under==10L||under==20L||under==50L||under==100L)->lead+count(top)+" out of "+count(under)
            else->lead+numeral(a)+" "+numeral(b)
        }
    }
    t=people.replace(t){m->numeral(m.groupValues[1])+" million"}
    t=measured.replace(t){m->val (n,gap,u)=m.destructured;numeral(n,false)+(if(gap=="-")"-" else " ")+unit(u,n=="1"||gap=="-")}
    t=percent.replace(t){m->if(t.getOrNull(m.range.last+1)?.isLetterOrDigit()==true)" percent " else " percent"}
    if('#' in t)t=hash.replace(t,"number ")
    if('×' in t||'x' in t)t=times.replace(by.replace(t," by ")," times")
    if('*' in t)t=star.replace(t," times ")
    if('^' in t)t=raised.replace(t){power(it.groupValues[1])}
    if('~' in t||'∼' in t)t=roughly.replace(t,"about ")
    if(dot)t=levels.replace(t){m->(if(m.groupValues[1]=="v")"version " else m.groupValues[1])+
        if('.' in m.groupValues[2])m.groupValues[2].split('.').joinToString(" point "){whole(it)?.let(::count)?:digits(it)} else m.groupValues[2]}
    return anyNumber.replace(t){m->
        val a=t.getOrNull(m.range.first-1)
        val b=t.getOrNull(m.range.last+1)
        (if(a!=null&&(a.isLetterOrDigit()||a==','||a=='.'))" " else "")+numeral(m.value)+(if(b!=null&&b.isLetter())" " else "")
    }
}

// Shortened words and Roman numerals

/** These say the same thing in full wherever they stand. */
private val shortened=mapOf("dr" to "Doctor","mr" to "Mister","mrs" to "Missus","ms" to "Miz","prof" to "Professor","st" to "Saint","gen" to "General","sen" to "Senator",
    "rep" to "Representative","gov" to "Governor","capt" to "Captain","lt" to "Lieutenant","col" to "Colonel","sgt" to "Sergeant","rev" to "Reverend","hon" to "Honorable",
    "engr" to "Engineer","alh" to "Alhaji","barr" to "Barrister","pres" to "President",
    "fig" to "Figure","figs" to "Figures","eq" to "Equation","eqs" to "Equations","eqn" to "Equation","sec" to "Section","secs" to "Sections","ref" to "Reference","refs" to "References",
    "no" to "Number","nos" to "Numbers","vol" to "Volume","vols" to "Volumes","ch" to "Chapter","chap" to "Chapter","p" to "page","pp" to "pages","pg" to "page","art" to "Article",
    "para" to "Paragraph","ca" to "circa","c" to "circa",
    "vs" to "versus","cf" to "compare","etc" to "et cetera","approx" to "approximately","viz" to "namely","dept" to "Department","govt" to "Government","inc" to "Incorporated",
    "ltd" to "Limited","corp" to "Corporation","co" to "Company","jr" to "Junior","sr" to "Senior","ave" to "Avenue","blvd" to "Boulevard","rd" to "Road")
private fun full(short:String)=shortened.getValue(short.lowercase()).let{if(short[0].isLowerCase())it.lowercase() else it}
private const val Titles="Dr|Mr|Mrs|Ms|Prof|St|Gen|Sen|Rep|Gov|Capt|Lt|Col|Sgt|Rev|Hon|Engr|Alh|Barr|Pres"
private val title=Regex("(?<![\\p{L}\\d.])($Titles)\\.\\s*(?=\\p{Lu})")
private val bareTitle=Regex("(?<![\\p{L}\\d.])(Dr|Mr|Mrs|Prof)(?=\\s\\p{Lu})")
/** These need a number after them. "He said no." is an ordinary sentence. */
private val numbered=Regex("(?<![\\p{L}\\d.])([Ff]igs?|FIGS?|[Ee]qs?|[Ee]qn|[Ss]ecs?|SEC|[Rr]efs?|[Nn]os?|NO|[Vv]ols?|VOL|[Cc]h|[Cc]hap|pp?|P|[Pp]g|[Aa]rt|[Pp]ara|ca|c)\\.\\s*(?=\\p{Lu}?\\.?\\d|\\()")
private val romanPage=Regex("(?<![\\p{L}\\d.])(pp?)\\.\\s*(?=[ivxl]+\\b)")
private val anywhere=Regex("(?<![\\p{L}\\d.])([Vv]s|[Cc]f|etc|[Aa]pprox|viz|[Dd]ept|[Gg]ovt|Inc|Ltd|Corp|Co|Jr|Sr|Ave|Blvd|Rd|[Ff]igs?|[Ee]qs?)\\.")
private val example=Regex("(?<!\\p{L})e\\.g\\.,?")
private val meaning=Regex("(?<!\\p{L})i\\.e\\.,?")
private val others=Regex("(?<!\\p{L})et al(?!\\p{L})\\.?")
private val versus=Regex("(?<=[\\p{L}\\d.)] )vs\\.? (?=[\\p{L}\\d])|(?<=\\p{Lu}[\\p{L}.]{1,24} )v\\.? (?=\\p{Lu}\\p{L})")
private val street=Regex("(?<=\\p{Ll} )(St|Dr)\\.(?=\\s*(?:[,;)]|$|\\p{Ll}))")

private val roman=Regex("(?<!\\p{L})((?i:Chapter|Part|Section|Volume|Book|Act|Scene|Article|Appendix|Phase|Type|Table|Figure|Class|Stage|Level|Title|Canto|Schedule|Annex|War|Page|Unit|Module|Step|Tier|Form)s? )"+
    "([IVXLC]{1,8}|[ivxl]{2,8})(?:[-–]([IVXLC]+|[ivxl]+))?(?![\\p{L}\\d'])")
private val regnal=Regex("(?<!\\p{L})((?:King|Queen|Pope|Emperor|Tsar|Prince) \\p{Lu}\\p{Ll}+|Henry|Louis|Elizabeth|George|Charles|James|Edward|Richard|William|Philip|Paul|Pius|Benedict|Gregory|Leo|Francis|Napoleon|"+
    "Nicholas|Alexander|Catherine|Frederick|Ferdinand|Innocent|Clement|Urban|Ptolemy|Ramesses) ([IVX]{1,6})(?![\\p{L}\\d]|\\.\\s?\\p{Lu}|\\s\\p{Lu}\\.)")
private val romanHead=Regex("^\\(?([IVXLC]{1,6}|[ivx]{1,5})[.)]\\s+(?=[\\p{Lu}\\d])")
/** The value of a well-formed Roman numeral, or null for a word such as "mix" or "civil". */
private fun romanValue(s:String):Long? {
    val at=s.uppercase().map{when(it){'I'->1;'V'->5;'X'->10;'L'->50;else->100}}
    var sum=0
    for((i,n) in at.withIndex())if(i<at.lastIndex&&n<at[i+1])sum-=n else sum+=n
    if(sum !in 1..399)return null
    var left=sum
    val back=buildString{for((n,t) in listOf(100 to "C",90 to "XC",50 to "L",40 to "XL",10 to "X",9 to "IX",5 to "V",4 to "IV",1 to "I"))while(left>=n){append(t);left-=n}}
    return sum.toLong().takeIf{back==s.uppercase()}
}

// Addresses, references and notes

private val doi=Regex("(?:https?://(?:dx\\.)?doi\\.org/|(?i:doi:)\\s*)\\S+?(?=[.,;)\\]]*(?:\\s|$))")
private val address=Regex("(?:https?://|www\\.)([^\\s<>()\"”]+)")
private val mail=Regex("([\\p{L}\\d][\\w.+%-]*|(?<=\\}))@([\\w-]+(?:\\.[\\w-]+)+)")
private val arxiv=Regex("arXiv:\\s?\\S+?(?=[.,;)\\]]*(?:\\s|$))")
private val endings=("com org net edu gov io ng uk eu ai app dev info pdf txt doc docx xls xlsx csv ppt pptx jpg jpeg png gif svg "+
    "mp3 mp4 wav zip htm html xml json js ts py java kt cpp exe apk epub md tex sh yml yaml sql css php").split(' ').toSet()
private val named=Regex("(?<![\\p{L}\\d_@.-])([\\p{L}\\d][\\p{L}\\d_-]*(?:\\.[\\p{L}\\d_-]+)*)\\.(\\p{L}{2,5}|mp3|mp4)(?![\\p{L}\\d_@])(?:/\\S*)?")
private val saidWhole=setOf("com","org","net","gov","info","app","dev","doc","zip","java")
/** "example.com" as people say it. An ending that is not a word is spelled out. */
private fun dotted(name:String)=name.split('.').joinToString(" dot "){part->
    val low=part.lowercase()
    if(low=="txt")"text" else if(low in saidWhole)low else if(low in endings)low.uppercase() else part.replace('_',' ').replace('-',' ')
}
private const val Signed="[−–-]?\\d+(?:[.,]\\d+)*"
private val interval=Regex("[\\[(]($Signed)\\s*,\\s*($Signed)[\\])](?=\\s*(?:%|(?:$unitNames)(?![\\p{L}\\d])))")
private val intervalWord=Regex("(?<!\\p{L})(interval|range|CI|between|from|within|in)((?:\\s+\\w+)?\\s*)[\\[(]($Signed)\\s*,\\s*($Signed)[\\])]")
private const val Marks="\\[\\d{1,3}(?:\\s*[,;–-]\\s*\\d{1,3})*\\]"
private val citedAsNoun=Regex("(?:(?<=\\b(?:in|by|of|from|see|to|with|on|and|than)\\s)|^)($Marks)(?=\\s*[\\p{Ll}.,;)]|\\s*$)")
private const val Coded="\\p{Lu}[\\p{L}+]{1,8}\\d{2}[a-z]?"
private val citation=Regex("\\s*(?:$Marks|\\[$Coded(?:\\s*[,;]\\s*$Coded)*\\])")
private val authorYear=Regex("\\s*\\(([^()]{2,200}?,?\\s(?:19|20)\\d{2}[a-z]?(?:[;,][^()]{1,160})?)\\)")
private val joining="et al and see also e g cf i in press van von de der den la le di da p pp n d forthcoming as cited".split(' ').toSet()
private val notNames=(months+shortMonths.keys+("Since Until Before After In On From The A An Born Died Published Founded Updated Revised Spring Summer Autumn Fall Winter Act Q Version Edition Copyright").split(' ')).toSet()
private val word=Regex("\\p{L}+")
/** "(Smith and Jones, 2019)" credits a source. "(The war ended in 1945)" and "(May 2019)" are part of the sentence. */
private fun credits(inside:String):Boolean {
    if(!inside.contains(",")&&!inside.contains("et al")&&!inside.contains('&'))return false
    val words=word.findAll(inside).map{it.value}.toList()
    return words.any{it[0].isUpperCase()&&it.length>1}&&words.all{it[0].isUpperCase()&&it !in notNames||it in joining||it.length==1}
}

// Marks that are seen and not said

private const val Bullets="•‣▪▫●○■□◦➢➤►▶✓✔✗✘⁃∙◆◇★☆❖"
private val greek=("α alpha β beta γ gamma δ delta ε epsilon ζ zeta η eta θ theta ι iota κ kappa λ lambda μ mu ν nu ξ xi π pi ρ rho σ sigma τ tau υ upsilon φ phi χ chi ψ psi ω omega ϵ epsilon ϕ phi ς sigma")
    .split(' ').chunked(2).flatMap{(c,n)->listOf(c[0] to n,c[0].uppercaseChar() to n)}.toMap()
private const val Supers="⁰¹²³⁴⁵⁶⁷⁸⁹"
private const val Subs="₀₁₂₃₄₅₆₇₈₉"
private val fractions=mapOf('½' to "1/2",'¼' to "1/4",'¾' to "3/4",'⅓' to "1/3",'⅔' to "2/3",'⅕' to "1/5",'⅖' to "2/5",'⅗' to "3/5",'⅘' to "4/5",'⅙' to "1/6",'⅛' to "1/8",'⅜' to "3/8",'⅝' to "5/8",'⅞' to "7/8")
private val ligatures=mapOf('ﬀ' to "ff",'ﬁ' to "fi",'ﬂ' to "fl",'ﬃ' to "ffi",'ﬄ' to "ffl",'ﬅ' to "st",'ﬆ' to "st")
private const val Kept="<>=+~−×·±≈≤≥≠∼°–—―…₦£€¥₹₵"
private fun Char?.greekLetter()=this!=null&&this in 'Ͱ'..'Ͽ'

/** One pass over the characters. Decoration goes, and the rest becomes plain. */
private fun plain(t:String):String {
    val out=StringBuilder(t.length+16)
    var i=0
    fun letters():Int{var n=0;while(n<out.length&&out[out.length-1-n].isLetter())n++;return n}
    fun figures():Int{var n=0;while(n<out.length&&out[out.length-1-n].isDigit())n++;return n}
    while(i<t.length){
        val c=t[i++]
        if(c in ' '..'~'){when(c){'"','`'->{};'_'->out.append(' ');else->out.append(c)};continue}
        when(c){
            '’','‘','ʼ','′'->out.append('\'')
            '“','”','„','«','»','‹','›','″','®','™','†','‡','∗','¶','\u00AD','\u200B','\u200C','\u200D','\u2060','\uFEFF','\uFE0F'->{}
            '‐','‑'->out.append('-')
            // A thin space groups thousands in some countries.
            '\u00A0','\u202F','\u2009','\u2007'->out.append(if(figures() in 1..3&&i+2<t.length&&(0..2).all{t[i+it].isDigit()}&&t.getOrNull(i+3)?.isDigit()!=true)',' else ' ')
            in Bullets->out.append(if(out.isBlank())"" else if(out.trimEnd().last() in ".:;,!?")" " else ", ")
            '→','⇒','⟶','➔','←','↔'->out.append(", ")
            '§'->out.append(if(t.getOrNull(i)=='§'){i++;" sections "} else if(t.drop(i).trimStart().firstOrNull()?.isDigit()==true)" section " else " ")
            '©'->out.append(" copyright ")
            '∞'->out.append(" infinity ")
            '√'->out.append(" the square root of ")
            'µ'->if(t.getOrNull(i)?.isLetter()==true)out.append('μ') else out.append("mu ")
            in fractions->out.append(' ').append(fractions[c]).append(' ')
            in ligatures->out.append(ligatures[c])
            '⁻',in Supers->{
                val power=StringBuilder(if(c=='⁻')"-" else Supers.indexOf(c).toString())
                while(i<t.length&&t[i] in Supers)power.append(Supers.indexOf(t[i++]))
                val run=letters()
                val said=power.toString()
                when {
                    (said=="2"||said=="3")&&run in 1..2&&out.takeLast(run).toString() in setOf("m","km","cm","mm","ft","s")&&(out.length==run||!out[out.length-run-1].isLetter())->out.append(c)
                    // A raised figure after a word is a note. After a variable or a number it is a power.
                    said!="-"&&(run==1||out.endsWith(')')||said[0]=='-'||figures() in 1..3)->out.append(power(said))
                }
            }
            in Subs->out.append(Subs.indexOf(c))
            '\uD835'->if(i<t.length){
                // Mathematical italic and bold letters.
                val n=t[i++].code-0xDC00
                if(n in 0..0x2A3){val k=n%52;out.append(if(k<26)'A'+k else 'a'+(k-26))} else if(n in 0x3CE..0x3FF)out.append('0'+(n-0x3CE)%10)
            }
            in Kept->out.append(c)
            else->when {
                // A lone Greek letter is a symbol. A run of them is a Greek word. "μm" is a unit.
                c in greek&&!t.getOrNull(i-2).greekLetter()&&!t.getOrNull(i).greekLetter()&&!(c=='μ'&&t.getOrNull(i)?.isLetter()==true)->{
                    if(letters()+figures()>0)out.append(' ')
                    out.append(greek[c])
                    if(t.getOrNull(i)?.isLetterOrDigit()==true)out.append(' ')
                }
                c.isLetterOrDigit()->out.append(c)
                else->when(c.category){
                    CharCategory.CONTROL,CharCategory.PRIVATE_USE,CharCategory.UNASSIGNED,CharCategory.FORMAT->if(c.isWhitespace())out.append(' ')
                    CharCategory.SPACE_SEPARATOR,CharCategory.LINE_SEPARATOR,CharCategory.SURROGATE,CharCategory.OTHER_SYMBOL,CharCategory.MATH_SYMBOL->out.append(' ')
                    else->out.append(c)
                }
            }
        }
    }
    return out.toString()
}
private fun power(n:String)=when(n){"2"->" squared ";"3"->" cubed ";else->" to the power of "+(if(n[0]=='-')"minus "+n.drop(1) else n)+" "}

private val leaders=Regex("(?:\\.\\s?){4,}|(?:\\.\\s){2,}\\.?|\\.{2,3}|(?:…\\s?)+\\.?")
private val rules=Regex("(?:_|-|=|~|#|/|\\*){3,}|={2}|\\*{2,}")
private val fused=Regex("(?<=[\\p{Ll}\\d)\\]'%])([.!?]+)(?=['(]?\\p{Lu})|(?<=\\p{Lu}{2})\\.(?=\\p{Lu}{2})|(?<=\\p{Ll}{2})\\.(?=\\p{Ll}{2})")
private val noted=Regex("(?<=\\p{Ll}{4})([.,;:!?])\\d{1,3}(?=\\s+\\p{Lu}|\\s*$)")
private val fusedMark=Regex("(?<=[\\p{L}\\d)'%])[,;:!?](?=\\p{L})|(?<=\\p{L})[,;:](?=\\d)|(?<=\\p{L}{2})\\.(?=\\d)|(?<=\\s)\\.(?=\\p{Lu}\\p{Ll})")
private val wrapped=Regex("(?<=\\p{Ll}{2})-\\s*\\n\\s*(?=\\p{Ll})|(?<=\\p{Ll}{2})-\\s+(?=\\p{Ll})(?!(?:and|or|to|nor|but|versus)\\b)")
private val listed=Regex("\\s*\\n\\s*(?=[-*–]\\s|\\(?\\d{1,2}[.)]\\s)")
private val signs=listOf(Regex("\\s*(?:≤|<=)\\s*") to " is at most ",Regex("\\s*(?:≥|>=)\\s*") to " is at least ",
    Regex("(?<=[\\p{L}\\d)])\\s?<\\s?(?=[−.\\p{L}\\d-])") to " is less than ",Regex("(?<=[\\p{L}\\d)])\\s?>\\s?(?=[−.\\p{L}\\d-])") to " is greater than ",
    Regex("\\s*(?:±|\\+/-)\\s*") to " plus or minus ",Regex("\\s*≈\\s*") to " is about ",
    Regex("\\s*≠\\s*") to " is not equal to ",Regex("(?<=[\\p{L}\\d)])\\s?=\\s?(?=[−.\\p{L}\\d(-])") to " equals ")
private val sharp=Regex("\\b([CF])#")
private val plus=Regex("(?<=[\\p{L}\\d)]\\s{1,2})\\+(?=\\s[\\p{L}\\d(])|(?<=\\d)\\s?\\+\\s?(?=[\\d\\s,.;)]|$)|(?<=\\b[A-F])\\+(?=[\\s,.;)]|$)")
private val slashed=Regex("(?<!\\p{L})(he/she|she/he|his/her|her/his|him/her|his/hers)(?!\\p{L})",RegexOption.IGNORE_CASE)
private val without=Regex("(?<!\\p{L})w/o\\b")
private val withIt=Regex("(?<!\\p{L})w/\\s?(?=\\p{L})")
private val notAny=Regex("\\b[Nn]/[Aa]\\b")
private val editor=Regex("\\[(\\p{L}{1,3})\\](?=\\p{Ll})")
/** "Section 2(b)", "Equation (3)" and "word(s)" run on without a pause. */
private val called=Regex("(?<=(?:equation|equations|figure|item|section|paragraph|clause|rule|article|step|part|Equation|Equations|Figure|Item|Section|Paragraph|Clause|Rule|Article|Step|Part) )\\(([\\p{L}\\d]{1,4})\\)|(?<=[\\p{L}\\d])\\(([\\p{L}\\d]{1,3})\\)")
private val function=Regex("(?<!\\p{L})([a-zA-Z])\\(([a-zA-Z])\\)")
private const val Days="(?:Mon|Tues?|Wed(?:nes)?|Thu(?:rs)?|Fri|Sat(?:ur)?|Sun)(?:day)?|January|February|March|April|May|June|July|August|September|October|November|December"
private val spanned=Regex("(?<!\\p{L})($Days)\\s?[–-]\\s?(?=(?:$Days)(?!\\p{L}))")
private val dash=Regex("\\s*(?:—|―|--)\\s*|\\s+[–-]\\s+|\\s+[–-](?=\\p{L})|(?<=[\\p{L},.])(?:–(?=\\s|$)|-$)")
private val hung=Regex("(?<=[\\p{L}\\d])-(?=\\s)(?!\\s+(?:and|or|to|nor|but|versus)\\b)")
private val joiner=Regex("(?<=\\p{L})–(?=\\p{L})")
private val edges=Regex("(?<![\\p{L}\\d])'|'(?![\\p{L}\\d])")

private val initials=Regex("(?<!\\p{L}|\\p{L}\\.)(\\p{Lu})\\. ?(?=(?:\\p{Lu}\\. ?)*\\p{Lu}\\p{L}*\\p{Ll})")
private val spacedCaps=Regex("(?<!\\p{L})(?:\\p{Lu} ){3,}\\p{Lu}(?!\\p{L})")
private val mixedCaps=Regex("(?<!\\p{L})[a-z]{1,2}\\p{Lu}{2,}(?!\\p{L})")
private val health=Regex("\\bWHO\\b")
private val office=Regex("\\bIT\\b")
private val spelled="USA UK UN EU AI API URL ID UAE UI UX IO IP CEO CFO CIO CTO NIN ATM IMF OECD IEEE ACM ISO USB GPU CPU EFCC II III IV VI VII VIII IX XI XII".split(' ').toSet()
private val capitals=Regex("[\\p{Lu}']{2,}")
/** A heading in capitals is words. A word with no vowel, or a known short form, is still spelled out. */
private fun calm(t:String)=capitals.replace(t){m->if(m.value in spelled||m.value.none{it in "AEIOUY"})m.value else m.value.lowercase()}

private val sectionHead=Regex("^((?:\\d{1,2}|[A-Z])(?:\\.\\d{1,2})*)\\.?\\s+(?=\\p{Lu}\\p{L})")
private val listHead=Regex("^\\(?(\\d{1,3}|\\p{L})[.)]\\s+")
private const val Ends=".!?"

/** What to say for [words], or nothing when there is nothing to say. */
internal fun spoken(words:String):String {
    var t=words
    var digit=false
    var odd=false
    var dot=false
    var caps=0
    var small=false
    for(c in words){
        if(c.isLowerCase()){small=true;if(c>='ʰ')odd=true}
        else if(c.isUpperCase()){caps++;if(c>='ʰ')odd=true}
        else if(c in '0'..'9')digit=true
        else if(c=='.')dot=true
        else if(c!=' '&&c!=','&&c!='\''){odd=true;if(c in fractions||c in Supers||c in Subs)digit=true}
    }
    val shout=!small&&caps>3
    if(odd){
        if("doi" in t||"DOI" in t)t=doi.replace(t,"")
        if("arXiv" in t)t=arxiv.replace(t,"arXiv")
        if('@' in t)t=mail.replace(t){m->m.groupValues[1].replace("."," dot ").replace("_"," underscore ").replace("-"," dash ")+" at "+dotted(m.groupValues[2])}
    }
    if("://" in t||"www." in t)t=address.replace(t){m->
        dotted(m.groupValues[1].removePrefix("www.").takeWhile{it !in "/?#:"}.trimEnd('.',',',';'))+m.value.takeLastWhile{it in ".,;:!?'’"}
    }
    // Names of files and sites, before a dot can mean the end of a sentence.
    if(dot)t=named.replace(t){m->val end=m.groupValues[2];if(end.lowercase() in endings&&(end==end.lowercase()||end==end.uppercase()))dotted(m.groupValues[1]+"."+end) else m.value}
    if(odd){
        if(digit&&('[' in t||'(' in t)){
            t=intervalWord.replace(t){m->m.groupValues.let{"${it[1]}${it[2]}${it[3]} to ${it[4]}"}}
            t=interval.replace(t){m->"${m.groupValues[1]} to ${m.groupValues[2]}"}
            if('[' in t){
                t=citedAsNoun.replace(t){m->m.groupValues[1].drop(1).dropLast(1).let{n->(if(n.all{it.isDigit()})"reference " else "references ")+n.replace(";",",").replace(",",", ")}}
                t=citation.replace(t,"")
            }
            t=authorYear.replace(t){m->if(credits(m.groupValues[1]))"" else m.value}
        }
        // An editor's "[t]he" is one word.
        if('[' in t)t=editor.replace(t,"$1")
        if('-' in t)t=wrapped.replace(t,"")
        if('\n' in t)t=listed.replace(t,". ").replace('\n',' ')
        t=plain(t)
        t=rules.replace(t,", ")
        if('–' in t||'-' in t)t=spanned.replace(t){it.groupValues[1]+" to "}
        t=fusedMark.replace(t){it.value+" "}
    }
    if('.' in t||'…' in t){
        t=leaders.replace(t){m->
            val next=t.drop(m.range.last+1).trimStart().firstOrNull()
            if(m.range.first==0)"" else if(next==null||next.isUpperCase())". " else ", "
        }
        if(digit)t=noted.replace(t,"$1")
        t=fusedMark.replace(fused.replace(t){it.value+" "}){it.value+" "}
        if("Ph" in t)t=t.replace("Ph.D.","P.H.D.").replace("Ph.D","P.H.D.").replace("Ph. D.","P.H.D.")
        if("e.g." in t)t=example.replace(t,"for example, ")
        if("i.e." in t)t=meaning.replace(t,"that is, ")
        t=title.replace(t){full(it.groupValues[1])+" "}
        if(digit)t=numbered.replace(t){full(it.groupValues[1])+" "}
        t=romanPage.replace(t){m->(romanValue(t.drop(m.range.last+1).takeWhile{it in "ivxl"})!=null).let{if(it)full(m.groupValues[1])+" " else m.value}}
        t=street.replace(t){if(it.groupValues[1]=="St")"Street" else "Drive"}
        t=anywhere.replace(t){m->
            val rest=t.drop(m.range.last+1).trimStart()
            val short=m.groupValues[1]
            full(short)+if((rest.isEmpty()||rest[0].isUpperCase())&&short.lowercase() !in setOf("vs","cf","approx","viz"))"." else ""
        }
        t=initials.replace(t){m->m.groupValues[1]+if(t.getOrNull(m.range.last+2)=='.')"." else " "}
    }
    if(" v" in t)t=versus.replace(t,"versus ")
    if("et al" in t)t=others.replace(t){m->if(m.value.endsWith('.')&&m.range.last==t.trimEnd().lastIndex)"and others." else "and others"}
    if("PhD" in t)t=t.replace("PhD","P.H.D.")
    if(caps>0)t=bareTitle.replace(t){full(it.groupValues[1])}
    t=roman.replace(t){m->
        val (kind,a,b)=m.destructured
        // "In this part I agree" and "Appendix C" are not numerals.
        val fits=a.length>1||a in "IVX"&&kind[0].isUpperCase()&&!kind.startsWith("App",true)
        val n=if(fits)romanValue(a) else null
        if(n==null)m.value else kind+count(n)+if(b.isEmpty())"" else " to "+(romanValue(b)?.let(::count)?:b)
    }
    t=romanHead.replace(t){m->romanValue(m.groupValues[1])?.takeIf{m.groupValues[1].length>1||t.length<90&&!t.trimEnd().endsWith('.')}?.let{count(it)+". "}?:m.value}
    if(caps>1){
        t=regnal.replace(t){m->
            val n=romanValue(m.groupValues[2])
            if(n==null||m.groupValues[2]=="I"&&' ' !in m.groupValues[1])m.value else m.groupValues[1]+" the "+ordinal(n)
        }
        t=spacedCaps.replace(t){it.value.replace(" ","").lowercase()}
        if(shout)t=calm(t)
        else {
            if("WHO" in t)t=health.replace(t,"W.H.O.")
            if("IT" in t)t=office.replace(t,"I.T.")
            t=mixedCaps.replace(t){it.value.uppercase()}
        }
    }
    if(digit&&t.isNotBlank()&&t.length<90&&t.trimEnd().last() !in Ends)t=sectionHead.replace(t){it.groupValues[1]+". "}
    t=listHead.replace(t){it.groupValues[1]+". "}
    if(odd){
        if(t.any{it in "<>=≤≥≈≠±"}||"+/-" in t)for((sign,said) in signs)t=sign.replace(t,said)
        if('(' in t)t=called.replace(function.replace(t,"$1 of $2")){m->val ending=m.groupValues[2];if(ending=="s"||ending=="es")ending else " "+m.groupValues[1]+ending}
    }
    if(digit)t=numbers(t)
    if(odd){
        if('#' in t)t=sharp.replace(t,"$1 sharp")
        if('+' in t)t=plus.replace(t.replace("C++","C plus plus")," plus ")
        if('/' in t){
            t=slashed.replace(t){it.value.replace("/"," or ")}
            t=notAny.replace(withIt.replace(without.replace(t,"without"),"with "),"N.A.")
        }
        t=hung.replace(t,"")
        t=joiner.replace(dash.replace(t,", "),"-")
        t=edges.replace(t,"")
    }else if('\'' in t)t=edges.replace(t,"")
    return settle(t,words.length)
}

private val gaps=Regex(" {2,}")
private val early=Regex(" (?=[.,;:!?](?: |$))")
private val hanging=Regex("(?<= )-+(?= |$)|^-+ ?")
/** Brackets become pauses, stray signs go, and never more than one mark stands in a row. */
private fun settle(t:String,length:Int):String {
    val out=StringBuilder(t.length)
    fun mark(c:Char){
        while(out.isNotEmpty()&&out.last()==' ')out.setLength(out.length-1)
        if(out.isEmpty())return
        val last=out.last()
        if(last in Ends){
            // "a.m., then" keeps its comma. "The end.," does not.
            if(c==','&&last=='.'&&out.length>3&&out[out.length-3]=='.')out.append(c)
        }else if(last in ",;:"){if(c in Ends||last==',')out[out.length-1]=c}
        else out.append(c)
    }
    var i=0
    while(i<t.length){
        when(val c=t[i++]){
            '(','[','{',')',']','}','|'->{mark(',');out.append(' ')}
            // The dots of "U.S." and ".NET" belong to their letters.
            '.'->if(t.getOrNull(i)?.isLetter()==true)out.append(c) else mark(c)
            ',',';',':','!','?'->mark(c)
            '…'->mark(',')
            '/','\\','<','>','*','^','~','∼','=','#','$','£','€','₦','¥','₹','₵','"','`','_','·','–','−'->out.append(' ')
            '+'->{}
            '@'->out.append(" at ")
            '&'->out.append(" and ")
            '%'->out.append(" percent")
            '°'->out.append(" degrees ")
            '²'->out.append(" squared ")
            '³'->out.append(" cubed ")
            '×'->out.append(" times ")
            else->out.append(if(c.isWhitespace())' ' else c)
        }
    }
    val said=early.replace(gaps.replace(hanging.replace(out,"")," "),"").trim()
    if(said.none{it.isLetterOrDigit()})return ""
    // A heading or a list item comes to rest. A piece cut from a long sentence does not.
    return if(length<100&&said.last() !in ".!?,;:")"$said." else said
}

// Where sentences end

/** The most the voice takes in one breath. The model was made for passages of up to 300 characters. */
internal const val Longest=290
private val names=(Titles.split('|')+listOf("vs","cf","approx","viz","ca","e.g","i.e","Messrs")-"St").toSet()
private val beforeNumber=("No Nos Fig Figs Eq Eqs Eqn Sec Secs Ref Refs Vol Vols Ch Chap Art Para p pp pg no nos fig figs eq eqs sec vol ch c Jan Feb Mar Apr Jun Jul Aug Sep Sept Oct Nov Dec").split(' ').toSet()
private val captions=setOf("Figure","Fig.","Table","Algorithm","Listing","Section","Chapter","Part","Appendix")
private val starters=("The It He She They This That These Those In On At But And A An We I You However When While If As For There Then His Her Its Their Our My No Not So Some After Before "+
    "Although Because What Who How Why Where One All Both Each Many Most Since To By From With").split(' ').toSet()
private val suffixes=setOf("Inc","Ltd","LLC","Corp","Co","Jr","Sr","PLC","plc")
private const val Closers="”’\"')]»"

/** Whether the mark just before [i] ends a sentence that began at [start]. */
private fun ends(text:String,start:Int,mark:Int,i:Int):Boolean {
    var n=i
    while(n<text.length&&text[n].isWhitespace())n++
    if(n==text.length)return true
    if(n==i)return false
    val next=text[n]
    // "What?" she said. A small letter carries the sentence on.
    if(next.isLowerCase()&&(i until n).count{text[it]=='\n'}<2)return false
    if(text[mark]!='.')return true
    var from=mark
    while(from>start&&!text[from-1].isWhitespace())from--
    val last=text.substring(from,mark).trimStart('(','[','“','"','‘','\'')
    if(last.isEmpty())return true
    val opens=text.substring(n,minOf(text.length,n+12)).takeWhile{it.isLetter()} in starters
    val before=text.substring(start,from).trimEnd()
    if(last in names)return false
    if(last in beforeNumber)return !(next.isDigit()||next=='('||next.isUpperCase()&&text.getOrNull(n+1)?.isDigit()==true)
    if(last=="St"||last=="al")return opens
    if(last=="Inc"||last=="Ltd"||last=="Co"||last=="Corp"||last=="Jr"||last=="Sr")return opens||!next.isLetter()
    // A list number stays with its item, and "Figure 1." labels a caption.
    if(last.all{it.isDigit()||it=='.'})return !(last.length<6&&(before.isEmpty()||before in captions))
    if(before.isEmpty()&&last.length<5&&(last.length==1||last.all{it in "IVXivx"}))return false
    if(last.length==1&&last[0].isLetter())
        return opens||!next.isUpperCase()||last[0].isLowerCase()||last=="I"&&!before.substringAfterLast(' ')[0].isUpperCase()
    // "U.S. Senate" goes on. "in the U.S. The" does not.
    if(last.length>2&&last[last.length-2]=='.'&&last.last().isLetter())return opens||last.endsWith(".m")
    return true
}
/** A full stop with no space after it, as in "ended.Then". Site and file names keep theirs. */
private fun fusedAt(text:String,start:Int,mark:Int):Boolean {
    if(mark-start<3||mark+2>=text.length||text[mark]!='.'||!text[mark+1].isUpperCase()||!(text[mark+2].isLowerCase()||text[mark+2].isWhitespace()))return false
    if(!text[mark-1].isLowerCase()||!text[mark-2].isLowerCase())return false
    var from=mark
    while(from>start&&!text[from-1].isWhitespace())from--
    return (from until mark).none{text[it] in "./@:_\\"}&&text.substring(from,mark).let{it !in names&&it !in beforeNumber}
}
private val unfinished=("a an the of to in on at by for from with and or but nor that which who whose than as is are was were be been his her its their our my your this these those into onto upon between among because although while when if").split(' ').toSet()
/** Whether the words from [start] carry on after the blank line at [line]. */
private fun flows(text:String,start:Int,line:Int):Boolean {
    var gap=line
    while(gap>start&&text[gap-1].isWhitespace())gap--
    var n=gap
    while(n<text.length&&text[n].isWhitespace())n++
    if(n==text.length)return false
    if(gap-start<4)return false
    val last=text[gap-1]
    if(!last.isLetterOrDigit()&&last !in ",;-–—’\")")return false
    val next=text.substring(n,minOf(text.length,n+24)).takeWhile{!it.isWhitespace()}
    // "a)", "iv." and "x =" begin an item or a formula.
    if(next.length<4&&(next.last() in ").:"||next.none{it.isLetter()}))return false
    if(next.length==1&&next!="a")return false
    if(next[0].isLowerCase())return next.count{it.isLetter()}>1||next=="a"
    val word=text.substring(maxOf(start,gap-12),gap).takeLastWhile{it.isLetter()}
    return next[0].isLetter()&&gap-start>40&&(word in unfinished||last==',')
}
/** The end of the sentence at [start], or the furthest point worth looking at. */
private fun sentence(text:String,start:Int):Int {
    var i=start
    while(i<text.length&&i-start<Longest*2){
        val c=text[i++]
        if(c in ".!?…"){
            val mark=i-1
            if(fusedAt(text,start,mark))return i
            while(i<text.length&&(text[i] in Closers||text[i] in ".!?…"))i++
            if(ends(text,start,mark,i))return i
        }else if(c=='\n'&&(i==text.length||text[i]=='\n'||text[i] in Bullets)){
            // A gap in the page is not the end of a thought: "The ball", then "is in the bag".
            if(i<text.length&&text[i]=='\n'&&flows(text,start,i-1))while(i<text.length&&text[i].isWhitespace())i++
            else return i
        }
    }
    return i
}
private val leads=("and but or nor so yet because although though while which that who whom whose where when if unless until since as than with without for from in on at by to into of through between "+
    "under over after before during about against").split(' ').toSet()
private val clings=("the a an of to in on at by for from with and or but that which as is are was were be been not no his her its their our my your this these those than if into very more most").split(' ').toSet()
/** The best place for a breath when a sentence is too long to say in one piece. */
private fun breath(text:String,start:Int,end:Int):Int {
    var best=-1
    var score=Float.NEGATIVE_INFINITY
    val two=end-start<=Longest*2-20
    var open=(start until start+12).count{text[it]=='('||text[it]=='['}-(start until start+12).count{text[it]==')'||text[it]==']'}
    for(i in start+12..minOf(start+Longest,end-1)){
        when(text[i]){'(','['->open++;')',']'->if(open>0)open--}
        if(!text[i].isWhitespace())continue
        val last=text[i-1]
        if(last.isWhitespace())continue
        var n=i
        while(n<end-1&&text[n].isWhitespace())n++
        val before=text.substring(start,i).takeLastWhile{!it.isWhitespace()}
        val after=text.substring(n,minOf(end,n+16)).takeWhile{!it.isWhitespace()}
        val numeric=after.firstOrNull()?.isDigit()==true
        var s=when {
            last in ";:—"||before=="–"||before=="-"->48f
            last==','&&!(numeric&&before.any{it.isDigit()})->38f
            after.firstOrNull()?.let{it in "(—–"}==true->34f
            last==')'->24f
            after.trimEnd(',') in leads->20f
            else->0f
        }
        if(before.lowercase() in clings)s-=30f
        val bare=before.trim('.',',','(','[')
        if(bare in names||bare in beforeNumber||before.length==2&&last=='.'||after.trimEnd('.',',') in suffixes)s-=60f
        if(open>0)s-=25f
        if(numeric||last.isDigit())s-=14f
        if(s<=0f&&before[0].isUpperCase()&&after.firstOrNull()?.isUpperCase()==true)s-=20f
        // Two even halves sound better than a long run and a stray word.
        s-=if(two)abs(i-start-(end-start)/2)*.35f else (start+Longest-i)*.3f
        if(end-i<24||i-start<32)s-=30f
        if(s>score){score=s;best=i}
    }
    if(best>0)return best
    val hard=start+Longest
    return if(text[hard-1].isHighSurrogate())hard-1 else hard
}
/** The sentences of [text], each short enough to say in one breath. Offsets point into [text]. */
internal fun cues(text:String):List<Cue> = buildList {
    var i=0
    var fresh=true
    while(i<text.length){
        if(text[i].isWhitespace()){
            if(text[i]=='\n'&&i+1<text.length&&(text[i+1]=='\n'||text[i+1] in Bullets))fresh=true
            i++
            continue
        }
        var end=sentence(text,i)
        // A voice stumbles on one short word alone, so "Yes." stays with what follows it.
        while(end<text.length&&end-i<14&&text[end-1]!='\n'&&text[end].isWhitespace()){
            var n=end
            while(n<text.length&&text[n].isWhitespace())n++
            if(n==text.length||(end until n).count{text[it]=='\n'}>1)break
            val next=sentence(text,n)
            if(next-i>Longest)break
            end=next
        }
        val cut=if(end-i<=Longest)end else breath(text,i,end)
        val words=text.substring(i,cut).trimEnd()
        if(words.any{it.isLetterOrDigit()}){add(Cue(i,words,fresh=fresh));fresh=false}
        // The blank line that ended this sentence starts a paragraph.
        if(text.substring(i+words.length,cut).count{it=='\n'}>0&&(cut==text.length||text[cut]=='\n'||text[cut] in Bullets))fresh=true
        i=cut
    }
}
