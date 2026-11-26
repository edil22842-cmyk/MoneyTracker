package com.moneytracker.app

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Navy = Color(0xFF202D49)
private val Blue = Color(0xFF3478F6)
private val Canvas = Color(0xFFF2F3F7)
private val Green = Color(0xFF159B59)
private val Red = Color(0xFFDF515B)

data class MoneyEntry(
    val id: Long,
    val title: String,
    val amount: Double,
    val isIncome: Boolean,
    val category: String,
    val createdAt: Long
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MoneyTrackerApp(applicationContext)
        }
    }
}

@Composable
private fun MoneyTrackerApp(context: Context) {
    val prefs = remember { context.getSharedPreferences("money_tracker", Context.MODE_PRIVATE) }
    var entries by remember { mutableStateOf(loadEntries(prefs)) }
    var title by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var isIncome by remember { mutableStateOf(false) }
    var category by remember { mutableStateOf("Покупки") }
    var showForm by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }

    val income = entries.filter { it.isIncome }.sumOf { it.amount }
    val expenses = entries.filterNot { it.isIncome }.sumOf { it.amount }
    val balance = income - expenses

    fun persist(updated: List<MoneyEntry>) {
        entries = updated
        saveEntries(prefs, updated)
    }

    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Blue,
            background = Canvas,
            surface = Color.White,
            onSurface = Color(0xFF182033)
        )
    ) {
        Surface(modifier = Modifier.fillMaxSize(), color = Canvas) {
            Column(
                modifier = Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("PERSONAL FINANCE", color = Color(0xFF858D9C), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        Text("Money Tracker", fontSize = 27.sp, fontWeight = FontWeight.Bold, color = Color(0xFF151923))
                    }
                    Box(
                        modifier = Modifier.size(46.dp).background(Color.White, CircleShape),
                        contentAlignment = Alignment.Center
                    ) { Text("€", color = Blue, fontSize = 25.sp, fontWeight = FontWeight.Bold) }
                }

                Spacer(Modifier.height(18.dp))

                Column(
                    modifier = Modifier.fillMaxWidth().background(Navy, RoundedCornerShape(24.dp)).padding(20.dp)
                ) {
                    Text("Общий баланс", color = Color(0xFFC8D2E8), fontSize = 14.sp)
                    Text(money(balance), color = Color.White, fontSize = 32.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(16.dp))
                    HorizontalDivider(color = Color(0xFF52617B))
                    Spacer(Modifier.height(14.dp))
                    Row(Modifier.fillMaxWidth()) {
                        Column(Modifier.weight(1f)) {
                            Text("↓ Доходы", color = Color(0xFFBDEBD4), fontSize = 13.sp)
                            Text("+${money(income)}", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
                        }
                        Column(Modifier.weight(1f)) {
                            Text("↑ Расходы", color = Color(0xFFFFC7CA), fontSize = 13.sp)
                            Text("-${money(expenses)}", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Операции", fontSize = 19.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    Button(onClick = { showForm = true }) { Text("+ Добавить") }
                }

                if (entries.isEmpty()) {
                    Column(
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text("🧾", fontSize = 38.sp)
                        Spacer(Modifier.height(8.dp))
                        Text("Пока нет операций", color = Color(0xFF737D8D), fontWeight = FontWeight.Medium)
                        Text("Добавь первый доход или расход", color = Color(0xFF9AA1AD), fontSize = 13.sp)
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(bottom = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(9.dp)
                    ) {
                        items(entries, key = { it.id }) { entry ->
                            EntryRow(entry = entry, onDelete = {
                                persist(entries.filterNot { it.id == entry.id })
                            })
                        }
                    }
                }

                Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                    Column(Modifier.padding(16.dp)) {
                        Text("Статистика", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                        Spacer(Modifier.height(10.dp))
                        StatLine("Доходы", income, Green)
                        Spacer(Modifier.height(7.dp))
                        StatLine("Расходы", expenses, Red)
                    }
                }
            }

            if (showForm) {
                AlertDialog(
                    onDismissRequest = { showForm = false; error = "" },
                    title = { Text("Новая операция", fontWeight = FontWeight.Bold) },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(selected = !isIncome, onClick = { isIncome = false }, label = { Text("Расход") })
                                FilterChip(selected = isIncome, onClick = { isIncome = true }, label = { Text("Доход") })
                            }
                            OutlinedTextField(
                                value = title, onValueChange = { title = it },
                                label = { Text("Название") }, singleLine = true
                            )
                            OutlinedTextField(
                                value = amountText, onValueChange = { amountText = it },
                                label = { Text("Сумма (€)") }, singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                            )
                            var expanded by remember { mutableStateOf(false) }
                            Box {
                                OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth()) {
                                    Text("Категория: $category")
                                }
                                DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                                    listOf("Покупки", "Еда", "Транспорт", "Развлечения", "Работа", "Подарки", "Другое").forEach {
                                        DropdownMenuItem(text = { Text(it) }, onClick = { category = it; expanded = false })
                                    }
                                }
                            }
                            if (error.isNotBlank()) Text(error, color = Red, fontSize = 12.sp)
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = {
                            val value = amountText.replace(',', '.').toDoubleOrNull()
                            when {
                                title.isBlank() -> error = "Напиши название операции."
                                value == null || value <= 0.0 -> error = "Введи сумму больше нуля."
                                else -> {
                                    val newEntry = MoneyEntry(
                                        id = System.currentTimeMillis(),
                                        title = title.trim(),
                                        amount = value,
                                        isIncome = isIncome,
                                        category = category,
                                        createdAt = System.currentTimeMillis()
                                    )
                                    persist(listOf(newEntry) + entries)
                                    title = ""; amountText = ""; category = "Покупки"
                                    error = ""; showForm = false
                                }
                            }
                        }) { Text("Сохранить") }
                    },
                    dismissButton = {
                        TextButton(onClick = { showForm = false; error = "" }) { Text("Отмена") }
                    },
                    containerColor = Color.White
                )
            }
        }
    }
}

