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
import androidx.compose.material.Checkbox
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Text
import androidx.compose.material.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sdercolin.vlabeler.io.ProjectStructureReload
import com.sdercolin.vlabeler.ui.common.ConfirmButton
import com.sdercolin.vlabeler.ui.common.MediumDialogContainer
import com.sdercolin.vlabeler.ui.string.Strings
import com.sdercolin.vlabeler.ui.string.string
import com.sdercolin.vlabeler.ui.theme.getCheckboxColors

/**
 * @param finish Called with the names of the missing modules to remove, or null if cancelled.
 */
@Composable
fun ReloadProjectStructureDialog(
    reload: ProjectStructureReload,
    finish: (removedModuleNames: Set<String>?) -> Unit,
) {
    var removedModuleNames by remember { mutableStateOf(setOf<String>()) }
    MediumDialogContainer {
        Column(modifier = Modifier.fillMaxSize().padding(vertical = 20.dp, horizontal = 45.dp)) {
            Spacer(modifier = Modifier.height(20.dp))
            Text(
                text = string(Strings.ReloadProjectStructureDialogTitle),
                style = MaterialTheme.typography.h5,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = string(Strings.ReloadProjectStructureDialogNotice),
                style = MaterialTheme.typography.caption,
            )
            Spacer(modifier = Modifier.height(25.dp))
            Row(modifier = Modifier.fillMaxWidth().weight(1f)) {
                val scrollState = rememberScrollState()
                Column(modifier = Modifier.weight(1f).verticalScroll(scrollState)) {
                    if (!reload.hasChanges) {
                        Text(
                            text = string(Strings.ReloadProjectStructureDialogNoChanges),
                            style = MaterialTheme.typography.body1,
                        )
                    }
                    Section(
                        title = string(Strings.ReloadProjectStructureDialogAdded, reload.addedModuleNames.size),
                        names = reload.addedModuleNames,
                    )
                    Section(
                        title = string(
                            Strings.ReloadProjectStructureDialogPathChanged,
                            reload.pathChangedModuleNames.size,
                        ),
                        names = reload.pathChangedModuleNames,
                    )
                    if (reload.missingModuleNames.isNotEmpty()) {
                        SectionTitle(
                            string(Strings.ReloadProjectStructureDialogMissing, reload.missingModuleNames.size),
                        )
                        Text(
                            text = string(Strings.ReloadProjectStructureDialogMissingNotice),
                            style = MaterialTheme.typography.caption,
                        )
                        reload.missingModuleNames.forEach { name ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(
                                    checked = name in removedModuleNames,
                                    onCheckedChange = { checked ->
                                        removedModuleNames =
                                            if (checked) removedModuleNames + name else removedModuleNames - name
                                    },
                                    colors = getCheckboxColors(),
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                ModuleName(name)
                            }
                        }
                    }
                }
                VerticalScrollbar(
                    adapter = rememberScrollbarAdapter(scrollState),
                    modifier = Modifier.width(15.dp),
                )
            }
            Spacer(modifier = Modifier.height(25.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                if (reload.hasChanges) {
                    TextButton(onClick = { finish(null) }) {
                        Text(text = string(Strings.CommonCancel))
                    }
                    Spacer(Modifier.width(25.dp))
                }
                ConfirmButton(onClick = { finish(if (reload.hasChanges) removedModuleNames else null) })
            }
        }
    }
}

@Composable
private fun Section(title: String, names: List<String>) {
    if (names.isEmpty()) return
    SectionTitle(title)
    names.forEach { ModuleName(it, modifier = Modifier.padding(vertical = 4.dp)) }
}

@Composable
private fun SectionTitle(title: String) {
    Spacer(modifier = Modifier.height(15.dp))
    Text(text = title, style = MaterialTheme.typography.subtitle1)
    Spacer(modifier = Modifier.height(5.dp))
}

@Composable
private fun ModuleName(name: String, modifier: Modifier = Modifier) {
    Text(
        modifier = modifier,
        text = name,
        style = MaterialTheme.typography.body2,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}
