package io.github.lemonade1921.centcims.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.lemonade1921.centcims.R

@Composable
fun AboutDialog(onDismiss: () -> Unit) = AlertDialog(
    onDismissRequest = onDismiss,
    modifier = Modifier.popIn(),
    title = { Text(stringResource(R.string.app_name)) },
    text = { Column(Modifier.verticalScroll(rememberScrollState())) { Text(stringResource(R.string.about_text)) } },
    confirmButton = { TextButton(onDismiss) { Text(stringResource(R.string.close)) } },
)
