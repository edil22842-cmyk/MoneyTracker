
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.auth.FirebaseAuth
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Blue = Color(0xFF3478F6)
private val Green = Color(0xFF159B59)
private val Red = Color(0xFFDF515B)
private val Navy = Color(0xFF202D49)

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
    val auth = remember { FirebaseAuth.getInstance() }
    var user by remember { mutableStateOf(auth.currentUser) }

    val settings = remember {
        context.getSharedPreferences("money_tracker_settings", Context.MODE_PRIVATE)
    }

    var dark by remember {
        mutableStateOf(settings.getBoolean("dark", false))
    }

    DisposableEffect(auth) {
        val listener = FirebaseAuth.AuthStateListener {
            user = it.currentUser
        }
        auth.addAuthStateListener(listener)
        onDispose {
            auth.removeAuthStateListener(listener)
        }
    }

    MaterialTheme(
        colorScheme = if (dark) darkColorScheme(
            primary = Blue,
            secondary = Green
        ) else lightColorScheme(
            primary = Blue,
            secondary = Green,
            background = Color(0xFFF2F3F7),
            surface = Color.White
        )
    ) {
        if (user == null) {
            AuthScreen(auth)
        } else {
            TrackerScreen(
                context = context,
                uid = user!!.uid,
                email = user!!.email ?: "",
                dark = dark,
                onThemeChange = {
                    dark = it
                    settings.edit().putBoolean("dark", it).apply()
                },
                onSignOut = { auth.signOut() }
            )
        }
    }
}

@Composable
private fun AuthScreen(auth: FirebaseAuth) {
    var isRegister by remember { mutableStateOf(true) }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(26.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text("💳", fontSize = 55.sp)

            Text(
                "Money Tracker",
                fontSize = 30.sp,
                fontWeight = FontWeight.Bold
            )

            Text(
                if (isRegister) "Создай свой аккаунт"
                else "С возвращением!",
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(28.dp))

            OutlinedTextField(
                value = email,
                onValueChange = { email = it },
                label = { Text("Email") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(12.dp))

            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                label = { Text("Пароль") },
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password
                ),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            if (error.isNotBlank()) {
                Spacer(Modifier.height(12.dp))
                Text(error, color = Red)
            }

            Spacer(Modifier.height(20.dp))

            Button(
                onClick = {
                    error = ""

                    when {
                        email.isBlank() ->
                            error = "Введи email"

                        !android.util.Patterns.EMAIL_ADDRESS
                            .matcher(email.trim()).matches() ->
                            error = "Проверь правильность email"

                        password.length < 6 ->
                            error = "Пароль должен содержать минимум 6 символов"

                        else -> {
                            loading = true

                            val task = if (isRegister) {
                                auth.createUserWithEmailAndPassword(
                                    email.trim(), password
                                )
                            } else {
                                auth.signInWithEmailAndPassword(
                                    email.trim(), password
                                )
                            }

                            task.addOnCompleteListener { result ->
                                loading = false
                                if (!result.isSuccessful) {
                                    error = result.exception?.localizedMessage
                                        ?: "Ошибка авторизации"
                                }
                            }
                        }
                    }
                },
                enabled = !loading,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    if (loading) "Подождите..."
                    else if (isRegister) "Зарегистрироваться"
                    else "Войти"
                )
            }

            TextButton(
                onClick = {
                    isRegister = !isRegister
                    error = ""
                }
            ) {
                Text(
                    if (isRegister)
                        "Уже есть аккаунт? Войти"
                    else
                        "Нет аккаунта? Регистрация"
                )
            }
        }
    }
}

