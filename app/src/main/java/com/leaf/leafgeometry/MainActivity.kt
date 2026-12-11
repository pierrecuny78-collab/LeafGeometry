package com.leaf.leafgeometry

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.sqrt

private val LeafGreen = Color(0xFF28734A)
private val LeafBrown = Color(0xFF9A704B)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { LeafGeometryScreen() }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LeafGeometryScreen() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("leafgeometry", 0) }
    var history by remember { mutableStateOf(prefs.getStringSet("history", emptySet())?.toList() ?: emptyList()) }
    var shape by remember { mutableStateOf("Rectangle") }
    var first by remember { mutableStateOf("5") }
    var second by remember { mutableStateOf("3") }
    var third by remember { mutableStateOf("4") }
    var result by remember { mutableStateOf("") }
    var tab by remember { mutableIntStateOf(0) }
    var expanded by remember { mutableStateOf(false) }
    val shapes = listOf("Carré", "Rectangle", "Cercle", "Triangle (3 côtés)", "Trapèze")
    fun number(value: String) = value.trim().replace(',', '.').toDoubleOrNull()
    fun calculate(): String {
        val a = number(first) ?: return "Vérifie la première dimension."
        if (a <= 0.0) return "Les dimensions doivent être positives."
        val b = number(second)
        val c = number(third)
        val area: Double
        val perimeter: Double?
        when (shape) {
            "Carré" -> { area = a * a; perimeter = 4 * a }
            "Rectangle" -> {
                if (b == null || b <= 0.0) return "Entre une deuxième dimension positive."
                area = a * b; perimeter = 2 * (a + b)
            }
            "Cercle" -> { area = PI * a * a; perimeter = 2 * PI * a }
            "Triangle (3 côtés)" -> {
                if (b == null || c == null || b <= 0.0 || c <= 0.0) return "Entre les trois côtés positifs."
                if (a + b <= c || a + c <= b || b + c <= a) return "Ces longueurs ne forment pas un triangle."
                val s = (a + b + c) / 2.0
                area = sqrt(s * (s-a) * (s-b) * (s-c))
                perimeter = a + b + c
            }
            else -> {
                if (b == null || c == null || b <= 0.0 || c <= 0.0) return "Entre les deux bases et la hauteur."
                area = ((a + b) / 2.0) * c
                perimeter = null
            }
        }
        val perimeterText = perimeter?.let { "%.2f".format(it) } ?: "Non calculé (côtés obliques manquants)"
        return "Aire : %.2f\nPérimètre : %s".format(area, perimeterText)
    }
    MaterialTheme(colorScheme = lightColorScheme(primary = LeafGreen, secondary = LeafBrown)) {
        Scaffold(topBar = { CenterAlignedTopAppBar(title = { Text("LeafGeometry", fontWeight = FontWeight.Bold) }) }) { pad ->
            Column(Modifier.fillMaxSize().padding(pad).padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Géométrie simple et pratique", style = MaterialTheme.typography.headlineSmall)
                Text("Calcule les aires et périmètres, puis retrouve tes calculs.")
                TabRow(selectedTabIndex = tab) {
                    Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Calculer") })
                    Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Historique") })
                }
                if (tab == 0) {
                    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = !expanded }) {
                        OutlinedTextField(value = shape, onValueChange = {}, readOnly = true, label = { Text("Figure") }, trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) }, modifier = Modifier.menuAnchor().fillMaxWidth())
                        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                            shapes.forEach { item -> DropdownMenuItem(text = { Text(item) }, onClick = { shape = item; result = ""; expanded = false }) }
                        }
                    }
                    OutlinedTextField(value = first, onValueChange = { first = it; result = "" }, label = { Text(when(shape) { "Cercle" -> "Rayon"; "Carré" -> "Côté"; "Trapèze" -> "Base 1"; else -> if (shape.startsWith("Triangle")) "Côté 1" else "Longueur" }) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
                    if (shape != "Cercle" && shape != "Carré") OutlinedTextField(value = second, onValueChange = { second = it; result = "" }, label = { Text(when(shape) { "Triangle (3 côtés)" -> "Côté 2"; "Trapèze" -> "Base 2"; else -> "Largeur" }) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
                    if (shape == "Triangle (3 côtés)" || shape == "Trapèze") OutlinedTextField(value = third, onValueChange = { third = it; result = "" }, label = { Text(if (shape.startsWith("Triangle")) "Côté 3" else "Hauteur") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
                    Button(onClick = {
                        result = calculate()
                        if (result.startsWith("Aire :")) {
                            val record = shape + " | " + first + ", " + second + ", " + third + " → " + result.replace("\n", " · ")
                            history = (listOf(record) + history).distinct().take(100)
                            prefs.edit().putStringSet("history", history.toSet()).apply()
                        }
                    }, modifier = Modifier.fillMaxWidth()) { Text("Calculer") }
                    if (result.isNotBlank()) Card(Modifier.fillMaxWidth()) { Text(result, Modifier.padding(18.dp), style = MaterialTheme.typography.titleMedium) }
                    Text("Astuce : utilise le point ou la virgule pour les nombres décimaux.", style = MaterialTheme.typography.bodySmall)
                } else {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Tes 100 derniers calculs", style = MaterialTheme.typography.titleMedium)
                        TextButton(onClick = { history = emptyList(); prefs.edit().remove("history").apply() }) { Text("Effacer") }
                    }
                    if (history.isEmpty()) Text("Aucun calcul enregistré pour le moment.")
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(history) { entry -> ElevatedCard(Modifier.fillMaxWidth()) { Text(entry, Modifier.padding(12.dp)) } }
                    }
                }
            }
        }
    }
}
