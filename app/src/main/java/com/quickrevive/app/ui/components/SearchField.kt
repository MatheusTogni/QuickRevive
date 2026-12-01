package com.quickrevive.app.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.quickrevive.app.ui.theme.QrColors

@Composable
fun SearchField(value: String, onChange: (String) -> Unit, placeholder: String, modifier: Modifier = Modifier) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        modifier = modifier.fillMaxWidth(),
        singleLine = true,
        placeholder = { Text(placeholder, color = QrColors.TextFaint) },
        leadingIcon = { Icon(Icons.Rounded.Search, null, tint = QrColors.TextDim) },
        trailingIcon = {
            if (value.isNotEmpty()) {
                IconButton(onClick = { onChange("") }) { Icon(Icons.Rounded.Close, "Limpar busca", tint = QrColors.TextDim) }
            }
        },
        shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = QrColors.Accent,
            unfocusedBorderColor = QrColors.Outline,
            focusedContainerColor = QrColors.Surface,
            unfocusedContainerColor = QrColors.Surface,
            cursorColor = QrColors.Accent,
            focusedTextColor = QrColors.Text,
            unfocusedTextColor = QrColors.Text,
        ),
    )
}
