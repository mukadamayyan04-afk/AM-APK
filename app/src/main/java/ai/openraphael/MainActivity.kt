package ai.openraphael

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private lateinit var configRepository: ConfigRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configRepository = ConfigRepository(applicationContext)
        ai.openraphael.ai.ReminderScheduler.scheduleEnabled(applicationContext)
        lifecycleScope.launch {
            RaphaelLogger.info("Application", "OpenRaphael startup")
        }
        setContent {
            RaphaelTheme {
                RaphaelApp(configRepository = configRepository)
            }
        }
    }
}
