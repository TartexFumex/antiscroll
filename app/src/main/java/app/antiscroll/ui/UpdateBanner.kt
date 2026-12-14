package app.antiscroll.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.antiscroll.core.UpdateState

/** Bannière « Nouvelle version disponible », affichée en haut de l'appli seulement quand il y en a une. */
@Composable
fun UpdateBanner(state: UpdateState, installedVersion: String, onUpdate: () -> Unit, onDismiss: () -> Unit) {
    if (state is UpdateState.None) return
    val p = LocalPalette.current
    AsCard(color = p.accentSoft, modifier = Modifier.testTag("update-banner")) {
        Text("Nouvelle version disponible", color = p.ink, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        when (state) {
            is UpdateState.Available -> {
                SmallText("Antiscroll ${state.release.version} est sortie. Tu as la version $installedVersion.")
                Actions("Mettre à jour", onUpdate, onDismiss)
            }
            is UpdateState.Downloading -> {
                SmallText("Téléchargement… ${(state.progress * 100).toInt()} %")
                ProgressBar(state.progress, Modifier.padding(top = 4.dp).testTag("update-progress"))
            }
            is UpdateState.NeedsPermission -> {
                SmallText("Android doit autoriser Antiscroll à installer sa mise à jour : active « Autoriser cette source », puis reviens ici.")
                Actions("Continuer l'installation", onUpdate, onDismiss)
            }
            is UpdateState.Installing -> {
                SmallText("Confirme l'installation d'Antiscroll ${state.release.version} dans la fenêtre d'Android.")
                Actions("Relancer l'installation", onUpdate, onDismiss)
            }
            is UpdateState.Failed -> {
                SmallText(state.message)
                Actions("Réessayer", onUpdate, onDismiss)
            }
            UpdateState.None -> Unit
        }
    }
}

@Composable
private fun Actions(primary: String, onPrimary: () -> Unit, onDismiss: () -> Unit) {
    val p = LocalPalette.current
    Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(
            onClick = onPrimary, shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = p.accent, contentColor = Color.White),
        ) { Text(primary, fontWeight = FontWeight.Bold) }
        TextButton(onClick = onDismiss) { Text("Plus tard", color = p.accent, fontWeight = FontWeight.Bold) }
    }
}
