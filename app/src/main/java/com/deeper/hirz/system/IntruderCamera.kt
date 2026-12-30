package com.deeper.hirz.system

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.ImageFormat
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CaptureFailure
import android.hardware.camera2.CaptureRequest
import android.hardware.camera2.params.OutputConfiguration
import android.hardware.camera2.params.SessionConfiguration
import android.media.ImageReader
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.util.Size
import android.view.Surface
import androidx.annotation.RequiresApi
import androidx.annotation.VisibleForTesting
import java.io.File
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.Executor

/**
 * One photo from the front camera, with no preview and no flash, kept in Hirz's private
 * storage. Hirz plays no sound; some phones add a shutter sound of their own.
 *
 * The session is the plainest there is: one JPEG surface and nothing else. If it does not
 * come back, the camera is closed and opened again with the other way of asking.
 *
 * What happened is written to [logFile], which the photos screen offers to share. The lock
 * writes to the same file (see LockTrace), so nothing here may delete it.
 */
object IntruderCamera {

    private const val CONFIGURE_TIMEOUT_MS = 6_000L
    private const val CAPTURE_TIMEOUT_MS = 6_000L
    private const val RETRY_WAIT_MS = 1_000L
    /** With no preview, the first frames can be dark: take a few and keep the last. */
    private const val FRAMES = 4
    private const val LOG_LIMIT = 16_000
    private val NAME = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss", Locale.US)

    fun directory(context: Context) = File(context.filesDir, "intruder")

    fun fileName(time: LocalDateTime): String = NAME.format(time) + ".jpg"

    fun photos(context: Context): List<File> =
        directory(context).listFiles { file -> file.name.endsWith(".jpg") }?.sortedByDescending { it.name }.orEmpty()

    /** The diagnostic file: the camera and the lock both write to it. */
    fun logFile(context: Context) = File(File(context.filesDir, "camera-log"), "intruder-camera.txt")

    @Synchronized
    fun log(context: Context, step: String, detail: String) {
        runCatching {
            val file = logFile(context)
            file.parentFile?.mkdirs()
            val before = if (file.exists()) file.readText() else
                Build.MANUFACTURER + " " + Build.MODEL + ", Android " + Build.VERSION.RELEASE + "\n"
            val line = NAME.format(LocalDateTime.now()) + "  " + step + ": " + detail + "\n"
            file.writeText((before + line).takeLast(LOG_LIMIT))
        }
    }

    fun hasPermission(context: Context): Boolean =
        context.checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

    /** Starts one attempt and reports, on the camera's thread or the caller's, whether a photo was saved. */
    @VisibleForTesting
    internal var shoot: (Context, (Boolean) -> Unit) -> Unit = ::open

    /** [onResult] arrives on the main thread. */
    fun capture(context: Context, onResult: (Boolean) -> Unit = {}) {
        val app = context.applicationContext
        val main = Handler(Looper.getMainLooper())
        val done: (Boolean) -> Unit = { saved -> main.post { onResult(saved) } }
        if (!hasPermission(app)) {
            log(app, "permission", "the camera permission is not granted")
            done(false)
            return
        }
        try {
            shoot(app, done)
        } catch (error: Throwable) {
            log(app, "start", error.toString())
            done(false)
        }
    }

    @VisibleForTesting
    internal fun open(context: Context, done: (Boolean) -> Unit) = Shot(context, done).start()

    /** The two ways of asking for a session, in the order they are tried. */
    private enum class Form(val label: String) { LIST("list"), CONFIGURATION("session-configuration") }

    /** One photo, from finding the camera to closing it. [done] is called exactly once. */
    private class Shot(private val context: Context, private val done: (Boolean) -> Unit) {

        private val forms = listOf(
            Form.LIST,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) Form.CONFIGURATION else Form.LIST,
        )
        private var thread: HandlerThread? = null
        private lateinit var handler: Handler
        private lateinit var manager: CameraManager
        private lateinit var cameraId: String
        private lateinit var size: Size
        private var orientation = 0

