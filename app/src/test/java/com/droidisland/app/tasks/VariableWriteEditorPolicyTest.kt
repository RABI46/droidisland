package com.droidisland.app.tasks

import org.junit.Assert.*
import org.junit.Test

class VariableWriteEditorPolicyTest {
    @Test
    fun setVariablePreservesActionTypeAndUpdatesOnlySelectedFields() {
        val action = TaskAction.SetVariable(name = "count", value = "0", scope = VariableScope.LOCAL)
        val fields = checkNotNull(action.variableWriteFields())
        assertEquals(VariableWriteFields(VariableScope.LOCAL, "count", "0"), fields)
        assertEquals(action.copy(scope = VariableScope.GLOBAL), action.withVariableWriteFields(fields.copy(scope = VariableScope.GLOBAL)))
        assertEquals(action.copy(name = "total"), action.withVariableWriteFields(fields.copy(name = "total")))
        assertEquals(action.copy(value = "{previous}"), action.withVariableWriteFields(fields.copy(expression = "{previous}")))
    }

    @Test
    fun addVariablePreservesAmountAndActionType() {
        val action = TaskAction.AddToVariable(name = "count", amount = "1", scope = VariableScope.GLOBAL)
        val fields = checkNotNull(action.variableWriteFields())
        assertEquals(VariableWriteFields(VariableScope.GLOBAL, "count", "1"), fields)
        assertEquals(action.copy(scope = VariableScope.LOCAL), action.withVariableWriteFields(fields.copy(scope = VariableScope.LOCAL)))
        assertEquals(action.copy(name = "total"), action.withVariableWriteFields(fields.copy(name = "total")))
        assertEquals(action.copy(amount = "-2"), action.withVariableWriteFields(fields.copy(expression = "-2")))
    }

    @Test
    fun unrelatedActionsCannotBecomeVariableWrites() {
        assertNull(TaskAction.WaitBlock().variableWriteFields())
    }
}
