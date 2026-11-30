package com.branrulz.recipebox

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.branrulz.recipebox.data.Recipe
import com.branrulz.recipebox.data.RecipeJson
import com.branrulz.recipebox.data.RecipeRepository
import com.branrulz.recipebox.nfc.NfcTrade
import com.branrulz.recipebox.ui.CardScreen
import com.branrulz.recipebox.ui.EditScreen
import com.branrulz.recipebox.ui.HomeScreen
import com.branrulz.recipebox.ui.ReceiveSheet
import com.branrulz.recipebox.ui.RecipeBoxTheme
import com.branrulz.recipebox.ui.SendSheet
import com.branrulz.recipebox.ui.Type
import java.io.File
import java.time.LocalDate

class MainActivity : ComponentActivity() {

    private val repo by lazy { RecipeRepository(File(filesDir, "recipes.json")) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { RecipeBoxTheme { App() } }
    }

    override fun onResume() {
        super.onResume()
        NfcTrade.onResume(this)
    }

    override fun onPause() {
        NfcTrade.onPause(this)
        super.onPause()
    }

    /** Which screen is showing: "home", "view:<id>" or "edit:<id>" ("edit:" for a new card). */
    @Composable
    private fun App() {
        val recipes by repo.recipes.collectAsStateWithLifecycle()
        val sendState by NfcTrade.sendState.collectAsStateWithLifecycle()
        val receiveState by NfcTrade.receiveState.collectAsStateWithLifecycle()

        var screen by rememberSaveable { mutableStateOf("home") }
        var sendingId by rememberSaveable { mutableStateOf<String?>(null) }
        var receiving by rememberSaveable { mutableStateOf(false) }
        var exportJson by remember { mutableStateOf<String?>(null) }
        var pendingImport by remember { mutableStateOf<List<Recipe>?>(null) }

        // NFC can be switched on/off in settings while we're away, so re-check on resume.
        var nfc by remember { mutableStateOf(NfcTrade.status(this)) }
        LifecycleResumeEffect(Unit) {
            nfc = NfcTrade.status(this@MainActivity)
            onPauseOrDispose { }
        }

        // ---------- Files ----------
        val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
            val json = exportJson
            exportJson = null
            if (uri != null && json != null) {
                runCatching { contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray()) } }
                    .onSuccess { toast("Saved.") }
                    .onFailure { toast("Couldn't save the file.") }
            }
        }
        fun export(fileName: String, list: List<Recipe>) {
            exportJson = RecipeJson.exportBox(list)
            exportLauncher.launch(fileName)
        }

        fun finishImport(incoming: List<Recipe>) {
            val result = repo.import(incoming)
            toast("Imported ${incoming.size} card${if (incoming.size == 1) "" else "s"}: ${result.added} new, ${result.updated} updated.")
        }
        val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
            if (uri == null) return@rememberLauncherForActivityResult
            try {
                val text = contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) } ?: return@rememberLauncherForActivityResult
                val incoming = RecipeJson.parseImport(text)
                if (repo.countExisting(incoming) > 0) pendingImport = incoming else finishImport(incoming)
            } catch (e: Exception) {
                toast("That file couldn't be imported. ${if (e is IllegalArgumentException) e.message else "It isn't a valid recipe file."}")
            }
        }

        // ---------- Screens ----------
        when {
            screen.startsWith("view:") -> {
                val recipe = repo.get(screen.removePrefix("view:"))
                if (recipe == null) {
                    screen = "home"
                } else {
                    CardScreen(
                        recipe = recipe,
                        onClose = { screen = "home" },
                        onEdit = { screen = "edit:${recipe.id}" },
                        onDelete = { repo.delete(recipe.id); screen = "home" },
                        onSend = {
                            sendingId = recipe.id
                            NfcTrade.startSending(this, recipe)
                        },
                        onExport = { export(slug(recipe.title) + ".json", listOf(recipe)) },
                    )
                }
            }
            screen.startsWith("edit:") -> {
                val existing = repo.get(screen.removePrefix("edit:"))
                EditScreen(
                    existing = existing,
                    onSave = { saved ->
                        repo.upsert(saved)
                        screen = "view:${saved.id}"
                    },
                    onCancel = { screen = if (existing != null) "view:${existing.id}" else "home" },
                )
            }
            else -> HomeScreen(
                recipes = recipes,
                onOpen = { screen = "view:${it.id}" },
                onNew = { screen = "edit:" },
                onReceive = {
                    receiving = true
                    NfcTrade.startReceiving(this)
                },
                onExportAll = {
                    if (recipes.isEmpty()) toast("There are no cards to export yet.")
                    else export("recipe-box-${LocalDate.now()}.json", recipes)
                },
                onImport = { importLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) },
            )
        }

        // ---------- Trading overlays ----------
        val sending = sendingId?.let { repo.get(it) }
        if (sending != null) {
            SendSheet(
                recipe = sending,
                state = sendState,
                nfc = nfc,
                onOpenNfcSettings = ::openNfcSettings,
                onDone = {
                    NfcTrade.stopSending(this)
                    sendingId = null
                },
            )
        }
        if (receiving) {
            val got = receiveState as? com.branrulz.recipebox.nfc.ReceiveState.Got
            ReceiveSheet(
                state = receiveState,
                nfc = nfc,
                duplicateOf = got?.let { repo.findByTitle(it.recipe.title) },
                onOpenNfcSettings = ::openNfcSettings,
                onAccept = { r ->
                    val saved = repo.addReceived(r)
                    NfcTrade.stopReceiving(this)
                    receiving = false
                    screen = "view:${saved.id}"
                },
                onDecline = { NfcTrade.receiveAnother(this) },
                onCancel = {
                    NfcTrade.stopReceiving(this)
                    receiving = false
                },
            )
        }

        pendingImport?.let { incoming ->
            val existing = repo.countExisting(incoming)
            AlertDialog(
                onDismissRequest = { pendingImport = null },
                title = { Text("Replace cards?", style = Type.title.copy(fontSize = 26.sp)) },
                text = { Text("This file has ${incoming.size} cards. $existing already in your box will be replaced with the imported version.", style = Type.body) },
                confirmButton = { TextButton(onClick = { pendingImport = null; finishImport(incoming) }) { Text("Import", style = Type.body) } },
                dismissButton = { TextButton(onClick = { pendingImport = null }) { Text("Cancel", style = Type.body) } },
            )
        }
    }

    private fun openNfcSettings() {
        runCatching { startActivity(Intent(Settings.ACTION_NFC_SETTINGS)) }
            .onFailure { startActivity(Intent(Settings.ACTION_WIRELESS_SETTINGS)) }
    }

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_LONG).show()

    private fun slug(s: String) = s.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-').ifEmpty { "recipe" }
}
