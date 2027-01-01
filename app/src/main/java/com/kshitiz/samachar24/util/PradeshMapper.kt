package com.kshitiz.samachar24.util

import com.kshitiz.samachar24.data.local.entity.NewsItem

/**
 * Nepal's provinces, each with the districts, towns and landmarks that place a story there.
 * Leave out names that are also common words or exist in several provinces, such as पर्वत (mountain),
 * गौर and a bare रुकुम or नवलपरासी. Spelling variants like ङ्ग/ंग and ि/ी are handled by [PradeshDetector].
 */
enum class Pradesh(
    val id: String,
    val keywords: List<String>
) {
    ALL("all", emptyList()),

    KOSHI(
        "koshi",
        listOf(
            "कोशी", "कोसी", "koshi", "प्रदेश १", "प्रदेश नं १", "pradesh 1", "province 1", "झापा", "jhapa",
            "इलाम", "ilam", "पाँचथर", "panchthar", "ताप्लेजुङ", "taplejung", "मोरङ", "morang", "सुनसरी",
            "sunsari", "धनकुटा", "dhankuta", "तेह्रथुम", "terhathum", "tehrathum", "सङ्खुवासभा",
            "संखुवासभा", "sankhuwasabha", "भोजपुर", "bhojpur", "सोलुखुम्बु", "solukhumbu", "ओखलढुङ्गा",
            "ओखलढुंगा", "okhaldhunga", "खोटाङ", "khotang", "उदयपुर", "udayapur", "विराटनगर", "biratnagar",
            "धरान", "dharan", "इटहरी", "itahari", "दमक", "damak", "भद्रपुर", "bhadrapur", "बिर्तामोड",
            "birtamod", "birtamode", "काँकडभिट्टा", "काँकरभिट्टा", "kakarbhitta", "kakadbhitta", "मेचीनगर",
            "mechinagar", "मेची", "mechi", "सुरुङ्गा", "surunga", "बेलबारी", "belbari", "पथरी शनिश्चरे",
            "उर्लाबारी", "urlabari", "सुन्दरहरैंचा", "सुन्दरहरैँचा", "sundarharaicha", "रङ्गेली", "rangeli",
            "इनरुवा", "inaruwa", "दुहबी", "duhabi", "वराहक्षेत्र", "barahakshetra", "कोशी टप्पु",
            "koshi tappu", "भेडेटार", "bhedetar", "फिदिम", "phidim", "फुङलिङ", "फुङ्लिङ", "phungling",
            "पाथीभरा", "pathibhara", "ताप्लेजुङ्ग", "कञ्चनजङ्घा", "kanchenjunga", "खाँदबारी", "khandbari",
            "चैनपुर नगरपालिका", "म्याङलुङ", "myanglung", "पाख्रिबास", "दिक्तेल", "diktel", "हलेसी",
            "halesi", "सल्लेरी", "salleri", "लुक्ला", "lukla", "नाम्चे", "namche", "खुम्बु", "khumbu",
            "एभरेस्ट बेस क्याम्प", "everest base camp", "त्रियुगा", "triyuga", "गाईघाट", "gaighat", "कटारी",
            "katari", "चतरा", "chatara"
        )
    ),

    MADHESH(
        "madhesh",
        listOf(
            "मधेस", "मधेश", "madhesh", "madhes", "प्रदेश २", "प्रदेश नं २", "pradesh 2", "province 2",
            "सप्तरी", "saptari", "सिरहा", "siraha", "धनुषा", "धनुसा", "dhanusha", "dhanusa", "महोत्तरी",
            "mahottari", "सर्लाही", "sarlahi", "रौतहट", "rautahat", "बारा", "bara", "पर्सा", "parsa",
            "जनकपुर", "जनकपुरधाम", "janakpur", "janakpurdham", "वीरगन्ज", "वीरगञ्ज", "birgunj", "birganj",
            "राजविराज", "rajbiraj", "लहान", "lahan", "गोलबजार", "golbazar", "मिर्चैया", "mirchaiya",
            "जलेश्वर", "jaleshwar", "jaleswor", "बर्दिबास", "bardibas", "मलङ्गवा", "मलंगवा", "malangwa",
            "malangawa", "हरिवन", "hariwan", "हरिपुर्वा", "लालबन्दी", "lalbandi", "चन्द्रनिगाहपुर",
            "चन्द्रपुर नगरपालिका", "chandranigahapur", "गरुडा नगरपालिका", "कलैया", "kalaiya", "निजगढ",
            "nijgadh", "सिमरा", "simara", "जीतपुरसिमरा", "जीतपुर सिमरा", "jitpursimara", "पथलैया",
            "pathlaiya", "धनुषाधाम", "ढल्केबर", "dhalkebar", "रक्सौल नाका", "पोखरिया नगरपालिका",
            "सखुवा प्रसौनी"
        )
    ),

    BAGMATI(
        "bagmati",
        listOf(
            "बागमती", "वागमती", "bagmati", "प्रदेश ३", "प्रदेश नं ३", "pradesh 3", "province 3", "काठमाडौँ",
            "काठमाडौं", "काठमान्डु", "काठमाण्डौ", "kathmandu", "ललितपुर", "lalitpur", "भक्तपुर",
            "bhaktapur", "काभ्रे", "काभ्रेपलाञ्चोक", "kavre", "kavrepalanchok", "kavrepalanchowk",
            "सिन्धुपाल्चोक", "sindhupalchok", "sindhupalchowk", "धादिङ", "dhading", "नुवाकोट", "nuwakot",
            "रसुवा", "rasuwa", "सिन्धुली", "sindhuli", "रामेछाप", "ramechhap", "दोलखा", "dolakha",
            "मकवानपुर", "makwanpur", "makawanpur", "चितवन", "chitwan", "हेटौँडा", "हेटौंडा", "hetauda",
            "भरतपुर", "bharatpur", "रत्ननगर", "ratnanagar", "सौराहा", "sauraha", "नारायणगढ", "नारायणघाट",
            "narayangarh", "narayangadh", "narayanghat", "मुग्लिन", "मुग्लिङ", "muglin", "mugling", "पाटन",
            "patan", "कीर्तिपुर", "kirtipur", "टोखा", "tokha", "बुढानीलकण्ठ", "budhanilkantha",
            "गोकर्णेश्वर", "gokarneshwar", "चन्द्रागिरि", "chandragiri", "नागार्जुन नगरपालिका",
            "तारकेश्वर नगरपालिका", "थानकोट", "thankot", "कलङ्की", "कलंकी", "kalanki", "बौद्ध स्तूप",
            "pashupatinath", "पशुपतिनाथ", "चाबहिल", "chabahil", "कोटेश्वर", "koteshwor", "बानेश्वर",
            "baneshwor", "baneshwar", "गोदावरी ललितपुर", "गोदावरी नगरपालिका", "सूर्यविनायक", "suryabinayak",
            "मध्यपुर थिमी", "मध्यपुरथिमी", "थिमी", "thimi", "नगरकोट", "nagarkot", "काठमाडौँ उपत्यका",
            "kathmandu valley", "धुलिखेल", "dhulikhel", "बनेपा", "banepa", "पनौती", "panauti", "चौतारा",
            "chautara", "मेलम्ची", "melamchi", "बाह्रबिसे", "barhabise", "हेलम्बु", "helambu", "कोदारी",
            "धादिङबेसी", "dhadingbesi", "मलेखु", "malekhu", "नौबिसे", "naubise", "नागढुङ्गा", "नागढुंगा",
            "nagdhunga", "ककनी", "धुन्चे", "dhunche", "रसुवागढी", "rasuwagadhi", "स्याफ्रुबेसी",
            "syaphrubesi", "लाङटाङ", "langtang", "कमलामाई", "kamalamai", "मन्थली", "manthali", "चरिकोट",
            "charikot", "जिरी", "jiri", "भीमेश्वर नगरपालिका", "दामन", "कुलेखानी", "kulekhani"
        )
    ),

    GANDAKI(
        "gandaki",
        listOf(
            "गण्डकी", "gandaki", "प्रदेश ४", "प्रदेश नं ४", "pradesh 4", "province 4", "कास्की", "kaski",
            "गोरखा", "gorkha", "लमजुङ", "lamjung", "तनहुँ", "तनहुं", "तनहु", "tanahun", "tanahu",
            "स्याङ्जा", "स्याङजा", "syangja", "पर्वत जिल्ला", "पर्वतमा", "पर्वतबाट", "parbat district",
            "बागलुङ", "baglung", "म्याग्दी", "myagdi", "मुस्ताङ", "mustang", "मनाङ", "manang", "नवलपुर",
            "nawalpur", "नवलपरासी पूर्व", "नवलपरासी बर्दघाट सुस्ता पूर्व", "पूर्वी नवलपरासी",
            "nawalparasi east", "east nawalparasi", "पोखरा", "pokhara", "लेकसाइड", "फेवाताल", "फेवा ताल",
            "phewa", "fewa", "सराङकोट", "sarangkot", "बेगनास", "begnas", "माछापुच्छ्रे हिमाल", "घान्द्रुक",
            "ghandruk", "अन्नपूर्ण बेस क्याम्प", "annapurna base camp", "दमौली", "damauli", "आबुखैरेनी",
            "आँबुखैरेनी", "aanbookhaireni", "बन्दीपुर", "bandipur", "डुम्रे", "dumre", "बेसीशहर",
            "besisahar", "besishahar", "चामे", "chame", "जोमसोम", "jomsom", "मुक्तिनाथ मन्दिर", "मुक्तिनाथ",
            "muktinath", "कोरला नाका", "कोरला", "korala", "लोमान्थाङ", "लोमन्थाङ", "lo manthang", "बेनी",
            "कुश्मा", "kushma", "kusma", "फलेवास", "ढोरपाटन", "dhorpatan", "गलकोट", "galkot", "पुतलीबजार",
            "putalibazar", "वालिङ", "waling", "गल्याङ", "galyang", "कावासोती", "kawasoti", "गैँडाकोट",
            "गैंडाकोट", "gaindakot", "मध्यविन्दु", "देवचुली", "devchuli", "पालुङटार", "palungtar",
            "मनकामना", "manakamana", "बारपाक", "barpak"
        )
    ),

    LUMBINI(
        "lumbini",
        listOf(
            "लुम्बिनी", "lumbini", "प्रदेश ५", "प्रदेश नं ५", "pradesh 5", "province 5", "रुपन्देही",
            "रूपन्देही", "रुपंदेही", "rupandehi", "कपिलवस्तु", "kapilvastu", "kapilbastu", "पाल्पा",
            "palpa", "अर्घाखाँची", "arghakhanchi", "गुल्मी", "gulmi", "प्युठान", "pyuthan", "रोल्पा",
            "rolpa", "दाङ", "dang", "बाँके", "banke", "बर्दिया", "bardia", "bardiya", "रुकुम पूर्व",
            "पूर्वी रुकुम", "पूर्व रुकुम", "rukum east", "east rukum", "eastern rukum", "नवलपरासी पश्चिम",
            "नवलपरासी बर्दघाट सुस्ता पश्चिम", "पश्चिम नवलपरासी", "nawalparasi west", "west nawalparasi",
            "परासी", "parasi", "बुटवल", "butwal", "भैरहवा", "bhairahawa", "सिद्धार्थनगर", "siddharthanagar",
            "तिलोत्तमा", "tilottama", "देवदह", "devdaha", "सुनौली", "sunauli", "बेलहिया", "belahiya",
            "मर्चवार", "तिनाउ", "tinau", "नेपालगन्ज", "नेपालगञ्ज", "nepalgunj", "nepalganj", "कोहलपुर",
            "kohalpur", "घोराही", "ghorahi", "तुलसीपुर", "tulsipur", "लमही", "lamahi", "भालुवाङ",
            "bhalubang", "गुलरिया", "gulariya", "बाँसगढी", "bansgadhi", "तौलिहवा", "taulihawa", "कृष्णनगर",
            "krishnanagar", "तिलौराकोट", "tilaurakot", "चन्द्रौटा", "chandrauta", "तानसेन", "tansen",
            "रिडी", "ridi", "रामपुर पाल्पा", "सन्धिखर्क", "sandhikharka", "तम्घास", "tamghas", "रेसुङ्गा",
            "resunga", "लिबाङ", "liwang", "libang", "स्वर्गद्वारी", "swargadwari", "बर्दघाट", "bardaghat",
            "सुनवल", "sunwal", "रामग्राम", "ramgram"
        )
    ),

    KARNALI(
        "karnali",
        listOf(
            "कर्णाली", "karnali", "प्रदेश ६", "प्रदेश नं ६", "pradesh 6", "province 6", "सुर्खेत",
            "surkhet", "दैलेख", "dailekh", "सल्यान", "salyan", "जाजरकोट", "jajarkot", "कालिकोट", "kalikot",
            "जुम्ला", "jumla", "मुगु", "mugu", "हुम्ला", "humla", "डोल्पा", "dolpa", "रुकुम पश्चिम",
            "पश्चिम रुकुम", "पश्चिमी रुकुम", "rukum west", "west rukum", "western rukum", "वीरेन्द्रनगर",
            "birendranagar", "छिन्चु", "chhinchu", "नारायण नगरपालिका", "दुल्लु", "dullu", "चौरजहारी",
            "chaurjahari", "मुसिकोट रुकुम", "शारदा नगरपालिका", "खलङ्गा जाजरकोट", "भेरी नगरपालिका", "मान्म",
            "manma", "खाँडाचक्र", "खलंगा जुम्ला", "चन्दननाथ", "chandannath", "रारा ताल", "रारा",
            "rara lake", "गमगढी", "gamgadhi", "सिमकोट", "simkot", "दुनै", "dunai", "शे फोक्सुन्डो",
            "फोक्सुन्डो", "phoksundo", "ठूलीभेरी"
        )
    ),

    SUDURPASHCHIM(
        "sudurpashchim",
        listOf(
            "सुदूरपश्चिम", "सुदुरपश्चिम", "sudurpashchim", "sudurpaschim", "far western province",
            "प्रदेश ७", "प्रदेश नं ७", "pradesh 7", "province 7", "कैलाली", "kailali", "कञ्चनपुर",
            "kanchanpur", "डडेलधुरा", "डडेल्धुरा", "dadeldhura", "बैतडी", "baitadi", "दार्चुला", "darchula",
            "डोटी", "doti", "अछाम", "achham", "accham", "बझाङ", "bajhang", "बाजुरा", "bajura", "धनगढी",
            "dhangadhi", "महेन्द्रनगर", "mahendranagar", "भीमदत्त नगरपालिका", "भीमदत्तनगर", "bhimdatta",
            "टीकापुर", "tikapur", "अत्तरिया", "attariya", "गोदावरी कैलाली", "लम्की चुहा", "लम्कीचुहा",
            "लम्की", "lamki", "घोडाघोडी", "ghodaghodi", "शुक्लाफाँटा", "shuklaphanta", "झलारी",
            "दोधारा चाँदनी", "दोधारा", "dodhara", "गड्डाचौकी", "gaddachauki", "दिपायल", "dipayal", "सिलगढी",
            "silgadhi", "मङ्गलसेन", "मंगलसेन", "mangalsen", "साँफेबगर", "sanfebagar", "मार्तडी", "martadi",
            "बडीमालिका", "badimalika", "चैनपुर बझाङ", "जयपृथ्वी", "jayaprithvi", "झुलाघाट", "jhulaghat",
            "दशरथचन्द", "खलङ्गा दार्चुला", "अपी हिमाल", "खप्तड", "khaptad"
        )
    );

    companion object {
        fun fromId(id: String?): Pradesh {
            return entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: ALL
        }

        /** The provinces a story is about. Empty for national and foreign news. */
        fun detect(item: NewsItem): Set<Pradesh> = PradeshDetector.detect(item)
    }
}
