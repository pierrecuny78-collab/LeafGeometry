package com.leaf.leafgeometry

import android.app.Activity
import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Base commune Leaf : interface vues Android natives, aucune dépendance externe.
 *  Données locales uniquement, journal de crash, thèmes, export/import JSON. */
abstract class LeafBase : Activity() {
    abstract val prefsName: String
    abstract val appTitle: String
    abstract val versionLabel: String
    abstract val defaultAccent: Int
    protected val prefs: SharedPreferences by lazy { getSharedPreferences(prefsName, MODE_PRIVATE) }
    protected var backAction: (() -> Unit)? = null
    private var exportText: String = ""
    private var importCallback: ((String) -> Unit)? = null

    protected val dark: Boolean get() = prefs.getBoolean("ui_dark", true)
    protected val accent: Int get() = ACCENTS.getOrElse(prefs.getInt("ui_accent", -1)) { defaultAccent }
    protected val ts: Float get() = floatArrayOf(0.9f, 1f, 1.15f, 1.3f).getOrElse(prefs.getInt("ui_text", 1)) { 1f }
    protected val bg: Int get() = if (dark) Color.rgb(13, 20, 32) else Color.rgb(244, 247, 242)
    protected val cardBg: Int get() = if (dark) Color.rgb(24, 36, 54) else Color.WHITE
    protected val ink: Int get() = if (dark) Color.WHITE else Color.rgb(24, 34, 28)
    protected val muted: Int get() = if (dark) Color.rgb(178, 192, 208) else Color.rgb(92, 108, 98)
    /** Mode calme : aucune animation. Le mode sûr l'implique. */
    protected val calm: Boolean get() = prefs.getBoolean("ui_calm", false) || prefs.getBoolean("ui_safe", false)
    /** Densité compacte : cartes plus serrées, plus de contenu visible d'un coup. */
    protected val compact: Boolean get() = prefs.getBoolean("ui_compact", false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        installCrashJournal()
    }

