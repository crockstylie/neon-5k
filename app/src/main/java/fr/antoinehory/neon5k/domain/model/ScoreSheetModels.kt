package fr.antoinehory.neon5k.domain.model

import fr.antoinehory.neon5k.domain.rules.BumpOpponentMode
import fr.antoinehory.neon5k.domain.rules.FiveThousandEngine

/**
 * Détail d'un adversaire impacté par un Chapeau (« Prendre la place / Écrasement ») lors d'une banque.
 */
data class BumpedOpponentRecord(
    val opponentId: Int,
    val opponentName: String,
    val previousScore: Int,
    val newScoreAfterBump: Int,
    val strikesAfterBump: Int
)

/**
 * Nature de la conclusion d'un tour individuel sur la feuille de match.
 */
enum class TurnOutcomeKind {
    BANK,
    INSTANT_WIN,
    BUST,
    OVERFLOW_BUST
}

/**
 * Événement structuré d'un tour terminé, stocké dans [MatchState.turnSheetLog] afin de reconstruire
 * fidèlement le tableau central « Feuille de Match » multi-joueurs (paliers barrés, encoches `✕` et Chapeaux).
 */
data class TurnSheetEvent(
    val turnNumber: Int,
    val roundNumber: Int,
    val playerIndex: Int,
    val playerId: Int,
    val outcome: TurnOutcomeKind,
    val deltaPoints: Int = 0,
    val scoreBefore: Int = 0,
    val scoreAfter: Int = 0,
    val strikesOnPalierBeforePenalty: Int = 0,
    val strikesAfter: Int = 0,
    val triggeredThreeStrikesPenalty: Boolean = false,
    val bumpedOpponents: List<BumpedOpponentRecord> = emptyList()
)

/**
 * Origine d'un palier de score inscrit dans une case de la feuille de match.
 */
enum class PalierOrigin {
    INITIAL_ZERO,
    BANKED,
    INSTANT_WIN,
    BUMPED_DOWN,
    THREE_STRIKES_FALLBACK,
    RESUMED_LEGACY
}

/**
 * Jeton de score (palier) affiché dans une case `(ligne, joueur)` de la feuille de match.
 *
 * Règle papier : chaque coche (`✕`) est attachée directement à sa case de score.
 * Tant qu'un joueur est à `0 pt` (non ouvert / avant première banque), il reste sur une unique
 * case `0` sans aucune coche même s'il enchaîne les Glitches. Un Glitch sur un palier `> 0`
 * ajoute simplement une coche devant la case existante sans créer de nouvelle case.
 */
data class ScoreSheetPalierToken(
    val score: Int,
    val strikes: Int,
    val isActiveCurrentScore: Boolean,
    val origin: PalierOrigin,
    val inflictedBumpOnNames: List<String> = emptyList(),
    val wasCrushedByBumpByName: String? = null,
    val wasLostToThreeStrikes: Boolean = false,
    val isImminentBumpTarget: Boolean = false
)

/**
 * État « En direct » affiché en pointillés dans la case du joueur dont c'est actuellement le tour.
 */
data class CellLiveTurnState(
    val phase: TurnPhase,
    val provisionalPot: Int,
    val canCurrentlyBank: Boolean,
    val projectedBumpTargetNames: List<String>
)

/**
 * Contenu projeté d'une case `(rowIndex, playerIndex)` du tableau central `MatchScoreSheetTable`.
 */
data class ScoreSheetCellModel(
    val roundNumber: Int,
    val playerIndex: Int,
    val palierTokens: List<ScoreSheetPalierToken> = emptyList(),
    val liveState: CellLiveTurnState? = null
) {
    val isEmpty: Boolean
        get() = (palierTokens.isEmpty() && liveState == null)
}

/**
 * Ligne complète de cases de score (`#1`, `#2`, `#3`...) alignant la progression de chaque joueur.
 */
