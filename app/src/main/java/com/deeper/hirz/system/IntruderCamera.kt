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
 * Every way it can fail is written to [logFile], which the photos screen offers to share.
 */
object IntruderCamera {

    private const val TIMEOUT_MS = 8_000L
    private const val SETTLE_MS = 700L
    private const val LOG_LIMIT = 16_000
    private val NAME = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss", Locale.US)

    fun directory(context: Context) = File(context.filesDir, "intruder")

    fun fileName(time: LocalDateTime): String = NAME.format(time) + ".jpg"

    fun photos(context: Context): List<File> =
        directory(context).listFiles { file -> file.name.endsWith(".jpg") }?.sortedByDescending { it.name }.orEmpty()

    /** Why the last attempts took no photo. Gone once one is saved. */
    fun logFile(context: Context) = File(File(context.filesDir, "camera-log"), "intruder-camera.txt")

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

    /** One attempt, from opening the camera to closing it. [done] is called exactly once. */
    private class Shot(private val context: Context, private val done: (Boolean) -> Unit) {

        private var thread: HandlerThread? = null
        private lateinit var handler: Handler
        private var device: CameraDevice? = null
        private var still: ImageReader? = null
        private var warmUp: ImageReader? = null
        private var orientation = 0
        private var hasFlash = false
        private var step = "start"
        private var finished = false

        /** Set once the preview stream has been given up on. */
        private var jpegOnly = false

        @SuppressLint("MissingPermission") // checked in capture()
        fun start() {
            guarded("find camera") {
                val manager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
                val id = manager.cameraIdList.firstOrNull {
                    manager.getCameraCharacteristics(it).get(CameraCharacteristics.LENS_FACING) ==
                        CameraCharacteristics.LENS_FACING_FRONT
                } ?: return@guarded fail("no front camera")
                val info = manager.getCameraCharacteristics(id)
                orientation = info.get(CameraCharacteristics.SENSOR_ORIENTATION) ?: 0
                hasFlash = info.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                val sizes = info.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
                    ?: return@guarded fail("the camera lists no stream sizes")
                val jpeg = sizes.getOutputSizes(ImageFormat.JPEG).orEmpty()
                val large: Size = jpeg.filter { it.width <= 1920 }.maxByOrNull { it.width * it.height }
                    ?: jpeg.minByOrNull { it.width * it.height }
                    ?: return@guarded fail("the camera offers no JPEG size")
                val small = sizes.getOutputSizes(ImageFormat.YUV_420_888).orEmpty()
                    .minByOrNull { it.width * it.height }

                val worker = HandlerThread("hirz-camera").apply { start() }
                thread = worker
                handler = Handler(worker.looper)
                still = ImageReader.newInstance(large.width, large.height, ImageFormat.JPEG, 1).apply {
                    setOnImageAvailableListener({ save(it) }, handler)
                }
                // Stands in for a preview so exposure can settle; its frames are thrown away.
                warmUp = small?.let { size ->
                    ImageReader.newInstance(size.width, size.height, ImageFormat.YUV_420_888, 2).apply {
                        setOnImageAvailableListener({ reader -> runCatching { reader.acquireLatestImage()?.close() } }, handler)
                    }
                }
                jpegOnly = warmUp == null
                handler.postDelayed({ fail("nothing came back in time") }, TIMEOUT_MS)

                step = "open camera"
                manager.openCamera(
                    id,
                    object : CameraDevice.StateCallback() {
                        override fun onOpened(camera: CameraDevice) {
                            device = camera
                            configure()
                        }

                        override fun onDisconnected(camera: CameraDevice) {
                            device = camera
                            fail("the camera was taken away")
                        }

                        override fun onError(camera: CameraDevice, error: Int) {
                            device = camera
                            fail("camera error $error")
                        }
                    },
                    handler,
                )
            }
        }