@Composable
private fun EntryRow(entry: MoneyEntry, onDelete: () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(17.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 13.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(42.dp).background(
                    if (entry.isIncome) Color(0xFFE2F8EC) else Color(0xFFFDEBEC),
                    RoundedCornerShape(14.dp)
                ),
                contentAlignment = Alignment.Center
            ) { Text(if (entry.isIncome) "↙" else "↗", color = if (entry.isIncome) Green else Red, fontSize = 22.sp) }
            Spacer(Modifier.width(11.dp))
            Column(Modifier.weight(1f)) {
                Text(entry.title, fontWeight = FontWeight.SemiBold, color = Color(0xFF202638))
                Text("${entry.category} · ${dateLabel(entry.createdAt)}", color = Color(0xFF858D9C), fontSize = 11.sp)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    (if (entry.isIncome) "+" else "−") + money(entry.amount),
                    color = if (entry.isIncome) Green else Red,
                    fontWeight = FontWeight.Bold
                )
                TextButton(onClick = onDelete, contentPadding = PaddingValues(0.dp)) {
                    Text("Удалить", color = Color(0xFF8A91A0), fontSize = 11.sp)
                }
            }
        }
    }
}

@Composable
private fun StatLine(label: String, value: Double, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).background(color, CircleShape))
        Spacer(Modifier.width(8.dp))
        Text(label, color = Color(0xFF687181), modifier = Modifier.weight(1f), fontSize = 13.sp)
        Text(money(value), fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
    }
}

private fun money(value: Double): String = String.format(Locale.US, "%.2f €", value)

private fun dateLabel(timestamp: Long): String =
    SimpleDateFormat("dd.MM.yyyy", Locale.getDefault()).format(Date(timestamp))

private fun saveEntries(contextPrefs: android.content.SharedPreferences, entries: List<MoneyEntry>) {
    val array = JSONArray()
    entries.forEach { entry ->
        array.put(JSONObject().apply {
            put("id", entry.id)
            put("title", entry.title)
            put("amount", entry.amount)
            put("isIncome", entry.isIncome)
            put("category", entry.category)
            put("createdAt", entry.createdAt)
        })
    }
    contextPrefs.edit().putString("entries", array.toString()).apply()
}

private fun loadEntries(prefs: android.content.SharedPreferences): List<MoneyEntry> {
    return try {
        val array = JSONArray(prefs.getString("entries", "[]") ?: "[]")
        buildList {
            for (i in 0 until array.length()) {
                val item = array.getJSONObject(i)
                add(
                    MoneyEntry(
                        id = item.getLong("id"),
                        title = item.getString("title"),
                        amount = item.getDouble("amount"),
                        isIncome = item.getBoolean("isIncome"),
                        category = item.optString("category", "Другое"),
                        createdAt = item.optLong("createdAt", System.currentTimeMillis())
                    )
                )
            }
        }
    } catch (_: Exception) {
        emptyList()
    }
}