    private fun installCrashJournal() {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            try {
                val stamp = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.FRANCE).format(Date())
                val entry = "$stamp · ${error.javaClass.simpleName} : ${error.message ?: ""}\n" +
                    error.stackTrace.take(6).joinToString("\n") { "  at $it" }
                val old = prefs.getString("crash_journal", "") ?: ""
                prefs.edit().putString("crash_journal", (entry + "\n\n" + old).take(12000)).commit()
            } catch (_: Exception) { }
            previous?.uncaughtException(thread, error)
        }
    }

    @Deprecated("Retour géré par l'écran courant")
    override fun onBackPressed() {
        val action = backAction
        if (action != null) { backAction = null; action() } else super.onBackPressed()
    }

    protected fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    protected fun rounded(fill: Int, radius: Int = 16, stroke: Int? = null): GradientDrawable =
        GradientDrawable().apply {
            setColor(fill); cornerRadius = dp(radius).toFloat()
            if (stroke != null) setStroke(dp(1), stroke)
        }

    protected fun tv(text: String, size: Float = 15f, bold: Boolean = false, color: Int = ink): TextView =
        TextView(this).apply {
            this.text = text; textSize = size * ts; setTextColor(color)
            if (bold) typeface = Typeface.DEFAULT_BOLD
            setPadding(0, dp(3), 0, dp(3)); setLineSpacing(0f, 1.12f)
        }

    protected fun btn(text: String, primary: Boolean = false, action: () -> Unit): Button =
        Button(this).apply {
            this.text = text; isAllCaps = false; textSize = 14f * ts
            setTextColor(if (primary) Color.WHITE else ink)
            background = rounded(if (primary) accent else cardBg, 14, if (primary) null else accent)
            setPadding(dp(12), dp(8), dp(12), dp(8))
            layoutParams = LinearLayout.LayoutParams(-2, -2).apply { setMargins(0, dp(3), dp(6), dp(3)) }
            setOnClickListener { try { action() } catch (e: Exception) { toast("Oups : " + (e.message ?: e.javaClass.simpleName)) } }
        }

    protected fun wideBtn(text: String, primary: Boolean = false, action: () -> Unit): Button =
        btn(text, primary, action).apply {
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, dp(4), 0, dp(4)) }
        }

    protected fun chip(text: String, selected: Boolean, action: () -> Unit): Button =
        btn(text, selected, action).apply { textSize = 13f * ts }

    protected fun chipRow(items: List<String>, selected: String, onPick: (String) -> Unit): View {
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        items.forEach { row.addView(chip(it, it == selected) { onPick(it) }) }
        return HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; addView(row) }
    }

    protected fun card(build: LinearLayout.() -> Unit): LinearLayout =
        LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(cardBg, 18)
            setPadding(dp(16), dp(if (compact) 8 else 12), dp(16), dp(if (compact) 8 else 12))
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, dp(if (compact) 3 else 5), 0, dp(if (compact) 3 else 5)) }
            build()
        }

    protected fun input(hint: String, value: String = "", numeric: Boolean = false, multi: Boolean = false): EditText =
        EditText(this).apply {
            this.hint = hint; setText(value); setTextColor(ink); setHintTextColor(muted)
            textSize = 15f * ts
            background = rounded(cardBg, 14, accent)
            setPadding(dp(14), dp(10), dp(14), dp(10))
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, dp(4), 0, dp(4)) }
            inputType = when {
                numeric -> InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL or InputType.TYPE_NUMBER_FLAG_SIGNED
                multi -> InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
                else -> InputType.TYPE_CLASS_TEXT
            }
            if (multi) minLines = 3
        }

    protected fun onTextChanged(field: EditText, action: (String) -> Unit) {
        field.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) { action(s?.toString() ?: "") }
            override fun afterTextChanged(s: Editable?) {}
        })
    }

    private val debounceHandler = Handler(Looper.getMainLooper())
    private var debounceToken: Runnable? = null
    /** Comme onTextChanged, mais attend une courte pause de frappe (fluidité). */
    protected fun onTextChangedDebounced(field: EditText, delayMs: Long = 180, action: (String) -> Unit) {
        field.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {
                debounceToken?.let { debounceHandler.removeCallbacks(it) }
                val text = s?.toString() ?: ""
                val token = Runnable { action(text) }
                debounceToken = token
                debounceHandler.postDelayed(token, delayMs)
            }
            override fun afterTextChanged(s: Editable?) {}
        })
    }

    /** Travail lourd hors du fil d'affichage, résultat revenu sur l'écran. */
    protected fun <T> runBackground(work: () -> T, done: (T) -> Unit) {
        Thread {
            val result = try { work() } catch (_: Exception) { null }
            if (result != null) runOnUiThread { if (!isFinishing && !isDestroyed) done(result) }
        }.start()
    }

    /** Écran racine : en-tête + zone défilante. Tout le contenu est visible dès l'entrée. */
    protected fun screen(subtitle: String, build: LinearLayout.() -> Unit) {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setBackgroundColor(bg)
            setPadding(dp(16), dp(18), dp(16), dp(10))
        }
        root.addView(tv("🌿 $appTitle", 27f, true))
        root.addView(tv(subtitle, 14f, false, muted))
        val content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(0, dp(6), 0, dp(20)) }
        content.build()
        content.addView(tv("$appTitle · $versionLabel · données 100 % locales, aucun compte", 11f, false, muted).apply { gravity = Gravity.CENTER })
        root.addView(ScrollView(this).apply { addView(content) }, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
        if (!calm) {
            root.alpha = 0f; root.translationY = dp(10).toFloat()
            root.animate().alpha(1f).translationY(0f).setDuration(180).start()
        }
    }

    protected fun section(container: LinearLayout, title: String) {
        container.addView(tv(title, 13f, true, accent).apply { setPadding(0, dp(14), 0, dp(2)) })
    }

    protected fun toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_SHORT).show()

    protected fun shareText(title: String, text: String) {
        try {
            startActivity(Intent.createChooser(
                Intent(Intent.ACTION_SEND).setType("text/plain")
                    .putExtra(Intent.EXTRA_SUBJECT, title).putExtra(Intent.EXTRA_TEXT, text), "Partager"))
        } catch (_: Exception) { toast("Partage indisponible sur cet appareil.") }
    }

    protected fun copyText(text: String) {
        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText(appTitle, text))
        toast("Copié dans le presse-papiers.")
    }

    protected fun confirm(title: String, message: String, action: () -> Unit) {
        AlertDialog.Builder(this).setTitle(title).setMessage(message)
            .setNegativeButton("Annuler", null)
            .setPositiveButton("Oui") { _, _ -> action() }.show()
    }

    protected fun prompt(title: String, hint: String, initial: String = "", action: (String) -> Unit) {
        val field = input(hint, initial)
        AlertDialog.Builder(this).setTitle(title).setView(field)
            .setNegativeButton("Annuler", null)
            .setPositiveButton("Enregistrer") { _, _ -> action(field.text.toString().trim()) }.show()
    }

    protected fun choose(title: String, options: List<String>, action: (String) -> Unit) {
        AlertDialog.Builder(this).setTitle(title)
            .setItems(options.toTypedArray()) { _, which -> action(options[which]) }.show()
    }

    // ---- Export / import JSON via le sélecteur Android (fichiers originaux intacts) ----
    protected fun exportJson(fileName: String, json: String) {
        exportText = json
        val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE); type = "application/json"
            putExtra(Intent.EXTRA_TITLE, fileName)
        }
        try { startActivityForResult(intent, REQ_EXPORT) } catch (_: Exception) { toast("Export indisponible.") }
    }

    protected fun importJson(action: (String) -> Unit) {
        importCallback = action
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE); type = "*/*"
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        try { startActivityForResult(intent, REQ_IMPORT) } catch (_: Exception) { toast("Sélecteur de fichiers indisponible.") }
    }

    open fun onExtraResult(requestCode: Int, resultCode: Int, data: Intent?): Boolean = false

    @Deprecated("API résultat d'activité")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (onExtraResult(requestCode, resultCode, data)) return
        if (resultCode != RESULT_OK || data?.data == null) return
        val uri: Uri = data.data!!
        try {
            when (requestCode) {
                REQ_EXPORT -> {
                    contentResolver.openOutputStream(uri)?.use { it.write(exportText.toByteArray(Charsets.UTF_8)) }
                    toast("Sauvegarde JSON exportée.")
                }
                REQ_IMPORT -> {
                    val text = contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) } ?: ""
                    if (text.isBlank()) toast("Fichier vide ou illisible.") else importCallback?.invoke(text)
                }
            }
        } catch (e: Exception) { toast("Échec : " + (e.message ?: "fichier illisible")) }
    }

    /** Bloc Réglages commun : thème, couleur, taille de texte, journal de crash, mode sûr. */
    protected fun settingsBlock(container: LinearLayout, rebuild: () -> Unit) {
        section(container, "⚙ RÉGLAGES & PERSONNALISATION")
        container.addView(card {
            addView(tv("Apparence", 16f, true))
            val row = LinearLayout(this@LeafBase).apply { orientation = LinearLayout.HORIZONTAL }
            row.addView(btn(if (dark) "☀ Thème clair" else "🌙 Thème sombre") {
                prefs.edit().putBoolean("ui_dark", !dark).apply(); rebuild()
            })
            row.addView(btn("A−") {
                prefs.edit().putInt("ui_text", (prefs.getInt("ui_text", 1) - 1).coerceIn(0, 3)).apply(); rebuild()
            })
            row.addView(btn("A+") {
                prefs.edit().putInt("ui_text", (prefs.getInt("ui_text", 1) + 1).coerceIn(0, 3)).apply(); rebuild()
            })
            addView(row)
            addView(tv("Couleur d'accent", 13f, false, muted))
            val colors = LinearLayout(this@LeafBase).apply { orientation = LinearLayout.HORIZONTAL }
            ACCENTS.forEachIndexed { index, color ->
                colors.addView(Button(this@LeafBase).apply {
                    text = if (accent == color) "✓" else "●"; isAllCaps = false
                    setTextColor(if (accent == color) Color.WHITE else color)
                    background = rounded(color, 20)
                    layoutParams = LinearLayout.LayoutParams(dp(44), dp(44)).apply { setMargins(0, dp(3), dp(7), dp(3)) }
                    setOnClickListener { prefs.edit().putInt("ui_accent", index).apply(); rebuild() }
                })
            }
            addView(HorizontalScrollView(this@LeafBase).apply { isHorizontalScrollBarEnabled = false; addView(colors) })
            val safe = prefs.getBoolean("ui_safe", false)
            addView(wideBtn(if (safe) "🛡 Mode sûr : activé (toucher pour désactiver)" else "🛡 Mode sûr : désactivé") {
                prefs.edit().putBoolean("ui_safe", !safe).apply(); rebuild()
            })
            addView(tv("Le mode sûr coupe les effets et garde l'écran simple si quelque chose se ferme.", 12f, false, muted))
            val calmOn = prefs.getBoolean("ui_calm", false)
            addView(wideBtn(if (calmOn) "🍃 Mode calme : activé, aucune animation (toucher pour désactiver)" else "🍃 Mode calme : désactivé (animations légères)") {
                prefs.edit().putBoolean("ui_calm", !calmOn).apply(); rebuild()
            })
            addView(wideBtn(if (compact) "▦ Densité compacte : activée (plus de contenu visible)" else "▦ Densité compacte : désactivée") {
                prefs.edit().putBoolean("ui_compact", !compact).apply(); rebuild()
            })
        })
        container.addView(card {
            addView(tv("🩺 Journal de crash", 16f, true))
            val journal = prefs.getString("crash_journal", "") ?: ""
            addView(tv(if (journal.isBlank()) "Aucun plantage enregistré. Si l'app se ferme, la cause s'écrira ici au lieu de disparaître."
                       else journal.take(1500), 12f, false, muted))
            if (journal.isNotBlank()) {
                val row = LinearLayout(this@LeafBase).apply { orientation = LinearLayout.HORIZONTAL }
                row.addView(btn("Copier le journal") { copyText(journal) })
                row.addView(btn("Effacer") { prefs.edit().remove("crash_journal").apply(); rebuild() })
                addView(row)
            }
        })
    }

    protected fun jsonArrayPref(key: String): JSONArray =
        try { JSONArray(prefs.getString(key, "[]")) } catch (_: Exception) { JSONArray() }

    protected fun saveJsonArrayPref(key: String, array: JSONArray) {
        prefs.edit().putString(key, array.toString()).apply()
    }

    protected fun stringListPref(key: String): MutableList<String> {
        val array = jsonArrayPref(key)
        return (0 until array.length()).map { array.optString(it) }.filter { it.isNotBlank() }.toMutableList()
    }

    protected fun saveStringListPref(key: String, list: List<String>) {
        val array = JSONArray(); list.forEach { array.put(it) }
        saveJsonArrayPref(key, array)
    }

    /** Ancien format historique (StringSet) relu exactement, sans perte ni réordonnancement forcé. */
    protected fun legacyHistory(): List<String> =
        try { prefs.getStringSet("history", emptySet())?.toList() ?: emptyList() } catch (_: Exception) { emptyList() }

    companion object {
        const val REQ_EXPORT = 7101
        const val REQ_IMPORT = 7102
        val ACCENTS = listOf(
            Color.rgb(34, 197, 94), Color.rgb(56, 189, 248), Color.rgb(167, 139, 250),
            Color.rgb(244, 114, 182), Color.rgb(251, 191, 36), Color.rgb(248, 113, 113),
            Color.rgb(45, 212, 191), Color.rgb(251, 146, 60)
        )
    }
}

/** Formatage nombre à la française, sans zéros inutiles. */
fun fmtNum(value: Double): String {
    if (value.isNaN() || value.isInfinite()) return "—"
    val abs = kotlin.math.abs(value)
    val text = when {
        abs != 0.0 && (abs >= 1e12 || abs < 1e-6) -> String.format(Locale.FRANCE, "%.6g", value)
        abs == kotlin.math.floor(abs) && abs < 1e15 -> String.format(Locale.FRANCE, "%,.0f", value)
        else -> String.format(Locale.FRANCE, "%,.6f", value).trimEnd('0').trimEnd(',').trimEnd('.')
    }
    return text
}

