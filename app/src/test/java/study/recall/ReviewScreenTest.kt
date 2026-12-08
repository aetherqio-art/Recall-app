package study.recall

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h640dp")
class ReviewScreenTest {
    val ui = createAndroidComposeRule<MainActivity>()
    @get:Rule val rules: org.junit.rules.TestRule = org.junit.rules.RuleChain.outerRule(
        object : org.junit.rules.ExternalResource() {
            override fun before() {
                val field=RecallDb::class.java.getDeclaredField("instance")
                field.isAccessible=true
                (field.get(null) as? RecallDb)?.close()
                field.set(null,null)
                val ctx=androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
                ctx.deleteDatabase("recall.db")
                ctx.getSharedPreferences("appearance",0).edit().clear().commit()
            }
        }).around(ui)

    @Test fun customListAppearsInCards() {
        ui.waitUntil(30_000) { ui.onAllNodesWithText("Начать повторение").fetchSemanticsNodes().isNotEmpty() }
        kotlinx.coroutines.runBlocking {
            val store=RecallDb.get(ui.activity.applicationContext).store()
            val list=Deck("My list")
            store.addDeck(list)
            store.add(listOf(Flashcard(deck=list,front="My word",back="Answer")))
        }
        ui.waitUntil(10_000) { ui.onAllNodesWithText("My list").fetchSemanticsNodes().isNotEmpty() }
        ui.onNodeWithText("My list").performScrollTo().performClick()
        ui.onNodeWithText("My word").assertExists()
        ui.onNodeWithText("curb emissions").assertDoesNotExist()
        ui.onNodeWithText("Удалить список").assertExists()
    }
    @Test fun settingsPersistAcrossRecreation() {
        ui.onNodeWithContentDescription("Настройки").performClick()
        ui.onNodeWithContentDescription("Ночной режим").performClick()
        ui.onNodeWithText("English").performClick()
        ui.onNodeWithText("Author").assertExists()
        ui.onNodeWithText("@bezostanovvk").assertExists()
        ui.onNodeWithText("Done").performClick()
        ui.activityRule.scenario.recreate()
        ui.onNodeWithContentDescription("Settings").performClick()
        ui.onNodeWithContentDescription("Night mode").assertIsOn()
        ui.onNodeWithText("Русский").performClick()
        ui.onNodeWithText("Готово").performClick()
        ui.onNodeWithText("Карточки").assertExists()
    }

    @Test fun reviewShowsDistinctIntervalsAndRevealsNavigationAfterSession() {
        ui.waitUntil(30_000) {
            ui.onAllNodesWithText("Начать повторение").fetchSemanticsNodes().isNotEmpty()
        }
        ui.onNodeWithText("Начать повторение").performClick()
        ui.onNodeWithText("Карточки").assertDoesNotExist()
        ui.onNodeWithText("Снова").assertDoesNotExist()
        ui.onNodeWithText("Показать ответ").assertDoesNotExist()
        ui.onNodeWithText("сократить выбросы").assertDoesNotExist()
        ui.onNodeWithText("curb emissions").performClick()
        ui.onNodeWithText("сократить выбросы").assertIsDisplayed()
        listOf("10 мин","12 ч","1 дн","4 дн").forEach {
            ui.onNodeWithText(it).performScrollTo().assertIsDisplayed()
        }
        ui.onNodeWithText("Легко").performClick()
        ui.waitUntil(30_000) {
            ui.onAllNodesWithText("Карточка 2 из 12").fetchSemanticsNodes().isNotEmpty()
        }
        ui.onNodeWithText("bridge a gap").assertIsDisplayed()
        ui.onNodeWithText("сократить выбросы").assertDoesNotExist()
        ui.onNodeWithText("Снова").assertDoesNotExist()
        ui.onNodeWithText("Завершить занятие").performScrollTo().performClick()
        ui.onNodeWithText("Повторено: 1").assertExists()
        ui.onNodeWithText("На сегодня").performClick()
        ui.onNodeWithText("По колодам").assertExists()
        ui.onNodeWithText("Ближайший повтор").performScrollTo().assertIsDisplayed()
        ui.onNodeWithText("Прогресс").performClick()
        ui.onNodeWithText("Повторений").assertIsDisplayed()
        ui.onNodeWithText("Точность мини-тестов").assertIsDisplayed()
        ui.onNodeWithText("—").assertIsDisplayed()
        ui.onNodeWithText("Показать результаты по дням").performScrollTo().performClick()
        ui.onNodeWithText("Скрыть результаты по дням").assertExists()
        ui.onNodeWithText("Активных дней: 1 из 7").performScrollTo().assertIsDisplayed()
        ui.onNodeWithText("Сегодня,",substring=true).assertExists()
        ui.onNodeWithText("Скрыть результаты по дням").performScrollTo().performClick()
        ui.onNodeWithText("Активных дней: 1 из 7").assertDoesNotExist()
        ui.onNodeWithText("Карточки").performClick()
        ui.onNodeWithText("Удалить").assertDoesNotExist()
        ui.onNodeWithText("Добавить").performClick()
        ui.onNodeWithText("Одну карточку").assertIsDisplayed()
        ui.onNodeWithText("Вставить список").assertIsDisplayed()
    }
}
