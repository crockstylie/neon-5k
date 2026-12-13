package fr.antoinehory.neon5k.domain.model

import fr.antoinehory.neon5k.domain.ai.RollProbabilityTable
import fr.antoinehory.neon5k.domain.rules.BumpOpponentMode
import fr.antoinehory.neon5k.domain.rules.FiveThousandEngine
import fr.antoinehory.neon5k.domain.rules.GameRulesConfig
import fr.antoinehory.neon5k.domain.rules.ThreeStrikesMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Tests unitaires JVM de [ScoreSheetProjector] et des probabilités strictes de [RollProbabilityTable.getExactFinishOdds].
 */
class ScoreSheetProjectorTest {

    private fun EngineResult.requireSuccess() = (this as EngineResult.Success).state

    @Test
    fun `glitches at zero never create strikes or extra boxes and strikes attach to existing score box`() {
        val rules = GameRulesConfig.CLASSIC_5_DICE.copy(
            openingThreshold = 500,
            threeStrikesMode = ThreeStrikesMode.REVERT_TO_PREVIOUS_PERSIST_STRIKES
        )
        var state = FiveThousandEngine.startNewMatch(
            "paper_exact_flow",
            rules,
            listOf(PlayerState(id = 0, name = "Solo"))
        )

        // 1) Glitch 4 fois au début -> une seule case `0` sans aucune coche !
        repeat(4) {
            state = FiveThousandEngine.rollDice(state, listOf(2, 3, 4, 6, 6)).requireSuccess()
            state = FiveThousandEngine.acknowledgeBustAndEndTurn(state).requireSuccess()
        }
        assertEquals(0, state.players[0].score)
        assertEquals(0, state.players[0].consecutiveBusts)
        val afterFourGlitches = ScoreSheetProjector.build(state)
        val col0AfterGlitches = afterFourGlitches.rows.flatMap { it.cells[0].palierTokens }
        assertEquals(1, col0AfterGlitches.size)
        assertEquals(0, col0AfterGlitches[0].score)
        assertEquals(0, col0AfterGlitches[0].strikes)

        // 2) Score 1000 -> remplace la case initiale 0 par `1000`
        state = FiveThousandEngine.rollDice(state, listOf(1, 1, 1, 2, 3)).requireSuccess()
        state = FiveThousandEngine.selectAllScoringDice(state).requireSuccess()
        state = FiveThousandEngine.bankTurn(state).requireSuccess()

        // 3) Glitch -> pas de nouvelle case 1000, mais 1 coche devant la case 1000
        state = FiveThousandEngine.rollDice(state, listOf(2, 3, 4, 6, 6)).requireSuccess()
        state = FiveThousandEngine.acknowledgeBustAndEndTurn(state).requireSuccess()
        assertEquals(1, state.players[0].consecutiveBusts)
        val after1000Glitch = ScoreSheetProjector.build(state).rows.flatMap { it.cells[0].palierTokens }
        assertEquals(1, after1000Glitch.size)
        assertEquals(1000, after1000Glitch[0].score)
        assertEquals(1, after1000Glitch[0].strikes)

        // 4) Score 500 -> nouvelle case 1500
        state = FiveThousandEngine.rollDice(state, listOf(5, 5, 5, 2, 3)).requireSuccess()
        state = FiveThousandEngine.selectAllScoringDice(state).requireSuccess()
        state = FiveThousandEngine.bankTurn(state).requireSuccess()

        // 5) Score 200 -> nouvelle case 1700
        state = FiveThousandEngine.rollDice(state, listOf(2, 2, 2, 3, 4)).requireSuccess()
        state = FiveThousandEngine.selectAllScoringDice(state).requireSuccess()
        state = FiveThousandEngine.bankTurn(state).requireSuccess()

        // 6) Glitch -> pas de nouvelle case 1700, mais 1 coche dans la case 1700
        state = FiveThousandEngine.rollDice(state, listOf(2, 3, 4, 6, 6)).requireSuccess()
        state = FiveThousandEngine.acknowledgeBustAndEndTurn(state).requireSuccess()

        val finalTokens = ScoreSheetProjector.build(state).rows.flatMap { it.cells[0].palierTokens }
        assertEquals(3, finalTokens.size)

        assertEquals(1000, finalTokens[0].score)
        assertEquals(1, finalTokens[0].strikes)
        assertFalse(finalTokens[0].isActiveCurrentScore)

        assertEquals(1500, finalTokens[1].score)
        assertEquals(0, finalTokens[1].strikes)
        assertFalse(finalTokens[1].isActiveCurrentScore)

        assertEquals(1700, finalTokens[2].score)
        assertEquals(1, finalTokens[2].strikes)
        assertTrue(finalTokens[2].isActiveCurrentScore)
    }