fun parseNum(text: String): Double? =
    text.trim().replace(" ", "").replace("\u202F", "").replace(',', '.').toDoubleOrNull()

/** Minuscules sans accents : « geometrie » trouve « Géométrie ». */
fun normalizeText(text: String): String =
    java.text.Normalizer.normalize(text.lowercase(Locale.FRANCE), java.text.Normalizer.Form.NFD)
        .replace(Regex("\\p{Mn}+"), "")

fun matchesQuery(haystack: String, query: String): Boolean {
    if (query.isBlank()) return true
    val hay = normalizeText(haystack)
    return normalizeText(query).split(Regex("\\s+")).filter { it.isNotBlank() }.all { hay.contains(it) }
}

data class ShapeDef(
    val id: String, val name: String, val category: String,
    val schema: String, val fields: List<String>, val formula: String, val note: String
)

val SHAPES = listOf(
    ShapeDef("carre", "Carré", "Figures planes", "┌──────┐\n│      │ a\n└──────┘", listOf("Côté a"), "Aire = a² · Périmètre = 4a · Diagonale = a√2", "Quatre côtés égaux, quatre angles droits."),
    ShapeDef("rectangle", "Rectangle", "Figures planes", "┌──────────┐\n│          │ b\n└──────────┘\n      a", listOf("Longueur a", "Largeur b"), "Aire = a × b · Périmètre = 2(a + b)", "La diagonale se calcule par Pythagore."),
    ShapeDef("cercle", "Cercle", "Figures planes", "    ╭───╮\n   ╱  r  ╲\n   ╲  ●──╱\n    ╰───╯", listOf("Rayon r"), "Aire = πr² · Circonférence = 2πr · Diamètre = 2r", "π ≈ 3,14159."),
    ShapeDef("triangle3", "Triangle (3 côtés)", "Figures planes", "      /\\\n   b /  \\ c\n    /____\\\n       a", listOf("Côté a", "Côté b", "Côté c"), "Périmètre = a + b + c · Aire par Héron : √(s(s−a)(s−b)(s−c))", "Chaque côté doit être plus petit que la somme des deux autres."),
    ShapeDef("trianglebh", "Triangle (base × hauteur)", "Figures planes", "      /|\n     / | h\n    /__|\n     b", listOf("Base b", "Hauteur h"), "Aire = b × h ÷ 2", "La hauteur est perpendiculaire à la base."),
    ShapeDef("trapeze", "Trapèze", "Figures planes", "    ┌────┐  a\n   ╱      ╲ h\n  └────────┘  b", listOf("Base 1 a", "Base 2 b", "Hauteur h"), "Aire = (a + b) ÷ 2 × h", "Deux côtés parallèles : les bases."),
    ShapeDef("parallelogramme", "Parallélogramme", "Figures planes", "    ┌────────┐\n   ╱        ╱ h\n  └────────┘\n       b", listOf("Base b", "Hauteur h", "Côté oblique c"), "Aire = b × h · Périmètre = 2(b + c)", "Côtés opposés parallèles et égaux."),
    ShapeDef("losange", "Losange", "Figures planes", "      /\\\n     /  \\\n     \\  /\n      \\/", listOf("Diagonale 1 d1", "Diagonale 2 d2"), "Aire = d1 × d2 ÷ 2 · Côté = √((d1/2)² + (d2/2)²)", "Les diagonales se coupent à angle droit."),
    ShapeDef("polygone", "Polygone régulier", "Figures planes", "     ⬠\n   n côtés égaux\n   côté c", listOf("Nombre de côtés n", "Côté c"), "Périmètre = n × c · Aire = n × c² ÷ (4 tan(π/n))", "Pentagone, hexagone, octogone… tous les côtés et angles égaux."),
    ShapeDef("ellipse", "Ellipse", "Figures planes", "   ╭────────╮\n  ╱     a    ╲ b\n   ╰────────╯", listOf("Demi-grand axe a", "Demi-petit axe b"), "Aire = π × a × b", "Un cercle étiré : a et b sont les demi-axes."),
    ShapeDef("secteur", "Secteur de cercle", "Figures planes", "    ╭───╮\n   ╱ θ   ╲\n   ╲  ●──╱", listOf("Rayon r", "Angle θ (degrés)"), "Aire = πr² × θ/360 · Arc = 2πr × θ/360", "Une part de tarte du cercle."),
    ShapeDef("anneau", "Anneau (couronne)", "Figures planes", "    ╭───╮\n   ╱ ╭─╮ ╲\n   ╲ ╰─╯ ╱\n    ╰───╯", listOf("Rayon extérieur R", "Rayon intérieur r"), "Aire = π(R² − r²)", "Un cercle avec un trou rond au centre."),
    ShapeDef("cube", "Cube", "Solides", "   ┌────┐\n  ╱    ╱│ a\n  └────┘ │\n  │    │╱\n  └────┘", listOf("Arête a"), "Volume = a³ · Surface = 6a² · Diagonale = a√3", "6 faces carrées identiques."),
    ShapeDef("pave", "Pavé droit", "Solides", "   ┌────────┐\n  ╱        ╱│ c\n  └────────┘ │\n     a × b", listOf("Longueur a", "Largeur b", "Hauteur c"), "Volume = a × b × c · Surface = 2(ab + ac + bc)", "Une boîte rectangulaire."),
    ShapeDef("cylindre", "Cylindre", "Solides", "    ╭───╮\n   │     │ h\n   │  r  │\n    ╰───╯", listOf("Rayon r", "Hauteur h"), "Volume = πr²h · Surface = 2πr(r + h)", "Une boîte de conserve."),
    ShapeDef("sphere", "Sphère", "Solides", "    ╭───╮\n   ╱  r  ╲\n   ╲  ●  ╱\n    ╰───╯", listOf("Rayon r"), "Volume = 4/3 πr³ · Surface = 4πr²", "Un ballon parfaitement rond."),
    ShapeDef("cone", "Cône", "Solides", "      /\\\n     /  \\ h\n    /____\\\n      r", listOf("Rayon r", "Hauteur h"), "Volume = πr²h ÷ 3 · Génératrice = √(r² + h²)", "Un cornet de glace."),
    ShapeDef("pyramide", "Pyramide (base carrée)", "Solides", "      /\\\n     /  \\ h\n    /____\\\n      a", listOf("Côté de base a", "Hauteur h"), "Volume = a² × h ÷ 3", "Base carrée, sommet centré."),
    ShapeDef("prisme", "Prisme triangulaire", "Solides", "    /|‾‾‾‾\n   /_|___╱\n     b  L", listOf("Base du triangle b", "Hauteur du triangle h", "Longueur L"), "Volume = (b × h ÷ 2) × L", "Une tente de camping."),
    ShapeDef("tetraedre", "Tétraèdre régulier", "Solides", "      /\\\n     /  \\ a\n    /____\\\n   4 triangles", listOf("Arête a"), "Volume = a³ ÷ (6√2) · Surface = √3 a²", "4 faces triangulaires égales."),
    ShapeDef("tore", "Tore (anneau 3D)", "Solides", "    ╭───╮\n   ╱ ╭─╮ ╲\n   ╲ ╰─╯ ╱\n    ╰───╯", listOf("Grand rayon R", "Petit rayon r"), "Volume = 2π²Rr² · Surface = 4π²Rr", "Un beignet, une bouée."),
    ShapeDef("pythagore", "Pythagore", "Triangles & angles", "   |\\\n a | \\ c\n   |__\\\n     b", listOf("Côté a", "Côté b"), "Hypoténuse c = √(a² + b²)", "Triangle rectangle uniquement."),
    ShapeDef("trigo", "Trigonométrie", "Triangles & angles", "   |\\\n   | \\ hypoténuse\n   |θ_\\\n", listOf("Angle θ (degrés)", "Hypoténuse"), "Opposé = hyp × sin θ · Adjacent = hyp × cos θ", "Sinus, cosinus, tangente du triangle rectangle."),
    ShapeDef("angles", "Angles d'un polygone", "Triangles & angles", "   ⬡  n côtés", listOf("Nombre de côtés n"), "Somme des angles = (n − 2) × 180°", "Pour un polygone régulier, chaque angle = somme ÷ n."),
    ShapeDef("degres", "Degrés ↔ radians", "Triangles & angles", "   θ°  ⇄  rad", listOf("Angle en degrés"), "Radians = degrés × π ÷ 180", "180° = π radians."),
    ShapeDef("distance", "Distance entre 2 points", "Coordonnées", "  A●\n     ╲\n       ●B", listOf("x de A", "y de A", "x de B", "y de B"), "Distance = √((xB−xA)² + (yB−yA)²)", "Repère orthonormé. Les coordonnées peuvent être négatives."),
    ShapeDef("milieu", "Milieu d'un segment", "Coordonnées", "  A●──●──●B\n      M", listOf("x de A", "y de A", "x de B", "y de B"), "M = ((xA+xB)/2 ; (yA+yB)/2)", "Le point exactement au centre."),
    ShapeDef("pente", "Pente d'une droite", "Coordonnées", "      ╱\n    ╱  Δy/Δx\n  ╱", listOf("x de A", "y de A", "x de B", "y de B"), "Pente = (yB − yA) ÷ (xB − xA)", "Montée divisée par avancée."),
    ShapeDef("demicercle", "Demi-cercle", "Figures planes", "   ╭────╮\n   │ r  │\n   └────┘", listOf("Rayon r"), "Aire = πr² ÷ 2 · Périmètre = πr + 2r", "La moitié d'un cercle, diamètre compris dans le périmètre."),
    ShapeDef("equilateral", "Triangle équilatéral", "Figures planes", "      /\\\n     /  \\ a\n    /____\\", listOf("Côté a"), "Aire = a²√3 ÷ 4 · Hauteur = a√3 ÷ 2", "Trois côtés égaux, trois angles de 60°."),
    ShapeDef("isocele", "Triangle isocèle", "Figures planes", "      /\\\n   c /  \\ c\n    /____\\\n      b", listOf("Base b", "Côté égal c"), "Hauteur = √(c² − (b/2)²) · Aire = b × hauteur ÷ 2", "Deux côtés égaux, la hauteur coupe la base en deux."),
    ShapeDef("demisphere", "Demi-sphère", "Solides", "   ╭────╮\n   │ r  │\n   └────┘", listOf("Rayon r"), "Volume = 2/3 πr³ · Surface courbe = 2πr²", "La moitié d'une sphère, comme un bol plein."),
    ShapeDef("tube", "Tube (cylindre creux)", "Solides", "    ╭───╮\n   │ ╭─╮ │ h\n   │ ╰─╯ │", listOf("Rayon extérieur R", "Rayon intérieur r", "Hauteur h"), "Volume = π(R² − r²) × h", "Un tuyau : le cylindre extérieur moins le vide intérieur."),
    ShapeDef("pyramiderect", "Pyramide (base rectangulaire)", "Solides", "      /\\\n     /  \\ h\n    /____\\\n     a × b", listOf("Longueur de base a", "Largeur de base b", "Hauteur h"), "Volume = a × b × h ÷ 3", "Base rectangle, sommet centré."),
    ShapeDef("octaedre", "Octaèdre régulier", "Solides", "      /\\\n     /  \\ a\n     \\  /\n      \\/", listOf("Arête a"), "Volume = a³√2 ÷ 3 · Surface = 2√3 a²", "8 faces triangulaires égales, comme deux pyramides collées."),
    ShapeDef("cote_manquant", "Côté manquant (Pythagore)", "Triangles & angles", "   |\\\n a | \\ c\n   |__\\", listOf("Hypoténuse c", "Côté connu a"), "Autre côté = √(c² − a²)", "Triangle rectangle : on connaît l'hypoténuse et un côté."),
    ShapeDef("angle_manquant", "Angle manquant d'un triangle", "Triangles & angles", "   α + β + γ = 180°", listOf("Angle 1 (degrés)", "Angle 2 (degrés)"), "Angle 3 = 180° − angle 1 − angle 2", "La somme des angles d'un triangle vaut toujours 180°."),
    ShapeDef("aire_coord", "Aire d'un triangle (coordonnées)", "Coordonnées", "  A●\n  | ╲\n  C●─●B", listOf("x de A", "y de A", "x de B", "y de B", "x de C", "y de C"), "Aire = |xA(yB−yC) + xB(yC−yA) + xC(yA−yB)| ÷ 2", "Formule du lacet (shoelace) avec les trois sommets."),
    ShapeDef("barycentre", "Centre d'un triangle (barycentre)", "Coordonnées", "      A\n     / \\ \n    / G \\ \n   B─────C", listOf("x de A", "y de A", "x de B", "y de B", "x de C", "y de C"), "G = ((xA+xB+xC)/3 ; (yA+yB+yC)/3)", "Le point d'équilibre du triangle."),
    ShapeDef("rayon_aire", "Rayon depuis l'aire d'un cercle", "Calculs inverses", "   Aire → r", listOf("Aire du cercle"), "r = √(Aire ÷ π)", "Retrouver le rayon quand on connaît l'aire."),
    ShapeDef("rayon_circ", "Rayon depuis la circonférence", "Calculs inverses", "   Tour → r", listOf("Circonférence"), "r = Circonférence ÷ (2π)", "Retrouver le rayon quand on connaît le tour du cercle."),
    ShapeDef("cote_carre", "Côté d'un carré (aire ou diagonale)", "Calculs inverses", "   ┌────┐\n   │ ╲  │\n   └────┘", listOf("Aire du carré (0 si inconnue)", "Diagonale (0 si inconnue)"), "Côté = √Aire ou Diagonale ÷ √2", "Remplis une seule des deux valeurs, laisse l'autre à 0.")
)

