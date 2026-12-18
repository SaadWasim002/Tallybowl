package app.tallybowl.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.tallybowl.model.*
import java.time.LocalDate
import kotlin.math.roundToInt

import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import app.tallybowl.R
import java.text.DecimalFormat
import java.time.format.DateTimeFormatter
import java.util.Locale

val Pine = Color(0xFF163F34)
val Apricot = Color(0xFFFFBE82)
val Paper = Color(0xFFF9F8F3)
val Ink = Color(0xFF19352D)
val DisplayFont = FontFamily(Font(R.font.fraunces490))
private val TextFont = FontFamily(Font(R.font.dmsans450), Font(R.font.dmsans620, FontWeight.SemiBold))
private val light = lightColorScheme(
    primary = Pine, onPrimary = Color.White, background = Paper, onBackground = Ink,
    surface = Paper, onSurface = Ink, surfaceContainer = Color.White, surfaceContainerLow = Paper,
    secondaryContainer = Color(0xFFE6EEE4), onSecondaryContainer = Pine,
    tertiaryContainer = Color(0xFFF2E8D9), tertiary = Color(0xFF914C28),
    outlineVariant = Color(0xFFDDE4DB), onSurfaceVariant = Color(0xFF56675F),
    outline = Color(0xFF708178), secondary = Color(0xFF29634B)
)
private val dark = darkColorScheme(
    primary = Color(0xFFC9EBD1), onPrimary = Color(0xFF0C2A20), background = Color(0xFF14211D),
    onBackground = Paper, surface = Color(0xFF14211D), onSurface = Paper,
    surfaceContainer = Color(0xFF21322C), surfaceContainerLow = Color(0xFF14211D),
    secondaryContainer = Color(0xFF294336), onSecondaryContainer = Color(0xFFC9EBD1),
    tertiaryContainer = Color(0xFF43392F), tertiary = Color(0xFFFFC79E),
    outlineVariant = Color(0xFF354940), onSurfaceVariant = Color(0xFFADBBB2),
    outline = Color(0xFF93A69B), secondary = Color(0xFFA6D4AE)
)
val colors: ColorScheme @Composable get() = MaterialTheme.colorScheme
private val LocalFoodAtlas = staticCompositionLocalOf<ImageBitmap> { error("Food image missing") }

@Composable
fun Theme(content: @Composable () -> Unit) {
    val base = Typography()
    val typography = remember {
        Typography(
            bodyLarge = base.bodyLarge.copy(fontFamily = TextFont),
            bodyMedium = base.bodyMedium.copy(fontFamily = TextFont),
            bodySmall = base.bodySmall.copy(fontFamily = TextFont),
            labelLarge = base.labelLarge.copy(fontFamily = TextFont, fontWeight = FontWeight.SemiBold),
            labelMedium = base.labelMedium.copy(fontFamily = TextFont),
            labelSmall = base.labelSmall.copy(fontFamily = TextFont)
        )
    }
    val atlas = ImageBitmap.imageResource(R.drawable.meals)
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) dark else light, typography = typography) {
        CompositionLocalProvider(LocalFoodAtlas provides atlas, content = content)
    }
}

enum class Glyph(val path: String) {
    HOME("M3 10.5L12 3L21 10.5V19Q21 21 19 21H15V14H9V21H5Q3 21 3 19Z"),
    BOWL("M2 11H22 A10.3 10.3 0 0 1 2 11 Z M5 11Q7 4 13 7Q18 6 19 11M13 7L18 2M8 20H16"),
    TREND("M3 4V20H21M6 15L11 10L15 13L21 6"),
    SETTINGS("M3 7H6M10 7H21M3 17H14M18 17H21M10 7a2.3 2.3 0 1 1-4.6 0a2.3 2.3 0 0 1 4.6 0M18.5 17a2.3 2.3 0 1 1-4.6 0a2.3 2.3 0 0 1 4.6 0"),
    PLUS("M12 5V19M5 12H19"), MINUS("M5 12H19"),
    ARROW("M4 12H20M14 6L20 12L14 18"), BACK("M20 12H4M10 6L4 12L10 18"), NEXT("M9 5L16 12L9 19"),
    SWAP("M3 8H20L16 4M21 16H4L8 20"), CHECK("M4 12L9 17L20 6"),
    MORE("M5 12h.1M12 12h.1M19 12h.1"),
    CLOSE("M6 6L18 18M6 18L18 6"), HEART("M12 21L3 12C-2 5 7 0 12 7C17 0 26 5 21 12Z")
}

