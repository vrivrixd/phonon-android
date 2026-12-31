package io.github.vrivrixd.phonon

/**
 * Names for a letter or digit read on its own, as screen readers ask when moving by character or
 * typing. The model was made for sentences and is unclear on a lone "b"; it reads "bê" well.
 */
object Spelling {
    private const val LETTERS = "abcdefghijklmnopqrstuvwxyz"

    private val letters = mapOf(
        "pt" to "á bê cê dê é efe gê agá i jota cá ele eme ene ó pê quê erre esse tê u vê dáblio xis ípsilon zê",
        "en" to "ay bee see dee ee eff jee aitch eye jay kay el em en oh pee cue ar ess tee you vee double-you ex why zee",
        "es" to "a be ce de e efe ge hache i jota ka ele eme ene o pe cu erre ese te u uve uve_doble equis ye zeta",
        "fr" to "a bé cé dé e effe gé ache i ji ka elle emme enne o pé ku erre esse té u vé double_vé ixe i_grec zède",
        "de" to "ah beh zeh deh eh eff geh hah ih jott kah ell emm enn oh peh kuh err ess teh uh fau weh iks ypsilon zett",
        "it" to "a bi ci di e effe gi acca i i_lunga cappa elle emme enne o pi cu erre esse ti u vu doppia_vu ics ipsilon zeta",
        "nl" to "aa bee cee dee ee ef gee ha ie jee ka el em en oo pee kuu er es tee uu vee wee iks ypsilon zet",
        "fi" to "aa bee see dee ee äf gee hoo ii jii koo äl äm än oo pee kuu är äs tee uu vee kaksois-vee äks yy tset",
        "sv" to "a be ce de e eff ge hå i ji kå ell emm enn o pe ku ärr ess te u ve dubbel-ve eks y säta",
        "no" to "a be se de e eff ge hå i je kå ell emm enn o pe ku ærr ess te u ve dobbel-ve eks y sett",
        "pl" to "a be ce de e ef gie ha i jot ka el em en o pe ku er es te u fał wu iks igrek zet",
        "ja" to "エー ビー シー ディー イー エフ ジー エイチ アイ ジェー ケー エル エム エヌ オー ピー キュー アール エス ティー ユー ブイ ダブリュー エックス ワイ ゼット",
        "ko" to "에이 비 씨 디 이 에프 지 에이치 아이 제이 케이 엘 엠 엔 오 피 큐 알 에스 티 유 브이 더블유 엑스 와이 제트",
        "hi" to "ए बी सी डी ई एफ़ जी एच आई जे के एल एम एन ओ पी क्यू आर एस टी यू वी डब्ल्यू एक्स वाई ज़ेड",
        "ar" to "إيه بي سي دي إي إف جي إتش آي جيه كيه إل إم إن أو بي كيو آر إس تي يو في دبليو إكس واي زد",
    ).mapValues { (_, names) -> names.split(' ').map { it.replace('_', ' ') } }

    private val digits = mapOf(
        "pt" to "zero um dois três quatro cinco seis sete oito nove",
        "en" to "zero one two three four five six seven eight nine",
        "es" to "cero uno dos tres cuatro cinco seis siete ocho nueve",
        "fr" to "zéro un deux trois quatre cinq six sept huit neuf",
        "de" to "null eins zwei drei vier fünf sechs sieben acht neun",
        "it" to "zero uno due tre quattro cinque sei sette otto nove",
        "nl" to "nul een twee drie vier vijf zes zeven acht negen",
        "fi" to "nolla yksi kaksi kolme neljä viisi kuusi seitsemän kahdeksan yhdeksän",
        "sv" to "noll ett två tre fyra fem sex sju åtta nio",
        "no" to "null en to tre fire fem seks sju åtte ni",
        "pl" to "zero jeden dwa trzy cztery pięć sześć siedem osiem dziewięć",
        "ja" to "ゼロ いち に さん よん ご ろく なな はち きゅう",
        "ko" to "영 일 이 삼 사 오 육 칠 팔 구",
        "hi" to "शून्य एक दो तीन चार पाँच छह सात आठ नौ",
        "ar" to "صفر واحد اثنان ثلاثة أربعة خمسة ستة سبعة ثمانية تسعة",
    ).mapValues { (_, names) -> names.split(' ') }