@Composable
private fun TrackerScreen(
    context: Context,
    uid: String,
    email: String,
    dark: Boolean,
    onThemeChange: (Boolean) -> Unit,
    onSignOut: () -> Unit
) {
    val prefs = remember(uid) {
        val scoped = context.getSharedPreferences(
            "money_tracker_$uid",
            Context.MODE_PRIVATE
        )

        val legacy = context.getSharedPreferences(
            "money_tracker",
            Context.MODE_PRIVATE
        )

        if (legacy.getString("legacy_migrated_uid", null) == null) {
            val oldEntries = legacy.getString("entries", null)
            if (oldEntries != null &&
                scoped.getString("entries", null) == null
            ) {
                scoped.edit().putString("entries", oldEntries).apply()
            }
            legacy.edit().putString("legacy_migrated_uid", uid).apply()
        }

        scoped
    }

    var entries by remember(uid) {
        mutableStateOf(loadEntries(prefs))
    }

    var tab by remember { mutableStateOf("Главная") }
    var showForm by remember { mutableStateOf(false) }
    var title by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var isIncome by remember { mutableStateOf(false) }
    var category by remember { mutableStateOf("Еда") }
    var error by remember { mutableStateOf("") }

    val income = entries.filter { it.isIncome }.sumOf { it.amount }
    val expenses = entries.filterNot { it.isIncome }.sumOf { it.amount }
    val balance = income - expenses

    fun persist(updated: List<MoneyEntry>) {
        entries = updated
        saveEntries(prefs, updated)
    }

    Scaffold(
        bottomBar = {
            NavigationBar {
                listOf(
                    "Главная",
                    "История",
                    "Статистика",
                    "Настройки"
                ).forEach { name ->
                    NavigationBarItem(
                        selected = tab == name,
                        onClick = { tab = name },
                        icon = {
                            Text(
                                when (name) {
                                    "Главная" -> "⌂"
                                    "История" -> "↔"
                                    "Статистика" -> "▥"
                                    else -> "⚙"
                                },
                                fontSize = 20.sp
                            )
                        },
                        label = { Text(name, fontSize = 10.sp) }
                    )
                }
            }
        }
    ) { padding ->

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(padding)
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "PERSONAL FINANCE",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 10.sp
                    )
                    Text(
                        "Money Tracker",
                        fontSize = 25.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text("💳", fontSize = 30.sp)
            }

            Spacer(Modifier.height(16.dp))

            when (tab) {
                "Главная" -> {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .background(Navy, RoundedCornerShape(22.dp))
                            .padding(20.dp)
                    ) {
                        Text(
                            "Общий баланс",
                            color = Color(0xFFC8D2E8)
                        )
                        Text(
                            money(balance),
                            color = Color.White,
                            fontSize = 30.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(15.dp))
                        HorizontalDivider(color = Color(0xFF52617B))
                        Spacer(Modifier.height(12.dp))
                        Row {
                            Column(Modifier.weight(1f)) {
                                Text("↓ Доходы", color = Color(0xFFBDEBD4))
                                Text(
                                    "+${money(income)}",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Column(Modifier.weight(1f)) {
                                Text("↑ Расходы", color = Color(0xFFFFC7CA))
                                Text(
                                    "-${money(expenses)}",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    Button(
                        onClick = { showForm = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("+ Добавить операцию")
                    }

                    Spacer(Modifier.height(12.dp))

                    Text(
                        "Последние операции",
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Spacer(Modifier.height(8.dp))

                    if (entries.isEmpty()) {
                        EmptyMessage()
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(entries.take(5), key = { it.id }) {
                                EntryRow(it) {
                                    persist(entries.filterNot { e ->
                                        e.id == it.id
                                    })
                                }
                            }
                        }
                    }
                }

                "История" -> {
                    Text(
                        "История операций",
                        fontSize = 21.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(10.dp))

                    Button(
                        onClick = { showForm = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("+ Новая операция")
                    }

                    if (entries.isEmpty()) {
                        EmptyMessage()
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(entries, key = { it.id }) { entry ->
                                EntryRow(entry) {
                                    persist(entries.filterNot {
                                        it.id == entry.id
                                    })
                                }
                            }
                        }
                    }
                }

                "Статистика" -> {
                    Text(
                        "Статистика",
                        fontSize = 23.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(16.dp))

                    StatLine("Все доходы", income, Green)
                    Spacer(Modifier.height(12.dp))
                    StatLine("Все расходы", expenses, Red)
                    Spacer(Modifier.height(12.dp))
                    StatLine("Баланс", balance, Blue)

                    Spacer(Modifier.height(20.dp))
                    Text(
                        "Расходы по категориям",
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp
                    )

                    val grouped = entries
                        .filterNot { it.isIncome }
                        .groupBy { it.category }
                        .mapValues { it.value.sumOf { e -> e.amount } }
                        .toList()
                        .sortedByDescending { it.second }

                    if (grouped.isEmpty()) {
                        Text("Пока нет расходов")
                    } else {
                        grouped.forEach { (name, value) ->
                            Spacer(Modifier.height(12.dp))
                            StatLine(name, value, Red)
                        }
                    }
                }

                "Настройки" -> {
                    Text(
                        "Настройки",
                        fontSize = 23.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(20.dp))

                    Text(
                        "Аккаунт",
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        email,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(Modifier.height(20.dp))
                    HorizontalDivider()
                    Spacer(Modifier.height(16.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                "Тёмная тема",
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                "Переключить оформление приложения",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = dark,
                            onCheckedChange = onThemeChange
                        )
                    }

                    Spacer(Modifier.height(24.dp))

                    OutlinedButton(
                        onClick = onSignOut,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Выйти из аккаунта")
                    }
                }
            }
        }
    }

    if (showForm) {
        AlertDialog(
            onDismissRequest = {
                showForm = false
                error = ""
            },
            title = {
                Text("Новая операция", fontWeight = FontWeight.Bold)
            },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = !isIncome,
                            onClick = {
                                isIncome = false
                                category = "Еда"
                            },
                            label = { Text("Расход") }
                        )
                        FilterChip(
                            selected = isIncome,
                            onClick = {
                                isIncome = true
                                category = "Зарплата"
                            },
                            label = { Text("Доход") }
                        )
                    }

                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Название") },
                        singleLine = true
                    )

                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it },
                        label = { Text("Сумма (€)") },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Decimal
                        ),
                        singleLine = true
                    )

                    var expanded by remember {
                        mutableStateOf(false)
                    }

                    val categories = if (isIncome) {
                        listOf(
                            "Зарплата", "Подработка", "Подарок",
                            "Продажа", "Инвестиции", "Другое"
                        )
                    } else {
                        listOf(
                            "Еда", "Покупки", "Транспорт",
                            "Развлечения", "Здоровье", "Учёба",
                            "Дом", "Связь", "Подписки",
                            "Подарки", "Другое"
                        )
                    }

                    Box {
                        OutlinedButton(
                            onClick = { expanded = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Категория: $category")
                        }

                        DropdownMenu(
                            expanded = expanded,
                            onDismissRequest = { expanded = false }
                        ) {
                            categories.forEach {
                                DropdownMenuItem(
                                    text = { Text(it) },
                                    onClick = {
                                        category = it
                                        expanded = false
                                    }
                                )
                            }
                        }
                    }

                    if (error.isNotBlank()) {
                        Text(error, color = Red, fontSize = 12.sp)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val value = amountText
                            .replace(',', '.')
                            .toDoubleOrNull()

                        when {
                            title.isBlank() ->
                                error = "Напиши название операции"

                            value == null || !value.isFinite() || value <= 0.0 ->
                                error = "Введи правильную сумму"

                            else -> {
                                val entry = MoneyEntry(
                                    id = System.currentTimeMillis(),
                                    title = title.trim(),
                                    amount = value,
                                    isIncome = isIncome,
                                    category = category,
                                    createdAt = System.currentTimeMillis()
                                )

                                persist(listOf(entry) + entries)

                                title = ""
                                amountText = ""
                                category = "Еда"
                                error = ""
                                showForm = false
                            }
                        }
                    }
                ) {
                    Text("Сохранить")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showForm = false
                        error = ""
                    }
                ) {
                    Text("Отмена")
                }
            }
        )
    }
}