@Composable
fun Symbol(icon: Glyph, size: Int = 21, color: Color = LocalContentColor.current, fill: Boolean = false) {
    val path = remember(icon) { PathParser().parsePathString(icon.path).toPath() }
    Canvas(Modifier.size(size.dp)) {
        scale(this.size.minDimension / 24f, pivot = Offset.Zero) {
            if (fill) drawPath(path, color)
            drawPath(path, color, style = Stroke(1.85f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

@Composable
fun BowlMark() {
    val pine = colors.primary
    Canvas(Modifier.size(36.dp)) {
        scale(size.width / 40, pivot = Offset.Zero) {
            drawCircle(Color(0xFFE99354), 9.2f, Offset(18f, 15f))
            drawPath(PathParser().parsePathString("M2 20H38C36 31 29 36 20 36S4 31 2 20ZM26 17Q26 5 38 4Q37 16 26 17Z").toPath(), pine)
            drawPath(PathParser().parsePathString("M6 24Q17 29 28 21").toPath(), Paper, style = Stroke(1.8f, cap = StrokeCap.Round))
        }
    }
}

@Composable
fun Dish(photo: Int, modifier: Modifier) {
    val atlas = LocalFoodAtlas.current
    val x = listOf(181, 538, 896)[photo % 3]
    val y = listOf(187, 537, 887, 1238)[photo / 3]
    Canvas(modifier.clip(CircleShape)) {
        drawImage(atlas, IntOffset(x - 159, y - 159), IntSize(318, 318),
            dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()), filterQuality = FilterQuality.Medium)
    }
}

@Composable
fun RecipeArt(recipe: Recipe, modifier: Modifier) {
    val photo = recipe.photo
    if (photo != null) {
        Dish(photo, modifier)
    } else {
        Box(modifier.clip(CircleShape).background(colors.secondaryContainer), contentAlignment = Alignment.Center) {
            Symbol(Glyph.BOWL, size = 26, color = colors.primary)
        }
    }
}

fun Modifier.semanticsLabel(label: String) = semantics { contentDescription = label }

@Composable
fun RoundAction(label: String, icon: Glyph, plain: Boolean = false, filled: Boolean = false, onClick: () -> Unit) {
    IconButton(onClick, Modifier.size(48.dp).semantics { contentDescription = label },
        colors = IconButtonDefaults.iconButtonColors(
            containerColor = if (plain) Color.Transparent else colors.secondaryContainer,
            contentColor = colors.primary
        )) { Symbol(icon, fill = filled) }
}

@Composable
fun Heading(text: String, size: Int, modifier: Modifier = Modifier) {
    Text(text, modifier, fontFamily = DisplayFont, fontSize = size.sp, lineHeight = (size * 1.1).sp,
        letterSpacing = (-.035 * size).sp)
}

@Composable
fun Detail(text: String, modifier: Modifier = Modifier, color: Color = colors.onSurfaceVariant) {
    Text(text, modifier, color, fontSize = 13.sp, lineHeight = 19.sp)
}

@Composable
fun Eyebrow(text: String, color: Color = colors.tertiary) {
    Text(text.uppercase(Locale.ENGLISH), fontSize = 11.sp, lineHeight = 16.sp, letterSpacing = 1.1.sp,
        fontWeight = FontWeight.SemiBold, color = color)
}

@Composable
fun Primary(label: String, modifier: Modifier = Modifier, icon: Glyph? = null, enabled: Boolean = true, action: () -> Unit) {
    Button(action, modifier.heightIn(min = 50.dp), enabled = enabled,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 11.dp)) {
        if (icon != null) { Symbol(icon, 19); Spacer(Modifier.width(6.dp)) }
        Text(label)
    }
}

@Composable
fun Secondary(label: String, modifier: Modifier = Modifier, icon: Glyph? = null, action: () -> Unit) {
    OutlinedButton(action, modifier.heightIn(min = 50.dp),
        border = BorderStroke(1.dp, colors.outline.copy(alpha = .42f)),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 11.dp)) {
        if (icon != null) { Symbol(icon, 19); Spacer(Modifier.width(6.dp)) }
        Text(label)
    }
}

@Composable
fun Field(label: String, value: String, modifier: Modifier = Modifier, numeric: Boolean = false, set: (String) -> Unit) {
    OutlinedTextField(value, {
        if (numeric) {
            val s = it.replace(',', '.')
            if (s.length <= 8 && s.all { c -> c.isDigit() || c == '.' } && s.count { c -> c == '.' } <= 1) set(s)
        } else if (it.length <= 120) set(it)
    }, modifier.fillMaxWidth(), label = { Text(label) }, singleLine = true, shape = RoundedCornerShape(15.dp),
        keyboardOptions = KeyboardOptions(keyboardType = if (numeric) KeyboardType.Decimal else KeyboardType.Text))
}

@Composable
fun Choices(labels: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().clip(CircleShape).background(colors.secondaryContainer).padding(4.dp)) {
        labels.forEachIndexed { i, title ->
            TextButton({ onSelect(i) }, Modifier.weight(1f).heightIn(min = 48.dp),
                contentPadding = PaddingValues(4.dp),
                colors = ButtonDefaults.textButtonColors(
                    containerColor = if (selected == i) colors.surfaceContainer else Color.Transparent
                )) {
                Text(title, fontSize = 13.sp)
            }
        }
    }
}

@Composable
fun Note(text: String) {
    Detail(text, Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(colors.secondaryContainer).padding(15.dp), colors.primary)
}

fun number(n: Double): String = String.format(Locale.US, "%,d", n.roundToInt())
fun portion(n: Double): String = DecimalFormat("0.##", java.text.DecimalFormatSymbols(Locale.US)).format(n)
fun weight(n: Double): String = String.format(Locale.US, "%.1f", n)
fun date(day: Long, pattern: String = "d MMM yyyy"): String = LocalDate.ofEpochDay(day).format(DateTimeFormatter.ofPattern(pattern, Locale.ENGLISH))
fun amount(item: Item) = item.portionLabel ?: when {
    item.grams -> "${portion(item.amount)} g"
    item.servingName != null -> "${portion(item.amount)} × ${item.servingName}"
    item.amount == 1.0 -> "1 serving"
    else -> "${portion(item.amount)} servings"
}
fun nutrition(item: Item, profile: Profile): String = listOfNotNull(
    if (profile.hideCalories) null else number(item.calories()) + " kcal",
    item.proteinGrams()?.let { number(it) + " g protein" }
).joinToString("  ·  ")
