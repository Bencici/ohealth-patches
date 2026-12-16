package app.ohealth

import android.app.job.JobInfo
import android.app.job.JobScheduler
import android.content.ComponentName
import android.content.ContentResolver
import android.content.Context
import app.ohealth.extension.RapatriementNuits
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val HEURE = 3_600_000L

private object Copie : Context() {
    override fun getContentResolver(): ContentResolver = error("inutile ici")
    override fun getPackageName() = "com.exemple.copie"
    override fun getSystemService(name: String): Any? = error("inutile ici")
}

/** Retient les tâches comme le planificateur d'Android : une seule par numéro. */
private class Planificateur : JobScheduler() {
    val taches = mutableMapOf<Int, JobInfo>()
    var demandes = 0

    override fun schedule(job: JobInfo): Int {
        demandes++
        taches[job.id] = job
        return RESULT_SUCCESS
    }

    override fun getPendingJob(jobId: Int) = taches[jobId]
}

class RapatriementNuitsTest {
    private val planificateur = Planificateur()

    @Test
    fun `une seule tache est prevue, toutes les quatre heures, avec reseau, meme apres un redemarrage`() {
        RapatriementNuits.planifier(Copie, planificateur)

        val tache = planificateur.taches.values.single()
        assertEquals(4 * HEURE, tache.intervalMillis)
        assertEquals(JobInfo.NETWORK_TYPE_ANY, tache.networkType)
        assertTrue(tache.isPersisted)
        assertEquals(
            ComponentName(Copie, Class.forName("app.ohealth.extension.RapatriementNuitsService")),
            tache.service,
        )
    }

    @Test
    fun `la premiere fois n'a pas lieu pendant la connexion au compte`() {
        RapatriementNuits.planifier(Copie, planificateur)

        // Android ne lance la tâche que dans les dernières heures de chaque période.
        assertTrue(planificateur.taches.values.single().flexMillis <= 2 * HEURE)
    }

    @Test
    fun `rouvrir l'appli ne repousse pas la tache deja prevue`() {
        repeat(3) { RapatriementNuits.planifier(Copie, planificateur) }

        assertEquals(1, planificateur.demandes)
    }

    @Test
    fun `une tache prevue par une version precedente prend la nouvelle periode`() {
        RapatriementNuits.planifier(Copie, planificateur)
        val ancienne = planificateur.taches.values.single()
        planificateur.taches[ancienne.id] = JobInfo.Builder(ancienne.id, ancienne.service).setPeriodic(12 * HEURE, HEURE).build()

        RapatriementNuits.planifier(Copie, planificateur)

        assertEquals(4 * HEURE, planificateur.taches.getValue(ancienne.id).intervalMillis)
    }
}
