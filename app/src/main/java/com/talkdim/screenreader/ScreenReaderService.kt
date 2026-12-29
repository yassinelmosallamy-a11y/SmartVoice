package com.talkdim.screenreader

import android.accessibilityservice.AccessibilityGestureEvent
import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.speech.tts.TextToSpeech
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import java.util.Locale

class ScreenReaderService : AccessibilityService(), TextToSpeech.OnInitListener {

    companion object {
        const val ACTION_TOGGLE_CURTAIN = "com.talkdim.screenreader.ACTION_TOGGLE_CURTAIN"
        const val ACTION_UPDATE_SETTINGS = "com.talkdim.screenreader.ACTION_UPDATE_SETTINGS"
        const val ACTION_TEST_SPEECH = "com.talkdim.screenreader.ACTION_TEST_SPEECH"

        @Volatile
        var instance: ScreenReaderService? = null
            private set
    }

    private var tts: TextToSpeech? = null
    private var isTtsReady = false
    private lateinit var curtainManager: ScreenCurtainManager

    private var lastSpokenText = ""
    private var lastSpokenTime = 0L
    private var lastScrollTime = 0L

    private val controlReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                ACTION_TOGGLE_CURTAIN -> toggleCurtain()
                ACTION_TEST_SPEECH -> speak("مرحباً بك في تطبيق Smart Voice، قارئ الشاشة وتعتيم العرض يعمل بنجاح.", TextToSpeech.QUEUE_FLUSH)
                ACTION_UPDATE_SETTINGS -> {
                    tts?.setSpeechRate(PrefsManager.getSpeechRate(this@ScreenReaderService))
                    if (PrefsManager.isCurtainEnabled(this@ScreenReaderService)) {
                        curtainManager.show(PrefsManager.getDimPercent(this@ScreenReaderService))
                    } else {
                        curtainManager.hide()
                    }
                }
            }
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        curtainManager = ScreenCurtainManager(this)
        tts = TextToSpeech(this, this)

        serviceInfo = serviceInfo?.apply {
            var newFlags = flags or
                AccessibilityServiceInfo.FLAG_REQUEST_TOUCH_EXPLORATION_MODE or
                AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                newFlags = newFlags or AccessibilityServiceInfo.FLAG_REQUEST_MULTI_FINGER_GESTURES
            }
            flags = newFlags
        }

        val filter = IntentFilter().apply {
            addAction(ACTION_TOGGLE_CURTAIN)
            addAction(ACTION_UPDATE_SETTINGS)
            addAction(ACTION_TEST_SPEECH)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(controlReceiver, filter, RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(controlReceiver, filter)
        }

        if (PrefsManager.isCurtainEnabled(this)) {
            curtainManager.show()
        }
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val arabicLocale = Locale("ar")
            val result = tts?.setLanguage(arabicLocale)
            if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                tts?.language = Locale.getDefault()
            }
            tts?.setSpeechRate(PrefsManager.getSpeechRate(this))
            isTtsReady = true
            speak("تم تشغيل قارئ الشاشة")
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null || !isTtsReady) return

        when (event.eventType) {
            AccessibilityEvent.TYPE_VIEW_ACCESSIBILITY_FOCUSED,
            AccessibilityEvent.TYPE_VIEW_HOVER_ENTER,
            AccessibilityEvent.TYPE_VIEW_FOCUSED,
            AccessibilityEvent.TYPE_VIEW_SELECTED -> {
                val textToSpeak = buildNodeAnnouncement(event.source, event)
                if (textToSpeak.isNotBlank()) {
                    speakDedup(textToSpeak, TextToSpeech.QUEUE_FLUSH)
                }
            }

            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> {
                val windowTitle = event.text.joinToString(" ").trim()
                if (windowTitle.isNotBlank()) {
                    speakDedup(windowTitle, TextToSpeech.QUEUE_ADD)
                }
            }

            AccessibilityEvent.TYPE_VIEW_CLICKED -> {
                val label = extractText(event.source, event)
                if (label.isNotBlank()) {
                    speak("تم اختيار $label", TextToSpeech.QUEUE_FLUSH)
                }
            }

            AccessibilityEvent.TYPE_VIEW_LONG_CLICKED -> {
                val label = extractText(event.source, event)
                if (label.isNotBlank()) {
                    speak("ضغط مطول على $label", TextToSpeech.QUEUE_FLUSH)
                }
            }

            AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED -> {
                val changedText = event.text.joinToString(" ").trim()
                if (changedText.isNotBlank()) {
                    speakDedup(changedText, TextToSpeech.QUEUE_FLUSH)
                }
            }

            AccessibilityEvent.TYPE_NOTIFICATION_STATE_CHANGED -> {
                val notifText = event.text.joinToString("، ").trim()
                if (notifText.isNotBlank()) {
                    speak("إشعار: $notifText", TextToSpeech.QUEUE_ADD)
                }
            }

            AccessibilityEvent.TYPE_ANNOUNCEMENT -> {
                val announcement = event.text.joinToString(" ").trim()
                if (announcement.isNotBlank()) {
                    speakDedup(announcement, TextToSpeech.QUEUE_ADD)
                }
            }

            AccessibilityEvent.TYPE_VIEW_SCROLLED -> {
                val now = System.currentTimeMillis()
                if (now - lastScrollTime > 1200) {
                    val label = event.text.joinToString(" ").trim()
                    if (label.isNotBlank()) {
                        lastScrollTime = now
                        speakDedup(label, TextToSpeech.QUEUE_ADD)
                    }
                }
            }
        }
    }

    @Suppress("DEPRECATION")
    override fun onGesture(gestureId: Int): Boolean {
        return handleGestureId(gestureId) || super.onGesture(gestureId)
    }

    override fun onGesture(gestureEvent: AccessibilityGestureEvent): Boolean {
        return handleGestureId(gestureEvent.gestureId) || super.onGesture(gestureEvent)
    }

    private fun handleGestureId(id: Int): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && id == GESTURE_3_FINGER_SINGLE_TAP) {
            toggleCurtain()
            return true
        }
        return when (id) {
            GESTURE_SWIPE_LEFT -> {
                speak("رجوع", TextToSpeech.QUEUE_FLUSH)
                performGlobalAction(GLOBAL_ACTION_BACK)
            }
            GESTURE_SWIPE_RIGHT -> {
                speak("الشاشة الرئيسية", TextToSpeech.QUEUE_FLUSH)
                performGlobalAction(GLOBAL_ACTION_HOME)
            }
            GESTURE_SWIPE_UP -> {
                speak("التطبيقات الأخيرة", TextToSpeech.QUEUE_FLUSH)
                performGlobalAction(GLOBAL_ACTION_RECENTS)
            }
            GESTURE_SWIPE_DOWN -> {
                speak("الإشعارات", TextToSpeech.QUEUE_FLUSH)
                performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS)
            }
            GESTURE_SWIPE_DOWN_AND_RIGHT -> {
                speak("الإعدادات السريعة", TextToSpeech.QUEUE_FLUSH)
                performGlobalAction(GLOBAL_ACTION_QUICK_SETTINGS)
            }
            else -> false
        }
    }

    fun toggleCurtain() {
        val nextState = !curtainManager.isShowing
        PrefsManager.setCurtainEnabled(this, nextState)
        if (nextState) {
            curtainManager.show(PrefsManager.getDimPercent(this))
            speak("تم تفعيل تعتيم الشاشة", TextToSpeech.QUEUE_FLUSH)
        } else {
            curtainManager.hide()
            speak("تم إيقاف تعتيم الشاشة", TextToSpeech.QUEUE_FLUSH)
        }
    }

    private fun buildNodeAnnouncement(node: AccessibilityNodeInfo?, event: AccessibilityEvent): String {
        val parts = mutableListOf<String>()
        val mainText = extractText(node, event)
        if (mainText.isNotBlank()) {
            parts.add(mainText)
        }

        if (node != null) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val stateDesc = node.stateDescription?.toString()?.trim()
                if (!stateDesc.isNullOrEmpty() && stateDesc != mainText) {
                    parts.add(stateDesc)
                }
            }
            if (node.isCheckable) {
                parts.add(if (node.isChecked) "محدد" else "غير محدد")
            }
            if (node.isPassword) {
                parts.add("كلمة مرور")
            } else if (node.isEditable) {
                parts.add("مربع نص")
            } else if (node.isClickable) {
                parts.add("زر")
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && node.isHeading) {
                parts.add("عنوان")
            }
            if (!node.isEnabled) {
                parts.add("معطل")
            }
        }

        return parts.joinToString("، ")
    }

    private fun extractText(node: AccessibilityNodeInfo?, event: AccessibilityEvent): String {
        val desc = node?.contentDescription?.toString()?.trim()
        if (!desc.isNullOrEmpty()) return desc

        val nodeText = node?.text?.toString()?.trim()
        if (!nodeText.isNullOrEmpty()) return nodeText

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val hint = node?.hintText?.toString()?.trim()
            if (!hint.isNullOrEmpty()) return hint
        }

        val eventText = event.text.joinToString(" ").trim()
        if (eventText.isNotEmpty()) return eventText

        val eventDesc = event.contentDescription?.toString()?.trim()
        if (!eventDesc.isNullOrEmpty()) return eventDesc

        if (node != null) {
            val childText = collectChildText(node, 0)
            if (childText.isNotBlank()) return childText
        }

        return ""
    }

    private fun collectChildText(node: AccessibilityNodeInfo, depth: Int): String {
        if (depth > 3) return ""
        val collected = mutableListOf<String>()
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            val t = child.contentDescription?.toString()?.trim()
                ?.ifEmpty { child.text?.toString()?.trim() }
            if (!t.isNullOrEmpty()) {
                collected.add(t)
            } else {
                val nested = collectChildText(child, depth + 1)
                if (nested.isNotBlank()) collected.add(nested)
            }
            if (collected.size >= 5) break
        }
        return collected.joinToString("، ")
    }

    private fun speakDedup(text: String, queueMode: Int) {
        val now = System.currentTimeMillis()
        if (text == lastSpokenText && now - lastSpokenTime < 700) return
        lastSpokenText = text
        lastSpokenTime = now
        speak(text, queueMode)
    }

    private fun speak(text: String, queueMode: Int = TextToSpeech.QUEUE_FLUSH) {
        if (isTtsReady && text.isNotBlank()) {
            val utteranceId = System.nanoTime().toString()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                tts?.speak(text, queueMode, null, utteranceId)
            } else {
                @Suppress("DEPRECATION")
                tts?.speak(text, queueMode, null)
            }
        }
    }

    override fun onInterrupt() {
        tts?.stop()
    }

    override fun onDestroy() {
        instance = null
        runCatching { unregisterReceiver(controlReceiver) }
        curtainManager.hide()
        tts?.stop()
        tts?.shutdown()
        super.onDestroy()
    }
}
