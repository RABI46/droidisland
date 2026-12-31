package com.droidisland.app.island.quicktools

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.droidisland.app.R
import java.text.NumberFormat
import java.util.Locale

@Composable
internal fun QuickCalculatorCard() {
    var split by rememberSaveable { mutableStateOf(false) }
    var amount by rememberSaveable { mutableStateOf("") }
    var percentage by rememberSaveable { mutableStateOf("") }
    var people by rememberSaveable { mutableStateOf("") }
    val language = LocalConfiguration.current.locales[0] ?: Locale.getDefault()
    val number =
        remember(language) {
            NumberFormat.getNumberInstance(language).apply {
                minimumFractionDigits = 2
                maximumFractionDigits = 2
            }
        }
    val discount = if (split) null else discountResult(amount, percentage)
    val shares = if (split) splitResult(amount, people) else null
    val hasInput = amount.isNotBlank() && if (split) people.isNotBlank() else percentage.isNotBlank()
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = !split, onClick = { split = false }, label = { Text(stringResource(R.string.quick_calc_discount)) })
            FilterChip(selected = split, onClick = { split = true }, label = { Text(stringResource(R.string.quick_calc_split)) })
        }
        OutlinedTextField(
            value = amount,
            onValueChange = { if (it.length <= 18) amount = it },
            label = { Text(stringResource(R.string.quick_calc_amount)) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = if (split) people else percentage,
            onValueChange = {
                if (split && it.length <= 4) people = it
                if (!split && it.length <= 9) percentage = it
            },
            label = { Text(stringResource(if (split) R.string.quick_calc_people else R.string.quick_calc_percent)) },
            keyboardOptions = KeyboardOptions(keyboardType = if (split) KeyboardType.Number else KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        when {
            discount != null -> {
                Text(
                    stringResource(R.string.quick_calc_total_after, number.format(discount.total)),
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(stringResource(R.string.quick_calc_saved, number.format(discount.savings)))
            }

            shares != null && shares.higherCount == 0 -> {
                Text(
                    stringResource(R.string.quick_calc_equal_share, number.format(shares.lowerShare)),
                    style = MaterialTheme.typography.titleMedium,
                )
            }

            shares != null -> {
                Text(stringResource(R.string.quick_calc_rounded_group, shares.higherCount, number.format(shares.higherShare)))
                Text(stringResource(R.string.quick_calc_rounded_group, shares.lowerCount, number.format(shares.lowerShare)))
            }

            hasInput -> {
                Text(
                    text = stringResource(R.string.quick_calc_invalid),
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}
