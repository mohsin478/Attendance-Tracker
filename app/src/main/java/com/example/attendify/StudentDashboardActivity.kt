package com.example.attendify

import android.annotation.SuppressLint
import android.app.DatePickerDialog
import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.floor
import kotlin.math.ceil

class StudentDashboardActivity : AppCompatActivity() {

    private lateinit var tvOverallPercent: TextView
    private lateinit var tv75Rule: TextView
    private lateinit var containerSubjects: LinearLayout
    private lateinit var dbHelper: DatabaseHelper

    // --- NEW: Global trackers so the Goal Planner can access them instantly ---
    private var globalTotalClasses = 0
    private var globalTotalPresent = 0

    private val subjectMap = mapOf(
        1 to "Network Graphs",
        2 to "Web Development",
        3 to "Automation Testing",
        4 to "Natural Language Processing"
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_student_dashboard)

        tvOverallPercent = findViewById(R.id.tvOverallPercent)
        tv75Rule = findViewById(R.id.tv75Rule)
        containerSubjects = findViewById(R.id.containerSubjects)
        dbHelper = DatabaseHelper(this)

        val btnLogout = findViewById<Button>(R.id.btnLogout)
        btnLogout.setOnClickListener {
            val intent = android.content.Intent(this, MainActivity::class.java)
            intent.flags = android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_CLEAR_TASK
            startActivity(intent)
            finish()
        }

        val studentEmail = intent.getStringExtra("USER_EMAIL") ?: ""
        calculateAttendance(studentEmail)

        // --- NEW: THE GOAL PLANNER ALGORITHM ---
        val etTargetGoal = findViewById<com.google.android.material.textfield.TextInputEditText>(R.id.etTargetGoal)
        val btnCalculateGoal = findViewById<Button>(R.id.btnCalculateGoal)
        val tvGoalResult = findViewById<TextView>(R.id.tvGoalResult)

        btnCalculateGoal.setOnClickListener {
            val targetStr = etTargetGoal.text.toString()
            if (targetStr.isEmpty()) {
                tvGoalResult.text = "Please enter a target percentage (e.g. 90)."
                return@setOnClickListener
            }

            val target = targetStr.toIntOrNull() ?: 75
            if (target !in 1..100) {
                tvGoalResult.text = "Please enter a valid percentage between 1 and 100."
                return@setOnClickListener
            }

            if (globalTotalClasses == 0) {
                tvGoalResult.text = "You need to attend some classes first!"
                return@setOnClickListener
            }

            val currentPercent = (globalTotalPresent.toDouble() / globalTotalClasses) * 100

            // Edge Case: If they want 100% but already missed a class
            if (target == 100) {
                if (globalTotalPresent == globalTotalClasses) {
                    tvGoalResult.text = "Perfect Attendance! You are currently hitting 100%. Keep it up!"
                    tvGoalResult.setTextColor(android.graphics.Color.parseColor("#4CAF50"))
                } else {
                    tvGoalResult.text = "Mathematical Impossibility ❌\nYou have already missed a class, meaning a perfect 100% is no longer possible. Please aim a little lower!"
                    tvGoalResult.setTextColor(android.graphics.Color.parseColor("#F44336"))
                }
                return@setOnClickListener
            }

            // The main logic: Did they hit the goal or not?
            if (currentPercent >= target) {
                // They are beating their goal! Calculate how many they can safely skip.
                val safeSkips = floor((globalTotalPresent.toDouble() / (target / 100.0)) - globalTotalClasses).toInt()
                if (safeSkips > 0) {
                    tvGoalResult.text = "Goal Met! 🎯\nYou are ahead of schedule. You can safely skip $safeSkips upcoming classes and stay above $target%."
                } else {
                    tvGoalResult.text = "Goal Met! 🎯\nYou are exactly on track. Do not skip your next class!"
                }
                tvGoalResult.setTextColor(android.graphics.Color.parseColor("#4CAF50"))
            } else {
                // They are falling behind their goal. Calculate exact future classes required.
                val targetDecimal = target / 100.0
                val requiredDouble = (targetDecimal * globalTotalClasses - globalTotalPresent) / (1.0 - targetDecimal)
                val requiredClasses = ceil(requiredDouble).toInt()

                tvGoalResult.text = "Goal Not Met 📉\nAction Plan: You must attend the next $requiredClasses classes IN A ROW without missing to reach $target%!"
                tvGoalResult.setTextColor(android.graphics.Color.parseColor("#F44336"))
            }
        }

        // --- Routing for the other bottom buttons ---
        val btnViewHistory = findViewById<Button>(R.id.btnViewHistory)
        btnViewHistory.setOnClickListener {
            val historyIntent = android.content.Intent(this, StudentHistoryActivity::class.java)
            historyIntent.putExtra("USER_EMAIL", studentEmail)
            startActivity(historyIntent)
        }

