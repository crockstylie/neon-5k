package fr.antoinehory.neon5k.ui.components

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventTimeoutCancellationException
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import fr.antoinehory.neon5k.domain.model.EntropySnapshot
import fr.antoinehory.neon5k.ui.theme.LocalNeon5KColors
import kotlinx.coroutines.delay
import kotlin.math.floor

/**
 * Forme chanfreinée style terminal cyberpunk / pixel art.
 */
val CyberCutShape = CutCornerShape(topStart = 8.dp, bottomEnd = 8.dp)

/**
 * Identifiants des icônes Pixel Art `8×8` dessinées sur `Canvas` pour les boutons et en-têtes.
 */
enum class PixelIconId {
    PLAY,
    GAMEPAD,
    BOLT,
    PALETTE,
    TROPHY,
    BOOK,
    INFO,
    DICE,
    SPARKLE,
    CHAOS,
    BACK,
    HEART,
    STAR,
    GRID,
    EXPORT
}

/**
 * Sprites constants `8×8` pour les icônes Pixel Art des boutons (`1` = pixel allumé, `0` = transparent).
 */
private object PixelButtonIconSprites {
    const val GRID = 8

    private fun parse8x8(rows: List<String>): IntArray {
        val result = IntArray(64)
        for (y in 0 until 8) {
            val row = rows.getOrElse(y) { "........" }
            for (x in 0 until 8) {
                result[y * 8 + x] = if (row.getOrElse(x) { '.' } == '#') 1 else 0
            }
        }
        return result
    }

    val PLAY = parse8x8(
        listOf(
            ".##.....",
            ".####...",
            ".#####..",
            ".######.",
            ".######.",
            ".#####..",
            ".####...",
            ".##....."
        )
    )

    val GAMEPAD = parse8x8(
        listOf(
            "........",
            ".######.",
            "########",
            "#.#..#.#",
            "########",
            "###..###",
            "##....##",
            "........"
        )
    )

    val BOLT = parse8x8(
        listOf(
            "....###.",
            "...###..",
            "..###...",
            ".######.",
            "...###..",
            "..###...",
            ".###....",
            "##......"
        )
    )

    val PALETTE = parse8x8(
        listOf(
            "..####..",
            ".##..##.",
            "##.#..##",
            "##...###",
            "##.#....",
            ".###.##.",
            "..#####.",
            "........"
        )
    )

    val TROPHY = parse8x8(
        listOf(
            "########",
            "#.#..#.#",
            "#.####.#",
            "..####..",
            "...##...",
            "...##...",
            "..####..",
            ".######."
        )
    )

    val BOOK = parse8x8(
        listOf(
            ".######.",
            "##....#.",
            "#.###.#.",
            "#.....#.",
            "#.###.#.",
            "#.....#.",
            "##.####.",
            ".######."
        )
    )

    val INFO = parse8x8(
        listOf(
            "..####..",
            ".#.##.#.",
            "#......#",
            "#..##..#",
            "#..##..#",
            "#..##..#",
            ".#.###..",
            "..####.."
        )
    )

    val DICE = parse8x8(
        listOf(
            ".######.",
            "########",
            "##.##.##",
            "########",
            "###..###",
            "##.##.##",
            "########",
            ".######."
        )
    )

    val SPARKLE = parse8x8(
        listOf(
            "...##...",
            "...##...",
            ".######.",
            "########",
            ".######.",
            "...##...",
            "...##...",
            "........"
        )
    )

    val CHAOS = parse8x8(
        listOf(
            "#..##..#",
            ".#.&&.#.".replace('&', '#'),
            "..####..",
            "########",
            "..####..",
            ".#.##.#.",
            "#..##..#",
            "........"
        )
    )

    val BACK = parse8x8(
        listOf(
            "...##...",
            "..##....",
            ".##.....",
            "########",
            "########",
            ".##.....",
            "..##....",
            "...##..."
        )
    )

    val HEART = parse8x8(
        listOf(
            ".##..##.",
            "########",
            "########",
            "########",
            ".######.",
            "..####..",
            "...##...",
            "........"
        )
    )

    val STAR = parse8x8(
        listOf(
            "...##...",
            "..####..",
            "########",
            ".######.",
            "..####..",
            ".##..##.",
            "##....##",
            "........"
        )
    )

