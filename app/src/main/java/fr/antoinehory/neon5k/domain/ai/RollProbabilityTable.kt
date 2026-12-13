package fr.antoinehory.neon5k.domain.ai

import fr.antoinehory.neon5k.domain.rules.DiceScorer
import fr.antoinehory.neon5k.domain.rules.GameRulesConfig
import kotlin.math.pow

/**
 * Statistiques exactes d'un lancer de `remainingDice` dés (`1..6`) pour une [GameRulesConfig] donnée.
 *
 * @property remainingDice Nombre de dés lancés (`1..6`).
 * @property bustProbability Probabilité exacte (`0.0..1.0`) de faire un coup nul (aucun dé scorant).
 * @property expectedMaxGain Espérance mathématique du gain maximal sur ce lancer (en supposant qu'on prenne les meilleurs dés scorants).
 */
data class RollOdds(
    val remainingDice: Int,
    val bustProbability: Double,
    val expectedMaxGain: Double
) {
    val scoringProbability: Double
        get() = (1.0 - bustProbability).coerceIn(0.0, 1.0)
}

/**
 * Calculateur exact et cache des probabilités de coup nul et d'espérance de gain au 5000
 * par énumération exhaustive de tous les tirages possibles ($6^N$, de $6^1 = 6$ à $6^6 = 46\,656$ tirages).
 * Pur Kotlin (zéro dépendance Android).
 */
object RollProbabilityTable {

    private data class CachedOddsEntry(
        val odds: RollOdds,
        val totalOutcomes: Int,
        val maxPointsHistogram: Map<Int, Int>
    )

    private val cache = mutableMapOf<String, Map<Int, CachedOddsEntry>>()

    /**
     * Retourne les probabilités exactes pour un lancer de [remainingDice] dés (`1..6`) selon [config].
     */
    fun getOdds(
        remainingDice: Int,
        config: GameRulesConfig
    ): RollOdds {
        val clampedDice = remainingDice.coerceIn(1, config.diceCount)
        val table = getEntriesForConfig(config)
        return table.getValue(clampedDice).odds
    }

    /**
     * Retourne les probabilités exactes en tenant compte d'un plafond de points [maxAllowedPoints]
     * lorsque la règle stricte `exactFinishRequired` est active : tout tirage dont le score scorant
     * naturel maximal (`maxEval.totalPoints`) dépasse [maxAllowedPoints] compte comme un échec (tour perdu).
     */
    fun getExactFinishOdds(
        remainingDice: Int,
        maxAllowedPoints: Int,
        config: GameRulesConfig
    ): RollOdds {
        val clampedDice = remainingDice.coerceIn(1, config.diceCount)
        val entry = getEntriesForConfig(config).getValue(clampedDice)
        if (maxAllowedPoints <= 0) {
            return RollOdds(
                remainingDice = clampedDice,
                bustProbability = 1.0,
                expectedMaxGain = 0.0
            )
        }
        var failCount = 0
        var validGainSum = 0L
        var validCount = 0
        for ((points, count) in entry.maxPointsHistogram) {
            if (points == 0 || points > maxAllowedPoints) {
                failCount += count
            } else {
                validCount += count
                validGainSum += points.toLong() * count.toLong()
            }
        }
        return RollOdds(
            remainingDice = clampedDice,
            bustProbability = failCount.toDouble() / entry.totalOutcomes.toDouble(),
            expectedMaxGain = if (validCount > 0) {
                validGainSum.toDouble() / entry.totalOutcomes.toDouble()
            } else {
                0.0
            }
        )
    }

    /**
     * Retourne la table complète (`1..config.diceCount`) pour la configuration de règles fournie.
     */
    fun getTableForConfig(config: GameRulesConfig): Map<Int, RollOdds> =
        getEntriesForConfig(config).mapValues { (_, entry) -> entry.odds }

    @Synchronized
    private fun getEntriesForConfig(config: GameRulesConfig): Map<Int, CachedOddsEntry> {
        val key = config.fingerprint()
        cache[key]?.let { return it }

        val computed = (1..config.diceCount).associateWith { diceCount ->
            computeExactEntry(diceCount, config)
        }
        cache[key] = computed
        return computed
    }

    private fun computeExactEntry(
        diceCount: Int,
        config: GameRulesConfig
    ): CachedOddsEntry {
        val totalOutcomes = 6.0.pow(diceCount.toDouble()).toInt()
        val currentRoll = IntArray(diceCount)
        var bustCount = 0
        var totalMaxPoints = 0L
        val histogram = HashMap<Int, Int>(64)

        fun enumerate(depth: Int) {
            if (depth == diceCount) {
                val faces = currentRoll.toList()
                val eval = DiceScorer.evaluateMaxScoringSubset(faces, config)
                val pts = if (!eval.isValid) 0 else eval.totalPoints
                histogram[pts] = (histogram[pts] ?: 0) + 1
                if (pts == 0) {
                    bustCount++
                } else {
                    totalMaxPoints += pts
                }
                return
            }
            for (face in 1..6) {
                currentRoll[depth] = face
                enumerate(depth + 1)
            }
        }

        enumerate(0)

        return CachedOddsEntry(
            odds = RollOdds(
                remainingDice = diceCount,
                bustProbability = bustCount.toDouble() / totalOutcomes.toDouble(),
                expectedMaxGain = totalMaxPoints.toDouble() / totalOutcomes.toDouble()
            ),
            totalOutcomes = totalOutcomes,
            maxPointsHistogram = histogram
        )
    }
}
