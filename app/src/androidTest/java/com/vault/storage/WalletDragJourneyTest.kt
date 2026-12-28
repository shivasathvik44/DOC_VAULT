package com.vault.storage

import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import android.view.ViewConfiguration
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.*
import com.vault.MainActivity
import com.vault.VaultApplication
import com.vault.feature.adddocument.ImportOptions
import java.util.UUID
import kotlinx.coroutines.*
import org.junit.*
import org.junit.Assert.*

/** Native input/real clock: no Compose idle synchronization while holding a drag pointer. */
class WalletDragJourneyTest {
    @Test
    fun walletDragPersistsOnceAndEarlierLaterControlsRemainAvailable() = runBlocking {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val device = UiDevice.getInstance(instrumentation)
        val app = instrumentation.targetContext.applicationContext as VaultApplication
        ActivityScenario.launch(MainActivity::class.java).use {
            val repo = app.repository.await()
            val prefix = "REORDER_${UUID.randomUUID()}"
            repeat(2) { index ->
                val prepared =
                    repo.prepareImport(
                        listOf(
                            SyntheticPdf(filename = "$prefix-$index.pdf", marker = "$prefix-$index")
                        ),
                        ImportOptions("$prefix-$index", pin = true),
                    ) { _, _, _ ->
                    }
                repo.commitImport(prepared)
            }
            val edit = device.wait(Until.findObject(By.text("Edit order")), 10000)
            assertNotNull(edit)
            edit!!.click()
            val before = repo.state.value.pinned().map { it.id }
            val first = repo.state.value.document(before.first())!!
            val handle =
                device.wait(Until.findObject(By.desc("Drag to reorder ${first.title}")), 5000)
            assertNotNull("Reorder handle must be independently accessible", handle)
            val bounds = handle!!.visibleBounds
            val x = bounds.centerX().toFloat()
            val y = bounds.centerY().toFloat()
            val down = SystemClock.uptimeMillis()
            fun inject(action: Int, position: Float) {
                val event =
                    MotionEvent.obtain(down, SystemClock.uptimeMillis(), action, x, position, 0)
                        .apply { source = InputDevice.SOURCE_TOUCHSCREEN }
                try {
                    assertTrue(instrumentation.uiAutomation.injectInputEvent(event, true))
                } finally {
                    event.recycle()
                }
            }
            inject(MotionEvent.ACTION_DOWN, y)
            try {
                delay(ViewConfiguration.getLongPressTimeout().toLong() + 250)
                assertTrue(
                    "Long press must activate the drag handle",
                    device.wait(Until.hasObject(By.text("Reordering")), 3000),
                )
                repeat(25) { step ->
                    inject(MotionEvent.ACTION_MOVE, y + 350f * (step + 1) / 25)
                    delay(16)
                }
            } finally {
                inject(MotionEvent.ACTION_UP, y + 350f)
            }
            withTimeout(10000) {
                while (repo.state.value.pinned().map { it.id } == before) delay(40)
            }
            val after = repo.state.value.pinned().map { it.id }
            assertEquals(before.toSet(), after.toSet())
            val moved = repo.state.value.document(after[1])!!
            var earlier = device.findObject(By.desc("Move ${moved.title} earlier"))
            if (earlier == null || earlier.visibleBounds.height() < 40) {
                device.swipe(540, 1450, 540, 900, 40)
                earlier =
                    device.wait(Until.findObject(By.desc("Move ${moved.title} earlier")), 3000)
            }
            assertNotNull(earlier)
            earlier!!.click()
            withTimeout(10000) {
                while (repo.state.value.pinned().first().id != moved.id) delay(40)
            }
        }
    }
}
