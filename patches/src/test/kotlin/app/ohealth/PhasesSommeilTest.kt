package app.ohealth

import app.ohealth.extension.PhasesSommeil
import com.heytap.databaseengine.model.CommonBackBean
import com.heytap.databaseengine.model.sleepdaystat.SleepDayFrgData
import com.heytap.databaseengine.model.sleepdaystat.SleepDayStat
import com.heytap.databaseengine.model.sleepdaystat.SleepMainData
import com.heytap.databaseengine.model.sleepdaystat.SleepPiece
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

// Types de segment d'OHealth : 0 éveil, 2 profond, 3 paradoxal, 4 léger.
private const val EVEIL = 0
private const val PROFOND = 2
private const val PARADOXAL = 3
private const val LEGER = 4

private const val MIN = 60_000L

private fun segment(debut: Long, fin: Long, type: Int) =
    SleepPiece("ssoid", "montre", debut * MIN, fin * MIN, type, false)

private fun morceau(debut: Long, fin: Long, segments: MutableList<SleepPiece>? = mutableListOf()) =
    SleepDayFrgData(debut * MIN, fin * MIN, segments)

private fun nuit(principal: List<SleepPiece>?, vararg morceaux: SleepDayFrgData) =
    SleepDayStat(SleepMainData(principal), morceaux.toMutableList())

/** Les segments en minutes : (début, fin, type). */
private fun SleepDayFrgData.enMinutes() =
    sleepUnitDataList!!.map { Triple(it.startTimestamp / MIN, it.endTimestamp / MIN, it.sleepType) }

/** Les règles que vérifie SleepSessionRecord de Santé Connect, faute de quoi l'envoi plante. */
private fun SleepDayFrgData.verifieReglesSanteConnect() {
    var finPrecedente = sleepInTime
    sleepUnitDataList!!.forEach {
        assertTrue(it.startTimestamp < it.endTimestamp, "segment vide ou à l'envers")
        assertTrue(it.startTimestamp >= finPrecedente, "segments qui se chevauchent ou sortent de la nuit")
        finPrecedente = it.endTimestamp
    }
    assertTrue(finPrecedente <= sleepOutTime, "segment après la fin de la nuit")
}

class PhasesSommeilTest {
    @Test
    fun `un morceau sans segments recoit ceux du sommeil principal`() {
        val morceau = morceau(0, 90)
        val nuit = nuit(
            listOf(segment(0, 30, LEGER), segment(30, 60, PROFOND), segment(60, 90, PARADOXAL)),
            morceau,
        )

        PhasesSommeil.completer(CommonBackBean(0, mutableListOf(nuit)))

        assertEquals(listOf(Triple(0L, 30L, LEGER), Triple(30L, 60L, PROFOND), Triple(60L, 90L, PARADOXAL)), morceau.enMinutes())
    }

    @Test
    fun `chaque morceau de la nuit ne recoit que ses propres segments`() {
        val avantReveil = morceau(0, 60)
        val apresReveil = morceau(120, 180)
        val nuit = nuit(
            listOf(
                segment(0, 60, LEGER),
                segment(60, 120, EVEIL), // réveil nocturne, entre les deux morceaux
                segment(120, 150, PROFOND),
                segment(150, 180, LEGER),
            ),
            avantReveil,
            apresReveil,
        )

        PhasesSommeil.completer(CommonBackBean(0, listOf(nuit)))

        assertEquals(listOf(Triple(0L, 60L, LEGER)), avantReveil.enMinutes())
        assertEquals(listOf(Triple(120L, 150L, PROFOND), Triple(150L, 180L, LEGER)), apresReveil.enMinutes())
    }

    @Test
    fun `un morceau qui a deja ses segments est laisse tel quel`() {
        val siens = mutableListOf(segment(0, 90, LEGER))
        val morceau = morceau(0, 90, siens)
        val nuit = nuit(listOf(segment(0, 45, PROFOND), segment(45, 90, LEGER)), morceau)

        PhasesSommeil.completer(CommonBackBean(0, listOf(nuit)))

        assertSame(siens, morceau.sleepUnitDataList)
        assertEquals(listOf(Triple(0L, 90L, LEGER)), morceau.enMinutes())
    }

    @Test
    fun `les segments qui debordent du morceau sont rognes`() {
        val morceau = morceau(10, 50)
        val nuit = nuit(listOf(segment(0, 20, LEGER), segment(20, 40, PROFOND), segment(40, 70, PARADOXAL)), morceau)

        PhasesSommeil.completer(CommonBackBean(0, listOf(nuit)))

        assertEquals(listOf(Triple(10L, 20L, LEGER), Triple(20L, 40L, PROFOND), Triple(40L, 50L, PARADOXAL)), morceau.enMinutes())
        morceau.verifieReglesSanteConnect()
    }

    @Test
    fun `des segments desordonnes ou qui se chevauchent deviennent une suite valide pour Sante Connect`() {
        val morceau = morceau(0, 100)
        val nuit = nuit(
            listOf(
                segment(50, 100, LEGER),
                segment(0, 30, PROFOND),
                segment(20, 60, PARADOXAL), // chevauche le précédent et le suivant
                segment(70, 70, EVEIL), // vide
            ),
            morceau,
        )

        PhasesSommeil.completer(CommonBackBean(0, listOf(nuit)))

        assertEquals(listOf(Triple(0L, 30L, PROFOND), Triple(30L, 60L, PARADOXAL), Triple(60L, 100L, LEGER)), morceau.enMinutes())
        morceau.verifieReglesSanteConnect()
    }

    @Test
    fun `une sieste hors du sommeil principal reste sans segments`() {
        val sieste = morceau(800, 830)
        val nuit = nuit(listOf(segment(0, 60, LEGER)), morceau(0, 60), sieste)

        PhasesSommeil.completer(CommonBackBean(0, listOf(nuit)))

        assertTrue(sieste.sleepUnitDataList!!.isEmpty())
    }

    @Test
    fun `une liste de segments absente devient une liste vide plutot qu'un plantage`() {
        val morceau = morceau(800, 830, segments = null)
        val nuit = nuit(listOf(segment(0, 60, LEGER)), morceau)

        PhasesSommeil.completer(CommonBackBean(0, listOf(nuit)))

        assertTrue(morceau.sleepUnitDataList!!.isEmpty())
    }

    @Test
    fun `sans sommeil principal ou sans resultat exploitable rien ne change ni ne plante`() {
        val morceau = morceau(0, 60)

        PhasesSommeil.completer(CommonBackBean(0, listOf(SleepDayStat(null, mutableListOf(morceau)))))
        PhasesSommeil.completer(CommonBackBean(0, listOf(nuit(null, morceau))))
        PhasesSommeil.completer(CommonBackBean(0, listOf(SleepDayStat(SleepMainData(emptyList()), null))))
        PhasesSommeil.completer(CommonBackBean(0, listOf("pas une nuit", null)))
        PhasesSommeil.completer(CommonBackBean(0, "pas une liste"))
        PhasesSommeil.completer(CommonBackBean(0, null))
        PhasesSommeil.completer(null)

        assertTrue(morceau.sleepUnitDataList!!.isEmpty())
    }
}
