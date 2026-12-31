package com.droidisland.app.tasks

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.droidisland.app.R

/** Common fields for two distinct variable-writing actions. */
internal data class VariableWriteFields(
    val scope: VariableScope,
    val name: String,
    val expression: String,
)

internal fun TaskAction.variableWriteFields(): VariableWriteFields? =
    when (this) {
        is TaskAction.SetVariable -> VariableWriteFields(scope, name, value)
        is TaskAction.AddToVariable -> VariableWriteFields(scope, name, amount)
        else -> null
    }

internal fun TaskAction.withVariableWriteFields(fields: VariableWriteFields): TaskAction =
    when (this) {
        is TaskAction.SetVariable -> copy(scope = fields.scope, name = fields.name, value = fields.expression)
        is TaskAction.AddToVariable -> copy(scope = fields.scope, name = fields.name, amount = fields.expression)
        else -> error("Not a variable-write action")
    }

@Composable
internal fun VariableWriteEditor(
    action: TaskAction,
    onChange: (TaskAction) -> Unit,
) {
    val fields = action.variableWriteFields() ?: return
    val expressionLabel =
        if (action is TaskAction.SetVariable) R.string.task_initial_value else R.string.task_add_amount
    fun update(next: VariableWriteFields) = onChange(action.withVariableWriteFields(next))

    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ScopeSelectorRow(
            selectedScope = fields.scope,
            onSelectScope = { update(fields.copy(scope = it)) },
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = fields.name,
                onValueChange = { update(fields.copy(name = it)) },
                label = { Text(stringResource(R.string.task_variable_name), fontSize = 11.sp) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = fields.expression,
                onValueChange = { update(fields.copy(expression = it)) },
                label = { Text(stringResource(expressionLabel), fontSize = 11.sp) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun ScopeSelectorRow(
    selectedScope: VariableScope,
    onSelectScope: (VariableScope) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FilterChip(
            selected = selectedScope == VariableScope.LOCAL,
            onClick = { onSelectScope(VariableScope.LOCAL) },
            label = { Text(stringResource(R.string.task_scope_local), fontSize = 12.sp) },
            modifier = Modifier.weight(1f),
        )
        FilterChip(
            selected = selectedScope == VariableScope.GLOBAL,
            onClick = { onSelectScope(VariableScope.GLOBAL) },
            label = { Text(stringResource(R.string.task_scope_global), fontSize = 12.sp) },
            modifier = Modifier.weight(1f),
        )
    }
}
