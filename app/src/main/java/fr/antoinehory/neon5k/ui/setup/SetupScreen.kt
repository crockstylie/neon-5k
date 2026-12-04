package fr.antoinehory.neon5k.ui.setup

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import fr.antoinehory.neon5k.domain.model.PlayerState
import fr.antoinehory.neon5k.domain.model.PlayerType
import fr.antoinehory.neon5k.domain.model.SetupPlayerConfig
import fr.antoinehory.neon5k.domain.rules.BumpOpponentMode
import fr.antoinehory.neon5k.domain.rules.FiveOfAKindMode
import fr.antoinehory.neon5k.domain.rules.FourOfAKindMode
import fr.antoinehory.neon5k.domain.rules.GameRulesConfig
import fr.antoinehory.neon5k.domain.rules.RulesPreset
import fr.antoinehory.neon5k.domain.rules.SavedRulesFavorite
import fr.antoinehory.neon5k.domain.rules.ThreeStrikesMode
import fr.antoinehory.neon5k.ui.components.CyberCutShape
import fr.antoinehory.neon5k.ui.components.CyberPanel
import fr.antoinehory.neon5k.ui.components.NeonLongPressTooltip
import fr.antoinehory.neon5k.ui.components.NeonSubScreenTopBar
import fr.antoinehory.neon5k.ui.components.PixelButton
import fr.antoinehory.neon5k.ui.components.PixelIconCanvas
import fr.antoinehory.neon5k.ui.components.PixelIconId
import fr.antoinehory.neon5k.ui.theme.LocalNeon5KColors
import kotlin.math.roundToInt

/**
 * Écran de configuration complète d'une partie de 5000 :
 * - Mémoire automatique des joueurs et des réglages de partie (persistés dans DataStore).
 * - Sauvegarde, chargement et suppression de profils de réglages favoris nommés.
 * - Sélection des joueurs (1 à 8 joueurs : Humains Pass & Play ou Bots IA avec nommage dynamique par rôle).
 * - Curseurs gradués par paliers de 50 pour le Score cible (1 000..10 000), le Seuil d'ouverture,
 *   le Score minimum par tour, les Suites 5D/6D, les Trois Paires et le Bonus Full.
 * - Boutons `+50 autorisé` et `×100 requis` alignés côte à côte.
 * - Bouton flottant `DÉMARRER` toujours accessible en bas à droite (ou bas à gauche en mode gaucher).
 */
