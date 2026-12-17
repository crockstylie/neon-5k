package fr.antoinehory.neon5k.ui.game

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.antoinehory.neon5k.domain.model.CellLiveTurnState
import fr.antoinehory.neon5k.domain.model.MatchState
import fr.antoinehory.neon5k.domain.model.PalierOrigin
import fr.antoinehory.neon5k.domain.model.PlayerState
import fr.antoinehory.neon5k.domain.model.ScoreSheetCellModel
import fr.antoinehory.neon5k.domain.model.ScoreSheetPalierToken
import fr.antoinehory.neon5k.domain.model.ScoreSheetRowModel
import fr.antoinehory.neon5k.domain.model.ScoreSheetTableModel
import fr.antoinehory.neon5k.domain.model.TurnPhase
import fr.antoinehory.neon5k.domain.rules.BumpOpponentMode
import fr.antoinehory.neon5k.domain.rules.ThreeStrikesMode
import fr.antoinehory.neon5k.ui.components.CyberCutShape
import fr.antoinehory.neon5k.ui.components.CyberPanel
import fr.antoinehory.neon5k.ui.theme.LocalNeon5KColors

/**
 * Tableau central « Feuille de Match » cyberpunk inspiré d'une feuille papier de 5000 :
 * - 1 colonne par joueur (en-tête collant / sticky + scroll horizontal fluide au-delà de 4 joueurs),
 * - 1 ligne par tour de table (`T1`, `T2`, `T3`...) avec défilement automatique vers le tour actif,
 * - encoches (`✕`, `✕✕`, `✕✕✕`) affichées directement en face de chaque score / palier,
 * - effet « feuille papier » : anciens scores et paliers écrasés légèrement barrés pour faire ressortir le score actif,
 * - marqueurs de collision / Chapeau (« Prendre la place / Écrasement ») : infligé (`⚡`), subi (`💥`) et cible imminente (`🎯`),
 * - cellule active « En direct » avec bordure pointillée et pot provisoire (`+350…`) avant validation.
 */
