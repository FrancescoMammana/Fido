package it.fido.app.domain

import java.text.Normalizer

/**
 * Negozio conosciuto: nome mostrato, nomi con cui l'utente lo può scrivere e colore della tessera.
 * [text] forza il colore del testo quando quello automatico ([TileColors.textOn]) non è il colore
 * del marchio. [logo] è la chiave del logo incluso nell'app (vedi `ui/LogoResources`), se ce n'è uno
 * (`docs/LOGHI.md`).
 */
data class Brand(
    val name: String,
    val aliases: List<String>,
    val color: Int,
    val text: Int? = null,
    val logo: String? = null,
)

/**
 * Colori delle carte fedeltà più diffuse in Italia, inclusi nell'app: nessuna richiesta in rete.
 * Nomi, colori e, per le catene con logo, il logo. I colori sono un'approssimazione del colore principale del marchio.
 *
 * Il nome della carta corrisponde a un negozio se ne contiene uno dei nomi come parole intere,
 * senza badare a maiuscole, accenti e punteggiatura: «Carta Fidaty Esselunga» → Esselunga.
 * Con più corrispondenze vince il nome più lungo («Brico io» prima di «Brico»).
 */
object BrandCatalog {

    val BRANDS: List<Brand> = listOf(
        // Supermercati e ipermercati.
        Brand("Esselunga", listOf("esselunga", "fidaty"), 0xFF1B4C9A.toInt(), logo = "esselunga"),
        Brand("Coop", listOf("coop", "ipercoop", "socio coop", "unicoop", "novacoop"), 0xFFE2001A.toInt(), logo = "coop"),
        Brand("Conad", listOf("conad", "carta insieme", "spazio conad"), 0xFFE30613.toInt(), logo = "conad"),
        Brand("Carrefour", listOf("carrefour"), 0xFF004E9F.toInt(), logo = "carrefour"),
        Brand("Lidl", listOf("lidl", "lidl plus"), 0xFF0050AA.toInt(), text = 0xFFFFF000.toInt(), logo = "lidl"),
        Brand("Eurospin", listOf("eurospin"), 0xFF0A3A7E.toInt(), logo = "eurospin"),
        Brand("Pam", listOf("pam", "pam panorama", "panorama", "pam local"), 0xFFD2232A.toInt(), logo = "pam"),
        Brand("Despar", listOf("despar", "eurospar", "interspar", "spar"), 0xFF00843D.toInt(), logo = "despar"),
        Brand("Crai", listOf("crai"), 0xFFD7141A.toInt(), logo = "crai"),
        Brand("Sigma", listOf("sigma"), 0xFFE2001A.toInt(), logo = "sigma"),
        Brand("Penny", listOf("penny", "penny market"), 0xFFCD1719.toInt(), logo = "penny"),
        Brand("MD", listOf("md", "md discount"), 0xFFFFD200.toInt(), text = 0xFF003A8C.toInt(), logo = "md"),
        Brand("Famila", listOf("famila"), 0xFFE30613.toInt(), logo = "famila"),
        Brand("Bennet", listOf("bennet"), 0xFFD5001C.toInt(), logo = "bennet"),
        Brand("Iper", listOf("iper", "iper la grande i", "la grande i"), 0xFFE30613.toInt(), logo = "iper"),
        Brand("Tigros", listOf("tigros"), 0xFFE2231A.toInt(), logo = "tigros"),
        Brand("Unes", listOf("unes", "u2"), 0xFFE4002B.toInt(), logo = "unes"),
        Brand("Il Gigante", listOf("gigante", "il gigante"), 0xFFE30613.toInt(), logo = "il_gigante"),
        Brand("Decò", listOf("deco", "superstore deco"), 0xFFE2001A.toInt(), logo = "deco"),
        Brand("Todis", listOf("todis"), 0xFF009846.toInt(), logo = "todis"),
        Brand("Basko", listOf("basko"), 0xFF00599C.toInt(), logo = "basko"),
        Brand("Coal", listOf("coal"), 0xFFE30613.toInt(), logo = "coal"),
        Brand("NaturaSì", listOf("naturasi", "natura si"), 0xFF5E9732.toInt(), logo = "naturasi"),
        Brand("Alì", listOf("ali", "alisupermercati", "ali supermercati", "aliper"), 0xFFE30613.toInt(), logo = "ali"),

        // Casa, bricolage, elettronica.
        Brand("IKEA", listOf("ikea", "ikea family"), 0xFF0058A3.toInt(), text = 0xFFFFDB00.toInt(), logo = "ikea"),
        Brand("Leroy Merlin", listOf("leroy merlin", "leroy"), 0xFF78BE20.toInt(), logo = "leroy_merlin"),
        Brand("OBI", listOf("obi"), 0xFFFF7E21.toInt(), logo = "obi"),
        Brand("Brico io", listOf("brico io", "bricoio"), 0xFFE30613.toInt(), logo = "brico_io"),
        Brand("Bricocenter", listOf("bricocenter", "brico center"), 0xFFE2001A.toInt(), logo = "bricocenter"),
        Brand("MediaWorld", listOf("mediaworld", "media world"), 0xFFDF0000.toInt(), logo = "mediaworld"),
        Brand("Unieuro", listOf("unieuro"), 0xFF00A04A.toInt(), logo = "unieuro"),
        Brand("Euronics", listOf("euronics"), 0xFF003B7E.toInt(), text = 0xFFFFD100.toInt(), logo = "euronics"),
        Brand("Expert", listOf("expert"), 0xFFE2001A.toInt(), logo = "expert"),
        Brand("Kasanova", listOf("kasanova"), 0xFF1C1B1F.toInt(), logo = "kasanova"),
        Brand("Trony", listOf("trony"), 0xFFE30613.toInt(), logo = "trony"),
        Brand("Maisons du Monde", listOf("maisons du monde"), 0xFF1C1B1F.toInt(), logo = "maisons_du_monde"),
        Brand("Casa dell'acqua", listOf("casa dell acqua", "casa acqua"), 0xFF00539B.toInt(), logo = "casa_dell_acqua"),

        // Persona, bellezza, farmacia.
        Brand("Douglas", listOf("douglas"), 0xFF9BDCD2.toInt(), logo = "douglas"),
        Brand("Sephora", listOf("sephora"), 0xFF000000.toInt(), logo = "sephora"),
        Brand("KIKO", listOf("kiko", "kiko milano"), 0xFF1C1B1F.toInt(), logo = "kiko"),
        Brand("Acqua & Sapone", listOf("acqua e sapone", "acqua sapone", "acqua & sapone"), 0xFF00539F.toInt(), logo = "acqua_sapone"),
        Brand("Tigotà", listOf("tigota"), 0xFFE30613.toInt(), logo = "tigota"),
        Brand("Caddy's", listOf("caddy s", "caddys"), 0xFF2E3192.toInt(), logo = "caddys"),
        Brand("Limoni", listOf("limoni"), 0xFF009A44.toInt(), logo = "limoni"),
        Brand("Cisalfa Sport", listOf("cisalfa", "cisalfa sport"), 0xFF1C1B1F.toInt(), logo = "cisalfa"),
        Brand("Conbipel", listOf("conbipel"), 0xFF1C1B1F.toInt(), logo = "conbipel"),
        Brand("Sergent Major", listOf("sergent major"), 0xFF1D2B4F.toInt(), logo = "sergent_major"),
        Brand("Bluespirit", listOf("bluespirit", "blue spirit"), 0xFF1C1B1F.toInt(), logo = "bluespirit"),
        Brand("Pinalli", listOf("pinalli"), 0xFF1C1B1F.toInt(), logo = "pinalli"),

        // Abbigliamento, sport, libri, giochi, animali.
        Brand("Decathlon", listOf("decathlon"), 0xFF0073B5.toInt(), logo = "decathlon"),
        Brand("OVS", listOf("ovs"), 0xFF1C1B1F.toInt(), logo = "ovs"),
        Brand("Coin", listOf("coin"), 0xFF1C1B1F.toInt(), logo = "coin"),
        Brand("H&M", listOf("h m", "hm", "h&m"), 0xFFE50010.toInt(), logo = "hm"),
        Brand("Feltrinelli", listOf("feltrinelli", "carta piu"), 0xFFE30613.toInt(), logo = "feltrinelli"),
        Brand("Mondadori", listOf("mondadori"), 0xFFE84E0F.toInt(), logo = "mondadori"),
        Brand("Giunti", listOf("giunti", "giunti al punto"), 0xFF1C1B1F.toInt(), logo = "giunti"),
        Brand("Toys Center", listOf("toys center"), 0xFF0067B1.toInt(), logo = "toys_center"),
        Brand("Arcaplanet", listOf("arcaplanet"), 0xFF007A3D.toInt(), logo = "arcaplanet"),
        Brand("Isola dei Tesori", listOf("isola dei tesori"), 0xFF0071BC.toInt(), logo = "isola_dei_tesori"),
        Brand("CHE 48", listOf("che 48", "che48"), 0xFFBBCB25.toInt(), logo = "che_48"),
        Brand("DeN", listOf("den", "den store", "denstore"), 0xFF2A2D35.toInt(), logo = "den"),
        Brand("Quartieri", listOf("quartieri"), 0xFF1D1B1C.toInt(), logo = "quartieri"),

        // Viaggi, ristorazione, programmi a punti.
        Brand("Trenitalia", listOf("trenitalia", "cartafreccia", "carta freccia"), 0xFF00775D.toInt(), logo = "trenitalia"),
        Brand("MilleMiglia", listOf("millemiglia", "mille miglia", "alitalia"), 0xFF006643.toInt(), logo = "millemiglia"),
        Brand("Lotteria degli Scontrini", listOf("lotteria", "lotteria degli scontrini", "lotteria scontrini"), 0xFF7E63AF.toInt(), logo = "lotteria_scontrini"),
        Brand("La Piadineria", listOf("piadineria", "la piadineria"), 0xFFC8102E.toInt(), logo = "la_piadineria"),
        Brand("Pollo & Friends", listOf("pollo friends", "pollo e friends", "pollo and friends"), 0xFF73121F.toInt(), logo = "pollo_and_friends"),

        // Carburante e programmi a punti.
        Brand("Payback", listOf("payback"), 0xFF0046AA.toInt(), logo = "payback"),
        Brand("Q8", listOf("q8", "star q8"), 0xFF003C7D.toInt(), text = 0xFFFFD100.toInt(), logo = "q8"),
        Brand("IP", listOf("ip", "ip plus", "ipplus"), 0xFF005CA9.toInt(), logo = "ip"),
    )

