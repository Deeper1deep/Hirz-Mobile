package com.deeper.hirz.lock

import com.deeper.hirz.ui.components.LockSkin
import androidx.compose.foundation.layout.BoxScope
import androidx.lifecycle.Lifecycle
import android.view.WindowManager
import android.os.Build
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.OnBackPressedCallback
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.deeper.hirz.ui.theme.LocalLockLook
import kotlinx.coroutines.delay
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalView
import androidx.compose.foundation.layout.size
import android.view.HapticFeedbackConstants
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.graphics.Color
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.deeper.hirz.system.CrashGuard
import com.deeper.hirz.system.IntruderCamera
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.activity.ComponentActivity
import com.deeper.hirz.R
import com.deeper.hirz.data.ActivityEntry
import com.deeper.hirz.data.HirzStore
import com.deeper.hirz.data.appLabel
import com.deeper.hirz.ui.AppPrefs
import com.deeper.hirz.ui.ThemeMode
import com.deeper.hirz.ui.auth.VerifyPin
import com.deeper.hirz.ui.components.AppIcon
import com.deeper.hirz.ui.components.HirzOutlineButton
import com.deeper.hirz.ui.theme.HirzTheme

/**
 * The lock itself, drawn over the app the user just opened. A correct code or a
 * fingerprint unlocks that app for the grace period and drops back into it.
 * With dead mode on, an intruder only ever sees a plain error.
 */
open class LockActivity : ComponentActivity() {

    companion object {
        const val EXTRA_PACKAGE = "com.deeper.hirz.extra.PACKAGE"
        /** Set on a request that only moves the lock dialog, which is not the app opened again. */
        const val EXTRA_MOVE = "com.deeper.hirz.extra.MOVE"
        private const val DRAWN_FALLBACK_MS = 400L
        private const val STATE_FAILURES = "failures"
        private const val STATE_PHOTO = "photo"

        /** Lets a test make the screen fail while it is being built. */
        @androidx.annotation.VisibleForTesting
        internal var faultForTest: (() -> Unit)? = null
    }

    protected var targetPackage by mutableStateOf("")
        private set

    /** True where the window is small and the lock screen is drawn to fit it. */
    /** Android hides a secure window from screenshots: it comes out black. */
    protected open val secure: Boolean get() = true

    protected open val fitContent: Boolean get() = false

    /** Wrong codes on this screen, for the black screen and the one photo. */
    private var failures by mutableStateOf(0)
    private var photoTaken = false
    private val faceDown = FaceDown()

    /** The app this lock is currently guarding. Exposed for the test. */
    @androidx.annotation.VisibleForTesting
    fun lockedPackage(): String = targetPackage

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppPrefs.localized(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        try {
            setUp(savedInstanceState)
        } catch (error: Throwable) {
            failOpen(error)
        }
    }

    /**
     * A lock screen that cannot be built goes home and says so. The app is never marked
     * unlocked, so opening it again asks again.
     */
    protected open fun failOpen(error: Throwable) {
        CrashGuard.handled(this, "lock screen", error)
        runCatching { CrashGuard.countCrash(this) }
        runCatching { CrashGuard.notifyProblem(this) }
        goHome()
    }

    private fun goHome() {
        LockPresence.dismissed()
        LockPresence.left()
        LockPresence.drawn()
        val home = Intent(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_HOME)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { startActivity(home) }
        finish()
    }