    val GRID_ICON = parse8x8(
        listOf(
            "###..###",
            "###..###",
            "###..###",
            "........",
            "........",
            "###..###",
            "###..###",
            "###..###"
        )
    )

    val EXPORT = parse8x8(
        listOf(
            "...##...",
            "..####..",
            ".##..##.",
            "...##...",
            "...##...",
            "#..##..#",
            "########",
            ".######."
        )
    )

    fun forId(id: PixelIconId): IntArray = when (id) {
        PixelIconId.PLAY -> PLAY
        PixelIconId.GAMEPAD -> GAMEPAD
        PixelIconId.BOLT -> BOLT
        PixelIconId.PALETTE -> PALETTE
        PixelIconId.TROPHY -> TROPHY
        PixelIconId.BOOK -> BOOK
        PixelIconId.INFO -> INFO
        PixelIconId.DICE -> DICE
        PixelIconId.SPARKLE -> SPARKLE
        PixelIconId.CHAOS -> CHAOS
        PixelIconId.BACK -> BACK
        PixelIconId.HEART -> HEART
        PixelIconId.STAR -> STAR
        PixelIconId.GRID -> GRID_ICON
        PixelIconId.EXPORT -> EXPORT
    }
}

/**
 * Icône Pixel Art `8×8` dessinée sur `Canvas` sans allocation mémoire.
 */
@Composable
fun PixelIconCanvas(
    icon: PixelIconId,
    tint: Color,
    modifier: Modifier = Modifier,
    iconSize: Dp = 15.dp
) {
    val sprite = remember(icon) { PixelButtonIconSprites.forId(icon) }
    Canvas(modifier = modifier.size(iconSize)) {
        val grid = PixelButtonIconSprites.GRID
        val px = floor(size.minDimension / grid.toFloat()).coerceAtLeast(1f)
        val total = px * grid
        val startX = floor((size.width - total) / 2f)
        val startY = floor((size.height - total) / 2f)
        val cellSize = Size(px, px)

        for (y in 0 until grid) {
            val rowOffset = y * grid
            val drawY = startY + y * px
            for (x in 0 until grid) {
                if (sprite[rowOffset + x] == 1) {
                    drawRect(
                        color = tint,
                        topLeft = Offset(startX + x * px, drawY),
                        size = cellSize
                    )
                }
            }
        }
    }
}

/**
 * Barre supérieure harmonisée pour toutes les sous-activités de Neon 5K :
 * - Bouton retour compact avec icône pixel-art `BACK` à gauche,
 * - Espacement garanti (`12.dp`) pour éviter tout tassement,
 * - Cartouche de titre chanfreiné sur **1 seule ligne** (`titleMedium`, `maxLines = 1`, `TextOverflow.Ellipsis`) avec icône pixel-art dédiée.
 */
@Composable
fun NeonSubScreenTopBar(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    icon: PixelIconId? = null,
    backLabel: String = "ACCUEIL"
) {
    val colors = LocalNeon5KColors.current
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        PixelButton(
            text = backLabel,
            icon = PixelIconId.BACK,
            onClick = onBack,
            filled = false,
            accentColor = colors.textPrimary
        )

        Row(
            modifier = Modifier
                .weight(1f)
                .background(colors.surface.copy(alpha = 0.85f), CyberCutShape)
                .border(1.dp, colors.primaryNeon.copy(alpha = 0.45f), CyberCutShape)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (icon != null) {
                PixelIconCanvas(
                    icon = icon,
                    tint = colors.secondaryNeon,
                    iconSize = 15.dp
                )
                Spacer(modifier = Modifier.width(8.dp))
            }
            Text(
                text = title.uppercase(),
                style = MaterialTheme.typography.titleMedium,
                color = colors.primaryNeon,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.End
            )
        }
    }
}