/** Fiches théorèmes et repères, à lire sans calcul. */
data class TheoremDef(val id: String, val title: String, val statement: String, val example: String)
val THEOREMS = listOf(
    TheoremDef("pythagore", "Théorème de Pythagore", "Dans un triangle rectangle, le carré de l'hypoténuse égale la somme des carrés des deux autres côtés : c² = a² + b².", "3² + 4² = 9 + 16 = 25, donc l'hypoténuse vaut 5."),
    TheoremDef("thales", "Théorème de Thalès", "Une droite parallèle à un côté d'un triangle y découpe des segments proportionnels.", "Si on coupe un triangle à mi-hauteur parallèlement à la base, le petit triangle a des côtés moitié des grands."),
    TheoremDef("angles_triangle", "Somme des angles", "La somme des angles d'un triangle vaut toujours 180°. Celle d'un quadrilatère vaut 360°.", "90° + 60° + 30° = 180° : c'est un triangle rectangle."),
    TheoremDef("aire_triangle", "Aire d'un triangle", "Aire = base × hauteur ÷ 2, quelle que soit la forme du triangle.", "Base 10, hauteur 4 : aire = 10 × 4 ÷ 2 = 20."),
    TheoremDef("cercle", "Le nombre π", "π ≈ 3,14159 relie le tour d'un cercle à son diamètre : circonférence = π × diamètre, aire = π × rayon².", "Rayon 1 : aire ≈ 3,14159, tour ≈ 6,28318."),
    TheoremDef("trigo", "Sinus, cosinus, tangente", "Dans un triangle rectangle : sin = opposé/hypoténuse, cos = adjacent/hypoténuse, tan = opposé/adjacent. « SOH CAH TOA ».", "Angle 30°, hypoténuse 10 : côté opposé = 10 × sin 30° = 5."),
    TheoremDef("paralleles", "Angles et parallèles", "Deux droites parallèles coupées par une sécante forment des angles alternes-internes égaux.", "C'est ce qui permet de retrouver un angle manquant sans mesurer."),
    TheoremDef("milieux", "Théorème des milieux", "Le segment qui joint les milieux de deux côtés d'un triangle est parallèle au troisième côté et mesure sa moitié.", "Base 12 : le segment des milieux mesure 6."),
    TheoremDef("euler", "Formule d'Euler (solides)", "Pour un polyèdre convexe : sommets − arêtes + faces = 2.", "Cube : 8 sommets − 12 arêtes + 6 faces = 2."),
    TheoremDef("similitude", "Agrandissement et aires", "Si on multiplie les longueurs par k, les aires sont multipliées par k² et les volumes par k³.", "Doubler le côté d'un carré multiplie son aire par 4."),
    TheoremDef("diagonales", "Diagonales d'un polygone", "Un polygone à n côtés possède n(n − 3) ÷ 2 diagonales.", "Hexagone : 6 × 3 ÷ 2 = 9 diagonales."),
    TheoremDef("angle_inscrit", "Angle inscrit", "Un angle inscrit dans un cercle mesure la moitié de l'angle au centre qui intercepte le même arc.", "Angle au centre 80° : l'angle inscrit correspondant vaut 40°.")
)

