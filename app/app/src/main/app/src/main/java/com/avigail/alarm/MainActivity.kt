package com.avigail.alarm

import android.Manifest
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import java.util.Calendar

class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // בקשת הרשאת מצלמה מראש
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.CAMERA), 100)
        }

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(48, 80, 48, 48)
            setBackgroundColor(Color.parseColor("#FFF8E7"))
        }

        val title = TextView(this).apply {
            text = "⏰ השעון המעורר של אביגיל"
            textSize = 26f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#FF5722"))
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 32)
        }

        val timePicker = TimePicker(this).apply {
            setIs24HourView(true)
        }

        val missionLabel = TextView(this).apply {
            text = "בחרי משימת צילום לבוקר:"
            textSize = 18f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#333333"))
            setPadding(0, 24, 0, 12)
        }

        val missions = arrayOf(
            "🎲 הפתעה אקראית!",
            "🪥 מברשת שיניים (Toothbrush)",
            "🥤 כוס / ספל (Cup / Mug)",
            "👟 נעל (Shoe)",
            "📚 ספר (Book)",
            "🍼 בקבוק (Bottle)"
        )
        val spinner = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, missions)
        }

        val statusText = TextView(this).apply {
            text = "אין שעון פעיל כרגע"
            textSize = 16f
            setTextColor(Color.parseColor("#555555"))
            setPadding(0, 24, 0, 24)
        }

        val setBtn = Button(this).apply {
            text = "✅ הפעל שעון מעורר"
            textSize = 18f
            setBackgroundColor(Color.parseColor("#4CAF50"))
            setTextColor(Color.WHITE)
            setPadding(32, 24, 32, 24)
        }

        val testBtn = Button(this).apply {
            text = "🔔 בדיקה עכשיו (צלצל מיד!)"
            textSize = 16f
            setBackgroundColor(Color.parseColor("#FF9800"))
            setTextColor(Color.WHITE)
            setPadding(32, 20, 32, 20)
        }

        val space = Space(this).apply { minimumHeight = 24 }

        setBtn.setOnClickListener {
            val alarmManager = getSystemService(Context.ALARM_SERVICE) as AlarmManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarmManager.canScheduleExactAlarms()) {
                startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM))
                Toast.makeText(this, "יש לאשר הרשאת שעון מדויק וללחוץ שוב", Toast.LENGTH_LONG).show()
                return@setOnClickListener
            }

            val cal = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, timePicker.hour)
                set(Calendar.MINUTE, timePicker.minute)
                set(Calendar.SECOND, 0)
                if (before(Calendar.getInstance())) add(Calendar.DAY_OF_YEAR, 1)
            }

            val intent = Intent(this, AlarmReceiver::class.java).apply {
                putExtra("MISSION_INDEX", spinner.selectedItemPosition)
            }
            val pendingIntent = PendingIntent.getBroadcast(
                this, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            alarmManager.setAlarmClock(AlarmManager.AlarmClockInfo(cal.timeInMillis, pendingIntent), pendingIntent)
            val timeStr = String.format("%02d:%02d", timePicker.hour, timePicker.minute)
            statusText.text = "השעון מכוון לשעה $timeStr! לילה טוב 🌙"
            Toast.makeText(this, "השעון הופעל לשעה $timeStr!", Toast.LENGTH_SHORT).show()
        }

        testBtn.setOnClickListener {
            val intent = Intent(this, AlarmRingActivity::class.java).apply {
                putExtra("MISSION_INDEX", spinner.selectedItemPosition)
            }
            startActivity(intent)
        }

        layout.addView(title)
        layout.addView(timePicker)
        layout.addView(missionLabel)
        layout.addView(spinner)
        layout.addView(statusText)
        layout.addView(setBtn)
        layout.addView(space)
        layout.addView(testBtn)

        setContentView(layout)
    }
}

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val ringIntent = Intent(context, AlarmRingActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("MISSION_INDEX", intent.getIntExtra("MISSION_INDEX", 0))
        }
        context.startActivity(ringIntent)
    }
}
