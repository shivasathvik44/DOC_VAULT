package com.vault.storage

import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.FrameMetrics
import android.view.Window
import androidx.activity.compose.setContent
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.vault.MainActivity
import com.vault.core.navigation.VaultApp
import com.vault.core.navigation.VaultViewModel
import com.vault.data.mock.InMemoryVaultRepository
import java.util.Collections
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class Phase31UxPerformanceTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun measureTabSwitchingCardMotionSearchAndQuickActionsFrameMetrics() {
        val repo = InMemoryVaultRepository()
        val totalDurationsMs = Collections.synchronizedList(mutableListOf<Double>())
        val measureDrawMs = Collections.synchronizedList(mutableListOf<Double>())
        val listener =
            Window.OnFrameMetricsAvailableListener { _, metrics, _ ->
                val total = metrics.getMetric(FrameMetrics.TOTAL_DURATION) / 1_000_000.0
                val md =
                    (metrics.getMetric(FrameMetrics.LAYOUT_MEASURE_DURATION) +
                        metrics.getMetric(FrameMetrics.DRAW_DURATION)) / 1_000_000.0
                if (total > 0.0) {
                    totalDurationsMs.add(total)
                    measureDrawMs.add(md)
                }
            }
        val handler = Handler(Looper.getMainLooper())
        compose.activityRule.scenario.onActivity { activity ->
            val model =
                ViewModelProvider(
                    activity,
                    object : ViewModelProvider.Factory {
                        @Suppress("UNCHECKED_CAST")
                        override fun <T : ViewModel> create(modelClass: Class<T>): T =
                            VaultViewModel(repo) as T
                    },
                )["ux-perf", VaultViewModel::class.java]
            activity.window.addOnFrameMetricsAvailableListener(listener, handler)
            activity.setContent { VaultApp(model) }
        }
        compose.waitForIdle()

        fun <T> measureAction(name: String, block: () -> T): T {
            totalDurationsMs.clear()
            measureDrawMs.clear()
            val start = System.nanoTime()
            val result = block()
            val elapsedMs = (System.nanoTime() - start) / 1_000_000.0
            val frames = totalDurationsMs.toList().sorted()
            val mdFrames = measureDrawMs.toList().sorted()
            val p50 = if (frames.isNotEmpty()) frames[frames.size / 2] else 0.0
            val p95 = if (frames.isNotEmpty()) frames[(frames.size * 95 / 100).coerceAtMost(frames.lastIndex)] else 0.0
            val max = frames.lastOrNull() ?: 0.0
            val mdMax = mdFrames.lastOrNull() ?: 0.0
            val jank = frames.count { it > 16.67 }
            Log.i(
                "VaultUxBenchmark",
                "journey=$name,wall_ms=%.1f,frames=%d,jank=%d,p50_ms=%.2f,p95_ms=%.2f,max_ms=%.2f,cpu_md_max_ms=%.2f"
                    .format(elapsedMs, frames.size, jank, p50, p95, max, mdMax),
            )
            return result
        }

        try {
            measureAction("wallet_to_library") {
                compose.onNodeWithTag("nav-library").performClick()
                compose.onNodeWithText("Collections").assertExists()
            }
            measureAction("library_to_settings") {
                compose.onNodeWithTag("nav-settings").performClick()
                compose.onNodeWithText("Appearance").assertExists()
            }
            measureAction("settings_to_wallet") {
                compose.onNodeWithTag("nav-wallet").performClick()
                compose.onNodeWithText("Your wallet").assertExists()
            }
            measureAction("rapid_tab_switches_9x") {
                repeat(3) {
                    compose.onNodeWithTag("nav-library").performClick()
                    compose.onNodeWithTag("nav-settings").performClick()
                    compose.onNodeWithTag("nav-wallet").performClick()
                }
                compose.waitForIdle()
            }
            measureAction("card_expand_and_collapse") {
                compose.onNodeWithTag("wallet-card-aadhaar").performClick()
                compose.onNodeWithText("Collapse").assertExists()
                compose.onNodeWithText("Collapse").performClick()
                compose.waitForIdle()
            }
            measureAction("quick_action_open_dismiss") {
                compose.onNodeWithTag("nav-add-button").performClick()
                compose.onNodeWithText("Import PDF").assertExists()
                compose.onNodeWithTag("nav-add-button").performClick()
                compose.waitForIdle()
            }
            measureAction("search_filter") {
                compose
                    .onNodeWithContentDescription("Search all documents and collections")
                    .performTextInput("Semester")
                compose.onNodeWithText("Search results").assertExists()
                compose.onNodeWithContentDescription("Clear search").performClick()
                compose.waitForIdle()
            }
            assertTrue(compose.onAllNodesWithTag("nav-active-indicator").fetchSemanticsNodes().size == 1)
        } finally {
            compose.activityRule.scenario.onActivity { activity ->
                activity.window.removeOnFrameMetricsAvailableListener(listener)
            }
        }
    }
}
