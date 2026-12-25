package com.myvoice.app.ui.library

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.myvoice.app.R
import com.myvoice.app.data.local.ItemEntity
import com.myvoice.app.domain.ItemKind
import com.myvoice.app.ui.components.FilterOption
import com.myvoice.app.ui.components.ItemRow
import com.myvoice.app.ui.components.ScreenHeader
import com.myvoice.app.ui.components.label

@Composable
fun LibraryScreen(viewModel: LibraryViewModel, onBack: () -> Unit, onOpenItem: (ItemEntity) -> Unit) {
    val filter by viewModel.filter.collectAsStateWithLifecycle()
    val found by viewModel.items.collectAsStateWithLifecycle()
    // The field keeps its own text so that typing never waits for the search.
    var query by rememberSaveable { mutableStateOf(filter.query) }

    Column(Modifier.fillMaxSize()) {
        ScreenHeader(stringResource(R.string.nav_library), onBack)
        TextField(
            value = query,
            onValueChange = {
                query = it
                viewModel.setQuery(it)
            },
            placeholder = { Text(stringResource(R.string.library_search)) },
            leadingIcon = { Icon(painterResource(R.drawable.ic_search), contentDescription = null) },
            singleLine = true,
            shape = MaterialTheme.shapes.large,
            colors = TextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
        )
        Row(
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            (listOf(null) + ItemKind.entries).forEach { kind ->
                FilterOption(
                    label = stringResource(kind?.label ?: R.string.kind_all),
                    selected = filter.kind == kind,
                    onClick = { viewModel.setKind(kind) },
                )
            }
        }
        val items = found
        when {
            items == null -> Unit
            items.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                val message = if (filter.query.isBlank()) R.string.library_empty else R.string.library_no_results
                Text(stringResource(message), style = MaterialTheme.typography.bodyLarge)
            }
            else -> LazyColumn(Modifier.fillMaxSize()) {
                itemsIndexed(items, key = { _, item -> item.id }) { index, item ->
                    ItemRow(
                        item = item,
                        onDoneChange = { viewModel.setDone(item.id, it) },
                        startsLine = index == 0,
                        onClick = { onOpenItem(item) },
                        modifier = Modifier.animateItem(),
                    )
                }
            }
        }
    }
}
