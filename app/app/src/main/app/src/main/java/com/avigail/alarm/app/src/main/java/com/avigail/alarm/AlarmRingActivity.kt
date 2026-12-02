package com.avigail.alarm

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Typeface
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.*
import android.provider.MediaStore
import android.view.Gravity
import android.view.WindowManager
import android.widget.*
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.label.ImageLabeling
import com.google.mlkit.vision.label.defaults.ImageLabelerOptions
import kotlin.random.Random

class AlarmRingActivity : AppCompatActivity() {

    private var ringtone: Ringtone? = null
    private var vibrator: Vibrator? = null
    private lateinit var feedbackText: TextView
    private lateinit var targetKeywords: List<String>
    private lateinit var targetHebrewName: String

    private val cameraLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val bitmap = result.data?.extras?.get("data") as? Bitmap
            if (bitmap != null) {
                verifyImageWithAI(bitmap)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // הדלקת המסך גם כשהטלפון ישן ונעול
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        }
        window.addFlags(
            WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or
            WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD or
            WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
            WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
        )

        // חסימת כפתור חזור - אין נודניק ואין בריחה!
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                Toast.makeText(this@AlarmRingActivity, "אי אפשר לצאת! חייבים לצלם כדי לכבות!", Toast.LENGTH_SHORT).show()
            }
        })

        setupMission(intent.getIntExtra("MISSION_INDEX", 0))
        startAlarmSoundAndVibration()

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(48, 48, 48, 48)
            setBackgroundColor(Color.parseColor("#FFEBEE"))
        }

        val alertTitle = TextView(this).apply {
            text = "🚨 בוקר טוב אביגיל! 🚨\nאין נודניק!"
            textSize = 28f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#D32F2F"))
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 32)
        }

        val missionText = TextView(this).apply {
            text = "כדי לכבות את השעון, צלמי:\n$targetHebrewName"
            textSize = 24f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#1A237E"))
            gravity = Gravity.CENTER
            setPadding(24, 32, 24, 32)
            setBackgroundColor(Color.WHITE)
        }

        feedbackText = TextView(this).apply {
            text = "המצלמה תבדוק עם AI שבאמת צילמת את החפץ!"
            textSize = 16f
            setTextColor(Color.parseColor("#444444"))
            gravity = Gravity.CENTER
            setPadding(0, 24, 0, 32)
        }

        val cameraBtn = Button(this).apply {
            text = "📸 פתחי מצלמה וצלמי עכשיו!"
            textSize = 20f
            setBackgroundColor(Color.parseColor("#2196F3"))
            setTextColor(Color.WHITE)
            setPadding(40, 32, 40, 32)
        }

        cameraBtn.setOnClickListener {
            val takePictureIntent = Intent(MediaStore.ACTION_IMAGE_CAPTURE)
            cameraLauncher.launch(takePictureIntent)
        }

        layout.addView(alertTitle)
        layout.addView(missionText)
        layout.addView(feedbackText)
        layout.addView(cameraBtn)
        setContentView(layout)
    }

    private fun setupMission(index: Int) {
        val actualIndex = if (index == 0) Random.nextInt(1, 6) else index
        when (actualIndex) {
            1 -> { targetHebrewName = "🪥 מברשת שיניים"; targetKeywords = listOf("toothbrush", "brush", "bathroom", "personal care") }
            2 -> { targetHebrewName = "🥤 כוס או ספל"; targetKeywords = listOf("cup", "mug", "coffee cup", "tableware", "drinkware", "glass") }
            3 -> { targetHebrewName = "👟 נעל"; targetKeywords = listOf("shoe", "footwear", "sneakers", "boot", "sandal") }
            4 -> { targetHebrewName = "📚 ספר"; targetKeywords = listOf("book", "publication", "text", "paper", "notebook") }
            else -> { targetHebrewName = "🍼 בקבוק"; targetKeywords = listOf("bottle", "water bottle", "plastic bottle", "drink") }
        }
    }

    private fun startAlarmSoundAndVibration() {
        val audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        audioManager.setStreamVolume(
            AudioManager.STREAM_ALARM,
            audioManager.getStreamMaxVolume(AudioManager.STREAM_ALARM),
            0
        )

        val alarmUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)

        ringtone = RingtoneManager.getRingtone(applicationContext, alarmUri).apply {
            audioAttributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) isLooping = true
            play()
        }

        vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }
        vibrator?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 600, 400), 0))
    }

    private fun verifyImageWithAI(bitmap: Bitmap) {
        feedbackText.text = "🤖 הבינה המלאכותית בודקת את התמונה..."
        val image = InputImage.fromBitmap(bitmap, 0)
        val labeler = ImageLabeling.getClient(ImageLabelerOptions.DEFAULT_OPTIONS)

        labeler.process(image)
            .addOnSuccessListener { labels ->
                val detected = labels.map { it.text.lowercase() }
                val matched = detected.any { label -> targetKeywords.any { key -> label.contains(key) } }

                if (matched) {
                    stopAlarmAndFinish()
                } else {
                    val seen = detected.take(2).joinToString(", ")
                    feedbackText.text = "❌ לא זיהיתי $targetHebrewName!\n(ראיתי: $seen)\nנסי לצלם שוב מקרוב ובאור!"
                    feedbackText.setTextColor(Color.RED)
                }
            }
            .addOnFailureListener {
                // במקרה של תקלה בטעינת מודל בפעם הראשונה - מאשר כדי לא לתקוע
                stopAlarmAndFinish()
            }
    }

    private fun stopAlarmAndFinish() {
        ringtone?.stop()
        vibrator?.cancel()
        Toast.makeText(this, "🎉 כל הכבוד אביגיל! בוקר טוב!", Toast.LENGTH_LONG).show()
        finish()
    }

    override fun onDestroy() {
        ringtone?.stop()
        vibrator?.cancel()
        super.onDestroy()
    }
}
