package com.example.solver

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import kotlin.math.*

class Place(val from: Int, val to: Int, val value: Double, val first: Boolean, val gap: String, val power: Boolean)

val notNumbers = Regex("d\\^2y/dx\\^2|dy/dx|(sin|cos|tan|f|g)\\^\\(?-1\\)?\\(")

fun numbersIn(text: String): List<Place> {
    val list = mutableListOf<Place>()
    val skip = notNumbers.findAll(text).map { it.range }.toList()
    val named = listOf("f(", "g(", "f^", "g^", "inf").any { it in text }
    var at = 0
    while (at < text.length) {
        val digits = text.drop(at).takeWhile { it in '0'..'9' || it == '.' }
        val before = text.take(at).trimEnd()
        val signed = before.endsWith("+") || before.endsWith("-")
        val rest = if (signed) before.dropLast(1).trimEnd() else before
        val inBars = rest.endsWith("|") && rest.count { it == '|' } % 2 == 1
        val first = rest == "" || rest.last() in "=(*/^∠" || inBars

        val outside = before.count { it == '(' } == before.count { it == ')' }
        val starts = signed && (rest == "" || rest.last() !in "(*/^∠" && !inBars) || before == "" || before.endsWith("=")
        val hidden = digits == "" && !named && outside && starts && (text[at].isLetter() || text[at] == '(')

        val size = if (hidden) 1.0 else digits.toDoubleOrNull()
        if (size != null && (hidden || skip.none { at in it })) {
            val from = if (signed) before.length - 1 else at
            val minus = signed && before.endsWith("-")
            list += Place(from, at + digits.length, if (minus) -size else size, first, if (signed) text.substring(before.length, at) else "", rest.endsWith("^"))
        }
        at += max(digits.length, 1)
    }
    return list
}

fun change(text: String, place: Place, value: Double): String {
    val sign = if (value < 0) "-" else if (place.first) "" else "+"
    val gap = if (place.first) "" else place.gap
    return text.take(place.from) + sign + gap + show(abs(value), 6) + text.drop(place.to)
}

fun limitFor(value: Double): Double {
    var limit = 10.0
    while (limit < abs(value)) limit *= 10
    return limit
}

@Composable
fun Chip(place: Place, chosen: Boolean, onClick: () -> Unit) {
    val sign = if (place.value < 0) "−" else if (place.first) "" else "+"
    val color = if (chosen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondaryContainer
    val shape = Modifier.padding(horizontal = 2.dp).clip(RoundedCornerShape(10.dp)).background(color)
    Box(shape.clickable { onClick() }.defaultMinSize(34.dp, 40.dp).padding(horizontal = 8.dp), Alignment.Center) {
        Text(sign + show(abs(place.value), 6), color = contentColorFor(color))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Numbers(titles: List<String>, texts: List<String>, apart: Boolean = false, onChange: (Int, String) -> Unit) {
    val places = texts.map { numbersIn(it) }
    val all = places.flatMapIndexed { field, list -> list.map { field to it } }
    var picked by rememberSaveable { mutableStateOf(-1) }
    if (all.isEmpty()) return
    val now = if (picked in all.indices) picked else max(all.indexOfFirst { !it.second.power }, 0)
    val (field, place) = all[now]

    val groups = if (apart) texts.indices.map { listOf(it) } else listOf(texts.indices.toList())
    var i = 0
    for (group in groups) FlowRow(Modifier.padding(bottom = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        for (n in group) {
            if (places[n].isEmpty()) continue
            val text = texts[n]
            val title = titles[n].substringBefore(" (")
            var at = 0
            for ((k, one) in places[n].withIndex()) {
                val me = i++
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (k == 0 && texts.size > 1 && title.length < 8) Text("$title: ", Modifier.padding(start = if (n > 0) 16.dp else 0.dp))
                    Text(text.substring(at, one.from).trim())
                    Chip(one, me == now) { picked = me }
                    if (k == places[n].size - 1) Text(text.drop(one.to).trim())
                }
                at = one.to
            }
        }
    }
    Mover(now, place.value, if (place.power) 1.0 else 0.0, place.power && place.value >= 0) {
        onChange(field, change(texts[field], place, it))
    }
}

@Composable
fun Mover(id: Any, value: Double, step: Double, positive: Boolean = false, onValue: (Double) -> Unit) {
    var limit by remember(id) { mutableStateOf(limitFor(value)) }
    val lowest = if (positive) 0.0 else -limit

    fun put(next: Double) {
        limit = max(limit, limitFor(next))
        onValue(next)
    }

    Row(verticalAlignment = Alignment.CenterVertically) {
        FilledTonalButton(onClick = { put(max(ceil(value) - 1, if (positive) 0.0 else -1e9)) }, contentPadding = PaddingValues(0.dp)) { Text("−") }
        Slider(
            value = value.toFloat(),
            onValueChange = {
                val size = if (step > 0) step else limit / 100
                val next = round(it / size) * size
                if (next != value) put(next)
            },
            modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
            valueRange = lowest.toFloat()..limit.toFloat()
        )
        FilledTonalButton(onClick = { put(floor(value) + 1) }, contentPadding = PaddingValues(0.dp)) { Text("+") }
    }
}
