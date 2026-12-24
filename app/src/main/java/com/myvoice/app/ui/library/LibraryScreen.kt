package com.myvoice.app.ui.library

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.myvoice.app.R
import com.myvoice.app.domain.ItemKind
import com.myvoice.app.ui.components.ItemCard
import com.myvoice.app.ui.components.label

@Composable
fun LibraryScreen(viewModel: LibraryViewModel, onOpenDump: (Long) -> Unit) {
    val filter by viewModel.filter.collectAsStateWithLifecycle()
    val found by viewModel.items.collectAsStateWithLifecycle()
    // The field keeps its own text so that typing never waits for the search.
    var query by rememberSaveable { mutableStateOf(filter.query) }

    Column(Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = query,
            onValueChange = {
                query = it
                viewModel.setQuery(it)
            },
            placeholder = { Text(stringResource(R.string.library_search)) },
            leadingIcon = { Icon(painterResource(R.drawable.ic_search), contentDescription = null) },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
        )
        Row(
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            (listOf(null) + ItemKind.entries).forEach { kind ->
                FilterChip(
                    selected = filter.kind == kind,
                    onClick = { viewModel.setKind(kind) },
                    label = { Text(stringResource(kind?.label ?: R.string.kind_all)) },
                )
            }
        }
        val items = found
        when {
            items == null -> Unit
            items.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                val message = if (filter.query.isBlank()) R.string.library_empty else R.string.library_no_results
                Text(stringResource(message))
            }
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(items, key = { it.id }) { item ->
                    ItemCard(
                        item = item,
                        onDoneChange = { viewModel.setDone(item.id, it) },
                        onClick = { onOpenDump(item.dumpId) },
                        modifier = Modifier.animateItem(),
                    )
                }
            }
        }
    }
}
