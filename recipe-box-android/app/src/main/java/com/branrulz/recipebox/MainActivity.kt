package com.branrulz.recipebox

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import android.view.KeyEvent
import androidx.activity.BackEventCompat
import androidx.activity.OnBackPressedCallback
import android.view.MotionEvent
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableLongStateOf
import com.branrulz.recipebox.nfc.NfcStatus
import com.branrulz.recipebox.nfc.ReceiveState
import kotlinx.coroutines.delay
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
import com.branrulz.recipebox.ui.Rating
import com.branrulz.recipebox.ui.AppLook
import androidx.compose.runtime.mutableStateOf
import com.branrulz.recipebox.ui.PhotoPicker
import androidx.activity.result.PickVisualMediaRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.branrulz.recipebox.ui.loader
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.activity.SystemBarStyle
import androidx.compose.foundation.isSystemInDarkTheme
import com.branrulz.recipebox.data.Release
import com.branrulz.recipebox.data.Startup
import com.branrulz.recipebox.data.WhatsNew
import com.branrulz.recipebox.ui.AppTheme
import com.branrulz.recipebox.ui.WelcomeTour
import com.branrulz.recipebox.ui.HighlightOverlay
import com.branrulz.recipebox.ui.HighlightTargets
import com.branrulz.recipebox.ui.LocalHighlights
import com.branrulz.recipebox.ui.WhatsNewDialog
import com.branrulz.recipebox.ui.showsDark

/** How long Back has to be held on Home to close Recipe Box. */
private const val HOLD_TO_EXIT_MS = 750L

/** How long Recipe Box keeps listening for a tap with nobody touching the screen. */
private const val LISTEN_FOR_MS = 2 * 60 * 1000L

class MainActivity : ComponentActivity() {

    private val photoStore by lazy { PhotoStore(this) }
    private val repo by lazy { RecipeRepository(File(filesDir, "recipes.json"), photoStore) }
    private val profile by lazy { Profile(this) }
    /** Colors, lettering and text size, chosen in Settings. */
    private var look by mutableStateOf(AppLook())

    /** When the Back button went down, to tell a tap from a hold (0 when it isn't down). */
    private var backDownAt = 0L

