package com.vault.storage

import android.os.Bundle
import android.os.Parcel
import androidx.activity.compose.setContent
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.lifecycle.*
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.vault.MainActivity
import com.vault.core.navigation.*
import com.vault.data.mock.InMemoryVaultRepository
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SensitiveStateTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Before
    fun demo() {
        compose.activityRule.scenario.onActivity { activity ->
            val model =
                ViewModelProvider(
                    activity,
                    object : ViewModelProvider.Factory {
                        @Suppress("UNCHECKED_CAST")
                        override fun <T : ViewModel> create(modelClass: Class<T>): T =
                            VaultViewModel(InMemoryVaultRepository()) as T
                    },
                )["sensitive-state-fixture", VaultViewModel::class.java]
            activity.setContent { VaultApp(model) }
        }
    }

    private fun assertNotSaved(marker: String) {
        var serialized = byteArrayOf()
        compose.activityRule.scenario.onActivity { activity ->
            val state = Bundle()
            InstrumentationRegistry.getInstrumentation()
                .callActivityOnSaveInstanceState(activity, state)
            val parcel = Parcel.obtain()
            try {
                parcel.writeBundle(state)
                serialized = parcel.marshall()
            } finally {
                parcel.recycle()
            }
        }
        for (encoding in listOf(Charsets.UTF_8, Charsets.UTF_16LE)) {
            val needle = marker.toByteArray(encoding)
            assertFalse(
                "Sensitive synthetic text must not be saved in instance-state parcels",
                serialized.containsSequence(needle),
            )
        }
    }

    @Test
    fun searchTextIsNotWrittenToSavedState() {
        val marker = "SYNTHETIC_SEARCH_PRIVATE_A935B"
        compose
            .onNodeWithContentDescription("Search all documents and collections")
            .performTextInput(marker)
        assertNotSaved(marker)
    }

    @Test
    fun editableCollectionNameIsNotWrittenToSavedState() {
        val marker = "SYNTHETIC_NAME_PRIVATE_E913C"
        compose.onNodeWithContentDescription("Add document or collection").performClick()
        compose.onNodeWithText("Create collection").performClick()
        compose.onNodeWithText("Collection name").performTextInput(marker)
        assertNotSaved(marker)
    }
}
