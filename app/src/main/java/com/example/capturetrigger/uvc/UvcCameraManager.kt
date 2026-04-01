package com.example.capturetrigger.uvc

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.hardware.usb.UsbDevice
import android.os.Environment
import android.os.SystemClock
import android.provider.MediaStore
import android.util.Log
import android.view.SurfaceView
import com.jiangdg.usb.USBMonitor
import com.jiangdg.uvc.UVCCamera
import java.io.ByteArrayOutputStream
import java.util.concurrent.atomic.AtomicReference

class UvcCameraManager(
    private val context: Context,
    private val listener: Listener? = null
) {

    interface Listener {
        fun onStatus(message: String)
        fun onError(message: String)
        fun onPhotoSaved(path: String)
        fun onPreviewBitmap(bitmap: Bitmap)
    }

    private var camera: UVCCamera? = null
    private var usbMonitor: USBMonitor? = null
    private var surfaceView: SurfaceView? = null
    private val tag = "UVC_MANAGER"
    private val lastBitmapRef = AtomicReference<Bitmap?>(null)

    fun initialize() {
        try {
            usbMonitor = USBMonitor(context, object : USBMonitor.OnDeviceConnectListener {
                override fun onAttach(device: UsbDevice) {
                    Log.d(tag, "Camera rilevata: ${device.deviceName}")
                    listener?.onStatus("Camera rilevata")
                    usbMonitor?.requestPermission(device)
                }

                override fun onDetach(device: UsbDevice) {
                    Log.d(tag, "Camera staccata")
                    closeCamera()
                    listener?.onStatus("Camera staccata")
                }

                override fun onConnect(device: UsbDevice, ctrlBlock: USBMonitor.UsbControlBlock, createNew: Boolean) {
                    Log.d(tag, "Connessione camera...")
                    openCamera(ctrlBlock)
                }

                override fun onDisconnect(device: UsbDevice, ctrlBlock: USBMonitor.UsbControlBlock) {
                    closeCamera()
                }

                override fun onCancel(device: UsbDevice?) {
                    listener?.onError("Permesso negato")
                }
            })
            usbMonitor?.register()
            listener?.onStatus("Monitor USB attivo")
        } catch (e: Exception) {
            Log.e(tag, "Errore init: ${e.message}")
            listener?.onError(e.message.orEmpty())
        }
    }

    private fun openCamera(ctrlBlock: USBMonitor.UsbControlBlock) {
        try {
            closeCamera()
            camera = UVCCamera()
            camera?.open(ctrlBlock)

            // ⭐ Prova MJPEG (no bug)
            try {
                camera?.setPreviewSize(320, 240, UVCCamera.FRAME_FORMAT_MJPEG)
                Log.d(tag, "MJPEG OK")
                listener?.onStatus("MJPEG 320x240 OK")
            } catch (e: Exception) {
                // Fallback YUYV
                camera?.setPreviewSize(320, 240, UVCCamera.FRAME_FORMAT_YUYV)
                Log.d(tag, "YUYV OK")
                listener?.onStatus("YUYV 320x240 OK")
            }

            if (surfaceView != null) {
                startPreview()
            }
        } catch (e: Exception) {
            Log.e(tag, "Errore apertura: ${e.message}")
            listener?.onError(e.message.orEmpty())
        }
    }

    fun openPreview(surface: SurfaceView) {
        surfaceView = surface
        try {
            camera?.setPreviewDisplay(surface.holder)
            startPreview()
        } catch (e: Exception) {
            Log.e(tag, "Errore preview: ${e.message}")
            listener?.onError(e.message.orEmpty())
        }
    }

    private fun startPreview() {
        try {
            camera?.startPreview()
            Log.d(tag, "Preview avviata")
            listener?.onStatus("Preview OK")
        } catch (e: Exception) {
            Log.e(tag, "Errore start: ${e.message}")
            listener?.onError(e.message.orEmpty())
        }
    }

    fun closeCamera() {
        try {
            camera?.stopPreview()
            camera?.destroy()
            camera = null
        } catch (e: Exception) {
            Log.e(tag, "Errore close: ${e.message}")
        }
    }

    fun release() {
        closeCamera()
        try {
            usbMonitor?.unregister()
            usbMonitor?.destroy()
        } catch (e: Exception) {
            Log.e(tag, "Errore release: ${e.message}")
        }
    }

    fun capturePhoto() {
        listener?.onError("Cattura non supportata in questa versione")
    }
}