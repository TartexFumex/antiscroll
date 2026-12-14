package app.antiscroll.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.antiscroll.core.ReleaseInfo
import app.antiscroll.core.UpdateState
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h914dp-xxhdpi")
class UpdateBannerTest {
    @get:Rule val rule = createComposeRule()
    private val release = ReleaseInfo("0.1.7", "https://example.com/a.apk", 1)

    private fun show(state: UpdateState, onUpdate: () -> Unit = {}, onDismiss: () -> Unit = {}) = rule.setContent {
        AntiscrollTheme(dark = false) {
            AntiscrollApp(0, {}, banner = { UpdateBanner(state, "0.1.5", onUpdate, onDismiss) }) {}
        }
    }

    @Test fun `no banner when there is no update`() {
        show(UpdateState.None)
        rule.onNodeWithTag("update-banner").assertDoesNotExist()
    }

    @Test fun `available update shows versions and both buttons`() {
        var updates = 0
        var dismissed = 0
        show(UpdateState.Available(release), { updates++ }, { dismissed++ })
        rule.onNodeWithText("Nouvelle version disponible").assertIsDisplayed()
        rule.onNodeWithText("Antiscroll 0.1.7 est sortie. Tu as la version 0.1.5.").assertIsDisplayed()
        rule.onNodeWithText("Mettre à jour").performClick()
        rule.onNodeWithText("Plus tard").performClick()
        assertEquals(1, updates)
        assertEquals(1, dismissed)
    }

    @Test fun `download shows progress`() {
        show(UpdateState.Downloading(release, 0.42f))
        rule.onNodeWithText("Téléchargement… 42 %").assertIsDisplayed()
        rule.onNodeWithTag("update-progress").assertIsDisplayed()
    }

    @Test fun `failure offers a retry`() {
        show(UpdateState.Failed(release, "Le téléchargement a échoué. Vérifie ta connexion."))
        rule.onNodeWithText("Le téléchargement a échoué. Vérifie ta connexion.").assertIsDisplayed()
        rule.onNodeWithText("Réessayer").assertIsDisplayed()
    }
}
