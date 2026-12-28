package nafa.nekolabs.saku.tools

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import nafa.nekolabs.saku.capture.MAX_INPUT
import nafa.nekolabs.saku.capture.copyToClipboard
import nafa.nekolabs.saku.ffi.convertBases
import nafa.nekolabs.saku.ffi.convertUnits
import nafa.nekolabs.saku.ffi.convertValue
import nafa.nekolabs.saku.ffi.textBase64Decode
import nafa.nekolabs.saku.ffi.textBase64Encode
import nafa.nekolabs.saku.ui.Screen

private const val BASES = "Basis angka"
private const val BASE64 = "Base64"

@Composable
fun ConvertScreen(onBack: () -> Unit) {
    val units = remember { convertUnits() }
    val categories = remember { units.map { it.category }.distinct() + BASES + BASE64 }
    var category by rememberSaveable { mutableStateOf(categories.first()) }

    Screen("Konverter", onBack) {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Choices(categories, category) { category = it }
            when (category) {
                BASES -> NumberBases()
                BASE64 -> Base64Text()
                else -> UnitConverter(category, units.filter { it.category == category }.map { it.name })
            }
        }
    }
}

@Composable
private fun UnitConverter(category: String, names: List<String>) {
    var input by rememberSaveable { mutableStateOf("") }
    var from by rememberSaveable(category) { mutableStateOf(names.first()) }
    var to by rememberSaveable(category) { mutableStateOf(names[1]) }
    Input(input, "Nilai") { input = it }
    Text("Dari", style = MaterialTheme.typography.labelMedium)
    Choices(names, from) { from = it }
    Text("Ke", style = MaterialTheme.typography.labelMedium)
    Choices(names, to) { to = it }
    // Indonesian decimals use a comma.
    val value = input.trim().replace(',', '.').toDoubleOrNull()
    if (value != null) {
        runCatching { convertValue(value, from, to) }.getOrNull()?.let { Result("${format(it)} $to") }
    }
}

@Composable
private fun NumberBases() {
    var input by rememberSaveable { mutableStateOf("") }
    var radix by rememberSaveable { mutableStateOf("10") }
    Input(input, "Angka bulat") { input = it }
    Choices(listOf("2", "8", "10", "16"), radix) { radix = it }
    if (input.isNotBlank()) {
        val bases = runCatching { convertBases(input, radix.toUInt()) }.getOrNull()
        if (bases == null) {
            Text("Bukan angka basis $radix", color = MaterialTheme.colorScheme.error)
        } else {
            Result("Biner: ${bases.binary}")
            Result("Oktal: ${bases.octal}")
            Result("Desimal: ${bases.decimal}")
            Result("Heksa: ${bases.hex}")
        }
    }
}

@Composable
private fun Base64Text() {
    var input by rememberSaveable { mutableStateOf("") }
    var decode by rememberSaveable { mutableStateOf("Encode") }
    Input(input, "Teks") { input = it }
    Choices(listOf("Encode", "Decode"), decode) { decode = it }
    if (input.isNotEmpty()) {
        val out = runCatching { if (decode == "Encode") textBase64Encode(input) else textBase64Decode(input) }.getOrNull()
        if (out == null) Text("Base64 tidak valid", color = MaterialTheme.colorScheme.error) else Result(out)
    }
}

@Composable
private fun Input(value: String, label: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value, { onChange(it.take(MAX_INPUT)) },
        Modifier.fillMaxWidth().testTag("convert-input"),
        label = { Text(label) }, maxLines = 4,
    )
}

@Composable
private fun Choices(options: List<String>, selected: String, onSelect: (String) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { FilterChip(it == selected, { onSelect(it) }, label = { Text(it) }) }
    }
}

@Composable
private fun Result(text: String) {
    val context = LocalContext.current
    SelectionContainer { Text(text, style = MaterialTheme.typography.titleMedium) }
    TextButton(onClick = { copyToClipboard(context, text, false) }) { Text("Salin") }
}

/** Up to ten significant digits, without trailing zeros. */
private fun format(value: Double): String =
    java.math.BigDecimal(value).round(java.math.MathContext(10)).stripTrailingZeros().toPlainString()
