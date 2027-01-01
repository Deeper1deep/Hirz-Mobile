package com.deeper.hirz.lock

import android.accessibilityservice.AccessibilityService
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.ContextThemeWrapper
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.activity.OnBackPressedDispatcher
import androidx.activity.OnBackPressedDispatcherOwner
import androidx.activity.setViewTreeOnBackPressedDispatcherOwner
import androidx.annotation.VisibleForTesting
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.ui.platform.testTag
import com.deeper.hirz.ui.components.HirzOutlineButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.deeper.hirz.R
import com.deeper.hirz.data.ActivityEntry
import com.deeper.hirz.data.HirzStore
import com.deeper.hirz.system.CrashGuard
import com.deeper.hirz.system.IntruderCamera
import com.deeper.hirz.ui.AppPrefs
import com.deeper.hirz.ui.ThemeMode
import com.deeper.hirz.ui.components.HirzButton
import com.deeper.hirz.ui.theme.HirzTheme
import kotlin.math.abs

/**
 * One opaque sheet over each locked pop-up, split pane or picture-in-picture window, with
 * the lock screen on it. The rest of the display stays usable.
 *
 * Android leaves a window that is completely covered out of its window list, which would
 * look exactly like the window having closed. So each sheet stops one pixel short of the
 * window's edges. If a sheet still cannot be kept where it belongs, the app is sent home
 * and locked over the whole screen.
 *
 * A fingerprint needs an activity, so these sheets take the code only.
 */
class WindowCovers(private val service: AccessibilityService) {

    private val handler = Handler(Looper.getMainLooper())
    private val windows get() = service.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val store get() = HirzStore.get(service)

    private val sheets = HashMap<String, Sheet>()

    /** Apps whose window cover failed: locked over the whole screen until unlocked or left. */
    private val whole = HashSet<String>()
    private val added = HashMap<String, ArrayDeque<Long>>()
    private val logged = HashSet<String>()
    private var screen = WindowBox(0, 0, 0, 0)

    val isUp: Boolean get() = sheets.isNotEmpty()

    /** Raises the lock screen itself, for an app no sheet can be confirmed over. */
    var raise: (String) -> Unit = {}

    /** True while that lock screen is showing or on its way. */
    var held: (String) -> Boolean = { false }

    /** Where each sheet is, for the tests. */
    @VisibleForTesting
    internal fun boxes(): Map<String, WindowBox> = sheets.values.associate { it.packageName to it.shownBox() }

    /** Whether a sheet really is where it was asked to be. A test swaps it. */
    @VisibleForTesting
    internal var placed: (View, WindowBox) -> Boolean = ::onTheGlass

    fun apply(targets: List<CoverTarget>, screenWidth: Int, screenHeight: Int) {
        screen = WindowBox(0, 0, screenWidth, screenHeight)
        val wanted = targets.filterNot { it.packageName in whole || held(it.packageName) }.associateBy { key(it) }
        sheets.keys.filter { !it.startsWith(WHOLE) && it !in wanted }.forEach(::take)
        wanted.forEach { (key, target) ->
            val box = clamp(target.box)
            val sheet = sheets[key]
            when {
                box.isEmpty -> fail(target.packageName)
                sheet == null -> add(key, target.packageName, box)
                sheet.box != box -> move(sheet, box)
            }
        }
    }

    fun clear() {
        handler.removeCallbacksAndMessages(null)
        sheets.keys.toList().forEach(::take)
        whole.clear()
        added.clear()
        logged.clear()
    }

    private fun key(target: CoverTarget) = "${target.id}/${target.packageName}"

    private fun clamp(box: WindowBox) = WindowBox(
        box.left.coerceAtLeast(0),
        box.top.coerceAtLeast(0),
        box.right.coerceAtMost(screen.right),
        box.bottom.coerceAtMost(screen.bottom),
    )

    private fun add(key: String, packageName: String, box: WindowBox) {
        val now = SystemClock.elapsedRealtime()
        if (!key.startsWith(WHOLE)) {
            // A sheet that keeps having to be put back is not holding.
            val times = added.getOrPut(packageName) { ArrayDeque() }
            times.addLast(now)
            while (now - times.first() > FLAP_MS) times.removeFirst()
            if (times.size > FLAP_LIMIT) return fail(packageName)
        }
        var up = false
        CrashGuard.run(service, "window cover") {
            val sheet = Sheet(packageName, box, isWhole = key.startsWith(WHOLE))
            windows.addView(sheet.root, sheet.params)
            sheets[key] = sheet
            sheet.owner.resume()
            up = true
            check(sheet)
        }
        if (!up) {
            if (key.startsWith(WHOLE)) return giveUp(packageName)
            return fail(packageName)
        }
        // Once until it is unlocked or left, however often the sheet is put back.
        if (logged.add(packageName)) store.logAsync(ActivityEntry.Kind.AUTO_LOCK, packageName)
    }

