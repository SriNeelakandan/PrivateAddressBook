package com.privateaddressbook

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.privateaddressbook.data.ContactWithPhones

private val Paper = Color(0xFFF4ECD8)
private val Card = Color(0xFFEBE0C6)
private val Ink = Color(0xFF2B2418)
private val Maroon = Color(0xFF7A2E22)
private val Night = Color(0xFF1D1A15)
private val NightCard = Color(0xFF2B261E)
private val Cream = Color(0xFFEDE3CC)
private val Amber = Color(0xFFE0A458)

private val light = lightColorScheme(primary = Maroon, onPrimary = Paper, primaryContainer = Maroon,
    onPrimaryContainer = Paper, background = Paper, onBackground = Ink, surface = Paper,
    onSurface = Ink, onSurfaceVariant = Ink, surfaceContainer = Card, surfaceContainerHigh = Card,
    outline = Color(0xFF8A7B5C), outlineVariant = Color(0xFFBCAE8C))
private val dark = darkColorScheme(primary = Amber, onPrimary = Night, primaryContainer = Amber,
    onPrimaryContainer = Night, background = Night, onBackground = Cream, surface = Night,
    onSurface = Cream, onSurfaceVariant = Cream, surfaceContainer = NightCard,
    surfaceContainerHigh = NightCard, outline = Color(0xFF8F836A), outlineVariant = Color(0xFF4A4335))

private fun TextStyle.serif() = copy(fontFamily = FontFamily.Serif)

/** mode: 0 system, 1 light, 2 dark */
@Composable
fun RetroTheme(mode: Int, content: @Composable () -> Unit) {
    val isDark = if (mode == 0) isSystemInDarkTheme() else mode == 2
    val view = LocalView.current
    SideEffect {
        val bars = WindowCompat.getInsetsController((view.context as Activity).window, view)
        bars.isAppearanceLightStatusBars = !isDark
        bars.isAppearanceLightNavigationBars = !isDark
    }
    val t = Typography()
    val type = t.copy(headlineMedium = t.headlineMedium.serif(), headlineSmall = t.headlineSmall.serif(),
        titleLarge = t.titleLarge.serif(), titleMedium = t.titleMedium.serif(),
        bodyLarge = t.bodyLarge.serif(), bodyMedium = t.bodyMedium.serif(),
        bodySmall = t.bodySmall.serif(), labelLarge = t.labelLarge.serif())
    val corner = RoundedCornerShape(4.dp)
    MaterialTheme(colorScheme = if (isDark) dark else light, typography = type,
        shapes = Shapes(corner, corner, corner, corner, corner)) {
        Surface(Modifier.fillMaxSize(), content = content)
    }
}

@Composable
fun Masthead() {
    Column(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        HorizontalDivider(thickness = 3.dp, color = MaterialTheme.colorScheme.onBackground)
        Text("ADDRESS BOOK", style = MaterialTheme.typography.headlineMedium)
        Text("Your Contacts. Your Device. Your Privacy.", style = MaterialTheme.typography.bodySmall)
        HorizontalDivider(Modifier.padding(top = 4.dp), color = MaterialTheme.colorScheme.onBackground)
    }
}

fun initial(c: ContactWithPhones): String =
    c.contact.name.firstOrNull()?.takeIf { it.isLetter() }?.uppercase() ?: "#"

@Composable
fun LetterHeader(letter: String) {
    Surface(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surfaceContainer) {
        Text(letter, Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleLarge)
    }
}

@Composable
fun Settings(vm: ContactsViewModel, all: List<ContactWithPhones>, theme: Int, onTheme: (Int) -> Unit) {
    Column(Modifier.verticalScroll(rememberScrollState())) {
        Text("Theme", style = MaterialTheme.typography.titleLarge)
        listOf("System", "Light", "Dark").forEachIndexed { i, label ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                RadioButton(selected = theme == i, onClick = { onTheme(i) })
                TextButton(onClick = { onTheme(i) }) { Text(label) }
            }
        }
        HorizontalDivider()
        Text("Import and export", style = MaterialTheme.typography.titleLarge)
        TransferBar(vm)
        Text("All contacts")
        ExportBar(all)
        Text("Favourites only")
        ExportBar(all.filter { it.contact.isFavourite })
        HorizontalDivider()
        Text("Privacy", style = MaterialTheme.typography.titleLarge)
        Text("No internet permission. Contacts are stored encrypted on this device. Exported files are not encrypted.")
    }
}