    // Prima di `entries`, che li usa durante l'inizializzazione.
    private val COMBINING_MARKS = Regex("\\p{Mn}+")
    private val NON_ALPHANUMERIC = Regex("[^\\p{L}\\p{N}]+")

    private class Entry(val brand: Brand, val alias: String)

    /** Nomi già normalizzati, dal più lungo: il primo che corrisponde è il più specifico. */
    private val entries: List<Entry> = BRANDS
        .flatMap { brand -> brand.aliases.map { Entry(brand, normalize(it)) } }
        .filter { it.alias.isNotEmpty() }
        .sortedByDescending { it.alias.length }

    /** Il negozio con il logo [key], o `null`. */
    fun brandForLogo(key: String): Brand? = BRANDS.firstOrNull { it.logo == key }

    /**
     * Catene con logo, in ordine alfabetico, per la schermata di scelta. [query] cerca nel nome e negli
     * alias con la stessa normalizzazione del riconoscimento, anche a parte di parola; vuota vuol dire tutte.
     */
    fun search(query: String): List<Brand> {
        val wanted = normalize(query)
        return BRANDS
            .filter { it.logo != null }
            .filter { brand ->
                wanted.isEmpty() || (listOf(brand.name) + brand.aliases).any { normalize(it).contains(wanted) }
            }
            .sortedBy { normalize(it.name) }
    }

    /** Il negozio del nome di una carta, o `null` se non è nel catalogo. */
    fun match(cardName: String): Brand? {
        val padded = " ${normalize(cardName)} "
        if (padded.isBlank()) return null
        return entries.firstOrNull { padded.contains(" ${it.alias} ") }?.brand
    }

    /** Minuscole, senza accenti; tutto ciò che non è lettera o cifra diventa uno spazio singolo. */
    internal fun normalize(text: String): String {
        val noAccents = Normalizer.normalize(text, Normalizer.Form.NFD).replace(COMBINING_MARKS, "")
        return noAccents.lowercase().replace(NON_ALPHANUMERIC, " ").trim()
    }
}