    private fun move(sheet: Sheet, box: WindowBox) {
        sheet.box = box
        var moved = false
        CrashGuard.run(service, "window cover move") {
            sheet.place()
            windows.updateViewLayout(sheet.root, sheet.params)
            moved = true
            check(sheet)
        }
        if (!moved) fail(sheet.packageName)
    }

    private fun check(sheet: Sheet) {
        handler.removeCallbacks(sheet.verify)
        handler.postDelayed(sheet.verify, CONFIRM_MS)
    }

    private fun onTheGlass(view: View, box: WindowBox): Boolean {
        if (!view.isAttachedToWindow) return false
        val at = IntArray(2)
        view.getLocationOnScreen(at)
        return abs(at[0] - box.left) <= SLACK && abs(at[1] - box.top) <= SLACK &&
            view.width >= box.width - SLACK && view.height >= box.height - SLACK
    }

    /** Fail closed: home, and the lock over the whole screen in case the window stays up. */
    private fun fail(packageName: String) {
        sheets.filterValues { it.packageName == packageName }.keys.toList().forEach(::take)
        if (!whole.add(packageName)) return
        home()
        add(WHOLE + packageName, packageName, screen)
    }

    /** Not even the whole-screen sheet holds: the lock screen takes over. */
    private fun giveUp(packageName: String) {
        sheets.filterValues { it.packageName == packageName }.keys.toList().forEach(::take)
        whole.remove(packageName)
        added.remove(packageName)
        CrashGuard.run(service, "window cover fallback") { raise(packageName) }
    }