    private fun setUp(savedInstanceState: Bundle?) {
        faultForTest?.invoke()
        // No screenshot and no picture in the recent apps list: the code, the decoy and
        // the black screen are all this one window.
        if (secure) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        showOverKeyguard()
        enableEdgeToEdge()
        targetPackage = intent.getStringExtra(EXTRA_PACKAGE).orEmpty()
        if (targetPackage.isEmpty()) {
            finish()
            return
        }

        val store = HirzStore.get(this)
        LockGuard.lockNow(targetPackage)
        failures = savedInstanceState?.getInt(STATE_FAILURES) ?: 0
        photoTaken = savedInstanceState?.getBoolean(STATE_PHOTO) ?: false

        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    leave()
                }
            },
        )

        setContent {
            val mode by AppPrefs.theme(this).collectAsState()
            val dark = when (mode) {
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
                else -> isSystemInDarkTheme()
            }
            HirzTheme(darkTheme = dark) {
                // A retarget starts the screen over: no half-typed code carries across.
                key(targetPackage) {
                    ScaledToFit(fitContent) {
                        LockStage(
                            store,
                            targetPackage,
                            failures = { failures },
                            onUnlocked = ::unlock,
                            onWrong = ::wrongCode,
                            onGuest = ::guestUnlock,
                            onClose = ::leave,
                            faceDown = { faceDown.isDown },
                        )
                    }
                }
            }
        }
    }

    /**
     * Shows the lock over the keyguard, and never lights the phone by itself.
     *
     * This used to turn the screen on as well. Started again by a window event while
     * the phone was off, that kept the keyguard up and lit: the display came on every
     * time a lock screen was started. A lock screen has no business waking the phone,
     * so only the keyguard part stays. When he switches the phone on, the lock is
     * already there.
     */
    private fun showOverKeyguard() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED)
        }
    }

    private fun wrongCode() {
        failures++
        if (!photoTaken && HirzStore.get(this).current.intruderPhoto) {
            // Set while the attempt runs, so there is one at a time and one saved photo.
            photoTaken = true
            val screen = targetPackage
            IntruderCamera.capture(this) { saved ->
                // Nothing saved: the next wrong code tries again.
                if (!saved && screen == targetPackage) photoTaken = false
            }
        }
    }

    /** The guest code opens an app on the guest list and nothing else. */
    private fun guestUnlock(): Boolean {
        val store = HirzStore.get(this)
        if (targetPackage !in store.current.guestApps) return false
        LockPresence.left()
        Decoy.restartCount()
        Guest.start()
        store.log(ActivityEntry.Kind.UNLOCKED, targetPackage)
        finish()
        return true
    }

    override fun onStart() {
        super.onStart()
        if (HirzStore.get(this).current.faceDownLock) faceDown.start(this)
    }

    override fun onStop() {
        faceDown.stop()
        // Walking away from the lock screen counts as closing it.
        if (!isFinishing && !isChangingConfigurations) Guest.end()
        super.onStop()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(STATE_FAILURES, failures)
        outState.putBoolean(STATE_PHOTO, photoTaken)
    }

    override fun onDestroy() {
        Decoy.restartCount()
        super.onDestroy()
    }

    override fun onResume() {
        super.onResume()
        if (targetPackage.isNotEmpty()) {
            LockPresence.shown(targetPackage)
            // In case the window never takes focus, as when the keyguard holds it.
            window.decorView.postDelayed(drawn, DRAWN_FALLBACK_MS)
        }
    }

    private val drawn = Runnable { LockPresence.drawn() }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus && targetPackage.isNotEmpty()) window.decorView.post(drawn)
    }

    /**
     * Home or the recent apps list. The lock screen does not wait around in a task of its
     * own, where it would show up as a card: coming back to the app starts a fresh one.
     * A call or the screen going off does not come here, so the lock stays over the app.
     */
    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (isFinishing) return
        Guest.end()
        LockPresence.left()
        finishAndRemoveTask()
    }

    override fun onPause() {
        window.decorView.removeCallbacks(drawn)
        LockPresence.left()
        super.onPause()
    }

    private fun unlock() {
        LockPresence.left()
        val store = HirzStore.get(this)
        Decoy.clear()
        ownerUnlocked(this)
        LockGuard.markUnlocked(targetPackage, store.current.autoLockSeconds)
        // With no grace at all, the clock alone would have him locked out again the moment this
        // screen closes. The app stays open for as long as its own window is on screen, and the
        // window scan drops it the moment he leaves, which is the lock he asked for.
        if (store.current.autoLockSeconds <= 0) LockGuard.openWindows.add(targetPackage)
        store.log(ActivityEntry.Kind.UNLOCKED, targetPackage)
        finish()
    }

    /**
     * Back, and the close button in dead mode, go to the home screen. The app
     * behind the lock is never brought back to the front, so leaving the lock
     * cannot reveal it.
     */
    private fun leave() {
        Decoy.restartCount()
        Guest.end()
        goHome()
    }

    /** A second lock request while this screen is alive targets the new app. */
    public override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val next = intent.getStringExtra(EXTRA_PACKAGE).orEmpty()
        // A new request means the app was opened again.
        if (!intent.getBooleanExtra(EXTRA_MOVE, false)) {
            failures = 0
            photoTaken = false
        }
        if (next.isEmpty() || next == targetPackage) return
        targetPackage = next
        if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) LockPresence.shown(next)
    }
}

