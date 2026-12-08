package lu.fisch.canze.androidauto

import android.app.Application
import android.graphics.Bitmap
import androidx.compose.ui.graphics.toArgb
import java.io.File
import lu.fisch.canze.domain.driving.eco.EcoState
import lu.fisch.canze.ui.theme.modern.DataColors
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The pane images of Android Auto: size and the colours in key places; the images go to build/aa for a look. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35])
class AaImageRendererTest {
    private fun save(name: String, bitmap: Bitmap) {
        val dir = File("build/aa").apply { mkdirs() }
        File(dir, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test
    fun gaugeTintsTheDiscWithTheEcoState() {
        val eco = AaImageRenderer.render(AaImage.Gauge(24.0, EcoState.ECO, "92"), dark = true)
        val neutral = AaImageRenderer.render(AaImage.Gauge(null, EcoState.NEUTRAL, "-"), dark = true)
        save("gauge_eco", eco)

        assertEquals(AaImageRenderer.SIZE, eco.width)
        assertEquals(AaImageRenderer.SIZE, eco.height)
        // a point of the disc away from the text
        assertNotEquals(eco.getPixel(150, 90), neutral.getPixel(150, 90))
    }

    @Test
    fun heatmapGoesFromTheLowToTheHighColour() {
        val cells = List(96) { 3.84 + it * 0.0002 }
        val bitmap = AaImageRenderer.render(AaImage.Heatmap(cells), dark = true)
        save("heatmap", bitmap)

        val gap = AaImageRenderer.SIZE * 0.01f
        val cell = (AaImageRenderer.SIZE - gap * 13) / 12
        val top = (AaImageRenderer.SIZE - 8 * (cell + gap)) / 2
        // the middle of the first and of the last cell
        assertEquals(DataColors.heatLow.toArgb(), bitmap.getPixel((gap + cell / 2).toInt(), (top + cell / 2).toInt()))
        assertEquals(DataColors.heatHigh.toArgb(), bitmap.getPixel((gap + 11 * (cell + gap) + cell / 2).toInt(), (top + 7 * (cell + gap) + cell / 2).toInt()))
    }

    @Test
    fun powerPlotDrawsTheLineInTheEnergyColour() {
        val points = (0..40).map { it * 60_000L to 21.6 }
        val bitmap = AaImageRenderer.render(AaImage.PowerPlot(points, 40 * 60_000L, 40 * 60_000L), dark = false)
        save("power_plot", bitmap)

        // 21.6 of 30 kW: the line at 28 % from the top
        val y = (AaImageRenderer.SIZE * (1 - 21.6 / 30)).toInt()
        assertEquals(DataColors.energyIn.toArgb(), bitmap.getPixel(AaImageRenderer.SIZE / 2, y))
    }
}