        private fun configure() {
            guarded(if (jpegOnly) "configure JPEG session" else "configure session") {
                val camera = device ?: return@guarded
                val surfaces = listOfNotNull(if (jpegOnly) null else warmUp?.surface, still?.surface)
                val callback = object : CameraCaptureSession.StateCallback() {
                    override fun onConfigured(session: CameraCaptureSession) = onReady(session)

                    override fun onConfigureFailed(session: CameraCaptureSession) =
                        withoutPreview("the camera refused the streams")
                }
                try {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        configureModern(camera, surfaces, callback)
                    } else {
                        @Suppress("DEPRECATION")
                        camera.createCaptureSession(surfaces, callback, handler)
                    }
                } catch (error: Exception) {
                    withoutPreview(error.toString())
                }
            }
        }

        @RequiresApi(Build.VERSION_CODES.P)
        private fun configureModern(
            camera: CameraDevice,
            surfaces: List<Surface>,
            callback: CameraCaptureSession.StateCallback,
        ) {
            camera.createCaptureSession(
                SessionConfiguration(
                    SessionConfiguration.SESSION_REGULAR,
                    surfaces.map { OutputConfiguration(it) },
                    Executor { handler.post(it) },
                    callback,
                ),
            )
        }

        /** The preview only lets exposure settle, so it is the part to give up first. */
        private fun withoutPreview(reason: String) {
            if (finished) return
            if (jpegOnly) return fail(reason)
            log(context, step, "$reason; trying again with the photo stream only")
            jpegOnly = true
            configure()
        }

        private fun onReady(session: CameraCaptureSession) {
            if (finished) return
            if (jpegOnly) return takePhoto(session)
            step = "preview"
            try {
                val preview = session.device.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW)
                preview.addTarget(warmUp!!.surface)
                session.setRepeatingRequest(preview.build(), null, handler)
                handler.postDelayed({ takePhoto(session) }, SETTLE_MS)
            } catch (error: Exception) {
                withoutPreview(error.toString())
            }
        }

        private fun takePhoto(session: CameraCaptureSession) {
            if (finished) return
            guarded("take photo") {
                val shot = session.device.createCaptureRequest(CameraDevice.TEMPLATE_STILL_CAPTURE)
                shot.addTarget(still!!.surface)
                // Some phones turn down the whole request over a flash they do not have.
                if (hasFlash) shot.set(CaptureRequest.FLASH_MODE, CaptureRequest.FLASH_MODE_OFF)
                shot.set(CaptureRequest.JPEG_ORIENTATION, orientation)
                session.capture(
                    shot.build(),
                    object : CameraCaptureSession.CaptureCallback() {
                        override fun onCaptureFailed(
                            session: CameraCaptureSession,
                            request: CaptureRequest,
                            failure: CaptureFailure,
                        ) = fail("the capture failed, reason ${failure.reason}")
                    },
                    handler,
                )
            }
        }

        private fun save(reader: ImageReader) {
            if (finished) return
            guarded("save photo") {
                val image = reader.acquireLatestImage() ?: return@guarded fail("an empty picture came back")
                image.use {
                    val buffer = it.planes[0].buffer
                    val bytes = ByteArray(buffer.remaining()).also { into -> buffer.get(into) }
                    val folder = directory(context).apply { mkdirs() }
                    File(folder, fileName(LocalDateTime.now())).writeBytes(bytes)
                }
                logFile(context).delete()
                finish(true)
            }
        }

        private inline fun guarded(name: String, block: () -> Unit) {
            step = name
            try {
                block()
            } catch (error: Throwable) {
                fail(error.toString())
            }
        }

        private fun fail(reason: String) {
            if (finished) return
            log(context, step, reason)
            finish(false)
        }

        private fun finish(saved: Boolean) {
            if (finished) return
            finished = true
            runCatching { device?.close() }.onFailure { log(context, "close", it.toString()) }
            runCatching { still?.close() }.onFailure { log(context, "close", it.toString()) }
            runCatching { warmUp?.close() }.onFailure { log(context, "close", it.toString()) }
            thread?.quitSafely()
            done(saved)
        }
    }
}