@Composable
fun MatchScoreSheetTable(
    match: MatchState,
    tableModel: ScoreSheetTableModel,
    isExpertMode: Boolean,
    compact: Boolean,
    onOpenFullHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalNeon5KColors.current
    val players = match.players
    val rules = match.rules
    val activeColIndex = match.turn.activePlayerIndex
    val bumpEnabled = rules.bumpOpponentMode != BumpOpponentMode.DISABLED
    val strikesEnabled = rules.threeStrikesMode != ThreeStrikesMode.DISABLED

    val verticalListState = rememberLazyListState()
    val horizontalScrollState = rememberScrollState()

    val currentRowIndex = remember(tableModel.rows) {
        tableModel.rows.indexOfLast { it.isCurrentRound }.takeIf { it >= 0 }
            ?: tableModel.rows.lastIndex.coerceAtLeast(0)
    }

    LaunchedEffect(tableModel.rows.size, currentRowIndex) {
        if (tableModel.rows.isNotEmpty()) {
            verticalListState.animateScrollToItem(currentRowIndex)
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "liveCellPulse")
    val livePulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.55f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 750),
            repeatMode = RepeatMode.Reverse
        ),
        label = "livePulseAlpha"
    )

    CyberPanel(
        modifier = modifier,
        borderColor = if (tableModel.imminentBumpTargetPlayerIds.isNotEmpty()) {
            colors.alertNeon
        } else {
            colors.primaryNeon.copy(alpha = 0.55f)
        }
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 6.dp)
        ) {
            // Barre d'en-tête compacte de la Feuille de Match
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = if (isExpertMode) "FEUILLE // ${players.size}J" else "FEUILLE DE MATCH",
                        style = MaterialTheme.typography.labelLarge,
                        fontSize = if (compact) 11.sp else 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.primaryNeon,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (bumpEnabled) {
                        SheetRuleChip(
                            label = "⚡ CHAPEAU",
                            accent = if (tableModel.imminentBumpTargetPlayerIds.isNotEmpty()) colors.alertNeon else colors.secondaryNeon
                        )
                    }
                    if (strikesEnabled) {
                        SheetRuleChip(
                            label = "✕×3",
                            accent = colors.alertNeon.copy(alpha = 0.85f)
                        )
                    }
                }

                if (isExpertMode) {
                    Box(
                        modifier = Modifier
                            .background(colors.secondaryNeon.copy(alpha = 0.14f), CyberCutShape)
                            .border(1.dp, colors.secondaryNeon.copy(alpha = 0.7f), CyberCutShape)
                            .clickable(onClick = onOpenFullHistory)
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "JOURNAL",
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.secondaryNeon,
                            maxLines = 1
                        )
                    }
                }
            }

            // Zone du tableau (en-tête joueurs collant + lignes LazyColumn synchronisées horizontalement)
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                val turnColWidth = if (compact) 34.dp else 38.dp
                val needsHorizontalScroll = players.size > 4
                val playerColWidth: Dp = if (needsHorizontalScroll) {
                    96.dp
                } else {
                    ((maxWidth - turnColWidth) / players.size.coerceAtLeast(1)).coerceAtLeast(66.dp)
                }
                val totalTableWidth = if (needsHorizontalScroll) {
                    turnColWidth + playerColWidth * players.size
                } else {
                    maxWidth
                }

                val tableModifier = if (needsHorizontalScroll) {
                    Modifier
                        .horizontalScroll(horizontalScrollState)
                        .width(totalTableWidth)
                        .fillMaxHeight()
                } else {
                    Modifier.fillMaxSize()
                }

                // Défilement horizontal automatique vers la colonne du joueur actif (> 4 joueurs)
                val playerColWidthPx = with(androidx.compose.ui.platform.LocalDensity.current) {
                    playerColWidth.toPx()
                }
                val viewportWidthPx = with(androidx.compose.ui.platform.LocalDensity.current) {
                    maxWidth.toPx()
                }
                LaunchedEffect(activeColIndex, needsHorizontalScroll) {
                    if (needsHorizontalScroll) {
                        val targetOffset = ((activeColIndex * playerColWidthPx) - (viewportWidthPx / 2f) + (playerColWidthPx / 2f))
                            .toInt()
                            .coerceAtLeast(0)
                        horizontalScrollState.animateScrollTo(targetOffset)
                    }
                }

                Column(modifier = tableModifier) {
                    // En-tête sticky des joueurs
                    ScoreSheetHeaderRow(
                        players = players,
                        activeColIndex = activeColIndex,
                        isMatchFinished = match.isFinished,
                        imminentTargetIds = tableModel.imminentBumpTargetPlayerIds,
                        turnColWidth = turnColWidth,
                        playerColWidth = playerColWidth,
                        compact = compact
                    )

                    HorizontalDivider(
                        thickness = 1.dp,
                        color = colors.primaryNeon.copy(alpha = 0.45f)
                    )

                    // Lignes des tours de jeu (`T1`, `T2`, ...)
                    LazyColumn(
                        state = verticalListState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    ) {
                        items(
                            items = tableModel.rows,
                            key = { it.roundNumber },
                            contentType = { "score_sheet_row" }
                        ) { row ->
                            ScoreSheetDataRow(
                                row = row,
                                playersCount = players.size,
                                activeColIndex = activeColIndex,
                                isMatchFinished = match.isFinished,
                                turnColWidth = turnColWidth,
                                playerColWidth = playerColWidth,
                                compact = compact,
                                liveAlphaProvider = { livePulseAlpha }
                            )
                            HorizontalDivider(
                                thickness = 0.5.dp,
                                color = colors.textMuted.copy(alpha = 0.16f)
                            )
                        }
                    }
                }
            }

            // Légende micro-compacte en bas du tableau si Chapeau ou Encoches actifs
            if (!compact && (bumpEnabled || strikesEnabled)) {
                val legendParts = buildList {
                    if (strikesEnabled) add("✕ Encoche")
                    if (bumpEnabled) {
                        add("⚡ Chapeau pris")
                        add("💥 Écrasé")
                        add("🎯 Cible")
                    }
                }
                Text(
                    text = legendParts.joinToString("  •  "),
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 10.sp,
                    color = colors.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun SheetRuleChip(
    label: String,
    accent: Color
) {
    Box(
        modifier = Modifier
            .background(accent.copy(alpha = 0.12f), CyberCutShape)
            .border(0.75.dp, accent.copy(alpha = 0.55f), CyberCutShape)
            .padding(horizontal = 5.dp, vertical = 1.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = accent,
            maxLines = 1
        )
    }
}

@Composable
private fun ScoreSheetHeaderRow(
    players: List<PlayerState>,
    activeColIndex: Int,
    isMatchFinished: Boolean,
    imminentTargetIds: Set<Int>,
    turnColWidth: Dp,
    playerColWidth: Dp,
    compact: Boolean
) {
    val colors = LocalNeon5KColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.background.copy(alpha = 0.72f))
            .height(IntrinsicSize.Min),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(turnColWidth)
                .fillMaxHeight()
                .padding(vertical = if (compact) 4.dp else 5.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "#",
                style = MaterialTheme.typography.labelSmall,
                fontSize = if (compact) 10.sp else 11.sp,
                fontWeight = FontWeight.Bold,
                color = colors.textMuted,
                maxLines = 1
            )
        }

        players.forEachIndexed { idx, player ->
            val isActive = !isMatchFinished && idx == activeColIndex
            val isTarget = player.id in imminentTargetIds
            val headerBg = when {
                isTarget -> colors.alertNeon.copy(alpha = 0.22f)
                isActive -> colors.primaryNeon.copy(alpha = 0.16f)
                else -> Color.Transparent
            }
            val nameColor = when {
                isTarget -> colors.alertNeon
                isActive -> colors.primaryNeon
                else -> colors.textPrimary
            }
            Box(
                modifier = Modifier
                    .width(playerColWidth)
                    .fillMaxHeight()
                    .background(headerBg)
                    .drawBehind {
                        drawLine(
                            color = colors.textMuted.copy(alpha = 0.22f),
                            start = androidx.compose.ui.geometry.Offset(0f, 0f),
                            end = androidx.compose.ui.geometry.Offset(0f, size.height),
                            strokeWidth = 1f
                        )
                    }
                    .padding(horizontal = 4.dp, vertical = if (compact) 4.dp else 5.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = if (isTarget) "🎯 ${player.name.uppercase()}" else player.name.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = if (compact) 10.sp else 11.sp,
                        fontWeight = if (isActive || isTarget) FontWeight.ExtraBold else FontWeight.Bold,
                        color = nameColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "${player.score}",
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = if (compact) 11.sp else 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isTarget) colors.alertNeon else if (isActive) colors.secondaryNeon else colors.textMuted,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun ScoreSheetDataRow(
    row: ScoreSheetRowModel,
    playersCount: Int,
    activeColIndex: Int,
    isMatchFinished: Boolean,
    turnColWidth: Dp,
    playerColWidth: Dp,
    compact: Boolean,
    liveAlphaProvider: () -> Float
) {
    val colors = LocalNeon5KColors.current
    val rowBg = when {
        row.isCurrentRound -> colors.primaryNeon.copy(alpha = 0.055f)
        row.roundNumber % 2 == 0 -> colors.background.copy(alpha = 0.28f)
        else -> Color.Transparent
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(rowBg)
            .height(IntrinsicSize.Min),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(turnColWidth)
                .fillMaxHeight()
                .padding(vertical = if (compact) 4.dp else 6.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = row.label,
                style = MaterialTheme.typography.labelSmall,
                fontSize = if (compact) 10.sp else 11.sp,
                fontWeight = if (row.isCurrentRound) FontWeight.ExtraBold else FontWeight.Medium,
                color = if (row.isCurrentRound) colors.primaryNeon else colors.textMuted,
                maxLines = 1
            )
        }

        row.cells.forEach { cell ->
            val isActiveColumn = !isMatchFinished && cell.playerIndex == activeColIndex
            ScoreSheetCell(
                cell = cell,
                playersCount = playersCount,
                isActiveColumn = isActiveColumn,
                colWidth = playerColWidth,
                compact = compact,
                liveAlphaProvider = liveAlphaProvider
            )
        }
    }
}

@Composable
private fun ScoreSheetCell(
    cell: ScoreSheetCellModel,
    playersCount: Int,
    isActiveColumn: Boolean,
    colWidth: Dp,
    compact: Boolean,
    liveAlphaProvider: () -> Float
) {
    val colors = LocalNeon5KColors.current
    val hasImminentTarget = cell.palierTokens.any { it.isImminentBumpTarget }
    val dashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(6f, 5f), 0f) }

    val cellBg = when {
        hasImminentTarget -> colors.alertNeon.copy(alpha = 0.16f)
        cell.liveState != null -> colors.secondaryNeon.copy(alpha = 0.06f)
        isActiveColumn -> colors.primaryNeon.copy(alpha = 0.03f)
        else -> Color.Transparent
    }

    Box(
        modifier = Modifier
            .width(colWidth)
            .fillMaxHeight()
            .background(cellBg)
            .drawBehind {
                drawLine(
                    color = colors.textMuted.copy(alpha = 0.18f),
                    start = androidx.compose.ui.geometry.Offset(0f, 0f),
                    end = androidx.compose.ui.geometry.Offset(0f, size.height),
                    strokeWidth = 1f
                )
                if (hasImminentTarget) {
                    drawRoundRect(
                        color = colors.alertNeon.copy(alpha = 0.9f),
                        cornerRadius = CornerRadius(4f, 4f),
                        style = Stroke(width = 2.5f)
                    )
                }
            }
            .padding(horizontal = 4.dp, vertical = if (compact) 4.dp else 6.dp),
        contentAlignment = Alignment.Center
    ) {
        if (cell.isEmpty) {
            Text(
                text = "·",
                style = MaterialTheme.typography.labelSmall,
                fontSize = if (compact) 10.sp else 11.sp,
                color = colors.textMuted.copy(alpha = 0.35f)
            )
        } else {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                cell.palierTokens.forEach { token ->
                    PalierTokenChip(
                        token = token,
                        playersCount = playersCount,
                        compact = compact
                    )
                }

                cell.liveState?.let { live ->
                    LiveCellIndicator(
                        live = live,
                        dashEffect = dashEffect,
                        compact = compact,
                        alphaProvider = liveAlphaProvider
                    )
                }
            }
        }
    }
}