        /** Counts the attempts, so a late answer from a closed one is ignored. */
        private var attempt = 0
        private var device: CameraDevice? = null
        private var still: ImageReader? = null
        private var deadline: Runnable? = null
        private var last: ByteArray? = null
        private var frames = 0
        private var step = "start"
        private var finished = false

        fun start() {
            guarded("find camera") {
                manager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
                val facing = manager.cameraIdList.associateWith {
                    manager.getCameraCharacteristics(it).get(CameraCharacteristics.LENS_FACING)
                }
                log(context, "cameras", facing.entries.joinToString(" ") { it.key + "=" + facingName(it.value) })
                cameraId = facing.entries.firstOrNull { it.value == CameraCharacteristics.LENS_FACING_FRONT }?.key
                    ?: return@guarded fail("no front camera")
                val info = manager.getCameraCharacteristics(cameraId)
                orientation = info.get(CameraCharacteristics.SENSOR_ORIENTATION) ?: 0
                val jpeg = info.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
                    ?.getOutputSizes(ImageFormat.JPEG).orEmpty()
                size = jpeg.filter { it.width <= 1920 }.maxByOrNull { it.width * it.height }
                    ?: jpeg.minByOrNull { it.width * it.height }
                    ?: return@guarded fail("the camera offers no JPEG size")
                log(
                    context,
                    "camera",
                    "id=$cameraId facing=front level=" +
                        levelName(info.get(CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL)) +
                        " orientation=$orientation" +
                        " pixels=" + info.get(CameraCharacteristics.SENSOR_INFO_PIXEL_ARRAY_SIZE) +
                        " active=" + info.get(CameraCharacteristics.SENSOR_INFO_ACTIVE_ARRAY_SIZE) +
                        " chosen=$size jpeg=" + jpeg.joinToString(","),
                )
                val worker = HandlerThread("hirz-camera").apply { start() }
                thread = worker
                handler = Handler(worker.looper)
                handler.post { open() }
            }
        }

        @SuppressLint("MissingPermission") // checked in capture()
        private fun open() {
            if (finished) return
            val mine = attempt
            guarded("open camera") {
                still = ImageReader.newInstance(size.width, size.height, ImageFormat.JPEG, 2).apply {
                    setOnImageAvailableListener({ if (mine == attempt) receive(it) }, handler)
                }
                within(CONFIGURE_TIMEOUT_MS) { retry("nothing came back in time") }
                manager.openCamera(
                    cameraId,
                    object : CameraDevice.StateCallback() {
                        override fun onOpened(camera: CameraDevice) {
                            if (finished || mine != attempt) return camera.close()
                            device = camera
                            configure(camera, mine)
                        }

                        override fun onDisconnected(camera: CameraDevice) {
                            camera.close()
                            if (mine == attempt) retry("the camera was taken away")
                        }

                        override fun onError(camera: CameraDevice, error: Int) {
                            camera.close()
                            if (mine == attempt) retry("camera error $error")
                        }
                    },
                    handler,
                )
            }
        }

        private fun configure(camera: CameraDevice, mine: Int) {
            guarded("create session") {
                val surface = still!!.surface
                val callback = object : CameraCaptureSession.StateCallback() {
                    override fun onConfigured(session: CameraCaptureSession) {
                        if (finished || mine != attempt) return
                        within(CAPTURE_TIMEOUT_MS) { keepOrRetry("no picture came back") }
                        takePhoto(session, mine)
                    }

                    override fun onConfigureFailed(session: CameraCaptureSession) {
                        if (mine == attempt) retry("the camera refused the stream")
                    }
                }
                if (forms[mine] == Form.CONFIGURATION && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    configureWithObject(camera, surface, callback)
                } else {
                    @Suppress("DEPRECATION")
                    camera.createCaptureSession(listOf(surface), callback, handler)
                }
                // A timeout from here on means the call returned and the camera never answered.
                if (step == "create session") step = "wait for session"
            }
        }

