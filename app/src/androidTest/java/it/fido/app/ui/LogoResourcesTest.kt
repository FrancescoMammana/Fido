package it.fido.app.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import it.fido.app.domain.BrandCatalog
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Ogni logo del catalogo deve caricarsi dalle risorse e, disegnato su una bitmap trasparente,
 * lasciare almeno un pixel visibile: un tracciato vettoriale sbagliato si scopre solo così.
 */
@RunWith(AndroidJUnit4::class)
class LogoResourcesTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun everyCatalogLogoLoadsAndDrawsVisiblePixels() {
        val failed = BrandCatalog.BRANDS
            .mapNotNull { it.logo }
            .filter { !drawsVisiblePixels(it) }

        assertTrue("Loghi che non si caricano o non disegnano nulla: ${failed.joinToString(", ")}", failed.isEmpty())
    }

    /** `false` se la chiave non ha risorsa, se il disegno fallisce o se la bitmap resta trasparente. */
    private fun drawsVisiblePixels(key: String): Boolean {
        val resId = LogoResources.drawableOf(key) ?: return false
        return try {
            val drawable = context.getDrawable(resId) ?: return false
            val width = drawable.intrinsicWidth.coerceAtLeast(1)
            val height = drawable.intrinsicHeight.coerceAtLeast(1)
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            drawable.setBounds(0, 0, width, height)
            drawable.draw(Canvas(bitmap))
            val pixels = IntArray(width * height)
            bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
            bitmap.recycle()
            pixels.any { Color.alpha(it) != 0 }
        } catch (e: RuntimeException) {
            false
        }
    }
}
