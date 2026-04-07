package com.example.attendify

import android.annotation.SuppressLint
import android.content.ContentValues
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.ListView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import kotlin.math.floor

class TeacherAnalyticsActivity : AppCompatActivity() {

    private lateinit var listViewAnalytics: ListView
    private lateinit var dbHelper: DatabaseHelper
    private lateinit var btnExportCSV: Button

    // NEW: Variable for the Bulk Alert Button
    private lateinit var btnSendBulkAlerts: Button

    private val displayNames = ArrayList<String>()
    private val studentEmails = ArrayList<String>()

    // We need this map so the CSV shows "Web Development" instead of "ID: 2"
    private val subjectMap = mapOf(
        1 to "Network Graphs",
        2 to "Web Development",
        3 to "Automation Testing",
        4 to "Natural Language Processing"
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_teacher_analytics) // Make sure this matches your XML file name!

        listViewAnalytics = findViewById(R.id.listViewAnalytics)
        btnExportCSV = findViewById(R.id.btnExportCSV)
        btnSendBulkAlerts = findViewById(R.id.btnSendBulkAlerts) // Connecting the new button

        dbHelper = DatabaseHelper(this)

        loadStudents()

        listViewAnalytics.setOnItemClickListener { _, _, position, _ ->
            val selectedEmail = studentEmails[position]
            val selectedName = displayNames[position]
            showStudentAnalytics(selectedName, selectedEmail)
        }

        // Listen for the Export Button click
        btnExportCSV.setOnClickListener {
            exportDatabaseToCSV()
        }