    @Test
    fun `projector tracks strikes per palier bump collision and imminent bump target`() {
        val rules = GameRulesConfig.CLASSIC_5_DICE.copy(
            openingThreshold = 500,
            bumpOpponentMode = BumpOpponentMode.MINUS_500,
            threeStrikesMode = ThreeStrikesMode.REVERT_TO_PREVIOUS_PERSIST_STRIKES
        )
        val players = listOf(
            PlayerState(id = 0, name = "Alice"),
            PlayerState(id = 1, name = "Bob")
        )
        var state = FiveThousandEngine.startNewMatch("sheet_1", rules, players)

        // Alice banque 1000 (brelan d'As) -> case #1 Alice = 1000
        state = FiveThousandEngine.rollDice(state, listOf(1, 1, 1, 2, 3)).requireSuccess()
        state = FiveThousandEngine.selectAllScoringDice(state).requireSuccess()
        state = FiveThousandEngine.bankTurn(state).requireSuccess()

        // Bob glitch -> reste sur une seule case 0 sans coche !
        state = FiveThousandEngine.rollDice(state, listOf(2, 3, 4, 6, 6)).requireSuccess()
        assertEquals(TurnPhase.BUSTED, state.turn.phase)
        state = FiveThousandEngine.acknowledgeBustAndEndTurn(state).requireSuccess()
        assertEquals(0, state.players[1].consecutiveBusts)

        // Alice glitch -> 1 coche directement sur sa case #1 (1000)
        state = FiveThousandEngine.rollDice(state, listOf(2, 3, 4, 6, 6)).requireSuccess()
        state = FiveThousandEngine.acknowledgeBustAndEndTurn(state).requireSuccess()

        // Bob sélectionne un brelan d'As (1000) -> alerte préventive "Cible Chapeau" sur Alice !
        state = FiveThousandEngine.rollDice(state, listOf(1, 1, 1, 2, 3)).requireSuccess()
        state = FiveThousandEngine.selectAllScoringDice(state).requireSuccess()

        val previewModel = ScoreSheetProjector.build(state)
        assertEquals(1000, previewModel.imminentBumpScore)
        assertEquals(listOf(0), previewModel.imminentBumpTargetPlayerIds.toList())
        assertEquals(listOf("Alice"), previewModel.imminentBumpTargetNames)

        val aliceBoxPreview = previewModel.rows[0].cells[0].palierTokens.single()
        assertTrue(aliceBoxPreview.isImminentBumpTarget)
        assertEquals(1, aliceBoxPreview.strikes)

        // Cellule Live de Bob en ligne #2 (juste sous sa case initiale 0)
        val bobLive = previewModel.rows[1].cells[1].liveState
        assertEquals(1000, bobLive?.provisionalPot)
        assertEquals(listOf("Alice"), bobLive?.projectedBumpTargetNames)

        // Bob banque -> Chapeau infligé à Alice (qui reçoit une nouvelle case ↓500)
        state = FiveThousandEngine.bankTurn(state).requireSuccess()
        val finalModel = ScoreSheetProjector.build(state)
        val aliceBox0After = finalModel.rows[0].cells[0].palierTokens.single()
        assertFalse(aliceBox0After.isActiveCurrentScore)
        assertEquals("Bob", aliceBox0After.wasCrushedByBumpByName)

        val aliceBox1After = finalModel.rows[1].cells[0].palierTokens.single()
        assertTrue(aliceBox1After.isActiveCurrentScore)
        assertEquals(500, aliceBox1After.score)
        assertEquals(PalierOrigin.BUMPED_DOWN, aliceBox1After.origin)

        val bobBox0After = finalModel.rows[0].cells[1].palierTokens.single()
        assertTrue(bobBox0After.isActiveCurrentScore)
        assertEquals(1000, bobBox0After.score)
        assertEquals(listOf("Alice"), bobBox0After.inflictedBumpOnNames)
    }

    @Test
    fun `exact finish odds increase bust probability when remaining target is small`() {
        val rules = GameRulesConfig.CLASSIC_5_DICE
        val normalOdds = RollProbabilityTable.getOdds(remainingDice = 5, config = rules)
        val tightOdds = RollProbabilityTable.getExactFinishOdds(remainingDice = 5, maxAllowedPoints = 200, config = rules)

        assertTrue(
            "Tight exact-finish bust+overflow probability (${tightOdds.bustProbability}) must exceed normal bust (${normalOdds.bustProbability})",
            tightOdds.bustProbability > normalOdds.bustProbability
        )
        assertTrue(tightOdds.expectedMaxGain < normalOdds.expectedMaxGain)

        val impossibleOdds = RollProbabilityTable.getExactFinishOdds(remainingDice = 5, maxAllowedPoints = 0, config = rules)
        assertEquals(1.0, impossibleOdds.bustProbability, 0.0001)
    }
}
