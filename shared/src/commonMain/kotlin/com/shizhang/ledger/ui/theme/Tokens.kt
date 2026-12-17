package com.shizhang.ledger.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.shizhang.ledger.generated.resources.Res
import com.shizhang.ledger.generated.resources.jetbrains_mono_extrabold
import com.shizhang.ledger.generated.resources.jetbrains_mono_regular
import com.shizhang.ledger.generated.resources.jetbrains_mono_semibold
import com.shizhang.ledger.generated.resources.noto_sans_sc_black
import com.shizhang.ledger.generated.resources.noto_sans_sc_bold
import com.shizhang.ledger.generated.resources.noto_sans_sc_medium
import com.shizhang.ledger.generated.resources.noto_sans_sc_regular
import com.shizhang.ledger.generated.resources.noto_serif_sc_black
import com.shizhang.ledger.generated.resources.noto_serif_sc_semibold
import org.jetbrains.compose.resources.Font

object C {
    val paper = Color(0xFFFBF5E6)
    val paper2 = Color(0xFFFFFBF1)
    val ink = Color(0xFF1B1712)
    val ink2 = Color(0xFF3F3A2D)
    val muted = Color(0xFF7C715B)
    val line = Color(0xFFCFC2A9)
    val red = Color(0xFFD94934)
    val redDeep = Color(0xFFC5402C)
    val green = Color(0xFF1E6B4E)
    val blue = Color(0xFF2D58AE)
    val ochre = Color(0xFFC68018)
    val grey = Color(0xFF8E8573)
    val gold = Color(0xFFC9A55C)
    val board = Color(0xFFE7DDC7)
    val sheet = Color(0xFFF8F2E3)
    val night = Color(0xFF17140F)
    val nightText = Color(0xFFF8F2E2)
    val nightText2 = Color(0xFFF6F0DE)
    val tab = Color(0xFF3A3226)
    val softGold = Color(0xFFEDE2CC)
}

data class AppFonts(
    val serif600: FontFamily,
    val serif900: FontFamily,
    val sans400: FontFamily,
    val sans500: FontFamily,
    val sans700: FontFamily,
    val sans900: FontFamily,
    val mono400: FontFamily,
    val mono600: FontFamily,
    val mono800: FontFamily,
)

val LocalFonts = staticCompositionLocalOf<AppFonts> {
    error("AppFonts not provided")
}

@Composable
fun rememberAppFonts(): AppFonts {
    val serif600 = FontFamily(Font(Res.font.noto_serif_sc_semibold, FontWeight.SemiBold))
    val serif900 = FontFamily(Font(Res.font.noto_serif_sc_black, FontWeight.Black))
    val sans400 = FontFamily(Font(Res.font.noto_sans_sc_regular, FontWeight.Normal))
    val sans500 = FontFamily(Font(Res.font.noto_sans_sc_medium, FontWeight.Medium))
    val sans700 = FontFamily(Font(Res.font.noto_sans_sc_bold, FontWeight.Bold))
    val sans900 = FontFamily(Font(Res.font.noto_sans_sc_black, FontWeight.Black))
    val mono400 = FontFamily(Font(Res.font.jetbrains_mono_regular, FontWeight.Normal))
    val mono600 = FontFamily(Font(Res.font.jetbrains_mono_semibold, FontWeight.SemiBold))
    val mono800 = FontFamily(Font(Res.font.jetbrains_mono_extrabold, FontWeight.ExtraBold))
    return AppFonts(serif600, serif900, sans400, sans500, sans700, sans900, mono400, mono600, mono800)
}