@Composable
fun SetupScreen(
    initialRules: GameRulesConfig,
    initialPlayers: List<SetupPlayerConfig>,
    savedFavorites: List<SavedRulesFavorite>,
    leftHandedMode: Boolean,
    onRulesChanged: (GameRulesConfig) -> Unit,
    onPlayersChanged: (List<SetupPlayerConfig>) -> Unit,
    onSaveFavorite: (String, GameRulesConfig) -> Unit,
    onDeleteFavorite: (String) -> Unit,
    onBack: () -> Unit,
    onLaunchMatch: (GameRulesConfig, List<PlayerState>) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalNeon5KColors.current
    var rules by remember { mutableStateOf(initialRules) }
    var showSaveFavoriteDialog by remember { mutableStateOf(false) }
    var favoriteFeedbackMessage by remember { mutableStateOf<String?>(null) }

    val players = remember {
        val seedPlayers = initialPlayers.ifEmpty {
            listOf(
                SetupPlayerConfig(name = defaultNameForType(0, PlayerType.HUMAN), type = PlayerType.HUMAN),
                SetupPlayerConfig(name = defaultNameForType(1, PlayerType.BOT_BALANCED), type = PlayerType.BOT_BALANCED)
            )
        }
        mutableStateListOf<PlayerState>().apply {
            seedPlayers.forEachIndexed { idx, config ->
                add(
                    PlayerState(
                        id = idx,
                        name = config.name.ifBlank { defaultNameForType(idx, config.type) },
                        type = config.type
                    )
                )
            }
        }
    }

    val latestRules by rememberUpdatedState(rules)
    val latestOnRulesChanged by rememberUpdatedState(onRulesChanged)
    val latestOnPlayersChanged by rememberUpdatedState(onPlayersChanged)

    fun persistPlayersNow() {
        latestOnPlayersChanged(
            players.map { SetupPlayerConfig(name = it.name, type = it.type) }
        )
    }

    fun applyRules(newRules: GameRulesConfig, persistImmediately: Boolean = true) {
        val clampedOpening = newRules.openingThreshold.coerceIn(0, newRules.targetScore)
        val clampedMinTurn = newRules.minTurnScoreAfterOpening.coerceIn(0, newRules.targetScore)
        val normalized = newRules.copy(
            openingThreshold = clampedOpening,
            minTurnScoreAfterOpening = clampedMinTurn
        )
        rules = normalized
        if (persistImmediately) {
            latestOnRulesChanged(normalized)
        }
    }

    fun updateRulesCustom(
        persistImmediately: Boolean = true,
        transform: (GameRulesConfig) -> GameRulesConfig
    ) {
        applyRules(
            newRules = transform(rules).copy(preset = RulesPreset.CUSTOM),
            persistImmediately = persistImmediately
        )
    }

    // Garantit la sauvegarde finale des réglages et joueurs en quittant l'écran
    DisposableEffect(Unit) {
        onDispose {
            latestOnRulesChanged(latestRules)
            persistPlayersNow()
        }
    }

    fun launchCurrentMatch() {
        latestOnRulesChanged(rules)
        persistPlayersNow()
        val initializedPlayers = players.mapIndexed { idx, p ->
            p.copy(
                id = idx,
                name = p.name.trim().ifBlank { defaultNameForType(idx, p.type) },
                score = 0,
                previousScore = 0,
                isOpened = rules.openingThreshold == 0,
                consecutiveBusts = 0,
                checkpoints = emptyList()
            )
        }
        onLaunchMatch(rules, initializedPlayers)
    }

    if (showSaveFavoriteDialog) {
        SaveFavoriteRulesDialog(
            suggestedName = "Config ${rules.targetScore} (${rules.diceCount}D)",
            onConfirm = { favName ->
                onSaveFavorite(favName, rules)
                favoriteFeedbackMessage = "Favori « $favName » enregistré ✓"
                showSaveFavoriteDialog = false
            },
            onDismiss = { showSaveFavoriteDialog = false }
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Barre supérieure harmonisée
            NeonSubScreenTopBar(
                title = "CONFIGURER LA PARTIE",
                icon = PixelIconId.DICE,
                onBack = onBack
            )

            // Section 1 : Joueurs (1 à 8 joueurs)
            CyberPanel(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "JOUEURS (${players.size}/8)",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.primaryNeon
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PixelButton(
                                text = "- JOUEUR",
                                tooltipText = "Retirer le dernier joueur de la liste",
                                enabled = players.size > 1,
                                filled = false,
                                accentColor = colors.alertNeon,
                                onClick = {
                                    if (players.size > 1) {
                                        players.removeAt(players.lastIndex)
                                        persistPlayersNow()
                                    }
                                }
                            )
                            PixelButton(
                                text = "+ JOUEUR",
                                tooltipText = "Ajouter un nouveau joueur ou bot IA (max 8)",
                                enabled = players.size < 8,
                                filled = false,
                                accentColor = colors.primaryNeon,
                                onClick = {
                                    if (players.size < 8) {
                                        val nextIndex = players.size
                                        val defaultType = PlayerType.BOT_BALANCED
                                        players.add(
                                            PlayerState(
                                                id = nextIndex,
                                                name = defaultNameForType(nextIndex, defaultType),
                                                type = defaultType
                                            )
                                        )
                                        persistPlayersNow()
                                    }
                                }
                            )
                        }
                    }

                    players.forEachIndexed { index, player ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(colors.background.copy(alpha = 0.55f), CyberCutShape)
                                .border(1.dp, colors.secondaryNeon.copy(alpha = 0.35f), CyberCutShape)
                                .padding(8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "#${index + 1}",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = colors.secondaryNeon
                                    )
                                    BasicTextField(
                                        value = player.name,
                                        onValueChange = { newName ->
                                            players[index] = player.copy(name = newName.take(18))
                                            persistPlayersNow()
                                        },
                                        textStyle = MaterialTheme.typography.titleMedium.copy(
                                            color = colors.textPrimary
                                        ),
                                        cursorBrush = SolidColor(colors.primaryNeon),
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(colors.surface.copy(alpha = 0.65f), CyberCutShape)
                                            .border(1.dp, colors.secondaryNeon.copy(alpha = 0.35f), CyberCutShape)
                                            .padding(horizontal = 8.dp, vertical = 4.dp),
                                        decorationBox = { innerTextField ->
                                            if (player.name.isEmpty()) {
                                                Text(
                                                    text = "Nom du joueur...",
                                                    style = MaterialTheme.typography.titleMedium,
                                                    color = colors.textMuted
                                                )
                                            }
                                            innerTextField()
                                        }
                                    )
                                }
                                Text(
                                    text = playerTypeDescription(player.type),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textMuted
                                )
                            }
                            PixelButton(
                                text = playerTypeButtonLabel(player.type),
                                tooltipText = "Changer le rôle : ${playerTypeDescription(player.type)}",
                                filled = player.type != PlayerType.HUMAN,
                                accentColor = if (player.type == PlayerType.HUMAN) colors.primaryNeon else colors.secondaryNeon,
                                onClick = {
                                    val nextType = cyclePlayerType(player.type)
                                    val isAutoName = isAutoGeneratedPlayerName(player.name)
                                    val nextName = if (isAutoName) {
                                        defaultNameForType(index, nextType)
                                    } else {
                                        player.name
                                    }
                                    players[index] = player.copy(name = nextName, type = nextType)
                                    persistPlayersNow()
                                }
                            )
                        }
                    }
                }
            }

            // Section 2 : Préréglages de règles & Favoris sauvegardés
            CyberPanel(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "PRÉRÉGLAGES & FAVORIS",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.primaryNeon
                        )
                        PixelButton(
                            text = "+ FAVORI",
                            tooltipText = "Sauvegarder la configuration actuelle dans vos réglages favoris",
                            icon = PixelIconId.STAR,
                            filled = false,
                            accentColor = colors.secondaryNeon,
                            onClick = { showSaveFavoriteDialog = true }
                        )
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            RulesPreset.CLASSIC_5_DICE,
                            RulesPreset.ARCADE_FAST,
                            RulesPreset.STRATEGIC_PRO,
                            RulesPreset.VARIANT_6_DICE
                        ).forEach { preset ->
                            val isSelected = rules.preset == preset
                            PixelButton(
                                text = preset.labelFr,
                                tooltipText = "Appliquer le préréglage ${preset.labelFr}",
                                filled = isSelected,
                                accentColor = if (isSelected) colors.secondaryNeon else colors.primaryNeon,
                                onClick = {
                                    favoriteFeedbackMessage = null
                                    applyRules(GameRulesConfig.fromPreset(preset))
                                }
                            )
                        }
                    }

                    if (savedFavorites.isNotEmpty()) {
                        Text(
                            text = "MES RÉGLAGES FAVORIS (${savedFavorites.size})",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = colors.secondaryNeon
                        )
                        val activeFingerprint = rules.toFingerprint()
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            savedFavorites.forEach { fav ->
                                val isMatching = fav.rules.toFingerprint() == activeFingerprint
                                val borderCol = if (isMatching) colors.primaryNeon else colors.secondaryNeon.copy(alpha = 0.65f)
                                Row(
                                    modifier = Modifier
                                        .background(
                                            if (isMatching) colors.primaryNeon.copy(alpha = 0.18f) else colors.background.copy(alpha = 0.65f),
                                            CyberCutShape
                                        )
                                        .border(1.dp, borderCol, CyberCutShape),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    NeonLongPressTooltip(
                                        tooltipText = "Charger « ${fav.name} » (${fav.rules.targetScore} pts • ${fav.rules.diceCount} dés • ouv. ${fav.rules.openingThreshold})",
                                        accentColor = borderCol
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .clickable {
                                                    applyRules(fav.rules.copy(preset = RulesPreset.CUSTOM))
                                                    favoriteFeedbackMessage = "Favori « ${fav.name} » chargé ✓"
                                                }
                                                .padding(start = 10.dp, end = 6.dp, top = 7.dp, bottom = 7.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            PixelIconCanvas(
                                                icon = PixelIconId.STAR,
                                                tint = if (isMatching) colors.primaryNeon else colors.secondaryNeon,
                                                iconSize = 12.dp
                                            )
                                            Text(
                                                text = fav.name.uppercase(),
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isMatching) colors.primaryNeon else colors.textPrimary
                                            )
                                        }
                                    }
                                    NeonLongPressTooltip(
                                        tooltipText = "Supprimer le favori « ${fav.name} »",
                                        accentColor = colors.alertNeon
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .clickable {
                                                    onDeleteFavorite(fav.id)
                                                    favoriteFeedbackMessage = "Favori « ${fav.name} » supprimé."
                                                }
                                                .padding(horizontal = 8.dp, vertical = 7.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = "✕",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = colors.alertNeon
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Text(
                        text = favoriteFeedbackMessage ?: "Vos réglages et joueurs sont mémorisés automatiquement.",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (favoriteFeedbackMessage != null) colors.primaryNeon else colors.textMuted
                    )
                }
            }

            // Section 3 : Objectif, Ouverture & Conditions de Banque
            CyberPanel(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "OBJECTIF, OUVERTURE & CONDITIONS DE BANQUE",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.primaryNeon
                    )

                    SideBySideToggleRow(
                        label = "Nombre de dés",
                        leftOption = 5 to "5 Dés",
                        rightOption = 6 to "6 Dés",
                        leftTooltip = "Partie classique à 5 dés",
                        rightTooltip = "Variante étendue à 6 dés (Grande Suite et 3 Paires disponibles)",
                        selectedValue = rules.diceCount,
                        onSelect = { count -> updateRulesCustom { it.copy(diceCount = count) } }
                    )

                    PixelRuleSlider(
                        label = "Score cible",
                        value = rules.targetScore,
                        minValue = 1000,
                        maxValue = 10000,
                        step = 50,
                        highRangeThreshold = 5000,
                        highRangeStep = 100,
                        valueLabel = "${formatScoreSpace(rules.targetScore)} pts",
                        onValueChange = { target ->
                            updateRulesCustom(persistImmediately = false) { it.copy(targetScore = target) }
                        },
                        onValueChangeFinished = { latestOnRulesChanged(latestRules) }
                    )

                    val maxOpening = minOf(2000, rules.targetScore)
                    PixelRuleSlider(
                        label = "Seuil d'ouverture (1re banque)",
                        value = rules.openingThreshold.coerceIn(0, maxOpening),
                        minValue = 0,
                        maxValue = maxOpening,
                        step = 50,
                        valueLabel = if (rules.openingThreshold == 0) "0 (Libre)" else "${formatScoreSpace(rules.openingThreshold)} pts",
                        onValueChange = { opening ->
                            updateRulesCustom(persistImmediately = false) { it.copy(openingThreshold = opening) }
                        },
                        onValueChangeFinished = { latestOnRulesChanged(latestRules) }
                    )

                    val maxMinTurn = minOf(1000, rules.targetScore)
                    PixelRuleSlider(
                        label = "Score minimum par tour (après ouverture)",
                        value = rules.minTurnScoreAfterOpening.coerceIn(0, maxMinTurn),
                        minValue = 0,
                        maxValue = maxMinTurn,
                        step = 50,
                        valueLabel = if (rules.minTurnScoreAfterOpening == 0) "0 (Libre)" else "${formatScoreSpace(rules.minTurnScoreAfterOpening)} pts",
                        onValueChange = { minTurn ->
                            updateRulesCustom(persistImmediately = false) { it.copy(minTurnScoreAfterOpening = minTurn) }
                        },
                        onValueChangeFinished = { latestOnRulesChanged(latestRules) }
                    )

                    // Boutons +50 et ×100 strictement côte à côte
                    SideBySideToggleRow(
                        label = "Chiffre rond requis pour banquer (multiple de 100)",
                        leftOption = false to "+50 autorisé",
                        rightOption = true to "×100 requis",
                        leftTooltip = "Désactivé : il est permis de banquer un total finissant par +50 pts (dé 5 isolé)",
                        rightTooltip = "Chiffre rond obligatoire : le pot banqué doit être un multiple exact de 100 pts",
                        selectedValue = rules.requireMultipleOf100ToBank,
                        onSelect = { roundReq -> updateRulesCustom { it.copy(requireMultipleOf100ToBank = roundReq) } }
                    )

                    SideBySideToggleRow(
                        label = "Sprint final (1 000 derniers points en un seul tour)",
                        leftOption = false to "Désactivé",
                        rightOption = true to "1 000 pts en 1 tour",
                        leftTooltip = "Sprint final désactivé : fin de partie libre par paliers",
                        rightTooltip = "Sprint final actif : à moins de 1 000 pts de la cible, il faut boucler en un seul tour",
                        selectedValue = rules.finalSprintLast1000InOneTurn,
                        onSelect = { sprint -> updateRulesCustom { it.copy(finalSprintLast1000InOneTurn = sprint) } }
                    )

                    SideBySideToggleRow(
                        label = "Arrivée sur le score cible",
                        leftOption = true to "Score exact",
                        rightOption = false to "Dépassement OK",
                        leftTooltip = "Score exact requis : dépasser la cible annule le tour",
                        rightTooltip = "Dépassement autorisé : atteindre ou dépasser la cible fait gagner",
                        selectedValue = rules.exactFinishRequired,
                        onSelect = { exact -> updateRulesCustom { it.copy(exactFinishRequired = exact) } }
                    )

                    SideBySideToggleRow(
                        label = "Main pleine (tous les dés scorent)",
                        leftOption = true to "Relance oblig.",
                        rightOption = false to "Banque autorisée",
                        leftTooltip = "Relance obligatoire de tous les dés en cas de Main pleine (Hot Dice)",
                        rightTooltip = "Autorise à banquer immédiatement après une Main pleine sans relancer",
                        selectedValue = rules.mandatoryRerollOnHotDice,
                        onSelect = { mandatory -> updateRulesCustom { it.copy(mandatoryRerollOnHotDice = mandatory) } }
                    )
                }
            }

            // Section 4 : Combinaisons spéciales (Carré, Quinte, 5 As découplés, Curseurs Suites/Paires/Full)
            CyberPanel(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "COMBINAISONS SPÉCIALES",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.primaryNeon
                    )

                    SideBySideToggleRow(
                        label = "Carré (4 dés identiques)",
                        leftOption = FourOfAKindMode.DOUBLE_TRIPLE to "Brelan × 2",
                        rightOption = FourOfAKindMode.DISABLED to "Désactivé",
                        leftTooltip = "Un Carré vaut le double du Brelan correspondant",
                        rightTooltip = "Carré désactivé : seuls le brelan et les dés isolés comptent",
                        selectedValue = rules.fourOfAKindMode,
                        onSelect = { mode -> updateRulesCustom { it.copy(fourOfAKindMode = mode) } }
                    )

                    OptionSelectorRow(
                        label = "Quinte (5 dés identiques)",
                        options = listOf(
                            FiveOfAKindMode.QUAD_TRIPLE to "Brelan × 4",
                            FiveOfAKindMode.FIVE_FIVES_5000 to "×4 (et 5×5 = 5000)",
                            FiveOfAKindMode.DISABLED to "Désactivée"
                        ),
                        selectedValue = if (rules.fiveOfAKindMode == FiveOfAKindMode.INSTANT_WIN_ON_ONES) {
                            FiveOfAKindMode.QUAD_TRIPLE
                        } else {
                            rules.fiveOfAKindMode
                        },
                        onSelect = { mode -> updateRulesCustom { it.copy(fiveOfAKindMode = mode) } }
                    )

                    SideBySideToggleRow(
                        label = "5 As en un lancer = Victoire instantanée",
                        leftOption = false to "Désactivé",
                        rightOption = true to "5×As = VICTOIRE",
                        leftTooltip = "5 As rapporte simplement les points de la Quinte configurée",
                        rightTooltip = "5 As en un seul lancer déclenche une victoire immédiate (cumulable avec ×4)",
                        selectedValue = rules.isInstantWinOnFiveOnesActive,
                        onSelect = { instantWin ->
                            updateRulesCustom {
                                it.copy(
                                    instantWinOnFiveOnes = instantWin,
                                    fiveOfAKindMode = if (it.fiveOfAKindMode == FiveOfAKindMode.INSTANT_WIN_ON_ONES) {
                                        FiveOfAKindMode.QUAD_TRIPLE
                                    } else {
                                        it.fiveOfAKindMode
                                    }
                                )
                            }
                        }
                    )

                    PixelRuleSlider(
                        label = "Suite de 5 dés (1-2-3-4-5 ou 2-3-4-5-6)",
                        value = rules.straightScore.coerceIn(0, 3000),
                        minValue = 0,
                        maxValue = 3000,
                        step = 50,
                        valueLabel = if (rules.straightScore == 0) "Off" else "${formatScoreSpace(rules.straightScore)} pts",
                        onValueChange = { score ->
                            updateRulesCustom(persistImmediately = false) { it.copy(straightScore = score) }
                        },
                        onValueChangeFinished = { latestOnRulesChanged(latestRules) }
                    )

                    if (rules.diceCount == 6) {
                        PixelRuleSlider(
                            label = "Grande Suite de 6 dés (1-2-3-4-5-6)",
                            value = rules.fullStraight6DiceScore.coerceIn(0, 5000),
                            minValue = 0,
                            maxValue = 5000,
                            step = 50,
                            valueLabel = if (rules.fullStraight6DiceScore == 0) "Off" else "${formatScoreSpace(rules.fullStraight6DiceScore)} pts",
                            onValueChange = { score6 ->
                                updateRulesCustom(persistImmediately = false) { it.copy(fullStraight6DiceScore = score6) }
                            },
                            onValueChangeFinished = { latestOnRulesChanged(latestRules) }
                        )

                        PixelRuleSlider(
                            label = "Trois Paires (6 dés)",
                            value = rules.threePairsScore.coerceIn(0, 3000),
                            minValue = 0,
                            maxValue = 3000,
                            step = 50,
                            valueLabel = if (rules.threePairsScore == 0) "Off" else "${formatScoreSpace(rules.threePairsScore)} pts",
                            onValueChange = { score ->
                                updateRulesCustom(persistImmediately = false) { it.copy(threePairsScore = score) }
                            },
                            onValueChangeFinished = { latestOnRulesChanged(latestRules) }
                        )
                    }

                    PixelRuleSlider(
                        label = "Bonus Full (Brelan + Paire)",
                        value = rules.fullHouseBonus.coerceIn(0, 1000),
                        minValue = 0,
                        maxValue = 1000,
                        step = 50,
                        valueLabel = if (rules.fullHouseBonus == 0) "Désactivé" else "+${formatScoreSpace(rules.fullHouseBonus)} pts",
                        onValueChange = { bonus ->
                            updateRulesCustom(persistImmediately = false) { it.copy(fullHouseBonus = bonus) }
                        },
                        onValueChangeFinished = { latestOnRulesChanged(latestRules) }
                    )
                }
            }

            // Section 5 : Interactions & Pénalités
            CyberPanel(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "INTERACTIONS & PÉNALITÉS",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.primaryNeon
                    )

                    SideBySideToggleRow(
                        label = "Repiquage (reprendre le pot du joueur précédent)",
                        leftOption = false to "Désactivé",
                        rightOption = true to "Activé",
                        leftTooltip = "Repiquage désactivé : chaque joueur débute son tour à 0 pt",
                        rightTooltip = "Repiquage activé : vous pouvez relancer les dés restants du joueur précédent pour reprendre son pot",
                        selectedValue = rules.piggybackEnabled,
                        onSelect = { enabled -> updateRulesCustom { it.copy(piggybackEnabled = enabled) } }
                    )

                    OptionSelectorRow(
                        label = "Chapeau / Écrasement (égaliser le score d'un adversaire)",
                        options = listOf(
                            BumpOpponentMode.DISABLED to "Désactivé",
                            BumpOpponentMode.MINUS_500 to "-500 pts",
                            BumpOpponentMode.RESET_TO_PREVIOUS to "Score préc."
                        ),
                        selectedValue = rules.bumpOpponentMode,
                        onSelect = { mode -> updateRulesCustom { it.copy(bumpOpponentMode = mode) } }
                    )

                    OptionSelectorRow(
                        label = "Pénalité 3 Encoches (3 tours nuls consécutifs : ✕✕✕)",
                        options = listOf(
                            ThreeStrikesMode.DISABLED to ThreeStrikesMode.DISABLED.labelFr,
                            ThreeStrikesMode.MINUS_500 to ThreeStrikesMode.MINUS_500.labelFr,
                            ThreeStrikesMode.MINUS_1000 to ThreeStrikesMode.MINUS_1000.labelFr,
                            ThreeStrikesMode.REVERT_TO_PREVIOUS_CLEAR_STRIKES to ThreeStrikesMode.REVERT_TO_PREVIOUS_CLEAR_STRIKES.labelFr,
                            ThreeStrikesMode.REVERT_TO_PREVIOUS_PERSIST_STRIKES to ThreeStrikesMode.REVERT_TO_PREVIOUS_PERSIST_STRIKES.labelFr
                        ),
                        selectedValue = rules.threeStrikesMode,
                        onSelect = { mode -> updateRulesCustom { it.copy(threeStrikesMode = mode) } }
                    )
                    Text(
                        text = rules.threeStrikesMode.descriptionFr,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.secondaryNeon
                    )
                }
            }

            // Marge basse pour que le contenu défile confortablement au-dessus du bouton flottant
            Spacer(modifier = Modifier.height(84.dp))
        }

        // Bouton flottant DÉMARRER toujours visible (bas à droite, ou bas à gauche en mode gaucher)
        val fabAlignment = if (leftHandedMode) Alignment.BottomStart else Alignment.BottomEnd
        NeonLongPressTooltip(
            tooltipText = "Démarrer la partie (${formatScoreSpace(rules.targetScore)} pts • ${rules.diceCount} dés • ${players.size} joueurs)",
            accentColor = colors.primaryNeon,
            modifier = Modifier
                .align(fabAlignment)
                .padding(16.dp)
        ) {
            Surface(
                onClick = ::launchCurrentMatch,
                shape = CyberCutShape,
                color = colors.background.copy(alpha = 0.96f),
                border = BorderStroke(2.dp, colors.primaryNeon),
                shadowElevation = 10.dp
            ) {
                Row(
                    modifier = Modifier
                        .background(colors.primaryNeon.copy(alpha = 0.22f))
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    PixelIconCanvas(
                        icon = PixelIconId.PLAY,
                        tint = colors.primaryNeon,
                        iconSize = 18.dp
                    )
                    Column {
                        Text(
                            text = "DÉMARRER",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = colors.primaryNeon
                        )
                        Text(
                            text = "${formatScoreSpace(rules.targetScore)} PTS • ${rules.diceCount}D",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textPrimary
                        )
                    }
                }
            }
        }
    }
}