        // >>> NEW: Listen for the Bulk Alert Button click! <<<
        btnSendBulkAlerts.setOnClickListener {
            processBulkAlerts()
        }
    }

    @SuppressLint("Range")
    private fun loadStudents() {
        val db = dbHelper.readableDatabase
        val cursor = db.rawQuery(
            "SELECT ${DatabaseHelper.COL_EMAIL}, ${DatabaseHelper.COL_NAME} FROM ${DatabaseHelper.TABLE_USERS} WHERE ${DatabaseHelper.COL_ROLE} = 'Student'",
            null
        )

        displayNames.clear()
        studentEmails.clear()

        if (cursor.moveToFirst()) {
            do {
                val email = cursor.getString(cursor.getColumnIndex(DatabaseHelper.COL_EMAIL))
                val name = cursor.getString(cursor.getColumnIndex(DatabaseHelper.COL_NAME))

                displayNames.add(name)
                studentEmails.add(email)
            } while (cursor.moveToNext())
        }
        cursor.close()

        val adapter = object : ArrayAdapter<String>(this, android.R.layout.simple_list_item_1, displayNames) {
            override fun getView(position: Int, convertView: android.view.View?, parent: android.view.ViewGroup): android.view.View {
                val view = super.getView(position, convertView, parent) as android.widget.TextView
                view.setTextColor(android.graphics.Color.parseColor("#212121"))
                view.textSize = 18f
                view.setPadding(48, 48, 48, 48)
                return view
            }
        }

        listViewAnalytics.adapter = adapter
    }

    @SuppressLint("Range")
    private fun showStudentAnalytics(name: String, email: String) {
        val db = dbHelper.readableDatabase
        var totalClasses = 0
        var totalPresent = 0

        val cursor = db.rawQuery(
            "SELECT ${DatabaseHelper.COL_ATT_STATUS} FROM ${DatabaseHelper.TABLE_ATTENDANCE} WHERE ${DatabaseHelper.COL_ATT_STUDENT_EMAIL} = ?",
            arrayOf(email)
        )

        if (cursor.moveToFirst()) {
            do {
                val status = cursor.getString(cursor.getColumnIndex(DatabaseHelper.COL_ATT_STATUS))
                totalClasses++
                if (status == "Present") totalPresent++
            } while (cursor.moveToNext())
        }
        cursor.close()

        val builder = AlertDialog.Builder(this)
        builder.setTitle("$name's Analytics")

        if (totalClasses == 0) {
            builder.setMessage("No attendance records found for $name yet.")
            builder.setPositiveButton("Close", null)
            builder.show()
            return
        }

        val overallPercent = (totalPresent.toDouble() / totalClasses) * 100
        val percentFormatted = overallPercent.toInt()

        if (percentFormatted >= 75) {
            val safeSkips = floor((4.0 * totalPresent / 3.0) - totalClasses).toInt()
            builder.setMessage("Overall Attendance: $percentFormatted%\n\nStatus: GOOD\n$name can safely skip $safeSkips classes.")
            builder.setPositiveButton("Close", null)
        } else {
            val requiredClasses = (3 * totalClasses) - (4 * totalPresent)
            builder.setMessage("Overall Attendance: $percentFormatted%\n\nStatus: CRITICAL (Below 75%)\n$name must attend the next $requiredClasses classes!")
            builder.setNegativeButton("Send Warning Alert") { _, _ ->
                Toast.makeText(this, "Official Warning sent to $email!", Toast.LENGTH_LONG).show()
            }
            builder.setPositiveButton("Cancel", null)
        }

        val dialog = builder.create()
        dialog.show()

        if (percentFormatted < 75) {
            dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setTextColor(android.graphics.Color.RED)
        }
    }

    // >>> NEW ENGINE: Process Bulk Alerts Logic <<<
    @SuppressLint("Range")
    private fun processBulkAlerts() {
        val db = dbHelper.readableDatabase
        val alertedStudentNames = mutableListOf<String>()

        // Loop through the lists of students we already loaded in loadStudents()
        for (i in studentEmails.indices) {
            val email = studentEmails[i]
            val name = displayNames[i]
            var totalClasses = 0
            var totalPresent = 0

            // Do the exact same math calculation for this specific student
            val cursor = db.rawQuery(
                "SELECT ${DatabaseHelper.COL_ATT_STATUS} FROM ${DatabaseHelper.TABLE_ATTENDANCE} WHERE ${DatabaseHelper.COL_ATT_STUDENT_EMAIL} = ?",
                arrayOf(email)
            )

            if (cursor.moveToFirst()) {
                do {
                    val status = cursor.getString(cursor.getColumnIndex(DatabaseHelper.COL_ATT_STATUS))
                    totalClasses++
                    if (status == "Present") totalPresent++
                } while (cursor.moveToNext())
            }
            cursor.close()

            // Check if they have attended any classes yet to avoid dividing by zero!
            if (totalClasses > 0) {
                val overallPercent = (totalPresent.toDouble() / totalClasses) * 100
                val percentFormatted = overallPercent.toInt()

                // If they are failing, add their name to our warning list
                if (percentFormatted < 75) {
                    alertedStudentNames.add(name)
                }
            }
        }

        // Show the summary dialog to the teacher!
        showBulkAlertSummary(alertedStudentNames)
    }

    // >>> NEW ENGINE: Show the Summary Popup <<<
    private fun showBulkAlertSummary(alertedNames: List<String>) {
        val title: String
        val message: String

        if (alertedNames.isEmpty()) {
            title = "Great News!"
            message = "All students currently have 75% or higher attendance. No alerts needed."
        } else {
            title = "Alerts Generated Successfully"
            message = "Warning alerts were triggered for the following students:\n\n" +
                    alertedNames.joinToString("\n") { "- $it" }
        }

        AlertDialog.Builder(this)
            .setTitle(title)
            .setMessage(message)
            .setPositiveButton("Understood") { dialog, _ ->
                dialog.dismiss()
            }
            .show()
    }

    // The CSV Generator
    // The CSV Generator
    @SuppressLint("Range")
    private fun exportDatabaseToCSV() {
        val db = dbHelper.readableDatabase
        val csvData = StringBuilder()

        csvData.append("Date,Student Email,Subject,Status\n")

        val cursor = db.rawQuery(
            "SELECT * FROM ${DatabaseHelper.TABLE_ATTENDANCE} ORDER BY ${DatabaseHelper.COL_ATT_DATE} DESC", null
        )

        if (cursor.moveToFirst()) {
            do {
                val date = cursor.getString(cursor.getColumnIndex(DatabaseHelper.COL_ATT_DATE))
                val email = cursor.getString(cursor.getColumnIndex(DatabaseHelper.COL_ATT_STUDENT_EMAIL))
                val subId = cursor.getInt(cursor.getColumnIndex(DatabaseHelper.COL_ATT_SUB_ID))
                val status = cursor.getString(cursor.getColumnIndex(DatabaseHelper.COL_ATT_STATUS))

                val subjectName = subjectMap[subId] ?: "Unknown Subject"

                csvData.append("$date,$email,$subjectName,$status\n")
            } while (cursor.moveToNext())
        }
        cursor.close()

        try {
            // >>> THE FIX: Check the phone's Android Version! <<<
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                // Use the modern MediaStore API for Android 10 and newer
                val contentValues = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, "Attendify_Report.csv")
                    put(MediaStore.MediaColumns.MIME_TYPE, "text/csv")
                    put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                }

                val uri = contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, contentValues)
                if (uri != null) {
                    contentResolver.openOutputStream(uri)?.use { outputStream ->
                        outputStream.write(csvData.toString().toByteArray())
                    }
                    Toast.makeText(this, "✅ Success! Saved to your Downloads folder.", Toast.LENGTH_LONG).show()
                }
            } else {
                // Use the legacy File API for Android 9 and older
                val downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                val file = java.io.File(downloadsDir, "Attendify_Report.csv")

                val outputStream = java.io.FileOutputStream(file)
                outputStream.write(csvData.toString().toByteArray())
                outputStream.close()

                Toast.makeText(this, "✅ Success! Saved to your Downloads folder.", Toast.LENGTH_LONG).show()
            }
        } catch (e: Exception) {
            e.printStackTrace()
            Toast.makeText(this, "❌ Export failed: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }
}