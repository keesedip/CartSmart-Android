package com.keesedip.cartsmart.domain.classifier

import java.util.Locale

/**
 * Resolves a concrete product symbol (emoji icon) for an individual shopping item,
 * falling back to its category icon if no specific product symbol matches.
 */
object ProductIconResolver {

    private data class IconRule(
        val icon: String,
        val keywords: List<String>,
    )

    private val WORD_SPLIT_REGEX = Regex("[\\s,()/+.-]+")
    private val GERMAN_SUFFIXES = listOf("", "n", "en", "e", "s")

    private val RULES: List<IconRule> = listOf(
        // Obst
        IconRule("🍎", listOf("apfel", "äpfel", "apfelmus")),
        IconRule("🍐", listOf("birne")),
        IconRule("🍌", listOf("banane")),
        IconRule("🍇", listOf("traube", "weintraube", "rosinen")),
        IconRule("🍓", listOf("erdbeere")),
        IconRule("🫐", listOf("blaubeere", "heidelbeere", "beere", "brombeere", "himbeere", "johannisbeere")),
        IconRule("🍒", listOf("kirsche")),
        IconRule("🍑", listOf("pfirsich", "nektarine", "aprikose", "pflaume")),
        IconRule("🥭", listOf("mango", "maracuja", "kaki")),
        IconRule("🍍", listOf("ananas")),
        IconRule("🥝", listOf("kiwi")),
        IconRule("🍋", listOf("zitrone", "limette", "zitronensaft")),
        IconRule("🍊", listOf("orange", "mandarine", "grapefruit", "pomelo")),
        IconRule("🍉", listOf("melone", "wassermelone")),
        IconRule("🥑", listOf("avocado", "guacamole")),

        // Gemüse & Kräuter
        IconRule("🍅", listOf("tomate", "dosentomaten", "tomatenmark", "passierte")),
        IconRule("🥒", listOf("gurke", "gewürzgurken", "zucchini")),
        IconRule("🫑", listOf("paprika")),
        IconRule("🌶️", listOf("chili", "peperoni", "sriracha", "tabasco", "sambal")),
        IconRule("🥕", listOf("karotte", "möhre", "pastinake")),
        IconRule("🥔", listOf("kartoffel", "kartoffelpuffer", "rösti", "wedges")),
        IconRule("🍠", listOf("süßkartoffel")),
        IconRule("🧅", listOf("zwiebel", "frühlingszwiebel", "schalotte", "lauch", "porree")),
        IconRule("🧄", listOf("knoblauch")),
        IconRule("🥦", listOf("brokkoli", "blumenkohl", "rosenkohl")),
        IconRule("🥬", listOf("salat", "eisbergsalat", "feldsalat", "rucola", "spinat", "rahmspinat", "kohlrabi", "rotkohl", "weißkohl", "grünkohl", "wirsing", "pak choi", "mangold", "fenchel", "sellerie", "spargel")),
        IconRule("🍄", listOf("pilz", "champignon")),
        IconRule("🌽", listOf("mais")),
        IconRule("🍆", listOf("aubergine")),
        IconRule("🎃", listOf("kürbis")),
        IconRule("🫚", listOf("ingwer", "meerrettich", "rettich", "radieschen", "rote bete")),
        IconRule("🌿", listOf("kräuter", "basilikum", "petersilie", "schnittlauch", "koriander", "rosmarin", "thymian", "oregano", "salbei", "minze", "dill")),

        // Brot & Backwaren
        IconRule("🍞", listOf("brot", "vollkornbrot", "bauernbrot", "toast", "toastbrot", "knäckebrot", "zwieback", "hefezopf")),
        IconRule("🥖", listOf("baguette", "ciabatta", "laugenstange")),
        IconRule("🥐", listOf("croissant", "brioche")),
        IconRule("🥨", listOf("brezel", "laugenbrezel", "salzbrezeln", "salzstangen")),
        IconRule("🥯", listOf("brötchen", "semmel", "bagel", "laugenbrötchen", "burgerbrötchen", "rosinenbrötchen")),
        IconRule("🫓", listOf("wrap", "tortilla", "fladenbrot", "naan", "pita", "pizzateig", "blätterteig", "flammkuchenteig")),
        IconRule("🧁", listOf("kuchen", "muffin", "berliner", "brownie", "backmischung")),

        // Kühltheke & Eier
        IconRule("🥛", listOf("milch", "hafermilch", "mandelmilch", "sojamilch", "buttermilch", "kefir", "ayran", "kokosmilch", "kondensmilch")),
        IconRule("🧀", listOf("käse", "gouda", "feta", "mozzarella", "burrata", "parmesan", "pecorino", "camembert", "cheddar", "emmentaler", "edamer", "bergkäse", "frischkäse", "hüttenkäse", "schafskäse", "ziegenkäse", "gorgonzola", "tilsiter", "halloumi", "raclette", "reibekäse", "schmelzkäse", "obazda")),
        IconRule("🧈", listOf("butter", "margarine", "kräuterbutter")),
        IconRule("🥚", listOf("=ei", "eier")),
        IconRule("🥣", listOf("joghurt", "quark", "kräuterquark", "skyr", "sahne", "schlagsahne", "saure sahne", "schmand", "creme fraiche", "crème fraîche", "mascarpone", "ricotta", "pudding", "tzatziki", "hummus", "müsli", "haferflocken", "cornflakes")),

        // Fleisch, Wurst & Fisch
        IconRule("🥩", listOf("hackfleisch", "=hack", "steak", "fleisch", "rind", "rindfleisch", "schwein", "schweinefleisch", "braten", "gulasch", "schnitzel", "kotelett", "rouladen", "rippchen", "filet", "kalb", "lamm", "mett", "tartar", "geschnetzeltes")),
        IconRule("🍗", listOf("hähnchen", "hähnchenbrust", "hühnchen", "pute", "putenbrust", "ente", "keule", "nuggets")),
        IconRule("🌭", listOf("wurst", "bratwurst", "bockwurst", "wiener", "weißwurst", "fleischwurst", "mettwurst", "leberwurst", "teewurst", "jagdwurst", "lyoner", "mortadella", "krakauer", "kabanossi", "chorizo", "salami")),
        IconRule("🥓", listOf("speck", "schinken", "kochschinken", "rohschinken", "parmaschinken", "bierschinken", "schinkenspeck", "aufschnitt", "putenaufschnitt", "leberkäse", "fleischsalat")),
        IconRule("🐟", listOf("lachs", "fisch", "fischfilet", "forelle", "kabeljau", "seelachs", "dorade", "matjes", "hering", "thunfisch", "fischstäbchen", "backfisch", "schlemmerfilet")),
        IconRule("🦐", listOf("garnelen", "scampi")),

        // Nudeln, Reis & Vorräte
        IconRule("🍝", listOf("nudel", "spaghetti", "penne", "fusilli", "farfalle", "rigatoni", "macaroni", "tagliatelle", "pasta", "spätzle", "gnocchi", "tortellini", "maultaschen", "lasagne", "cannelloni", "schupfnudeln", "glasnudeln", "ramen", "vollkornnudeln", "bolognese", "nudelsoße")),
        IconRule("🍚", listOf("=reis", "basmatireis", "jasminreis", "milchreis", "risotto", "risottoreis", "couscous", "bulgur", "quinoa", "polenta", "grieß")),
        IconRule("🫙", listOf("pesto", "tomatensoße", "tomatensauce", "marmelade", "konfitüre", "nutella", "nuss-nougat", "erdnussbutter", "tahini", "ketchup", "senf", "mayo", "mayonnaise", "bbq", "sojasoße", "sojasauce", "worcester", "currypaste", "aufstrich")),
        IconRule("🫒", listOf("oliven", "olivenöl", "=öl", "rapsöl", "sonnenblumenöl", "essig", "balsamico", "kapern")),
        IconRule("🍯", listOf("honig", "ahornsirup", "agavendicksaft", "sirup")),
        IconRule("🧂", listOf("salz", "pfeffer", "gewürz", "zimt", "curry", "backpulver", "natron", "vanillezucker", "puderzucker", "zucker", "brühe", "brühwürfel")),
        IconRule("🌾", listOf("mehl", "paniermehl", "semmelbrösel", "stärke", "speisestärke", "hefe", "trockenhefe", "reiswaffeln")),
        IconRule("🫘", listOf("bohnen", "linsen", "erbsen", "kichererbsen", "tofu", "chiasamen", "leinsamen", "sesam", "sonnenblumenkerne", "kürbiskerne")),
        IconRule("🥫", listOf("dose", "konserve", "suppe", "suppen", "sauerkraut")),
        IconRule("☕", listOf("kaffee", "espresso", "cappuccino", "kaffeefilter", "kaffeepads", "kaffeekapseln", "kakao")),
        IconRule("🫖", listOf("=tee", "kamillentee", "pfefferminztee", "früchtetee")),

        // TK & Eis
        IconRule("🍕", listOf("pizza")),
        IconRule("🍟", listOf("pommes", "kroketten")),
        IconRule("🥟", listOf("frühlingsrollen")),
        IconRule("🍦", listOf("=eis", "eiscreme", "speiseeis", "sorbet", "eis am stiel", "wassereis")),
        IconRule("❄️", listOf("tiefkühl")),

        // Getränke
        IconRule("💧", listOf("wasser", "mineralwasser", "sprudel")),
        IconRule("🧃", listOf("saft", "orangensaft", "apfelsaft", "nektar", "smoothie")),
        IconRule("🥤", listOf("cola", "limo", "limonade", "fanta", "sprite", "=spezi", "mezzo mix", "schorle", "apfelschorle", "eistee", "=mate", "bionade", "brause", "energydrink", "red bull", "kombucha", "tonic", "bitter lemon", "ginger ale")),
        IconRule("🍺", listOf("bier", "pils", "weizen", "radler", "malzbier")),
        IconRule("🍷", listOf("=wein", "rotwein", "weißwein", "glühwein")),
        IconRule("🥂", listOf("sekt", "prosecco", "aperol", "hugo")),
        IconRule("🥃", listOf("=gin", "=rum", "wodka", "whisky", "likör", "eierlikör")),

        // Süßigkeiten & Snacks
        IconRule("🍫", listOf("schoko", "schokolade", "praline", "riegel", "marzipan", "milchschnitte")),
        IconRule("🍪", listOf("keks", "waffeln", "spekulatius", "lebkuchen", "dominosteine", "cracker")),
        IconRule("🍬", listOf("bonbon", "gummibär", "fruchtgummi", "weingummi", "haribo", "lakritz", "lutscher", "marshmallow", "kaugummi", "süßigkeit")),
        IconRule("🍿", listOf("popcorn", "chips", "nachos", "flips", "knabber")),
        IconRule("🥜", listOf("nüsse", "erdnüsse", "haselnüsse", "walnüsse", "mandeln", "cashews", "pistazien", "studentenfutter")),

        // Drogerie
        IconRule("🧴", listOf("shampoo", "duschgel", "duschbad", "haarspülung", "conditioner", "haarkur", "haarspray", "haargel", "haarwachs", "lotion", "bodylotion", "creme", "handcreme", "gesichtscreme", "sonnencreme", "=deo", "deoroller", "deospray", "parfüm", "aftershave", "labello", "lippenbalsam", "badesalz")),
        IconRule("🧼", listOf("seife", "handseife")),
        IconRule("🪥", listOf("zahnpasta", "zahnbürste", "zahnseide", "mundspülung")),
        IconRule("🪒", listOf("rasier", "rasierschaum", "rasiergel", "rasierklingen")),
        IconRule("🧻", listOf("toilettenpapier", "klopapier", "küchenrolle", "küchenpapier", "taschentücher", "kosmetiktücher", "tempo", "zewa", "servietten", "abschminktücher", "feuchttücher", "brillenputztücher")),
        IconRule("🩹", listOf("pflaster", "ibuprofen", "kopfschmerztabletten", "nasenspray", "augentropfen", "desinfektionsspray", "desinfektionsmittel", "insektenspray", "mückenspray", "kontaktlinsen")),
        IconRule("🧷", listOf("windel", "tampon", "binden", "slipeinlagen", "watte", "wattestäbchen", "ohrstäbchen")),

        // Haushalt
        IconRule("🫧", listOf("spülmaschinentabs", "geschirrspültabs", "tabs", "spülmittel", "klarspüler", "spülmaschinensalz", "waschmittel", "waschpulver", "waschkapseln", "weichspüler", "fleckenentferner", "reiniger", "allzweckreiniger", "badreiniger", "glasreiniger", "wc-reiniger", "wc-ente", "scheuermilch", "entkalker")),
        IconRule("🧽", listOf("schwamm", "topfschwamm", "stahlwolle", "lappen", "mikrofasertuch", "putztücher", "gummihandschuhe")),
        IconRule("🗑️", listOf("müllbeutel", "müllsäcke", "biomüllbeutel", "gelbe säcke", "staubsaugerbeutel", "gefrierbeutel")),
        IconRule("🧻", listOf("backpapier", "alufolie", "frischhaltefolie")),
        IconRule("🔋", listOf("batterie")),
        IconRule("💡", listOf("glühbirne")),
        IconRule("🕯️", listOf("kerze", "teelichter", "feuerzeug", "streichhölzer", "zündhölzer")),

        // Tierbedarf, Spielwaren, Schreibwaren
        IconRule("🐱", listOf("katzenfutter", "katzenstreu", "katzenmilch", "katze")),
        IconRule("🐶", listOf("hundefutter", "hundesnack", "kauknochen", "hunde", "leckerli")),
        IconRule("🐾", listOf("futter", "tierfutter", "nassfutter", "trockenfutter", "vogelfutter", "streu")),
        IconRule("🧸", listOf("spielzeug", "lego", "playmobil", "puzzle", "brettspiel", "spielkarten")),
        IconRule("✏️", listOf("stift", "bleistift", "kuli", "kugelschreiber", "marker", "textmarker", "filzstift", "radiergummi", "heft", "notizblock", "papier", "druckerpapier", "briefumschlag", "briefmarke", "kleber", "klebestift", "tesafilm", "geschenkpapier")),
    )

    fun resolveIcon(summary: String, fallbackIcon: String): String {
        val normalized = ItemClassifier.normalizeKey(summary).lowercase(Locale.GERMAN).trim()
        if (normalized.isEmpty()) return fallbackIcon

        val words = normalized.split(WORD_SPLIT_REGEX).filter { it.isNotEmpty() }
        var bestIcon: String? = null
        var bestScore = 0

        for (rule in RULES) {
            for (rawKw in rule.keywords) {
                val exactOnly = rawKw.startsWith("=")
                val kw = if (exactOnly) rawKw.substring(1) else rawKw

                val rank = when {
                    words.contains(kw) || (kw.contains(" ") && normalized.contains(kw)) -> 3
                    !exactOnly && words.any { word ->
                        GERMAN_SUFFIXES.any { suffix -> word.endsWith(kw + suffix) }
                    } -> 2
                    !exactOnly && normalized.contains(kw) -> 1
                    else -> 0
                }

                val score = if (rank > 0) rank * 100 + kw.length else 0
                if (score > bestScore) {
                    bestScore = score
                    bestIcon = rule.icon
                }
            }
        }
        return bestIcon ?: fallbackIcon
    }
}
