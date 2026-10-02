package com.trackmate.app.ui.components

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import com.trackmate.app.R
import com.trackmate.app.ui.theme.TmSize
import com.trackmate.app.ui.theme.TrackMateTheme

@Composable
private fun tmFieldColors(): TextFieldColors {
    val colors = TrackMateTheme.colors
    return OutlinedTextFieldDefaults.colors(
        focusedContainerColor = colors.surface,
        unfocusedContainerColor = colors.surface,
        disabledContainerColor = colors.surface2,
        focusedBorderColor = colors.primary,
        unfocusedBorderColor = colors.border,
        errorBorderColor = colors.danger,
        cursorColor = colors.primary,
        focusedTextColor = colors.textPrimary,
        unfocusedTextColor = colors.textPrimary,
        focusedPlaceholderColor = colors.textMuted,
        unfocusedPlaceholderColor = colors.textMuted,
        focusedLeadingIconColor = colors.primary,
        unfocusedLeadingIconColor = colors.textMuted,
        errorSupportingTextColor = colors.danger,
    )
}

/** Search box with a leading magnifier and a clear button once there's text. */
@Composable
fun TmSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        placeholder = { Text(placeholder, style = MaterialTheme.typography.bodyMedium) },
        textStyle = MaterialTheme.typography.bodyMedium,
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(TmSize.iconMd)) },
        trailingIcon = if (value.isNotEmpty()) {
            {
                IconButton(onClick = { onValueChange("") }) {
                    Icon(
                        Icons.Default.Close,
                        contentDescription = stringResource(R.string.cd_clear_search),
                        tint = TrackMateTheme.colors.textMuted,
                    )
                }
            }
        } else {
            null
        },
        singleLine = true,
        shape = MaterialTheme.shapes.medium,
        colors = tmFieldColors(),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
    )
}

/** Single-line text input with optional inline error. */
@Composable
fun TmTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    errorText: String? = null,
    imeAction: ImeAction = ImeAction.Done,
    onImeAction: () -> Unit = {},
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        placeholder = { Text(placeholder, style = MaterialTheme.typography.bodyLarge) },
        textStyle = MaterialTheme.typography.bodyLarge,
        singleLine = true,
        isError = errorText != null,
        supportingText = errorText?.let { { Text(it, style = MaterialTheme.typography.bodySmall) } },
        shape = MaterialTheme.shapes.medium,
        colors = tmFieldColors(),
        keyboardOptions = KeyboardOptions(imeAction = imeAction),
        keyboardActions = KeyboardActions(onAny = { onImeAction() }),
    )
}
