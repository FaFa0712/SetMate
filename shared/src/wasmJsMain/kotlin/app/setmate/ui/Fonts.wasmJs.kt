package app.setmate.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontWeight
import app.setmate.res.Res
import app.setmate.res.archivo_bold
import app.setmate.res.archivo_medium
import app.setmate.res.archivo_regular
import app.setmate.res.archivo_semibold
import app.setmate.res.archivoexpanded_bold
import app.setmate.res.archivoexpanded_extrabold
import app.setmate.res.archivoexpanded_semibold
import org.jetbrains.compose.resources.ExperimentalResourceApi
import org.jetbrains.compose.resources.preloadFont

// The web downloads the fonts first, so text never flashes in a fallback font.
@OptIn(ExperimentalResourceApi::class)
@Composable
internal actual fun loadFonts(): List<Font>? {
    val all = listOf(
        preloadFont(Res.font.archivo_regular, FontWeight.Normal),
        preloadFont(Res.font.archivo_medium, FontWeight.Medium),
        preloadFont(Res.font.archivo_semibold, FontWeight.SemiBold),
        preloadFont(Res.font.archivo_bold, FontWeight.Bold),
        preloadFont(Res.font.archivoexpanded_semibold, FontWeight.SemiBold),
        preloadFont(Res.font.archivoexpanded_bold, FontWeight.Bold),
        preloadFont(Res.font.archivoexpanded_extrabold, FontWeight.ExtraBold),
    ).map { it.value }
    return if (all.any { it == null }) null else all.filterNotNull()
}