/**
 * Enveloppe réutilisable affichant une infobulle Cyberpunk (tooltip) avec l'intitulé complet lors d'un appui long.
 *
 * - Observe le geste sur [PointerEventPass.Initial] sans interférer avec les clics courts ni le défilement vertical.
 * - Consomme le relâchement après un appui long afin de ne pas déclencher l'action du bouton par erreur.
 * - Propage intégralement les contraintes de taille (`propagateMinConstraints = true`) afin de respecter
 *   `Modifier.weight(1f)`, `Modifier.fillMaxWidth()` et le dimensionnement naturel dans `FlowRow`.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NeonLongPressTooltip(
    tooltipText: String,
    modifier: Modifier = Modifier,
    accentColor: Color = LocalNeon5KColors.current.primaryNeon,
    content: @Composable () -> Unit
) {
    val colors = LocalNeon5KColors.current
    val view = LocalView.current
    var showTooltip by remember { mutableStateOf(false) }
    var tooltipVersion by remember { mutableIntStateOf(0) }
    val positionProvider = TooltipDefaults.rememberTooltipPositionProvider(
        positioning = TooltipAnchorPosition.Above,
        spacingBetweenTooltipAndAnchor = 6.dp
    )

    LaunchedEffect(showTooltip, tooltipVersion) {
        if (showTooltip) {
            delay(2600L)
            showTooltip = false
        }
    }

    Box(
        modifier = modifier.pointerInput(tooltipText) {
            if (tooltipText.isBlank()) return@pointerInput
            val longPressTimeout = viewConfiguration.longPressTimeoutMillis
            val touchSlop = viewConfiguration.touchSlop
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                val downPos = down.position
                var cancelledOrMoved = false
                try {
                    withTimeout(longPressTimeout) {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val change = event.changes.firstOrNull { it.id == down.id }
                            if (change == null || !change.pressed) {
                                cancelledOrMoved = true
                                break
                            }
                            if ((change.position - downPos).getDistance() > touchSlop) {
                                cancelledOrMoved = true
                                break
                            }
                        }
                    }
                } catch (_: PointerEventTimeoutCancellationException) {
                    if (!cancelledOrMoved) {
                        view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                        showTooltip = true
                        tooltipVersion++
                        // Consomme la suite du geste jusqu'au relâchement pour ne pas déclencher onClick
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val change = event.changes.firstOrNull { it.id == down.id }
                            if (change == null) break
                            change.consume()
                            if (!change.pressed) break
                        }
                    }
                }
            }
        },
        propagateMinConstraints = true
    ) {
        content()

        if (showTooltip && tooltipText.isNotBlank()) {
            Popup(
                popupPositionProvider = positionProvider,
                onDismissRequest = { showTooltip = false },
                properties = PopupProperties(focusable = false)
            ) {
                Surface(
                    shape = CyberCutShape,
                    color = colors.background.copy(alpha = 0.96f),
                    border = BorderStroke(1.2.dp, accentColor),
                    shadowElevation = 8.dp,
                    modifier = Modifier
                        .padding(horizontal = 8.dp)
                        .widthIn(max = 280.dp)
                ) {
                    Text(
                        text = tooltipText,
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textPrimary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                    )
                }
            }
        }
    }
}

/**
 * Bouton principal à bordure néon, coins chanfreinés, icône Pixel Art optionnelle
 * et infobulle (tooltip) automatique à l'appui long affichant son intitulé complet.
 */
