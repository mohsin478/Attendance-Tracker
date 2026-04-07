package com.example.attendify

import android.annotation.SuppressLint
import android.os.Bundle
import android.widget.ArrayAdapter
import android.widget.ListView
import androidx.appcompat.app.AppCompatActivity

class StudentHistoryActivity : AppCompatActivity() {

    private lateinit var listViewHistory: ListView
    private lateinit var dbHelper: DatabaseHelper
    private val historyData = ArrayList<String>()

    private val subjectMap = mapOf(
        1 to "Network Graphs",
        2 to "Web Development",
        3 to "Automation Testing",
        4 to "Natural Language Processing"
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_student_history)

        listViewHistory = findViewById(R.id.listViewHistory)
        dbHelper = DatabaseHelper(this)

        // Grab the email we passed from the dashboard
        val studentEmail = intent.getStringExtra("USER_EMAIL") ?: ""
        loadFullHistory(studentEmail)
    }

    @SuppressLint("Range")
    private fun loadFullHistory(email: String) {
        val db = dbHelper.readableDatabase
        historyData.clear() // Prevent duplicate items if the screen refreshes

        // Ask SQLite for every record matching your email, ordered by Date (Newest first)
        val cursor = db.rawQuery(
            "SELECT ${DatabaseHelper.COL_ATT_DATE}, ${DatabaseHelper.COL_ATT_SUB_ID}, ${DatabaseHelper.COL_ATT_STATUS} " +
                    "FROM ${DatabaseHelper.TABLE_ATTENDANCE} " +
                    "WHERE ${DatabaseHelper.COL_ATT_STUDENT_EMAIL} = ? " +
                    "ORDER BY ${DatabaseHelper.COL_ATT_DATE} DESC",
            arrayOf(email)
        )

        if (cursor.moveToFirst()) {
            do {
                val dateStr = cursor.getString(cursor.getColumnIndex(DatabaseHelper.COL_ATT_DATE))
                val subId = cursor.getInt(cursor.getColumnIndex(DatabaseHelper.COL_ATT_SUB_ID))
                val status = cursor.getString(cursor.getColumnIndex(DatabaseHelper.COL_ATT_STATUS))

                val subjectName = subjectMap[subId] ?: "Unknown Subject"
                val icon = if (status == "Present") "✅" else "❌"

                // Add it to the list! (e.g. "✅ 2026-03-12 | Web Development: Present")
                historyData.add("$icon $dateStr | $subjectName: $status")
            } while (cursor.moveToNext())
        } else {
            historyData.add("No attendance records found yet.")
        }
        cursor.close()

        // >>> THE FIX: Custom Adapter to force dark text! <<<
        val adapter = object : ArrayAdapter<String>(this, android.R.layout.simple_list_item_1, historyData) {
            override fun getView(position: Int, convertView: android.view.View?, parent: android.view.ViewGroup): android.view.View {
                val view = super.getView(position, convertView, parent) as android.widget.TextView

                // Force text color to Dark Gray/Black
                view.setTextColor(android.graphics.Color.parseColor("#212121"))

                // Add breathing room and slightly larger text
                view.textSize = 16f
                view.setPadding(48, 48, 48, 48)

                return view
            }
        }

        listViewHistory.adapter = adapter
    }
}