/** Draws [content] smaller when the window is smaller than the lock screen needs. */
@Composable
private fun ScaledToFit(wanted: Boolean, content: @Composable () -> Unit) {
    if (!wanted) return content()
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val factor = minOf(maxWidth / 360.dp, maxHeight / 640.dp, 1f)
        val density = LocalDensity.current
        CompositionLocalProvider(
            LocalDensity provides Density(density.density * factor, density.fontScale),
            content = content,
        )
    }
}

/**
 * Everything on the lock screen: the code pad, the dead screen or the black screen. The
 * activity shows it full screen, and a cover over a pop-up or split window shows the same.
 */
@Composable
internal fun LockStage(
    store: HirzStore,
    packageName: String,
    failures: () -> Int,
    onUnlocked: () -> Unit,
    onWrong: () -> Unit,
    onGuest: () -> Boolean,
    onClose: () -> Unit,
    faceDown: () -> Boolean,
) {
    val context = LocalContext.current
    val settings by store.state.collectAsState()
    if (settings.blackScreen && failures() >= settings.blackScreenAfter) {
        BlackScreen()
        return
    }
    var revealed by remember { mutableStateOf(!store.current.deadMode) }
    // The padding is on the content, so the corners below stay at the window's own.
    val body: @Composable BoxScope.() -> Unit = {
        Box(Modifier.fillMaxSize().systemBarsPadding()) {
            if (revealed) {
                LockContent(
                    store,
                    packageName,
                    onUnlocked = onUnlocked,
                    onWrong = onWrong,
                    onGuest = onGuest,
                    faceDown = faceDown,
                )
            } else {
                DeadScreen(onClose = onClose, onReveal = { revealed = true })
            }
        }
        // Physically left and right in both languages: both are empty here.
        if (revealed) {
            SecretCorner(store, Modifier.align(AbsoluteAlignment.TopLeft))
            DecoyCorner(store, Modifier.align(AbsoluteAlignment.TopRight))
        }
    }
    // The theme and photo are for the code screen only: dead mode stays plain.
    if (revealed) {
        LockSkin(AppPrefs.lockTheme(context), content = body)
    } else {
        Box(Modifier.fillMaxSize().background(HirzTheme.colors.background), content = body)
    }
}

@Composable
fun LockContent(
    store: HirzStore,
    packageName: String,
    onUnlocked: () -> Unit,
    onWrong: () -> Unit = {},
    onGuest: () -> Boolean = { false },
    faceDown: () -> Boolean = { false },
) {
    val context = LocalContext.current
    val label = remember(packageName) { appLabel(context, packageName) }
    VerifyPin(
        store = store,
        header = { AppIcon(packageName, 76.dp) },
        title = if (store.current.damaged) stringResource(R.string.damaged_title) else label,
        onVerified = onUnlocked,
        // Queued, so a wrong code is not slower on screen than a decoy refusal.
        onRefused = {
            store.logAsync(ActivityEntry.Kind.REFUSED, packageName)
            onWrong()
        },
        check = { pin -> store.checkPin(pin, lockScreen = true) { Decoy.refuse(store.current) } },
        onGuest = onGuest,
        onDuress = { Duress.start(context) },
        autoBiometric = true,
        onInput = { Decoy.input(store.current) },
        fingerprintAllowed = {
            Decoy.fingerprintAllowed() && !store.current.duressActive && !faceDown()
        },
    )
}

/** Plain black, with the system bars away: it reads as an app that has died. Back still leaves. */
@Composable
private fun BlackScreen() {
    val view = LocalView.current
    DisposableEffect(Unit) {
        val window = (view.context as? Activity)?.window
        val bars = window?.let { WindowCompat.getInsetsController(it, view) }
        bars?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        bars?.hide(WindowInsetsCompat.Type.systemBars())
        onDispose { bars?.show(WindowInsetsCompat.Type.systemBars()) }
    }
    Box(Modifier.fillMaxSize().background(Color.Black))
}

/**
 * The top-left corner: a double tap switches the fingerprint off or back on until the next
 * unlock, with the decoy on or off.
 */
