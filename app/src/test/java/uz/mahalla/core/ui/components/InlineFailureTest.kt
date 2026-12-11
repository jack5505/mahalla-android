package uz.mahalla.core.ui.components

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import uz.mahalla.R
import uz.mahalla.core.result.ApiError
import uz.mahalla.core.result.ApiFailure
import uz.mahalla.ui.theme.MahallaTheme

/**
 * Один компонент вместо десяти побайтовых копий по экранам (issue #444) —
 * раньше поведение (виден ли текст, нажимает ли «повторить») проверялось
 * (если вообще проверялось) заново на каждом экране.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, qualifiers = "w393dp-h852dp-mdpi")
class InlineFailureTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private var retryCalls = 0

    private val retryLabel: String get() = compose.activity.getString(R.string.action_retry)
    private val noConnectionLabel: String get() =
        compose.activity.getString(R.string.error_no_connection)

    @Test
    fun `shows the default failure text`() {
        setContent(failure = ApiFailure(ApiError.NoConnection), onRetry = null)

        compose.onNodeWithText(noConnectionLabel).assertExists()
    }

    @Test
    fun `without onRetry there is no retry button`() {
        setContent(failure = ApiFailure(ApiError.NoConnection), onRetry = null)

        compose.onNodeWithText(retryLabel).assertDoesNotExist()
    }

    @Test
    fun `retry tap calls onRetry`() {
        setContent(failure = ApiFailure(ApiError.NoConnection), onRetry = { retryCalls++ })

        compose.onNodeWithText(retryLabel).performClick()

        assertEquals(1, retryCalls)
    }

    @Test
    fun `message overrides the default failure text`() {
        val sourceLabel = "Не удалось загрузить брони"
        setContent(
            failure = ApiFailure(ApiError.NoConnection),
            onRetry = {},
            message = sourceLabel,
        )

        compose.onNodeWithText(sourceLabel).assertExists()
        compose.onNodeWithText(noConnectionLabel).assertDoesNotExist()
    }

    private fun setContent(
        failure: ApiFailure,
        onRetry: (() -> Unit)?,
        message: String? = null,
    ) {
        compose.setContent {
            MahallaTheme {
                if (message != null) {
                    InlineFailure(failure = failure, onRetry = onRetry, message = message)
                } else {
                    InlineFailure(failure = failure, onRetry = onRetry)
                }
            }
        }
        compose.waitForIdle()
    }
}