    /** True with swipe gestures, false with the three-button bar. */
    private fun gestureNavigation(): Boolean =
        runCatching { android.provider.Settings.Secure.getInt(contentResolver, "navigation_mode") == 2 }.getOrDefault(false)

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.keyCode == KeyEvent.KEYCODE_BACK && event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
            backDownAt = SystemClock.uptimeMillis()
        }
        return super.dispatchKeyEvent(event)
    }

    /** A photo or PDF shared to Recipe Box from another app, waiting to be scanned. */
    private val sharedFile = MutableStateFlow<Uri?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) takeSharedFile(intent)
        look = profile.look
        planStartup()
        // Added first, so it only runs when no screen handles Back itself: that is, on Home.
        // A quick Back does nothing there, so the app isn't closed by accident; holding Back
        // (or holding the back swipe) for 3/4 of a second closes Recipe Box.
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            // Closes the app once Back has been held for 3/4 of a second, while it's still held.
            private val closeApp = Runnable { finish() }
            private val handler = android.os.Handler(android.os.Looper.getMainLooper())
            private var holding = false

            override fun handleOnBackStarted(backEvent: BackEventCompat) {
                holding = true
                handler.removeCallbacks(closeApp)
                handler.postDelayed(closeApp, HOLD_TO_EXIT_MS)
            }

            override fun handleOnBackCancelled() {
                // A back swipe pulled back means "don't go back". The Back button can be cancelled
                // by the phone itself while it's still held, so the timer keeps running for it.
                if (gestureNavigation()) { handler.removeCallbacks(closeApp); holding = false }
            }

            override fun handleOnBackPressed() {
                val wasHeld = holding
                holding = false
                handler.removeCallbacks(closeApp)
                // Let go too soon (or no hold reported at all, on older phones): stay.
                if (wasHeld || backDownAt == 0L) {
                    Toast.makeText(this@MainActivity, "Hold Back to close Recipe Box", Toast.LENGTH_SHORT).show()
                } else if (SystemClock.uptimeMillis() - backDownAt >= HOLD_TO_EXIT_MS) {
                    finish()
                } else {
                    Toast.makeText(this@MainActivity, "Hold Back to close Recipe Box", Toast.LENGTH_SHORT).show()
                }
                backDownAt = 0L
            }
        })
        setContent {
            // Dark status bar icons on Modern's light background; light icons everywhere else.
            val lightBars = look.theme.modern && !look.showsDark(isSystemInDarkTheme())
            LaunchedEffect(lightBars) {
                val style = if (lightBars) SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                else SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }
            RecipeBoxTheme(look) {
                if (showTour) {
                    WelcomeTour(
                        look = look,
                        onLookChange = { look = it; profile.look = it },
                        name = profile.name,
                        required = !profile.tourDone,
                        onDone = { name, skipped ->
                            if (name.isNotBlank()) profile.name = name
                            profile.look = look
                            profile.tourDone = true
                            profile.lastSeenVersion = maxOf(profile.lastSeenVersion, BuildConfig.VERSION_CODE)
                            showTour = false
                            showHighlights = !skipped
                        },
                    )
                } else {
                    CompositionLocalProvider(
                        LocalPhotoLoader provides photoStore.loader(),
                        LocalHighlights provides highlightTargets.takeIf { showHighlights },
                    ) { App() }
                    if (showHighlights) {
                        HighlightOverlay(
                            highlightTargets,
                            onShowTab = { highlightTab = it },
                            onShowCard = { highlightCard = it },
                            onDone = { showHighlights = false; highlightTab = null; highlightCard = false },
                        )
                    }
                }
                if (whatsNew.isNotEmpty() && !showTour) {
                    val offersModern = whatsNew.any { it.code == 2 } && look.theme != AppTheme.MODERN
                    WhatsNewDialog(
                        whatsNew,
                        onDismiss = ::closeWhatsNew,
                        onTryModern = if (offersModern) ({ look = look.withTheme(AppTheme.MODERN); profile.look = look; closeWhatsNew() }) else null,
                    )
                }
            }
        }
    }

    /** The welcome tour is showing (new install, or opened again from Settings). */
    private var showTour by mutableStateOf(false)
    /** The highlight walkthrough is running (straight after the welcome tour). */
    private var showHighlights by mutableStateOf(false)
    /** The tab the walkthrough wants open, or null when it isn't running. */
    private var highlightTab by mutableStateOf<MainTab?>(null)
    /** The walkthrough wants a card open (to point at Send). */
    private var highlightCard by mutableStateOf(false)
    private val highlightTargets = HighlightTargets()
    /** Release notes waiting to be shown. */
    private var whatsNew by mutableStateOf<List<Release>>(emptyList())

    /** New people get the welcome tour; after an update, everyone else gets "What's new". */
    private fun planStartup() {
        val current = BuildConfig.VERSION_CODE
        val plan = Startup.plan(
            tourDone = profile.tourDone,
            tourStarted = profile.tourStarted,
            hadAppBefore = File(filesDir, "recipes.json").exists() || profile.hasSavedSettings,
            lastSeen = profile.lastSeenVersion,
            current = current,
        )
        if (plan.showTour) profile.tourStarted = true
        if (plan.skipTourForOldInstall) {
            profile.tourDone = true
            profile.lastSeenVersion = plan.lastSeen
        }
        showTour = plan.showTour
        whatsNew = plan.whatsNew
    }

    private fun closeWhatsNew() {
        profile.lastSeenVersion = maxOf(profile.lastSeenVersion, BuildConfig.VERSION_CODE)
        whatsNew = emptyList()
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
        // Coming back to the app (or turning the screen on) counts as using it: listen again straight away.
        lastTouch = SystemClock.elapsedRealtime()
        NfcTrade.onResume(this)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        // Popups have their own windows, so their touches never reach dispatchTouchEvent.
        // When one closes, the app gets focus back: count that as a touch.
        if (hasFocus) lastTouch = SystemClock.elapsedRealtime()
    }

    /** When someone last touched the screen; background listening stops after a while without touches. */
    private var lastTouch by mutableLongStateOf(0L)

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        if (ev.actionMasked == MotionEvent.ACTION_DOWN) lastTouch = SystemClock.elapsedRealtime()
        return super.dispatchTouchEvent(ev)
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
        // The walkthrough opens a card to show Send, then closes it again.
        var tourOpenedCard by rememberSaveable { mutableStateOf(false) }
        LaunchedEffect(highlightCard) {
            if (highlightCard) {
                val card = repo.recipes.value.firstOrNull()
                if (card != null && screen == "home") { screen = "view:${card.id}"; tourOpenedCard = true }
            } else if (tourOpenedCard) {
                if (screen.startsWith("view:")) screen = "home"
                tourOpenedCard = false
            }
        }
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

        // ---------- Receiving by tap ----------
        // No Receive button: while Recipe Box is open the phone listens on its own.
        // Listening blocks tap-to-pay on this phone, so it stops after LISTEN_FOR_MS
        // with nobody touching the screen, and starts again at the next touch.
        var idle by remember { mutableStateOf(false) }
        LaunchedEffect(lastTouch) {
            idle = false
            delay(LISTEN_FOR_MS)
            idle = true
        }
        val canListen = nfc == NfcStatus.READY || nfc == NfcStatus.NO_CARD_EMULATION
        val wantListen = canListen && !idle && sendingId == null && !receiving && !showHighlights
        LaunchedEffect(wantListen) {
            if (wantListen) {
                delay(1500) // a moment's gap, so the tap that just finished isn't read twice
                NfcTrade.listen(this@MainActivity)
            } else {
                NfcTrade.stopListening(this@MainActivity)
            }
        }
        DisposableEffect(Unit) { onDispose { NfcTrade.stopListening(this@MainActivity) } }
        // A trade picked up in the background opens the receive screen.
        LaunchedEffect(receiveState) {
            val s = receiveState
            if (!receiving && (s is ReceiveState.Receiving || s is ReceiveState.Got || s is ReceiveState.Retry)) receiving = true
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
                        if (existing == null) Rating.askOnce(this@MainActivity, profile, repo.recipes.value.size)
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
                            Rating.askOnce(this@MainActivity, profile, repo.recipes.value.size)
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
                look = look,
                onLookChange = { look = it; profile.look = it },
                onWhatsNew = { whatsNew = WhatsNew.upTo(BuildConfig.VERSION_CODE) },
                onTour = { showTour = true },
                showTab = highlightTab,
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
