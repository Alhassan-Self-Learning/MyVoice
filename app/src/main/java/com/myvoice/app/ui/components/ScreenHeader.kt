package com.myvoice.app.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

@Composable
fun ScreenHeader(title: String, onBack: () -> Unit) {
    Column(Modifier.padding(start = 8.dp, end = 8.dp, top = 4.dp)) {
        BackButton(onBack)
        Text(
            text = title,
            style = MaterialTheme.typography.displaySmall,
            modifier = Modifier
                .padding(horizontal = 16.dp)
                .semantics { heading() },
        )
    }
}
