package ai.openraphael

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
fun QuickStartScreen() {
    val sections = listOf(
        GuideSection(
            "Connect an AI provider",
            "Open Provider Center, choose a supported cloud provider, and add your own API key. Keys are stored locally in the Android Keystore-backed vault.",
            R.drawable.guide_provider,
            "PROVIDER SETUP"
        ),
        GuideSection(
            "Make Raphael yours",
            "Use Custom Prompt Center to save your own instructions. Activate one prompt when you want it applied to new chats; your saved prompts stay on this device.",
            R.drawable.guide_personalize,
            "PERSONALIZATION"
        ),
        GuideSection(
            "Review permissions",
            "Open Permissions Center before using Android actions. Raphael only uses supported capabilities after the required Android permission and your confirmation.",
            R.drawable.guide_privacy,
            "PRIVACY & CONTROL"
        )
    )

    Column(
        Modifier.fillMaxSize()
            .background(Color(0xFF071321))
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("RAPHAEL QUICK START", color = Color(0xFF46DFFF), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        Text("A short guide to getting your assistant ready.", color = Color.White, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
        Text("These steps are optional. You can revisit this guide any time from the navigation menu.", color = Color(0xFFB8C9D8), style = MaterialTheme.typography.bodyMedium)
        sections.forEachIndexed { index, section ->
            Card(
                Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF10243A))
            ) {
                Row(
                    Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Image(
                        painter = painterResource(section.image),
                        contentDescription = section.title + " illustration",
                        modifier = Modifier.size(76.dp)
                    )
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text("0${index + 1} · ${section.eyebrow}", color = Color(0xFF46DFFF), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        Text(section.title, color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(section.description, color = Color(0xFFB8C9D8), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().background(Color(0xFF0D2B3E), RoundedCornerShape(14.dp)).padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Color(0xFF46DFFF))
            Text("You're in control: provider keys, saved prompts and local data remain under your control.", color = Color.White, style = MaterialTheme.typography.bodySmall)
        }
    }
}

private data class GuideSection(
    val title: String,
    val description: String,
    val image: Int,
    val eyebrow: String
)
