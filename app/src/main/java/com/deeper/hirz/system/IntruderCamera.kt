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
import android.hardware.camera2.CaptureRequest
import android.media.ImageReader
import android.os.Handler
import android.os.HandlerThread
import androidx.annotation.VisibleForTesting
import java.io.File
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * One photo from the front camera, with no preview and no flash, kept in Hirz's private
 * storage. Hirz plays no sound; some phones add a shutter sound of their own.
 */
object IntruderCamera {

    private const val TIMEOUT_MS = 6_000L
    private const val SETTLE_MS = 700L
    private val NAME = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss", Locale.US)

    fun directory(context: Context) = File(context.filesDir, "intruder")

    fun fileName(time: LocalDateTime): String = NAME.format(time) + ".jpg"

    fun photos(context: Context): List<File> =
        directory(context).listFiles { file -> file.name.endsWith(".jpg") }?.sortedByDescending { it.name }.orEmpty()

    fun hasPermission(context: Context): Boolean =
        context.checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

    @VisibleForTesting
    internal var shoot: (Context) -> Unit = ::open

    /** Does nothing without the permission; a camera that is busy or missing is ignored. */
    fun capture(context: Context) {
        if (!hasPermission(context)) return
        runCatching { shoot(context.applicationContext) }
    }

    @SuppressLint("MissingPermission") // checked in capture()
    @Suppress("DEPRECATION") // createCaptureSession(List) is the form available from Android 8
    private fun open(context: Context) {
        val manager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
        val id = manager.cameraIdList.firstOrNull {
            manager.getCameraCharacteristics(it).get(CameraCharacteristics.LENS_FACING) ==
                CameraCharacteristics.LENS_FACING_FRONT
        } ?: return
        val info = manager.getCameraCharacteristics(id)
        val sizes = info.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP) ?: return
        val jpeg = sizes.getOutputSizes(ImageFormat.JPEG).orEmpty()
        val large = jpeg.filter { it.width <= 1920 }.maxByOrNull { it.width * it.height }
            ?: jpeg.minByOrNull { it.width * it.height } ?: return
        val small = sizes.getOutputSizes(ImageFormat.YUV_420_888).orEmpty()
            .minByOrNull { it.width * it.height } ?: return

        val thread = HandlerThread("hirz-camera").apply { start() }
        val handler = Handler(thread.looper)
        val still = ImageReader.newInstance(large.width, large.height, ImageFormat.JPEG, 1)
        // Stands in for a preview so exposure can settle; its frames are thrown away.
        val warmUp = ImageReader.newInstance(small.width, small.height, ImageFormat.YUV_420_888, 2)
        var camera: CameraDevice? = null
        var closed = false
        fun close() {
            if (closed) return
            closed = true
            runCatching { camera?.close() }
            still.close()
            warmUp.close()
            thread.quitSafely()
        }

        warmUp.setOnImageAvailableListener({ runCatching { it.acquireLatestImage()?.close() } }, handler)
        still.setOnImageAvailableListener({ reader ->
            runCatching {
                reader.acquireLatestImage()?.use { image ->
                    val buffer = image.planes[0].buffer
                    val bytes = ByteArray(buffer.remaining()).also { buffer.get(it) }
                    val folder = directory(context).apply { mkdirs() }
                    File(folder, fileName(LocalDateTime.now())).writeBytes(bytes)
                }
            }
            close()
        }, handler)
        handler.postDelayed({ close() }, TIMEOUT_MS)

        val session = object : CameraCaptureSession.StateCallback() {
            override fun onConfigured(session: CameraCaptureSession) {
                runCatching {
                    val device = session.device
                    val preview = device.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW)
                    preview.addTarget(warmUp.surface)
                    session.setRepeatingRequest(preview.build(), null, handler)
                    handler.postDelayed({
                        runCatching {
                            val shot = device.createCaptureRequest(CameraDevice.TEMPLATE_STILL_CAPTURE)
                            shot.addTarget(still.surface)
                            shot.set(CaptureRequest.FLASH_MODE, CaptureRequest.FLASH_MODE_OFF)
                            shot.set(
                                CaptureRequest.JPEG_ORIENTATION,
                                info.get(CameraCharacteristics.SENSOR_ORIENTATION) ?: 0,
                            )
                            session.capture(shot.build(), null, handler)
                        }.onFailure { close() }
                    }, SETTLE_MS)
                }.onFailure { close() }
            }

            override fun onConfigureFailed(session: CameraCaptureSession) = close()
        }
        runCatching {
            manager.openCamera(
                id,
                object : CameraDevice.StateCallback() {
                    override fun onOpened(device: CameraDevice) {
                        camera = device
                        runCatching {
                            device.createCaptureSession(listOf(warmUp.surface, still.surface), session, handler)
                        }.onFailure { close() }
                    }

                    override fun onDisconnected(device: CameraDevice) {
                        camera = device
                        close()
                    }

                    override fun onError(device: CameraDevice, error: Int) {
                        camera = device
                        close()
                    }
                },
                handler,
            )
        }.onFailure { close() }
    }
}