/**
 * Curseur gradué Neon 5K avec affichage en direct de la valeur et boutons `-pas` / `+pas`
 * pour un réglage précis au pouce sur les plages larges.
 * Supporte un second pas plus large au-delà d'un seuil optionnel ([highRangeThreshold], [highRangeStep])
 * — ex. Score cible par paliers de `50` entre `1 000` et `5 000`, puis de `100` entre `5 000` et `10 000`.
 */
@Composable
private fun PixelRuleSlider(
    label: String,
    value: Int,
    minValue: Int,
    maxValue: Int,
    step: Int,
    valueLabel: String,
    onValueChange: (Int) -> Unit,
    onValueChangeFinished: () -> Unit,
    highRangeThreshold: Int? = null,
    highRangeStep: Int = step
) {
    val colors = LocalNeon5KColors.current
    val safeMax = maxValue.coerceAtLeast(minValue + step)
    val clampedValue = value.coerceIn(minValue, safeMax)
    val decrementStep = if (highRangeThreshold != null && clampedValue > highRangeThreshold) {
        highRangeStep
    } else {
        step
    }
    val incrementStep = if (highRangeThreshold != null && clampedValue >= highRangeThreshold) {
        highRangeStep
    } else {
        step
    }
    val uniformStepCount = if (highRangeThreshold == null) {
        (((safeMax - minValue) / step) - 1).coerceAtLeast(0)
    } else {
        0
    }
    // Évite les dizaines de points de graduation qui surchargent visuellement la piste sur les grandes plages
    val sliderSteps = if (uniformStepCount in 1..30) uniformStepCount else 0

    fun snapValue(raw: Float): Int {
        return if (highRangeThreshold != null && raw > highRangeThreshold.toFloat()) {
            val offset = raw - highRangeThreshold.toFloat()
            val snapped = highRangeThreshold + (offset / highRangeStep).roundToInt() * highRangeStep
            snapped.coerceIn(highRangeThreshold, safeMax)
        } else {
            val upper = highRangeThreshold?.coerceAtMost(safeMax) ?: safeMax
            val snapped = minValue + ((raw - minValue) / step).roundToInt() * step
            snapped.coerceIn(minValue, upper)
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textPrimary,
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp)
            )
            Box(
                modifier = Modifier
                    .background(colors.primaryNeon.copy(alpha = 0.16f), CyberCutShape)
                    .border(1.dp, colors.primaryNeon.copy(alpha = 0.7f), CyberCutShape)
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text(
                    text = valueLabel,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = colors.primaryNeon
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            NeonLongPressTooltip(
                tooltipText = "Diminuer « $label » de $decrementStep",
                accentColor = colors.secondaryNeon
            ) {
                Box(
                    modifier = Modifier
                        .background(colors.background.copy(alpha = 0.7f), CyberCutShape)
                        .border(
                            1.dp,
                            if (clampedValue > minValue) colors.secondaryNeon.copy(alpha = 0.75f) else colors.textMuted.copy(alpha = 0.25f),
                            CyberCutShape
                        )
                        .clickable(enabled = clampedValue > minValue) {
                            val next = (clampedValue - decrementStep).coerceAtLeast(minValue)
                            onValueChange(next)
                            onValueChangeFinished()
                        }
                        .padding(horizontal = 9.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "-$decrementStep",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (clampedValue > minValue) colors.secondaryNeon else colors.textMuted.copy(alpha = 0.4f)
                    )
                }
            }

            Slider(
                value = clampedValue.toFloat(),
                onValueChange = { raw ->
                    val snapped = snapValue(raw)
                    if (snapped != clampedValue) {
                        onValueChange(snapped)
                    }
                },
                onValueChangeFinished = onValueChangeFinished,
                valueRange = minValue.toFloat()..safeMax.toFloat(),
                steps = sliderSteps,
                colors = SliderDefaults.colors(
                    thumbColor = colors.primaryNeon,
                    activeTrackColor = colors.primaryNeon,
                    inactiveTrackColor = colors.background.copy(alpha = 0.8f),
                    activeTickColor = colors.background.copy(alpha = 0.25f),
                    inactiveTickColor = colors.textMuted.copy(alpha = 0.2f)
                ),
                modifier = Modifier.weight(1f)
            )

            NeonLongPressTooltip(
                tooltipText = "Augmenter « $label » de $incrementStep",
                accentColor = colors.secondaryNeon
            ) {
                Box(
                    modifier = Modifier
                        .background(colors.background.copy(alpha = 0.7f), CyberCutShape)
                        .border(
                            1.dp,
                            if (clampedValue < safeMax) colors.secondaryNeon.copy(alpha = 0.75f) else colors.textMuted.copy(alpha = 0.25f),
                            CyberCutShape
                        )
                        .clickable(enabled = clampedValue < safeMax) {
                            val next = (clampedValue + incrementStep).coerceAtMost(safeMax)
                            onValueChange(next)
                            onValueChangeFinished()
                        }
                        .padding(horizontal = 9.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "+$incrementStep",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (clampedValue < safeMax) colors.secondaryNeon else colors.textMuted.copy(alpha = 0.4f)
                    )
                }
            }
        }
    }
}

