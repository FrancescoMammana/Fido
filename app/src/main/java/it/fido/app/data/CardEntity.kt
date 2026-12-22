package it.fido.app.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import it.fido.app.domain.Card
import it.fido.app.domain.CodeFormat
import it.fido.app.domain.CodeRules
import it.fido.app.domain.LogoChoice

/**
 * Riga della tabella `cards`. Il codice è già normalizzato; l'indice univoco
 * sul codice garantisce che non esistano due carte con lo stesso numero.
 *
 * [position] è l'ordine scelto dall'utente (crescente; a parità vale l'id). [color] è il colore
 * della tessera in ARGB, `null` per il colore automatico. [logo] è il logo scelto (vedi [LogoChoice]),
 * `null` per l'automatico; è la colonna aggiunta dalla versione 3.
 */
@Entity(
    tableName = "cards",
    indices = [Index(value = ["code"], unique = true)],
)
data class CardEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val code: String,
    val format: String,
    @ColumnInfo(defaultValue = "0") val position: Int = 0,
    val color: Int? = null,
    val logo: String? = null,
)

internal fun CardEntity.toDomain(): Card =
    Card(
        id = id,
        name = name,
        code = code,
        format = CodeFormat.entries.firstOrNull { it.name == format } ?: CodeRules.detectLinear(code),
        color = color,
        logo = LogoChoice.fromStored(logo),
    )
