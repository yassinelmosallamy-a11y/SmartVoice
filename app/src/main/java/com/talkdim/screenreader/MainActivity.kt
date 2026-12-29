package com.talkdim.screenreader

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.appcompat.app.AppCompatActivity
import com.talkdim.screenreader.databinding.ActivityMainBinding

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.btnOpenAccessibility.setOnClickListener {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }

        binding.switchCurtain.setOnCheckedChangeListener { _, isChecked ->
            PrefsManager.setCurtainEnabled(this, isChecked)
            notifyServiceUpdate()
        }

        binding.sliderDimLevel.addOnChangeListener { _, value, _ ->
            val percent = value.toInt()
            PrefsManager.setDimPercent(this, percent)
            binding.tvDimLevel.text = getString(R.string.label_dim_level, percent)
            notifyServiceUpdate()
        }

        binding.sliderSpeechRate.addOnChangeListener { _, value, _ ->
            PrefsManager.setSpeechRate(this, value)
            binding.tvSpeechRate.text = getString(R.string.label_speech_rate, value)
            notifyServiceUpdate()
        }

        binding.btnTestSpeech.setOnClickListener {
            sendBroadcast(Intent(ScreenReaderService.ACTION_TEST_SPEECH).setPackage(packageName))
        }

        binding.btnOpenTtsSettings.setOnClickListener {
            startActivity(Intent("com.android.settings.TTS_SETTINGS"))
        }
    }

    override fun onResume() {
        super.onResume()
        val isServiceActive = ScreenReaderService.instance != null
        binding.tvServiceStatus.text = getString(
            if (isServiceActive) R.string.status_enabled else R.string.status_disabled
        )

        val dimPercent = PrefsManager.getDimPercent(this)
        binding.sliderDimLevel.value = dimPercent.toFloat()
        binding.tvDimLevel.text = getString(R.string.label_dim_level, dimPercent)

        val speechRate = PrefsManager.getSpeechRate(this)
        binding.sliderSpeechRate.value = speechRate
        binding.tvSpeechRate.text = getString(R.string.label_speech_rate, speechRate)

        binding.switchCurtain.isChecked = PrefsManager.isCurtainEnabled(this)
    }

    private fun notifyServiceUpdate() {
        sendBroadcast(Intent(ScreenReaderService.ACTION_UPDATE_SETTINGS).setPackage(packageName))
    }
}
