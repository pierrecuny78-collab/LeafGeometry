package com.leaf.leafgeometry
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
private val LeafColor = Color(0.145f, 0.388f, 0.922f)
class MainActivity : ComponentActivity() {
 override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState); setContent { LeafScreen() } }
}
@OptIn(ExperimentalMaterial3Api::class)
@Composable private fun LeafScreen() {
 val context = LocalContext.current
 val prefs = remember { context.getSharedPreferences("leafgeometry_library", 0) }
 var entries by remember { mutableStateOf(prefs.getStringSet("entries", emptySet())?.toList() ?: emptyList()) }
 var input by remember { mutableStateOf("") }
 var tab by remember { mutableIntStateOf(0) }
 val features = listOf("Figures planes et solides","Périmètres et aires","Volumes","Calculs pas à pas","Formulaire et historique")
 MaterialTheme(colorScheme = lightColorScheme(primary = LeafColor)) {
  Scaffold(topBar = { CenterAlignedTopAppBar(title = { Text("LeafGeometry", fontWeight = FontWeight.Bold) }) }) { pad ->
   Column(Modifier.fillMaxSize().padding(pad).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
    Text("Formes géométriques, mesures et calculs")
    TabRow(selectedTabIndex = tab) {
     Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Découvrir") })
     Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Bibliothèque") })
    }
    if (tab == 0) {
     Text("Fonctionnalités", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
     features.forEach { ElevatedCard(Modifier.fillMaxWidth()) { Text(it, Modifier.padding(14.dp)) } }
     Text("Version 0.1.0 — socle initial. Les fonctions spécialisées seront développées progressivement.", style = MaterialTheme.typography.bodySmall)
    } else {
     Text("Ma bibliothèque", style = MaterialTheme.typography.titleMedium)
     OutlinedTextField(value = input, onValueChange = { input = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Ajouter un élément ou une note") }, singleLine = true)
     Button(onClick = { val v = input.trim(); if (v.isNotEmpty()) { entries = (entries + v).distinct(); prefs.edit().putStringSet("entries", entries.toSet()).apply(); input = "" } }, modifier = Modifier.fillMaxWidth()) { Text("Ajouter") }
     if (entries.isEmpty()) Text("Bibliothèque vide : ajoute ton premier élément.")
     LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
      items(entries) { entry -> ElevatedCard(Modifier.fillMaxWidth()) { Row(Modifier.fillMaxWidth().padding(10.dp), horizontalArrangement = Arrangement.SpaceBetween) {
       Text(entry, Modifier.weight(1f))
       TextButton(onClick = { entries = entries.filterNot { it == entry }; prefs.edit().putStringSet("entries", entries.toSet()).apply() }) { Text("Supprimer") }
      } } }
     }
    }
   }
  }
 }
}