data class ScoreSheetRowModel(
    val roundNumber: Int,
    val label: String,
    val isCurrentRound: Boolean,
    val cells: List<ScoreSheetCellModel>
)

/**
 * Modèle complet prêt à afficher pour le tableau central « Feuille de Match » de `GameScreen`.
 */
data class ScoreSheetTableModel(
    val rows: List<ScoreSheetRowModel>,
    val imminentBumpTargetPlayerIds: Set<Int>,
    val imminentBumpTargetNames: List<String>,
    val imminentBumpScore: Int?
)

/**
 * Projecteur pur Kotlin transformant un [MatchState] en [ScoreSheetTableModel] compact,
 * fidèle à une feuille de score papier de 5000 :
 * - Une colonne par joueur, chaque ligne correspond à une vraie case de score.
 * - Tant qu'un joueur n'a pas marqué, une seule case `0` sans coche est affichée.
 * - Un Glitch sur un palier `> 0` ajoute une coche (`✕`) devant cette même case sans la dupliquer.
 * - Seul un nouveau score banqué, un Chapeau subi ou un recul de palier crée une nouvelle case en dessous.
 */
object ScoreSheetProjector {

    private data class MutablePalierToken(
        val score: Int,
        var strikes: Int,
        var isActiveCurrentScore: Boolean,
        val origin: PalierOrigin,
        val inflictedBumpOnNames: List<String> = emptyList(),
        var wasCrushedByBumpByName: String? = null,
        var wasLostToThreeStrikes: Boolean = false,
        var isImminentBumpTarget: Boolean = false
    ) {
        fun toImmutable(): ScoreSheetPalierToken = ScoreSheetPalierToken(
            score = score,
            strikes = strikes,
            isActiveCurrentScore = isActiveCurrentScore,
            origin = origin,
            inflictedBumpOnNames = inflictedBumpOnNames,
            wasCrushedByBumpByName = wasCrushedByBumpByName,
            wasLostToThreeStrikes = wasLostToThreeStrikes,
            isImminentBumpTarget = isImminentBumpTarget
        )
    }

    /**
     * Calcule les adversaires menacés d'un Chapeau par la sélection courante du joueur actif.
     */
    fun computeImminentBumpTargets(state: MatchState): Pair<Int?, List<PlayerState>> {
        val (rules, _, turn) = Triple(state.rules, state.players, state.turn)
        if (state.isFinished || rules.bumpOpponentMode == BumpOpponentMode.DISABLED) {
            return null to emptyList()
        }
        val activePlayer = state.activePlayer
        val pot = when (turn.phase) {
            TurnPhase.SELECTING_DICE -> if (turn.isSelectionValid && turn.selectedPoints > 0) {
                turn.totalTurnPointsWithSelection
            } else {
                0
            }
            TurnPhase.HOT_DICE_MANDATORY_REROLL -> turn.bankedInTurn
            else -> 0
        }
        if (pot <= 0) return null to emptyList()

        val projectedScore = activePlayer.score + pot
        if (projectedScore <= 0) return null to emptyList()
        if (rules.exactFinishRequired && projectedScore > rules.targetScore) return null to emptyList()

        val targets = state.players.filter { p ->
            p.id != activePlayer.id && p.score > 0 && p.score == projectedScore
        }
        return if (targets.isEmpty()) null to emptyList() else projectedScore to targets
    }