@Composable
fun PixelButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    accentColor: Color = LocalNeon5KColors.current.primaryNeon,
    filled: Boolean = true,
    icon: PixelIconId? = null,
    tooltipText: String? = null
) {
    val colors = LocalNeon5KColors.current
    val effectiveTint = if (enabled) accentColor else colors.textMuted.copy(alpha = 0.4f)
    val resolvedTooltip = tooltipText ?: text

    NeonLongPressTooltip(
        tooltipText = resolvedTooltip,
        accentColor = accentColor,
        modifier = modifier
    ) {
        if (filled) {
            Button(
                onClick = onClick,
                enabled = enabled,
                shape = CyberCutShape,
                border = BorderStroke(
                    width = 1.5.dp,
                    color = if (enabled) accentColor else colors.textMuted.copy(alpha = 0.3f)
                ),
                colors = ButtonDefaults.buttonColors(
                    containerColor = accentColor.copy(alpha = 0.22f),
                    contentColor = accentColor,
                    disabledContainerColor = colors.surface.copy(alpha = 0.4f),
                    disabledContentColor = colors.textMuted.copy(alpha = 0.4f)
                ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 11.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    if (icon != null) {
                        PixelIconCanvas(
                            icon = icon,
                            tint = effectiveTint,
                            iconSize = 15.dp
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text(
                        text = text.uppercase(),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            OutlinedButton(
                onClick = onClick,
                enabled = enabled,
                shape = CyberCutShape,
                border = BorderStroke(
                    width = 1.dp,
                    color = if (enabled) accentColor.copy(alpha = 0.80f) else colors.textMuted.copy(alpha = 0.25f)
                ),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = colors.surface.copy(alpha = 0.55f),
                    contentColor = accentColor,
                    disabledContentColor = colors.textMuted.copy(alpha = 0.4f)
                ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    if (icon != null) {
                        PixelIconCanvas(
                            icon = icon,
                            tint = effectiveTint,
                            iconSize = 14.dp
                        )
                        Spacer(modifier = Modifier.width(7.dp))
                    }
                    Text(
                        text = text.uppercase(),
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

/**
 * Panneau encadré dans l'esthétique terminal cyberpunk.
 */
@Composable
fun CyberPanel(
    modifier: Modifier = Modifier,
    borderColor: Color = LocalNeon5KColors.current.primaryNeon.copy(alpha = 0.35f),
    content: @Composable () -> Unit
) {
    val colors = LocalNeon5KColors.current
    Box(
        modifier = modifier
            .background(color = colors.surface, shape = CyberCutShape)
            .border(width = 1.dp, color = borderColor, shape = CyberCutShape)
            .padding(12.dp)
    ) {
        content()
    }
}

/**
 * Surcouche CRT Scanlines subtile et non-interactive dessinée par-dessus l'écran si `showScanlines == true`.
 */
@Composable
fun ScanlineOverlay(
    modifier: Modifier = Modifier
) {
    val colors = LocalNeon5KColors.current
    if (!colors.showScanlines) return

    Canvas(modifier = modifier.fillMaxSize()) {
        val stepPx = 6.dp.toPx().coerceAtLeast(4f)
        val lineHeight = 1.dp.toPx().coerceAtLeast(1f)
        val scanlineColor = Color.Black.copy(alpha = 0.14f)
        var y = 0f
        while (y < size.height) {
            drawRect(
                color = scanlineColor,
                topLeft = Offset(0f, y),
                size = Size(size.width, lineHeight)
            )
            y += stepPx
        }
    }
}

/**
 * Modale « Trace d'Entropie » affichant les mesures matérielles (gyroscope, accéléromètre, horloge nano, tactile, sel)
 * et le hash `SHA-256` ayant généré le dernier lancer de dés.
 */
@Composable
fun EntropyBadgeDialog(
    snapshot: EntropySnapshot,
    onDismiss: () -> Unit
) {
    val colors = LocalNeon5KColors.current
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = CyberCutShape,
            color = colors.background,
            border = BorderStroke(1.5.dp, colors.primaryNeon)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "TRACE D'ENTROPIE ${snapshot.shortHashHex}",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.primaryNeon
                    )
                    Text(
                        text = "LANCER #${snapshot.rollCounter}",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.secondaryNeon
                    )
                }

                Text(
                    text = "Ce lancer a été forgé par hachage SHA-256 à partir des signaux physiques et temporels capturés à l'instant exact du tirage :",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textMuted
                )

                CyberPanel(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = colors.primaryNeon.copy(alpha = 0.25f)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        EntropyLine(label = "GYROSCOPE", value = snapshot.gyroSummary)
                        EntropyLine(label = "ACCÉLÉROMÈTRE", value = snapshot.accelSummary)
                        EntropyLine(label = "HORLOGE NANO", value = snapshot.timingSummary)
                        EntropyLine(label = "DÉCLENCHEUR", value = snapshot.touchSummary)
                        EntropyLine(label = "SEL CSPRNG", value = "0x${snapshot.saltHex}")
                        EntropyLine(label = "SEED 64-BIT", value = snapshot.seed.toString())
                    }
                }

                Text(
                    text = "SHA-256 : ${snapshot.fullHashHex}",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.primaryNeon.copy(alpha = 0.85f)
                )

                PixelButton(
                    text = "FERMER LE TERMINAL",
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth(),
                    accentColor = colors.primaryNeon
                )
            }
        }
    }
}

@Composable
private fun EntropyLine(
    label: String,
    value: String
) {
    val colors = LocalNeon5KColors.current
    Column {
        Text(
            text = "[$label]",
            style = MaterialTheme.typography.labelSmall,
            color = colors.secondaryNeon
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textPrimary
        )
    }
}