@Composable
internal fun SecretCorner(store: HirzStore, modifier: Modifier) {
    HiddenCorner(modifier, WindowInsetsSides.Left) {
        Decoy.input(store.current)
        Decoy.toggleFingerprint()
        !Decoy.fingerprintOff
    }
}

/**
 * The top-right corner: a double tap turns the decoy itself on or off. It is the same
 * saved setting as the switch in settings.
 */
@Composable
internal fun DecoyCorner(store: HirzStore, modifier: Modifier) {
    HiddenCorner(modifier, WindowInsetsSides.Right) {
        store.setDecoyEnabled(!store.current.decoyEnabled)
        store.current.decoyEnabled
    }
}

/** Lets a test see which mark a corner showed. */
@androidx.annotation.VisibleForTesting
internal var cornerMarkForTest: ((Boolean) -> Unit)? = null

/**
 * An unmarked area in a top corner of the window that answers a double tap with a haptic
 * tick and a small mark that fades: a tick when the corner's switch is now on, a dash when
 * it is off. No words, so it names nothing to anyone else, and no semantics, so
 * accessibility services cannot find it.
 *
 * The status bar takes the touches that land on it, so the area runs from the corner to
 * [SECRET_CORNER] below and beside the bars, where the app does receive them.
 */
@Composable
private fun HiddenCorner(modifier: Modifier, side: WindowInsetsSides, onDoubleTap: () -> Boolean) {
    val view = LocalView.current
    val action by rememberUpdatedState(onDoubleTap)
    var on by remember { mutableStateOf(true) }
    var taps by remember { mutableIntStateOf(0) }
    val shown = remember { Animatable(0f) }
    LaunchedEffect(taps) {
        if (taps == 0) return@LaunchedEffect
        shown.snapTo(1f)
        delay(900)
        shown.animateTo(0f, tween(600))
    }
    val ink = if (LocalLockLook.current.overPhoto) Color.White else HirzTheme.colors.text
    Box(
        modifier.pointerInput(Unit) {
            detectTapGestures(
                onDoubleTap = {
                    on = action()
                    taps++
                    cornerMarkForTest?.invoke(on)
                    // The system skips this when touch feedback is off. No permission is needed.
                    view.performHapticFeedback(
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                            HapticFeedbackConstants.TEXT_HANDLE_MOVE
                        } else {
                            HapticFeedbackConstants.CLOCK_TICK
                        },
                    )
                },
            )
        }
            // After the gesture, so the bars' own height and width are part of the target.
            .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Top + side))
            .size(SECRET_CORNER)
            .drawBehind { if (shown.value > 0f) cornerMark(on, ink, shown.value) },
    )
}

private val SECRET_CORNER = 64.dp

private fun DrawScope.cornerMark(on: Boolean, ink: Color, alpha: Float) {
    val unit = 1.dp.toPx()
    fun at(x: Float, y: Float) = Offset(center.x + x * unit, center.y + y * unit)
    val lines = if (on) {
        listOf(at(-7f, 0f) to at(-2f, 5f), at(-2f, 5f) to at(7f, -5f))
    } else {
        listOf(at(-7f, 0f) to at(7f, 0f))
    }
    // A dark edge first, so the mark also reads over a pale photo.
    listOf(Color.Black.copy(alpha = 0.35f) to 5f, ink to 2.5f).forEach { (colour, width) ->
        lines.forEach { (from, to) ->
            drawLine(colour.copy(alpha = colour.alpha * alpha), from, to, width * unit, StrokeCap.Round)
        }
    }
}

/**
 * Dead mode: what an intruder sees. Deliberately blank, no branding.
 * A long press on the message brings the real code pad back for the owner.
 */
@Composable
private fun DeadScreen(onClose: () -> Unit, onReveal: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = stringResource(R.string.dead_title),
            style = MaterialTheme.typography.titleMedium,
            color = HirzTheme.colors.textSecondary,
            modifier = Modifier.pointerInput(Unit) {
                detectTapGestures(onLongPress = { onReveal() })
            },
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.dead_body),
            style = MaterialTheme.typography.bodyMedium,
            color = HirzTheme.colors.textSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 48.dp),
        )
        Spacer(Modifier.height(32.dp))
        HirzOutlineButton(stringResource(R.string.dead_close), onClose, Modifier.padding(horizontal = 64.dp))
    }
}
