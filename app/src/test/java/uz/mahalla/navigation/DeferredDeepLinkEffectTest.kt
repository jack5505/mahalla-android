package uz.mahalla.navigation

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.navigation
import androidx.navigation.navDeepLink
import androidx.navigation.toRoute
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Отложенный deep link из пуша, пока стартовый пункт — гейт (issue #160) или
 * ещё непройденный онбординг/вход (issue #343).
 *
 * `NavHost.setGraph` сам разбирает `activity.intent` сразу после построения
 * графа и уходит `popUpTo(graph){inclusive=true}` — без отсрочки ссылка из
 * пуша вытеснила бы `BackendUrlRoute`/`UpdateRoute` раньше, чем человек до них
 * дошёл, либо у невошедшего человека собрала бы стек `OnboardingGraph → …`
 * мимо PIN, и первый же запрос за ссылкой упал бы в 401. Тест на композицию с
 * настоящим `NavHost` и настоящими маршрутами, как `SessionExpiryEffectTest`:
 * `pendingDeepLink` здесь играет роль интента, который `MainActivity` забрала
 * бы у `NavHost`.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class DeferredDeepLinkEffectTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private lateinit var navController: NavHostController

    @Test
    fun `a deep link is held back while the backend url gate is active`() {
        setContent(startDestination = BackendUrlRoute, pendingDeepLink = placeDeepLink("42"))

        assertRoute<BackendUrlRoute>()

        leaveGate(gate = BackendUrlRoute, appStart = MainGraph)

        assertRoute<PlaceRoute>()
    }

    @Test
    fun `a deep link is held back while the update gate is active`() {
        setContent(startDestination = UpdateRoute, pendingDeepLink = placeDeepLink("42"))

        assertRoute<UpdateRoute>()

        leaveGate(gate = UpdateRoute, appStart = MainGraph)

        assertRoute<PlaceRoute>()
    }

    /**
     * Невошедший человек (issue #343): граф стартует с `OnboardingGraph`, а не
     * с гейтом `BackendUrlRoute`/`UpdateRoute` — ссылка ждёт ровно так же,
     * иначе `OrderDeepLinkRoute` собрался бы в стек мимо PIN, и запрос за ним
     * ушёл бы без сессии.
     */
    @Test
    fun `a deep link is held back while onboarding has not finished`() {
        setContent(startDestination = OnboardingGraph, pendingDeepLink = placeDeepLink("42"))

        assertRoute<WelcomeRoute>()

        leaveGate(gate = OnboardingGraph, appStart = MainGraph)

        assertRoute<PlaceRoute>()
    }

    @Test
    fun `without a pending deep link the gate leads to the normal start`() {
        setContent(startDestination = BackendUrlRoute, pendingDeepLink = null)

        leaveGate(gate = BackendUrlRoute, appStart = MainGraph)

        assertRoute<DiscoveryRoute>()
    }

    @Test
    fun `the deep link is consumed only once`() {
        setContent(startDestination = BackendUrlRoute, pendingDeepLink = placeDeepLink("42"))

        leaveGate(gate = BackendUrlRoute, appStart = MainGraph)
        assertRoute<PlaceRoute>()

        // Дальнейшая навигация — обычные переходы человека внутри приложения,
        // а не повторный разбор той же ссылки: второй раз на неё уводить
        // нельзя, иначе таб переключался бы обратно на карточку заведения.
        navigate(WalletRoute)

        assertRoute<WalletRoute>()
    }

    /**
     * `MainActivity.onNewIntent` (issue #442): нажатие на пуш, когда
     * приложение уже запущено, подчиняется тому же правилу, что и холодный
     * старт — до гейта/входа ссылка не разбирается, а откладывается тем же
     * механизмом, что и выше.
     */
    @Test
    fun `onNewIntent before the gate defers the link instead of navigating`() {
        lateinit var deferredState: MutableState<Intent?>
        setContent(startDestination = BackendUrlRoute, pendingDeepLink = null) { deferredState = it }

        compose.runOnIdle {
            val handled = navController.handleNewIntentDeepLink(placeDeepLink("42")) {
                deferredState.value = it
            }
            assertFalse("ссылка не должна разбираться до гейта", handled)
        }
        compose.waitForIdle()
        assertRoute<BackendUrlRoute>()

        leaveGate(gate = BackendUrlRoute, appStart = MainGraph)

        assertRoute<PlaceRoute>()
    }

    /** Регрессия текущего поведения: внутри `MainGraph` ссылка не ждёт. */
    @Test
    fun `onNewIntent inside MainGraph navigates immediately`() {
        lateinit var deferredState: MutableState<Intent?>
        setContent(startDestination = MainGraph, pendingDeepLink = null) { deferredState = it }

        compose.runOnIdle {
            val handled = navController.handleNewIntentDeepLink(placeDeepLink("42")) {
                deferredState.value = it
            }
            assertTrue("ссылка внутри MainGraph должна разбираться сразу", handled)
        }
        compose.waitForIdle()

        assertRoute<PlaceRoute>()
    }

    /**
     * Регрессия авто-ревью PR #446 (issue #442): `PlaceRoute`, как и
     * большинство экранов-деталей в настоящем графе, объявлен вне
     * `MainGraph` — проверка «`MainGraph` есть в hierarchy» считала бы его
     * «до входа» и откладывала бы пуш, хотя человек давно за гейтом.
     */
    @Test
    fun `onNewIntent on a detail screen outside MainGraph navigates immediately`() {
        lateinit var deferredState: MutableState<Intent?>
        setContent(startDestination = MainGraph, pendingDeepLink = null) { deferredState = it }

        navigate(PlaceRoute("1"))
        assertRoute<PlaceRoute>()

        compose.runOnIdle {
            val handled = navController.handleNewIntentDeepLink(placeDeepLink("42")) {
                deferredState.value = it
            }
            assertTrue("ссылка на экране-детали должна разбираться сразу", handled)
        }
        compose.waitForIdle()

        assertRoute<PlaceRoute>()
        val openedPlaceId = compose.runOnIdle {
            navController.currentBackStackEntry?.toRoute<PlaceRoute>()?.placeId
        }
        assertEquals("42", openedPlaceId)
    }

    /** Две ссылки подряд за гейтом (issue #442): побеждает последняя нажатая. */
    @Test
    fun `onNewIntent twice behind the gate keeps the last link`() {
        lateinit var deferredState: MutableState<Intent?>
        setContent(startDestination = BackendUrlRoute, pendingDeepLink = null) { deferredState = it }

        compose.runOnIdle {
            navController.handleNewIntentDeepLink(placeDeepLink("42")) { deferredState.value = it }
        }
        compose.waitForIdle()
        assertRoute<BackendUrlRoute>()

        compose.runOnIdle {
            navController.handleNewIntentDeepLink(placeDeepLink("43")) { deferredState.value = it }
        }
        compose.waitForIdle()
        assertRoute<BackendUrlRoute>()

        leaveGate(gate = BackendUrlRoute, appStart = MainGraph)

        assertRoute<PlaceRoute>()
        val openedPlaceId = compose.runOnIdle {
            navController.currentBackStackEntry?.toRoute<PlaceRoute>()?.placeId
        }
        assertEquals("43", openedPlaceId)
    }

    /**
     * Вторая отложенная ссылка после того, как первая уже открылась (issue
     * #442): человек внутри `MainGraph` ушёл менять адрес бэкенда из профиля
     * (`BackendUrlRoute` объявлен вне `MainGraph` — `isBeforeMain()` снова
     * `true`, хотя вход давно пройден) и получил второй пуш. Булев флаг
     * «хоть одна ссылка уже разобрана» запер бы её навсегда; сверка по ссылке
     * на сам `Intent` — нет.
     */
    @Test
    fun `a second deep link after the gate is revisited is not lost`() {
        lateinit var deferredState: MutableState<Intent?>
        setContent(
            startDestination = BackendUrlRoute,
            pendingDeepLink = placeDeepLink("42"),
        ) { deferredState = it }

        leaveGate(gate = BackendUrlRoute, appStart = MainGraph)
        assertRoute<PlaceRoute>()

        // Назад на главный экран MainGraph (`handleDeepLink` стартует
        // отдельным стеком, как настоящий пуш, — своего `DiscoveryRoute` под
        // карточкой нет, поэтому назад идём явным переходом, а не `pop`).
        // Дальше — туда же, откуда в профиле открывают смену сервера
        // (`onChangeServer` в `MahallaNavHost`). `PlaceRoute` в этой
        // схеме-заглушке, как и в настоящем графе, объявлен вне `MainGraph` —
        // открыть смену сервера прямо с него проверяло бы не ту ветку.
        navigate(DiscoveryRoute)
        assertRoute<DiscoveryRoute>()

        // Смена сервера из профиля: экран вне MainGraph, попадание в стек без
        // popUpTo — то же, что `onChangeServer` в `MahallaNavHost`.
        navigate(BackendUrlRoute)
        assertRoute<BackendUrlRoute>()

        compose.runOnIdle {
            navController.handleNewIntentDeepLink(placeDeepLink("99")) { deferredState.value = it }
        }
        compose.waitForIdle()
        assertRoute<BackendUrlRoute>()

        // Назад с экрана смены сервера — туда же, откуда на него ушли.
        compose.runOnIdle { navController.popBackStack() }
        compose.waitForIdle()

        assertRoute<PlaceRoute>()
        val openedPlaceId = compose.runOnIdle {
            navController.currentBackStackEntry?.toRoute<PlaceRoute>()?.placeId
        }
        assertEquals("99", openedPlaceId)
    }

    private fun placeDeepLink(placeId: String): Intent = Intent(
        Intent.ACTION_VIEW,
        Uri.parse(DeepLinks.place(placeId)),
    )

    /** Симулирует уход с гейта — то, что делают `onSaved`/`onContinue`. */
    private fun leaveGate(gate: Any, appStart: Any) {
        compose.runOnIdle {
            navController.navigate(appStart) {
                popUpTo(gate) { inclusive = true }
            }
        }
        compose.waitForIdle()
    }

    private fun navigate(route: Any) {
        compose.runOnIdle { navController.navigate(route) }
        compose.waitForIdle()
    }

    private inline fun <reified T : Any> assertRoute() {
        val destination = compose.runOnIdle { navController.currentDestination }
        assertTrue(
            "оказались не там: ${destination?.route}",
            destination?.hasRoute(T::class) == true,
        )
    }

    /**
     * Граф-заглушка формой как настоящий: гейты и карточка заведения — вне
     * графов, основной раздел — вложенный граф, как в `MahallaNavHost`.
     *
     * @param onDeferredState забирает состояние, в которое пишет
     * `DeferredDeepLinkEffect` — так тест может обновлять ссылку по ходу,
     * как это делает `onNewIntent` (issue #442) через `MainActivity.pendingDeepLinkState`.
     */
    private fun setContent(
        startDestination: Any,
        pendingDeepLink: Intent?,
        onDeferredState: (MutableState<Intent?>) -> Unit = {},
    ) {
        compose.setContent {
            navController = androidx.navigation.compose.rememberNavController()
            val deferredState = remember { mutableStateOf(pendingDeepLink) }
            onDeferredState(deferredState)
            DeferredDeepLinkEffect(navController = navController, pendingDeepLink = deferredState.value)
            NavHost(navController = navController, startDestination = startDestination) {
                composable<BackendUrlRoute> { Stub() }
                composable<UpdateRoute> { Stub() }
                composable<PlaceRoute>(
                    deepLinks = listOf(navDeepLink { uriPattern = DeepLinks.PLACE_PATTERN }),
                ) { Stub() }
                navigation<OnboardingGraph>(startDestination = WelcomeRoute) {
                    composable<WelcomeRoute> { Stub() }
                }
                navigation<MainGraph>(startDestination = DiscoveryRoute) {
                    composable<DiscoveryRoute> { Stub() }
                    composable<WalletRoute> { Stub() }
                }
            }
        }
        compose.waitForIdle()
    }

    @Composable
    private fun Stub() {
        Text(text = "stub")
    }
}
