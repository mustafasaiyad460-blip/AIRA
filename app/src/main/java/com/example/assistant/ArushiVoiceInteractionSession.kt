package com.example.assistant

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.provider.Settings
import android.service.voice.VoiceInteractionSession
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.core.view.WindowCompat
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.example.ui.theme.ArushiTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Transparent overlay window (TYPE_VOICE_INTERACTION) shown directly over the user's
 * current screen when long-pressing the Power button or swiping from the bottom corner.
 * Never launches MainActivity unless the user explicitly chooses "Open Full App".
 */
class ArushiVoiceInteractionSession(context: Context) : VoiceInteractionSession(context) {

    private val lifecycleOwner = AssistantSessionLifecycleOwner()
    private val overlayController = ArushiOverlayController(context)
    private val isOverlayVisible = mutableStateOf(false)
    private val uiScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var isDismissing = false

    override fun onCreate() {
        super.onCreate()
        lifecycleOwner.onCreate()
        configureTransparentOverlayWindow()
    }

    override fun onCreateContentView(): View {
        configureTransparentOverlayWindow()

        val rootContainer = FrameLayout(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(Color.TRANSPARENT)
        }

        // Attach lifecycle/savedState/viewModel owners to both the session decorView and root
        window?.window?.decorView?.let { decor ->
            decor.setViewTreeLifecycleOwner(lifecycleOwner)
            decor.setViewTreeViewModelStoreOwner(lifecycleOwner)
            decor.setViewTreeSavedStateRegistryOwner(lifecycleOwner)
        }
        rootContainer.setViewTreeLifecycleOwner(lifecycleOwner)
        rootContainer.setViewTreeViewModelStoreOwner(lifecycleOwner)
        rootContainer.setViewTreeSavedStateRegistryOwner(lifecycleOwner)

        val composeView = ComposeView(context).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            setViewTreeLifecycleOwner(lifecycleOwner)
            setViewTreeViewModelStoreOwner(lifecycleOwner)
            setViewTreeSavedStateRegistryOwner(lifecycleOwner)
            setContent {
                ArushiTheme {
                    ArushiAssistantOverlayContent(
                        controller = overlayController,
                        isVisible = isOverlayVisible.value,
                        onDismiss = { dismissSmoothly() },
                        onRequestMicPermission = {
                            val settingsIntent = Intent(
                                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                android.net.Uri.fromParts("package", context.packageName, null)
                            ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                            runCatching { context.startActivity(settingsIntent) }
                            dismissSmoothly()
                        },
                        onOpenFullApp = {
                            overlayController.openFullApp { dismissSmoothly() }
                        },
                        onOpenAssistantSettings = {
                            overlayController.openAssistantSettings { dismissSmoothly() }
                        }
                    )
                }
            }
        }

        rootContainer.addView(composeView)
        return rootContainer
    }

    private fun configureTransparentOverlayWindow() {
        val dlgWindow = window?.window ?: return
        dlgWindow.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dlgWindow.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
        dlgWindow.addFlags(WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN)
        dlgWindow.setLayout(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )
        dlgWindow.setGravity(Gravity.BOTTOM)
        WindowCompat.setDecorFitsSystemWindows(dlgWindow, false)
    }

    override fun onShow(args: Bundle?, showFlags: Int) {
        super.onShow(args, showFlags)
        isDismissing = false
        configureTransparentOverlayWindow()
        lifecycleOwner.onShow()
        isOverlayVisible.value = true
        overlayController.onOverlayShown()
    }

    override fun onHandleScreenshot(screenshot: Bitmap?) {
        overlayController.onScreenshotReceived(screenshot)
    }

    override fun onBackPressed() {
        dismissSmoothly()
    }

    private fun dismissSmoothly() {
        if (isDismissing) return
        isDismissing = true
        isOverlayVisible.value = false
        uiScope.launch {
            delay(190)
            hide()
            isDismissing = false
        }
    }

    override fun onHide() {
        isOverlayVisible.value = false
        overlayController.onOverlayHidden()
        lifecycleOwner.onHide()
        super.onHide()
    }

    override fun onDestroy() {
        isOverlayVisible.value = false
        overlayController.release()
        lifecycleOwner.onDestroy()
        uiScope.cancel()
        super.onDestroy()
    }
}