@Composable
private fun PalierTokenChip(
    token: ScoreSheetPalierToken,
    playersCount: Int,
    compact: Boolean
) {
    val colors = LocalNeon5KColors.current
    val wasCrushed = token.wasCrushedByBumpByName != null
    val isStruckOut = !token.isActiveCurrentScore

    val prefix = when {
        token.origin == PalierOrigin.BUMPED_DOWN -> "↓"
        token.origin == PalierOrigin.THREE_STRIKES_FALLBACK -> "↩"
        token.origin == PalierOrigin.INSTANT_WIN -> "★"
        else -> ""
    }
    // Coches (✕) affichées directement DEVANT la case de score correspondante (comme sur feuille papier)
    val strikesText = if (token.strikes > 0) "✕".repeat(token.strikes.coerceAtMost(3)) + " " else ""
    val scoreColor = when {
        token.isImminentBumpTarget -> colors.alertNeon
        token.origin == PalierOrigin.INSTANT_WIN -> colors.secondaryNeon
        token.origin == PalierOrigin.INITIAL_ZERO -> colors.textMuted
        token.isActiveCurrentScore -> colors.primaryNeon
        wasCrushed || token.wasLostToThreeStrikes -> colors.alertNeon.copy(alpha = 0.72f)
        else -> colors.textMuted.copy(alpha = 0.72f)
    }
    val scoreFontSize = when {
        compact -> 11.sp
        playersCount == 4 -> 12.sp
        else -> 13.sp
    }

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (strikesText.isNotEmpty()) {
                Text(
                    text = strikesText,
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = if (compact) 10.sp else 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = colors.alertNeon,
                    maxLines = 1,
                    softWrap = false
                )
            }
            Text(
                text = "$prefix${token.score}",
                style = MaterialTheme.typography.labelSmall.copy(
                    textDecoration = if (isStruckOut) TextDecoration.LineThrough else TextDecoration.None
                ),
                fontSize = scoreFontSize,
                fontWeight = if (token.isActiveCurrentScore || token.isImminentBumpTarget) FontWeight.ExtraBold else FontWeight.Medium,
                color = scoreColor,
                maxLines = 1,
                softWrap = false
            )
        }

        if (token.inflictedBumpOnNames.isNotEmpty()) {
            Text(
                text = "⚡${token.inflictedBumpOnNames.joinToString(",") { it.take(5) }}",
                style = MaterialTheme.typography.labelSmall,
                fontSize = if (compact) 9.sp else 10.sp,
                fontWeight = FontWeight.Bold,
                color = colors.secondaryNeon,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (wasCrushed) {
            Text(
                text = "💥${token.wasCrushedByBumpByName.take(5)}",
                style = MaterialTheme.typography.labelSmall,
                fontSize = if (compact) 9.sp else 10.sp,
                fontWeight = FontWeight.Bold,
                color = colors.alertNeon.copy(alpha = 0.85f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        } else if (token.isImminentBumpTarget) {
            Text(
                text = "🎯 CIBLE",
                style = MaterialTheme.typography.labelSmall,
                fontSize = if (compact) 9.sp else 10.sp,
                fontWeight = FontWeight.ExtraBold,
                color = colors.alertNeon,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun LiveCellIndicator(
    live: CellLiveTurnState,
    dashEffect: PathEffect,
    compact: Boolean,
    alphaProvider: () -> Float
) {
    val colors = LocalNeon5KColors.current
    val strokeColor = when {
        live.phase == TurnPhase.BUSTED || live.phase == TurnPhase.OVERFLOW_BUSTED -> colors.alertNeon
        live.projectedBumpTargetNames.isNotEmpty() -> colors.alertNeon
        live.canCurrentlyBank -> colors.secondaryNeon
        live.provisionalPot > 0 -> colors.primaryNeon
        else -> colors.textMuted
    }
    val text = when {
        live.phase == TurnPhase.OVERFLOW_BUSTED -> "DÉP."
        live.phase == TurnPhase.BUSTED -> "GLITCH"
        live.provisionalPot > 0 && live.projectedBumpTargetNames.isNotEmpty() -> "⚡+${live.provisionalPot}"
        live.provisionalPot > 0 -> "+${live.provisionalPot}…"
        else -> "• • •"
    }

    Box(
        modifier = Modifier
            .graphicsLayer { alpha = alphaProvider() }
            .drawBehind {
                drawRoundRect(
                    color = strokeColor.copy(alpha = 0.78f),
                    cornerRadius = CornerRadius(4f, 4f),
                    style = Stroke(width = 2f, pathEffect = dashEffect)
                )
            }
            .padding(horizontal = 6.dp, vertical = if (compact) 2.dp else 3.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontSize = if (compact) 10.sp else 11.sp,
            fontWeight = FontWeight.Bold,
            color = strokeColor,
            maxLines = 1,
            softWrap = false
        )
    }
}