        @RequiresApi(Build.VERSION_CODES.P)
        private fun configureWithObject(
            camera: CameraDevice,
            surface: Surface,
            callback: CameraCaptureSession.StateCallback,
        ) {
            camera.createCaptureSession(
                SessionConfiguration(
                    SessionConfiguration.SESSION_REGULAR,
                    listOf(OutputConfiguration(surface)),
                    Executor { handler.post(it) },
                    callback,
                ),
            )
        }

        private fun takePhoto(session: CameraCaptureSession, mine: Int) {
            if (finished || mine != attempt) return
            guarded("take photo") {
                val shot = session.device.createCaptureRequest(CameraDevice.TEMPLATE_STILL_CAPTURE)
                shot.addTarget(still!!.surface)
                // Exposure on, and never with a flash.
                shot.set(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_ON)
                shot.set(CaptureRequest.JPEG_ORIENTATION, orientation)
                session.capture(
                    shot.build(),
                    object : CameraCaptureSession.CaptureCallback() {
                        override fun onCaptureFailed(
                            session: CameraCaptureSession,
                            request: CaptureRequest,
                            failure: CaptureFailure,
                        ) {
                            if (mine == attempt) keepOrRetry("the capture failed, reason ${failure.reason}")
                        }
                    },
                    handler,
                )
                pending = session
            }
        }

        private var pending: CameraCaptureSession? = null

        private fun receive(reader: ImageReader) {
            if (finished) return
            guarded("read photo") {
                val image = reader.acquireLatestImage() ?: return@guarded
                image.use {
                    val buffer = it.planes[0].buffer
                    last = ByteArray(buffer.remaining()).also { into -> buffer.get(into) }
                }
                frames++
                val session = pending
                if (frames < FRAMES && session != null) takePhoto(session, attempt) else write()
            }
        }

        private fun write() {
            val bytes = last ?: return retry("an empty picture came back")
            guarded("save photo") {
                val folder = directory(context).apply { mkdirs() }
                File(folder, fileName(LocalDateTime.now())).writeBytes(bytes)
                log(context, "saved", "with the ${forms[attempt].label} form, frames=$frames")
                finish(true)
            }
        }

        private fun keepOrRetry(reason: String) = if (last != null) write() else retry(reason)

        private fun within(millis: Long, otherwise: () -> Unit) {
            deadline?.let(handler::removeCallbacks)
            deadline = Runnable { if (!finished) otherwise() }.also { handler.postDelayed(it, millis) }
        }

        /** Closes the camera and, if there is another way to ask, asks that way after a pause. */
        private fun retry(reason: String) {
            if (finished) return
            log(context, step, "${forms[attempt].label} form: $reason")
            release()
            attempt++
            if (attempt >= forms.size) return finish(false)
            handler.postDelayed({ open() }, RETRY_WAIT_MS)
        }

        private fun release() {
            deadline?.let(handler::removeCallbacks)
            pending = null
            last = null
            frames = 0
            runCatching { device?.close() }.onFailure { log(context, "close", it.toString()) }
            runCatching { still?.close() }.onFailure { log(context, "close", it.toString()) }
            device = null
            still = null
        }

        private inline fun guarded(name: String, block: () -> Unit) {
            step = name
            try {
                block()
            } catch (error: Throwable) {
                if (thread == null || !::size.isInitialized) fail(error.toString()) else retry(error.toString())
            }
        }

        /** Something no second attempt would change. */
        private fun fail(reason: String) {
            if (finished) return
            log(context, step, reason)
            finish(false)
        }

        private fun finish(saved: Boolean) {
            if (finished) return
            finished = true
            if (thread != null) release()
            thread?.quitSafely()
            done(saved)
        }

        private fun facingName(value: Int?) = when (value) {
            CameraCharacteristics.LENS_FACING_FRONT -> "front"
            CameraCharacteristics.LENS_FACING_BACK -> "back"
            else -> "other($value)"
        }

        private fun levelName(value: Int?) = when (value) {
            CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_LEGACY -> "LEGACY"
            CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_LIMITED -> "LIMITED"
            CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_FULL -> "FULL"
            CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_3 -> "LEVEL_3"
            else -> "other($value)"
        }
    }
}
