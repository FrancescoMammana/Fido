package it.fido.app.ui

import androidx.annotation.DrawableRes
import it.fido.app.R

/**
 * Chiave del logo → risorsa disegnabile. Mappa esplicita: nessun accesso per nome (`getIdentifier`).
 * Fuori dal dominio, perché usa `R`. I file sono `drawable-nodpi/logo_<chiave>.webp`, vedi `docs/LOGHI.md`.
 */
internal object LogoResources {

    private val DRAWABLES: Map<String, Int> = mapOf(
        "acqua_sapone" to R.drawable.logo_acqua_sapone,
        "ali" to R.drawable.logo_ali,
        "bennet" to R.drawable.logo_bennet,
        "brico_io" to R.drawable.logo_brico_io,
        "bricocenter" to R.drawable.logo_bricocenter,
        "carrefour" to R.drawable.logo_carrefour,
        "coal" to R.drawable.logo_coal,
        "coin" to R.drawable.logo_coin,
        "conad" to R.drawable.logo_conad,
        "coop" to R.drawable.logo_coop,
        "crai" to R.drawable.logo_crai,
        "decathlon" to R.drawable.logo_decathlon,
        "deco" to R.drawable.logo_deco,
        "despar" to R.drawable.logo_despar,
        "douglas" to R.drawable.logo_douglas,
        "esselunga" to R.drawable.logo_esselunga,
        "euronics" to R.drawable.logo_euronics,
        "eurospin" to R.drawable.logo_eurospin,
        "expert" to R.drawable.logo_expert,
        "famila" to R.drawable.logo_famila,
        "feltrinelli" to R.drawable.logo_feltrinelli,
        "hm" to R.drawable.logo_hm,
        "ikea" to R.drawable.logo_ikea,
        "ip" to R.drawable.logo_ip,
        "iper" to R.drawable.logo_iper,
        "kiko" to R.drawable.logo_kiko,
        "leroy_merlin" to R.drawable.logo_leroy_merlin,
        "lidl" to R.drawable.logo_lidl,
        "maisons_du_monde" to R.drawable.logo_maisons_du_monde,
        "md" to R.drawable.logo_md,
        "mediaworld" to R.drawable.logo_mediaworld,
        "mondadori" to R.drawable.logo_mondadori,
        "naturasi" to R.drawable.logo_naturasi,
        "obi" to R.drawable.logo_obi,
        "ovs" to R.drawable.logo_ovs,
        "pam" to R.drawable.logo_pam,
        "payback" to R.drawable.logo_payback,
        "penny" to R.drawable.logo_penny,
        "q8" to R.drawable.logo_q8,
        "sephora" to R.drawable.logo_sephora,
        "sigma" to R.drawable.logo_sigma,
        "todis" to R.drawable.logo_todis,
        "unes" to R.drawable.logo_unes,
        "unieuro" to R.drawable.logo_unieuro,
    )

    /** Risorsa del logo con questa chiave, o `null` se la chiave non è conosciuta. */
    @DrawableRes
    fun drawableOf(key: String): Int? = DRAWABLES[key]
}

/** Tag di test dell'immagine del logo nella miniatura dell'elenco. */
internal fun logoTag(key: String): String = "logo_$key"
