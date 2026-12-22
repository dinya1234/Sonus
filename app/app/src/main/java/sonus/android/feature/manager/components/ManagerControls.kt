package sonus.android.feature.manager.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

@Composable
fun ChoiceRow(
    label: String,
    options: List<Pair<String, String>>,
    selectedValue: String?,
    onSelect: (String) -> Unit,
) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
            modifier = Modifier
                .padding(top = 4.dp)
                .horizontalScroll(rememberScrollState()),
        ) {
            options.forEach { (value, text) ->
                val isSelected = value == selectedValue
                val modifier = Modifier
                    .heightIn(min = 48.dp)
                    .padding(end = 8.dp)
                    .semantics {
                        role = Role.RadioButton
                        selected = isSelected
                    }
                if (isSelected) {
                    Button(onClick = { onSelect(value) }, modifier = modifier) {
                        Text(text)
                    }
                } else {
                    OutlinedButton(onClick = { onSelect(value) }, modifier = modifier) {
                        Text(text)
                    }
                }
            }
        }
    }
}
