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
import org.jetbrains.compose.resources.Font as ResFont

// Android reads the fonts straight from the APK, so they are ready at once.
@Composable
internal actual fun loadFonts(): List<Font>? = listOf(
    ResFont(Res.font.archivo_regular, FontWeight.Normal),
    ResFont(Res.font.archivo_medium, FontWeight.Medium),
    ResFont(Res.font.archivo_semibold, FontWeight.SemiBold),
    ResFont(Res.font.archivo_bold, FontWeight.Bold),
    ResFont(Res.font.archivoexpanded_semibold, FontWeight.SemiBold),
    ResFont(Res.font.archivoexpanded_bold, FontWeight.Bold),
    ResFont(Res.font.archivoexpanded_extrabold, FontWeight.ExtraBold),
)
