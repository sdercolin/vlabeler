package com.sdercolin.vlabeler.ui.dialog

import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Text
import androidx.compose.material.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sdercolin.vlabeler.io.NewSamples
import com.sdercolin.vlabeler.ui.common.ConfirmButton
import com.sdercolin.vlabeler.ui.common.MediumDialogContainer
import com.sdercolin.vlabeler.ui.string.Strings
import com.sdercolin.vlabeler.ui.string.string

enum class NewSamplesAction {
    Add,
    Ignore,
    IgnoreInSession,
}

@Composable
fun NewSamplesDialog(
    newSamples: List<NewSamples>,
    finish: (NewSamplesAction) -> Unit,
) {
    MediumDialogContainer {
        Column(modifier = Modifier.fillMaxSize().padding(vertical = 20.dp, horizontal = 45.dp)) {
            Spacer(modifier = Modifier.height(20.dp))
            Text(
                text = string(Strings.NewSamplesDialogTitle),
                style = MaterialTheme.typography.h5,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(25.dp))
            Row(modifier = Modifier.fillMaxWidth().weight(1f)) {
                val scrollState = rememberScrollState()
                Column(modifier = Modifier.weight(1f).verticalScroll(scrollState)) {
                    newSamples.forEach { Group(it) }
                }
                VerticalScrollbar(
                    adapter = rememberScrollbarAdapter(scrollState),
                    modifier = Modifier.width(15.dp),
                )
            }
            Spacer(modifier = Modifier.height(25.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = { finish(NewSamplesAction.IgnoreInSession) }) {
                    Text(text = string(Strings.NewSamplesDialogIgnoreInSession))
                }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = { finish(NewSamplesAction.Ignore) }) {
                    Text(text = string(Strings.NewSamplesDialogIgnore))
                }
                Spacer(Modifier.width(25.dp))
                ConfirmButton(
                    onClick = { finish(NewSamplesAction.Add) },
                    text = string(Strings.NewSamplesDialogCreateDefaultEntries),
                )
            }
        }
    }
}

@Composable
private fun Group(newSamples: NewSamples) {
    Spacer(modifier = Modifier.height(15.dp))
    Text(
        text = string(
            Strings.NewSamplesDialogGroupTitle,
            newSamples.moduleName.ifEmpty { newSamples.directory.name },
            newSamples.sampleFiles.size,
        ),
        style = MaterialTheme.typography.subtitle1,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
    Spacer(modifier = Modifier.height(5.dp))
    newSamples.sampleFiles.forEach {
        Text(
            modifier = Modifier.padding(vertical = 2.dp),
            text = it.name,
            style = MaterialTheme.typography.body2,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
