package ai.openraphael

import ai.openraphael.ai.MemoryCategory
import ai.openraphael.ai.OperatorStore
import ai.openraphael.ai.PersistentMemoryStore
import ai.openraphael.security.ProviderKeyStore
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Before
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppLaunchAndPersistenceTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext

    @Before
    fun disableContinuousComposeClock() {
        compose.mainClock.autoAdvance = false
    }

    @Test(timeout = 120_000)
    fun appLaunchesAndSecondaryScreensAreReachable() {
        compose.onNodeWithText("HAIRA CORE").assertIsDisplayed()
        compose.onNodeWithText("PERSONAL AI SYSTEM").assertIsDisplayed()
        compose.onNodeWithContentDescription("Open navigation menu").performClick()
        compose.mainClock.advanceTimeBy(1_000)
        compose.onNodeWithText("Settings").assertIsDisplayed()
        compose.onNodeWithText("Settings").performClick()
        compose.mainClock.advanceTimeBy(1_000)
        compose.onNodeWithText("SETTINGS").assertIsDisplayed()
        compose.onAllNodesWithText("Custom Prompt Center").get(1).performClick()
        compose.mainClock.advanceTimeBy(1_000)
        compose.onNodeWithText("CUSTOM PROMPT CENTER").assertIsDisplayed()
    }

    @Test(timeout = 120_000)
    fun customPromptsAndFeatureFlagsPersistAcrossStoreInstances() {
        context.getSharedPreferences("raphael_custom_prompts_v1", 0).edit().clear().commit()
        context.getSharedPreferences("raphael_custom_prompts_v2", 0).edit().clear().commit()
        context.getSharedPreferences("raphael_feature_flags_v1", 0).edit().clear().commit()

        val saved = SavedPrompt("instrumentation-prompt", "QA prompt", "Keep answers concise.")
        context.getSharedPreferences("raphael_custom_prompts_v1", 0).edit()
            .putString("items", """[{"id":"instrumentation-prompt","name":"QA prompt","body":"Keep answers concise."}]""")
            .putString("active_id", saved.id)
            .commit()

        val prompts = CustomPromptStore(context)
        assertEquals(saved, prompts.activePrompt())
        assertNull(context.getSharedPreferences("raphael_custom_prompts_v1", 0).getString("items", null))
        assertFalse(context.getSharedPreferences("raphael_custom_prompts_v2", 0)
            .getString("payload", "").orEmpty().contains(saved.body))

        val reloadedPrompts = CustomPromptStore(context)
        assertEquals(saved, reloadedPrompts.activePrompt())
        reloadedPrompts.activate(null)
        assertNull(CustomPromptStore(context).activePrompt())
        assertEquals(1, CustomPromptStore(context).all().size)

        FeatureConfigStore(context).set("voice", false)
        assertFalse(FeatureConfigStore(context).enabled("voice"))
        FeatureConfigStore(context).set("voice", true)
        assertTrue(FeatureConfigStore(context).enabled("voice"))
    }

    @Test(timeout = 120_000)
    fun encryptedMemoryAndProviderCredentialsSurviveStoreRecreation() {
        val memory = PersistentMemoryStore(context)
        memory.clear()
        memory.save(MemoryCategory.PROJECT, "QA project", "Persisted on-device test entry.")
        assertEquals("Persisted on-device test entry.", PersistentMemoryStore(context).all().single().content)
        PersistentMemoryStore(context).clear()

        val operator = OperatorStore(context)
        operator.clearAll()
        val project = operator.saveProject("QA operator", "Encrypted task persistence")
        operator.saveTask(project.id, "Verify tasks", "Saved through OperatorStore", null)
        assertEquals("Verify tasks", OperatorStore(context).snapshot().tasks.single().title)
        OperatorStore(context).clearAll()

        val prefs = context.getSharedPreferences("raphael_provider_secrets", 0)
        prefs.edit().remove("gemini").commit()
        val keys = ProviderKeyStore(context)
        keys.put("gemini", "instrumentation-test-secret")
        assertEquals("instrumentation-test-secret", ProviderKeyStore(context).get("gemini"))
        keys.remove("gemini")
        assertNull(ProviderKeyStore(context).get("gemini"))
    }
}
