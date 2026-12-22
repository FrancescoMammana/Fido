package it.fido.app.ui

import androidx.annotation.DrawableRes
import it.fido.app.R

/**
 * Chiave del logo → risorsa disegnabile. Mappa esplicita: nessun accesso per nome (`getIdentifier`).
 * Fuori dal dominio, perché usa `R`. I file sono `drawable-nodpi/logo_<chiave>.webp` o vettoriali
 * `drawable/logo_<chiave>.xml`, vedi `docs/LOGHI.md`.
 */
internal object LogoResources {

    private val DRAWABLES: Map<String, Int> = mapOf(
        "acqua_sapone" to R.drawable.logo_acqua_sapone,
        "ali" to R.drawable.logo_ali,
        "arcaplanet" to R.drawable.logo_arcaplanet,
        "basko" to R.drawable.logo_basko,
        "bennet" to R.drawable.logo_bennet,
        "bluespirit" to R.drawable.logo_bluespirit,
        "brico_io" to R.drawable.logo_brico_io,
        "bricocenter" to R.drawable.logo_bricocenter,
        "caddys" to R.drawable.logo_caddys,
        "carrefour" to R.drawable.logo_carrefour,
        "casa_dell_acqua" to R.drawable.logo_casa_dell_acqua,
        "che_48" to R.drawable.logo_che_48,
        "cisalfa" to R.drawable.logo_cisalfa,
        "coal" to R.drawable.logo_coal,
        "coin" to R.drawable.logo_coin,
        "conad" to R.drawable.logo_conad,
        "conbipel" to R.drawable.logo_conbipel,
        "coop" to R.drawable.logo_coop,
        "crai" to R.drawable.logo_crai,
        "decathlon" to R.drawable.logo_decathlon,
        "deco" to R.drawable.logo_deco,
        "den" to R.drawable.logo_den,
        "despar" to R.drawable.logo_despar,
        "douglas" to R.drawable.logo_douglas,
        "esselunga" to R.drawable.logo_esselunga,
        "euronics" to R.drawable.logo_euronics,
        "eurospin" to R.drawable.logo_eurospin,
        "expert" to R.drawable.logo_expert,
        "famila" to R.drawable.logo_famila,
        "feltrinelli" to R.drawable.logo_feltrinelli,
        "giunti" to R.drawable.logo_giunti,
        "hm" to R.drawable.logo_hm,
        "ikea" to R.drawable.logo_ikea,
        "il_gigante" to R.drawable.logo_il_gigante,
        "ip" to R.drawable.logo_ip,
        "iper" to R.drawable.logo_iper,
        "isola_dei_tesori" to R.drawable.logo_isola_dei_tesori,
        "kasanova" to R.drawable.logo_kasanova,
        "kiko" to R.drawable.logo_kiko,
        "la_piadineria" to R.drawable.logo_la_piadineria,
        "leroy_merlin" to R.drawable.logo_leroy_merlin,
        "lidl" to R.drawable.logo_lidl,
        "limoni" to R.drawable.logo_limoni,
        "lotteria_scontrini" to R.drawable.logo_lotteria_scontrini,
        "maisons_du_monde" to R.drawable.logo_maisons_du_monde,
        "md" to R.drawable.logo_md,
        "mediaworld" to R.drawable.logo_mediaworld,
        "millemiglia" to R.drawable.logo_millemiglia,
        "mondadori" to R.drawable.logo_mondadori,
        "naturasi" to R.drawable.logo_naturasi,
        "obi" to R.drawable.logo_obi,
        "ovs" to R.drawable.logo_ovs,
        "pam" to R.drawable.logo_pam,
        "payback" to R.drawable.logo_payback,
        "penny" to R.drawable.logo_penny,
        "pinalli" to R.drawable.logo_pinalli,
        "pollo_and_friends" to R.drawable.logo_pollo_and_friends,
        "q8" to R.drawable.logo_q8,
        "quartieri" to R.drawable.logo_quartieri,
        "sephora" to R.drawable.logo_sephora,
        "sergent_major" to R.drawable.logo_sergent_major,
        "sigma" to R.drawable.logo_sigma,
        "tigota" to R.drawable.logo_tigota,
        "tigros" to R.drawable.logo_tigros,
        "todis" to R.drawable.logo_todis,
        "toys_center" to R.drawable.logo_toys_center,
        "trenitalia" to R.drawable.logo_trenitalia,
        "trony" to R.drawable.logo_trony,
        "unes" to R.drawable.logo_unes,
        "unieuro" to R.drawable.logo_unieuro,
    )

    /** Risorsa del logo con questa chiave, o `null` se la chiave non è conosciuta. */
    @DrawableRes
    fun drawableOf(key: String): Int? = DRAWABLES[key]
}

/** Tag di test dell'immagine del logo nella miniatura dell'elenco. */
internal fun logoTag(key: String): String = "logo_$key"