    private val accented = mapOf(
        "pt" to mapOf(
            'á' to "a agudo", 'à' to "a crase", 'â' to "a circunflexo", 'ã' to "a til", 'é' to "é agudo",
            'ê' to "é circunflexo", 'í' to "i agudo", 'ó' to "ó agudo", 'ô' to "ó circunflexo", 'õ' to "ó til",
            'ú' to "u agudo", 'ü' to "u trema", 'ç' to "cê cedilha", 'ñ' to "ene til",
        ),
        "es" to mapOf(
            'á' to "a con acento", 'é' to "e con acento", 'í' to "i con acento", 'ó' to "o con acento",
            'ú' to "u con acento", 'ü' to "u con diéresis", 'ñ' to "eñe", 'ç' to "ce cedilla",
        ),
        "fr" to mapOf(
            'é' to "e accent aigu", 'è' to "e accent grave", 'ê' to "e accent circonflexe", 'ë' to "e tréma",
            'à' to "a accent grave", 'â' to "a accent circonflexe", 'î' to "i accent circonflexe", 'ï' to "i tréma",
            'ô' to "o accent circonflexe", 'ù' to "u accent grave", 'û' to "u accent circonflexe", 'ü' to "u tréma",
            'ç' to "cé cédille", 'œ' to "e dans l'o", 'æ' to "e dans l'a",
        ),
        "de" to mapOf('ä' to "a Umlaut", 'ö' to "o Umlaut", 'ü' to "u Umlaut", 'ß' to "Eszett"),
        "it" to mapOf(
            'à' to "a accentata", 'è' to "e accento grave", 'é' to "e accento acuto", 'ì' to "i accentata",
            'ò' to "o accentata", 'ù' to "u accentata",
        ),
        "nl" to mapOf('ë' to "e trema", 'ï' to "i trema", 'é' to "e accent aigu", 'è' to "e accent grave", 'ö' to "o trema"),
        "fi" to mapOf('ä' to "ää", 'ö' to "öö", 'å' to "ruotsalainen oo"),
        "sv" to mapOf('å' to "å", 'ä' to "ä", 'ö' to "ö", 'é' to "e med accent"),
        "no" to mapOf('æ' to "æ", 'ø' to "ø", 'å' to "å", 'é' to "e med aksent"),
        "pl" to mapOf(
            'ą' to "a z ogonkiem", 'ć' to "cie", 'ę' to "e z ogonkiem", 'ł' to "eł", 'ń' to "eń", 'ó' to "o z kreską",
            'ś' to "eś", 'ź' to "ziet", 'ż' to "żet",
        ),
        // The Arabic letters by their names; Devanagari, kana and hangul are read well as they are.
        "ar" to mapOf(
            'ا' to "ألف", 'أ' to "ألف همزة", 'إ' to "ألف همزة تحت", 'آ' to "ألف مدة", 'ب' to "باء", 'ت' to "تاء",
            'ث' to "ثاء", 'ج' to "جيم", 'ح' to "حاء", 'خ' to "خاء", 'د' to "دال", 'ذ' to "ذال", 'ر' to "راء",
            'ز' to "زاي", 'س' to "سين", 'ش' to "شين", 'ص' to "صاد", 'ض' to "ضاد", 'ط' to "طاء", 'ظ' to "ظاء",
            'ع' to "عين", 'غ' to "غين", 'ف' to "فاء", 'ق' to "قاف", 'ك' to "كاف", 'ل' to "لام", 'م' to "ميم",
            'ن' to "نون", 'ه' to "هاء", 'و' to "واو", 'ي' to "ياء", 'ء' to "همزة", 'ة' to "تاء مربوطة",
            'ى' to "ألف مقصورة", 'ؤ' to "واو همزة", 'ئ' to "ياء همزة",
        ),
    )

    /** The name of [text] in [lang] if it is one letter, digit or symbol and nothing else, or null. */
    fun name(text: String, lang: String, country: String = ""): String? {
        val single = text.trim().singleOrNull() ?: return null
        val c = single.lowercaseChar()
        Punctuation.name(single.toString(), lang)?.let { return it }
        if (c == 'z' && lang == "en" && country == "GB") return "zed"
        val letter = LETTERS.indexOf(c)
        return when {
            letter >= 0 -> letters[lang]?.get(letter)
            // Arabic-Indic and Devanagari digits too.
            c.isDigit() -> digits[lang]?.get(Character.digit(c, 10))
            else -> accented[lang]?.get(c)
        }
    }
}
