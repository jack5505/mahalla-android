package uz.mahalla.feature.notifications.push

import android.app.Application
import android.app.NotificationManager
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertNull
import org.junit.Assert.assertNotNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.junit.runner.RunWith
import uz.mahalla.data.prefs.SettingsDataStore
import uz.mahalla.feature.notifications.domain.NotificationCategory
import java.io.File

/**
 * `ensureAll()` заводит каналы только для [NotificationCategory.visible]
 * (issue #443): без кошелька и подписок (issue #333) системный канал
 * «Платежи» никогда не получит уведомления, а в настройках приложения
 * оставался бы переключатель для функции, которой нет.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class NotificationChannelsTest {

    @get:Rule
    val temporaryFolder = TemporaryFolder()

    private val context = ApplicationProvider.getApplicationContext<Application>()
    private val manager = context.getSystemService(NotificationManager::class.java)

    @Test
    fun `ensureAll does not create the payments channel while payments are out of release scope`() =
        runTest {
            newChannels().ensureAll()

            assertNull(manager.getNotificationChannel(NotificationCategory.Payments.id))
        }

    @Test
    fun `ensureAll still creates every visible category's channel`() = runTest {
        newChannels().ensureAll()

        NotificationCategory.visible.forEach { category ->
            assertNotNull(manager.getNotificationChannel(category.id))
        }
    }

    private fun newChannels(): NotificationChannels {
        val settings = SettingsDataStore(
            PreferenceDataStoreFactory.create(
                produceFile = { File(temporaryFolder.root, "settings.preferences_pb") },
            ),
        )
        return NotificationChannels(context, settings)
    }
}