    private fun home() {
        CrashGuard.run(service, "window cover home") {
            service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME)
        }
    }

    private fun take(key: String) {
        val sheet = sheets.remove(key) ?: return
        handler.removeCallbacks(sheet.verify)
        CrashGuard.run(service, "window cover removal") {
            sheet.owner.destroy()
            windows.removeView(sheet.root)
        }
        Decoy.restartCount()
    }

    private fun release(packageName: String) {
        whole.remove(packageName)
        added.remove(packageName)
        logged.remove(packageName)
        sheets.filterValues { it.packageName == packageName }.keys.toList().forEach(::take)
    }

    private fun unlock(packageName: String) {
        Decoy.clear()
        ownerUnlocked(service)
        LockGuard.markUnlocked(packageName, store.current.autoLockSeconds)
        // Unlocked on a cover over its own window: it stays open while that window is on
        // screen, whatever the grace is, so a pop-up moved after the grace does not ask again.
        LockGuard.holdOpen(packageName)
        store.log(ActivityEntry.Kind.UNLOCKED, packageName)
        release(packageName)
    }

    private fun guest(packageName: String): Boolean {
        if (packageName !in store.current.guestApps) return false
        Decoy.restartCount()
        Guest.start()
        store.log(ActivityEntry.Kind.UNLOCKED, packageName)
        release(packageName)
        return true
    }

    private fun leave(packageName: String) {
        Guest.end()
        release(packageName)
        home()
    }

    private inner class Sheet(val packageName: String, var box: WindowBox, private val isWhole: Boolean) {

        private var expanded by mutableStateOf(false)
        private var failures by mutableIntStateOf(0)
        private var photoTaken = false
        val owner = SheetOwner()

        val params = WindowManager.LayoutParams(
            0,
            0,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            FLAGS or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.OPAQUE,
        ).apply {
            gravity = Gravity.TOP or Gravity.LEFT
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                fitInsetsTypes = 0
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            }
        }

        val root = Root()

        val verify = Runnable {
            if (!placed(root, shownBox())) {
                if (isWhole) giveUp(packageName) else fail(packageName)
            }
        }

        init {
            place()
        }

        /** One pixel inside the window, so Android goes on listing it. The full screen is not inset. */
        fun shownBox(): WindowBox = when {
            isWhole || expanded -> screen
            else -> WindowBox(box.left + 1, box.top + 1, box.right - 1, box.bottom - 1)
        }

        fun place() {
            val shown = shownBox()
            params.x = shown.left
            params.y = shown.top
            params.width = shown.width.coerceAtLeast(1)
            params.height = shown.height.coerceAtLeast(1)
        }

        private fun expand(value: Boolean) {
            expanded = value
            place()
            CrashGuard.run(service, "window cover size") { windows.updateViewLayout(root, params) }
        }

        /** Keys and the keyboard reach the sheet only while it is the thing being used. */
        private fun focus(wanted: Boolean) {
            val flags = if (wanted) FLAGS else FLAGS or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
            if (flags == params.flags) return
            params.flags = flags
            CrashGuard.run(service, "window cover focus") { windows.updateViewLayout(root, params) }
        }

        @SuppressLint("ViewConstructor")
        inner class Root : FrameLayout(ContextThemeWrapper(AppPrefs.localized(service), R.style.Theme_Hirz)) {
            init {
                // Opaque from the first frame, before anything is drawn on it.
                setBackgroundColor(service.getColor(R.color.hirz_ink))
                setViewTreeLifecycleOwner(owner)
                setViewTreeViewModelStoreOwner(owner)
                setViewTreeSavedStateRegistryOwner(owner)
                setViewTreeOnBackPressedDispatcherOwner(owner)
                addView(ComposeView(context).apply { setContent { SheetContent() } })
            }

            override fun dispatchTouchEvent(event: MotionEvent): Boolean {
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> focus(true)
                    MotionEvent.ACTION_OUTSIDE -> focus(false)
                }
                super.dispatchTouchEvent(event)
                return true
            }

            override fun dispatchKeyEvent(event: KeyEvent): Boolean {
                if (event.keyCode != KeyEvent.KEYCODE_BACK) return super.dispatchKeyEvent(event)
                if (event.action == KeyEvent.ACTION_UP) {
                    when {
                        owner.onBackPressedDispatcher.hasEnabledCallbacks() -> owner.onBackPressedDispatcher.onBackPressed()
                        expanded -> expand(false)
                        else -> leave(packageName)
                    }
                }
                return true
            }
        }

        @Composable
        private fun SheetContent() {
            val mode by AppPrefs.theme(service).collectAsState()
            val dark = when (mode) {
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
                else -> isSystemInDarkTheme()
            }
            HirzTheme(darkTheme = dark) {
                BoxWithConstraints(Modifier.fillMaxSize()) {
                    // A small window - a dialog, a pop-up - gets the whole lock screen drawn
                    // smaller. The fallback panel is only for a window too small to show a pad
                    // at all; anything bigger has to give him the keypad and the fingerprint.
                    val scale = minOf(maxWidth / 360.dp, maxHeight / 640.dp, 1f)
                    if (scale < SMALLEST && !isWhole && !expanded) {
                        Box(Modifier.fillMaxSize().padding(8.dp), contentAlignment = Alignment.Center) {
                            HirzButton(stringResource(R.string.lock_use_pin), { expand(true) })
                        }
                    } else {
                        val density = LocalDensity.current
                        val factor = scale.coerceAtLeast(SMALLEST)
                        CompositionLocalProvider(LocalDensity provides Density(density.density * factor, density.fontScale)) {
                            Box(Modifier.fillMaxSize().padding(bottom = if (isWhole) 64.dp else 0.dp)) {
                            LockStage(
                                store,
                                packageName,
                                failures = { failures },
                                onUnlocked = { unlock(packageName) },
                                onWrong = ::wrongCode,
                                onGuest = { guest(packageName) },
                                onClose = { leave(packageName) },
                                faceDown = { false },
                            )
                            // The whole-screen lock must always have a way out: it could
                            // otherwise sit over an incoming call.
                            }
                            if (isWhole) {
                                HirzOutlineButton(
                                    stringResource(R.string.dead_close),
                                    { leave(packageName) },
                                    Modifier.align(Alignment.BottomCenter).systemBarsPadding().padding(8.dp)
                                        .testTag("cover-close"),
                                )
                            }
                        }
                    }
                }
            }
        }

        private fun wrongCode() {
            failures++
            if (!photoTaken && store.current.intruderPhoto) {
                photoTaken = true
                IntruderCamera.capture(service) { saved -> if (!saved) photoTaken = false }
            }
        }
    }

    private class SheetOwner :
        LifecycleOwner,
        ViewModelStoreOwner,
        SavedStateRegistryOwner,
        OnBackPressedDispatcherOwner {

        private val registry = LifecycleRegistry(this)
        private val saved = SavedStateRegistryController.create(this)
        override val lifecycle: Lifecycle get() = registry
        override val viewModelStore = ViewModelStore()
        override val savedStateRegistry: SavedStateRegistry get() = saved.savedStateRegistry
        override val onBackPressedDispatcher = OnBackPressedDispatcher()

        init {
            saved.performAttach()
            saved.performRestore(null)
            registry.currentState = Lifecycle.State.CREATED
        }

        fun resume() {
            registry.currentState = Lifecycle.State.RESUMED
        }

        fun destroy() {
            registry.currentState = Lifecycle.State.DESTROYED
            viewModelStore.clear()
        }
    }

    private companion object {
        const val WHOLE = "whole/"
        const val CONFIRM_MS = 500L
        const val FLAP_MS = 3_000L
        const val FLAP_LIMIT = 3
        const val SLACK = 8
        const val SMALLEST = 0.3f
        const val FLAGS = WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
            WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
            WindowManager.LayoutParams.FLAG_SECURE
    }
}
