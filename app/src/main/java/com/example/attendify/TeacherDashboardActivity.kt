package com.example.attendify

import android.annotation.SuppressLint
import android.app.DatePickerDialog
import android.os.Bundle
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.ListView
import android.widget.Spinner
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class TeacherDashboardActivity : AppCompatActivity() {

    private lateinit var spinnerSubjects: Spinner
    private lateinit var listViewStudents: ExpandedListView
    private lateinit var btnSubmitAttendance: Button
    private lateinit var btnSelectDate: Button
    private lateinit var dbHelper: DatabaseHelper

    // --- AI UI Variables ---
    private lateinit var etAiCommand: EditText
    private lateinit var btnAiSubmit: Button

    private lateinit var studentList: ArrayList<Student>
    private lateinit var adapter: StudentAdapter

    private var selectedDateString: String = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_teacher_dashboard)

        spinnerSubjects = findViewById(R.id.spinnerSubjects)
        listViewStudents = findViewById<ExpandedListView>(R.id.listViewStudents)
        btnSubmitAttendance = findViewById(R.id.btnSubmitAttendance)
        btnSelectDate = findViewById(R.id.btnSelectDate)
        dbHelper = DatabaseHelper(this)

        // Link the new AI UI elements
        etAiCommand = findViewById(R.id.etAiCommand)
        btnAiSubmit = findViewById(R.id.btnAiSubmit)

        // --- CALENDAR LOGIC ---
        val calendar = Calendar.getInstance()
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        selectedDateString = sdf.format(calendar.time)
        btnSelectDate.text = "Date: $selectedDateString"

        btnSelectDate.setOnClickListener {
            val year = calendar.get(Calendar.YEAR)
            val month = calendar.get(Calendar.MONTH)
            val day = calendar.get(Calendar.DAY_OF_MONTH)

            val datePickerDialog = DatePickerDialog(this, { _, selectedYear, selectedMonth, selectedDay ->
                calendar.set(selectedYear, selectedMonth, selectedDay)
                selectedDateString = sdf.format(calendar.time)
                btnSelectDate.text = "Date: $selectedDateString"
            }, year, month, day)

            datePickerDialog.show()
        }

        val btnLogout = findViewById<Button>(R.id.btnLogout)
        btnLogout.setOnClickListener {
            val intent = android.content.Intent(this, MainActivity::class.java)
            intent.flags = android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_CLEAR_TASK
            startActivity(intent)
            finish()
        }

        val btnViewAnalytics = findViewById<Button>(R.id.btnViewAnalytics)
        btnViewAnalytics.setOnClickListener {
            val intent = android.content.Intent(this, TeacherAnalyticsActivity::class.java)
            startActivity(intent)
        }

        val btnEditPast = findViewById<Button>(R.id.btnEditPast)
        btnEditPast.setOnClickListener {
            val intent = android.content.Intent(this, TeacherEditActivity::class.java)
            startActivity(intent)
        }

        val subjects = arrayOf("Network Graphs", "Web Development", "Automation Testing", "Natural Language Processing")

        val spinnerAdapter = object : ArrayAdapter<String>(this, android.R.layout.simple_spinner_item, subjects) {
            override fun getView(position: Int, convertView: android.view.View?, parent: android.view.ViewGroup): android.view.View {
                val view = super.getView(position, convertView, parent) as android.widget.TextView
                view.setTextColor(android.graphics.Color.parseColor("#212121"))
                view.textSize = 16f
                return view
            }
        }
        spinnerAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        spinnerSubjects.adapter = spinnerAdapter

        loadStudents()

        // Handle normal attendance save
        btnSubmitAttendance.setOnClickListener {
            saveAttendance()
        }

        // >>> NEW: Handle AI Button Click <<<
        btnAiSubmit.setOnClickListener {
            val command = etAiCommand.text.toString()
            if (command.isNotEmpty()) {
                btnAiSubmit.text = "Thinking..."
                btnAiSubmit.isEnabled = false
                runSmartRollCall(command)
            } else {
                Toast.makeText(this, "Please type a command first!", Toast.LENGTH_SHORT).show()
            }
        }
    }

    // ==========================================
    // >>> AI SMART ROLL CALL ENGINE <<<
    // ==========================================
    private fun runSmartRollCall(teacherCommand: String) {
        val studentNames = studentList.joinToString(", ") { it.name }

        val systemPrompt = """
            You are an attendance system API. 
            Here is the class roster: $studentNames.
            The teacher's command is: "$teacherCommand".
            Sort every student in the roster into "Present" or "Absent". If a student is not mentioned, assume they are Present.
            Respond ONLY with a raw JSON object in this exact format. No formatting blocks, no markdown, no conversational text.
            {
              "Present": ["Name1", "Name2"],
              "Absent": ["Name3"]
            }
        """.trimIndent()

        val client = OkHttpClient()
        val jsonMediaType = "application/json; charset=utf-8".toMediaType()

        val requestBodyJson = """
            {
              "model": "deepseek/deepseek-chat",
              "messages": [
                {"role": "user", "content": ${JSONObject.quote(systemPrompt)}}
              ]
            }
        """.trimIndent()

        val request = Request.Builder()
            .url("https://openrouter.ai/api/v1/chat/completions")
            // TODO: PUT YOUR API KEY BELOW!
            .addHeader("Authorization", "Bearer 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")
            .post(requestBodyJson.toRequestBody(jsonMediaType))
            .build()

        client.newCall(request).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                runOnUiThread {
                    Toast.makeText(this@TeacherDashboardActivity, "AI Failed: Check internet connection", Toast.LENGTH_LONG).show()
                    resetAiButton()
                }
            }

            override fun onResponse(call: Call, response: Response) {
                val responseData = response.body?.string()
                if (response.isSuccessful && responseData != null) {
                    try {
                        val jsonResponse = JSONObject(responseData)
                        val aiMessage = jsonResponse.getJSONArray("choices")
                            .getJSONObject(0)
                            .getJSONObject("message")
                            .getString("content")

                        updateCheckboxesFromAi(aiMessage)

                    } catch (e: Exception) {
                        runOnUiThread {
                            Toast.makeText(this@TeacherDashboardActivity, "AI format error.", Toast.LENGTH_SHORT).show()
                            resetAiButton()
                        }
                    }
                } else {
                    runOnUiThread {
                        Toast.makeText(this@TeacherDashboardActivity, "API Error: Try again.", Toast.LENGTH_SHORT).show()
                        resetAiButton()
                    }
                }
            }
        })
    }

    private fun updateCheckboxesFromAi(aiJsonString: String) {
        try {
            // Clean up the JSON string just in case the AI added markdown blocks
            var cleanJson = aiJsonString.trim()
            if (cleanJson.startsWith("```json")) {
                cleanJson = cleanJson.removePrefix("```json").removeSuffix("```").trim()
            } else if (cleanJson.startsWith("```")) {
                cleanJson = cleanJson.removePrefix("```").removeSuffix("```").trim()
            }

            val resultJson = JSONObject(cleanJson)
            val absentArray = resultJson.optJSONArray("Absent") ?: org.json.JSONArray()

            runOnUiThread {
                // Loop through the list and check/uncheck the boxes!
                for (student in studentList) {
                    student.isPresent = !jsonArrayContains(absentArray, student.name)
                }

                // Tell the UI to refresh the checkboxes
                adapter.notifyDataSetChanged()

                Toast.makeText(this, "✅ AI applied! Review and click Save Attendance.", Toast.LENGTH_LONG).show()
                resetAiButton()
                etAiCommand.text.clear() // Clear the text box for the next command
            }
        } catch (e: Exception) {
            e.printStackTrace()
            runOnUiThread {
                Toast.makeText(this, "Failed to read AI format.", Toast.LENGTH_SHORT).show()
                resetAiButton()
            }
        }
    }

    private fun jsonArrayContains(array: org.json.JSONArray, value: String): Boolean {
        for (i in 0 until array.length()) {
            if (array.getString(i).equals(value, ignoreCase = true)) return true
        }
        return false
    }

    private fun resetAiButton() {
        btnAiSubmit.text = "Run AI Command"
        btnAiSubmit.isEnabled = true
    }
    // ==========================================


    @SuppressLint("Range")
    private fun loadStudents() {
        studentList = ArrayList()
        val db = dbHelper.readableDatabase

        val cursor = db.rawQuery("SELECT ${DatabaseHelper.COL_EMAIL}, ${DatabaseHelper.COL_NAME} FROM ${DatabaseHelper.TABLE_USERS} WHERE ${DatabaseHelper.COL_ROLE} = 'Student'", null)

        if (cursor.moveToFirst()) {
            do {
                val email = cursor.getString(cursor.getColumnIndex(DatabaseHelper.COL_EMAIL))
                val name = cursor.getString(cursor.getColumnIndex(DatabaseHelper.COL_NAME))
                studentList.add(Student(email, name, false))
            } while (cursor.moveToNext())
        }
        cursor.close()

        adapter = StudentAdapter(this, studentList)
        listViewStudents.adapter = adapter
    }

    private fun saveAttendance() {
        val selectedSubjectName = spinnerSubjects.selectedItem.toString()
        val subjectId = spinnerSubjects.selectedItemPosition + 1
        val db = dbHelper.writableDatabase

        for (student in studentList) {
            val status = if (student.isPresent) "Present" else "Absent"

            val insertQuery = "INSERT INTO ${DatabaseHelper.TABLE_ATTENDANCE} " +
                    "(${DatabaseHelper.COL_ATT_DATE}, ${DatabaseHelper.COL_ATT_STUDENT_EMAIL}, " +
                    "${DatabaseHelper.COL_ATT_SUB_ID}, ${DatabaseHelper.COL_ATT_STATUS}) " +
                    "VALUES ('$selectedDateString', '${student.email}', $subjectId, '$status')"
            db.execSQL(insertQuery)
        }

        Toast.makeText(this, "Attendance saved for $selectedDateString!", Toast.LENGTH_LONG).show()

        studentList.forEach { it.isPresent = false }
        adapter.notifyDataSetChanged()
    }
}