/**
 * Sélecteur à 2 choix alignés strictement côte à côte (`weight(1f)` chacun) avec tooltips détaillés.
 */
@Composable
private fun <T> SideBySideToggleRow(
    label: String,
    leftOption: Pair<T, String>,
    rightOption: Pair<T, String>,
    leftTooltip: String,
    rightTooltip: String,
    selectedValue: T,
    onSelect: (T) -> Unit
) {
    val colors = LocalNeon5KColors.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textPrimary
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val isLeftSelected = leftOption.first == selectedValue
            val isRightSelected = rightOption.first == selectedValue
            PixelButton(
                text = leftOption.second,
                tooltipText = leftTooltip,
                filled = isLeftSelected,
                accentColor = if (isLeftSelected) colors.primaryNeon else colors.textMuted,
                onClick = { onSelect(leftOption.first) },
                modifier = Modifier.weight(1f)
            )
            PixelButton(
                text = rightOption.second,
                tooltipText = rightTooltip,
                filled = isRightSelected,
                accentColor = if (isRightSelected) colors.primaryNeon else colors.textMuted,
                onClick = { onSelect(rightOption.first) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun <T> OptionSelectorRow(
    label: String,
    options: List<Pair<T, String>>,
    selectedValue: T,
    onSelect: (T) -> Unit
) {
    val colors = LocalNeon5KColors.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textPrimary
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            options.forEach { (value, text) ->
                val isSelected = value == selectedValue
                PixelButton(
                    text = text,
                    filled = isSelected,
                    accentColor = if (isSelected) colors.primaryNeon else colors.textMuted,
                    onClick = { onSelect(value) }
                )
            }
        }
    }
}

@Composable
private fun SaveFavoriteRulesDialog(
    suggestedName: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalNeon5KColors.current
    var favName by remember { mutableStateOf(suggestedName) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = CyberCutShape,
            color = colors.background,
            border = BorderStroke(1.5.dp, colors.secondaryNeon)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PixelIconCanvas(
                        icon = PixelIconId.STAR,
                        tint = colors.secondaryNeon,
                        iconSize = 16.dp
                    )
                    Text(
                        text = "SAUVEGARDER EN FAVORI",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.secondaryNeon
                    )
                }

                Text(
                    text = "Donnez un nom à cette configuration de règles pour la recharger en un clic :",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textMuted
                )

                BasicTextField(
                    value = favName,
                    onValueChange = { favName = it.take(28) },
                    textStyle = MaterialTheme.typography.titleMedium.copy(color = colors.textPrimary),
                    cursorBrush = SolidColor(colors.primaryNeon),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.surface, CyberCutShape)
                        .border(1.dp, colors.primaryNeon.copy(alpha = 0.65f), CyberCutShape)
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    decorationBox = { inner ->
                        if (favName.isEmpty()) {
                            Text(
                                text = "Ex : Soirée Potos 5000",
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.textMuted
                            )
                        }
                        inner()
                    }
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PixelButton(
                        text = "ANNULER",
                        filled = false,
                        accentColor = colors.textMuted,
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(2.dp))
                    PixelButton(
                        text = "ENREGISTRER",
                        enabled = favName.trim().isNotEmpty(),
                        accentColor = colors.primaryNeon,
                        onClick = { onConfirm(favName.trim()) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

private fun formatScoreSpace(value: Int): String =
    value.toString().reversed().chunked(3).joinToString(" ").reversed()

private fun cyclePlayerType(current: PlayerType): PlayerType = when (current) {
    PlayerType.HUMAN -> PlayerType.BOT_SAFE
    PlayerType.BOT_SAFE -> PlayerType.BOT_BALANCED
    PlayerType.BOT_BALANCED -> PlayerType.BOT_KAMIKAZE
    PlayerType.BOT_KAMIKAZE, PlayerType.REMOTE -> PlayerType.HUMAN
}

private fun playerTypeButtonLabel(type: PlayerType): String = when (type) {
    PlayerType.HUMAN -> "HUMAIN"
    PlayerType.BOT_SAFE -> "IA PRUDENTE"
    PlayerType.BOT_BALANCED -> "IA ÉQUILIBRÉE"
    PlayerType.BOT_KAMIKAZE -> "IA KAMIKAZE"
    PlayerType.REMOTE -> "DISTANT"
}

private fun playerTypeDescription(type: PlayerType): String = when (type) {
    PlayerType.HUMAN -> "Joueur local (Pass & Play)"
    PlayerType.BOT_SAFE -> "Bot Safe Runner (sécurise dès que P(glitch) > 28 %)"
    PlayerType.BOT_BALANCED -> "Bot Cyber Balanced (optimise l'espérance nette EV + dataset local)"
    PlayerType.BOT_KAMIKAZE -> "Bot Overclock Kamikaze (chasse les mains pleines)"
    PlayerType.REMOTE -> "Joueur distant (P2P / Réseau)"
}

private fun defaultNameForType(index: Int, type: PlayerType): String = when (type) {
    PlayerType.HUMAN -> "JOUEUR ${index + 1}"
    PlayerType.BOT_SAFE -> "SAFE-BOT #${index + 1}"
    PlayerType.BOT_BALANCED -> "CYBER-BOT #${index + 1}"
    PlayerType.BOT_KAMIKAZE -> "KAMIKAZE #${index + 1}"
    PlayerType.REMOTE -> "REMOTE #${index + 1}"
}

private val AUTO_PLAYER_NAME_REGEX = Regex(
    pattern = "^(JOUEUR \\d+|BOT #?\\d+|SAFE-BOT( #?\\d+)?|CYBER-BOT( #?\\d+)?|KAMIKAZE( #?\\d+)?|REMOTE( #?\\d+)?)$",
    option = RegexOption.IGNORE_CASE
)

/**
 * Retourne `true` si le nom est vide ou correspond à un nom par défaut généré automatiquement
 * (permet de renommer dynamiquement le joueur/bot au changement de rôle sans écraser un pseudo saisi à la main).
 */
private fun isAutoGeneratedPlayerName(name: String): Boolean {
    val trimmed = name.trim()
    return trimmed.isEmpty() || AUTO_PLAYER_NAME_REGEX.matches(trimmed)
}
