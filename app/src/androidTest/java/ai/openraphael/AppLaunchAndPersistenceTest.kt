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

    @Test(timeout = 120_000)
    fun appLaunchesAndSecondaryScreensAreReachable() {
        println("QA_NAV: assert home")
        compose.onNodeWithText("OPENRAPHAEL  ·  SYSTEM ONLINE").assertIsDisplayed()
        println("QA_NAV: click Explore")
        compose.onNodeWithText("Explore").performClick()
        println("QA_NAV: advance Explore transition")
        compose.mainClock.advanceTimeBy(1_000)
        println("QA_NAV: assert Explore")
        compose.onNodeWithText("RAPHAEL SYSTEMS").assertIsDisplayed()
        println("QA_NAV: scroll to Settings")
        compose.onNodeWithText("Settings").performScrollTo()
        println("QA_NAV: click Settings")
        compose.onNodeWithText("Settings").performClick()
        println("QA_NAV: advance Settings transition")
        compose.mainClock.advanceTimeBy(1_000)
        println("QA_NAV: assert Settings")
        compose.onNodeWithText("SETTINGS").assertIsDisplayed()
        println("QA_NAV: click Custom Prompt Center")
        compose.onNodeWithText("Custom Prompt Center").performClick()
        println("QA_NAV: advance Custom Prompt transition")
        compose.mainClock.advanceTimeBy(1_000)
        println("QA_NAV: assert Custom Prompt Center")
        compose.onNodeWithText("CUSTOM PROMPT CENTER").assertIsDisplayed()
        println("QA_NAV: completed")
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
        println("QA_TRACE: memory clear begin")
        val memory = PersistentMemoryStore(context)
        memory.clear()
        println("QA_TRACE: memory clear done; save begin")
        memory.save(MemoryCategory.PROJECT, "QA project", "Persisted on-device test entry.")
        assertEquals("Persisted on-device test entry.", PersistentMemoryStore(context).all().single().content)
        println("QA_TRACE: memory save/read done; clear begin")
        PersistentMemoryStore(context).clear()
        assertTrue(PersistentMemoryStore(context).all().isEmpty())

        println("QA_TRACE: memory clear done; operator begin")
        val operator = OperatorStore(context)
        operator.clearAll()
        val project = operator.saveProject("QA operator", "Encrypted task persistence")
        operator.saveTask(project.id, "Verify tasks", "Saved through OperatorStore", null)
        assertEquals("Verify tasks", OperatorStore(context).snapshot().tasks.single().title)
        OperatorStore(context).clearAll()
        println("QA_TRACE: operator done; provider keystore begin")

        val prefs = context.getSharedPreferences("raphael_provider_secrets", 0)
        prefs.edit().remove("gemini").commit()
        val keys = ProviderKeyStore(context)
        println("QA_TRACE: provider key put begin")
        keys.put("gemini", "instrumentation-test-secret")
        println("QA_TRACE: provider key put done; get begin")
        assertEquals("instrumentation-test-secret", ProviderKeyStore(context).get("gemini"))
        println("QA_TRACE: provider key get done; remove begin")
        ProviderKeyStore(context).remove("gemini")
        assertNull(ProviderKeyStore(context).get("gemini"))
        println("QA_TRACE: provider keystore test done")
    }
}
