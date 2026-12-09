package app.aaps.ui.compose.overview.chips

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import app.aaps.core.interfaces.overview.graph.TbrState

@Preview(showBackground = true)
@Composable
internal fun TrioTbrChipHighPreview() {
    MaterialTheme { TrioTbrChip(state = TbrState.HIGH, onClick = {}, text = "140%", progress = 0.25f) }
}

@Preview(showBackground = true)
@Composable
internal fun TrioTbrChipLowPreview() {
    MaterialTheme { TrioTbrChip(state = TbrState.LOW, onClick = {}, text = "0%", progress = 0.6f) }
}

@Preview(showBackground = true)
@Composable
internal fun TrioTbrChipNonePreview() {
    MaterialTheme { TrioTbrChip(state = TbrState.NONE, onClick = {}) }
}
