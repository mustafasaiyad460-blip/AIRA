package com.example.audio

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioTrack
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.atomic.AtomicLong

enum class AudioOutputMode(val label: String) {
    SPEAKER("Speaker"),
    EARPHONE("Earphone")
}

data class AudioDeviceOption(
    val id: Int,
    val label: String,
    val type: Int,
    val isExternal: Boolean,
    val isBluetooth: Boolean,
    val isWiredOrUsb: Boolean
)

data class AudioToastEvent(
    val id: Long,
    val message: String,
    val isWarning: Boolean = false
)

data class AudioRouteState(
    val mode: AudioOutputMode = AudioOutputMode.SPEAKER,
    val activeMicLabel: String = "Phone Built-in Mic",
    val activeMicId: Int? = null,
    val activeOutputLabel: String = "Phone Speaker",
    val activeOutputId: Int? = null,
    val manualMicOverrideId: Int? = null,
    val availableInputs: List<AudioDeviceOption> = emptyList(),
    val availableOutputs: List<AudioDeviceOption> = emptyList(),
    val earphoneConnected: Boolean = false,
    val connectedEarphoneName: String? = null,
    val outputRoutingHint: String? = null,
    val toastEvent: AudioToastEvent? = null
)

class AudioRouteManager(
    private val context: Context,
    private val logger: PipelineLogger,
    private val onActiveRouteChanged: (input: AudioDeviceInfo?, output: AudioDeviceInfo?, shouldRestartMic: Boolean) -> Unit
) {
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val mainHandler = Handler(Looper.getMainLooper())
    private val toastSeq = AtomicLong(0L)

    private var callbackRegistered = false
    private var lastExternalCount = 0
    private var currentMode: AudioOutputMode = AudioOutputMode.SPEAKER
    private var manualMicOverrideId: Int? = null

    private val _state = MutableStateFlow(AudioRouteState())
    val state: StateFlow<AudioRouteState> = _state.asStateFlow()

    private val deviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
            val addedExternal = addedDevices.orEmpty().any { isExternalAudioDevice(it.type) }
            handleDeviceInventoryChange(eventHint = if (addedExternal) "added_external" else "added")
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
            val removedExternal = removedDevices.orEmpty().any { isExternalAudioDevice(it.type) }
            handleDeviceInventoryChange(eventHint = if (removedExternal) "removed_external" else "removed")
        }
    }

    init {
        refreshDevices(emitToastOnChange = false, applyAndRestart = false)
        registerDeviceCallback()
    }

    private fun registerDeviceCallback() {
        if (callbackRegistered || audioManager == null) return
        try {
            audioManager.registerAudioDeviceCallback(deviceCallback, mainHandler)
            callbackRegistered = true
            logger.log("AUDIO_ROUTE", "Registered real-time AudioDeviceCallback listener")
        } catch (e: Exception) {
            logger.log("AUDIO_ROUTE", "Failed registering AudioDeviceCallback", isError = true, throwable = e)
        }
    }

    private fun handleDeviceInventoryChange(eventHint: String) {
        val inputs = queryDevices(AudioManager.GET_DEVICES_INPUTS)
        val outputs = queryDevices(AudioManager.GET_DEVICES_OUTPUTS)
        val externalInputs = inputs.filter { isExternalAudioDevice(it.type) }
        val externalOutputs = outputs.filter { isExternalAudioDevice(it.type) }
        val hasExternalNow = externalInputs.isNotEmpty() || externalOutputs.isNotEmpty()
        val prevCount = lastExternalCount
        val currentCount = maxOf(externalInputs.size, externalOutputs.size)
        lastExternalCount = currentCount

        var toastMessage: String? = null
        var toastWarning = false
        var shouldRestart = false

        // Clear manual mic override if that device was unplugged
        if (manualMicOverrideId != null && inputs.none { it.id == manualMicOverrideId }) {
            manualMicOverrideId = null
            shouldRestart = true
        }

        if (eventHint == "added_external" || (hasExternalNow && prevCount == 0 && currentCount > 0)) {
            val earphoneName = resolveEarphoneDisplayName(externalInputs, externalOutputs)
            currentMode = AudioOutputMode.EARPHONE
            manualMicOverrideId = null
            toastMessage = "$earphoneName connected • Switched to Earphone Mode"
            shouldRestart = true
            logger.log("AUDIO_ROUTE", toastMessage)
        } else if ((eventHint == "removed_external" || !hasExternalNow) && prevCount > 0 && !hasExternalNow) {
            currentMode = AudioOutputMode.SPEAKER
            manualMicOverrideId = null
            toastMessage = "Earphones disconnected • Switched to Phone Speaker"
            toastWarning = true
            shouldRestart = true
            logger.log("AUDIO_ROUTE", toastMessage)
        }

        updateSnapshotAndApply(
            rawInputs = inputs,
            rawOutputs = outputs,
            applySystemRoute = shouldRestart,
            restartMic = shouldRestart,
            toastMsg = toastMessage,
            toastWarning = toastWarning
        )
    }

    fun refreshDevices(emitToastOnChange: Boolean = false, applyAndRestart: Boolean = false) {
        val inputs = queryDevices(AudioManager.GET_DEVICES_INPUTS)
        val outputs = queryDevices(AudioManager.GET_DEVICES_OUTPUTS)
        val externalInputs = inputs.filter { isExternalAudioDevice(it.type) }
        val externalOutputs = outputs.filter { isExternalAudioDevice(it.type) }
        val hasExternal = externalInputs.isNotEmpty() || externalOutputs.isNotEmpty()
        val prevCount = lastExternalCount
        lastExternalCount = maxOf(externalInputs.size, externalOutputs.size)

        if (!emitToastOnChange && prevCount == 0 && hasExternal) {
            currentMode = AudioOutputMode.EARPHONE
        }

        val toast = if (emitToastOnChange) {
            if (hasExternal && prevCount == 0) {
                "${resolveEarphoneDisplayName(externalInputs, externalOutputs)} detected"
            } else if (!hasExternal && prevCount > 0) {
                "Earphones disconnected • Using Phone Speaker"
            } else {
                "Audio devices refreshed (${inputs.size} mic${if (inputs.size == 1) "" else "s"})"
            }
        } else {
            null
        }

        updateSnapshotAndApply(
            rawInputs = inputs,
            rawOutputs = outputs,
            applySystemRoute = applyAndRestart,
            restartMic = applyAndRestart,
            toastMsg = toast,
            toastWarning = false
        )
    }

    fun setAudioMode(mode: AudioOutputMode) {
        currentMode = mode
        manualMicOverrideId = null
        val inputs = queryDevices(AudioManager.GET_DEVICES_INPUTS)
        val outputs = queryDevices(AudioManager.GET_DEVICES_OUTPUTS)
        val hasExternal = inputs.any { isExternalAudioDevice(it.type) } ||
            outputs.any { isExternalAudioDevice(it.type) }

        val toast = when {
            mode == AudioOutputMode.SPEAKER -> "Switched to Phone Speaker"
            hasExternal -> "Switched to Earphone Mode"
            else -> "Earphone Mode selected • No headset detected yet"
        }
        val warning = mode == AudioOutputMode.EARPHONE && !hasExternal

        updateSnapshotAndApply(
            rawInputs = inputs,
            rawOutputs = outputs,
            applySystemRoute = true,
            restartMic = true,
            toastMsg = toast,
            toastWarning = warning
        )
    }

    fun selectManualMicrophone(deviceId: Int?) {
        manualMicOverrideId = deviceId
        val inputs = queryDevices(AudioManager.GET_DEVICES_INPUTS)
        val outputs = queryDevices(AudioManager.GET_DEVICES_OUTPUTS)
        val chosen = if (deviceId != null) inputs.firstOrNull { it.id == deviceId } else null

        if (chosen != null) {
            currentMode = if (isExternalAudioDevice(chosen.type)) {
                AudioOutputMode.EARPHONE
            } else {
                AudioOutputMode.SPEAKER
            }
        }

        val toast = if (chosen != null) {
            "Active Mic: ${formatDeviceLabel(chosen, isInput = true)}"
        } else {
            "Microphone set to Auto (${currentMode.label} Mode)"
        }

        updateSnapshotAndApply(
            rawInputs = inputs,
            rawOutputs = outputs,
            applySystemRoute = true,
            restartMic = true,
            toastMsg = toast,
            toastWarning = false
        )
    }

    fun applyActiveSystemRoute(): Pair<AudioDeviceInfo?, AudioDeviceInfo?> {
        val inputs = queryDevices(AudioManager.GET_DEVICES_INPUTS)
        val outputs = queryDevices(AudioManager.GET_DEVICES_OUTPUTS)
        val (selectedIn, selectedOut, hint) = applyRoutingInternal(inputs, outputs)
        _state.value = _state.value.copy(
            activeMicId = selectedIn?.id,
            activeMicLabel = selectedIn?.let { formatDeviceLabel(it, isInput = true) }
                ?: defaultMicLabel(currentMode),
            activeOutputId = selectedOut?.id,
            activeOutputLabel = selectedOut?.let { formatDeviceLabel(it, isInput = false) }
                ?: defaultOutputLabel(currentMode),
            outputRoutingHint = hint
        )
        return selectedIn to selectedOut
    }

    fun getPreferredInputDevice(): AudioDeviceInfo? {
        val inputs = queryDevices(AudioManager.GET_DEVICES_INPUTS)
        return chooseInputDevice(inputs)
    }

    fun getPreferredOutputDevice(): AudioDeviceInfo? {
        val outputs = queryDevices(AudioManager.GET_DEVICES_OUTPUTS)
        return chooseOutputDevice(outputs)
    }

    fun applyPreferredInput(record: AudioRecord) {
        val target = getPreferredInputDevice() ?: return
        runCatching {
            val ok = record.setPreferredDevice(target)
            logger.log(
                "AUDIO_ROUTE",
                "AudioRecord.setPreferredDevice(${formatDeviceLabel(target, isInput = true)}) -> $ok"
            )
        }.onFailure { err ->
            logger.log("AUDIO_ROUTE", "Failed setting preferred mic device", isError = true, throwable = err)
        }
    }

    fun applyPreferredOutput(track: AudioTrack) {
        val target = getPreferredOutputDevice() ?: return
        runCatching {
            val ok = track.setPreferredDevice(target)
            logger.log(
                "AUDIO_ROUTE",
                "AudioTrack.setPreferredDevice(${formatDeviceLabel(target, isInput = false)}) -> $ok"
            )
        }.onFailure { err ->
            logger.log("AUDIO_ROUTE", "Failed setting preferred output device", isError = true, throwable = err)
        }
    }

    fun dismissToast(toastId: Long) {
        val current = _state.value
        if (current.toastEvent?.id == toastId) {
            _state.value = current.copy(toastEvent = null)
        }
    }

    fun hasBluetoothConnectPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun release() {
        val am = audioManager
        if (callbackRegistered && am != null) {
            runCatching { am.unregisterAudioDeviceCallback(deviceCallback) }
            callbackRegistered = false
        }
        clearSystemCommunicationRoute()
    }

    private fun updateSnapshotAndApply(
        rawInputs: List<AudioDeviceInfo>,
        rawOutputs: List<AudioDeviceInfo>,
        applySystemRoute: Boolean,
        restartMic: Boolean,
        toastMsg: String?,
        toastWarning: Boolean
    ) {
        val inputOptions = buildDeviceOptions(rawInputs, isInput = true)
        val outputOptions = buildDeviceOptions(rawOutputs, isInput = false)
        val externalInputs = rawInputs.filter { isExternalAudioDevice(it.type) }
        val externalOutputs = rawOutputs.filter { isExternalAudioDevice(it.type) }
        val earphoneConnected = externalInputs.isNotEmpty() || externalOutputs.isNotEmpty()
        val earphoneName = if (earphoneConnected) {
            resolveEarphoneDisplayName(externalInputs, externalOutputs)
        } else {
            null
        }

        val selectedIn: AudioDeviceInfo?
        val selectedOut: AudioDeviceInfo?
        val hint: String?

        if (applySystemRoute) {
            val result = applyRoutingInternal(rawInputs, rawOutputs)
            selectedIn = result.first
            selectedOut = result.second
            hint = result.third
        } else {
            selectedIn = chooseInputDevice(rawInputs)
            selectedOut = chooseOutputDevice(rawOutputs)
            hint = if (currentMode == AudioOutputMode.EARPHONE && !earphoneConnected) {
                "No wired or Bluetooth earphones connected"
            } else {
                null
            }
        }

        val nextToast = toastMsg?.let {
            AudioToastEvent(
                id = toastSeq.incrementAndGet(),
                message = it,
                isWarning = toastWarning
            )
        } ?: _state.value.toastEvent

        _state.value = AudioRouteState(
            mode = currentMode,
            activeMicLabel = selectedIn?.let { formatDeviceLabel(it, isInput = true) }
                ?: defaultMicLabel(currentMode),
            activeMicId = selectedIn?.id,
            activeOutputLabel = selectedOut?.let { formatDeviceLabel(it, isInput = false) }
                ?: defaultOutputLabel(currentMode),
            activeOutputId = selectedOut?.id,
            manualMicOverrideId = manualMicOverrideId,
            availableInputs = inputOptions,
            availableOutputs = outputOptions,
            earphoneConnected = earphoneConnected,
            connectedEarphoneName = earphoneName,
            outputRoutingHint = hint,
            toastEvent = nextToast
        )

        if (restartMic) {
            onActiveRouteChanged(selectedIn, selectedOut, true)
        }
    }

    private fun applyRoutingInternal(
        inputs: List<AudioDeviceInfo>,
        outputs: List<AudioDeviceInfo>
    ): Triple<AudioDeviceInfo?, AudioDeviceInfo?, String?> {
        val selectedIn = chooseInputDevice(inputs)
        val selectedOut = chooseOutputDevice(outputs)
        val am = audioManager ?: return Triple(selectedIn, selectedOut, "Audio service unavailable")

        var hint: String? = null

        try {
            am.mode = AudioManager.MODE_IN_COMMUNICATION
            val wantsSpeaker = currentMode == AudioOutputMode.SPEAKER

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val commDevices = am.availableCommunicationDevices
                val targetComm = if (wantsSpeaker) {
                    commDevices.firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER }
                } else {
                    commDevices.firstOrNull {
                        it.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                            it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                            it.type == AudioDeviceInfo.TYPE_USB_HEADSET ||
                            it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                            it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                            it.type == AudioDeviceInfo.TYPE_HEARING_AID
                    } ?: commDevices.firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_EARPIECE }
                }

                if (targetComm != null) {
                    val routed = am.setCommunicationDevice(targetComm)
                    logger.log(
                        "AUDIO_ROUTE",
                        "setCommunicationDevice(${formatDeviceLabel(targetComm, isInput = false)}) -> $routed"
                    )
                    if (!routed) {
                        hint = "Mic switched. Adjust output device in Android settings if needed."
                    } else if (!wantsSpeaker && !isExternalAudioDevice(targetComm.type)) {
                        hint = "No earphones connected • Using earpiece"
                    }
                } else if (!wantsSpeaker) {
                    am.clearCommunicationDevice()
                    hint = "Connect wired or Bluetooth earphones for headset output"
                }
            } else {
                @Suppress("DEPRECATION")
                if (wantsSpeaker) {
                    if (am.isBluetoothScoOn) {
                        am.stopBluetoothSco()
                        am.isBluetoothScoOn = false
                    }
                    am.isSpeakerphoneOn = true
                } else {
                    am.isSpeakerphoneOn = false
                    val hasBtSco = outputs.any { it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO } ||
                        inputs.any { it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO }
                    if (hasBtSco) {
                        runCatching {
                            am.startBluetoothSco()
                            am.isBluetoothScoOn = true
                        }.onFailure {
                            hint = "Mic switched. Enable Bluetooth headset audio in system settings if needed."
                        }
                    } else if (outputs.none { isExternalAudioDevice(it.type) }) {
                        hint = "No earphones connected • Using earpiece"
                    }
                }
                logger.log(
                    "AUDIO_ROUTE",
                    "Legacy routing applied (mode=${currentMode.name}, speaker=${am.isSpeakerphoneOn})"
                )
            }
        } catch (se: SecurityException) {
            logger.log("AUDIO_ROUTE", "Bluetooth routing permission denied; keeping mic preference", isError = true, throwable = se)
            hint = "Mic switched. Grant Nearby Devices permission or switch output in system settings."
        } catch (e: Exception) {
            logger.log("AUDIO_ROUTE", "Output routing fallback active", isError = true, throwable = e)
            hint = "Mic switched. Change audio output in system settings if needed."
        }

        return Triple(selectedIn, selectedOut, hint)
    }

    private fun clearSystemCommunicationRoute() {
        val am = audioManager ?: return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                am.clearCommunicationDevice()
            } else {
                @Suppress("DEPRECATION")
                if (am.isBluetoothScoOn) {
                    am.stopBluetoothSco()
                    am.isBluetoothScoOn = false
                }
            }
        }
    }

    private fun queryDevices(flags: Int): List<AudioDeviceInfo> {
        val am = audioManager ?: return emptyList()
        return runCatching {
            am.getDevices(flags)
                .filter { isSelectableDevice(it, isInput = flags == AudioManager.GET_DEVICES_INPUTS) }
        }.getOrDefault(emptyList())
    }

    private fun isSelectableDevice(device: AudioDeviceInfo, isInput: Boolean): Boolean {
        return when (device.type) {
            AudioDeviceInfo.TYPE_BUILTIN_MIC,
            AudioDeviceInfo.TYPE_BUILTIN_SPEAKER,
            AudioDeviceInfo.TYPE_BUILTIN_EARPIECE,
            AudioDeviceInfo.TYPE_WIRED_HEADSET,
            AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
            AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
            AudioDeviceInfo.TYPE_USB_DEVICE -> true
            else -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                    device.type == AudioDeviceInfo.TYPE_USB_HEADSET
                ) {
                    true
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                    (device.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                        device.type == AudioDeviceInfo.TYPE_BLE_SPEAKER ||
                        device.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER_SAFE)
                ) {
                    true
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P &&
                    device.type == AudioDeviceInfo.TYPE_HEARING_AID
                ) {
                    true
                } else {
                    !isInput && device.type == AudioDeviceInfo.TYPE_AUX_LINE
                }
            }
        }
    }

    private fun chooseInputDevice(inputs: List<AudioDeviceInfo>): AudioDeviceInfo? {
        if (inputs.isEmpty()) return null
        manualMicOverrideId?.let { overrideId ->
            inputs.firstOrNull { it.id == overrideId }?.let { return it }
        }
        return if (currentMode == AudioOutputMode.EARPHONE) {
            inputs.firstOrNull { isBluetoothType(it.type) }
                ?: inputs.firstOrNull { isWiredOrUsbType(it.type) }
                ?: inputs.firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_MIC }
                ?: inputs.firstOrNull()
        } else {
            inputs.firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_MIC }
                ?: inputs.firstOrNull()
        }
    }

    private fun chooseOutputDevice(outputs: List<AudioDeviceInfo>): AudioDeviceInfo? {
        if (outputs.isEmpty()) return null
        return if (currentMode == AudioOutputMode.EARPHONE) {
            outputs.firstOrNull { isBluetoothType(it.type) }
                ?: outputs.firstOrNull { isWiredOrUsbType(it.type) }
                ?: outputs.firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_EARPIECE }
                ?: outputs.firstOrNull()
        } else {
            outputs.firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER }
                ?: outputs.firstOrNull()
        }
    }

    private fun buildDeviceOptions(devices: List<AudioDeviceInfo>, isInput: Boolean): List<AudioDeviceOption> {
        return devices
            .distinctBy { it.id }
            .map { dev ->
                AudioDeviceOption(
                    id = dev.id,
                    label = formatDeviceLabel(dev, isInput = isInput),
                    type = dev.type,
                    isExternal = isExternalAudioDevice(dev.type),
                    isBluetooth = isBluetoothType(dev.type),
                    isWiredOrUsb = isWiredOrUsbType(dev.type)
                )
            }
            .sortedWith(
                compareByDescending<AudioDeviceOption> { it.isExternal }
                    .thenBy { it.label }
            )
    }

    private fun resolveEarphoneDisplayName(
        externalInputs: List<AudioDeviceInfo>,
        externalOutputs: List<AudioDeviceInfo>
    ): String {
        val preferred = externalOutputs.firstOrNull { isBluetoothType(it.type) }
            ?: externalInputs.firstOrNull { isBluetoothType(it.type) }
            ?: externalOutputs.firstOrNull()
            ?: externalInputs.firstOrNull()
        return if (preferred != null) {
            val clean = formatDeviceLabel(preferred, isInput = false)
            clean.removeSuffix(" Mic").trim()
        } else {
            "Earphones"
        }
    }

    private fun formatDeviceLabel(device: AudioDeviceInfo, isInput: Boolean): String {
        val product = device.productName?.toString()?.trim().orEmpty()
        val hasFriendlyName = product.isNotEmpty() &&
            !product.equals("android", ignoreCase = true) &&
            !product.equals("unknown", ignoreCase = true) &&
            !product.equals(Build.MODEL, ignoreCase = true)

        return when (device.type) {
            AudioDeviceInfo.TYPE_BUILTIN_MIC -> "Phone Built-in Mic"
            AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> "Phone Speaker"
            AudioDeviceInfo.TYPE_BUILTIN_EARPIECE -> "Phone Earpiece"
            AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> {
                if (hasFriendlyName) "$product (BT)" else if (isInput) "Bluetooth Headset Mic" else "Bluetooth Headset"
            }
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP -> {
                if (hasFriendlyName) "$product (BT)" else "Bluetooth Audio"
            }
            AudioDeviceInfo.TYPE_WIRED_HEADSET -> {
                if (hasFriendlyName) "$product (Wired)" else if (isInput) "Wired Headset Mic" else "Wired Headset"
            }
            AudioDeviceInfo.TYPE_WIRED_HEADPHONES -> {
                if (hasFriendlyName) "$product (Wired)" else "Wired Headphones"
            }
            AudioDeviceInfo.TYPE_USB_DEVICE -> {
                if (hasFriendlyName) "$product (USB)" else if (isInput) "USB Headset Mic" else "USB Audio"
            }
            else -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                    device.type == AudioDeviceInfo.TYPE_USB_HEADSET
                ) {
                    if (hasFriendlyName) "$product (USB)" else if (isInput) "USB Headset Mic" else "USB Audio"
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                    device.type == AudioDeviceInfo.TYPE_BLE_HEADSET
                ) {
                    if (hasFriendlyName) "$product (BLE)" else if (isInput) "Bluetooth LE Mic" else "Bluetooth LE Headset"
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                    device.type == AudioDeviceInfo.TYPE_BLE_SPEAKER
                ) {
                    if (hasFriendlyName) "$product (BLE)" else "Bluetooth LE Speaker"
                } else if (hasFriendlyName) {
                    product
                } else if (isInput) {
                    "Microphone"
                } else {
                    "Audio Output"
                }
            }
        }
    }

    private fun isExternalAudioDevice(type: Int): Boolean {
        return isBluetoothType(type) || isWiredOrUsbType(type)
    }

    private fun isBluetoothType(type: Int): Boolean {
        return type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
            type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
            (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                (type == AudioDeviceInfo.TYPE_BLE_HEADSET || type == AudioDeviceInfo.TYPE_BLE_SPEAKER)) ||
            (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P &&
                type == AudioDeviceInfo.TYPE_HEARING_AID)
    }

    private fun isWiredOrUsbType(type: Int): Boolean {
        return type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
            type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
            (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                type == AudioDeviceInfo.TYPE_USB_HEADSET) ||
            type == AudioDeviceInfo.TYPE_USB_DEVICE
    }

    private fun defaultMicLabel(mode: AudioOutputMode): String {
        return if (mode == AudioOutputMode.EARPHONE) "Headset Mic" else "Phone Built-in Mic"
    }

    private fun defaultOutputLabel(mode: AudioOutputMode): String {
        return if (mode == AudioOutputMode.EARPHONE) "Earphones" else "Phone Speaker"
    }
}
