package app.aaps.ui.compose.overview.chips

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import app.aaps.core.interfaces.overview.IsfStep

@Preview(showBackground = true)
@Composable
internal fun TrioSensitivityChipAbovePreview() {
    MaterialTheme {
        TrioSensitivityChip(
            state = SensitivityUiState(asText = "112%", isfFrom = "5.5", isfTo = "6.8", isfStep = IsfStep.UP, ratio = 1.12, isEnabled = true, hasData = true),
            onClick = {}
        )
    }
}

@Preview(showBackground = true)
@Composable
internal fun TrioSensitivityChipBelowDisabledPreview() {
    MaterialTheme {
        TrioSensitivityChip(
            state = SensitivityUiState(asText = "88%", ratio = 0.88, isEnabled = false, hasData = true),
            onClick = {}
        )
    }
}

@Preview(showBackground = true)
@Composable
internal fun TrioSensitivityChipIsfDownPreview() {
    MaterialTheme {
        TrioSensitivityChip(
            state = SensitivityUiState(isfFrom = "6.0", isfTo = "4.2", isfStep = IsfStep.DOWN, ratio = 1.15, isEnabled = true, hasData = true),
            onClick = {}
        )
    }
}