    /**
     * Projette l'intégralité des paliers de chaque joueur et le tour actif en un [ScoreSheetTableModel].
     */
    fun build(state: MatchState): ScoreSheetTableModel {
        val playerCount = state.players.size
        if (playerCount == 0) {
            return ScoreSheetTableModel(
                rows = emptyList(),
                imminentBumpTargetPlayerIds = emptySet(),
                imminentBumpTargetNames = emptyList(),
                imminentBumpScore = null
            )
        }

        val playerIndexById = state.players.mapIndexed { idx, p -> p.id to idx }.toMap()
        val columns = Array(playerCount) { mutableListOf<MutablePalierToken>() }

        // Initialisation : soit à partir des paliers existants (reprise pré-v1.0.7), soit avec une unique case `0` sans coche.
        val isLegacyResume = state.turnSheetLog.isEmpty() &&
            state.players.any { it.score > 0 || it.checkpoints.isNotEmpty() }

        if (isLegacyResume) {
            state.players.forEachIndexed { pIdx, player ->
                val cps = player.normalizedCheckpoints().filter { it.score > 0 }
                if (cps.isEmpty()) {
                    columns[pIdx].add(
                        MutablePalierToken(
                            score = 0,
                            strikes = 0,
                            isActiveCurrentScore = true,
                            origin = PalierOrigin.INITIAL_ZERO
                        )
                    )
                } else {
                    cps.forEachIndexed { cpIdx, cp ->
                        columns[pIdx].add(
                            MutablePalierToken(
                                score = cp.score,
                                strikes = cp.strikes,
                                isActiveCurrentScore = cpIdx == cps.lastIndex,
                                origin = PalierOrigin.RESUMED_LEGACY
                            )
                        )
                    }
                }
            }
        } else {
            for (pIdx in 0 until playerCount) {
                columns[pIdx].add(
                    MutablePalierToken(
                        score = 0,
                        strikes = 0,
                        isActiveCurrentScore = true,
                        origin = PalierOrigin.INITIAL_ZERO
                    )
                )
            }
        }

        for (event in state.turnSheetLog) {
            val pIdx = playerIndexById[event.playerId] ?: event.playerIndex.coerceIn(0, playerCount - 1)
            val col = columns[pIdx]

            when (event.outcome) {
                TurnOutcomeKind.BANK, TurnOutcomeKind.INSTANT_WIN -> {
                    val origin = if (event.outcome == TurnOutcomeKind.INSTANT_WIN) {
                        PalierOrigin.INSTANT_WIN
                    } else {
                        PalierOrigin.BANKED
                    }
                    val newToken = MutablePalierToken(
                        score = event.scoreAfter,
                        strikes = event.strikesAfter,
                        isActiveCurrentScore = true,
                        origin = origin,
                        inflictedBumpOnNames = event.bumpedOpponents.map { it.opponentName }
                    )
                    // Si le joueur était encore sur sa case initiale `0`, son premier score remplace cette case
                    if (col.size == 1 && col[0].origin == PalierOrigin.INITIAL_ZERO) {
                        col[0] = newToken
                    } else {
                        col.lastOrNull()?.isActiveCurrentScore = false
                        col.add(newToken)
                    }

                    val attackerName = state.players[pIdx].name
                    for (bumped in event.bumpedOpponents) {
                        val oppIdx = playerIndexById[bumped.opponentId] ?: continue
                        val oppCol = columns[oppIdx]
                        oppCol.lastOrNull()?.let { prevToken ->
                            prevToken.isActiveCurrentScore = false
                            prevToken.wasCrushedByBumpByName = attackerName
                        }
                        oppCol.add(
                            MutablePalierToken(
                                score = bumped.newScoreAfterBump,
                                strikes = if (bumped.newScoreAfterBump == 0) 0 else bumped.strikesAfterBump,
                                isActiveCurrentScore = true,
                                origin = PalierOrigin.BUMPED_DOWN
                            )
                        )
                    }
                }

                TurnOutcomeKind.BUST, TurnOutcomeKind.OVERFLOW_BUST -> {
                    val activeToken = col.lastOrNull() ?: continue
                    // Tant que le score actif est à 0 (jamais scoré ou retombé à 0), pas de coche ni de nouvelle case.
                    if (activeToken.score == 0 || event.scoreBefore == 0) {
                        continue
                    }
                    if (event.triggeredThreeStrikesPenalty) {
                        activeToken.strikes = event.strikesOnPalierBeforePenalty
                        activeToken.isActiveCurrentScore = false
                        activeToken.wasLostToThreeStrikes = true
                        col.add(
                            MutablePalierToken(
                                score = event.scoreAfter,
                                strikes = if (event.scoreAfter == 0) 0 else event.strikesAfter,
                                isActiveCurrentScore = true,
                                origin = PalierOrigin.THREE_STRIKES_FALLBACK
                            )
                        )
                    } else {
                        // Ajoute la coche directement sur la case du score courant sans créer de nouvelle case.
                        activeToken.strikes = event.strikesAfter
                    }
                }
            }
        }

        // Marquage préventif des cibles Chapeau en cours de sélection
        val (imminentScore, imminentTargets) = computeImminentBumpTargets(state)
        val imminentTargetIds = imminentTargets.map { it.id }.toSet()
        val imminentTargetNames = imminentTargets.map { it.name }
        for (target in imminentTargets) {
            val targetIdx = playerIndexById[target.id] ?: continue
            columns[targetIdx].lastOrNull()?.isImminentBumpTarget = true
        }

        // Cellule « En direct » placée juste sous la dernière case de score du joueur actif
        val activeCol = state.turn.activePlayerIndex
        val liveRowIndex = columns[activeCol].size
        val liveCellState: CellLiveTurnState? = if (!state.isFinished) {
            val turn = state.turn
            val activePlayer = state.activePlayer
            val provisionalPot = when (turn.phase) {
                TurnPhase.SELECTING_DICE -> turn.totalTurnPointsWithSelection
                TurnPhase.HOT_DICE_MANDATORY_REROLL -> turn.bankedInTurn
                TurnPhase.AWAITING_INITIAL_ROLL -> turn.bankedInTurn
                TurnPhase.BUSTED, TurnPhase.OVERFLOW_BUSTED -> 0
            }
            val canBank = when (turn.phase) {
                TurnPhase.SELECTING_DICE -> turn.isSelectionValid &&
                    turn.selectedPoints > 0 &&
                    FiveThousandEngine.canPlayerBankPot(
                        player = activePlayer,
                        totalTurnPoints = provisionalPot,
                        triggersHotDice = turn.selectionTriggersHotDice,
                        rules = state.rules
                    )
                TurnPhase.HOT_DICE_MANDATORY_REROLL -> FiveThousandEngine.canPlayerBankPot(
                    player = activePlayer,
                    totalTurnPoints = provisionalPot,
                    triggersHotDice = true,
                    rules = state.rules
                )
                else -> false
            }
            CellLiveTurnState(
                phase = turn.phase,
                provisionalPot = provisionalPot,
                canCurrentlyBank = canBank,
                projectedBumpTargetNames = imminentTargetNames
            )
        } else {
            null
        }

        val maxColumnSize = columns.maxOfOrNull { it.size } ?: 1
        val totalRows = if (!state.isFinished) maxOf(maxColumnSize, liveRowIndex + 1) else maxColumnSize

        val rows = List(totalRows) { rIdx ->
            val isCurrentRow = !state.isFinished && rIdx == liveRowIndex
            val cells = List(playerCount) { cIdx ->
                val token = columns[cIdx].getOrNull(rIdx)?.toImmutable()
                ScoreSheetCellModel(
                    roundNumber = rIdx + 1,
                    playerIndex = cIdx,
                    palierTokens = if (token != null) listOf(token) else emptyList(),
                    liveState = if (isCurrentRow && cIdx == activeCol) liveCellState else null
                )
            }
            ScoreSheetRowModel(
                roundNumber = rIdx + 1,
                label = "#${rIdx + 1}",
                isCurrentRound = isCurrentRow,
                cells = cells
            )
        }

        return ScoreSheetTableModel(
            rows = rows,
            imminentBumpTargetPlayerIds = imminentTargetIds,
            imminentBumpTargetNames = imminentTargetNames,
            imminentBumpScore = imminentScore
        )
    }
}
