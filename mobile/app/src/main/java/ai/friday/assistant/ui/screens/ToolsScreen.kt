package ai.friday.assistant.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ai.friday.assistant.ui.components.rememberCapabilitySnapshot
import ai.friday.assistant.ui.theme.FridayColors
import ai.friday.assistant.ui.theme.FridayType

@Composable
fun ToolsScreen() {
    val snapshot by rememberCapabilitySnapshot()
    val entries = snapshot?.toList().orEmpty().sortedBy { it.first }
    val declared = entries.filter { it.second }
    val notDeclared = entries.filter { !it.second }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(FridayColors.SurfaceBase)
            .padding(16.dp)
    ) {
        Text("CAPABILITY INVENTORY", style = FridayType.Label)
        Text(
            "This is the packaged capability declaration only. It does not prove a service is ready, a permission is granted, or an operation has succeeded.",
            style = FridayType.Technical.copy(color = FridayColors.TextSecondary),
            modifier = Modifier.padding(top = 8.dp, bottom = 12.dp)
        )

        if (snapshot == null) {
            Text(
                "Capability manifest unavailable. No capability status can be asserted.",
                style = FridayType.Technical,
                modifier = Modifier.padding(vertical = 12.dp)
            )
        } else if (entries.isEmpty()) {
            Text(
                "No capability declarations are available in this build.",
                style = FridayType.Technical,
                modifier = Modifier.padding(vertical = 12.dp)
            )
        } else {
            LazyColumn {
                item { SectionHeader("DECLARED IN PACKAGE") }
                if (declared.isEmpty()) {
                    item { EmptySection("No declared capabilities.") }
                } else {
                    items(declared) { (name, _) -> CapabilityDeclarationRow(name, "DECLARED") }
                }

                item { SectionHeader("NOT DECLARED") }
                if (notDeclared.isEmpty()) {
                    item { EmptySection("All listed capabilities are declared.") }
                } else {
                    items(notDeclared) { (name, _) -> CapabilityDeclarationRow(name, "NOT DECLARED") }
                }
            }
        }
    }
}

@Composable
private fun CapabilityDeclarationRow(name: String, state: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 9.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(name, style = FridayType.Body)
        Text(
            state,
            style = FridayType.Technical.copy(color = FridayColors.TextSecondary)
        )
    }
}

@Composable
private fun EmptySection(message: String) {
    Text(
        message,
        style = FridayType.Technical,
        modifier = Modifier.padding(vertical = 8.dp)
    )
}

@Composable
private fun SectionHeader(text: String) {
    Text(
        text = text,
        style = FridayType.Label.copy(color = FridayColors.TextSecondary),
        modifier = Modifier.padding(top = 24.dp, bottom = 8.dp)
    )
}
