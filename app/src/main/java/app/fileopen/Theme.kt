package app.fileopen

import androidx.compose.runtime.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.TextOverflow
import kotlinx.coroutines.*

val gold = Color(0xFFFFCA36)
val ink = Color(0xFF141416)
val round = RoundedCornerShape(18.dp)
val colors @Composable get() = MaterialTheme.colorScheme

@OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)
@Composable fun PaperTheme(mode:Int, content:@Composable () -> Unit) {
    val night = mode == 0 || mode == 2 && isSystemInDarkTheme()
    val scheme = if(night) darkColorScheme(
        background=ink, surface=ink, surfaceVariant=Color(0xFF222225),
        onSurfaceVariant=Color(0xFFB4B4BD), primary=gold, onPrimary=ink
    ) else lightColorScheme(
        background=Color(0xFFF8F8FA), surface=Color.White, surfaceVariant=Color(0xFFECECEF),
        primary=Color(0xFF765700), onPrimary=Color.White
    )
    val family = FontFamily(Font(R.font.manrope), Font(R.font.manrope, FontWeight.Bold,
        variationSettings=FontVariation.Settings(FontVariation.weight(730))))
    val base = Typography()
    MaterialTheme(colorScheme=scheme, typography=Typography(
        bodyLarge=base.bodyLarge.copy(fontFamily=family),
        bodyMedium=base.bodyMedium.copy(fontFamily=family),
        labelLarge=base.labelLarge.copy(fontFamily=family,fontWeight=FontWeight.Bold),
        titleLarge=base.titleLarge.copy(fontFamily=family,fontWeight=FontWeight.Bold)
    )) { Surface(Modifier.fillMaxSize(), color=scheme.background, content=content) }
}