/** Calcul pur, testable hors Android. Retourne les lignes de résultat ou une ligne ⚠. */
fun geometryCalc(id: String, v: List<Double>): List<String> {
    val pi = Math.PI
    fun pos(vararg xs: Double): Boolean = xs.all { it > 0 }
    fun line(label: String, value: Double, unit: String = "") = "$label : ${fmtNum(value)} $unit".trim()
    return when (id) {
        "carre" -> if (!pos(v[0])) err() else listOf(line("Aire", v[0] * v[0], "u²"), line("Périmètre", 4 * v[0], "u"), line("Diagonale", v[0] * Math.sqrt(2.0), "u"))
        "rectangle" -> if (!pos(v[0], v[1])) err() else listOf(line("Aire", v[0] * v[1], "u²"), line("Périmètre", 2 * (v[0] + v[1]), "u"), line("Diagonale", Math.hypot(v[0], v[1]), "u"))
        "cercle" -> if (!pos(v[0])) err() else listOf(line("Aire", pi * v[0] * v[0], "u²"), line("Circonférence", 2 * pi * v[0], "u"), line("Diamètre", 2 * v[0], "u"))
        "triangle3" -> {
            val (a, b, c) = Triple(v[0], v[1], v[2])
            if (!pos(a, b, c)) err()
            else if (a + b <= c || a + c <= b || b + c <= a) listOf("⚠ Ces longueurs ne forment pas un triangle.")
            else {
                val s = (a + b + c) / 2
                val type = when {
                    a == b && b == c -> "équilatéral"
                    a * a + b * b == c * c || a * a + c * c == b * b || b * b + c * c == a * a -> "rectangle"
                    a == b || b == c || a == c -> "isocèle"
                    else -> "quelconque"
                }
                listOf(line("Aire (Héron)", Math.sqrt(s * (s - a) * (s - b) * (s - c)), "u²"), line("Périmètre", a + b + c, "u"), "Type : triangle $type")
            }
        }
        "trianglebh" -> if (!pos(v[0], v[1])) err() else listOf(line("Aire", v[0] * v[1] / 2, "u²"))
        "trapeze" -> if (!pos(v[0], v[1], v[2])) err() else listOf(line("Aire", (v[0] + v[1]) / 2 * v[2], "u²"), "Périmètre : il manque les côtés obliques")
        "parallelogramme" -> if (!pos(v[0], v[1], v[2])) err() else listOf(line("Aire", v[0] * v[1], "u²"), line("Périmètre", 2 * (v[0] + v[2]), "u"))
        "losange" -> if (!pos(v[0], v[1])) err() else {
            val side = Math.hypot(v[0] / 2, v[1] / 2)
            listOf(line("Aire", v[0] * v[1] / 2, "u²"), line("Côté", side, "u"), line("Périmètre", 4 * side, "u"))
        }
        "polygone" -> {
            val n = v[0]
            if (n < 3 || n != Math.floor(n) || !pos(v[1])) listOf("⚠ Il faut un nombre entier de côtés ≥ 3 et un côté positif.")
            else listOf(
                line("Périmètre", n * v[1], "u"),
                line("Aire", n * v[1] * v[1] / (4 * Math.tan(pi / n)), "u²"),
                line("Angle intérieur", (n - 2) * 180 / n, "°"),
                line("Apothème", v[1] / (2 * Math.tan(pi / n)), "u")
            )
        }
        "ellipse" -> if (!pos(v[0], v[1])) err() else listOf(line("Aire", pi * v[0] * v[1], "u²"))
        "secteur" -> if (!pos(v[0]) || v[1] <= 0 || v[1] > 360) listOf("⚠ Rayon positif et angle entre 0 et 360°.")
            else listOf(line("Aire du secteur", pi * v[0] * v[0] * v[1] / 360, "u²"), line("Longueur de l'arc", 2 * pi * v[0] * v[1] / 360, "u"))
        "anneau" -> if (!pos(v[0], v[1]) || v[0] <= v[1]) listOf("⚠ Le rayon extérieur doit dépasser le rayon intérieur.")
            else listOf(line("Aire", pi * (v[0] * v[0] - v[1] * v[1]), "u²"), line("Largeur de l'anneau", v[0] - v[1], "u"))
        "cube" -> if (!pos(v[0])) err() else listOf(line("Volume", v[0] * v[0] * v[0], "u³"), line("Surface totale", 6 * v[0] * v[0], "u²"), line("Diagonale", v[0] * Math.sqrt(3.0), "u"))
        "pave" -> if (!pos(v[0], v[1], v[2])) err() else listOf(line("Volume", v[0] * v[1] * v[2], "u³"), line("Surface totale", 2 * (v[0] * v[1] + v[0] * v[2] + v[1] * v[2]), "u²"), line("Diagonale", Math.sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2]), "u"))
        "cylindre" -> if (!pos(v[0], v[1])) err() else listOf(line("Volume", pi * v[0] * v[0] * v[1], "u³"), line("Surface totale", 2 * pi * v[0] * (v[0] + v[1]), "u²"), line("Surface latérale", 2 * pi * v[0] * v[1], "u²"))
        "sphere" -> if (!pos(v[0])) err() else listOf(line("Volume", 4.0 / 3 * pi * v[0] * v[0] * v[0], "u³"), line("Surface", 4 * pi * v[0] * v[0], "u²"), line("Diamètre", 2 * v[0], "u"))
        "cone" -> if (!pos(v[0], v[1])) err() else {
            val g = Math.hypot(v[0], v[1])
            listOf(line("Volume", pi * v[0] * v[0] * v[1] / 3, "u³"), line("Génératrice", g, "u"), line("Surface totale", pi * v[0] * (v[0] + g), "u²"))
        }
        "pyramide" -> if (!pos(v[0], v[1])) err() else listOf(line("Volume", v[0] * v[0] * v[1] / 3, "u³"), line("Aire de base", v[0] * v[0], "u²"))
        "prisme" -> if (!pos(v[0], v[1], v[2])) err() else listOf(line("Volume", v[0] * v[1] / 2 * v[2], "u³"), line("Aire du triangle", v[0] * v[1] / 2, "u²"))
        "tetraedre" -> if (!pos(v[0])) err() else listOf(line("Volume", v[0] * v[0] * v[0] / (6 * Math.sqrt(2.0)), "u³"), line("Surface totale", Math.sqrt(3.0) * v[0] * v[0], "u²"))
        "tore" -> if (!pos(v[0], v[1]) || v[0] <= v[1]) listOf("⚠ Le grand rayon doit dépasser le petit rayon.")
            else listOf(line("Volume", 2 * pi * pi * v[0] * v[1] * v[1], "u³"), line("Surface", 4 * pi * pi * v[0] * v[1], "u²"))
        "pythagore" -> if (!pos(v[0], v[1])) err() else {
            val c = Math.hypot(v[0], v[1])
            listOf(line("Hypoténuse", c, "u"), line("Aire du triangle", v[0] * v[1] / 2, "u²"),
                line("Angle opposé à a", Math.toDegrees(Math.asin(v[0] / c)), "°"),
                line("Angle opposé à b", Math.toDegrees(Math.asin(v[1] / c)), "°"))
        }
        "trigo" -> {
            if (v[0] <= 0 || v[0] >= 90 || !pos(v[1])) listOf("⚠ Angle entre 0 et 90° et hypoténuse positive.")
            else {
                val rad = Math.toRadians(v[0])
                listOf(line("Côté opposé", v[1] * Math.sin(rad), "u"), line("Côté adjacent", v[1] * Math.cos(rad), "u"),
                    "sin θ = ${fmtNum(Math.sin(rad))} · cos θ = ${fmtNum(Math.cos(rad))} · tan θ = ${fmtNum(Math.tan(rad))}")
            }
        }
        "angles" -> {
            val n = v[0]
            if (n < 3 || n != Math.floor(n)) listOf("⚠ Nombre entier de côtés ≥ 3.")
            else listOf(line("Somme des angles intérieurs", (n - 2) * 180, "°"), line("Chaque angle (régulier)", (n - 2) * 180 / n, "°"), line("Nombre de diagonales", n * (n - 3) / 2))
        }
        "degres" -> listOf(line("Radians", v[0] * pi / 180, "rad"), "Repères : 90° = π/2 · 180° = π · 360° = 2π")
        "distance" -> listOf(line("Distance AB", Math.hypot(v[2] - v[0], v[3] - v[1]), "u"))
        "milieu" -> listOf("Milieu M : (${fmtNum((v[0] + v[2]) / 2)} ; ${fmtNum((v[1] + v[3]) / 2)})")
        "pente" -> if (v[2] == v[0]) listOf("⚠ Droite verticale : pente infinie.")
            else {
                val slope = (v[3] - v[1]) / (v[2] - v[0])
                listOf(line("Pente", slope), line("Angle avec l'horizontale", Math.toDegrees(Math.atan(slope)), "°"))
            }
        "demicercle" -> if (!pos(v[0])) err() else listOf(line("Aire", pi * v[0] * v[0] / 2, "u²"), line("Périmètre (arc + diamètre)", pi * v[0] + 2 * v[0], "u"), line("Longueur de l'arc", pi * v[0], "u"))
        "equilateral" -> if (!pos(v[0])) err() else listOf(line("Aire", v[0] * v[0] * Math.sqrt(3.0) / 4, "u²"), line("Hauteur", v[0] * Math.sqrt(3.0) / 2, "u"), line("Périmètre", 3 * v[0], "u"))
        "isocele" -> if (!pos(v[0], v[1]) || v[1] <= v[0] / 2) listOf("⚠ Le côté égal doit dépasser la moitié de la base.")
            else {
                val h = Math.sqrt(v[1] * v[1] - v[0] * v[0] / 4)
                listOf(line("Hauteur", h, "u"), line("Aire", v[0] * h / 2, "u²"), line("Périmètre", v[0] + 2 * v[1], "u"))
            }
        "demisphere" -> if (!pos(v[0])) err() else listOf(line("Volume", 2.0 / 3 * pi * v[0] * v[0] * v[0], "u³"), line("Surface courbe", 2 * pi * v[0] * v[0], "u²"), line("Surface totale (avec le disque)", 3 * pi * v[0] * v[0], "u²"))
        "tube" -> if (!pos(v[0], v[1], v[2]) || v[0] <= v[1]) listOf("⚠ Le rayon extérieur doit dépasser le rayon intérieur.")
            else listOf(line("Volume de matière", pi * (v[0] * v[0] - v[1] * v[1]) * v[2], "u³"), line("Épaisseur", v[0] - v[1], "u"))
        "pyramiderect" -> if (!pos(v[0], v[1], v[2])) err() else listOf(line("Volume", v[0] * v[1] * v[2] / 3, "u³"), line("Aire de base", v[0] * v[1], "u²"))
        "octaedre" -> if (!pos(v[0])) err() else listOf(line("Volume", v[0] * v[0] * v[0] * Math.sqrt(2.0) / 3, "u³"), line("Surface totale", 2 * Math.sqrt(3.0) * v[0] * v[0], "u²"))
        "cote_manquant" -> if (!pos(v[0], v[1]) || v[1] >= v[0]) listOf("⚠ Le côté connu doit être plus petit que l'hypoténuse.")
            else listOf(line("Autre côté", Math.sqrt(v[0] * v[0] - v[1] * v[1]), "u"))
        "angle_manquant" -> if (v[0] <= 0 || v[1] <= 0 || v[0] + v[1] >= 180) listOf("⚠ Deux angles positifs dont la somme reste sous 180°.")
            else listOf(line("Angle manquant", 180 - v[0] - v[1], "°"))
        "aire_coord" -> {
            val area = kotlin.math.abs(v[0] * (v[3] - v[5]) + v[2] * (v[5] - v[1]) + v[4] * (v[1] - v[3])) / 2
            if (area == 0.0) listOf("⚠ Ces trois points sont alignés : aire nulle.")
            else listOf(line("Aire du triangle", area, "u²"))
        }
        "barycentre" -> listOf("Centre G : (${fmtNum((v[0] + v[2] + v[4]) / 3)} ; ${fmtNum((v[1] + v[3] + v[5]) / 3)})")
        "rayon_aire" -> if (!pos(v[0])) err() else {
            val r = Math.sqrt(v[0] / pi)
            listOf(line("Rayon", r, "u"), line("Diamètre", 2 * r, "u"), line("Circonférence", 2 * pi * r, "u"))
        }
        "rayon_circ" -> if (!pos(v[0])) err() else {
            val r = v[0] / (2 * pi)
            listOf(line("Rayon", r, "u"), line("Diamètre", 2 * r, "u"), line("Aire", pi * r * r, "u²"))
        }
        "cote_carre" -> when {
            v[0] > 0 && v[1] <= 0 -> listOf(line("Côté", Math.sqrt(v[0]), "u"), line("Périmètre", 4 * Math.sqrt(v[0]), "u"))
            v[1] > 0 && v[0] <= 0 -> listOf(line("Côté", v[1] / Math.sqrt(2.0), "u"), line("Aire", v[1] * v[1] / 2, "u²"))
            else -> listOf("⚠ Remplis une seule valeur : l'aire ou la diagonale, l'autre à 0.")
        }
        else -> listOf("⚠ Figure inconnue.")
    }
}

