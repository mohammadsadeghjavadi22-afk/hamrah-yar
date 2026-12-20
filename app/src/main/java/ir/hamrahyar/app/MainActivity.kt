package ir.hamrahyar.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

private val pages = listOf("خانه", "اوقات شرعی", "قرآن", "تقویم", "تنظیمات")

@OptIn(ExperimentalMaterial3Api::class)
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                var selected by remember { mutableIntStateOf(0) }
                Scaffold(
                    topBar = { CenterAlignedTopAppBar(title = { Text("همراه‌یار") }) },
                    bottomBar = {
                        NavigationBar {
                            pages.forEachIndexed { index, label ->
                                NavigationBarItem(
                                    selected = selected == index,
                                    onClick = { selected = index },
                                    icon = { Text(listOf("⌂", "◷", "۞", "▦", "⚙")[index]) },
                                    label = { Text(label) }
                                )
                            }
                        }
                    }
                ) { padding ->
                    Column(
                        Modifier.fillMaxSize().padding(padding).padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(pages[selected], style = MaterialTheme.typography.headlineMedium)
                        Spacer(Modifier.height(12.dp))
                        Text(
                            "نسخهٔ بومی اندروید همراه‌یار در حال بازطراحی است.",
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}
