package io.github.waadarsh.expressivecharts.sample

import io.github.waadarsh.expressivecharts.LocalChartAnimations
import androidx.compose.ui.Alignment
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.material3.Switch
import androidx.compose.foundation.layout.Row
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

class MainActivity : ComponentActivity() {
    @OptIn(ExperimentalMaterial3ExpressiveApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // `adb shell am start ... --es chart bar` shows a single chart, handy for screenshots.
        val only = intent.getStringExtra("chart")
        // `--es theme light|dark` overrides the system setting.
        val theme = intent.getStringExtra("theme")
        val motion = intent.getStringExtra("motion")
        setContent {
            val dark = theme?.let { it == "dark" } ?: isSystemInDarkTheme()
            val context = LocalContext.current
            val scheme = when {
                Build.VERSION.SDK_INT >= 31 -> if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
                dark -> darkColorScheme()
                else -> lightColorScheme()
            }
            // `--es motion off` starts with animations off.
            var animate by rememberSaveable { mutableStateOf(motion != "off") }
            MaterialExpressiveTheme(colorScheme = scheme) {
                CompositionLocalProvider(LocalChartAnimations provides animate) { Gallery(only, animate) { animate = it } }
            }
        }
    }
}

@Composable
private fun Gallery(only: String?, animate: Boolean, onAnimate: (Boolean) -> Unit) {
    Scaffold { insets ->
        val shown = demos.filter { only == null || it.id == only }
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp, insets.calculateTopPadding() + 8.dp, 16.dp, insets.calculateBottomPadding() + 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (only == null) {
                item(key = "motion") {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Animations", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                        Switch(animate, onAnimate)
                    }
                }
            }
            items(shown, key = { it.id }) { demo ->
                Card(
                    Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.extraLarge,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                ) {
                    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(demo.title, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
                        demo.content()
                    }
                }
            }
        }
    }
}
