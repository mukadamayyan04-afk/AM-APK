package ai.openraphael

import ai.openraphael.ai.MemoryCategory
import ai.openraphael.ai.OperatorStore
import ai.openraphael.ai.PersistentMemoryStore
import ai.openraphael.security.ProviderKeyStore
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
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

    @Test
    fun appLaunchesAndSecondaryScreensAreReachable() {
        compose.onNodeWithText("OPENRAPHAEL  ·  SYSTEM ONLINE").assertIsDisplayed()
        compose.onNodeWithText("Explore").performClick()
        compose.mainClock.advanceTimeBy(500)
        compose.onNodeWithText("RAPHAEL SYSTEMS").assertIsDisplayed()
        compose.onNodeWithText("Settings").performScrollTo().performClick()
        compose.mainClock.advanceTimeBy(500)
        compose.onNodeWithText("SETTINGS").assertIsDisplayed()
        compose.onNodeWithText("Custom Prompt Center").performClick()
        compose.mainClock.advanceTimeBy(500)
        compose.onNodeWithText("CUSTOM PROMPT CENTER").assertIsDisplayed()
    }

    @Test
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

    @Test
    fun encryptedMemoryAndProviderCredentialsSurviveStoreRecreation() {
        val memory = PersistentMemoryStore(context)
        memory.clear()
        memory.save(MemoryCategory.PROJECT, "QA project", "Persisted on-device test entry.")
        assertEquals("Persisted on-device test entry.", PersistentMemoryStore(context).all().single().content)
        PersistentMemoryStore(context).clear()
        assertTrue(PersistentMemoryStore(context).all().isEmpty())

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
        ProviderKeyStore(context).remove("gemini")
        assertNull(ProviderKeyStore(context).get("gemini"))
    }
}
