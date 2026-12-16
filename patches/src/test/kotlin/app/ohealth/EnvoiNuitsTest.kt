package app.ohealth

import app.ohealth.extension.EnvoiNuits
import com.heytap.databaseengineservice.sync.responsebean.SleepDayStatPOJO
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private const val CALME_MS = 200L

/** Une nuit du cloud, fabriquée : seule sa date compte ici. */
private fun nuit(date: Int) = SleepDayStatPOJO().apply { this.date = date }

private fun minuit(annee: Int, mois: Int, jour: Int) =
    LocalDate.of(annee, mois, jour).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

class EnvoiNuitsTest {
    /** Les envois demandés à Santé Connect : (début, fin). */
    private val envois = LinkedBlockingQueue<Pair<Long, Long>>()
    private val envoi = EnvoiNuits(CALME_MS) { debut, fin -> envois.add(debut to fin) }

    private fun prochainEnvoi() = envois.poll(5, TimeUnit.SECONDS)
    private fun aucunEnvoi() = assertNull(envois.poll(CALME_MS * 3, TimeUnit.MILLISECONDS))

    @Test
    fun `les nuits enregistrees partent depuis le jour de la plus ancienne jusqu'a maintenant`() {
        val avant = System.currentTimeMillis()

        envoi.noter(listOf(nuit(20260312), nuit(20260310), nuit(20260311)))
        envoi.programmer()

        val (debut, fin) = assertNotNull(prochainEnvoi())
        assertEquals(minuit(2026, 3, 10), debut)
        assertTrue(fin in avant..System.currentTimeMillis())
        aucunEnvoi()
    }

    @Test
    fun `des lots rapproches font un seul envoi`() {
        listOf(20260312, 20260201, 20260215).forEach {
            envoi.noter(listOf(nuit(it)))
            envoi.programmer()
        }

        assertEquals(minuit(2026, 2, 1), assertNotNull(prochainEnvoi()).first)
        aucunEnvoi()
    }

    @Test
    fun `l'envoi suivant ne repart pas des nuits deja envoyees`() {
        envoi.noter(listOf(nuit(20260201)))
        envoi.programmer()
        assertNotNull(prochainEnvoi())

        envoi.noter(listOf(nuit(20260312)))
        envoi.programmer()

        assertEquals(minuit(2026, 3, 12), assertNotNull(prochainEnvoi()).first)
    }

    @Test
    fun `rien ne part tant que les nuits ne sont pas enregistrees`() {
        envoi.noter(listOf(nuit(20260312)))

        aucunEnvoi()
    }

    @Test
    fun `une reponse du cloud sans nuit datee n'envoie rien`() {
        listOf(null, emptyList(), listOf(null), listOf(nuit(0)), listOf("pas une nuit")).forEach {
            envoi.noter(it)
            envoi.programmer()
        }

        aucunEnvoi()
    }

    @Test
    fun `un envoi qui echoue n'empeche pas les suivants`() {
        var premier = true
        val fragile = EnvoiNuits(CALME_MS) { debut, fin ->
            if (premier) {
                premier = false
                throw IllegalStateException("Santé Connect indisponible")
            }
            envois.add(debut to fin)
        }
        fragile.noter(listOf(nuit(20260310)))
        fragile.programmer()
        aucunEnvoi()

        fragile.noter(listOf(nuit(20260312)))
        fragile.programmer()

        // Les nuits de l'envoi raté repartent avec les suivantes.
        assertEquals(minuit(2026, 3, 10), assertNotNull(prochainEnvoi()).first)
    }
}
