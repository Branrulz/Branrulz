package com.branrulz.recipebox

import android.content.ActivityNotFoundException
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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import androidx.core.content.IntentCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.branrulz.recipebox.data.Recipe
import com.branrulz.recipebox.data.RecipeJson
import com.branrulz.recipebox.data.RecipeRepository
import com.branrulz.recipebox.data.Profile
import com.branrulz.recipebox.data.Incoming
import com.branrulz.recipebox.data.PhotoStore
import com.branrulz.recipebox.ui.LocalPhotoLoader
import com.branrulz.recipebox.ui.MainTab
import com.branrulz.recipebox.ui.PhotoPicker
import androidx.activity.result.PickVisualMediaRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.branrulz.recipebox.ui.loader
import androidx.compose.runtime.CompositionLocalProvider
import com.branrulz.recipebox.sync.SyncClient
import com.branrulz.recipebox.sync.SyncManager
import com.branrulz.recipebox.sync.SyncStatus
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import com.branrulz.recipebox.data.Provenance
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import com.branrulz.recipebox.nfc.NfcTrade
import com.branrulz.recipebox.scan.RecipeScanner
import com.branrulz.recipebox.ui.Palette
import com.branrulz.recipebox.ui.RuledColumn
import com.branrulz.recipebox.data.CardColor
import com.branrulz.recipebox.ui.CardScreen
import com.branrulz.recipebox.ui.EditScreen
import com.branrulz.recipebox.ui.HomeScreen
import com.branrulz.recipebox.ui.ReceiveSheet
import com.branrulz.recipebox.ui.RecipeBoxTheme
import com.branrulz.recipebox.ui.SendSheet
import com.branrulz.recipebox.ui.Type
import java.io.File
import java.time.LocalDate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val photoStore by lazy { PhotoStore(this) }
    private val repo by lazy { RecipeRepository(File(filesDir, "recipes.json"), photoStore) }
    private val profile by lazy { Profile(this) }
    private val sync by lazy { SyncManager(this, repo) }

    /** A photo or PDF shared to Recipe Box from another app, waiting to be scanned. */
    private val sharedFile = MutableStateFlow<Uri?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) takeSharedFile(intent)
        setContent {
            RecipeBoxTheme {
                CompositionLocalProvider(LocalPhotoLoader provides photoStore.loader()) { App() }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        takeSharedFile(intent)
    }

    private fun takeSharedFile(intent: Intent?) {
        if (intent?.action != Intent.ACTION_SEND) return
        IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)?.let { sharedFile.value = it }
    }

    override fun onResume() {
        super.onResume()
        NfcTrade.onResume(this)
    }

    override fun onPause() {
        NfcTrade.onPause(this)
        super.onPause()
    }

    /** Which screen is showing: "home", "view:<id>", "edit:<id>" ("edit:" for a new card) or "scan" (checking a scanned draft). */
    @Composable
    private fun App() {
        val recipes by repo.recipes.collectAsStateWithLifecycle()
        val books by repo.books.collectAsStateWithLifecycle()
        var openBook by rememberSaveable { mutableStateOf<String?>(null) }
        var tab by rememberSaveable { mutableStateOf(MainTab.HOME) }
        var userName by remember { mutableStateOf(profile.name) }
        var newCardBook by rememberSaveable { mutableStateOf<String?>(null) }
        val sendState by NfcTrade.sendState.collectAsStateWithLifecycle()
        val receiveState by NfcTrade.receiveState.collectAsStateWithLifecycle()

        var screen by rememberSaveable { mutableStateOf("home") }
        var sendingId by rememberSaveable { mutableStateOf<String?>(null) }
        var receiving by rememberSaveable { mutableStateOf(false) }
        var exportJson by remember { mutableStateOf<String?>(null) }
        var pendingImport by remember { mutableStateOf<List<Incoming>?>(null) }
        var scanDraft by remember { mutableStateOf<Recipe?>(null) }
        var scanning by remember { mutableStateOf(false) }
        var photoUri by rememberSaveable { mutableStateOf<Uri?>(null) }
        val scope = rememberCoroutineScope()
        // Asking for the name shown on shared cards; remembers which card to send once it's set.
        var nameDialog by remember { mutableStateOf(false) }
        var fridgeDialog by remember { mutableStateOf(false) }
        val syncStatus by sync.status.collectAsStateWithLifecycle()

        // ---------- Fridge sync ----------
        // Sync shortly after any change to the box, and every 30 seconds while the app is open.
        LaunchedEffect(recipes) { sync.syncSoon(scope) }
        val lifecycleOwner = LocalLifecycleOwner.current
        LaunchedEffect(Unit) {
            lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                while (true) {
                    sync.syncNow()
                    delay(SyncManager.EVERY_MS)
                }
            }
        }
        var sendAfterName by remember { mutableStateOf<String?>(null) }

        fun send(recipe: Recipe) {
            if (profile.name.isBlank()) {
                sendAfterName = recipe.id
                nameDialog = true
                return
            }
            sendingId = recipe.id
            NfcTrade.startSending(this, recipe, profile.name, recipe.photoId?.let(photoStore::small))
        }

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
            // Full-size photos and the cards' cookbooks go in the file.
            exportJson = RecipeJson.exportBox(list, photoStore::full, repo.books.value)
            exportLauncher.launch(fileName)
        }

        fun finishImport(incoming: List<Incoming>) {
            val result = repo.import(incoming)
            toast("Imported ${incoming.size} card${if (incoming.size == 1) "" else "s"}: ${result.added} new, ${result.updated} updated.")
        }
        val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
            if (uri == null) return@rememberLauncherForActivityResult
            try {
                val text = contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) } ?: return@rememberLauncherForActivityResult
                val incoming = RecipeJson.parseIncoming(text)
                repo.importBooks(RecipeJson.parseBooks(text))
                if (repo.countExisting(incoming) > 0) pendingImport = incoming else finishImport(incoming)
            } catch (e: Exception) {
                toast("That file couldn't be imported. ${if (e is IllegalArgumentException) e.message else "It isn't a valid recipe file."}")
            }
        }

        // ---------- Scanning photos and PDFs ----------
        fun startScan(uri: Uri) {
            if (scanning) return
            scanning = true
            scope.launch {
                try {
                    scanDraft = RecipeScanner.scan(this@MainActivity, uri)
                    screen = "scan"
                } catch (e: RecipeScanner.ScanException) {
                    toast(e.message ?: "Couldn't read that recipe.")
                } catch (e: Exception) {
                    toast("Couldn't read that file.")
                } finally {
                    scanning = false
                }
            }
        }
        val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
            val uri = photoUri
            if (ok && uri != null) startScan(uri)
        }
        val scanFileLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
            if (uri != null) startScan(uri)
        }
        val shared by sharedFile.collectAsState()
        LaunchedEffect(shared) {
            shared?.let {
                sharedFile.value = null
                startScan(it)
            }
        }

        // ---------- Card photos ----------
        var onPhotoPicked by remember { mutableStateOf<((String) -> Unit)?>(null) }
        var cameraPhotoUri by rememberSaveable { mutableStateOf<Uri?>(null) }
        fun keepPhoto(uri: Uri) {
            scope.launch {
                try {
                    val id = withContext(Dispatchers.IO) { photoStore.importFrom(this@MainActivity, uri) }
                    onPhotoPicked?.invoke(id)
                } catch (e: PhotoStore.PhotoException) {
                    toast(e.message ?: "Couldn't use that photo.")
                } catch (e: Exception) {
                    toast("Couldn't use that photo.")
                } finally {
                    onPhotoPicked = null
                }
            }
        }
        val galleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> if (uri != null) keepPhoto(uri) }
        val photoCameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
            val uri = cameraPhotoUri
            if (ok && uri != null) keepPhoto(uri)
        }
        val photoPicker = remember {
            object : PhotoPicker {
                override fun pick(fromCamera: Boolean, onPicked: (String) -> Unit) {
                    onPhotoPicked = onPicked
                    if (fromCamera) {
                        val dir = File(cacheDir, "scans").apply { mkdirs() }
                        val uri = FileProvider.getUriForFile(this@MainActivity, "$packageName.files", File(dir, "card-photo-${System.currentTimeMillis()}.jpg"))
                        cameraPhotoUri = uri
                        try {
                            photoCameraLauncher.launch(uri)
                        } catch (e: ActivityNotFoundException) {
                            toast("No camera app found. Choose a photo instead.")
                        }
                    } else {
                        galleryLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }
                }

                override fun discard(photoId: String) = photoStore.delete(photoId)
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
                        onSend = { send(recipe) },
                        onExport = { export(slug(recipe.title) + ".json", listOf(recipe)) },
                        bookNames = recipe.bookIds.mapNotNull { id -> books.firstOrNull { it.id == id }?.name },
                    )
                }
            }
            screen.startsWith("edit:") -> {
                val existing = repo.get(screen.removePrefix("edit:"))
                EditScreen(
                    existing = existing,
                    photos = photoPicker,
                    books = books,
                    startInBook = newCardBook,
                    onSave = { saved ->
                        repo.upsert(saved)
                        screen = "view:${saved.id}"
                    },
                    onCancel = { screen = if (existing != null) "view:${existing.id}" else "home" },
                )
            }
            screen == "scan" -> {
                val draft = scanDraft
                if (draft == null) {
                    screen = "home"
                } else {
                    EditScreen(
                        existing = null,
                        draft = draft,
                        photos = photoPicker,
                        books = books,
                        startInBook = openBook,
                        onSave = { saved ->
                            repo.upsert(saved)
                            scanDraft = null
                            screen = "view:${saved.id}"
                        },
                        onCancel = {
                            scanDraft = null
                            screen = "home"
                        },
                    )
                }
            }
            else -> HomeScreen(
                recipes = recipes,
                onOpen = { screen = "view:${it.id}" },
                onNew = { bookId -> newCardBook = bookId; screen = "edit:" },
                books = books,
                initialBook = openBook,
                onOpenBookChange = { openBook = it },
                initialTab = tab,
                onTabChange = { tab = it },
                userName = userName,
                onSaveBook = { existingBook, name, color ->
                    if (existingBook == null) openBook = repo.addBook(name, color).id
                    else repo.updateBook(existingBook.copy(name = name, color = color))
                },
                onDeleteBook = repo::deleteBook,
                onReceive = {
                    receiving = true
                    NfcTrade.startReceiving(this)
                },
                onExportAll = {
                    if (recipes.isEmpty()) toast("There are no cards to export yet.")
                    else export("recipe-box-${LocalDate.now()}.json", recipes)
                },
                onImport = { importLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) },
                onScanPhoto = {
                    val dir = File(cacheDir, "scans").apply { mkdirs() }
                    dir.listFiles()?.forEach { it.delete() } // only keep the newest photo
                    val uri = FileProvider.getUriForFile(this, "$packageName.files", File(dir, "photo-${System.currentTimeMillis()}.jpg"))
                    photoUri = uri
                    try {
                        cameraLauncher.launch(uri)
                    } catch (e: ActivityNotFoundException) {
                        toast("No camera app found. Choose a photo instead.")
                    }
                },
                onScanFile = { scanFileLauncher.launch(arrayOf("image/*", "application/pdf")) },
                onEditName = { nameDialog = true },
                onFridge = { fridgeDialog = true },
                fridgeMenuLabel = if (syncStatus is SyncStatus.NotLinked) "🧊 Link to fridge" else "🧊 Fridge sync",
                syncLabel = when (val st = syncStatus) {
                    SyncStatus.NotLinked -> null
                    SyncStatus.Syncing -> "🔄 Syncing with your fridge…"
                    is SyncStatus.Synced -> "🧊 In sync with your fridge"
                    is SyncStatus.Problem -> "⚠ ${st.message}"
                },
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
                    val saved = repo.addReceived(Incoming(r, got?.photo))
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

        if (scanning) ScanningDialog()

        if (fridgeDialog) {
            FridgeDialog(status = syncStatus, onClose = { fridgeDialog = false })
        }

        if (nameDialog) {
            NameDialog(
                current = profile.name,
                sending = sendAfterName != null,
                onSave = { name ->
                    profile.name = name
                    userName = profile.name
                    nameDialog = false
                    val pending = sendAfterName?.let { repo.get(it) }
                    sendAfterName = null
                    if (pending != null) send(pending)
                },
                onCancel = {
                    nameDialog = false
                    sendAfterName = null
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

    /** Link this phone to the fridge with the code it shows, or check on / turn off syncing. */
    @Composable
    private fun FridgeDialog(status: SyncStatus, onClose: () -> Unit) {
        val scope = rememberCoroutineScope()
        var code by remember { mutableStateOf("") }
        var address by remember { mutableStateOf(sync.serverUrl) }
        var showAddress by remember { mutableStateOf(sync.serverUrl.isBlank()) }
        var busy by remember { mutableStateOf(false) }
        var error by remember { mutableStateOf<String?>(null) }
        val linked = status !is SyncStatus.NotLinked
        val fieldColors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Palette.Ink, cursorColor = Palette.Ink)

        AlertDialog(
            onDismissRequest = { if (!busy) onClose() },
            title = { Text(if (linked) "Fridge sync" else "Link to your fridge", style = Type.title.copy(fontSize = 28.sp)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (linked) {
                        Text(
                            when (status) {
                                is SyncStatus.Problem -> "⚠ ${status.message}"
                                SyncStatus.Syncing -> "🔄 Syncing now…"
                                is SyncStatus.Synced -> "✓ Your cards are in sync with the fridge. New cards, edits and deletions show up there within about 30 seconds."
                                else -> ""
                            },
                            style = Type.body,
                        )
                    } else {
                        Text("On the fridge, open Recipe Box and tap 📱 Link a phone. Type the code it shows:", style = Type.body)
                        OutlinedTextField(
                            value = code,
                            onValueChange = { v -> code = v.uppercase().filter { it.isLetterOrDigit() || it == '-' }.take(9) },
                            singleLine = true,
                            placeholder = { Text("ABCD-EFGH", style = Type.body.copy(color = Palette.InkSoft)) },
                            textStyle = Type.body.copy(fontSize = 24.sp),
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters, imeAction = ImeAction.Done),
                            colors = fieldColors,
                        )
                        if (showAddress) {
                            OutlinedTextField(
                                value = address,
                                onValueChange = { address = it.trim() },
                                singleLine = true,
                                label = { Text("Sync service address", style = Type.body.copy(fontSize = 14.sp)) },
                                placeholder = { Text("https://recipe-box-sync….workers.dev", style = Type.body.copy(color = Palette.InkSoft, fontSize = 14.sp)) },
                                textStyle = Type.body.copy(fontSize = 16.sp),
                                colors = fieldColors,
                            )
                        } else {
                            TextButton(onClick = { showAddress = true }) { Text("Change sync service address", style = Type.body.copy(fontSize = 15.sp, color = Palette.InkSoft)) }
                        }
                    }
                    error?.let { Text(it, style = Type.body.copy(color = Palette.RedText)) }
                    if (busy) CircularProgressIndicator(color = Palette.Ink)
                }
            },
            confirmButton = {
                if (linked) {
                    TextButton(enabled = !busy, onClick = { scope.launch { busy = true; sync.syncNow(); busy = false } }) { Text("Sync now", style = Type.body) }
                } else {
                    TextButton(
                        enabled = !busy && code.count { it.isLetterOrDigit() } == 8 && address.isNotBlank(),
                        onClick = {
                            scope.launch {
                                busy = true
                                error = null
                                try {
                                    sync.serverUrl = address
                                    sync.link(code)
                                    toast("Linked! Your cards will show up on the fridge.")
                                    onClose()
                                } catch (e: SyncClient.SyncException) {
                                    error = e.message
                                } finally {
                                    busy = false
                                }
                            }
                        },
                    ) { Text("Link", style = Type.body) }
                }
            },
            dismissButton = {
                Row {
                    if (linked) TextButton(enabled = !busy, onClick = { sync.unlink(); onClose() }) { Text("Unlink this phone", style = Type.body.copy(color = Palette.RedText)) }
                    TextButton(enabled = !busy, onClick = onClose) { Text("Close", style = Type.body) }
                }
            },
        )
    }

    @Composable
    private fun NameDialog(current: String, sending: Boolean, onSave: (String) -> Unit, onCancel: () -> Unit) {
        var text by remember { mutableStateOf(current) }
        val ok = Provenance.cleanName(text).isNotEmpty()
        AlertDialog(
            onDismissRequest = onCancel,
            title = { Text("Your name", style = Type.title.copy(fontSize = 28.sp)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        "Cards you send will say \"From ${Provenance.cleanName(text).ifEmpty { "you" }}\", so everyone they're passed to knows where they came from.",
                        style = Type.body,
                    )
                    OutlinedTextField(
                        value = text,
                        onValueChange = { if (it.length <= Provenance.MAX_NAME) text = it },
                        singleLine = true,
                        placeholder = { Text("e.g. Grandma Jo", style = Type.body.copy(color = Palette.InkSoft)) },
                        textStyle = Type.body,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Palette.Ink, cursorColor = Palette.Ink),
                    )
                }
            },
            confirmButton = {
                TextButton(enabled = ok, onClick = { onSave(text) }) { Text(if (sending) "Save and send" else "Save", style = Type.body) }
            },
            dismissButton = { TextButton(onClick = onCancel) { Text("Cancel", style = Type.body) } },
        )
    }

    @Composable
    private fun ScanningDialog() {
        Dialog(onDismissRequest = {}, properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false)) {
            RuledColumn(CardColor.WHITE, Modifier.fillMaxWidth()) {
                Column(
                    Modifier.fillMaxWidth().padding(vertical = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    CircularProgressIndicator(color = Palette.Ink)
                    Text("Reading your recipe…", style = Type.title.copy(fontSize = 28.sp))
                }
            }
        }
    }

    private fun openNfcSettings() {
        runCatching { startActivity(Intent(Settings.ACTION_NFC_SETTINGS)) }
            .onFailure { startActivity(Intent(Settings.ACTION_WIRELESS_SETTINGS)) }
    }

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_LONG).show()

    private fun slug(s: String) = s.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-').ifEmpty { "recipe" }
}