@Composable
private fun EntryRow(
    entry: MoneyEntry,
    onDelete: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .background(
                        if (entry.isIncome)
                            Color(0xFFE2F8EC)
                        else
                            Color(0xFFFDEBEC),
                        RoundedCornerShape(13.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    if (entry.isIncome) "↓" else "↑",
                    color = if (entry.isIncome) Green else Red,
                    fontSize = 22.sp
                )
            }

            Spacer(Modifier.width(10.dp))

            Column(Modifier.weight(1f)) {
                Text(
                    entry.title,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    "${entry.category} · ${dateLabel(entry.createdAt)}",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    (if (entry.isIncome) "+" else "−") +
                        money(entry.amount),
                    color = if (entry.isIncome) Green else Red,
                    fontWeight = FontWeight.Bold
                )
                TextButton(
                    onClick = onDelete,
                    contentPadding = PaddingValues(0.dp)
                ) {
                    Text("Удалить", fontSize = 11.sp, color = Red)
                }
            }
        }
    }
}

@Composable
private fun StatLine(
    label: String,
    value: Double,
    color: Color
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(9.dp)
                .background(color, CircleShape)
        )
        Spacer(Modifier.width(9.dp))
        Text(label, Modifier.weight(1f))
        Text(
            money(value),
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun EmptyMessage() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(30.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("🧾", fontSize = 40.sp)
        Spacer(Modifier.height(8.dp))
        Text("Пока нет операций")
        Text(
            "Добавь первый доход или расход",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 12.sp
        )
    }
}

private fun money(value: Double): String =
    String.format(Locale.US, "%.2f €", value)

private fun dateLabel(timestamp: Long): String =
    SimpleDateFormat(
        "dd.MM.yyyy",
        Locale.getDefault()
    ).format(Date(timestamp))

private fun saveEntries(
    prefs: android.content.SharedPreferences,
    entries: List<MoneyEntry>
) {
    val array = JSONArray()

    entries.forEach { entry ->
        array.put(
            JSONObject().apply {
                put("id", entry.id)
                put("title", entry.title)
                put("amount", entry.amount)
                put("isIncome", entry.isIncome)
                put("category", entry.category)
                put("createdAt", entry.createdAt)
            }
        )
    }

    prefs.edit()
        .putString("entries", array.toString())
        .apply()
}

private fun loadEntries(
    prefs: android.content.SharedPreferences
): List<MoneyEntry> {
    return try {
        val array = JSONArray(
            prefs.getString("entries", "[]") ?: "[]"
        )

        buildList {
            for (i in 0 until array.length()) {
                val item = array.getJSONObject(i)

                add(
                    MoneyEntry(
                        id = item.getLong("id"),
                        title = item.getString("title"),
                        amount = item.getDouble("amount"),
                        isIncome = item.getBoolean("isIncome"),
                        category = item.optString(
                            "category", "Другое"
                        ),
                        createdAt = item.optLong(
                            "createdAt",
                            System.currentTimeMillis()
                        )
                    )
                )
            }
        }
    } catch (_: Exception) {
        emptyList()
    }
}