        val btnSearchDate = findViewById<Button>(R.id.btnSearchDate)
        btnSearchDate.setOnClickListener {
            val calendar = Calendar.getInstance()
            val year = calendar.get(Calendar.YEAR)
            val month = calendar.get(Calendar.MONTH)
            val day = calendar.get(Calendar.DAY_OF_MONTH)

            val datePickerDialog = DatePickerDialog(this, { _, selectedYear, selectedMonth, selectedDay ->
                calendar.set(selectedYear, selectedMonth, selectedDay)
                val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
                val chosenDate = sdf.format(calendar.time)
                showDateSpecificAttendance(studentEmail, chosenDate)
            }, year, month, day)
            datePickerDialog.show()
        }

        val btnMonthlySummary = findViewById<Button>(R.id.btnMonthlySummary)
        btnMonthlySummary.setOnClickListener {
            showMonthlySummary(studentEmail)
        }
    }

    @SuppressLint("Range")
    private fun calculateAttendance(email: String) {
        val db = dbHelper.readableDatabase
        globalTotalClasses = 0
        globalTotalPresent = 0
        val subjectStats = mutableMapOf<Int, Pair<Int, Int>>()

        val cursor = db.rawQuery(
            "SELECT ${DatabaseHelper.COL_ATT_SUB_ID}, ${DatabaseHelper.COL_ATT_STATUS} FROM ${DatabaseHelper.TABLE_ATTENDANCE} WHERE ${DatabaseHelper.COL_ATT_STUDENT_EMAIL} = ?",
            arrayOf(email)
        )

        if (cursor.moveToFirst()) {
            do {
                val subId = cursor.getInt(cursor.getColumnIndex(DatabaseHelper.COL_ATT_SUB_ID))
                val status = cursor.getString(cursor.getColumnIndex(DatabaseHelper.COL_ATT_STATUS))

                globalTotalClasses++
                val isPresent = if (status == "Present") 1 else 0
                if (isPresent == 1) globalTotalPresent++

                val currentStats = subjectStats[subId] ?: Pair(0, 0)
                subjectStats[subId] = Pair(currentStats.first + isPresent, currentStats.second + 1)
            } while (cursor.moveToNext())
        }
        cursor.close()

        if (globalTotalClasses == 0) {
            tvOverallPercent.text = "N/A"
            tv75Rule.text = "No classes recorded yet."
            return
        }

        val overallPercent = (globalTotalPresent.toDouble() / globalTotalClasses) * 100
        tvOverallPercent.text = "${overallPercent.toInt()}%"

        if (overallPercent >= 75) {
            tvOverallPercent.setTextColor(android.graphics.Color.parseColor("#4CAF50"))
            val safeSkips = floor((4.0 * globalTotalPresent / 3.0) - globalTotalClasses).toInt()
            tv75Rule.text = "Safe Zone! You can skip $safeSkips upcoming classes and stay above 75%."
        } else {
            tvOverallPercent.setTextColor(android.graphics.Color.parseColor("#F44336"))
            val requiredClasses = (3 * globalTotalClasses) - (4 * globalTotalPresent)
            tv75Rule.text = "CRITICAL: You must attend the next $requiredClasses classes to reach 75%!"
        }

        containerSubjects.removeAllViews()

        for ((subId, stats) in subjectStats) {
            val subName = subjectMap[subId] ?: "Unknown Subject"
            val subPresent = stats.first
            val subTotal = stats.second
            val subPercent = ((subPresent.toDouble() / subTotal) * 100).toInt()

            val subjectButton = Button(this).apply {
                text = "📚 $subName\nAttended: $subPresent / $subTotal ($subPercent%)"
                isAllCaps = false
                gravity = android.view.Gravity.START
                setPadding(48, 32, 48, 32)
                setBackgroundColor(android.graphics.Color.parseColor("#F5F5F5"))
                setTextColor(android.graphics.Color.parseColor("#212121"))

                setOnClickListener {
                    showSubjectHistory(email, subId, subName)
                }
            }

            val params = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            params.setMargins(0, 0, 0, 16)
            containerSubjects.addView(subjectButton, params)
        }
    }

    @SuppressLint("Range")
    private fun showSubjectHistory(email: String, subId: Int, subName: String) {
        val db = dbHelper.readableDatabase
        val historyText = StringBuilder()
        var currentMonthHeader = ""

        val cursor = db.rawQuery(
            "SELECT ${DatabaseHelper.COL_ATT_DATE}, ${DatabaseHelper.COL_ATT_STATUS} " +
                    "FROM ${DatabaseHelper.TABLE_ATTENDANCE} " +
                    "WHERE ${DatabaseHelper.COL_ATT_STUDENT_EMAIL} = ? AND ${DatabaseHelper.COL_ATT_SUB_ID} = ? " +
                    "ORDER BY ${DatabaseHelper.COL_ATT_DATE} DESC",
            arrayOf(email, subId.toString())
        )

        if (cursor.moveToFirst()) {
            do {
                val dateStr = cursor.getString(cursor.getColumnIndex(DatabaseHelper.COL_ATT_DATE))
                val status = cursor.getString(cursor.getColumnIndex(DatabaseHelper.COL_ATT_STATUS))

                var monthYear = ""
                try {
                    val sdfIn = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
                    val sdfOut = SimpleDateFormat("MMMM yyyy", Locale.getDefault())
                    val dateObj = sdfIn.parse(dateStr)
                    if (dateObj != null) monthYear = sdfOut.format(dateObj)
                } catch (e: Exception) {
                    monthYear = dateStr.substring(0, 7)
                }

                if (monthYear != currentMonthHeader) {
                    if (currentMonthHeader.isNotEmpty()) historyText.append("\n")
                    historyText.append("📅 $monthYear\n------------------------\n")
                    currentMonthHeader = monthYear
                }

                val icon = if (status == "Present") "✅" else "❌"
                historyText.append("$icon $dateStr: $status\n")

            } while (cursor.moveToNext())
        } else {
            historyText.append("No history found for this subject.")
        }
        cursor.close()

        AlertDialog.Builder(this)
            .setTitle("$subName History")
            .setMessage(historyText.toString())
            .setPositiveButton("Close", null)
            .show()
    }

    @SuppressLint("Range")
    private fun showDateSpecificAttendance(email: String, targetDate: String) {
        val db = dbHelper.readableDatabase
        val resultText = StringBuilder()

        val cursor = db.rawQuery(
            "SELECT ${DatabaseHelper.COL_ATT_SUB_ID}, ${DatabaseHelper.COL_ATT_STATUS} " +
                    "FROM ${DatabaseHelper.TABLE_ATTENDANCE} " +
                    "WHERE ${DatabaseHelper.COL_ATT_STUDENT_EMAIL} = ? AND ${DatabaseHelper.COL_ATT_DATE} = ?",
            arrayOf(email, targetDate)
        )

        if (cursor.moveToFirst()) {
            do {
                val subId = cursor.getInt(cursor.getColumnIndex(DatabaseHelper.COL_ATT_SUB_ID))
                val status = cursor.getString(cursor.getColumnIndex(DatabaseHelper.COL_ATT_STATUS))

                val subjectName = subjectMap[subId] ?: "Unknown Subject"
                val icon = if (status == "Present") "✅" else "❌"

                resultText.append("$icon $subjectName: $status\n\n")
            } while (cursor.moveToNext())
        } else {
            resultText.append("No classes recorded on this specific date.")
        }
        cursor.close()

        AlertDialog.Builder(this)
            .setTitle("Data for $targetDate")
            .setMessage(resultText.toString())
            .setPositiveButton("Close", null)
            .show()
    }

    @SuppressLint("Range")
    private fun showMonthlySummary(email: String) {
        val db = dbHelper.readableDatabase
        val monthlyStats = mutableMapOf<String, Pair<Int, Int>>()

        val cursor = db.rawQuery(
            "SELECT ${DatabaseHelper.COL_ATT_DATE}, ${DatabaseHelper.COL_ATT_STATUS} " +
                    "FROM ${DatabaseHelper.TABLE_ATTENDANCE} " +
                    "WHERE ${DatabaseHelper.COL_ATT_STUDENT_EMAIL} = ? " +
                    "ORDER BY ${DatabaseHelper.COL_ATT_DATE} DESC",
            arrayOf(email)
        )

        if (cursor.moveToFirst()) {
            do {
                val dateStr = cursor.getString(cursor.getColumnIndex(DatabaseHelper.COL_ATT_DATE))
                val status = cursor.getString(cursor.getColumnIndex(DatabaseHelper.COL_ATT_STATUS))

                var monthYear = ""
                try {
                    val sdfIn = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
                    val sdfOut = SimpleDateFormat("MMMM yyyy", Locale.getDefault())
                    val dateObj = sdfIn.parse(dateStr)
                    if (dateObj != null) monthYear = sdfOut.format(dateObj)
                } catch (e: Exception) {
                    monthYear = dateStr.substring(0, 7)
                }

                val isPresent = if (status == "Present") 1 else 0
                val currentStats = monthlyStats[monthYear] ?: Pair(0, 0)
                monthlyStats[monthYear] = Pair(currentStats.first + isPresent, currentStats.second + 1)

            } while (cursor.moveToNext())
        }
        cursor.close()

        val resultText = StringBuilder()
        if (monthlyStats.isEmpty()) {
            resultText.append("No attendance records found.")
        } else {
            for ((month, stats) in monthlyStats) {
                val present = stats.first
                val total = stats.second
                val percent = ((present.toDouble() / total) * 100).toInt()

                resultText.append("📅 $month\n")
                resultText.append("Overall Attended: $present / $total ($percent%)\n")

                if (percent >= 75) {
                    resultText.append("Status: ✅ Safe\n\n")
                } else {
                    resultText.append("Status: ❌ Critical\n\n")
                }
            }
        }

        AlertDialog.Builder(this)
            .setTitle("Monthly Summary")
            .setMessage(resultText.toString().trim())
            .setPositiveButton("Close", null)
            .show()
    }
}