private fun err() = listOf("⚠ Les dimensions doivent être positives.")

class MainActivity : LeafBase() {
    override val prefsName = "leafgeometry"
    override val appTitle = "LeafGeometrie"
    override val versionLabel = "version 0.3.0"
    override val defaultAccent = Color.rgb(251, 191, 36)

    private var filter = "Tout"
    private var query = ""
    private var unit = "cm"
    private var shownCount = 24
    private var quizStreak = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        unit = prefs.getString("ui_unit", "cm") ?: "cm"
        showHome()
    }

    private fun favorites(): MutableSet<String> = stringListPref("favorites_v2").toMutableSet()
    private fun recents(): MutableList<String> = stringListPref("recents_v2")
    private fun history(): MutableList<String> {
        val current = stringListPref("history_v2")
        val legacy = legacyHistory().filter { it !in current }
        return (current + legacy).toMutableList()
    }

    private fun showHome() {
        backAction = null
        screen("Figures, formules et calculs pas à pas — tout est visible dès l'entrée. Distinct de LeafMath : ici, seulement les formes.") {
            addView(card {
                addView(tv("📐 ${SHAPES.size} figures et outils · ${THEOREMS.size} fiches théorèmes · ${history().size} calcul(s) en historique · ${favorites().size} favori(s)", 15f, true))
                val row = LinearLayout(this@MainActivity).apply { orientation = LinearLayout.HORIZONTAL }
                row.addView(btn("🎲 Figure au hasard", true) { openShape(SHAPES.random()) })
                row.addView(btn("🧠 Quiz formules") { showQuiz() })
                addView(row)
                val row2 = LinearLayout(this@MainActivity).apply { orientation = LinearLayout.HORIZONTAL }
                row2.addView(btn("🔢 Quiz calcul rapide") { showCalcQuiz() })
                row2.addView(btn("📜 Théorème au hasard") { openTheorem(THEOREMS.random()) })
                addView(row2)
                val best = prefs.getInt("quiz_best_streak", 0)
                if (best > 0) addView(tv("🔥 Meilleure série au quiz : $best · score total ${prefs.getInt("quiz_score", 0)} / ${prefs.getInt("quiz_total", 0)}", 12f, false, muted))
                addView(tv("Unité de travail", 13f, false, muted))
                addView(chipRow(listOf("mm", "cm", "m", "km"), unit) {
                    unit = it; prefs.edit().putString("ui_unit", it).apply(); showHome()
                })
            })
            val search = input("🔎 Rechercher une figure ou une formule…", query)
            addView(search)
            val cats = listOf("Tout", "⭐ Favoris", "🕘 Récents") + SHAPES.map { it.category }.distinct()
            addView(chipRow(cats, filter) { filter = it; shownCount = 24; showHome() })
            val listBox = LinearLayout(this@MainActivity).apply { orientation = LinearLayout.VERTICAL }
            addView(listBox)
            fun refresh() {
                listBox.removeAllViews()
                var items = when (filter) {
                    "Tout" -> SHAPES
                    "⭐ Favoris" -> SHAPES.filter { it.id in favorites() }
                    "🕘 Récents" -> recents().mapNotNull { id -> SHAPES.firstOrNull { it.id == id } }
                    else -> SHAPES.filter { it.category == filter }
                }
                if (query.isNotBlank()) {
                    items = items.filter { matchesQuery(it.name + " " + it.formula + " " + it.category + " " + it.note, query) }
                }
                if (items.isEmpty()) listBox.addView(tv("Aucune figure ici. Essaie une autre catégorie ou la recherche.", 14f, false, muted))
                items.take(shownCount).forEach { shape -> listBox.addView(shapeCard(shape)) }
                if (items.size > shownCount) {
                    listBox.addView(wideBtn("⬇ Afficher plus (${items.size - shownCount} restantes)", true) {
                        shownCount += 24; refresh()
                    })
                }
            }
            onTextChangedDebounced(search) { query = it; shownCount = 24; refresh() }
            refresh()
            section(this, "📜 THÉORÈMES & REPÈRES (${THEOREMS.size} fiches)")
            addView(card {
                THEOREMS.forEach { theorem ->
                    addView(wideBtn("📜 ${theorem.title}") { openTheorem(theorem) })
                }
            })
            section(this, "🕘 HISTORIQUE DES CALCULS")
            val histSearch = input("🔎 Rechercher dans l'historique…")
            addView(histSearch)
            val histBox = LinearLayout(this@MainActivity).apply { orientation = LinearLayout.VERTICAL }
            addView(histBox)
            fun refreshHistory(q: String) {
                histBox.removeAllViews()
                val hist = history().filter { matchesQuery(it, q) }
                if (hist.isEmpty()) histBox.addView(tv("Aucun calcul correspondant. Ouvre une figure et lance un calcul.", 14f, false, muted))
                hist.take(30).forEach { entry ->
                    histBox.addView(card {
                        addView(tv(entry, 13f))
                        val row = LinearLayout(this@MainActivity).apply { orientation = LinearLayout.HORIZONTAL }
                        row.addView(btn("Copier") { copyText(entry) })
                        row.addView(btn("🗑 Retirer") {
                            val updated = history(); updated.remove(entry)
                            saveStringListPref("history_v2", updated)
                            prefs.edit().remove("history").apply()
                            refreshHistory(q)
                        })
                        addView(row)
                    })
                }
                if (hist.size > 30) histBox.addView(tv("… et ${hist.size - 30} autres : affine avec la recherche.", 12f, false, muted))
            }
            onTextChangedDebounced(histSearch) { refreshHistory(it) }
            refreshHistory("")
            addView(card {
                val hist = history()
                val row = LinearLayout(this@MainActivity).apply { orientation = LinearLayout.HORIZONTAL }
                row.addView(btn("⬇ Exporter JSON") { exportJson("LeafGeometrie-sauvegarde.json", exportData()) })
                row.addView(btn("⬆ Importer JSON") { importJson { text -> importData(text) } })
                if (hist.isNotEmpty()) row.addView(btn("Effacer l'historique") {
                    confirm("Effacer l'historique ?", "Tes calculs enregistrés seront retirés. Les figures et formules restent.") {
                        prefs.edit().remove("history_v2").remove("history").apply(); showHome()
                    }
                })
                addView(row)
            })
            settingsBlock(this) { showHome() }
        }
    }

    private fun shapeCard(shape: ShapeDef): View = card {
        val fav = shape.id in favorites()
        addView(tv(shape.category + if (fav) "  ⭐" else "", 12f, true, accent))
        addView(tv(shape.name, 17f, true))
        addView(tv(shape.formula, 13f, false, muted))
        val row = LinearLayout(this@MainActivity).apply { orientation = LinearLayout.HORIZONTAL }
        row.addView(btn("Calculer", true) { openShape(shape) })
        row.addView(btn(if (fav) "⭐ Retirer" else "☆ Favori") {
            val favs = favorites()
            if (shape.id in favs) favs.remove(shape.id) else favs.add(shape.id)
            saveStringListPref("favorites_v2", favs.toList()); showHome()
        })
        addView(row)
    }

    private fun openShape(shape: ShapeDef) {
        val rec = recents(); rec.remove(shape.id); rec.add(0, shape.id)
        saveStringListPref("recents_v2", rec.take(20))
        backAction = { showHome() }
        screen(shape.category) {
            addView(wideBtn("← Retour aux figures") { showHome() })
            addView(card {
                addView(tv(shape.name, 24f, true))
                addView(tv(shape.schema, 16f, true, accent).apply { typeface = Typeface.MONOSPACE })
                addView(tv("Formule : ${shape.formula}", 15f, true))
                addView(tv(shape.note, 13f, false, muted))
            })
            val defaults = listOf("5", "3", "4", "2", "1", "6")
            val fields = shape.fields.mapIndexed { index, label ->
                val field = input("$label (en $unit)", defaults.getOrElse(index) { "2" }, numeric = true)
                addView(field); field
            }
            val resultBox = LinearLayout(this@MainActivity).apply { orientation = LinearLayout.VERTICAL }
            addView(wideBtn("📐 Calculer pas à pas", true) {
                val values = fields.map { parseNum(it.text.toString()) }
                resultBox.removeAllViews()
                if (values.any { it == null }) {
                    resultBox.addView(card { addView(tv("⚠ Vérifie les dimensions : nombres uniquement, virgule ou point acceptés.", 15f, true)) })
                    return@wideBtn
                }
                val nums = values.filterNotNull()
                val lines = geometryCalc(shape.id, nums).map { it.replace(" u²", " $unit²").replace(" u³", " $unit³").replace(" u", " $unit") }
                val ok = lines.none { it.startsWith("⚠") }
                resultBox.addView(card {
                    addView(tv("Pas à pas", 13f, true, accent))
                    addView(tv("1. Formule : ${shape.formula}", 14f))
                    addView(tv("2. Valeurs : " + shape.fields.zip(nums).joinToString(" · ") { (label, value) -> "$label = ${fmtNum(value)} $unit" }, 14f))
                    addView(tv("3. Résultat :", 14f, true))
                    lines.forEach { addView(tv(it, 17f, true, if (ok) accent else ink)) }
                })
                if (ok) {
                    val record = shape.name + " | " + nums.joinToString(", ") { fmtNum(it) } + " $unit → " + lines.joinToString(" · ")
                    val hist = history(); hist.remove(record); hist.add(0, record)
                    saveStringListPref("history_v2", hist.take(100))
                    val row = LinearLayout(this@MainActivity).apply { orientation = LinearLayout.HORIZONTAL }
                    row.addView(btn("Copier le résultat") { copyText(record) })
                    row.addView(btn("Partager") { shareText(shape.name, record) })
                    resultBox.addView(row)
                }
            })
            addView(resultBox)
            addView(tv("Le résultat se met à jour pendant que tu écris. Le bouton enregistre le calcul dans l'historique.", 12f, false, muted))
            fields.forEach { field ->
                onTextChangedDebounced(field, 250) {
                    // Calcul en direct, sans écrire dans l'historique à chaque frappe.
                    val values = fields.map { parseNum(it.text.toString()) }
                    if (values.none { it == null }) {
                        val nums = values.filterNotNull()
                        val lines = try { geometryCalc(shape.id, nums) } catch (_: Exception) { emptyList() }
                        if (lines.isNotEmpty() && lines.none { it.startsWith("⚠") }) {
                            resultBox.removeAllViews()
                            resultBox.addView(card {
                                addView(tv("Résultat en direct", 13f, true, accent))
                                lines.map { it.replace(" u²", " $unit²").replace(" u³", " $unit³").replace(" u", " $unit") }
                                    .forEach { addView(tv(it, 16f, true, accent)) }
                            })
                        }
                    }
                }
            }
            val same = SHAPES.filter { it.category == shape.category && it.id != shape.id }.take(4)
            section(this, "DANS LA MÊME FAMILLE")
            same.forEach { addView(shapeCard(it)) }
        }
    }

    private fun showQuiz() {
        backAction = { showHome() }
        val shape = SHAPES.random()
        val wrong = SHAPES.filter { it.id != shape.id }.shuffled().take(2).map { it.formula }
        val options = (wrong + shape.formula).shuffled()
        screen("Quiz formules") {
            addView(wideBtn("← Retour") { showHome() })
            addView(card {
                addView(tv(shape.schema, 16f, true, accent).apply { typeface = Typeface.MONOSPACE })
                addView(tv("Quelle est la formule de : ${shape.name} ?", 19f, true))
            })
            val answer = LinearLayout(this@MainActivity).apply { orientation = LinearLayout.VERTICAL }
            options.forEach { option ->
                addView(wideBtn(option) {
                    answer.removeAllViews()
                    val good = option == shape.formula
                    if (good) quizStreak++ else quizStreak = 0
                    if (quizStreak > prefs.getInt("quiz_best_streak", 0))
                        prefs.edit().putInt("quiz_best_streak", quizStreak).apply()
                    val score = prefs.getInt("quiz_score", 0) + if (good) 1 else 0
                    val total = prefs.getInt("quiz_total", 0) + 1
                    prefs.edit().putInt("quiz_score", score).putInt("quiz_total", total).apply()
                    answer.addView(card {
                        addView(tv(if (good) "✅ Bravo !" else "❌ La bonne formule : ${shape.formula}", 16f, true, accent))
                        addView(tv("Score total : $score / $total · série : $quizStreak 🔥", 13f, true))
                    })
                    answer.addView(wideBtn("Question suivante", true) { showQuiz() })
                    answer.addView(wideBtn("Ouvrir ${shape.name}") { openShape(shape) })
                })
            }
            addView(answer)
        }
    }

    private fun showCalcQuiz() {
        backAction = { showHome() }
        val kind = (0..3).random()
        val a = (2..12).random(); val b = (2..12).random()
        val (question, answer) = when (kind) {
            0 -> "Aire d'un carré de côté $a ?" to (a * a).toDouble()
            1 -> "Aire d'un rectangle $a × $b ?" to (a * b).toDouble()
            2 -> "Hypoténuse d'un triangle rectangle de côtés ${a * 3} et ${a * 4} ?" to (a * 5).toDouble()
            else -> "Périmètre d'un carré de côté $a ?" to (4 * a).toDouble()
        }
        val wrong = listOf(answer + a, answer - b, answer * 2).filter { it > 0 && it != answer }.distinct().take(2)
        val options = (wrong + answer).shuffled()
        screen("Quiz calcul rapide") {
            addView(wideBtn("← Retour") { showHome() })
            addView(card { addView(tv("🔢 $question", 20f, true)) })
            val answerBox = LinearLayout(this@MainActivity).apply { orientation = LinearLayout.VERTICAL }
            options.forEach { option ->
                addView(wideBtn(fmtNum(option)) {
                    val good = option == answer
                    if (good) quizStreak++ else quizStreak = 0
                    if (quizStreak > prefs.getInt("quiz_best_streak", 0))
                        prefs.edit().putInt("quiz_best_streak", quizStreak).apply()
                    val score = prefs.getInt("quiz_score", 0) + if (good) 1 else 0
                    val total = prefs.getInt("quiz_total", 0) + 1
                    prefs.edit().putInt("quiz_score", score).putInt("quiz_total", total).apply()
                    answerBox.removeAllViews()
                    answerBox.addView(card {
                        addView(tv(if (good) "✅ Bravo !" else "❌ La bonne réponse : ${fmtNum(answer)}", 16f, true, accent))
                        addView(tv("Score total : $score / $total · série : $quizStreak 🔥", 13f, true))
                    })
                    answerBox.addView(wideBtn("Question suivante", true) { showCalcQuiz() })
                })
            }
            addView(answerBox)
        }
    }

    private fun openTheorem(theorem: TheoremDef) {
        backAction = { showHome() }
        screen("Fiche théorème") {
            addView(wideBtn("← Retour aux figures") { showHome() })
            addView(card {
                addView(tv("📜 ${theorem.title}", 23f, true))
                addView(tv(theorem.statement, 16f))
                addView(tv("Exemple", 13f, true, accent))
                addView(tv(theorem.example, 15f, false, muted))
            })
            val row = LinearLayout(this@MainActivity).apply { orientation = LinearLayout.HORIZONTAL }
            row.addView(btn("🎲 Un autre théorème", true) { openTheorem(THEOREMS.random()) })
            row.addView(btn("Partager") { shareText(theorem.title, theorem.title + "\n\n" + theorem.statement + "\nExemple : " + theorem.example) })
            row.addView(btn("Copier") { copyText(theorem.title + " : " + theorem.statement) })
            addView(row)
            section(this, "TOUTES LES FICHES")
            THEOREMS.filter { it.id != theorem.id }.forEach { other ->
                addView(wideBtn("📜 ${other.title}") { openTheorem(other) })
            }
        }
    }

    private fun exportData(): String {
        val root = JSONObject()
        root.put("app", "LeafGeometry").put("version", 3)
        root.put("history", JSONArray(history()))
        root.put("favorites", JSONArray(favorites().toList()))
        root.put("unit", unit)
        root.put("quiz_score", prefs.getInt("quiz_score", 0))
        root.put("quiz_total", prefs.getInt("quiz_total", 0))
        root.put("quiz_best_streak", prefs.getInt("quiz_best_streak", 0))
        return root.toString(2)
    }

    private fun importData(text: String) {
        try {
            val root = JSONObject(text.trim())
            val hist = history()
            val imported = root.optJSONArray("history") ?: JSONArray()
            var added = 0
            for (i in 0 until imported.length()) {
                val entry = imported.optString(i)
                if (entry.isNotBlank() && entry !in hist) { hist.add(entry); added++ }
            }
            saveStringListPref("history_v2", hist.take(100))
            val favs = favorites()
            val importedFavs = root.optJSONArray("favorites") ?: JSONArray()
            for (i in 0 until importedFavs.length()) favs.add(importedFavs.optString(i))
            saveStringListPref("favorites_v2", favs.toList())
            val best = root.optInt("quiz_best_streak", 0)
            if (best > prefs.getInt("quiz_best_streak", 0))
                prefs.edit().putInt("quiz_best_streak", best).apply()
            toast("$added calcul(s) importé(s), sans écraser ton historique.")
            showHome()
        } catch (_: Exception) { toast("Fichier JSON non reconnu pour LeafGeometrie.") }
    }
}
